package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.domain.agenda.ModoOferta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek

/**
 * Las horas en las que el instructor atiende, día por día, cuánto dura cada
 * clase y el margen que necesita entre un alumno y el siguiente.
 *
 * Se lee de SharedPreferences por dos razones: el cálculo de disponibilidad
 * corre en el teléfono (donde también están las sesiones y los vehículos), y
 * el SyncWorker puede necesitarlo sin red. Además se respalda en la nube
 * ([com.carlostamayo.clasealvolante.data.remote.AgendaEnLaNube]) para que no
 * se pierda al reinstalar la app o cambiar de celular.
 */
class PreferenciasHorario(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _horario = MutableStateFlow(leerHorario())
    val horario: StateFlow<HorarioSemanal> = _horario

    private val _margenMinutos = MutableStateFlow(leerMargen())
    val margenMinutos: StateFlow<Int> = _margenMinutos

    private val _minutosPorClase = MutableStateFlow(leerMinutosPorClase())
    val minutosPorClase: StateFlow<Int> = _minutosPorClase

    private val _pasoInicio = MutableStateFlow(leerPasoInicio())
    /** Cada cuántos minutos del reloj arranca una clase en la web (0 = libre). */
    val pasoInicioMinutos: StateFlow<Int> = _pasoInicio

    private val _minClases = MutableStateFlow(leerMinClases())
    /** Mínimo de clases seguidas que un alumno puede apartar desde la web. */
    val minClasesPorReserva: StateFlow<Int> = _minClases

    private val _topeDiario = MutableStateFlow(leerTopeDiario())
    /**
     * Máximo de clases que un alumno puede apartar desde la web en un mismo
     * día ([LimitesReserva.SIN_TOPE_DIARIO] = sin tope).
     */
    val topeDiarioPorAlumno: StateFlow<Int> = _topeDiario

    private val _porBloques = MutableStateFlow(prefs.getBoolean(KEY_POR_BLOQUES, false))
    /** Ofrecer bloques de la reserva mínima (7:00–8:30, 8:30–10:00…) en la web. */
    val porBloques: StateFlow<Boolean> = _porBloques

    private val _modoPorTipo = MutableStateFlow(leerModos())
    val modoPorTipo: StateFlow<Map<TipoVehiculo, ModoOferta>> = _modoPorTipo

    /** Cuándo se ofrece cada tipo de clase en la página de reservas. */
    fun obtenerModoPorTipo(): Map<TipoVehiculo, ModoOferta> = _modoPorTipo.value

    fun obtenerModo(tipo: TipoVehiculo): ModoOferta =
        _modoPorTipo.value[tipo] ?: ModoOferta.SIEMPRE

    fun guardarModo(tipo: TipoVehiculo, modo: ModoOferta) {
        prefs.edit().putString(claveModo(tipo), modo.name).apply()
        _modoPorTipo.value = _modoPorTipo.value + (tipo to modo)
        marcarCambio()
    }

    fun obtenerHorario(): HorarioSemanal = _horario.value

    fun guardarHorario(nuevo: HorarioSemanal) {
        prefs.edit().putString(KEY_HORARIO, nuevo.aTexto()).apply()
        _horario.value = nuevo
        marcarCambio()
    }

    // ------------------------------------------------------------------
    // Respaldo en la nube (ver AgendaEnLaNube)
    // ------------------------------------------------------------------

    /** Se llama después de cada cambio hecho por el instructor, para subirlo. */
    var alCambiar: (() -> Unit)? = null

    /**
     * Cuándo cambió el instructor algo del horario (epoch millis); 0 si nunca.
     * Un horario guardado por versiones anteriores (sin marca) cuenta como 1:
     * es un cambio real, aunque viejo, y así se respalda en la primera
     * sincronización en vez de quedarse solo en el teléfono.
     */
    fun marcaCambio(): Long {
        val anterior = if (TODAS_LAS_CLAVES.any { prefs.contains(it) }) 1L else 0L
        return prefs.getLong(KEY_MARCA, anterior)
    }

    /** De qué cuenta es la configuración guardada en este teléfono. */
    fun dueno(): String? = prefs.getString(KEY_DUENO, null)

    fun fijarDueno(uid: String) {
        prefs.edit().putString(KEY_DUENO, uid).apply()
    }

    /**
     * Pone lo que vino de la nube, con su misma marca de tiempo (así no se
     * vuelve a subir) y sin avisar a [alCambiar].
     */
    fun aplicarDesdeNube(
        horario: HorarioSemanal,
        margen: Int,
        minutosPorClase: Int,
        modos: Map<TipoVehiculo, ModoOferta>,
        marca: Long,
        pasoInicioMinutos: Int = HorarioSemanal.PASO_INICIO_PREDETERMINADO,
        minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        porBloques: Boolean = false,
        topeDiario: Int = LimitesReserva.SIN_TOPE_DIARIO
    ) {
        val minimoLimpio = LimitesReserva.minClasesValido(minClasesPorReserva)
        val topeLimpio = LimitesReserva.topeDiarioValido(topeDiario, minimoLimpio)
        val pasoLimpio = HorarioSemanal.pasoInicioValido(pasoInicioMinutos)
        val margenLimpio = margen.coerceIn(0, MAX_MARGEN)
        val minutosLimpio = minutosPorClase.coerceIn(
            HorarioSemanal.MIN_MINUTOS_POR_CLASE,
            HorarioSemanal.MAX_MINUTOS_POR_CLASE
        )
        val todosLosModos = MODOS_POR_DEFECTO + modos
        prefs.edit().apply {
            putString(KEY_HORARIO, horario.aTexto())
            putInt(KEY_MARGEN, margenLimpio)
            putInt(KEY_MINUTOS_POR_CLASE, minutosLimpio)
            putInt(KEY_PASO_INICIO, pasoLimpio)
            putInt(KEY_MIN_CLASES, minimoLimpio)
            putBoolean(KEY_POR_BLOQUES, porBloques)
            putInt(KEY_TOPE_DIARIO, topeLimpio)
            todosLosModos.forEach { (tipo, modo) -> putString(claveModo(tipo), modo.name) }
            putLong(KEY_MARCA, marca)
        }.apply()
        _horario.value = horario
        _margenMinutos.value = margenLimpio
        _minutosPorClase.value = minutosLimpio
        _pasoInicio.value = pasoLimpio
        _minClases.value = minimoLimpio
        _porBloques.value = porBloques
        _topeDiario.value = topeLimpio
        _modoPorTipo.value = todosLosModos
    }

    fun obtenerPorBloques(): Boolean = _porBloques.value

    fun guardarPorBloques(activo: Boolean) {
        prefs.edit().putBoolean(KEY_POR_BLOQUES, activo).apply()
        _porBloques.value = activo
        marcarCambio()
    }

    fun obtenerPasoInicioMinutos(): Int = _pasoInicio.value

    fun guardarPasoInicioMinutos(minutos: Int) {
        val limpio = HorarioSemanal.pasoInicioValido(minutos)
        prefs.edit().putInt(KEY_PASO_INICIO, limpio).apply()
        _pasoInicio.value = limpio
        marcarCambio()
    }

    fun obtenerMinClasesPorReserva(): Int = _minClases.value

    fun guardarMinClasesPorReserva(minimo: Int) {
        val limpio = LimitesReserva.minClasesValido(minimo)
        // Si el tope diario quedó por debajo del mínimo nuevo, sube con él.
        val tope = LimitesReserva.topeDiarioValido(_topeDiario.value, limpio)
        prefs.edit().putInt(KEY_MIN_CLASES, limpio).putInt(KEY_TOPE_DIARIO, tope).apply()
        _minClases.value = limpio
        _topeDiario.value = tope
        marcarCambio()
    }

    fun obtenerTopeDiarioPorAlumno(): Int = _topeDiario.value

    fun guardarTopeDiarioPorAlumno(tope: Int) {
        val limpio = LimitesReserva.topeDiarioValido(tope, _minClases.value)
        prefs.edit().putInt(KEY_TOPE_DIARIO, limpio).apply()
        _topeDiario.value = limpio
        marcarCambio()
    }

    private fun marcarCambio() {
        prefs.edit().putLong(KEY_MARCA, System.currentTimeMillis()).apply()
        alCambiar?.invoke()
    }

    /** Reemplaza las franjas de un solo día, dejando el resto de la semana igual. */
    fun guardarDia(dia: DayOfWeek, franjas: List<FranjaHoraria>) {
        val mapa = _horario.value.franjasPorDia.toMutableMap()
        val validas = franjas.filter { it.esValida }.sortedBy { it.inicio }
        if (validas.isEmpty()) mapa.remove(dia) else mapa[dia] = validas
        guardarHorario(HorarioSemanal(mapa))
    }

    /** Minutos de desplazamiento entre el fin de una clase y el inicio de la otra. */
    fun obtenerMargenMinutos(): Int = _margenMinutos.value

    fun guardarMargenMinutos(minutos: Int) {
        val limpio = minutos.coerceIn(0, MAX_MARGEN)
        prefs.edit().putInt(KEY_MARGEN, limpio).apply()
        _margenMinutos.value = limpio
        marcarCambio()
    }

    /**
     * Lo que dura cada clase nueva. Las ya agendadas conservan la duración con
     * la que se crearon.
     */
    fun obtenerMinutosPorClase(): Int = _minutosPorClase.value

    fun guardarMinutosPorClase(minutos: Int) {
        val limpio = minutos.coerceIn(
            HorarioSemanal.MIN_MINUTOS_POR_CLASE,
            HorarioSemanal.MAX_MINUTOS_POR_CLASE
        )
        prefs.edit().putInt(KEY_MINUTOS_POR_CLASE, limpio).apply()
        _minutosPorClase.value = limpio
        marcarCambio()
    }

    /**
     * Si nunca se ha guardado nada, arranca con [HorarioSemanal.PREDETERMINADO].
     * Si lo guardado quedó corrupto (o vacío por un borrado a mano), también
     * cae al predeterminado: publicar cero disponibilidad sin que el instructor
     * lo haya pedido sería peor.
     */
    private fun leerHorario(): HorarioSemanal {
        val texto = prefs.getString(KEY_HORARIO, null)
        if (texto.isNullOrBlank()) return HorarioSemanal.PREDETERMINADO
        val leido = HorarioSemanal.deTexto(texto)
        return if (leido.estaVacio()) HorarioSemanal.PREDETERMINADO else leido
    }

    private fun leerMargen(): Int =
        prefs.getInt(KEY_MARGEN, DEFAULT_MARGEN).coerceIn(0, MAX_MARGEN)

    private fun leerMinutosPorClase(): Int = prefs
        .getInt(KEY_MINUTOS_POR_CLASE, HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO)
        .coerceIn(HorarioSemanal.MIN_MINUTOS_POR_CLASE, HorarioSemanal.MAX_MINUTOS_POR_CLASE)

    private fun leerPasoInicio(): Int = HorarioSemanal.pasoInicioValido(
        prefs.getInt(KEY_PASO_INICIO, HorarioSemanal.PASO_INICIO_PREDETERMINADO)
    )

    private fun leerMinClases(): Int = LimitesReserva.minClasesValido(
        prefs.getInt(KEY_MIN_CLASES, LimitesReserva.MIN_CLASES_POR_RESERVA)
    )

    private fun leerTopeDiario(): Int = LimitesReserva.topeDiarioValido(
        prefs.getInt(KEY_TOPE_DIARIO, LimitesReserva.SIN_TOPE_DIARIO),
        leerMinClases()
    )

    private fun leerModos():Map<TipoVehiculo, ModoOferta> =
        TipoVehiculo.entries.associateWith { tipo ->
            val guardado = prefs.getString(claveModo(tipo), null)
            if (guardado == null) MODOS_POR_DEFECTO.getValue(tipo)
            else ModoOferta.deTexto(guardado)
        }

    private fun claveModo(tipo: TipoVehiculo) = "modo_oferta_${tipo.name}"

    companion object {
        private const val ARCHIVO = "preferencias_horario"
        private const val KEY_HORARIO = "horario_semanal"
        private const val KEY_MARGEN = "margen_minutos"
        private const val KEY_MINUTOS_POR_CLASE = "minutos_por_clase"
        private const val KEY_PASO_INICIO = "paso_inicio_minutos"
        private const val KEY_MIN_CLASES = "min_clases_por_reserva"
        private const val KEY_POR_BLOQUES = "agenda_por_bloques"
        private const val KEY_TOPE_DIARIO = "tope_diario_por_alumno"
        private const val KEY_MARCA = "agenda_actualizada_en"
        private const val KEY_DUENO = "agenda_dueno"
        private val TODAS_LAS_CLAVES = listOf(
            KEY_HORARIO, KEY_MARGEN, KEY_MINUTOS_POR_CLASE, KEY_PASO_INICIO, KEY_MIN_CLASES,
            KEY_POR_BLOQUES, KEY_TOPE_DIARIO,
            "modo_oferta_${TipoVehiculo.CARRO.name}", "modo_oferta_${TipoVehiculo.MOTO.name}"
        )

        /**
         * El carro es el vehículo del día a día; la moto sale solo cuando el
         * carro no puede circular. Es lo que hace el instructor en la práctica.
         */
        val MODOS_POR_DEFECTO: Map<TipoVehiculo, ModoOferta> = mapOf(
            TipoVehiculo.CARRO to ModoOferta.SIEMPRE,
            TipoVehiculo.MOTO to ModoOferta.SOLO_DE_RESPALDO
        )

        /** Media hora para moverse entre un alumno y el siguiente. */
        const val DEFAULT_MARGEN = 30
        const val MAX_MARGEN = 120

        /** Opciones de margen que se ofrecen en la UI. */
        val OPCIONES_MARGEN: List<Int> = listOf(0, 15, 30, 45, 60)
    }
}
