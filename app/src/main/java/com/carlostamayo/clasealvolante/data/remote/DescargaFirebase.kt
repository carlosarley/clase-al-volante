package com.carlostamayo.clasealvolante.data.remote

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.ClaseTeoriaDao
import com.carlostamayo.clasealvolante.data.local.dao.CotizacionDao
import com.carlostamayo.clasealvolante.data.local.dao.PagoDao
import com.carlostamayo.clasealvolante.data.local.dao.RegistroFotoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.CotizacionImagenEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.MetodoPago
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.RegistroFotoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoMedio
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

private const val TAG = "FirebaseSync"

/**
 * Bajada (pull) de Firestore a Room. Trae todo lo del usuario y lo persiste
 * localmente; idempotente: si el doc ya existe localmente lo actualiza.
 * Separada de [FirebaseSync] (que sube) para que cada lado quepa en la cabeza.
 */
internal class DescargaFirebase(
    private val firestore: FirebaseFirestore,
    private val alumnoDao: AlumnoDao,
    private val vehiculoDao: VehiculoDao,
    private val sesionDao: SesionDao,
    private val pagoDao: PagoDao,
    private val registroFotoDao: RegistroFotoDao,
    private val cotizacionDao: CotizacionDao,
    private val claseTeoriaDao: ClaseTeoriaDao
) {
    // -----------------------------------------------------------------
    // BAJADA (pull). Trae todo lo del usuario de Firestore y lo persiste
    // en Room. Idempotente: si el doc ya existe localmente lo actualiza.
    // El orden importa: alumnos y vehículos primero para poder resolver FK.
    // -----------------------------------------------------------------

    suspend fun bajarTodo(uid: String) {
        // Cada bajada es independiente. Si una falla (regla mal puesta, red,
        // etc.) el resto sigue funcionando y se loggea el problema.
        runCatching { bajarAlumnos(uid) }.onFailure { Log.e(TAG, "Fallo bajar alumnos", it) }
        runCatching { bajarVehiculos(uid) }.onFailure { Log.e(TAG, "Fallo bajar vehiculos", it) }
        runCatching { bajarSesiones(uid) }.onFailure { Log.e(TAG, "Fallo bajar sesiones", it) }
        runCatching { bajarPagos(uid) }.onFailure { Log.e(TAG, "Fallo bajar pagos", it) }
        runCatching { bajarRegistrosFotos(uid) }.onFailure { Log.e(TAG, "Fallo bajar registros", it) }
        runCatching { bajarCotizaciones(uid) }.onFailure { Log.e(TAG, "Fallo bajar cotizaciones", it) }
        runCatching { bajarClasesTeoria(uid) }.onFailure { Log.e(TAG, "Fallo bajar clases_teoria", it) }
    }

    /**
     * `NOT IN (:firebaseIds)` con lista vacía es SQL inválido en Room. Pasamos
     * un sentinel imposible de coincidir con un docId real para forzar el
     * borrado de TODAS las filas con firebaseId cuando el snapshot está vacío
     * (caso "el usuario borró todos sus X en el otro dispositivo").
     */
    private fun ids(snap: com.google.firebase.firestore.QuerySnapshot): List<String> =
        snap.documents.map { it.id }.ifEmpty { listOf("__sin_remoto__") }

    private suspend fun bajarAlumnos(uid: String) {
        val snap = firestore.collection("alumnos")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val previa = alumnoDao.porFirebaseId(doc.id)
            // Helpers locales: si el campo está presente en el doc remoto se
            // toma el valor remoto; si NO está, se conserva el valor de la
            // fila local (previa). Esto evita que un pull desde un doc viejo
            // (creado por una versión que no subía modalidad/etapas/notas/etc.)
            // sobrescriba cambios locales con defaults — síntoma típico de
            // "marqué refuerzo / completé teoría y la otra tablet no lo refleja".
            fun str(field: String, fallback: String): String =
                if (doc.contains(field)) doc.getString(field) ?: fallback else fallback
            fun int(field: String, fallback: Int): Int =
                if (doc.contains(field)) (doc.getLong(field) ?: fallback.toLong()).toInt() else fallback
            fun bool(field: String, fallback: Boolean): Boolean =
                if (doc.contains(field)) doc.getBoolean(field) ?: fallback else fallback
            fun longOrNull(field: String, fallback: Long?): Long? =
                if (doc.contains(field)) doc.getLong(field) else fallback

            val tipoTxt = str("tipo", previa?.tipo?.name ?: TipoPersona.ALUMNO.name)
            val modalidadTxt = str("modalidad", previa?.modalidad?.name ?: ModalidadAlumno.NORMAL.name)

            val entidad = AlumnoEntity(
                id = previa?.id ?: 0,
                nombre = str("nombre", previa?.nombre ?: ""),
                telefono = str("telefono", previa?.telefono ?: ""),
                direccion = str("direccion", previa?.direccion ?: ""),
                profesion = str("profesion", previa?.profesion ?: ""),
                cedula = str("cedula", previa?.cedula ?: ""),
                fechaExpedicion = str("fechaExpedicion", previa?.fechaExpedicion ?: ""),
                notas = str("notas", previa?.notas ?: ""),
                clasesPreviasCarro = int("clasesPreviasCarro", previa?.clasesPreviasCarro ?: 0),
                clasesPreviasMoto = int("clasesPreviasMoto", previa?.clasesPreviasMoto ?: 0),
                clasesAsignadasCarro = int("clasesAsignadasCarro", previa?.clasesAsignadasCarro ?: 0),
                clasesAsignadasMoto = int("clasesAsignadasMoto", previa?.clasesAsignadasMoto ?: 0),
                valorPaquete = longOrNull("valorPaquete", previa?.valorPaquete) ?: 0L,
                terminado = bool("terminado", previa?.terminado ?: false),
                tipo = runCatching { TipoPersona.valueOf(tipoTxt) }
                    .getOrDefault(TipoPersona.ALUMNO),
                // Categorías: nuevo formato (`categoriaCarro`/`categoriaMoto`),
                // legacy (`categoria` único) o ausente. Si está ausente se
                // mantiene el valor local para no perder la categoría guardada.
                categoriaCarro = when {
                    doc.contains("categoriaCarro") -> doc.getString("categoriaCarro") ?: ""
                    doc.contains("categoria") -> doc.getString("categoria")
                        ?.takeIf { it.isNotBlank() && !it.startsWith("A", ignoreCase = true) }
                        ?: (previa?.categoriaCarro ?: "")
                    else -> previa?.categoriaCarro ?: ""
                },
                categoriaMoto = when {
                    doc.contains("categoriaMoto") -> doc.getString("categoriaMoto") ?: ""
                    doc.contains("categoria") -> doc.getString("categoria")
                        ?.takeIf { it.startsWith("A", ignoreCase = true) }
                        ?: (previa?.categoriaMoto ?: "")
                    else -> previa?.categoriaMoto ?: ""
                },
                modalidad = runCatching { ModalidadAlumno.valueOf(modalidadTxt) }
                    .getOrDefault(ModalidadAlumno.NORMAL),
                etapas = int("etapas", previa?.etapas ?: 0),
                etapasFechas = str("etapasFechas", previa?.etapasFechas ?: ""),
                terminadoAt = longOrNull("terminadoAt", previa?.terminadoAt),
                createdAt = longOrNull("createdAt", previa?.createdAt) ?: 0L,
                tokenAgenda = str("tokenAgenda", previa?.tokenAgenda ?: ""),
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = longOrNull("updatedAt", previa?.updatedAt)
                    ?: System.currentTimeMillis()
            )
            if (previa == null) alumnoDao.insertar(entidad)
            else alumnoDao.actualizar(entidad)
        }
        alumnoDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarVehiculos(uid: String) {
        val snap = firestore.collection("vehiculos")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val previa = vehiculoDao.porFirebaseId(doc.id)
            val tipoTxt = doc.getString("tipo") ?: TipoVehiculo.CARRO.name
            val entidad = VehiculoEntity(
                id = previa?.id ?: 0,
                tipo = runCatching { TipoVehiculo.valueOf(tipoTxt) }.getOrDefault(TipoVehiculo.CARRO),
                placa = doc.getString("placa") ?: "",
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            if (previa == null) vehiculoDao.insertar(entidad)
            else vehiculoDao.actualizar(entidad)
        }
        vehiculoDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarSesiones(uid: String) {
        val snap = firestore.collection("sesiones")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val alumnoFbId = doc.getString("alumnoFirebaseId") ?: return@forEach
            val alumno = alumnoDao.porFirebaseId(alumnoFbId) ?: return@forEach
            val vehiculoFbId = doc.getString("vehiculoFirebaseId")
            val vehiculo = vehiculoFbId?.let { vehiculoDao.porFirebaseId(it) }

            val previa = sesionDao.porFirebaseId(doc.id)
            // Si la fila local tiene cambios sin subir (p.ej. el usuario acaba
            // de cerrar la clase con evidencia → estado=TOMADA), no la pisamos
            // con la copia remota que todavía puede estar en PROGRAMADA. Antes
            // esto revertía la clase y hacía que el contador "no contara" la
            // clase recién marcada.
            val remoteUpdatedAt = doc.getLong("updatedAt") ?: 0L
            if (previa != null &&
                previa.syncStatus != SyncStatus.SYNCED &&
                previa.updatedAt >= remoteUpdatedAt
            ) {
                return@forEach
            }
            val estadoTxt = doc.getString("estado") ?: EstadoSesion.PROGRAMADA.name
            val tipoClaseTxt = doc.getString("tipoClase") ?: TipoVehiculo.CARRO.name
            val entidad = SesionEntity(
                id = previa?.id ?: 0,
                alumnoId = alumno.id,
                vehiculoId = vehiculo?.id,
                fechaInicio = doc.getLong("fechaInicio") ?: 0L,
                numeroClases = (doc.getLong("numeroClases") ?: 1L).toInt(),
                // Las sesiones subidas antes de que la duración fuera
                // configurable no traen el campo: todas eran de 45 minutos.
                minutosPorClase = (doc.getLong("minutosPorClase")
                    ?: HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO.toLong()).toInt(),
                ciudad = doc.getString("ciudad") ?: "Bogotá",
                tipoClase = runCatching { TipoVehiculo.valueOf(tipoClaseTxt) }
                    .getOrDefault(TipoVehiculo.CARRO),
                estado = runCatching { EstadoSesion.valueOf(estadoTxt) }
                    .getOrDefault(EstadoSesion.PROGRAMADA),
                motivoCancelacion = (doc.getString("motivoCancelacion") ?: "").take(200),
                // La ruta local solo existe en el dispositivo donde se tomó
                // la foto; la del otro lado se descarga después de Drive.
                fotoEvidenciaPath = previa?.fotoEvidenciaPath,
                fotoEvidenciaUrl = null,
                fotoEvidenciaDriveId = doc.getString("fotoEvidenciaDriveId")
                    ?: previa?.fotoEvidenciaDriveId,
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            sesionDao.upsert(entidad)
        }
        sesionDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarPagos(uid: String) {
        val snap = firestore.collection("pagos")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val alumnoFbId = doc.getString("alumnoFirebaseId") ?: return@forEach
            val alumno = alumnoDao.porFirebaseId(alumnoFbId) ?: return@forEach
            val previa = pagoDao.porFirebaseId(doc.id)
            val metodoTxt = doc.getString("metodo") ?: MetodoPago.EFECTIVO.name
            val entidad = PagoEntity(
                id = previa?.id ?: 0,
                alumnoId = alumno.id,
                monto = doc.getLong("monto") ?: 0L,
                fecha = doc.getLong("fecha") ?: 0L,
                concepto = doc.getString("concepto") ?: "",
                metodo = runCatching { MetodoPago.valueOf(metodoTxt) }
                    .getOrDefault(MetodoPago.EFECTIVO),
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            pagoDao.upsert(entidad)
        }
        pagoDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarRegistrosFotos(uid: String) {
        val snap = firestore.collection("registros_fotos")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val alumnoFbId = doc.getString("alumnoFirebaseId") ?: return@forEach
            val alumno = alumnoDao.porFirebaseId(alumnoFbId) ?: return@forEach
            val previa = registroFotoDao.porFirebaseId(doc.id)
            val tipoMedioTxt = doc.getString("tipoMedio") ?: TipoMedio.FOTO.name
            val entidad = RegistroFotoEntity(
                id = previa?.id ?: 0,
                alumnoId = alumno.id,
                slot = (doc.getLong("slot") ?: 0L).toInt(),
                path = previa?.path ?: "",
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                driveFileId = doc.getString("driveFileId") ?: previa?.driveFileId,
                tipoMedio = runCatching { TipoMedio.valueOf(tipoMedioTxt) }
                    .getOrDefault(TipoMedio.FOTO),
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            registroFotoDao.upsert(entidad)
        }
        registroFotoDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarCotizaciones(uid: String) {
        val snap = firestore.collection("cotizaciones")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val previa = cotizacionDao.porFirebaseId(doc.id)
            val entidad = CotizacionImagenEntity(
                id = previa?.id ?: 0,
                titulo = doc.getString("titulo") ?: "",
                path = previa?.path ?: "",
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                driveFileId = doc.getString("driveFileId") ?: previa?.driveFileId,
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            if (previa == null) cotizacionDao.insertar(entidad)
            else cotizacionDao.actualizar(entidad)
        }
        cotizacionDao.eliminarFantasmasExcepto(ids(snap))
    }

    private suspend fun bajarClasesTeoria(uid: String) {
        val snap = firestore.collection("clases_teoria")
            .whereEqualTo("ownerId", uid).get().await()
        snap.documents.forEach { doc ->
            val alumnoFbId = doc.getString("alumnoFirebaseId") ?: return@forEach
            val alumno = alumnoDao.porFirebaseId(alumnoFbId) ?: return@forEach
            val previa = claseTeoriaDao.porFirebaseId(doc.id)
            val tipoTxt = doc.getString("tipo") ?: TipoVehiculo.CARRO.name
            val faseTxt = doc.getString("fase") ?: FaseTeoria.TEORIA.name
            val entidad = ClaseTeoriaEntity(
                id = previa?.id ?: 0,
                alumnoId = alumno.id,
                tipo = runCatching { TipoVehiculo.valueOf(tipoTxt) }
                    .getOrDefault(TipoVehiculo.CARRO),
                fase = runCatching { FaseTeoria.valueOf(faseTxt) }
                    .getOrDefault(FaseTeoria.TEORIA),
                numeroClase = (doc.getLong("numeroClase") ?: 1L).toInt(),
                // Docs viejos guardaban el módulo como número; los nuevos son
                // texto libre. `toString()` cubre ambos casos.
                numeroModulo = doc.get("numeroModulo")?.toString() ?: "",
                fecha = doc.getLong("fecha") ?: System.currentTimeMillis(),
                firebaseId = doc.id,
                syncStatus = SyncStatus.SYNCED,
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
            if (previa == null) claseTeoriaDao.insertar(entidad)
            else claseTeoriaDao.actualizar(entidad)
        }
        claseTeoriaDao.eliminarFantasmasExcepto(ids(snap))
    }
}
