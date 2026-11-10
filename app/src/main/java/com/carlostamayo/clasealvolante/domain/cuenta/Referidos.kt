package com.carlostamayo.clasealvolante.domain.cuenta

import java.security.MessageDigest
import java.text.Normalizer

/**
 * Reglas del programa de referidos:
 *  - Cada instructor tiene un código sacado de su nombre (CARLOS, o CARLOS2 si
 *    ya existe).
 *  - Por cada instructor nuevo que inicia sesión con ese código, el que lo
 *    invitó gana [DIAS_POR_REFERIDO] días sin publicidad. El invitado no gana
 *    nada extra.
 *  - Toda cuenta nueva tiene [DIAS_BIENVENIDA] días sin publicidad.
 *  - El saldo nunca pasa de [TOPE_DIAS]: un referido que llega con el tope
 *    lleno solo completa hasta el tope. Cuando los días bajan, se puede
 *    volver a sumar.
 */
object Referidos {
    const val DIAS_POR_REFERIDO = 4
    const val DIAS_BIENVENIDA = 7
    const val TOPE_DIAS = 60
    /** Solo una cuenta recién creada puede decir quién la invitó. */
    const val DIAS_PARA_USAR_CODIGO = 7
    const val MAX_LETRAS_BASE = 12
    /** Igual que el patrón de `codigos_referido` en firestore.rules. */
    val FORMATO = Regex("[A-Z0-9]{3,16}")

    private const val DIA_MS = 24L * 60 * 60 * 1000

    /** Mayúsculas, sin tildes ni espacios: "Núñez" → "NUNEZ". */
    fun limpiar(texto: String?): String =
        Normalizer.normalize(texto.orEmpty(), Normalizer.Form.NFD)
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }

    /** Primer nombre del usuario; si no hay, la parte del correo antes de la @. */
    fun base(nombre: String?, correo: String?): String {
        val primerNombre = limpiar(nombre?.trim()?.substringBefore(' '))
        return primerNombre
            .ifEmpty { limpiar(correo?.substringBefore('@')) }
            .ifEmpty { "VOLANTE" }
            .take(MAX_LETRAS_BASE)
    }

    /** Códigos a probar en orden hasta dar con uno libre: CARLOS, CARLOS2, CARLOS3… */
    fun candidatos(base: String): Sequence<String> = sequence {
        if (FORMATO.matches(base)) yield(base)
        for (n in 2..999) {
            val codigo = base + n
            if (FORMATO.matches(codigo)) yield(codigo)
        }
    }

    /**
     * El código que viene en el enlace de Play (`referrer=ref%3DCARLOS`): Play
     * lo entrega ya decodificado como "ref=CARLOS".
     */
    fun desdeInstallReferrer(referrer: String?): String? =
        referrer.orEmpty().split('&')
            .map { it.substringBefore('=') to it.substringAfter('=', "") }
            .firstOrNull { it.first == "ref" }
            ?.second?.let(::limpiar)
            ?.takeIf { FORMATO.matches(it) }

    fun enlacePlay(paquete: String, codigo: String): String =
        "https://play.google.com/store/apps/details?id=$paquete&referrer=ref%3D$codigo"

    fun mensajeCompartir(paquete: String, codigo: String): String =
        "Te recomiendo Clase al Volante para organizar tus alumnos, clases y pagos. " +
            "Descárgala aquí: ${enlacePlay(paquete, codigo)}\n\n" +
            "Si te pide un código de invitación, escribe: $codigo"

    /**
     * Hasta cuándo no hay publicidad: la semana de bienvenida desde que se
     * creó la cuenta y, encadenados, [DIAS_POR_REFERIDO] días por cada
     * referido. Un referido que llega con días pendientes los alarga, no los
     * pisa, pero sin pasar de [TOPE_DIAS] desde que llegó.
     */
    fun sinPublicidadHasta(cuentaCreada: Long?, referidos: List<Long>): Long {
        var hasta = cuentaCreada?.plus(DIAS_BIENVENIDA * DIA_MS) ?: 0L
        referidos.sorted().forEach { llegada ->
            hasta = minOf(
                maxOf(hasta, llegada) + DIAS_POR_REFERIDO * DIA_MS,
                maxOf(hasta, llegada + TOPE_DIAS * DIA_MS)
            )
        }
        return hasta
    }

    /** ¿Ya no cabe otro referido completo? (para avisar en la pantalla). */
    fun enElTope(hasta: Long, ahora: Long): Boolean =
        hasta - ahora > (TOPE_DIAS - DIAS_POR_REFERIDO) * DIA_MS

    /** ¿La cuenta es lo bastante nueva para escribir el código de quien la invitó? */
    fun puedeUsarCodigo(cuentaCreada: Long?, ahora: Long): Boolean =
        cuentaCreada != null && ahora - cuentaCreada <= DIAS_PARA_USAR_CODIGO * DIA_MS

    /**
     * ID del documento en `referidos`: SHA-256 del correo en minúsculas, en
     * hex mayúscula (las reglas calculan lo mismo). Va por correo y no por
     * UID para que borrar la cuenta y volver a entrar no cuente otra vez.
     */
    fun idReferido(correo: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(correo.trim().lowercase().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02X".format(it) }
}
