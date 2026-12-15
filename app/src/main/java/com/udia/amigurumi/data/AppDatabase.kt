package com.udia.amigurumi.data

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(entities = [Product::class, Sale::class, SaleItem::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun backupDao(): BackupDao

    companion object {
        // Versão 2: nome do cliente na venda. Os dados já salvos são mantidos.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.prepare("ALTER TABLE sale ADD COLUMN customerName TEXT").use { it.step() }
            }
        }

        @Volatile private var instance: AppDatabase? = null

        // Uma única conexão com o banco para o app inteiro
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: run {
                val file = context.applicationContext.getDatabasePath("amigurumi.db")
                file.parentFile?.mkdirs()
                Room.databaseBuilder<AppDatabase>(context.applicationContext, file.absolutePath)
                    .setDriver(AndroidSQLiteDriver())
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
