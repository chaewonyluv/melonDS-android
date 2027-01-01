package me.magnum.melonds.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.core.graphics.PathParser
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Colores de la skin, tomados de la paleta del sistema en Android 12 o superior. */
private class SkinColors(context: Context) {
    private val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val backgroundTop = if (dynamic) context.getColor(android.R.color.system_accent1_900) else Color.rgb(12, 16, 68)
    val backgroundBottom = if (dynamic) context.getColor(android.R.color.system_accent1_800) else Color.rgb(30, 36, 110)
    val blob = if (dynamic) context.getColor(android.R.color.system_accent1_500) else Color.rgb(90, 100, 200)
    val blobAlt = if (dynamic) context.getColor(android.R.color.system_accent3_500) else Color.rgb(140, 90, 180)
    val glass = if (dynamic) context.getColor(android.R.color.system_accent1_300) else Color.rgb(140, 140, 220)
    val label = if (dynamic) context.getColor(android.R.color.system_accent1_100) else Color.rgb(205, 200, 255)
    val sparkle = if (dynamic) context.getColor(android.R.color.system_accent3_200) else Color.rgb(200, 150, 240)
}

private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

private class Particle(val x: Float, val y: Float, val seed: Float)

/** Fondo de la skin: formas suaves, puntos, marcos de las pantallas y particulas flotantes. */
class DsSkinBackground(context: Context) {

    private val density = context.resources.displayMetrics.density
    private val colors = SkinColors(context)
    private val particles = Random(11).let { random -> List(26) { Particle(random.nextFloat(), random.nextFloat(), random.nextFloat()) } }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val frame = RectF()

    // Todo lo que no se mueve se dibuja una sola vez en esta imagen, para no restarle fuerza al juego
    private var cache: Bitmap? = null
    private var cacheKey = ""

    private fun dp(value: Float) = value * density

    fun draw(canvas: Canvas, width: Int, height: Int, screens: List<Rect>) {
        if (width <= 0 || height <= 0) return

        val key = "$width,$height,$screens"
        if (key != cacheKey) {
            cache = buildCache(width, height, screens)
            cacheKey = key
        }
        cache?.let { canvas.drawBitmap(it, 0f, 0f, null) }

        canvas.save()
        screens.forEach { screen ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                canvas.clipOutRect(screen)
            } else {
                @Suppress("DEPRECATION")
                canvas.clipRect(screen, Region.Op.DIFFERENCE)
            }
        }
        drawParticles(canvas, width.toFloat(), height.toFloat())
        canvas.restore()
    }

    private fun buildCache(width: Int, height: Int, screens: List<Rect>): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, 0f, w * 0.3f, h, colors.backgroundTop, colors.backgroundBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        val size = min(w, h)
        paint.shader = RadialGradient(0f, h * 0.32f, size * 0.8f, withAlpha(colors.blob, 70), withAlpha(colors.blob, 0), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        drawBlobs(canvas, w, h)
        drawDots(canvas, w, h)
        screens.forEach { drawFrame(canvas, it) }

        // Huecos transparentes por donde se ve el juego
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        screens.forEach {
            frame.set(it)
            canvas.drawRoundRect(frame, dp(8f), dp(8f), paint)
        }
        paint.xfermode = null
        return bitmap
    }

    /** Formas organicas de las esquinas, descritas en fracciones de la pantalla. */
    private fun drawBlobs(canvas: Canvas, w: Float, h: Float) {
        fun blob(color: Int, alpha: Int, vararg p: Float) {
            path.rewind()
            path.moveTo(p[0] * w, p[1] * h)
            var i = 2
            while (i + 5 < p.size) {
                path.cubicTo(p[i] * w, p[i + 1] * h, p[i + 2] * w, p[i + 3] * h, p[i + 4] * w, p[i + 5] * h)
                i += 6
            }
            path.close()
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(color, alpha)
            canvas.drawPath(path, paint)
        }

        // Arriba a la derecha
        blob(colors.blobAlt, 75,
            0.70f, 0f, 0.58f, 0.03f, 0.60f, 0.07f, 0.76f, 0.07f,
            0.94f, 0.07f, 0.92f, 0.16f, 1f, 0.17f,
            1f, 0.12f, 1f, 0.04f, 1f, 0f)
        // Derecha, en el centro
        blob(colors.blobAlt, 45,
            1f, 0.34f, 0.93f, 0.37f, 0.95f, 0.46f, 1f, 0.47f,
            1f, 0.43f, 1f, 0.38f, 1f, 0.34f)
        // Derecha, junto a R
        blob(colors.blobAlt, 70,
            1f, 0.60f, 0.86f, 0.62f, 0.82f, 0.66f, 0.89f, 0.70f,
            0.93f, 0.73f, 0.90f, 0.77f, 1f, 0.78f,
            1f, 0.72f, 1f, 0.66f, 1f, 0.60f)
        // Izquierda
        blob(colors.blob, 55,
            0f, 0.63f, 0.09f, 0.65f, 0.14f, 0.71f, 0.10f, 0.75f,
            0.07f, 0.78f, 0.01f, 0.76f, 0f, 0.82f,
            0f, 0.76f, 0f, 0.70f, 0f, 0.63f)
        // Abajo a la izquierda
        blob(colors.blob, 75,
            0f, 0.87f, 0.11f, 0.87f, 0.12f, 0.93f, 0.23f, 0.95f,
            0.32f, 0.96f, 0.31f, 0.99f, 0.29f, 1f,
            0.19f, 1f, 0.09f, 1f, 0f, 1f)
        // Abajo a la derecha
        blob(colors.blob, 55,
            1f, 0.91f, 0.86f, 0.92f, 0.84f, 0.97f, 0.68f, 0.98f,
            0.61f, 0.985f, 0.60f, 1f, 0.60f, 1f,
            0.73f, 1f, 0.87f, 1f, 1f, 1f)
    }

    private fun drawDots(canvas: Canvas, w: Float, h: Float) {
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(colors.glass, 55)
        val step = dp(28f)
        var row = 0
        var y = step / 2f
        while (y < h) {
            var x = if (row % 2 == 0) step / 2f else step
            while (x < w) {
                canvas.drawCircle(x, y, dp(1.6f), paint)
                x += step
            }
            y += step
            row++
        }
    }

    private fun drawFrame(canvas: Canvas, screen: Rect) {
        val margin = dp(2f)
        frame.set(screen.left - margin, screen.top - margin, screen.right + margin, screen.bottom + margin)
        val radius = dp(10f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(8f)
        paint.color = withAlpha(colors.glass, 40)
        canvas.drawRoundRect(frame, radius, radius, paint)
        paint.strokeWidth = dp(3f)
        paint.color = withAlpha(colors.glass, 190)
        canvas.drawRoundRect(frame, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawParticles(canvas: Canvas, width: Float, height: Float) {
        val t = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f
        paint.style = Paint.Style.FILL

        particles.forEachIndexed { index, p ->
            val rise = (p.y - t * (0.012f + 0.022f * p.seed)) % 1f
            val y = (if (rise < 0f) rise + 1f else rise) * height
            val x = (p.x + 0.02f * sin(t * 0.5f + p.seed * 6f)) * width
            val twinkle = 0.5f + 0.5f * sin(t * 1.3f + p.seed * 20f)

            if (index % 3 == 0) {
                val big = dp(6f + 5f * p.seed) * (0.85f + 0.15f * twinkle)
                val small = big * 0.2f
                path.rewind()
                path.moveTo(x, y - big)
                path.quadTo(x + small, y - small, x + big, y)
                path.quadTo(x + small, y + small, x, y + big)
                path.quadTo(x - small, y + small, x - big, y)
                path.quadTo(x - small, y - small, x, y - big)
                path.close()
                paint.color = withAlpha(colors.sparkle, (130 + 100 * twinkle).toInt())
                canvas.drawPath(path, paint)
            } else {
                paint.color = withAlpha(colors.glass, (80 + 90 * twinkle).toInt())
                canvas.drawCircle(x, y, dp(1.5f + 2.5f * p.seed), paint)
            }
        }
    }
}

/** Dibuja los controles: cristal suave con borde claro. */
class DsSkinDrawable(context: Context, private val kind: Kind) : Drawable() {

    enum class Kind { DPAD, BUTTONS, L, R, SELECT, START, PAUSE, LID, TOUCH, MIC, FAST_FORWARD }

    /** Estado de los botones que se encienden y apagan. */
    var active = kind != Kind.FAST_FORWARD
        set(value) {
            field = value
            invalidateSelf()
        }

    private val colors = SkinColors(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private var opacity = 255

    override fun draw(canvas: Canvas) {
        val layer = if (opacity < 255) canvas.saveLayerAlpha(RectF(bounds), opacity) else -1
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val unit = min(w, h)
        when (kind) {
            Kind.DPAD -> drawDpad(canvas, unit)
            Kind.BUTTONS -> drawButtons(canvas, unit)
            Kind.L -> drawShoulder(canvas, w, h, "L")
            Kind.R -> drawShoulder(canvas, w, h, "R")
            Kind.SELECT -> drawTextCircle(canvas, w, h, "SELECT")
            Kind.START -> drawTextCircle(canvas, w, h, "START")
            else -> drawIconCircle(canvas, w, h)
        }
        canvas.restore()
        if (layer != -1) canvas.restoreToCount(layer)
    }

    private fun fill(color: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun stroke(color: Int, width: Float) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
    }

    private fun text(canvas: Canvas, value: String, x: Float, y: Float, size: Float) {
        fill(colors.label)
        paint.textSize = size
        canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun glass(canvas: Canvas, path: Path, border: Float) {
        fill(withAlpha(colors.glass, 80))
        canvas.drawPath(path, paint)

        // Brillo que nace en el borde, como el de un cristal
        canvas.save()
        canvas.clipPath(path)
        stroke(withAlpha(colors.glass, 55), border * 5f)
        canvas.drawPath(path, paint)
        canvas.restore()

        stroke(withAlpha(colors.glass, 210), border)
        canvas.drawPath(path, paint)
    }

    private fun circle(x: Float, y: Float, radius: Float) = Path().apply { addCircle(x, y, radius, Path.Direction.CW) }

    private fun roundPath(rect: RectF, radius: Float) = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

    private fun drawDpad(canvas: Canvas, size: Float) {
        val start = size * 0.325f
        val end = size * 0.675f
        val edge = size * 0.02f
        val radius = size * 0.05f
        val cross = Path()
        cross.op(roundPath(RectF(start, edge, end, size - edge), radius), roundPath(RectF(edge, start, size - edge, end), radius), Path.Op.UNION)
        glass(canvas, cross, size * 0.012f)

        stroke(colors.label, size * 0.065f)
        paint.strokeCap = Paint.Cap.ROUND
        val center = size / 2f
        canvas.drawLine(center, size * 0.12f, center, size * 0.25f, paint)
        canvas.drawLine(center, size * 0.75f, center, size * 0.88f, paint)
        canvas.drawLine(size * 0.12f, center, size * 0.25f, center, paint)
        canvas.drawLine(size * 0.75f, center, size * 0.88f, center, paint)
        paint.strokeCap = Paint.Cap.BUTT
    }

    private fun drawButtons(canvas: Canvas, size: Float) {
        val radius = size * 0.168f
        listOf(
            Triple(0.5f, 0.18f, "X"),
            Triple(0.18f, 0.5f, "Y"),
            Triple(0.82f, 0.5f, "A"),
            Triple(0.5f, 0.82f, "B"),
        ).forEach { (x, y, label) ->
            glass(canvas, circle(size * x, size * y, radius), size * 0.012f)
            text(canvas, label, size * x, size * y, radius * 1.05f)
        }
    }

    private fun drawShoulder(canvas: Canvas, w: Float, h: Float, label: String) {
        val height = min(h * 0.82f, w * 0.5f)
        val inset = height * 0.04f
        val rect = RectF(inset, (h - height) / 2f, w - inset, (h + height) / 2f)
        glass(canvas, roundPath(rect, height / 2f), height * 0.05f)
        text(canvas, label, w / 2f, h / 2f, height * 0.62f)
    }

    private fun drawTextCircle(canvas: Canvas, w: Float, h: Float, label: String) {
        val radius = min(w, h) * 0.47f
        glass(canvas, circle(w / 2f, h / 2f, radius), radius * 0.07f)
        text(canvas, label, w / 2f, h / 2f, radius * 0.46f)
    }

    private fun drawIconCircle(canvas: Canvas, w: Float, h: Float) {
        val radius = min(w, h) * 0.45f
        val cx = w / 2f
        val cy = h / 2f
        val highlighted = kind == Kind.FAST_FORWARD && active
        glass(canvas, circle(cx, cy, radius), radius * 0.08f)
        if (highlighted) {
            fill(colors.label)
            canvas.drawCircle(cx, cy, radius * 0.86f, paint)
        }

        val iconSize = radius * 1.2f
        val color = if (highlighted) colors.backgroundTop else colors.label
        when (kind) {
            Kind.LID -> {
                // Consola abriendose y cerrandose
                stroke(color, iconSize * 0.09f)
                val half = iconSize * 0.36f
                canvas.drawRoundRect(RectF(cx - half, cy - iconSize * 0.42f, cx + half, cy - iconSize * 0.04f), iconSize * 0.07f, iconSize * 0.07f, paint)
                canvas.drawRoundRect(RectF(cx - half, cy + iconSize * 0.08f, cx + half, cy + iconSize * 0.42f), iconSize * 0.07f, iconSize * 0.07f, paint)
            }
            Kind.PAUSE -> drawIcon(canvas, "M6,19h4V5H6v14zM14,5v14h4V5h-4z", cx, cy, iconSize, color)
            Kind.TOUCH -> drawIcon(canvas, TOUCH_ICON, cx, cy, iconSize, color)
            Kind.MIC -> drawIcon(canvas, MIC_ICON, cx, cy, iconSize, color)
            else -> drawIcon(canvas, "M4,18l8.5,-6L4,6v12zM13,6v12l8.5,-6L13,6z", cx, cy, iconSize, color)
        }

        // Raya diagonal cuando esta apagado
        if (!active && (kind == Kind.TOUCH || kind == Kind.MIC)) {
            stroke(colors.label, radius * 0.13f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(cx - radius * 0.5f, cy - radius * 0.5f, cx + radius * 0.5f, cy + radius * 0.5f, paint)
            paint.strokeCap = Paint.Cap.BUTT
        }
    }

    /** Dibuja un icono definido en un lienzo de 24 x 24. */
    private fun drawIcon(canvas: Canvas, data: String, cx: Float, cy: Float, size: Float, color: Int) {
        val icon = PathParser.createPathFromPathData(data)
        val matrix = Matrix().apply {
            setScale(size / 24f, size / 24f)
            postTranslate(cx - size / 2f, cy - size / 2f)
        }
        icon.transform(matrix)
        fill(color)
        canvas.drawPath(icon, paint)
    }

    override fun setAlpha(alpha: Int) {
        opacity = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val MIC_ICON = "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72H17.3z"
        const val TOUCH_ICON = "M9,11.24V7.5C9,6.12 10.12,5 11.5,5S14,6.12 14,7.5v3.74c1.21,-0.81 2,-2.18 2,-3.74C16,5.01 13.99,3 11.5,3S7,5.01 7,7.5c0,1.56 0.79,2.93 2,3.74zM18.84,15.87l-4.54,-2.26c-0.17,-0.07 -0.35,-0.11 -0.54,-0.11H13v-6C13,6.67 12.33,6 11.5,6S10,6.67 10,7.5v10.74l-3.43,-0.72c-0.08,-0.01 -0.15,-0.03 -0.24,-0.03c-0.31,0 -0.59,0.13 -0.79,0.33l-0.79,0.8l4.94,4.94C9.96,23.83 10.34,24 10.75,24h6.79c0.75,0 1.33,-0.55 1.44,-1.28l0.75,-5.27c0.01,-0.07 0.02,-0.14 0.02,-0.2c0,-0.62 -0.38,-1.16 -0.91,-1.38z"
    }
}
