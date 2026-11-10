package com.carlostamayo.clasealvolante.domain.avisos

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import java.time.LocalTime

/** Cuándo quedó libre el hueco. Solo hoy o mañana: es un aviso de última hora. */
enum class DiaHueco(val texto: String) { HOY("Hoy"), MANANA("Mañana") }

/**
 * Un rato que se le liberó al instructor (le cancelaron, por ejemplo) y que
 * quiere ofrecer a sus alumnos de [tipo]: "hoy de 8:30 a 11:30 en carro".
 */
data class HuecoLibre(
    val tipo: TipoVehiculo,
    val dia: DiaHueco,
    val inicio: LocalTime,
    val fin: LocalTime
)

object AvisoHuecoLibre {

    /** Lo único que cambia de un alumno a otro; el resto del texto es igual para todos. */
    const val COMODIN_ALUMNO = "{alumno}"

    /**
     * A quién avisarle: alumnos activos con teléfono que toman clases de
     * [tipo]. Uno que tiene carro y moto recibe los dos avisos. Los que aún no
     * tienen categoría no reciben nada: no se sabe qué clase toman.
     */
    fun destinatarios(alumnos: List<AlumnoEntity>, tipo: TipoVehiculo): List<AlumnoEntity> =
        alumnos.filter { a ->
            a.tipo == TipoPersona.ALUMNO &&
                !a.terminado &&
                a.telefono.isNotBlank() &&
                when (tipo) {
                    TipoVehiculo.CARRO -> a.categoriaCarro.isNotBlank()
                    TipoVehiculo.MOTO -> a.categoriaMoto.isNotBlank()
                }
        }.sortedBy { it.nombre.lowercase() }

    /**
     * Texto base, con todo puesto menos el nombre: así el instructor lo puede
     * corregir una vez y sale igual para todos.
     */
    fun textoBase(hueco: HuecoLibre, hora: (LocalTime) -> String): String {
        val vehiculo = if (hueco.tipo == TipoVehiculo.MOTO) "moto 🏍" else "carro 🚗"
        return "Hola $COMODIN_ALUMNO 👋 ${hueco.dia.texto} me quedó libre de " +
            "${hora(hueco.inicio)} a ${hora(hueco.fin)} para clase de $vehiculo. " +
            "Si quieres aprovecharlo, respóndeme y te la aparto."
    }

    /** El texto que le llega a un alumno: el base con su nombre de pila. */
    fun paraAlumno(textoBase: String, nombreAlumno: String): String =
        textoBase.replace(COMODIN_ALUMNO, nombreAlumno.trim().substringBefore(' '))
            .replace(Regex(" {2,}"), " ")
            .trim()
}
