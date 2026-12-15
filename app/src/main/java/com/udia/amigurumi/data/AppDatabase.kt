package com.udia.amigurumi.data

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(entities = [Product::class, Sale::class, SaleItem::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        // Uma única conexão com o banco para o app inteiro
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: run {
                val file = context.applicationContext.getDatabasePath("amigurumi.db")
                file.parentFile?.mkdirs()
                Room.databaseBuilder<AppDatabase>(context.applicationContext, file.absolutePath)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
                    .also { instance = it }
            }
        }
    }
}
