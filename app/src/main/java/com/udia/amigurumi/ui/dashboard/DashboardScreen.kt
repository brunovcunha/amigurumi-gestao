package com.udia.amigurumi.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.udia.amigurumi.ui.formatDateTime
import com.udia.amigurumi.ui.formatMoney
import com.udia.amigurumi.ui.theme.AmbarAlerta
import com.udia.amigurumi.ui.theme.VerdeClaro
import com.udia.amigurumi.ui.theme.VerdeEscuro
import com.udia.amigurumi.ui.theme.VerdeFaturamento
import com.udia.amigurumi.ui.theme.VerdeSuave
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(vm: DashboardViewModel, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { vm.refresh() }
    val ui = vm.ui.collectAsState().value ?: return

    val monthName = ui.month.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale("pt", "BR")))
        .replaceFirstChar { it.uppercase() }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VerdeSuave)) {
                Column(Modifier.padding(20.dp).fillMaxWidth()) {
                    Text("Faturamento · $monthName", style = MaterialTheme.typography.bodyMedium)
                    Text(formatMoney(ui.revenue), style = MaterialTheme.typography.headlineMedium, color = VerdeEscuro)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Vendas no mês", ui.salesCount.toString(), Modifier.weight(1f))
                StatCard("Ticket médio", formatMoney(ui.averageTicket), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Lucro bruto estimado", formatMoney(ui.grossProfit), Modifier.weight(1f), valueColor = if (ui.grossProfit >= 0) VerdeEscuro else Color.Unspecified)
                StatCard("Valor do estoque", formatMoney(ui.stockValue), Modifier.weight(1f))
            }
        }
        item { StatCard("Produtos em estoque", "${ui.stockUnits} un.", Modifier.fillMaxWidth()) }

        item {
            Section("Últimos 7 dias") {
                val max = ui.last7Days.maxOf { it.second }
                Row(
                    Modifier.fillMaxWidth().height(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ui.last7Days.forEachIndexed { i, (date, value) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (value > 0) Text("${value / 100}", style = MaterialTheme.typography.labelSmall)
                            val fraction = if (max > 0) value.toFloat() / max else 0f
                            Box(
                                Modifier.fillMaxWidth().height((90.dp * fraction).coerceAtLeast(3.dp))
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (i == 6) VerdeFaturamento else VerdeClaro)
                            )
                            Text(date.format(DateTimeFormatter.ofPattern("dd/MM")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Valores em reais, vendas concluídas.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            Section("Mais vendidos do mês") {
                if (ui.topProducts.isEmpty()) Muted("Nenhuma venda neste mês ainda.")
                val maxQty = ui.topProducts.maxOfOrNull { it.quantity } ?: 1
                ui.topProducts.forEach { t ->
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t.productName, Modifier.weight(1f), maxLines = 1)
                            Text("${t.quantity} un.")
                        }
                        LinearProgressIndicator(
                            progress = { t.quantity.toFloat() / maxQty },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            color = VerdeFaturamento,
                            trackColor = VerdeSuave
                        )
                    }
                }
            }
        }

        item {
            Section("Estoque baixo") {
                if (ui.lowStock.isEmpty()) Muted("Tudo certo com o estoque.")
                ui.lowStock.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(p.name, Modifier.weight(1f), maxLines = 1)
                        Text("${p.stockQuantity} (mín. ${p.minimumStock})", color = AmbarAlerta)
                    }
                }
            }
        }

        item {
            Section("Últimas vendas") {
                if (ui.recentSales.isEmpty()) Muted("Nenhuma venda ainda.")
                ui.recentSales.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${s.customerName?.let { "$it · " } ?: ""}${formatDateTime(s.date)}",
                            Modifier.weight(1f), maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(formatMoney(s.totalAmount), color = VerdeEscuro)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier, valueColor: Color = Color.Unspecified) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Muted(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
