package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

/**
 * Imagen suelta usada como cotización (precios, paquetes) que el instructor
 * comparte por WhatsApp a posibles alumnos. Los metadatos viajan a Firestore;
 * la imagen en sí solo viaja cuando agreguemos Drive.
 */
@Entity(tableName = "cotizaciones")
data class CotizacionImagenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Etiqueta opcional, ej. "Paquete 10 clases carro". */
    val titulo: String = "",
    /** Ruta absoluta dentro de filesDir; vacío si aún no se descargó la imagen
     *  desde otro dispositivo. */
    val path: String,
    val createdAt: Long = System.currentTimeMillis(),

    /** File ID en Google Drive (carpeta "Clase al Volante / Cotizaciones"). */
    val driveFileId: String? = null,

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
