package com.carlostamayo.clasealvolante.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService

/**
 * IDs y creación de los canales de notificación. Se invoca una sola vez desde
 * Application.onCreate(); en API < 26 no hace nada (no existen canales).
 */
object CanalesNotificacion {

    const val CLASES_RECORDATORIO = "clases_recordatorio"
    const val EVIDENCIAS_DIARIAS = "evidencias_diarias"
    const val SOLICITUDES_NUEVAS = "solicitudes_nuevas"
    const val AVISO_ALUMNO = "aviso_alumno"
    const val RESERVAS_NUEVAS = "reservas_nuevas"
    const val CANCELACIONES = "cancelaciones_clase"

    fun crear(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService<NotificationManager>() ?: return

        val canalClases = NotificationChannel(
            CLASES_RECORDATORIO,
            "Recordatorio de clases",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Aviso previo a cada clase agendada."
            enableVibration(true)
        }
        nm.createNotificationChannel(canalClases)

        val canalEvidencias = NotificationChannel(
            EVIDENCIAS_DIARIAS,
            "Evidencias pendientes",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Recordatorio diario para revisar las clases del día " +
                "sin evidencia y confirmar si se tomaron, reprogramaron o " +
                "cancelaron."
        }
        nm.createNotificationChannel(canalEvidencias)

        val canalSolicitudes = NotificationChannel(
            SOLICITUDES_NUEVAS,
            "Solicitudes de inscripción",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Aviso cuando un alumno llena el formulario web " +
                "de inscripción."
            enableVibration(true)
        }
        nm.createNotificationChannel(canalSolicitudes)

        val canalAvisoAlumno = NotificationChannel(
            AVISO_ALUMNO,
            "Avisar al alumno",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Trae el mensaje listo para enviarle al alumno por " +
                "WhatsApp antes de su clase."
            enableVibration(true)
        }
        nm.createNotificationChannel(canalAvisoAlumno)

        val canalReservas = NotificationChannel(
            RESERVAS_NUEVAS,
            "Reservas de clase",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Aviso cuando un alumno aparta una clase desde la " +
                "página web de agenda."
            enableVibration(true)
        }
        nm.createNotificationChannel(canalReservas)

        val canalCancelaciones = NotificationChannel(
            CANCELACIONES,
            "Clases canceladas",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Aviso cuando un alumno pide cancelar una clase desde " +
                "su página de agenda."
            enableVibration(true)
        }
        nm.createNotificationChannel(canalCancelaciones)
    }
}
