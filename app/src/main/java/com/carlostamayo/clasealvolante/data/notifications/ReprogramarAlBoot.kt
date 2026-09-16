package com.carlostamayo.clasealvolante.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.carlostamayo.clasealvolante.ClaseAlVolanteApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Cuando el equipo reinicia perdemos todas las alarmas de AlarmManager. Este
 * receiver vuelve a programar los recordatorios de las clases que aún están en
 * el futuro.
 */
class ReprogramarAlBoot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val accion = intent.action ?: return
        if (accion != Intent.ACTION_BOOT_COMPLETED &&
            accion != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) return

        val pending = goAsync()
        val app = context.applicationContext as? ClaseAlVolanteApp
        val container = app?.container
        if (container == null) {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.sesionRepository.reprogramarRecordatoriosPendientes()
                container.recordatorioEvidenciaDiaria.programarProximo()
            } finally {
                pending.finish()
            }
        }
    }
}
