package com.carlostamayo.clasealvolante.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity

/** Pago con el alumno resuelto, para mostrar en la lista de pagos. */
data class PagoConAlumno(
    @Embedded val pago: PagoEntity,
    @Relation(parentColumn = "alumnoId", entityColumn = "id")
    val alumno: AlumnoEntity
)
