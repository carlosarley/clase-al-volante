package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import android.net.Uri
import com.carlostamayo.clasealvolante.data.local.dao.CotizacionDao
import com.carlostamayo.clasealvolante.data.local.entity.CotizacionImagenEntity
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class CotizacionRepository(
    private val context: Context,
    private val dao: CotizacionDao
) {
    fun observarTodas(): Flow<List<CotizacionImagenEntity>> = dao.observarTodas()

    /**
     * Copia la imagen elegida en galería al almacenamiento interno y crea la
     * fila. Se ejecuta en IO porque el archivo puede pesar varios MB.
     */
    suspend fun importarDesdeUri(uri: Uri, titulo: String = ""): Long? = withContext(Dispatchers.IO) {
        val destino = File(
            context.filesDir,
            "cotizacion_${System.currentTimeMillis()}.jpg"
        )
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { entrada ->
                FileOutputStream(destino).use { salida -> entrada.copyTo(salida) }
            } ?: return@runCatching false
            true
        }.getOrDefault(false)

        if (!ok) return@withContext null
        val id = dao.insertar(
            CotizacionImagenEntity(
                titulo = titulo,
                path = destino.absolutePath,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        id
    }

    suspend fun renombrar(cot: CotizacionImagenEntity, nuevoTitulo: String) {
        dao.actualizar(
            cot.copy(
                titulo = nuevoTitulo,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
    }

    suspend fun eliminar(cot: CotizacionImagenEntity) {
        dao.eliminar(cot.id)
        runCatching { File(cot.path).takeIf { it.exists() }?.delete() }
    }
}
