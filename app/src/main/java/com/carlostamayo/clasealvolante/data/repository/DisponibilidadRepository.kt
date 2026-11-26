package com.carlostamayo.clasealvolante.data.repository

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.dao.SesionDao
import com.carlostamayo.clasealvolante.data.local.dao.VehiculoDao
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPicoYPlaca
import com.carlostamayo.clasealvolante.domain.agenda.CalculadorDisponibilidad
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.domain.agenda.SlotDisponible
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId

private const val TAG = "Disponibilidad"

/**
 * Publica en Firestore las horas libres del instructor para que la página de
 * reservas (`hosting/agenda.html`) las muestre sin poder leer nada privado.
 *
 * El cálculo ocurre SIEMPRE en el teléfono, nunca en la web: es aquí donde
 * están las sesiones ya agendadas, los vehículos, el horario de trabajo y el
 * motor de Pico y Placa. Lo que viaja a `disponibilidad_publica/{uid}` es solo
 * el resultado —fecha, hora, cuántas clases caben y si es carro o moto—. Ni
 * placas, ni nombres de alumnos, ni las franjas ocupadas.
 */
class DisponibilidadRepository(
    private val firestore: FirebaseFirestore?,
    private val sesionDao: SesionDao,
    private val vehiculoDao: VehiculoDao,
    private val preferencias: PreferenciasNotificacion,
    private val preferenciasHorario: PreferenciasHorario,
    private val preferenciasPicoYPlaca: PreferenciasPicoYPlaca,
    /** Días congelados por el instructor: no se publica nada en ellos. */
    private val preferenciasDiasBloqueados: PreferenciasDiasBloqueados
) {

    /**
     * Recalcula y sube la disponibilidad de los próximos [DIAS_PUBLICADOS] días.
     * Es best-effort: si no hay sesión, ni Firestore, ni red, no hace nada y no
     * revienta (la próxima llamada lo reintenta).
     *
     * @return true si se publicó (o quedó en la caché offline de Firestore).
     */
    /**
     * Calcula los slots libres SIN publicarlos. Es lo mismo que ve el alumno en
     * la web, pero con el vehículo y la placa incluidos: sirve para la vista de
     * calendario dentro de la app, donde el instructor revisa qué está
     * ofreciendo antes de compartir el link.
     */
    suspend fun calcular(
        dias: Int = DIAS_PUBLICADOS,
        ciudad: String = preferenciasPicoYPlaca.ciudad()
    ): List<SlotDisponible> {
        val zona = ZoneId.systemDefault()
        val hoy = LocalDate.now(zona)
        val finVentana = hoy.plusDays(dias.toLong() + 1)
            .atStartOfDay(zona).toInstant().toEpochMilli()

        return runCatching {
            CalculadorDisponibilidad.calcular(
                desde = hoy,
                diasHaciaAdelante = dias,
                horario = preferenciasHorario.obtenerHorario(),
                vehiculos = vehiculoDao.todosOnce(),
                sesiones = sesionDao.enRango(
                    // Una clase de ayer por la noche no puede chocar con las de
                    // mañana, pero ampliamos un día hacia atrás por si acaso.
                    hoy.minusDays(1).atStartOfDay(zona).toInstant().toEpochMilli(),
                    finVentana
                ),
                ciudad = ciudad,
                zona = zona,
                ahoraMillis = System.currentTimeMillis(),
                anticipacionMinimaHoras = ANTICIPACION_MINIMA_HORAS,
                margenMinutos = preferenciasHorario.obtenerMargenMinutos(),
                modoPorTipo = preferenciasHorario.obtenerModoPorTipo(),
                diasBloqueados = preferenciasDiasBloqueados.bloqueados(),
                rangosCongelados = preferenciasDiasBloqueados.rangosCongelados(),
                minClasesPorReserva = preferenciasHorario.obtenerMinClasesPorReserva(),
                minutosPorClase = preferenciasHorario.obtenerMinutosPorClase(),
                pasoInicioMinutos = preferenciasHorario.obtenerPasoInicioMinutos(),
                porBloques = preferenciasHorario.obtenerPorBloques()
            )
        }.getOrElse {
            Log.w(TAG, "No se pudo calcular la disponibilidad", it)
            emptyList()
        }
    }

    suspend fun publicar(ciudad: String = preferenciasPicoYPlaca.ciudad()): Boolean {
        val fs = firestore ?: return false
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false

        val slots = calcular(ciudad = ciudad)

        val datos = mapOf(
            "ownerId" to uid,
            "ciudad" to ciudad,
            "minutosListoAntes" to preferencias.obtenerMinutosListoAntes(),
            "anticipacionHoras" to ANTICIPACION_MINIMA_HORAS,
            "minutosPorClase" to preferenciasHorario.obtenerMinutosPorClase(),
            "minClasesPorReserva" to preferenciasHorario.obtenerMinClasesPorReserva(),
            // Máximo de clases que el alumno puede apartar en un mismo día
            // (sumando las que ya tiene). Sin tope configurado va el técnico.
            "maxClasesPorDia" to preferenciasHorario.obtenerTopeDiarioPorAlumno()
                .takeIf { it != LimitesReserva.SIN_TOPE_DIARIO }
                .let { it ?: LimitesReserva.MAX_CLASES_POR_RESERVA },
            "actualizadoAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "dias" to aFormatoWeb(slots)
        )

        return runCatching {
            fs.collection(COLECCION).document(uid).set(datos, SetOptions.merge()).await()
            true
        }.getOrElse {
            Log.w(TAG, "No se pudo publicar la disponibilidad", it)
            false
        }
    }

    /**
     * Agrupa los slots por fecha en la forma que consume `agenda.js`:
     * `[{ fecha: "2026-09-17", slots: [{ inicio, maxClases, clases, tipo }] }]`.
     */
    private fun aFormatoWeb(slots: List<SlotDisponible>): List<Map<String, Any>> =
        slots
            .groupBy { it.fecha }
            .toSortedMap()
            .map { (fecha, delDia) ->
                mapOf(
                    "fecha" to fecha.toString(),
                    "slots" to delDia
                        .sortedWith(compareBy({ it.inicio }, { it.tipo.name }))
                        .map {
                            mapOf(
                                "inicio" to FranjaHoraria.hhmm(it.inicio),
                                "maxClases" to it.maxClases,
                                // Las que no dejan huecos muertos (puede
                                // faltar alguna entre el mínimo y el máximo).
                                "clases" to it.cantidades,
                                // Las que caben sin chocar: para mover una clase.
                                "cabenClases" to it.cabenClases,
                                "tipo" to it.tipo.name
                            )
                        }
                )
            }

    /**
     * Borra la disponibilidad publicada. Se llama al cerrar la cuenta para no
     * dejar una página de reservas viva apuntando a un instructor que ya no está.
     */
    suspend fun despublicar() {
        val fs = firestore ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        runCatching { fs.collection(COLECCION).document(uid).delete().await() }
    }

    companion object {
        const val COLECCION = "disponibilidad_publica"
        const val CIUDAD_POR_DEFECTO = "Bogotá"

        /** Ventana que ve el alumno en la web: dos semanas. */
        const val DIAS_PUBLICADOS = 14

        /**
         * Nadie puede apartar para dentro de menos de estas horas. Coincide con
         * el plazo de cancelación de los términos por defecto.
         */
        const val ANTICIPACION_MINIMA_HORAS = 3L
    }
}
