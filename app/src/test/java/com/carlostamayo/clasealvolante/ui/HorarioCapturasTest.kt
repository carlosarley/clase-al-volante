package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.ui.horario.DiaCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h400dp-xxhdpi")
class HorarioCapturasTest {

    /** Cada franja con su lápiz para cambiarla y su papelera para quitarla. */
    @Test
    fun dia_con_franjas() = capturar("horario_dia") {
        Box(Modifier.padding(16.dp)) {
            DiaCard(
                dia = DayOfWeek.TUESDAY,
                franjas = listOf(FranjaHoraria.de(6, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30)),
                minutosPorClase = 45,
                onAgregar = {}, onEliminar = {}, onCopiar = {}, onEditar = {}
            )
        }
    }
}
