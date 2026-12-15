package com.udia.amigurumi.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction

data class Snapshot(val products: List<Product>, val sales: List<Sale>, val items: List<SaleItem>)

@Dao
interface BackupDao {
    @Query("SELECT * FROM product") suspend fun products(): List<Product>
    @Query("SELECT * FROM sale") suspend fun sales(): List<Sale>
    @Query("SELECT * FROM sale_item") suspend fun items(): List<SaleItem>

    @Query("DELETE FROM sale_item") suspend fun clearItems()
    @Query("DELETE FROM sale") suspend fun clearSales()
    @Query("DELETE FROM product") suspend fun clearProducts()

    @Insert suspend fun insertProducts(list: List<Product>)
    @Insert suspend fun insertSales(list: List<Sale>)
    @Insert suspend fun insertItems(list: List<SaleItem>)

    // Leitura das três tabelas em um único instante, para o backup ser consistente
    @Transaction
    suspend fun snapshot(): Snapshot = Snapshot(products(), sales(), items())

    // Troca TODOS os dados de uma vez; se algo falhar, nada muda
    @Transaction
    suspend fun replaceAll(products: List<Product>, sales: List<Sale>, items: List<SaleItem>) {
        clearItems(); clearSales(); clearProducts()
        insertProducts(products); insertSales(sales); insertItems(items)
    }
}
