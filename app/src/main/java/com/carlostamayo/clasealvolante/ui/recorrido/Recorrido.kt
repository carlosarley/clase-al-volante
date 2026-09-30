package com.carlostamayo.clasealvolante.ui.recorrido

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Un paso del recorrido guiado. Si [objetivo] es null (o ese elemento no está
 * en pantalla) la tarjeta sale centrada, sin resaltar nada.
 */
data class PasoRecorrido(
    val titulo: String,
    val texto: String,
    val objetivo: String? = null
)

/**
 * Estado del recorrido: en qué paso va y dónde está cada elemento marcado con
 * [objetivoRecorrido]. [onTerminado] se llama al saltarlo o al terminarlo.
 */
@Stable
class EstadoRecorrido(
    val pasos: List<PasoRecorrido>,
    private val onTerminado: () -> Unit = {}
) {
    /** Posición en la ventana de cada elemento marcado que está en pantalla. */
    internal val objetivos = mutableStateMapOf<String, Rect>()

    /** Paso que se está mostrando, o null si el recorrido no está activo. */
    var indice by mutableStateOf<Int?>(null)
        private set

    val activo: Boolean get() = indice != null

    fun iniciar() {
        if (pasos.isNotEmpty()) indice = 0
    }

    fun siguiente() {
        val i = indice ?: return
        if (i + 1 < pasos.size) indice = i + 1 else terminar()
    }

    fun anterior() {
        val i = indice ?: return
        if (i > 0) indice = i - 1
    }

    fun terminar() {
        if (indice == null) return
        indice = null
        onTerminado()
    }
}

/** Recorrido activo; null en pantallas sueltas (capturas, previews). */
val LocalRecorrido = staticCompositionLocalOf<EstadoRecorrido?> { null }

/** Marca este elemento para que el paso con ese [id] lo resalte. */
fun Modifier.objetivoRecorrido(id: String): Modifier = composed {
    val estado = LocalRecorrido.current ?: return@composed Modifier
    DisposableEffect(estado, id) {
        onDispose { estado.objetivos.remove(id) }
    }
    Modifier.onGloballyPositioned { coordenadas ->
        val limites = coordenadas.boundsInWindow()
        if (estado.objetivos[id] != limites) estado.objetivos[id] = limites
    }
}

/** Elementos que señala el recorrido de Inicio. */
object ObjetivoRecorrido {
    const val CLASE_DESTACADA = "clase_destacada"
    const val PENDIENTES = "pendientes"
    const val SINCRONIZAR = "sincronizar"
    const val PICO_Y_PLACA = "pico_y_placa"

    /** Pestaña de la barra de abajo; [ruta] es la misma de la navegación. */
    fun pestana(ruta: String) = "pestana_$ruta"
}

/** El recorrido que se muestra la primera vez que se entra a Inicio. */
val pasosRecorridoInicio = listOf(
    PasoRecorrido(
        titulo = "Ahora, dónde está cada cosa",
        texto = "Un repaso rápido por la pantalla de Inicio. Si prefieres, " +
            "sáltalo: lo puedes repetir desde Cuenta → Ver de nuevo la bienvenida."
    ),
    PasoRecorrido(
        titulo = "Tu próxima clase",
        texto = "Aquí sale la clase en curso o la siguiente. Desde la tarjeta " +
            "llamas o escribes al alumno, abres el mapa y, al terminar, tomas " +
            "la foto de evidencia.",
        objetivo = ObjetivoRecorrido.CLASE_DESTACADA
    ),
    PasoRecorrido(
        titulo = "Lo que falta por atender",
        texto = "Reservas por aprobar, inscripciones nuevas y clases sin foto. " +
            "Toca cualquiera para ir directo.",
        objetivo = ObjetivoRecorrido.PENDIENTES
    ),
    PasoRecorrido(
        titulo = "Pico y Placa de hoy",
        texto = "Qué placas no salen hoy y si alguno de tus vehículos cae. Si aún " +
            "no tienes vehículos, toca aquí para agregar tu carro o moto.",
        objetivo = ObjetivoRecorrido.PICO_Y_PLACA
    ),
    PasoRecorrido(
        titulo = "Calendario",
        texto = "Agenda, mueve o cancela clases. Te avisa si ese día el " +
            "vehículo tiene Pico y Placa.",
        objetivo = ObjetivoRecorrido.pestana("calendario")
    ),
    PasoRecorrido(
        titulo = "Alumnos",
        texto = "Inscribe alumnos o compárteles el enlace para que se inscriban " +
            "solos. En cada uno ves su paquete, pagos e historial.",
        objetivo = ObjetivoRecorrido.pestana("alumnos")
    ),
    PasoRecorrido(
        titulo = "Pagos",
        texto = "Anota lo que te pagan y mira el total de cada mes.",
        objetivo = ObjetivoRecorrido.pestana("pagos")
    ),
    PasoRecorrido(
        titulo = "Sincronizar",
        texto = "Todo se guarda solo en la nube y las fotos en tu Google Drive. " +
            "Si quieres forzarlo, toca aquí.",
        objetivo = ObjetivoRecorrido.SINCRONIZAR
    ),
    PasoRecorrido(
        titulo = "Cuenta",
        texto = "Tu foto de perfil (avatar o selfie), tus carros y motos, tu " +
            "horario de atención y los mensajes para tus alumnos. Aquí también " +
            "puedes repetir este recorrido.",
        objetivo = ObjetivoRecorrido.pestana("cuenta")
    )
)
