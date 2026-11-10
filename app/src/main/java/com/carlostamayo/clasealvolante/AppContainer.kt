package com.carlostamayo.clasealvolante

import android.content.Context
import com.carlostamayo.clasealvolante.data.auth.AuthRepository
import com.carlostamayo.clasealvolante.data.billing.BillingManager
import com.carlostamayo.clasealvolante.data.local.AppDatabase
import com.carlostamayo.clasealvolante.data.notifications.AvisoAlumno
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.data.notifications.RecordatorioClase
import com.carlostamayo.clasealvolante.data.notifications.RecordatorioEvidenciaDiaria
import com.carlostamayo.clasealvolante.data.notifications.ResumenDiario
import com.carlostamayo.clasealvolante.data.preferencias.AvisosEnviados
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasGrupos
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPicoYPlaca
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPerfil
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasRecorrido
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasTema
import com.carlostamayo.clasealvolante.data.remote.AgendaEnLaNube
import com.carlostamayo.clasealvolante.data.remote.DriveSync
import com.carlostamayo.clasealvolante.data.remote.FirebaseSync
import com.carlostamayo.clasealvolante.data.remote.PreferenciasEnLaNube
import com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.carlostamayo.clasealvolante.data.repository.ClaseTeoriaRepository
import com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository
import com.carlostamayo.clasealvolante.data.repository.CotizacionRepository
import com.carlostamayo.clasealvolante.data.repository.DisponibilidadRepository
import com.carlostamayo.clasealvolante.data.repository.PagoRepository
import com.carlostamayo.clasealvolante.data.repository.ReferidoRepository
import com.carlostamayo.clasealvolante.data.repository.RegistroFotoRepository
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.SolicitudRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import android.content.pm.ApplicationInfo
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Service Locator simple (DI manual). Crea base de datos, repositorios y,
 * si Firebase está configurado, la capa de sincronización.
 */
class AppContainer(context: Context) {

    val database: AppDatabase = AppDatabase.obtener(context)

    /**
     * Firebase es OPCIONAL: si no hay google-services.json, queda en null y la
     * app funciona 100% offline con Room. El SyncWorker lo respeta.
     */
    val firebaseSync: FirebaseSync? = runCatching {
        val inicializado = FirebaseApp.getApps(context).isNotEmpty() ||
            FirebaseApp.initializeApp(context) != null
        if (inicializado) {
            instalarAppCheck(context)
            FirebaseSync(
                firestore = FirebaseFirestore.getInstance(),
                alumnoDao = database.alumnoDao(),
                vehiculoDao = database.vehiculoDao(),
                sesionDao = database.sesionDao(),
                pagoDao = database.pagoDao(),
                registroFotoDao = database.registroFotoDao(),
                cotizacionDao = database.cotizacionDao(),
                claseTeoriaDao = database.claseTeoriaDao()
            )
        } else null
    }.getOrNull()

    /** Horas en las que atiendes y margen entre alumnos (editable en Mi cuenta). */
    val preferenciasHorario = PreferenciasHorario(context)
    /** Días y rangos de horas que congelaste en el calendario: no se ofrecen en la web. */
    val preferenciasDiasBloqueados = PreferenciasDiasBloqueados(context)

    /** Links personales de agenda: uno por alumno, con sus categorías. */
    val accesoAgendaRepository = AccesoAgendaRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        alumnoDao = database.alumnoDao(),
        sesionDao = database.sesionDao(),
        preferenciasHorario = preferenciasHorario,
        preferenciasDiasBloqueados = preferenciasDiasBloqueados
    )

    val alumnoRepository = AlumnoRepository(
        context,
        database.alumnoDao(),
        database.sesionDao(),
        database.registroFotoDao(),
        firebaseSync,
        accesoAgendaRepository
    )
    val vehiculoRepository = VehiculoRepository(
        context, database.vehiculoDao(), firebaseSync
    )
    val preferenciasNotificacion = PreferenciasNotificacion(context)
    val preferenciasContacto = PreferenciasContacto(context)
    /** Textos que se le mandan al alumno y si se mandan o no (Mi cuenta). */
    /** Enlaces de los grupos de WhatsApp del instructor (carro, moto y general). */
    val preferenciasGrupos = PreferenciasGrupos(context)
    val preferenciasMensajes = PreferenciasMensajes(context, preferenciasGrupos)
    /**
     * Regla de Pico y Placa de tu ciudad. Se aplica de una al validador para
     * que todo lo que ya lo consulta use el esquema configurado.
     */
    val preferenciasPicoYPlaca = PreferenciasPicoYPlaca(context).also { it.aplicar() }
    /** Si ya se mostró el recorrido guiado de Inicio. */
    val preferenciasRecorrido = PreferenciasRecorrido(context)
    /** Foto de perfil: inicial, avatar ilustrado o foto sin fondo, y su color. */
    val preferenciasPerfil = PreferenciasPerfil(context)
    /** Modo claro/oscuro elegido a mano (null = el del celular). */
    val preferenciasTema = PreferenciasTema(context)

    /**
     * Respaldo en la nube del horario y los días congelados, para que no se
     * pierdan al reinstalar o cambiar de celular. Cada cambio se sube solo;
     * el SyncWorker además compara y baja la copia más nueva.
     */
    val agendaEnLaNube = AgendaEnLaNube(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        horario = preferenciasHorario,
        dias = preferenciasDiasBloqueados
    )
    private val alcanceAgenda = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var subidaAgenda: Job? = null

    init {
        // Espera un momento: aplicar un horario a toda la semana son varios
        // cambios seguidos y basta con una sola subida.
        val subirAgenda: () -> Unit = {
            subidaAgenda?.cancel()
            subidaAgenda = alcanceAgenda.launch {
                delay(1_500)
                agendaEnLaNube.subir()
            }
        }
        preferenciasHorario.alCambiar = subirAgenda
        preferenciasDiasBloqueados.alCambiar = subirAgenda
    }
    val recordatorioClase = RecordatorioClase(context, preferenciasNotificacion)
    val avisoAlumno = AvisoAlumno(context, preferenciasNotificacion)
    val recordatorioEvidenciaDiaria =
        RecordatorioEvidenciaDiaria(context, preferenciasNotificacion)
    /** Resumen de la mañana con todos los alumnos a los que avisarles hoy. */
    val resumenDiario = ResumenDiario(context, preferenciasNotificacion)
    /** A quién ya le mandaste el aviso hoy (se borra solo al cambiar el día). */
    val avisosEnviados = AvisosEnviados(context)

    /**
     * Respaldo en la nube de lo demás que se configura en Mi cuenta (mensajes,
     * enlaces de grupos y reseña, notificaciones, Pico y Placa, tema…). Cada
     * cambio se sube solo; el SyncWorker baja la copia de la nube al
     * reinstalar o al iniciar sesión en otro celular.
     */
    val preferenciasEnLaNube = PreferenciasEnLaNube(
        context = context,
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        alBajar = {
            preferenciasMensajes.recargar()
            preferenciasGrupos.recargar()
            preferenciasNotificacion.recargar()
            preferenciasPicoYPlaca.recargar()
            preferenciasContacto.recargar()
            preferenciasTema.recargar()
            preferenciasPerfil.recargar()
            preferenciasRecorrido.recargar()
            resumenDiario.reprogramar()
            recordatorioEvidenciaDiaria.reprogramar()
        }
    )
    private var subidaPreferencias: Job? = null

    init {
        // Igual que la agenda: varios cambios seguidos, una sola subida.
        preferenciasEnLaNube.alCambiar = {
            subidaPreferencias?.cancel()
            subidaPreferencias = alcanceAgenda.launch {
                delay(1_500)
                preferenciasEnLaNube.sincronizar()
            }
        }
    }

    /** Publica en Firestore los bloques libres que ve la página de reservas. */
    val disponibilidadRepository = DisponibilidadRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        sesionDao = database.sesionDao(),
        vehiculoDao = database.vehiculoDao(),
        preferencias = preferenciasNotificacion,
        preferenciasHorario = preferenciasHorario,
        preferenciasPicoYPlaca = preferenciasPicoYPlaca,
        preferenciasDiasBloqueados = preferenciasDiasBloqueados
    )

    val sesionRepository = SesionRepository(
        context,
        database.sesionDao(),
        database.vehiculoDao(),
        database.alumnoDao(),
        recordatorioClase,
        avisoAlumno,
        firebaseSync,
        disponibilidadRepository,
        accesoAgendaRepository,
        preferenciasHorario
    )
    val pagoRepository = PagoRepository(
        context, database.pagoDao(), firebaseSync
    )
    val registroFotoRepository = RegistroFotoRepository(context, database.registroFotoDao())
    val cotizacionRepository = CotizacionRepository(context, database.cotizacionDao())
    val claseTeoriaRepository = ClaseTeoriaRepository(context, database.claseTeoriaDao())
    val solicitudRepository = SolicitudRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        alumnoRepository = alumnoRepository
    )
    /** Reservas de clase que llegan del formulario web de agenda. */
    val reservaRepository = ReservaRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        sesionRepository = sesionRepository,
        sesionDao = database.sesionDao(),
        alumnoDao = database.alumnoDao(),
        vehiculoDao = database.vehiculoDao(),
        preferenciasPicoYPlaca = preferenciasPicoYPlaca,
        accesoAgenda = accesoAgendaRepository
    )
    /** Peticiones de cancelación que el alumno manda desde su página. */
    val cancelacionRepository = CancelacionRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
        sesionRepository = sesionRepository,
        sesionDao = database.sesionDao(),
        alumnoDao = database.alumnoDao(),
        accesoAgenda = accesoAgendaRepository,
        vehiculoDao = database.vehiculoDao(),
        preferenciasPicoYPlaca = preferenciasPicoYPlaca
    )
    val configuracionRepository = ConfiguracionRepository(
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    )

    /** Código de invitación y días sin publicidad ganados por referidos. */
    val referidoRepository = ReferidoRepository(
        context,
        firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    )

    val authRepository = AuthRepository(context)
    val driveSync = DriveSync(context, authRepository)

    /** Cliente de Google Play Billing. Se conecta apenas se construye. */
    val billingManager: BillingManager = BillingManager(context).also { it.iniciar() }
}

/**
 * Firebase App Check (regla 11 de seguridad): Firestore solo acepta pedidos de
 * la app real, verificada con Play Integrity. En debug usa el proveedor de
 * depuración: el token sale en logcat y se registra en la consola de Firebase.
 * Se exige desde la consola (App Check → Firestore → Aplicar).
 */
private fun instalarAppCheck(context: Context) {
    val depurable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        if (depurable) DebugAppCheckProviderFactory.getInstance() else PlayIntegrityAppCheckProviderFactory.getInstance()
    )
}
