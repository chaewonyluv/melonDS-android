package me.magnum.melonds.ui.emulator

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ControlCamera
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.SaveStateSlot
import me.magnum.melonds.ui.theme.ConsoleSounds
import me.magnum.melonds.ui.emulator.firmware.FirmwarePauseMenuOption
import me.magnum.melonds.ui.emulator.rom.RomPauseMenuOption
import java.text.SimpleDateFormat

/** Ventana flotante Material You con el fondo desenfocado. */
private fun ComponentActivity.materialDialog(cancelable: Boolean = true, compact: Boolean = false, content: @Composable (ComponentDialog) -> Unit): ComponentDialog {
    val dialog = ComponentDialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setCancelable(cancelable)

    val blurEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled

    val view = ComposeView(dialog.context).apply {
        setContent {
            val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(LocalContext.current) else darkColorScheme()

            MaterialTheme(colorScheme = colors) {
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    appear.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
                }

                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (compact) 6.dp else 12.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = if (compact) 420.dp else 440.dp)
                            .fillMaxWidth()
                            .graphicsLayer {
                                val scale = 0.85f + 0.15f * appear.value
                                scaleX = scale
                                scaleY = scale
                                alpha = appear.value.coerceIn(0f, 1f)
                            },
                        shape = RoundedCornerShape(if (compact) 28.dp else 36.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (blurEnabled) 0.84f else 1f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(if (compact) 12.dp else 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            content(dialog)
                        }
                    }
                }
            }
        }
    }
    dialog.setContentView(view)

    dialog.window?.let { window ->
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(if (blurEnabled) 0.25f else 0.6f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 80 }
        }
    }
    return dialog
}

private fun ComponentDialog.present() {
    show()
    window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

@Composable
private fun DialogTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
}

private fun iconFor(option: PauseMenuOption): ImageVector = when (option) {
    RomPauseMenuOption.SETTINGS, FirmwarePauseMenuOption.SETTINGS -> Icons.Rounded.Settings
    RomPauseMenuOption.SAVE_STATE -> Icons.Rounded.Save
    RomPauseMenuOption.LOAD_STATE -> Icons.Rounded.FileOpen
    RomPauseMenuOption.REWIND -> Icons.Rounded.FastRewind
    RomPauseMenuOption.CHEATS -> Icons.Rounded.Code
    RomPauseMenuOption.VIEW_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    RomPauseMenuOption.RESET, FirmwarePauseMenuOption.RESET -> Icons.Rounded.RestartAlt
    else -> Icons.AutoMirrored.Rounded.ExitToApp
}

/** Menu de pausa: mosaicos grandes en dos columnas. */
internal fun ComponentActivity.showMaterialPauseMenu(
    options: List<PauseMenuOption>,
    joystickEnabled: Boolean,
    onToggleJoystick: () -> Unit,
    onSelected: (PauseMenuOption) -> Unit,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
) {
    val title = getString(R.string.pause)
    val labels = options.map { getString(it.textResource) }
    val circles = listOf(Color(0xFF67D4FF), Color(0xFFA1C9FF), Color(0xFFFFAEE4), Color(0xFFFFB683), Color(0xFF80DA88))
    val tints = listOf(Color(0xFF004E5F), Color(0xFF0641A0), Color(0xFF8D0053), Color(0xFF753403), Color(0xFF00522C))

    // En horizontal hay poca altura: botones lado a lado y mosaicos pequenos en tres columnas
    val compact = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (compact) 3 else 2
    val buttonHeight = if (compact) 42.dp else 56.dp
    val switchText = if (joystickEnabled) "Cambiar a cruceta" else "Cambiar a joystick"
    val switchIcon = if (joystickEnabled) Icons.Rounded.Gamepad else Icons.Rounded.ControlCamera

    val dialog = materialDialog(compact = compact) { dialog ->
        val resumeButton: @Composable (Modifier) -> Unit = { modifier ->
            Button(onClick = { ConsoleSounds.click(); dialog.cancel() }, modifier = modifier.height(buttonHeight), shape = CircleShape) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Continuar", style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
            }
        }
        val switchButton: @Composable (Modifier) -> Unit = { modifier ->
            FilledTonalButton(
                onClick = {
                    ConsoleSounds.click()
                    onToggleJoystick()
                    dialog.cancel()
                },
                modifier = modifier.height(buttonHeight),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(switchIcon, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(switchText, style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }

        if (compact) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                resumeButton(Modifier.weight(1f))
                switchButton(Modifier.weight(1.3f))
            }
            Spacer(Modifier.height(8.dp))
        } else {
            DialogTitle(title)
            resumeButton(Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            switchButton(Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
            options.indices.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
                    row.forEach { index ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (compact) 48.dp else 68.dp)
                                .clip(RoundedCornerShape(if (compact) 18.dp else 26.dp))
                                .background(MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.9f))
                                .clickable {
                                    ConsoleSounds.click()
                                    onSelected(options[index])
                                    dialog.dismiss()
                                }
                                .padding(horizontal = if (compact) 8.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(if (compact) 30.dp else 40.dp).background(circles[index % 5], CircleShape), contentAlignment = Alignment.Center) {
                                Icon(
                                    iconFor(options[index]),
                                    contentDescription = null,
                                    modifier = Modifier.size(if (compact) 18.dp else 24.dp),
                                    tint = tints[index % 5],
                                )
                            }
                            Text(
                                text = labels[index],
                                modifier = Modifier.padding(start = if (compact) 6.dp else 10.dp),
                                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                            )
                        }
                    }
                    if (compact) {
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    dialog.setOnDismissListener { onDismiss() }
    dialog.setOnCancelListener { onCancel() }
    dialog.present()
}

/** Ranuras de guardado, con la captura de cada partida. */
internal fun ComponentActivity.showMaterialSaveStates(
    slots: List<SaveStateSlot>,
    dateFormat: SimpleDateFormat,
    timeFormat: SimpleDateFormat,
    onSelected: (SaveStateSlot) -> Unit,
    onDelete: (SaveStateSlot) -> List<SaveStateSlot>?,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
) {
    val title = getString(R.string.save_slot)
    val cancel = getString(R.string.cancel)
    val items = mutableStateOf(slots)

    val dialog = materialDialog { dialog ->
        DialogTitle(title)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var current by items
            current.forEach { slot ->
                val name = if (slot.slot == SaveStateSlot.QUICK_SAVE_SLOT) getString(R.string.quick_slot) else slot.slot.toString()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.9f))
                        .clickable {
                            ConsoleSounds.click()
                            dialog.dismiss()
                            onSelected(slot)
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val screenshot by produceState<ImageBitmap?>(null, slot.screenshot, slot.lastUsedDate) {
                        value = withContext(Dispatchers.IO) {
                            slot.screenshot?.let { uri ->
                                runCatching {
                                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                                }.getOrNull()
                            }
                        }
                    }

                    Box(
                        Modifier.size(width = 56.dp, height = 72.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        val image = screenshot
                        if (image != null) {
                            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            text = getString(if (slot.exists) R.string.save_state_slot else R.string.empty_slot, name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val date = slot.lastUsedDate
                        if (slot.exists && date != null) {
                            Text(
                                text = "${dateFormat.format(date)}\n${timeFormat.format(date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (slot.exists) {
                        IconButton(onClick = { onDelete(slot)?.let { current = it } }) {
                            Icon(Icons.Rounded.Delete, contentDescription = getString(R.string.delete))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FilledTonalButton(onClick = { ConsoleSounds.click(); dialog.cancel() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = CircleShape) {
            Text(cancel, style = MaterialTheme.typography.titleMedium)
        }
    }
    dialog.setOnDismissListener { onDismiss() }
    dialog.setOnCancelListener { onCancel() }
    dialog.present()
}

/** Avisos y confirmaciones dentro del juego. */
internal fun ComponentActivity.showMaterialMessage(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String? = null,
    cancelable: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val dialog = materialDialog(cancelable) { dialog ->
        DialogTitle(title)
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                ConsoleSounds.click()
                onConfirm()
                dialog.dismiss()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = CircleShape,
        ) {
            Text(confirmText, style = MaterialTheme.typography.titleMedium)
        }
        if (dismissText != null) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = { ConsoleSounds.click(); dialog.cancel() }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) {
                Text(dismissText, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    dialog.setOnDismissListener { onDismiss() }
    dialog.setOnCancelListener { onCancel() }
    dialog.present()
}
