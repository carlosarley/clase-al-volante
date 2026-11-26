package com.carlostamayo.clasealvolante.data.repository

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPicoYPlaca
import com.carlostamayo.clasealvolante.domain.agenda.CalculadorDisponibilidad
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Una reserva que un alumno hizo desde la página web (`hosting/agenda.html`) y
 * que el instructor todavía no ha aprobado. Vive en la colección
 * `solicitudes_clase` de Firestore; igual que `alumnos_pendientes`, es efímera
 * (se aprueba o se rechaza) y por eso no se duplica en Room.
 */
data class ReservaPendiente(
    val id: String,
    val nombre: String,
    val telefono: String,
    val fecha: LocalDate,
    val inicio: LocalTime,
    val numeroClases: Int,
    val tipoClase: TipoVehiculo,
    val notas: String,
    /** Token del link personal con el que se apartó. Identifica al alumno. */
    val token: String,
    val createdAt: Long,
    /** Duración de cada clase: la que el instructor tiene configurada. */
    val minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
    /**
     * Otras reservas del mismo alumno que arrancan justo donde termina esta y
     * se juntaron con ella (ver [agruparSeguidas]): se aprueban o rechazan
     * todas juntas, como una sola clase.
     */
    val idsExtra: List<String> = emptyList()
) {
    /** Todos los documentos de Firestore que representa esta tarjeta. */
    val ids: List<String> get() = listOf(id) + idsExtra

    /** Epoch millis del inicio de la clase en la zona horaria del dispositivo. */
    fun inicioMillis(zona: ZoneId = ZoneId.systemDefault()): Long =
        CalculadorDisponibilidad.millisDe(fecha, inicio, zona)

    val duracionMinutos: Int get() = numeroClases * minutosPorClase

    /** Hora a la que termina, para mostrarla en la tarjeta. */
    fun fin(): LocalTime = inicio.plusMinutes(duracionMinutos.toLong())

    /** "Jue 17 de septiembre · 6:30 a. m. – 8:00 a. m." */
    fun textoFechaHora(): String =
        FMT_FECHA.format(fecha).replaceFirstChar { it.uppercase() } +
            " · " + FMT_HORA.format(inicio) + " – " + FMT_HORA.format(fin())

    private companion object {
        val FMT_FECHA: DateTimeFormatter =
            DateTimeFormatter.ofPattern("EEE d 'de' MMMM", java.util.Locale("es", "CO"))
        val FMT_HORA: DateTimeFormatter =
            DateTimeFormatter.ofPattern("h:mm a", java.util.Locale("es", "CO"))
    }
}

/**
 * Junta las reservas seguidas de un mismo alumno: si apartó 2 clases a las
 * 7:00 y otras 2 a las 8:30 del mismo día, es una clase de 4, no dos de 2. Se
 * reconoce al alumno por el token de su link (sin token no se junta nada).
 */
fun agruparSeguidas(reservas: List<ReservaPendiente>): List<ReservaPendiente> {
    val ordenadas = reservas.sortedWith(
        compareBy({ it.token }, { it.fecha }, { it.tipoClase }, { it.inicio })
    )
    val resultado = mutableListOf<ReservaPendiente>()
    for (r in ordenadas) {
        val previa = resultado.lastOrNull()
        if (previa != null &&
            r.token.isNotBlank() &&
            previa.token == r.token &&
            previa.fecha == r.fecha &&
            previa.tipoClase == r.tipoClase &&
            previa.minutosPorClase == r.minutosPorClase &&
            previa.fin() == r.inicio
        ) {
            resultado[resultado.lastIndex] = previa.copy(
                numeroClases = previa.numeroClases + r.numeroClases,
                notas = listOf(previa.notas, r.notas).filter { it.isNotBlank() }
                    .distinct().joinToString(" · "),
                createdAt = maxOf(previa.createdAt, r.createdAt),
                idsExtra = previa.idsExtra + r.ids
            )
        } else {
            resultado += r
        }
    }
    return resultado
}

/**
 * Clase PROGRAMADA del alumno que queda pegada a [inicioMillis]–[finMillis]
 * (termina justo cuando arranca la nueva, o arranca justo cuando termina),
 * del mismo tipo y duración por clase. Al aprobar se alarga esa en vez de
 * crear otra al lado.
 */
internal fun claseContigua(
    sesiones: List<SesionEntity>,
    inicioMillis: Long,
    finMillis: Long,
    tipo: TipoVehiculo,
    minutosPorClase: Int
): SesionEntity? = sesiones.firstOrNull {
    it.estado == EstadoSesion.PROGRAMADA &&
        it.tipoClase == tipo &&
        it.minutosPorClase == minutosPorClase &&
        (it.fechaInicio + it.duracionMinutos * 60_000L == inicioMillis ||
            it.fechaInicio == finMillis)
}

/** Desenlace de aprobar una reserva. */
sealed interface ResultadoAprobacion {
    /**
     * Todo bien: la clase quedó agendada con este id local. [totalClases] es
     * cuántas quedaron en esa clase (más que las pedidas si se juntó con una
     * que ya tenía pegada).
     */
    data class Aprobada(
        val sesionId: Long,
        val alumno: AlumnoEntity,
        val totalClases: Int = 0,
        /** La clase como quedó, para avisarle al alumno día y hora. */
        val sesion: SesionEntity? = null
    ) : ResultadoAprobacion

    /**
     * El teléfono de la reserva no coincide con ningún alumno registrado. El
     * instructor debe escoger a quién corresponde (o inscribirlo primero).
     */
    data class RequiereElegirAlumno(val candidatos: List<AlumnoEntity>) : ResultadoAprobacion

    /** Se agendó otra clase en esa franja mientras la reserva estaba pendiente. */
    data object HorarioOcupado : ResultadoAprobacion

    /** Todos los vehículos de ese tipo están en Pico y Placa ese día (o no hay). */
    data object SinVehiculoDisponible : ResultadoAprobacion

    data class Error(val mensaje: String) : ResultadoAprobacion
}

class ReservaRepository(
    private val firestore: FirebaseFirestore?,
    private val sesionRepository: SesionRepository,
    private val sesionDao: SesionDao,
    private val alumnoDao: AlumnoDao,
    private val vehiculoDao: VehiculoDao,
    private val preferenciasPicoYPlaca: PreferenciasPicoYPlaca,
    /** Para que el saldo que ve el alumno en la web deje de contar la reserva. */
    private val accesoAgenda: AccesoAgendaRepository? = null
) {

    /**
     * Reservas pendientes del instructor en sesión, de más reciente a más
     * antigua. Snapshot listener para que una reserva nueva aparezca al
     * instante mientras la pantalla está abierta.
     */
    fun observar(): Flow<List<ReservaPendiente>> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection(COLECCION)
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val ahora = System.currentTimeMillis()
                trySend(snap.documents.mapNotNull { doc ->
                    // Doc con un campo de tipo raro: se descarta, no tumba la app.
                    runCatching { aReserva(doc.id, doc) }
                        .onFailure { Log.w(TAG, "Reserva malformada ${doc.id}: descartada", it) }
                        .getOrNull()
                }
                    // Las que ya pasaron no se ofrecen: no hay clase que dar.
                    .filter { it.inicioMillis() > ahora }
                    .sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /**
     * Convierte el doc de Firestore en [ReservaPendiente]. Los datos vienen de
     * un formulario PÚBLICO: aunque las reglas ya validan formato y tamaños,
     * se vuelven a acotar aquí (defensa en profundidad) y cualquier doc
     * malformado se descarta en vez de reventar la lista.
     */
    private fun aReserva(
        id: String,
        doc: com.google.firebase.firestore.DocumentSnapshot
    ): ReservaPendiente? {
        val nombre = (doc.getString("nombre") ?: return null).trim().take(80)
        if (nombre.isEmpty()) return null
        val fecha = runCatching { LocalDate.parse(doc.getString("fecha")) }.getOrNull()
            ?: return null
        val inicio = runCatching { LocalTime.parse(doc.getString("inicio")) }.getOrNull()
            ?: return null
        val tipo = runCatching {
            TipoVehiculo.valueOf(doc.getString("tipoClase") ?: "CARRO")
        }.getOrDefault(TipoVehiculo.CARRO)

        return ReservaPendiente(
            id = id,
            nombre = nombre,
            telefono = (doc.getString("telefono") ?: "")
                .filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                .take(20),
            fecha = fecha,
            inicio = inicio,
            numeroClases = (doc.getLong("numeroClases")
                ?: sesionRepository.minClasesPorReserva().toLong()).toInt()
                .coerceIn(
                    sesionRepository.minClasesPorReserva(),
                    LimitesReserva.MAX_CLASES_POR_RESERVA
                ),
            tipoClase = tipo,
            notas = (doc.getString("notas") ?: "").trim().take(200),
            token = (doc.getString("token") ?: "").trim().take(64),
            createdAt = doc.getTimestamp("createdAt")?.toDate()?.time
                ?: System.currentTimeMillis(),
            minutosPorClase = sesionRepository.minutosPorClase()
        )
    }

    /**
     * A qué alumno corresponde la reserva.
     *
     * El camino normal es el token del link personal: es exacto y no se puede
     * falsear desde la web. El emparejamiento por teléfono queda como respaldo
     * para reservas viejas (hechas cuando el link era público) y compara solo
     * los últimos 10 dígitos, porque el alumno pudo escribir "+57 300…" y estar
     * guardado como "300…".
     */
    suspend fun alumnoSugerido(reserva: ReservaPendiente): AlumnoEntity? {
        if (reserva.token.isNotBlank()) {
            alumnoDao.porTokenAgenda(reserva.token)?.let { return it }
        }
        val buscado = ultimos10(reserva.telefono)
        if (buscado.length < 7) return null
        return alumnoDao.todosLosAlumnosOnce()
            .firstOrNull { ultimos10(it.telefono) == buscado }
    }

    /**
     * Convierte la reserva en una clase agendada.
     *
     * Si [alumnoId] es null se intenta emparejar por teléfono; cuando no hay
     * coincidencia devuelve [ResultadoAprobacion.RequiereElegirAlumno] con la
     * lista de alumnos para que el instructor escoja, sin borrar la reserva.
     *
     * Se revalida en el momento de aprobar el choque de horario y el Pico y
     * Placa: entre que el alumno apartó y el instructor abrió la app pudo
     * cambiar la agenda. La reserva es una solicitud, no una clase confirmada.
     *
     * El tope de clases por día (si el instructor lo puso) lo cuida la página
     * de reservas; aquí no se vuelve a frenar: aprobar es decisión del instructor.
     */
    suspend fun aprobar(
        reserva: ReservaPendiente,
        alumnoId: Long? = null,
        ciudad: String = preferenciasPicoYPlaca.ciudad()
    ): ResultadoAprobacion {
        val alumno = if (alumnoId != null) {
            alumnoDao.porIdOnce(alumnoId)
                ?: return ResultadoAprobacion.Error("El alumno ya no existe.")
        } else {
            alumnoSugerido(reserva)
                ?: return ResultadoAprobacion.RequiereElegirAlumno(
                    alumnoDao.todosLosAlumnosOnce()
                )
        }

        val inicioMillis = reserva.inicioMillis()
        val minimo = System.currentTimeMillis() +
            DisponibilidadRepository.ANTICIPACION_MINIMA_HORAS * 3_600_000L
        if (inicioMillis < minimo) {
            return ResultadoAprobacion.Error(
                "Esa reserva ya pasó o queda con menos de " +
                    "${DisponibilidadRepository.ANTICIPACION_MINIMA_HORAS} horas de " +
                    "anticipación. Recházala o agéndala a mano."
            )
        }

        val choque = sesionRepository.validarChoqueHorario(
            fechaInicioMillis = inicioMillis,
            numeroClases = reserva.numeroClases,
            minutosPorClase = reserva.minutosPorClase
        )
        if (choque is ResultadoChoque.HayChoque) return ResultadoAprobacion.HorarioOcupado

        val vehiculo = CalculadorDisponibilidad.vehiculoLibreDePicoYPlaca(
            vehiculos = vehiculoDao.todosOnce(),
            tipo = reserva.tipoClase,
            fecha = reserva.fecha,
            ciudad = ciudad
        ) ?: return ResultadoAprobacion.SinVehiculoDisponible

        // Si ya tiene una clase pegada (pidió 2 y luego 2 más seguidas), se
        // alarga esa: es una clase de 4, no dos de 2.
        val zona = ZoneId.systemDefault()
        val pegada = claseContigua(
            sesiones = sesionDao.vivasDeAlumnoDesde(
                alumno.id, reserva.fecha.atStartOfDay(zona).toInstant().toEpochMilli()
            ),
            inicioMillis = inicioMillis,
            finMillis = inicioMillis + reserva.duracionMinutos * 60_000L,
            tipo = reserva.tipoClase,
            minutosPorClase = reserva.minutosPorClase
        )
        val sesion = if (pegada != null) {
            val unida = pegada.copy(
                fechaInicio = minOf(pegada.fechaInicio, inicioMillis),
                numeroClases = pegada.numeroClases + reserva.numeroClases
            )
            sesionRepository.actualizar(unida)
            unida
        } else {
            val nueva = SesionEntity(
                alumnoId = alumno.id,
                vehiculoId = vehiculo.id,
                fechaInicio = inicioMillis,
                numeroClases = reserva.numeroClases,
                minutosPorClase = reserva.minutosPorClase,
                ciudad = ciudad,
                tipoClase = reserva.tipoClase
            )
            nueva.copy(id = sesionRepository.agendar(nueva))
        }

        // La clase ya existe en local: si el borrado remoto falla, la reserva
        // reaparecerá hasta el próximo intento, pero nunca perdemos la clase.
        reserva.ids.forEach { borrarDoc(it) }
        // Al agendar ya se refrescó su página, pero con la reserva todavía en
        // Firestore: se habría descontado dos veces. Se refresca otra vez.
        runCatching { accesoAgenda?.refrescarClases(alumno.id) }
        return ResultadoAprobacion.Aprobada(sesion.id, alumno, sesion.numeroClases, sesion)
    }

    /** Borra la reserva sin agendar nada y le devuelve el saldo al alumno. */
    suspend fun rechazar(reserva: ReservaPendiente) {
        reserva.ids.forEach { borrarDoc(it) }
        runCatching { accesoAgenda?.refrescarPorToken(reserva.token) }
    }

    private suspend fun borrarDoc(id: String) {
        runCatching { firestore?.collection(COLECCION)?.document(id)?.delete()?.await() }
        Unit
    }

    private fun ultimos10(telefono: String): String =
        telefono.filter { it.isDigit() }.takeLast(10)

    companion object {
        private const val TAG = "ReservaRepo"
        const val COLECCION = "solicitudes_clase"
    }
}
