package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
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
    val minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO
) {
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

/** Desenlace de aprobar una reserva. */
sealed interface ResultadoAprobacion {
    /** Todo bien: la clase quedó agendada con este id local. */
    data class Aprobada(val sesionId: Long, val alumno: AlumnoEntity) : ResultadoAprobacion

    /**
     * El teléfono de la reserva no coincide con ningún alumno registrado. El
     * instructor debe escoger a quién corresponde (o inscribirlo primero).
     */
    data class RequiereElegirAlumno(val candidatos: List<AlumnoEntity>) : ResultadoAprobacion

    /** Se agendó otra clase en esa franja mientras la reserva estaba pendiente. */
    data object HorarioOcupado : ResultadoAprobacion

    /** Todos los vehículos de ese tipo están en Pico y Placa ese día (o no hay). */
    data object SinVehiculoDisponible : ResultadoAprobacion

    /**
     * El alumno se pasaría del tope de clases en ese día. NO es un bloqueo: se
     * le avisa al instructor y, si dice que siga, se vuelve a llamar a
     * [ReservaRepository.aprobar] con `forzarTopes = true`.
     */
    data class LimiteClasesPorDia(
        val alumno: AlumnoEntity,
        val yaTiene: Int,
        val pide: Int
    ) : ResultadoAprobacion

    /**
     * El alumno ya tiene clases apartadas en el máximo de días permitido.
     * Igual que [LimiteClasesPorDia], es una advertencia que el instructor
     * puede saltarse.
     */
    data class LimiteDias(
        val alumno: AlumnoEntity,
        val diasOcupados: List<LocalDate>
    ) : ResultadoAprobacion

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
                trySend(snap.documents.mapNotNull { doc -> aReserva(doc.id, doc) }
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
                ?: LimitesReserva.MIN_CLASES_POR_RESERVA.toLong()).toInt()
                .coerceIn(
                    LimitesReserva.MIN_CLASES_POR_RESERVA,
                    LimitesReserva.MAX_CLASES_POR_DIA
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
     * Se revalida TODO en el momento de aprobar (topes del alumno, choque de
     * horario y Pico y Placa): entre que el alumno apartó y el instructor abrió
     * la app pudo cambiar la agenda. La reserva es una solicitud, no una clase
     * confirmada.
     *
     * Los topes por alumno (máximo de clases al día y de días con reserva) son
     * ADVERTENCIAS, no bloqueos: existen para que nadie cope la agenda
     * apartando desde la web, pero el instructor manda. Cuando se pasan, se
     * devuelve [ResultadoAprobacion.LimiteClasesPorDia] o
     * [ResultadoAprobacion.LimiteDias] sin borrar la reserva; si el instructor
     * confirma, se vuelve a llamar con [forzarTopes] en true y se agenda igual.
     */
    suspend fun aprobar(
        reserva: ReservaPendiente,
        alumnoId: Long? = null,
        ciudad: String = preferenciasPicoYPlaca.ciudad(),
        forzarTopes: Boolean = false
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

        if (!forzarTopes) verificarTopes(alumno, reserva)?.let { return it }

        val inicioMillis = reserva.inicioMillis()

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

        val sesionId = sesionRepository.agendar(
            SesionEntity(
                alumnoId = alumno.id,
                vehiculoId = vehiculo.id,
                fechaInicio = inicioMillis,
                numeroClases = reserva.numeroClases,
                minutosPorClase = reserva.minutosPorClase,
                ciudad = ciudad,
                tipoClase = reserva.tipoClase
            )
        )

        // La clase ya existe en local: si el borrado remoto falla, la reserva
        // reaparecerá hasta el próximo intento, pero nunca perdemos la clase.
        borrarDoc(reserva.id)
        // Al agendar ya se refrescó su página, pero con la reserva todavía en
        // Firestore: se habría descontado dos veces. Se refresca otra vez.
        runCatching { accesoAgenda?.refrescarClases(alumno.id) }
        return ResultadoAprobacion.Aprobada(sesionId, alumno)
    }

    /**
     * Revisa los topes por alumno sobre las clases que ya tiene agendadas de
     * hoy en adelante. Devuelve la advertencia que hay que mostrarle al
     * instructor, o null si no hay nada que advertir.
     *
     * Las clases pasadas no cuentan: el tope es sobre lo que tiene pendiente,
     * no sobre su historial.
     */
    private suspend fun verificarTopes(
        alumno: AlumnoEntity,
        reserva: ReservaPendiente
    ): ResultadoAprobacion? {
        val zona = ZoneId.systemDefault()
        val desde = LocalDate.now(zona).atStartOfDay(zona).toInstant().toEpochMilli()
        val vivas = sesionDao.vivasDeAlumnoDesde(alumno.id, desde)

        val clasesPorDia = vivas.groupBy(
            { Instant.ofEpochMilli(it.fechaInicio).atZone(zona).toLocalDate() },
            { it.numeroClases }
        ).mapValues { (_, clases) -> clases.sum() }

        val yaEseDia = clasesPorDia[reserva.fecha] ?: 0
        if (yaEseDia + reserva.numeroClases > LimitesReserva.MAX_CLASES_POR_DIA) {
            return ResultadoAprobacion.LimiteClasesPorDia(
                alumno = alumno,
                yaTiene = yaEseDia,
                pide = reserva.numeroClases
            )
        }

        // El día de la reserva solo cuenta como "nuevo" si el alumno todavía no
        // tiene nada ahí; agregarle clases a un día que ya ocupa no suma día.
        val diasOcupados = clasesPorDia.keys
        if (reserva.fecha !in diasOcupados &&
            diasOcupados.size >= LimitesReserva.MAX_DIAS_CON_RESERVA
        ) {
            return ResultadoAprobacion.LimiteDias(alumno, diasOcupados.sorted())
        }
        return null
    }

    /** Borra la reserva sin agendar nada y le devuelve el saldo al alumno. */
    suspend fun rechazar(reserva: ReservaPendiente) {
        borrarDoc(reserva.id)
        runCatching { accesoAgenda?.refrescarPorToken(reserva.token) }
    }

    private suspend fun borrarDoc(id: String) {
        runCatching { firestore?.collection(COLECCION)?.document(id)?.delete()?.await() }
        Unit
    }

    private fun ultimos10(telefono: String): String =
        telefono.filter { it.isDigit() }.takeLast(10)

    companion object {
        const val COLECCION = "solicitudes_clase"
    }
}
