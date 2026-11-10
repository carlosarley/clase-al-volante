package com.carlostamayo.clasealvolante.domain.cuenta

import java.security.MessageDigest

/**
 * Cómo viajan a la nube las preferencias del teléfono (mensajes, enlaces de
 * grupos, notificaciones, Pico y Placa, tema…), para que no se pierdan al
 * reinstalar la app ni al cambiar de celular.
 *
 * Cada archivo de SharedPreferences va como un mapa clave → `{t, v}`, donde
 * `t` dice el tipo con que se guardó. Hace falta porque Firestore devuelve
 * todos los enteros como Long y `getInt` falla con un Long.
 *
 * Para saber qué copia cambió no se usan relojes sino una huella del
 * contenido: la del teléfono, la de la nube y la de la última vez que ambas
 * coincidieron. Así bajar una copia nunca provoca una subida de vuelta.
 */
object RespaldoPreferencias {

    enum class Accion {
        /** El teléfono cambió: se sube. */
        SUBIR,

        /** La nube cambió (u otro celular, o se reinstaló): se baja. */
        BAJAR,

        /** Ya coinciden, o no hay nada que subir: solo se anota. */
        MARCAR,
        NADA
    }

    private const val TIPO = "t"
    private const val VALOR = "v"

    /** Archivo → clave → valor tal como lo da `SharedPreferences.getAll()`. */
    fun codificar(archivos: Map<String, Map<String, *>>): Map<String, Map<String, Map<String, Any>>> =
        archivos.mapValues { (_, valores) ->
            valores.mapNotNull { (clave, valor) -> codificarValor(valor)?.let { clave to it } }.toMap()
        }.filterValues { it.isNotEmpty() }

    private fun codificarValor(valor: Any?): Map<String, Any>? = when (valor) {
        is String -> mapOf(TIPO to "s", VALOR to valor)
        is Boolean -> mapOf(TIPO to "b", VALOR to valor)
        is Int -> mapOf(TIPO to "i", VALOR to valor)
        is Long -> mapOf(TIPO to "l", VALOR to valor)
        is Float -> mapOf(TIPO to "f", VALOR to valor.toDouble())
        is Set<*> -> mapOf(TIPO to "S", VALOR to valor.filterIsInstance<String>().sorted())
        else -> null
    }

    /**
     * Lo que vino de la nube, con cada valor de vuelta en su tipo. null si no
     * hay respaldo. Lo que no se entienda se descarta en vez de fallar.
     */
    fun decodificar(mapa: Any?): Map<String, Map<String, Any>>? {
        if (mapa !is Map<*, *>) return null
        return mapa.entries.mapNotNull { (archivo, valores) ->
            if (archivo !is String || valores !is Map<*, *>) return@mapNotNull null
            val decodificados = valores.entries.mapNotNull { (clave, dato) ->
                if (clave !is String) return@mapNotNull null
                decodificarValor(dato as? Map<*, *>)?.let { clave to it }
            }.toMap()
            decodificados.takeIf { it.isNotEmpty() }?.let { archivo to it }
        }.toMap()
    }

    private fun decodificarValor(dato: Map<*, *>?): Any? {
        val v = dato?.get(VALOR) ?: return null
        return when (dato[TIPO]) {
            "s" -> v as? String
            "b" -> v as? Boolean
            "i" -> (v as? Number)?.toInt()
            "l" -> (v as? Number)?.toLong()
            "f" -> (v as? Number)?.toFloat()
            "S" -> (v as? List<*>)?.filterIsInstance<String>()?.toSet()
            else -> null
        }
    }

    /** Resumen del contenido: igual contenido, igual huella, sin importar el orden. */
    fun huella(archivos: Map<String, Map<String, *>>): String {
        val texto = buildString {
            archivos.toSortedMap().forEach { (archivo, valores) ->
                valores.toSortedMap().forEach { (clave, valor) ->
                    val dato = codificarValor(valor) ?: return@forEach
                    append(archivo).append('\u0000').append(clave).append('\u0000')
                        .append(dato[TIPO]).append('\u0000').append(dato[VALOR]).append('\n')
                }
            }
        }
        return MessageDigest.getInstance("SHA-256").digest(texto.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    /**
     * @param huellaSincronizada la de la última vez que teléfono y nube
     *   coincidieron; null si este teléfono nunca se ha sincronizado.
     * @param huellaRemota null si la cuenta no tiene respaldo.
     * @param mismaCuenta false si lo guardado en el teléfono es de otra cuenta.
     */
    fun decidir(
        huellaActual: String,
        huellaSincronizada: String?,
        huellaRemota: String?,
        mismaCuenta: Boolean
    ): Accion = when {
        // Sin respaldo: se sube lo del teléfono, salvo que sea de otra cuenta
        // (no se le pasan los enlaces de alguien más).
        huellaRemota == null -> when {
            !mismaCuenta -> Accion.MARCAR
            huellaActual == huellaSincronizada -> Accion.NADA
            else -> Accion.SUBIR
        }
        huellaRemota == huellaActual ->
            if (mismaCuenta && huellaSincronizada == huellaActual) Accion.NADA else Accion.MARCAR
        // App recién instalada, celular nuevo u otra cuenta: manda la nube.
        !mismaCuenta || huellaSincronizada == null -> Accion.BAJAR
        // Si el teléfono cambió desde la última vez, gana el teléfono.
        huellaActual != huellaSincronizada -> Accion.SUBIR
        else -> Accion.BAJAR
    }
}
