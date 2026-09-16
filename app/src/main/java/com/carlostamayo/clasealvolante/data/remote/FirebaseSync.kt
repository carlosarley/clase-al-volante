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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Capa de acceso a Firebase Firestore.
 *
 * Cada colección es plana (no se anida por uid) pero todas las queries y las
 * reglas filtran por `ownerId == request.auth.uid`, así que cada instructor solo
 * ve su propia data aunque varios usen el mismo proyecto.
 *
 * Las fotos no se suben todavía — eso llega cuando integremos Drive.
 *
 * Acepta los DAOs locales para poder hacer la traducción de FK:
 *   `alumnoId` (Long local) ↔ `alumnoFirebaseId` (String, el doc id en Firestore).
 */
private const val TAG = "FirebaseSync"

class FirebaseSync(
    private val firestore: FirebaseFirestore,
    private val alumnoDao: AlumnoDao,
    private val vehiculoDao: VehiculoDao,
    private val sesionDao: SesionDao,
    private val pagoDao: PagoDao,
    private val registroFotoDao: RegistroFotoDao,
    private val cotizacionDao: CotizacionDao,
    private val claseTeoriaDao: ClaseTeoriaDao
) {

    private fun uidActual(): String =
        FirebaseAuth.getInstance().currentUser?.uid
            ?: error("Sin usuario autenticado.")

    // -----------------------------------------------------------------
    // SUBIDA (push). Cada upsert acepta la entidad local y devuelve el id
    // del documento en Firestore (para guardar como firebaseId localmente).
    // -----------------------------------------------------------------

    suspend fun upsertAlumno(alumno: AlumnoEntity): String {
        val uid = uidActual()
        val col = firestore.collection("alumnos")
        val ref = alumno.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "nombre" to alumno.nombre,
            "telefono" to alumno.telefono,
            "direccion" to alumno.direccion,
            "profesion" to alumno.profesion,
            "notas" to alumno.notas,
            "clasesPreviasCarro" to alumno.clasesPreviasCarro,
            "clasesPreviasMoto" to alumno.clasesPreviasMoto,
            "clasesAsignadasCarro" to alumno.clasesAsignadasCarro,
            "clasesAsignadasMoto" to alumno.clasesAsignadasMoto,
            "valorPaquete" to alumno.valorPaquete,
            "terminado" to alumno.terminado,
            "tipo" to alumno.tipo.name,
            "categoriaCarro" to alumno.categoriaCarro,
            "categoriaMoto" to alumno.categoriaMoto,
            "modalidad" to alumno.modalidad.name,
            "etapas" to alumno.etapas,
            "etapasFechas" to alumno.etapasFechas,
            "terminadoAt" to alumno.terminadoAt,
            "createdAt" to alumno.createdAt,
            // Viaja para que el link de agenda siga sirviendo si el instructor
            // cambia de dispositivo (celular ↔ tablet).
            "tokenAgenda" to alumno.tokenAgenda,
            "updatedAt" to alumno.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun upsertVehiculo(vehiculo: VehiculoEntity): String {
        val uid = uidActual()
        val col = firestore.collection("vehiculos")
        val ref = vehiculo.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "tipo" to vehiculo.tipo.name,
            "placa" to vehiculo.placa,
            "updatedAt" to vehiculo.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun upsertSesion(sesion: SesionEntity): String {
        val uid = uidActual()
        // Resolvemos los firebaseIds de las FK antes de subir.
        val alumnoFbId = alumnoDao.porIdOnce(sesion.alumnoId)?.firebaseId
            ?: error("El alumno ${sesion.alumnoId} aún no se ha subido.")
        val vehiculoFbId = sesion.vehiculoId?.let { vehiculoDao.porId(it)?.firebaseId }

        val col = firestore.collection("sesiones")
        val ref = sesion.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "alumnoFirebaseId" to alumnoFbId,
            "vehiculoFirebaseId" to vehiculoFbId,
            "fechaInicio" to sesion.fechaInicio,
            "numeroClases" to sesion.numeroClases,
            "ciudad" to sesion.ciudad,
            "tipoClase" to sesion.tipoClase.name,
            "estado" to sesion.estado.name,
            "tieneEvidencia" to (sesion.fotoEvidenciaPath != null),
            "fotoEvidenciaDriveId" to sesion.fotoEvidenciaDriveId,
            "updatedAt" to sesion.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun upsertPago(pago: PagoEntity): String {
        val uid = uidActual()
        val alumnoFbId = alumnoDao.porIdOnce(pago.alumnoId)?.firebaseId
            ?: error("El alumno ${pago.alumnoId} aún no se ha subido.")

        val col = firestore.collection("pagos")
        val ref = pago.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "alumnoFirebaseId" to alumnoFbId,
            "monto" to pago.monto,
            "fecha" to pago.fecha,
            "concepto" to pago.concepto,
            "metodo" to pago.metodo.name,
            "updatedAt" to pago.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun upsertRegistroFoto(foto: RegistroFotoEntity): String {
        val uid = uidActual()
        val alumnoFbId = alumnoDao.porIdOnce(foto.alumnoId)?.firebaseId
            ?: error("El alumno ${foto.alumnoId} aún no se ha subido.")

        val col = firestore.collection("registros_fotos")
        val ref = foto.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "alumnoFirebaseId" to alumnoFbId,
            "slot" to foto.slot,
            "tienePath" to foto.path.isNotBlank(),
            "driveFileId" to foto.driveFileId,
            "tipoMedio" to foto.tipoMedio.name,
            "createdAt" to foto.createdAt,
            "updatedAt" to foto.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun upsertClaseTeoria(clase: ClaseTeoriaEntity): String {
        val uid = uidActual()
        val alumnoFbId = alumnoDao.porIdOnce(clase.alumnoId)?.firebaseId
            ?: error("El alumno ${clase.alumnoId} aún no se ha subido.")
        val col = firestore.collection("clases_teoria")
        val ref = clase.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "alumnoFirebaseId" to alumnoFbId,
            "tipo" to clase.tipo.name,
            "fase" to clase.fase.name,
            "numeroClase" to clase.numeroClase,
            "numeroModulo" to clase.numeroModulo,
            "fecha" to clase.fecha,
            "updatedAt" to clase.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    /**
     * Borra la sesión en Firestore. Sin esto, la próxima bajada vuelve a
     * insertar localmente la sesión cancelada que el usuario acaba de
     * eliminar (el pull no sabe que se borró si el doc remoto sigue ahí).
     */
    suspend fun eliminarSesion(sesionFirebaseId: String) {
        runCatching {
            firestore.collection("sesiones").document(sesionFirebaseId).delete().await()
        }
    }

    /** Borra un pago en Firestore. Análogo a [eliminarSesion]. */
    suspend fun eliminarPago(pagoFirebaseId: String) {
        runCatching {
            firestore.collection("pagos").document(pagoFirebaseId).delete().await()
        }
    }

    /**
     * Borra el vehículo en Firestore. Antes nulifica `vehiculoFirebaseId` en
     * las sesiones que lo referencian, para que la próxima bajada no las
     * recree apuntando a un doc inexistente.
     */
    suspend fun eliminarVehiculo(vehiculoFirebaseId: String) {
        runCatching {
            val snap = firestore.collection("sesiones")
                .whereEqualTo("vehiculoFirebaseId", vehiculoFirebaseId)
                .get().await()
            snap.documents.forEach {
                it.reference.update("vehiculoFirebaseId", null).await()
            }
        }
        runCatching {
            firestore.collection("vehiculos").document(vehiculoFirebaseId).delete().await()
        }
    }

    /**
     * Borra el alumno y todos sus documentos relacionados (sesiones, pagos y
     * registros) que apunten al mismo firebaseId. Esto evita "fantasmas" en
     * la próxima descarga (el pull no debe recrear datos huérfanos en local).
     */
    suspend fun eliminarAlumnoCascada(alumnoFirebaseId: String) {
        listOf("sesiones", "pagos", "registros_fotos", "clases_teoria").forEach { col ->
            runCatching {
                val snap = firestore.collection(col)
                    .whereEqualTo("alumnoFirebaseId", alumnoFirebaseId)
                    .get().await()
                snap.documents.forEach { it.reference.delete().await() }
            }
        }
        runCatching {
            firestore.collection("alumnos").document(alumnoFirebaseId).delete().await()
        }
    }

    /**
     * Borra TODO el contenido del usuario en Firestore (alumnos, vehículos,
     * sesiones, pagos, registros, cotizaciones). Se llama al eliminar la
     * cuenta — requisito de Play Store. No toca Drive: esos archivos viven en
     * el Drive del propio usuario y los puede borrar él si quiere.
     */
    suspend fun eliminarTodoDelUsuario(uid: String) {
        val colecciones = listOf(
            "alumnos", "vehiculos", "sesiones", "pagos",
            "registros_fotos", "cotizaciones", "clases_teoria",
            "configuraciones", "configuraciones_publicas"
        )
        val fallidas = mutableListOf<String>()
        colecciones.forEach { col ->
            runCatching {
                if (col.startsWith("configuraciones")) {
                    // Estas colecciones usan el uid como ID del documento.
                    firestore.collection(col).document(uid).delete().await()
                } else {
                    val snap = firestore.collection(col)
                        .whereEqualTo("ownerId", uid).get().await()
                    snap.documents.forEach { it.reference.delete().await() }
                }
            }.onFailure {
                Log.e(TAG, "Fallo limpiando $col", it)
                fallidas += col
            }
        }
        // Si algo no se pudo borrar, propagamos el error: el llamador NO debe
        // borrar el usuario de Auth todavía, o quedarían datos huérfanos que
        // ninguna cuenta podría eliminar después.
        if (fallidas.isNotEmpty()) {
            error("No se pudieron borrar: ${fallidas.joinToString()}")
        }
    }

    suspend fun upsertCotizacion(cot: CotizacionImagenEntity): String {
        val uid = uidActual()
        val col = firestore.collection("cotizaciones")
        val ref = cot.firebaseId?.let { col.document(it) } ?: col.document()
        val data = mapOf(
            "ownerId" to uid,
            "titulo" to cot.titulo,
            "tienePath" to cot.path.isNotBlank(),
            "driveFileId" to cot.driveFileId,
            "createdAt" to cot.createdAt,
            "updatedAt" to cot.updatedAt
        )
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    // -----------------------------------------------------------------
    // BAJADA (pull). Trae todo lo del usuario de Firestore y lo persiste
    // en Room. Idempotente: si el doc ya existe localmente lo actualiza.
    // El orden importa: alumnos y vehículos primero para poder resolver FK.
    // -----------------------------------------------------------------

    suspend fun bajarTodo() {
        val uid = uidActual()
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
                ciudad = doc.getString("ciudad") ?: "Bogotá",
                tipoClase = runCatching { TipoVehiculo.valueOf(tipoClaseTxt) }
                    .getOrDefault(TipoVehiculo.CARRO),
                estado = runCatching { EstadoSesion.valueOf(estadoTxt) }
                    .getOrDefault(EstadoSesion.PROGRAMADA),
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
