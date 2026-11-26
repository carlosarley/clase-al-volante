package com.carlostamayo.clasealvolante.data.remote

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.domain.agenda.AccionAgenda
import com.carlostamayo.clasealvolante.domain.agenda.AgendaGuardada
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.ModoOferta
import com.carlostamayo.clasealvolante.domain.agenda.decidirAgenda
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

private const val TAG = "AgendaEnLaNube"

/**
 * Respalda en Firestore el horario de atención y los días congelados, que en
 * el teléfono viven en SharedPreferences. Así no se pierden al reinstalar la
 * app, borrar sus datos, cambiar de celular o pasar entre la versión de
 * Android Studio y la de Play (que obliga a desinstalar).
 *
 * Va en el campo `agenda` del documento privado `configuraciones/{uid}`.
 * Gana la copia con el cambio más reciente ([decidirAgenda]).
 */
class AgendaEnLaNube(
    private val firestore: FirebaseFirestore?,
    private val horario: PreferenciasHorario,
    private val dias: PreferenciasDiasBloqueados
) {

    /**
     * Compara la copia del teléfono con la de la nube y sube o baja la que
     * esté desactualizada. Devuelve true si cambió lo del teléfono (para
     * republicar la disponibilidad).
     */
    suspend fun sincronizar(): Boolean {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous }?.uid ?: return false
        return runCatching {
            val remota = AgendaGuardada.deMapa(
                fs.collection(COLECCION).document(uid).get().await().get(CAMPO) as? Map<*, *>
            )
            when (decidirAgenda(marcaLocal(uid), remota?.actualizadoEn)) {
                AccionAgenda.SUBIR -> { subirComo(fs, uid); false }
                AccionAgenda.BAJAR -> { aplicar(remota!!, uid); true }
                AccionAgenda.NADA -> { horario.fijarDueno(uid); false }
            }
        }.onFailure { Log.w(TAG, "No se pudo sincronizar la agenda: ${it.message}") }
            .getOrDefault(false)
    }

    /** Sube la agenda del teléfono tal como está. Se llama tras cada cambio. */
    suspend fun subir() {
        val fs = firestore ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous }?.uid ?: return
        runCatching { subirComo(fs, uid) }
            .onFailure { Log.w(TAG, "No se pudo subir la agenda: ${it.message}") }
    }

    /**
     * La marca del teléfono. Si lo guardado es de otra cuenta (otra persona
     * inició sesión en este celular), cuenta como vacío: no se le sube el
     * horario de la cuenta anterior y se baja el suyo.
     */
    private fun marcaLocal(uid: String): Long {
        val dueno = horario.dueno()
        if (dueno != null && dueno != uid) return 0L
        return maxOf(horario.marcaCambio(), dias.marcaCambio())
    }

    private suspend fun subirComo(fs: FirebaseFirestore, uid: String) {
        val agenda = AgendaGuardada(
            horario = horario.obtenerHorario().aTexto(),
            diasCongelados = dias.comoTexto(),
            margenMinutos = horario.obtenerMargenMinutos(),
            minutosPorClase = horario.obtenerMinutosPorClase(),
            modos = horario.obtenerModoPorTipo().map { (tipo, modo) -> tipo.name to modo.name }.toMap(),
            actualizadoEn = maxOf(horario.marcaCambio(), dias.marcaCambio(), 1L),
            horasCongeladas = dias.horasComoTexto(),
            pasoInicioMinutos = horario.obtenerPasoInicioMinutos(),
            minClasesPorReserva = horario.obtenerMinClasesPorReserva(),
            porBloques = horario.obtenerPorBloques(),
            topeDiario = horario.obtenerTopeDiarioPorAlumno()
        )
        val datos = mapOf(
            "ownerId" to uid,
            CAMPO to agenda.aMapa(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        // merge: el documento también guarda los términos y los mensajes.
        fs.collection(COLECCION).document(uid).set(datos, SetOptions.merge()).await()
        horario.fijarDueno(uid)
    }

    private fun aplicar(agenda: AgendaGuardada, uid: String) {
        val modos = agenda.modos.mapNotNull { (tipo, modo) ->
            val t = TipoVehiculo.entries.firstOrNull { it.name == tipo } ?: return@mapNotNull null
            t to ModoOferta.deTexto(modo)
        }.toMap()
        horario.aplicarDesdeNube(
            horario = HorarioSemanal.deTexto(agenda.horario),
            margen = agenda.margenMinutos,
            minutosPorClase = agenda.minutosPorClase,
            modos = modos,
            marca = agenda.actualizadoEn,
            pasoInicioMinutos = agenda.pasoInicioMinutos,
            minClasesPorReserva = agenda.minClasesPorReserva,
            porBloques = agenda.porBloques,
            topeDiario = agenda.topeDiario
        )
        dias.aplicarDesdeNube(agenda.diasCongelados, agenda.actualizadoEn, agenda.horasCongeladas)
        horario.fijarDueno(uid)
    }

    private companion object {
        const val COLECCION = "configuraciones"
        const val CAMPO = "agenda"
    }
}
