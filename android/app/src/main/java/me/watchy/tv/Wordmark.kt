package me.watchy.tv

import android.content.Context
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat

object Wordmark {
    /** "watchy" in Anxler; [height] is the wordmark's size in design px (60 rail, 72 splash, 80 sign-in). */
    fun view(ctx: Context, height: Float) = ctx.text("watchy").apply {
        typeface = ResourcesCompat.getFont(ctx, R.font.anxler)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, height / 2f)
        isAllCaps = false
        letterSpacing = 0f
    }
}
