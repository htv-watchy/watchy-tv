package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.widget.LinearLayout

/**
 * Settings page inside MainActivity (so the rail is shared), Figma ice-tv/Settings/option-focused:
 * the read-only synced Account section ([AccountSection]), then the "Playback" overline, "Stream format" (Auto / fMP4 / MPEG-TS pills, saved on this device),
 * its hint and a device line. Content from x=152.
 */
@SuppressLint("ViewConstructor")
class SettingsView(ctx: Context) : LinearLayout(ctx) {
    private val hint = ctx.text("", Type.BODY, R.color.text_dim).multiline(3)
    private val options: List<SettingsOption> = StreamFormat.entries.map { SettingsOption(ctx, it.label) }
    private val account = AccountSection(ctx)

    init {
        orientation = VERTICAL
        setPadding(ctx.px(56), ctx.px(140), ctx.px(96), ctx.px(56))
        addView(account)
        addView(ctx.text("Playback", Type.OVERLINE, R.color.text_faint), lp().apply { topMargin = ctx.px(48) })
        addView(ctx.text("Stream format", Type.TITLE3), lp().apply { topMargin = ctx.px(24) })
        val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        options.forEachIndexed { i, o ->
            val f = StreamFormat.entries[i]
            o.setOnClickListener { select(f) }
            row.addView(o, lp(WRAP, ctx.px(72)).apply { if (i > 0) marginStart = ctx.px(16) })
        }
        addView(row, lp().apply { topMargin = ctx.px(24) })
        addView(hint, lp(ctx.px(1400)).apply { topMargin = ctx.px(28) })
        addView(ctx.text("${Auth.deviceName(ctx)}  ·  Android ${Build.VERSION.RELEASE}  ·  Watchy ${BuildConfig.VERSION_NAME}", Type.BODY_S, R.color.text_faint),
            lp().apply { topMargin = ctx.px(16) })
        select(Streams.setting(ctx))
        bindAccount()
    }

    /** Shows the cached (or just synced) profile and prefs. */
    fun bindAccount() {
        val api = context.api
        account.bind(api.username, Account.profile, Account.prefs, api.auth.token)
    }

    private fun select(f: StreamFormat) {
        Streams.setSetting(context, f)
        options.forEachIndexed { i, o -> o.chosen = StreamFormat.entries[i] == f }
        hint.text = f.hint
    }

    fun focusDefault() {
        options[Streams.setting(context).ordinal].requestFocus()
    }
}
