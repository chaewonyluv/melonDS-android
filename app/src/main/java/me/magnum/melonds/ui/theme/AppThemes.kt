package me.magnum.melonds.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Los temas que se pueden elegir. Cada uno cambia el menu y la skin del juego. */
enum class ExpressiveTheme(val title: String, val description: String) {
    EXPRESSIVE("Expressive", "Los colores de tu teléfono"),
    GALAXY("Galaxia", "Nebulosas y estrellas en movimiento"),
}

object AppThemes {

    var current by mutableStateOf(ExpressiveTheme.EXPRESSIVE)
        private set

    private var preferences: SharedPreferences? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("mi_app", Context.MODE_PRIVATE)
        preferences = prefs
        current = ExpressiveTheme.entries.firstOrNull { it.name == prefs.getString("tema", null) } ?: ExpressiveTheme.EXPRESSIVE
    }

    fun select(theme: ExpressiveTheme) {
        current = theme
        preferences?.edit()?.putString("tema", theme.name)?.apply()
    }

    /** Colores para las ventanas y paneles del tema elegido. */
    fun colorScheme(context: Context): ColorScheme {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return darkColorScheme()
        val system = dynamicDarkColorScheme(context)
        val background = Color(VividColors.background(context))
        val card = Color(VividColors.card(context))
        val light = Color(VividColors.light(context))
        val scheme = system.copy(
            surfaceContainerLow = background,
            surfaceContainer = background,
            surfaceContainerHighest = card,
            secondaryContainer = light,
        )
        if (current != ExpressiveTheme.GALAXY) return scheme
        return scheme.copy(
            primary = Color(0xFFA9BCFF),
            onPrimary = Color(0xFF15175A),
            primaryContainer = light,
            onPrimaryContainer = Color.White,
            onSecondaryContainer = Color.White,
            surface = background,
            surfaceContainerHigh = card,
            onSurface = Color(0xFFEDEEFF),
            onSurfaceVariant = Color(0xFFC9CCF5),
        )
    }
}
