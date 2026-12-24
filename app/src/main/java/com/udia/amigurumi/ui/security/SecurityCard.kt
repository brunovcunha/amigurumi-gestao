package com.udia.amigurumi.ui.security

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private enum class FlowKind { ENABLE, CHANGE, DISABLE }
private enum class Step { CURRENT, NEW, CONFIRM }

@Composable
fun SecurityCard(vm: SecurityViewModel) {
    val enabled by vm.enabled.collectAsState()
    val biometric by vm.biometric.collectAsState()
    val context = LocalContext.current
    val canBiometric = remember { BiometricHelper.available(context) }
    var flow by remember { mutableStateOf<FlowKind?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Segurança", style = MaterialTheme.typography.titleLarge)
            Text(
                if (enabled) "O app pede o PIN ao abrir e depois de ficar 1 minuto fora dele."
                else "Proteja os dados com um PIN de $PIN_LENGTH dígitos. Não há como recuperar um PIN esquecido, então faça um backup antes de ativar.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!enabled) {
                Button(
                    onClick = { flow = FlowKind.ENABLE },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ativar bloqueio com PIN") }
            } else {
                if (canBiometric) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Desbloquear com digital", Modifier.weight(1f))
                    Switch(biometric, { vm.setBiometric(it) })
                }
                OutlinedButton({ flow = FlowKind.CHANGE }, Modifier.fillMaxWidth()) { Text("Alterar PIN") }
                OutlinedButton({ flow = FlowKind.DISABLE }, Modifier.fillMaxWidth()) { Text("Desativar bloqueio") }
                Text(
                    "Com o bloqueio ativo, capturas de tela ficam desativadas.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    flow?.let { PinFlow(it, vm) { flow = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinFlow(kind: FlowKind, vm: SecurityViewModel, onClose: () -> Unit) {
    var step by remember { mutableStateOf(if (kind == FlowKind.ENABLE) Step.NEW else Step.CURRENT) }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        PinPad(
            title = when (step) {
                Step.CURRENT -> "Digite o PIN atual"
                Step.NEW -> "Crie um PIN de $PIN_LENGTH dígitos"
                Step.CONFIRM -> "Repita o novo PIN"
            },
            error = error,
            onComplete = { pin ->
                error = null
                when (step) {
                    Step.CURRENT -> {
                        val problem = vm.verify(pin)
                        if (problem != null) error = problem
                        else if (kind == FlowKind.DISABLE) { vm.disable(); onClose() }
                        else step = Step.NEW
                    }
                    Step.NEW -> { first = pin; step = Step.CONFIRM }
                    Step.CONFIRM ->
                        if (pin == first) {
                            if (kind == FlowKind.ENABLE) vm.enable(pin) else vm.changePin(pin)
                            onClose()
                        } else { error = "Os PINs não conferem. Tente de novo."; step = Step.NEW }
                }
            },
            modifier = Modifier.navigationBarsPadding().padding(bottom = 24.dp)
        )
    }
}
