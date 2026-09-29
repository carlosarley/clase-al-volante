package com.carlostamayo.clasealvolante.ui.paywall

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.billing.BillingIds
import com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Pantalla de gestión de cuenta: muestra el estado de la suscripción, lleva al
 * usuario a Play Store para cancelar y ofrece eliminar la cuenta por completo
 * (requisito obligatorio de Google Play). Cada bloque de ajustes vive en su
 * propio composable (ver `SeccionesCuenta.kt` y `SeccionNotificaciones.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuentaScreen(
    container: AppContainer,
    onVolver: () -> Unit,
    onIrAComoUsar: () -> Unit,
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi cuenta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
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
            SeccionLicencia(container, onIrAPaywall)
            SeccionSesion(container)
            SeccionNotificaciones(container, onIrAHorario, onIrAPicoYPlaca)
            SeccionContacto(container.preferenciasContacto)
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
            SeccionMensajes(container, mensajeInvitacion)
            TarjetaAccion(
                icono = Icons.AutoMirrored.Filled.HelpOutline,
                titulo = "Cómo usar la app",
                ayuda = "Guía rápida de cada pantalla.",
                onClick = onIrAComoUsar
            )
            TarjetaAccion(
                icono = Icons.Filled.Replay,
                titulo = "Ver de nuevo la bienvenida",
                ayuda = "Repite la introducción y el recorrido por Inicio.",
                onClick = onVerBienvenida
            )
            // Solo visible para la cuenta del desarrollador.
            if (LicenciaVitalicia.tiene()) SeccionDesarrollador()
            SeccionEliminarCuenta(container)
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

@Composable
private fun TarjetaAccion(
    icono: ImageVector,
    titulo: String,
    ayuda: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icono,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextoAyuda(ayuda)
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
