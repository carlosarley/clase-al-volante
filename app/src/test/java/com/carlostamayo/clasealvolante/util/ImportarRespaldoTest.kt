package com.carlostamayo.clasealvolante.util

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportarRespaldoTest {

    /** Base en memoria que reparte ids como Room. */
    private class DestinoFalso : DestinoImportacion {
        val alumnos = mutableListOf<AlumnoEntity>()
        val vehiculos = mutableListOf<VehiculoEntity>()
        val sesiones = mutableListOf<SesionEntity>()
        val pagos = mutableListOf<PagoEntity>()
        val teoria = mutableListOf<ClaseTeoriaEntity>()
        private var siguienteId = 100L

        override suspend fun alumnos() = alumnos.toList()
        override suspend fun vehiculos() = vehiculos.toList()
        override suspend fun sesiones() = sesiones.toList()
        override suspend fun pagos() = pagos.toList()
        override suspend fun clasesTeoria() = teoria.toList()
        override suspend fun insertar(alumno: AlumnoEntity) = siguienteId++.also { alumnos += alumno.copy(id = it) }
        override suspend fun insertar(vehiculo: VehiculoEntity) = siguienteId++.also { vehiculos += vehiculo.copy(id = it) }
        override suspend fun insertar(sesion: SesionEntity) = siguienteId++.also { sesiones += sesion.copy(id = it) }
        override suspend fun insertar(pago: PagoEntity) = siguienteId++.also { pagos += pago.copy(id = it) }
        override suspend fun insertar(clase: ClaseTeoriaEntity) = siguienteId++.also { teoria += clase.copy(id = it) }
    }

    private val laura = AlumnoEntity(
        id = 1, nombre = "Laura Gómez", telefono = "300 123 4567", direccion = "Cl 80",
        profesion = "", tokenAgenda = "ABC", firebaseId = "fb1", syncStatus = SyncStatus.SYNCED
    )
    private val carro = VehiculoEntity(id = 7, tipo = TipoVehiculo.CARRO, placa = "abc 123", firebaseId = "fbv")
    private val clase = SesionEntity(
        id = 3, alumnoId = 1, vehiculoId = 7, fechaInicio = 1_000L,
        fotoEvidenciaPath = "/data/otro-celular/foto.jpg", fotoEvidenciaDriveId = "drive1"
    )
    private val pago = PagoEntity(id = 4, alumnoId = 1, monto = 150_000, fecha = 2_000L)
    private val teoria = ClaseTeoriaEntity(
        id = 5, alumnoId = 1, tipo = TipoVehiculo.CARRO, fase = FaseTeoria.TEORIA,
        numeroClase = 1, numeroModulo = "M1"
    )
    private val respaldo = ContenidoRespaldo(listOf(laura), listOf(carro), listOf(clase), listOf(pago), listOf(teoria))

    @Test
    fun en_una_app_vacia_entra_todo_enlazado_y_pendiente_de_subir() = runTest {
        val destino = DestinoFalso()

        val r = ImportarRespaldo.combinar(respaldo, destino, ahora = 9L)

        assertEquals(ResultadoImportacion(1, 1, 1, 1, 1), r)
        val alumno = destino.alumnos.single()
        val sesion = destino.sesiones.single()
        assertEquals(alumno.id, sesion.alumnoId)
        assertEquals(destino.vehiculos.single().id, sesion.vehiculoId)
        assertEquals(alumno.id, destino.pagos.single().alumnoId)
        assertEquals(alumno.id, destino.teoria.single().alumnoId)
        assertEquals(SyncStatus.PENDING_UPLOAD, alumno.syncStatus)
        assertNull(alumno.firebaseId)
        assertEquals("", alumno.tokenAgenda)
        assertEquals(9L, sesion.updatedAt)
    }

    @Test
    fun la_foto_local_de_otro_celular_se_descarta_pero_la_de_drive_se_conserva() = runTest {
        val destino = DestinoFalso()
        ImportarRespaldo.combinar(respaldo, destino)
        val sesion = destino.sesiones.single()
        assertNull(sesion.fotoEvidenciaPath)
        assertEquals("drive1", sesion.fotoEvidenciaDriveId)
    }

    @Test
    fun importar_dos_veces_no_duplica_nada() = runTest {
        val destino = DestinoFalso()
        ImportarRespaldo.combinar(respaldo, destino)

        val segunda = ImportarRespaldo.combinar(respaldo, destino)

        assertEquals(0, segunda.total)
        assertEquals(1, destino.alumnos.size)
        assertEquals(1, destino.sesiones.size)
        assertEquals(1, destino.pagos.size)
    }

    @Test
    fun un_alumno_que_ya_existe_no_se_toca_y_recibe_lo_que_le_falta() = runTest {
        val destino = DestinoFalso()
        // Mismo alumno con otro id, mayúsculas y teléfono con otro formato.
        val existente = laura.copy(id = 50, nombre = "LAURA  gómez ", telefono = "3001234567", notas = "mía")
        destino.alumnos += existente

        val r = ImportarRespaldo.combinar(respaldo, destino)

        assertEquals(0, r.alumnos)
        assertEquals(1, r.sesiones)
        assertEquals(existente, destino.alumnos.single())
        assertEquals(50L, destino.sesiones.single().alumnoId)
    }

    @Test
    fun la_placa_se_compara_sin_espacios_ni_mayusculas() = runTest {
        val destino = DestinoFalso()
        destino.vehiculos += VehiculoEntity(id = 60, tipo = TipoVehiculo.CARRO, placa = "ABC123")

        val r = ImportarRespaldo.combinar(respaldo, destino)

        assertEquals(0, r.vehiculos)
        assertEquals(60L, destino.sesiones.single().vehiculoId)
    }

    @Test
    fun una_clase_de_un_alumno_que_no_viene_en_el_respaldo_se_ignora() = runTest {
        val huerfana = clase.copy(id = 8, alumnoId = 999)
        val destino = DestinoFalso()

        ImportarRespaldo.combinar(respaldo.copy(sesiones = listOf(clase, huerfana)), destino)

        assertEquals(1, destino.sesiones.size)
    }

    @Test
    fun el_resumen_cuenta_lo_que_entro() {
        assertEquals(
            "Se agregaron 2 alumnos, 1 clase, 3 pagos.",
            ImportarRespaldo.resumen(ResultadoImportacion(alumnos = 2, sesiones = 1, pagos = 3))
        )
        assertTrue(ImportarRespaldo.resumen(ResultadoImportacion()).startsWith("Todo lo del respaldo"))
    }
}
