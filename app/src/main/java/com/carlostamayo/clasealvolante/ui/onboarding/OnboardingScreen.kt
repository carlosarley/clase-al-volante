package com.carlostamayo.clasealvolante.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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

/** Una página de la bienvenida: escena arriba, título y texto corto abajo. */
internal data class PaginaOnboarding(
    val etiqueta: String,
    val titulo: String,
    val texto: String,
    /** Escena con el objeto del que habla la página y su mascota. */
    val ilustracion: @Composable () -> Unit
)

/*
 * Cada página cuenta para qué sirve una parte de la app. Los nombres propios
 * van con mayúscula solo al empezar la frase: "pico y placa", no "Pico y Placa"
 * en la mitad del texto.
 */
internal val paginasOnboarding = listOf(
    PaginaOnboarding(
        etiqueta = "Para instructores de conducción",
        titulo = "Tu trabajo, en orden",
        texto = "Clases, alumnos, pagos y pico y placa en un solo lugar, para que " +
            "dediques tu tiempo a enseñar.",
        ilustracion = { EscenaPresentacion() }
    ),
    PaginaOnboarding(
        etiqueta = "Calendario",
        titulo = "Organiza tus clases",
        texto = "Agenda cada clase con su alumno, vehículo y hora. Si algo cambia, " +
            "la mueves o la cancelas con un toque.",
        ilustracion = { EscenaCalendario() }
    ),
    PaginaOnboarding(
        etiqueta = "Pico y placa",
        titulo = "Sal sin sorpresas",
        texto = "Registra tu carro o moto y cada mañana sabrás si puede salir y " +
            "qué placas tienen restricción en tu ciudad.",
        ilustracion = { EscenaPicoYPlaca() }
    ),
    PaginaOnboarding(
        etiqueta = "Evidencias",
        titulo = "Prueba de cada clase",
        texto = "Al terminar una clase tomas una foto con tu alumno. Queda guardada " +
            "en tu Google Drive como evidencia de que la clase se dictó.",
        ilustracion = { EscenaEvidencias() }
    ),
    PaginaOnboarding(
        etiqueta = "Alumnos",
        titulo = "Tus alumnos, a la mano",
        texto = "Su paquete de clases, lo que han pagado, su historial y su " +
            "contacto, todo en una sola ficha.",
        ilustracion = { EscenaAlumnos() }
    ),
    PaginaOnboarding(
        etiqueta = "Pagos",
        titulo = "Cuánto llevas cobrado",
        texto = "Anota cada pago y mira cuánto has recibido en el mes y quién " +
            "todavía te debe.",
        ilustracion = { EscenaPagos() }
    ),
    PaginaOnboarding(
        etiqueta = "Reservas",
        titulo = "Ellos apartan, tú apruebas",
        texto = "Comparte tu enlace: tus alumnos ven tus horarios libres y piden " +
            "su clase sin instalar nada.",
        ilustracion = { EscenaReservas() }
    ),
    PaginaOnboarding(
        etiqueta = "Tu perfil",
        titulo = "Hazla tuya",
        texto = "Elige un avatar o tómate una selfie: le quitamos el fondo y la " +
            "ponemos en tu color.",
        ilustracion = { EscenaPerfil() }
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Pantalla ancha y baja (tablet o celular acostado, computador): el
        // dibujo a la izquierda y el texto a la derecha, para que quepa todo.
        if (maxWidth >= 600.dp && maxHeight < 480.dp) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dibujo(pagina, Modifier.widthIn(max = 360.dp).weight(1f, fill = false))
                Textos(pagina, Alignment.Start, TextAlign.Start, Modifier.widthIn(max = 420.dp).weight(1f, fill = false))
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Dibujo(pagina, Modifier.widthIn(max = 360.dp))
                Spacer(Modifier.height(32.dp))
                Textos(pagina, Alignment.CenterHorizontally, TextAlign.Center)
            }
        }
    }
}

/** Dibujo de alto fijo: así queda en el mismo sitio en todas las páginas. */
@Composable
private fun Dibujo(pagina: PaginaOnboarding, modifier: Modifier) {
    Box(modifier.fillMaxWidth().height(260.dp)) { pagina.ilustracion() }
}

/** Etiqueta, título y texto de mínimo 2 líneas, para que nada salte al deslizar. */
@Composable
private fun Textos(
    pagina: PaginaOnboarding,
    alineacion: Alignment.Horizontal,
    alineacionTexto: TextAlign,
    modifier: Modifier = Modifier
) {
    Column(modifier, horizontalAlignment = alineacion) {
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
            textAlign = alineacionTexto
        )
        Spacer(Modifier.height(12.dp))
        Text(
            pagina.texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = alineacionTexto,
            minLines = 2,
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
