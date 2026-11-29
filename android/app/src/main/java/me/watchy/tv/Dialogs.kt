package me.watchy.tv

import android.app.Dialog
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * A full-screen overlay window: `scrim` over everything (the rail too), [content] placed by
 * [params]. It has its own window, so focus stays inside and the screen below is inert.
 * Back cancels it when [cancelable]; focus returns to the opener when it closes.
 */
fun overlayDialog(ctx: Context, content: View, params: FrameLayout.LayoutParams, cancelable: Boolean = true): Dialog {
    val d = Dialog(ctx, R.style.Theme_Watchy_Overlay)
    d.setContentView(FrameLayout(ctx).apply {
        setBackgroundColor(ctx.color(R.color.scrim))
        addView(content, params)
    })
    d.window?.setLayout(MATCH, MATCH)
    d.setCancelable(cancelable)
    d.setCanceledOnTouchOutside(false)
    return d
}

/** Tag of a [showTvDialog] body text, so a progress dialog can update it. */
const val DIALOG_BODY = "tv-dialog-body"

class DialogButton(val label: String, val primary: Boolean, val icon: Int? = null, val action: (() -> Unit)? = null)

/**
 * The TV dialog (Update/dialog, sign-out confirm): centred `surface` box 800 wide, radius 40,
 * title (Title 2), body (Body, text-dim), full-width buttons stacked; the first one is focused.
 */
fun showTvDialog(
    ctx: Context, title: String, body: String?, buttons: List<DialogButton>,
    cancelable: Boolean = true, onCancel: (() -> Unit)? = null,
): Dialog {
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(ctx.color(R.color.surface), ctx.pxf(40))
        setPadding(ctx.px(56), ctx.px(56), ctx.px(56), ctx.px(56))
        addView(ctx.text(title, Type.TITLE2).multiline(2))
        if (!body.isNullOrEmpty()) addView(ctx.text(body, Type.BODY, R.color.text_dim).multiline(4).apply { tag = DIALOG_BODY }, lp(MATCH).apply { topMargin = ctx.px(16) })
    }
    val dialog = overlayDialog(ctx, box, flp(ctx.px(800), WRAP, Gravity.CENTER), cancelable)
    var first: View? = null
    buttons.forEachIndexed { i, b ->
        val v = TvButton(ctx, b.label, b.primary, b.icon)
        v.setOnClickListener { dialog.dismiss(); b.action?.invoke() }
        box.addView(v, lp(MATCH, ctx.px(100)).apply { topMargin = ctx.px(if (i == 0) 48 else 16) })
        if (first == null) first = v
    }
    dialog.setOnCancelListener { onCancel?.invoke() }
    dialog.show()
    first?.requestFocus()
    return dialog
}
