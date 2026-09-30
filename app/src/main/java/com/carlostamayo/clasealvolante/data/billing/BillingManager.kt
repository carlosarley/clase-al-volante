package com.carlostamayo.clasealvolante.data.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Identificadores que deben coincidir EXACTAMENTE con los configurados en
 * Google Play Console. Una sola suscripción con dos planes base (mensual y
 * anual) y la oferta de 7 días gratis se configura como "free trial" en el
 * plan base que prefieras (o en ambos).
 */
object BillingIds {
    const val SUBSCRIPTION = "instructor_pro"
    const val PLAN_MENSUAL = "mensual"
    const val PLAN_ANUAL = "anual"

    /**
     * Plan base PREPAGO de 1 mes dentro de la misma suscripción: el usuario
     * paga una sola vez, la licencia dura el mes y NO se renueva sola (al
     * vencer vuelve la publicidad). Crear en Play Console como base plan de
     * tipo "Prepago" con duración de 1 mes dentro de `instructor_pro`.
     */
    const val PLAN_UNICO = "unico"
}

private const val TAG = "BillingManager"

/**
 * Capa de Google Play Billing para suscripciones. Mantiene una conexión viva
 * con Play, consulta productos, escucha cambios de compra y expone el estado
 * de la licencia como Flow para que la UI haga el gate.
 *
 * No verifica el token contra un backend — para empezar nos apoyamos en que
 * Play es la verdad. Cuando haya tracción se puede sumar una Cloud Function
 * que escuche RTDN y refleje el estado en Firestore.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener, BillingClientStateListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _estado = MutableStateFlow<LicenseState>(LicenseState.Cargando)
    val estado: StateFlow<LicenseState> = _estado.asStateFlow()

    private val _detallesProducto = MutableStateFlow<ProductDetails?>(null)
    val detallesProducto: StateFlow<ProductDetails?> = _detallesProducto.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    private var reintentosConexion = 0

    /** Llamar una vez (desde [com.carlostamayo.clasealvolante.AppContainer]). */
    fun iniciar() {
        if (billingClient.isReady) return
        billingClient.startConnection(this)
    }

    fun cerrar() {
        runCatching { billingClient.endConnection() }
    }

    // -----------------------------------------------------------------
    // BillingClientStateListener
    // -----------------------------------------------------------------

    override fun onBillingSetupFinished(result: BillingResult) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            reintentosConexion = 0
            scope.launch {
                cargarProducto()
                refrescarEstado()
            }
        } else {
            Log.w(TAG, "Setup fallido: ${result.responseCode} ${result.debugMessage}")
            _estado.value = LicenseState.ErrorConexion(
                "No pudimos conectar con Google Play (${result.responseCode})."
            )
        }
    }

    override fun onBillingServiceDisconnected() {
        Log.w(TAG, "Billing desconectado, reintentando…")
        scope.launch {
            // Backoff exponencial con tope de 30s, así no quemamos batería.
            val esperaMs = (1000L * (1 shl reintentosConexion.coerceAtMost(5)))
                .coerceAtMost(30_000L)
            delay(esperaMs)
            reintentosConexion++
            billingClient.startConnection(this@BillingManager)
        }
    }

    // -----------------------------------------------------------------
    // Productos
    // -----------------------------------------------------------------

    /**
     * Vuelve a pedir los planes a Play (botón "Reintentar" del paywall). Si el
     * cliente no está conectado, reconecta y la carga sigue en
     * [onBillingSetupFinished].
     */
    suspend fun recargarProductos() {
        if (!billingClient.isReady) {
            iniciar()
            return
        }
        cargarProducto()
    }

    private suspend fun cargarProducto() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(BillingIds.SUBSCRIPTION)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()
        val resultado = billingClient.queryProductDetails(params)
        val codigo = resultado.billingResult.responseCode
        if (codigo != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "queryProductDetails fallido: $codigo")
            return
        }
        _detallesProducto.value = resultado.productDetailsList?.firstOrNull()
        if (_detallesProducto.value == null) {
            Log.w(
                TAG,
                "Play no devolvió detalles para ${BillingIds.SUBSCRIPTION}. " +
                    "Verifica que el ID exista y esté activo en Play Console."
            )
        }
    }

    // -----------------------------------------------------------------
    // Compras
    // -----------------------------------------------------------------

    /**
     * Consulta las compras activas y actualiza [estado]. Cubre los tres
     * planes (mensual, anual y pago único prepago): todos viven dentro de la
     * misma suscripción, así que Play los devuelve por esta misma consulta.
     * El prepago expira solo — cuando vence, Play deja de devolverlo y el
     * estado pasa a Inactiva (vuelve la publicidad).
     */
    suspend fun refrescarEstado() {
        if (!billingClient.isReady) {
            _estado.value = LicenseState.ErrorConexion("Cliente de Play no listo.")
            return
        }
        val resultado = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val activas = resultado.purchasesList
            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }

        for (compra in activas) {
            if (!compra.isAcknowledged) confirmarCompra(compra)
        }

        _estado.value = activas.firstOrNull()?.let { compra ->
            val basePlanId = compra.products.firstOrNull()
                ?.let { resolverBasePlan(it) }
            LicenseState.Activa(
                plan = basePlanId ?: LicenseState.Plan.MENSUAL,
                autoRenovable = compra.isAutoRenewing
            )
        } ?: LicenseState.Inactiva
    }

    /**
     * Lanza el flujo de compra para un plan base. La activity es necesaria para
     * que Play pinte el bottom sheet en la pantalla correcta.
     */
    fun comprar(activity: Activity, plan: LicenseState.Plan) {
        val producto = _detallesProducto.value ?: run {
            Log.w(TAG, "No hay detalles cargados, no se puede comprar todavía.")
            return
        }
        val basePlanId = when (plan) {
            LicenseState.Plan.MENSUAL -> BillingIds.PLAN_MENSUAL
            LicenseState.Plan.ANUAL -> BillingIds.PLAN_ANUAL
            LicenseState.Plan.UNICO -> BillingIds.PLAN_UNICO
        }
        // Si el base plan tiene oferta (free trial / precio intro), preferimos
        // esa oferta; si no, usamos el base plan "pelado".
        val ofertas = producto.subscriptionOfferDetails.orEmpty()
            .filter { it.basePlanId == basePlanId }
        val ofertaToken = ofertas.firstOrNull { it.offerId != null }?.offerToken
            ?: ofertas.firstOrNull()?.offerToken
            ?: run {
                Log.w(TAG, "Plan base $basePlanId no tiene ofertas configuradas.")
                return
            }

        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(producto)
                        .setOfferToken(ofertaToken)
                        .build()
                )
            ).build()
        billingClient.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                scope.launch {
                    purchases?.forEach { if (!it.isAcknowledged) confirmarCompra(it) }
                    refrescarEstado()
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                // El usuario cerró el bottom sheet. No es un error.
            }
            else -> {
                Log.w(TAG, "onPurchasesUpdated: ${result.responseCode} ${result.debugMessage}")
            }
        }
    }

    private suspend fun confirmarCompra(compra: Purchase) {
        if (compra.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(compra.purchaseToken)
            .build()
        val res = billingClient.acknowledgePurchase(params)
        if (res.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "acknowledgePurchase falló: ${res.responseCode}")
        }
    }

    private fun resolverBasePlan(productId: String): LicenseState.Plan? {
        // Cuando Play devuelve la compra, productId == BillingIds.SUBSCRIPTION
        // y el plan real vive en compra.products[0] solo cuando la oferta lo
        // discrimina. Si no lo trae, lo deducimos de la oferta cargada
        // localmente. Para mantenerlo simple, asumimos MENSUAL cuando no
        // sabemos — la UI puede mostrar "Plan activo" sin distinguir.
        return when (productId) {
            BillingIds.PLAN_ANUAL -> LicenseState.Plan.ANUAL
            BillingIds.PLAN_MENSUAL -> LicenseState.Plan.MENSUAL
            BillingIds.PLAN_UNICO -> LicenseState.Plan.UNICO
            else -> null
        }
    }
}
