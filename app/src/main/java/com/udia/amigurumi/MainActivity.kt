package com.udia.amigurumi

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.udia.amigurumi.ui.App
import com.udia.amigurumi.ui.dashboard.DashboardViewModel
import com.udia.amigurumi.ui.history.HistoryViewModel
import com.udia.amigurumi.ui.products.ProductViewModel
import com.udia.amigurumi.ui.sales.SaleViewModel
import com.udia.amigurumi.ui.security.LockScreen
import com.udia.amigurumi.ui.security.SecurityViewModel
import com.udia.amigurumi.ui.settings.BackupViewModel
import com.udia.amigurumi.ui.theme.AmigurumiTheme

class MainActivity : ComponentActivity() {
    private val productVm: ProductViewModel by viewModels()
    private val saleVm: SaleViewModel by viewModels()
    private val historyVm: HistoryViewModel by viewModels()
    private val dashboardVm: DashboardViewModel by viewModels()
    private val backupVm: BackupViewModel by viewModels()
    private val securityVm: SecurityViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ícones escuros nas barras do sistema, pois o app é claro
        val barras = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = barras, navigationBarStyle = barras)
        if (securityVm.enabled.value) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            AmigurumiTheme {
                val locked by securityVm.locked.collectAsState()
                val secured by securityVm.enabled.collectAsState()
                // Com PIN ativo, o conteúdo não aparece na lista de apps recentes
                LaunchedEffect(secured) {
                    if (secured) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (locked) LockScreen(securityVm)
                else App(productVm, saleVm, historyVm, dashboardVm, backupVm, securityVm)
            }
        }
    }

    override fun onStart() { super.onStart(); securityVm.onStart() }
    override fun onStop() { super.onStop(); securityVm.onStop() }
}
