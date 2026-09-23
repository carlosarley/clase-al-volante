package com.carlostamayo.clasealvolante.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Today
import com.carlostamayo.clasealvolante.ui.home.Acceso
import com.carlostamayo.clasealvolante.ui.home.InicioContenido
import com.carlostamayo.clasealvolante.ui.home.Pendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h2000dp-xxhdpi")
class InicioCapturasTest {

    @Test
    fun dia_normal() = capturar("inicio_dia_normal") {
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
            pendientes = pendientes(reservas = 2, inscripciones = 0, evidencias = dia.evidenciasPendientes, hoy = dia.pendientesHoy),
            accesos = accesos(),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    @Test
    fun sin_clases() = capturar("inicio_sin_clases") {
        val dia = armarMiDia(emptyList(), Muestras.ahora)
        InicioContenido(
            dia = dia,
            ahora = Muestras.ahora,
            saludo = "Buenas tardes",
            ciudad = "Bogotá",
            digitosPicoYPlaca = setOf(1, 2, 3, 4, 5),
            festivo = null,
            placasRestringidas = listOf("JKL482"),
            solicitudes = emptyList(),
            pendientes = pendientes(0, 0, 0, 0),
            accesos = accesos(),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    private fun pendientes(reservas: Int, inscripciones: Int, evidencias: Int, hoy: Int) = listOf(
        Pendiente("Reservas por aprobar", reservas, Icons.Filled.EventAvailable) {},
        Pendiente("Inscripciones nuevas", inscripciones, Icons.Filled.PersonAdd) {},
        Pendiente("Clases sin evidencia", evidencias, Icons.Filled.CameraAlt) {},
        Pendiente("Por delante hoy", hoy, Icons.Filled.Today, requiereAccion = false) {}
    )

    private fun accesos() = listOf(
        Acceso("Reservas", Icons.Filled.EventAvailable) {},
        Acceso("Avisos", Icons.AutoMirrored.Filled.Send) {},
        Acceso("Registros", Icons.Filled.PhotoLibrary) {},
        Acceso("Cotizaciones", Icons.Filled.PriceCheck) {},
        Acceso("Teoría", Icons.AutoMirrored.Filled.MenuBook) {},
        Acceso("Inscripciones", Icons.Filled.PersonAdd) {}
    )
}
