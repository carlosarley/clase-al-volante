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
 * Programa el resumen de la mañana: un solo aviso con todos los alumnos a los
 * que hay que escribirles hoy.
 *
 * Existe para no fragmentar el trabajo. Antes llegaba una notificación por
 * clase, repartidas a lo largo del día, y había que atender cada una en su
 * momento. Con el resumen se despachan todas de una sentada, y el aviso
 * individual de una hora antes queda solo como red de seguridad.
 *
 * Igual que [RecordatorioEvidenciaDiaria], se reprograma sola después de cada
 * disparo.
 */
class ResumenDiario(
    private val context: Context,
    private val preferencias: PreferenciasNotificacion
) {

    private val alarmas: AlarmManager? = context.getSystemService()

    /** Programa la próxima salida (hoy si aún no ha pasado la hora, si no mañana). */
    fun programarProximo() {
        val am = alarmas ?: return
        if (!preferencias.resumenEstaActivo()) {
            am.cancel(pendingIntent())
            return
        }
        val zona = ZoneId.systemDefault()
        val ahora = LocalDateTime.now(zona)
        val hoyALaHora = LocalDate.now(zona).atTime(
            LocalTime.of(
                preferencias.obtenerResumenHora(),
                preferencias.obtenerResumenMinuto()
            )
        )
        val objetivo = if (hoyALaHora.isAfter(ahora)) hoyALaHora else hoyALaHora.plusDays(1)
        am.programar(objetivo.atZone(zona).toInstant().toEpochMilli(), pendingIntent())
    }

    /** Reprograma tras cambiar la hora o el interruptor en "Mi cuenta". */
    fun reprogramar() {
        alarmas?.cancel(pendingIntent())
        programarProximo()
    }

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, ResumenDiarioReceiver::class.java).apply {
            action = ACTION
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun AlarmManager.programar(triggerMillis: Long, pi: PendingIntent) {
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
        private const val ACTION = "com.carlostamayo.clasealvolante.RESUMEN_DIARIO"
        private const val REQUEST_CODE = 78_000
    }
}
