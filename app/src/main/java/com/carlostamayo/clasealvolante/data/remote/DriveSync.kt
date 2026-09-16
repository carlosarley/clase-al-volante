package com.carlostamayo.clasealvolante.data.remote

import android.content.Context
import android.util.Log
import com.carlostamayo.clasealvolante.data.auth.AuthRepository
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File as DriveFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.util.Collections
import java.io.File as IoFile

private const val TAG = "DriveSync"

/**
 * Sincroniza fotos con Google Drive. La estructura en el Drive del instructor
 * queda así:
 *
 *   /Clase al Volante/
 *     ├─ Evidencia clases/    (foto de cada sesión TOMADA)
 *     ├─ Registros alumnos/   (los 4 slots por alumno)
 *     └─ Cotizaciones/        (las imágenes compartibles)
 *
 * Los IDs de cada carpeta se cachean en memoria para no re-buscarlos en cada
 * operación. Cuando subimos un archivo, devolvemos su `driveFileId` para
 * guardarlo en Room y luego compartirlo a otros dispositivos a través de
 * Firestore.
 */
class DriveSync(
    private val context: Context,
    private val auth: AuthRepository
) {

    companion object {
        const val CARPETA_RAIZ = "Clase al Volante"
        const val SUB_EVIDENCIA = "Evidencia clases"
        const val SUB_REGISTROS = "Registros alumnos"
        const val SUB_COTIZACIONES = "Cotizaciones"

        private const val MIME_CARPETA = "application/vnd.google-apps.folder"
    }

    enum class Carpeta(val nombre: String) {
        EVIDENCIA(SUB_EVIDENCIA),
        REGISTROS(SUB_REGISTROS),
        COTIZACIONES(SUB_COTIZACIONES)
    }

    private var rootId: String? = null
    private val subIds = mutableMapOf<Carpeta, String>()

    /** Hay cuenta con permiso de Drive concedido y se puede operar. */
    fun disponible(): Boolean {
        val cuenta = auth.cuentaGoogle()
        if (cuenta == null) {
            Log.w(TAG, "Drive NO disponible: la cuenta de Google no tiene scope DRIVE_FILE.")
            return false
        }
        Log.d(TAG, "Drive disponible.")
        return true
    }

    private fun drive(): Drive {
        val cuenta = auth.cuentaGoogle()
            ?: error("La cuenta de Google no tiene permiso de Drive todavía.")
        val credenciales = GoogleAccountCredential.usingOAuth2(
            context,
            Collections.singletonList(DriveScopes.DRIVE_FILE)
        ).apply { selectedAccount = cuenta.account }
        return Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credenciales
        ).setApplicationName("Clase al Volante").build()
    }

    /**
     * Sube un archivo local a la carpeta indicada y devuelve su file id de
     * Drive. Es idempotente: si pasas `actualizar` el contenido del archivo
     * existente se reemplaza en vez de crear un nuevo doc.
     */
    suspend fun subir(
        carpeta: Carpeta,
        archivo: IoFile,
        nombre: String,
        mimeType: String = "image/jpeg",
        actualizar: String? = null
    ): String = withContext(Dispatchers.IO) {
        Log.d(TAG, "Subiendo $nombre (${archivo.length()} bytes) a $carpeta...")
        val service = drive()
        val carpetaId = obtenerOSubcarpeta(service, carpeta)
        Log.d(TAG, "Carpeta $carpeta ID = $carpetaId")
        val contenido = FileContent(mimeType, archivo)

        val id = if (actualizar != null) {
            val cuerpo = DriveFile().setName(nombre)
            service.files()
                .update(actualizar, cuerpo, contenido)
                .setFields("id")
                .execute().id
        } else {
            val cuerpo = DriveFile().apply {
                name = nombre
                parents = listOf(carpetaId)
            }
            service.files()
                .create(cuerpo, contenido)
                .setFields("id")
                .execute().id
        }
        Log.d(TAG, "Subido OK. driveFileId=$id")
        id
    }

    /**
     * Parchea solo el mimeType del archivo en Drive sin re-subir bytes. Útil
     * para corregir videos que se subieron en una versión vieja con MIME
     * incorrecto (image/jpeg en vez de video/mp4) y que Drive sigue
     * tratando como imagen rota.
     */
    suspend fun actualizarMimeType(fileId: String, mimeType: String) =
        withContext(Dispatchers.IO) {
            val service = drive()
            val cuerpo = DriveFile().setMimeType(mimeType)
            service.files().update(fileId, cuerpo).setFields("id, mimeType").execute()
            Unit
        }

    /** Descarga el archivo con el id dado a `destino`. */
    suspend fun descargar(fileId: String, destino: IoFile) = withContext(Dispatchers.IO) {
        val service = drive()
        FileOutputStream(destino).use { salida ->
            service.files().get(fileId).executeMediaAndDownloadTo(salida)
        }
    }

    /** Borra un archivo en Drive (best effort, ignora errores). */
    suspend fun eliminar(fileId: String) = withContext(Dispatchers.IO) {
        runCatching { drive().files().delete(fileId).execute() }
        Unit
    }

    // ------------------------------------------------------------------
    // Bootstrap de carpetas: las creamos al primer uso y cacheamos los ids.
    // ------------------------------------------------------------------

    private fun obtenerOCrearRaiz(service: Drive): String {
        rootId?.let { return it }
        val existente = buscarCarpeta(service, CARPETA_RAIZ, padre = null)
        val id = existente ?: crearCarpeta(service, CARPETA_RAIZ, padre = null)
        rootId = id
        return id
    }

    private fun obtenerOSubcarpeta(service: Drive, carpeta: Carpeta): String {
        subIds[carpeta]?.let { return it }
        val padreId = obtenerOCrearRaiz(service)
        val existente = buscarCarpeta(service, carpeta.nombre, padre = padreId)
        val id = existente ?: crearCarpeta(service, carpeta.nombre, padre = padreId)
        subIds[carpeta] = id
        return id
    }

    private fun buscarCarpeta(service: Drive, nombre: String, padre: String?): String? {
        // Drive devuelve también los archivos en la papelera; los filtramos.
        val filtroPadre = if (padre != null) " and '$padre' in parents" else ""
        val query = "mimeType='$MIME_CARPETA' and name='$nombre' and trashed=false$filtroPadre"
        val lista = service.files().list()
            .setQ(query)
            .setSpaces("drive")
            .setFields("files(id, name)")
            .setPageSize(10)
            .execute()
        return lista.files.firstOrNull()?.id
    }

    private fun crearCarpeta(service: Drive, nombre: String, padre: String?): String {
        val cuerpo = DriveFile().apply {
            name = nombre
            mimeType = MIME_CARPETA
            if (padre != null) parents = listOf(padre)
        }
        return service.files().create(cuerpo).setFields("id").execute().id
    }
}
