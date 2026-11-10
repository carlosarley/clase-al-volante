package com.carlostamayo.clasealvolante.ui.paywall

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.billing.BillingIds
import com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.ui.perfil.EditorFotoPerfil
import com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository
import com.carlostamayo.clasealvolante.domain.cuenta.PaquetesClases
import com.carlostamayo.clasealvolante.domain.cuenta.Referidos
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Pantalla "Mi cuenta": un menú agrupado ([MenuCuenta]) donde cada opción abre
 * su propia sección, para no tener que hacer scroll por todos los ajustes.
 * Incluye eliminar la cuenta por completo (requisito obligatorio de Google
 * Play). Cada bloque vive en su propio composable (ver `SeccionesCuenta.kt`,
 * `SeccionNotificaciones.kt` y `SeccionMensajes.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuentaScreen(
    container: AppContainer,
    /** Null cuando Cuenta es pestaña: el menú principal va sin flecha de volver. */
    onVolver: (() -> Unit)?,
    onIrAComoUsar: () -> Unit,
    onIrAVehiculos: () -> Unit = {},
    onIrAHorario: () -> Unit = {},
    onIrAPicoYPlaca: () -> Unit = {},
    onIrAPaywall: () -> Unit = {},
    /** Vuelve a Inicio y muestra otra vez la bienvenida y el recorrido. */
    onVerBienvenida: () -> Unit = {}
) {
    val configuracion = container.configuracionRepository
    val terminos by configuracion.observarTerminos()
        .collectAsState(initial = ConfiguracionRepository.TERMINOS_POR_DEFECTO)
    val mensajeInvitacion by configuracion.observarMensajeInvitacion()
        .collectAsState(initial = ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO)

    // Migra los términos ya guardados a la colección pública (por si la cuenta
    // los tenía desde antes de separar la config pública de la privada).
    LaunchedEffect(Unit) { configuracion.respaldarTerminosPublicos() }

    var abierta by rememberSaveable { mutableStateOf<AjusteCuenta?>(null) }
    var editandoFoto by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Con una sección abierta, "atrás" vuelve al menú en vez de salir.
    BackHandler(enabled = abierta != null) { abierta = null }

    PantallaConCabecera(
        titulo = abierta?.titulo ?: "Mi cuenta",
        tema = abierta?.tema ?: TemaCabecera.CUENTA,
        navigationIcon = {
            if (abierta != null || onVolver != null) {
                IconButton(onClick = { if (abierta != null) abierta = null else onVolver?.invoke() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (abierta) {
                null -> {
                    val estado by container.billingManager.estado.collectAsState()
                    val pausadaHasta by com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada
                        .hastaMillis.collectAsState()
                    val vehiculos by container.vehiculoRepository.observarVehiculos()
                        .collectAsState(initial = emptyList())
                    val usuario = container.authRepository.usuarioActual()
                    val fotoPerfil by container.preferenciasPerfil.foto.collectAsState()
                    val titulo = usuario?.displayName?.takeIf { it.isNotBlank() }
                        ?: usuario?.email?.substringBefore('@').orEmpty()
                    if (editandoFoto) {
                        EditorFotoPerfil(
                            prefs = container.preferenciasPerfil,
                            inicial = titulo,
                            onCerrar = { editandoFoto = false }
                        )
                    }
                    InicioCuenta(
                        foto = fotoPerfil,
                        archivoFoto = container.preferenciasPerfil.archivoFoto,
                        onEditarFoto = { editandoFoto = true },
                        exclusivosPermitidos = LicenciaVitalicia.tiene(),
                        onCerrarSesion = { scope.launch { container.authRepository.logout() } },
                        nombre = usuario?.displayName,
                        correo = usuario?.email ?: "Mi cuenta",
                        estadoLicencia = resumenLicencia(estado, pausadaHasta),
                        sinPublicidad = LicenciaVitalicia.tiene() || estado is LicenseState.Activa ||
                            pausadaHasta > System.currentTimeMillis(),
                        carros = vehiculos.count { it.tipo == TipoVehiculo.CARRO },
                        motos = vehiculos.count { it.tipo == TipoVehiculo.MOTO },
                        onAbrir = { abierta = it },
                        onIrAVehiculos = onIrAVehiculos,
                        onIrAComoUsar = onIrAComoUsar,
                        onVerBienvenida = onVerBienvenida
                    )
                }
                AjusteCuenta.CUENTA -> {
                    SeccionLicencia(container, onIrAPaywall)
                    SeccionSesion(container)
                    // Solo visible para la cuenta del desarrollador.
                    if (LicenciaVitalicia.tiene()) SeccionDesarrollador()
                    SeccionEliminarCuenta(container)
                }
                AjusteCuenta.CLASES -> SeccionClases(container, onIrAHorario, onIrAPicoYPlaca)
                AjusteCuenta.RECORDATORIOS -> SeccionRecordatorios(container)
                AjusteCuenta.MENSAJES -> {
                    SeccionGrupos(container.preferenciasGrupos)
                    SeccionMensajes(container, mensajeInvitacion)
                }
                AjusteCuenta.FORMULARIO -> {
                    SeccionTextoEditable(
                        titulo = "Términos del formulario",
                        descripcion = "Texto que ven tus alumnos al inscribirse desde el enlace " +
                            "público. Cada línea es un punto en la lista.",
                        etiqueta = "Términos y condiciones",
                        textoGuardado = terminos,
                        textoPorDefecto = ConfiguracionRepository.TERMINOS_POR_DEFECTO,
                        lineasMinimas = 4,
                        avisoVacio = "El texto no puede estar vacío.",
                        avisoGuardado = "Términos guardados.",
                        guardar = configuracion::guardarTerminos
                    )
                    val paquetes by remember { configuracion.observarPaquetes() }
                        .collectAsState(initial = PaquetesClases.POR_DEFECTO)
                    SeccionPaquetes(paquetes, configuracion::guardarPaquetes)
                }
                AjusteCuenta.REFERIDOS -> {
                    val referidos = container.referidoRepository
                    val estadoReferidos by referidos.estado.collectAsState()
                    val context = LocalContext.current
                    LaunchedEffect(Unit) { referidos.sincronizar() }
                    SeccionReferidos(
                        estado = estadoReferidos,
                        onCompartir = { compartirCodigo(context, it) },
                        onCopiar = { copiarCodigo(context, it) },
                        onReintentar = { scope.launch { referidos.sincronizar() } },
                        usarCodigo = referidos::usarCodigo
                    )
                }
                AjusteCuenta.CONTACTO -> SeccionContacto(container.preferenciasContacto)
                AjusteCuenta.RESPALDO -> SeccionRespaldo()
            }
        }
    }
}

@Composable
private fun SeccionLicencia(container: AppContainer, onIrAPaywall: () -> Unit) {
    val estado by container.billingManager.estado.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val esVitalicia = LicenciaVitalicia.tiene()

    TarjetaSeccion(titulo = "Licencia") {
        Spacer(Modifier.height(8.dp))
        Text(
            if (esVitalicia) "Licencia vitalicia (cuenta del desarrollador). Sin publicidad."
            else textoEstado(estado)
        )
        Spacer(Modifier.height(12.dp))
        if (estado is LicenseState.Inactiva && !esVitalicia) {
            Button(onClick = onIrAPaywall, modifier = Modifier.fillMaxWidth()) {
                Text("Quitar publicidad")
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = { abrirGestionPlay(context) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Gestionar en Play Store") }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = { scope.launch { container.billingManager.refrescarEstado() } }) {
            Text("Restaurar compra")
        }
    }
}

@Composable
private fun SeccionSesion(container: AppContainer) {
    val scope = rememberCoroutineScope()
    TarjetaSeccion(
        titulo = "Sesión",
        descripcion = container.authRepository.usuarioActual()?.email ?: "—"
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { scope.launch { container.authRepository.logout() } },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Cerrar sesión") }
    }
}

/** Fuerza un crash para verificar que Crashlytics reporte a Firebase. */
@Composable
private fun SeccionDesarrollador() {
    TarjetaSeccion(
        titulo = "Desarrollador",
        descripcion = "Fuerza un cierre de la app para probar que " +
            "Crashlytics reporte el error en Firebase. " +
            "Vuelve a abrir la app después del crash para " +
            "que se envíe el reporte."
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { throw RuntimeException("Crash de prueba Crashlytics") },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Forzar crash de prueba") }
    }
}

@Composable
private fun SeccionEliminarCuenta(container: AppContainer) {
    val scope = rememberCoroutineScope()
    var confirmar by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    TarjetaSeccion(
        titulo = "Eliminar cuenta",
        colorTitulo = MaterialTheme.colorScheme.error,
        descripcion = "Borra tu usuario y todos tus datos sincronizados. " +
            "Esta acción no se puede deshacer. La suscripción se " +
            "cancela aparte desde Play Store."
    ) {
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { confirmar = true },
            enabled = !eliminando,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (eliminando) "Eliminando…" else "Eliminar mi cuenta") }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("¿Eliminar tu cuenta?") },
            text = {
                Text(
                    "Se borrarán de la nube tus alumnos, vehículos, sesiones, " +
                        "pagos, registros, tu agenda publicada y los enlaces de " +
                        "reserva de tus alumnos. Los archivos en tu Drive no se " +
                        "tocan; bórralos manualmente si lo deseas."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmar = false
                        eliminando = true
                        error = null
                        scope.launch {
                            ejecutarEliminacion(container).onFailure {
                                error = it.message
                                    ?: "No se pudo eliminar la cuenta. Intenta de nuevo."
                            }
                            eliminando = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Sí, eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmar = false }) { Text("Cancelar") }
            }
        )
    }
}

/** Una línea para el menú: si la app tiene publicidad o no. */
private fun resumenLicencia(estado: LicenseState, pausadaHasta: Long): String = when {
    LicenciaVitalicia.tiene() -> "Licencia vitalicia · sin publicidad"
    estado is LicenseState.Activa -> "Licencia activa · sin publicidad"
    estado is LicenseState.Inactiva && pausadaHasta > System.currentTimeMillis() ->
        "Sin publicidad hasta el " + java.text.SimpleDateFormat(
            "d 'de' MMMM, h:mm a", java.util.Locale("es", "CO")
        ).format(java.util.Date(pausadaHasta))
    estado is LicenseState.Inactiva -> "Con publicidad · toca para quitarla"
    estado is LicenseState.Cargando -> "Consultando licencia…"
    else -> "Licencia, sesión y eliminar cuenta"
}

private fun textoEstado(estado: LicenseState): String = when (estado) {
    LicenseState.Cargando -> "Consultando estado…"
    LicenseState.Inactiva ->
        "No tienes una licencia activa: la app muestra publicidad. " +
            "Quítala con un pago único o una suscripción."
    is LicenseState.Activa -> when {
        estado.plan == LicenseState.Plan.UNICO || !estado.autoRenovable ->
            "Licencia activa. Sin publicidad hasta el final del periodo " +
                "(no se renueva sola)."
        else -> {
            val plan = if (estado.plan == LicenseState.Plan.ANUAL) "anual" else "mensual"
            "Plan $plan activo. Se renueva automáticamente."
        }
    }
    is LicenseState.ErrorConexion -> "Sin conexión con Play: ${estado.mensaje}"
}

private fun compartirCodigo(context: android.content.Context, codigo: String) {
    val texto = Referidos.mensajeCompartir(context.packageName, codigo)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Compartir la app")) }
}

private fun copiarCodigo(context: android.content.Context, codigo: String) {
    val portapapeles = context.getSystemService(android.content.ClipboardManager::class.java)
    portapapeles?.setPrimaryClip(android.content.ClipData.newPlainText("Código", codigo))
    android.widget.Toast.makeText(context, "Código copiado", android.widget.Toast.LENGTH_SHORT).show()
}

private fun abrirGestionPlay(context: android.content.Context) {
    val url = "https://play.google.com/store/account/subscriptions" +
        "?sku=${BillingIds.SUBSCRIPTION}&package=${context.packageName}"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

/**
 * Elimina la cuenta en orden y ABORTA si algún paso falla, para no dejar datos
 * huérfanos en la nube ni cerrar sesión haciéndole creer al usuario que su
 * cuenta se borró cuando no fue así (requisito de eliminación de datos de Play).
 * Devuelve [Result.success] solo si todo el borrado se completó.
 */
private suspend fun ejecutarEliminacion(container: AppContainer): Result<Unit> = runCatching {
    val uid = container.authRepository.usuarioActual()?.uid
        ?: error("No hay una sesión activa.")
    // 1. Borrar TODO en Firestore. Si falla, lanza y no seguimos.
    container.firebaseSync?.eliminarTodoDelUsuario(uid)
    // 2. Borrar el usuario de Auth. Puede pedir re-login reciente.
    try {
        FirebaseAuth.getInstance().currentUser?.delete()?.await()
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        error(
            "Por seguridad, vuelve a iniciar sesión y luego intenta " +
                "eliminar la cuenta de nuevo."
        )
    }
    // 3. Solo si todo lo anterior salió bien, cerramos sesión.
    container.authRepository.logout()
}
