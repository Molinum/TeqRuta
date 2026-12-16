package com.teqmed.teqruta.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import com.teqmed.teqruta.data.remote.TeqRutaApi
import com.teqmed.teqruta.data.sync.ReglasSincronizacion
import com.teqmed.teqruta.device.PhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.RequestBody
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/** Fotos del odómetro: el sincronizador las sube reducidas y las pantallas las cargan para mostrarlas. */
class FotoRepository(private val api: () -> TeqRutaApi) {

    /** Fotos ya descargadas, para no volver a pedirlas al recorrer el detalle de una jornada. */
    private val descargadas = LruCache<String, Bitmap>(20)

    /** Reduce y sube la foto tomada en [rutaLocal]; devuelve el nombre con que quedó en el servidor. */
    suspend fun subir(rutaLocal: String): String = withContext(Dispatchers.IO) {
        val jpeg = PhotoStorage.reducir(rutaLocal)
        api().subirFoto(RequestBody.create(MediaType.get("image/jpeg"), jpeg)).nombre
    }

    /** Borra la copia del teléfono una vez que la foto quedó en el servidor. */
    suspend fun borrarLocal(rutaLocal: String) {
        withContext(Dispatchers.IO) { File(rutaLocal).delete() }
    }

    /**
     * La foto [nombre]: del teléfono si aún no se sube (es una ruta local) o descargada del
     * servidor. Null si no se pudo leer.
     */
    suspend fun cargar(nombre: String): Bitmap? {
        descargadas.get(nombre)?.let { return it }
        return try {
            withContext(Dispatchers.IO) {
                if (ReglasSincronizacion.esFotoLocal(nombre)) {
                    BitmapFactory.decodeFile(nombre)
                } else {
                    val bytes = api().foto(nombre).bytes()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }?.also { descargadas.put(nombre, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TeqRutaFotos", "No se pudo descargar la foto $nombre", e)
            null
        }
    }
}
