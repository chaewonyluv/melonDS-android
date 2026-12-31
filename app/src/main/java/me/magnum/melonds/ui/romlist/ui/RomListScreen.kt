package me.magnum.melonds.ui.romlist.ui

import android.app.Activity
import android.net.Uri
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
import me.magnum.melonds.ui.common.component.romlist.ConfigurableRomItem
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

    BackHandler(isSearchActive) {
        isSearchActive = false
    }

    val dark = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !dark
        }
    }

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
            Box(Modifier.background(MaterialTheme.colors.surface).statusBarsPadding()) {
                if (isSearchActive) {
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
                } else {
                    RomListTopBar(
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
        },
        backgroundColor = MaterialTheme.colors.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        if (hasSearchDirectories) {
            RomList(
                modifier = Modifier.fillMaxSize(),
                roms = roms,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                contentPadding = padding,
            ) { modifier, rom ->
                ConfigurableRomItem(
                    modifier = modifier.fillMaxWidth(),
                    rom = rom,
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

@Composable
private fun cardColor(): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return MaterialTheme.colors.background
    val context = LocalContext.current
    return if (isSystemInDarkTheme()) dynamicDarkColorScheme(context).surfaceBright
    else dynamicLightColorScheme(context).surfaceBright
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

    TopAppBar(
        title = {
            Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
        },
        backgroundColor = MaterialTheme.colors.surface,
        contentColor = MaterialTheme.colors.onSurface,
        elevation = 0.dp,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        actions = {
            CompositionLocalProvider(LocalContentAlpha provides ContentAlpha.high) {
                Row(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(cardColor(), CircleShape)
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
        },
    )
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
        backgroundColor = MaterialTheme.colors.surface,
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
}   )
                                Text(
                                    modifier = Modifier.padding(start = 8.dp),
                                    text = stringResource(R.string.action_sort_alphabetically),
                                )
                            }
                            DropdownMenuItem(onClick = {
                                showSortMenu = false
                                onSortChange(SortingMode.RECENTLY_PLAYED)
                            }) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                )
                                Text(
                                    modifier = Modifier.padding(start = 8.dp),
                                    text = stringResource(R.string.action_sort_recently_played),
                                )
                            }
                        }
                    }

                    // Firmware boot menu
                    Box {
                        IconButton(
                            modifier = Modifier.focusRequester(actionFocusRequesters[2]).onFocusChanged {
                                if (it.isFocused) lastFocusedActionIndex = 2
                            },
                            onClick = { showFirmwareMenu = true },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_firmware),
                                contentDescription = stringResource(R.string.action_boot_firmware),
                            )
                        }
                        DropdownMenu(
                            expanded = showFirmwareMenu,
                            onDismissRequest = { showFirmwareMenu = false },
                        ) {
                            DropdownMenuItem(
                                onClick = {
                                    showFirmwareMenu = false
                                    onFirmwareBoot(ConsoleType.DS)
                                },
                            ) {
                                Text(stringResource(R.string.console_ds))
                            }
                            DropdownMenuItem(
                                onClick = {
                                    showFirmwareMenu = false
                                    onFirmwareBoot(ConsoleType.DSi)
                                },
                            ) {
                                Text(stringResource(R.string.console_dsi))
                            }
                        }
                    }

                    // Overflow menu
                    Box {
                        IconButton(
                            modifier = Modifier.focusRequester(actionFocusRequesters[3]).onFocusChanged {
                                if (it.isFocused) lastFocusedActionIndex = 3
                            },
                            onClick = { onOverflowMenuChange(true) },
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = null,
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { onOverflowMenuChange(false) },
                        ) {
                            DropdownMenuItem(onClick = {
                                onOverflowMenuChange(false)
                                onNavigateToDsiWareManager()
                            }) {
                                Text(stringResource(R.string.dsiware_manager))
                            }
                            DropdownMenuItem(onClick = {
                                onOverflowMenuChange(false)
                                onRefresh()
                            }) {
                                Text(stringResource(R.string.action_refresh_rom_list))
                            }
                            DropdownMenuItem(onClick = {
                                onOverflowMenuChange(false)
                                onNavigateToSettings()
                            }) {
                                Text(stringResource(R.string.settings))
                            }
                        }
                    }
                }
            }
        },
    )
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
        backgroundColor = MaterialTheme.colors.primary,
        contentColor = MaterialTheme.colors.onPrimary,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
    ) {
        TextField(
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.hint_search_roms),
                    color = MaterialTheme.colors.onPrimary.copy(alpha = 0.6f),
                )
            },
            leadingIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colors.onPrimary,
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
            colors = TextFieldDefaults.textFieldColors(
                textColor = MaterialTheme.colors.onPrimary,
                backgroundColor = Color.Transparent,
                cursorColor = MaterialTheme.colors.onPrimary,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
