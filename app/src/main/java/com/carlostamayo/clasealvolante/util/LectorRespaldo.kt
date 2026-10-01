package com.carlostamayo.clasealvolante.util

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.MetodoPago
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Lo que trae un archivo de respaldo, ya convertido a entidades. Los `id`
 * son los del celular donde se exportó: sirven para enlazar clases y pagos
 * con su alumno, no para guardarlos tal cual.
 */
data class ContenidoRespaldo(
    val alumnos: List<AlumnoEntity>,
    val vehiculos: List<VehiculoEntity>,
    val sesiones: List<SesionEntity>,
    val pagos: List<PagoEntity>,
    val clasesTeoria: List<ClaseTeoriaEntity>
)

/** El archivo no es un respaldo de la app, está dañado o es de una versión más nueva. */
class RespaldoInvalidoException(mensaje: String) : Exception(mensaje)

/**
 * Lee el JSON que genera [RespaldoDatos] (versión 1 y 2). Lo que falte en una
 * versión vieja toma el valor por defecto de la entidad; un valor de un enum
 * que ya no exista también, para no rechazar todo el archivo por un campo.
 */
object LectorRespaldo {

    fun leer(texto: String): ContenidoRespaldo {
        val raiz = try {
            JSONObject(texto)
        } catch (e: JSONException) {
            throw RespaldoInvalidoException("El archivo no es un respaldo de Clase al Volante.")
        }
        if (!raiz.has("alumnos")) {
            throw RespaldoInvalidoException("El archivo no es un respaldo de Clase al Volante.")
        }
        if (raiz.optInt("version", 1) > RespaldoDatos.VERSION) {
            throw RespaldoInvalidoException(
                "Este respaldo es de una versión más nueva de la app. Actualízala e intenta de nuevo."
            )
        }
        return try {
            ContenidoRespaldo(
                alumnos = raiz.objetos("alumnos").map(::alumno),
                vehiculos = raiz.objetos("vehiculos").map(::vehiculo),
                sesiones = raiz.objetos("sesiones").map(::sesion),
                pagos = raiz.objetos("pagos").map(::pago),
                clasesTeoria = raiz.objetos("clasesTeoria").map(::claseTeoria)
            )
        } catch (e: JSONException) {
            throw RespaldoInvalidoException("El respaldo está incompleto o dañado.")
        }
    }

    private fun alumno(o: JSONObject) = AlumnoEntity(
        id = o.getLong("id"),
        nombre = o.getString("nombre"),
        telefono = o.optString("telefono"),
        direccion = o.optString("direccion"),
        profesion = o.optString("profesion"),
        notas = o.optString("notas"),
        clasesPreviasCarro = o.optInt("clasesPreviasCarro"),
        clasesPreviasMoto = o.optInt("clasesPreviasMoto"),
        clasesAsignadasCarro = o.optInt("clasesAsignadasCarro"),
        clasesAsignadasMoto = o.optInt("clasesAsignadasMoto"),
        valorPaquete = o.optLong("valorPaquete"),
        terminado = o.optBoolean("terminado"),
        tipo = enumO(o.optString("tipo"), TipoPersona.ALUMNO),
        categoriaCarro = o.optString("categoriaCarro"),
        categoriaMoto = o.optString("categoriaMoto"),
        modalidad = enumO(o.optString("modalidad"), ModalidadAlumno.NORMAL),
        etapas = o.optInt("etapas"),
        etapasFechas = o.optString("etapasFechas"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        terminadoAt = o.largoONulo("terminadoAt")
    )

    private fun vehiculo(o: JSONObject) = VehiculoEntity(
        id = o.getLong("id"),
        tipo = enumO(o.optString("tipo"), TipoVehiculo.CARRO),
        placa = o.getString("placa")
    )

    private fun sesion(o: JSONObject) = SesionEntity(
        id = o.getLong("id"),
        alumnoId = o.getLong("alumnoId"),
        vehiculoId = o.largoONulo("vehiculoId"),
        fechaInicio = o.getLong("fechaInicio"),
        numeroClases = o.optInt("numeroClases", 1),
        minutosPorClase = o.optInt("minutosPorClase", HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO),
        ciudad = o.optString("ciudad", "Bogotá"),
        tipoClase = enumO(o.optString("tipoClase"), TipoVehiculo.CARRO),
        estado = enumO(o.optString("estado"), EstadoSesion.PROGRAMADA),
        motivoCancelacion = o.optString("motivoCancelacion", ""),
        fotoEvidenciaUrl = o.textoONulo("fotoEvidenciaUrl"),
        fotoEvidenciaDriveId = o.textoONulo("fotoEvidenciaDriveId")
    )

    private fun pago(o: JSONObject) = PagoEntity(
        id = o.getLong("id"),
        alumnoId = o.getLong("alumnoId"),
        monto = o.getLong("monto"),
        fecha = o.getLong("fecha"),
        concepto = o.optString("concepto"),
        metodo = enumO(o.optString("metodo"), MetodoPago.EFECTIVO)
    )

    private fun claseTeoria(o: JSONObject) = ClaseTeoriaEntity(
        id = o.getLong("id"),
        alumnoId = o.getLong("alumnoId"),
        tipo = enumO(o.optString("tipo"), TipoVehiculo.CARRO),
        fase = enumO(o.optString("fase"), FaseTeoria.TEORIA),
        numeroClase = o.getInt("numeroClase"),
        numeroModulo = o.optString("numeroModulo"),
        fecha = o.optLong("fecha", System.currentTimeMillis())
    )

    private fun JSONObject.objetos(clave: String): List<JSONObject> {
        val array = optJSONArray(clave) ?: JSONArray()
        return List(array.length()) { array.getJSONObject(it) }
    }

    private fun JSONObject.largoONulo(clave: String): Long? =
        if (!has(clave) || isNull(clave)) null else getLong(clave)

    private fun JSONObject.textoONulo(clave: String): String? =
        if (!has(clave) || isNull(clave)) null else getString(clave)

    private inline fun <reified E : Enum<E>> enumO(texto: String, defecto: E): E =
        enumValues<E>().firstOrNull { it.name == texto } ?: defecto
}
