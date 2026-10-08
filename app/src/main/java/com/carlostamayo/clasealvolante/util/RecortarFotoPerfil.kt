package com.carlostamayo.clasealvolante.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TAG = "RecortarFotoPerfil"
private const val LADO_FINAL = 512
private const val LADO_MAXIMO_ENTRADA = 1280
private const val ESPERA_MODELO_MS = 20_000L

/**
 * Prepara la foto de perfil: le quita el fondo con ML Kit (en el celular, la
 * foto no sale de ahí) y deja a la persona en un PNG cuadrado y transparente,
 * con la cabeza arriba y los hombros tocando el borde de abajo.
 *
 * Si no se puede quitar el fondo (modelo sin descargar, sin Play Services),
 * guarda la foto recortada al centro y devuelve `false`: la UI le pone
 * encima el color elegido para que siga combinando.
 *
 * @return `true` si la foto quedó sin fondo.
 */
suspend fun recortarFotoPerfil(context: Context, origen: Uri, destino: File): Boolean =
    withContext(Dispatchers.Default) {
        val foto = leerFoto(context, origen) ?: error("No se pudo abrir la imagen.")
        val sinFondo = runCatching { quitarFondo(context, foto) }
            .onFailure { Log.w(TAG, "No se pudo quitar el fondo: ${it.message}") }
            .getOrNull()
        val final = if (sinFondo != null) encuadrarPersona(sinFondo) else recorteCentral(foto)
        destino.parentFile?.mkdirs()
        destino.outputStream().use { final.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sinFondo != null
    }

/** Lee la foto ya girada según el EXIF (en Android 9+) y achicada a un tamaño manejable. */
private fun leerFoto(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val fuente = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(fuente) { decoder, info, _ ->
            val mayor = maxOf(info.size.width, info.size.height)
            if (mayor > LADO_MAXIMO_ENTRADA) {
                val escala = LADO_MAXIMO_ENTRADA.toFloat() / mayor
                decoder.setTargetSize((info.size.width * escala).toInt(), (info.size.height * escala).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
        }
    }
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
    var muestra = 1
    while (maxOf(limites.outWidth, limites.outHeight) / muestra > LADO_MAXIMO_ENTRADA) muestra *= 2
    val foto = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    } ?: return null
    // Antes de Android 9 hay que girarla a mano según el EXIF (las selfies vienen de lado).
    val grados = context.contentResolver.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } ?: 0f
    if (grados == 0f) return foto
    return Bitmap.createBitmap(foto, 0, 0, foto.width, foto.height, Matrix().apply { postRotate(grados) }, true)
}

/**
 * Si el segmentador falló una vez en este celular (pasa en emuladores x86 y en
 * equipos sin soporte de MediaPipe), no se vuelve a intentar en la sesión.
 */
@Volatile
private var segmentacionRota = false

/** La persona sola, con fondo transparente. Pide el modelo a Play Services si falta. */
private suspend fun quitarFondo(context: Context, foto: Bitmap): Bitmap {
    if (segmentacionRota) error("Este celular no puede quitar el fondo.")
    val opciones = SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
    val segmentador = SubjectSegmentation.getClient(opciones)
    withTimeout(ESPERA_MODELO_MS) {
        ModuleInstall.getClient(context)
            .installModules(ModuleInstallRequest.newBuilder().addApi(segmentador).build())
            .await()
    }
    val resultado = runCatching { segmentador.process(InputImage.fromBitmap(foto, 0)).await() }
        .getOrElse { e ->
            // No se llama close(): tras un fallo del grafo de MediaPipe, ML Kit lanza la
            // excepción en su propio hilo al liberarlo y cierra la app (no se puede atrapar).
            segmentacionRota = true
            throw e
        }
    segmentador.close()
    return resultado.foregroundBitmap ?: error("ML Kit no encontró a nadie en la foto.")
}

/**
 * Cuadrado del ancho de la persona, desde la coronilla hacia abajo, con un
 * margen arriba; la persona queda apoyada en el borde de abajo.
 */
private fun encuadrarPersona(sinFondo: Bitmap): Bitmap {
    val caja = cajaVisible(sinFondo) ?: return recorteCentral(sinFondo)
    val lado = caja.width()
    val alto = minOf(lado, caja.height())
    val recorte = Rect(caja.left, caja.top, caja.right, caja.top + alto)
    val salida = Bitmap.createBitmap(LADO_FINAL, LADO_FINAL, Bitmap.Config.ARGB_8888)
    val margen = (LADO_FINAL * 0.1f).toInt()
    val escala = (LADO_FINAL - margen).toFloat() / lado
    val anchoDestino = (lado * escala).toInt()
    val altoDestino = (alto * escala).toInt()
    val izquierda = (LADO_FINAL - anchoDestino) / 2
    val destino = Rect(izquierda, LADO_FINAL - altoDestino, izquierda + anchoDestino, LADO_FINAL)
    Canvas(salida).drawBitmap(sinFondo, recorte, destino, Paint(Paint.FILTER_BITMAP_FLAG))
    return salida
}

/** El rectángulo donde hay algo visible (alfa > 0). */
private fun cajaVisible(bmp: Bitmap): Rect? {
    val w = bmp.width
    val h = bmp.height
    val pixeles = IntArray(w * h)
    bmp.getPixels(pixeles, 0, w, 0, 0, w, h)
    var izq = w
    var arriba = h
    var der = -1
    var abajo = -1
    for (y in 0 until h) {
        for (x in 0 until w) {
            if ((pixeles[y * w + x] ushr 24) > 40) {
                if (x < izq) izq = x
                if (x > der) der = x
                if (y < arriba) arriba = y
                if (y > abajo) abajo = y
            }
        }
    }
    return if (der < 0) null else Rect(izq, arriba, der + 1, abajo + 1)
}

/** Cuadrado del centro, un poco hacia arriba (donde suele estar la cara). */
private fun recorteCentral(foto: Bitmap): Bitmap {
    val lado = minOf(foto.width, foto.height)
    val x = (foto.width - lado) / 2
    val y = ((foto.height - lado) / 3).coerceAtLeast(0)
    val cuadro = Bitmap.createBitmap(foto, x, y, lado, lado)
    return Bitmap.createScaledBitmap(cuadro, LADO_FINAL, LADO_FINAL, true)
}
