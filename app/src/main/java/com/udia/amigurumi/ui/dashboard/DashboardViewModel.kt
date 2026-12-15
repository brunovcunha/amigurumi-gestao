package com.udia.amigurumi.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udia.amigurumi.data.AppDatabase
import com.udia.amigurumi.data.Product
import com.udia.amigurumi.data.Sale
import com.udia.amigurumi.data.SaleStatus
import com.udia.amigurumi.data.TopProduct
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DashboardUi(
    val month: LocalDate,
    val revenue: Long,          // faturamento do mês (vendas concluídas)
    val salesCount: Int,
    val averageTicket: Long,
    val grossProfit: Long,      // recebido - custo dos produtos vendidos
    val stockUnits: Int,
    val stockValue: Long,       // estoque x preço de custo
    val lowStock: List<Product>,
    val topProducts: List<TopProduct>,
    val recentSales: List<Sale>,
    val last7Days: List<Pair<LocalDate, Long>>
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val saleDao = db.saleDao()
    private val zone = ZoneId.systemDefault()
    private val today = MutableStateFlow(LocalDate.now(zone))

    /** Chamado ao abrir a aba Início, para o "mês atual" nunca ficar velho. */
    fun refresh() { today.value = LocalDate.now(zone) }

    private fun start(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

    val ui: StateFlow<DashboardUi?> = today.flatMapLatest { day ->
        val monthFirst = day.withDayOfMonth(1)
        val monthStart = start(monthFirst)
        val nextMonth = start(monthFirst.plusMonths(1))
        val weekStart = start(day.minusDays(6))
        combine(
            saleDao.observeSalesBetween(minOf(monthStart, weekStart), nextMonth),
            saleDao.observeCost(monthStart, nextMonth),
            saleDao.observeTopProducts(monthStart, nextMonth),
            db.productDao().observeActive(),
            saleDao.observeRecentCompleted(5)
        ) { sales, cost, top, products, recent ->
            val done = sales.filter { it.status == SaleStatus.COMPLETED }
            val month = done.filter { it.date >= monthStart }
            val revenue = month.sumOf { it.totalAmount }
            val count = month.size
            val byDay = done.groupBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() }
            DashboardUi(
                month = monthFirst,
                revenue = revenue,
                salesCount = count,
                averageTicket = if (count > 0) revenue / count else 0L,
                grossProfit = revenue - cost,
                stockUnits = products.sumOf { it.stockQuantity },
                stockValue = products.sumOf { it.stockQuantity * it.costPrice },
                lowStock = products.filter { it.stockQuantity <= it.minimumStock },
                topProducts = top,
                recentSales = recent,
                last7Days = (6 downTo 0).map { i ->
                    val d = day.minusDays(i.toLong())
                    d to (byDay[d]?.sumOf { it.totalAmount } ?: 0L)
                }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}
