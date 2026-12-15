package com.udia.amigurumi.ui.sales

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udia.amigurumi.data.AppDatabase
import com.udia.amigurumi.data.CartLine
import com.udia.amigurumi.data.PaymentMethod
import com.udia.amigurumi.data.Product
import com.udia.amigurumi.data.Sale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SaleViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val saleDao = db.saleDao()

    val products: StateFlow<List<Product>> = db.productDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Por enquanto só as últimas vendas; o histórico completo vem na etapa 5
    val recentSales: StateFlow<List<Sale>> = saleDao.observeSales().map { it.take(10) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Carrinho: id do produto -> quantidade
    val cart = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val discount = MutableStateFlow("")
    val customer = MutableStateFlow("")
    val saleDay = MutableStateFlow<Long?>(null) // dia escolhido (epochDay); null = hoje
    val payment = MutableStateFlow(PaymentMethod.DINHEIRO)
    val message = MutableStateFlow<String?>(null)

    fun setQuantity(p: Product, quantity: Int) {
        when {
            quantity <= 0 -> cart.value = cart.value - p.id
            quantity > p.stockQuantity -> message.value = "Só há ${p.stockQuantity} em estoque de ${p.name}"
            else -> cart.value = cart.value + (p.id to quantity)
        }
    }

    fun add(p: Product) = setQuantity(p, (cart.value[p.id] ?: 0) + 1)

    fun confirm(lines: List<CartLine>, discountCents: Long) {
        viewModelScope.launch {
            try {
                // Dia escolhido + hora atual, para manter a ordem natural das vendas do dia
                val date = saleDay.value?.let {
                    LocalDate.ofEpochDay(it).atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                saleDao.registerSale(lines, discountCents, payment.value, customer.value, date)
                cart.value = emptyMap()
                discount.value = ""
                customer.value = ""
                saleDay.value = null
                message.value = "Venda registrada!"
            } catch (e: IllegalStateException) {
                message.value = e.message
            } catch (e: IllegalArgumentException) {
                message.value = e.message
            } catch (e: Exception) {
                message.value = "Não foi possível registrar a venda"
            }
        }
    }

    fun cancel(saleId: Long) {
        viewModelScope.launch {
            try {
                saleDao.cancelSale(saleId)
                message.value = "Venda cancelada. O estoque foi devolvido."
            } catch (e: IllegalStateException) {
                message.value = e.message
            } catch (e: Exception) {
                message.value = "Não foi possível cancelar a venda"
            }
        }
    }
}
