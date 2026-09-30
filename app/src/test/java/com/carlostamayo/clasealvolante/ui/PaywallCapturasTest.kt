package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.ui.paywall.PaywallContenido
import com.carlostamayo.clasealvolante.ui.paywall.PlanVista
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h2300dp-xxhdpi")
class PaywallCapturasTest {

    private val planes = listOf(
        PlanVista(LicenseState.Plan.ANUAL, "Anual", "$ 99.900", "al año", true, "Mejor precio", "Incluye 7 días gratis", "Suscribirme al plan anual"),
        PlanVista(LicenseState.Plan.MENSUAL, "Mensual", "$ 12.900", "al mes", false, null, null, "Suscribirme al plan mensual"),
        PlanVista(LicenseState.Plan.UNICO, "Un solo mes", "$ 14.900", "pago único", false, "Sin renovación", null, "Pagar 1 mes")
    )

    @Test
    fun con_planes() = capturar("paywall_planes") {
        PaywallContenido(planes, null, false, {}, {}, {}, {}, {}, {})
    }

    @Test
    fun sin_planes() = capturar("paywall_sin_planes") {
        PaywallContenido(null, null, true, {}, {}, {}, {}, {}, {})
    }
}
