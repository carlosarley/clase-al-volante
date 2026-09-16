package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * Lleva la cuenta de a qué alumnos ya les mandaste el aviso hoy.
 *
 * Es memoria del día, no un dato del negocio: por eso vive en
 * SharedPreferences y se borra sola al cambiar la fecha. Sirve para que la
 * pantalla de avisos sepa por cuál seguir y para que el resumen de la mañana
 * deje de insistir cuando ya no queda nadie pendiente.
 *
 * Se marca cuando se ABRE WhatsApp, no cuando el alumno recibe: la app no
 * tiene forma de saber si le diste a enviar. Por eso se puede desmarcar a
 * mano si te arrepentiste o se te fue sin enviar.
 */
class AvisosEnviados(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _enviados = MutableStateFlow(leer())
    val enviados: StateFlow<Set<Long>> = _enviados

    /** Ids de sesión ya avisadas hoy. Vacío si cambió el día. */
    fun obtener(): Set<Long> {
        // Se relee por si el proceso llevaba abierto desde ayer.
        val vigentes = leer()
        if (vigentes != _enviados.value) _enviados.value = vigentes
        return vigentes
    }

    fun marcar(sesionId: Long) {
        val nuevos = obtener() + sesionId
        guardar(nuevos)
    }

    fun desmarcar(sesionId: Long) {
        val nuevos = obtener() - sesionId
        guardar(nuevos)
    }

    private fun guardar(ids: Set<Long>) {
        prefs.edit()
            .putString(KEY_FECHA, LocalDate.now().toString())
            .putStringSet(KEY_IDS, ids.map { it.toString() }.toSet())
            .apply()
        _enviados.value = ids
    }

    /**
     * Lee el set solo si es del día de hoy. Si la fecha guardada es de ayer,
     * devuelve vacío: los avisos de ayer no cuentan para la jornada de hoy.
     */
    private fun leer(): Set<Long> {
        val fecha = prefs.getString(KEY_FECHA, null)
        if (fecha != LocalDate.now().toString()) return emptySet()
        return prefs.getStringSet(KEY_IDS, emptySet())
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()
    }

    companion object {
        private const val ARCHIVO = "avisos_enviados"
        private const val KEY_FECHA = "fecha"
        private const val KEY_IDS = "sesiones"
    }
}
