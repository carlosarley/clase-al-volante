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
 */
class PreferenciasDiasBloqueados(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _dias = MutableStateFlow(leer())

    /** Días congelados, de hoy en adelante. */
    val dias: StateFlow<Set<LocalDate>> = _dias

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
            .putString(KEY_DIAS, vigentes.sorted().joinToString(",") { it.toString() })
            .apply()
        _dias.value = vigentes
    }

    /**
     * Lee lo guardado. Una fecha corrupta se ignora en vez de tumbar la
     * lectura: vale más perder un día congelado que quedarse sin la lista.
     */
    private fun leer(): Set<LocalDate> {
        val texto = prefs.getString(KEY_DIAS, null).orEmpty()
        if (texto.isBlank()) return emptySet()
        val leidas = texto.split(",")
            .mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
            .toSet()
        return soloVigentes(leidas)
    }

    /** Un día que ya pasó no hay que seguirlo congelando. */
    private fun soloVigentes(fechas: Set<LocalDate>): Set<LocalDate> {
        val hoy = LocalDate.now()
        return fechas.filterTo(mutableSetOf()) { !it.isBefore(hoy) }
    }

    private companion object {
        const val ARCHIVO = "dias_bloqueados"
        const val KEY_DIAS = "dias"
    }
}
