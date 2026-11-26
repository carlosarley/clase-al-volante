package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.repository.CancelacionPendiente
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.SlotDisponible
import com.carlostamayo.clasealvolante.ui.horario.PestanaHorarios
import com.carlostamayo.clasealvolante.ui.horario.SlotCard
import com.carlostamayo.clasealvolante.ui.horario.TarjetaHorasInicio
import com.carlostamayo.clasealvolante.ui.reservas.CancelacionCard
import com.carlostamayo.clasealvolante.ui.reservas.CancelacionConDetalle
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Horas de inicio redondas en "Agenda y horarios" y la petición de cambio de
 * hora en Reservas. A 340dp, que es donde se cortan los textos.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w340dp-h1400dp-xxhdpi")
class CambioHoraCapturasTest {

    @Test
    fun horas_de_inicio() = capturar("horario_horas_inicio") {
        PestanaHorarios(
            horario = HorarioSemanal.PREDETERMINADO,
            margen = 30,
            minutosPorClase = 45,
            modoPorTipo = emptyMap(),
            onModo = { _, _ -> },
            onAgregarFranja = {},
            onEditarFranja = { _, _ -> },
            onEliminarFranja = { _, _ -> },
            onCopiar = {},
            onMargen = {},
            onMinutosPorClase = {},
            pasoInicio = 30,
            onPasoInicio = {},
            minClases = 2,
            topeDiario = 4
        )
    }

    @Test
    fun agenda_por_bloques() = capturar("horario_por_bloques") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaHorasInicio(
                horario = HorarioSemanal(
                    mapOf(DayOfWeek.MONDAY to listOf(FranjaHoraria.de(7, 0, 13, 0)))
                ),
                minutosPorClase = 45,
                minClases = 2,
                margen = 0,
                porBloques = true,
                onPorBloques = {},
                pasoInicio = 30,
                onPasoInicio = {}
            )
            listOf(LocalTime.of(7, 0) to 8, LocalTime.of(11, 30) to 2).forEach { (hora, max) ->
                SlotCard(
                    slot = SlotDisponible(
                        fecha = LocalDate.of(2026, 10, 19),
                        inicio = hora,
                        maxClases = max,
                        tipo = TipoVehiculo.CARRO,
                        vehiculoId = 1,
                        placa = "ABC123",
                        minutosPorClase = 45,
                        cantidades = (2..max).toList()
                    ),
                    bloqueMinutos = 90
                )
            }
        }
    }

    @Test
    fun peticion_cambio_de_hora() = capturar("reservas_cambio_hora") {
        Box(Modifier.padding(16.dp)) {
            CancelacionCard(
                detalle = CancelacionConDetalle(
                    peticion = CancelacionPendiente(
                        id = "t_1",
                        token = "t",
                        sesionRef = "1",
                        motivo = "Me salió una cita médica",
                        createdAt = 0L,
                        nuevaFecha = LocalDate.of(2026, 10, 9),
                        nuevoInicio = LocalTime.of(10, 30)
                    ),
                    alumnoNombre = "Valentina Rojas",
                    cuando = "Mié 8 de octubre, 7:00 a. m. · 2 clases",
                    inicioClase = 0L,
                    nuevaHora = "Jue 9 de octubre, 10:30 a. m."
                ),
                onAceptar = {},
                onRechazar = {}
            )
        }
    }
}
