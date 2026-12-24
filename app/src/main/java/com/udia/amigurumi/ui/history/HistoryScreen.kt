package com.udia.amigurumi.ui.history

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.udia.amigurumi.data.Sale
import com.udia.amigurumi.data.SaleItem
import com.udia.amigurumi.data.SaleStatus
import com.udia.amigurumi.ui.EmptyState
import com.udia.amigurumi.ui.formatDateTime
import com.udia.amigurumi.ui.theme.VerdeEscuro
import com.udia.amigurumi.ui.theme.VerdeSuave
import com.udia.amigurumi.ui.formatMoney
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: HistoryViewModel, modifier: Modifier = Modifier) {
    val sales by vm.sales.collectAsState()
    val period by vm.period.collectAsState()
    val custom by vm.custom.collectAsState()
    val message by vm.message.collectAsState()
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickingRange by remember { mutableStateOf(false) }
    var toCancel by remember { mutableStateOf<Sale?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.message.value = null }
    }

    val completed = sales.filter { it.status == SaleStatus.COMPLETED }
    val cancelledCount = sales.size - completed.size

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LazyRow(
                contentPadding = PaddingValues(16.dp, 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(Period.entries) { p ->
                    val label = if (p == Period.CUSTOM) custom?.let { rangeLabel(it) } ?: p.label else p.label
                    FilterChip(
                        selected = period == p,
                        onClick = { if (p == Period.CUSTOM) pickingRange = true else vm.period.value = p },
                        label = { Text(label) }
                    )
                }
            }
            if (sales.isEmpty()) {
                EmptyState(Icons.Filled.DateRange, "Nenhuma venda aqui", "Não há vendas neste período. Tente outro filtro.")
            } else LazyColumn(
                contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = VerdeSuave)) {
                        Column(Modifier.padding(16.dp).fillMaxWidth()) {
                            Text(formatMoney(completed.sumOf { it.totalAmount }), style = MaterialTheme.typography.headlineSmall, color = VerdeEscuro)
                            val n = completed.size
                            Text(
                                "$n ${if (n == 1) "venda concluída" else "vendas concluídas"}" +
                                    if (cancelledCount > 0) " · $cancelledCount cancelada${if (cancelledCount > 1) "s" else ""}" else "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                items(sales, key = { it.id }) { s -> HistoryRow(s, Modifier.animateItem(), onClick = { selectedId = s.id }) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    selectedId?.let { id ->
        val sale = sales.find { it.id == id }
        if (sale != null) SaleDetail(vm, sale, onDismiss = { selectedId = null }, onCancel = { toCancel = sale })
    }

    toCancel?.let { s ->
        AlertDialog(
            onDismissRequest = { toCancel = null },
            title = { Text("Cancelar venda?") },
            text = { Text("Venda de ${formatDateTime(s.date)} (${formatMoney(s.totalAmount)}). As quantidades voltam ao estoque.") },
            confirmButton = { TextButton({ vm.cancel(s.id); toCancel = null; selectedId = null }) { Text("Cancelar venda") } },
            dismissButton = { TextButton({ toCancel = null }) { Text("Voltar") } }
        )
    }

    if (pickingRange) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingRange = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = { vm.setCustom(state.selectedStartDateMillis!!, state.selectedEndDateMillis); pickingRange = false }
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton({ pickingRange = false }) { Text("Cancelar") } }
        ) { DateRangePicker(state, Modifier.height(500.dp)) }
    }
}

private fun rangeLabel(range: Pair<Long, Long>): String {
    val fmt = DateTimeFormatter.ofPattern("dd/MM")
    val zone = ZoneId.systemDefault()
    val first = Instant.ofEpochMilli(range.first).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(range.second - 1).atZone(zone).toLocalDate()
    return if (first == last) first.format(fmt) else "${first.format(fmt)} – ${last.format(fmt)}"
}

@Composable
private fun HistoryRow(s: Sale, modifier: Modifier, onClick: () -> Unit) {
    val cancelled = s.status == SaleStatus.CANCELLED
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatMoney(s.totalAmount), style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else null
                )
                Text(
                    "${s.customerName?.let { "$it · " } ?: ""}${formatDateTime(s.date)} · ${s.paymentMethod.label}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (cancelled) StatusBadge("Cancelada")
        }
    }
}

@Composable
private fun StatusBadge(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleDetail(vm: HistoryViewModel, sale: Sale, onDismiss: () -> Unit, onCancel: () -> Unit) {
    val items by produceState<List<SaleItem>>(emptyList(), sale.id) { value = vm.items(sale.id) }
    val cancelled = sale.status == SaleStatus.CANCELLED
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val ok = try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(ReceiptPdf.bytes(sale, items)) }
                true
            } catch (e: Exception) { false }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, if (ok) "Recibo salvo em PDF." else "Não foi possível salvar o recibo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Venda #${sale.id}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (cancelled) StatusBadge("Cancelada")
            }
            Text(formatDateTime(sale.date), color = MaterialTheme.colorScheme.onSurfaceVariant)
            sale.customerName?.let { Text("Cliente: $it") }
            Text("Pagamento: ${sale.paymentMethod.label}")
            if (cancelled && sale.cancellationDate != null)
                Text("Cancelada em ${formatDateTime(sale.cancellationDate)}", color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            items.forEach { it ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("${it.quantity}× ${it.productName}")
                        Text("${formatMoney(it.unitPrice)} cada", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatMoney(it.subtotal))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DetailRow("Subtotal", formatMoney(sale.totalAmount + sale.discount))
            DetailRow("Desconto", "- " + formatMoney(sale.discount))
            DetailRow("Total", formatMoney(sale.totalAmount), bold = true)

            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { savePdf.launch("recibo-venda-${sale.id}.pdf") },
                    enabled = items.isNotEmpty(), modifier = Modifier.weight(1f)
                ) { Text("Exportar PDF") }
                Button(
                    onClick = { ReceiptPdf.print(context, sale, items) },
                    enabled = items.isNotEmpty(), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) { Text("Imprimir") }
            }
            if (!cancelled) OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Cancelar venda") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = style); Text(value, style = style)
    }
}
