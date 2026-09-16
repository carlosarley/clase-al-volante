package com.carlostamayo.clasealvolante.data.local

import androidx.room.TypeConverter
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.MetodoPago
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoMedio
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

class Converters {
    @TypeConverter fun toEstado(v: String): EstadoSesion = EstadoSesion.valueOf(v)
    @TypeConverter fun fromEstado(e: EstadoSesion): String = e.name

    @TypeConverter fun toTipo(v: String): TipoVehiculo = TipoVehiculo.valueOf(v)
    @TypeConverter fun fromTipo(t: TipoVehiculo): String = t.name

    @TypeConverter fun toMetodo(v: String): MetodoPago = MetodoPago.valueOf(v)
    @TypeConverter fun fromMetodo(m: MetodoPago): String = m.name

    @TypeConverter fun toSync(v: String): SyncStatus = SyncStatus.valueOf(v)
    @TypeConverter fun fromSync(s: SyncStatus): String = s.name

    @TypeConverter fun toTipoPersona(v: String): TipoPersona = TipoPersona.valueOf(v)
    @TypeConverter fun fromTipoPersona(t: TipoPersona): String = t.name

    @TypeConverter fun toModalidad(v: String): ModalidadAlumno =
        runCatching { ModalidadAlumno.valueOf(v) }.getOrDefault(ModalidadAlumno.NORMAL)
    @TypeConverter fun fromModalidad(m: ModalidadAlumno): String = m.name

    @TypeConverter fun toFaseTeoria(v: String): FaseTeoria =
        runCatching { FaseTeoria.valueOf(v) }.getOrDefault(FaseTeoria.TEORIA)
    @TypeConverter fun fromFaseTeoria(f: FaseTeoria): String = f.name

    @TypeConverter fun toTipoMedio(v: String): TipoMedio =
        runCatching { TipoMedio.valueOf(v) }.getOrDefault(TipoMedio.FOTO)
    @TypeConverter fun fromTipoMedio(t: TipoMedio): String = t.name
}
