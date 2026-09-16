package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

enum class MetodoPago { EFECTIVO, TRANSFERENCIA, TARJETA, OTRO }

/**
 * Pago realizado por un alumno. El monto se guarda en pesos colombianos (COP),
 * sin decimales (es la convención habitual de la moneda).
 */
@Entity(
    tableName = "pagos",
    foreignKeys = [
        ForeignKey(
            entity = AlumnoEntity::class,
            parentColumns = ["id"],
            childColumns = ["alumnoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("alumnoId")]
)
data class PagoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alumnoId: Long,

    val monto: Long,                  // COP, sin decimales
    val fecha: Long,                  // epoch millis del pago
    val concepto: String = "",
    val metodo: MetodoPago = MetodoPago.EFECTIVO,

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
