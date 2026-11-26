package com.carlostamayo.clasealvolante.data.repository

import android.content.Context
import android.util.Log
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.carlostamayo.clasealvolante.domain.cuenta.Referidos
import com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Lo que muestra la sección "Invita y gana". */
data class EstadoReferidos(
    /** Null mientras se consulta o sin internet. */
    val codigo: String? = null,
    /** Cuántos instructores entraron con tu código. */
    val amigos: Int = 0,
    /** Hasta cuándo no hay publicidad por bienvenida + referidos (epoch millis). */
    val sinPublicidadHasta: Long = 0L,
    /** El código con el que entraste tú, si escribiste uno. */
    val invitadoCon: String? = null,
    /** Cuenta nueva que todavía no ha dicho quién la invitó. */
    val puedeUsarCodigo: Boolean = false
)

enum class ResultadoCodigo { LISTO, NO_EXISTE, PROPIO, YA_USASTE, FUERA_DE_PLAZO, SIN_CONEXION }

/**
 * Programa de referidos en Firestore (ver [Referidos] para las reglas):
 *  - `codigos_referido/{CODIGO}` → de quién es cada código.
 *  - `referidos/{sha256(correo)}` → quién invitó a cada cuenta nueva. Las
 *    reglas validan que el código exista y no sea propio, y como el ID sale
 *    del correo, cada cuenta solo cuenta una vez.
 *
 * El premio se calcula aquí con la fecha de cada referido y se aplica como
 * pausa de publicidad ([PublicidadPausada.aplicarRegalo]).
 */
class ReferidoRepository(
    context: Context,
    private val firestore: FirebaseFirestore?
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow(EstadoReferidos())
    val estado: StateFlow<EstadoReferidos> = _estado.asStateFlow()

    /**
     * Llamar al iniciar sesión y al abrir la sección. Crea el código si no
     * existe, aplica el del enlace de Play (una sola vez por celular) y
     * recalcula los días sin publicidad.
     */
    suspend fun sincronizar() {
        val usuario = usuarioGoogle() ?: return
        val creada = usuario.metadata?.creationTimestamp
        // La semana de bienvenida no necesita internet.
        PublicidadPausada.aplicarRegalo(
            appContext,
            maxOf(_estado.value.sinPublicidadHasta, Referidos.sinPublicidadHasta(creada, emptyList()))
        )
        val fs = firestore ?: return
        runCatching {
            val codigo = obtenerOCrearCodigo(fs, usuario)
            if (!prefs.getBoolean(PREF_ENLACE_REVISADO, false)) {
                val resultado = Referidos.desdeInstallReferrer(leerInstallReferrer())
                    ?.let { usarCodigo(it) }
                // Sin conexión se vuelve a intentar en la próxima apertura:
                // si no, el que invitó se quedaría sin sus días.
                if (resultado != ResultadoCodigo.SIN_CONEXION) {
                    prefs.edit().putBoolean(PREF_ENLACE_REVISADO, true).apply()
                }
            }
            val propio = usuario.email?.let {
                fs.collection(REFERIDOS).document(Referidos.idReferido(it)).get().await()
            }
            val llegadas = fs.collection(REFERIDOS)
                .whereEqualTo("referidoPor", usuario.uid).get().await()
                .documents.mapNotNull {
                    runCatching { it.getTimestamp("createdAt")?.toDate()?.time }.getOrNull()
                }
            val hasta = Referidos.sinPublicidadHasta(creada, llegadas)
            PublicidadPausada.aplicarRegalo(appContext, hasta)
            _estado.value = EstadoReferidos(
                codigo = codigo,
                amigos = llegadas.size,
                sinPublicidadHasta = hasta,
                invitadoCon = propio?.takeIf { it.exists() }?.getString("codigo"),
                puedeUsarCodigo = propio?.exists() == false &&
                    Referidos.puedeUsarCodigo(creada, System.currentTimeMillis())
            )
        }.onFailure { Log.w(TAG, "No se pudo sincronizar referidos", it) }
    }

    /** El usuario escribe el código de quien lo invitó. */
    suspend fun usarCodigo(texto: String): ResultadoCodigo {
        val usuario = usuarioGoogle() ?: return ResultadoCodigo.SIN_CONEXION
        val correo = usuario.email ?: return ResultadoCodigo.SIN_CONEXION
        val fs = firestore ?: return ResultadoCodigo.SIN_CONEXION
        val codigo = Referidos.limpiar(texto)
        if (!Referidos.puedeUsarCodigo(usuario.metadata?.creationTimestamp, System.currentTimeMillis())) {
            return ResultadoCodigo.FUERA_DE_PLAZO
        }
        if (!Referidos.FORMATO.matches(codigo)) return ResultadoCodigo.NO_EXISTE
        return runCatching {
            val dueno = fs.collection(CODIGOS).document(codigo).get().await()
                .getString("ownerId") ?: return ResultadoCodigo.NO_EXISTE
            if (dueno == usuario.uid) return ResultadoCodigo.PROPIO
            val ref = fs.collection(REFERIDOS).document(Referidos.idReferido(correo))
            if (ref.get().await().exists()) return ResultadoCodigo.YA_USASTE
            ref.set(
                mapOf(
                    "referidoPor" to dueno,
                    "codigo" to codigo,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            _estado.value = _estado.value.copy(invitadoCon = codigo, puedeUsarCodigo = false)
            ResultadoCodigo.LISTO
        }.getOrElse {
            Log.w(TAG, "No se pudo usar el código $codigo", it)
            ResultadoCodigo.SIN_CONEXION
        }
    }

    private suspend fun obtenerOCrearCodigo(fs: FirebaseFirestore, usuario: FirebaseUser): String {
        fs.collection(CODIGOS).whereEqualTo("ownerId", usuario.uid).limit(1).get().await()
            .documents.firstOrNull()?.let { return it.id }
        val base = Referidos.base(usuario.displayName, usuario.email)
        for (candidato in Referidos.candidatos(base)) {
            val ref = fs.collection(CODIGOS).document(candidato)
            val creado = fs.runTransaction { tx ->
                if (tx.get(ref).exists()) false
                else {
                    tx.set(
                        ref,
                        mapOf("ownerId" to usuario.uid, "createdAt" to FieldValue.serverTimestamp())
                    )
                    true
                }
            }.await()
            if (creado) return candidato
        }
        error("No hay códigos libres para $base")
    }

    /** "ref=CARLOS" si la app se instaló desde un enlace de invitación. */
    private suspend fun leerInstallReferrer(): String? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine { cont ->
            val cliente = InstallReferrerClient.newBuilder(appContext).build()
            cont.invokeOnCancellation { runCatching { cliente.endConnection() } }
            cliente.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(codigo: Int) {
                    val referrer = if (codigo == InstallReferrerClient.InstallReferrerResponse.OK) {
                        runCatching { cliente.installReferrer.installReferrer }.getOrNull()
                    } else null
                    runCatching { cliente.endConnection() }
                    if (cont.isActive) cont.resume(referrer)
                }

                override fun onInstallReferrerServiceDisconnected() {
                    if (cont.isActive) cont.resume(null)
                }
            })
        }
    }

    private fun usuarioGoogle(): FirebaseUser? =
        FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous }

    private companion object {
        const val TAG = "ReferidoRepository"
        const val CODIGOS = "codigos_referido"
        const val REFERIDOS = "referidos"
        const val PREFS = "referidos"
        const val PREF_ENLACE_REVISADO = "enlace_play_revisado"
    }
}
