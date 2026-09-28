package com.carlostamayo.clasealvolante.data.repository

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import java.time.Instant
import java.time.ZoneId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

private const val TAG = "AccesoAgenda"

/**
 * Da a cada alumno su propio link de reservas y controla qué puede apartar.
 *
 * La página de agenda NO es pública: sin un token válido no muestra horarios
 * ni deja crear nada. El token vive en `accesos_agenda/{token}`, un documento
 * que solo se puede leer sabiendo el id exacto (las reglas prohíben listar la
 * colección), y que lleva lo mínimo: de quién es el instructor, el nombre de
 * pila para saludar, y qué tipos de clase puede pedir ese alumno.
 *
 * Nada de teléfono ni dirección. Del paquete solo viaja cuántas clases le
 * quedan por tipo, para no ofrecerle cantidades que dejen una clase suelta.
 */
class AccesoAgendaRepository(
    private val firestore: FirebaseFirestore?,
    private val alumnoDao: AlumnoDao,
    private val sesionDao: SesionDao
) {

    /**
     * Refresca la lista de próximas clases que el alumno ve en su página, para
     * que pueda pedir cancelar alguna sin tener que escribir por WhatsApp.
     *
     * Se llama cada vez que cambia la agenda de ese alumno. Es un no-op si
     * todavía no tiene link (no hay dónde publicarlas).
     */
    suspend fun refrescarClases(alumnoId: Long) {
        val fs = firestore ?: return
        val alumno = alumnoDao.porIdOnce(alumnoId) ?: return
        val token = alumno.tokenAgenda.ifBlank { return }

        val desde = System.currentTimeMillis()
        val todas = runCatching { sesionDao.vivasDeAlumnoDesde(alumnoId, 0L) }
            .getOrElse { return }
        val clases = todas.filter { it.fechaInicio >= desde }

        // Cuántas le quedan del paquete, por tipo, para que la web no le deje
        // apartar una cantidad que deje una clase suelta (5 → 2+2+1). Las
        // reservas que mandó y aún no se aprueban también se descuentan: si
        // no, podría pedir dos veces el mismo saldo. Va como lista y no como
        // mapa: con merge, un mapa conservaría tipos viejos.
        val pendientes = clasesPendientesDeAprobar(fs, token)
        val restantes = TipoVehiculo.entries.mapNotNull { tipo ->
            LimitesReserva.restantesDelPaquete(alumno, tipo, todas)
                ?.let { (it - (pendientes[tipo] ?: 0)).coerceAtLeast(0) }
                ?.let { mapOf("tipo" to tipo.name, "clases" to it) }
        }

        val zona = ZoneId.systemDefault()
        val payload = clases
            .filter { it.estado == EstadoSesion.PROGRAMADA }
            .sortedBy { it.fechaInicio }
            .map { sesion ->
                val inicio = Instant.ofEpochMilli(sesion.fechaInicio).atZone(zona)
                mapOf(
                    // El id remoto es el que sobrevive entre dispositivos; si la
                    // clase aún no se ha subido, se usa el local con prefijo.
                    "id" to (sesion.firebaseId ?: "local-${sesion.id}"),
                    "fecha" to inicio.toLocalDate().toString(),
                    "inicio" to FranjaHoraria.hhmm(inicio.toLocalTime()),
                    "numeroClases" to sesion.numeroClases,
                    "minutosPorClase" to sesion.minutosPorClase,
                    "tipo" to sesion.tipoClase.name
                )
            }

        runCatching {
            fs.collection(COLECCION).document(token)
                .set(
                    mapOf(
                        "proximasClases" to payload,
                        "restantes" to restantes,
                        // La web descuenta sus propias reservas hechas después
                        // de esta marca, que este cálculo todavía no vio.
                        "restantesAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
        }.onFailure { Log.w(TAG, "No se pudieron publicar las clases del alumno", it) }
    }

    /** Igual que [refrescarClases], ubicando al alumno por el token del link. */
    suspend fun refrescarPorToken(token: String) {
        if (token.isBlank()) return
        val alumno = alumnoDao.porTokenAgenda(token) ?: return
        refrescarClases(alumno.id)
    }

    /**
     * Clases por tipo que el alumno pidió desde la web y siguen sin aprobar.
     * Si la consulta falla se asume que no hay: el instructor igual ve el
     * aviso de saldo al aprobar.
     */
    private suspend fun clasesPendientesDeAprobar(
        fs: FirebaseFirestore,
        token: String
    ): Map<TipoVehiculo, Int> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyMap()
        val snap = runCatching {
            fs.collection(ReservaRepository.COLECCION)
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("token", token)
                .get().await()
        }.getOrElse { return emptyMap() }
        return snap.documents
            .mapNotNull { doc ->
                val tipo = runCatching {
                    TipoVehiculo.valueOf(doc.getString("tipoClase") ?: "")
                }.getOrNull() ?: return@mapNotNull null
                tipo to (doc.getLong("numeroClases") ?: 0L).toInt()
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, clases) -> clases.sum() }
    }

    /**
     * Devuelve el link personal del alumno, generando y publicando el acceso
     * si hace falta. Devuelve null si no hay sesión o Firestore no responde:
     * mandar un link que no va a funcionar es peor que avisar del problema.
     */
    suspend fun linkPara(alumno: AlumnoEntity): String? {
        val fs = firestore ?: return null
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null

        val token = alumno.tokenAgenda.ifBlank {
            val nuevo = generarToken()
            // Se guarda primero en local: si la publicación falla, el alumno
            // conserva su token y el siguiente intento reutiliza el mismo (no
            // se le invalida un link que ya le habíamos mandado).
            alumnoDao.actualizar(
                alumno.copy(
                    tokenAgenda = nuevo,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = System.currentTimeMillis()
                )
            )
            nuevo
        }

        val publicado = publicar(fs, uid, token, alumno)
        if (!publicado) return null
        // Que al abrir el link ya vea sus clases agendadas, no solo los cupos.
        refrescarClases(alumno.id)
        return "$BASE?ref=$uid&t=$token"
    }

    /**
     * Sube (o actualiza) el acceso. Se vuelve a llamar cada vez que se manda el
     * link para que los tipos permitidos reflejen las categorías actuales: si
     * el alumno arrancó solo con carro y luego agregó moto, el link no hay que
     * volverlo a mandar.
     */
    private suspend fun publicar(
        fs: FirebaseFirestore,
        uid: String,
        token: String,
        alumno: AlumnoEntity
    ): Boolean = runCatching {
        val datos = mapOf(
            "ownerId" to uid,
            // Solo el nombre de pila: alcanza para saludar y no expone el
            // nombre completo de un menor de edad en un documento legible por
            // quien tenga el link.
            "nombre" to alumno.nombre.trim().substringBefore(' ').take(40),
            "tipos" to tiposPermitidos(alumno).map { it.name },
            "actualizadoAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        fs.collection(COLECCION).document(token).set(datos, SetOptions.merge()).await()
        true
    }.getOrElse {
        Log.w(TAG, "No se pudo publicar el acceso de agenda", it)
        false
    }

    /**
     * Qué puede apartar el alumno, según las categorías que tiene asignadas.
     * Si no tiene ninguna (todavía no se le definió el paquete) se permiten
     * las dos: es preferible que pueda apartar a que el link le quede muerto.
     */
    fun tiposPermitidos(alumno: AlumnoEntity): List<TipoVehiculo> {
        val tipos = buildList {
            if (alumno.categoriaCarro.isNotBlank()) add(TipoVehiculo.CARRO)
            if (alumno.categoriaMoto.isNotBlank()) add(TipoVehiculo.MOTO)
        }
        return tipos.ifEmpty { listOf(TipoVehiculo.CARRO, TipoVehiculo.MOTO) }
    }

    /**
     * Invalida el link de un alumno. El token local se borra y el documento
     * remoto también, así que el link que ya tenga deja de funcionar. Se usa al
     * eliminar al alumno o cuando el instructor quiere cortarle el acceso.
     */
    suspend fun revocar(alumno: AlumnoEntity) {
        val token = alumno.tokenAgenda
        if (token.isBlank()) return
        runCatching { firestore?.collection(COLECCION)?.document(token)?.delete()?.await() }
        alumnoDao.actualizar(
            alumno.copy(
                tokenAgenda = "",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * 160 bits de aleatoriedad en base32 sin caracteres ambiguos. Es lo único
     * que protege el acceso, así que sale de [SecureRandom] y no de Random().
     */
    private fun generarToken(): String {
        val bytes = ByteArray(20)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { ALFABETO[it.toInt() and 0x1F].toString() }
    }

    companion object {
        const val COLECCION = "accesos_agenda"
        private const val BASE = "https://clase-al-volante.web.app/agenda"

        /** Base32 de Crockford: sin I, L, O ni U, para que nadie lea mal un token. */
        private const val ALFABETO = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    }
}
