package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Ignore
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

enum class EstadoSesion { PROGRAMADA, CANCELADA, TOMADA }

/**
 * Una "clase" base dura 45 min. Una "sección" agrupa N clases
 * (numeroClases = 2 => 90 min, etc.).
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
    val ciudad: String = "Bogotá",

    /** Tipo de clase (independiente del vehículo, que puede ser nulo). */
    val tipoClase: TipoVehiculo = TipoVehiculo.CARRO,

    val estado: EstadoSesion = EstadoSesion.PROGRAMADA,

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
    val duracionMinutos: Int get() = numeroClases * 45
}
