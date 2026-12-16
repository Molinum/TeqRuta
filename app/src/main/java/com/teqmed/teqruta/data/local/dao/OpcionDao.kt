package com.teqmed.teqruta.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.teqmed.teqruta.data.local.entity.Opcion
import kotlinx.coroutines.flow.Flow

@Dao
interface OpcionDao {
    @Upsert
    suspend fun upsertTodas(items: List<Opcion>)

    @Query("SELECT * FROM opciones ORDER BY orden")
    fun observarTodas(): Flow<List<Opcion>>
}
