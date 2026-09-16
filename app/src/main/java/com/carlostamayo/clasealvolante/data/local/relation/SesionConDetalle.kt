package com.carlostamayo.clasealvolante.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity

/** Sesión con su alumno y vehículo resueltos, para mostrar en el calendario. */
data class SesionConDetalle(
    @Embedded val sesion: SesionEntity,
    @Relation(parentColumn = "alumnoId", entityColumn = "id")
    val alumno: AlumnoEntity,
    @Relation(parentColumn = "vehiculoId", entityColumn = "id")
    val vehiculo: VehiculoEntity?
)
