package com.carlostamayo.clasealvolante.data.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carlostamayo.clasealvolante.ClaseAlVolanteApp
import com.carlostamayo.clasealvolante.MainActivity
import com.carlostamayo.clasealvolante.data.repository.CancelacionPendiente
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val TAG = "SolicitudesWorker"

/**
 * Revisa periódicamente la colección `alumnos_pendientes` y notifica cuando
 * hay solicitudes de inscripción que aún no se han avisado. WorkManager no
 * permite intervalos menores a 15 minutos, así que el aviso puede tardar
 * hasta eso — suficiente para responderle al alumno mientras sigue
 * interesado, sin necesidad de un servidor de push.
 *
 * Las solicitudes ya avisadas se recuerdan en SharedPreferences por su doc id
 * para no notificar dos veces la misma.
 */
class SolicitudesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
            ?: return Result.success()

        revisarInscripciones(firestore, uid)
        revisarReservas(firestore, uid)
        revisarCancelaciones(firestore, uid)
        republicarDisponibilidad()
        return Result.success()
    }

    /**
     * Vuelve a publicar los horarios libres de la web.
     *
     * Hace falta aunque no haya cambiado nada: la ventana que ve el alumno son
     * los próximos 14 días y corre un día cada día. Sin esto, si el instructor
     * pasa el fin de semana sin abrir la app, la página sigue mostrando los
     * días viejos y no ofrece los que acaban de entrar.
     *
     * Se limita a una vez por hora: este worker corre cada 15 minutos y
     * republicar tan seguido no aporta nada.
     */
    private suspend fun republicarDisponibilidad() {
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ultima = prefs.getLong(PREF_ULTIMA_PUBLICACION, 0L)
        val ahora = System.currentTimeMillis()
        if (ahora - ultima < INTERVALO_PUBLICACION_MS) return

        val container = (applicationContext as? ClaseAlVolanteApp)?.container ?: return
        val publicado = runCatching { container.disponibilidadRepository.publicar() }
            .getOrElse {
                Log.w(TAG, "No se pudo republicar la disponibilidad", it)
                false
            }
        // Solo se marca si salió bien: si falló, el próximo ciclo reintenta en
        // 15 minutos en vez de esperar una hora.
        if (publicado) prefs.edit().putLong(PREF_ULTIMA_PUBLICACION, ahora).apply()
    }

    /** Solicitudes de inscripción del formulario web (`alumnos_pendientes`). */
    private suspend fun revisarInscripciones(firestore: FirebaseFirestore, uid: String) {
        val snap = runCatching {
            firestore.collection("alumnos_pendientes")
                .whereEqualTo("ownerId", uid)
                .get().await()
        }.getOrElse {
            Log.w(TAG, "No se pudo consultar solicitudes", it)
            return
        }

        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val avisadas = prefs.getStringSet(PREF_AVISADAS, emptySet()).orEmpty()
        val actuales = snap.documents.associate {
            it.id to (it.getString("nombre") ?: "Alumno nuevo")
        }
        val nuevas = actuales.filterKeys { it !in avisadas }

        if (nuevas.isNotEmpty()) {
            notificar(
                canal = CanalesNotificacion.SOLICITUDES_NUEVAS,
                notificacionId = NOTIFICACION_ID,
                titulo = "Nueva solicitud de inscripción",
                texto = if (nuevas.size == 1)
                    "${nuevas.values.first()} llenó el formulario de inscripción."
                else "${nuevas.size} alumnos llenaron el formulario de inscripción."
            )
        }
        // Guardamos solo los ids vigentes: las solicitudes aprobadas/rechazadas
        // salen del set y no crece indefinidamente.
        prefs.edit().putStringSet(PREF_AVISADAS, actuales.keys).apply()
    }

    /** Reservas de clase apartadas desde la página web de agenda. */
    private suspend fun revisarReservas(firestore: FirebaseFirestore, uid: String) {
        val snap = runCatching {
            firestore.collection("solicitudes_clase")
                .whereEqualTo("ownerId", uid)
                .get().await()
        }.getOrElse {
            Log.w(TAG, "No se pudieron consultar las reservas", it)
            return
        }

        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val avisadas = prefs.getStringSet(PREF_RESERVAS_AVISADAS, emptySet()).orEmpty()
        val actuales = snap.documents.associate {
            it.id to (it.getString("nombre") ?: "Un alumno")
        }
        val nuevas = actuales.filterKeys { it !in avisadas }

        if (nuevas.isNotEmpty()) {
            // Descuenta del saldo que ve cada alumno lo que acaba de pedir,
            // para que no pueda volver a pedir las mismas clases.
            val container = (applicationContext as? ClaseAlVolanteApp)?.container
            snap.documents
                .filter { it.id in nuevas }
                .mapNotNull { it.getString("token") }
                .distinct()
                .forEach { token ->
                    runCatching { container?.accesoAgendaRepository?.refrescarPorToken(token) }
                }
            notificar(
                canal = CanalesNotificacion.RESERVAS_NUEVAS,
                notificacionId = NOTIFICACION_ID_RESERVAS,
                titulo = "Nueva reserva de clase",
                texto = if (nuevas.size == 1)
                    "${nuevas.values.first()} apartó una clase. Ábrela para aprobarla."
                else "${nuevas.size} alumnos apartaron clase. Ábrelas para aprobarlas."
            )
        }
        prefs.edit().putStringSet(PREF_RESERVAS_AVISADAS, actuales.keys).apply()
    }

    /** Peticiones de cancelación hechas desde la página del alumno. */
    private suspend fun revisarCancelaciones(firestore: FirebaseFirestore, uid: String) {
        val snap = runCatching {
            firestore.collection(CancelacionRepository.COLECCION)
                .whereEqualTo("ownerId", uid)
                .get().await()
        }.getOrElse {
            Log.w(TAG, "No se pudieron consultar las cancelaciones", it)
            return
        }

        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val avisadas = prefs.getStringSet(PREF_CANCELACIONES_AVISADAS, emptySet()).orEmpty()
        val actuales = snap.documents.map { it.id }.toSet()
        val nuevas = snap.documents.filter { it.id !in avisadas }

        if (nuevas.isNotEmpty()) {
            val container = (applicationContext as? ClaseAlVolanteApp)?.container
            // Que su página diga "esperando aprobación" también en otro
            // navegador, no solo en el que la pidió.
            nuevas.mapNotNull { it.getString("token") }.distinct().forEach { token ->
                runCatching { container?.accesoAgendaRepository?.refrescarPorToken(token) }
            }
            // El doc solo trae el token del link: el nombre sale de la base local.
            val cancelaciones = container?.cancelacionRepository
            val nombre = nuevas.first().getString("token")?.let { token ->
                runCatching {
                    cancelaciones?.alumnoDe(
                        CancelacionPendiente(
                            id = nuevas.first().id,
                            token = token.trim().take(64),
                            sesionRef = "",
                            motivo = "",
                            createdAt = 0L
                        )
                    )?.nombre
                }.getOrNull()
            } ?: "Un alumno"
            // Las que traen hora nueva son cambios de hora, no cancelaciones.
            val sonCambios = nuevas.all { !it.getString("nuevaFecha").isNullOrBlank() }
            notificar(
                canal = CanalesNotificacion.CANCELACIONES,
                notificacionId = NOTIFICACION_ID_CANCELACIONES,
                titulo = if (sonCambios) "Piden cambiar una clase"
                else "Piden cancelar una clase",
                texto = when {
                    nuevas.size > 1 ->
                        "${nuevas.size} alumnos quieren cancelar o cambiar clase. Ábrelas para revisarlas."
                    sonCambios ->
                        "$nombre pide un cambio en su clase (hora o número de clases). Ábrela para aprobar o dejarla igual."
                    else ->
                        "$nombre quiere cancelar su clase. Ábrela para aceptar o rechazar."
                }
            )
        }
        prefs.edit().putStringSet(PREF_CANCELACIONES_AVISADAS, actuales).apply()
    }

    private fun notificar(
        canal: String,
        notificacionId: Int,
        titulo: String,
        texto: String
    ) {
        val concedido = ContextCompat.checkSelfPermission(
            applicationContext, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        // En API < 33 el permiso no existe y checkSelfPermission devuelve
        // GRANTED, así que este guard cubre ambos casos.
        if (!concedido) return

        val abrirApp = PendingIntent.getActivity(
            applicationContext,
            notificacionId,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notificacion = NotificationCompat.Builder(applicationContext, canal)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext)
            .notify(notificacionId, notificacion)
    }

    companion object {
        private const val NOMBRE_UNICO = "clase-al-volante-solicitudes"
        private const val PREFS = "solicitudes_worker"
        private const val PREF_AVISADAS = "ids_avisadas"
        private const val PREF_RESERVAS_AVISADAS = "ids_reservas_avisadas"
        private const val PREF_CANCELACIONES_AVISADAS = "ids_cancelaciones_avisadas"
        private const val PREF_ULTIMA_PUBLICACION = "ultima_publicacion_disponibilidad"
        private const val INTERVALO_PUBLICACION_MS = 60 * 60 * 1000L
        private const val NOTIFICACION_ID = 4201
        private const val NOTIFICACION_ID_RESERVAS = 4202
        private const val NOTIFICACION_ID_CANCELACIONES = 4203

        /** Programa la revisión periódica (cada 15 min, mínimo de WorkManager). */
        fun programar(context: Context) {
            val request = PeriodicWorkRequestBuilder<SolicitudesWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NOMBRE_UNICO,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
