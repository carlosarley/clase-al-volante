package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.domain.cuenta.CuentaAlumno
import android.content.Context
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.notifications.AvisoAlumno
import com.carlostamayo.clasealvolante.data.notifications.RecordatorioClase
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import kotlinx.coroutines.flow.Flow
import java.io.File
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Estado con que se guarda una sesión editada. Una clase cancelada solo se
 * edita desde "Reprogramar", así que al guardarla vuelve a quedar programada;
 * las demás conservan su estado.
 */
internal fun estadoAlGuardarCambios(estado: EstadoSesion): EstadoSesion =
    if (estado == EstadoSesion.CANCELADA) EstadoSesion.PROGRAMADA else estado

/** Resultado de la validación de choque de horarios. */
sealed class ResultadoChoque {
    data object SinChoque : ResultadoChoque()
    data class HayChoque(val sesionesEnConflicto: List<SesionEntity>) : ResultadoChoque()
}

class SesionRepository(
    private val context: Context,
    private val sesionDao: SesionDao,
    private val vehiculoDao: VehiculoDao,
    private val alumnoDao: AlumnoDao,
    private val recordatorios: RecordatorioClase,
    private val avisoAlumno: AvisoAlumno,
    private val firebaseSync: FirebaseSync?,
    /**
     * Republica los bloques libres de la web cada vez que la agenda cambia.
     * Null cuando la app corre sin Firebase (modo 100% offline).
     */
    private val disponibilidad: DisponibilidadRepository? = null,
    /**
     * Mantiene al día la lista de clases que el alumno ve en su página
     * personal, para que pueda pedir cancelar alguna.
     */
    private val accesoAgenda: AccesoAgendaRepository? = null,
    /** Horario de trabajo, para advertir clases que se salen de él. */
    private val preferenciasHorario: PreferenciasHorario? = null
) {
    fun observarSesiones(): Flow<List<SesionConDetalle>> = sesionDao.observarSesiones()

    fun observarSesionesDeAlumno(alumnoId: Long): Flow<List<SesionConDetalle>> =
        sesionDao.observarSesionesDeAlumno(alumnoId)

    /** Lo que dura cada clase nueva, según la configuración del instructor. */
    fun minutosPorClase(): Int = preferenciasHorario?.obtenerMinutosPorClase()
        ?: HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO

    /** Mínimo de clases por reserva que configuró el instructor. */
    fun minClasesPorReserva(): Int = preferenciasHorario?.obtenerMinClasesPorReserva()
        ?: LimitesReserva.MIN_CLASES_POR_RESERVA

    /** Valida Pico y Placa para el vehículo/fecha de una sesión propuesta (solo advierte). */
    suspend fun validarPicoYPlaca(
        vehiculoId: Long,
        fechaInicioMillis: Long,
        ciudad: String
    ): ResultadoPicoYPlaca {
        val vehiculo = vehiculoDao.porId(vehiculoId) ?: return ResultadoPicoYPlaca.SinRestriccion
        val fecha = Instant.ofEpochMilli(fechaInicioMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        return PicoYPlacaValidator.validar(vehiculo.placa, fecha, ciudad, vehiculo.tipo)
    }

    /**
     * Avisos al agendar a mano, en texto listo para mostrar: la clase se sale
     * del horario de trabajo, o se pasa del paquete / deja una clase suelta.
     *
     * Son ADVERTENCIAS, no bloqueos: el instructor agendando a mano sabe lo
     * que hace. No hay topes de clases por día ni de días con reserva. La
     * lista vacía significa que no hay nada que advertir.
     */
    suspend fun advertenciasDeTopes(
        alumnoId: Long,
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long = 0L,
        tipo: TipoVehiculo? = null,
        minutosPorClase: Int = minutosPorClase()
    ): List<String> {
        val zona = ZoneId.systemDefault()
        val inicio = Instant.ofEpochMilli(fechaInicioMillis).atZone(zona)

        val restantes = if (tipo == null) null else alumnoDao.porIdOnce(alumnoId)?.let { alumno ->
            LimitesReserva.restantesDelPaquete(
                alumno,
                tipo,
                sesionDao.vivasDeAlumnoDesde(alumnoId, 0L).filter { it.id != excluirId }
            )
        }

        // Tope diario del instructor: en la web frena al alumno; aquí, como
        // agenda el instructor, solo avisa.
        val topeDiario = preferenciasHorario?.obtenerTopeDiarioPorAlumno()
            ?: LimitesReserva.SIN_TOPE_DIARIO
        val yaTieneEseDia = if (topeDiario == LimitesReserva.SIN_TOPE_DIARIO) 0
        else {
            val dia = inicio.toLocalDate()
            sesionDao.vivasDeAlumnoDesde(alumnoId, 0L)
                .filter { it.id != excluirId }
                .filter { Instant.ofEpochMilli(it.fechaInicio).atZone(zona).toLocalDate() == dia }
                .sumOf { it.numeroClases }
        }

        return buildList {
            fueraDeHorario(
                inicio.dayOfWeek, inicio.toLocalTime(), numeroClases * minutosPorClase
            )?.let(::add)
            if (LimitesReserva.superaTopeDiario(yaTieneEseDia, numeroClases, topeDiario)) {
                add(
                    "Con estas, el alumno tendría ${yaTieneEseDia + numeroClases} clases " +
                        "ese día y tu máximo por día es $topeDiario."
                )
            }
            if (restantes != null) {
                if (numeroClases > restantes) {
                    add(
                        "Al alumno solo le quedan $restantes clase(s) de su " +
                            "paquete y aquí se agendan $numeroClases."
                    )
                } else if (!LimitesReserva.dejaSaldoAgendable(
                        numeroClases, restantes, minClasesPorReserva()
                    )
                ) {
                    val quedan = restantes - numeroClases
                    add(
                        "Le quedan $restantes clases: con $numeroClases sobraría " +
                            "$quedan suelta que no se puede programar sola. Agenda " +
                            "las $restantes juntas o deja al menos " +
                            "${minClasesPorReserva()} para otro día."
                    )
                }
            }
        }
    }

    /**
     * Aviso si la clase no cabe completa en ninguna franja de ese día (por
     * ejemplo 12:00 a 13:30 con horario de 6:00 a 13:00). Null si cabe o si
     * el instructor no tiene horario configurado.
     */
    private fun fueraDeHorario(dia: DayOfWeek, inicio: LocalTime, minutos: Int): String? {
        val horario = preferenciasHorario?.obtenerHorario() ?: return null
        if (horario.estaVacio()) return null
        if (horario.cabeEnHorario(dia, inicio, minutos)) return null
        val nombreDia = HorarioSemanal.NOMBRES_DIA[dia]?.lowercase().orEmpty()
        val franjas = horario.franjasDe(dia)
        if (franjas.isEmpty()) return "El $nombreDia no está en tu horario de trabajo."
        val fin = inicio.plusMinutes(minutos.toLong())
        val rangos = franjas.joinToString(", ") {
            "${FranjaHoraria.hhmm(it.inicio)}–${FranjaHoraria.hhmm(it.fin)}"
        }
        return "La clase termina a las ${FranjaHoraria.hhmm(fin)} y se sale de " +
            "tu horario del $nombreDia ($rangos)."
    }

    /**
     * Devuelve choques de horario (otras sesiones programadas/tomadas que solapan).
     * Pasa `excluirId` para permitir EDITAR una sesión sin chocar consigo misma.
     */
    suspend fun validarChoqueHorario(
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long = 0L,
        minutosPorClase: Int = minutosPorClase()
    ): ResultadoChoque {
        val fechaFin = fechaInicioMillis + numeroClases * minutosPorClase * 60_000L
        val conflictos = sesionDao.buscarSolapadas(fechaInicioMillis, fechaFin, excluirId)
        return if (conflictos.isEmpty()) ResultadoChoque.SinChoque
        else ResultadoChoque.HayChoque(conflictos)
    }

    suspend fun agendar(sesion: SesionEntity): Long {
        val id = sesionDao.upsert(
            sesion.copy(
                estado = EstadoSesion.PROGRAMADA,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        programarRecordatorio(id, sesion.alumnoId, sesion.vehiculoId, sesion.fechaInicio)
        SyncWorker.encolar(context)
        refrescarPublicaciones(sesion.alumnoId)
        return id
    }

    /**
     * Persiste cambios sobre una sesión existente (editar horario, vehículo,
     * etc.). Si estaba cancelada, guardarla es reprogramarla: vuelve a quedar
     * programada, con su recordatorio.
     */
    suspend fun actualizar(editada: SesionEntity) {
        val estado = estadoAlGuardarCambios(editada.estado)
        // Reprogramada deja de estar cancelada: el motivo ya no aplica.
        val sesion = editada.copy(
            estado = estado,
            motivoCancelacion = if (estado == EstadoSesion.CANCELADA) editada.motivoCancelacion else ""
        )
        sesionDao.upsert(
            sesion.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        // Reprogramamos: si cambió la hora hay que mover el recordatorio.
        recordatorios.cancelar(sesion.id)
        avisoAlumno.cancelar(sesion.id)
        if (sesion.estado == EstadoSesion.PROGRAMADA) {
            programarRecordatorio(sesion.id, sesion.alumnoId, sesion.vehiculoId, sesion.fechaInicio)
        }
        SyncWorker.encolar(context)
        refrescarPublicaciones(sesion.alumnoId)
    }

    suspend fun eliminar(sesionId: Long) {
        // Lectura previa para conocer el firebaseId antes de borrar la fila local.
        val detalle = sesionDao.porId(sesionId)
        recordatorios.cancelar(sesionId)
        avisoAlumno.cancelar(sesionId)
        sesionDao.eliminar(sesionId)

        // Si el doc remoto sigue existiendo, la próxima bajada vuelve a
        // insertar la sesión que el usuario acaba de eliminar. Lo borramos
        // best-effort; si la red falla, el SyncWorker no la reencola con la
        // fila local ya borrada, así que el doc remoto queda huérfano hasta
        // un próximo cleanup manual — preferible a resucitarla.
        val fbId = detalle?.sesion?.firebaseId
        val sync = firebaseSync
        if (fbId != null && sync != null) {
            runCatching { sync.eliminarSesion(fbId) }
        }
        SyncWorker.encolar(context)
        detalle?.sesion?.alumnoId?.let { refrescarPublicaciones(it) }
            ?: republicarDisponibilidad()
    }

    /**
     * Marca la clase como cancelada. [motivo] es opcional y queda en el
     * historial que el alumno ve en su página.
     */
    suspend fun cancelar(sesionId: Long, motivo: String = "") {
        val detalle = sesionDao.porId(sesionId) ?: return
        recordatorios.cancelar(sesionId)
        avisoAlumno.cancelar(sesionId)
        sesionDao.upsert(
            detalle.sesion.copy(
                estado = EstadoSesion.CANCELADA,
                motivoCancelacion = motivo.trim().take(200),
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncWorker.encolar(context)
        refrescarPublicaciones(detalle.sesion.alumnoId)
    }

    private suspend fun programarRecordatorio(
        sesionId: Long,
        alumnoId: Long,
        vehiculoId: Long?,
        fechaInicio: Long
    ) {
        val alumno = alumnoDao.porIdOnce(alumnoId) ?: return
        val placa = vehiculoId?.let { vehiculoDao.porId(it)?.placa }
        // Dos alarmas distintas: una avisa al instructor que se acerca la clase
        // y otra, antes, le recuerda mandarle el mensaje al alumno.
        recordatorios.programar(sesionId, fechaInicio, alumno.nombre, placa)
        avisoAlumno.programar(sesionId, fechaInicio, alumno.nombre, alumno.telefono)
    }

    /**
     * Sube de nuevo los bloques libres que ve la página de reservas. Es
     * best-effort: un fallo de red no puede tumbar el agendamiento local, y el
     * siguiente cambio de agenda (o el SyncWorker) lo vuelve a intentar.
     */
    private suspend fun republicarDisponibilidad() {
        val repo = disponibilidad ?: return
        runCatching { repo.publicar() }
    }

    /**
     * Republica los cupos libres Y las clases del alumno afectado. Ambas cosas
     * son best-effort: un fallo de red no puede tumbar el agendamiento local,
     * y el siguiente cambio (o el worker periódico) lo vuelve a intentar.
     */
    private suspend fun refrescarPublicaciones(alumnoId: Long) {
        republicarDisponibilidad()
        runCatching { accesoAgenda?.refrescarClases(alumnoId) }
    }

    /**
     * Reprograma los recordatorios de todas las clases futuras que estén en
     * estado PROGRAMADA. Se llama al iniciar el app y tras un reboot.
     */
    suspend fun reprogramarRecordatoriosPendientes() {
        val ahora = System.currentTimeMillis()
        sesionDao.futurasProgramadas(ahora).forEach { sesion ->
            programarRecordatorio(sesion.id, sesion.alumnoId, sesion.vehiculoId, sesion.fechaInicio)
        }
    }

    /**
     * Cierra una sesión como TOMADA. Requiere la ruta de la foto de evidencia.
     * Persiste local primero (offline) y programa la subida a Firebase.
     *
     * Como efecto colateral: si tras cerrar esta clase el alumno completó
     * todo su paquete de clases asignadas (carro Y moto), lo marca como
     * terminado automáticamente para que salga de la lista principal.
     *
     * @return el alumno si con esta clase acaba de terminar su paquete (para
     * ofrecer pedirle la reseña); null en cualquier otro caso.
     */
    suspend fun cerrarComoTomada(sesionId: Long, rutaFotoLocal: String): AlumnoEntity? {
        val detalle = sesionDao.porId(sesionId) ?: return null
        // Si quedaba un recordatorio (por ejemplo si cierras la clase un poco
        // antes de la hora pactada) lo cancelamos para no notificar de gusto.
        recordatorios.cancelar(sesionId)
        avisoAlumno.cancelar(sesionId)
        sesionDao.upsert(
            detalle.sesion.copy(
                estado = EstadoSesion.TOMADA,
                fotoEvidenciaPath = rutaFotoLocal,
                fotoEvidenciaUrl = null,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
        val terminado = verificarAutoTerminado(detalle.sesion.alumnoId)
        SyncWorker.encolar(context)
        return terminado
    }

    fun contarFotosEvidenciaDeAlumno(alumnoId: Long): Flow<Int> =
        sesionDao.contarFotosEvidenciaDeAlumno(alumnoId)

    /**
     * Borra los archivos de evidencia del alumno y limpia la referencia en cada
     * sesión (la sesión se conserva como TOMADA en el historial, pero sin foto).
     */
    suspend fun eliminarFotosEvidenciaDeAlumno(alumnoId: Long) {
        sesionDao.conFotoDeAlumno(alumnoId).forEach { sesion ->
            sesion.fotoEvidenciaPath?.let { ruta ->
                runCatching { File(ruta).takeIf { it.exists() }?.delete() }
            }
            sesionDao.upsert(
                sesion.copy(
                    fotoEvidenciaPath = null,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        SyncWorker.encolar(context)
    }

    /**
     * Si el alumno tiene paquete asignado (>0) y ya cubrió todas sus clases
     * en ambos tipos, lo marca como terminado. No revierte si el paquete
     * todavía está incompleto: el instructor puede ajustar manualmente.
     *
     * @return el alumno ya marcado si acaba de terminar; null si no.
     */
    private suspend fun verificarAutoTerminado(alumnoId: Long): AlumnoEntity? {
        val alumno = alumnoDao.porIdOnce(alumnoId) ?: return null
        if (alumno.terminado) return null
        val completo = CuentaAlumno.completoSuPaquete(
            alumno,
            tomadasEnAppCarro = sesionDao.contarTomadasPorTipoOnce(alumnoId, TipoVehiculo.CARRO.name),
            tomadasEnAppMoto = sesionDao.contarTomadasPorTipoOnce(alumnoId, TipoVehiculo.MOTO.name)
        )
        if (!completo) return null
        val terminado = alumno.copy(
            terminado = true,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = System.currentTimeMillis()
        )
        alumnoDao.actualizar(terminado)
        return terminado
    }
}
