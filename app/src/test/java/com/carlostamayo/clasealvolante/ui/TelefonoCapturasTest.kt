package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import com.carlostamayo.clasealvolante.data.repository.ConteoClases
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.alumnos.CabeceraAlumno
import com.carlostamayo.clasealvolante.ui.calendario.SemanaCalendario
import com.carlostamayo.clasealvolante.ui.calendario.lunesDe
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.home.Acceso
import com.carlostamayo.clasealvolante.ui.home.InicioContenido
import com.carlostamayo.clasealvolante.ui.home.Pendiente
import com.carlostamayo.clasealvolante.ui.home.TonoPendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import com.carlostamayo.clasealvolante.ui.paywall.InicioCuenta
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.carlostamayo.clasealvolante.ui.theme.IconosPestanas
import com.carlostamayo.clasealvolante.ui.vehiculos.VehiculosContenido
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

/**
 * Pantallas completas de celular, como se ven en la app (hero, barra de
 * arriba, contenido y pestañas de abajo), para las capturas de Play:
 * `build/outputs/roborazzi/tel_<pantalla>.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h840dp-xxhdpi")
class TelefonoCapturasTest {

    private val pestanas = listOf(
        Pestana("home", "Inicio", IconosPestanas.Inicio, IconosPestanas.InicioActivo),
        Pestana("calendario", "Calendario", IconosPestanas.Calendario, IconosPestanas.CalendarioActivo),
        Pestana("alumnos", "Alumnos", IconosPestanas.Alumnos, IconosPestanas.AlumnosActivo),
        Pestana("pagos", "Pagos", IconosPestanas.Pagos, IconosPestanas.PagosActivo),
        Pestana("cuenta", "Cuenta", IconosPestanas.Cuenta, IconosPestanas.CuentaActivo)
    )

    private fun capturar(
        nombre: String,
        pestana: String,
        titulo: String,
        tema: TemaCabecera,
        acciones: @Composable () -> Unit = {},
        contenido: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit
    ) = captureRoboImage("build/outputs/roborazzi/tel_$nombre.png") {
        ClaseAlVolanteTheme(darkTheme = false) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    BarraPestanas(pestanas, { it == pestana }, {}, { p, a -> IconoPestanaSimple(p, a) })
                }
            ) { exterior ->
                PantallaConCabecera(
                    titulo, tema, Modifier.padding(exterior),
                    actions = { acciones() }
                ) { padding -> contenido(padding) }
            }
        }
    }

    @Test
    fun inicio() = capturar("inicio", "home", "Inicio", TemaCabecera.INICIO, acciones = {
        IconButton(onClick = {}) { Icon(Icons.Rounded.CloudSync, contentDescription = null) }
        androidx.compose.runtime.CompositionLocalProvider(
            com.carlostamayo.clasealvolante.ui.theme.LocalModoTema provides
                com.carlostamayo.clasealvolante.ui.theme.ModoTema(oscuro = false) {}
        ) { com.carlostamayo.clasealvolante.ui.home.BotonModoTema() }
    }) { padding ->
        val dia = armarMiDia(Muestras.sesionesDelDia, Muestras.ahora)
        InicioContenido(
            dia = dia, ahora = Muestras.ahora, saludo = "Buenos días", nombre = "Carlos Tamayo", ciudad = "Bogotá",
            digitosPicoYPlaca = setOf(6, 7, 8, 9, 0), festivo = null, placasRestringidas = emptyList(),
            solicitudes = emptyList(),
            pendientes = listOf(
                Pendiente("Reservas y cancelaciones", 2, Icons.Rounded.EventAvailable) {},
                Pendiente("Inscripciones nuevas", 1, Icons.Rounded.PersonAdd, tono = TonoPendiente.NUEVO) {},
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
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {},
            contentPadding = padding
        )
    }

    @Test
    fun calendario() = capturar("calendario", "calendario", "Calendario de clases", TemaCabecera.CALENDARIO) { padding ->
        val hoy = Muestras.ahora.toLocalDate()
        val lunes = lunesDe(hoy)
        val m = Muestras
        val franjas = listOf(FranjaHoraria.de(6, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30))
        Box(Modifier.padding(padding).padding(horizontal = 12.dp)) {
            SemanaCalendario(
                lunes = lunes, hoy = hoy, diaSeleccionado = hoy,
                horario = HorarioSemanal(
                    DayOfWeek.entries.filter { it != DayOfWeek.MONDAY && it != DayOfWeek.SUNDAY }.associateWith { franjas }
                ),
                sesiones = m.sesionesDelDia + listOf(
                    m.sesion(m.julian, lunes.plusDays(1).atTime(7, 0), tipo = TipoVehiculo.MOTO),
                    m.sesion(m.ana, lunes.plusDays(3).atTime(8, 15), clases = 3),
                    m.sesion(m.julian, lunes.plusDays(4).atTime(15, 0), tipo = TipoVehiculo.MOTO),
                    m.sesion(m.sofia, lunes.plusDays(5).atTime(9, 0), clases = 4)
                ),
                diasBloqueados = setOf(lunes.plusDays(6)),
                onSemanaAnterior = {}, onSemanaSiguiente = {}, onSeleccionDia = {}
            )
        }
    }

    @Test
    fun alumno() = capturar("alumno", "alumnos", "Ana María Rojas", TemaCabecera.ALUMNO) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            CabeceraAlumno(
                alumno = Muestras.ana.copy(
                    categoriaMoto = "A2", clasesAsignadasMoto = 8,
                    notas = "Prefiere clases temprano. Le da miedo la calle 80.",
                    createdAt = 1_741_000_000_000
                ),
                conteo = ConteoClases(carro = 13, moto = 8),
                totalPagado = 850_000
            )
        }
    }

    @Test
    fun vehiculos() = capturar("vehiculos", "cuenta", "Mis vehículos", TemaCabecera.VEHICULOS) { padding ->
        VehiculosContenido(
            TipoVehiculo.CARRO,
            listOf(
                VehiculoEntity(id = 1, tipo = TipoVehiculo.CARRO, placa = "ABC123"),
                VehiculoEntity(id = 2, tipo = TipoVehiculo.CARRO, placa = "JKL480"),
                VehiculoEntity(id = 3, tipo = TipoVehiculo.MOTO, placa = "XYZ12F")
            ),
            {}, {}, {},
            Modifier.fillMaxSize().padding(padding)
        )
    }

    @Test
    fun cuenta() = capturar("cuenta", "cuenta", "Mi cuenta", TemaCabecera.CUENTA) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            InicioCuenta(
                nombre = "Carlos Tamayo", correo = "instructor@ejemplo.com",
                estadoLicencia = "Licencia activa · sin publicidad", sinPublicidad = true,
                carros = 2, motos = 1,
                onAbrir = {}, onIrAVehiculos = {}, onIrAComoUsar = {}, onVerBienvenida = {},
                foto = FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "instructora_1", color = 0)
            )
        }
    }
}
