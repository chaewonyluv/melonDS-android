package me.magnum.melonds.ui.romdetails.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import coil.compose.AsyncImage
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.romdetails.model.RomDetailsTab
import kotlin.math.roundToInt
import kotlin.time.Duration

@Composable
fun RomHeaderUi(
    modifier: Modifier,
    rom: Rom,
    pagerState: PagerState,
    initialFocusRequester: FocusRequester,
    onLaunchRom: () -> Unit,
    onNavigateBack: () -> Unit,
    onTabClicked: (RomDetailsTab) -> Unit,
) {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isLandscape = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val cardColor = romCardColor()

    Column(
        modifier
            .background(MaterialTheme.colors.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                modifier = Modifier.background(cardColor, CircleShape),
                onClick = onNavigateBack,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colors.onSurface)
            }
            AsyncImage(
                modifier = Modifier.padding(start = 12.dp).size(52.dp).clip(RoundedCornerShape(16.dp)),
                model = rom,
                contentDescription = null,
                filterQuality = FilterQuality.None,
            )
            Text(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                text = rom.config.customName ?: rom.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isLandscape) {
                PlayButton(Modifier.width(160.dp).focusRequester(initialFocusRequester), onLaunchRom)
            }
        }

        if (!isLandscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayButton(Modifier.weight(1f).focusRequester(initialFocusRequester), onLaunchRom)
                Box(
                    modifier = Modifier.height(56.dp).background(cardColor, CircleShape).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayTimeText(rom.totalPlayTime)
                }
            }
        }

        PillTabs(pagerState, onTabClicked)
    }
}

@Composable
private fun PillTabs(pagerState: PagerState, onTabClicked: (RomDetailsTab) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(romCardColor(), CircleShape)
            .padding(4.dp),
    ) {
        val tabWidth = maxWidth / RomDetailsTab.entries.size

        // The highlight follows the finger while swiping
        Box(
            Modifier
                .offset {
                    val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                    IntOffset((tabWidth.toPx() * position).roundToInt(), 0)
                }
                .width(tabWidth)
                .fillMaxHeight()
                .background(MaterialTheme.colors.secondary, CircleShape),
        )

        Row(Modifier.fillMaxSize()) {
            RomDetailsTab.entries.sortedBy { it.tabIndex }.forEach { tab ->
                val title = if (tab == RomDetailsTab.CONFIG) R.string.rom_details_configuration_tab else R.string.retro_achievements_tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable { onTabClicked(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(title),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        color = if (pagerState.currentPage == tab.tabIndex) MaterialTheme.colors.onSecondary else MaterialTheme.colors.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayButton(
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        modifier = modifier.height(56.dp),
        shape = CircleShape,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(backgroundColor = MaterialTheme.colors.secondary, contentColor = MaterialTheme.colors.onSecondary),
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
        Text(
            modifier = Modifier.padding(start = 8.dp),
            text = stringResource(R.string.play),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PlayTimeText(playTime: Duration) {
    val resources = LocalResources.current
    val romPlayTime = remember(playTime) {
        playTime.toComponents { hours, minutes, _, _ ->
            if (hours > 0) {
                resources.getString(R.string.info_play_time_hours_minutes, hours, minutes)
            } else {
                resources.getString(R.string.info_play_time_minutes, minutes)
            }
        }
    }
    Text(
        text = romPlayTime,
        style = MaterialTheme.typography.body1,
        color = MaterialTheme.colors.onSurface,
        maxLines = 1,
    )
}
