package com.carlostamayo.clasealvolante.domain.etapas

import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo

/**
 * Plan de teoría y taller por categoría de licencia (cantidad de clases
 * que el alumno debe completar para cumplir el programa).
 *
 * Categorías soportadas:
 *   A2:  10 teoría + 5 taller (moto)
 *   B1:  10 teoría + 5 taller (carro particular)
 *   C1:  10 teoría + 5 taller (carro público liviano)
 *   C2:  10 teoría + 5 taller (carro público pesado)
 *   C3:  15 teoría + 8 taller (carro carga pesada)
 *
 * Modalidad RECATEGORIZACION (ver `ModalidadAlumno`) usa siempre el plan fijo
 * `PLAN_RECATEGORIZACION` (5 teóricas, 0 taller) sin importar la categoría
 * destino. El `AlumnoTeoriaScreen` decide cuál usar según la modalidad.
 */
object ConfigTeoria {
    data class Plan(val teoria: Int, val taller: Int)

    private val A2 = Plan(teoria = 10, taller = 5)
    private val B1 = Plan(teoria = 10, taller = 5)
    private val C1 = Plan(teoria = 10, taller = 5)
    private val C2 = Plan(teoria = 10, taller = 5)
    private val C3 = Plan(teoria = 15, taller = 8)

    /** Plan único para alumnos en recategorización. */
    val PLAN_RECATEGORIZACION = Plan(teoria = 5, taller = 0)

    /** Plan para la categoría dada, o null si la categoría no está soportada. */
    fun para(categoria: String): Plan? {
        val cat = categoria.trim().uppercase()
        return when (cat) {
            "A2" -> A2
            "B1" -> B1
            "C1" -> C1
            "C2" -> C2
            "C3" -> C3
            else -> null
        }
    }

    /**
     * Resumen "completadas / total" para una categoría dada el conjunto de
     * clases ya registradas para esa categoría. Útil para mostrar progreso.
     */
    data class Progreso(val teoriaHechas: Int, val tallerHechas: Int, val plan: Plan) {
        val total: Int get() = plan.teoria + plan.taller
        val hechas: Int get() = teoriaHechas + tallerHechas
        val fraccion: Float get() = if (total == 0) 0f else hechas.toFloat() / total
        val completo: Boolean get() = hechas >= total
    }
}

/** Tipo de vehículo asociado a un texto de categoría. */
fun tipoDeCategoriaTeoria(categoria: String): TipoVehiculo? {
    val cat = categoria.trim().uppercase()
    return when {
        cat.startsWith("A") -> TipoVehiculo.MOTO
        cat.startsWith("B") || cat.startsWith("C") -> TipoVehiculo.CARRO
        else -> null
    }
}
