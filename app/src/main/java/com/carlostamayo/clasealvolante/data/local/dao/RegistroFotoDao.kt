package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.carlostamayo.clasealvolante.data.local.entity.RegistroFotoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RegistroFotoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(foto: RegistroFotoEntity): Long

    @Query("SELECT * FROM registros_fotos WHERE alumnoId = :alumnoId ORDER BY slot ASC")
    fun observarPorAlumno(alumnoId: Long): Flow<List<RegistroFotoEntity>>

    @Query("SELECT COUNT(*) FROM registros_fotos WHERE alumnoId = :alumnoId")
    fun contarPorAlumno(alumnoId: Long): Flow<Int>

    @Query("DELETE FROM registros_fotos WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT path FROM registros_fotos WHERE id = :id")
    suspend fun rutaDe(id: Long): String?

    @Query("SELECT * FROM registros_fotos WHERE alumnoId = :alumnoId AND slot = :slot LIMIT 1")
    suspend fun obtenerSlot(alumnoId: Long, slot: Int): RegistroFotoEntity?

    @Query("SELECT * FROM registros_fotos WHERE alumnoId = :alumnoId")
    suspend fun todasDe(alumnoId: Long): List<RegistroFotoEntity>

    @Query("SELECT * FROM registros_fotos WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<RegistroFotoEntity>

    @Query("SELECT * FROM registros_fotos WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): RegistroFotoEntity?

    @Query("SELECT * FROM registros_fotos WHERE driveFileId IS NOT NULL")
    suspend fun conDriveFile(): List<RegistroFotoEntity>

    @Query(
        "SELECT * FROM registros_fotos " +
            "WHERE path != '' AND driveFileId IS NULL"
    )
    suspend fun pendientesDeDrive(): List<RegistroFotoEntity>

    @Query(
        "DELETE FROM registros_fotos WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
