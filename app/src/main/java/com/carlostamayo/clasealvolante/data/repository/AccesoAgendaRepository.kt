package com.carlostamayo.clasealvolante.data.repository

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.dao.AlumnoDao
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.data.sync.SyncStatus
import com.carlostamayo.clasealvolante.domain.agenda.CalculadorDisponibilidad
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import java.time.Instant
import java.time.ZoneId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

private const val TAG = "AccesoAgenda"

/** Cuántas clases pasadas o canceladas ve el alumno en su historial. */
private const val MAX_HISTORIAL = 40

/** Cómo viaja una clase a la página del alumno. */
private fun SesionEntity.aMapaWeb(zona: ZoneId): MutableMap<String, Any> {
    val inicio = Instant.ofEpochMilli(fechaInicio).atZone(zona)
    return mutableMapOf(
        // El id remoto es el que sobrevive entre dispositivos; si la clase aún
        // no se ha subido, se usa el local con prefijo.
        "id" to (firebaseId ?: "local-$id"),
        "fecha" to inicio.toLocalDate().toString(),
        "inicio" to FranjaHoraria.hhmm(inicio.toLocalTime()),
        "numeroClases" to numeroClases,
        "minutosPorClase" to minutosPorClase,
        "tipo" to tipoClase.name
    )
}

/**
 * Historial que ve el alumno: las clases que ya tomó y todas las canceladas
 * (con su motivo, si lo hay), de la más reciente a la más vieja.
 */
internal fun historialParaWeb(
    sesiones: List<SesionEntity>,
    zona: ZoneId
): List<Map<String, Any>> = sesiones
    .filter { it.estado == EstadoSesion.TOMADA || it.estado == EstadoSesion.CANCELADA }
    .sortedByDescending { it.fechaInicio }
    .take(MAX_HISTORIAL)
    .map { sesion ->
        sesion.aMapaWeb(zona).apply {
            put("estado", sesion.estado.name)
            if (sesion.estado == EstadoSesion.CANCELADA && sesion.motivoCancelacion.isNotBlank()) {
                put("motivo", sesion.motivoCancelacion)
            }
        }
    }

/**
 * Da a cada alumno su propio link de reservas y controla qué puede apartar.
 *
 * La página de agenda NO es pública: sin un token válido no muestra horarios
 * ni deja crear nada. El token vive en `accesos_agenda/{token}`, un documento
 * que solo se puede leer sabiendo el id exacto (las reglas prohíben listar la
 * colección), y que lleva lo mínimo: de quién es el instructor, el nombre de
 * pila para saludar, y qué tipos de clase puede pedir ese alumno.
 *
 * Nada de teléfono ni dirección. Del paquete solo viaja cuántas clases le
 * quedan por tipo, para no ofrecerle cantidades que dejen una clase suelta.
 */
class AccesoAgendaRepository(
    private val firestore: FirebaseFirestore?,
    private val alumnoDao: AlumnoDao,
    private val sesionDao: SesionDao,
    /**
     * Horario y rangos congelados, para decirle a la web a cuántas clases
     * puede cambiar el alumno cada clase sin moverla de hora. Sin ellos no
     * se le ofrece ese cambio.
     */
    private val preferenciasHorario: PreferenciasHorario? = null,
    private val preferenciasDiasBloqueados: PreferenciasDiasBloqueados? = null
) {

    /**
     * Refresca la lista de próximas clases que el alumno ve en su página, para
     * que pueda pedir cancelar alguna sin tener que escribir por WhatsApp.
     *
     * Se llama cada vez que cambia la agenda de ese alumno. Es un no-op si
     * todavía no tiene link (no hay dónde publicarlas).
     */
    suspend fun refrescarClases(alumnoId: Long) {
        val fs = firestore ?: return
        val alumno = alumnoDao.porIdOnce(alumnoId) ?: return
        val token = alumno.tokenAgenda.ifBlank { return }

        val desde = System.currentTimeMillis()
        val historicas = runCatching { sesionDao.todasDeAlumno(alumnoId) }
            .getOrElse { return }
        val todas = historicas.filter { it.estado != EstadoSesion.CANCELADA }
        val clases = todas.filter { it.fechaInicio >= desde }

        // Cuántas le quedan del paquete, por tipo, para que la web no le deje
        // apartar una cantidad que deje una clase suelta (5 → 2+2+1). Las
        // reservas que mandó y aún no se aprueban también se descuentan: si
        // no, podría pedir dos veces el mismo saldo. Va como lista y no como
        // mapa: con merge, un mapa conservaría tipos viejos.
        val pendientes = reservasPendientesDe(fs, token)
        val clasesPendientes = pendientes.groupBy({ it.tipo }, { it.numeroClases })
            .mapValues { (_, n) -> n.sum() }
        val restantes = TipoVehiculo.entries.mapNotNull { tipo ->
            LimitesReserva.restantesDelPaquete(alumno, tipo, todas)
                ?.let { (it - (clasesPendientes[tipo] ?: 0)).coerceAtLeast(0) }
                ?.let { mapOf("tipo" to tipo.name, "clases" to it) }
        }

        // Clases de las que ya pidió cancelación: la web le muestra "esperando
        // a que tu instructor apruebe" en vez de dejarlo pedirla otra vez.
        val cancelacionPedida = cancelacionesPendientesDe(fs, token)

        val zona = ZoneId.systemDefault()
        val programadas = clases
            .filter { it.estado == EstadoSesion.PROGRAMADA }
            .sortedBy { it.fechaInicio }
        val posibles = horasEnSuDia(programadas, zona)
        val payload = programadas
            .map { sesion ->
                sesion.aMapaWeb(zona).apply {
                    val id = get("id") as String
                    posibles[sesion.id]?.let { horas ->
                        // `clasesPosibles` es para la web de antes, que solo
                        // sabía cambiar la cantidad en su misma hora.
                        get("inicio")?.let { inicio ->
                            horas.firstOrNull { it["inicio"] == inicio }
                                ?.let { put("clasesPosibles", it["clases"]!!) }
                        }
                        put("horasEnSuDia", horas)
                    }
                    val cambio = cancelacionPedida[id]
                    when {
                        // Pidió cambiarla: la web muestra a qué hora.
                        cambio != null -> put("cambioPedido", cambio)
                        id in cancelacionPedida -> put("cancelacionPedida", true)
                    }
                }
            }
        // Las reservas sin aprobar también se le muestran, como pendientes.
        val reservasPendientes = pendientes.map {
            mapOf(
                "fecha" to it.fecha,
                "inicio" to it.inicio,
                "numeroClases" to it.numeroClases,
                "tipo" to it.tipo.name
            )
        }

        runCatching {
            fs.collection(COLECCION).document(token)
                .set(
                    mapOf(
                        "proximasClases" to payload,
                        "reservasPendientes" to reservasPendientes,
                        "historial" to historialParaWeb(historicas, zona),
                        "restantes" to restantes,
                        // La web descuenta sus propias reservas hechas después
                        // de esta marca, que este cálculo todavía no vio.
                        "restantesAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
        }.onFailure { Log.w(TAG, "No se pudieron publicar las clases del alumno", it) }
    }

    /**
     * Por clase, a qué horas de su mismo día la puede mover el alumno y con
     * cuántas clases (ver [CalculadorDisponibilidad.horasEnSuDia]), incluida
     * su propia hora. Se cruza con la agenda de TODOS los alumnos.
     */
    private suspend fun horasEnSuDia(
        clases: List<SesionEntity>,
        zona: ZoneId
    ): Map<Long, List<Map<String, Any>>> {
        val horario = preferenciasHorario ?: return emptyMap()
        if (clases.isEmpty()) return emptyMap()
        val dia = 86_400_000L
        val agenda = runCatching {
            sesionDao.enRango(
                clases.first().fechaInicio - dia,
                clases.last().fechaInicio + dia
            )
        }.getOrElse { return emptyMap() }
        val noAntesDe = System.currentTimeMillis() +
            DisponibilidadRepository.ANTICIPACION_MINIMA_HORAS * 3_600_000L
        return clases.associate { sesion ->
            sesion.id to CalculadorDisponibilidad.horasEnSuDia(
                sesion = sesion,
                horario = horario.obtenerHorario(),
                sesiones = agenda,
                zona = zona,
                margenMinutos = horario.obtenerMargenMinutos(),
                noAntesDeMillis = noAntesDe,
                diasBloqueados = preferenciasDiasBloqueados?.bloqueados().orEmpty(),
                rangosCongelados = preferenciasDiasBloqueados?.rangosCongelados().orEmpty(),
                minClasesPorReserva = horario.obtenerMinClasesPorReserva(),
                pasoInicioMinutos = horario.obtenerPasoInicioMinutos(),
                porBloques = horario.obtenerPorBloques()
            ).map { (inicio, cantidades) ->
                mapOf("inicio" to FranjaHoraria.hhmm(inicio), "clases" to cantidades)
            }
        }
    }

    /** Igual que [refrescarClases], ubicando al alumno por el token del link. */
    suspend fun refrescarPorToken(token: String) {
        if (token.isBlank()) return
        val alumno = alumnoDao.porTokenAgenda(token) ?: return
        refrescarClases(alumno.id)
    }

    /** Una reserva que el alumno mandó desde la web y sigue sin aprobar. */
    private data class ReservaSinAprobar(
        val fecha: String,
        val inicio: String,
        val numeroClases: Int,
        val tipo: TipoVehiculo
    )

    /**
     * Reservas que el alumno pidió desde la web y siguen sin aprobar. Si la
     * consulta falla se asume que no hay: el instructor igual ve el aviso de
     * saldo al aprobar.
     */
    private suspend fun reservasPendientesDe(
        fs: FirebaseFirestore,
        token: String
    ): List<ReservaSinAprobar> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyList()
        val snap = runCatching {
            fs.collection(ReservaRepository.COLECCION)
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("token", token)
                .get().await()
        }.getOrElse { return emptyList() }
        return snap.documents
            .mapNotNull { doc ->
                val tipo = runCatching {
                    TipoVehiculo.valueOf(doc.getString("tipoClase") ?: "")
                }.getOrNull() ?: return@mapNotNull null
                ReservaSinAprobar(
                    fecha = doc.getString("fecha") ?: return@mapNotNull null,
                    inicio = doc.getString("inicio") ?: return@mapNotNull null,
                    numeroClases = (doc.getLong("numeroClases") ?: 0L).toInt(),
                    tipo = tipo
                )
            }
            .sortedWith(compareBy({ it.fecha }, { it.inicio }))
    }

    /**
     * Clases con petición sin resolver: `sesionRef` → `{fecha, inicio}` (y
     * `clases` si pidió otra cantidad) si es un cambio, o null si es una
     * cancelación.
     */
    private suspend fun cancelacionesPendientesDe(
        fs: FirebaseFirestore,
        token: String
    ): Map<String, Map<String, Any>?> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyMap()
        val snap = runCatching {
            fs.collection(CancelacionRepository.COLECCION)
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("token", token)
                .get().await()
        }.getOrElse { return emptyMap() }
        return snap.documents.mapNotNull { doc ->
            val ref = doc.getString("sesionRef") ?: return@mapNotNull null
            val fecha = doc.getString("nuevaFecha")
            val inicio = doc.getString("nuevoInicio")
            ref to if (fecha != null && inicio != null) {
                buildMap<String, Any> {
                    put("fecha", fecha)
                    put("inicio", inicio)
                    doc.getLong("nuevasClases")?.let { put("clases", it) }
                }
            } else null
        }.toMap()
    }

    /**
     * Devuelve el link personal del alumno, generando y publicando el acceso
     * si hace falta. Devuelve null si no hay sesión o Firestore no responde:
     * mandar un link que no va a funcionar es peor que avisar del problema.
     */
    suspend fun linkPara(alumno: AlumnoEntity): String? {
        val fs = firestore ?: return null
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null

        val token = alumno.tokenAgenda.ifBlank {
            val nuevo = generarToken()
            // Se guarda primero en local: si la publicación falla, el alumno
            // conserva su token y el siguiente intento reutiliza el mismo (no
            // se le invalida un link que ya le habíamos mandado).
            alumnoDao.actualizar(
                alumno.copy(
                    tokenAgenda = nuevo,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = System.currentTimeMillis()
                )
            )
            nuevo
        }

        val publicado = publicar(fs, uid, token, alumno)
        if (!publicado) return null
        // Que al abrir el link ya vea sus clases agendadas, no solo los cupos.
        refrescarClases(alumno.id)
        return "$BASE?ref=$uid&t=$token"
    }

    /**
     * Sube (o actualiza) el acceso. Se vuelve a llamar cada vez que se manda el
     * link para que los tipos permitidos reflejen las categorías actuales: si
     * el alumno arrancó solo con carro y luego agregó moto, el link no hay que
     * volverlo a mandar.
     */
    private suspend fun publicar(
        fs: FirebaseFirestore,
        uid: String,
        token: String,
        alumno: AlumnoEntity
    ): Boolean = runCatching {
        val datos = mapOf(
            "ownerId" to uid,
            // Solo el nombre de pila: alcanza para saludar y no expone el
            // nombre completo de un menor de edad en un documento legible por
            // quien tenga el link.
            "nombre" to alumno.nombre.trim().substringBefore(' ').take(40),
            "tipos" to tiposPermitidos(alumno).map { it.name },
            "actualizadoAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        fs.collection(COLECCION).document(token).set(datos, SetOptions.merge()).await()
        true
    }.getOrElse {
        Log.w(TAG, "No se pudo publicar el acceso de agenda", it)
        false
    }

    /**
     * Qué puede apartar el alumno, según las categorías que tiene asignadas.
     * Si no tiene ninguna (todavía no se le definió el paquete) se permiten
     * las dos: es preferible que pueda apartar a que el link le quede muerto.
     */
    fun tiposPermitidos(alumno: AlumnoEntity): List<TipoVehiculo> {
        val tipos = buildList {
            if (alumno.categoriaCarro.isNotBlank()) add(TipoVehiculo.CARRO)
            if (alumno.categoriaMoto.isNotBlank()) add(TipoVehiculo.MOTO)
        }
        return tipos.ifEmpty { listOf(TipoVehiculo.CARRO, TipoVehiculo.MOTO) }
    }

    /**
     * Invalida el link de un alumno. El token local se borra y el documento
     * remoto también, así que el link que ya tenga deja de funcionar. Se usa al
     * eliminar al alumno o cuando el instructor quiere cortarle el acceso.
     */
    suspend fun revocar(alumno: AlumnoEntity) {
        val token = alumno.tokenAgenda
        if (token.isBlank()) return
        runCatching { firestore?.collection(COLECCION)?.document(token)?.delete()?.await() }
        alumnoDao.actualizar(
            alumno.copy(
                tokenAgenda = "",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * 160 bits de aleatoriedad en base32 sin caracteres ambiguos. Es lo único
     * que protege el acceso, así que sale de [SecureRandom] y no de Random().
     */
    private fun generarToken(): String {
        val bytes = ByteArray(20)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { ALFABETO[it.toInt() and 0x1F].toString() }
    }

    companion object {
        const val COLECCION = "accesos_agenda"
        private const val BASE = "https://clase-al-volante.web.app/agenda"

        /** Base32 de Crockford: sin I, L, O ni U, para que nadie lea mal un token. */
        private const val ALFABETO = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    }
}
