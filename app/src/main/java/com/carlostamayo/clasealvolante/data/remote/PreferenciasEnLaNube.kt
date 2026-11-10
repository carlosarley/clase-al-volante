package com.carlostamayo.clasealvolante.data.remote

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.carlostamayo.clasealvolante.domain.cuenta.RespaldoPreferencias
import com.carlostamayo.clasealvolante.domain.cuenta.RespaldoPreferencias.Accion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

private const val TAG = "PreferenciasEnLaNube"

/**
 * Respalda en Firestore las preferencias que el instructor configura en Mi
 * cuenta (mensajes, enlaces de grupos y de reseña, redes, notificaciones,
 * Pico y Placa, apps preferidas, tema, foto de perfil y recorrido visto). Así
 * siguen ahí al reinstalar la app, pasar entre la versión de Android Studio y
 * la de Play, o iniciar sesión en otro celular.
 *
 * Va en el campo `preferencias` del documento privado `configuraciones/{uid}`
 * (el horario y los días congelados van aparte, en [AgendaEnLaNube]). Cada
 * cambio dispara [alCambiar]; el SyncWorker además compara y baja la copia de
 * la nube cuando es la que cambió ([RespaldoPreferencias.decidir]).
 */
class PreferenciasEnLaNube(
    context: Context,
    private val firestore: FirebaseFirestore?,
    /** Se llama después de bajar la copia de la nube, para releerla. */
    private val alBajar: () -> Unit
) {

    private val estado: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO_ESTADO, Context.MODE_PRIVATE)

    private val archivos: Map<String, SharedPreferences> = ARCHIVOS.associateWith {
        context.applicationContext.getSharedPreferences(it, Context.MODE_PRIVATE)
    }

    private val candado = Mutex()

    /** Se llama cada vez que cambia algo de los archivos respaldados. */
    var alCambiar: (() -> Unit)? = null

    // SharedPreferences guarda el oyente con referencia débil: hay que
    // tenerlo en un campo para que no se lo lleve el recolector.
    private val oyente = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        alCambiar?.invoke()
    }

    init {
        archivos.values.forEach { it.registerOnSharedPreferenceChangeListener(oyente) }
    }

    /**
     * Sube lo del teléfono o baja lo de la nube, según cuál cambió. Devuelve
     * true si cambió lo del teléfono.
     */
    suspend fun sincronizar(): Boolean = candado.withLock {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous }?.uid
            ?: return false
        runCatching {
            val guardado = fs.collection(COLECCION).document(uid).get().await().get(CAMPO) as? Map<*, *>
            val remotos = RespaldoPreferencias.decodificar(guardado?.get(CAMPO_ARCHIVOS))
                ?.filterKeys { it in ARCHIVOS }
            val actuales = leerLocales()
            val huellaActual = RespaldoPreferencias.huella(actuales)
            val dueno = estado.getString(KEY_DUENO, null)
            when (
                RespaldoPreferencias.decidir(
                    huellaActual = huellaActual,
                    huellaSincronizada = estado.getString(KEY_HUELLA, null),
                    huellaRemota = remotos?.let { RespaldoPreferencias.huella(it) },
                    mismaCuenta = dueno == null || dueno == uid
                )
            ) {
                Accion.SUBIR -> {
                    subir(fs, uid, actuales)
                    anotar(uid, huellaActual)
                    false
                }
                Accion.BAJAR -> {
                    aplicar(remotos.orEmpty())
                    anotar(uid, RespaldoPreferencias.huella(leerLocales()))
                    alBajar()
                    true
                }
                Accion.MARCAR -> {
                    anotar(uid, huellaActual)
                    false
                }
                Accion.NADA -> false
            }
        }.onFailure { Log.w(TAG, "No se pudieron sincronizar las preferencias: ${it.message}") }
            .getOrDefault(false)
    }

    private fun leerLocales(): Map<String, Map<String, *>> =
        archivos.mapValues { (_, prefs) -> prefs.all }

    private suspend fun subir(fs: FirebaseFirestore, uid: String, actuales: Map<String, Map<String, *>>) {
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO to mapOf(
                "version" to VERSION,
                "actualizadoEn" to System.currentTimeMillis(),
                CAMPO_ARCHIVOS to RespaldoPreferencias.codificar(actuales)
            ),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        // mergeFields y no merge: el campo se reemplaza entero, para que lo
        // que se borró en el teléfono también se borre en la nube. Los demás
        // campos del documento (agenda, términos…) no se tocan.
        fs.collection(COLECCION).document(uid)
            .set(datos, SetOptions.mergeFields("ownerId", CAMPO, "updatedAt")).await()
    }

    /** Deja cada archivo exactamente como está en la nube. */
    private fun aplicar(remotos: Map<String, Map<String, Any>>) {
        archivos.forEach { (archivo, prefs) ->
            val editor = prefs.edit().clear()
            remotos[archivo].orEmpty().forEach { (clave, valor) ->
                when (valor) {
                    is String -> editor.putString(clave, valor)
                    is Boolean -> editor.putBoolean(clave, valor)
                    is Int -> editor.putInt(clave, valor)
                    is Long -> editor.putLong(clave, valor)
                    is Float -> editor.putFloat(clave, valor)
                    is Set<*> -> editor.putStringSet(clave, valor.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
    }

    private fun anotar(uid: String, huella: String) {
        estado.edit().putString(KEY_DUENO, uid).putString(KEY_HUELLA, huella).commit()
    }

    companion object {
        private const val COLECCION = "configuraciones"
        private const val CAMPO = "preferencias"
        private const val CAMPO_ARCHIVOS = "archivos"
        private const val VERSION = 1

        private const val ARCHIVO_ESTADO = "preferencias_en_la_nube"
        private const val KEY_DUENO = "dueno"
        private const val KEY_HUELLA = "huella_sincronizada"

        /**
         * Los archivos que se respaldan, con el nombre que usa cada clase de
         * `data/preferencias` y `PreferenciasNotificacion`. Nada de estado
         * interno (sincronización, avisos de hoy, publicidad, referidos): eso
         * es de cada celular o lo decide el servidor.
         */
        val ARCHIVOS = listOf(
            "preferencias_mensajes",
            "preferencias_grupos",
            "preferencias_notificaciones",
            "preferencias_pico_y_placa",
            "preferencias_contacto",
            "preferencias_tema",
            "preferencias_perfil",
            "preferencias_recorrido"
        )
    }
}
