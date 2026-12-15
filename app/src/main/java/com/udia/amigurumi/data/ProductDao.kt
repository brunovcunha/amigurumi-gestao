package com.udia.amigurumi.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    // Flow: a tela se atualiza sozinha quando o banco muda
    @Query("SELECT * FROM product WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<Product>>

    @Insert
    suspend fun insert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    // "Excluir" apenas arquiva, para preservar o histórico
    @Query("UPDATE product SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)
}
