package me.magnum.melonds.ui.romlist.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.lerp
import android.net.Uri
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import androidx.core.net.toUri
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.RomIconFiltering
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.domain.model.rom.config.RomConfig
import me.magnum.melonds.ui.common.MelonPreviewSet
import me.magnum.melonds.ui.common.PaddedListBringIntoViewSpec
import me.magnum.melonds.ui.common.component.romlist.ConfigurableRomItem
import me.magnum.melonds.ui.common.component.romlist.RomItem
import me.magnum.melonds.ui.romlist.RomIcon
import me.magnum.melonds.ui.theme.MelonTheme

@OptIn(ExperimentalMaterialApi::class, ExperimentalFoundationApi::class)
@Composable
fun RomList(
    modifier: Modifier = Modifier,
    roms: List<Rom>?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    grid: Boolean = false,
    romItem: @Composable (Modifier, Rom) -> Unit,
) {
    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = onRefresh,
    )

    Box(modifier.pullRefresh(pullRefreshState)) {
        when {
            roms == null -> {
                // This is just a temporary state while ROM data is not loaded
                Box(Modifier.fillMaxSize())
            }
            roms.isEmpty() && !isRefreshing -> {
                EmptyContent(Modifier.fillMaxSize().padding(contentPadding).consumeWindowInsets(contentPadding))
            }
            else -> {
                val density = LocalDensity.current
                val bringIntoViewSpec = remember(density) {
                    with(density) {
                        PaddedListBringIntoViewSpec(
                            leadingPadding = contentPadding.calculateTopPadding().toPx(),
                            trailingPadding = contentPadding.calculateBottomPadding().toPx(),
                        )
                    }
                }

                CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoViewSpec) {
                    if (grid) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            contentPadding = contentPadding,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(items = roms, key = { it.uri.toString() }) { rom ->
                                romItem(Modifier.animateItem(), rom)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = contentPadding,
                        ) {
                            items(items = roms, key = { it.uri.toString() }) { rom ->
                                romItem(Modifier.animateItem(), rom)
                            }
                        }
                    }
                }
            }
        }

        PullRefreshIndicator(
            modifier = Modifier.align(Alignment.TopCenter),
            refreshing = isRefreshing,
            state = pullRefreshState,
            contentColor = MaterialTheme.colors.secondary,
        )
    }
}

@Composable
internal fun RomCard(
    modifier: Modifier,
    rom: Rom,
    color: androidx.compose.ui.graphics.Color,
    grid: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onConfigClick: () -> Unit,
    retrieveTitleIcon: suspend () -> RomIcon,
) {
    var romIcon by remember(rom.uri) { mutableStateOf<RomIcon?>(null) }
    LaunchedEffect(rom.hashCode()) {
        romIcon = retrieveTitleIcon()
    }
    val name = rom.config.customName ?: rom.name

    val icon: @Composable (Modifier) -> Unit = { iconModifier ->
        Image(
            modifier = iconModifier.clip(RoundedCornerShape(16.dp)),
            bitmap = romIcon?.bitmap?.asImageBitmap() ?: ImageBitmap(1, 1),
            contentDescription = null,
            filterQuality = if (romIcon?.filtering == RomIconFiltering.NONE) FilterQuality.None else DrawScope.DefaultFilterQuality,
        )
    }
    val settingsButton: @Composable () -> Unit = {
        IconButton(
            modifier = Modifier.size(40.dp).background(MaterialTheme.colors.surface, CircleShape),
            onClick = onConfigClick,
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.rom_settings))
        }
    }

    if (grid) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(color)
                .clickable(onClick = onClick)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            icon(Modifier.fillMaxWidth().aspectRatio(1f))
            Text(
                text = name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colors.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            settingsButton()
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 5.dp)
                .clip(CircleShape)
                .background(color)
                .clickable(onClick = onClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon(Modifier.size(60.dp).clip(CircleShape))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = rom.fileName,
                    fontSize = 13.sp,
                    color = MaterialTheme.colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            settingsButton()
        }
    }
}

@Composable
internal fun RomCarousel(
    modifier: Modifier,
    roms: List<Rom>,
    compact: Boolean,
    color: androidx.compose.ui.graphics.Color,
    onRomSelected: (Rom) -> Unit,
    onConfigClick: (Rom) -> Unit,
    retrieveTitleIcon: suspend (Rom) -> RomIcon,
) {
    // 0 = tarjetas grandes, 1 = iconos circulares de la busqueda
    val animated by animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 180f),
        label = "compacto",
    )
    val progress = animated.coerceIn(0f, 1f)
    val listState = rememberLazyListState()
    LaunchedEffect(compact) {
        if (compact) listState.scrollToItem(0)
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val largeTile = (maxHeight - 64.dp).coerceIn(96.dp, 180.dp)
        val smallTile = (maxHeight - 28.dp).coerceIn(44.dp, 68.dp)
        val tile = lerp(largeTile, smallTile, progress)
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(lerp(16.dp, 12.dp, progress), Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(count = roms.size, key = { roms[it].uri.toString() }) { index ->
                val rom = roms[index]
                var romIcon by remember(rom.uri) { mutableStateOf<RomIcon?>(null) }
                LaunchedEffect(rom.hashCode()) {
                    romIcon = retrieveTitleIcon(rom)
                }
                Column(
                    modifier = Modifier.animateItem().width(tile + lerp(0.dp, 12.dp, progress)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(lerp(10.dp, 6.dp, progress)),
                ) {
                    Box(
                        Modifier
                            .size(tile)
                            .clip(RoundedCornerShape(lerp(32.dp, tile / 2, progress)))
                            .background(color)
                            .clickable { onRomSelected(rom) },
                    ) {
                        Image(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(lerp(20.dp, 11.dp, progress))
                                .clip(RoundedCornerShape(lerp(16.dp, 10.dp, progress))),
                            bitmap = romIcon?.bitmap?.asImageBitmap() ?: ImageBitmap(1, 1),
                            contentDescription = null,
                            filterQuality = if (romIcon?.filtering == RomIconFiltering.NONE) FilterQuality.None else DrawScope.DefaultFilterQuality,
                        )
                        // El boton de ajustes se desvanece al pasar a iconos circulares
                        if (!compact && progress < 0.6f) {
                            val visibility = 1f - progress / 0.6f
                            IconButton(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(40.dp)
                                    .graphicsLayer {
                                        alpha = visibility
                                        scaleX = visibility
                                        scaleY = visibility
                                    }
                                    .background(MaterialTheme.colors.surface, CircleShape),
                                onClick = { onConfigClick(rom) },
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.rom_settings))
                            }
                        }
                    }
                    Text(
                        text = rom.config.customName ?: rom.name,
                        fontSize = lerp(14.sp, 12.sp, progress),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyContent(modifier: Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.no_roms_found),
            style = MaterialTheme.typography.body1,
        )
    }
}

@MelonPreviewSet
@Composable
private fun PreviewRomListWithRoms() {
    val bitmap = createBitmap(1, 1).apply { this[0, 0] = 0xFF777777.toInt() }

    MelonTheme {
        RomList(
            modifier = Modifier.fillMaxSize(),
            roms = listOf(
                Rom("Highway 4: Mediocre Racing", "Nontendo", "Highway_4.nds", "content://1".toUri(), Uri.EMPTY, RomConfig(), null, false, ""),
                Rom("Super Plumber Bros", "Nontendo", "plumber_bros.nds", "content://2".toUri(), Uri.EMPTY, RomConfig(), null, false, ""),
                Rom("DSiWare Title", "Someware", "dsiware.nds", "content://3".toUri(), Uri.EMPTY, RomConfig(), null, true, ""),
            ),
            isRefreshing = false,
            onRefresh = {},
        ) { modifier, rom ->
            ConfigurableRomItem(
                modifier = modifier.fillMaxWidth(),
                rom = rom,
                onClick = { },
                onConfigClick = { },
                retrieveTitleIcon = { RomIcon(bitmap, RomIconFiltering.NONE) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewRomListEmpty() {
    MelonTheme {
        RomList(
            modifier = Modifier.fillMaxSize(),
            roms = emptyList(),
            isRefreshing = false,
            onRefresh = { },
        ) { modifier, rom ->
            RomItem(
                modifier = modifier.fillMaxWidth(),
                item = rom,
                onClick = { },
                retrieveTitleIcon = { RomIcon(null, RomIconFiltering.NONE) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewRomListRefreshing() {
    MelonTheme {
        RomList(
            modifier = Modifier.fillMaxSize(),
            roms = emptyList(),
            isRefreshing = true,
            onRefresh = { },
        ) { modifier, rom ->
            RomItem(
                modifier = modifier.fillMaxWidth(),
                item = rom,
                onClick = { },
                retrieveTitleIcon = { RomIcon(null, RomIconFiltering.NONE) },
            )
        }
    }
}