package com.carlostamayo.clasealvolante.domain.agenda

/**
 * La configuración de agenda del instructor tal como se respalda en la nube:
 * horario por día, días y rangos congelados, mínimo de clases por reserva, margen entre alumnos, duración de clase y
 * cuándo se ofrece cada tipo. Va en el campo `agenda` de
 * `configuraciones/{uid}` para que sobreviva a reinstalar la app, borrar
 * datos o cambiar de celular.
 *
 * [actualizadoEn] es la hora (epoch millis) del último cambio hecho por el
 * instructor; sirve para saber qué copia es la más nueva.
 */
data class AgendaGuardada(
    /** [HorarioSemanal.aTexto]. */
    val horario: String,
    /** Fechas ISO separadas por coma, como las guarda el teléfono. */
    val diasCongelados: String,
    val margenMinutos: Int,
    val minutosPorClase: Int,
    /** Tipo de vehículo (nombre del enum) → modo de oferta (nombre del enum). */
    val modos: Map<String, String>,
    val actualizadoEn: Long,
    /**
     * Horas congeladas de días puntuales ("2026-10-08@13|14,…"). Opcional:
     * las copias de antes no lo traen.
     */
    val horasCongeladas: String = "",
    /** [HorarioSemanal.OPCIONES_PASO_INICIO]. Las copias de antes no lo traen. */
    val pasoInicioMinutos: Int = HorarioSemanal.PASO_INICIO_PREDETERMINADO,
    /** [LimitesReserva.OPCIONES_MIN_CLASES]. Las copias de antes no lo traen. */
    val minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
    /** Agenda por bloques ([BloquesAgenda]). Las copias de antes no lo traen. */
    val porBloques: Boolean = false,
    /** [LimitesReserva.opcionesTopeDiario]. Las copias de antes no lo traen. */
    val topeDiario: Int = LimitesReserva.SIN_TOPE_DIARIO
) {
    fun aMapa(): Map<String, Any> = mapOf(
        CAMPO_VERSION to VERSION,
        CAMPO_HORARIO to horario,
        CAMPO_DIAS to diasCongelados,
        CAMPO_MARGEN to margenMinutos,
        CAMPO_MINUTOS to minutosPorClase,
        CAMPO_MODOS to modos,
        CAMPO_ACTUALIZADO to actualizadoEn,
        CAMPO_HORAS to horasCongeladas,
        CAMPO_PASO to pasoInicioMinutos,
        CAMPO_MIN_CLASES to minClasesPorReserva,
        CAMPO_POR_BLOQUES to porBloques,
        CAMPO_TOPE_DIARIO to topeDiario
    )

    companion object {
        /** Sube si algún día cambia la forma de guardar, para poder migrar. */
        const val VERSION = 1

        private const val CAMPO_VERSION = "version"
        private const val CAMPO_HORARIO = "horario"
        private const val CAMPO_DIAS = "diasCongelados"
        private const val CAMPO_MARGEN = "margenMinutos"
        private const val CAMPO_MINUTOS = "minutosPorClase"
        private const val CAMPO_MODOS = "modos"
        private const val CAMPO_ACTUALIZADO = "actualizadoEn"
        private const val CAMPO_HORAS = "horasCongeladas"
        private const val CAMPO_PASO = "pasoInicioMinutos"
        private const val CAMPO_MIN_CLASES = "minClasesPorReserva"
        private const val CAMPO_POR_BLOQUES = "porBloques"
        private const val CAMPO_TOPE_DIARIO = "topeDiario"

        /**
         * Lee lo que vino de Firestore. Devuelve null si no hay agenda o si
         * viene incompleta: mejor no tocar lo del teléfono que pisarlo con
         * datos a medias. Firestore entrega los números como Long.
         */
        fun deMapa(mapa: Map<*, *>?): AgendaGuardada? {
            if (mapa == null) return null
            val horario = mapa[CAMPO_HORARIO] as? String ?: return null
            if (HorarioSemanal.deTexto(horario).estaVacio()) return null
            val actualizado = (mapa[CAMPO_ACTUALIZADO] as? Number)?.toLong() ?: return null
            val minimo = LimitesReserva.minClasesValido(
                (mapa[CAMPO_MIN_CLASES] as? Number)?.toInt()
                    ?: LimitesReserva.MIN_CLASES_POR_RESERVA
            )
            return AgendaGuardada(
                horario = horario,
                diasCongelados = mapa[CAMPO_DIAS] as? String ?: "",
                margenMinutos = (mapa[CAMPO_MARGEN] as? Number)?.toInt() ?: 0,
                minutosPorClase = (mapa[CAMPO_MINUTOS] as? Number)?.toInt()
                    ?: HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
                modos = (mapa[CAMPO_MODOS] as? Map<*, *>).orEmpty()
                    .mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                    .toMap(),
                actualizadoEn = actualizado,
                horasCongeladas = mapa[CAMPO_HORAS] as? String ?: "",
                pasoInicioMinutos = HorarioSemanal.pasoInicioValido(
                    (mapa[CAMPO_PASO] as? Number)?.toInt()
                        ?: HorarioSemanal.PASO_INICIO_PREDETERMINADO
                ),
                minClasesPorReserva = minimo,
                porBloques = mapa[CAMPO_POR_BLOQUES] as? Boolean ?: false,
                topeDiario = LimitesReserva.topeDiarioValido(
                    (mapa[CAMPO_TOPE_DIARIO] as? Number)?.toInt()
                        ?: LimitesReserva.SIN_TOPE_DIARIO,
                    minimo
                )
            )
        }
    }
}

/** Qué hacer al comparar la copia del teléfono con la de la nube. */
enum class AccionAgenda { SUBIR, BAJAR, NADA }

/**
 * Gana la copia más reciente. [local] es 0 si el teléfono nunca guardó nada
 * (app recién instalada o datos borrados): entonces, si hay algo en la nube,
 * se baja. Si la nube está vacía y el teléfono tampoco tiene cambios, no se
 * sube el horario predeterminado.
 */
fun decidirAgenda(local: Long, remoto: Long?): AccionAgenda = when {
    remoto == null -> if (local > 0) AccionAgenda.SUBIR else AccionAgenda.NADA
    local > remoto -> AccionAgenda.SUBIR
    remoto > local -> AccionAgenda.BAJAR
    else -> AccionAgenda.NADA
}
