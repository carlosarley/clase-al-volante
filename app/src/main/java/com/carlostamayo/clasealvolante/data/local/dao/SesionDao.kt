package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import kotlinx.coroutines.flow.Flow

@Dao
interface SesionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(sesion: SesionEntity): Long

    @Transaction
    @Query("SELECT * FROM sesiones ORDER BY fechaInicio ASC")
    fun observarSesiones(): Flow<List<SesionConDetalle>>

    @Transaction
    @Query(
        """
        SELECT * FROM sesiones
        WHERE alumnoId = :alumnoId
        ORDER BY fechaInicio DESC
        """
    )
    fun observarSesionesDeAlumno(alumnoId: Long): Flow<List<SesionConDetalle>>

    @Transaction
    @Query("SELECT * FROM sesiones WHERE id = :id")
    suspend fun porId(id: Long): SesionConDetalle?

    /** Contador de clases TOMADAS por alumno (suma numeroClases) para el historial. */
    @Query(
        """
        SELECT COALESCE(SUM(numeroClases), 0) FROM sesiones
        WHERE alumnoId = :alumnoId AND estado = 'TOMADA'
        """
    )
    fun contarClasesTomadas(alumnoId: Long): Flow<Int>

    /** Contador de clases TOMADAS por alumno y tipo de clase (CARRO/MOTO). */
    @Query(
        """
        SELECT COALESCE(SUM(numeroClases), 0) FROM sesiones
        WHERE alumnoId = :alumnoId AND estado = 'TOMADA' AND tipoClase = :tipo
        """
    )
    fun contarClasesTomadasPorTipo(alumnoId: Long, tipo: String): Flow<Int>

    /** Versión one-shot del contador por tipo (para chequeos puntuales). */
    @Query(
        """
        SELECT COALESCE(SUM(numeroClases), 0) FROM sesiones
        WHERE alumnoId = :alumnoId AND estado = 'TOMADA' AND tipoClase = :tipo
        """
    )
    suspend fun contarTomadasPorTipoOnce(alumnoId: Long, tipo: String): Int

    /**
     * Devuelve las sesiones NO canceladas que solapan con el rango
     * [fechaInicio, fechaFin) en milisegundos. Excluye la sesión `excluirId`
     * para permitir editar una existente sin chocar consigo misma.
     */
    @Query(
        """
        SELECT * FROM sesiones
        WHERE estado != 'CANCELADA'
          AND id != :excluirId
          AND fechaInicio < :fechaFin
          AND (fechaInicio + numeroClases * minutosPorClase * 60000) > :fechaInicio
        """
    )
    suspend fun buscarSolapadas(
        fechaInicio: Long,
        fechaFin: Long,
        excluirId: Long
    ): List<SesionEntity>

    /**
     * Sesiones que empiezan dentro del rango dado, sin importar el estado (el
     * cálculo de disponibilidad decide cuáles bloquean la agenda). Se usa para
     * publicar los bloques libres del formulario web de reservas.
     */
    @Query(
        """
        SELECT * FROM sesiones
        WHERE fechaInicio >= :desde AND fechaInicio < :hasta
        ORDER BY fechaInicio ASC
        """
    )
    suspend fun enRango(desde: Long, hasta: Long): List<SesionEntity>

    /**
     * Clases vivas (no canceladas) de un alumno a partir de [desde]. Se usa
     * para aplicar los topes de reserva: máximo N clases en un mismo día y
     * máximo M días distintos con clases apartadas.
     */
    @Query(
        """
        SELECT * FROM sesiones
        WHERE alumnoId = :alumnoId
          AND estado != 'CANCELADA'
          AND fechaInicio >= :desde
        ORDER BY fechaInicio ASC
        """
    )
    suspend fun vivasDeAlumnoDesde(alumnoId: Long, desde: Long): List<SesionEntity>

    /** Todas las sesiones del alumno, en cualquier estado (para su historial). */
    @Query("SELECT * FROM sesiones WHERE alumnoId = :alumnoId ORDER BY fechaInicio DESC")
    suspend fun todasDeAlumno(alumnoId: Long): List<SesionEntity>

    @Query("DELETE FROM sesiones WHERE id = :id")
    suspend fun eliminar(id: Long)

    /**
     * Borra las sesiones locales cuyo firebaseId ya no aparece en Firestore
     * (fantasmas tras un borrado en otro dispositivo). Las filas sin
     * firebaseId (creadas localmente y aún sin subir) quedan intactas.
     */
    @Query(
        "DELETE FROM sesiones WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)

    @Query("SELECT * FROM sesiones WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<SesionEntity>

    @Query("SELECT * FROM sesiones WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): SesionEntity?

    /** Sesiones cuya foto vive en Drive pero aún no tenemos el archivo local. */
    @Query("SELECT * FROM sesiones WHERE fotoEvidenciaDriveId IS NOT NULL")
    suspend fun conDriveFile(): List<SesionEntity>

    /** Sesiones con foto local pero todavía sin subir a Drive. */
    @Query(
        "SELECT * FROM sesiones " +
            "WHERE fotoEvidenciaPath IS NOT NULL AND fotoEvidenciaDriveId IS NULL"
    )
    suspend fun pendientesDeDrive(): List<SesionEntity>

    /**
     * Clases con foto de evidencia todavía en el celular de alumnos que
     * terminaron antes de [limite] (epoch millis).
     */
    @Query(
        """
        SELECT s.* FROM sesiones s INNER JOIN alumnos a ON a.id = s.alumnoId
        WHERE s.fotoEvidenciaPath IS NOT NULL
          AND a.terminado = 1 AND a.terminadoAt IS NOT NULL AND a.terminadoAt < :limite
        """
    )
    fun observarFotosDeTerminadosAntes(limite: Long): Flow<List<SesionEntity>>

    /** Sesiones del alumno que tienen foto de evidencia local. */
    @Query("SELECT * FROM sesiones WHERE alumnoId = :alumnoId AND fotoEvidenciaPath IS NOT NULL")
    suspend fun conFotoDeAlumno(alumnoId: Long): List<SesionEntity>

    /**
     * Clases PROGRAMADAS cuya fechaInicio es posterior a [ahora].
     * Sirve para reprogramar los recordatorios al iniciar el app o tras un boot.
     */
    @Query(
        """
        SELECT * FROM sesiones
        WHERE estado = 'PROGRAMADA' AND fechaInicio > :ahora
        ORDER BY fechaInicio ASC
        """
    )
    suspend fun futurasProgramadas(ahora: Long): List<SesionEntity>

    /** Cuenta cuántas sesiones del alumno conservan foto de evidencia local. */
    @Query("SELECT COUNT(*) FROM sesiones WHERE alumnoId = :alumnoId AND fotoEvidenciaPath IS NOT NULL")
    fun contarFotosEvidenciaDeAlumno(alumnoId: Long): Flow<Int>
}
