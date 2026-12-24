package com.udia.amigurumi.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.udia.amigurumi.ui.formatDateTime
import com.udia.amigurumi.ui.security.SecurityCard
import com.udia.amigurumi.ui.security.SecurityViewModel
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: BackupViewModel, security: SecurityViewModel, onRestored: () -> Unit, modifier: Modifier = Modifier) {
    val busy by vm.busy.collectAsState()
    val message by vm.message.collectAsState()
    val last by vm.lastBackup.collectAsState()
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.message.value = null }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), elevation = CardDefaults.cardElevation(2.dp)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Backup dos dados", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Os dados ficam só neste aparelho. Se ele for perdido, quebrar ou formatado, tudo se perde. " +
                            "Salve o backup (produtos, vendas e fotos) em um lugar seguro, como o Google Drive, o computador ou outro celular.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        last?.let { "Último backup: ${formatDateTime(it)}" } ?: "Você ainda não fez nenhum backup.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Button(
                        onClick = { exporter.launch("amigurumi-backup-${LocalDate.now()}.zip") },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Exportar backup") }
                    OutlinedButton(
                        onClick = { importer.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Restaurar backup") }
                }
            }
            SecurityCard(security)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Todos os dados atuais (produtos, vendas e fotos) serão substituídos pelos do backup. Isso não pode ser desfeito. Se tiver dúvida, exporte um backup antes.") },
            confirmButton = { TextButton({ pendingRestore = null; vm.restore(uri, onRestored) }) { Text("Restaurar") } },
            dismissButton = { TextButton({ pendingRestore = null }) { Text("Cancelar") } }
        )
    }
}
