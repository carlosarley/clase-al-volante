package com.carlostamayo.clasealvolante.ui.recorrido

import androidx.annotation.DrawableRes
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
import com.carlostamayo.clasealvolante.R

/**
 * Un paso del recorrido guiado. Si [objetivo] es null (o ese elemento no está
 * en pantalla) la tarjeta sale centrada, sin resaltar nada.
 */
data class PasoRecorrido(
    val titulo: String,
    val texto: String,
    val objetivo: String? = null,
    /** Mascota que sale arriba de la tarjeta (en los pasos de presentación). */
    @DrawableRes val ilustracion: Int? = null
)

/**
 * Estado del recorrido: en qué paso va y dónde está cada elemento marcado con
 * [objetivoRecorrido]. [onTerminado] se llama al saltarlo o al terminarlo.
 * Uno solo sirve para todas las pestañas: [iniciar] con otros pasos cambia de
 * recorrido sin perder las posiciones ya registradas.
 */
@Stable
class EstadoRecorrido(
    pasos: List<PasoRecorrido>,
    private var onTerminado: () -> Unit = {}
) {
    /** Pasos del recorrido que se está mostrando (o el último que se mostró). */
    var pasos by mutableStateOf(pasos)
        private set

    /** Posición en la ventana de cada elemento marcado que está en pantalla. */
    internal val objetivos = mutableStateMapOf<String, Rect>()

    /** Paso que se está mostrando, o null si el recorrido no está activo. */
    var indice by mutableStateOf<Int?>(null)
        private set

    val activo: Boolean get() = indice != null

    fun iniciar() {
        if (pasos.isNotEmpty()) indice = 0
    }

    /** Arranca otro recorrido (el de una pestaña), si no hay uno en curso. */
    fun iniciar(nuevos: List<PasoRecorrido>, alTerminar: () -> Unit) {
        if (activo) return
        pasos = nuevos
        onTerminado = alTerminar
        iniciar()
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

/** Elementos que señalan los recorridos. */
object ObjetivoRecorrido {
    const val CLASE_DESTACADA = "clase_destacada"
    const val PENDIENTES = "pendientes"
    const val SINCRONIZAR = "sincronizar"
    const val PICO_Y_PLACA = "pico_y_placa"

    const val CALENDARIO_VISTA = "calendario_vista"
    const val CALENDARIO_DIA = "calendario_dia"
    const val CALENDARIO_AGENDAR = "calendario_agendar"

    const val ALUMNOS_FILTRO = "alumnos_filtro"
    const val ALUMNOS_BUSCAR = "alumnos_buscar"
    const val ALUMNOS_AGREGAR = "alumnos_agregar"

    const val PAGOS_MES = "pagos_mes"
    const val PAGOS_RESUMEN = "pagos_resumen"
    const val PAGOS_REGISTRAR = "pagos_registrar"

    const val CUENTA_PERFIL = "cuenta_perfil"
    const val CUENTA_VEHICULOS = "cuenta_vehiculos"
    const val CUENTA_AJUSTES = "cuenta_ajustes"

    /** Pestaña de la barra de abajo; [ruta] es la misma de la navegación. */
    fun pestana(ruta: String) = "pestana_$ruta"
}

/*
 * Textos cortos, una idea por paso. Los nombres de las pestañas llevan
 * mayúscula en el título del paso, no en la mitad de una frase.
 */

/** El recorrido que se muestra la primera vez que se entra a Inicio. */
val pasosRecorridoInicio = listOf(
    PasoRecorrido(
        titulo = "Ahora, dónde está cada cosa",
        texto = "Un repaso rápido. Puedes repetirlo desde tu cuenta.",
        ilustracion = R.drawable.ilus_inicio
    ),
    PasoRecorrido(
        titulo = "Tu próxima clase",
        texto = "Llama al alumno, abre el mapa y toma la evidencia.",
        objetivo = ObjetivoRecorrido.CLASE_DESTACADA
    ),
    PasoRecorrido(
        titulo = "Lo que falta por atender",
        texto = "Reservas, inscripciones y clases sin evidencia: la foto que " +
            "prueba que dictaste la clase.",
        objetivo = ObjetivoRecorrido.PENDIENTES
    ),
    PasoRecorrido(
        titulo = "Pico y placa de hoy",
        texto = "Si hoy puedes sacar tu vehículo.",
        objetivo = ObjetivoRecorrido.PICO_Y_PLACA
    ),
    PasoRecorrido(
        titulo = "Calendario",
        texto = "Agenda, mueve o cancela tus clases.",
        objetivo = ObjetivoRecorrido.pestana("calendario")
    ),
    PasoRecorrido(
        titulo = "Alumnos",
        texto = "Inscríbelos y mira su paquete, pagos e historial.",
        objetivo = ObjetivoRecorrido.pestana("alumnos")
    ),
    PasoRecorrido(
        titulo = "Pagos",
        texto = "Lo que te pagan y el total de cada mes.",
        objetivo = ObjetivoRecorrido.pestana("pagos")
    ),
    PasoRecorrido(
        titulo = "Sincronizar",
        texto = "Todo se guarda solo en la nube. Toca aquí si quieres forzarlo.",
        objetivo = ObjetivoRecorrido.SINCRONIZAR
    ),
    PasoRecorrido(
        titulo = "Cuenta",
        texto = "Tu perfil, tus vehículos, tu horario y los mensajes para tus alumnos.",
        objetivo = ObjetivoRecorrido.pestana("cuenta")
    )
)

/** La primera vez que se entra a Calendario. */
val pasosRecorridoCalendario = listOf(
    PasoRecorrido(
        titulo = "Tu calendario",
        texto = "Todas tus clases en un lugar.",
        ilustracion = R.drawable.ilus_calendario
    ),
    PasoRecorrido(
        titulo = "Mes o semana",
        texto = "En la semana ves tus horas libres.",
        objetivo = ObjetivoRecorrido.CALENDARIO_VISTA
    ),
    PasoRecorrido(
        titulo = "El día elegido",
        texto = "Sus clases. También bloqueas el día o congelas horas.",
        objetivo = ObjetivoRecorrido.CALENDARIO_DIA
    ),
    PasoRecorrido(
        titulo = "Agendar una clase",
        texto = "Alumno, vehículo y hora. Te avisa si hay pico y placa.",
        objetivo = ObjetivoRecorrido.CALENDARIO_AGENDAR
    )
)

/** La primera vez que se entra a Alumnos. */
val pasosRecorridoAlumnos = listOf(
    PasoRecorrido(
        titulo = "Tus alumnos",
        texto = "Paquete, pagos e historial de cada uno.",
        ilustracion = R.drawable.ilus_alumnos
    ),
    PasoRecorrido(
        titulo = "Filtra",
        texto = "Carro, moto o terminados.",
        objetivo = ObjetivoRecorrido.ALUMNOS_FILTRO
    ),
    PasoRecorrido(
        titulo = "Busca",
        texto = "Por nombre, teléfono, profesión o categoría.",
        objetivo = ObjetivoRecorrido.ALUMNOS_BUSCAR
    ),
    PasoRecorrido(
        titulo = "Agrega alumnos",
        texto = "Inscríbelos tú o compárteles tu enlace.",
        objetivo = ObjetivoRecorrido.ALUMNOS_AGREGAR
    )
)

/** La primera vez que se entra a Pagos. */
val pasosRecorridoPagos = listOf(
    PasoRecorrido(
        titulo = "Tus pagos",
        texto = "Lo que cobras, mes a mes.",
        ilustracion = R.drawable.ilus_pagos
    ),
    PasoRecorrido(
        titulo = "Cambia de mes",
        texto = "Mira los meses anteriores.",
        objetivo = ObjetivoRecorrido.PAGOS_MES
    ),
    PasoRecorrido(
        titulo = "Total del mes",
        texto = "Lo recibido frente al mes pasado.",
        objetivo = ObjetivoRecorrido.PAGOS_RESUMEN
    ),
    PasoRecorrido(
        titulo = "Registra un pago",
        texto = "Alumno, valor y forma de pago. Abajo, quién te debe.",
        objetivo = ObjetivoRecorrido.PAGOS_REGISTRAR
    )
)

/** La primera vez que se entra a Cuenta. */
val pasosRecorridoCuenta = listOf(
    PasoRecorrido(
        titulo = "Tu cuenta",
        texto = "Ajusta la app a tu manera de trabajar.",
        ilustracion = R.drawable.ilus_cuenta
    ),
    PasoRecorrido(
        titulo = "Tu perfil",
        texto = "Elige un avatar o tómate una selfie.",
        objetivo = ObjetivoRecorrido.CUENTA_PERFIL
    ),
    PasoRecorrido(
        titulo = "Tus vehículos",
        texto = "Tu carro o moto, para el pico y placa.",
        objetivo = ObjetivoRecorrido.CUENTA_VEHICULOS
    ),
    PasoRecorrido(
        titulo = "Ajustes",
        texto = "Horario, recordatorios, mensajes y respaldo.",
        objetivo = ObjetivoRecorrido.CUENTA_AJUSTES
    )
)

/** Recorrido de cada pestaña, por su ruta en la navegación. */
val recorridosPorPestana: Map<String, List<PasoRecorrido>> = mapOf(
    "calendario" to pasosRecorridoCalendario,
    "alumnos" to pasosRecorridoAlumnos,
    "pagos" to pasosRecorridoPagos,
    "cuenta" to pasosRecorridoCuenta
)
