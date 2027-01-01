package me.magnum.melonds.ui.emulator

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Colores de la skin, tomados de la paleta del sistema en Android 12 o superior. */
private class SkinColors(context: Context) {
    private val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val top = if (dynamic) context.getColor(android.R.color.system_accent1_700) else Color.rgb(35, 85, 130)
    val middle = if (dynamic) context.getColor(android.R.color.system_accent1_900) else Color.rgb(14, 38, 80)
    val bottom = if (dynamic) context.getColor(android.R.color.system_accent3_800) else Color.rgb(52, 40, 84)
    val glow = if (dynamic) context.getColor(android.R.color.system_accent1_200) else Color.rgb(150, 215, 255)
    val sparkle = if (dynamic) context.getColor(android.R.color.system_accent3_200) else Color.rgb(240, 180, 230)
}

private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

private class Particle(val x: Float, val y: Float, val seed: Float)

/** Fondo de la skin: degradado, marcos de las pantallas y particulas flotantes. */
class DsSkinBackground(context: Context) {

    private val density = context.resources.displayMetrics.density
    private val colors = SkinColors(context)
    private val particles = Random(7).let { random -> List(30) { Particle(random.nextFloat(), random.nextFloat(), random.nextFloat()) } }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val frame = RectF()

    private var shaderWidth = 0
    private var shaderHeight = 0
    private var gradient: Shader? = null
    private var firstGlow: Shader? = null
    private var secondGlow: Shader? = null

    private fun dp(value: Float) = value * density

    fun draw(canvas: Canvas, width: Int, height: Int, screens: List<Rect>) {
        if (width <= 0 || height <= 0) return
        updateShaders(width.toFloat(), height.toFloat())

        canvas.save()
        // Los huecos de las pantallas no se pintan, para que el juego se vea
        screens.forEach { screen ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                canvas.clipOutRect(screen)
            } else {
                @Suppress("DEPRECATION")
                canvas.clipRect(screen, Region.Op.DIFFERENCE)
            }
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = gradient
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = firstGlow
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = secondGlow
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        drawLines(canvas, width.toFloat(), height.toFloat())
        screens.forEach { drawFrame(canvas, it) }
        drawParticles(canvas, width.toFloat(), height.toFloat())
        canvas.restore()
    }

    private fun updateShaders(width: Float, height: Float) {
        if (shaderWidth == width.toInt() && shaderHeight == height.toInt()) return
        shaderWidth = width.toInt()
        shaderHeight = height.toInt()
        gradient = LinearGradient(0f, 0f, width * 0.4f, height, intArrayOf(colors.top, colors.middle, colors.bottom), null, Shader.TileMode.CLAMP)
        val size = min(width, height)
        firstGlow = RadialGradient(width * 0.1f, height * 0.68f, size * 0.75f, withAlpha(colors.glow, 55), withAlpha(colors.glow, 0), Shader.TileMode.CLAMP)
        secondGlow = RadialGradient(width * 0.95f, height * 0.9f, size * 0.7f, withAlpha(colors.sparkle, 60), withAlpha(colors.sparkle, 0), Shader.TileMode.CLAMP)
    }

    private fun drawLines(canvas: Canvas, width: Float, height: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = withAlpha(colors.glow, 60)

        fun line(startX: Float, startY: Float, midX: Float, midY: Float, endY: Float) {
            path.rewind()
            path.moveTo(startX, startY)
            path.lineTo(midX, startY)
            path.lineTo(midX + (if (midX > startX) dp(16f) else -dp(16f)), midY)
            path.lineTo(midX + (if (midX > startX) dp(16f) else -dp(16f)), endY)
            canvas.drawPath(path, paint)
            canvas.drawCircle(midX + (if (midX > startX) dp(16f) else -dp(16f)), endY, dp(3f), paint)
        }

        line(width, height * 0.07f, width * 0.93f, height * 0.09f, height * 0.18f)
        line(0f, height * 0.46f, width * 0.05f, height * 0.48f, height * 0.58f)
        line(0f, height * 0.93f, width * 0.08f, height * 0.91f, height * 0.86f)
        line(width, height * 0.66f, width * 0.94f, height * 0.64f, height * 0.56f)
        paint.style = Paint.Style.FILL
    }

    private fun drawFrame(canvas: Canvas, screen: Rect) {
        val margin = dp(9f)
        frame.set(screen.left - margin, screen.top - margin, screen.right + margin, screen.bottom + margin)
        val radius = dp(18f)

        paint.style = Paint.Style.FILL
        paint.color = Color.argb(38, 255, 255, 255)
        canvas.drawRoundRect(frame, radius, radius, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(5f)
        paint.color = withAlpha(colors.glow, 35)
        canvas.drawRoundRect(frame, radius, radius, paint)
        paint.strokeWidth = dp(1.5f)
        paint.color = withAlpha(colors.glow, 150)
        canvas.drawRoundRect(frame, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawParticles(canvas: Canvas, width: Float, height: Float) {
        val t = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f
        paint.style = Paint.Style.FILL

        particles.forEachIndexed { index, p ->
            val rise = (p.y - t * (0.012f + 0.025f * p.seed)) % 1f
            val y = (if (rise < 0f) rise + 1f else rise) * height
            val x = (p.x + 0.02f * sin(t * 0.5f + p.seed * 6f)) * width
            val radius = dp(1.5f + 3f * p.seed)
            val alpha = (60 + 70 * (0.5f + 0.5f * sin(t * 1.3f + p.seed * 20f))).toInt()

            if (index % 4 == 0) {
                val big = radius * 2f
                val small = radius * 0.45f
                path.rewind()
                path.moveTo(x, y - big)
                path.quadTo(x + small, y - small, x + big, y)
                path.quadTo(x + small, y + small, x, y + big)
                path.quadTo(x - small, y + small, x - big, y)
                path.quadTo(x - small, y - small, x, y - big)
                path.close()
                paint.color = withAlpha(colors.sparkle, alpha + 60)
                canvas.drawPath(path, paint)
            } else {
                paint.color = withAlpha(colors.glow, alpha)
                canvas.drawCircle(x, y, radius * 0.7f, paint)
            }
        }
    }
}

/** Dibuja los controles con aspecto de cristal. */
class DsSkinDrawable(context: Context, private val kind: Kind) : Drawable() {

    enum class Kind { DPAD, BUTTONS, L, R, SELECT, START }

    private val colors = SkinColors(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val path = Path()
    private val rect = RectF()
    private var opacity = 255

    override fun draw(canvas: Canvas) {
        val layer = if (opacity < 255) canvas.saveLayerAlpha(RectF(bounds), opacity) else -1
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        when (kind) {
            Kind.DPAD -> drawDpad(canvas, min(w, h))
            Kind.BUTTONS -> drawButtons(canvas, min(w, h))
            Kind.L -> drawShoulder(canvas, w, h, "L")
            Kind.R -> drawShoulder(canvas, w, h, "R")
            Kind.SELECT -> drawSmall(canvas, w, h, "SELECT")
            Kind.START -> drawSmall(canvas, w, h, "START")
        }
        canvas.restore()
        if (layer != -1) canvas.restoreToCount(layer)
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun stroke(color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
    }

    private fun text(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int) {
        fill(color)
        paint.textSize = size
        canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun drawDpad(canvas: Canvas, size: Float) {
        val start = size * 0.325f
        val end = size * 0.675f
        val edge = size * 0.02f
        val radius = size * 0.08f
        val vertical = Path().apply { addRoundRect(RectF(start, edge, end, size - edge), radius, radius, Path.Direction.CW) }
        val horizontal = Path().apply { addRoundRect(RectF(edge, start, size - edge, end), radius, radius, Path.Direction.CW) }
        path.rewind()
        path.op(vertical, horizontal, Path.Op.UNION)

        fill(Color.argb(75, 255, 255, 255))
        canvas.drawPath(path, paint)
        stroke(withAlpha(colors.glow, 200), size * 0.014f)
        canvas.drawPath(path, paint)

        val center = size / 2f
        fill(Color.argb(45, 0, 0, 0))
        canvas.drawCircle(center, center, size * 0.09f, paint)

        stroke(withAlpha(colors.glow, 255), size * 0.035f)
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(center, size * 0.10f, center, size * 0.24f, paint)
        canvas.drawLine(center, size * 0.76f, center, size * 0.90f, paint)
        canvas.drawLine(size * 0.10f, center, size * 0.24f, center, paint)
        canvas.drawLine(size * 0.76f, center, size * 0.90f, center, paint)
        paint.strokeCap = Paint.Cap.BUTT
    }

    private fun drawButtons(canvas: Canvas, size: Float) {
        fun button(x: Float, y: Float, color: Int, label: String) {
            val cx = size * x
            val cy = size * y
            val radius = size * 0.17f
            fill(withAlpha(color, 190))
            canvas.drawCircle(cx, cy, radius, paint)
            fill(Color.argb(55, 255, 255, 255))
            canvas.drawCircle(cx, cy - radius * 0.28f, radius * 0.62f, paint)
            stroke(Color.argb(170, 255, 255, 255), size * 0.012f)
            canvas.drawCircle(cx, cy, radius, paint)
            text(canvas, label, cx, cy, radius * 1.05f, Color.WHITE)
        }

        button(0.5f, 0.18f, Color.rgb(45, 120, 235), "X")
        button(0.18f, 0.5f, Color.rgb(25, 165, 140), "Y")
        button(0.82f, 0.5f, Color.rgb(225, 65, 100), "A")
        button(0.5f, 0.82f, Color.rgb(225, 160, 50), "B")
    }

    private fun drawShoulder(canvas: Canvas, w: Float, h: Float, label: String) {
        val height = min(h, w * 0.6f)
        val inset = height * 0.06f
        rect.set(inset, (h - height) / 2f + inset, w - inset, (h + height) / 2f - inset)
        val radius = rect.height() / 2f
        fill(Color.argb(90, 255, 255, 255))
        canvas.drawRoundRect(rect, radius, radius, paint)
        stroke(withAlpha(colors.glow, 210), height * 0.045f)
        canvas.drawRoundRect(rect, radius, radius, paint)
        text(canvas, label, w / 2f, h / 2f, height * 0.5f, Color.WHITE)
    }

    private fun drawSmall(canvas: Canvas, w: Float, h: Float, label: String) {
        val unit = min(w, h)
        text(canvas, label, w / 2f, h * 0.22f, unit * 0.24f, Color.WHITE)
        val cy = h * 0.68f
        val radius = unit * 0.23f
        fill(Color.argb(95, 255, 255, 255))
        canvas.drawCircle(w / 2f, cy, radius, paint)
        stroke(withAlpha(colors.glow, 220), unit * 0.035f)
        canvas.drawCircle(w / 2f, cy, radius, paint)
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
}
