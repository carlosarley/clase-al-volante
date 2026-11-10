package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import com.carlostamayo.clasealvolante.ui.paywall.InicioCuenta
import com.carlostamayo.clasealvolante.ui.paywall.SeccionPaquetes
import com.carlostamayo.clasealvolante.ui.paywall.SeccionReferidos
import com.carlostamayo.clasealvolante.data.repository.EstadoReferidos
import com.carlostamayo.clasealvolante.data.repository.ResultadoCodigo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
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

    @Test
    @Config(qualifiers = "w340dp-h1100dp-xxhdpi")
    fun referidos() = capturar("cuenta_referidos") {
        val dia = 24L * 60 * 60 * 1000
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SeccionReferidos(
                estado = EstadoReferidos(
                    codigo = "CARLOS",
                    amigos = 3,
                    sinPublicidadHasta = 10 * dia,
                    puedeUsarCodigo = true
                ),
                onCompartir = {}, onCopiar = {}, onReintentar = {},
                usarCodigo = { ResultadoCodigo.LISTO },
                ahora = 0L
            )
        }
    }

    @Test
    @Config(qualifiers = "w340dp-h700dp-xxhdpi")
    fun paquetes() = capturar("cuenta_paquetes") {
        Box(Modifier.padding(16.dp)) {
            SeccionPaquetes(guardados = listOf(6, 12, 20), guardar = { true })
        }
    }
}
