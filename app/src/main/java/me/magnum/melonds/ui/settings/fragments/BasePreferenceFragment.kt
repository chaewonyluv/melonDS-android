package me.magnum.melonds.ui.settings.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import me.magnum.melonds.R
import me.magnum.melonds.ui.theme.ConsoleSounds

abstract class BasePreferenceFragment : PreferenceFragmentCompat() {

    private class Palette(val background: Int?, val card: Int, val title: Int?, val summary: Int?, val accent: Int?)

    private fun palette(context: Context): Palette {
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        if (night && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val s = dynamicDarkColorScheme(context)
            return Palette(s.surfaceContainer.toArgb(), s.surfaceBright.toArgb(), s.onSurface.toArgb(), s.onSurfaceVariant.toArgb(), s.primary.toArgb())
        }
        return Palette(null, ContextCompat.getColor(context, R.color.colorSurface), null, null, null)
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        ConsoleSounds.click()
        return super.onPreferenceTreeClick(preference)
    }

    override fun onCreateRecyclerView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?): RecyclerView {
        return super.onCreateRecyclerView(inflater, parent, savedInstanceState).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            addItemDecoration(CardDecoration(palette(context)))

            ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.updatePadding(bottom = insets.bottom)

                WindowInsetsCompat.CONSUMED
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setDivider(null)
        setDividerHeight(0)

        val activity = requireActivity()
        activity.window.attributes = activity.window.attributes.apply { preferredRefreshRate = 120f }

        palette(view.context).background?.let { color ->
            view.setBackgroundColor(color)
            activity.findViewById<View>(R.id.view_status_bar_background)?.setBackgroundColor(color)
            activity.findViewById<View>(R.id.toolbar)?.apply {
                setBackgroundColor(color)
                elevation = 0f
            }
        }
    }

    @SuppressLint("RestrictedApi")
    private class CardDecoration(private val palette: Palette) : RecyclerView.ItemDecoration() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val bounds = RectF()
        private val iconRect = Rect()
        private val radii = FloatArray(8)

        // Blue, light blue, pink, orange, green
        private val circles = intArrayOf(
            0xFF67D4FF.toInt(), 0xFFA1C9FF.toInt(), 0xFFFFAEE4.toInt(),
            0xFFFFB683.toInt(), 0xFF80DA88.toInt(),
        )
        private val iconTints = intArrayOf(
            0xFF004E5F.toInt(), 0xFF0641A0.toInt(), 0xFF8D0053.toInt(),
            0xFF753403.toInt(), 0xFF00522C.toInt(),
        ).map { ColorStateList.valueOf(it) }

        private fun item(parent: RecyclerView, position: Int) =
            (parent.adapter as? PreferenceGroupAdapter)
                ?.takeIf { position >= 0 && position < it.itemCount }
                ?.getItem(position)

        private fun isCard(parent: RecyclerView, position: Int): Boolean {
            val item = item(parent, position)
            return item != null && item !is PreferenceGroup
        }

        private fun startsGroup(parent: RecyclerView, position: Int): Boolean {
            if (!isCard(parent, position - 1)) return true
            val fragment = item(parent, position)?.fragment ?: return false
            return fragment.endsWith(".SystemPreferencesFragment") || fragment.endsWith(".RetroAchievementsPreferencesFragment")
        }

        private fun endsGroup(parent: RecyclerView, position: Int) =
            !isCard(parent, position + 1) || startsGroup(parent, position + 1)

        private fun colorIndex(parent: RecyclerView, position: Int): Int {
            val fragment = item(parent, position)?.fragment ?: return position % circles.size
            return when (fragment.substringAfterLast('.').removeSuffix("PreferencesFragment")) {
                "General", "Roms", "SaveFiles" -> 0
                "System", "Video" -> 1
                "Audio", "Input" -> 2
                "RetroAchievements", "Cheats" -> 3
                else -> position % circles.size
            }
        }

        private fun styled(color: Int) = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(color, (color and 0x00FFFFFF) or 0x61000000),
        )

        private val titleColor = palette.title?.let { styled(it) }
        private val summaryColor = palette.summary?.let { styled(it) }
        private val accentColor = palette.accent?.let { ColorStateList.valueOf(it) }

        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val position = parent.getChildAdapterPosition(view)
            val card = isCard(parent, position)

            val title = view.findViewById<TextView>(android.R.id.title)
            (if (card) titleColor else accentColor)?.let { title?.setTextColor(it) }
            summaryColor?.let { view.findViewById<TextView>(android.R.id.summary)?.setTextColor(it) }

            if (!card) return
            view.findViewById<ImageView>(android.R.id.icon)?.imageTintList = iconTints[colorIndex(parent, position)]

            val density = parent.resources.displayMetrics.density
            val side = (16 * density).toInt()
            val top = if (startsGroup(parent, position)) (8 * density).toInt() else 0
            val bottom = ((if (endsGroup(parent, position)) 8 else 2) * density).toInt()
            outRect.set(side, top, side, bottom)
        }

        override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val density = parent.resources.displayMetrics.density
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val position = parent.getChildAdapterPosition(child)
                if (!isCard(parent, position)) continue

                radii.fill((if (startsGroup(parent, position)) 24 else 4) * density, 0, 4)
                radii.fill((if (endsGroup(parent, position)) 24 else 4) * density, 4, 8)
                bounds.set(
                    child.left + child.translationX, child.top + child.translationY,
                    child.right + child.translationX, child.bottom + child.translationY,
                )
                path.rewind()
                path.addRoundRect(bounds, radii, Path.Direction.CW)
                paint.color = palette.card
                canvas.drawPath(path, paint)

                val icon = child.findViewById<View>(android.R.id.icon)
                if (icon != null && icon.isShown) {
                    iconRect.set(0, 0, icon.width, icon.height)
                    parent.offsetDescendantRectToMyCoords(icon, iconRect)
                    paint.color = circles[colorIndex(parent, position)]
                    canvas.drawCircle(iconRect.exactCenterX(), iconRect.exactCenterY(), 20 * density, paint)
                }
            }
        }
    }
}
