package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VehiculoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(vehiculo: VehiculoEntity): Long

    @Update
    suspend fun actualizar(vehiculo: VehiculoEntity)

    @Query("SELECT * FROM vehiculos ORDER BY placa ASC")
    fun observarTodos(): Flow<List<VehiculoEntity>>

    /** Versión one-shot de [observarTodos], para el cálculo de disponibilidad. */
    @Query("SELECT * FROM vehiculos ORDER BY placa ASC")
    suspend fun todosOnce(): List<VehiculoEntity>

    @Query("SELECT * FROM vehiculos WHERE id = :id")
    suspend fun porId(id: Long): VehiculoEntity?

    @Query("SELECT * FROM vehiculos WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<VehiculoEntity>

    @Query("SELECT * FROM vehiculos WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): VehiculoEntity?

    @Query("DELETE FROM vehiculos WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query(
        "DELETE FROM vehiculos WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
