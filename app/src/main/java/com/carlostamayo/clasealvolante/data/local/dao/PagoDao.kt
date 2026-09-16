package com.carlostamayo.clasealvolante.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.relation.PagoConAlumno
import kotlinx.coroutines.flow.Flow

/** Fila de [PagoDao.totalesPorAlumno]: cuánto ha pagado en total cada alumno. */
data class TotalPagadoAlumno(
    val alumnoId: Long,
    val total: Long
)

@Dao
interface PagoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pago: PagoEntity): Long

    @Transaction
    @Query("SELECT * FROM pagos ORDER BY fecha DESC")
    fun observarTodos(): Flow<List<PagoConAlumno>>

    /** Pagos dentro de un rango [desde, hasta) — usado para "pagos del mes". */
    @Transaction
    @Query("SELECT * FROM pagos WHERE fecha >= :desde AND fecha < :hasta ORDER BY fecha DESC")
    fun observarEntre(desde: Long, hasta: Long): Flow<List<PagoConAlumno>>

    /** Total cobrado en el rango [desde, hasta). */
    @Query("SELECT COALESCE(SUM(monto), 0) FROM pagos WHERE fecha >= :desde AND fecha < :hasta")
    fun totalEntre(desde: Long, hasta: Long): Flow<Long>

    /** Total histórico pagado por un alumno (para calcular su saldo). */
    @Query("SELECT COALESCE(SUM(monto), 0) FROM pagos WHERE alumnoId = :alumnoId")
    fun totalPorAlumno(alumnoId: Long): Flow<Long>

    /** Total histórico pagado por CADA alumno (para la lista de deudores). */
    @Query("SELECT alumnoId, COALESCE(SUM(monto), 0) AS total FROM pagos GROUP BY alumnoId")
    fun totalesPorAlumno(): Flow<List<TotalPagadoAlumno>>

    @Query("SELECT * FROM pagos WHERE id = :id")
    suspend fun porId(id: Long): PagoEntity?

    /** Todos los pagos en una sola lectura, para el respaldo exportable. */
    @Query("SELECT * FROM pagos ORDER BY fecha DESC")
    suspend fun todosOnce(): List<PagoEntity>

    @Query("DELETE FROM pagos WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT * FROM pagos WHERE syncStatus != 'SYNCED'")
    suspend fun pendientesDeSync(): List<PagoEntity>

    @Query("SELECT * FROM pagos WHERE firebaseId = :firebaseId LIMIT 1")
    suspend fun porFirebaseId(firebaseId: String): PagoEntity?

    @Query(
        "DELETE FROM pagos WHERE firebaseId IS NOT NULL " +
            "AND firebaseId NOT IN (:firebaseIds)"
    )
    suspend fun eliminarFantasmasExcepto(firebaseIds: List<String>)
}
