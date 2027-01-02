package me.magnum.melonds.ui.romlist.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.graphics.compositeOver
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
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    // La vista de cuadricula se quito
    val gridView = false

    BackHandler(isSearchActive) {
        isSearchActive = false
        searchQuery = ""
        onSearchQueryChange(null)
    }

    // Cierra el teclado en cuanto se sale de la busqueda, sin esperar a que termine la animacion
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var wasSearching by remember { mutableStateOf(false) }
    LaunchedEffect(isSearchActive) {
        if (!isSearchActive && wasSearching) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
        wasSearching = isSearchActive
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val dark = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            val controller = WindowCompat.getInsetsController(it, view)
            controller.isAppearanceLightStatusBars = !dark
            // Landscape shows its own clock and battery, so hide the system status bar there
            if (landscape) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // En modo oscuro el menu usa los mismos azules que la skin del juego
    val skin = dark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = if (skin) {
        val deep = colorResource(android.R.color.system_accent1_900)
        MaterialTheme.colors.copy(
            surface = deep,
            background = deep,
            onSurface = colorResource(android.R.color.system_accent1_50),
            onBackground = colorResource(android.R.color.system_accent1_100),
        )
    } else {
        MaterialTheme.colors
    }
    val backdrop = if (skin) {
        Brush.verticalGradient(
            listOf(colorResource(android.R.color.system_accent1_900), colorResource(android.R.color.system_accent1_800)),
        )
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colors.surface, MaterialTheme.colors.surface))
    }

    MaterialTheme(colors = colors) {
    Box(Modifier.fillMaxSize().background(backdrop)) {
    ExpressiveBackground()

    Scaffold(
        modifier = Modifier.onPreviewKeyEvent {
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
                AnimatedContent(
                    targetState = isSearchActive,
                    transitionSpec = {
                        (fadeIn(tween(450, delayMillis = 80)) + slideInVertically(tween(450)) { -it / 3 }) togetherWith
                            fadeOut(tween(200))
                    },
                    label = "barraSuperior",
                ) { searching ->
                    if (searching) {
                        SearchTopBar(
                            query = searchQuery,
                            onQueryChange = { query ->
                                searchQuery = query
                                onSearchQueryChange(query)
                            },
                            onClose = {
                                isSearchActive = false
                                searchQuery = ""
                                onSearchQueryChange(null)
                            },
                        )
                    } else if (landscape) {
                        LandscapeHeader()
                    } else {
                        RomListTopBar(
                            gridView = gridView,
                            onToggleView = {},
                            showOverflowMenu = showOverflowMenu,
                            onOverflowMenuChange = { showOverflowMenu = it },
                            onSearchClick = { isSearchActive = true },
                            onSortChange = onSortChange,
                            onFirmwareBoot = onFirmwareBoot,
                            onNavigateToDsiWareManager = onNavigateToDsiWareManager,
                            onRefresh = onRefresh,
                            onNavigateToSettings = onNavigateToSettings,
                        )
                    }
                }
            }
        },
        backgroundColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        if (landscape) {
            val bottomSpace by animateDpAsState(
                targetValue = if (isSearchActive) 0.dp else 56.dp,
                animationSpec = spring(stiffness = 220f),
                label = "espacioCapsula",
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            ) {
                if (!hasSearchDirectories) {
                    NoSearchDirectoriesContent(
                        modifier = Modifier.fillMaxSize().padding(bottom = bottomSpace),
                        onDirectorySelected = onDirectorySelected,
                    )
                } else if (roms != null) {
                    // Al buscar sin escribir nada, primero salen los juegos jugados recientemente
                    val shown = if (isSearchActive && searchQuery.isBlank()) {
                        roms.sortedByDescending { it.lastPlayed?.time ?: 0L }
                    } else {
                        roms
                    }
                    if (shown.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_roms_found),
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colors.onSurface,
                        )
                    } else {
                        val color = cardColor().copy(alpha = 0.9f)
                        AnimatedContent(
                            targetState = isSearchActive,
                            transitionSpec = {
                                (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 8 }) togetherWith fadeOut(tween(150))
                            },
                            label = "carruselOLista",
                        ) { searching ->
                            if (searching) {
                                // Al buscar, los juegos salen como lista de capsulas en dos columnas
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    items(items = shown, key = { it.uri.toString() }) { rom ->
                                        RomCard(
                                            modifier = Modifier.animateItem(),
                                            rom = rom,
                                            color = color,
                                            grid = false,
                                            first = false,
                                            last = false,
                                            onClick = { onRomSelected(rom) },
                                            onConfigClick = { onRomConfigClick(rom) },
                                            retrieveTitleIcon = { retrieveRomIcon(rom) },
                                        )
                                    }
                                }
                            } else {
                                RomCarousel(
                                    modifier = Modifier.fillMaxSize().padding(bottom = bottomSpace),
                                    roms = shown,
                                    compact = false,
                                    color = color,
                                    onRomSelected = onRomSelected,
                                    onConfigClick = onRomConfigClick,
                                    retrieveTitleIcon = retrieveRomIcon,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isSearchActive,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                    enter = fadeIn(tween(450, delayMillis = 120)) + slideInVertically(spring(stiffness = 220f)) { it },
                    exit = fadeOut(tween(200)) + slideOutVertically(tween(300)) { it },
                ) {
                    ActionPill(
                        gridView = gridView,
                        showViewToggle = false,
                        onToggleView = {},
                        showOverflowMenu = showOverflowMenu,
                        onOverflowMenuChange = { showOverflowMenu = it },
                        onSearchClick = { isSearchActive = true },
                        onSortChange = onSortChange,
                        onFirmwareBoot = onFirmwareBoot,
                        onNavigateToDsiWareManager = onNavigateToDsiWareManager,
                        onRefresh = onRefresh,
                        onNavigateToSettings = onNavigateToSettings,
                    )
                }
            }
        } else if (hasSearchDirectories) {
            val color = cardColor().copy(alpha = 0.85f)
            RomList(
                modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
                roms = roms,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding()),
                grid = gridView,
                header = if (!gridView && !isSearchActive && !roms.isNullOrEmpty()) {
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

private class Particle(val x: Float, val y: Float, val seed: Float)

@Composable
private fun ExpressiveBackground() {
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> null
        isSystemInDarkTheme() -> dynamicDarkColorScheme(context)
        else -> dynamicLightColorScheme(context)
    }
    val skin = scheme != null && isSystemInDarkTheme()
    val primary = if (skin) colorResource(android.R.color.system_accent1_300) else scheme?.primary ?: MaterialTheme.colors.secondary
    val tertiary = if (skin) colorResource(android.R.color.system_accent3_200) else scheme?.tertiary ?: primary
    val secondary = if (skin) colorResource(android.R.color.system_accent1_500) else scheme?.secondary ?: primary

    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
        }
    }
    val particles = remember {
        val random = Random(7)
        List(30) { Particle(random.nextFloat(), random.nextFloat(), random.nextFloat()) }
    }
    val path = remember { Path() }

    // Dot pattern, drawn apart so it is not redrawn on every frame
    Canvas(Modifier.fillMaxSize()) {
        val step = 26.dp.toPx()
        var row = 0
        var y = step / 2
        while (y < size.height) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width) {
                drawCircle(primary.copy(alpha = 0.10f), 1.6.dp.toPx(), Offset(x, y))
                x += step
            }
            y += step
            row++
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = time.floatValue
        val unit = size.minDimension

        fun glow(color: Color, center: Offset, radius: Float) {
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent), center, radius), radius, center)
        }

        fun wavy(center: Offset, radius: Float, waves: Int, rotation: Float) {
            path.rewind()
            for (i in 0..120) {
                val angle = i / 120f * 2f * PI.toFloat()
                val r = radius * (1f + 0.09f * sin(angle * waves))
                val x = center.x + r * cos(angle + rotation)
                val y = center.y + r * sin(angle + rotation)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }

        // Soft blurred lights
        glow(primary, Offset(size.width * (0.15f + 0.08f * sin(t * 0.21f)), size.height * 0.22f), unit * 0.65f)
        glow(tertiary, Offset(size.width * 0.88f, size.height * (0.68f + 0.08f * cos(t * 0.17f))), unit * 0.75f)
        glow(secondary, Offset(size.width * (0.45f + 0.15f * cos(t * 0.13f)), size.height * 1.02f), unit * 0.55f)

        // Material 3 Expressive shapes, slowly rotating
        wavy(Offset(size.width * 0.96f, size.height * 0.10f), unit * 0.26f, 9, t * 0.10f)
        drawPath(path, tertiary.copy(alpha = 0.18f))
        wavy(Offset(size.width * 0.04f, size.height * 0.86f), unit * 0.32f, 12, -t * 0.08f)
        drawPath(path, primary.copy(alpha = 0.16f))
        wavy(Offset(size.width * 0.72f, size.height * 0.92f), unit * 0.13f, 7, t * 0.18f)
        drawPath(path, secondary.copy(alpha = 0.35f), style = Stroke(3.dp.toPx()))

        // Floating particles
        particles.forEachIndexed { index, p ->
            val rise = (p.y - t * (0.012f + 0.025f * p.seed)) % 1f
            val y = (if (rise < 0f) rise + 1f else rise) * size.height
            val x = (p.x + 0.02f * sin(t * 0.5f + p.seed * 6f)) * size.width
            val radius = (2f + 4f * p.seed).dp.toPx()
            val alpha = 0.25f + 0.25f * (0.5f + 0.5f * sin(t * 1.3f + p.seed * 20f))
            if (index % 4 == 0) {
                val big = radius * 1.8f
                val small = radius * 0.4f
                path.rewind()
                path.moveTo(x, y - big)
                path.quadraticTo(x + small, y - small, x + big, y)
                path.quadraticTo(x + small, y + small, x, y + big)
                path.quadraticTo(x - small, y + small, x - big, y)
                path.quadraticTo(x - small, y - small, x, y - big)
                path.close()
                drawPath(path, tertiary.copy(alpha = alpha + 0.2f))
            } else {
                drawCircle(primary.copy(alpha = alpha), radius * 0.7f, Offset(x, y))
            }
        }
    }
}

@Composable
private fun cardColor(): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return MaterialTheme.colors.background
    val context = LocalContext.current
    // El mismo cristal azul de los botones de la skin
    return if (isSystemInDarkTheme()) {
        colorResource(android.R.color.system_accent1_300).copy(alpha = 0.24f)
            .compositeOver(colorResource(android.R.color.system_accent1_800))
    } else {
        dynamicLightColorScheme(context).surfaceBright
    }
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
    onSearchClick: () -> Unit,
    onSortChange: (SortingMode) -> Unit,
    onFirmwareBoot: (ConsoleType) -> Unit,
    onNavigateToDsiWareManager: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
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
                    onSearchClick = onSearchClick,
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
    onSearchClick: () -> Unit,
    onSortChange: (SortingMode) -> Unit,
    onFirmwareBoot: (ConsoleType) -> Unit,
    onNavigateToDsiWareManager: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showFirmwareMenu by remember { mutableStateOf(false) }

    val actionFocusRequesters = remember { List(4) { FocusRequester() } }
    var lastFocusedActionIndex by rememberSaveable { mutableIntStateOf(-1) }

    fun actionModifier(index: Int) = Modifier
        .focusRequester(actionFocusRequesters[index])
        .onFocusChanged { if (it.isFocused) lastFocusedActionIndex = index }

    Row(
        modifier = Modifier
            .padding(end = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 0.dp else 8.dp)
            .background(cardColor().copy(alpha = 0.85f), CircleShape)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    actionFocusRequesters[lastFocusedActionIndex.coerceAtLeast(0)].requestFocus()
                }
            }
            .focusable(),
    ) {
        IconButton(modifier = actionModifier(0), onClick = onSearchClick) {
            Icon(Icons.Default.Search, stringResource(R.string.action_search_roms))
        }

        if (showViewToggle) IconButton(onClick = onToggleView) {
            Icon(
                imageVector = if (gridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = "Cambiar vista",
            )
        }

        Box {
            IconButton(modifier = actionModifier(1), onClick = { showSortMenu = true }) {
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
            IconButton(modifier = actionModifier(2), onClick = { showFirmwareMenu = true }) {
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

        Box {
            IconButton(modifier = actionModifier(3), onClick = { onOverflowMenuChange(true) }) {
                Icon(Icons.Default.MoreVert, contentDescription = null)
            }
            PillMenu(
                expanded = showOverflowMenu,
                onDismiss = { onOverflowMenuChange(false) },
                entries = listOf(
                    MenuEntry(stringResource(R.string.dsiware_manager), Icons.Default.Apps, onNavigateToDsiWareManager),
                    MenuEntry(stringResource(R.string.action_refresh_rom_list), Icons.Default.Refresh, onRefresh),
                    MenuEntry(stringResource(R.string.settings), Icons.Default.Settings, onNavigateToSettings),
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
            text = stringResource(R.string.app_name),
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

@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    TopAppBar(
        backgroundColor = Color.Transparent,
        contentColor = MaterialTheme.colors.onSurface,
        elevation = 0.dp,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
    ) {
        TextField(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).focusRequester(focusRequester),
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.hint_search_roms)) },
            leadingIcon = {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, stringResource(R.string.close))
                }
            },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
            colors = TextFieldDefaults.textFieldColors(
                textColor = MaterialTheme.colors.onSurface,
                backgroundColor = cardColor(),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
