package com.carlostamayo.clasealvolante.util

import com.carlostamayo.clasealvolante.domain.cuenta.SaldoDinero
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.domain.etapas.EtapaAlumno
import com.carlostamayo.clasealvolante.domain.etapas.fechasDeEtapas
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Genera un reporte PDF con el historial completo del alumno (datos, dinero,
 * checklist de etapas, teoría y clases) y lo comparte con ACTION_SEND.
 * Texto plano paginado en A4 — sin fotos, para que el archivo sea liviano y
 * se pueda enviar por WhatsApp sin problema.
 */
object ReportePdf {

    private val LOCALE_CO = Locale("es", "CO")
    private val fmtFecha = SimpleDateFormat("dd MMM yyyy", LOCALE_CO)
    private val fmtFechaHora = SimpleDateFormat("EEE dd MMM yyyy, hh:mm a", LOCALE_CO)

    // A4 en puntos (72 dpi)
    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 40f
    private const val INTERLINEADO = 16f

    fun generarYCompartir(
        context: Context,
        alumno: AlumnoEntity,
        sesiones: List<SesionConDetalle>,
        clasesTeoria: List<ClaseTeoriaEntity>,
        totalPagado: Long
    ) {
        val archivo = runCatching {
            generar(context, alumno, sesiones, clasesTeoria, totalPagado)
        }.getOrElse {
            Toast.makeText(context, "No se pudo generar el PDF", Toast.LENGTH_LONG).show()
            return
        }
        compartir(context, archivo, alumno.nombre)
    }

    private fun generar(
        context: Context,
        alumno: AlumnoEntity,
        sesiones: List<SesionConDetalle>,
        clasesTeoria: List<ClaseTeoriaEntity>,
        totalPagado: Long
    ): File {
        val doc = PdfDocument()
        val escritor = EscritorPaginado(doc)

        escritor.titulo("Reporte del alumno — Clase al Volante")
        escritor.texto("Generado: ${fmtFechaHora.format(Date())}", gris = true)
        escritor.espacio()

        // --- Datos personales ---
        escritor.seccion("Datos del alumno")
        escritor.texto("Nombre: ${alumno.nombre}")
        if (alumno.telefono.isNotBlank()) escritor.texto("Teléfono: ${alumno.telefono}")
        if (alumno.direccion.isNotBlank()) escritor.texto("Dirección: ${alumno.direccion}")
        if (alumno.profesion.isNotBlank()) escritor.texto("Profesión: ${alumno.profesion}")
        val categorias = buildList {
            if (alumno.categoriaCarro.isNotBlank()) add("Carro ${alumno.categoriaCarro}")
            if (alumno.categoriaMoto.isNotBlank()) add("Moto ${alumno.categoriaMoto}")
        }
        if (categorias.isNotEmpty()) escritor.texto("Categoría(s): ${categorias.joinToString(" · ")}")
        if (alumno.createdAt > 0) {
            escritor.texto("Fecha de registro: ${fmtFecha.format(Date(alumno.createdAt))}")
        }
        escritor.espacio()

        // --- Dinero ---
        val dinero = SaldoDinero(alumno.valorPaquete, totalPagado)
        if (dinero.hayMovimiento) {
            escritor.seccion("Pagos")
            val cop = NumberFormat.getCurrencyInstance(LOCALE_CO)
                .apply { maximumFractionDigits = 0 }
            if (alumno.valorPaquete > 0) {
                escritor.texto("Valor del paquete: ${cop.format(alumno.valorPaquete)}")
            }
            escritor.texto("Total pagado: ${cop.format(totalPagado)}")
            if (dinero.tienePaquete) {
                escritor.texto(
                    if (dinero.pagadoCompleto) "Paquete pagado por completo."
                    else "Saldo pendiente: ${cop.format(dinero.saldo)}"
                )
            }
            escritor.espacio()
        }

        // --- Checklist de etapas ---
        escritor.seccion("Avance del proceso")
        val fechasEtapas = fechasDeEtapas(alumno.etapasFechas)
        EtapaAlumno.TODAS.forEach { etapa ->
            val hecha = etapa.completadaEn(alumno.etapas)
            val marca = if (hecha) "[X]" else "[ ]"
            val fecha = fechasEtapas[etapa.orden]
                ?.let { "  —  ${fmtFecha.format(Date(it))}" } ?: ""
            escritor.texto("$marca ${etapa.orden}. ${etapa.titulo}$fecha")
        }
        escritor.espacio()

        // --- Teoría ---
        if (clasesTeoria.isNotEmpty()) {
            escritor.seccion("Teoría y taller")
            clasesTeoria
                .sortedWith(compareBy({ it.tipo }, { it.fase }, { it.numeroClase }))
                .forEach { c ->
                    val fase = if (c.fase == FaseTeoria.TEORIA) "Teoría" else "Taller"
                    val tipo = if (c.tipo == TipoVehiculo.MOTO) "Moto" else "Carro"
                    escritor.texto(
                        "$fase $tipo · Clase ${c.numeroClase}: módulo " +
                            "${c.numeroModulo}  —  ${fmtFecha.format(Date(c.fecha))}"
                    )
                }
            escritor.espacio()
        }

        // --- Historial de clases prácticas ---
        escritor.seccion("Clases prácticas (${sesiones.size})")
        if (alumno.clasesPreviasCarro + alumno.clasesPreviasMoto > 0) {
            escritor.texto(
                "Previas a la app: ${alumno.clasesPreviasCarro} de carro y " +
                    "${alumno.clasesPreviasMoto} de moto.",
                gris = true
            )
        }
        sesiones.sortedBy { it.sesion.fechaInicio }.forEach { d ->
            val s = d.sesion
            val tipo = if (s.tipoClase == TipoVehiculo.MOTO) "Moto" else "Carro"
            val estado = when (s.estado) {
                EstadoSesion.TOMADA -> "Tomada"
                EstadoSesion.CANCELADA -> "Cancelada"
                EstadoSesion.PROGRAMADA -> "Programada"
            }
            val evidencia = if (s.fotoEvidenciaPath != null || s.fotoEvidenciaDriveId != null)
                " · con evidencia" else ""
            escritor.texto(
                "${fmtFechaHora.format(Date(s.fechaInicio))} · $tipo · " +
                    "${s.numeroClases} clase(s) · $estado$evidencia"
            )
        }

        escritor.cerrar()

        val nombreSeguro = alumno.nombre.replace(Regex("[^A-Za-z0-9 _-]"), "_").trim()
        val archivo = File(context.filesDir, "reporte_$nombreSeguro.pdf")
        archivo.outputStream().use { doc.writeTo(it) }
        doc.close()
        return archivo
    }

    private fun compartir(context: Context, archivo: File, nombreAlumno: String) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", archivo
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Reporte de $nombreAlumno")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Compartir reporte PDF"))
        }.onFailure {
            Toast.makeText(context, "No hay app para compartir el PDF", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Escribe líneas de texto de arriba hacia abajo creando páginas nuevas
     * cuando se acaba el espacio. Suficiente para un reporte de texto plano.
     */
    private class EscritorPaginado(private val doc: PdfDocument) {
        private val pTitulo = Paint().apply {
            textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val pSeccion = Paint().apply {
            textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val pTexto = Paint().apply { textSize = 11f }
        private val pGris = Paint().apply { textSize = 10f; color = Color.GRAY }

        private var pagina: PdfDocument.Page? = null
        private var y = 0f
        private var numeroPagina = 0

        private fun asegurarEspacio(alturaLinea: Float) {
            if (pagina == null || y + alturaLinea > ALTO - MARGEN) {
                pagina?.let { doc.finishPage(it) }
                numeroPagina++
                pagina = doc.startPage(
                    PdfDocument.PageInfo.Builder(ANCHO, ALTO, numeroPagina).create()
                )
                y = MARGEN + 10f
            }
        }

        fun titulo(texto: String) {
            asegurarEspacio(26f)
            pagina!!.canvas.drawText(texto, MARGEN, y, pTitulo)
            y += 26f
        }

        fun seccion(texto: String) {
            asegurarEspacio(24f)
            pagina!!.canvas.drawText(texto, MARGEN, y, pSeccion)
            y += 20f
        }

        fun texto(texto: String, gris: Boolean = false) {
            // Corte simple por ancho: si la línea no cabe, se parte en palabras.
            val paint = if (gris) pGris else pTexto
            val anchoUtil = ANCHO - 2 * MARGEN
            var restante = texto
            while (restante.isNotEmpty()) {
                var corte = restante.length
                while (corte > 1 && paint.measureText(restante, 0, corte) > anchoUtil) {
                    val espacio = restante.lastIndexOf(' ', corte - 2)
                    corte = if (espacio > 0) espacio else corte - 1
                }
                asegurarEspacio(INTERLINEADO)
                pagina!!.canvas.drawText(
                    restante.substring(0, corte).trimEnd(), MARGEN, y, paint
                )
                y += INTERLINEADO
                restante = restante.substring(corte).trimStart()
            }
        }

        fun espacio() { y += 8f }

        fun cerrar() {
            pagina?.let { doc.finishPage(it) }
            pagina = null
        }
    }
}
