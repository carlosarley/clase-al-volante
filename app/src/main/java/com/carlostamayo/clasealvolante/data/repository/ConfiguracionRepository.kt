package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.domain.cuenta.PaquetesClases
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Configuración del instructor: el texto de términos que ve el alumno en el
 * formulario web y el mensaje de invitación con el que se comparte el link
 * de inscripción. Ambos editables desde "Mi cuenta".
 *
 * Vive en `configuraciones/{ownerId}` para que el formulario web pueda leerlo
 * con el `?ref=<uid>` y mostrarlo dinámicamente.
 */
class ConfiguracionRepository(
    private val firestore: FirebaseFirestore?
) {

    /** Emite el texto de términos guardado, o [TERMINOS_POR_DEFECTO] si no hay. */
    fun observarTerminos(): Flow<String> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(TERMINOS_POR_DEFECTO)
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection(COLECCION)
            .document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(TERMINOS_POR_DEFECTO)
                    return@addSnapshotListener
                }
                val texto = snap.getString(CAMPO_TERMINOS)
                trySend(if (texto.isNullOrBlank()) TERMINOS_POR_DEFECTO else texto)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Persiste el texto de términos en Firestore. Devuelve true si se subió
     * (o si quedó pendiente en caché offline) y false si no hay sesión o
     * Firestore no está disponible.
     */
    suspend fun guardarTerminos(texto: String): Boolean {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
        val limpio = texto.trim()
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO_TERMINOS to limpio,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        return runCatching {
            // merge: sin esto, guardar términos borraría los demás campos del
            // doc privado (p.ej. el mensaje de invitación).
            fs.collection(COLECCION).document(uid)
                .set(datos, com.google.firebase.firestore.SetOptions.merge()).await()
            // Espejo público: solo el texto de términos, que es lo único que el
            // formulario web necesita leer. El mensaje de invitación NO se
            // publica (es privado del instructor).
            escribirTerminosPublicos(fs, uid, limpio)
            true
        }.getOrDefault(false)
    }

    /**
     * Copia el texto de términos actual a la colección pública
     * `configuraciones_publicas/{uid}`. Sirve para migrar cuentas que ya tenían
     * términos guardados antes de separar la config pública de la privada. Se
     * llama al abrir "Mi cuenta"; es un no-op silencioso si falla.
     */
    suspend fun respaldarTerminosPublicos() {
        val fs = firestore ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        runCatching {
            val snap = fs.collection(COLECCION).document(uid).get().await()
            val texto = snap.getString(CAMPO_TERMINOS)?.trim()
            if (!texto.isNullOrBlank()) escribirTerminosPublicos(fs, uid, texto)
        }
    }

    private suspend fun escribirTerminosPublicos(
        fs: FirebaseFirestore,
        uid: String,
        texto: String
    ) {
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO_TERMINOS to texto,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        fs.collection(COLECCION_PUBLICA).document(uid)
            .set(datos, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    /**
     * Emite el mensaje de invitación con el que se comparte el link de
     * inscripción, o [MENSAJE_INVITACION_POR_DEFECTO] si no se ha
     * personalizado. El link NO va en el texto: la app lo agrega al final
     * al momento de compartir.
     */
    fun observarMensajeInvitacion(): Flow<String> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(MENSAJE_INVITACION_POR_DEFECTO)
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection(COLECCION)
            .document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(MENSAJE_INVITACION_POR_DEFECTO)
                    return@addSnapshotListener
                }
                val texto = snap.getString(CAMPO_MENSAJE_INVITACION)
                trySend(
                    if (texto.isNullOrBlank()) MENSAJE_INVITACION_POR_DEFECTO else texto
                )
            }
        awaitClose { reg.remove() }
    }

    /** Persiste el mensaje de invitación. Misma semántica que [guardarTerminos]. */
    suspend fun guardarMensajeInvitacion(texto: String): Boolean {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO_MENSAJE_INVITACION to texto.trim(),
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        return runCatching {
            fs.collection(COLECCION).document(uid)
                .set(datos, com.google.firebase.firestore.SetOptions.merge()).await()
            true
        }.getOrDefault(false)
    }

    /**
     * Emite los paquetes de clases que el alumno puede escoger al inscribirse,
     * o [PaquetesClases.POR_DEFECTO] (6, 12 y 20) si no se han editado.
     */
    fun observarPaquetes(): Flow<List<Int>> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(PaquetesClases.POR_DEFECTO)
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection(COLECCION)
            .document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(PaquetesClases.POR_DEFECTO)
                    return@addSnapshotListener
                }
                trySend(PaquetesClases.desdeFirestore(snap.get(CAMPO_PAQUETES)))
            }
        awaitClose { reg.remove() }
    }

    /**
     * Guarda los paquetes (máximo 5) en la config privada y en la pública,
     * que es la que lee el formulario web. Misma semántica que
     * [guardarTerminos].
     */
    suspend fun guardarPaquetes(paquetes: List<Int>): Boolean {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
        val limpios = PaquetesClases.limpiar(paquetes)
        if (limpios.isEmpty()) return false
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO_PAQUETES to limpios,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        return runCatching {
            fs.collection(COLECCION).document(uid)
                .set(datos, com.google.firebase.firestore.SetOptions.merge()).await()
            fs.collection(COLECCION_PUBLICA).document(uid)
                .set(datos, com.google.firebase.firestore.SetOptions.merge()).await()
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val COLECCION = "configuraciones"
        private const val COLECCION_PUBLICA = "configuraciones_publicas"
        private const val CAMPO_TERMINOS = "terminosTexto"
        private const val CAMPO_MENSAJE_INVITACION = "mensajeInvitacion"
        private const val CAMPO_PAQUETES = "paquetesClases"

        val MENSAJE_INVITACION_POR_DEFECTO =
            "Hola 👋 Te comparto el formulario para inscribirte en mis " +
                "clases de conducción. Llénalo desde el celular, no necesitas " +
                "descargar nada:"

        val TERMINOS_POR_DEFECTO = """
            Debes estar listo 30 minutos antes de la hora pactada para tu clase.
            Para cancelar o reprogramar una clase debes avisar con mínimo 3 horas de anticipación.
            Si cancelas con menos de 3 horas o no te presentas, se descontará una clase de tu paquete.
        """.trimIndent()
    }
}
