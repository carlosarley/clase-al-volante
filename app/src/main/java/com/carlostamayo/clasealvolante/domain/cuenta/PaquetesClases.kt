package com.carlostamayo.clasealvolante.domain.cuenta

/**
 * Paquetes de clases que el alumno puede escoger (opcional) al inscribirse
 * desde el formulario web. Cada instructor los edita en Cuenta → Formulario.
 */
object PaquetesClases {
    val POR_DEFECTO = listOf(6, 12, 20)
    const val MAXIMO_PAQUETES = 5
    const val MIN_CLASES = 1
    /** Igual que el tope de `paqueteClases` en firestore.rules. */
    const val MAX_CLASES = 100

    /** Sin repetidos, dentro del rango, de menor a mayor y máximo 5. */
    fun limpiar(paquetes: List<Int>): List<Int> = paquetes
        .filter { it in MIN_CLASES..MAX_CLASES }
        .distinct()
        .sorted()
        .take(MAXIMO_PAQUETES)

    /** Lo que llega de Firestore (números como Long); vacío → los de por defecto. */
    fun desdeFirestore(valor: Any?): List<Int> {
        val lista = (valor as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            .orEmpty()
        return limpiar(lista).ifEmpty { POR_DEFECTO }
    }
}
