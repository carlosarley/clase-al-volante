package com.carlostamayo.clasealvolante.data.auth

import android.content.Context
import android.content.Intent
import com.carlostamayo.clasealvolante.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Login con Google + Firebase. Mantiene una sola identidad: la misma cuenta de
 * Google sirve en celular y tablet para que vean los mismos datos.
 *
 * El flujo se hace en dos pasos por las peculiaridades del SDK:
 *   1. La Activity lanza el Intent de Google Sign-In y recibe el resultado.
 *   2. Aquí intercambiamos el id token por una credencial de Firebase.
 */
class AuthRepository(context: Context) {

    private val auth = FirebaseAuth.getInstance()

    init {
        // En versiones previas la app hacía signInAnonymously() automáticamente.
        // Esa sesión sigue activa en el dispositivo y haría que el nuevo gate
        // de autenticación se salte el login. La cerramos para forzar a entrar
        // con Google de una vez.
        if (auth.currentUser?.isAnonymous == true) {
            auth.signOut()
        }
    }

    private val appContext: Context = context.applicationContext

    /** Scope para crear y modificar solo los archivos que la app crea en Drive. */
    val driveScope: Scope = Scope(DriveScopes.DRIVE_FILE)

    private val googleClient: GoogleSignInClient = GoogleSignIn.getClient(
        context.applicationContext,
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()
    )

    /** Cuenta de Google actual (incluye los scopes concedidos, útil para Drive). */
    fun cuentaGoogle() =
        GoogleSignIn.getLastSignedInAccount(appContext)?.takeIf {
            GoogleSignIn.hasPermissions(it, driveScope)
        }

    /** Intent que la Activity debe lanzar con un ActivityResultLauncher. */
    fun intentDeLogin(): Intent = googleClient.signInIntent

    /** Cierra sesión local + Google. */
    suspend fun logout() {
        auth.signOut()
        runCatching { googleClient.signOut().await() }
    }

    /** Usuario actual real (ignora cualquier sesión anónima que pudiera quedar). */
    fun usuarioActual(): FirebaseUser? = auth.currentUser?.takeIf { !it.isAnonymous }

    /**
     * Convierte los cambios de FirebaseAuth en un Flow para que la UI sepa si
     * hay que mandar al usuario al login o ya está dentro.
     */
    fun observarUsuario(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener {
            trySend(it.currentUser?.takeIf { u -> !u.isAnonymous })
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Termina el login: toma el id token devuelto por el Intent de Google
     * Sign-In y lo cambia por una credencial de Firebase. Devuelve el usuario
     * o lanza la excepción de Firebase para que el caller la muestre.
     */
    suspend fun terminarLoginConIdToken(idToken: String): FirebaseUser {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val resultado = auth.signInWithCredential(credential).await()
        return resultado.user
            ?: error("Firebase aceptó la credencial pero no devolvió usuario.")
    }
}
