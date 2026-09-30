package com.carlostamayo.clasealvolante.util

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** org.json es de Android: en la JVM solo funciona con Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LectorRespaldoTest {

    /** Tal como lo escribía la versión 1: sin tipo, etapas ni enlaces de Drive. */
    private val version1 = """
        {
          "version": 1, "app": "Clase al Volante",
          "alumnos": [{ "id": 1, "nombre": "Laura", "telefono": "300", "direccion": "Cl 80",
                        "profesion": "", "notas": "", "categoriaCarro": "B1", "categoriaMoto": "",
                        "modalidad": "NORMAL", "clasesPreviasCarro": 0, "clasesPreviasMoto": 0,
                        "clasesAsignadasCarro": 10, "clasesAsignadasMoto": 0,
                        "valorPaquete": 900000, "terminado": false, "createdAt": 5 }],
          "vehiculos": [{ "id": 7, "placa": "ABC123", "tipo": "CARRO" }],
          "sesiones": [{ "id": 3, "alumnoId": 1, "vehiculoId": null, "fechaInicio": 1000,
                         "numeroClases": 2, "minutosPorClase": 45, "tipoClase": "CARRO",
                         "estado": "TOMADA", "ciudad": "Bogotá" }],
          "pagos": [{ "id": 4, "alumnoId": 1, "monto": 150000, "fecha": 2000,
                      "concepto": "Abono", "metodo": "NEQUI_QUE_YA_NO_EXISTE" }],
          "clasesTeoria": []
        }
    """.trimIndent()

    @Test
    fun lee_un_respaldo_de_la_version_1() {
        val c = LectorRespaldo.leer(version1)

        val alumno = c.alumnos.single()
        assertEquals("Laura", alumno.nombre)
        assertEquals(10, alumno.clasesAsignadasCarro)
        assertEquals(TipoPersona.ALUMNO, alumno.tipo)
        assertNull(alumno.terminadoAt)
        val sesion = c.sesiones.single()
        assertNull(sesion.vehiculoId)
        assertEquals(EstadoSesion.TOMADA, sesion.estado)
        assertEquals(TipoVehiculo.CARRO, c.vehiculos.single().tipo)
        assertEquals(0, c.clasesTeoria.size)
    }

    @Test
    fun un_valor_desconocido_toma_el_de_por_defecto_en_vez_de_fallar() {
        val pago = LectorRespaldo.leer(version1).pagos.single()
        assertEquals(com.carlostamayo.clasealvolante.data.local.entity.MetodoPago.EFECTIVO, pago.metodo)
    }

    @Test(expected = RespaldoInvalidoException::class)
    fun un_archivo_que_no_es_json_se_rechaza() {
        LectorRespaldo.leer("hola, esto es una foto")
    }

    @Test(expected = RespaldoInvalidoException::class)
    fun un_json_que_no_es_respaldo_se_rechaza() {
        LectorRespaldo.leer("""{ "otra": "cosa" }""")
    }

    @Test(expected = RespaldoInvalidoException::class)
    fun un_respaldo_de_una_version_mas_nueva_se_rechaza() {
        LectorRespaldo.leer("""{ "version": 99, "alumnos": [] }""")
    }

    @Test(expected = RespaldoInvalidoException::class)
    fun un_respaldo_danado_se_rechaza() {
        LectorRespaldo.leer("""{ "version": 2, "alumnos": [{ "id": 1 }] }""")
    }
}
