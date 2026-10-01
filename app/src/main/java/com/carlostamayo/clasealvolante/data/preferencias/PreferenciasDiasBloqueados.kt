package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * Días que el instructor congeló: el sábado que viaja, el lunes del médico, el
 * puente que no va a trabajar.
 *
 * Un día congelado desaparece de la página de reservas —el alumno no ve ni un
 * bloque libre ese día— pero NO borra ni impide nada de lo que el instructor ya
 * tenga agendado: es un "no me ofrezcas más este día", no una cancelación.
 *
 * Vive en SharedPreferences por lo mismo que el horario: el cálculo de
 * disponibilidad corre en el teléfono y el SyncWorker lo necesita sin red. Se
 * guarda como una lista de fechas ISO separadas por coma
 * ("2026-10-23,2026-10-24") y las fechas que ya pasaron se descartan al leer,
 * para que la lista no crezca para siempre.
 *
 * También guarda HORAS congeladas de un día puntual ("el jueves 8 de 1 a
 * 1:59 p. m. no"): la hora 13 congela de 1:00 a 2:00. Mismo criterio que los
 * días: solo se dejan de ofrecer en la web; lo agendado sigue en pie.
 */
class PreferenciasDiasBloqueados(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _dias = MutableStateFlow(leer())

    /** Días congelados, de hoy en adelante. */
    val dias: StateFlow<Set<LocalDate>> = _dias

    private val _horas = MutableStateFlow(leerHoras())

    /** Horas congeladas por fecha (0–23, cada una de :00 a :59), de hoy en adelante. */
    val horas: StateFlow<Map<LocalDate, Set<Int>>> = _horas

    fun horasBloqueadas(): Map<LocalDate, Set<Int>> = _horas.value

    /** Congela o descongela la [hora] de [fecha]. Devuelve true si quedó congelada. */
    fun alternarHora(fecha: LocalDate, hora: Int): Boolean {
        val actuales = _horas.value[fecha].orEmpty()
        val queda = hora !in actuales
        val nuevas = if (queda) actuales + hora else actuales - hora
        guardarHoras(_horas.value + (fecha to nuevas))
        return queda
    }

    private fun guardarHoras(nuevas: Map<LocalDate, Set<Int>>) {
        val vigentes = horasVigentes(nuevas)
        prefs.edit()
            .putString(KEY_HORAS, horasATexto(vigentes))
            .putLong(KEY_MARCA, System.currentTimeMillis())
            .apply()
        _horas.value = vigentes
        alCambiar?.invoke()
    }

    private fun leerHoras(): Map<LocalDate, Set<Int>> =
        horasVigentes(horasDeTexto(prefs.getString(KEY_HORAS, null).orEmpty()))

    private fun horasVigentes(horas: Map<LocalDate, Set<Int>>): Map<LocalDate, Set<Int>> {
        val hoy = LocalDate.now()
        return horas.filter { (fecha, h) -> !fecha.isBefore(hoy) && h.isNotEmpty() }
    }

    fun bloqueados(): Set<LocalDate> = _dias.value

    fun estaBloqueado(fecha: LocalDate): Boolean = fecha in _dias.value

    fun bloquear(fecha: LocalDate) {
        if (estaBloqueado(fecha)) return
        guardar(_dias.value + fecha)
    }

    fun desbloquear(fecha: LocalDate) {
        if (!estaBloqueado(fecha)) return
        guardar(_dias.value - fecha)
    }

    /** Congela o descongela [fecha]. Devuelve true si quedó congelada. */
    fun alternar(fecha: LocalDate): Boolean {
        val quedaBloqueada = !estaBloqueado(fecha)
        if (quedaBloqueada) bloquear(fecha) else desbloquear(fecha)
        return quedaBloqueada
    }

    private fun guardar(nuevos: Set<LocalDate>) {
        val vigentes = soloVigentes(nuevos)
        prefs.edit()
            .putString(KEY_DIAS, aTexto(vigentes))
            .putLong(KEY_MARCA, System.currentTimeMillis())
            .apply()
        _dias.value = vigentes
        alCambiar?.invoke()
    }

    // ------------------------------------------------------------------
    // Respaldo en la nube (ver AgendaEnLaNube)
    // ------------------------------------------------------------------

    /** Se llama después de cada día que se congela o descongela, para subirlo. */
    var alCambiar: (() -> Unit)? = null

    /**
     * Cuándo se congeló o descongeló el último día (epoch millis); 0 si nunca.
     * Días congelados en versiones anteriores (sin marca) cuentan como 1, para
     * que se respalden en la primera sincronización.
     */
    fun marcaCambio(): Long =
        prefs.getLong(KEY_MARCA, if (prefs.getString(KEY_DIAS, null).isNullOrBlank()) 0L else 1L)

    /** Los días congelados vigentes, en el mismo texto que se guarda. */
    fun comoTexto(): String = aTexto(_dias.value)

    /** Las horas congeladas vigentes, en el mismo texto que se guarda. */
    fun horasComoTexto(): String = horasATexto(_horas.value)

    /** Pone lo que vino de la nube con su misma marca y sin avisar a [alCambiar]. */
    fun aplicarDesdeNube(texto: String, marca: Long, textoHoras: String = "") {
        val fechas = soloVigentes(deTexto(texto))
        val horas = horasVigentes(horasDeTexto(textoHoras))
        prefs.edit()
            .putString(KEY_DIAS, aTexto(fechas))
            .putString(KEY_HORAS, horasATexto(horas))
            .putLong(KEY_MARCA, marca)
            .apply()
        _dias.value = fechas
        _horas.value = horas
    }

    private fun aTexto(fechas: Set<LocalDate>): String =
        fechas.sorted().joinToString(",") { it.toString() }

    private fun deTexto(texto: String): Set<LocalDate> =
        texto.split(",")
            .mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
            .toSet()

    /**
     * Lee lo guardado. Una fecha corrupta se ignora en vez de tumbar la
     * lectura: vale más perder un día congelado que quedarse sin la lista.
     */
    private fun leer(): Set<LocalDate> {
        val texto = prefs.getString(KEY_DIAS, null).orEmpty()
        if (texto.isBlank()) return emptySet()
        return soloVigentes(deTexto(texto))
    }

    /** Un día que ya pasó no hay que seguirlo congelando. */
    private fun soloVigentes(fechas: Set<LocalDate>): Set<LocalDate> {
        val hoy = LocalDate.now()
        return fechas.filterTo(mutableSetOf()) { !it.isBefore(hoy) }
    }

    internal companion object {
        const val ARCHIVO = "dias_bloqueados"
        const val KEY_DIAS = "dias"
        const val KEY_HORAS = "horas"
        const val KEY_MARCA = "actualizado_en"

        /** {jueves 8 → [13, 14]} → "2026-10-08@13|14". Fechas separadas por coma. */
        fun horasATexto(horas: Map<LocalDate, Set<Int>>): String =
            horas.filterValues { it.isNotEmpty() }.toSortedMap()
                .map { (fecha, h) -> "$fecha@" + h.sorted().joinToString("|") }
                .joinToString(",")

        /** Lo contrario de [horasATexto]. Lo que no se entienda se ignora. */
        fun horasDeTexto(texto: String): Map<LocalDate, Set<Int>> =
            texto.split(",").mapNotNull { parte ->
                val fecha = runCatching { LocalDate.parse(parte.substringBefore('@').trim()) }
                    .getOrNull() ?: return@mapNotNull null
                val horas = parte.substringAfter('@', "").split("|")
                    .mapNotNull { it.trim().toIntOrNull()?.takeIf { h -> h in 0..23 } }
                    .toSet()
                if (horas.isEmpty()) null else fecha to horas
            }.toMap()
    }
}
