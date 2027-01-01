package store.jaranation.quranwordmemorizer.notifications

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import store.jaranation.quranwordmemorizer.R
import kotlin.math.ceil

/**
 * Notifications can't use the app's Quran font, so Arabic is drawn as a white picture in that font and
 * coloured by the layout to suit light or dark mode.
 */
class ArabicImage(private val context: Context) {
    private val metrics = context.resources.displayMetrics

    private fun paint(sp: Float) = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, R.font.uthmanic_hafs)
        // sp without the user's font scale: these sit in a notification of fixed height.
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, sp, metrics)
        color = Color.WHITE
    }

    fun word(text: String, size: Float): Bitmap {
        val paint = paint(size)
        val bounds = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        val width = maxOf(bounds.width(), ceil(paint.measureText(text)).toInt())
        return draw(text, paint, width + 8, trim = true)
    }

    /** One line around the current word: the other words, and the current word alone, as two matching layers. */
    fun verse(words: List<String>, current: Int, size: Float, maxWidthDp: Int): Pair<Bitmap, Bitmap> {
        val paint = paint(size)
        val limit = maxWidthDp * metrics.density
        var from = current
        var to = current
        while (true) { // widen evenly while it still fits
            val before = from > 0 && paint.measureText(words.subList(from - 1, to + 1).joinToString(" ")) <= limit
            if (before) from--
            val after = to < words.lastIndex && paint.measureText(words.subList(from, to + 2).joinToString(" ")) <= limit
            if (after) to++
            if (!before && !after) break
        }
        val text = words.subList(from, to + 1).joinToString(" ")
        val start = words.subList(from, current).sumOf { it.length + 1 }
        val end = start + words[current].length
        val others = SpannableString(text).apply { hide(start, end) }
        val only = SpannableString(text).apply { hide(0, start); hide(end, text.length) }
        val width = ceil(maxOf(paint.measureText(text), 1f)).toInt() + 8
        return draw(others, paint, width) to draw(only, paint, width)
    }

    private fun SpannableString.hide(start: Int, end: Int) {
        if (start < end) setSpan(ForegroundColorSpan(Color.TRANSPARENT), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun draw(text: CharSequence, paint: TextPaint, width: Int, trim: Boolean = false): Bitmap {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(1).build()
        val pad = (4 * metrics.density).toInt()
        var top = -pad
        var height = layout.height + 2 * pad
        if (trim) {
            val bounds = Rect().also { paint.getTextBounds(text.toString(), 0, text.length, it) }
            top = layout.getLineBaseline(0) + bounds.top - pad
            height = bounds.height() + 2 * pad
        }
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.density = metrics.densityDpi
        Canvas(bitmap).apply { translate(0f, -top.toFloat()) }.also { layout.draw(it) }
        return bitmap
    }
}
