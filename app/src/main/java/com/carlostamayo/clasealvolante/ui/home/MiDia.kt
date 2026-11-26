package com.carlostamayo.clasealvolante.ui.home

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** En qué punto del día está una clase respecto a "ahora". */
enum class MomentoClase { TERMINADA, EN_CURSO, PENDIENTE }

/** Una clase de hoy lista para pintar en la línea del día. */
data class ClaseDelDia(
    val detalle: SesionConDetalle,
    val inicio: LocalDateTime,
    val fin: LocalDateTime,
    val momento: MomentoClase,
    /** Clases de ese tipo que el alumno lleva (previas + tomadas en la app). */
    val clasesTomadas: Int,
    /** Clases de ese tipo en su paquete. 0 = sin paquete. */
    val clasesAsignadas: Int
) {
    val tipo: TipoVehiculo get() = detalle.sesion.tipoClase

    /**
     * La foto de evidencia solo se puede tomar desde la hora en que arranca la
     * clase: antes el alumno ni siquiera ha llegado y la foto no prueba nada.
     */
    val puedeTomarEvidencia: Boolean get() = momento != MomentoClase.PENDIENTE

    /** Ya terminó y nadie la cerró como tomada: le falta la foto de evidencia. */
    val sinEvidencia: Boolean
        get() = momento == MomentoClase.TERMINADA &&
            detalle.sesion.estado == EstadoSesion.PROGRAMADA
}

/** Todo lo que muestra el inicio sobre el día de trabajo. */
data class EstadoMiDia(
    val hoy: LocalDate,
    val clases: List<ClaseDelDia>,
    /** La que está en curso o, si no hay, la siguiente de hoy. */
    val destacada: ClaseDelDia?,
    /** Primera clase de un día posterior, para cuando hoy ya no queda nada. */
    val siguienteOtroDia: ClaseDelDia?
) {
    val evidenciasPendientes: Int get() = clases.count { it.sinEvidencia }
    val pendientesHoy: Int get() = clases.count { it.momento != MomentoClase.TERMINADA }
}

/**
 * Arma el estado del día a partir de todas las sesiones. Es una función pura
 * (recibe "ahora" en vez de leer el reloj) para poder probarla.
 */
fun armarMiDia(
    sesiones: List<SesionConDetalle>,
    ahora: LocalDateTime,
    zona: ZoneId = ZoneId.systemDefault()
): EstadoMiDia {
    val hoy = ahora.toLocalDate()
    val vivas = sesiones.filter { it.sesion.estado != EstadoSesion.CANCELADA }

    // Clases tomadas por (alumno, tipo) para el "clase X de Y". Una sesión
    // agrupa N clases, así que se suma numeroClases y no se cuentan sesiones.
    val tomadas = vivas
        .filter { it.sesion.estado == EstadoSesion.TOMADA }
        .groupBy({ it.alumno.id to it.sesion.tipoClase }, { it.sesion.numeroClases })
        .mapValues { (_, n) -> n.sum() }

    fun aClase(d: SesionConDetalle): ClaseDelDia {
        val inicio = LocalDateTime.ofInstant(Instant.ofEpochMilli(d.sesion.fechaInicio), zona)
        val fin = inicio.plusMinutes(d.sesion.duracionMinutos.toLong())
        val momento = when {
            d.sesion.estado == EstadoSesion.TOMADA || !fin.isAfter(ahora) -> MomentoClase.TERMINADA
            !inicio.isAfter(ahora) -> MomentoClase.EN_CURSO
            else -> MomentoClase.PENDIENTE
        }
        val tipo = d.sesion.tipoClase
        val (previas, asignadas) = when (tipo) {
            TipoVehiculo.CARRO -> d.alumno.clasesPreviasCarro to d.alumno.clasesAsignadasCarro
            TipoVehiculo.MOTO -> d.alumno.clasesPreviasMoto to d.alumno.clasesAsignadasMoto
        }
        return ClaseDelDia(
            detalle = d,
            inicio = inicio,
            fin = fin,
            momento = momento,
            clasesTomadas = previas + (tomadas[d.alumno.id to tipo] ?: 0),
            clasesAsignadas = asignadas
        )
    }

    val todas = vivas.map(::aClase).sortedBy { it.inicio }
    val deHoy = todas.filter { it.inicio.toLocalDate() == hoy }
    val destacada = deHoy.firstOrNull { it.momento == MomentoClase.EN_CURSO }
        ?: deHoy.firstOrNull { it.momento == MomentoClase.PENDIENTE }
    val siguienteOtroDia = todas.firstOrNull {
        it.inicio.toLocalDate().isAfter(hoy) && it.detalle.sesion.estado == EstadoSesion.PROGRAMADA
    }
    return EstadoMiDia(hoy, deHoy, destacada, siguienteOtroDia)
}

/** "ahora", "en 25 min", "en 1 h 10 min", "hace 5 min". */
fun textoRelativo(desde: LocalDateTime, hasta: LocalDateTime): String {
    val minutos = Duration.between(desde, hasta).toMinutes()
    val abs = kotlin.math.abs(minutos)
    val cuanto = when {
        abs < 1 -> return "ahora"
        abs < 60 -> "$abs min"
        abs % 60 == 0L -> "${abs / 60} h"
        else -> "${abs / 60} h ${abs % 60} min"
    }
    return if (minutos > 0) "en $cuanto" else "hace $cuanto"
}
