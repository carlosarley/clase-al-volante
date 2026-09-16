package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

/**
 * Fase del proceso teórico:
 *  - TEORIA: clases magistrales (módulos del manual).
 *  - TALLER: clases prácticas de taller.
 */
enum class FaseTeoria { TEORIA, TALLER }

/**
 * Una clase de teoría o taller registrada para un alumno. Cada slot está
 * identificado por (alumnoId, tipo, fase, numeroClase) y guarda qué módulo
 * se vio ese día.
 *
 * El número de slots depende de la categoría del alumno (ver `ConfigTeoria`).
 */
@Entity(
    tableName = "clases_teoria",
    foreignKeys = [
        ForeignKey(
            entity = AlumnoEntity::class,
            parentColumns = ["id"],
            childColumns = ["alumnoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("alumnoId"),
        Index(
            value = ["alumnoId", "tipo", "fase", "numeroClase"],
            unique = true
        )
    ]
)
data class ClaseTeoriaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alumnoId: Long,
    /** CARRO o MOTO — coincide con la categoría a la que pertenece el slot. */
    val tipo: TipoVehiculo,
    val fase: FaseTeoria,
    /** 1..N (depende del plan: ej. 1..13 para teoría B1, 1..3 para taller B1). */
    val numeroClase: Int,
    /**
     * Módulo que se vio ese día (lo que el instructor anota). Texto libre:
     * puede ser un número ("7"), un rango ("7-8") o un nombre ("Repaso señales").
     */
    val numeroModulo: String,
    /** Fecha en que se registró (autocompletado al guardar). */
    val fecha: Long = System.currentTimeMillis(),

    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
