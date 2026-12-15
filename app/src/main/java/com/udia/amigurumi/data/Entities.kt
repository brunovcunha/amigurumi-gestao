package com.udia.amigurumi.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

// Todo valor em dinheiro é guardado em CENTAVOS (Long): R$ 12,50 = 1250

enum class Category(val label: String) {
    BIJUTERIAS("Bijuterias"), ACO_INOXIDAVEL("Aço inoxidável"),
    FOLHEADOS("Folheados"), AMIGURUMIS("Amigurumis"), OUTROS("Outros")
}

enum class PaymentMethod(val label: String) {
    DINHEIRO("Dinheiro"), PIX("PIX"), CREDITO("Crédito"), DEBITO("Débito"), OUTROS("Outros")
}

enum class SaleStatus { COMPLETED, CANCELLED }

@Entity(tableName = "product")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val imagePath: String? = null,
    val category: Category,
    val costPrice: Long,
    val salePrice: Long,
    val stockQuantity: Int,
    val minimumStock: Int,
    val archived: Boolean = false
)

@Entity(tableName = "sale")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val totalAmount: Long, // valor final, já com desconto
    val discount: Long,
    val paymentMethod: PaymentMethod,
    val status: SaleStatus = SaleStatus.COMPLETED,
    val cancellationDate: Long? = null,
    val customerName: String? = null
)

@Entity(
    tableName = "sale_item",
    foreignKeys = [
        ForeignKey(entity = Sale::class, parentColumns = ["id"], childColumns = ["saleId"]),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"])
    ],
    indices = [Index("saleId"), Index("productId")]
)
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val unitPrice: Long,
    val unitCost: Long,
    val subtotal: Long
)
