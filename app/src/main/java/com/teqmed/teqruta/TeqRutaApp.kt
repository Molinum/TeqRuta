package com.teqmed.teqruta

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.teqmed.teqruta.data.local.AppDatabase
import com.teqmed.teqruta.data.local.DatosLocales
import com.teqmed.teqruta.data.remote.ApiClient
import com.teqmed.teqruta.data.remote.cne.CneClient
import com.teqmed.teqruta.data.repository.AdminRepository
import com.teqmed.teqruta.data.repository.AuthRepository
import com.teqmed.teqruta.data.repository.CatalogoRepository
import com.teqmed.teqruta.data.repository.CuentaRepository
import com.teqmed.teqruta.data.repository.FotoRepository
import com.teqmed.teqruta.data.repository.JornadaRepository
import com.teqmed.teqruta.data.repository.PrecioOficialRepository
import com.teqmed.teqruta.data.repository.ReporteRepository
import com.teqmed.teqruta.data.sync.Sincronizador
import com.teqmed.teqruta.device.LocationProvider

/**
 * Punto único donde se crean los repositorios (inyección de dependencias manual). Los
 * ViewModels los reciben a través de ViewModelFactory.
 *
 * Dos almacenamientos: Room en el teléfono, que es lo que leen y escriben las pantallas, y la
 * base del servidor (API REST), que es la versión oficial y compartida. El [sincronizador] los
 * mantiene iguales.
 */
class TeqRutaApp : Application() {

    val db by lazy { AppDatabase.obtener(this) }

    private val prefs by lazy { getSharedPreferences("teqruta", Context.MODE_PRIVATE) }

    val fotoRepository by lazy { FotoRepository { ApiClient.api } }

    val sincronizador by lazy { Sincronizador(db, { ApiClient.api }, fotoRepository, prefs) }

    val datos by lazy { DatosLocales(db) { sincronizador.solicitar() } }

    val authRepository by lazy { AuthRepository({ ApiClient.api }, db.usuarioDao(), sincronizador, prefs) }

    val cuentaRepository by lazy { CuentaRepository({ ApiClient.api }, db.usuarioDao()) }

    val catalogoRepository by lazy { CatalogoRepository(datos) }

    val jornadaRepository by lazy { JornadaRepository(datos, catalogoRepository, sincronizador::ultimoKmRemoto) }

    val reporteRepository by lazy { ReporteRepository(datos) }

    val adminRepository by lazy { AdminRepository({ ApiClient.api }, datos, sincronizador) }

    /** Precio oficial de los combustibles desde la API externa de la CNE (no pasa por el servidor propio). */
    val precioOficialRepository by lazy {
        PrecioOficialRepository({ CneClient.api }, BuildConfig.CNE_EMAIL, BuildConfig.CNE_PASSWORD)
    }

    val locationProvider by lazy { LocationProvider(this) }

    override fun onCreate() {
        super.onCreate()
        // Al volver la conexión se envía lo que se registró sin red
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (sincronizador.usuarioId != null) sincronizador.solicitar()
                }
            }
        )
    }
}
