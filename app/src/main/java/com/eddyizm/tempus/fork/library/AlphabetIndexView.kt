// Partita fork: the A–Z strip on the right edge of the Albums and Artists grids.
package com.eddyizm.tempus.fork.library

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.eddyizm.tempus.R
import com.google.android.material.color.MaterialColors

class AlphabetIndexView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    fun interface OnLetterListener {
        fun onLetter(letter: Char)
    }

    var listener: OnLetterListener? = null

    /** Shown top to bottom: '#', A..Z, or Z..A and '#' when the list runs backwards. */
    private var shown: List<Char> = AlphabetIndex.LETTERS
    private var present: Set<Char> = emptySet()
    private var touched: Char? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = resources.displayMetrics.scaledDensity * 10.5f
    }
    private val normalColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.GRAY)
    private val accentColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLUE)

    private val touchHelper = object : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float): Int = indexAt(y)

        override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
            shown.indices.forEach { virtualViewIds.add(it) }
        }

        override fun onPopulateNodeForVirtualView(virtualViewId: Int, node: AccessibilityNodeInfoCompat) {
            val letter = shown.getOrNull(virtualViewId) ?: '#'
            node.contentDescription = context.getString(R.string.fork_index_letter, letter.toString())
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
            node.setBoundsInParent(boundsOf(virtualViewId))
        }

        override fun onPerformActionForVirtualView(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            shown.getOrNull(virtualViewId)?.let { listener?.onLetter(it) }
            return true
        }
    }

    init {
        ViewCompat.setAccessibilityDelegate(this, touchHelper)
        contentDescription = context.getString(R.string.fork_index_description)
    }

    fun setLetters(itemLetters: Collection<Char>, descending: Boolean) {
        present = itemLetters.toSet()
        shown = if (descending) AlphabetIndex.LETTERS.reversed() else AlphabetIndex.LETTERS
        touchHelper.invalidateRoot()
        invalidate()
    }

    private fun slotHeight(): Float = (height - paddingTop - paddingBottom).toFloat() / shown.size

    private fun indexAt(y: Float): Int =
        ((y - paddingTop) / slotHeight()).toInt().coerceIn(0, shown.size - 1)

    private fun boundsOf(index: Int): Rect {
        val top = paddingTop + slotHeight() * index
        return Rect(0, top.toInt(), width, (top + slotHeight()).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val slot = slotHeight()
        val baseline = (slot - paint.ascent() - paint.descent()) / 2f
        shown.forEachIndexed { i, letter ->
            val active = letter == touched
            paint.color = if (active) accentColor else normalColor
            paint.alpha = when {
                active -> 255
                letter in present -> 220
                else -> 80
            }
            paint.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            canvas.drawText(letter.toString(), width / 2f, paddingTop + slot * i + baseline, paint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val letter = shown[indexAt(event.y)]
                if (letter != touched) {
                    touched = letter
                    listener?.onLetter(letter)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touched = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        touchHelper.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)
}
