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

/** Formato "6:30 a. m." usado en los mensajes al alumno. */
private val FORMATO_HORA = SimpleDateFormat("h:mm a", Locale("es", "CO"))

/**
 * Arma el texto que se le manda al alumno reemplazando los comodines de la
 * plantilla configurable ([PreferenciasNotificacion.PLANTILLA_AVISO_POR_DEFECTO]).
 *
 *   {alumno}  → nombre de pila del alumno
 *   {hora}    → hora de la clase ("8:30 a. m.")
 *   {listo}   → hora a la que debe estar listo ("8:00 a. m.")
 *   {minutos} → cuántos minutos antes debe estar listo
 */
object MensajeAviso {

    fun construir(
        plantilla: String,
        alumnoNombre: String,
        fechaInicioMillis: Long,
        minutosListoAntes: Int
    ): String {
        // Solo el primer nombre: "Hola Juan" suena mejor que el nombre completo.
        val nombrePila = alumnoNombre.trim().substringBefore(' ').ifBlank { "" }
        val hora = FORMATO_HORA.format(Date(fechaInicioMillis))
        val listo = FORMATO_HORA.format(
            Date(fechaInicioMillis - minutosListoAntes * 60_000L)
        )
        return plantilla
            .replace("{alumno}", nombrePila)
            .replace("{hora}", hora)
            .replace("{listo}", listo)
            .replace("{minutos}", minutosListoAntes.toString())
            // Si la plantilla quedó con "Hola  👋" por un nombre vacío,
            // colapsamos los espacios dobles.
            .replace(Regex(" {2,}"), " ")
            .trim()
    }
}

/**
 * Programa la alarma que, [PreferenciasNotificacion.obtenerMinutosAvisoAlumno]
 * minutos antes de cada clase, le recuerda al instructor mandarle el mensaje al
 * alumno. La notificación trae el texto ya redactado y un botón que abre
 * WhatsApp con el mensaje puesto: el instructor solo da "Enviar".
 *
 * No manda el mensaje por su cuenta a propósito. Android no permite que una app
 * escriba en WhatsApp sin intervención del usuario, y el permiso para mandar
 * SMS en silencio está reservado a la app de mensajería por defecto del
 * teléfono (Google Play rechaza las demás).
 *
 * Es independiente de [RecordatorioClase], que avisa al INSTRUCTOR que se
 * acerca la clase: son dos alarmas distintas, con minutos distintos.
 */
class AvisoAlumno(
    private val context: Context,
    private val preferencias: PreferenciasNotificacion
) {

    private val alarmas: AlarmManager? = context.getSystemService()

    /**
     * Agenda el aviso. No hace nada si el instructor apagó el aviso, si el
     * alumno no tiene teléfono (sin número el botón de WhatsApp no sirve) o si
     * la clase ya está más cerca que el intervalo configurado.
     */
    fun programar(
        sesionId: Long,
        fechaInicioMillis: Long,
        alumnoNombre: String,
        alumnoTelefono: String
    ) {
        val am = alarmas ?: return
        // Apagado: se quita el que hubiera quedado de antes, así reprogramar
        // tras apagarlo limpia las alarmas ya puestas.
        if (!preferencias.avisoEstaActivo()) {
            cancelar(sesionId)
            return
        }
        if (alumnoTelefono.isBlank()) return

        val minutosAntes = preferencias.obtenerMinutosAvisoAlumno()
        val dispararEn = fechaInicioMillis - minutosAntes * 60_000L
        if (dispararEn <= System.currentTimeMillis()) return

        val mensaje = MensajeAviso.construir(
            plantilla = preferencias.obtenerPlantillaAviso(),
            alumnoNombre = alumnoNombre,
            fechaInicioMillis = fechaInicioMillis,
            minutosListoAntes = preferencias.obtenerMinutosListoAntes()
        )

        am.programar(
            dispararEn,
            pendingIntent(sesionId, alumnoNombre, alumnoTelefono, mensaje, minutosAntes)
        )
    }

    fun cancelar(sesionId: Long) {
        val am = alarmas ?: return
        // Mismo requestCode + misma action + misma clase ⇒ AlarmManager
        // identifica cuál cancelar sin necesidad de los extras.
        am.cancel(pendingIntent(sesionId, "", "", "", 0))
    }

    private fun pendingIntent(
        sesionId: Long,
        alumnoNombre: String,
        alumnoTelefono: String,
        mensaje: String,
        minutosAntes: Int
    ): PendingIntent {
        val intent = Intent(context, AvisoAlumnoReceiver::class.java).apply {
            action = ACTION
            putExtra(AvisoAlumnoReceiver.EXTRA_SESION_ID, sesionId)
            putExtra(AvisoAlumnoReceiver.EXTRA_ALUMNO_NOMBRE, alumnoNombre)
            putExtra(AvisoAlumnoReceiver.EXTRA_ALUMNO_TELEFONO, alumnoTelefono)
            putExtra(AvisoAlumnoReceiver.EXTRA_MENSAJE, mensaje)
            putExtra(AvisoAlumnoReceiver.EXTRA_MINUTOS_ANTES, minutosAntes)
        }
        return PendingIntent.getBroadcast(
            context,
            sesionId.toInt(),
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
        private const val ACTION = "com.carlostamayo.clasealvolante.AVISO_ALUMNO"
    }
}
