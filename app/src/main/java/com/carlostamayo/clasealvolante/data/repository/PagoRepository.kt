package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.PagoDao
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.relation.PagoConAlumno
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import java.time.ZoneId

class PagoRepository(
    private val context: Context,
    private val pagoDao: PagoDao,
    private val firebaseSync: FirebaseSync?
) {
    fun observarTodos(): Flow<List<PagoConAlumno>> = pagoDao.observarTodos()

    fun observarMes(mes: YearMonth): Flow<List<PagoConAlumno>> {
        val (desde, hasta) = rangoMillis(mes)
        return pagoDao.observarEntre(desde, hasta)
    }

    fun totalMes(mes: YearMonth): Flow<Long> {
        val (desde, hasta) = rangoMillis(mes)
        return pagoDao.totalEntre(desde, hasta)
    }

    /** Total histórico pagado por un alumno. */
    fun totalPorAlumno(alumnoId: Long): Flow<Long> = pagoDao.totalPorAlumno(alumnoId)

    /** Total histórico pagado por cada alumno (lista de deudores). */
    fun totalesPorAlumno(): Flow<List<com.carlostamayo.clasealvolante.data.local.dao.TotalPagadoAlumno>> =
        pagoDao.totalesPorAlumno()

    suspend fun guardar(pago: PagoEntity): Long {
        val id = pagoDao.upsert(
            pago.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        return id
    }

    /**
     * Reemplaza campos editables del pago (monto, concepto, método, alumno,
     * fecha). Conserva id y firebaseId para no romper la fila remota.
     */
    suspend fun actualizar(pago: PagoEntity) {
        pagoDao.upsert(
            pago.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
    }

    /**
     * Borra un pago local y su documento en Firestore. El borrado remoto es
     * best-effort: si falla, la fila local ya no existe y el próximo pull no
     * la recrea porque también la buscamos en la nube.
     */
    suspend fun eliminar(pago: PagoEntity) {
        pagoDao.eliminar(pago.id)
        val fbId = pago.firebaseId
        val sync = firebaseSync
        if (fbId != null && sync != null) {
            runCatching { sync.eliminarPago(fbId) }
        }
        SyncWorker.encolar(context)
    }

    /** [inicio, finExclusivo) del mes en millis usando la zona horaria del dispositivo. */
    private fun rangoMillis(mes: YearMonth): Pair<Long, Long> {
        val zona = ZoneId.systemDefault()
        val desde = mes.atDay(1).atStartOfDay(zona).toInstant().toEpochMilli()
        val hasta = mes.plusMonths(1).atDay(1).atStartOfDay(zona).toInstant().toEpochMilli()
        return desde to hasta
    }
}
