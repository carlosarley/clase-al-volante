package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.RegistroFotoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

/** Desglose de clases tomadas por tipo. */
data class ConteoClases(
    val carro: Int,
    val moto: Int
) {
    val total: Int get() = carro + moto
}

class AlumnoRepository(
    private val context: Context,
    private val alumnoDao: AlumnoDao,
    private val sesionDao: SesionDao,
    private val registroFotoDao: RegistroFotoDao,
    private val firebaseSync: FirebaseSync?,
    /** Republica el saldo del paquete que ve el alumno en su link. */
    private val accesoAgenda: AccesoAgendaRepository? = null
) {
    fun observarAlumnos(): Flow<List<AlumnoEntity>> = alumnoDao.observarTodos()

    /** Solo alumnos que aún están en proceso (no marcados como terminados). */
    fun observarActivos(): Flow<List<AlumnoEntity>> = alumnoDao.observarActivos()

    /** Solo alumnos terminados (sirve a la pantalla Registros). */
    fun observarTerminados(): Flow<List<AlumnoEntity>> = alumnoDao.observarTerminados()

    /** Profesores (no son alumnos: solo tienen nombre y fotos de registro). */
    fun observarProfesores(): Flow<List<AlumnoEntity>> = alumnoDao.observarProfesores()

    /**
     * Crea un profesor con solo el nombre. Los demás campos quedan vacíos
     * porque a los profesores no se les agendan clases ni se les asigna
     * paquete: solo aparecen en Registros para guardar fotos.
     */
    suspend fun guardarProfesor(nombre: String): Long = guardar(
        AlumnoEntity(
            nombre = nombre,
            telefono = "",
            direccion = "",
            profesion = "",
            tipo = TipoPersona.PROFESOR
        )
    )

    /** Renombra a un profesor preservando su id y metadatos de sync. */
    suspend fun renombrarProfesor(profesor: AlumnoEntity, nuevoNombre: String) {
        actualizar(profesor.copy(nombre = nuevoNombre))
    }

    fun observarAlumno(id: Long): Flow<AlumnoEntity?> = alumnoDao.observarPorId(id)

    /**
     * Desglose de clases tomadas por tipo. Para cada tipo suma:
     *   - el contador histórico previo a la app (clasesPreviasCarro/Moto), y
     *   - las sesiones registradas en la app marcadas como TOMADA con ese tipoClase.
     */
    fun clasesPorTipo(alumnoId: Long): Flow<ConteoClases> = combine(
        alumnoDao.observarPorId(alumnoId),
        sesionDao.contarClasesTomadasPorTipo(alumnoId, TipoVehiculo.CARRO.name),
        sesionDao.contarClasesTomadasPorTipo(alumnoId, TipoVehiculo.MOTO.name)
    ) { alumno, enAppCarro, enAppMoto ->
        ConteoClases(
            carro = (alumno?.clasesPreviasCarro ?: 0) + enAppCarro,
            moto = (alumno?.clasesPreviasMoto ?: 0) + enAppMoto
        )
    }

    /** Total general (compatibilidad con el contador antiguo). */
    fun clasesTomadas(alumnoId: Long): Flow<Int> =
        clasesPorTipo(alumnoId).map { it.total }

    suspend fun guardar(alumno: AlumnoEntity): Long {
        val id = alumnoDao.insertar(
            alumno.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        return id
    }

    /** Edita un alumno existente preservando su id. */
    suspend fun actualizar(alumno: AlumnoEntity) {
        alumnoDao.actualizar(
            alumno.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        // Si le cambiaron el paquete, su página debe mostrar el saldo nuevo
        // sin esperar a que cambie la agenda o a reenviarle el link.
        runCatching { accesoAgenda?.refrescarClases(alumno.id) }
    }

    /**
     * Marca/desmarca al alumno como terminado y registra la fecha en
     * `terminadoAt` (o la borra al reactivar) para alimentar el listado
     * "terminados este mes" de Pagos.
     *
     * Cuando se marca como terminado, además borra las fotos de registro del
     * alumno (archivos en disco + filas en la base): ya no se necesitan y si
     * vuelve por refuerzo se le toman nuevas. El resto de su ficha (teléfono,
     * dirección, categoría, paquete, clases tomadas) se conserva para que Home
     * → "Alumnos terminados" pueda reutilizarla.
     */
    suspend fun marcarTerminado(alumno: AlumnoEntity, terminado: Boolean) {
        if (terminado) {
            registroFotoDao.todasDe(alumno.id).forEach { f ->
                runCatching { File(f.path).takeIf { it.exists() }?.delete() }
                registroFotoDao.eliminar(f.id)
            }
        }
        actualizar(
            alumno.copy(
                terminado = terminado,
                terminadoAt = if (terminado) System.currentTimeMillis() else null
            )
        )
    }

    /**
     * Fotos de clases que siguen ocupando espacio en el celular de alumnos
     * que terminaron hace más de [DIAS_FOTOS_TERMINADO] días.
     */
    fun fotosDeTerminadosViejos(): Flow<List<SesionEntity>> =
        sesionDao.observarFotosDeTerminadosAntes(limiteFotosTerminados())

    /**
     * Borra del celular las fotos de clases de los alumnos que terminaron hace
     * más de un mes. La copia en Google Drive (si se subió) se queda: es el
     * respaldo. Con [soloRespaldadas] se dejan las que aún no tienen copia.
     *
     * La sesión no se marca para subir: la ruta local no viaja a Firestore y
     * el `driveFileId` sigue igual.
     *
     * @return cuántas fotos se borraron.
     */
    suspend fun liberarFotosDeTerminados(soloRespaldadas: Boolean): Int {
        val sesiones = sesionDao.observarFotosDeTerminadosAntes(limiteFotosTerminados()).first()
            .filter { !soloRespaldadas || it.fotoEvidenciaDriveId != null }
        sesiones.forEach { s ->
            s.fotoEvidenciaPath?.let { runCatching { File(it).takeIf { f -> f.exists() }?.delete() } }
            sesionDao.upsert(s.copy(fotoEvidenciaPath = null))
        }
        return sesiones.size
    }

    /**
     * Borra al alumno por completo: archivos de fotos en disco, su fila local
     * (con cascada SQLite a sesiones/pagos/registros), y el documento en
     * Firestore con su cascada (sesiones/pagos/registros relacionados).
     *
     * Útil para limpiar duplicados sin que el próximo sync los resucite.
     */
    suspend fun eliminar(alumno: AlumnoEntity) {
        // 1. Borrar archivos locales de evidencia (sesiones del alumno)
        sesionDao.conFotoDeAlumno(alumno.id).forEach { s ->
            s.fotoEvidenciaPath?.let { runCatching { File(it).takeIf { f -> f.exists() }?.delete() } }
        }
        // 2. Borrar archivos locales de fotos de registro
        registroFotoDao.todasDe(alumno.id).forEach { f ->
            runCatching { File(f.path).takeIf { it.exists() }?.delete() }
        }
        // 3. Borrar fila local (CASCADE borra sesiones/pagos/registros relacionados)
        alumnoDao.eliminar(alumno.id)

        // 4. Cascada en Firestore (best effort: si falla, lo intentará luego
        //    el SyncWorker reencolado; no bloqueamos al usuario en la UI).
        val fbId = alumno.firebaseId
        val sync = firebaseSync
        if (fbId != null && sync != null) {
            runCatching { sync.eliminarAlumnoCascada(fbId) }
        }
        SyncWorker.encolar(context)
    }

    companion object {
        /** Días después de terminar en que sus fotos de clase ya sobran en el celular. */
        const val DIAS_FOTOS_TERMINADO = 30L

        fun limiteFotosTerminados(ahora: Long = System.currentTimeMillis()): Long =
            ahora - DIAS_FOTOS_TERMINADO * 86_400_000L
    }
}
