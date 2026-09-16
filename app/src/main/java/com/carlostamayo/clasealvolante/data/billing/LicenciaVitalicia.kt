package com.carlostamayo.clasealvolante.data.billing

import com.google.firebase.auth.FirebaseAuth

/**
 * Licencia vitalicia integrada para el dueño de la app: las cuentas de esta
 * lista nunca ven publicidad ni necesitan comprar nada. Es seguro porque
 * entrar a la app exige iniciar sesión con Google — nadie puede "hacerse
 * pasar" por estas cuentas sin la contraseña de Google correspondiente.
 */
object LicenciaVitalicia {

    private val CUENTAS = setOf(
        "carlosarley0829@gmail.com"
    )

    /** True si la sesión actual pertenece a una cuenta con licencia vitalicia. */
    fun tiene(): Boolean {
        val email = FirebaseAuth.getInstance().currentUser?.email
            ?.trim()?.lowercase() ?: return false
        return email in CUENTAS
    }
}
