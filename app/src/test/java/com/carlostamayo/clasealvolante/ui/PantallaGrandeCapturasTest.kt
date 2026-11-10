package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.alumnos.CabeceraAlumno
import com.carlostamayo.clasealvolante.data.repository.ConteoClases
import com.carlostamayo.clasealvolante.ui.calendario.SemanaCalendario
import com.carlostamayo.clasealvolante.ui.calendario.lunesDe
import com.carlostamayo.clasealvolante.ui.home.Acceso
import com.carlostamayo.clasealvolante.ui.home.InicioContenido
import com.carlostamayo.clasealvolante.ui.home.Pendiente
import com.carlostamayo.clasealvolante.ui.home.TonoPendiente
import com.carlostamayo.clasealvolante.ui.home.armarMiDia
import com.carlostamayo.clasealvolante.ui.onboarding.OnboardingScreen
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.carlostamayo.clasealvolante.ui.theme.IconosPestanas
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.onboarding.paginasOnboarding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

/**
 * La app en pantallas grandes, con el riel de pestañas a la izquierda. Cada
 * tamaño sale en 16:9, como pide Play para tablets, computador y Android XR:
 * `app/build/outputs/roborazzi/grande_<equipo>_<pantalla>.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class PantallaGrandeCapturasTest {

    /** 7": 960×540 dp a 1,5x = 1440×810 px. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-hdpi")
    fun tablet7() = todas("tablet7")

    /** 10": 1280×720 dp a 1,5x = 1920×1080 px. */
    @Test @Config(qualifiers = "w1280dp-h720dp-land-hdpi")
    fun tablet10() = todas("tablet10")

    /** Computador y Android XR: 1280×720 dp a 2x = 2560×1440 px. */
    @Test @Config(qualifiers = "w1280dp-h720dp-land-xhdpi")
    fun computador() = todas("computador")

    private fun todas(equipo: String) {
        capturar(equipo, "1_inicio", Rutas.HOME, "Inicio", TemaCabecera.INICIO, anchoCompleto = false) { inicio() }
        capturar(equipo, "2_calendario", Rutas.CALENDARIO, "Calendario de clases", TemaCabecera.CALENDARIO, anchoCompleto = true) { semana() }
        capturar(equipo, "3_alumno", Rutas.ALUMNOS, "Ana María Rojas", TemaCabecera.ALUMNO, anchoCompleto = false) { alumno() }
        capturar(equipo, "6_vehiculos", "cuenta", "Mis vehículos", TemaCabecera.VEHICULOS, anchoCompleto = false) {
            com.carlostamayo.clasealvolante.ui.vehiculos.VehiculosContenido(
                com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo.CARRO,
                listOf(
                    com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity(id = 1, tipo = TipoVehiculo.CARRO, placa = "ABC123"),
                    com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity(id = 2, tipo = TipoVehiculo.MOTO, placa = "XYZ12F")
                ),
                {}, {}, {}
            )
        }
        captureRoboImage("build/outputs/roborazzi/grande_${equipo}_4_pico_y_placa.png") {
            ClaseAlVolanteTheme(darkTheme = false) { OnboardingScreen(onTerminar = {}, paginaInicial = 2) }
        }
        captureRoboImage("build/outputs/roborazzi/grande_${equipo}_5_reservas.png") {
            ClaseAlVolanteTheme(darkTheme = false) { OnboardingScreen(onTerminar = {}, paginaInicial = paginasOnboarding.lastIndex) }
        }
    }

    private object Rutas {
        const val HOME = "home"
        const val CALENDARIO = "calendario"
        const val ALUMNOS = "alumnos"
    }

    private val pestanas = listOf(
        Pestana(Rutas.HOME, "Inicio", IconosPestanas.Inicio, IconosPestanas.InicioActivo),
        Pestana(Rutas.CALENDARIO, "Calendario", IconosPestanas.Calendario, IconosPestanas.CalendarioActivo),
        Pestana(Rutas.ALUMNOS, "Alumnos", IconosPestanas.Alumnos, IconosPestanas.AlumnosActivo),
        Pestana("pagos", "Pagos", IconosPestanas.Pagos, IconosPestanas.PagosActivo),
        Pestana("cuenta", "Cuenta", IconosPestanas.Cuenta, IconosPestanas.CuentaActivo)
    )

    private fun capturar(
        equipo: String,
        nombre: String,
        ruta: String,
        titulo: String,
        tema: TemaCabecera,
        anchoCompleto: Boolean,
        contenido: @Composable () -> Unit
    ) = captureRoboImage("build/outputs/roborazzi/grande_${equipo}_$nombre.png") {
        ClaseAlVolanteTheme(darkTheme = false) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                MarcoAdaptativo(
                    ancho = anchoVentanaActual(),
                    mostrarRiel = true,
                    anchoCompleto = anchoCompleto,
                    riel = { RielPestanas(pestanas, { it == ruta }, {}) { p, activa -> IconoPestanaSimple(p, activa) } }
                ) { modificador ->
                    // Igual que en la app: el hero de la pestaña detrás de la barra.
                    PantallaConCabecera(titulo, tema, modificador) { padding ->
                        Box(Modifier.padding(padding)) { contenido() }
                    }
                }
            }
        }
    }

    @Composable
    private fun inicio() {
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
            onLlamar = {}, onWhatsApp = {}, onComoLlegar = {}, onIrACalendario = {}
        )
    }

    @Composable
    private fun semana() {
        val hoy = Muestras.ahora.toLocalDate()
        val lunes = lunesDe(hoy)
        val m = Muestras
        val franjas = listOf(FranjaHoraria.de(6, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30))
        SemanaCalendario(
            lunes = lunes,
            hoy = hoy,
            diaSeleccionado = hoy,
            horario = HorarioSemanal(
                DayOfWeek.entries.filter { it != DayOfWeek.MONDAY && it != DayOfWeek.SUNDAY }
                    .associateWith { franjas }
            ),
            sesiones = m.sesionesDelDia + listOf(
                m.sesion(m.julian, lunes.plusDays(1).atTime(7, 0), tipo = TipoVehiculo.MOTO),
                m.sesion(m.ana, lunes.plusDays(3).atTime(8, 15), clases = 3),
                m.sesion(m.julian, lunes.plusDays(4).atTime(15, 0), tipo = TipoVehiculo.MOTO),
                m.sesion(m.sofia, lunes.plusDays(5).atTime(9, 0), clases = 4)
            ),
            diasBloqueados = setOf(lunes.plusDays(6)),
            onSemanaAnterior = {},
            onSemanaSiguiente = {},
            onSeleccionDia = {}
        )
    }

    @Composable
    private fun alumno() {
        Box(Modifier.padding(16.dp)) {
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
}
