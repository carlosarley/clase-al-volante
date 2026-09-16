package com.carlostamayo.clasealvolante.domain.etapas

import androidx.compose.ui.graphics.Color
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo

/**
 * Las 6 etapas del proceso de un alumno. El orden importa: el `bit` se usa
 * para guardar el avance en `AlumnoEntity.etapas` (bitmask) y el `orden`
 * indica el flujo natural Teoría → Cierre.
 *
 * Cuando las 6 etapas están completadas el alumno se considera "Terminado"
 * (color verde) y la barra de progreso se llena en `EstadoEtapa.TERMINADO`.
 */
enum class EtapaAlumno(
    val orden: Int,
    val titulo: String,
    val color: Color
) {
    TEORIA(1, "Teoría", Color(0xFFE53935)),          // Rojo
    TALLER(2, "Taller", Color(0xFFFB8C00)),          // Naranja (sustituye amarillo: legible con texto blanco)
    EXAMEN_TEORICO(3, "Examen teórico", Color(0xFF7CB342)), // Verde lima (claro)
    VALIDACION(4, "Validación", Color(0xFF1E88E5)), // Azul
    CLASES(5, "Clases", Color(0xFF8E24AA)),         // Morado
    CIERRE(6, "Cierre", Color(0xFFD81B60));         // Fucsia

    /** Bit que ocupa la etapa dentro de `AlumnoEntity.etapas`. */
    val bit: Int get() = 1 shl (orden - 1)

    /** ¿Está marcada esta etapa en el bitmask dado? */
    fun completadaEn(bitmask: Int): Boolean = (bitmask and bit) != 0

    /** Devuelve un bitmask con la etapa marcada o desmarcada. */
    fun aplicar(bitmask: Int, completada: Boolean): Int =
        if (completada) bitmask or bit else bitmask and bit.inv()

    companion object {
        /** Las 6 etapas en orden, para usar en la UI. */
        val TODAS: List<EtapaAlumno> = values().sortedBy { it.orden }

        /** Bitmask con las 6 etapas completadas (alumno terminado). */
        const val MASCARA_COMPLETA: Int = 0b111111 // 63
    }
}

/**
 * Deserializa `AlumnoEntity.etapasFechas` ("orden:millis;orden:millis") a un
 * mapa orden → millis. Tolerante a basura: entradas malformadas se ignoran.
 */
fun fechasDeEtapas(serial: String): Map<Int, Long> =
    serial.split(';')
        .mapNotNull { par ->
            val partes = par.split(':')
            if (partes.size != 2) return@mapNotNull null
            val orden = partes[0].toIntOrNull() ?: return@mapNotNull null
            val millis = partes[1].toLongOrNull() ?: return@mapNotNull null
            orden to millis
        }
        .toMap()

/** Serializa el mapa orden → millis al formato de `AlumnoEntity.etapasFechas`. */
fun serializarFechasEtapas(mapa: Map<Int, Long>): String =
    mapa.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value}" }

/** Color "verde terminado" — distinto del verde claro del examen teórico. */
val ColorTerminado: Color = Color(0xFF2E7D32)

/**
 * Estado calculado a partir del bitmask. La UI usa esto para pintar la barra
 * de progreso y para decidir qué etiqueta mostrar.
 */
data class EstadoEtapa(
    /** Etapa "activa" (la primera no completada). Null si terminó todo. */
    val actual: EtapaAlumno?,
    /** ¿Las 6 etapas están marcadas? */
    val terminado: Boolean,
    /** Cuántas etapas marcadas (0..6). */
    val completadas: Int
) {
    /** Color para la barra de progreso (etapa activa o "terminado"). */
    val color: Color get() = when {
        terminado -> ColorTerminado
        actual != null -> actual.color
        else -> ColorTerminado
    }

    /** Fracción 0f..1f para la barra de progreso. */
    val fraccion: Float get() = (completadas.toFloat() / 6f).coerceIn(0f, 1f)

    /** Texto corto para mostrar bajo la barra. */
    val etiqueta: String get() = when {
        terminado -> "Terminado"
        actual != null -> actual.titulo
        else -> "Sin iniciar"
    }
}

/** Calcula el estado a partir del bitmask de etapas. */
fun calcularEstado(bitmask: Int): EstadoEtapa {
    val completadas = Integer.bitCount(bitmask and EtapaAlumno.MASCARA_COMPLETA)
    val terminado = completadas == 6
    val actual = if (terminado) null
    else EtapaAlumno.TODAS.firstOrNull { !it.completadaEn(bitmask) }
        ?: EtapaAlumno.TEORIA
    return EstadoEtapa(actual = actual, terminado = terminado, completadas = completadas)
}

/**
 * Deriva el tipo de vehículo desde una categoría de licencia colombiana
 * tomada como un solo string (caso legacy / FirebaseSync migrando datos):
 *  - A1, A2 → MOTO
 *  - B1, B2, B3, C1, C2, C3 → CARRO
 *  - vacío o desconocido → null
 *
 * En la UI nueva preferimos los dos campos separados `categoriaCarro` y
 * `categoriaMoto` del alumno, así no perdemos el caso de quien tiene ambas.
 */
fun tipoDeCategoria(categoria: String): TipoVehiculo? {
    val limpia = categoria.trim().uppercase()
    return when {
        limpia.startsWith("A") -> TipoVehiculo.MOTO
        limpia.startsWith("B") || limpia.startsWith("C") -> TipoVehiculo.CARRO
        else -> null
    }
}

/**
 * Categorías de licencia que la escuela maneja actualmente. Si más adelante
 * se ofrece A1/B2/B3, basta agregarlas aquí y registrar su plan en
 * `ConfigTeoria`. Alumnos legacy con categorías fuera de esta lista no
 * romperán: en la UI seguirán siendo visibles, solo que no podrán cambiar
 * a esos valores desde el dropdown.
 */
val CATEGORIAS_CARRO: List<String> = listOf("B1", "C1", "C2", "C3")
val CATEGORIAS_MOTO: List<String> = listOf("A2")
