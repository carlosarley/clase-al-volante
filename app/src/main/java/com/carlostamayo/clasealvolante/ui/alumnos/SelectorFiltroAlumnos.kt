package com.carlostamayo.clasealvolante.ui.alumnos

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula

/** Filtro de la lista de alumnos (Todos / Carro / Moto / Terminados) en cápsula. */
@Composable
internal fun SelectorFiltroAlumnos(
    filtro: FiltroTipo,
    onFiltro: (FiltroTipo) -> Unit,
    modifier: Modifier = Modifier
) {
    SelectorCapsula(
        opciones = FiltroTipo.entries,
        elegida = filtro,
        onElegir = onFiltro,
        texto = { it.titulo },
        modifier = modifier,
        icono = { it.icono() }
    )
}

private fun FiltroTipo.icono() = when (this) {
    FiltroTipo.TODOS -> Icons.Rounded.People
    FiltroTipo.CARRO -> Icons.Rounded.DirectionsCar
    FiltroTipo.MOTO -> Icons.Rounded.TwoWheeler
    FiltroTipo.TERMINADOS -> Icons.Rounded.CheckCircle
}
