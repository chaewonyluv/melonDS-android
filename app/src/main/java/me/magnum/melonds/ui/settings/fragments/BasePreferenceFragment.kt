package me.magnum.melonds.ui.settings.fragments

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import me.magnum.melonds.R

abstract class BasePreferenceFragment : PreferenceFragmentCompat() {

    override fun onCreateRecyclerView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?): RecyclerView {
        return super.onCreateRecyclerView(inflater, parent, savedInstanceState).apply {
            clipToPadding = false
            addItemDecoration(CardDecoration())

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
    }

    @SuppressLint("RestrictedApi")
    private class CardDecoration : RecyclerView.ItemDecoration() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val iconColors = intArrayOf(
            0xFF4F378B.toInt(), 0xFF7D5260.toInt(), 0xFF004A77.toInt(),
            0xFF005231.toInt(), 0xFF6A4000.toInt(), 0xFF8C1D18.toInt(),
        )

        private fun isCard(parent: RecyclerView, position: Int): Boolean {
            val adapter = parent.adapter as? PreferenceGroupAdapter ?: return false
            if (position < 0 || position >= adapter.itemCount) return false
            val item = adapter.getItem(position) ?: return false
            return item !is PreferenceGroup
        }

        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val position = parent.getChildAdapterPosition(view)
            if (!isCard(parent, position)) return
            val density = parent.resources.displayMetrics.density
            val side = (12 * density).toInt()
            val top = if (isCard(parent, position - 1)) 0 else (8 * density).toInt()
            outRect.set(side, top, side, (3 * density).toInt())
        }

        override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val density = parent.resources.displayMetrics.density
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val position = parent.getChildAdapterPosition(child)
                if (!isCard(parent, position)) continue

                val top = if (isCard(parent, position - 1)) 6 * density else 28 * density
                val bottom = if (isCard(parent, position + 1)) 6 * density else 28 * density
                val bounds = RectF(
                    child.left + child.translationX, child.top + child.translationY,
                    child.right + child.translationX, child.bottom + child.translationY,
                )
                val path = Path().apply {
                    addRoundRect(bounds, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
                }
                paint.color = ContextCompat.getColor(parent.context, R.color.colorSurface)
                canvas.drawPath(path, paint)

                val icon = child.findViewById<View>(android.R.id.icon)
                if (icon != null && icon.isShown) {
                    val rect = Rect(0, 0, icon.width, icon.height)
                    parent.offsetDescendantRectToMyCoords(icon, rect)
                    paint.color = iconColors[position % iconColors.size]
                    canvas.drawCircle(rect.exactCenterX(), rect.exactCenterY(), 20 * density, paint)
                }
            }
        }
    }
}
