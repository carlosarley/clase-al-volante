package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import java.time.LocalDateTime
import java.time.ZoneId

/** Datos de ejemplo para las capturas: un día normal del instructor. */
object Muestras {
    val zona: ZoneId = ZoneId.systemDefault()

    /** Martes 23 de septiembre de 2026, 9:40 a. m. */
    val ahora: LocalDateTime = LocalDateTime.of(2026, 9, 23, 9, 40)

    val carro = VehiculoEntity(id = 1, tipo = TipoVehiculo.CARRO, placa = "JKL482")
    val moto = VehiculoEntity(id = 2, tipo = TipoVehiculo.MOTO, placa = "XYZ12F")

    val ana = AlumnoEntity(
        id = 1, nombre = "Ana María Rojas", telefono = "3001234567",
        direccion = "Cra 7 # 45-10, Chapinero", profesion = "Docente",
        clasesAsignadasCarro = 20, clasesPreviasCarro = 6,
        valorPaquete = 1_200_000, categoriaCarro = "B1"
    )
    val julian = AlumnoEntity(
        id = 2, nombre = "Julián Pérez", telefono = "3109876543",
        direccion = "Cl 80 # 20-15", profesion = "Estudiante",
        clasesAsignadasMoto = 10, categoriaMoto = "A2"
    )
    val sofia = AlumnoEntity(
        id = 3, nombre = "Sofía Gómez Castaño", telefono = "3155550000",
        direccion = "Av. Boyacá # 64-30", profesion = "Contadora",
        clasesAsignadasCarro = 15, clasesPreviasCarro = 12, categoriaCarro = "B1"
    )

    private var id = 1L

    fun sesion(
        alumno: AlumnoEntity,
        inicio: LocalDateTime,
        clases: Int = 2,
        tipo: TipoVehiculo = TipoVehiculo.CARRO,
        estado: EstadoSesion = EstadoSesion.PROGRAMADA
    ) = SesionConDetalle(
        sesion = SesionEntity(
            id = id++,
            alumnoId = alumno.id,
            vehiculoId = if (tipo == TipoVehiculo.MOTO) moto.id else carro.id,
            fechaInicio = inicio.atZone(zona).toInstant().toEpochMilli(),
            numeroClases = clases,
            tipoClase = tipo,
            estado = estado
        ),
        alumno = alumno,
        vehiculo = if (tipo == TipoVehiculo.MOTO) moto else carro
    )

    private val hoy = ahora.toLocalDate()

    val sesionesDelDia: List<SesionConDetalle> = listOf(
        sesion(ana, hoy.atTime(6, 0), estado = EstadoSesion.TOMADA),
        sesion(sofia, hoy.atTime(7, 45)),
        sesion(julian, hoy.atTime(9, 30), tipo = TipoVehiculo.MOTO),
        sesion(ana, hoy.atTime(11, 30), clases = 3),
        sesion(sofia, hoy.atTime(14, 30))
    )
}
