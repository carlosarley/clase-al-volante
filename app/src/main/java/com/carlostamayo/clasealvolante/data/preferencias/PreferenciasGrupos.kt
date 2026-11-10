package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.carlostamayo.clasealvolante.domain.avisos.EnlacesGrupos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Enlaces de los grupos de WhatsApp del instructor. Cada instructor pega los
 * suyos en Cuenta → Mensajes; nunca van escritos en el código.
 */
class PreferenciasGrupos(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _enlaces = MutableStateFlow(leer())
    val enlaces: StateFlow<EnlacesGrupos> = _enlaces

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _enlaces.value = leer()
    }

    private fun leer() = EnlacesGrupos(
        carro = prefs.getString(KEY_CARRO, "").orEmpty(),
        moto = prefs.getString(KEY_MOTO, "").orEmpty(),
        general = prefs.getString(KEY_GENERAL, "").orEmpty()
    )

    /** Guarda enlaces ya limpios (ver `GruposAlumnos.limpiarEnlace`). */
    fun guardar(enlaces: EnlacesGrupos) {
        prefs.edit {
            putString(KEY_CARRO, enlaces.carro)
            putString(KEY_MOTO, enlaces.moto)
            putString(KEY_GENERAL, enlaces.general)
        }
        _enlaces.value = enlaces
    }

    private companion object {
        const val ARCHIVO = "preferencias_grupos"
        const val KEY_CARRO = "grupo_carro"
        const val KEY_MOTO = "grupo_moto"
        const val KEY_GENERAL = "grupo_general"
    }
}
