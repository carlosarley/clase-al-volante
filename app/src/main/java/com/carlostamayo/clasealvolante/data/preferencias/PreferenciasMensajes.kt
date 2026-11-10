package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.avisos.GruposAlumnos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mensajes al alumno que el instructor puede editar o apagar. */
enum class TipoMensaje(val clave: String) {
    /** "Recordar clase" desde la tarjeta del calendario. */
    RECORDATORIO("recordatorio"),

    /** El link personal de agenda. El link va siempre al final. */
    LINK_AGENDA("link_agenda"),

    /** Pedir reseña cuando el alumno termina su paquete. */
    RESENA("resena"),

    /** Confirmación al alumno de que su clase quedó cancelada. */
    CANCELACION("cancelacion"),

    /** Aviso al alumno de que su clase quedó programada (al agendarla a mano). */
    CONFIRMACION("confirmacion"),

    /**
     * Invitación a inscribirse. Su texto vive en la nube
     * (`ConfiguracionRepository`); aquí solo se guarda si está activo.
     */
    INVITACION("invitacion")
}

/**
 * Textos que se le mandan al alumno por WhatsApp y si el instructor quiere
 * mandarlos o no. Un mensaje apagado no se redacta: el chat se abre vacío (o
 * solo con el link, cuando lo hay) y la reseña ni se ofrece. Hay quien
 * prefiere escribir con sus palabras.
 *
 * El aviso antes de la clase guarda su texto en [com.carlostamayo.clasealvolante
 * .data.notifications.PreferenciasNotificacion], porque lo lee la alarma.
 */
class PreferenciasMensajes(
    context: Context,
    /** Grupos de WhatsApp: se agregan al link de agenda y a la despedida. */
    private val grupos: PreferenciasGrupos? = null
) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val plantillas = TipoMensaje.entries.associateWith {
        MutableStateFlow(leerPlantilla(it))
    }
    private val activos = TipoMensaje.entries.associateWith {
        MutableStateFlow(prefs.getBoolean(KEY_ACTIVO + it.clave, true))
    }

    private val _enlaceResena = MutableStateFlow(prefs.getString(KEY_ENLACE_RESENA, "").orEmpty())
    /** Enlace donde el alumno deja la reseña (Google, Facebook…). Vacío si no hay. */
    val enlaceResena: StateFlow<String> = _enlaceResena

    private val _redes = MutableStateFlow(prefs.getString(KEY_REDES, "").orEmpty())
    /** Redes del instructor, una por línea ("Instagram: https://…"). */
    val redes: StateFlow<String> = _redes

    /**
     * Guarda el enlace de reseñas y las redes. Se limpian los espacios y las
     * líneas vacías; si quedan vacíos, esa parte no sale en el mensaje.
     */
    fun guardarDatosResena(enlace: String, redes: String) {
        val enlaceLimpio = enlace.trim()
        val redesLimpias = redes.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString("\n")
        prefs.edit {
            putString(KEY_ENLACE_RESENA, enlaceLimpio)
            putString(KEY_REDES, redesLimpias)
        }
        _enlaceResena.value = enlaceLimpio
        _redes.value = redesLimpias
    }

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        plantillas.forEach { (tipo, flujo) -> flujo.value = leerPlantilla(tipo) }
        activos.forEach { (tipo, flujo) ->
            flujo.value = prefs.getBoolean(KEY_ACTIVO + tipo.clave, true)
        }
        _enlaceResena.value = prefs.getString(KEY_ENLACE_RESENA, "").orEmpty()
        _redes.value = prefs.getString(KEY_REDES, "").orEmpty()
    }

    fun plantilla(tipo: TipoMensaje): StateFlow<String> = plantillas.getValue(tipo)
    fun activo(tipo: TipoMensaje): StateFlow<Boolean> = activos.getValue(tipo)
    fun estaActivo(tipo: TipoMensaje): Boolean = activos.getValue(tipo).value

    fun guardarPlantilla(tipo: TipoMensaje, texto: String) {
        val limpio = texto.trim().ifBlank { porDefecto(tipo) }
        prefs.edit { putString(KEY_PLANTILLA + tipo.clave, limpio) }
        plantillas.getValue(tipo).value = limpio
    }

    fun guardarActivo(tipo: TipoMensaje, activo: Boolean) {
        prefs.edit { putBoolean(KEY_ACTIVO + tipo.clave, activo) }
        activos.getValue(tipo).value = activo
    }

    /** Recordatorio de una clase agendada, o "" si está apagado. */
    fun recordatorio(nombreAlumno: String, s: SesionEntity): String {
        if (!estaActivo(TipoMensaje.RECORDATORIO)) return ""
        return rellenar(
            plantilla(TipoMensaje.RECORDATORIO).value,
            "{alumno}" to primerNombre(nombreAlumno),
            "{dia}" to FORMATO_DIA.format(Date(s.fechaInicio)),
            "{hora}" to FORMATO_HORA.format(Date(s.fechaInicio)),
            "{duracion}" to s.duracionMinutos.toString(),
            "{vehiculo}" to if (s.tipoClase == TipoVehiculo.MOTO) "🏍" else "🚗"
        )
    }

    /** Aviso de que la clase quedó programada, o null si está apagado. */
    fun confirmacion(nombreAlumno: String, s: SesionEntity): String? {
        if (!estaActivo(TipoMensaje.CONFIRMACION)) return null
        return rellenar(
            plantilla(TipoMensaje.CONFIRMACION).value,
            "{alumno}" to primerNombre(nombreAlumno),
            "{dia}" to FORMATO_DIA.format(Date(s.fechaInicio)),
            "{hora}" to FORMATO_HORA.format(Date(s.fechaInicio)),
            "{duracion}" to s.duracionMinutos.toString(),
            "{vehiculo}" to if (s.tipoClase == TipoVehiculo.MOTO) "🏍" else "🚗"
        )
    }

    /** Aviso de que la clase quedó cancelada, o null si está apagado. */
    fun cancelacion(nombreAlumno: String, s: SesionEntity): String? {
        if (!estaActivo(TipoMensaje.CANCELACION)) return null
        return rellenar(
            plantilla(TipoMensaje.CANCELACION).value,
            "{alumno}" to primerNombre(nombreAlumno),
            "{dia}" to FORMATO_DIA.format(Date(s.fechaInicio)),
            "{hora}" to FORMATO_HORA.format(Date(s.fechaInicio)),
            "{vehiculo}" to if (s.tipoClase == TipoVehiculo.MOTO) "🏍" else "🚗"
        )
    }

    /**
     * Texto con el link de agenda. Apagado, va solo el link. Si el instructor
     * tiene grupos de WhatsApp, al final van los que le tocan a este alumno.
     */
    fun linkAgenda(url: String, alumno: AlumnoEntity): String {
        val bloqueGrupos = grupos?.let { GruposAlumnos.bloquePara(alumno, it.enlaces.value) }.orEmpty()
        val conGrupos = if (bloqueGrupos.isEmpty()) "" else "\n\n$bloqueGrupos"
        if (!estaActivo(TipoMensaje.LINK_AGENDA)) return url + conGrupos
        val texto = rellenar(
            plantilla(TipoMensaje.LINK_AGENDA).value,
            "{alumno}" to primerNombre(alumno.nombre)
        )
        return "$texto\n\n$url$conGrupos"
    }

    /** Invitación a inscribirse. Apagada, va solo el link. */
    fun invitacion(textoInvitacion: String, url: String): String =
        if (estaActivo(TipoMensaje.INVITACION)) "${textoInvitacion.trim()}\n\n$url" else url

    /**
     * Pedido de reseña, o null si está apagado. Es el mensaje de despedida
     * del curso: si hay grupo general, al final va la invitación a quedarse
     * en la comunidad.
     */
    fun resena(nombreAlumno: String): String? {
        if (!estaActivo(TipoMensaje.RESENA)) return null
        val texto = textoResena(
            plantilla(TipoMensaje.RESENA).value,
            nombreAlumno,
            enlaceResena.value,
            redes.value
        )
        val comunidad = GruposAlumnos.invitacionComunidad(grupos?.enlaces?.value?.general.orEmpty())
        return if (comunidad.isEmpty()) texto else "$texto\n\n$comunidad"
    }

    private fun leerPlantilla(tipo: TipoMensaje): String =
        prefs.getString(KEY_PLANTILLA + tipo.clave, null)
            ?.takeIf { it.isNotBlank() }
            // Quien guardó el aviso viejo sin tocarlo recibe el nuevo, que
            // dice qué clase se canceló.
            ?.takeUnless { tipo == TipoMensaje.CANCELACION && it == CANCELACION_VIEJA }
            ?: porDefecto(tipo)

    companion object {
        private const val ARCHIVO = "preferencias_mensajes"
        private const val KEY_PLANTILLA = "plantilla_"
        private const val KEY_ACTIVO = "activo_"
        private const val KEY_ENLACE_RESENA = "enlace_resena"
        private const val KEY_REDES = "redes"

        private val FORMATO_HORA = SimpleDateFormat("h:mm a", Locale("es", "CO"))
        private val FORMATO_DIA = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "CO"))

        const val RECORDATORIO_POR_DEFECTO =
            "Hola {alumno} 👋 Te recuerdo tu clase de conducción {vehiculo} el {dia} " +
                "a las {hora} ({duracion} min). Por favor está listo(a) unos minutos " +
                "antes. ¡Nos vemos!"

        const val LINK_AGENDA_POR_DEFECTO =
            "Hola {alumno} 👋 Aparta tu clase de conducción escogiendo el horario " +
                "que más te sirva 👇\n\nEste enlace es solo tuyo, no lo compartas."

        const val RESENA_POR_DEFECTO =
            "Hola {alumno} 👋 ¡Felicitaciones por terminar tus clases de conducción! 🚗 " +
                "Fue un gusto acompañarte en el proceso.\n\n" +
                "Si te gustaron las clases, ¿me ayudas con una reseña? Solo toma un " +
                "minuto y me ayuda muchísimo a que más personas me encuentren 🙏\n" +
                "{enlace_resena}\n\n" +
                "{redes}\n\n" +
                "¡Mucha suerte en tu examen y buen camino! 🚦"

        const val CANCELACION_POR_DEFECTO =
            "Hola {alumno} 👋 Tu clase del {dia} a las {hora} quedó cancelada."

        const val CONFIRMACION_POR_DEFECTO =
            "Hola {alumno} 👋 Tu clase de conducción {vehiculo} quedó programada para " +
                "el {dia} a las {hora} ({duracion} min). ¡Nos vemos!"

        /** Texto por defecto de versiones anteriores, sin día ni hora. */
        private const val CANCELACION_VIEJA = "Tu clase quedó cancelada."

        fun porDefecto(tipo: TipoMensaje): String = when (tipo) {
            TipoMensaje.RECORDATORIO -> RECORDATORIO_POR_DEFECTO
            TipoMensaje.LINK_AGENDA -> LINK_AGENDA_POR_DEFECTO
            TipoMensaje.RESENA -> RESENA_POR_DEFECTO
            TipoMensaje.CANCELACION -> CANCELACION_POR_DEFECTO
            TipoMensaje.CONFIRMACION -> CONFIRMACION_POR_DEFECTO
            // El texto de la invitación lo pone ConfiguracionRepository.
            TipoMensaje.INVITACION -> ""
        }

        private fun primerNombre(nombre: String): String =
            nombre.trim().substringBefore(' ')

        /**
         * Arma el pedido de reseña. {enlace_resena} pasa a ser el enlace y
         * {redes} un bloque "También me puedes seguir en:" con una red por
         * línea; si alguno está vacío, esa parte simplemente no sale.
         */
        internal fun textoResena(
            plantilla: String,
            nombreAlumno: String,
            enlace: String,
            redes: String
        ): String {
            val bloqueRedes = redes.trim()
                .takeIf { it.isNotEmpty() }
                ?.let { "También me puedes seguir en:\n$it" }
                .orEmpty()
            return rellenar(
                plantilla,
                "{alumno}" to primerNombre(nombreAlumno),
                "{enlace_resena}" to enlace.trim(),
                "{redes}" to bloqueRedes
            )
        }

        /**
         * Reemplaza los comodines y limpia lo que deja un valor vacío: "Hola  👋"
         * pasa a "Hola 👋" y los renglones que quedaron sin nada no dejan un
         * hueco de varias líneas en el mensaje.
         */
        internal fun rellenar(plantilla: String, vararg valores: Pair<String, String>): String =
            valores.fold(plantilla) { texto, (comodin, valor) -> texto.replace(comodin, valor) }
                .replace(Regex(" {2,}"), " ")
                .replace(Regex("[ \\t]+\n"), "\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
    }
}
