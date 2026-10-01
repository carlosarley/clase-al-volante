package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Petición de un alumno para cancelar una clase que ya tenía agendada, hecha
 * desde su página personal.
 *
 * Es una PETICIÓN, no una cancelación: los términos del instructor dicen que
 * hay que avisar con 3 horas de anticipación y que si no, se descuenta la
 * clase del paquete. Esa decisión la toma el instructor, no la web.
 */
data class CancelacionPendiente(
    val id: String,
    /** Token del link personal: identifica al alumno. */
    val token: String,
    /** `firebaseId` de la sesión, o "local-<id>" si aún no se había subido. */
    val sesionRef: String,
    val motivo: String,
    val createdAt: Long
)

/** Desenlace de aceptar una petición de cancelación. */
sealed interface ResultadoCancelacion {
    data class Cancelada(
        val alumno: AlumnoEntity?,
        val sesion: SesionEntity
    ) : ResultadoCancelacion

    /** La clase ya no existe (el instructor la borró o la cerró antes). */
    data object ClaseNoEncontrada : ResultadoCancelacion
}

class CancelacionRepository(
    private val firestore: FirebaseFirestore?,
    private val sesionRepository: SesionRepository,
    private val sesionDao: SesionDao,
    private val alumnoDao: AlumnoDao,
    /** Para que la página del alumno deje de decir "esperando aprobación". */
    private val accesoAgenda: AccesoAgendaRepository? = null
) {

    /** Peticiones pendientes del instructor en sesión, de más reciente a más vieja. */
    fun observar(): Flow<List<CancelacionPendiente>> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection(COLECCION)
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap.documents.mapNotNull { doc ->
                    val sesionRef = doc.getString("sesionRef")?.trim()?.take(64)
                    if (sesionRef.isNullOrEmpty()) return@mapNotNull null
                    CancelacionPendiente(
                        id = doc.id,
                        token = (doc.getString("token") ?: "").trim().take(64),
                        sesionRef = sesionRef,
                        motivo = (doc.getString("motivo") ?: "").trim().take(200),
                        createdAt = doc.getTimestamp("createdAt")?.toDate()?.time
                            ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.createdAt }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    /** La clase a la que apunta la petición, o null si ya no existe. */
    suspend fun sesionDe(peticion: CancelacionPendiente): SesionEntity? {
        val ref = peticion.sesionRef
        return if (ref.startsWith(PREFIJO_LOCAL)) {
            ref.removePrefix(PREFIJO_LOCAL).toLongOrNull()
                ?.let { sesionDao.porId(it)?.sesion }
        } else {
            sesionDao.porFirebaseId(ref)
        }
    }

    /** Alumno dueño de la petición, para mostrarlo en la tarjeta. */
    suspend fun alumnoDe(peticion: CancelacionPendiente): AlumnoEntity? {
        if (peticion.token.isBlank()) return null
        return alumnoDao.porTokenAgenda(peticion.token)
    }

    /**
     * Acepta la cancelación: marca la clase como CANCELADA (con lo que se
     * libera el cupo y se republica la agenda) y borra la petición.
     */
    suspend fun aceptar(peticion: CancelacionPendiente): ResultadoCancelacion {
        val sesion = sesionDe(peticion)
            ?: run {
                // Si la clase ya no está, la petición no tiene sentido: se
                // limpia para que no quede colgada en la bandeja.
                borrar(peticion)
                return ResultadoCancelacion.ClaseNoEncontrada
            }
        val alumno = alumnoDao.porIdOnce(sesion.alumnoId)
        sesionRepository.cancelar(sesion.id, peticion.motivo)
        borrar(peticion)
        runCatching { accesoAgenda?.refrescarClases(sesion.alumnoId) }
        return ResultadoCancelacion.Cancelada(alumno, sesion)
    }

    /**
     * Rechaza la petición: la clase queda en pie. Se usa cuando el alumno
     * avisó con menos de las horas pactadas y el instructor decide sostener
     * la clase (o descontarla del paquete).
     */
    suspend fun rechazar(peticion: CancelacionPendiente) {
        borrar(peticion)
        runCatching { accesoAgenda?.refrescarPorToken(peticion.token) }
    }

    private suspend fun borrar(peticion: CancelacionPendiente) {
        runCatching {
            firestore?.collection(COLECCION)?.document(peticion.id)?.delete()?.await()
        }
        Unit
    }

    companion object {
        const val COLECCION = "cancelaciones_clase"
        const val PREFIJO_LOCAL = "local-"
    }
}
