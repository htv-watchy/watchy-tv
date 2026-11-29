package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import coil.load
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Context.dp(v: Number) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

/**
 * Design px on the 1920×1080 canvas to device px. A 1080p Android TV is 960 dp wide
 * (xhdpi), so 1 design px = 0.5 dp; every size in the Ice spec is given in design px.
 */
fun Context.px(v: Number): Int = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat() / 2f, resources.displayMetrics))
fun Context.pxf(v: Number): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat() / 2f, resources.displayMetrics)

fun Context.color(id: Int) = ContextCompat.getColor(this, id)

/** Barlow Condensed SemiBold for display and titles, PT Sans for everything else (the wordmark has its own). */
object Fonts {
    fun display(ctx: Context): Typeface = ResourcesCompat.getFont(ctx, R.font.barlowcondensed_semibold) ?: Typeface.DEFAULT_BOLD
    fun regular(ctx: Context): Typeface = ResourcesCompat.getFont(ctx, R.font.ptsans_regular) ?: Typeface.DEFAULT
    fun bold(ctx: Context): Typeface = ResourcesCompat.getFont(ctx, R.font.ptsans_bold) ?: Typeface.DEFAULT_BOLD
}

/** Type roles, TV column (sizes in design px). face: 0 Barlow, 1 PT Sans Regular, 2 PT Sans Bold. */
enum class Type(val size: Float, val face: Int, val caps: Boolean = false, val tracking: Float = 0f) {
    DISPLAY(64f, 0), TITLE1(56f, 0), TITLE2(48f, 0), TITLE3(40f, 0), MATCHUP(34f, 0), MATCHUP_S(30f, 0),
    BODY_L(34f, 1), BODY(28f, 1), BODY_S(24f, 1), CAPTION(22f, 1),
    LABEL_L(34f, 2), LABEL(32f, 2), LABEL_S(28f, 2), LABEL_XS(24f, 2),
    OVERLINE(24f, 2, true, 0.1f), BADGE(22f, 2, true, 0.08f), CODE(112f, 2, true, 0.1f);

    fun typeface(ctx: Context): Typeface = when (face) { 0 -> Fonts.display(ctx); 1 -> Fonts.regular(ctx); else -> Fonts.bold(ctx) }
}

fun Context.text(s: CharSequence, type: Type = Type.BODY, colorRes: Int = R.color.text) = TextView(this).apply {
    text = s
    style(type)
    setTextColor(color(colorRes))
    includeFontPadding = false
}

fun TextView.style(type: Type) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, type.size / 2f)
    typeface = type.typeface(context)
    isAllCaps = type.caps
    letterSpacing = type.tracking
}

/** Body copy that may wrap: line height 1.4. */
fun TextView.multiline(maxLines: Int = 3): TextView {
    isSingleLine = false
    setLineSpacing(0f, 1.4f)
    this.maxLines = maxLines
    ellipsize = TextUtils.TruncateAt.END
    return this
}

fun TextView.oneLine(): TextView {
    setLineSpacing(0f, 1f)
    isSingleLine = true
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    return this
}

fun lp(w: Int = ViewGroup.LayoutParams.WRAP_CONTENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT) = LinearLayout.LayoutParams(w, h)
fun flp(w: Int, h: Int, gravity: Int = Gravity.TOP or Gravity.START) = FrameLayout.LayoutParams(w, h, gravity)
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/** Focus ring geometry (design px): 6 px ring, 6 px gap, so the ring's outer edge is 12 px outside. */
const val RING = 6
const val RING_OUT = 12

fun rounded(color: Int, radius: Float, strokeW: Int = 0, strokeColor: Int = Color.TRANSPARENT) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius
    if (strokeW > 0) setStroke(strokeW, strokeColor)
}

fun Context.oval(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

/** Background that swaps by focus state: [focused] when focused, [rest] otherwise. */
fun focusBg(focused: Drawable, rest: Drawable): StateListDrawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_focused), focused)
    addState(intArrayOf(), rest)
}

/** `on-accent` when focused (accent fill), [rest] otherwise. */
fun Context.focusColors(rest: Int = R.color.text) = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
    intArrayOf(color(R.color.on_accent), color(rest)),
)

/**
 * The TV focus ring for a wrapper that is RING_OUT px larger than its content on every side:
 * a 6 px `focus` stroke on the wrapper's edge, leaving a 6 px gap to the content.
 * [innerRadius] is the content's corner radius (design px).
 */
fun Context.focusRing(innerRadius: Int): Drawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_focused),
        rounded(Color.TRANSPARENT, pxf(innerRadius + RING_OUT), px(RING), color(R.color.focus)))
    addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
}

/** Tile focus: 1.04 zoom and drawn above its neighbours (no shadow). */
fun View.tileFocus(onFocus: ((Boolean) -> Unit)? = null) {
    outlineProvider = null
    setOnFocusChangeListener { v, f ->
        v.animate().scaleX(if (f) 1.04f else 1f).scaleY(if (f) 1.04f else 1f).setDuration(140).start()
        v.translationZ = if (f) 8f else 0f
        onFocus?.invoke(f)
    }
}

/**
 * Text button (TV/Primary button, TV/Secondary button). Focused = accent fill + on-accent;
 * rest = accent-dim (primary) or surface-hi (secondary), text colour `text`. No zoom.
 */
@SuppressLint("ViewConstructor")
class TvButton(ctx: Context, label: String, primary: Boolean, icon: Int? = null, iconSize: Int = 28) : LinearLayout(ctx) {
    val label: TextView = ctx.text(label, Type.LABEL).apply {
        setTextColor(ctx.focusColors())
        isDuplicateParentStateEnabled = true
        oneLine()
    }

    var primary: Boolean = primary
        set(v) { field = v; background = bg() }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        isFocusable = true
        isClickable = true
        setPadding(ctx.px(32), 0, ctx.px(32), 0)
        if (icon != null) addView(ImageView(ctx).apply {
            setImageResource(icon)
            imageTintList = ctx.focusColors()
            isDuplicateParentStateEnabled = true
        }, lp(ctx.px(iconSize), ctx.px(iconSize)).apply { marginEnd = ctx.px(12) })
        addView(this.label)
        background = bg()
    }

    private fun bg() = focusBg(
        rounded(context.color(R.color.accent), context.pxf(16)),
        rounded(context.color(if (primary) R.color.accent_dim else R.color.surface_hi), context.pxf(16)),
    )
}

fun Context.badge(live: Boolean) = text(if (live) "Live" else "Soon", Type.BADGE, if (live) R.color.on_live else R.color.on_soon).apply {
    background = rounded(color(if (live) R.color.live else R.color.soon), pxf(8))
    setPadding(px(12), px(5), px(12), px(5))
}

fun ImageView.loadPath(ctx: Context, path: String?, fallback: (() -> Unit)? = null) {
    if (path == null) { fallback?.invoke(); return }
    load("file:///android_asset" + path) { listener(onError = { _, _ -> fallback?.invoke() }) }
}

/** Initials avatar used when a provider has no logo (Label XS on surface-hi). */
fun Context.initials(label: String) = text(
    label.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" },
    Type.LABEL_XS,
).apply {
    gravity = Gravity.CENTER
    background = oval(color(R.color.surface_hi))
}

/** Provider avatar: a circle with the provider logo, or initials when there is none. */
fun Context.avatar(provider: String, size: Int): FrameLayout {
    val holder = FrameLayout(this)
    val fallback = { holder.removeAllViews(); holder.addView(initials(provider), FrameLayout.LayoutParams(size, size)) }
    val logo = Assets.providerLogo(provider)
    if (logo == null) fallback() else {
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = oval(color(R.color.surface_hi))
            clipToOutline = true
        }
        holder.addView(iv, FrameLayout.LayoutParams(size, size))
        iv.loadPath(this, logo, fallback)
    }
    return holder
}

/** Brand app icon (rail mark, splash). */
fun Context.appIcon() = ImageView(this).apply {
    setImageResource(R.drawable.icon)
    scaleType = ImageView.ScaleType.FIT_CENTER
}

/** Clock time in the account's time format (synced `time_format`: "7:05 PM" or "19:05"). */
fun fmtTime(ms: Long, hour24: Boolean = Account.prefs.hour24): String =
    SimpleDateFormat(if (hour24) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(ms))

/** The time for today; short weekday + time otherwise ("Sat 10:00 PM"). */
fun fmtDayTime(ms: Long, now: Long = System.currentTimeMillis()): String {
    val day = SimpleDateFormat("yyyyMMdd", Locale.US)
    if (day.format(Date(ms)) == day.format(Date(now))) return fmtTime(ms)
    return SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms)) + " " + fmtTime(ms)
}

/**
 * A selectable text control (TV/Nav item, TV/Settings option). Focused = accent fill +
 * on-accent; Selected = surface-hi + a 4×24 accent bar at its left (on-accent when also
 * focused); Rest = [restBg] (null = transparent) with [restFg] text and icon.
 */
@SuppressLint("ViewConstructor")
class NavItem(ctx: Context, icon: Int?, label: String, private val restBg: Int?, private val restFg: Int) : FrameLayout(ctx) {
    private val bar = View(ctx)
    private val iconView: ImageView? = icon?.let { res -> ImageView(ctx).apply { setImageResource(res) } }
    val label: TextView = ctx.text(label, Type.LABEL).oneLine()
    private val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    /** Selected (current page, chosen option). Not View.isSelected, which drives state lists. */
    var chosen: Boolean = false
        set(v) { field = v; refresh() }

    init {
        isFocusable = true
        isClickable = true
        iconView?.let { row.addView(it, lp(ctx.px(28), ctx.px(28)).apply { marginEnd = ctx.px(20) }) }
        row.addView(this.label)
        row.setPadding(ctx.px(if (iconView != null) 14 else 40), 0, ctx.px(if (iconView != null) 14 else 40), 0)
        addView(row, LayoutParams(WRAP, MATCH, Gravity.START or Gravity.CENTER_VERTICAL))
        addView(bar, LayoutParams(ctx.px(4), ctx.px(24), Gravity.START or Gravity.CENTER_VERTICAL).apply { leftMargin = ctx.px(6) })
        setOnFocusChangeListener { _, _ -> refresh() }
        refresh()
    }

    fun showLabel(show: Boolean) {
        label.visibility = if (show) VISIBLE else GONE
        (iconView?.layoutParams as? LinearLayout.LayoutParams)?.marginEnd = if (show) context.px(20) else 0
        iconView?.requestLayout()
    }

    fun refresh() {
        val ctx = context
        val f = isFocused
        background = when {
            f -> rounded(ctx.color(R.color.accent), ctx.pxf(16))
            chosen -> rounded(ctx.color(R.color.surface_hi), ctx.pxf(16))
            restBg != null -> rounded(ctx.color(restBg), ctx.pxf(16))
            else -> null
        }
        val fg = ctx.color(when { f -> R.color.on_accent; chosen -> R.color.text; else -> restFg })
        iconView?.imageTintList = ColorStateList.valueOf(fg)
        label.setTextColor(fg)
        bar.visibility = if (chosen) VISIBLE else INVISIBLE
        bar.background = rounded(ctx.color(if (f) R.color.on_accent else R.color.accent), ctx.pxf(2))
    }
}

/**
 * TV/Settings option (Figma 8:62): a 72 px pill, padding 44, Label text. Rest `surface` +
 * `text-dim`; Selected `surface-hi` + `text` with a 4×24 accent bar centred 6 px above the
 * bottom; Focused `accent` + `on-accent` (the bar turns `on-accent` when also selected).
 */
@SuppressLint("ViewConstructor")
class SettingsOption(ctx: Context, label: String) : FrameLayout(ctx) {
    private val bar = View(ctx)
    val label: TextView = ctx.text(label, Type.LABEL).oneLine()

    var chosen: Boolean = false
        set(v) { field = v; refresh() }

    init {
        isFocusable = true
        isClickable = true
        setPadding(ctx.px(44), 0, ctx.px(44), 0)
        addView(this.label, LayoutParams(WRAP, WRAP, Gravity.CENTER))
        addView(bar, LayoutParams(ctx.px(24), ctx.px(4), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = ctx.px(6) })
        setOnFocusChangeListener { _, _ -> refresh() }
        refresh()
    }

    fun refresh() {
        val ctx = context
        val f = isFocused
        background = rounded(ctx.color(when { f -> R.color.accent; chosen -> R.color.surface_hi; else -> R.color.surface }), ctx.pxf(36))
        label.setTextColor(ctx.color(when { f -> R.color.on_accent; chosen -> R.color.text; else -> R.color.text_dim }))
        bar.visibility = if (chosen) VISIBLE else INVISIBLE
        bar.background = rounded(ctx.color(if (f) R.color.on_accent else R.color.accent), ctx.pxf(2))
    }
}
