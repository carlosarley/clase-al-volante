package com.carlostamayo.clasealvolante.domain.cuenta

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity

/**
 * Plata del paquete de un alumno: cuánto vale, cuánto ha pagado y cuánto
 * debe. Es la única fuente de estas cuentas; la ficha del alumno, la lista de
 * deudores y el PDF la usan igual para que nunca muestren cifras distintas.
 */
data class SaldoDinero(
    /** Valor pactado del paquete en COP. 0 = no se definió. */
    val valorPaquete: Long,
    /** Suma histórica de sus pagos en COP. */
    val pagado: Long
) {
    val tienePaquete: Boolean get() = valorPaquete > 0

    /** Lo que falta por pagar. Nunca negativo: si pagó de más, debe 0. */
    val saldo: Long get() = (valorPaquete - pagado).coerceAtLeast(0)

    val pagadoCompleto: Boolean get() = tienePaquete && saldo == 0L

    /** 0f..1f para barras de progreso. Sin paquete definido es 0. */
    val fraccionPagada: Float
        get() = if (!tienePaquete) 0f
        else (pagado.toFloat() / valorPaquete).coerceIn(0f, 1f)

    /** Si hay algo que mostrar en la sección de dinero. */
    val hayMovimiento: Boolean get() = tienePaquete || pagado > 0
}

/**
 * Avance de un tipo de clase (carro o moto) contra lo asignado en el paquete.
 * [tomadas] incluye las previas a la app.
 */
data class ProgresoClases(
    val asignadas: Int,
    val tomadas: Int
) {
    val tienePaquete: Boolean get() = asignadas > 0
    val restantes: Int get() = (asignadas - tomadas).coerceAtLeast(0)
    val completo: Boolean get() = !tienePaquete || tomadas >= asignadas

    val fraccion: Float
        get() = if (!tienePaquete) 0f
        else (tomadas.toFloat() / asignadas).coerceIn(0f, 1f)
}

/** Un alumno activo que todavía debe plata. */
data class Deudor(
    val alumno: AlumnoEntity,
    val pagado: Long,
    val saldo: Long
)

object CuentaAlumno {

    /**
     * Alumnos con paquete definido y saldo pendiente, de mayor a menor deuda.
     * [pagadoPor] es el total pagado por id de alumno; quien no aparece no ha
     * pagado nada.
     */
    fun deudores(alumnos: List<AlumnoEntity>, pagadoPor: Map<Long, Long>): List<Deudor> =
        alumnos
            .map { SaldoDinero(it.valorPaquete, pagadoPor[it.id] ?: 0L) to it }
            .filter { (saldo, _) -> saldo.tienePaquete && saldo.saldo > 0 }
            .map { (saldo, alumno) -> Deudor(alumno, saldo.pagado, saldo.saldo) }
            .sortedByDescending { it.saldo }

    /**
     * True si el alumno ya tomó todas las clases de su paquete, en los dos
     * tipos. Un alumno sin paquete asignado nunca se da por terminado solo:
     * no hay contra qué comparar.
     */
    fun completoSuPaquete(
        alumno: AlumnoEntity,
        tomadasEnAppCarro: Int,
        tomadasEnAppMoto: Int
    ): Boolean {
        if (alumno.clasesAsignadasCarro + alumno.clasesAsignadasMoto <= 0) return false
        val carro = ProgresoClases(
            alumno.clasesAsignadasCarro, alumno.clasesPreviasCarro + tomadasEnAppCarro
        )
        val moto = ProgresoClases(
            alumno.clasesAsignadasMoto, alumno.clasesPreviasMoto + tomadasEnAppMoto
        )
        return carro.completo && moto.completo
    }
}
