package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.widget.Toast

/**
 * Redacta el mensaje con el link personal de reservas de un alumno.
 *
 * El link NO es genérico: lleva el token del alumno
 * (`/agenda?ref=<uid>&t=<token>`), así que solo sirve para él. Quien lo arme
 * es [com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository];
 * aquí solo se redacta el texto. Abrir el chat es cosa de
 * `ContactoLauncher.whatsApp(telefono, mensaje)`, que respeta la preferencia
 * WhatsApp / WhatsApp Business del instructor y pregunta si no la hay.
 */
object LinkAgenda {

    /** Texto del aviso cuando no se pudo armar el link (sin sesión o sin red). */
    const val MENSAJE_FALLO =
        "No se pudo generar el link. Revisa tu conexión e intenta de nuevo."

    /** Texto con el que se comparte, ya con el link al final. */
    fun mensaje(url: String, nombreAlumno: String? = null): String {
        val saludo = nombreAlumno
            ?.trim()
            ?.substringBefore(' ')
            ?.takeIf { it.isNotBlank() }
            ?.let { "Hola $it 👋 " }
            ?: ""
        return saludo +
            "Aparta tu clase de conducción escogiendo el horario que más te " +
            "sirva 👇\n\nEste enlace es solo tuyo, no lo compartas.\n\n$url"
    }

    /** Aviso cuando no se pudo armar el link (sin sesión o sin red). */
    fun avisarFallo(context: Context) {
        Toast.makeText(context, MENSAJE_FALLO, Toast.LENGTH_LONG).show()
    }
}
