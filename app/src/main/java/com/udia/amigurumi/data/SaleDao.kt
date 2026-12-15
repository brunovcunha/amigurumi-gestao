package com.udia.amigurumi.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

data class CartLine(val productId: Long, val quantity: Int)

data class TopProduct(val productName: String, val quantity: Int)

@Dao
interface SaleDao {
    @Query("SELECT * FROM sale ORDER BY date DESC")
    fun observeSales(): Flow<List<Sale>>

    // Vendas dentro de um período: de (inclusive) até (exclusive), em milissegundos
    @Query("SELECT * FROM sale WHERE date >= :from AND date < :to ORDER BY date DESC")
    fun observeSalesBetween(from: Long, to: Long): Flow<List<Sale>>

    @Query("SELECT * FROM sale WHERE status = 'COMPLETED' ORDER BY date DESC LIMIT :limit")
    fun observeRecentCompleted(limit: Int): Flow<List<Sale>>

    // Custo dos produtos das vendas concluídas no período (para o lucro bruto)
    @Query("""SELECT COALESCE(SUM(si.unitCost * si.quantity), 0) FROM sale_item si
        JOIN sale s ON s.id = si.saleId
        WHERE s.status = 'COMPLETED' AND s.date >= :from AND s.date < :to""")
    fun observeCost(from: Long, to: Long): Flow<Long>

    @Query("""SELECT si.productName AS productName, SUM(si.quantity) AS quantity FROM sale_item si
        JOIN sale s ON s.id = si.saleId
        WHERE s.status = 'COMPLETED' AND s.date >= :from AND s.date < :to
        GROUP BY si.productId ORDER BY quantity DESC LIMIT 5""")
    fun observeTopProducts(from: Long, to: Long): Flow<List<TopProduct>>

    @Query("SELECT * FROM sale_item WHERE saleId = :saleId")
    suspend fun items(saleId: Long): List<SaleItem>

    @Query("SELECT * FROM product WHERE id = :id AND archived = 0")
    suspend fun product(id: Long): Product?

    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert
    suspend fun insertItems(items: List<SaleItem>)

    // Só baixa se houver estoque; devolve quantas linhas mudaram
    @Query("UPDATE product SET stockQuantity = stockQuantity - :quantity WHERE id = :id AND stockQuantity >= :quantity")
    suspend fun removeStock(id: Long, quantity: Int): Int

    @Query("UPDATE product SET stockQuantity = stockQuantity + :quantity WHERE id = :id")
    suspend fun addStock(id: Long, quantity: Int)

    // Só cancela venda concluída, então não há cancelamento duplo
    @Query("UPDATE sale SET status = 'CANCELLED', cancellationDate = :date WHERE id = :id AND status = 'COMPLETED'")
    suspend fun markCancelled(id: Long, date: Long): Int

    // Qualquer erro dentro da transação desfaz tudo
    @Transaction
    suspend fun registerSale(
        lines: List<CartLine>, discount: Long, payment: PaymentMethod, customerName: String? = null, date: Long? = null
    ): Long {
        require(lines.isNotEmpty()) { "A venda não tem produtos" }
        val items = lines.map { line ->
            require(line.quantity > 0) { "Quantidade inválida" }
            val p = requireNotNull(product(line.productId)) { "Produto não encontrado" }
            check(removeStock(p.id, line.quantity) == 1) { "Estoque insuficiente de ${p.name}" }
            SaleItem(
                saleId = 0, productId = p.id, productName = p.name, quantity = line.quantity,
                unitPrice = p.salePrice, unitCost = p.costPrice,
                subtotal = p.salePrice * line.quantity
            )
        }
        require(date == null || date <= System.currentTimeMillis()) { "A data da venda não pode ser futura" }
        val gross = items.sumOf { it.subtotal }
        require(discount in 0..gross) { "Desconto inválido" }
        val saleId = insertSale(
            Sale(date = date ?: System.currentTimeMillis(), totalAmount = gross - discount,
                discount = discount, paymentMethod = payment,
                customerName = customerName?.trim()?.takeIf { it.isNotEmpty() })
        )
        insertItems(items.map { it.copy(saleId = saleId) })
        return saleId
    }

    @Transaction
    suspend fun cancelSale(saleId: Long) {
        check(markCancelled(saleId, System.currentTimeMillis()) == 1) { "Esta venda já foi cancelada" }
        items(saleId).forEach { addStock(it.productId, it.quantity) }
    }
}
