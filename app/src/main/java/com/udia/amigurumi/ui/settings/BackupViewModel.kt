package com.udia.amigurumi.ui.settings

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udia.amigurumi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val APP_ID = "amigurumi-gestao"
private const val FORMAT_VERSION = 1

/**
 * O backup é um arquivo .zip com:
 *  - backup.json: todos os produtos, vendas e itens de venda;
 *  - images/: as fotos dos produtos.
 */
class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).backupDao()
    private val resolver = app.contentResolver
    private val imagesDir = File(app.filesDir, "images")
    private val prefs = app.getSharedPreferences("backup", Context.MODE_PRIVATE)

    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val lastBackup = MutableStateFlow(prefs.getLong("last", 0L).takeIf { it > 0 })

    fun export(uri: Uri) {
        viewModelScope.launch {
            busy.value = true
            try {
                withContext(Dispatchers.IO) { writeBackup(uri) }
                val now = System.currentTimeMillis()
                prefs.edit().putLong("last", now).apply()
                lastBackup.value = now
                message.value = "Backup salvo com sucesso."
            } catch (e: Exception) {
                message.value = "Não foi possível salvar o backup."
            } finally {
                busy.value = false
            }
        }
    }

    fun restore(uri: Uri, onDone: () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                withContext(Dispatchers.IO) { readBackup(uri) }
                onDone()
                message.value = "Backup restaurado com sucesso."
            } catch (e: IllegalArgumentException) {
                message.value = e.message
            } catch (e: Exception) {
                message.value = "Arquivo inválido ou corrompido. Nada foi alterado."
            } finally {
                busy.value = false
            }
        }
    }

    private suspend fun writeBackup(uri: Uri) {
        val snap = dao.snapshot()
        val root = JSONObject()
            .put("app", APP_ID).put("version", FORMAT_VERSION).put("exportedAt", System.currentTimeMillis())
            .put("products", JSONArray().also { a -> snap.products.forEach { a.put(it.toJson()) } })
            .put("sales", JSONArray().also { a -> snap.sales.forEach { a.put(it.toJson()) } })
            .put("items", JSONArray().also { a -> snap.items.forEach { a.put(it.toJson()) } })
        val out = resolver.openOutputStream(uri, "wt") ?: error("Sem acesso ao destino")
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            imagesDir.listFiles()?.filter { it.isFile }?.forEach { f ->
                zip.putNextEntry(ZipEntry("images/${f.name}"))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private suspend fun readBackup(uri: Uri) {
        val tmp = File(imagesDir.parentFile, "images_restore")
        tmp.deleteRecursively(); tmp.mkdirs()
        try {
            var json: String? = null
            val input = resolver.openInputStream(uri) ?: error("Sem acesso ao arquivo")
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = File(entry.name).name // só o nome do arquivo, nunca pastas
                    if (entry.name == "backup.json") json = zip.readBytes().toString(Charsets.UTF_8)
                    else if (!entry.isDirectory && entry.name.startsWith("images/") && name.endsWith(".jpg"))
                        File(tmp, name).outputStream().use { zip.copyTo(it) }
                    entry = zip.nextEntry
                }
            }
            val root = JSONObject(requireNotNull(json) { "Este arquivo não é um backup do app." })
            require(root.optString("app") == APP_ID) { "Este arquivo não é um backup do app." }
            require(root.optInt("version", 0) in 1..FORMAT_VERSION) { "Backup de uma versão mais nova do app." }

            // Tudo é lido e validado ANTES de mexer nos dados atuais
            val products = root.getJSONArray("products").mapObjects { it.toProduct() }
            val sales = root.getJSONArray("sales").mapObjects { it.toSale() }
            val items = root.getJSONArray("items").mapObjects { it.toItem() }

            dao.replaceAll(products, sales, items)

            imagesDir.deleteRecursively()
            tmp.renameTo(imagesDir)
        } finally {
            tmp.deleteRecursively() // não existe mais se o renameTo deu certo
        }
    }
}

private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T): List<T> = (0 until length()).map { f(getJSONObject(it)) }

private fun JSONObject.optStr(key: String): String? = if (isNull(key)) null else getString(key)
private fun JSONObject.optLongOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)

private fun Product.toJson() = JSONObject()
    .put("id", id).put("name", name).put("imagePath", imagePath ?: JSONObject.NULL)
    .put("category", category.name).put("costPrice", costPrice).put("salePrice", salePrice)
    .put("stockQuantity", stockQuantity).put("minimumStock", minimumStock).put("archived", archived)

private fun JSONObject.toProduct() = Product(
    id = getLong("id"), name = getString("name"), imagePath = optStr("imagePath"),
    category = Category.valueOf(getString("category")), costPrice = getLong("costPrice"),
    salePrice = getLong("salePrice"), stockQuantity = getInt("stockQuantity"),
    minimumStock = getInt("minimumStock"), archived = getBoolean("archived")
)

private fun Sale.toJson() = JSONObject()
    .put("id", id).put("date", date).put("totalAmount", totalAmount).put("discount", discount)
    .put("paymentMethod", paymentMethod.name).put("status", status.name)
    .put("cancellationDate", cancellationDate ?: JSONObject.NULL)
    .put("customerName", customerName ?: JSONObject.NULL)

private fun JSONObject.toSale() = Sale(
    id = getLong("id"), date = getLong("date"), totalAmount = getLong("totalAmount"),
    discount = getLong("discount"), paymentMethod = PaymentMethod.valueOf(getString("paymentMethod")),
    status = SaleStatus.valueOf(getString("status")),
    cancellationDate = optLongOrNull("cancellationDate"), customerName = optStr("customerName")
)

private fun SaleItem.toJson() = JSONObject()
    .put("id", id).put("saleId", saleId).put("productId", productId).put("productName", productName)
    .put("quantity", quantity).put("unitPrice", unitPrice).put("unitCost", unitCost).put("subtotal", subtotal)

private fun JSONObject.toItem() = SaleItem(
    id = getLong("id"), saleId = getLong("saleId"), productId = getLong("productId"),
    productName = getString("productName"), quantity = getInt("quantity"),
    unitPrice = getLong("unitPrice"), unitCost = getLong("unitCost"), subtotal = getLong("subtotal")
)
