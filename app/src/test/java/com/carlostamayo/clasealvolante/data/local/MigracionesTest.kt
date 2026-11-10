package com.carlostamayo.clasealvolante.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * La base guarda la contabilidad del instructor: una migración rota o
 * faltante le borra (o le tumba) la app en la próxima actualización. Estas
 * pruebas corren contra SQLite real (Robolectric) y los esquemas exportados
 * en `app/schemas`.
 */
@RunWith(RobolectricTestRunner::class)
// Application pelada: la de la app arranca Firebase y WorkManager.
@Config(sdk = [34], application = android.app.Application::class)
class MigracionesTest {

    private val versionActual = AppDatabase.VERSION

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = instrumentation.targetContext.getDatabasePath(NOMBRE),
        driver = AndroidSQLiteDriver(),
        databaseClass = AppDatabase::class
    )

    @Test
    fun `la cadena de migraciones no tiene huecos y llega a la version actual`() {
        val migraciones = AppDatabase.MIGRACIONES
        for ((anterior, siguiente) in migraciones.zip(migraciones.drop(1))) {
            assertEquals(
                "Falta la migración ${anterior.endVersion} → ${anterior.endVersion + 1}",
                anterior.endVersion,
                siguiente.startVersion
            )
        }
        assertTrue(migraciones.all { it.endVersion == it.startVersion + 1 })
        assertEquals(
            "Subiste la versión de la base sin agregar su migración",
            versionActual,
            migraciones.last().endVersion
        )
    }

    @Test
    fun `el esquema de la version actual esta exportado y es el que Room espera`() {
        // Crea la base con el JSON exportado y la valida contra las entidades.
        // Si alguien cambia una entidad sin subir la versión, esto revienta.
        assertTrue(
            "Falta app/schemas/.../$versionActual.json: compila la app para generarlo",
            existeEsquema(versionActual)
        )
        helper.createDatabase(versionActual).close()
        helper.runMigrationsAndValidate(versionActual, AppDatabase.MIGRACIONES.toList())
            .close()
    }

    /**
     * Prueba cada migración desde la primera versión que tiene esquema
     * exportado. Las versiones anteriores a que se activara el export no
     * tienen JSON, así que empiezan a contar desde ahí.
     */
    @Test
    fun `cada migracion con esquema exportado conserva los datos`() {
        val conEsquema = AppDatabase.MIGRACIONES.filter { existeEsquema(it.startVersion) }
        for (migracion in conEsquema) {
            val archivo = instrumentation.targetContext
                .getDatabasePath("migra-${migracion.startVersion}")
            val paso = MigrationTestHelper(
                instrumentation, archivo, AndroidSQLiteDriver(), AppDatabase::class
            )
            paso.createDatabase(migracion.startVersion).apply {
                insertarAlumno(this)
                close()
            }
            val db = paso.runMigrationsAndValidate(migracion.endVersion, listOf(migracion))
            db.prepare("SELECT nombre FROM alumnos").use {
                assertTrue(it.step())
                assertEquals("Ana", it.getText(0))
            }
            db.close()
        }
    }

    @Test
    fun `las sesiones que ya existian quedan con clases de 45 minutos`() {
        val archivo = instrumentation.targetContext.getDatabasePath("migra-duracion")
        val paso = MigrationTestHelper(
            instrumentation, archivo, AndroidSQLiteDriver(), AppDatabase::class
        )
        paso.createDatabase(18).apply {
            insertarAlumno(this)
            execSQL(
                "INSERT INTO sesiones (alumnoId, fechaInicio, numeroClases, ciudad, " +
                    "tipoClase, estado, syncStatus, updatedAt) " +
                    "VALUES (1, 0, 2, 'Bogotá', 'CARRO', 'PROGRAMADA', 'SYNCED', 0)"
            )
            close()
        }
        val db = paso.runMigrationsAndValidate(19, AppDatabase.MIGRACIONES.toList())
        db.prepare("SELECT minutosPorClase FROM sesiones").use {
            assertTrue(it.step())
            assertEquals(45L, it.getLong(0))
        }
        db.close()
    }

    @Test
    fun `la migracion 20 a 21 agrega cedula y fechaExpedicion con defaults vacios`() {
        val archivo = instrumentation.targetContext.getDatabasePath("migra-cedula")
        val paso = MigrationTestHelper(
            instrumentation, archivo, AndroidSQLiteDriver(), AppDatabase::class
        )
        paso.createDatabase(20).apply {
            insertarAlumno(this)
            close()
        }
        val db = paso.runMigrationsAndValidate(21, AppDatabase.MIGRACIONES.toList())
        db.prepare("SELECT cedula, fechaExpedicion FROM alumnos").use {
            assertTrue(it.step())
            assertEquals("", it.getText(0))
            assertEquals("", it.getText(1))
        }
        db.close()
    }

    /**
     * Inserta a "Ana" llenando todas las columnas obligatorias que tenga la
     * tabla en esa versión: cada migración agrega columnas y un INSERT fijo
     * dejaría de servir para las versiones nuevas.
     */
    private fun insertarAlumno(db: SQLiteConnection) {
        val columnas = mutableListOf<Pair<String, String>>()
        db.prepare("PRAGMA table_info(alumnos)").use {
            while (it.step()) {
                val obligatoria = it.getLong(3) == 1L && it.isNull(4) && it.getLong(5) == 0L
                if (obligatoria) columnas += it.getText(1) to it.getText(2)
            }
        }
        val valores = columnas.map { (nombre, tipo) ->
            when {
                nombre == "nombre" -> "'Ana'"
                tipo.equals("TEXT", ignoreCase = true) -> "''"
                else -> "0"
            }
        }
        db.execSQL(
            "INSERT INTO alumnos (${columnas.joinToString { it.first }}) " +
                "VALUES (${valores.joinToString()})"
        )
    }

    private fun existeEsquema(version: Int): Boolean = runCatching {
        InstrumentationRegistry.getInstrumentation().context.assets
            .open("${AppDatabase::class.java.canonicalName}/$version.json").close()
    }.isSuccess

    private companion object {
        const val NOMBRE = "prueba-migraciones"
    }
}
