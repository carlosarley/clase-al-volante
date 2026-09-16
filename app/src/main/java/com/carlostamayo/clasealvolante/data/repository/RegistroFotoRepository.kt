package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.RegistroFotoDao
import com.carlostamayo.clasealvolante.data.local.entity.RegistroFotoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoMedio
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.flow.Flow
import java.io.File

class RegistroFotoRepository(
    private val context: Context,
    private val dao: RegistroFotoDao
) {
    fun observarFotos(alumnoId: Long): Flow<List<RegistroFotoEntity>> =
        dao.observarPorAlumno(alumnoId)

    fun contarFotos(alumnoId: Long): Flow<Int> = dao.contarPorAlumno(alumnoId)

    /**
     * Guarda el medio (foto o video) del slot indicado. Si ya existía un medio
     * en ese slot, borra su archivo en disco antes de reemplazar la fila.
     */
    suspend fun guardar(
        alumnoId: Long,
        slot: Int,
        path: String,
        tipoMedio: TipoMedio = TipoMedio.FOTO
    ) {
        val previa = dao.obtenerSlot(alumnoId, slot)
        if (previa != null && previa.path != path) {
            runCatching { File(previa.path).takeIf { it.exists() }?.delete() }
        }
        dao.upsert(
            RegistroFotoEntity(
                id = previa?.id ?: 0,
                alumnoId = alumnoId,
                slot = slot,
                path = path,
                tipoMedio = tipoMedio,
                firebaseId = previa?.firebaseId,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
    }

    suspend fun eliminar(foto: RegistroFotoEntity) {
        dao.eliminar(foto.id)
        runCatching { File(foto.path).takeIf { it.exists() }?.delete() }
    }

    /**
     * Elimina las 4 fotos del alumno: borra cada archivo en disco y luego sus
     * filas en la base. Útil para liberar espacio cuando el alumno termina.
     */
    suspend fun eliminarTodasDe(alumnoId: Long) {
        dao.todasDe(alumnoId).forEach { foto ->
            runCatching { File(foto.path).takeIf { it.exists() }?.delete() }
            dao.eliminar(foto.id)
        }
    }
}
