package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.ui.vehiculos.VehiculosContenido
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h720dp-xxhdpi")
class VehiculosCapturasTest {

    private val vehiculos = listOf(
        VehiculoEntity(id = 1, tipo = TipoVehiculo.CARRO, placa = "ABC123"),
        VehiculoEntity(id = 2, tipo = TipoVehiculo.CARRO, placa = "JKL480"),
        VehiculoEntity(id = 3, tipo = TipoVehiculo.MOTO, placa = "XYZ12F")
    )

    @Test
    fun carro() = capturar("vehiculos_carro") {
        VehiculosContenido(TipoVehiculo.CARRO, vehiculos, {}, {}, {})
    }

    @Test
    fun moto() = capturar("vehiculos_moto") {
        VehiculosContenido(TipoVehiculo.MOTO, vehiculos, {}, {}, {})
    }

    @Test
    fun moto_vacia() = capturar("vehiculos_moto_vacia") {
        VehiculosContenido(TipoVehiculo.MOTO, vehiculos.filter { it.tipo == TipoVehiculo.CARRO }, {}, {}, {})
    }
}
