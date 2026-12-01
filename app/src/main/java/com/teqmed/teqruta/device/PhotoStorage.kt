package com.teqmed.teqruta.device

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Archivos de fotos del odómetro. La cámara guarda la foto en el almacenamiento interno de la
 * app; se reduce antes de subirla al servidor y luego se borra del teléfono.
 */
object PhotoStorage {

    /** Lado mayor de la foto subida: suficiente para leer el odómetro con ~200 KB por foto. */
    private const val LADO_MAXIMO = 1280
    private const val CALIDAD_JPEG = 80

    fun crearArchivo(context: Context): File {
        val carpeta = File(context.filesDir, "fotos").apply { mkdirs() }
        return File(carpeta, "odometro_${System.currentTimeMillis()}.jpg")
    }

    /** URI que la app de cámara puede escribir, a través del FileProvider. */
    fun uriPara(context: Context, archivo: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)

    /**
     * La foto en [ruta] como JPEG de a lo más [LADO_MAXIMO] px por lado, girada según su EXIF
     * (al decodificarla se pierde la orientación que indicó la cámara).
     */
    fun reducir(ruta: String): ByteArray {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, limites)
        require(limites.outWidth > 0) { "No se pudo leer la foto" }

        // inSampleSize reduce al decodificar (potencias de 2) sin cargar la foto completa en memoria
        var muestra = 1
        while (max(limites.outWidth, limites.outHeight) / (muestra * 2) >= LADO_MAXIMO) muestra *= 2
        val decodificada = BitmapFactory.decodeFile(ruta, BitmapFactory.Options().apply { inSampleSize = muestra })
            ?: throw IllegalArgumentException("No se pudo leer la foto")

        val escala = minOf(1f, LADO_MAXIMO.toFloat() / max(decodificada.width, decodificada.height))
        val matriz = Matrix().apply {
            postScale(escala, escala)
            postRotate(gradosSegunExif(ruta))
        }
        val final = Bitmap.createBitmap(decodificada, 0, 0, decodificada.width, decodificada.height, matriz, true)
        return ByteArrayOutputStream().use { salida ->
            final.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, salida)
            salida.toByteArray()
        }
    }

    private fun gradosSegunExif(ruta: String): Float =
        when (ExifInterface(ruta).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
}
