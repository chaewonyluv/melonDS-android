package me.magnum.melonds.ui.romlist.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.magnum.melonds.ui.theme.ConsoleSounds
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** El saludo solo se muestra una vez cada que se abre la app. */
internal var splashPending = true

/** Animacion de inicio: una consola Material You que se abre y el nombre de la app. */
@Composable
internal fun ExpressiveSplash(onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val lid = remember { Animatable(0.05f) }
    val title = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    val exit = remember { Animatable(1f) }

    val deep = colorResource(android.R.color.system_accent1_900)
    val body = colorResource(android.R.color.system_accent1_200)
    val lidColor = colorResource(android.R.color.system_accent1_300)
    val screen = colorResource(android.R.color.system_accent1_800)
    val detail = colorResource(android.R.color.system_accent1_700)
    val accent = colorResource(android.R.color.system_accent3_200)
    val text = colorResource(android.R.color.system_accent1_50)

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { turn.animateTo(60f, tween(2300, easing = FastOutSlowInEasing)) }
            launch { appear.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 180f)) }
            val opening = async {
                delay(250)
                ConsoleSounds.chime()
                lid.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 120f))
            }
            delay(550)
            title.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
            opening.await()
        }
        delay(450)
        exit.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
        splashPending = false
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exit.value }
            .background(deep)
            // Los toques no pasan al menu mientras dura el saludo
            .clickable(interactionSource = null, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Canvas(
                Modifier
                    .size(210.dp)
                    .graphicsLayer {
                        val value = 0.6f + 0.4f * appear.value
                        scaleX = value
                        scaleY = value
                        alpha = appear.value.coerceIn(0f, 1f)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            ) {
                wavyShape(detail.copy(alpha = 0.55f), turn.value)
                console(lid.value, body, lidColor, screen, detail, accent)
            }
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier.graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 24.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Expressive", fontSize = 36.sp, fontWeight = FontWeight.Black, color = text)
                Text("DS", fontSize = 56.sp, fontWeight = FontWeight.Black, color = body, letterSpacing = 6.sp)
                Text("EMULATOR", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, letterSpacing = 6.sp)
            }
        }
    }
}

private fun DrawScope.wavyShape(color: Color, degrees: Float) {
    val path = Path()
    val radius = size.minDimension * 0.47f
    for (i in 0..144) {
        val angle = i / 144f * 2f * PI.toFloat()
        val r = radius * (1f + 0.06f * sin(angle * 10))
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    rotate(degrees) { drawPath(path, color) }
}

private fun DrawScope.console(open: Float, body: Color, lidColor: Color, screen: Color, detail: Color, accent: Color) {
    val w = size.width
    val h = size.height
    fun block(color: Color, left: Float, top: Float, width: Float, height: Float, corner: Float) {
        drawRoundRect(color, Offset(w * left, h * top), Size(w * width, h * height), CornerRadius(w * corner))
    }

    // Tapa, que se abre desde la bisagra
    scale(scaleX = 1f, scaleY = open, pivot = Offset(w * 0.5f, h * 0.49f)) {
        block(lidColor, 0.21f, 0.18f, 0.58f, 0.30f, 0.07f)
        block(screen, 0.31f, 0.22f, 0.38f, 0.22f, 0.03f)
    }
    // Base
    block(body, 0.18f, 0.51f, 0.64f, 0.31f, 0.08f)
    block(screen, 0.35f, 0.55f, 0.30f, 0.21f, 0.03f)
    // Bisagra
    block(detail, 0.28f, 0.475f, 0.44f, 0.05f, 0.025f)
    // Cruceta
    block(screen, 0.235f, 0.615f, 0.075f, 0.027f, 0.008f)
    block(screen, 0.259f, 0.591f, 0.027f, 0.075f, 0.008f)
    // Botones
    listOf(0.735f to 0.595f, 0.70f to 0.63f, 0.77f to 0.63f, 0.735f to 0.665f).forEach { (x, y) ->
        drawCircle(screen, w * 0.018f, Offset(w * x, h * y))
    }
    // Triangulo de jugar
    val play = Path().apply {
        moveTo(w * 0.47f, h * 0.61f)
        lineTo(w * 0.55f, h * 0.655f)
        lineTo(w * 0.47f, h * 0.70f)
        close()
    }
    drawPath(play, accent)
    drawCircle(accent, w * 0.022f, Offset(w * 0.5f, h * 0.33f))
}
