package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.flow.Flow

class VehiculoRepository(
    private val context: Context,
    private val vehiculoDao: VehiculoDao,
    private val firebaseSync: FirebaseSync?
) {
    fun observarVehiculos(): Flow<List<VehiculoEntity>> = vehiculoDao.observarTodos()

    suspend fun porId(id: Long): VehiculoEntity? = vehiculoDao.porId(id)

    suspend fun guardar(vehiculo: VehiculoEntity): Long {
        val id = vehiculoDao.insertar(
            vehiculo.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        return id
    }

    /**
     * Borra el vehículo localmente y en Firestore. Las sesiones que lo tenían
     * asignado conservan su fila (Room aplica ON DELETE SET NULL al vehiculoId)
     * y en la nube se nulifica `vehiculoFirebaseId`.
     */
    suspend fun eliminar(vehiculo: VehiculoEntity) {
        vehiculoDao.eliminar(vehiculo.id)
        val fbId = vehiculo.firebaseId
        val sync = firebaseSync
        if (fbId != null && sync != null) {
            runCatching { sync.eliminarVehiculo(fbId) }
        }
        SyncWorker.encolar(context)
    }
}
