package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Atajos para contactar al alumno desde la app: llamada telefónica, WhatsApp
 * y navegación a su dirección con Waze o Google Maps.
 *
 * Esta clase es la capa "de bajo nivel": sabe qué apps están instaladas y cómo
 * lanzar cada una. La decisión de con CUÁL abrir (preguntar / recordar la
 * preferencia) vive en la capa de UI (`ContactoLauncher`), para poder mostrar
 * un diálogo bonito en Compose.
 *
 * Ninguna requiere permisos en runtime: ACTION_DIAL solo abre el marcador.
 */
object AccionesContacto {

    const val PAQUETE_WHATSAPP = "com.whatsapp"
    const val PAQUETE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val PAQUETE_WAZE = "com.waze"
    const val PAQUETE_MAPS = "com.google.android.apps.maps"

    fun llamar(context: Context, telefono: String) {
        val numero = limpiarTelefono(telefono)
        if (numero.isBlank()) {
            Toast.makeText(context, "El alumno no tiene teléfono", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numero")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "No se pudo abrir el marcador", Toast.LENGTH_SHORT).show()
        }
    }

    /** True si el paquete dado está instalado en el dispositivo. */
    fun estaInstalado(context: Context, paquete: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(paquete, 0) }.isSuccess

    /** Apps de WhatsApp instaladas, en orden [normal, business]. */
    fun whatsAppInstalados(context: Context): List<String> =
        listOf(PAQUETE_WHATSAPP, PAQUETE_WHATSAPP_BUSINESS)
            .filter { estaInstalado(context, it) }

    /** Apps de mapas instaladas, en orden [waze, maps]. */
    fun mapasInstalados(context: Context): List<String> =
        listOf(PAQUETE_WAZE, PAQUETE_MAPS)
            .filter { estaInstalado(context, it) }

    // -----------------------------------------------------------------
    // WhatsApp
    // -----------------------------------------------------------------

    /**
     * Abre un chat de WhatsApp. Si [paquete] es null deja que el sistema elija
     * (o abre el navegador con wa.me si no hay ninguna app de WhatsApp).
     */
    fun lanzarWhatsApp(
        context: Context,
        telefono: String,
        mensaje: String = "",
        paquete: String? = null
    ) {
        val numero = normalizarParaWhatsApp(telefono)
        if (numero.isBlank()) {
            Toast.makeText(context, "El alumno no tiene teléfono", Toast.LENGTH_SHORT).show()
            return
        }
        val sufijo = if (mensaje.isBlank()) "" else "?text=${Uri.encode(mensaje)}"
        val uri = Uri.parse("https://wa.me/$numero$sufijo")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            if (paquete != null) setPackage(paquete)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Abre WhatsApp en "Enviar a…" con [mensaje] escrito, para elegir un grupo
     * (o varios chats). Sin [paquete] deja que el sistema ofrezca las apps.
     */
    fun compartirEnWhatsApp(context: Context, mensaje: String, paquete: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, mensaje)
            if (paquete != null) setPackage(paquete)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val lanzar = if (paquete == null) {
            Intent.createChooser(intent, "Enviar con").apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        } else intent
        runCatching { context.startActivity(lanzar) }.onFailure {
            Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Devuelve el número listo para `wa.me/<numero>`, asumiendo Colombia por
     * defecto. Reglas:
     *  - Si trae `+`, se respeta el código de país que ya tenga.
     *  - Si ya empieza con `57` y tiene 12+ dígitos, se asume que es CO con código.
     *  - En cualquier otro caso (típico: celular CO de 10 dígitos como 300...),
     *    se antepone `57`.
     */
    internal fun normalizarParaWhatsApp(telefono: String): String {
        val limpio = telefono.trim().filter { it.isDigit() || it == '+' }
        if (limpio.isBlank()) return ""
        if (limpio.startsWith("+")) return limpio.removePrefix("+")
        if (limpio.startsWith("57") && limpio.length >= 12) return limpio
        return "57$limpio"
    }

    // -----------------------------------------------------------------
    // Mapas / navegación
    // -----------------------------------------------------------------

    /**
     * Abre la dirección para navegar. Si [paquete] es Waze o Google Maps la usa;
     * si es null (o la elegida no está), cae a Waze web y luego a un geo-URI que
     * cualquier app de mapas pueda abrir.
     *
     * La dirección va siempre por [DireccionColombia.paraNavegacion]: los
     * alumnos la escriben como sea ("cra45#23-12") y sin ciudad, y así el mapa
     * la encuentra. [ciudad] es la ciudad en la que trabaja el instructor.
     */
    fun lanzarMapas(
        context: Context,
        direccion: String,
        paquete: String? = null,
        ciudad: String = ""
    ) {
        val destino = DireccionColombia.paraNavegacion(direccion, ciudad)
        if (destino.isBlank()) {
            Toast.makeText(context, "El alumno no tiene dirección", Toast.LENGTH_SHORT).show()
            return
        }
        val consulta = Uri.encode(destino)

        val intent = when (paquete) {
            PAQUETE_WAZE -> Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.waze.com/ul?q=$consulta&navigate=yes")
            ).apply { setPackage(PAQUETE_WAZE) }

            PAQUETE_MAPS -> Intent(
                Intent.ACTION_VIEW,
                Uri.parse("google.navigation:q=$consulta")
            ).apply { setPackage(PAQUETE_MAPS) }

            else -> null
        }?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }

        if (intent != null && intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            return
        }

        // Fallback 1: Waze web (abre la app de Waze o el navegador).
        val intentWeb = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.waze.com/ul?q=$consulta&navigate=yes")
        ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        if (intentWeb.resolveActivity(context.packageManager) != null) {
            context.startActivity(intentWeb)
            return
        }

        // Fallback 2: geo:?q= (cualquier app de mapas).
        val intentGeo = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("geo:0,0?q=$consulta")
        ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        runCatching { context.startActivity(intentGeo) }.onFailure {
            Toast.makeText(context, "No hay app de mapas instalada", Toast.LENGTH_SHORT).show()
        }
    }

    private fun limpiarTelefono(raw: String): String =
        raw.trim().filter { it.isDigit() || it == '+' }
}
