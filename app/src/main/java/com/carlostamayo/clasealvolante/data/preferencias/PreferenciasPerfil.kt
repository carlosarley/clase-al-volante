package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Qué se muestra en el círculo del perfil. */
enum class TipoFotoPerfil { INICIAL, AVATAR, FOTO }

/**
 * La foto de perfil elegida. Todo va sobre un círculo de [color] (índice de la
 * paleta de la UI): la inicial, un avatar ilustrado o la foto sin fondo.
 */
data class FotoPerfil(
    val tipo: TipoFotoPerfil = TipoFotoPerfil.INICIAL,
    /** Nombre del avatar ilustrado, si [tipo] es AVATAR. */
    val avatar: String? = null,
    val color: Int = 0,
    /** La foto quedó con su fondo (no se pudo recortar): se le pone el color encima. */
    val fotoConFondo: Boolean = false,
    /** Cambia con cada foto nueva, para que la UI vuelva a leer el archivo. */
    val version: Long = 0
)

/**
 * Foto de perfil del instructor, guardada solo en este celular: las
 * preferencias en SharedPreferences y la foto ya recortada en [archivoFoto].
 */
class PreferenciasPerfil(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    /** La foto procesada (PNG cuadrado, con transparencia si se quitó el fondo). */
    val archivoFoto: File = File(context.applicationContext.filesDir, "perfil/foto.png")

    private val _foto = MutableStateFlow(leer())
    val foto: StateFlow<FotoPerfil> = _foto

    fun usarInicial() = guardar(_foto.value.copy(tipo = TipoFotoPerfil.INICIAL))

    fun elegirAvatar(nombre: String) =
        guardar(_foto.value.copy(tipo = TipoFotoPerfil.AVATAR, avatar = nombre))

    fun elegirColor(indice: Int) = guardar(_foto.value.copy(color = indice))

    /** Llamar después de escribir [archivoFoto]. */
    fun fotoGuardada(conFondo: Boolean) = guardar(
        _foto.value.copy(
            tipo = TipoFotoPerfil.FOTO,
            fotoConFondo = conFondo,
            version = System.currentTimeMillis()
        )
    )

    private fun guardar(nueva: FotoPerfil) {
        prefs.edit {
            putString(KEY_TIPO, nueva.tipo.name)
            putString(KEY_AVATAR, nueva.avatar)
            putInt(KEY_COLOR, nueva.color)
            putBoolean(KEY_CON_FONDO, nueva.fotoConFondo)
            putLong(KEY_VERSION, nueva.version)
        }
        _foto.value = nueva
    }

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _foto.value = leer()
    }

    private fun leer() = FotoPerfil(
        tipo = runCatching { TipoFotoPerfil.valueOf(prefs.getString(KEY_TIPO, null)!!) }
            .getOrDefault(TipoFotoPerfil.INICIAL)
            // La foto vive solo en el celular donde se tomó: en uno nuevo (o
            // tras reinstalar) no está y se muestra la inicial.
            .let { if (it == TipoFotoPerfil.FOTO && !archivoFoto.exists()) TipoFotoPerfil.INICIAL else it },
        avatar = prefs.getString(KEY_AVATAR, null),
        color = prefs.getInt(KEY_COLOR, 0),
        fotoConFondo = prefs.getBoolean(KEY_CON_FONDO, false),
        version = prefs.getLong(KEY_VERSION, 0)
    )

    private companion object {
        const val ARCHIVO = "preferencias_perfil"
        const val KEY_TIPO = "tipo"
        const val KEY_AVATAR = "avatar"
        const val KEY_COLOR = "color"
        const val KEY_CON_FONDO = "con_fondo"
        const val KEY_VERSION = "version"
    }
}
