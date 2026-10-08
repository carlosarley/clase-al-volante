package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime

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
 * También guarda RANGOS congelados de un día puntual ("el jueves 8 de 9:00 a
 * 10:30 y de 3:00 a 4:00 p. m. no"): el instructor escribe desde qué hora y
 * hasta qué hora, las veces que quiera en el mismo día. Mismo criterio que los
 * días: solo se dejan de ofrecer en la web; lo agendado sigue en pie.
 */
class PreferenciasDiasBloqueados(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _dias = MutableStateFlow(leer())

    /** Días congelados, de hoy en adelante. */
    val dias: StateFlow<Set<LocalDate>> = _dias

    private val _rangos = MutableStateFlow(leerRangos())

    /** Rangos congelados por fecha, de hoy en adelante, ordenados por hora. */
    val rangos: StateFlow<Map<LocalDate, List<FranjaHoraria>>> = _rangos

    fun rangosCongelados(): Map<LocalDate, List<FranjaHoraria>> = _rangos.value

    /** Congela de [rango].inicio a [rango].fin en [fecha]. Un rango repetido no se duplica. */
    fun agregarRango(fecha: LocalDate, rango: FranjaHoraria) {
        val actuales = _rangos.value[fecha].orEmpty()
        if (rango in actuales || rango.fin <= rango.inicio) return
        guardarRangos(_rangos.value + (fecha to (actuales + rango).sortedBy { it.inicio }))
    }

    /** Descongela ese rango de [fecha]. */
    fun quitarRango(fecha: LocalDate, rango: FranjaHoraria) {
        val actuales = _rangos.value[fecha].orEmpty()
        if (rango !in actuales) return
        guardarRangos(_rangos.value + (fecha to actuales - rango))
    }

    private fun guardarRangos(nuevos: Map<LocalDate, List<FranjaHoraria>>) {
        val vigentes = rangosVigentes(nuevos)
        prefs.edit()
            .putString(KEY_HORAS, rangosATexto(vigentes))
            .putLong(KEY_MARCA, System.currentTimeMillis())
            .apply()
        _rangos.value = vigentes
        alCambiar?.invoke()
    }

    private fun leerRangos(): Map<LocalDate, List<FranjaHoraria>> =
        rangosVigentes(rangosDeTexto(prefs.getString(KEY_HORAS, null).orEmpty()))

    private fun rangosVigentes(
        rangos: Map<LocalDate, List<FranjaHoraria>>
    ): Map<LocalDate, List<FranjaHoraria>> {
        val hoy = LocalDate.now()
        return rangos.filter { (fecha, r) -> !fecha.isBefore(hoy) && r.isNotEmpty() }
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

    /** Los rangos congelados vigentes, en el mismo texto que se guarda. */
    fun horasComoTexto(): String = rangosATexto(_rangos.value)

    /** Pone lo que vino de la nube con su misma marca y sin avisar a [alCambiar]. */
    fun aplicarDesdeNube(texto: String, marca: Long, textoHoras: String = "") {
        val fechas = soloVigentes(deTexto(texto))
        val rangos = rangosVigentes(rangosDeTexto(textoHoras))
        prefs.edit()
            .putString(KEY_DIAS, aTexto(fechas))
            .putString(KEY_HORAS, rangosATexto(rangos))
            .putLong(KEY_MARCA, marca)
            .apply()
        _dias.value = fechas
        _rangos.value = rangos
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

        /**
         * {jueves 8 → [9:00–10:30, 15:00–16:00]} → "2026-10-08@09:00-10:30|15:00-16:00".
         * Fechas separadas por coma.
         */
        fun rangosATexto(rangos: Map<LocalDate, List<FranjaHoraria>>): String =
            rangos.filterValues { it.isNotEmpty() }.toSortedMap()
                .map { (fecha, r) ->
                    "$fecha@" + r.sortedBy { it.inicio }.joinToString("|") { it.aTexto() }
                }
                .joinToString(",")

        /**
         * Lo contrario de [rangosATexto]. Entiende también el formato viejo de
         * horas sueltas ("2026-10-08@13|14"): la hora 13 es de 1:00 a 2:00.
         * Lo que no se entienda se ignora.
         */
        fun rangosDeTexto(texto: String): Map<LocalDate, List<FranjaHoraria>> =
            texto.split(",").mapNotNull { parte ->
                val fecha = runCatching { LocalDate.parse(parte.substringBefore('@').trim()) }
                    .getOrNull() ?: return@mapNotNull null
                val rangos = parte.substringAfter('@', "").split("|")
                    .mapNotNull { rangoDeTexto(it.trim()) }
                    .distinct()
                    .sortedBy { it.inicio }
                if (rangos.isEmpty()) null else fecha to rangos
            }.toMap()

        private fun rangoDeTexto(texto: String): FranjaHoraria? {
            texto.toIntOrNull()?.let { h ->
                if (h !in 0..23) return null
                // La hora 23 no puede terminar a las 24:00: se corta a las 11:59 p. m.
                val fin = if (h == 23) LocalTime.of(23, 59) else LocalTime.of(h + 1, 0)
                return FranjaHoraria(LocalTime.of(h, 0), fin)
            }
            val partes = texto.split("-")
            if (partes.size != 2) return null
            val inicio = runCatching { LocalTime.parse(partes[0].trim()) }.getOrNull() ?: return null
            val fin = runCatching { LocalTime.parse(partes[1].trim()) }.getOrNull() ?: return null
            return if (fin > inicio) FranjaHoraria(inicio, fin) else null
        }
    }
}
