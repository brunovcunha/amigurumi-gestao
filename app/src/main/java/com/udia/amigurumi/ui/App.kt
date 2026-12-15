package com.udia.amigurumi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.udia.amigurumi.ui.dashboard.DashboardScreen
import com.udia.amigurumi.ui.dashboard.DashboardViewModel
import com.udia.amigurumi.ui.history.HistoryScreen
import com.udia.amigurumi.ui.history.HistoryViewModel
import com.udia.amigurumi.ui.products.ProductViewModel
import com.udia.amigurumi.ui.settings.BackupViewModel
import com.udia.amigurumi.ui.settings.SettingsScreen
import com.udia.amigurumi.ui.products.ProductsScreen
import com.udia.amigurumi.ui.sales.SaleViewModel
import com.udia.amigurumi.ui.sales.SalesScreen

private enum class Aba(val titulo: String, val icone: ImageVector, val vazio: String) {
    INICIO("Início", Icons.Filled.Home, "O resumo do negócio vai aparecer aqui."),
    PRODUTOS("Produtos", Icons.AutoMirrored.Filled.List, "Seus produtos vão aparecer aqui."),
    VENDAS("Vendas", Icons.Filled.ShoppingCart, "Aqui você vai registrar as vendas."),
    HISTORICO("Histórico", Icons.Filled.DateRange, "As vendas realizadas vão aparecer aqui.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(productVm: ProductViewModel, saleVm: SaleViewModel, historyVm: HistoryViewModel, dashboardVm: DashboardViewModel, backupVm: BackupViewModel) {
    // rememberSaveable mantém a tela escolhida ao girar o celular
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
        if (configuracoes) {
            SettingsScreen(
                vm = backupVm,
                // Depois de restaurar, o carrinho antigo pode apontar para produtos que mudaram
                onRestored = {
                    saleVm.cart.value = emptyMap()
                    saleVm.discount.value = ""
                    saleVm.customer.value = ""
                    saleVm.saleDay.value = null
                },
                modifier = Modifier.padding(espaco)
            )
            return@Scaffold
        }
        if (aba == Aba.PRODUTOS && !configuracoes) {
            ProductsScreen(productVm, Modifier.padding(espaco))
            return@Scaffold
        }
        if (aba == Aba.VENDAS && !configuracoes) {
            SalesScreen(saleVm, Modifier.padding(espaco))
            return@Scaffold
        }
        if (aba == Aba.INICIO && !configuracoes) {
            DashboardScreen(dashboardVm, Modifier.padding(espaco))
            return@Scaffold
        }
        if (aba == Aba.HISTORICO && !configuracoes) {
            HistoryScreen(historyVm, Modifier.padding(espaco))
            return@Scaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(espaco).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (configuracoes) "O backup dos dados vai ficar aqui." else aba.vazio,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
