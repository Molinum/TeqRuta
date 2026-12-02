package com.teqmed.teqruta.data.remote.cne

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Cliente HTTP hacia la API de la CNE, separado del que habla con el servidor de TeqRuta. */
object CneClient {

    private const val URL = "https://api.cne.cl/"

    val api: CneApi by lazy {
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            // La lista nacional pesa unos 3 MB, por eso el tiempo de lectura es más generoso
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CneApi::class.java)
    }
}
