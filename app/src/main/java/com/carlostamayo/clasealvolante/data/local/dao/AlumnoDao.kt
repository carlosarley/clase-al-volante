package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlumnoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(alumno: AlumnoEntity): Long

    @Update
    suspend fun actualizar(alumno: AlumnoEntity)

    @Query("SELECT * FROM alumnos WHERE tipo = 'ALUMNO' ORDER BY nombre ASC")
    fun observarTodos(): Flow<List<AlumnoEntity>>

    @Query("SELECT * FROM alumnos WHERE tipo = 'ALUMNO' AND terminado = 0 ORDER BY nombre ASC")
    fun observarActivos(): Flow<List<AlumnoEntity>>

    /** Alumnos que terminaron antes de [limite]: sus fotos ya no se bajan de Drive. */
    @Query("SELECT id FROM alumnos WHERE terminado = 1 AND terminadoAt IS NOT NULL AND terminadoAt < :limite")
    suspend fun idsTerminadosAntes(limite: Long): List<Long>

    @Query("SELECT * FROM alumnos WHERE tipo = 'ALUMNO' AND terminado = 1 ORDER BY nombre ASC")
    fun observarTerminados(): Flow<List<AlumnoEntity>>

    @Query("SELECT * FROM alumnos WHERE tipo = 'PROFESOR' ORDER BY nombre ASC")
    fun observarProfesores(): Flow<List<AlumnoEntity>>

    @Query("SELECT * FROM alumnos WHERE id = :id")
    fun observarPorId(id: Long): Flow<AlumnoEntity?>

    @Query("SELECT * FROM alumnos WHERE id = :id")
    suspend fun porIdOnce(id: Long): AlumnoEntity?

    /**
     * Alumnos activos en una sola lectura. Se usa al aprobar una reserva web
     * para buscar por teléfono a quién pertenece (el emparejamiento se hace en
     * Kotlin porque los teléfonos vienen con formatos distintos).
     */
    @Query("SELECT * FROM alumnos WHERE tipo = 'ALUMNO' ORDER BY nombre ASC")
    suspend fun todosLosAlumnosOnce(): List<AlumnoEntity>

    /** Alumno dueño de un link personal de agenda. */
    @Query("SELECT * FROM alumnos WHERE tokenAgenda = :token AND tokenAgenda != '' LIMIT 1")
    suspend fun porTokenAgenda(token: String): AlumnoEntity?

    @Query("SELECT * FROM alumnos WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<AlumnoEntity>

    @Query("SELECT * FROM alumnos WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): AlumnoEntity?

    @Query("DELETE FROM alumnos WHERE id = :id")
    suspend fun eliminar(id: Long)

    /** Borra alumnos locales cuyo firebaseId ya no esté en el snapshot remoto. */
    @Query(
        "DELETE FROM alumnos WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
