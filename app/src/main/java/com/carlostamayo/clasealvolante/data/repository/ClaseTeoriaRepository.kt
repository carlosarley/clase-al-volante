package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.ClaseTeoriaDao
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.flow.Flow

class ClaseTeoriaRepository(
    private val context: Context,
    private val dao: ClaseTeoriaDao
) {
    fun observarPorAlumno(alumnoId: Long): Flow<List<ClaseTeoriaEntity>> =
        dao.observarPorAlumno(alumnoId)

    /**
     * Guarda o reemplaza el módulo de un slot (alumnoId, tipo, fase,
     * numeroClase). Si ya existía un registro para ese slot, lo actualiza
     * preservando el id; si no, crea uno nuevo.
     */
    suspend fun guardarSlot(
        alumnoId: Long,
        tipo: TipoVehiculo,
        fase: FaseTeoria,
        numeroClase: Int,
        numeroModulo: String,
        existente: ClaseTeoriaEntity? = null
    ): Long {
        val entidad = (existente ?: ClaseTeoriaEntity(
            alumnoId = alumnoId,
            tipo = tipo,
            fase = fase,
            numeroClase = numeroClase,
            numeroModulo = numeroModulo
        )).copy(
            numeroModulo = numeroModulo,
            fecha = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = System.currentTimeMillis()
        )
        val id = dao.insertar(entidad)
        SyncWorker.encolar(context)
        return id
    }

    suspend fun eliminar(clase: ClaseTeoriaEntity) {
        dao.eliminar(clase.id)
        SyncWorker.encolar(context)
    }
}
