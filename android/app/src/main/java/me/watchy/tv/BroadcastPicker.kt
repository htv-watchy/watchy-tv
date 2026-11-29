package me.watchy.tv

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * TV/Broadcast picker (Figma 34:288): `scrim` over the whole screen, a 720 px `surface` panel
 * at (1104, 64) with the matchup under the title and one TV/Broadcast row per feed (home,
 * away, other order). The first feed is the recommended one: it shows Selected and gets focus.
 * OK plays the feed; Back closes and focus returns to Broadcasts. More than 4 feeds scroll.
 */
object BroadcastPicker {
    private const val ROW_H = 112
    private const val ROW_GAP = 12

    fun show(ctx: Context, g: Game, onPlay: (Channel) -> Unit): Dialog {
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(ctx.color(R.color.surface), ctx.pxf(24), ctx.px(2), ctx.color(R.color.stroke))
            setPadding(ctx.px(40), ctx.px(40), ctx.px(40), ctx.px(40))
            addView(ctx.text("Choose a broadcast", Type.TITLE3).oneLine(), lp(MATCH))
            addView(ctx.text(matchup(g), Type.BODY, R.color.text_dim).oneLine(), lp(MATCH).apply {
                topMargin = ctx.px(8); bottomMargin = ctx.px(24)
            })
        }
        if (g.feeds.size > 4) {
            panel.addView(ScrollView(ctx).apply {
                isVerticalScrollBarEnabled = false
                isFocusable = false
                addView(list)
            }, lp(MATCH, ctx.px(4 * ROW_H + 3 * ROW_GAP)))
        } else panel.addView(list, lp(MATCH))

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(panel, lp(MATCH))
            addView(ctx.text("Back to close", Type.CAPTION, R.color.text_dim), lp().apply {
                gravity = Gravity.END; topMargin = ctx.px(16)
            })
        }
        val dialog = overlayDialog(ctx, col, flp(ctx.px(720), WRAP).apply { leftMargin = ctx.px(1104); topMargin = ctx.px(64) })
        g.feeds.forEachIndexed { i, c ->
            val row = BroadcastRow(ctx, c, recommended = i == 0).apply { chosen = i == 0 }
            row.setOnClickListener { dialog.dismiss(); onPlay(c) }
            list.addView(row, lp(MATCH, ctx.px(ROW_H)).apply { if (i > 0) topMargin = ctx.px(ROW_GAP) })
        }
        dialog.show()
        if (list.childCount > 0) list.getChildAt(0).requestFocus()
        return dialog
    }

    /** Shared naming rule for Home (hero, cards, picker): "CGY @ EDM" when both teams are known, else the game title. */
    fun matchup(g: Game): String =
        if (Assets.teamName(g.away) != null && Assets.teamName(g.home) != null) "${g.away} @ ${g.home}" else g.title

    /** The stream's tags as text ("HOME FR"), or null when it has none (an English national feed). */
    fun roleLabel(c: Channel): String? = StreamTags.tags(c).joinToString(" ").ifEmpty { null }
}

/**
 * TV/Broadcast row (Figma 34:287), 112 tall, radius 16. Rest `surface` + 2 px `stroke`;
 * Selected `surface-hi` + a 4×24 accent bar 12 px in; Focused `accent` + `on-accent`
 * (the bar turns `on-accent` when also selected). Avatar 72, broadcaster (Label), outlined
 * Recommended tag on the first feed, and the stream tags (HOME / AWAY / language) in the top right corner.
 */
@SuppressLint("ViewConstructor")
private class BroadcastRow(ctx: Context, c: Channel, recommended: Boolean) : FrameLayout(ctx) {
    private val bar = View(ctx)
    private val name: TextView = ctx.text(c.broadcaster, Type.LABEL).oneLine()
    private val tags = StreamTagsView(ctx).apply { bind(c) }
    private val recTag: TextView? = if (recommended) ctx.text("Recommended", Type.BADGE, R.color.text_dim).apply {
        setPadding(ctx.px(14), ctx.px(6), ctx.px(14), ctx.px(6))
    } else null

    var chosen: Boolean = false
        set(v) { field = v; refresh() }

    init {
        isFocusable = true
        isClickable = true
        contentDescription = "${c.broadcaster}${StreamTags.spoken(c)?.let { ", $it" } ?: ""}${if (recommended) ", recommended" else ""}"
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.px(32), 0, ctx.px(32), 0)
            addView(ctx.avatar(c.broadcaster, ctx.px(72)), lp(ctx.px(72), ctx.px(72)).apply { marginEnd = ctx.px(24) })
            addView(name, lp(0, WRAP).apply { weight = 1f })
            // Right edge: the stream tags on top, Recommended under them.
            if (recTag != null || tags.visibility == VISIBLE) addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                if (tags.visibility == VISIBLE) addView(tags)
                recTag?.let { addView(it, lp().apply { if (tags.visibility == VISIBLE) topMargin = ctx.px(8) }) }
            }, lp().apply { marginStart = ctx.px(16); if (tags.visibility == VISIBLE) { gravity = Gravity.TOP; topMargin = ctx.px(16) } })
        }
        addView(row, LayoutParams(MATCH, MATCH))
        addView(bar, LayoutParams(ctx.px(4), ctx.px(24), Gravity.START or Gravity.CENTER_VERTICAL).apply { leftMargin = ctx.px(12) })
        setOnFocusChangeListener { _, _ -> refresh() }
        refresh()
    }

    fun refresh() {
        val ctx = context
        val f = isFocused
        val r = ctx.pxf(16)
        background = when {
            f -> rounded(ctx.color(R.color.accent), r)
            chosen -> rounded(ctx.color(R.color.surface_hi), r)
            else -> rounded(ctx.color(R.color.surface), r, ctx.px(2), ctx.color(R.color.stroke))
        }
        name.setTextColor(ctx.color(if (f) R.color.on_accent else R.color.text))
        tags.setFocused(f)
        recTag?.setTextColor(ctx.color(if (f) R.color.on_accent else R.color.text_dim))
        recTag?.background = rounded(android.graphics.Color.TRANSPARENT, ctx.pxf(8), ctx.px(2), ctx.color(if (f) R.color.on_accent else R.color.stroke_strong))
        bar.visibility = if (chosen) VISIBLE else INVISIBLE
        bar.background = rounded(ctx.color(if (f) R.color.on_accent else R.color.accent), ctx.pxf(2))
    }
}
