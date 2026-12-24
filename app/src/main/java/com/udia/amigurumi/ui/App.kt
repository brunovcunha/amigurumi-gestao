package com.udia.amigurumi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.udia.amigurumi.ui.dashboard.DashboardScreen
import com.udia.amigurumi.ui.dashboard.DashboardViewModel
import com.udia.amigurumi.ui.history.HistoryScreen
import com.udia.amigurumi.ui.history.HistoryViewModel
import com.udia.amigurumi.ui.products.ProductViewModel
import com.udia.amigurumi.ui.products.ProductsScreen
import com.udia.amigurumi.ui.sales.SaleViewModel
import com.udia.amigurumi.ui.sales.SalesScreen
import com.udia.amigurumi.ui.security.SecurityViewModel
import com.udia.amigurumi.ui.settings.BackupViewModel
import com.udia.amigurumi.ui.settings.SettingsScreen

private enum class Aba(val titulo: String, val icone: ImageVector) {
    INICIO("Início", Icons.Filled.Home),
    PRODUTOS("Produtos", Icons.AutoMirrored.Filled.List),
    VENDAS("Vendas", Icons.Filled.ShoppingCart),
    HISTORICO("Histórico", Icons.Filled.DateRange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    productVm: ProductViewModel, saleVm: SaleViewModel, historyVm: HistoryViewModel,
    dashboardVm: DashboardViewModel, backupVm: BackupViewModel, securityVm: SecurityViewModel
) {
    var aba by rememberSaveable { mutableStateOf(Aba.INICIO) }
    var configuracoes by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = configuracoes) { configuracoes = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (configuracoes) "Configurações" else aba.titulo) },
                navigationIcon = {
                    if (configuracoes) IconButton(onClick = { configuracoes = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                },
                actions = {
                    if (!configuracoes) IconButton(onClick = { configuracoes = true }) {
                        Icon(Icons.Filled.Settings, "Configurações")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                Aba.entries.forEach { item ->
                    NavigationBarItem(
                        selected = item == aba && !configuracoes,
                        onClick = { aba = item; configuracoes = false },
                        icon = { Icon(item.icone, contentDescription = null) },
                        label = { Text(item.titulo) }
                    )
                }
            }
        }
    ) { espaco ->
        val tela = Modifier.padding(espaco)
        // Crossfade: a troca de tela acontece com uma transição suave
        Crossfade(targetState = if (configuracoes) null else aba, label = "tela") { destino ->
            when (destino) {
                null -> SettingsScreen(
                    vm = backupVm, security = securityVm,
                    // Depois de restaurar, o carrinho antigo pode apontar para produtos que mudaram
                    onRestored = {
                        saleVm.cart.value = emptyMap()
                        saleVm.discount.value = ""
                        saleVm.customer.value = ""
                        saleVm.saleDay.value = null
                    },
                    modifier = tela
                )
                Aba.INICIO -> DashboardScreen(dashboardVm, tela)
                Aba.PRODUTOS -> ProductsScreen(productVm, tela)
                Aba.VENDAS -> SalesScreen(saleVm, tela)
                Aba.HISTORICO -> HistoryScreen(historyVm, tela)
            }
        }
    }
}
