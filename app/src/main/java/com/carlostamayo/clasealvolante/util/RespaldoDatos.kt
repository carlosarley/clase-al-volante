package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.carlostamayo.clasealvolante.data.local.AppDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exporta toda la base local a un archivo JSON que el instructor puede guardar
 * donde quiera (Drive, correo, WhatsApp a sí mismo).
 *
 * Existe porque hasta ahora el único respaldo eran Firestore y Drive: si se
 * pierde el acceso a la cuenta de Google, no había forma de sacar los datos.
 * El archivo es texto plano legible, no un binario propietario, así que sirve
 * igual para consultarlo a mano en una hoja de cálculo.
 *
 * NO incluye las fotos (pesan y ya viven en Drive): incluye los datos, que son
 * lo irrecuperable. [ImportarRespaldo] lo vuelve a cargar.
 */
object RespaldoDatos {

    /**
     * Genera el archivo y abre el selector para compartirlo. Devuelve false si
     * algo falló (sin espacio, base corrupta); el llamador avisa al usuario.
     */
    suspend fun generarYCompartir(context: Context): Boolean = runCatching {
        val archivo = generar(context)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            archivo
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, archivo.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(intent, "Guardar respaldo")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    /** Escribe el JSON en la carpeta de compartidos y devuelve el archivo. */
    private suspend fun generar(context: Context): File {
        val db = AppDatabase.obtener(context)
        val raiz = JSONObject().apply {
            put("version", VERSION)
            put("generadoEn", System.currentTimeMillis())
            put("app", "Clase al Volante")
            put("alumnos", alumnos(db))
            put("vehiculos", vehiculos(db))
            put("sesiones", sesiones(db))
            put("pagos", pagos(db))
            put("clasesTeoria", clasesTeoria(db))
        }

        // Va a la carpeta que el FileProvider ya expone para compartir
        // (`@xml/file_paths`), no a Descargas: así no hace falta permiso de
        // almacenamiento.
        val carpeta = File(context.cacheDir, "respaldos").apply { mkdirs() }
        val nombre = "clase-al-volante-" + FORMATO_NOMBRE.format(Date()) + ".json"
        return File(carpeta, nombre).apply {
            writeText(raiz.toString(2))
        }
    }

    private suspend fun alumnos(db: AppDatabase): JSONArray {
        val array = JSONArray()
        db.alumnoDao().todosLosAlumnosOnce().forEach { a ->
            array.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("nombre", a.nombre)
                    put("telefono", a.telefono)
                    put("direccion", a.direccion)
                    put("profesion", a.profesion)
                    put("notas", a.notas)
                    put("categoriaCarro", a.categoriaCarro)
                    put("categoriaMoto", a.categoriaMoto)
                    put("modalidad", a.modalidad.name)
                    put("clasesPreviasCarro", a.clasesPreviasCarro)
                    put("clasesPreviasMoto", a.clasesPreviasMoto)
                    put("clasesAsignadasCarro", a.clasesAsignadasCarro)
                    put("clasesAsignadasMoto", a.clasesAsignadasMoto)
                    put("valorPaquete", a.valorPaquete)
                    put("terminado", a.terminado)
                    put("terminadoAt", a.terminadoAt ?: JSONObject.NULL)
                    put("tipo", a.tipo.name)
                    put("etapas", a.etapas)
                    put("etapasFechas", a.etapasFechas)
                    put("createdAt", a.createdAt)
                }
            )
        }
        return array
    }

    private suspend fun vehiculos(db: AppDatabase): JSONArray {
        val array = JSONArray()
        db.vehiculoDao().todosOnce().forEach { v ->
            array.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("placa", v.placa)
                    put("tipo", v.tipo.name)
                }
            )
        }
        return array
    }

    private suspend fun sesiones(db: AppDatabase): JSONArray {
        val array = JSONArray()
        // Ventana amplia: desde 2020 hasta cinco años adelante cubre cualquier
        // historial real sin tener que agregar una consulta nueva al DAO.
        db.sesionDao().enRango(DESDE_SIEMPRE, HASTA_SIEMPRE).forEach { s ->
            array.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("alumnoId", s.alumnoId)
                    put("vehiculoId", s.vehiculoId ?: JSONObject.NULL)
                    put("fechaInicio", s.fechaInicio)
                    put("fechaLegible", FORMATO_FECHA.format(Date(s.fechaInicio)))
                    put("numeroClases", s.numeroClases)
                    put("minutosPorClase", s.minutosPorClase)
                    put("tipoClase", s.tipoClase.name)
                    put("estado", s.estado.name)
                    put("motivoCancelacion", s.motivoCancelacion)
                    put("ciudad", s.ciudad)
                    put("fotoEvidenciaUrl", s.fotoEvidenciaUrl ?: JSONObject.NULL)
                    put("fotoEvidenciaDriveId", s.fotoEvidenciaDriveId ?: JSONObject.NULL)
                }
            )
        }
        return array
    }

    private suspend fun pagos(db: AppDatabase): JSONArray {
        val array = JSONArray()
        db.pagoDao().todosOnce().forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("alumnoId", p.alumnoId)
                    put("monto", p.monto)
                    put("fecha", p.fecha)
                    put("fechaLegible", FORMATO_FECHA.format(Date(p.fecha)))
                    put("concepto", p.concepto)
                    put("metodo", p.metodo.name)
                }
            )
        }
        return array
    }

    private suspend fun clasesTeoria(db: AppDatabase): JSONArray {
        val array = JSONArray()
        db.claseTeoriaDao().todasOnce().forEach { c ->
            array.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("alumnoId", c.alumnoId)
                    put("tipo", c.tipo.name)
                    put("fase", c.fase.name)
                    put("numeroClase", c.numeroClase)
                    put("numeroModulo", c.numeroModulo)
                    put("fecha", c.fecha)
                    put("fechaLegible", FORMATO_FECHA.format(Date(c.fecha)))
                }
            )
        }
        return array
    }

    /**
     * 2 agregó los campos que faltaban para poder importar el archivo
     * (etapas, tipo de persona, enlaces a la foto en Drive). [ImportarRespaldo]
     * lee las dos versiones.
     */
    const val VERSION = 2

    private val FORMATO_NOMBRE = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US)
    private val FORMATO_FECHA =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("es", "CO"))

    /** 1 de enero de 2020. */
    internal const val DESDE_SIEMPRE = 1_577_836_800_000L

    /** 1 de enero de 2040: no hay agenda más allá. */
    internal const val HASTA_SIEMPRE = 2_208_988_800_000L
}
