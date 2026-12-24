package com.udia.amigurumi.ui.products

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.udia.amigurumi.data.Category
import com.udia.amigurumi.data.Product
import com.udia.amigurumi.ui.EmptyState
import com.udia.amigurumi.ui.loadBitmap
import com.udia.amigurumi.ui.formatMoney
import com.udia.amigurumi.ui.moneyInput
import com.udia.amigurumi.ui.parseMoney
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProductsScreen(vm: ProductViewModel, modifier: Modifier = Modifier) {
    val state = vm.ui.collectAsState().value
    val category by vm.category.collectAsState()
    var query by rememberSaveable { mutableStateOf(vm.search.value) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = produto novo
    var toDelete by remember { mutableStateOf<Product?>(null) }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; vm.search.value = it },
                placeholder = { Text("Buscar por nome") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(category == null, { vm.category.value = null }, { Text("Todas") }) }
                items(Category.entries) { c ->
                    FilterChip(category == c, { vm.category.value = if (category == c) null else c }, { Text(c.label) })
                }
            }
            when {
                state == null -> {}
                state.items.isEmpty() -> if (state.totalCount == 0) EmptyState(
                    Icons.AutoMirrored.Filled.List, "Nenhum produto ainda", "Cadastre o primeiro para começar a controlar o estoque.",
                    actionLabel = "Cadastrar produto", onAction = { editingId = 0L }
                ) else EmptyState(Icons.Filled.Search, "Nada encontrado", "Nenhum produto combina com a busca ou o filtro.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.items, key = { it.id }) { p ->
                        ProductCard(p, Modifier.animateItem(), onClick = { editingId = p.id }, onDelete = { toDelete = p })
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { editingId = 0L },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Filled.Add, "Novo produto") }
    }

    editingId?.let { id ->
        val existing = state?.items?.find { it.id == id }
        if (id == 0L || existing != null) {
            ProductForm(
                existing = existing,
                onDismiss = { editingId = null },
                onSave = { p, uri, remove -> vm.save(p, uri, remove); editingId = null }
            )
        }
    }

    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Excluir produto?") },
            text = { Text("“${p.name}” sai da lista, mas continua aparecendo nas vendas antigas.") },
            confirmButton = { TextButton({ vm.archive(p.id); toDelete = null }) { Text("Excluir") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ProductCard(p: Product, modifier: Modifier, onClick: () -> Unit, onDelete: () -> Unit) {
    val lowStock = p.stockQuantity <= p.minimumStock
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(p.imagePath, p.name, 72.dp, sample = 2)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(p.category.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMoney(p.salePrice), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Estoque: ${p.stockQuantity}", style = MaterialTheme.typography.bodySmall)
                    if (lowStock) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("Estoque baixo", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            IconButton(onDelete) { Icon(Icons.Filled.Delete, "Excluir", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
internal fun ProductImage(fileName: String?, name: String, size: Dp, sample: Int, previewUri: Uri? = null) {
    val context = LocalContext.current
    val dir = File(context.filesDir, "images")
    val bitmap by produceState<ImageBitmap?>(null, fileName, previewUri) {
        value = withContext(Dispatchers.IO) {
            if (previewUri != null) loadBitmap(context.contentResolver, previewUri, 240)?.asImageBitmap()
            else fileName?.let {
                BitmapFactory.decodeFile(File(dir, it).path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }
        }
    }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) Image(img, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductForm(existing: Product?, onDismiss: () -> Unit, onSave: (Product, Uri?, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: Category.BIJUTERIAS) }
    var cost by rememberSaveable { mutableStateOf(existing?.let { moneyInput(it.costPrice) } ?: "") }
    var price by rememberSaveable { mutableStateOf(existing?.let { moneyInput(it.salePrice) } ?: "") }
    var stock by rememberSaveable { mutableStateOf(existing?.stockQuantity?.toString() ?: "") }
    var minimum by rememberSaveable { mutableStateOf(existing?.minimumStock?.toString() ?: "") }
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var removePhoto by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { photo = uri; removePhoto = false }
    }

    val costCents = parseMoney(cost)
    val priceCents = parseMoney(price)
    val stockInt = stock.toIntOrNull()?.takeIf { it >= 0 }
    val minInt = minimum.toIntOrNull()?.takeIf { it >= 0 }
    val valid = name.isNotBlank() && costCents != null && priceCents != null && stockInt != null && minInt != null

    fun err(bad: Boolean, msg: String): @Composable (() -> Unit)? = if (tried && bad) ({ Text(msg) }) else null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (existing == null) "Novo produto" else "Editar produto", style = MaterialTheme.typography.titleLarge)

            Row(verticalAlignment = Alignment.CenterVertically) {
                ProductImage(if (removePhoto) null else existing?.imagePath, name.ifBlank { "?" }, 72.dp, sample = 2, previewUri = photo)
                Spacer(Modifier.width(12.dp))
                Column {
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) { Text(if (photo != null) "Trocar foto" else "Escolher foto") }
                    if (photo != null) Text("Foto selecionada ✓", style = MaterialTheme.typography.bodySmall)
                    else if (existing?.imagePath != null && !removePhoto)
                        TextButton({ removePhoto = true }) { Text("Remover foto") }
                }
            }

            OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, isError = tried && name.isBlank(),
                supportingText = err(name.isBlank(), "Informe o nome"), modifier = Modifier.fillMaxWidth())

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c -> FilterChip(category == c, { category = c }, { Text(c.label) }) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(cost, { cost = it }, label = { Text("Preço de custo") }, prefix = { Text("R$ ") }, singleLine = true,
                    isError = tried && costCents == null, supportingText = err(costCents == null, "Valor inválido"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                OutlinedTextField(price, { price = it }, label = { Text("Preço de venda") }, prefix = { Text("R$ ") }, singleLine = true,
                    isError = tried && priceCents == null, supportingText = err(priceCents == null, "Valor inválido"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(stock, { stock = it }, label = { Text("Em estoque") }, singleLine = true,
                    isError = tried && stockInt == null, supportingText = err(stockInt == null, "Número inválido"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(minimum, { minimum = it }, label = { Text("Estoque mínimo") }, singleLine = true,
                    isError = tried && minInt == null, supportingText = err(minInt == null, "Número inválido"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            }

            Button(
                onClick = {
                    tried = true
                    if (valid) onSave(
                        Product(
                            id = existing?.id ?: 0, name = name.trim(), imagePath = existing?.imagePath, category = category,
                            costPrice = costCents!!, salePrice = priceCents!!, stockQuantity = stockInt!!, minimumStock = minInt!!
                        ), photo, removePhoto
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Salvar") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
