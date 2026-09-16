package com.carlostamayo.clasealvolante.data.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.carlostamayo.clasealvolante.ClaseAlVolanteApp
import com.carlostamayo.clasealvolante.MainActivity
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * Alarma diaria (por defecto 21:00) que le pregunta al instructor por las
 * clases del día que todavía están PROGRAMADAS: si se tomaron, se
 * reprogramaron o se cancelaron. Tras dispararse, reprograma la alarma para
 * el día siguiente a la misma hora configurada en Cuenta.
 */
class EvidenciaDiariaReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as? ClaseAlVolanteApp
        val container = app?.container
        if (container == null) {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                notificarPendientes(context, container)
                container.recordatorioEvidenciaDiaria.programarProximo()
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun notificarPendientes(
        context: Context,
        container: com.carlostamayo.clasealvolante.AppContainer
    ) {
        val zona = ZoneId.systemDefault()
        val hoy = LocalDate.now(zona)
        val sesiones = container.sesionRepository.observarSesiones().first()
        val pendientes = sesiones.filter {
            it.sesion.estado == EstadoSesion.PROGRAMADA &&
                Instant.ofEpochMilli(it.sesion.fechaInicio).atZone(zona).toLocalDate() == hoy
        }.sortedBy { it.sesion.fechaInicio }

        if (pendientes.isEmpty()) return

        val hora = SimpleDateFormat("hh:mm a", Locale("es", "CO"))
        val resumen = pendientes.joinToString("\n") { d ->
            "• ${hora.format(Date(d.sesion.fechaInicio))} · ${d.alumno.nombre}"
        }
        val titulo = "Evidencias pendientes de hoy"
        val texto = "Tienes ${pendientes.size} clase(s) sin evidencia. " +
            "¿Se tomaron, se reprogramaron o se cancelaron?\n\n$resumen"

        val abrir = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            abrir,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val noti = NotificationCompat.Builder(context, CanalesNotificacion.EVIDENCIAS_DIARIAS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText("Tienes ${pendientes.size} clase(s) sin evidencia.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        context.getSystemService<NotificationManager>()?.notify(NOTIF_ID, noti)
    }

    companion object {
        const val NOTIF_ID = 90210
    }
}
