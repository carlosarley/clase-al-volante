package com.carlostamayo.clasealvolante.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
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
        const val VERSION = 20

        @Volatile private var INSTANCE: AppDatabase? = null

        /** Todas las migraciones, en orden (ver [Migraciones]). */
        internal val MIGRACIONES: Array<Migration> = Migraciones.TODAS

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
                    // su Migration en Migraciones.kt.
                    //
                    // Sí permitimos el borrado al BAJAR de versión: eso solo
                    // pasa instalando encima un APK más viejo, donde no hay
                    // forma de interpretar el esquema nuevo.
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build().also { INSTANCE = it }
            }
    }
}
