package com.carlostamayo.clasealvolante.data.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.carlostamayo.clasealvolante.MainActivity
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.util.AccionesContacto

/**
 * Recibe la alarma de [AvisoAlumno] y muestra la notificación con el mensaje
 * ya redactado para el alumno.
 *
 * Los botones son `PendingIntent.getActivity` (no broadcasts): al tocarlos, el
 * sistema abre WhatsApp o el marcador directamente. Si fueran broadcasts, las
 * restricciones de "inicio de actividad en segundo plano" de Android 10+
 * bloquearían la apertura.
 */
class AvisoAlumnoReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sesionId = intent.getLongExtra(EXTRA_SESION_ID, -1L)
        if (sesionId < 0) return

        val alumno = intent.getStringExtra(EXTRA_ALUMNO_NOMBRE).orEmpty()
        val telefono = intent.getStringExtra(EXTRA_ALUMNO_TELEFONO).orEmpty()
        val mensaje = intent.getStringExtra(EXTRA_MENSAJE).orEmpty()
        val minutosAntes = intent.getIntExtra(EXTRA_MINUTOS_ANTES, 60)

        if (telefono.isBlank() || mensaje.isBlank()) return

        val notiId = ID_BASE + sesionId.toInt()

        val titulo = if (alumno.isBlank()) "Avísale a tu alumno"
        else "Avísale a ${alumno.trim().substringBefore(' ')}"
        val subtitulo = "Su clase es en $minutosAntes minutos. Toca WhatsApp y dale enviar."

        val builder = NotificationCompat.Builder(context, CanalesNotificacion.AVISO_ALUMNO)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(mensaje)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(mensaje)
                    .setSummaryText(subtitulo)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrirApp(context, notiId))
            .setAutoCancel(true)

        // Un botón por cada WhatsApp con el que se puede escribir: si tiene
        // los dos y no ha dicho cuál prefiere, escoge ahí mismo.
        appsWhatsApp(context).forEachIndexed { i, paquete ->
            builder.addAction(
                android.R.drawable.ic_menu_send,
                etiquetaBoton(paquete),
                abrirWhatsApp(context, notiId, telefono, mensaje, paquete, i)
            )
        }
        builder.addAction(
            android.R.drawable.ic_menu_call,
            "Llamar",
            marcar(context, notiId, telefono)
        )

        context.getSystemService<NotificationManager>()?.notify(notiId, builder.build())
    }

    private fun abrirApp(context: Context, notiId: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            notiId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /**
     * Con qué WhatsApp se ofrece escribir: el que el instructor dejó como
     * preferido (si sigue instalado), o todos los instalados para que escoja
     * desde la notificación. Lista con null = ninguno instalado: wa.me abre
     * el navegador.
     */
    private fun appsWhatsApp(context: Context): List<String?> {
        val instalados = AccionesContacto.whatsAppInstalados(context)
        if (instalados.isEmpty()) return listOf(null)
        val preferida = PreferenciasContacto(context).appWhatsApp.value
        return if (preferida in instalados) listOf(preferida) else instalados
    }

    /** "WhatsApp" o "Business": en la notificación caben pocas letras. */
    private fun etiquetaBoton(paquete: String?): String =
        if (paquete == AccionesContacto.PAQUETE_WHATSAPP_BUSINESS) "Business" else "WhatsApp"

    /**
     * Abre el chat del alumno con el mensaje escrito en [paquete] (WhatsApp o
     * WhatsApp Business). Si es null, wa.me deja que Android escoja o abre el
     * navegador.
     */
    private fun abrirWhatsApp(
        context: Context,
        notiId: Int,
        telefono: String,
        mensaje: String,
        paquete: String?,
        indice: Int
    ): PendingIntent {
        val numero = AccionesContacto.normalizarParaWhatsApp(telefono)
        val uri = Uri.parse("https://wa.me/$numero?text=${Uri.encode(mensaje)}")
        return PendingIntent.getActivity(
            context,
            // Un requestCode por botón: con el mismo, Android reusaría el
            // PendingIntent y los dos botones abrirían la misma app.
            notiId + OFFSET_WHATSAPP + indice * OFFSET_POR_APP,
            Intent(Intent.ACTION_VIEW, uri).apply {
                if (paquete != null) setPackage(paquete)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun marcar(context: Context, notiId: Int, telefono: String): PendingIntent {
        val numero = telefono.filter { it.isDigit() || it == '+' }
        return PendingIntent.getActivity(
            context,
            notiId + OFFSET_LLAMAR,
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numero")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val EXTRA_SESION_ID = "sesionId"
        const val EXTRA_ALUMNO_NOMBRE = "alumnoNombre"
        const val EXTRA_ALUMNO_TELEFONO = "alumnoTelefono"
        const val EXTRA_MENSAJE = "mensaje"
        const val EXTRA_MINUTOS_ANTES = "minutosAntes"

        /**
         * Los ids de notificación arrancan lejos de los que usa
         * [ClaseRecordatorioReceiver] (que usa el id de sesión pelado) para que
         * el aviso al alumno y el recordatorio del instructor puedan convivir
         * en la bandeja sin pisarse.
         */
        private const val ID_BASE = 700_000
        private const val OFFSET_WHATSAPP = 1
        private const val OFFSET_LLAMAR = 2
        /** Separa el segundo botón de WhatsApp de los demás requestCodes. */
        private const val OFFSET_POR_APP = 3
    }
}
