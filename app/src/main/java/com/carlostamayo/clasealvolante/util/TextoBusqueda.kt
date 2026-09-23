package com.carlostamayo.clasealvolante.util

import java.text.Normalizer

/**
 * Normalización para los cuadros de búsqueda de la app.
 *
 * El instructor escribe rápido y sin tildes ("munoz", "jose"), y los nombres
 * se guardan como los dictó el alumno ("Muñoz", "José"). Para que la búsqueda
 * encuentre igual, ambos lados se pasan por aquí antes de comparar: minúsculas,
 * sin tildes/diéresis y con la ñ convertida en n. Los espacios repetidos se
 * colapsan para que "juan  perez" también coincida.
 */
private val MARCAS_DIACRITICAS = Regex("""\p{M}+""")
private val ESPACIOS = Regex("""\s+""")

fun String.normalizarBusqueda(): String =
    Normalizer.normalize(this.trim().lowercase(), Normalizer.Form.NFD)
        .replace(MARCAS_DIACRITICAS, "")
        .replace(ESPACIOS, " ")

/**
 * True si [consulta] (ya normalizada con [normalizarBusqueda]) aparece en
 * alguno de los [campos], ignorando tildes, ñ y mayúsculas.
 */
fun coincideBusqueda(consulta: String, vararg campos: String): Boolean =
    campos.any { it.normalizarBusqueda().contains(consulta) }
