package com.carlostamayo.clasealvolante.data.billing

/**
 * Estado de la licencia del instructor: suscripción auto-renovable
 * (mensual/anual) o pago único prepago de 1 mes (no se renueva; al vencer
 * vuelve la publicidad). Lo expone el [BillingManager] como Flow. Con
 * licencia activa la app no muestra publicidad; sin ella se pinta el banner
 * de AdMob y los intersticiales.
 */
sealed class LicenseState {
    /** Aún consultando a Google Play. Muestra spinner. */
    data object Cargando : LicenseState()

    /** Sin licencia activa: la app funciona pero muestra publicidad. */
    data object Inactiva : LicenseState()

    /** Licencia activa (suscripción o pago único vigente). Sin publicidad. */
    data class Activa(
        val plan: Plan,
        /** True si Google Play marcó la compra como auto-renovable. */
        val autoRenovable: Boolean
    ) : LicenseState()

    /** No se pudo conectar con Play (Play Services faltante, sin internet, etc.). */
    data class ErrorConexion(val mensaje: String) : LicenseState()

    /** UNICO = plan prepago de 1 mes: se paga una vez y expira solo. */
    enum class Plan { MENSUAL, ANUAL, UNICO }
}
