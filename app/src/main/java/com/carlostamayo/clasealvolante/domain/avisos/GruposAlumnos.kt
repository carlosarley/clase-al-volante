package com.carlostamayo.clasealvolante.domain.avisos

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo

/**
 * Enlaces de invitación a los grupos de WhatsApp del instructor: uno de avisos
 * para carro, otro para moto (solo escribe el instructor) y uno general donde
 * los alumnos conversan. Vacío = ese grupo no existe.
 */
data class EnlacesGrupos(
    val carro: String = "",
    val moto: String = "",
    val general: String = ""
) {
    fun avisosDe(tipo: TipoVehiculo): String = if (tipo == TipoVehiculo.MOTO) moto else carro
    val hayAlguno: Boolean get() = carro.isNotBlank() || moto.isNotBlank() || general.isNotBlank()
}

object GruposAlumnos {

    private const val PREFIJO = "https://chat.whatsapp.com/"

    /**
     * Deja el enlace en `https://chat.whatsapp.com/<código>`: WhatsApp le pega
     * parámetros de rastreo al copiarlo (`?s=cl&p=a…`) que no hacen falta.
     * Devuelve "" si viene vacío y null si no es un enlace de grupo.
     */
    fun limpiarEnlace(crudo: String): String? {
        val texto = crudo.trim()
        if (texto.isEmpty()) return ""
        val sinEsquema = texto.removePrefix("https://").removePrefix("http://")
        if (!sinEsquema.startsWith("chat.whatsapp.com/")) return null
        val codigo = sinEsquema.removePrefix("chat.whatsapp.com/")
            .substringBefore('?').substringBefore('#').trimEnd('/')
        if (codigo.isEmpty() || !codigo.all { it.isLetterOrDigit() }) return null
        return PREFIJO + codigo
    }

    /**
     * Las líneas con los grupos que le tocan al alumno: el de avisos de cada
     * vehículo en que tiene categoría, más el general. "" si no le toca ninguno.
     */
    fun bloquePara(alumno: AlumnoEntity, enlaces: EnlacesGrupos): String {
        val lineas = buildList {
            if (alumno.categoriaCarro.isNotBlank() && enlaces.carro.isNotBlank()) {
                add("🚗 Avisos de horarios libres en carro:\n${enlaces.carro}")
            }
            if (alumno.categoriaMoto.isNotBlank() && enlaces.moto.isNotBlank()) {
                add("🏍 Avisos de horarios libres en moto:\n${enlaces.moto}")
            }
            if (enlaces.general.isNotBlank()) {
                add("💬 Grupo general (tips, noticias y reels):\n${enlaces.general}")
            }
        }
        return lineas.joinToString("\n\n")
    }

    /** Invitación de una sola vez a los alumnos que ya estaban antes de los grupos. */
    fun invitacion(alumno: AlumnoEntity, enlaces: EnlacesGrupos): String {
        val bloque = bloquePara(alumno, enlaces)
        if (bloque.isEmpty()) return ""
        val nombre = alumno.nombre.trim().substringBefore(' ')
        return "Hola $nombre 👋 Armé grupos de WhatsApp para estar en contacto. " +
            "Por ahí aviso cuando se libera un horario, así alcanzas a apartarlo:\n\n$bloque"
    }

    /**
     * Invitación a quedarse en la comunidad general cuando el alumno termina
     * el curso. "" si no hay grupo general.
     */
    fun invitacionComunidad(enlaceGeneral: String): String =
        if (enlaceGeneral.isBlank()) "" else
            "💬 Y no te vayas del todo: únete a nuestra comunidad, donde compartimos " +
                "tips, normas de tránsito, noticias y reels, y nos apoyamos entre todos:\n" +
                enlaceGeneral

    /** Lo mismo que le llega a cada alumno, pero para pegarlo en el grupo. */
    fun paraGrupo(textoBase: String): String =
        textoBase.replace("Hola ${AvisoHuecoLibre.COMODIN_ALUMNO}", "Hola a todos")
            .replace(AvisoHuecoLibre.COMODIN_ALUMNO, "")
            // En el grupo de avisos nadie puede responder: se escribe al privado.
            .replace("respóndeme", "escríbeme al privado")
            .replace(Regex(" {2,}"), " ")
            .trim()
}
