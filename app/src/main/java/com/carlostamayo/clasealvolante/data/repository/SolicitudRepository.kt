package com.carlostamayo.clasealvolante.data.repository

import android.util.Log
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.domain.cuenta.PaquetesClases
import com.carlostamayo.clasealvolante.util.DireccionColombia
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Datos que llegan del formulario web (`hosting/index.html`) y se persisten
 * en la colección `alumnos_pendientes` de Firestore. Es read-only desde el
 * punto de vista del instructor: el alumno los creó, el instructor solo
 * los lee y luego aprueba (→ se convierten en `AlumnoEntity`) o rechaza
 * (→ se borran).
 */
data class SolicitudAlumno(
    val id: String,
    val nombre: String,
    val telefono: String,
    val direccion: String,
    val profesion: String,
    val cedula: String = "",
    val fechaExpedicion: String = "",
    val categoriaCarro: String,
    val categoriaMoto: String,
    val modalidad: ModalidadAlumno,
    val createdAt: Long,
    /** Paquete de clases que escogió (opcional); 0 = no escogió. */
    val paqueteClases: Int = 0
)

/**
 * Repo que escucha la colección `alumnos_pendientes` filtrada por el UID
 * del instructor en sesión. No usa Room — Firestore tiene caché offline
 * propio y las solicitudes son efímeras (se aprueban o rechazan rápido),
 * así que no vale la pena duplicarlas en local.
 *
 * Si Firebase no está disponible (modo offline-only), todos los métodos
 * son no-ops y el flow emite lista vacía.
 */
class SolicitudRepository(
    private val firestore: FirebaseFirestore?,
    private val alumnoRepository: AlumnoRepository
) {
    /**
     * Emite la lista de solicitudes pendientes ordenadas de más reciente a
     * más antigua. Usa un snapshot listener para que cambios remotos (una
     * solicitud nueva mientras el instructor mira la pantalla) lleguen al
     * instante. Si no hay usuario autenticado emite lista vacía.
     */
    fun observar(): Flow<List<SolicitudAlumno>> = callbackFlow {
        val fs = firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (fs == null || uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val reg: ListenerRegistration = fs.collection("alumnos_pendientes")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap.documents.mapNotNull { doc ->
                  runCatching {
                    // Los datos vienen de un formulario PÚBLICO: aunque las
                    // reglas de Firestore ya acotan tamaños, acotamos otra vez
                    // aquí (defensa en profundidad) antes de mostrarlos o
                    // convertirlos en un alumno real.
                    val nombre = (doc.getString("nombre") ?: return@runCatching null)
                        .trim().take(80)
                    if (nombre.isEmpty()) return@runCatching null
                    SolicitudAlumno(
                        id = doc.id,
                        nombre = nombre,
                        telefono = (doc.getString("telefono") ?: "")
                            .filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                            .take(20),
                        direccion = (doc.getString("direccion") ?: "").trim().take(120),
                        profesion = (doc.getString("profesion") ?: "").trim().take(60),
                        cedula = (doc.getString("cedula") ?: "").trim().take(20),
                        fechaExpedicion = (doc.getString("fechaExpedicion") ?: "").trim().take(20),
                        categoriaCarro = (doc.getString("categoriaCarro") ?: "").trim().take(4),
                        categoriaMoto = (doc.getString("categoriaMoto") ?: "").trim().take(4),
                        modalidad = runCatching {
                            ModalidadAlumno.valueOf(
                                doc.getString("modalidad") ?: "NORMAL"
                            )
                        }.getOrDefault(ModalidadAlumno.NORMAL),
                        // serverTimestamp puede llegar null la primera vez
                        // que el doc se materializa (latency compensation):
                        // usamos `now` como fallback solo para ordenar.
                        createdAt = doc.getTimestamp("createdAt")?.toDate()?.time
                            ?: System.currentTimeMillis(),
                        paqueteClases = doc.getLong("paqueteClases")?.toInt()
                            ?.takeIf { it in PaquetesClases.MIN_CLASES..PaquetesClases.MAX_CLASES }
                            ?: 0
                    )
                  }.onFailure {
                      // Campo de tipo raro: se descarta el doc, no se tumba la app.
                      Log.w("SolicitudRepo", "Solicitud malformada ${doc.id}: descartada", it)
                  }.getOrNull()
                }.sortedByDescending { it.createdAt }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Convierte la solicitud en un `AlumnoEntity` real (que el SyncWorker
     * subirá a Firestore en su próxima corrida) y borra el doc pendiente.
     * Si el borrado remoto falla pero la creación local salió, devolvemos
     * éxito de todas formas: el instructor verá al alumno nuevo en la lista
     * y la solicitud reaparecerá hasta el próximo intento de borrado.
     */
    suspend fun aprobar(solicitud: SolicitudAlumno): Long {
        val nuevoId = alumnoRepository.guardar(
            AlumnoEntity(
                nombre = solicitud.nombre,
                telefono = solicitud.telefono,
                // La dirección del formulario web llega como la escribió el
                // alumno; se guarda en el formato estándar para que el mapa la
                // encuentre (ver DireccionColombia).
                direccion = DireccionColombia.normalizar(solicitud.direccion),
                profesion = solicitud.profesion,
                cedula = solicitud.cedula,
                fechaExpedicion = solicitud.fechaExpedicion,
                categoriaCarro = solicitud.categoriaCarro,
                categoriaMoto = solicitud.categoriaMoto,
                modalidad = solicitud.modalidad,
                // El paquete va a las clases de moto solo si se inscribió
                // únicamente a moto; si no, a carro. Se ajusta en su ficha.
                clasesAsignadasCarro = if (paqueteEsDeMoto(solicitud)) 0 else solicitud.paqueteClases,
                clasesAsignadasMoto = if (paqueteEsDeMoto(solicitud)) solicitud.paqueteClases else 0
            )
        )
        runCatching {
            firestore?.collection("alumnos_pendientes")
                ?.document(solicitud.id)?.delete()?.await()
        }
        return nuevoId
    }

    private fun paqueteEsDeMoto(s: SolicitudAlumno): Boolean =
        s.categoriaMoto.isNotBlank() && s.categoriaCarro.isBlank()

    /** Borra la solicitud sin crear ningún alumno. */
    suspend fun rechazar(solicitud: SolicitudAlumno) {
        runCatching {
            firestore?.collection("alumnos_pendientes")
                ?.document(solicitud.id)?.delete()?.await()
        }
    }
}
