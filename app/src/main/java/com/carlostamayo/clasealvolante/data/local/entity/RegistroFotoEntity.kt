package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

/**
 * Tipo de medio guardado en un slot de registro: foto (JPEG) o video (MP4).
 * Los videos se muestran con un reproductor que loopea automáticamente.
 */
enum class TipoMedio { FOTO, VIDEO }

/**
 * Medio (foto o video) de registro asociado a un alumno. Cada alumno tiene
 * 6 slots; en cada uno puede haber una foto o un video. A diferencia de la
 * evidencia de sesiones, estos se guardan en su calidad original para servir
 * como registro/documento del proceso del alumno.
 *
 * El nombre `RegistroFotoEntity` se conserva por compatibilidad con la tabla
 * `registros_fotos` y el resto del código que ya la referenciaba; ahora puede
 * contener tanto fotos como videos según `tipoMedio`.
 */
@Entity(
    tableName = "registros_fotos",
    foreignKeys = [
        ForeignKey(
            entity = AlumnoEntity::class,
            parentColumns = ["id"],
            childColumns = ["alumnoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("alumnoId"), Index(value = ["alumnoId", "slot"], unique = true)]
)
data class RegistroFotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alumnoId: Long,
    /** Posición 0..5 dentro de la grilla del alumno. */
    val slot: Int,
    /** Ruta absoluta del archivo en almacenamiento interno (vacío si el medio
     * solo existe en la nube y aún no se descargó). */
    val path: String,
    val createdAt: Long = System.currentTimeMillis(),

    /** File ID en Google Drive (carpeta "Clase al Volante / Registros alumnos"). */
    val driveFileId: String? = null,

    /** FOTO (default) o VIDEO. Determina cómo se renderiza en la UI. */
    val tipoMedio: TipoMedio = TipoMedio.FOTO,

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
