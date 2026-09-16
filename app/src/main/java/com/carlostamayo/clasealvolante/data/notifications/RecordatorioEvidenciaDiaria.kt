package com.carlostamayo.clasealvolante.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Programa la alarma diaria de "evidencias pendientes". La alarma queda para
 * el siguiente cruce con la hora configurada por el usuario (hoy si aún no ha
 * pasado, si no mañana). Después de dispararse, [EvidenciaDiariaReceiver] la
 * vuelve a programar para el día siguiente.
 */
class RecordatorioEvidenciaDiaria(
    private val context: Context,
    private val preferencias: PreferenciasNotificacion
) {

    private val alarmas: AlarmManager? = context.getSystemService()

    /** Programa la próxima ejecución respetando la hora actual de [preferencias]. */
    fun programarProximo() {
        val am = alarmas ?: return
        val hora = preferencias.obtenerHoraEvidencia()
        val minuto = preferencias.obtenerMinutoEvidencia()
        val zona = ZoneId.systemDefault()
        val ahora = LocalDateTime.now(zona)
        val hoyALaHora = LocalDate.now(zona).atTime(LocalTime.of(hora, minuto))
        val objetivo = if (hoyALaHora.isAfter(ahora)) hoyALaHora else hoyALaHora.plusDays(1)
        val triggerMillis = objetivo.atZone(zona).toInstant().toEpochMilli()
        am.setExactoOInexacto(triggerMillis, pendingIntent())
    }

    /**
     * Reprograma la alarma tras un cambio en la hora configurada. Cancela la
     * pendiente y arma la nueva.
     */
    fun reprogramar() {
        val am = alarmas ?: return
        am.cancel(pendingIntent())
        programarProximo()
    }

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, EvidenciaDiariaReceiver::class.java).apply {
            action = ACTION
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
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
            setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    companion object {
        private const val ACTION = "com.carlostamayo.clasealvolante.RECORDATORIO_EVIDENCIA"
        private const val REQUEST_CODE = 77_000
    }
}
