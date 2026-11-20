package com.carlostamayo.clasealvolante

import android.app.Application
import com.carlostamayo.clasealvolante.data.notifications.CanalesNotificacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll
import com.carlostamayo.clasealvolante.widget.ClasesHoyWidget
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce

class ClaseAlVolanteApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CanalesNotificacion.crear(this)

        // Restaura la pausa de publicidad ganada con el video recompensado.
        com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada.iniciar(this)

        // Inicializa AdMob en background (la primera carga puede tardar y no
        // debe bloquear el arranque). Los banners solo se muestran cuando el
        // usuario no tiene licencia activa (ver LicenseGate).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                com.google.android.gms.ads.MobileAds.initialize(this@ClaseAlVolanteApp)
            }
        }

        // Reprograma los recordatorios de clases futuras (los AlarmManager se
        // pierden cuando el sistema mata el proceso o el equipo se reinicia).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            container.sesionRepository.reprogramarRecordatoriosPendientes()
        }

        // Alarma diaria (por defecto 21:00) para preguntar por las evidencias
        // pendientes del día. Se reprograma sola después de cada disparo.
        container.recordatorioEvidenciaDiaria.programarProximo()

        // Resumen de la mañana (por defecto 6:00) con todos los alumnos a los
        // que hay que escribirles hoy. También se reprograma solo.
        container.resumenDiario.programarProximo()

        // Revisión periódica de solicitudes de inscripción nuevas (cada 15 min
        // con red). Notifica cuando un alumno llena el formulario web.
        com.carlostamayo.clasealvolante.data.notifications.SolicitudesWorker
            .programar(this)

        // Widget "Clases de hoy": se redibuja cada vez que cambian las clases o los vehículos
        refrescarWidgetAlCambiar()
    }

    /** Widget "Clases de hoy": se redibuja cada vez que cambian las clases o los vehículos. */
    @OptIn(FlowPreview::class)
    private fun refrescarWidgetAlCambiar() {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            combine(
                container.sesionRepository.observarSesiones(),
                container.vehiculoRepository.observarVehiculos(),
            ) { _, _ -> Unit }
                .debounce(1500)
                .collect { runCatching { ClasesHoyWidget().updateAll(this@ClaseAlVolanteApp) } }
        }
    }
}
