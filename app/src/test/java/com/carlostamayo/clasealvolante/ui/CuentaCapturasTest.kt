package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import com.carlostamayo.clasealvolante.ui.paywall.InicioCuenta
import com.carlostamayo.clasealvolante.ui.perfil.ContenidoEditorFoto
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h1300dp-xxhdpi")
class CuentaCapturasTest {

    @Test
    fun con_avatar() = capturar("cuenta_con_avatar") {
        Box(Modifier.padding(16.dp)) {
            InicioCuenta(
                nombre = "Carlos Tamayo",
                correo = "instructor@ejemplo.com",
                estadoLicencia = "Licencia activa · sin publicidad",
                sinPublicidad = true,
                carros = 1,
                motos = 0,
                onAbrir = {}, onIrAVehiculos = {}, onIrAComoUsar = {}, onVerBienvenida = {},
                foto = FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "instructor_3", color = 3)
            )
        }
    }

    @Test
    fun editor_foto() = capturar("editor_foto_perfil") {
        ContenidoEditorFoto(
            foto = FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "instructora_1", color = 0),
            inicial = "Carlos",
            archivoFoto = null,
            procesando = false,
            onTomarSelfie = {}, onSubirFoto = {}, onInicial = {}, onAvatar = {}, onColor = {},
            mostrarExclusivos = true,
            hayCambios = true
        )
    }

    @Test
    fun inicio() = capturar("cuenta_inicio") {
        Box(Modifier.padding(16.dp)) {
            InicioCuenta(
                nombre = "Carlos Tamayo",
                correo = "instructor@ejemplo.com",
                estadoLicencia = "Con publicidad · toca para quitarla",
                sinPublicidad = false,
                carros = 2,
                motos = 1,
                onAbrir = {}, onIrAVehiculos = {}, onIrAComoUsar = {}, onVerBienvenida = {}
            )
        }
    }
}
