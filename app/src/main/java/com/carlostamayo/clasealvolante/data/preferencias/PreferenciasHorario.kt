package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.ModoOferta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek

/**
 * Las horas en las que el instructor atiende, día por día, cuánto dura cada
 * clase y el margen que necesita entre un alumno y el siguiente.
 *
 * Vive en SharedPreferences y no en Firestore por dos razones: el cálculo de
 * disponibilidad corre en el teléfono (donde también están las sesiones y los
 * vehículos), y el SyncWorker puede necesitarlo sin red.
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

    private val _modoPorTipo = MutableStateFlow(leerModos())
    val modoPorTipo: StateFlow<Map<TipoVehiculo, ModoOferta>> = _modoPorTipo

    /** Cuándo se ofrece cada tipo de clase en la página de reservas. */
    fun obtenerModoPorTipo(): Map<TipoVehiculo, ModoOferta> = _modoPorTipo.value

    fun obtenerModo(tipo: TipoVehiculo): ModoOferta =
        _modoPorTipo.value[tipo] ?: ModoOferta.SIEMPRE

    fun guardarModo(tipo: TipoVehiculo, modo: ModoOferta) {
        prefs.edit().putString(claveModo(tipo), modo.name).apply()
        _modoPorTipo.value = _modoPorTipo.value + (tipo to modo)
    }

    fun obtenerHorario(): HorarioSemanal = _horario.value

    fun guardarHorario(nuevo: HorarioSemanal) {
        prefs.edit().putString(KEY_HORARIO, nuevo.aTexto()).apply()
        _horario.value = nuevo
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
