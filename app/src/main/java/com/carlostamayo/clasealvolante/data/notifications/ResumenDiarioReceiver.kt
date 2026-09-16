package com.carlostamayo.clasealvolante.data.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.carlostamayo.clasealvolante.AppContainer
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
 * Muestra el resumen de la mañana: todos los alumnos del día a los que hay que
 * avisarles, en una sola notificación. Tocarla abre la pantalla de avisos, que
 * encadena los envíos uno tras otro.
 *
 * La notificación es `ongoing`: se queda en la bandeja hasta que no quede
 * nadie pendiente. Es a propósito — si se pudiera descartar de un manotazo a
 * las 6 de la mañana, dejaría de servir.
 */
class ResumenDiarioReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val container = (context.applicationContext as? ClaseAlVolanteApp)?.container
        if (container == null) {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                notificar(context, container)
                // Se reprograma siempre, incluso si hoy no había clases.
                container.resumenDiario.programarProximo()
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun notificar(context: Context, container: AppContainer) {
        val zona = ZoneId.systemDefault()
        val hoy = LocalDate.now(zona)
        val yaAvisados = container.avisosEnviados.obtener()

        val pendientes = container.sesionRepository.observarSesiones().first()
            .filter { detalle ->
                val s = detalle.sesion
                s.estado == EstadoSesion.PROGRAMADA &&
                    s.id !in yaAvisados &&
                    detalle.alumno.telefono.isNotBlank() &&
                    Instant.ofEpochMilli(s.fechaInicio).atZone(zona).toLocalDate() == hoy
            }
            .sortedBy { it.sesion.fechaInicio }

        val nm = context.getSystemService<NotificationManager>() ?: return
        if (pendientes.isEmpty()) {
            // Sin clases (o ya avisaste a todos): se limpia por si quedó el de ayer.
            nm.cancel(NOTIF_ID)
            return
        }

        val formatoHora = SimpleDateFormat("h:mm a", Locale("es", "CO"))
        val listado = pendientes.joinToString("\n") { detalle ->
            "• ${formatoHora.format(Date(detalle.sesion.fechaInicio))} · " +
                detalle.alumno.nombre
        }

        val abrir = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ABRIR_AVISOS, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            abrir,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cuantos = pendientes.size
        val noti = NotificationCompat.Builder(context, CanalesNotificacion.AVISO_ALUMNO)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                if (cuantos == 1) "Hoy tienes 1 clase"
                else "Hoy tienes $cuantos clases"
            )
            .setContentText("Toca para avisarles a todos por WhatsApp.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(listado))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .addAction(0, "Avisarles a todos", pi)
            // Se queda hasta que no quede nadie pendiente.
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_ID, noti)
    }

    companion object {
        const val NOTIF_ID = 90_310
        const val EXTRA_ABRIR_AVISOS = "abrir_avisos_del_dia"

        /** Quita el resumen de la bandeja. Se llama al terminar la tanda. */
        fun ocultar(context: Context) {
            context.getSystemService<NotificationManager>()?.cancel(NOTIF_ID)
        }
    }
}
