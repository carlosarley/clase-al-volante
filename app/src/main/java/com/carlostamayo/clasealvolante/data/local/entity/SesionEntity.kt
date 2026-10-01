package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Ignore
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal

enum class EstadoSesion { PROGRAMADA, CANCELADA, TOMADA }

/**
 * Una "clase" base dura [minutosPorClase] (45 min por defecto). Una "sección"
 * agrupa N clases (numeroClases = 2 => 90 min con clases de 45, etc.).
 */
@Entity(
    tableName = "sesiones",
    foreignKeys = [
        ForeignKey(
            entity = AlumnoEntity::class,
            parentColumns = ["id"],
            childColumns = ["alumnoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VehiculoEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehiculoId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("alumnoId"), Index("vehiculoId")]
)
data class SesionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alumnoId: Long,
    val vehiculoId: Long?,

    val fechaInicio: Long,            // epoch millis del inicio
    val numeroClases: Int = 1,        // 2 => 90 min
    /**
     * Lo que duraba cada clase cuando se agendó. Se guarda por sesión para que
     * cambiar la duración en la configuración no mueva las clases ya hechas.
     */
    val minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
    val ciudad: String = "Bogotá",

    /** Tipo de clase (independiente del vehículo, que puede ser nulo). */
    val tipoClase: TipoVehiculo = TipoVehiculo.CARRO,

    val estado: EstadoSesion = EstadoSesion.PROGRAMADA,

    /**
     * Por qué se canceló (lo escribe el alumno al pedirlo desde la web, o el
     * instructor al cancelar). Opcional: vacío si nadie dijo nada. El alumno
     * lo ve en su historial.
     */
    val motivoCancelacion: String = "",

    // Evidencia fotográfica: ruta local + URL remota (tras subir)
    val fotoEvidenciaPath: String? = null,
    val fotoEvidenciaUrl: String? = null,
    /** File ID en Google Drive (carpeta "Clase al Volante / Evidencia clases"). */
    val fotoEvidenciaDriveId: String? = null,

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
) {
    @get:Ignore
    val duracionMinutos: Int get() = numeroClases * minutosPorClase
}
