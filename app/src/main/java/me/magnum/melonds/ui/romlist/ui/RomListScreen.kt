package me.magnum.melonds.ui.romlist.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import me.magnum.melonds.ui.emulator.DsSkinBackground
import me.magnum.melonds.ui.theme.AppThemes
import me.magnum.melonds.ui.theme.ConsoleSounds
import me.magnum.melonds.ui.theme.DarkMelonColors
import me.magnum.melonds.ui.theme.VividColors
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.res.colorResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalFocusManager
import android.app.Activity
import android.content.Context
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.util.Date
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.ContentAlpha
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LocalContentAlpha
import androidx.compose.material.LocalContentColor
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.ConsoleType
import me.magnum.melonds.domain.model.SortingMode
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.romlist.RomIcon

@Composable
fun RomListScreen(
    roms: List<Rom>?,
    isRefreshing: Boolean,
    hasSearchDirectories: Boolean,
    onSearchQueryChange: (String?) -> Unit,
    onSortChange: (SortingMode) -> Unit,
    onFirmwareBoot: (ConsoleType) -> Unit,
    onRomSelected: (Rom) -> Unit,
    onRomConfigClick: (Rom) -> Unit,
    onRefresh: () -> Unit,
    onDirectorySelected: (Uri) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToDsiWareManager: () -> Unit,
    retrieveRomIcon: suspend (Rom) -> RomIcon,
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    // La vista de cuadricula se quito
    val gridView = false

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val dark = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            val controller = WindowCompat.getInsetsController(it, view)
            controller.isAppearanceLightStatusBars = !dark && Build.VERSION.SDK_INT < Build.VERSION_CODES.S
            // Landscape shows its own clock and battery, so hide the system status bar there
            if (landscape) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // El menu usa siempre el fondo y los colores de la skin del juego
    val skin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = if (skin) {
        val context = LocalContext.current
        val deep = Color(VividColors.background(context))
        DarkMelonColors.copy(
            primaryVariant = Color(VividColors.light(context)),
            surface = deep,
            background = deep,
            onSurface = colorResource(android.R.color.system_accent1_50),
            onBackground = colorResource(android.R.color.system_accent1_100),
        )
    } else {
        MaterialTheme.colors
    }

    // El menu aparece suavemente cuando termina el saludo
    var showSplash by remember { mutableStateOf(splashPending && skin) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(showSplash) {
        // La melodia empieza cuando ya termino la animacion de inicio
        if (!showSplash) ConsoleSounds.releaseMusic()
        if (!showSplash) entrance.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 120f))
    }

    MaterialTheme(colors = colors) {
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
    Box(Modifier.fillMaxSize().background(colors.surface)) {
    SkinBackground()

    Scaffold(
        modifier = Modifier.graphicsLayer {
            alpha = entrance.value.coerceIn(0f, 1f)
            translationY = (1f - entrance.value) * 32.dp.toPx()
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        }.onPreviewKeyEvent {
            if (it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                when (it.key) {
                    Key.Menu -> {
                        showOverflowMenu = !showOverflowMenu
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        },
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                if (landscape) {
                    LandscapeHeader()
                } else {
                    RomListTopBar(
                        gridView = gridView,
                        onToggleView = {},
                        showOverflowMenu = showOverflowMenu,
                        onOverflowMenuChange = { showOverflowMenu = it },
                        onSortChange = onSortChange,
                        onFirmwareBoot = onFirmwareBoot,
                        onNavigateToDsiWareManager = onNavigateToDsiWareManager,
                        onRefresh = onRefresh,
                        onNavigateToSettings = onNavigateToSettings,
                    )
                }
            }
        },
        backgroundColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        if (landscape) {
            val bottomSpace = 56.dp
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
            ) {
                if (!hasSearchDirectories) {
                    NoSearchDirectoriesContent(
                        modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = bottomSpace),
                        onDirectorySelected = onDirectorySelected,
                    )
                } else if (roms != null) {
                    if (roms.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_roms_found),
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colors.onSurface,
                        )
                    } else {
                        RomCarousel(
                            modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = bottomSpace),
                            roms = roms,
                            compact = false,
                            color = cardColor(),
                            onRomSelected = onRomSelected,
                            onConfigClick = onRomConfigClick,
                            retrieveTitleIcon = retrieveRomIcon,
                        )
                    }
                }

                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)) {
                    ActionPill(
                        gridView = gridView,
                        showViewToggle = false,
                        onToggleView = {},
                        showOverflowMenu = showOverflowMenu,
                        onOverflowMenuChange = { showOverflowMenu = it },
                        onSortChange = onSortChange,
                        onFirmwareBoot = onFirmwareBoot,
                        onNavigateToDsiWareManager = onNavigateToDsiWareManager,
                        onRefresh = onRefresh,
                        onNavigateToSettings = onNavigateToSettings,
                    )
                }
            }
        } else if (hasSearchDirectories) {
            val color = cardColor()
            RomList(
                modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
                roms = roms,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding()),
                grid = gridView,
                header = if (!gridView && !roms.isNullOrEmpty()) {
                    {
                        // Los ultimos jugados van primero en el carrusel
                        val recent = roms.sortedByDescending { it.lastPlayed?.time ?: 0L }.take(10)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Recientes")
                            RomStack(
                                roms = recent,
                                color = color,
                                onRomSelected = onRomSelected,
                                onConfigClick = onRomConfigClick,
                                retrieveTitleIcon = retrieveRomIcon,
                            )
                            SectionTitle("Todos los juegos")
                        }
                    }
                } else {
                    null
                },
            ) { modifier, rom ->
                RomCard(
                    modifier = modifier,
                    rom = rom,
                    color = color,
                    grid = gridView,
                    first = roms?.firstOrNull()?.uri == rom.uri,
                    last = roms?.lastOrNull()?.uri == rom.uri,
                    onClick = { onRomSelected(rom) },
                    onConfigClick = { onRomConfigClick(rom) },
                    retrieveTitleIcon = { retrieveRomIcon(rom) },
                )
            }
        } else {
            NoSearchDirectoriesContent(
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                onDirectorySelected = onDirectorySelected,
            )
        }
    }
    if (showSplash) {
        ExpressiveSplash(onFinished = { showSplash = false })
    }
    }
    }
    }
}
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colors.onSurface,
    )
}

/** El mismo fondo animado de la skin del juego, sin los marcos de las pantallas. */
@Composable
private fun SkinBackground() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val context = LocalContext.current
    val theme = AppThemes.current
    val background = remember(theme) { DsSkinBackground(context, solid = true) }
    val frame = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frame.longValue = it }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        frame.longValue // vuelve a dibujar en cada cuadro
        drawIntoCanvas {
            background.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt(), emptyList())
        }
    }
}

@Composable
private fun cardColor(): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return MaterialTheme.colors.background
    // Azul vivo y solido, como los widgets del telefono
    return Color(VividColors.card(LocalContext.current))
}

private class MenuEntry(val text: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun PillMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>) {
    val circles = listOf(Color(0xFF67D4FF), Color(0xFFFFAEE4), Color(0xFFFFB683))
    val tints = listOf(Color(0xFF004E5F), Color(0xFF8D0053), Color(0xFF753403))

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colors.surface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            entries.forEachIndexed { index, entry ->
                val top = if (index == 0) 22.dp else 4.dp
                val bottom = if (index == entries.lastIndex) 22.dp else 4.dp
                Row(
                    modifier = Modifier
                        .width(280.dp)
                        .clip(RoundedCornerShape(top, top, bottom, bottom))
                        .background(cardColor())
                        .clickable {
                            ConsoleSounds.click()
                            onDismiss()
                            entry.onClick()
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).background(circles[index % 3], CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(entry.icon, contentDescription = null, tint = tints[index % 3])
                    }
                    Text(
                        modifier = Modifier.padding(start = 12.dp),
                        text = entry.text,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colors.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun RomListTopBar(
    gridView: Boolean,
    onToggleView: () -> Unit,
    showOverflowMenu: Boolean,
    onOverflowMenuChange: (Boolean) -> Unit,
    onSortChange: (SortingMode) -> Unit,
    onFirmwareBoot: (ConsoleType) -> Unit,
    onNavigateToDsiWareManager: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    TopAppBar(
        title = {
            Text("Expressive DS", fontWeight = FontWeight.Bold)
        },
        backgroundColor = Color.Transparent,
        contentColor = MaterialTheme.colors.onSurface,
        elevation = 0.dp,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        actions = {
            CompositionLocalProvider(LocalContentAlpha provides ContentAlpha.high) {
                ActionPill(
                    gridView = gridView,
                    onToggleView = onToggleView,
                    showOverflowMenu = showOverflowMenu,
                    onOverflowMenuChange = onOverflowMenuChange,
                    onSortChange = onSortChange,
                    onFirmwareBoot = onFirmwareBoot,
                    onNavigateToDsiWareManager = onNavigateToDsiWareManager,
                    onRefresh = onRefresh,
                    onNavigateToSettings = onNavigateToSettings,
                    showViewToggle = false,
                )
            }
        },
    )
}

@Composable
private fun ActionPill(
    showViewToggle: Boolean,
    gridView: Boolean,
    onToggleView: () -> Unit,
    showOverflowMenu: Boolean,
    onOverflowMenuChange: (Boolean) -> Unit,
    onSortChange: (SortingMode) -> Unit,
    onFirmwareBoot: (ConsoleType) -> Unit,
    onNavigateToDsiWareManager: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showFirmwareMenu by remember { mutableStateOf(false) }
    var showSoundSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    if (showThemeSheet) {
        ThemeSheet(onDismiss = { showThemeSheet = false })
    }
    if (showSoundSheet) {
        SoundSheet(onDismiss = { showSoundSheet = false })
    }

    val actionFocusRequesters = remember { List(4) { FocusRequester() } }
    var lastFocusedActionIndex by rememberSaveable { mutableIntStateOf(-1) }

    fun actionModifier(index: Int) = Modifier
        .focusRequester(actionFocusRequesters[index])
        .onFocusChanged { if (it.isFocused) lastFocusedActionIndex = index }

    Row(
        modifier = Modifier
            .padding(end = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 0.dp else 8.dp)
            .background(cardColor(), CircleShape)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    actionFocusRequesters[lastFocusedActionIndex.coerceIn(0, 3)].requestFocus()
                }
            }
            .focusable(),
    ) {
        if (showViewToggle) IconButton(onClick = onToggleView) {
            Icon(
                imageVector = if (gridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = "Cambiar vista",
            )
        }

        Box {
            IconButton(modifier = actionModifier(0), onClick = { ConsoleSounds.click(); showSortMenu = true }) {
                Icon(painterResource(R.drawable.ic_sort), stringResource(R.string.action_sort_roms))
            }
            PillMenu(
                expanded = showSortMenu,
                onDismiss = { showSortMenu = false },
                entries = listOf(
                    MenuEntry(stringResource(R.string.action_sort_alphabetically), Icons.Default.SortByAlpha) {
                        onSortChange(SortingMode.ALPHABETICALLY)
                    },
                    MenuEntry(stringResource(R.string.action_sort_recently_played), Icons.Default.AccessTime) {
                        onSortChange(SortingMode.RECENTLY_PLAYED)
                    },
                ),
            )
        }

        Box {
            IconButton(modifier = actionModifier(1), onClick = { ConsoleSounds.click(); showFirmwareMenu = true }) {
                Icon(painterResource(R.drawable.ic_firmware), stringResource(R.string.action_boot_firmware))
            }
            PillMenu(
                expanded = showFirmwareMenu,
                onDismiss = { showFirmwareMenu = false },
                entries = listOf(
                    MenuEntry(stringResource(R.string.console_ds), Icons.Default.Memory) {
                        onFirmwareBoot(ConsoleType.DS)
                    },
                    MenuEntry(stringResource(R.string.console_dsi), Icons.Default.Memory) {
                        onFirmwareBoot(ConsoleType.DSi)
                    },
                ),
            )
        }

        IconButton(modifier = actionModifier(2), onClick = { ConsoleSounds.click(); showThemeSheet = true }) {
            Icon(Icons.Default.Palette, contentDescription = "Temas")
        }

        Box {
            IconButton(modifier = actionModifier(3), onClick = { ConsoleSounds.click(); onOverflowMenuChange(true) }) {
                Icon(Icons.Default.MoreVert, contentDescription = null)
            }
            PillMenu(
                expanded = showOverflowMenu,
                onDismiss = { onOverflowMenuChange(false) },
                entries = listOf(
                    MenuEntry(stringResource(R.string.dsiware_manager), Icons.Default.Apps, onNavigateToDsiWareManager),
                    MenuEntry(stringResource(R.string.action_refresh_rom_list), Icons.Default.Refresh, onRefresh),
                    MenuEntry(stringResource(R.string.settings), Icons.Default.Settings, onNavigateToSettings),
                    MenuEntry("Sonido", Icons.Default.VolumeUp) { showSoundSheet = true },
                ),
            )
        }
    }
}

@Composable
private fun LandscapeHeader() {
    val context = LocalContext.current
    var time by remember { mutableStateOf("") }
    var battery by remember { mutableIntStateOf(0) }
    var charging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            time = DateFormat.getTimeFormat(context).format(Date())
            val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (status != null) {
                val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
                val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                battery = level * 100 / scale
                charging = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            }
            delay(5000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Expressive DS",
            style = MaterialTheme.typography.h6,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colors.onSurface,
        )
        Row(
            modifier = Modifier.background(cardColor(), CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(time, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onSurface)
            Icon(
                imageVector = if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colors.onSurface,
            )
            Text("$battery%", fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onSurface)
        }
    }
}
