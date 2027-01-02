package me.magnum.melonds.ui.romlist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import me.magnum.melonds.ui.theme.ConsoleSounds
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.derivedStateOf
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
    header: (@Composable () -> Unit)? = null,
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
                            if (header != null) {
                                item(key = "encabezado") { header() }
                            }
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
    val press = remember { MutableInteractionSource() }
    val pressScale = pressedScale(press)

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
            modifier = Modifier.size(40.dp).background(MaterialTheme.colors.primaryVariant, CircleShape),
            onClick = { ConsoleSounds.click(); onConfigClick() },
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.rom_settings))
        }
    }

    if (grid) {
        Column(
            modifier = modifier
                .then(reveal())
                .graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }
                .clip(RoundedCornerShape(24.dp))
                .background(color)
                .clickable(interactionSource = press, indication = null, onClick = { ConsoleSounds.click(); onClick() })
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
                .then(reveal())
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 5.dp)
                .graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }
                .clip(CircleShape)
                .background(color)
                .clickable(interactionSource = press, indication = null, onClick = { ConsoleSounds.click(); onClick() })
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
    // Empieza en el segundo juego para que se vean vecinos a ambos lados
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = if (roms.size > 2) 1 else 0)
    var selected by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(compact) {
        if (compact) {
            selected = null
            listState.scrollToItem(0)
        }
    }
    BackHandler(selected != null && !compact) { selected = null }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Debajo del juego elegido se reserva espacio para la capsula de ajustes
        val selectedTile = (maxHeight - 56.dp).coerceIn(110.dp, 260.dp)
        val largeTile = selectedTile * 0.88f
        val smallTile = (maxHeight - 28.dp).coerceIn(44.dp, 68.dp)
        val density = LocalDensity.current

        // Si se desliza con el dedo, se suelta el juego elegido
        val dragged by listState.interactionSource.collectIsDraggedAsState()
        LaunchedEffect(dragged) {
            if (dragged) selected = null
        }

        // Centra el juego elegido con un movimiento continuo
        LaunchedEffect(selected) {
            val index = roms.indexOfFirst { it.uri.toString() == selected }
            if (index >= 0) {
                val layout = listState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                if (item != null) {
                    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                    listState.animateScrollBy(item.offset + item.size / 2f - center, tween(380, easing = FastOutSlowInEasing))
                } else {
                    listState.animateScrollToItem(index)
                }
            }
        }
        // Margen que permite dejar cualquier juego justo en el centro
        val sidePadding = ((maxWidth - largeTile) / 2).coerceAtLeast(32.dp)
        val freeFling = ScrollableDefaults.flingBehavior()
        val snapFling = rememberSnapFlingBehavior(lazyListState = listState)
        LazyRow(
            state = listState,
            flingBehavior = if (compact) freeFling else snapFling,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = lerp(sidePadding, 32.dp, progress)),
            horizontalArrangement = Arrangement.spacedBy(lerp(6.dp, 12.dp, progress), Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(count = roms.size, key = { roms[it].uri.toString() }) { index ->
                val rom = roms[index]
                var romIcon by remember(rom.uri) { mutableStateOf<RomIcon?>(null) }
                LaunchedEffect(rom.hashCode()) {
                    romIcon = retrieveTitleIcon(rom)
                }
                val isSelected = !compact && selected == rom.uri.toString()
                // El juego elegido solo se amplia al dibujarlo: los huecos no cambian de tamano y nada salta
                val zoom by animateFloatAsState(
                    targetValue = if (isSelected) selectedTile / largeTile else 1f,
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    label = "ampliacion",
                )
                val tile = lerp(largeTile, smallTile, progress)
                val name = rom.config.customName ?: rom.name
                val press = remember { MutableInteractionSource() }
                val pressScale = pressedScale(press)

                Column(
                    modifier = Modifier
                        .then(reveal())
                        .width(tile + lerp(0.dp, 12.dp, progress))
                        .graphicsLayer {
                            // La transparencia no usa una capa aparte, que recortaba en cuadrado la tarjeta al crecer
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            // Efecto carrusel: los juegos se encogen y atenuan al alejarse del centro
                            val layout = listState.layoutInfo
                            val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                            if (item != null && item.size > 0) {
                                val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                                val distance = kotlin.math.abs(item.offset + item.size / 2f - center)
                                val away = (distance / (item.size * 1.5f)).coerceIn(0f, 1f) * (1f - progress)
                                scaleX = 1f - 0.16f * away
                                scaleY = 1f - 0.16f * away
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(lerp(18.dp, 6.dp, progress)),
                ) {
                    Box(
                        Modifier
                            .size(tile)
                            .graphicsLayer {
                                scaleX = zoom * pressScale.value
                                scaleY = zoom * pressScale.value
                                transformOrigin = TransformOrigin.Center
                            }
                            .clip(RoundedCornerShape(lerp(36.dp, tile / 2, progress)))
                            .background(color)
                            .clickable(interactionSource = press, indication = null) {
                                ConsoleSounds.click()
                                // Primer toque: elegir. Segundo toque: jugar
                                if (compact || isSelected) onRomSelected(rom) else selected = rom.uri.toString()
                            },
                    ) {
                        Image(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = lerp(40.dp, 11.dp, progress),
                                    end = lerp(40.dp, 11.dp, progress),
                                    top = lerp(24.dp, 11.dp, progress),
                                    bottom = lerp(56.dp, 11.dp, progress),
                                )
                                .clip(RoundedCornerShape(lerp(20.dp, 10.dp, progress))),
                            bitmap = romIcon?.bitmap?.asImageBitmap() ?: ImageBitmap(1, 1),
                            contentDescription = name,
                            filterQuality = if (romIcon?.filtering == RomIconFiltering.NONE) FilterQuality.None else DrawScope.DefaultFilterQuality,
                        )
                        if (progress < 0.5f) {
                            Text(
                                text = name,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 20.dp, vertical = 18.dp)
                                    .graphicsLayer { alpha = 1f - progress * 2f },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (progress >= 0.5f) {
                        Text(
                            text = name,
                            modifier = Modifier.graphicsLayer { alpha = progress * 2f - 1f },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn() + scaleIn(spring(dampingRatio = 0.7f, stiffness = 400f)),
                                exit = fadeOut() + scaleOut(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 40.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable(interactionSource = null, indication = null) { ConsoleSounds.click(); onConfigClick(rom) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Settings,
                                        contentDescription = stringResource(R.string.rom_settings),
                                        tint = MaterialTheme.colors.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Carrusel apilado de Material 3: una tarjeta grande y las siguientes asomandose */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RomStack(
    roms: List<Rom>,
    color: androidx.compose.ui.graphics.Color,
    onRomSelected: (Rom) -> Unit,
    onConfigClick: (Rom) -> Unit,
    retrieveTitleIcon: suspend (Rom) -> RomIcon,
) {
    val height = 260.dp
    val state = rememberCarouselState { roms.size }

    HorizontalMultiBrowseCarousel(
        state = state,
        preferredItemWidth = 220.dp,
        modifier = Modifier.fillMaxWidth().height(height),
        itemSpacing = 8.dp,
        // El impulso depende de la fuerza del deslizamiento y frena con un resorte suave
        flingBehavior = CarouselDefaults.multiBrowseFlingBehavior(
            state = state,
            snapAnimationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) { index ->
        val rom = roms.getOrNull(index)
        if (rom != null) {
            val info = carouselItemDrawInfo
            // 0 = tarjeta pequena, 1 = tarjeta principal
            fun focus(): Float {
                val range = info.maxSize - info.minSize
                return if (range > 0f) ((info.size - info.minSize) / range).coerceIn(0f, 1f) else 1f
            }
            fun detailAlpha(): Float = ((focus() - 0.5f) * 2f).coerceIn(0f, 1f)
            val showGear by remember(info) { derivedStateOf { focus() > 0.7f } }

            var romIcon by remember(rom.uri) { mutableStateOf<RomIcon?>(null) }
            LaunchedEffect(rom.hashCode()) {
                romIcon = retrieveTitleIcon(rom)
            }
            val press = remember { MutableInteractionSource() }
            val pressScale = pressedScale(press)

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }
                    .maskClip(RoundedCornerShape(32.dp))
                    .background(color)
                    .clickable(interactionSource = press, indication = null) { ConsoleSounds.click(); onRomSelected(rom) },
            ) {
                Image(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 40.dp)
                        .size(124.dp)
                        .graphicsLayer { translationX = info.maskRect.center.x - info.maxSize / 2f }
                        .clip(RoundedCornerShape(24.dp)),
                    bitmap = romIcon?.bitmap?.asImageBitmap() ?: ImageBitmap(1, 1),
                    contentDescription = rom.config.customName ?: rom.name,
                    filterQuality = if (romIcon?.filtering == RomIconFiltering.NONE) FilterQuality.None else DrawScope.DefaultFilterQuality,
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .width(200.dp)
                        .graphicsLayer {
                            translationX = info.maskRect.left
                            alpha = detailAlpha()
                        }
                        .padding(20.dp),
                ) {
                    Text(
                        text = rom.config.customName ?: rom.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = rom.fileName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showGear) {
                    IconButton(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .graphicsLayer {
                                translationX = info.maskRect.right - info.maxSize
                                alpha = detailAlpha()
                            }
                            .padding(14.dp)
                            .size(40.dp)
                            .background(MaterialTheme.colors.primaryVariant, CircleShape),
                        onClick = { ConsoleSounds.click(); onConfigClick(rom) },
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.rom_settings),
                            tint = MaterialTheme.colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/** Cada juego aparece con un movimiento suave la primera vez que se ve. */
@Composable
private fun reveal(): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        shown = true
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 180f))
    }
    return Modifier.graphicsLayer {
        val value = progress.value
        alpha = value.coerceIn(0f, 1f)
        scaleX = 0.9f + 0.1f * value
        scaleY = 0.9f + 0.1f * value
        translationY = (1f - value) * 28.dp.toPx()
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Las tarjetas se hunden un poco mientras se tocan y regresan con un resorte. */
@Composable
private fun pressedScale(source: MutableInteractionSource): androidx.compose.runtime.State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "presion",
    )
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