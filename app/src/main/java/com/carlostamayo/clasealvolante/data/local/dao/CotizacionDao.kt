package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.carlostamayo.clasealvolante.data.local.entity.CotizacionImagenEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CotizacionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(cot: CotizacionImagenEntity): Long

    @Update
    suspend fun actualizar(cot: CotizacionImagenEntity)

    @Query("SELECT * FROM cotizaciones ORDER BY createdAt DESC")
    fun observarTodas(): Flow<List<CotizacionImagenEntity>>

    @Query("SELECT * FROM cotizaciones WHERE id = :id")
    suspend fun porId(id: Long): CotizacionImagenEntity?

    @Query("DELETE FROM cotizaciones WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT * FROM cotizaciones WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<CotizacionImagenEntity>

    @Query("SELECT * FROM cotizaciones WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): CotizacionImagenEntity?

    @Query("SELECT * FROM cotizaciones WHERE driveFileId IS NOT NULL")
    suspend fun conDriveFile(): List<CotizacionImagenEntity>

    @Query(
        "SELECT * FROM cotizaciones " +
            "WHERE path != '' AND driveFileId IS NULL"
    )
    suspend fun pendientesDeDrive(): List<CotizacionImagenEntity>

    @Query(
        "DELETE FROM cotizaciones WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
