package com.udia.amigurumi.ui.products

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udia.amigurumi.data.AppDatabase
import com.udia.amigurumi.data.Category
import com.udia.amigurumi.data.Product
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

data class ProductsUi(val items: List<Product>, val totalCount: Int)

class ProductViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).productDao()
    private val imagesDir = File(app.filesDir, "images")

    val search = MutableStateFlow("")
    val category = MutableStateFlow<Category?>(null)

    // null = ainda carregando
    val ui: StateFlow<ProductsUi?> =
        combine(dao.observeActive(), search, category) { all, q, cat ->
            ProductsUi(
                items = all.filter { (cat == null || it.category == cat) && it.name.contains(q.trim(), ignoreCase = true) },
                totalCount = all.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun save(product: Product, pickedPhoto: Uri?, removePhoto: Boolean) {
        viewModelScope.launch {
            val oldImage = product.imagePath
            var image = if (removePhoto) null else oldImage
            if (pickedPhoto != null) {
                val saved = withContext(Dispatchers.IO) { copyPhoto(pickedPhoto) }
                if (saved != null) image = saved
            }
            if (image != oldImage && oldImage != null) {
                withContext(Dispatchers.IO) { File(imagesDir, oldImage).delete() }
            }
            val p = product.copy(imagePath = image)
            if (p.id == 0L) dao.insert(p) else dao.update(p)
        }
    }

    fun archive(id: Long) {
        viewModelScope.launch { dao.archive(id) }
    }

    /** Copia a foto para dentro do app, reduzida (máx. ~800 px) e já na orientação certa. */
    private fun copyPhoto(uri: Uri): String? {
        return try {
            val resolver = getApplication<Application>().contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 800) sample *= 2
            var bmp = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val degrees = resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val scale = 800f / max(bmp.width, bmp.height)
            if (degrees != 0f || scale < 1f) {
                val matrix = Matrix().apply {
                    postRotate(degrees)
                    if (scale < 1f) postScale(scale, scale)
                }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            }
            imagesDir.mkdirs()
            val name = UUID.randomUUID().toString() + ".jpg"
            File(imagesDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            name
        } catch (e: Exception) {
            null
        }
    }
}
