package com.teqmed.teqruta.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.teqmed.teqruta.data.local.dao.DestinoDao
import com.teqmed.teqruta.data.local.dao.JornadaDao
import com.teqmed.teqruta.data.local.dao.OpcionDao
import com.teqmed.teqruta.data.local.dao.TarifaDao
import com.teqmed.teqruta.data.local.dao.TramoDao
import com.teqmed.teqruta.data.local.dao.TrasladoDao
import com.teqmed.teqruta.data.local.dao.UsuarioDao
import com.teqmed.teqruta.data.local.dao.VehiculoDao
import com.teqmed.teqruta.data.local.entity.Destino
import com.teqmed.teqruta.data.local.entity.Jornada
import com.teqmed.teqruta.data.local.entity.Opcion
import com.teqmed.teqruta.data.local.entity.TarifaCombustible
import com.teqmed.teqruta.data.local.entity.Tramo
import com.teqmed.teqruta.data.local.entity.Traslado
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.local.entity.Vehiculo

@Database(
    entities = [
        Usuario::class,
        Vehiculo::class,
        Destino::class,
        Tramo::class,
        TarifaCombustible::class,
        Jornada::class,
        Traslado::class,
        Opcion::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    abstract fun vehiculoDao(): VehiculoDao
    abstract fun destinoDao(): DestinoDao
    abstract fun tramoDao(): TramoDao
    abstract fun tarifaDao(): TarifaDao
    abstract fun jornadaDao(): JornadaDao
    abstract fun trasladoDao(): TrasladoDao
    abstract fun opcionDao(): OpcionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Copia local de los datos: el catálogo que bajó del servidor y las jornadas del usuario,
         * incluidas las que se registraron sin conexión y aún no se envían. Parte vacía; se llena
         * con la primera sincronización después del login.
         */
        fun obtener(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "teqruta.db"
                )
                    // Si cambia el esquema se recrea la BD: el servidor tiene la copia oficial
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
