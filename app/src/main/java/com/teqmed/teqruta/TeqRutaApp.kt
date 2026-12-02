package com.teqmed.teqruta

import android.app.Application
import com.teqmed.teqruta.data.remote.ApiClient
import com.teqmed.teqruta.data.remote.DatosRemotos
import com.teqmed.teqruta.data.remote.cne.CneClient
import com.teqmed.teqruta.data.repository.AdminRepository
import com.teqmed.teqruta.data.repository.AuthRepository
import com.teqmed.teqruta.data.repository.CatalogoRepository
import com.teqmed.teqruta.data.repository.FotoRepository
import com.teqmed.teqruta.data.repository.JornadaRepository
import com.teqmed.teqruta.data.repository.PrecioOficialRepository
import com.teqmed.teqruta.data.repository.ReporteRepository
import com.teqmed.teqruta.device.LocationProvider

/**
 * Punto único donde se crean los repositorios (inyección de dependencias manual). Los
 * ViewModels los reciben a través de ViewModelFactory.
 *
 * Todos los datos se leen y escriben a través de la API REST ([DatosRemotos]). La base local
 * Room (data/local) queda en el proyecto pero la app no la usa por ahora.
 */
class TeqRutaApp : Application() {

    val datos by lazy { DatosRemotos { ApiClient.api } }

    val authRepository by lazy { AuthRepository { ApiClient.api } }

    val catalogoRepository by lazy { CatalogoRepository(datos) }

    val fotoRepository by lazy { FotoRepository { ApiClient.api } }

    val jornadaRepository by lazy { JornadaRepository(datos, catalogoRepository, fotoRepository) }

    val reporteRepository by lazy { ReporteRepository(datos) }

    val adminRepository by lazy { AdminRepository({ ApiClient.api }, datos) }

    /** Precio oficial de los combustibles desde la API externa de la CNE (no pasa por el servidor propio). */
    val precioOficialRepository by lazy {
        PrecioOficialRepository({ CneClient.api }, BuildConfig.CNE_EMAIL, BuildConfig.CNE_PASSWORD)
    }

    val locationProvider by lazy { LocationProvider(this) }
}
