package me.magnum.melonds.ui.romlist.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.magnum.melonds.ui.emulator.DsSkinBackground
import me.magnum.melonds.ui.theme.AppThemes
import me.magnum.melonds.ui.theme.ConsoleSounds
import me.magnum.melonds.ui.theme.ExpressiveTheme

/** Panel para elegir el tema, con una muestra animada de cada uno. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemeSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current

    MaterialTheme(colorScheme = AppThemes.colorScheme(context)) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Temas", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                ExpressiveTheme.entries.forEach { theme ->
                    ThemeOption(theme, selected = AppThemes.current == theme) {
                        ConsoleSounds.click()
                        AppThemes.select(theme)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOption(theme: ExpressiveTheme, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val preview = remember(theme) { DsSkinBackground(context, theme = theme) }
    val frame = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frame.longValue = it }
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(12.dp)) {
            Canvas(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(18.dp))) {
                frame.longValue // vuelve a dibujar en cada cuadro
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    // La muestra es la skin completa dibujada en pequeno
                    val scale = 0.45f
                    canvas.save()
                    canvas.scale(scale, scale)
                    preview.draw(canvas, (size.width / scale).toInt(), (size.height / scale).toInt(), emptyList())
                    canvas.restore()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(theme.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(theme.description, style = MaterialTheme.typography.bodySmall)
                }
                if (selected) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Elegido", modifier = Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
