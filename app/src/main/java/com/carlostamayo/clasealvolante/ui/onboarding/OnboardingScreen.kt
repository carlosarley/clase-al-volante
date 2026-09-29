package com.carlostamayo.clasealvolante.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Una página de la bienvenida: dibujo arriba, título y texto corto abajo. */
internal data class PaginaOnboarding(
    val etiqueta: String,
    val titulo: String,
    val texto: String,
    val ilustracion: @Composable () -> Unit
)

internal val paginasOnboarding = listOf(
    PaginaOnboarding(
        etiqueta = "Bienvenida",
        titulo = "Tus clases, en orden",
        texto = "Clase al Volante te ayuda a llevar la agenda, los alumnos y los " +
            "pagos desde el celular. Te lo mostramos en un minuto.",
        ilustracion = { IlustracionBienvenida() }
    ),
    PaginaOnboarding(
        etiqueta = "Calendario",
        titulo = "Organiza tus clases",
        texto = "Agenda cada clase con alumno, vehículo y hora. Míralas por mes o " +
            "por semana, y muévelas o cancélalas con un toque.",
        ilustracion = { IlustracionCalendario() }
    ),
    PaginaOnboarding(
        etiqueta = "Pico y Placa",
        titulo = "Pico y Placa, sin sorpresas",
        texto = "Cada mañana ves qué placas no pueden salir en tu ciudad y cuáles " +
            "de tus vehículos tienen restricción. Al agendar, la app te avisa.",
        ilustracion = { IlustracionPicoYPlaca() }
    ),
    PaginaOnboarding(
        etiqueta = "Ingresos",
        titulo = "Revisa tus ingresos",
        texto = "Anota cada pago y mira cuánto llevas cobrado en el mes. Cambia " +
            "de mes con las flechas para comparar.",
        ilustracion = { IlustracionIngresos() }
    ),
    PaginaOnboarding(
        etiqueta = "Alumnos",
        titulo = "Todo sobre tus alumnos",
        texto = "Datos de contacto, paquete, clases tomadas, pagos e historial. " +
            "Llámalos o escríbeles por WhatsApp desde su ficha.",
        ilustracion = { IlustracionAlumno() }
    ),
    PaginaOnboarding(
        etiqueta = "Para tus alumnos",
        titulo = "Tus alumnos ven su agenda",
        texto = "Envíale a cada uno su link de agenda. Ahí ve sus próximas clases " +
            "y tus horarios libres, y aparta la que le sirva. Tú la apruebas.",
        ilustracion = { IlustracionAgendaAlumno() }
    )
)

/**
 * Bienvenida de la app: páginas deslizables que explican para qué sirve cada
 * parte. Se muestra una sola vez; al terminar (o saltarla) llama a
 * [onTerminar] y sigue el recorrido guiado sobre Inicio.
 */
@Composable
fun OnboardingScreen(
    onTerminar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Para las capturas: abrir directamente en otra página. */
    paginaInicial: Int = 0
) {
    val paginas = paginasOnboarding
    val estado = rememberPagerState(initialPage = paginaInicial) { paginas.size }
    val scope = rememberCoroutineScope()
    val ultima = estado.currentPage == paginas.lastIndex

    BackHandler(enabled = estado.currentPage > 0) {
        scope.launch { estado.animateScrollToPage(estado.currentPage - 1) }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                // Mismo alto en la última página para que nada salte.
                TextButton(onClick = onTerminar, enabled = !ultima) {
                    Text(if (ultima) "" else "Saltar")
                }
            }

            HorizontalPager(
                state = estado,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { i -> Pagina(paginas[i]) }

            Puntos(estado, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (ultima) onTerminar()
                    else scope.launch { estado.animateScrollToPage(estado.currentPage + 1) }
                },
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                Text(if (ultima) "Empezar" else "Siguiente")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Pagina(pagina: PaginaOnboarding) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Dibujo de alto fijo y texto de mínimo 4 líneas: así todo queda en el
        // mismo sitio en todas las páginas y nada salta al deslizar.
        Box(
            Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) { pagina.ilustracion() }
        Spacer(Modifier.height(32.dp))
        Text(
            pagina.etiqueta.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            pagina.titulo,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            pagina.texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = 4,
            modifier = Modifier.widthIn(max = 420.dp)
        )
    }
}

@Composable
private fun Puntos(estado: PagerState, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(estado.pageCount) { i ->
            val actual = i == estado.currentPage
            val ancho by animateDpAsState(if (actual) 24.dp else 8.dp, label = "punto")
            val color by animateColorAsState(
                if (actual) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                label = "color"
            )
            Box(
                Modifier
                    .size(width = ancho, height = 8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
