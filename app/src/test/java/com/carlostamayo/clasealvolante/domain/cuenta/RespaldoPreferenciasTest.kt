package com.carlostamayo.clasealvolante.domain.cuenta

import com.carlostamayo.clasealvolante.domain.cuenta.RespaldoPreferencias.Accion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RespaldoPreferenciasTest {

    private val local: Map<String, Map<String, *>> = mapOf(
        "preferencias_grupos" to mapOf("grupo_carro" to "https://chat.whatsapp.com/abc"),
        "preferencias_notificaciones" to mapOf(
            "minutos_antes" to 30,
            "resumen_activo" to false,
            "marca" to 1_700_000_000_000L
        ),
        "preferencias_recorrido" to mapOf("pestanas_vistas" to setOf("inicio", "agenda")),
        "preferencias_tema" to emptyMap<String, Any>()
    )

    /** Como lo devuelve Firestore: todos los enteros como Long, los sets como listas. */
    @Suppress("UNCHECKED_CAST")
    private fun comoFirestore(codificado: Map<String, Map<String, Map<String, Any>>>): Map<String, Any> =
        codificado.mapValues { (_, valores) ->
            valores.mapValues { (_, dato) ->
                dato.mapValues { (_, v) -> if (v is Int) v.toLong() else v }
            }
        }

    @Test
    fun `ida y vuelta por la nube devuelve cada valor con su tipo`() {
        val vuelta = RespaldoPreferencias.decodificar(comoFirestore(RespaldoPreferencias.codificar(local)))!!

        assertEquals(30, vuelta["preferencias_notificaciones"]!!["minutos_antes"])
        assertEquals(1_700_000_000_000L, vuelta["preferencias_notificaciones"]!!["marca"])
        assertEquals(setOf("inicio", "agenda"), vuelta["preferencias_recorrido"]!!["pestanas_vistas"])
        assertEquals(RespaldoPreferencias.huella(local), RespaldoPreferencias.huella(vuelta))
    }

    @Test
    fun `sin respaldo en la nube decodifica null`() {
        assertNull(RespaldoPreferencias.decodificar(null))
    }

    @Test
    fun `la huella no depende del orden`() {
        val otroOrden = mapOf(
            "preferencias_recorrido" to mapOf("pestanas_vistas" to setOf("agenda", "inicio")),
            "preferencias_notificaciones" to mapOf(
                "marca" to 1_700_000_000_000L,
                "resumen_activo" to false,
                "minutos_antes" to 30
            ),
            "preferencias_grupos" to mapOf("grupo_carro" to "https://chat.whatsapp.com/abc")
        )
        assertEquals(RespaldoPreferencias.huella(local), RespaldoPreferencias.huella(otroOrden))
    }

    @Test
    fun `celular nuevo o app reinstalada baja lo de la nube`() {
        assertEquals(Accion.BAJAR, RespaldoPreferencias.decidir("vacio", null, "nube", mismaCuenta = true))
    }

    @Test
    fun `primera vez sin respaldo sube lo del telefono`() {
        assertEquals(Accion.SUBIR, RespaldoPreferencias.decidir("tel", null, null, mismaCuenta = true))
    }

    @Test
    fun `cambio en el telefono se sube`() {
        assertEquals(Accion.SUBIR, RespaldoPreferencias.decidir("nuevo", "viejo", "viejo", mismaCuenta = true))
    }

    @Test
    fun `cambio hecho en otro celular se baja`() {
        assertEquals(Accion.BAJAR, RespaldoPreferencias.decidir("viejo", "viejo", "nuevo", mismaCuenta = true))
    }

    @Test
    fun `iguales no hace nada`() {
        assertEquals(Accion.NADA, RespaldoPreferencias.decidir("a", "a", "a", mismaCuenta = true))
    }

    @Test
    fun `otra cuenta en el mismo celular baja la suya y no sube la ajena`() {
        assertEquals(Accion.BAJAR, RespaldoPreferencias.decidir("ajena", "ajena", "suya", mismaCuenta = false))
        assertEquals(Accion.MARCAR, RespaldoPreferencias.decidir("ajena", "ajena", null, mismaCuenta = false))
    }
}
