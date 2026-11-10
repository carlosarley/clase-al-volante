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

/** Colecciones con un solo documento por instructor, cuyo ID es su uid. */
private val COLECCIONES_POR_UID = setOf(
    "configuraciones", "configuraciones_publicas", "disponibilidad_publica"
)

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
            "cedula" to alumno.cedula,
            "fechaExpedicion" to alumno.fechaExpedicion,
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
            "minutosPorClase" to sesion.minutosPorClase,
            "ciudad" to sesion.ciudad,
            "tipoClase" to sesion.tipoClase.name,
            "estado" to sesion.estado.name,
            "motivoCancelacion" to sesion.motivoCancelacion,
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
        val fallidas = mutableListOf<String>()

        // Los links personales de reserva usan el token como ID y la colección
        // no se puede listar: se borran uno por uno con los tokens locales.
        // Se leen antes de borrar porque las reglas rechazan borrar un doc que
        // no existe (resource es null).
        runCatching {
            alumnoDao.todosLosAlumnosOnce()
                .map { it.tokenAgenda }
                .filter { it.isNotBlank() }
                .forEach { token ->
                    val ref = firestore.collection("accesos_agenda").document(token)
                    if (ref.get().await().exists()) ref.delete().await()
                }
        }.onFailure {
            Log.e(TAG, "Fallo limpiando accesos_agenda", it)
            fallidas += "accesos_agenda"
        }

        val colecciones = listOf(
            "alumnos", "vehiculos", "sesiones", "pagos",
            "registros_fotos", "cotizaciones", "clases_teoria",
            // Lo que mandan los alumnos desde la web (nombres, teléfonos).
            "alumnos_pendientes", "solicitudes_clase", "cancelaciones_clase",
            "configuraciones", "configuraciones_publicas", "disponibilidad_publica",
            // Tu código de invitación. Los `referidos` se quedan: van por el
            // correo cifrado y así borrar y volver a entrar no cuenta doble.
            "codigos_referido"
        )
        colecciones.forEach { col ->
            runCatching {
                if (col in COLECCIONES_POR_UID) {
                    // Estas colecciones usan el uid como ID del documento.
                    val ref = firestore.collection(col).document(uid)
                    if (ref.get().await().exists()) ref.delete().await()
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
    // BAJADA (pull): ver [DescargaFirebase].
    // -----------------------------------------------------------------

    private val descarga = DescargaFirebase(
        firestore, alumnoDao, vehiculoDao, sesionDao, pagoDao,
        registroFotoDao, cotizacionDao, claseTeoriaDao
    )

    suspend fun bajarTodo() = descarga.bajarTodo(uidActual())
}
