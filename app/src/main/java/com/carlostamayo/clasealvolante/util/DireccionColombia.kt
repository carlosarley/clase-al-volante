package com.carlostamayo.clasealvolante.util

/**
 * Formato estándar para las direcciones de los alumnos.
 *
 * Los alumnos (y el instructor de afán) escriben la dirección como les queda
 * cómodo: "cra45#23-12", "Kr 45 No 23 - 12", "CALLE 45 NRO 23 12". Waze y
 * Google Maps entienden bien las direcciones colombianas, pero solo cuando
 * vienen en la forma canónica y con ciudad: si falta, el mapa manda al
 * instructor a otra ciudad o no encuentra nada.
 *
 * Aquí se define ese formato único:
 *
 *     Calle 45A Sur #23-12, Barrio Laureles
 *     Carrera 7 #120-30, Apto 501
 *
 * Reglas:
 *  - El tipo de vía se escribe completo ("Cra", "Kr", "K" → "Carrera").
 *  - El marcador de número siempre es "#" ("No.", "Nro", "número" → "#").
 *  - La placa va pegada con guion: "23 - 12" → "23-12".
 *  - Las letras de nomenclatura quedan pegadas y en mayúscula: "45 a" → "45A".
 *
 * [normalizar] se aplica al guardar (app y formulario web) y [paraNavegacion]
 * al abrir el mapa, que además le pega la ciudad y el país y le quita el
 * detalle interno (apartamento, torre, piso) que solo confunde al geocoder.
 */
object DireccionColombia {

    /** País que se le agrega a la consulta del mapa. */
    const val PAIS = "Colombia"

    /** Ejemplo que se muestra como placeholder en los formularios. */
    const val EJEMPLO = "Calle 45 #23-12, Barrio Laureles"

    /**
     * Abreviaturas que se ven en la calle, con su forma canónica. La clave está
     * en minúsculas, sin tildes y sin punto final (ver [clave]).
     */
    private val TIPOS_VIA: Map<String, String> = buildMap {
        agregar("Calle", "calle", "cl", "cll", "clle", "cle", "c")
        agregar("Carrera", "carrera", "cra", "crra", "cr", "kra", "kr", "krra", "k", "car")
        agregar("Avenida", "avenida", "av", "avd", "avda", "ave")
        agregar("Diagonal", "diagonal", "dg", "diag", "dgnal")
        agregar("Transversal", "transversal", "tv", "trans", "transv", "tr", "tras")
        agregar("Circular", "circular", "cq", "circ")
        agregar("Autopista", "autopista", "aut", "autop")
        agregar("Vereda", "vereda", "vda")
        agregar("Km", "km", "kilometro")
        agregar("Manzana", "manzana", "mz", "mza", "mzn")
        agregar("Barrio", "barrio", "brr", "bro")
        agregar("Conjunto", "conjunto", "cjto", "conj")
        agregar("Urbanización", "urbanizacion", "urb")
        agregar("Edificio", "edificio", "ed", "edif")
        agregar("Bloque", "bloque", "bl", "blq", "blo")
        agregar("Torre", "torre", "tor", "tre")
        agregar("Apto", "apartamento", "apto", "apt", "ap", "apr")
        agregar("Interior", "interior", "int")
        agregar("Piso", "piso", "ps")
        agregar("Casa", "casa", "csa")
        agregar("Oficina", "oficina", "of", "ofc")
        agregar("Local", "local", "lc")
        agregar("Sur", "sur")
        agregar("Norte", "norte", "nte")
        agregar("Este", "este")
        agregar("Oeste", "oeste", "occidente")
        agregar("Bis", "bis")
    }

    /**
     * Detalle interno del inmueble. Ayuda a tocar la puerta correcta, pero le
     * estorba al mapa: "Calle 45 #23-12 Apto 501" hace que Google no encuentre
     * la cuadra. Se conserva en la dirección guardada y se quita solo en
     * [paraNavegacion].
     */
    private val DETALLE_INTERNO = setOf(
        "Apto", "Interior", "Torre", "Bloque", "Piso", "Oficina", "Local", "Casa"
    )

    /** Palabras que no se capitalizan en medio de un nombre ("Barrio de la Paz"). */
    private val MINUSCULAS = setOf("de", "del", "la", "las", "los", "el", "y", "en", "a", "con")

    private val ESPACIOS = Regex("""\s+""")

    /** "No.", "N°", "Nro", "número", "#" cuando les sigue un número. */
    private val MARCA_NUMERO = Regex(
        """(?:#|n[°ºo]\.?|nros?\.?|n[uú]m(?:ero)?\.?)\s*(?=\d)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * "23 - 12" → "23-12", y también "23B - 12" (el guion largo lo mete el
     * teclado del celular).
     */
    private val PLACA = Regex("""(\d[A-Za-z]?)\s*[-–—]\s*(\d)""")

    /** "#40 Sur - 12": el guion también une después del cardinal. */
    private val PLACA_FINAL =
        Regex("""(\d[A-Za-z]?|Sur|Norte|Este|Oeste|Bis)\s*[-–—]\s*(\d)""")

    /**
     * "45 a #23-12" → "45a #23-12". Solo a–h: son las letras que se usan en la
     * nomenclatura, así no se pega la "y" de "Calle 45 y 46".
     */
    private val LETRA_SUELTA = Regex("""(\d)\s+([a-hA-H])(?![A-Za-z])""")

    /** "45a" → "45A". */
    private val LETRA_PEGADA = Regex("""(\d)([a-z])(?![a-z])""")

    /** Sobra espacio entre el "#" y la placa. */
    private val TRAS_NUMERAL = Regex("""#\s+""")

    /** "cra45" → "cra 45": el tipo de vía pegado al número. */
    private val TIPO_PEGADO = Regex("""(?<=\p{L})(?=\d)""")

    /** "45sur" → "45 sur". Dos letras o más: "45A" es nomenclatura y sigue pegada. */
    private val NUMERO_PEGADO = Regex("""(?<=\d)(?=\p{L}{2,})""")

    /**
     * Devuelve la dirección en el formato estándar. El texto vacío se queda
     * vacío (la dirección es opcional) y lo que no se reconoce se respeta tal
     * cual: vale más una dirección rara que una dirección inventada.
     */
    fun normalizar(texto: String): String {
        val base = texto.trim().replace(ESPACIOS, " ")
        if (base.isEmpty()) return ""

        val conMarcas = base
            .replace(TIPO_PEGADO, " ")
            .replace(NUMERO_PEGADO, " ")
            .replace(MARCA_NUMERO, " # ")
            .replace(PLACA, "$1-$2")
            .replace(LETRA_SUELTA, "$1$2")
            .replace(ESPACIOS, " ")

        return conMarcas.split(",")
            .map { arreglarSegmento(it) }
            .filter { it.isNotEmpty() }
            .joinToString(", ")
            // Otra pasada: la letra de nomenclatura ya quedó pegada al número,
            // así que ahora sí se puede unir "23B - 12".
            .replace(PLACA_FINAL, "$1-$2")
            // El "#" va pegado a la placa: "Calle 45 #23-12".
            .replace(TRAS_NUMERAL, "#")
            .trim()
    }

    /**
     * Consulta lista para Waze / Google Maps: dirección estándar, sin el
     * detalle interno del inmueble, con [ciudad] y país al final.
     *
     * La ciudad solo se agrega si no viene ya escrita en la dirección, para no
     * mandar "…, Bogotá, Bogotá". Si [ciudad] llega vacía se navega con lo que
     * haya (el alumno pudo escribirla él mismo).
     */
    fun paraNavegacion(direccion: String, ciudad: String = ""): String {
        val normalizada = normalizar(direccion)
        if (normalizada.isEmpty()) return ""

        val partes = normalizada.split(", ")
            .map { quitarDetalleInterno(it) }
            .filter { it.isNotEmpty() }
            .toMutableList()
        if (partes.isEmpty()) return ""

        val ciudadLimpia = ciudad.trim()
        if (ciudadLimpia.isNotEmpty() && !contiene(partes, ciudadLimpia)) {
            partes.add(ciudadLimpia)
        }
        if (!contiene(partes, PAIS)) partes.add(PAIS)
        return partes.joinToString(", ")
    }

    /**
     * Qué le falta a la dirección para que el mapa la encuentre, en texto para
     * mostrar debajo del campo. Null cuando está bien (o cuando está vacía: la
     * dirección no es obligatoria).
     */
    fun pista(texto: String): String? {
        // Se juzga la dirección ya estandarizada: "Kr 45 No 23-12" está bien
        // escrita aunque no traiga "#".
        val limpio = normalizar(texto)
        if (limpio.isEmpty()) return null
        if (limpio.none { it.isDigit() }) {
            return "Agrégale el número: \"$EJEMPLO\"."
        }
        if (!limpio.contains("#")) {
            return "Escríbela como \"$EJEMPLO\" para que Waze la encuentre."
        }
        return null
    }

    // -----------------------------------------------------------------
    // Interno
    // -----------------------------------------------------------------

    /** Arregla un trozo entre comas: abreviaturas, letras de nomenclatura y mayúsculas. */
    private fun arreglarSegmento(segmento: String): String {
        val palabras = segmento.trim().split(" ").filter { it.isNotEmpty() }
        if (palabras.isEmpty()) return ""

        val canonicas = palabras.map { palabra ->
            TIPOS_VIA[clave(palabra)] ?: capitalizar(palabra)
        }

        // "45 A #23-12" → "45A #23-12": una letra sola después de un número es
        // nomenclatura, no una palabra.
        val pegadas = mutableListOf<String>()
        for (palabra in canonicas) {
            val previa = pegadas.lastOrNull()
            val esLetraSola = palabra.length == 1 && palabra[0].lowercaseChar() in 'a'..'h'
            if (esLetraSola && previa != null && previa.last().isDigit()) {
                pegadas[pegadas.lastIndex] = previa + palabra.uppercase()
            } else {
                pegadas.add(palabra)
            }
        }

        return pegadas.joinToString(" ") { palabra ->
            LETRA_PEGADA.replace(palabra) { m ->
                m.groupValues[1] + m.groupValues[2].uppercase()
            }
        }
    }

    /** Corta el segmento en el primer "Apto/Torre/Piso…": lo que sigue no le sirve al mapa. */
    private fun quitarDetalleInterno(segmento: String): String {
        val palabras = segmento.split(" ")
        val corte = palabras.indexOfFirst { it in DETALLE_INTERNO }
        val utiles = if (corte >= 0) palabras.take(corte) else palabras
        return utiles.joinToString(" ").trim()
    }

    private fun contiene(partes: List<String>, texto: String): Boolean {
        val buscado = texto.normalizarBusqueda()
        return partes.any { it.normalizarBusqueda().contains(buscado) }
    }

    /** Clave de búsqueda de una abreviatura: "Cra.," → "cra". */
    private fun clave(palabra: String): String =
        palabra.normalizarBusqueda().trim('.', '·', '-', '°', 'º')

    private fun capitalizar(palabra: String): String {
        if (palabra.any { it.isDigit() }) return palabra
        val clave = palabra.normalizarBusqueda()
        if (clave in MINUSCULAS) return clave
        return palabra.lowercase().replaceFirstChar { it.uppercase() }
    }

    private fun MutableMap<String, String>.agregar(canonica: String, vararg claves: String) {
        for (c in claves) put(c, canonica)
    }
}
