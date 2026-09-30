package com.carlostamayo.clasealvolante.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/*
 * Íconos de las pestañas principales, dibujados para la app: trazo grueso con
 * puntas y esquinas redondeadas (sin picos, ni siquiera en el techo de la
 * casa). Cada uno tiene versión de línea (pestaña inactiva) y rellena (activa).
 * Se dibujan en negro y el Icon() los tiñe con el color que toque.
 *
 * La versión rellena es: relleno con huecos (puerta, faros...) + el mismo
 * contorno en trazo, para que mida igual que la de línea.
 */

private const val TRAZO = 1.9f

private fun icono(nombre: String, dibujo: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply(dibujo).build()

private fun ImageVector.Builder.linea(d: String) {
    addPath(
        addPathNodes(d),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = TRAZO,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}

/** Relleno par-impar: los subtrazos de adentro quedan como huecos. */
private fun ImageVector.Builder.relleno(d: String) {
    addPath(addPathNodes(d), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
}

/** Forma rellena y con contorno, sin huecos. */
private fun ImageVector.Builder.solido(d: String) {
    relleno(d)
    linea(d)
}

private fun circulo(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

// --- Inicio: casa de techo redondeado ---------------------------------------
private const val CASA =
    "M4 10.4c0-.6.3-1.2.8-1.6l6-4.8c.7-.6 1.7-.6 2.4 0l6 4.8c.5.4.8 1 .8 1.6V18a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z"

// --- Calendario --------------------------------------------------------------
private const val HOJA = "M4 8a3 3 0 0 1 3-3h10a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3z"
private const val ARGOLLAS = "M8.5 3v3.5M15.5 3v3.5"

// --- Alumnos: dos personas ---------------------------------------------------
private const val CUERPO_1 = "M3.5 19.5v-.5a4.5 4.5 0 0 1 4.5-4.5h2a4.5 4.5 0 0 1 4.5 4.5v.5z"
private const val CUERPO_2 = "M17 14.5a3.8 3.8 0 0 1 3.5 3.8v1.2"

// --- Vehículos: carro de frente ----------------------------------------------
private const val CABINA = "M6 11l1.3-3.9A2 2 0 0 1 9.2 5.7h5.6a2 2 0 0 1 1.9 1.4L18 11"
private const val CARROCERIA = "M4 13a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v3a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1z"
private const val RUEDAS = "M7 17v1.5M17 17v1.5"

// --- Pagos: billetera --------------------------------------------------------
private const val BILLETERA =
    "M4 8a2.5 2.5 0 0 1 2.5-2.5h11A2.5 2.5 0 0 1 20 8v9a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17z"

object IconosPestanas {

    val Inicio = icono("Inicio") {
        linea(CASA)
        linea("M9.5 20v-4a1.5 1.5 0 0 1 1.5-1.5h2a1.5 1.5 0 0 1 1.5 1.5v4")
    }
    val InicioActivo = icono("InicioActivo") {
        relleno(CASA + "M10.3 20v-3.3a1.3 1.3 0 0 1 1.3-1.3h.8a1.3 1.3 0 0 1 1.3 1.3V20z")
        linea(CASA)
    }

    val Calendario = icono("Calendario") {
        linea(HOJA)
        linea("M4 10h16")
        linea(ARGOLLAS)
        linea("M8.5 14.5h.01M12 14.5h.01M15.5 14.5h.01")
    }
    val CalendarioActivo = icono("CalendarioActivo") {
        relleno(HOJA + circulo(8.5f, 14.5f, 1.2f) + circulo(12f, 14.5f, 1.2f) + circulo(15.5f, 14.5f, 1.2f))
        linea(HOJA)
        linea(ARGOLLAS)
    }

    val Alumnos = icono("Alumnos") {
        linea(circulo(9f, 8f, 3f))
        linea(CUERPO_1)
        linea("M15.2 5.3a2.7 2.7 0 0 1 0 5.4")
        linea(CUERPO_2)
    }
    val AlumnosActivo = icono("AlumnosActivo") {
        solido(circulo(9f, 8f, 3f))
        solido(CUERPO_1)
        solido(circulo(15.8f, 8.2f, 2.3f))
        solido("M17 14.5a3.8 3.8 0 0 1 3.5 3.8v1.2h-2.8z")
    }

    val Vehiculos = icono("Vehiculos") {
        linea(CABINA)
        linea(CARROCERIA)
        linea(RUEDAS)
        linea("M7.5 14h.01M16.5 14h.01")
    }
    val VehiculosActivo = icono("VehiculosActivo") {
        solido("${CABINA}z")
        relleno(CARROCERIA + circulo(7.5f, 14f, 1.2f) + circulo(16.5f, 14f, 1.2f))
        linea(CARROCERIA)
        linea(RUEDAS)
    }

    val Pagos = icono("Pagos") {
        linea(BILLETERA)
        linea("M20 10.5h-3.5a2 2 0 0 0 0 4H20")
        linea("M16.6 12.5h.01")
    }
    val PagosActivo = icono("PagosActivo") {
        relleno(BILLETERA + circulo(16.6f, 12.5f, 1.3f))
        linea(BILLETERA)
    }

    val Cuenta = icono("Cuenta") {
        linea(circulo(12f, 8.5f, 3.5f))
        linea(HOMBROS)
    }
    val CuentaActivo = icono("CuentaActivo") {
        solido(circulo(12f, 8.5f, 3.5f))
        solido("${HOMBROS}z")
    }
}

// --- Cuenta: persona ---------------------------------------------------------
private const val HOMBROS = "M5 19.5a7 7 0 0 1 14 0"
