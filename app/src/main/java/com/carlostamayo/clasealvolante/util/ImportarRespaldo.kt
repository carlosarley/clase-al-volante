package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.carlostamayo.clasealvolante.data.local.AppDatabase
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker

/** Cuántos registros nuevos entraron de cada tipo. */
data class ResultadoImportacion(
    val alumnos: Int = 0,
    val vehiculos: Int = 0,
    val sesiones: Int = 0,
    val pagos: Int = 0,
    val clasesTeoria: Int = 0
) {
    val total: Int get() = alumnos + vehiculos + sesiones + pagos + clasesTeoria
}

/** Dónde se guarda lo importado: la base de la app o, en las pruebas, listas en memoria. */
interface DestinoImportacion {
    suspend fun alumnos(): List<AlumnoEntity>
    suspend fun vehiculos(): List<VehiculoEntity>
    suspend fun sesiones(): List<SesionEntity>
    suspend fun pagos(): List<PagoEntity>
    suspend fun clasesTeoria(): List<ClaseTeoriaEntity>
    suspend fun insertar(alumno: AlumnoEntity): Long
    suspend fun insertar(vehiculo: VehiculoEntity): Long
    suspend fun insertar(sesion: SesionEntity): Long
    suspend fun insertar(pago: PagoEntity): Long
    suspend fun insertar(clase: ClaseTeoriaEntity): Long
}

/**
 * Carga un archivo de [RespaldoDatos] en la app. Solo SUMA: lo que ya existe
 * se deja como está y nunca se borra ni se sobrescribe nada. Así se puede
 * importar dos veces el mismo archivo, o uno viejo sobre datos nuevos, sin
 * dañar lo que hay.
 *
 * "Ya existe" se decide por los datos, no por el id (los id cambian de un
 * celular a otro): un alumno por nombre y teléfono, un vehículo por placa, una
 * clase por alumno, hora y tipo, un pago por alumno, fecha y monto, y una
 * clase de teoría por alumno, tipo, fase y número.
 *
 * Todo lo que entra queda pendiente de subir, así la sincronización lo manda
 * a la nube de la cuenta con la que se inició sesión.
 */
object ImportarRespaldo {

    /** Lee el archivo elegido, lo carga en una sola transacción y pide sincronizar. */
    suspend fun importar(context: Context, uri: Uri): ResultadoImportacion {
        val texto = context.contentResolver.openInputStream(uri)
            ?.bufferedReader()?.use { it.readText() }
            ?: throw RespaldoInvalidoException("No se pudo abrir el archivo.")
        val contenido = LectorRespaldo.leer(texto)
        val db = AppDatabase.obtener(context)
        val resultado = db.withTransaction { combinar(contenido, DestinoRoom(db)) }
        if (resultado.total > 0) SyncWorker.encolar(context)
        return resultado
    }

    suspend fun combinar(
        contenido: ContenidoRespaldo,
        destino: DestinoImportacion,
        ahora: Long = System.currentTimeMillis()
    ): ResultadoImportacion {
        // id en el respaldo -> id en esta base
        val idAlumno = HashMap<Long, Long>()
        val idVehiculo = HashMap<Long, Long>()

        val alumnos = destino.alumnos().associate { claveAlumno(it) to it.id }.toMutableMap()
        var nuevosAlumnos = 0
        contenido.alumnos.forEach { a ->
            idAlumno[a.id] = alumnos.getOrPut(claveAlumno(a)) {
                nuevosAlumnos++
                destino.insertar(
                    a.copy(
                        id = 0, tokenAgenda = "", firebaseId = null,
                        syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = ahora
                    )
                )
            }
        }

        val vehiculos = destino.vehiculos().associate { clavePlaca(it.placa) to it.id }.toMutableMap()
        var nuevosVehiculos = 0
        contenido.vehiculos.forEach { v ->
            idVehiculo[v.id] = vehiculos.getOrPut(clavePlaca(v.placa)) {
                nuevosVehiculos++
                destino.insertar(
                    v.copy(id = 0, firebaseId = null, syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = ahora)
                )
            }
        }

        val sesiones = destino.sesiones().mapTo(HashSet()) { Triple(it.alumnoId, it.fechaInicio, it.tipoClase) }
        var nuevasSesiones = 0
        contenido.sesiones.forEach { s ->
            val alumnoId = idAlumno[s.alumnoId] ?: return@forEach
            if (!sesiones.add(Triple(alumnoId, s.fechaInicio, s.tipoClase))) return@forEach
            destino.insertar(
                s.copy(
                    id = 0,
                    alumnoId = alumnoId,
                    vehiculoId = s.vehiculoId?.let(idVehiculo::get),
                    // La foto local era de otro celular; la de Drive (url/id) sí sirve.
                    fotoEvidenciaPath = null,
                    firebaseId = null,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = ahora
                )
            )
            nuevasSesiones++
        }

        val pagos = destino.pagos().mapTo(HashSet()) { Triple(it.alumnoId, it.fecha, it.monto) }
        var nuevosPagos = 0
        contenido.pagos.forEach { p ->
            val alumnoId = idAlumno[p.alumnoId] ?: return@forEach
            if (!pagos.add(Triple(alumnoId, p.fecha, p.monto))) return@forEach
            destino.insertar(
                p.copy(
                    id = 0, alumnoId = alumnoId, firebaseId = null,
                    syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = ahora
                )
            )
            nuevosPagos++
        }

        val teoria = destino.clasesTeoria().mapTo(HashSet()) { claveTeoria(it.alumnoId, it) }
        var nuevasTeoria = 0
        contenido.clasesTeoria.forEach { c ->
            val alumnoId = idAlumno[c.alumnoId] ?: return@forEach
            if (!teoria.add(claveTeoria(alumnoId, c))) return@forEach
            destino.insertar(
                c.copy(
                    id = 0, alumnoId = alumnoId, firebaseId = null,
                    syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = ahora
                )
            )
            nuevasTeoria++
        }

        return ResultadoImportacion(nuevosAlumnos, nuevosVehiculos, nuevasSesiones, nuevosPagos, nuevasTeoria)
    }

    /** Resumen para mostrarle al instructor. */
    fun resumen(r: ResultadoImportacion): String {
        if (r.total == 0) return "Todo lo del respaldo ya estaba en la app. No se agregó nada."
        val partes = listOfNotNull(
            contar(r.alumnos, "alumno", "alumnos"),
            contar(r.sesiones, "clase", "clases"),
            contar(r.pagos, "pago", "pagos"),
            contar(r.vehiculos, "vehículo", "vehículos"),
            contar(r.clasesTeoria, "clase de teoría", "clases de teoría")
        )
        return "Se agregaron " + partes.joinToString(", ") + "."
    }

    private fun contar(n: Int, uno: String, varios: String) = when (n) {
        0 -> null
        1 -> "1 $uno"
        else -> "$n $varios"
    }

    private fun claveAlumno(a: AlumnoEntity): String =
        a.nombre.trim().lowercase().replace(Regex("\\s+"), " ") + "|" + a.telefono.filter(Char::isDigit)

    private fun clavePlaca(placa: String): String = placa.uppercase().filter(Char::isLetterOrDigit)

    private fun claveTeoria(alumnoId: Long, c: ClaseTeoriaEntity) =
        listOf(alumnoId, c.tipo, c.fase, c.numeroClase)
}

/** La base real de la app. */
private class DestinoRoom(private val db: AppDatabase) : DestinoImportacion {
    override suspend fun alumnos() = db.alumnoDao().todosLosAlumnosOnce()
    override suspend fun vehiculos() = db.vehiculoDao().todosOnce()
    override suspend fun sesiones() =
        db.sesionDao().enRango(RespaldoDatos.DESDE_SIEMPRE, RespaldoDatos.HASTA_SIEMPRE)
    override suspend fun pagos() = db.pagoDao().todosOnce()
    override suspend fun clasesTeoria() = db.claseTeoriaDao().todasOnce()
    override suspend fun insertar(alumno: AlumnoEntity) = db.alumnoDao().insertar(alumno)
    override suspend fun insertar(vehiculo: VehiculoEntity) = db.vehiculoDao().insertar(vehiculo)
    override suspend fun insertar(sesion: SesionEntity) = db.sesionDao().upsert(sesion)
    override suspend fun insertar(pago: PagoEntity) = db.pagoDao().upsert(pago)
    override suspend fun insertar(clase: ClaseTeoriaEntity) = db.claseTeoriaDao().insertar(clase)
}
