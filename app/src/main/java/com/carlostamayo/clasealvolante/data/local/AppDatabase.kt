package com.carlostamayo.clasealvolante.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.ClaseTeoriaDao
import com.carlostamayo.clasealvolante.data.local.dao.CotizacionDao
import com.carlostamayo.clasealvolante.data.local.dao.PagoDao
import com.carlostamayo.clasealvolante.data.local.dao.RegistroFotoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.CotizacionImagenEntity
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.RegistroFotoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity

@Database(
    entities = [
        AlumnoEntity::class,
        VehiculoEntity::class,
        SesionEntity::class,
        PagoEntity::class,
        RegistroFotoEntity::class,
        CotizacionImagenEntity::class,
        ClaseTeoriaEntity::class
    ],
    version = AppDatabase.VERSION,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alumnoDao(): AlumnoDao
    abstract fun vehiculoDao(): VehiculoDao
    abstract fun sesionDao(): SesionDao
    abstract fun pagoDao(): PagoDao
    abstract fun registroFotoDao(): RegistroFotoDao
    abstract fun cotizacionDao(): CotizacionDao
    abstract fun claseTeoriaDao(): ClaseTeoriaDao

    companion object {
        /** Versión del esquema. Al subirla, agrega su migración a [MIGRACIONES]. */
        const val VERSION = 18

        @Volatile private var INSTANCE: AppDatabase? = null

        /**
         * Agrega las columnas `notas` y `clasesPrevias` a la tabla `alumnos`.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alumnos ADD COLUMN notas TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE alumnos ADD COLUMN clasesPrevias INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Divide las clases por tipo (CARRO/MOTO):
         *  - Agrega `tipoClase` a la tabla `sesiones`.
         *  - Agrega `clasesPreviasCarro` y `clasesPreviasMoto` a `alumnos`.
         *  - Migra el valor histórico de `clasesPrevias` a `clasesPreviasCarro`
         *    (asumimos que las clases registradas antes eran de carro).
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sesiones ADD COLUMN tipoClase TEXT NOT NULL DEFAULT 'CARRO'"
                )
                db.execSQL(
                    "ALTER TABLE alumnos ADD COLUMN clasesPreviasCarro INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE alumnos ADD COLUMN clasesPreviasMoto INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE alumnos SET clasesPreviasCarro = clasesPrevias " +
                        "WHERE clasesPrevias > 0"
                )
            }
        }

        /**
         * Marca de "terminado" en alumnos y nueva tabla `registros_fotos`
         * con índice único (alumnoId, slot) para los 4 slots de fotos por alumno.
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `terminado` INTEGER NOT NULL DEFAULT 0"
                )
                // Formato compatible con la verificación de esquema de Room
                // (backticks + ON UPDATE NO ACTION explícito en la FK).
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `registros_fotos` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`alumnoId` INTEGER NOT NULL, " +
                        "`slot` INTEGER NOT NULL, " +
                        "`path` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`alumnoId`) REFERENCES `alumnos`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_registros_fotos_alumnoId` " +
                        "ON `registros_fotos` (`alumnoId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_registros_fotos_alumnoId_slot` " +
                        "ON `registros_fotos` (`alumnoId`, `slot`)"
                )
            }
        }

        /** Agrega los cupos de clases asignadas (paquete pagado) por tipo. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `clasesAsignadasCarro` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `clasesAsignadasMoto` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** Tabla `cotizaciones` para imágenes de precios compartibles. */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cotizaciones` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`titulo` TEXT NOT NULL, " +
                        "`path` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * Sync metadata (firebaseId/syncStatus/updatedAt) en `registros_fotos`
         * y `cotizaciones`. Las filas existentes empiezan como PENDING_UPLOAD
         * para que el próximo SyncWorker las suba a Firestore.
         */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `registros_fotos` ADD COLUMN `firebaseId` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `registros_fotos` ADD COLUMN `syncStatus` " +
                        "TEXT NOT NULL DEFAULT 'PENDING_UPLOAD'"
                )
                db.execSQL(
                    "ALTER TABLE `registros_fotos` ADD COLUMN `updatedAt` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )

                db.execSQL(
                    "ALTER TABLE `cotizaciones` ADD COLUMN `firebaseId` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `cotizaciones` ADD COLUMN `syncStatus` " +
                        "TEXT NOT NULL DEFAULT 'PENDING_UPLOAD'"
                )
                db.execSQL(
                    "ALTER TABLE `cotizaciones` ADD COLUMN `updatedAt` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )

                // Forzamos un re-upload completo: las sesiones/pagos que ya
                // estaban en Firestore con esquema viejo (alumnoId Long en vez
                // de alumnoFirebaseId) se reemplazan en la nube. Los alumnos y
                // vehículos nunca se habían subido — ahora sí.
                db.execSQL("UPDATE alumnos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE vehiculos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE sesiones SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE pagos SET syncStatus = 'PENDING_UPLOAD'")
            }
        }

        /**
         * En la primera versión de la Fase 2 el SyncWorker no era único, así
         * que múltiples workers en paralelo crearon documentos duplicados en
         * Firestore. Una vez el instructor borra los docs en la consola de
         * Firebase, este reset hace que el celular vuelva a subir todo limpio
         * usando los mismos firebaseIds locales (ref.set crea el doc si no
         * existe). En la tablet basta con borrar los datos del app antes de
         * reinstalar; allí no hay datos legítimos que conservar.
         */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE alumnos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE vehiculos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE sesiones SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE pagos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE registros_fotos SET syncStatus = 'PENDING_UPLOAD'")
                db.execSQL("UPDATE cotizaciones SET syncStatus = 'PENDING_UPLOAD'")
            }
        }

        /**
         * Columna driveFileId en sesiones, registros_fotos y cotizaciones.
         * Además, marcamos como pendientes los registros que tienen foto local
         * pero aún no en Drive (todos los existentes), para que el próximo
         * SyncWorker las suba a Google Drive.
         */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sesiones` ADD COLUMN `fotoEvidenciaDriveId` TEXT")
                db.execSQL("ALTER TABLE `registros_fotos` ADD COLUMN `driveFileId` TEXT")
                db.execSQL("ALTER TABLE `cotizaciones` ADD COLUMN `driveFileId` TEXT")

                db.execSQL(
                    "UPDATE sesiones SET syncStatus = 'PENDING_UPLOAD' " +
                        "WHERE fotoEvidenciaPath IS NOT NULL"
                )
                db.execSQL(
                    "UPDATE registros_fotos SET syncStatus = 'PENDING_UPLOAD' " +
                        "WHERE path != ''"
                )
                db.execSQL(
                    "UPDATE cotizaciones SET syncStatus = 'PENDING_UPLOAD' " +
                        "WHERE path != ''"
                )
            }
        }

        /**
         * Distingue alumnos de profesores dentro de la misma tabla `alumnos`.
         * Los profesores reutilizan la infraestructura de fotos de registro
         * pero no tienen clases, dirección ni paquete asignado.
         * Se marca todo como pendiente para que el nuevo campo `tipo` se
         * suba a Firestore en el próximo SyncWorker.
         */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `tipo` TEXT NOT NULL DEFAULT 'ALUMNO'"
                )
                db.execSQL("UPDATE alumnos SET syncStatus = 'PENDING_UPLOAD'")
            }
        }

        /**
         * Para la pestaña Carro/Moto, el checklist de etapas, los alumnos
         * de refuerzo y el listado "terminados este mes":
         *  - `categoriaCarro` y `categoriaMoto` (un alumno puede tener las dos),
         *  - `modalidad` (NORMAL / REFUERZO),
         *  - `etapas` bitmask del checklist,
         *  - `terminadoAt` timestamp del cierre.
         */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `categoriaCarro` " +
                        "TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `categoriaMoto` " +
                        "TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `modalidad` " +
                        "TEXT NOT NULL DEFAULT 'NORMAL'"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `etapas` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `terminadoAt` INTEGER"
                )
                // Para los alumnos ya marcados como terminado antes de esta
                // migración, ponemos el timestamp actual como aproximación
                // para que aparezcan en la sección "terminados este mes".
                db.execSQL(
                    "UPDATE alumnos SET terminadoAt = ${System.currentTimeMillis()} " +
                        "WHERE terminado = 1"
                )
                db.execSQL("UPDATE alumnos SET syncStatus = 'PENDING_UPLOAD'")
            }
        }

        /**
         * Recrea la tabla `alumnos` con la forma final. Esta migración es
         * defensiva porque hubo dos variantes anteriores de v12 durante el
         * desarrollo:
         *   a) v12 "viejo" que agregó las columnas `categoria` y `etapas`.
         *   b) v12 "nuevo" que ya agregaba `categoriaCarro/Moto/modalidad/etapas/terminadoAt`.
         *
         * Para ambos casos, recreamos la tabla con las columnas que pide el
         * AlumnoEntity actual, preservamos los datos, y si existía la columna
         * legacy `categoria` migramos su valor a `categoriaCarro` o
         * `categoriaMoto` según el prefijo.
         */
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Aseguramos que las columnas nuevas existan (idempotente).
                listOf(
                    "ALTER TABLE alumnos ADD COLUMN categoriaCarro TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE alumnos ADD COLUMN categoriaMoto TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE alumnos ADD COLUMN modalidad TEXT NOT NULL DEFAULT 'NORMAL'",
                    "ALTER TABLE alumnos ADD COLUMN etapas INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE alumnos ADD COLUMN terminadoAt INTEGER"
                ).forEach { sql -> runCatching { db.execSQL(sql) } }

                // 2. Si existía el legacy `categoria`, migrar sus valores.
                runCatching {
                    db.execSQL(
                        "UPDATE alumnos SET categoriaMoto = categoria " +
                            "WHERE categoria LIKE 'A%' AND categoriaMoto = ''"
                    )
                    db.execSQL(
                        "UPDATE alumnos SET categoriaCarro = categoria " +
                            "WHERE (categoria LIKE 'B%' OR categoria LIKE 'C%') " +
                            "AND categoriaCarro = ''"
                    )
                }

                // 3. Recrear la tabla con el esquema final (sin `categoria`).
                db.execSQL(
                    """
                    CREATE TABLE alumnos_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nombre TEXT NOT NULL,
                        telefono TEXT NOT NULL,
                        direccion TEXT NOT NULL,
                        profesion TEXT NOT NULL,
                        notas TEXT NOT NULL DEFAULT '',
                        clasesPrevias INTEGER NOT NULL DEFAULT 0,
                        clasesPreviasCarro INTEGER NOT NULL DEFAULT 0,
                        clasesPreviasMoto INTEGER NOT NULL DEFAULT 0,
                        clasesAsignadasCarro INTEGER NOT NULL DEFAULT 0,
                        clasesAsignadasMoto INTEGER NOT NULL DEFAULT 0,
                        terminado INTEGER NOT NULL DEFAULT 0,
                        tipo TEXT NOT NULL DEFAULT 'ALUMNO',
                        categoriaCarro TEXT NOT NULL DEFAULT '',
                        categoriaMoto TEXT NOT NULL DEFAULT '',
                        modalidad TEXT NOT NULL DEFAULT 'NORMAL',
                        etapas INTEGER NOT NULL DEFAULT 0,
                        terminadoAt INTEGER,
                        firebaseId TEXT,
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING_UPLOAD',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO alumnos_new (
                        id, nombre, telefono, direccion, profesion, notas,
                        clasesPrevias, clasesPreviasCarro, clasesPreviasMoto,
                        clasesAsignadasCarro, clasesAsignadasMoto,
                        terminado, tipo, categoriaCarro, categoriaMoto,
                        modalidad, etapas, terminadoAt,
                        firebaseId, syncStatus, updatedAt
                    )
                    SELECT
                        id, nombre, telefono, direccion, profesion, notas,
                        clasesPrevias, clasesPreviasCarro, clasesPreviasMoto,
                        clasesAsignadasCarro, clasesAsignadasMoto,
                        terminado, tipo, categoriaCarro, categoriaMoto,
                        modalidad, etapas, terminadoAt,
                        firebaseId, 'PENDING_UPLOAD', updatedAt
                    FROM alumnos
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE alumnos")
                db.execSQL("ALTER TABLE alumnos_new RENAME TO alumnos")

                // 4. Para los que ya estaban terminados sin timestamp, ponemos
                //    el momento de la migración como aproximación.
                db.execSQL(
                    "UPDATE alumnos SET terminadoAt = ${System.currentTimeMillis()} " +
                        "WHERE terminado = 1 AND terminadoAt IS NULL"
                )
            }
        }

        /**
         * Crea la tabla `clases_teoria`: cada fila es un módulo registrado
         * en un slot (alumnoId, tipo, fase, numeroClase). Índice único en
         * esa tupla para evitar duplicados; CASCADE para borrar las clases
         * cuando se borra el alumno.
         */
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clases_teoria` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `alumnoId` INTEGER NOT NULL,
                        `tipo` TEXT NOT NULL,
                        `fase` TEXT NOT NULL,
                        `numeroClase` INTEGER NOT NULL,
                        `numeroModulo` INTEGER NOT NULL,
                        `fecha` INTEGER NOT NULL,
                        `firebaseId` TEXT,
                        `syncStatus` TEXT NOT NULL DEFAULT 'PENDING_UPLOAD',
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`alumnoId`) REFERENCES `alumnos`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_clases_teoria_alumnoId` " +
                        "ON `clases_teoria` (`alumnoId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_clases_teoria_alumnoId_tipo_fase_numeroClase` " +
                        "ON `clases_teoria` (`alumnoId`, `tipo`, `fase`, `numeroClase`)"
                )
            }
        }

        /**
         * Agrega `tipoMedio` (FOTO/VIDEO) a la tabla `registros_fotos`. Los
         * registros existentes quedan como FOTO (que es el comportamiento
         * histórico).
         */
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `registros_fotos` ADD COLUMN `tipoMedio` " +
                        "TEXT NOT NULL DEFAULT 'FOTO'"
                )
            }
        }

        /**
         * Tres cambios:
         *  - `alumnos.createdAt`: fecha de registro del alumno. Los existentes
         *    quedan en 0 (la UI oculta la fecha en ese caso).
         *  - `alumnos.etapasFechas`: fecha en que se marcó cada etapa del
         *    checklist ("orden:millis;...").
         *  - `clases_teoria.numeroModulo` pasa de INTEGER a TEXT para permitir
         *    módulos con texto libre ("7-8", "Repaso señales"). SQLite no
         *    permite cambiar el tipo con ALTER, así que se recrea la tabla.
         */
        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `createdAt` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `etapasFechas` " +
                        "TEXT NOT NULL DEFAULT ''"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clases_teoria_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `alumnoId` INTEGER NOT NULL,
                        `tipo` TEXT NOT NULL,
                        `fase` TEXT NOT NULL,
                        `numeroClase` INTEGER NOT NULL,
                        `numeroModulo` TEXT NOT NULL,
                        `fecha` INTEGER NOT NULL,
                        `firebaseId` TEXT,
                        `syncStatus` TEXT NOT NULL DEFAULT 'PENDING_UPLOAD',
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`alumnoId`) REFERENCES `alumnos`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `clases_teoria_new` (
                        id, alumnoId, tipo, fase, numeroClase, numeroModulo,
                        fecha, firebaseId, syncStatus, updatedAt
                    )
                    SELECT
                        id, alumnoId, tipo, fase, numeroClase,
                        CAST(numeroModulo AS TEXT),
                        fecha, firebaseId, 'PENDING_UPLOAD', updatedAt
                    FROM `clases_teoria`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `clases_teoria`")
                db.execSQL("ALTER TABLE `clases_teoria_new` RENAME TO `clases_teoria`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_clases_teoria_alumnoId` " +
                        "ON `clases_teoria` (`alumnoId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_clases_teoria_alumnoId_tipo_fase_numeroClase` " +
                        "ON `clases_teoria` (`alumnoId`, `tipo`, `fase`, `numeroClase`)"
                )
            }
        }

        /**
         * `alumnos.valorPaquete`: valor total acordado del paquete (COP) para
         * calcular saldos/deudas cruzando con los pagos registrados.
         */
        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `valorPaquete` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * `alumnos.tokenAgenda`: token del link personal de reservas. Arranca
         * vacío en todos; se genera la primera vez que el instructor le manda
         * el link a cada alumno.
         */
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `alumnos` ADD COLUMN `tokenAgenda` " +
                        "TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        /**
         * Todas las migraciones, en orden. Las pruebas verifican que la cadena
         * no tenga huecos y que llegue a la versión actual: si subes la
         * versión y olvidas la migración, falla la prueba y no el teléfono
         * del instructor.
         */
        internal val MIGRACIONES: Array<Migration> = arrayOf(
            MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
            MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
            MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14,
            MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
            MIGRATION_17_18
        )

        fun obtener(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "clase_al_volante.db"
                )
                    .addMigrations(*MIGRACIONES)
                    // SIN fallbackToDestructiveMigration: esta base guarda la
                    // contabilidad de un negocio (alumnos, pagos, rutas de las
                    // fotos de evidencia). Si algún día falta una migración,
                    // preferimos que la app falle de una —y se note en
                    // desarrollo— a que borre los datos del instructor en
                    // silencio. Al agregar una versión nueva, agrega también
                    // su Migration aquí.
                    //
                    // Sí permitimos el borrado al BAJAR de versión: eso solo
                    // pasa instalando encima un APK más viejo, donde no hay
                    // forma de interpretar el esquema nuevo.
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build().also { INSTANCE = it }
            }
    }
}
