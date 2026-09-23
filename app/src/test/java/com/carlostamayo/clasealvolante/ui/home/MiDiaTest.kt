package com.carlostamayo.clasealvolante.ui.home

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class MiDiaTest {

    private val zona = ZoneId.of("America/Bogota")
    private val ahora = LocalDateTime.of(2026, 9, 23, 10, 0)

    private val ana = AlumnoEntity(
        id = 1, nombre = "Ana", telefono = "", direccion = "", profesion = "",
        clasesAsignadasCarro = 20, clasesPreviasCarro = 4
    )

    private var siguienteId = 1L

    private fun sesion(
        inicio: LocalDateTime,
        clases: Int = 2,
        estado: EstadoSesion = EstadoSesion.PROGRAMADA,
        tipo: TipoVehiculo = TipoVehiculo.CARRO
    ) = SesionConDetalle(
        sesion = SesionEntity(
            id = siguienteId++,
            alumnoId = ana.id,
            vehiculoId = null,
            fechaInicio = inicio.atZone(zona).toInstant().toEpochMilli(),
            numeroClases = clases,
            tipoClase = tipo,
            estado = estado
        ),
        alumno = ana,
        vehiculo = null
    )

    @Test
    fun `clasifica las clases de hoy segun la hora`() {
        val dia = armarMiDia(
            listOf(
                sesion(ahora.withHour(7)),                  // 7:00–8:30, terminó
                sesion(ahora.withHour(9).withMinute(30)),   // 9:30–11:00, en curso
                sesion(ahora.withHour(14)),                 // 14:00, pendiente
                sesion(ahora.withHour(12), estado = EstadoSesion.CANCELADA),
                sesion(ahora.plusDays(1).withHour(7))       // mañana
            ),
            ahora, zona
        )

        assertEquals(
            listOf(MomentoClase.TERMINADA, MomentoClase.EN_CURSO, MomentoClase.PENDIENTE),
            dia.clases.map { it.momento }
        )
        assertEquals(9, dia.destacada!!.inicio.hour)
        assertEquals(2, dia.pendientesHoy)
    }

    @Test
    fun `una clase terminada sin cerrar cuenta como evidencia pendiente`() {
        val dia = armarMiDia(
            listOf(
                sesion(ahora.withHour(6)),
                sesion(ahora.withHour(7).withMinute(30), estado = EstadoSesion.TOMADA)
            ),
            ahora, zona
        )
        assertEquals(1, dia.evidenciasPendientes)
    }

    @Test
    fun `si hoy ya no queda nada muestra la siguiente de otro dia`() {
        val manana = sesion(ahora.plusDays(2).withHour(8))
        val dia = armarMiDia(listOf(sesion(ahora.withHour(6)), manana), ahora, zona)
        assertNull(dia.destacada)
        assertEquals(manana.sesion.id, dia.siguienteOtroDia!!.detalle.sesion.id)
    }

    @Test
    fun `el avance suma previas y clases tomadas del mismo tipo`() {
        val dia = armarMiDia(
            listOf(
                sesion(ahora.minusDays(3), clases = 3, estado = EstadoSesion.TOMADA),
                sesion(ahora.minusDays(2), clases = 2, estado = EstadoSesion.TOMADA, tipo = TipoVehiculo.MOTO),
                sesion(ahora.withHour(15))
            ),
            ahora, zona
        )
        val deHoy = dia.clases.single()
        assertEquals(4 + 3, deHoy.clasesTomadas)
        assertEquals(20, deHoy.clasesAsignadas)
    }

    @Test
    fun `texto relativo en minutos y horas`() {
        assertEquals("ahora", textoRelativo(ahora, ahora))
        assertEquals("en 25 min", textoRelativo(ahora, ahora.plusMinutes(25)))
        assertEquals("en 1 h 10 min", textoRelativo(ahora, ahora.plusMinutes(70)))
        assertEquals("en 2 h", textoRelativo(ahora, ahora.plusHours(2)))
        assertTrue(textoRelativo(ahora, ahora.minusMinutes(5)) == "hace 5 min")
    }
}
