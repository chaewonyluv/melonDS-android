package me.magnum.melonds.ui.romlist.ui

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.magnum.melonds.ui.theme.ConsoleSounds
import me.magnum.melonds.ui.theme.VividColors

/** Panel para controlar los sonidos y la musica de la interfaz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Los mismos azules solidos del menu
        dynamicDarkColorScheme(context).copy(
            surfaceContainerLow = Color(VividColors.background(context)),
            surfaceContainerHighest = Color(VividColors.card(context)),
            secondaryContainer = Color(VividColors.light(context)),
        )
    } else {
        darkColorScheme()
    }

    MaterialTheme(colorScheme = colors) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            ) {
                Text("Sonido", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (ConsoleSounds.isPhoneMuted()) {
                    Text(
                        "El volumen multimedia de tu teléfono está en cero. Súbelo con los botones de volumen.",
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(16.dp))
                SoundControl(
                    title = "Efectos de sonido",
                    icon = Icons.Default.VolumeUp,
                    enabled = ConsoleSounds.soundsEnabled,
                    volume = ConsoleSounds.soundsVolume,
                    onEnabledChange = ConsoleSounds::changeSounds,
                    onVolumeChange = ConsoleSounds::changeSoundsVolume,
                    // Al soltar la barra suena un click de muestra
                    onVolumeChosen = ConsoleSounds::click,
                )
                Spacer(Modifier.height(8.dp))
                SoundControl(
                    title = "Música",
                    icon = Icons.Default.MusicNote,
                    enabled = ConsoleSounds.musicEnabled,
                    volume = ConsoleSounds.musicVolume,
                    onEnabledChange = ConsoleSounds::changeMusic,
                    onVolumeChange = ConsoleSounds::changeMusicVolume,
                    onVolumeChosen = {},
                )
            }
        }
    }
}

@Composable
private fun SoundControl(
    title: String,
    icon: ImageVector,
    enabled: Boolean,
    volume: Float,
    onEnabledChange: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeChosen: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                onValueChangeFinished = onVolumeChosen,
                enabled = enabled,
            )
        }
    }
}
