package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.ui.calendario.celdasDelMes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * Lo que pidió Carlos al ver dos tarjetas de "2 clases" donde el alumno quería
 * una de 4, más las piezas puras de congelar horas, el calendario con días del
 * mes vecino y el historial que ve el alumno.
 */
class ReservasSeguidasTest {

    private val zona = ZoneId.of("America/Bogota")
    private val dia = LocalDate.of(2026, 10, 8)

    private fun reserva(id: String, h: Int, m: Int, n: Int = 2, token: String = "TOK") =
        ReservaPendiente(
            id = id, nombre = "Laura", telefono = "300", fecha = dia,
            inicio = LocalTime.of(h, m), numeroClases = n,
            tipoClase = TipoVehiculo.CARRO, notas = "", token = token,
            createdAt = 0L, minutosPorClase = 45
        )

    @Test
    fun `dos reservas seguidas del mismo alumno salen como una de 4`() {
        val grupos = agruparSeguidas(listOf(reserva("b", 8, 30), reserva("a", 7, 0)))

        assertEquals(1, grupos.size)
        assertEquals(4, grupos.single().numeroClases)
        assertEquals(LocalTime.of(7, 0), grupos.single().inicio)
        assertEquals(listOf("a", "b"), grupos.single().ids)
    }

    @Test
    fun `no junta reservas con hueco ni de alumnos distintos`() {
        val grupos = agruparSeguidas(
            listOf(reserva("a", 7, 0), reserva("b", 9, 0), reserva("c", 8, 30, token = "OTRO"))
        )
        assertEquals(3, grupos.size)
    }

    private fun sesion(h: Int, m: Int, n: Int, estado: EstadoSesion = EstadoSesion.PROGRAMADA) =
        SesionEntity(
            id = 9, alumnoId = 1, vehiculoId = null,
            fechaInicio = dia.atTime(h, m).atZone(zona).toInstant().toEpochMilli(),
            numeroClases = n, minutosPorClase = 45, estado = estado
        )

    private fun millis(h: Int, m: Int) = dia.atTime(h, m).atZone(zona).toInstant().toEpochMilli()

    @Test
    fun `al aprobar encuentra la clase que termina justo donde arranca la nueva`() {
        val pegada = claseContigua(
            listOf(sesion(7, 0, 2)), millis(8, 30), millis(10, 0), TipoVehiculo.CARRO, 45
        )
        assertEquals(9L, pegada?.id)
    }

    @Test
    fun `una clase cancelada o separada no se alarga`() {
        assertNull(
            claseContigua(
                listOf(sesion(7, 0, 2, EstadoSesion.CANCELADA), sesion(11, 0, 2)),
                millis(8, 30), millis(10, 0), TipoVehiculo.CARRO, 45
            )
        )
    }

    @Test
    fun `los rangos congelados van y vuelven del texto guardado`() {
        val rangos = mapOf(
            dia to listOf(FranjaHoraria.de(13, 0, 14, 30), FranjaHoraria.de(9, 0, 10, 0)),
            dia.plusDays(1) to listOf(FranjaHoraria.de(7, 0, 8, 0))
        )
        val texto = PreferenciasDiasBloqueados.rangosATexto(rangos)

        assertEquals("2026-10-08@09:00-10:00|13:00-14:30,2026-10-09@07:00-08:00", texto)
        assertEquals(
            rangos.mapValues { (_, r) -> r.sortedBy { it.inicio } },
            PreferenciasDiasBloqueados.rangosDeTexto(texto)
        )
        assertEquals(
            emptyMap<LocalDate, List<FranjaHoraria>>(),
            PreferenciasDiasBloqueados.rangosDeTexto("basura@99")
        )
    }

    @Test
    fun `septiembre de 2026 se completa con los primeros dias de octubre`() {
        val celdas = celdasDelMes(YearMonth.of(2026, 9))

        assertEquals(LocalDate.of(2026, 8, 31), celdas.first())
        assertEquals(LocalDate.of(2026, 10, 4), celdas.last())
        assertEquals(DayOfWeek.MONDAY, celdas.first().dayOfWeek)
        assertEquals(0, celdas.size % 7)
    }

    @Test
    fun `el historial del alumno trae tomadas y canceladas con su motivo`() {
        val historial = historialParaWeb(
            listOf(
                sesion(7, 0, 2, EstadoSesion.TOMADA),
                sesion(9, 0, 2, EstadoSesion.CANCELADA).copy(motivoCancelacion = "Viaje"),
                sesion(11, 0, 2)
            ),
            zona
        )

        assertEquals(listOf("CANCELADA", "TOMADA"), historial.map { it["estado"] })
        assertEquals("Viaje", historial.first()["motivo"])
        assertEquals("09:00", historial.first()["inicio"])
    }
}
