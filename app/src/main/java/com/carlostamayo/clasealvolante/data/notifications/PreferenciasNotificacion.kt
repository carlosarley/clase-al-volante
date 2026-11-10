package com.carlostamayo.clasealvolante.data.notifications

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Preferencias del instructor para los recordatorios: cuántos minutos antes de
 * cada clase quiere el aviso y a qué hora del día se le debe preguntar por las
 * evidencias pendientes del día. Se persiste en SharedPreferences (valores
 * únicos por dispositivo).
 */
class PreferenciasNotificacion(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _minutosAntes = MutableStateFlow(leerMinutos())
    val minutosAntes: StateFlow<Int> = _minutosAntes

    private val _evidenciaHora = MutableStateFlow(leerHoraEvidencia())
    val evidenciaHora: StateFlow<Int> = _evidenciaHora

    private val _evidenciaMinuto = MutableStateFlow(leerMinutoEvidencia())
    val evidenciaMinuto: StateFlow<Int> = _evidenciaMinuto

    private val _minutosAvisoAlumno = MutableStateFlow(leerMinutosAvisoAlumno())
    val minutosAvisoAlumno: StateFlow<Int> = _minutosAvisoAlumno

    private val _minutosListoAntes = MutableStateFlow(leerMinutosListoAntes())
    val minutosListoAntes: StateFlow<Int> = _minutosListoAntes

    private val _plantillaAviso = MutableStateFlow(leerPlantillaAviso())
    val plantillaAviso: StateFlow<String> = _plantillaAviso

    private val _resumenHora = MutableStateFlow(leerResumenHora())
    val resumenHora: StateFlow<Int> = _resumenHora

    private val _resumenMinuto = MutableStateFlow(leerResumenMinuto())
    val resumenMinuto: StateFlow<Int> = _resumenMinuto

    private val _resumenActivo = MutableStateFlow(
        prefs.getBoolean(KEY_RESUMEN_ACTIVO, true)
    )
    val resumenActivo: StateFlow<Boolean> = _resumenActivo

    private val _avisoActivo = MutableStateFlow(
        prefs.getBoolean(KEY_AVISO_ACTIVO, true)
    )
    /** Si se le ofrece al instructor mandarle el aviso al alumno antes de la clase. */
    val avisoActivo: StateFlow<Boolean> = _avisoActivo

    fun avisoEstaActivo(): Boolean = _avisoActivo.value

    fun guardarAvisoActivo(activo: Boolean) {
        prefs.edit().putBoolean(KEY_AVISO_ACTIVO, activo).apply()
        _avisoActivo.value = activo
    }

    /** Hora a la que llega el resumen con todos los alumnos del día. */
    fun obtenerResumenHora(): Int = _resumenHora.value
    fun obtenerResumenMinuto(): Int = _resumenMinuto.value
    fun resumenEstaActivo(): Boolean = _resumenActivo.value

    fun guardarResumenHora(hora: Int, minuto: Int) {
        val h = hora.coerceIn(0, 23)
        val m = minuto.coerceIn(0, 59)
        prefs.edit()
            .putInt(KEY_RESUMEN_HORA, h)
            .putInt(KEY_RESUMEN_MINUTO, m)
            .apply()
        _resumenHora.value = h
        _resumenMinuto.value = m
    }

    fun guardarResumenActivo(activo: Boolean) {
        prefs.edit().putBoolean(KEY_RESUMEN_ACTIVO, activo).apply()
        _resumenActivo.value = activo
    }

    /**
     * Texto del mensaje que se le manda al alumno. Se guarda en
     * SharedPreferences (no en Firestore) porque quien lo necesita es el
     * receiver de la alarma, que corre sin app abierta y sin red garantizada.
     */
    fun obtenerPlantillaAviso(): String = _plantillaAviso.value

    fun guardarPlantillaAviso(texto: String) {
        val limpio = texto.trim().ifBlank { PLANTILLA_AVISO_POR_DEFECTO }
        prefs.edit().putString(KEY_PLANTILLA_AVISO, limpio).apply()
        _plantillaAviso.value = limpio
    }

    fun obtenerMinutosAntes(): Int = _minutosAntes.value

    /** Cuánto antes de la clase se ofrece enviarle el aviso al alumno. */
    fun obtenerMinutosAvisoAlumno(): Int = _minutosAvisoAlumno.value

    fun guardarMinutosAvisoAlumno(minutos: Int) {
        val limpio = minutos.coerceIn(MIN_MINUTOS, MAX_MINUTOS)
        prefs.edit().putInt(KEY_AVISO_ALUMNO, limpio).apply()
        _minutosAvisoAlumno.value = limpio
    }

    /**
     * Cuántos minutos antes de la clase debe estar listo el alumno. Es el valor
     * que se le anuncia en el mensaje y el que ve en la página de reservas.
     */
    fun obtenerMinutosListoAntes(): Int = _minutosListoAntes.value

    fun guardarMinutosListoAntes(minutos: Int) {
        val limpio = minutos.coerceIn(0, MAX_MINUTOS)
        prefs.edit().putInt(KEY_LISTO_ANTES, limpio).apply()
        _minutosListoAntes.value = limpio
    }

    fun guardarMinutosAntes(minutos: Int) {
        val limpio = minutos.coerceIn(MIN_MINUTOS, MAX_MINUTOS)
        prefs.edit().putInt(KEY_MINUTOS, limpio).apply()
        _minutosAntes.value = limpio
    }

    fun obtenerHoraEvidencia(): Int = _evidenciaHora.value
    fun obtenerMinutoEvidencia(): Int = _evidenciaMinuto.value

    /** Actualiza la hora del recordatorio de evidencia (formato 24h). */
    fun guardarHoraEvidencia(hora: Int, minuto: Int) {
        val h = hora.coerceIn(0, 23)
        val m = minuto.coerceIn(0, 59)
        prefs.edit()
            .putInt(KEY_EVIDENCIA_HORA, h)
            .putInt(KEY_EVIDENCIA_MINUTO, m)
            .apply()
        _evidenciaHora.value = h
        _evidenciaMinuto.value = m
    }

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _minutosAntes.value = leerMinutos()
        _evidenciaHora.value = leerHoraEvidencia()
        _evidenciaMinuto.value = leerMinutoEvidencia()
        _minutosAvisoAlumno.value = leerMinutosAvisoAlumno()
        _minutosListoAntes.value = leerMinutosListoAntes()
        _plantillaAviso.value = leerPlantillaAviso()
        _resumenHora.value = leerResumenHora()
        _resumenMinuto.value = leerResumenMinuto()
        _resumenActivo.value = prefs.getBoolean(KEY_RESUMEN_ACTIVO, true)
        _avisoActivo.value = prefs.getBoolean(KEY_AVISO_ACTIVO, true)
    }

    private fun leerMinutos(): Int =
        prefs.getInt(KEY_MINUTOS, DEFAULT_MINUTOS).coerceIn(MIN_MINUTOS, MAX_MINUTOS)

    private fun leerHoraEvidencia(): Int =
        prefs.getInt(KEY_EVIDENCIA_HORA, DEFAULT_EVIDENCIA_HORA).coerceIn(0, 23)

    private fun leerMinutoEvidencia(): Int =
        prefs.getInt(KEY_EVIDENCIA_MINUTO, DEFAULT_EVIDENCIA_MINUTO).coerceIn(0, 59)

    private fun leerMinutosAvisoAlumno(): Int =
        prefs.getInt(KEY_AVISO_ALUMNO, DEFAULT_AVISO_ALUMNO)
            .coerceIn(MIN_MINUTOS, MAX_MINUTOS)

    private fun leerMinutosListoAntes(): Int =
        prefs.getInt(KEY_LISTO_ANTES, DEFAULT_LISTO_ANTES).coerceIn(0, MAX_MINUTOS)

    private fun leerResumenHora(): Int =
        prefs.getInt(KEY_RESUMEN_HORA, DEFAULT_RESUMEN_HORA).coerceIn(0, 23)

    private fun leerResumenMinuto(): Int =
        prefs.getInt(KEY_RESUMEN_MINUTO, DEFAULT_RESUMEN_MINUTO).coerceIn(0, 59)

    private fun leerPlantillaAviso(): String =
        prefs.getString(KEY_PLANTILLA_AVISO, null)?.takeIf { it.isNotBlank() }
            ?: PLANTILLA_AVISO_POR_DEFECTO

    companion object {
        private const val ARCHIVO = "preferencias_notificaciones"
        private const val KEY_MINUTOS = "minutos_antes"
        private const val KEY_EVIDENCIA_HORA = "evidencia_hora"
        private const val KEY_EVIDENCIA_MINUTO = "evidencia_minuto"
        private const val KEY_AVISO_ALUMNO = "aviso_alumno_minutos"
        private const val KEY_LISTO_ANTES = "listo_antes_minutos"
        private const val KEY_PLANTILLA_AVISO = "plantilla_aviso_alumno"
        private const val KEY_RESUMEN_HORA = "resumen_hora"
        private const val KEY_RESUMEN_MINUTO = "resumen_minuto"
        private const val KEY_RESUMEN_ACTIVO = "resumen_activo"
        private const val KEY_AVISO_ACTIVO = "aviso_alumno_activo"

        /** 6:00 a. m.: antes de la primera clase de la jornada más temprana. */
        const val DEFAULT_RESUMEN_HORA = 6
        const val DEFAULT_RESUMEN_MINUTO = 0

        /**
         * Mensaje por defecto para el alumno. Los comodines los reemplaza
         * [MensajeAviso.construir]:
         *   {alumno} nombre · {hora} hora de la clase · {listo} hora a la que
         *   debe estar listo · {minutos} minutos de anticipación.
         */
        const val PLANTILLA_AVISO_POR_DEFECTO =
            "Hola {alumno} 👋 Te recuerdo tu clase de conducción de hoy a las " +
                "{hora}. Recuerda estar listo {minutos} minutos antes, o sea a " +
                "las {listo}. ¡Nos vemos!"

        const val DEFAULT_MINUTOS = 40
        const val MIN_MINUTOS = 5
        const val MAX_MINUTOS = 240

        const val DEFAULT_EVIDENCIA_HORA = 21
        const val DEFAULT_EVIDENCIA_MINUTO = 0

        /** Una hora antes de la clase se ofrece avisarle al alumno. */
        const val DEFAULT_AVISO_ALUMNO = 60

        /** El alumno debe estar listo media hora antes. */
        const val DEFAULT_LISTO_ANTES = 30

        /** Opciones que se ofrecen en la UI. */
        val OPCIONES_MINUTOS: List<Int> = listOf(15, 30, 40, 60, 90, 120)

        /** Opciones de "debes estar listo N minutos antes". */
        val OPCIONES_LISTO_ANTES: List<Int> = listOf(15, 20, 30, 45, 60)
    }
}
