package me.magnum.melonds.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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

/** Fondo de la skin: degradado, marcos de cristal y particulas flotantes. */
class DsSkinBackground(context: Context) {

    private val density = context.resources.displayMetrics.density
    private val colors = SkinColors(context)
    private val particles = Random(7).let { random -> List(30) { Particle(random.nextFloat(), random.nextFloat(), random.nextFloat()) } }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val frame = RectF()

    // Todo lo que no se mueve se dibuja una sola vez en esta imagen, para no restarle fuerza al juego
    private var cache: Bitmap? = null
    private var cacheKey = ""

    private fun dp(value: Float) = value * density

    fun draw(canvas: Canvas, width: Int, height: Int, screens: List<Rect>, tray: Rect?) {
        if (width <= 0 || height <= 0) return

        val key = "$width,$height,$screens,$tray"
        if (key != cacheKey) {
            cache = buildCache(width, height, screens, tray)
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

    private fun buildCache(width: Int, height: Int, screens: List<Rect>, tray: Rect?): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        val size = min(w, h)

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, 0f, w * 0.4f, h, intArrayOf(colors.top, colors.middle, colors.bottom), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        fun glow(x: Float, y: Float, radius: Float, color: Int, alpha: Int) {
            paint.shader = RadialGradient(x, y, radius, withAlpha(color, alpha), withAlpha(color, 0), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, radius, paint)
        }
        glow(w * 0.05f, h * 0.08f, size * 0.7f, colors.glow, 70)
        glow(w * 0.1f, h * 0.68f, size * 0.75f, colors.glow, 60)
        glow(w * 0.95f, h * 0.88f, size * 0.7f, colors.sparkle, 70)
        glow(w * 0.02f, h * 0.24f, size * 0.12f, colors.sparkle, 60)
        paint.shader = null

        drawLines(canvas, w, h)
        screens.forEach { drawFrame(canvas, it) }
        tray?.let { drawTray(canvas, it, h) }

        // Huecos transparentes, con las esquinas apenas redondeadas, por donde se ve el juego
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        screens.forEach {
            frame.set(it)
            canvas.drawRoundRect(frame, dp(5f), dp(5f), paint)
        }
        paint.xfermode = null
        return bitmap
    }

    private fun drawLines(canvas: Canvas, width: Float, height: Float) {
        fun line(startX: Float, startY: Float, midX: Float, midY: Float, endY: Float) {
            val bend = midX + if (midX > startX) dp(16f) else -dp(16f)
            path.rewind()
            path.moveTo(startX, startY)
            path.lineTo(midX, startY)
            path.lineTo(bend, midY)
            path.lineTo(bend, endY)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(4f)
            paint.color = withAlpha(colors.glow, 25)
            canvas.drawPath(path, paint)
            paint.strokeWidth = dp(1.2f)
            paint.color = withAlpha(colors.glow, 95)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(bend, endY, dp(3f), paint)
        }

        line(width, height * 0.07f, width * 0.93f, height * 0.09f, height * 0.22f)
        line(0f, height * 0.40f, width * 0.03f, height * 0.42f, height * 0.56f)
        line(width, height * 0.58f, width * 0.96f, height * 0.56f, height * 0.44f)
        line(0f, height * 0.94f, width * 0.08f, height * 0.92f, height * 0.88f)
        line(width * 0.5f, height * 0.69f, width * 0.36f, height * 0.70f, height * 0.72f)
    }

    private fun drawFrame(canvas: Canvas, screen: Rect) {
        val margin = dp(12f)
        frame.set(screen.left - margin, screen.top - margin, screen.right + margin, screen.bottom + margin)
        drawGlassPanel(canvas, frame, dp(20f))

        // Borde interior que da profundidad a la pantalla
        val inner = RectF(screen.left - dp(2f), screen.top - dp(2f), screen.right + dp(2f), screen.bottom + dp(2f))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(3f)
        paint.color = Color.argb(110, 0, 10, 30)
        canvas.drawRoundRect(inner, dp(7f), dp(7f), paint)
        paint.strokeWidth = dp(1f)
        paint.color = withAlpha(colors.glow, 110)
        canvas.drawRoundRect(RectF(inner).apply { inset(-dp(2f), -dp(2f)) }, dp(9f), dp(9f), paint)

        // Destellos en el borde superior e inferior
        drawFlare(canvas, frame.centerX(), frame.top, frame.width() * 0.34f)
        drawFlare(canvas, frame.centerX(), frame.bottom, frame.width() * 0.42f)
    }

    private fun drawGlassPanel(canvas: Canvas, rect: RectF, radius: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(7f)
        paint.color = withAlpha(colors.glow, 28)
        canvas.drawRoundRect(rect, radius, radius, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(Color.argb(105, 215, 235, 255), Color.argb(45, 190, 215, 255), Color.argb(80, 200, 210, 255)), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.6f)
        paint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(Color.argb(210, 255, 255, 255), withAlpha(colors.glow, 70), Color.argb(170, 255, 255, 255)), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
        paint.style = Paint.Style.FILL
    }

    private fun drawFlare(canvas: Canvas, x: Float, y: Float, halfWidth: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(x - halfWidth, y, x + halfWidth, y,
            intArrayOf(withAlpha(colors.glow, 0), Color.argb(240, 230, 250, 255), withAlpha(colors.glow, 0)), null, Shader.TileMode.CLAMP)
        canvas.drawRect(x - halfWidth, y - dp(1.2f), x + halfWidth, y + dp(1.2f), paint)
        paint.shader = null
    }

    private fun drawTray(canvas: Canvas, buttons: Rect, height: Float) {
        frame.set(buttons.left - dp(10f), buttons.top - dp(8f), buttons.right + dp(10f), height + dp(30f))
        drawGlassPanel(canvas, frame, dp(22f))
        drawFlare(canvas, frame.centerX(), frame.top, frame.width() * 0.35f)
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

/** Dibuja los controles con aspecto de cristal liquido. */
class DsSkinDrawable(context: Context, private val kind: Kind, private val flush: Boolean = false) : Drawable() {

    enum class Kind { DPAD, BUTTONS, L, R, SELECT, START, PAUSE, CHIP }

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
        when (kind) {
            Kind.DPAD -> drawDpad(canvas, min(w, h))
            Kind.BUTTONS -> drawButtons(canvas, min(w, h))
            Kind.L -> drawShoulder(canvas, w, h, "L")
            Kind.R -> drawShoulder(canvas, w, h, "R")
            Kind.SELECT -> drawSmall(canvas, w, h, "SELECT")
            Kind.START -> drawSmall(canvas, w, h, "START")
            Kind.PAUSE -> drawPause(canvas, w, h)
            Kind.CHIP -> drawOrb(canvas, w / 2f, h / 2f, min(w, h) * 0.46f)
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

    private fun text(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int) {
        fill(color)
        paint.textSize = size
        canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    /** Una forma de cristal: halo, relleno degradado, doble borde y reflejo. */
    private fun glass(canvas: Canvas, path: Path, unit: Float) {
        val area = RectF()
        path.computeBounds(area, true)

        stroke(withAlpha(colors.glow, 40), unit * 0.14f)
        canvas.drawPath(path, paint)

        fill(Color.BLACK)
        paint.shader = LinearGradient(area.left, area.top, area.right, area.bottom,
            intArrayOf(Color.argb(150, 225, 240, 255), Color.argb(70, 160, 195, 240), Color.argb(110, 185, 205, 255)), null, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)

        stroke(Color.BLACK, unit * 0.045f)
        paint.shader = LinearGradient(area.left, area.top, area.right, area.bottom,
            intArrayOf(Color.argb(240, 255, 255, 255), withAlpha(colors.glow, 90), Color.argb(200, 255, 255, 255)), null, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null

        // Segundo borde, mas pequeno, que simula el grosor del cristal
        canvas.save()
        canvas.scale(1f - unit * 0.22f / area.width(), 1f - unit * 0.22f / area.height(), area.centerX(), area.centerY())
        stroke(Color.argb(75, 255, 255, 255), unit * 0.025f)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    private fun roundPath(rect: RectF, radius: Float) = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

    private fun drawDpad(canvas: Canvas, size: Float) {
        val start = size * 0.32f
        val end = size * 0.68f
        val edge = size * 0.04f
        val radius = size * 0.09f
        val cross = Path()
        cross.op(roundPath(RectF(start, edge, end, size - edge), radius), roundPath(RectF(edge, start, size - edge, end), radius), Path.Op.UNION)
        glass(canvas, cross, size * 0.36f)

        val center = size / 2f
        fill(Color.argb(60, 10, 30, 70))
        canvas.drawCircle(center, center, size * 0.095f, paint)
        stroke(Color.argb(120, 255, 255, 255), size * 0.008f)
        canvas.drawCircle(center, center, size * 0.095f, paint)

        fun bar(x1: Float, y1: Float, x2: Float, y2: Float) {
            stroke(withAlpha(colors.glow, 70), size * 0.075f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(size * x1, size * y1, size * x2, size * y2, paint)
            stroke(Color.argb(255, 205, 245, 255), size * 0.03f)
            canvas.drawLine(size * x1, size * y1, size * x2, size * y2, paint)
            paint.strokeCap = Paint.Cap.BUTT
        }
        bar(0.5f, 0.11f, 0.5f, 0.24f)
        bar(0.5f, 0.76f, 0.5f, 0.89f)
        bar(0.11f, 0.5f, 0.24f, 0.5f)
        bar(0.76f, 0.5f, 0.89f, 0.5f)
    }

    private fun drawButtons(canvas: Canvas, size: Float) {
        fun button(x: Float, y: Float, color: Int, light: Int, label: String) {
            val cx = size * x
            val cy = size * y
            val radius = size * 0.17f

            fill(Color.BLACK)
            paint.shader = RadialGradient(cx, cy, radius * 1.3f, intArrayOf(withAlpha(color, 140), withAlpha(color, 0)), floatArrayOf(0.7f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, radius * 1.3f, paint)

            // Aro de cristal
            fill(Color.argb(70, 220, 235, 255))
            canvas.drawCircle(cx, cy, radius, paint)
            stroke(Color.argb(190, 255, 255, 255), size * 0.008f)
            canvas.drawCircle(cx, cy, radius, paint)

            // Gema de color
            val gem = radius * 0.84f
            fill(Color.BLACK)
            paint.shader = RadialGradient(cx, cy + gem * 0.55f, gem * 1.7f, intArrayOf(light, color, darker(color)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, gem, paint)

            // Reflejo superior
            fill(Color.BLACK)
            paint.shader = LinearGradient(cx, cy - gem, cx, cy, Color.argb(190, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
            canvas.drawOval(RectF(cx - gem * 0.68f, cy - gem * 0.92f, cx + gem * 0.68f, cy - gem * 0.1f), paint)

            text(canvas, label, cx, cy, radius * 1.05f, Color.argb(245, 240, 250, 255))
        }

        button(0.5f, 0.18f, Color.rgb(40, 105, 225), Color.rgb(125, 190, 255), "X")
        button(0.18f, 0.5f, Color.rgb(20, 140, 130), Color.rgb(110, 235, 205), "Y")
        button(0.82f, 0.5f, Color.rgb(200, 50, 85), Color.rgb(255, 140, 160), "A")
        button(0.5f, 0.82f, Color.rgb(195, 130, 40), Color.rgb(255, 215, 120), "B")
    }

    private fun darker(color: Int) = Color.argb(255, Color.red(color) / 2, Color.green(color) / 2, Color.blue(color) / 2)

    private fun drawShoulder(canvas: Canvas, w: Float, h: Float, label: String) {
        val height = min(h, w * 0.6f)
        val inset = height * 0.08f
        val rect = RectF(inset, (h - height) / 2f + inset, w - inset, (h + height) / 2f - inset)
        // Pegados al borde de la pantalla: solo se redondea el lado de dentro
        if (flush && kind == Kind.L) rect.left = -height
        if (flush && kind == Kind.R) rect.right = w + height
        glass(canvas, roundPath(rect, rect.height() / 2f), height * 0.8f)
        text(canvas, label, w / 2f, h / 2f, height * 0.48f, Color.WHITE)
    }

    private fun drawOrb(canvas: Canvas, x: Float, y: Float, radius: Float) {
        glass(canvas, Path().apply { addCircle(x, y, radius, Path.Direction.CW) }, radius)
        fill(Color.argb(120, 255, 255, 255))
        canvas.drawOval(RectF(x - radius * 0.5f, y - radius * 0.72f, x + radius * 0.1f, y - radius * 0.34f), paint)
    }

    private fun drawSmall(canvas: Canvas, w: Float, h: Float, label: String) {
        val unit = min(w, h)
        text(canvas, label, w / 2f, h * 0.2f, unit * 0.24f, Color.argb(235, 225, 240, 255))
        drawOrb(canvas, w / 2f, h * 0.67f, unit * 0.22f)
    }

    private fun drawPause(canvas: Canvas, w: Float, h: Float) {
        val unit = min(w, h)
        listOf(-0.2f, 0.2f).forEach { offset ->
            val x = w / 2f + unit * offset
            stroke(withAlpha(colors.glow, 80), unit * 0.28f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(x, h * 0.3f, x, h * 0.75f, paint)
            stroke(Color.argb(255, 205, 245, 255), unit * 0.15f)
            canvas.drawLine(x, h * 0.3f, x, h * 0.75f, paint)
            paint.strokeCap = Paint.Cap.BUTT
        }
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
