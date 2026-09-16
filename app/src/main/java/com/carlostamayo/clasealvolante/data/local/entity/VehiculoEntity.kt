package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

enum class TipoVehiculo { MOTO, CARRO }

@Entity(tableName = "vehiculos")
data class VehiculoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: TipoVehiculo,
    val placa: String,

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
