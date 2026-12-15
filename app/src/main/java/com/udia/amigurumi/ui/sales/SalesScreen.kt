package com.udia.amigurumi.ui.sales

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.udia.amigurumi.data.CartLine
import com.udia.amigurumi.data.PaymentMethod
import com.udia.amigurumi.data.Product
import com.udia.amigurumi.data.Sale
import com.udia.amigurumi.data.SaleStatus
import com.udia.amigurumi.ui.formatDateTime
import com.udia.amigurumi.ui.formatMoney
import com.udia.amigurumi.ui.parseMoney
import com.udia.amigurumi.ui.products.ProductImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(vm: SaleViewModel, modifier: Modifier = Modifier) {
    val products by vm.products.collectAsState()
    val cart by vm.cart.collectAsState()
    val discountText by vm.discount.collectAsState()
    val customer by vm.customer.collectAsState()
    val saleDay by vm.saleDay.collectAsState()
    val payment by vm.payment.collectAsState()
    val sales by vm.recentSales.collectAsState()
    val message by vm.message.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var toCancel by remember { mutableStateOf<Sale?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.message.value = null }
    }

    val lines = cart.mapNotNull { (id, q) -> products.find { it.id == id }?.let { it to q } }
    val gross = lines.sumOf { (p, q) -> p.salePrice * q }
    val discountCents = if (discountText.isBlank()) 0L else parseMoney(discountText)
    val discountOk = discountCents != null && discountCents <= gross
    val total = gross - (discountCents ?: 0L)

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Nova venda", style = MaterialTheme.typography.titleLarge) }
            if (lines.isEmpty()) item {
                Text("Nenhum produto adicionado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(lines, key = { it.first.id }) { (p, q) -> CartRow(p, q, onChange = { vm.setQuantity(p, it) }) }
            item {
                Button(
                    onClick = { picking = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Adicionar produto") }
            }
            if (lines.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = customer, onValueChange = { vm.customer.value = it },
                        label = { Text("Nome do cliente (opcional)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val label = saleDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) } ?: "hoje"
                        Text("Data da venda: $label", Modifier.weight(1f))
                        if (saleDay != null) TextButton({ vm.saleDay.value = null }) { Text("Usar hoje") }
                        TextButton({ pickingDate = true }) { Text("Alterar") }
                    }
                }
                item {
                    OutlinedTextField(
                        value = discountText, onValueChange = { vm.discount.value = it },
                        label = { Text("Desconto (opcional)") }, prefix = { Text("R$ ") }, singleLine = true,
                        isError = !discountOk, supportingText = if (!discountOk) ({ Text("Desconto inválido ou maior que o total") }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { m ->
                            FilterChip(payment == m, { vm.payment.value = m }, { Text(m.label) })
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SummaryRow("Subtotal", formatMoney(gross))
                            SummaryRow("Desconto", "- " + formatMoney(if (discountOk) discountCents ?: 0 else 0))
                            SummaryRow("Total", formatMoney(if (discountOk) total else gross), bold = true)
                        }
                    }
                }
                item {
                    Button(
                        onClick = { vm.confirm(lines.map { (p, q) -> CartLine(p.id, q) }, discountCents ?: 0L) },
                        enabled = discountOk,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Confirmar venda") }
                }
            }
            item { Spacer(Modifier.height(8.dp)); Text("Vendas recentes", style = MaterialTheme.typography.titleLarge) }
            if (sales.isEmpty()) item { Text("Nenhuma venda ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(sales, key = { it.id }) { s -> SaleRow(s, onCancel = { toCancel = s }) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (picking) ProductPicker(products, onPick = { vm.add(it); picking = false }, onDismiss = { picking = false })

    if (pickingDate) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = saleDay?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() } ?: todayUtc,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.saleDay.value = if (day == LocalDate.now()) null else day.toEpochDay()
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ pickingDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state) }
    }

    toCancel?.let { s ->
        AlertDialog(
            onDismissRequest = { toCancel = null },
            title = { Text("Cancelar venda?") },
            text = { Text("Venda de ${formatDateTime(s.date)} (${formatMoney(s.totalAmount)}). As quantidades voltam ao estoque.") },
            confirmButton = { TextButton({ vm.cancel(s.id); toCancel = null }) { Text("Cancelar venda") } },
            dismissButton = { TextButton({ toCancel = null }) { Text("Voltar") } }
        )
    }
}

@Composable
private fun CartRow(p: Product, quantity: Int, onChange: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(p.imagePath, p.name, 48.dp, sample = 4)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, maxLines = 2, style = MaterialTheme.typography.titleSmall)
                Text("${formatMoney(p.salePrice)} · subtotal ${formatMoney(p.salePrice * quantity)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton({ onChange(quantity - 1) }) { Text("−") }
            Text("$quantity", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
            FilledTonalIconButton({ onChange(quantity + 1) }) { Text("+") }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = style); Text(value, style = style)
    }
}

@Composable
private fun SaleRow(s: Sale, onCancel: () -> Unit) {
    val cancelled = s.status == SaleStatus.CANCELLED
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatMoney(s.totalAmount), style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else null
                )
                Text("${s.customerName?.let { "$it · " } ?: ""}${formatDateTime(s.date)} · ${s.paymentMethod.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (cancelled) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("Cancelada", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                }
            } else TextButton(onCancel) { Text("Cancelar") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPicker(products: List<Product>, onPick: (Product) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = products.filter { it.stockQuantity > 0 && it.name.contains(query.trim(), ignoreCase = true) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.imePadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                query, { query = it }, placeholder = { Text("Buscar por nome") },
                leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
                shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()
            )
            if (shown.isEmpty()) Text(
                "Nenhum produto com estoque disponível.", Modifier.padding(vertical = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { p ->
                    Card(onClick = { onPick(p) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), elevation = CardDefaults.cardElevation(2.dp)) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ProductImage(p.imagePath, p.name, 48.dp, sample = 4)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, maxLines = 2, style = MaterialTheme.typography.titleSmall)
                                Text("Estoque: ${p.stockQuantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatMoney(p.salePrice), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
