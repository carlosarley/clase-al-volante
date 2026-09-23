package com.carlostamayo.clasealvolante.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Las consultas que suman plata y clases, contra SQLite real. Un error aquí
 * no revienta: muestra un saldo o un conteo equivocado sin que nadie lo note.
 */
@RunWith(RobolectricTestRunner::class)
// Application pelada: la de la app arranca Firebase y WorkManager.
@Config(sdk = [34], application = android.app.Application::class)
class DaosTest {

    private lateinit var db: AppDatabase

    @Before
    fun abrir() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun cerrar() = db.close()

    private suspend fun alumno(nombre: String = "Ana") = db.alumnoDao().insertar(
        AlumnoEntity(nombre = nombre, telefono = "300", direccion = "", profesion = "")
    )

    private suspend fun sesion(
        alumnoId: Long,
        inicio: Long,
        clases: Int = 2,
        tipo: TipoVehiculo = TipoVehiculo.CARRO,
        estado: EstadoSesion = EstadoSesion.PROGRAMADA
    ) = db.sesionDao().upsert(
        SesionEntity(
            alumnoId = alumnoId,
            vehiculoId = null,
            fechaInicio = inicio,
            numeroClases = clases,
            tipoClase = tipo,
            estado = estado
        )
    )

    @Test
    fun `el total pagado suma solo los pagos del alumno`() = runTest {
        val ana = alumno("Ana")
        val beto = alumno("Beto")
        db.pagoDao().upsert(PagoEntity(alumnoId = ana, monto = 200_000, fecha = 1))
        db.pagoDao().upsert(PagoEntity(alumnoId = ana, monto = 150_000, fecha = 2))
        db.pagoDao().upsert(PagoEntity(alumnoId = beto, monto = 99_000, fecha = 3))

        assertEquals(350_000L, db.pagoDao().totalPorAlumno(ana).first())
        assertEquals(0L, db.pagoDao().totalPorAlumno(999).first())
        val porAlumno = db.pagoDao().totalesPorAlumno().first().associate { it.alumnoId to it.total }
        assertEquals(mapOf(ana to 350_000L, beto to 99_000L), porAlumno)
    }

    @Test
    fun `el total del rango incluye el inicio y excluye el fin`() = runTest {
        val ana = alumno()
        db.pagoDao().upsert(PagoEntity(alumnoId = ana, monto = 10, fecha = 100))
        db.pagoDao().upsert(PagoEntity(alumnoId = ana, monto = 20, fecha = 199))
        db.pagoDao().upsert(PagoEntity(alumnoId = ana, monto = 40, fecha = 200))

        assertEquals(30L, db.pagoDao().totalEntre(100, 200).first())
    }

    @Test
    fun `solo cuentan como tomadas las clases tomadas del tipo pedido`() = runTest {
        val ana = alumno()
        sesion(ana, 1, clases = 2, estado = EstadoSesion.TOMADA)
        sesion(ana, 2, clases = 3, estado = EstadoSesion.TOMADA)
        sesion(ana, 3, clases = 2, estado = EstadoSesion.PROGRAMADA)
        sesion(ana, 4, clases = 2, estado = EstadoSesion.CANCELADA)
        sesion(ana, 5, clases = 4, tipo = TipoVehiculo.MOTO, estado = EstadoSesion.TOMADA)

        assertEquals(5, db.sesionDao().contarTomadasPorTipoOnce(ana, "CARRO"))
        assertEquals(4, db.sesionDao().contarTomadasPorTipoOnce(ana, "MOTO"))
    }

    @Test
    fun `los choques ignoran canceladas y la propia sesion`() = runTest {
        val ana = alumno()
        val min = 60_000L
        // 10:00 a 11:30 (2 clases de 45 min).
        val existente = sesion(ana, inicio = 600 * min, clases = 2)
        sesion(ana, inicio = 800 * min, clases = 2, estado = EstadoSesion.CANCELADA)

        // 11:00 a 12:30 pisa la existente.
        assertEquals(1, db.sesionDao().buscarSolapadas(660 * min, 750 * min, 0).size)
        // 11:30 en punto ya no choca.
        assertEquals(0, db.sesionDao().buscarSolapadas(690 * min, 780 * min, 0).size)
        // Editando la misma sesión no choca consigo misma.
        assertEquals(0, db.sesionDao().buscarSolapadas(600 * min, 690 * min, existente).size)
        // La cancelada libera su hueco.
        assertEquals(0, db.sesionDao().buscarSolapadas(800 * min, 890 * min, 0).size)
    }

    @Test
    fun `las vivas de un alumno excluyen canceladas y las de antes`() = runTest {
        val ana = alumno()
        val beto = alumno("Beto")
        sesion(ana, 10)
        sesion(ana, 20, estado = EstadoSesion.TOMADA)
        sesion(ana, 30, estado = EstadoSesion.CANCELADA)
        sesion(ana, 5)
        sesion(beto, 40)

        val vivas = db.sesionDao().vivasDeAlumnoDesde(ana, 10)
        assertEquals(listOf(10L, 20L), vivas.map { it.fechaInicio })
    }
}
