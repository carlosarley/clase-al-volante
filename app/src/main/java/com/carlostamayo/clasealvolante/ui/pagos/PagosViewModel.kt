package com.carlostamayo.clasealvolante.ui.pagos

import com.carlostamayo.clasealvolante.domain.cuenta.Deudor
import com.carlostamayo.clasealvolante.domain.cuenta.CuentaAlumno
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Payments
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.MetodoPago
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.relation.PagoConAlumno
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.PagoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Alumno activo con saldo pendiente (paquete − pagado). */
class PagosViewModel(
    private val pagoRepo: PagoRepository,
    private val alumnoRepo: AlumnoRepository
) : ViewModel() {

    private val mesActual = MutableStateFlow(YearMonth.now())
    val mes: Flow<YearMonth> = mesActual

    val alumnos: Flow<List<AlumnoEntity>> = alumnoRepo.observarAlumnos()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pagosDelMes: Flow<List<PagoConAlumno>> =
        mesActual.flatMapLatest { pagoRepo.observarMes(it) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val totalDelMes: Flow<Long> =
        mesActual.flatMapLatest { pagoRepo.totalMes(it) }

    /** Total del mes anterior al seleccionado, para comparar. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val totalMesAnterior: Flow<Long> =
        mesActual.flatMapLatest { pagoRepo.totalMes(it.minusMonths(1)) }

    /**
     * Alumnos activos con paquete definido y saldo pendiente: valorPaquete
     * menos lo pagado históricamente. Ordenados de mayor a menor deuda.
     */
    val deudores: Flow<List<Deudor>> = kotlinx.coroutines.flow.combine(
        alumnoRepo.observarActivos(),
        pagoRepo.totalesPorAlumno()
    ) { activos, totales ->
        CuentaAlumno.deudores(activos, totales.associate { it.alumnoId to it.total })
    }

    /**
     * Alumnos que terminaron su proceso en el mes seleccionado. Se filtra en
     * memoria (no es una lista grande y evita un DAO nuevo): mira el
     * `terminadoAt` y compara con el rango del mes actual.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val terminadosDelMes: Flow<List<AlumnoEntity>> =
        mesActual.flatMapLatest { ym ->
            alumnoRepo.observarTerminados().map { lista ->
                val zona = ZoneId.systemDefault()
                lista.filter { a ->
                    val t = a.terminadoAt ?: return@filter false
                    val mesDe = Instant.ofEpochMilli(t).atZone(zona).let {
                        YearMonth.of(it.year, it.month)
                    }
                    mesDe == ym
                }.sortedByDescending { it.terminadoAt ?: 0L }
            }
        }

    fun mesAnterior() { mesActual.value = mesActual.value.minusMonths(1) }
    fun mesSiguiente() { mesActual.value = mesActual.value.plusMonths(1) }

    fun registrar(alumnoId: Long, monto: Long, concepto: String, metodo: MetodoPago) {
        viewModelScope.launch {
            pagoRepo.guardar(
                PagoEntity(
                    alumnoId = alumnoId,
                    monto = monto,
                    fecha = System.currentTimeMillis(),
                    concepto = concepto,
                    metodo = metodo
                )
            )
        }
    }

    /** Reemplaza los campos editables del pago preservando id, fecha y firebaseId. */
    fun editar(
        original: PagoEntity,
        alumnoId: Long,
        monto: Long,
        concepto: String,
        metodo: MetodoPago
    ) {
        viewModelScope.launch {
            pagoRepo.actualizar(
                original.copy(
                    alumnoId = alumnoId,
                    monto = monto,
                    concepto = concepto,
                    metodo = metodo
                )
            )
        }
    }

    fun eliminar(pago: PagoEntity) {
        viewModelScope.launch { pagoRepo.eliminar(pago) }
    }

    companion object {
        fun factory(pagoRepo: PagoRepository, alumnoRepo: AlumnoRepository) = viewModelFactory {
            initializer { PagosViewModel(pagoRepo, alumnoRepo) }
        }
    }
}
