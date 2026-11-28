package me.watchy.tv

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * TV/Broadcast picker: `scrim` over the whole screen, a 720 px `surface` panel at (1104, 64)
 * with one row per feed (home, away, other order; the first is "Recommended"). OK plays the
 * feed; Back closes and focus returns to Broadcasts. More than 4 feeds scroll.
 */
object BroadcastPicker {
    private const val ROW_H = 120
    private const val ROW_GAP = 8

    fun show(ctx: Context, g: Game, onPlay: (Channel) -> Unit): Dialog {
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(ctx.color(R.color.surface), ctx.pxf(32))
            setPadding(ctx.px(40), ctx.px(40), ctx.px(40), ctx.px(40))
            addView(ctx.text("Choose a broadcast", Type.TITLE2).oneLine(), lp(MATCH).apply { bottomMargin = ctx.px(24) })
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
            val row = row(ctx, c, recommended = i == 0)
            row.setOnClickListener { dialog.dismiss(); onPlay(c) }
            list.addView(row, lp(MATCH, ctx.px(ROW_H)).apply { if (i > 0) topMargin = ctx.px(ROW_GAP) })
        }
        dialog.show()
        if (list.childCount > 0) list.getChildAt(0).requestFocus()
        return dialog
    }

    /** "Home" / "Away" / "Other" from the feed's role (no language in the playlist). */
    fun roleLabel(c: Channel) = when (Games.feedRole(c)) {
        Games.Role.HOME -> "Home"
        Games.Role.AWAY -> "Away"
        Games.Role.OTHER -> "Other"
    }

    private fun row(ctx: Context, c: Channel, recommended: Boolean): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(ctx.px(24), 0, ctx.px(24), 0)
            background = focusBg(rounded(ctx.color(R.color.accent), ctx.pxf(16)), ColorDrawable(Color.TRANSPARENT))
        }
        row.addView(ctx.avatar(c.provider, ctx.px(72)), lp(ctx.px(72), ctx.px(72)).apply { marginEnd = ctx.px(24) })
        row.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isDuplicateParentStateEnabled = true
            addView(ctx.text(c.provider, Type.LABEL).oneLine().apply {
                setTextColor(ctx.focusColors()); isDuplicateParentStateEnabled = true
            })
            addView(ctx.text(roleLabel(c), Type.BODY_S).oneLine().apply {
                setTextColor(ctx.focusColors(R.color.text_dim)); isDuplicateParentStateEnabled = true
            }, lp().apply { topMargin = ctx.px(6) })
        }, lp(0, WRAP).apply { weight = 1f })
        if (recommended) row.addView(ctx.text("Recommended", Type.BADGE).apply {
            background = rounded(ctx.color(R.color.accent_dim), ctx.pxf(8))
            setPadding(ctx.px(12), ctx.px(5), ctx.px(12), ctx.px(5))
        }, lp().apply { marginStart = ctx.px(16) })
        return row
    }
}
