package com.carlostamayo.clasealvolante.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Programa y cancela el aviso N minutos antes de cada clase. El usuario
 * configura cuántos minutos antes desde la pantalla de cuenta; el valor se
 * lee de [PreferenciasNotificacion] al programar cada alarma.
 *
 * - Si la clase ya está demasiado cerca (a menos del intervalo configurado o
 *   incluso en el pasado), no programa nada.
 * - Usa setExactAndAllowWhileIdle cuando el sistema lo permite (mejor puntería);
 *   si no, cae a setAndAllowWhileIdle (puede llegar con algunos minutos de
 *   retraso, aceptable para un aviso previo).
 */
class RecordatorioClase(
    private val context: Context,
    private val preferencias: PreferenciasNotificacion
) {

    private val alarmas: AlarmManager? = context.getSystemService()

    fun programar(
        sesionId: Long,
        fechaInicioMillis: Long,
        alumnoNombre: String,
        vehiculoPlaca: String?
    ) {
        val am = alarmas ?: return
        val minutosAntes = preferencias.obtenerMinutosAntes()
        val dispararEn = fechaInicioMillis - minutosAntes * 60_000L
        if (dispararEn <= System.currentTimeMillis()) return

        am.setExactoOInexacto(
            dispararEn,
            pendingIntent(sesionId, fechaInicioMillis, alumnoNombre, vehiculoPlaca, minutosAntes)
        )
    }

    fun cancelar(sesionId: Long) {
        val am = alarmas ?: return
        // Reconstruimos el mismo PendingIntent (mismo requestCode + action) para
        // que AlarmManager identifique cuál cancelar.
        am.cancel(pendingIntent(sesionId, 0L, "", null, 0))
    }

    private fun pendingIntent(
        sesionId: Long,
        fechaInicioMillis: Long,
        alumnoNombre: String,
        vehiculoPlaca: String?,
        minutosAntes: Int
    ): PendingIntent {
        val intent = Intent(context, ClaseRecordatorioReceiver::class.java).apply {
            action = ACTION
            putExtra(ClaseRecordatorioReceiver.EXTRA_SESION_ID, sesionId)
            putExtra(ClaseRecordatorioReceiver.EXTRA_ALUMNO_NOMBRE, alumnoNombre)
            if (fechaInicioMillis > 0L) {
                putExtra(
                    ClaseRecordatorioReceiver.EXTRA_HORA_TXT,
                    formatoHora.format(Date(fechaInicioMillis))
                )
            }
            putExtra(ClaseRecordatorioReceiver.EXTRA_VEHICULO_PLACA, vehiculoPlaca)
            putExtra(ClaseRecordatorioReceiver.EXTRA_MINUTOS_ANTES, minutosAntes)
        }
        return PendingIntent.getBroadcast(
            context,
            sesionId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun AlarmManager.setExactoOInexacto(triggerMillis: Long, pi: PendingIntent) {
        val puedeExacto = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            canScheduleExactAlarms()
        } else true
        if (puedeExacto) {
            setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } else {
            // Sin permiso de alarma exacta: cae al modo "puede tardar algunos minutos".
            setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    companion object {
        private const val ACTION = "com.carlostamayo.clasealvolante.RECORDATORIO_CLASE"
        private val formatoHora = SimpleDateFormat("hh:mm a", Locale("es", "CO"))
    }
}
