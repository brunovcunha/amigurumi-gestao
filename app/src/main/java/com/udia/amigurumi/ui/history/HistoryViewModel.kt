package com.udia.amigurumi.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udia.amigurumi.data.AppDatabase
import com.udia.amigurumi.data.Sale
import com.udia.amigurumi.data.SaleItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

enum class Period(val label: String) {
    TODAY("Hoje"), WEEK("7 dias"), MONTH("Este mês"), ALL("Tudo"), CUSTOM("Período…")
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val saleDao = AppDatabase.get(app).saleDao()

    val period = MutableStateFlow(Period.ALL)
    val custom = MutableStateFlow<Pair<Long, Long>?>(null) // início (inclusive) e fim (exclusive)
    val message = MutableStateFlow<String?>(null)

    val sales: StateFlow<List<Sale>> = combine(period, custom) { p, c -> rangeOf(p, c) }
        .flatMapLatest { (from, to) -> saleDao.observeSalesBetween(from, to) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun items(saleId: Long): List<SaleItem> = saleDao.items(saleId)

    /** O seletor de datas devolve meia-noite UTC; aqui vira o dia inteiro no fuso do celular. */
    fun setCustom(startUtc: Long, endUtc: Long?) {
        val zone = ZoneId.systemDefault()
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
        val first = day(startUtc)
        val last = day(endUtc ?: startUtc)
        custom.value = first.atStartOfDay(zone).toInstant().toEpochMilli() to
            last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        period.value = Period.CUSTOM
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

    private fun rangeOf(p: Period, c: Pair<Long, Long>?): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun start(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
        return when (p) {
            Period.TODAY -> start(today) to start(today.plusDays(1))
            Period.WEEK -> start(today.minusDays(6)) to start(today.plusDays(1))
            Period.MONTH -> start(today.withDayOfMonth(1)) to start(today.plusDays(1))
            Period.ALL -> 0L to Long.MAX_VALUE
            Period.CUSTOM -> c ?: (0L to Long.MAX_VALUE)
        }
    }
}
