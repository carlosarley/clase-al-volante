package com.carlostamayo.clasealvolante.data.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carlostamayo.clasealvolante.ClaseAlVolanteApp
import com.carlostamayo.clasealvolante.data.remote.DriveSync
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.google.firebase.auth.FirebaseAuth
import java.io.File

private const val TAG = "SyncWorker"

/**
 * Ciclo completo de sincronización con Firestore.
 *
 * 1. SUBE: alumnos → vehículos → sesiones → pagos → registros → cotizaciones.
 *    El orden importa porque sesiones/pagos/registros referencian el
 *    firebaseId del alumno (y de vehículo en el caso de sesiones).
 * 2. BAJA: trae todos los documentos del usuario y los mete en Room.
 *
 * Las fotos siguen siendo locales (eso llega cuando integremos Drive).
 *
 * Si no hay Firebase configurado o no hay usuario autenticado, no hace nada.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ClaseAlVolanteApp).container
        val firebase: FirebaseSync = container.firebaseSync
            ?: run { Log.w(TAG, "Firebase no configurado, salgo."); return Result.success() }
        val drive: DriveSync = container.driveSync
        val db = container.database

        if (FirebaseAuth.getInstance().currentUser == null) {
            Log.w(TAG, "Sin usuario autenticado en Firebase, salgo.")
            return Result.success()
        }
        val driveOk = drive.disponible()
        Log.i(TAG, "===== Sync arrancado. driveOk=$driveOk =====")

        return try {
            // -------- PASO 1: subir fotos pendientes a Drive --------
            // Funciona aunque el row ya esté SYNCED en Firestore: detecta
            // path local + driveFileId null y sube. Después lo marca como
            // pendiente para que el push de Firestore actualice el doc con
            // el driveFileId nuevo.
            if (driveOk) {
                val pendSesiones = db.sesionDao().pendientesDeDrive()
                Log.d(TAG, "Fotos de evidencia por subir a Drive: ${pendSesiones.size}")
                pendSesiones.forEach { s ->
                    val archivo = File(s.fotoEvidenciaPath!!)
                    if (!archivo.exists()) {
                        Log.w(TAG, "Archivo evidencia no existe: ${s.fotoEvidenciaPath}")
                        return@forEach
                    }
                    try {
                        val driveId = drive.subir(
                            DriveSync.Carpeta.EVIDENCIA,
                            archivo,
                            "evidencia_${s.id}_${s.fechaInicio}.jpg"
                        )
                        db.sesionDao().upsert(
                            s.copy(
                                fotoEvidenciaDriveId = driveId,
                                syncStatus = SyncStatus.PENDING_UPLOAD,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Fallo subiendo evidencia sesion ${s.id}", e)
                    }
                }

                val pendRegs = db.registroFotoDao().pendientesDeDrive()
                Log.d(TAG, "Medios de registro por subir a Drive: ${pendRegs.size}")
                pendRegs.forEach { f ->
                    val archivo = File(f.path)
                    if (!archivo.exists()) {
                        Log.w(TAG, "Archivo registro no existe: ${f.path}")
                        return@forEach
                    }
                    try {
                        val esVideo = f.tipoMedio.name == "VIDEO"
                        // Extensión y MIME explícitos: sin esto, Drive marcaba
                        // los .mp4 como image/jpeg y no los reproducía aunque
                        // los bytes estuvieran bien.
                        val ext = archivo.extension.ifBlank { if (esVideo) "mp4" else "jpg" }
                        val mime = if (esVideo) "video/mp4" else "image/jpeg"
                        val driveId = drive.subir(
                            DriveSync.Carpeta.REGISTROS,
                            archivo,
                            "alumno_${f.alumnoId}_slot${f.slot}.$ext",
                            mimeType = mime
                        )
                        db.registroFotoDao().upsert(
                            f.copy(
                                driveFileId = driveId,
                                syncStatus = SyncStatus.PENDING_UPLOAD,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Fallo subiendo registro ${f.id}", e)
                    }
                }

                val pendCots = db.cotizacionDao().pendientesDeDrive()
                Log.d(TAG, "Cotizaciones por subir a Drive: ${pendCots.size}")
                pendCots.forEach { c ->
                    val archivo = File(c.path)
                    if (!archivo.exists()) {
                        Log.w(TAG, "Archivo cotizacion no existe: ${c.path}")
                        return@forEach
                    }
                    try {
                        val nombreSeguro = c.titulo.ifBlank { "cotizacion_${c.id}" }
                            .replace(Regex("[^A-Za-z0-9 _-]"), "_")
                        val driveId = drive.subir(
                            DriveSync.Carpeta.COTIZACIONES,
                            archivo,
                            "$nombreSeguro.jpg"
                        )
                        db.cotizacionDao().actualizar(
                            c.copy(
                                driveFileId = driveId,
                                syncStatus = SyncStatus.PENDING_UPLOAD,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Fallo subiendo cotizacion ${c.id}", e)
                    }
                }
            }

            // -------- PASO 2: push de datos a Firestore --------
            // Cada colección con su propio try/catch así un PERMISSION_DENIED
            // en una no rompe el sync entero ni impide la descarga.
            db.alumnoDao().pendientesDeSync().forEach { a ->
                try {
                    val fbId = firebase.upsertAlumno(a)
                    db.alumnoDao().actualizar(
                        a.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo alumno ${a.id}", e)
                }
            }

            db.vehiculoDao().pendientesDeSync().forEach { v ->
                try {
                    val fbId = firebase.upsertVehiculo(v)
                    db.vehiculoDao().actualizar(
                        v.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo vehiculo ${v.id}", e)
                }
            }

            db.sesionDao().pendientesDeSync().forEach { s ->
                try {
                    val fbId = firebase.upsertSesion(s)
                    db.sesionDao().upsert(
                        s.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo sesion ${s.id}", e)
                }
            }

            db.pagoDao().pendientesDeSync().forEach { p ->
                try {
                    val fbId = firebase.upsertPago(p)
                    db.pagoDao().upsert(
                        p.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo pago ${p.id}", e)
                }
            }

            db.registroFotoDao().pendientesDeSync().forEach { f ->
                try {
                    val fbId = firebase.upsertRegistroFoto(f)
                    db.registroFotoDao().upsert(
                        f.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo registro ${f.id}", e)
                }
            }

            db.cotizacionDao().pendientesDeSync().forEach { c ->
                try {
                    val fbId = firebase.upsertCotizacion(c)
                    db.cotizacionDao().actualizar(
                        c.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo cotizacion ${c.id}", e)
                }
            }

            db.claseTeoriaDao().pendientesDeSync().forEach { c ->
                try {
                    val fbId = firebase.upsertClaseTeoria(c)
                    db.claseTeoriaDao().actualizar(
                        c.copy(firebaseId = fbId, syncStatus = SyncStatus.SYNCED)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo subiendo clase_teoria ${c.id}", e)
                }
            }

            // -------- PASO 3: pull de Firestore --------
            firebase.bajarTodo()

            // -------- PASO 3b: horario y días congelados --------
            // Si la app se reinstaló o es otro celular, baja la copia de la
            // nube; si hubo cambios sin red, los sube. La disponibilidad se
            // republica en el paso 5 con lo que quede.
            container.agendaEnLaNube.sincronizar()

            // -------- PASO 3c: mensajes, enlaces y demás preferencias --------
            // Mismo criterio: en un celular nuevo baja lo de la nube; si no,
            // sube lo que haya cambiado aquí.
            container.preferenciasEnLaNube.sincronizar()

            // -------- PASO 4: descargar fotos faltantes desde Drive --------
            if (driveOk) {
                descargarFotosFaltantes(applicationContext, drive, db)
                // Migración única: corrige el MIME en Drive de los videos que
                // versiones previas subieron como image/jpeg. Se corre después
                // del pull para tener la lista completa de registros.
                fixVideoMimeUnaVez(applicationContext, drive, db)
            }

            // -------- PASO 5: republicar la disponibilidad de la web --------
            // Hace falta aunque no haya cambiado la agenda: la ventana que ve
            // el alumno son los próximos 14 días y corre un día cada día.
            runCatching { container.disponibilidadRepository.publicar() }
                .onFailure { Log.w(TAG, "No se pudo republicar la disponibilidad", it) }

            Log.i(TAG, "===== Sync terminado OK =====")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Sync falló, voy a reintentar.", e)
            Result.retry()
        }
    }

    /**
     * Recorre los registros de tipo VIDEO que ya tienen `driveFileId` y, si la
     * migración no ha corrido en esta instalación, parchea su mimeType en
     * Drive a `video/mp4`. Marca la migración como hecha aunque alguna falle:
     * los reintentos no aportan (un PATCH idempotente cuesta igual que uno
     * fresco) y el botón "Sincronizar ahora" no vale la pena bloquearlo por
     * un caso edge.
     */
    private suspend fun fixVideoMimeUnaVez(
        ctx: Context,
        drive: DriveSync,
        db: com.carlostamayo.clasealvolante.data.local.AppDatabase
    ) {
        val prefs = ctx.getSharedPreferences("clase_al_volante_sync", Context.MODE_PRIVATE)
        if (prefs.getBoolean(PREF_MIME_FIX_V1, false)) return

        val videos = db.registroFotoDao().conDriveFile()
            .filter { it.tipoMedio.name == "VIDEO" && !it.driveFileId.isNullOrBlank() }
        Log.i(TAG, "Migración MIME videos: ${videos.size} a corregir.")
        videos.forEach { v ->
            try {
                drive.actualizarMimeType(v.driveFileId!!, "video/mp4")
            } catch (e: Exception) {
                Log.e(TAG, "Fallo patcheando MIME video ${v.id}", e)
            }
        }
        prefs.edit().putBoolean(PREF_MIME_FIX_V1, true).apply()
    }

    private suspend fun descargarFotosFaltantes(
        ctx: Context,
        drive: DriveSync,
        db: com.carlostamayo.clasealvolante.data.local.AppDatabase
    ) {
        // Las de alumnos que terminaron hace más de un mes se borraron a
        // propósito para liberar espacio: su copia vive solo en Drive.
        val terminadosViejos = db.alumnoDao().idsTerminadosAntes(
            com.carlostamayo.clasealvolante.data.repository.AlumnoRepository.limiteFotosTerminados()
        ).toSet()
        db.sesionDao().conDriveFile().forEach { s ->
            if (s.alumnoId in terminadosViejos) return@forEach
            val driveId = s.fotoEvidenciaDriveId ?: return@forEach
            val tieneLocal = s.fotoEvidenciaPath?.let { File(it).exists() } == true
            if (tieneLocal) return@forEach
            val destino = File(ctx.filesDir, "evidencia_drive_${s.id}.jpg")
            try {
                drive.descargar(driveId, destino)
                db.sesionDao().upsert(s.copy(fotoEvidenciaPath = destino.absolutePath))
                Log.d(TAG, "Descargada evidencia sesion ${s.id}.")
            } catch (e: Exception) {
                Log.e(TAG, "Fallo descargando evidencia sesion ${s.id}", e)
            }
        }

        db.registroFotoDao().conDriveFile().forEach { f ->
            val driveId = f.driveFileId ?: return@forEach
            val tieneLocal = f.path.isNotBlank() && File(f.path).exists()
            if (tieneLocal) return@forEach
            // Extensión según tipo de medio: los videos se guardan como .mp4
            // y las fotos como .jpg, para que el sistema sepa abrirlos bien.
            val ext = if (f.tipoMedio.name == "VIDEO") "mp4" else "jpg"
            val destino = File(
                ctx.filesDir,
                "registro_drive_${f.alumnoId}_slot${f.slot}.$ext"
            )
            try {
                drive.descargar(driveId, destino)
                db.registroFotoDao().upsert(f.copy(path = destino.absolutePath))
                Log.d(TAG, "Descargado registro ${f.id}.")
            } catch (e: Exception) {
                Log.e(TAG, "Fallo descargando registro ${f.id}", e)
            }
        }

        db.cotizacionDao().conDriveFile().forEach { c ->
            val driveId = c.driveFileId ?: return@forEach
            val tieneLocal = c.path.isNotBlank() && File(c.path).exists()
            if (tieneLocal) return@forEach
            val destino = File(ctx.filesDir, "cotizacion_drive_${c.id}.jpg")
            try {
                drive.descargar(driveId, destino)
                db.cotizacionDao().actualizar(c.copy(path = destino.absolutePath))
                Log.d(TAG, "Descargada cotizacion ${c.id}.")
            } catch (e: Exception) {
                Log.e(TAG, "Fallo descargando cotizacion ${c.id}", e)
            }
        }
    }

    companion object {
        private const val NOMBRE_UNICO = "clase-al-volante-sync"
        private const val PREF_MIME_FIX_V1 = "drive_mime_video_fix_v1"

        fun encolar(context: Context) {
            Log.i(TAG, "encolar() llamado")
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            // APPEND_OR_REPLACE: si ya hay uno corriendo, se encola otro después
            // (para que un cambio reciente no se pierda). Evita acumular varios.
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOMBRE_UNICO,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}
