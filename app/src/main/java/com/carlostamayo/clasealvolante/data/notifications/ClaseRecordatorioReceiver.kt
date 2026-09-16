package com.carlostamayo.clasealvolante.data.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.carlostamayo.clasealvolante.MainActivity
import com.carlostamayo.clasealvolante.R

/**
 * Recibe la alarma programada por [RecordatorioClase] 40 min antes de la clase
 * y muestra la notificación. El sistema lo invoca aunque la app no esté abierta.
 */
class ClaseRecordatorioReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sesionId = intent.getLongExtra(EXTRA_SESION_ID, -1L)
        val alumno = intent.getStringExtra(EXTRA_ALUMNO_NOMBRE) ?: "Clase"
        val horaTxt = intent.getStringExtra(EXTRA_HORA_TXT) ?: ""
        val placa = intent.getStringExtra(EXTRA_VEHICULO_PLACA)
        val minutosAntes = intent.getIntExtra(EXTRA_MINUTOS_ANTES, 40)

        if (sesionId < 0) return

        val abrir = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            sesionId.toInt(),
            abrir,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val texto = buildString {
            append("En $minutosAntes minutos tienes clase con $alumno")
            if (horaTxt.isNotBlank()) append(" a las $horaTxt")
            if (!placa.isNullOrBlank()) append(" · 🚗 $placa")
        }

        val noti = NotificationCompat.Builder(context, CanalesNotificacion.CLASES_RECORDATORIO)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Clase próxima")
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        context.getSystemService<NotificationManager>()?.notify(sesionId.toInt(), noti)
    }

    companion object {
        const val EXTRA_SESION_ID = "sesionId"
        const val EXTRA_ALUMNO_NOMBRE = "alumnoNombre"
        const val EXTRA_HORA_TXT = "horaTxt"
        const val EXTRA_VEHICULO_PLACA = "vehiculoPlaca"
        const val EXTRA_MINUTOS_ANTES = "minutosAntes"
    }
}
