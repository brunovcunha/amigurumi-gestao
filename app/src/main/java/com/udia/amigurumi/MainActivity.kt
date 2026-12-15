package com.udia.amigurumi

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.udia.amigurumi.ui.App
import com.udia.amigurumi.ui.dashboard.DashboardViewModel
import com.udia.amigurumi.ui.history.HistoryViewModel
import com.udia.amigurumi.ui.products.ProductViewModel
import com.udia.amigurumi.ui.settings.BackupViewModel
import com.udia.amigurumi.ui.sales.SaleViewModel
import com.udia.amigurumi.ui.theme.AmigurumiTheme

class MainActivity : ComponentActivity() {
    private val productVm: ProductViewModel by viewModels()
    private val saleVm: SaleViewModel by viewModels()
    private val historyVm: HistoryViewModel by viewModels()
    private val dashboardVm: DashboardViewModel by viewModels()
    private val backupVm: BackupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ícones escuros nas barras do sistema, pois o app é claro
        val barras = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = barras, navigationBarStyle = barras)
        setContent { AmigurumiTheme { App(productVm, saleVm, historyVm, dashboardVm, backupVm) } }
    }
}
