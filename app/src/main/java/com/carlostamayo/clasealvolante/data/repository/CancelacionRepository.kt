package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPicoYPlaca
import com.carlostamayo.clasealvolante.domain.agenda.CalculadorDisponibilidad
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import android.util.Log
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
    val createdAt: Long,
    /**
     * Si el alumno pidió CAMBIAR la clase en vez de cancelarla: el día y la
     * hora a la que la quiere mover. Null en una cancelación normal.
     */
    val nuevaFecha: LocalDate? = null,
    val nuevoInicio: LocalTime? = null,
    /**
     * Si además pidió cambiar cuántas clases son (de 2 a 4, por ejemplo).
     * Null = las mismas. Puede venir con la misma fecha y hora de la clase:
     * entonces solo cambia la cantidad.
     */
    val nuevasClases: Int? = null
) {
    val esCambio: Boolean get() = nuevaFecha != null && nuevoInicio != null
}

/** Desenlace de aceptar una petición de cancelación o de cambio de hora. */
sealed interface ResultadoCancelacion {
    data class Cancelada(
        val alumno: AlumnoEntity?,
        val sesion: SesionEntity
    ) : ResultadoCancelacion

    /** La clase quedó movida a la hora que pidió el alumno. */
    data class Reprogramada(
        val alumno: AlumnoEntity?,
        val anterior: SesionEntity,
        val nueva: SesionEntity
    ) : ResultadoCancelacion

    /** La clase ya no existe (el instructor la borró o la cerró antes). */
    data object ClaseNoEncontrada : ResultadoCancelacion

    /**
     * La clase no es del alumno dueño del link (token): alguien con un link
     * válido apuntó a la clase de otro. La petición se descartó.
     */
    data object NoEsDelAlumno : ResultadoCancelacion

    /** Mientras esperaba, otra clase ocupó la hora nueva. La petición queda. */
    data object HorarioOcupado : ResultadoCancelacion

    /** Ese día no hay vehículo del tipo de la clase libre de Pico y Placa. */
    data object SinVehiculoDisponible : ResultadoCancelacion
}

class CancelacionRepository(
    private val firestore: FirebaseFirestore?,
    private val sesionRepository: SesionRepository,
    private val sesionDao: SesionDao,
    private val alumnoDao: AlumnoDao,
    /** Para que la página del alumno deje de decir "esperando aprobación". */
    private val accesoAgenda: AccesoAgendaRepository? = null,
    /** Para revalidar el Pico y Placa al mover una clase de día. */
    private val vehiculoDao: VehiculoDao? = null,
    private val preferenciasPicoYPlaca: PreferenciasPicoYPlaca? = null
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
                    // Un documento con un campo de tipo raro (la web es pública)
                    // se descarta: no puede tumbar la app desde el listener.
                    runCatching {
                    val sesionRef = doc.getString("sesionRef")?.trim()?.take(64)
                    if (sesionRef.isNullOrEmpty()) return@runCatching null
                    CancelacionPendiente(
                        id = doc.id,
                        token = (doc.getString("token") ?: "").trim().take(64),
                        sesionRef = sesionRef,
                        motivo = (doc.getString("motivo") ?: "").trim().take(200),
                        createdAt = doc.getTimestamp("createdAt")?.toDate()?.time
                            ?: System.currentTimeMillis(),
                        // Viene de una página pública: si algo no parsea, se
                        // trata como cancelación normal en vez de reventar.
                        nuevaFecha = runCatching {
                            LocalDate.parse(doc.getString("nuevaFecha"))
                        }.getOrNull(),
                        nuevoInicio = runCatching {
                            LocalTime.parse(doc.getString("nuevoInicio"))
                        }.getOrNull(),
                        nuevasClases = doc.getLong("nuevasClases")?.toInt()
                            ?.takeIf { it in 1..LimitesReserva.MAX_CLASES_POR_RESERVA }
                    )
                    }.onFailure {
                        Log.w(TAG, "Petición de cancelación malformada ${doc.id}: descartada", it)
                    }.getOrNull()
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

    /** Dueño real de la clase: el alumno al que pertenece la sesión. */
    suspend fun duenoDeLaClase(sesion: SesionEntity): AlumnoEntity? =
        alumnoDao.porIdOnce(sesion.alumnoId)

    /**
     * La petición solo vale si la clase es del alumno del link: el token no
     * prueba nada sobre la clase de otro alumno.
     */
    suspend fun pertenece(peticion: CancelacionPendiente, sesion: SesionEntity): Boolean {
        val deLink = alumnoDe(peticion) ?: return false
        return deLink.id == sesion.alumnoId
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
        if (!pertenece(peticion, sesion)) {
            borrar(peticion)
            return ResultadoCancelacion.NoEsDelAlumno
        }
        val alumno = alumnoDao.porIdOnce(sesion.alumnoId)
        if (peticion.esCambio) return reprogramar(peticion, sesion, alumno)
        sesionRepository.cancelar(sesion.id, peticion.motivo)
        borrar(peticion)
        runCatching { accesoAgenda?.refrescarClases(sesion.alumnoId) }
        return ResultadoCancelacion.Cancelada(alumno, sesion)
    }

    /**
     * Mueve la clase a la hora que pidió el alumno. Se revalida todo en el
     * momento de aprobar, igual que una reserva: mientras la petición
     * esperaba pudo agendarse otra clase a esa hora o cambiar el vehículo.
     * Si algo no cuadra, la petición se queda en la bandeja.
     */
    private suspend fun reprogramar(
        peticion: CancelacionPendiente,
        sesion: SesionEntity,
        alumno: AlumnoEntity?
    ): ResultadoCancelacion {
        val fecha = peticion.nuevaFecha!!
        val inicioMillis = CalculadorDisponibilidad.millisDe(
            fecha, peticion.nuevoInicio!!, ZoneId.systemDefault()
        )
        val numeroClases = peticion.nuevasClases ?: sesion.numeroClases
        val choque = sesionRepository.validarChoqueHorario(
            fechaInicioMillis = inicioMillis,
            numeroClases = numeroClases,
            excluirId = sesion.id,
            minutosPorClase = sesion.minutosPorClase
        )
        if (choque is ResultadoChoque.HayChoque) return ResultadoCancelacion.HorarioOcupado

        // El vehículo de la clase puede tener Pico y Placa el día nuevo: se
        // conserva si puede salir, si no se busca otro del mismo tipo.
        var vehiculoId = sesion.vehiculoId
        val vehiculos = vehiculoDao?.todosOnce()
        val ciudad = preferenciasPicoYPlaca?.ciudad()
        if (vehiculos != null && ciudad != null) {
            val actual = vehiculos.firstOrNull { it.id == sesion.vehiculoId }
            val puedeSalir = actual != null && PicoYPlacaValidator.validar(
                actual.placa, fecha, ciudad, actual.tipo
            ) is ResultadoPicoYPlaca.SinRestriccion
            if (!puedeSalir) {
                vehiculoId = CalculadorDisponibilidad.vehiculoLibreDePicoYPlaca(
                    vehiculos, sesion.tipoClase, fecha, ciudad
                )?.id ?: return ResultadoCancelacion.SinVehiculoDisponible
            }
        }

        val nueva = sesion.copy(
            fechaInicio = inicioMillis,
            vehiculoId = vehiculoId,
            numeroClases = numeroClases
        )
        sesionRepository.actualizar(nueva)
        borrar(peticion)
        runCatching { accesoAgenda?.refrescarClases(sesion.alumnoId) }
        return ResultadoCancelacion.Reprogramada(alumno, sesion, nueva)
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
        private const val TAG = "CancelacionRepo"
        const val COLECCION = "cancelaciones_clase"
        const val PREFIJO_LOCAL = "local-"
    }
}
