package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.ui.home.Acceso
import com.carlostamayo.clasealvolante.ui.home.InicioContenido
import com.carlostamayo.clasealvolante.ui.home.Pendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import com.carlostamayo.clasealvolante.ui.recorrido.CapaRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.EstadoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.LocalRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.pasosRecorridoInicio
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** El recorrido guiado encima de Inicio, en tamaño de celular. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h840dp-xxhdpi")
class RecorridoCapturasTest {

    @Test fun bienvenida() = capturarPaso("recorrido_1_bienvenida", 0)

    @Test fun clase_destacada() = capturarPaso("recorrido_2_clase", 1)

    @Test fun pestana_alumnos() = capturarPaso("recorrido_5_alumnos", 4)

    private fun capturarPaso(nombre: String, paso: Int) {
        for (oscuro in listOf(false, true)) {
            val estado = EstadoRecorrido(pasosRecorridoInicio).apply {
                iniciar()
                repeat(paso) { siguiente() }
            }
            val sufijo = if (oscuro) "oscuro" else "claro"
            captureRoboImage("build/outputs/roborazzi/${nombre}_$sufijo.png") {
                ClaseAlVolanteTheme(darkTheme = oscuro) {
                    CompositionLocalProvider(LocalRecorrido provides estado) {
                        Box(Modifier.fillMaxSize()) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                Column {
                                    Box(Modifier.weight(1f)) { Inicio() }
                                    BarraPestanas()
                                }
                            }
                            CapaRecorrido(estado)
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Inicio() {
        val dia = armarMiDia(Muestras.sesionesDelDia, Muestras.ahora)
        InicioContenido(
            dia = dia,
            ahora = Muestras.ahora,
            saludo = "Buenos días",
            ciudad = "Bogotá",
            digitosPicoYPlaca = setOf(6, 7, 8, 9, 0),
            festivo = null,
            placasRestringidas = emptyList(),
            solicitudes = emptyList(),
            pendientes = listOf(
                Pendiente("Reservas por aprobar", 2, Icons.Filled.EventAvailable) {},
                Pendiente("Inscripciones nuevas", 0, Icons.Filled.PersonAdd) {},
                Pendiente("Clases sin evidencia", dia.evidenciasPendientes, Icons.Filled.CameraAlt) {},
                Pendiente("Por delante hoy", dia.pendientesHoy, Icons.Filled.Today, requiereAccion = false) {}
            ),
            accesos = listOf(
                Acceso("Reservas", Icons.Filled.EventAvailable) {},
                Acceso("Avisos", Icons.AutoMirrored.Filled.Send) {},
                Acceso("Registros", Icons.Filled.PhotoLibrary) {},
                Acceso("Cotizaciones", Icons.Filled.PriceCheck) {},
                Acceso("Teoría", Icons.AutoMirrored.Filled.MenuBook) {},
                Acceso("Inscripciones", Icons.Filled.PersonAdd) {}
            ),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    @androidx.compose.runtime.Composable
    private fun BarraPestanas() {
        NavigationBar(Modifier.fillMaxWidth()) {
            listOf(
                Triple("home", "Inicio", Icons.Filled.Home),
                Triple("calendario", "Calendario", Icons.Filled.CalendarMonth),
                Triple("alumnos", "Alumnos", Icons.Filled.People),
                Triple("vehiculos", "Vehículos", Icons.Filled.DirectionsCar),
                Triple("pagos", "Pagos", Icons.Filled.Payments)
            ).forEach { (ruta, titulo, icono) ->
                NavigationBarItem(
                    modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.pestana(ruta)),
                    selected = ruta == "home",
                    onClick = {},
                    icon = { Icon(icono, contentDescription = null) },
                    label = { Text(titulo) }
                )
            }
        }
    }
}
