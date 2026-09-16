package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.widget.Toast

/**
 * Manda por WhatsApp el link personal de reservas de un alumno.
 *
 * El link NO es genérico: lleva el token del alumno
 * (`/agenda?ref=<uid>&t=<token>`), así que solo sirve para él. Quien lo arme
 * es [com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository];
 * aquí solo se redacta el mensaje y se abre el chat.
 */
object LinkAgenda {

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

    /**
     * Abre WhatsApp con el chat del alumno y el mensaje puesto. Reutiliza
     * [AccionesContacto], que ya sabe normalizar números colombianos y caer al
     * navegador si no hay WhatsApp instalado.
     */
    fun enviarPorWhatsApp(
        context: Context,
        url: String,
        telefono: String,
        nombreAlumno: String
    ) {
        AccionesContacto.lanzarWhatsApp(
            context = context,
            telefono = telefono,
            mensaje = mensaje(url, nombreAlumno)
        )
    }

    /** Aviso cuando no se pudo armar el link (sin sesión o sin red). */
    fun avisarFallo(context: Context) {
        Toast.makeText(
            context,
            "No se pudo generar el link. Revisa tu conexión e intenta de nuevo.",
            Toast.LENGTH_LONG
        ).show()
    }
}
