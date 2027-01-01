package me.magnum.melonds.ui.common.rom

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.ConfigurationDirResult
import me.magnum.melonds.domain.model.ConsoleType
import me.magnum.melonds.domain.model.emulator.validation.FirmwareLaunchPreconditionCheckResult
import me.magnum.melonds.domain.model.emulator.validation.RomLaunchPreconditionCheckResult
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.common.rom.model.LaunchValidationResult
import me.magnum.melonds.ui.dsiwaremanager.DSiWareManagerActivity
import me.magnum.melonds.ui.settings.SettingsActivity

class EmulatorLaunchValidatorDelegate(
    private val context: ComponentActivity,
    private val callback: Callback,
) {

    private val viewModel by context.viewModels<EmulatorLaunchValidationViewModel>()

    private val firmwareSettingsLauncher = context.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        returningFromSetup = true
        viewModel.onReturnFromFirmwareSettings()
    }
    private val dsiWareManagerLauncher = context.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        returningFromSetup = true
        viewModel.onReturnFromDsiWareManagerSetup()
    }

    /** Verdadero mientras se revisa de nuevo al volver de la configuracion: si sigue sin estar listo, no se repite el aviso. */
    private var returningFromSetup = false

    init {
        context.lifecycleScope.launch {
            context.lifecycle.repeatOnLifecycle(Lifecycle.State.CREATED) {
                viewModel.romValidationResult.collect {
                    val quiet = returningFromSetup
                    returningFromSetup = false
                    when (it) {
                        is LaunchValidationResult.Firmware -> {
                            when (it.result) {
                                is FirmwareLaunchPreconditionCheckResult.Success -> callback.onFirmwareValidated(it.result.consoleType)
                                is FirmwareLaunchPreconditionCheckResult.BiosConfigurationIncorrect -> {
                                    if (quiet) callback.onValidationAborted() else showIncorrectConfigurationDirectoryDialogForFirmware(it.result.configurationDirectoryResult)
                                }
                            }
                        }
                        is LaunchValidationResult.Rom -> {
                            when (it.result) {
                                is RomLaunchPreconditionCheckResult.Success -> callback.onRomValidated(it.result.rom)
                                is RomLaunchPreconditionCheckResult.DSiWareTitleValidationFailed -> {
                                    if (quiet) callback.onValidationAborted() else showDsiWareTitleLoadIssueDialog(it.result.reason)
                                }
                                is RomLaunchPreconditionCheckResult.BiosConfigurationIncorrect -> {
                                    if (quiet) callback.onValidationAborted() else showIncorrectConfigurationDirectoryDialogForRom(it.result.configurationDirectoryResult)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun validateRom(rom: Rom) {
        viewModel.validateRomForLaunch(rom)
    }

    fun validateFirmware(consoleType: ConsoleType) {
        viewModel.validateFirmwareForLaunch(consoleType)
    }

    private fun showIncorrectConfigurationDirectoryDialogForFirmware(configurationDirResult: ConfigurationDirResult) {
        showMaterialDialog(
            icon = Icons.Rounded.Memory,
            title = context.getString(R.string.firmware_launch_failed),
            message = context.getString(R.string.firmware_launch_bad_setup),
            confirmText = context.getString(R.string.settings),
            onConfirm = { openFirmwareSettings() },
            dismissText = context.getString(R.string.cancel),
            onDismissButton = { callback.onValidationAborted() },
            onCancel = { callback.onValidationAborted() },
        )
    }

    private fun showIncorrectConfigurationDirectoryDialogForRom(configurationDirResult: ConfigurationDirResult) {
        showMaterialDialog(
            icon = Icons.Rounded.Memory,
            title = context.getString(R.string.rom_launch_failed),
            message = context.getString(R.string.rom_launch_custom_bios_firmware_bad_setup),
            confirmText = context.getString(R.string.settings),
            onConfirm = { openFirmwareSettings() },
            dismissText = context.getString(R.string.cancel),
            onDismissButton = { callback.onValidationAborted() },
            onCancel = { callback.onValidationAborted() },
        )
    }

    private fun showDsiWareTitleLoadIssueDialog(reason: RomLaunchPreconditionCheckResult.DSiWareTitleValidationFailed.Reason) {
        val message = when (reason) {
            RomLaunchPreconditionCheckResult.DSiWareTitleValidationFailed.Reason.NandError -> context.getString(R.string.failed_launch_dsiware_title_check_failed)
            RomLaunchPreconditionCheckResult.DSiWareTitleValidationFailed.Reason.RomParseError -> context.getString(R.string.failed_launch_dsiware_title_rom_failed)
            RomLaunchPreconditionCheckResult.DSiWareTitleValidationFailed.Reason.TitleNotInstalled -> context.getString(R.string.failed_launch_dsiware_title_not_installed)
        }

        showMaterialDialog(
            icon = Icons.Rounded.SdStorage,
            title = context.getString(R.string.failed_launch_dsiware_title),
            message = message,
            confirmText = context.getString(R.string.dsiware_manager),
            onConfirm = {
                val intent = Intent(context, DSiWareManagerActivity::class.java)
                dsiWareManagerLauncher.launch(intent)
            },
            dismissText = context.getString(R.string.cancel),
            onDismissButton = { callback.onValidationAborted() },
            onCancel = { callback.onValidationAborted() },
        )
    }

    private fun showInvalidDirectoryAccessDialog() {
        showMaterialDialog(
            icon = Icons.Rounded.Folder,
            title = context.getString(R.string.error_invalid_directory),
            message = context.getString(R.string.error_invalid_directory_description),
            confirmText = context.getString(R.string.ok),
            onDismiss = { callback.onValidationAborted() },
        )
    }

    private fun openFirmwareSettings() {
        val intent = Intent(context, SettingsActivity::class.java).apply {
            putExtra(SettingsActivity.KEY_ENTRY_POINT, SettingsActivity.CUSTOM_FIRMWARE_ENTRY_POINT)
        }
        firmwareSettingsLauncher.launch(intent)
    }

    /** Aviso Material You con el fondo desenfocado (Android 12 o superior). */
    private fun showMaterialDialog(
        icon: ImageVector,
        title: String,
        message: String,
        confirmText: String,
        onConfirm: () -> Unit = {},
        dismissText: String? = null,
        onDismissButton: () -> Unit = {},
        onCancel: () -> Unit = {},
        onDismiss: () -> Unit = {},
    ) {
        val dialog = ComponentDialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val blurEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context.windowManager.isCrossWindowBlurEnabled

        val content = ComposeView(dialog.context).apply {
            setContent {
                val dark = isSystemInDarkTheme()
                val colors = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
                    }
                    dark -> darkColorScheme()
                    else -> lightColorScheme()
                }

                MaterialTheme(colorScheme = colors) {
                    MaterialDialogContent(
                        icon = icon,
                        title = title,
                        message = message,
                        confirmText = confirmText,
                        dismissText = dismissText,
                        translucent = blurEnabled,
                        onConfirm = {
                            dialog.dismiss()
                            onConfirm()
                        },
                        onDismissButton = {
                            dialog.dismiss()
                            onDismissButton()
                        },
                    )
                }
            }
        }

        dialog.setContentView(content)
        dialog.setOnCancelListener { onCancel() }
        dialog.setOnDismissListener { onDismiss() }

        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(if (blurEnabled) 0.32f else 0.6f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 90 }
            }
        }

        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    interface Callback {
        fun onRomValidated(rom: Rom)
        fun onFirmwareValidated(consoleType: ConsoleType)
        fun onValidationAborted()
    }
}

@Composable
private fun MaterialDialogContent(
    icon: ImageVector,
    title: String,
    message: String,
    confirmText: String,
    dismissText: String?,
    translucent: Boolean,
    onConfirm: () -> Unit,
    onDismissButton: () -> Unit,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
    }

    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 0.85f + 0.15f * appear.value
                    scaleX = scale
                    scaleY = scale
                    alpha = appear.value.coerceIn(0f, 1f)
                },
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (translucent) 0.86f else 1f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(32.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) {
                        Text(confirmText, style = MaterialTheme.typography.titleMedium)
                    }
                    if (dismissText != null) {
                        FilledTonalButton(onClick = onDismissButton, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) {
                            Text(dismissText, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}
