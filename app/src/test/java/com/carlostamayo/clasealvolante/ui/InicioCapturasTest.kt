package com.carlostamayo.clasealvolante.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material.icons.rounded.Today
import com.carlostamayo.clasealvolante.ui.home.Acceso
import com.carlostamayo.clasealvolante.ui.home.InicioContenido
import com.carlostamayo.clasealvolante.ui.home.Pendiente
import com.carlostamayo.clasealvolante.ui.home.TonoPendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import androidx.compose.ui.unit.dp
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
            nombre = "Carlos Tamayo",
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

    /** Celular angosto: los textos largos se parten y todo debe seguir parejo. */
    @Test
    @Config(qualifiers = "w340dp-h1700dp-xxhdpi")
    fun angosto() = capturar("inicio_angosto") {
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
            pendientes = pendientes(reservas = 2, inscripciones = 1, evidencias = dia.evidenciasPendientes, hoy = dia.pendientesHoy),
            accesos = accesos(),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    /** Con el fondo de siluetas detrás; el espacio de arriba es el de la barra "Inicio". */
    @Test
    fun con_fondo() = capturar("inicio_con_fondo") {
        val dia = armarMiDia(Muestras.sesionesDelDia, Muestras.ahora)
        androidx.compose.foundation.layout.Box {
            com.carlostamayo.clasealvolante.ui.common.FondoCabecera()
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
                pendientes = pendientes(reservas = 2, inscripciones = 1, evidencias = dia.evidenciasPendientes, hoy = dia.pendientesHoy),
                accesos = accesos(),
                onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
                onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {},
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 64.dp)
            )
        }
    }

    @Test
    fun sin_clases() = capturar("inicio_sin_clases") {
        val dia = armarMiDia(emptyList(), Muestras.ahora)
        InicioContenido(
            dia = dia,
            ahora = Muestras.ahora,
            saludo = "Buenas tardes",
            nombre = "Carlos Tamayo",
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

    /** Con un avatar elegido en Cuenta, el saludo lo muestra en vez del zorro. */
    @Test
    @Config(qualifiers = "w340dp-h900dp-xxhdpi")
    fun con_avatar_elegido() = capturar("inicio_con_avatar") {
        val dia = armarMiDia(Muestras.sesionesDelDia, Muestras.ahora)
        InicioContenido(
            dia = dia,
            ahora = Muestras.ahora,
            saludo = "Buenas tardes",
            nombre = "Carlos Tamayo",
            fotoPerfil = com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil(
                com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil.AVATAR, avatar = "instructora_3"
            ),
            ciudad = "Medellín",
            digitosPicoYPlaca = null,
            festivo = null,
            placasRestringidas = emptyList(),
            solicitudes = emptyList(),
            pendientes = pendientes(0, 0, 0, dia.pendientesHoy),
            accesos = accesos(),
            onAprobarSolicitud = {}, onRechazarSolicitud = {}, onVerSolicitudes = {},
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    private fun pendientes(reservas: Int, inscripciones: Int, evidencias: Int, hoy: Int) = listOf(
        Pendiente("Reservas y cancelaciones", reservas, Icons.Rounded.EventAvailable) {},
        Pendiente("Inscripciones nuevas", inscripciones, Icons.Rounded.PersonAdd, tono = TonoPendiente.NUEVO) {},
        Pendiente("Clases sin evidencia", evidencias, Icons.Rounded.CameraAlt, tono = TonoPendiente.FALTA) {},
        Pendiente("Por delante hoy", hoy, Icons.Rounded.Today, tono = TonoPendiente.INFORMA) {}
    )

    private fun accesos() = listOf(
        Acceso("Reservas", Icons.Rounded.EventAvailable) {},
        Acceso("Avisos", Icons.AutoMirrored.Rounded.Send) {},
        Acceso("Registros", Icons.Rounded.PhotoLibrary) {},
        Acceso("Cotizaciones", Icons.Rounded.PriceCheck) {},
        Acceso("Teoría", Icons.AutoMirrored.Rounded.MenuBook) {},
        Acceso("Inscripciones", Icons.Rounded.PersonAdd) {}
    )
}
