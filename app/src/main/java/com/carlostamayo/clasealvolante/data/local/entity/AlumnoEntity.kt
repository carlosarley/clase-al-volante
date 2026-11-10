package com.carlostamayo.clasealvolante.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.carlostamayo.clasealvolante.data.sync.SyncStatus

/**
 * Categoría de la persona almacenada en la tabla `alumnos`. Aunque la tabla
 * sigue llamándose así por compatibilidad histórica, ahora contiene tanto
 * alumnos como profesores (los profesores no tienen clases, dirección ni
 * paquete asignado: solo sirven como destinatarios de fotos en Registros).
 */
enum class TipoPersona { ALUMNO, PROFESOR }

/**
 * Modalidad del alumno:
 *  - NORMAL: sigue el proceso completo (checklist de 6 etapas) con el plan
 *    de teoría/taller correspondiente a su categoría.
 *  - REFUERZO: solo toma clases adicionales, no hace teoría/taller/examen/etc.
 *    En la UI no se le muestra checklist ni barra de progreso de etapas.
 *  - RECATEGORIZACION: ya tiene licencia y está actualizando categoría. Lleva
 *    checklist y barra de progreso, pero su plan teórico es fijo (5 teóricas,
 *    0 taller) sin importar la categoría destino.
 */
enum class ModalidadAlumno { NORMAL, REFUERZO, RECATEGORIZACION }

@Entity(tableName = "alumnos")
data class AlumnoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String,
    val direccion: String,
    val profesion: String,

    /** Número de documento (Cédula de Ciudadanía). Opcional. */
    val cedula: String = "",

    /** Fecha de expedición del documento. Opcional. */
    val fechaExpedicion: String = "",

    /** Notas libres del instructor sobre el alumno. */
    val notas: String = "",

    /**
     * Histórico de clases tomadas ANTES de empezar a usar la app.
     * Se conserva para compatibilidad con instalaciones previas (v3); el cálculo
     * nuevo usa [clasesPreviasCarro] + [clasesPreviasMoto].
     */
    @Deprecated("Usar clasesPreviasCarro / clasesPreviasMoto")
    val clasesPrevias: Int = 0,

    /** Clases de CARRO tomadas antes de la app. */
    val clasesPreviasCarro: Int = 0,

    /** Clases de MOTO tomadas antes de la app. */
    val clasesPreviasMoto: Int = 0,

    /**
     * Total de clases de CARRO que el alumno tiene asignadas (el paquete que
     * pagó). Incluye tanto las previas a la app como las que aún están por
     * tomarse. 0 si no se ha definido paquete.
     */
    val clasesAsignadasCarro: Int = 0,

    /** Total de clases de MOTO asignadas. */
    val clasesAsignadasMoto: Int = 0,

    /**
     * Valor total acordado del paquete en COP (0 = no definido). Se cruza con
     * los pagos registrados para calcular cuánto debe el alumno.
     */
    val valorPaquete: Long = 0,

    /**
     * Marca al alumno como "terminó" su proceso. Cuando es true el alumno
     * desaparece de la lista principal de Alumnos y se gestiona desde Registros.
     * No aplica para profesores (siempre `false`).
     */
    val terminado: Boolean = false,

    /**
     * ALUMNO (default) o PROFESOR. Los profesores se muestran en su propio
     * apartado de Registros y no aparecen en la pestaña Alumnos.
     */
    val tipo: TipoPersona = TipoPersona.ALUMNO,

    /**
     * Categoría de licencia de CARRO ("B1", "B2", "B3", "C1", "C2", "C3").
     * Vacío si el alumno no toma clases de carro. Un alumno puede tener
     * categoría de carro Y moto a la vez (toma las dos en paralelo).
     */
    val categoriaCarro: String = "",

    /** Categoría de licencia de MOTO ("A1", "A2"). Vacío si no aplica. */
    val categoriaMoto: String = "",

    /**
     * Modalidad del alumno. Los de [ModalidadAlumno.REFUERZO] no tienen
     * checklist de etapas: solo se les agendan clases. Default: NORMAL.
     */
    val modalidad: ModalidadAlumno = ModalidadAlumno.NORMAL,

    /**
     * Bitmask con las etapas del proceso completadas. Cada bit corresponde a
     * una de las 6 etapas (ver `EtapaAlumno`): Teoría, Taller, Examen Teórico,
     * Validación, Clases, Cierre. 0 = ninguna completada (en Teoría); 0b111111
     * (63) = todas completadas → "Terminado". Ignorado para REFUERZO.
     */
    val etapas: Int = 0,

    /**
     * Fecha en la que se marcó cada etapa del checklist, serializada como
     * "orden:millis" separados por ";" (ej. "1:1720000000000;3:1720100000000").
     * Se actualiza cada vez que se pulsa una etapa; al desmarcarla se borra
     * su fecha. Ver helpers en `EtapaAlumno.kt`.
     */
    val etapasFechas: String = "",

    /**
     * Instante en que se registró al alumno (cuando se llenó el formulario,
     * ya sea en la app o aprobando una solicitud web). 0 para alumnos creados
     * antes de que existiera este campo — la UI lo oculta en ese caso.
     */
    val createdAt: Long = System.currentTimeMillis(),

    /**
     * Instante en el que se marcó al alumno como terminado, o null si sigue
     * activo. Se usa en Pagos para listar los alumnos que terminaron en un
     * mes concreto.
     */
    val terminadoAt: Long? = null,

    /**
     * Token secreto del link personal de agenda
     * (`/agenda?ref=<uid>&t=<token>`). Solo quien lo tenga puede apartar clase,
     * y la página sabe qué categorías mostrarle. Vacío hasta que el instructor
     * le manda el link por primera vez.
     *
     * Se genera en el teléfono, nunca en la web, y se publica en
     * `accesos_agenda/{token}` sin datos sensibles.
     */
    val tokenAgenda: String = "",

    // --- Metadatos de sincronización ---
    val firebaseId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis()
)
