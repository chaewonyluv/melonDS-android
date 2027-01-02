package me.magnum.melonds.ui.romdetails.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import me.magnum.melonds.ui.theme.ConsoleSounds
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import me.magnum.melonds.ui.common.melonTextButtonColors
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.magnum.melonds.R
import me.magnum.melonds.common.Permission
import me.magnum.melonds.common.contracts.FilePickerContract
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.domain.model.rom.config.RomConfig
import me.magnum.melonds.domain.model.rom.config.RuntimeConsoleType
import me.magnum.melonds.domain.model.rom.config.RuntimeMicSource
import me.magnum.melonds.ui.common.MelonPreviewSet
import me.magnum.melonds.ui.common.component.dialog.TextInputDialog
import me.magnum.melonds.ui.common.component.dialog.rememberTextInputDialogState
import me.magnum.melonds.ui.layouts.LayoutSelectorActivity
import me.magnum.melonds.ui.romdetails.model.RomConfigUiModel
import me.magnum.melonds.ui.romdetails.model.RomConfigUiState
import me.magnum.melonds.ui.romdetails.model.RomConfigUpdateEvent
import me.magnum.melonds.ui.romdetails.model.RomGbaSlotConfigUiModel
import me.magnum.melonds.ui.theme.MelonTheme
import java.util.Date
import java.util.UUID

@Composable
fun RomConfigUi(
    modifier: Modifier,
    contentPadding: PaddingValues,
    rom: Rom,
    romConfigUiState: RomConfigUiState,
    onConfigUpdate: (RomConfigUpdateEvent) -> Unit,
) {
    when (romConfigUiState) {
        is RomConfigUiState.Loading -> Loading(modifier.padding(contentPadding))
        is RomConfigUiState.Ready -> Content(
            modifier = modifier,
            contentPadding = contentPadding,
            rom = rom,
            romConfig = romConfigUiState.romConfigUiModel,
            onConfigUpdate = onConfigUpdate,
        )
    }
}

@Composable
private fun Loading(modifier: Modifier) {
    Box(modifier) {
        CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = MaterialTheme.colors.onSurface,
        )
    }
}

@Composable
private fun Content(
    modifier: Modifier,
    contentPadding: PaddingValues,
    rom: Rom,
    romConfig: RomConfigUiModel,
    onConfigUpdate: (RomConfigUpdateEvent) -> Unit,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState())
            .padding(
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            )
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(contentPadding.calculateTopPadding() + 12.dp))
        val renameDialogState = rememberTextInputDialogState()
        OptionCard(
            title = stringResource(id = R.string.label_rom_config_custom_name),
            value = romConfig.customName ?: rom.name,
            icon = Icons.Rounded.Edit,
            tone = 0,
            first = true,
            onClick = {
                renameDialogState.show(
                    initialText = romConfig.customName ?: rom.name,
                    onConfirm = { newName -> onConfigUpdate(RomConfigUpdateEvent.CustomNameUpdate(newName.ifBlank { null })) },
                )
            }
        )
        TextInputDialog(
            title = stringResource(id = R.string.label_rom_config_custom_name),
            dialogState = renameDialogState,
            textValidator = { true },
            onDelete = {
                onConfigUpdate(RomConfigUpdateEvent.CustomNameUpdate(null))
            },
        )

        val consoleOptions = stringArrayResource(id = R.array.game_runtime_console_type_options)
        ChoiceCard(
            icon = Icons.Rounded.Memory,
            tone = 0,
            title = stringResource(id = R.string.label_rom_config_console),
            value = consoleOptions[romConfig.runtimeConsoleType.ordinal],
            items = consoleOptions.toList(),
            selectedItemIndex = romConfig.runtimeConsoleType.ordinal,
            onItemSelected = {
                onConfigUpdate(RomConfigUpdateEvent.RuntimeConsoleUpdate(RuntimeConsoleType.entries[it]))
            },
            enabled = !rom.isDsiWareTitle,
        )

        val micSourceOptions = stringArrayResource(id = R.array.game_runtime_mic_source_options)
        ChoiceCard(
            icon = Icons.Rounded.Mic,
            tone = 1,
            title = stringResource(id = R.string.microphone_source),
            value = micSourceOptions[romConfig.runtimeMicSource.ordinal],
            items = micSourceOptions.toList(),
            selectedItemIndex = romConfig.runtimeMicSource.ordinal,
            onItemSelected = {
                onConfigUpdate(RomConfigUpdateEvent.RuntimeMicSourceUpdate(RuntimeMicSource.entries[it]))
            }
        )

        val context = LocalContext.current
        val layoutSelectorLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val layoutId = result.data?.getStringExtra(LayoutSelectorActivity.KEY_SELECTED_LAYOUT_ID)?.let { UUID.fromString(it) }
                onConfigUpdate(RomConfigUpdateEvent.LayoutUpdate(layoutId))
            }
        }
        OptionCard(
            title = stringResource(id = R.string.controller_layout),
            value = romConfig.layoutName ?: stringResource(id = R.string.use_global_layout),
            icon = Icons.Rounded.Gamepad,
            tone = 1,
            last = true,
            onClick = {
                val intent = Intent(context, LayoutSelectorActivity::class.java).apply {
                    putExtra(LayoutSelectorActivity.KEY_SELECTED_LAYOUT_ID, romConfig.layoutId?.toString())
                }
                layoutSelectorLauncher.launch(intent)
            }
        )

        val gbaSlotOptions = stringArrayResource(id = R.array.gba_slot_options)
        ChoiceCard(
            icon = Icons.Rounded.SdCard,
            tone = 2,
            first = true,
            last = romConfig.gbaSlotConfig.type != RomGbaSlotConfigUiModel.Type.GbaRom,
            title = stringResource(id = R.string.label_rom_config_gba_slot),
            value = gbaSlotOptions[romConfig.gbaSlotConfig.type.ordinal],
            items = gbaSlotOptions.toList(),
            selectedItemIndex = romConfig.gbaSlotConfig.type.ordinal,
            onItemSelected = {
                onConfigUpdate(RomConfigUpdateEvent.GbaSlotTypeUpdated(RomGbaSlotConfigUiModel.Type.entries[it]))
            }
        )

        val gbaRomSelectorLauncher = rememberLauncherForActivityResult(FilePickerContract(Permission.READ)) { result ->
            if (result != null) {
                onConfigUpdate(RomConfigUpdateEvent.GbaRomPathUpdate(result))
            }
        }
        val gbaSaveSelectorLauncher = rememberLauncherForActivityResult(FilePickerContract(Permission.READ_WRITE)) { result ->
            if (result != null) {
                onConfigUpdate(RomConfigUpdateEvent.GbaSavePathUpdate(result))
            }
        }

        AnimatedVisibility(visible = romConfig.gbaSlotConfig.type == RomGbaSlotConfigUiModel.Type.GbaRom) {
            Column {
                OptionCard(
                    title = stringResource(id = R.string.label_rom_config_gba_rom_path),
                    value = romConfig.gbaSlotConfig.gbaRomPath?.toString() ?: stringResource(id = R.string.not_set),
                    icon = Icons.Rounded.FolderOpen,
                    tone = 2,
                    onClick = {
                        gbaRomSelectorLauncher.launch(Pair(null, null))
                    }
                )

                OptionCard(
                    title = stringResource(id = R.string.label_rom_config_gba_save_path),
                    value = romConfig.gbaSlotConfig.gbaSavePath?.toString() ?: stringResource(id = R.string.not_set),
                    icon = Icons.Rounded.Save,
                    tone = 2,
                    last = true,
                    onClick = {
                        gbaSaveSelectorLauncher.launch(Pair(null, null))
                    }
                )
            }
        }

        Spacer(Modifier.height(contentPadding.calculateBottomPadding()))
    }
}

@Composable
internal fun romCardColor(): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return MaterialTheme.colors.background
    val context = LocalContext.current
    return if (isSystemInDarkTheme()) dynamicDarkColorScheme(context).surfaceBright
    else dynamicLightColorScheme(context).surfaceBright
}

@Composable
private fun OptionCard(
    title: String,
    value: String,
    icon: ImageVector,
    tone: Int,
    first: Boolean = false,
    last: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val circles = listOf(Color(0xFF67D4FF), Color(0xFFFFAEE4), Color(0xFFFFB683))
    val tints = listOf(Color(0xFF004E5F), Color(0xFF8D0053), Color(0xFF753403))
    val top = if (first) 24.dp else 4.dp
    val bottom = if (last) 24.dp else 4.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (last) 16.dp else 3.dp)
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(romCardColor())
            .clickable(enabled = enabled) {
                ConsoleSounds.click()
                onClick()
            }
            .heightIn(min = 76.dp)
            .padding(16.dp)
            .alpha(if (enabled) 1f else 0.4f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(circles[tone], CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tints[tone])
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colors.onSurface,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                color = MaterialTheme.colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    value: String,
    items: List<String>,
    selectedItemIndex: Int,
    onItemSelected: (Int) -> Unit,
    icon: ImageVector,
    tone: Int,
    first: Boolean = false,
    last: Boolean = false,
    enabled: Boolean = true,
) {
    var showDialog by remember { mutableStateOf(false) }

    OptionCard(title, value, icon, tone, first, last, enabled) { showDialog = true }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colors.surface,
            title = { Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onSurface) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable {
                                    onItemSelected(index)
                                    showDialog = false
                                }
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = index == selectedItemIndex,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaterialTheme.colors.secondary,
                                    unselectedColor = MaterialTheme.colors.onBackground,
                                ),
                            )
                            Text(
                                modifier = Modifier.padding(start = 16.dp),
                                text = item,
                                color = MaterialTheme.colors.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }, colors = melonTextButtonColors()) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@MelonPreviewSet
@Composable
private fun PreviewRomConfigUi() {
    MelonTheme {
        RomConfigUi(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(0.dp),
            rom = Rom(
                name = "Professor Layton and the Unwound Future",
                developerName = "Nontendo",
                fileName = "layton.nds",
                uri = Uri.EMPTY,
                parentTreeUri = Uri.EMPTY,
                config = RomConfig(),
                lastPlayed = Date(),
                isDsiWareTitle = false,
                retroAchievementsHash = "",
            ),
            romConfigUiState = RomConfigUiState.Ready(
                RomConfigUiModel(
                    layoutName = "Default",
                    gbaSlotConfig = RomGbaSlotConfigUiModel(type = RomGbaSlotConfigUiModel.Type.GbaRom)
                ),
            ),
            onConfigUpdate = { },
        )
    }
}