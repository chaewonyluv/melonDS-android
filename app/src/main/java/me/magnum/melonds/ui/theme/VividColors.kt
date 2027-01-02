package me.magnum.melonds.ui.theme

import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.annotation.RequiresApi

/** Azules vivos y solidos para el menu, con el tono de la paleta del telefono. */
object VividColors {

    private fun isGalaxy() = AppThemes.current == ExpressiveTheme.GALAXY

    @RequiresApi(Build.VERSION_CODES.S)
    private fun tone(context: Context, saturation: Float, value: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(context.getColor(android.R.color.system_accent1_600), hsv)
        // Con una paleta gris se respeta el gris
        if (hsv[1] >= 0.15f) hsv[1] = saturation
        hsv[2] = value
        return Color.HSVToColor(hsv)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun background(context: Context) = if (isGalaxy()) Color.rgb(9, 13, 52) else tone(context, 0.95f, 0.28f)

    @RequiresApi(Build.VERSION_CODES.S)
    fun shape(context: Context) = if (isGalaxy()) Color.rgb(28, 36, 112) else tone(context, 0.94f, 0.42f)

    @RequiresApi(Build.VERSION_CODES.S)
    fun card(context: Context) = if (isGalaxy()) Color.rgb(44, 52, 150) else tone(context, 0.93f, 0.56f)

    @RequiresApi(Build.VERSION_CODES.S)
    fun light(context: Context) = if (isGalaxy()) Color.rgb(78, 100, 214) else tone(context, 0.64f, 0.74f)
}
