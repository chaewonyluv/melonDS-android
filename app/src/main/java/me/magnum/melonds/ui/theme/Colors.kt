package me.magnum.melonds.ui.theme

import android.os.Build
import androidx.compose.material.Colors
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import me.magnum.melonds.R

val uncheckedThumbColor: Color @Composable get() = colorResource(id = R.color.switchThumbUnselected)
val gameMasteryColor: Color get() = Color(0xFFFFD700)

val LightMelonColors: Colors @Composable get() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return lightColors()
    val s = dynamicLightColorScheme(LocalContext.current)
    return lightColors(
        primary = s.primary,
        primaryVariant = s.primary,
        secondary = s.primary,
        secondaryVariant = s.primary,
        background = s.background,
        surface = s.surfaceContainer,
        onPrimary = s.onPrimary,
        onSecondary = s.onPrimary,
        onSurface = s.onSurface,
        onBackground = s.onSurfaceVariant,
    )
}

val DarkMelonColors: Colors @Composable get() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return darkColors()
    val s = dynamicDarkColorScheme(LocalContext.current)
    return darkColors(
        primary = s.primary,
        primaryVariant = s.primary,
        secondary = s.primary,
        secondaryVariant = s.primary,
        background = s.background,
        surface = s.surfaceContainer,
        onPrimary = s.onPrimary,
        onSecondary = s.onPrimary,
        onSurface = s.onSurface,
        onBackground = s.onSurfaceVariant,
    )
}
