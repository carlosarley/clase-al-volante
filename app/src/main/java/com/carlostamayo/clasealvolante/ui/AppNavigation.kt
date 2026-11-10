package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import com.carlostamayo.clasealvolante.ui.theme.IconosPestanas
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.ui.alumnos.AlumnoDetalleScreen
import com.carlostamayo.clasealvolante.ui.alumnos.AlumnosScreen
import com.carlostamayo.clasealvolante.ui.auth.SignInScreen
import com.carlostamayo.clasealvolante.ui.ayuda.ComoUsarScreen
import com.carlostamayo.clasealvolante.ui.calendario.CalendarioScreen
import com.carlostamayo.clasealvolante.ui.camara.CameraCaptureScreen
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.DialogoPedirResena
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.ui.cotizaciones.CotizacionesScreen
import com.carlostamayo.clasealvolante.ui.home.HomeScreen
import com.carlostamayo.clasealvolante.ui.paywall.CuentaScreen
import com.carlostamayo.clasealvolante.ui.paywall.LicenseGate
import com.carlostamayo.clasealvolante.ui.pagos.PagosScreen
import com.carlostamayo.clasealvolante.ui.registros.CameraRegistroScreen
import com.carlostamayo.clasealvolante.ui.registros.RegistroAlumnoScreen
import com.carlostamayo.clasealvolante.ui.registros.RegistrosScreen
import com.carlostamayo.clasealvolante.ui.horario.HorarioScreen
import com.carlostamayo.clasealvolante.ui.reservas.ReservasScreen
import com.carlostamayo.clasealvolante.ui.solicitudes.SolicitudesScreen
import com.carlostamayo.clasealvolante.ui.splash.SplashScreen
import com.carlostamayo.clasealvolante.ui.teoria.AlumnoTeoriaScreen
import com.carlostamayo.clasealvolante.ui.teoria.TeoriaScreen
import com.carlostamayo.clasealvolante.ui.vehiculos.VehiculosScreen
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.preferencias.TipoMensaje
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.carlostamayo.clasealvolante.ui.onboarding.OnboardingScreen
import com.carlostamayo.clasealvolante.ui.recorrido.CapaRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.EstadoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.LocalRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.pasosRecorridoInicio
import com.carlostamayo.clasealvolante.ui.recorrido.recorridosPorPestana
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Rutas {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val CALENDARIO = "calendario"
    const val ALUMNOS = "alumnos"
    const val VEHICULOS = "vehiculos"
    const val PAGOS = "pagos"
    const val CAMARA = "camara"
    const val ALUMNO_DETALLE = "alumno_detalle"
    const val REGISTROS = "registros"
    const val REGISTRO_ALUMNO = "registro_alumno"
    const val CAMARA_REGISTRO = "camara_registro"
    const val COTIZACIONES = "cotizaciones"
    const val CUENTA = "cuenta"
    const val TEORIA = "teoria"
    const val ALUMNO_TEORIA = "alumno_teoria"
    const val SOLICITUDES = "solicitudes"
    const val RESERVAS = "reservas"
    const val HORARIO = "horario"
    const val PICO_Y_PLACA = "pico_y_placa"
    const val AVISOS_DEL_DIA = "avisos_del_dia"
    const val HUECO_LIBRE = "hueco_libre"
    const val INVITAR_GRUPOS = "invitar_grupos"
    const val COMO_USAR = "como_usar"
    const val PAYWALL = "paywall"
}

private val rutasConBottomBar = setOf(
    Rutas.HOME, Rutas.CALENDARIO, Rutas.ALUMNOS, Rutas.PAGOS, Rutas.CUENTA
)

@Composable
fun AppNavigation(
    container: AppContainer,
    /** Ruta pedida desde una notificación, o null si se abrió normal. */
    destinoInicial: String? = null,
    onDestinoConsumido: () -> Unit = {}
) {
    // Gate: si no hay usuario autenticado mostramos solo la pantalla de login.
    val usuario by container.authRepository.observarUsuario()
        .collectAsState(initial = container.authRepository.usuarioActual())

    var cargandoLogin by remember { mutableStateOf(false) }
    var errorLogin by remember { mutableStateOf<String?>(null) }
    val authScope = androidx.compose.runtime.rememberCoroutineScope()

    val loginLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        // Google devolvió un Intent (o el usuario canceló). Si hay token lo
        // cambiamos por una credencial de Firebase.
        val task = GoogleSignIn.getSignedInAccountFromIntent(resultado.data)
        authScope.launch {
            try {
                val cuenta = task.getResult(ApiException::class.java)
                val idToken = cuenta?.idToken
                if (idToken == null) {
                    errorLogin = "No recibimos un token de Google. Intenta de nuevo."
                    cargandoLogin = false
                    return@launch
                }
                container.authRepository.terminarLoginConIdToken(idToken)
                errorLogin = null
            } catch (e: ApiException) {
                errorLogin = "No se pudo iniciar sesión (código ${e.statusCode})."
            } catch (e: Exception) {
                errorLogin = e.localizedMessage ?: "Error inesperado al iniciar sesión."
            } finally {
                cargandoLogin = false
            }
        }
    }

    if (usuario == null) {
        SignInScreen(
            cargando = cargandoLogin,
            mensajeError = errorLogin,
            onIniciarLogin = {
                cargandoLogin = true
                errorLogin = null
                loginLauncher.launch(container.authRepository.intentDeLogin())
            }
        )
        return
    }

    // Una vez con sesión iniciada, pedimos POST_NOTIFICATIONS si Android 13+
    // y disparamos un sync inmediato (especialmente importante en la tablet
    // recién instalada: el SyncWorker baja todo lo que ya está en Firestore).
    // También verificamos que la cuenta tenga el permiso de Drive; si no lo
    // tiene (típico tras actualizar desde la Fase 2a), cerramos sesión para
    // que el siguiente login pida ambos permisos en un solo flujo.
    val notiContext = LocalContext.current
    val notiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* ignoramos el resultado; si lo niega no falla nada, solo no se ven los avisos */ }
    LaunchedEffect(usuario?.uid) {
        Log.i("AppNavigation", "LaunchedEffect sesion=${usuario != null}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val concedido = ContextCompat.checkSelfPermission(
                notiContext, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!concedido) notiLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val cuenta = container.authRepository.cuentaGoogle()
        Log.i("AppNavigation", "cuentaGoogle disponible=${cuenta != null}")
        if (cuenta == null) {
            // Sesión iniciada pero sin Drive: forzamos logout para que el
            // próximo signIn pida también el permiso de Drive.
            Log.w("AppNavigation", "Forzando logout para pedir Drive en el próximo login")
            container.authRepository.logout()
            return@LaunchedEffect
        }

        SyncWorker.encolar(notiContext)
        // Código de invitación, enlace de Play y días sin publicidad ganados.
        container.referidoRepository.sincronizar()
    }

    val navController = rememberNavController()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // Reservas por aprobar, cancelaciones o cambios pedidos e inscripciones
    // nuevas: burbuja con el total en la pestaña de Inicio, desde donde se atienden.
    val reservasPendientes by container.reservaRepository.observar()
        .collectAsState(initial = emptyList())
    val inscripcionesPendientes by container.solicitudRepository.observar()
        .collectAsState(initial = emptyList())
    val cancelacionesPendientes by container.cancelacionRepository.observar()
        .collectAsState(initial = emptyList())
    val pendientesInicio = reservasPendientes.size + cancelacionesPendientes.size +
        inscripcionesPendientes.size

    // Alumno que acaba de terminar su paquete: se le ofrece pedir la reseña.
    var alumnoParaResena by remember { mutableStateOf<AlumnoEntity?>(null) }
    val contactoResena = rememberContactoLauncher(container.preferenciasContacto)

    fun tomarEvidencia(sesionId: Long) = navController.navigate("${Rutas.CAMARA}/$sesionId")

    // Si la app se abrió desde una notificación que pide una pantalla concreta,
    // se salta allá. Se consume para que al volver atrás no reaparezca.
    LaunchedEffect(destinoInicial) {
        val destino = destinoInicial ?: return@LaunchedEffect
        navController.navigate(destino) { launchSingleTop = true }
        onDestinoConsumido()
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = backStackEntry?.destination
    val mostrarBottomBar = rutaActual?.hierarchy?.any { it.route in rutasConBottomBar } == true

    // Intersticiales de video para usuarios sin licencia: se precargan al
    // detectar licencia inactiva y se muestran al cambiar entre pestañas
    // principales, nunca más seguido que el cooldown interno (3 min).
    val estadoLicencia by container.billingManager.estado.collectAsState()
    val activity = androidx.activity.compose.LocalActivity.current
    LaunchedEffect(estadoLicencia) {
        if (estadoLicencia is com.carlostamayo.clasealvolante.data.billing.LicenseState.Inactiva &&
            !com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia.tiene() &&
            activity != null
        ) {
            com.carlostamayo.clasealvolante.ui.ads.InterstitialAds.precargar(activity)
        }
    }
    LaunchedEffect(backStackEntry) {
        val ruta = rutaActual?.route
        if (estadoLicencia is com.carlostamayo.clasealvolante.data.billing.LicenseState.Inactiva &&
            !com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia.tiene() &&
            !com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada.vigente() &&
            ruta != null && ruta in rutasConBottomBar && ruta != Rutas.HOME &&
            activity != null
        ) {
            com.carlostamayo.clasealvolante.ui.ads.InterstitialAds.mostrarSiToca(activity)
        }
    }

    // Introducción: la primera vez sale la bienvenida (páginas deslizables) y,
    // al cerrarla, el recorrido guiado sobre Inicio. Calendario, Alumnos,
    // Pagos y Cuenta tienen el suyo la primera vez que se abren (después del
    // de Inicio). "Cómo usar la app" los puede repetir.
    val bienvenidaVista by container.preferenciasRecorrido.bienvenidaVista.collectAsState()
    val recorrido = remember { EstadoRecorrido(pasosRecorridoInicio) }
    val recorridoVisto by container.preferenciasRecorrido.visto.collectAsState()
    val pestanasVistas by container.preferenciasRecorrido.pestanasVistas.collectAsState()
    val avisoVehiculoVisto by container.preferenciasRecorrido.avisoVehiculoVisto.collectAsState()
    val rutaVisible = rutaActual?.route
    LaunchedEffect(rutaVisible, bienvenidaVista, recorridoVisto, pestanasVistas) {
        if (!bienvenidaVista || recorrido.activo) return@LaunchedEffect
        val pasosPestana = recorridosPorPestana[rutaVisible]
        when {
            rutaVisible == Rutas.HOME && !recorridoVisto -> {
                // Deja que Inicio se acomode para que los huecos caigan en su sitio.
                delay(600)
                recorrido.iniciar(pasosRecorridoInicio, container.preferenciasRecorrido::marcarVisto)
            }
            rutaVisible != null && pasosPestana != null && recorridoVisto && rutaVisible !in pestanasVistas -> {
                delay(600)
                recorrido.iniciar(pasosPestana) { container.preferenciasRecorrido.marcarPestanaVista(rutaVisible) }
            }
        }
    }

    CompositionLocalProvider(LocalRecorrido provides recorrido) {
    Box {
    LicenseGate(
        container = container,
        onQuitarPublicidad = { navController.navigate(Rutas.PAYWALL) }
    ) {
    // Tablets, computador y Android XR: pestañas en un riel a la izquierda y
    // contenido centrado (ver MarcoAdaptativo).
    val ancho = anchoVentanaActual()
    val pestanas = listOf(
        Pestana(Rutas.HOME, "Inicio", IconosPestanas.Inicio, IconosPestanas.InicioActivo),
        Pestana(Rutas.CALENDARIO, "Calendario", IconosPestanas.Calendario, IconosPestanas.CalendarioActivo),
        Pestana(Rutas.ALUMNOS, "Alumnos", IconosPestanas.Alumnos, IconosPestanas.AlumnosActivo),
        Pestana(Rutas.PAGOS, "Pagos", IconosPestanas.Pagos, IconosPestanas.PagosActivo),
        Pestana(Rutas.CUENTA, "Cuenta", IconosPestanas.Cuenta, IconosPestanas.CuentaActivo)
    ).map { it.copy(modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.pestana(it.ruta))) }
    val esSeleccionada = { ruta: String -> rutaActual?.hierarchy?.any { it.route == ruta } == true }
    val iconoDe: @Composable (Pestana, Boolean) -> Unit = { p, activa ->
        IconoPestana(
            if (activa) p.iconoActivo else p.icono,
            insignia = if (p.ruta == Rutas.HOME) pendientesInicio else 0
        )
    }
    val rutaTexto = rutaActual?.route.orEmpty()
    val anchoCompleto = rutaTexto == Rutas.SPLASH || rutaTexto == Rutas.CALENDARIO ||
        rutaTexto.startsWith(Rutas.CAMARA)
    MarcoAdaptativo(
        ancho = ancho,
        mostrarRiel = mostrarBottomBar,
        anchoCompleto = anchoCompleto,
        riel = { RielPestanas(pestanas, esSeleccionada, { navController.navegarTab(it) }, iconoDe) }
    ) { modificadorContenido ->
    Scaffold(
        modifier = modificadorContenido,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (mostrarBottomBar && ancho == AnchoVentana.COMPACTO) {
                BarraPestanas(
                    pestanas = pestanas,
                    seleccionada = esSeleccionada,
                    onPestana = { navController.navegarTab(it) },
                    icono = iconoDe,
                    etiqueta = { EtiquetaPestana(it.titulo) }
                )
            }
        }
    ) { padding ->
        // Cada pantalla tiene su propio Scaffold y maneja la barra de estado
        // con su TopAppBar. Este Scaffold externo solo aporta el espacio de la
        // barra de pestañas, y lo marca como consumido para que la pantalla de
        // adentro no vuelva a sumar la barra de navegación del sistema.
        NavHost(
            navController = navController,
            startDestination = Rutas.SPLASH,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(Rutas.SPLASH) {
                SplashScreen(onTerminado = {
                    navController.navigate(Rutas.HOME) {
                        popUpTo(Rutas.SPLASH) { inclusive = true }
                    }
                })
            }
            composable(Rutas.HOME) {
                HomeScreen(
                    sesionRepo = container.sesionRepository,
                    alumnoRepo = container.alumnoRepository,
                    vehiculoRepo = container.vehiculoRepository,
                    onIrACalendario = { navController.navegarTab(Rutas.CALENDARIO) },
                    onIrAAlumnos = { navController.navegarTab(Rutas.ALUMNOS) },
                    onIrAVehiculos = { navController.navigate(Rutas.VEHICULOS) },
                    onIrAPagos = { navController.navegarTab(Rutas.PAGOS) },
                    onIrARegistros = { navController.navigate(Rutas.REGISTROS) },
                    onIrACotizaciones = { navController.navigate(Rutas.COTIZACIONES) },
                    onIrATeoria = { navController.navigate(Rutas.TEORIA) },
                    onIrASolicitudes = { navController.navigate(Rutas.SOLICITUDES) },
                    onIrAReservas = { navController.navigate(Rutas.RESERVAS) },
                    onIrAAvisos = { navController.navigate(Rutas.AVISOS_DEL_DIA) },
                    onTomarEvidencia = ::tomarEvidencia,
                    solicitudRepo = container.solicitudRepository,
                    reservaRepo = container.reservaRepository,
                    cancelacionRepo = container.cancelacionRepository,
                    prefsContacto = container.preferenciasContacto,
                    ciudad = container.preferenciasPicoYPlaca.ciudad(),
                    nombre = container.authRepository.usuarioActual()?.displayName,
                    fotoPerfil = container.preferenciasPerfil.foto.collectAsState().value,
                    archivoFoto = container.preferenciasPerfil.archivoFoto,
                    // Después de la bienvenida y el recorrido, nunca encima de ellos.
                    mostrarAvisoVehiculo = bienvenidaVista && recorridoVisto &&
                        !recorrido.activo && !avisoVehiculoVisto,
                    onAvisoVehiculoCerrado = container.preferenciasRecorrido::marcarAvisoVehiculoVisto
                )
            }
            composable(Rutas.CALENDARIO) {
                CalendarioScreen(
                    sesionRepo = container.sesionRepository,
                    alumnoRepo = container.alumnoRepository,
                    vehiculoRepo = container.vehiculoRepository,
                    onTomarEvidencia = ::tomarEvidencia,
                    prefsContacto = container.preferenciasContacto,
                    mensajes = container.preferenciasMensajes,
                    prefsDiasBloqueados = container.preferenciasDiasBloqueados,
                    disponibilidad = container.disponibilidadRepository,
                    ciudad = container.preferenciasPicoYPlaca.ciudad(),
                    horario = container.preferenciasHorario.horario.collectAsState().value
                )
            }
            composable(Rutas.ALUMNOS) {
                AlumnosScreen(
                    repo = container.alumnoRepository,
                    configRepo = container.configuracionRepository,
                    onVerHistorial = { alumnoId ->
                        navController.navigate("${Rutas.ALUMNO_DETALLE}/$alumnoId")
                    },
                    prefsContacto = container.preferenciasContacto,
                    mensajes = container.preferenciasMensajes,
                    ciudad = container.preferenciasPicoYPlaca.ciudad()
                )
            }
            composable(Rutas.VEHICULOS) {
                VehiculosScreen(
                    repo = container.vehiculoRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.PAGOS) {
                PagosScreen(
                    pagoRepo = container.pagoRepository,
                    alumnoRepo = container.alumnoRepository
                )
            }
            composable("${Rutas.ALUMNO_DETALLE}/{alumnoId}") { entry ->
                val alumnoId = entry.arguments?.getString("alumnoId")?.toLongOrNull()
                    ?: return@composable
                AlumnoDetalleScreen(
                    alumnoId = alumnoId,
                    alumnoRepo = container.alumnoRepository,
                    sesionRepo = container.sesionRepository,
                    pagoRepo = container.pagoRepository,
                    claseTeoriaRepo = container.claseTeoriaRepository,
                    accesoAgendaRepo = container.accesoAgendaRepository,
                    prefsContacto = container.preferenciasContacto,
                    mensajes = container.preferenciasMensajes,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable("${Rutas.CAMARA}/{sesionId}") { entry ->
                val sesionId = entry.arguments?.getString("sesionId")?.toLongOrNull()
                    ?: return@composable
                CameraCaptureScreen(
                    sesionId = sesionId,
                    onEvidenciaConfirmada = { ruta ->
                        scope.launch {
                            val termino = container.sesionRepository
                                .cerrarComoTomada(sesionId, ruta)
                            // Con esta clase completó su paquete: momento de
                            // pedirle la reseña (si el mensaje está prendido).
                            if (termino != null && termino.telefono.isNotBlank() &&
                                container.preferenciasMensajes.estaActivo(TipoMensaje.RESENA)
                            ) {
                                alumnoParaResena = termino
                            }
                        }
                        navController.popBackStack()
                    },
                    onCancelar = { navController.popBackStack() }
                )
            }
            composable(Rutas.REGISTROS) {
                RegistrosScreen(
                    alumnoRepo = container.alumnoRepository,
                    fotoRepo = container.registroFotoRepository,
                    onAbrirAlumno = { alumnoId ->
                        navController.navigate("${Rutas.REGISTRO_ALUMNO}/$alumnoId")
                    },
                    onVolver = { navController.popBackStack() }
                )
            }
            composable("${Rutas.REGISTRO_ALUMNO}/{alumnoId}") { entry ->
                val alumnoId = entry.arguments?.getString("alumnoId")?.toLongOrNull()
                    ?: return@composable
                RegistroAlumnoScreen(
                    alumnoId = alumnoId,
                    alumnoRepo = container.alumnoRepository,
                    fotoRepo = container.registroFotoRepository,
                    sesionRepo = container.sesionRepository,
                    onTomarFoto = { id, slot ->
                        navController.navigate("${Rutas.CAMARA_REGISTRO}/$id/$slot")
                    },
                    onVolver = { navController.popBackStack() }
                )
            }
            composable("${Rutas.CAMARA_REGISTRO}/{alumnoId}/{slot}") { entry ->
                val alumnoId = entry.arguments?.getString("alumnoId")?.toLongOrNull()
                    ?: return@composable
                val slot = entry.arguments?.getString("slot")?.toIntOrNull()
                    ?: return@composable
                CameraRegistroScreen(
                    alumnoId = alumnoId,
                    slot = slot,
                    onFotoLista = { ruta ->
                        scope.launch {
                            container.registroFotoRepository.guardar(alumnoId, slot, ruta)
                        }
                        navController.popBackStack()
                    },
                    onCancelar = { navController.popBackStack() }
                )
            }
            composable(Rutas.COTIZACIONES) {
                CotizacionesScreen(
                    repo = container.cotizacionRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.CUENTA) {
                // Es pestaña: sin flecha de volver en el menú principal.
                CuentaScreen(
                    container = container,
                    onVolver = null,
                    onIrAVehiculos = { navController.navigate(Rutas.VEHICULOS) },
                    onIrAComoUsar = { navController.navigate(Rutas.COMO_USAR) },
                    onIrAHorario = { navController.navigate(Rutas.HORARIO) },
                    onIrAPicoYPlaca = { navController.navigate(Rutas.PICO_Y_PLACA) },
                    onIrAPaywall = { navController.navigate(Rutas.PAYWALL) },
                    onVerBienvenida = {
                        container.preferenciasRecorrido.repetir()
                        navController.navegarTab(Rutas.HOME)
                    }
                )
            }
            composable(Rutas.PAYWALL) {
                val estadoLicencia by container.billingManager.estado.collectAsState()
                com.carlostamayo.clasealvolante.ui.paywall.PaywallScreen(
                    billing = container.billingManager,
                    auth = container.authRepository,
                    estado = estadoLicencia,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.COMO_USAR) {
                ComoUsarScreen(
                    onVolver = { navController.popBackStack() },
                    onVerRecorrido = {
                        container.preferenciasRecorrido.repetir()
                        navController.navegarTab(Rutas.HOME)
                    }
                )
            }
            composable(Rutas.TEORIA) {
                TeoriaScreen(
                    repo = container.alumnoRepository,
                    onVerAlumno = { alumnoId ->
                        navController.navigate("${Rutas.ALUMNO_TEORIA}/$alumnoId")
                    },
                    onVolver = { navController.popBackStack() }
                )
            }
            composable("${Rutas.ALUMNO_TEORIA}/{alumnoId}") { entry ->
                val alumnoId = entry.arguments?.getString("alumnoId")?.toLongOrNull()
                    ?: return@composable
                AlumnoTeoriaScreen(
                    alumnoId = alumnoId,
                    alumnoRepo = container.alumnoRepository,
                    claseRepo = container.claseTeoriaRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.SOLICITUDES) {
                SolicitudesScreen(
                    repo = container.solicitudRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.RESERVAS) {
                ReservasScreen(
                    repo = container.reservaRepository,
                    cancelaciones = container.cancelacionRepository,
                    accesos = container.accesoAgendaRepository,
                    alumnos = container.alumnoRepository,
                    prefsContacto = container.preferenciasContacto,
                    mensajes = container.preferenciasMensajes,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.HORARIO) {
                HorarioScreen(
                    preferencias = container.preferenciasHorario,
                    disponibilidad = container.disponibilidadRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.AVISOS_DEL_DIA) {
                com.carlostamayo.clasealvolante.ui.avisos.AvisosDelDiaScreen(
                    sesionRepo = container.sesionRepository,
                    preferencias = container.preferenciasNotificacion,
                    enviados = container.avisosEnviados,
                    onAvisarHorarioLibre = { navController.navigate(Rutas.HUECO_LIBRE) },
                    onInvitarGrupos = { navController.navigate(Rutas.INVITAR_GRUPOS) },
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.HUECO_LIBRE) {
                com.carlostamayo.clasealvolante.ui.avisos.HuecoLibreScreen(
                    alumnosActivos = remember { container.alumnoRepository.observarActivos() },
                    prefsContacto = container.preferenciasContacto,
                    enlaces = container.preferenciasGrupos.enlaces.collectAsState().value,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.INVITAR_GRUPOS) {
                com.carlostamayo.clasealvolante.ui.avisos.InvitarGruposScreen(
                    alumnosActivos = remember { container.alumnoRepository.observarActivos() },
                    prefsContacto = container.preferenciasContacto,
                    enlaces = container.preferenciasGrupos.enlaces.collectAsState().value,
                    onVolver = { navController.popBackStack() }
                )
            }
            composable(Rutas.PICO_Y_PLACA) {
                com.carlostamayo.clasealvolante.ui.picoyplaca.PicoYPlacaScreen(
                    preferencias = container.preferenciasPicoYPlaca,
                    disponibilidad = container.disponibilidadRepository,
                    onVolver = { navController.popBackStack() }
                )
            }
        }
    }
    }
    }
    CapaRecorrido(recorrido)
    if (!bienvenidaVista) {
        OnboardingScreen(onTerminar = container.preferenciasRecorrido::marcarBienvenidaVista)
    }
    }
    }

    ContactoDialogs(contactoResena)
    alumnoParaResena?.let { alumno ->
        val mensaje = container.preferenciasMensajes.resena(alumno.nombre)
        if (mensaje == null) {
            alumnoParaResena = null
        } else {
            DialogoPedirResena(
                nombreAlumno = alumno.nombre,
                mensaje = mensaje,
                onEnviar = {
                    contactoResena.whatsApp(alumno.telefono, mensaje)
                    alumnoParaResena = null
                },
                onCerrar = { alumnoParaResena = null }
            )
        }
    }
}

/** Ícono de una pestaña, con la burbuja del número de pendientes si hay. */
@Composable
private fun IconoPestana(icono: ImageVector, insignia: Int) {
    if (insignia <= 0) {
        Icon(icono, contentDescription = null)
        return
    }
    BadgedBox(badge = { Badge { Text(if (insignia > 99) "99+" else insignia.toString()) } }) {
        Icon(icono, contentDescription = "$insignia pendientes")
    }
}

/**
 * Nombre de la pestaña en una sola línea: en pantallas angostas (o con la
 * letra del sistema grande) se achica en vez de partirse o cortarse.
 */
@Composable
private fun EtiquetaPestana(texto: String) {
    BasicText(
        texto,
        style = LocalTextStyle.current.copy(color = LocalContentColor.current),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp)
    )
}

private fun androidx.navigation.NavController.navegarTab(ruta: String) {
    navigate(ruta) {
        // Pivote en Home para que cambiar de pestaña no apile rutas indefinidamente
        // ni dependa del start destination (que es Splash y queda fuera del stack).
        popUpTo(Rutas.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
