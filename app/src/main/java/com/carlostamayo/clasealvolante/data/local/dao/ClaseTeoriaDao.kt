package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClaseTeoriaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(clase: ClaseTeoriaEntity): Long

    @Update
    suspend fun actualizar(clase: ClaseTeoriaEntity)

    @Query("SELECT * FROM clases_teoria WHERE alumnoId = :alumnoId ORDER BY tipo, fase, numeroClase")
    fun observarPorAlumno(alumnoId: Long): Flow<List<ClaseTeoriaEntity>>

    /** Todas las clases de teoría en una sola lectura, para el respaldo. */
    @Query("SELECT * FROM clases_teoria ORDER BY alumnoId, tipo, fase, numeroClase")
    suspend fun todasOnce(): List<ClaseTeoriaEntity>

    @Query("DELETE FROM clases_teoria WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT * FROM clases_teoria WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<ClaseTeoriaEntity>

    @Query("SELECT * FROM clases_teoria WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): ClaseTeoriaEntity?

    @Query(
        "DELETE FROM clases_teoria WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
