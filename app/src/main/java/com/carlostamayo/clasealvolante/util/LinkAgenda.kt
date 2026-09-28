package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.widget.Toast

/**
 * Avisos alrededor del link personal de reservas de un alumno.
 *
 * El link NO es genérico: lleva el token del alumno
 * (`/agenda?ref=<uid>&t=<token>`), así que solo sirve para él. Quien lo arme
 * es [com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository];
 * el texto que lo acompaña es editable y lo redacta
 * [com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes.linkAgenda].
 * Abrir el chat es cosa de `ContactoLauncher.whatsApp(telefono, mensaje)`, que
 * respeta la preferencia WhatsApp / WhatsApp Business del instructor.
 */
object LinkAgenda {

    /** Texto del aviso cuando no se pudo armar el link (sin sesión o sin red). */
    const val MENSAJE_FALLO =
        "No se pudo generar el link. Revisa tu conexión e intenta de nuevo."

    /** Aviso cuando no se pudo armar el link (sin sesión o sin red). */
    fun avisarFallo(context: Context) {
        Toast.makeText(context, MENSAJE_FALLO, Toast.LENGTH_LONG).show()
    }
}
