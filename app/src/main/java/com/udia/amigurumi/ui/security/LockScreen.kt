package com.udia.amigurumi.ui.security

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun LockScreen(vm: SecurityViewModel) {
    val context = LocalContext.current
    val biometricOn by vm.biometric.collectAsState()
    val useBiometric = biometricOn && remember { BiometricHelper.available(context) }
    var error by remember { mutableStateOf<String?>(null) }
    var forgot by remember { mutableStateOf(false) }

    fun askBiometric() {
        if (Build.VERSION.SDK_INT >= 30) BiometricHelper.prompt(context) { vm.unlockWithBiometric() }
    }
    LaunchedEffect(Unit) { if (useBiometric) askBiometric() }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(12.dp))
        Text("Amigurumi.udia", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))
        PinPad(
            title = "Digite seu PIN", error = error,
            onComplete = { error = vm.unlock(it) },
            extraKey = if (useBiometric) ({ TextButton({ askBiometric() }) { Text("Digital") } }) else null
        )
        TextButton({ forgot = true }) { Text("Esqueci o PIN") }
    }

    if (forgot) AlertDialog(
        onDismissRequest = { forgot = false },
        title = { Text("Esqueci o PIN") },
        text = {
            Text(
                "Como o app funciona sem internet e sem conta, não há como recuperar o PIN. " +
                    "Para voltar a usar: nas configurações do Android, abra Apps > Amigurumi > Armazenamento > Limpar dados, " +
                    "abra o app de novo e use Configurações > Restaurar backup. Sem backup, os dados são perdidos."
            )
        },
        confirmButton = { TextButton({ forgot = false }) { Text("Entendi") } }
    )
}
