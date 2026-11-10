package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material.icons.rounded.Today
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
import com.carlostamayo.clasealvolante.ui.home.TonoPendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import com.carlostamayo.clasealvolante.ui.recorrido.CapaRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.EstadoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.LocalRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.PasoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.pasosRecorridoInicio
import com.carlostamayo.clasealvolante.ui.recorrido.recorridosPorPestana
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.carlostamayo.clasealvolante.ui.theme.IconosPestanas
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

    @Test fun pico_y_placa() = capturarPaso("recorrido_pico_y_placa", paso(ObjetivoRecorrido.PICO_Y_PLACA))

    @Test fun pestana_alumnos() = capturarPaso("recorrido_alumnos", paso(ObjetivoRecorrido.pestana("alumnos")))

    @Test fun pestana_cuenta() = capturarPaso("recorrido_cuenta", pasosRecorridoInicio.lastIndex)

    @Test fun pendientes_evidencia() = capturarPaso("recorrido_pendientes", paso(ObjetivoRecorrido.PENDIENTES))

    /** Primer paso del recorrido de cada pestaña: la mascota y la presentación. */
    @Test fun presentacion_pestanas() {
        recorridosPorPestana.forEach { (ruta, pasos) ->
            capturarPaso("recorrido_pestana_$ruta", 0, pasos)
        }
    }

    private fun paso(objetivo: String) = pasosRecorridoInicio.indexOfFirst { it.objetivo == objetivo }

    private fun capturarPaso(nombre: String, paso: Int, pasos: List<PasoRecorrido> = pasosRecorridoInicio) {
        for (oscuro in listOf(false, true)) {
            val estado = EstadoRecorrido(pasos).apply {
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
            nombre = "Carlos Tamayo",
            ciudad = "Bogotá",
            digitosPicoYPlaca = setOf(6, 7, 8, 9, 0),
            festivo = null,
            placasRestringidas = emptyList(),
            solicitudes = emptyList(),
            pendientes = listOf(
                Pendiente("Reservas y cancelaciones", 2, Icons.Rounded.EventAvailable) {},
                Pendiente("Inscripciones nuevas", 0, Icons.Rounded.PersonAdd, tono = TonoPendiente.NUEVO) {},
                Pendiente("Clases sin evidencia", dia.evidenciasPendientes, Icons.Rounded.CameraAlt, tono = TonoPendiente.FALTA) {},
                Pendiente("Por delante hoy", dia.pendientesHoy, Icons.Rounded.Today, tono = TonoPendiente.INFORMA) {}
            ),
            accesos = listOf(
                Acceso("Reservas", Icons.Rounded.EventAvailable) {},
                Acceso("Avisos", Icons.AutoMirrored.Rounded.Send) {},
                Acceso("Registros", Icons.Rounded.PhotoLibrary) {},
                Acceso("Cotizaciones", Icons.Rounded.PriceCheck) {},
                Acceso("Teoría", Icons.AutoMirrored.Rounded.MenuBook) {},
                Acceso("Inscripciones", Icons.Rounded.PersonAdd) {}
            ),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    @androidx.compose.runtime.Composable
    private fun BarraPestanas() {
        BarraPestanas(
            pestanas = listOf(
                Pestana("home", "Inicio", IconosPestanas.Inicio, IconosPestanas.InicioActivo),
                Pestana("calendario", "Calendario", IconosPestanas.Calendario, IconosPestanas.CalendarioActivo),
                Pestana("alumnos", "Alumnos", IconosPestanas.Alumnos, IconosPestanas.AlumnosActivo),
                Pestana("pagos", "Pagos", IconosPestanas.Pagos, IconosPestanas.PagosActivo),
                Pestana("cuenta", "Cuenta", IconosPestanas.Cuenta, IconosPestanas.CuentaActivo)
            ).map { it.copy(modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.pestana(it.ruta))) },
            seleccionada = { it == "home" },
            onPestana = {},
            icono = { p, activa -> IconoPestanaSimple(p, activa) }
        )
    }
}
