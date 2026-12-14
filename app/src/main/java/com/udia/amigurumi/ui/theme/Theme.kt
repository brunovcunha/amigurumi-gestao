package com.udia.amigurumi.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Cores = lightColorScheme(
    primary = RosaQueimado,
    onPrimary = Grafite, // grafite lê melhor que branco sobre o rosa
    primaryContainer = RosaSuave,
    onPrimaryContainer = Grafite,
    secondary = LilasSuave,
    onSecondary = Grafite,
    secondaryContainer = LilasClaro,
    onSecondaryContainer = Grafite,
    background = OffWhite,
    onBackground = Grafite,
    surface = OffWhite,
    onSurface = Grafite,
    onSurfaceVariant = Cinza,
    surfaceContainer = Branco,
    surfaceContainerHighest = Branco,
    outline = LilasSuave
)

@Composable
fun AmigurumiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Cores,
        shapes = Shapes(medium = RoundedCornerShape(20.dp)),
        content = content
    )
}
