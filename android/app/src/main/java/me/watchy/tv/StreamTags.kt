package me.watchy.tv

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Stream tags: HOME or AWAY, plus a two-letter language code when the stream isn't in English
 * ("HOME", "AWAY", "FR", "HOME FR"). Twin of watchy-web `src/lib/streamTags.ts`, watchy-app
 * `mac/lib/stream_tags.dart` and `streamTags` in tizen/js/app.js: keep the rules in step.
 *
 * htv names every channel "AWY @ HOM · Broadcaster" and adds the feed in brackets when it isn't the
 * home feed ("ESPN+ (away feed)", "TVA Sports (french)", "Nova Sport 2 (czech)"). National feeds (TSN,
 * NHL Network) cover both teams, and a feed named only by its language doesn't say which side it is,
 * so those get no HOME/AWAY tag.
 */
object StreamTags {
    /** ISO 639-1 codes for the language words onhockey writes in its feed column. English has no tag. */
    private val LANGUAGES = mapOf(
        "french" to "FR", "francais" to "FR", "français" to "FR", "spanish" to "ES", "español" to "ES", "espanol" to "ES",
        "german" to "DE", "deutsch" to "DE", "italian" to "IT", "portuguese" to "PT", "czech" to "CS", "slovak" to "SK", "polish" to "PL",
        "russian" to "RU", "ukrainian" to "UK", "swedish" to "SV", "finnish" to "FI", "norwegian" to "NO", "danish" to "DA", "dutch" to "NL",
        "hungarian" to "HU", "latvian" to "LV", "lithuanian" to "LT", "estonian" to "ET", "slovenian" to "SL", "croatian" to "HR",
        "serbian" to "SR", "romanian" to "RO", "bulgarian" to "BG", "greek" to "EL", "turkish" to "TR", "hebrew" to "HE", "arabic" to "AR",
        "chinese" to "ZH", "japanese" to "JA", "korean" to "KO", "belarusian" to "BE", "kazakh" to "KK",
    )
    private const val SEP = " · "
    private val SUFFIX = Regex("\\s*\\(([^()]*)\\)\\s*$")

    /** The feed htv put in brackets, lowercased ("away feed", "french"); "home" when a broadcaster has none. */
    fun feedOf(c: Channel): String {
        val k = c.name.indexOf(SEP)
        val part = if (k != -1) c.name.substring(k + SEP.length) else if (c.provider != "Main feed") c.provider else ""
        if (part.isEmpty()) return ""
        return SUFFIX.find(part)?.groupValues?.get(1)?.trim()?.lowercase() ?: "home"
    }

    /** The broadcaster without htv's feed suffix: "ESPN+ (away feed)" -> "ESPN+". */
    fun name(provider: String): String = provider.replace(SUFFIX, "").trim().ifEmpty { provider }

    fun tags(c: Channel, role: String? = null): List<String> {
        val feed = feedOf(c)
        val r = role?.lowercase()
        val side = when {
            r == "home" || r == "away" -> r
            Regex("^home\\b").containsMatchIn(feed) -> "home"
            Regex("^away\\b").containsMatchIn(feed) -> "away"
            else -> null
        }
        val lang = LANGUAGES[feed] ?: if (r == "french") "FR" else null
        return listOfNotNull(side?.uppercase(), lang)
    }

    /** Spoken form for contentDescription: "home, FR", or null. */
    fun spoken(c: Channel): String? =
        tags(c).joinToString(", ") { if (it == "HOME" || it == "AWAY") it.lowercase() else it }.ifEmpty { null }
}

val Channel.broadcaster: String get() = StreamTags.name(provider)

/**
 * The tags as small outlined pills in Barlow Condensed (Badge size), for the top right of a stream option.
 * [setFocused] swaps them to `on-accent` while their row is focused.
 */
class StreamTagsView(ctx: Context) : LinearLayout(ctx) {
    private var focused = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun bind(c: Channel) {
        removeAllViews()
        StreamTags.tags(c).forEachIndexed { i, t ->
            addView(TextView(context).apply {
                text = t
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Type.BADGE.size / 2f)
                typeface = Fonts.display(context)
                letterSpacing = 0.06f
                includeFontPadding = false
                setPadding(context.px(10), context.px(5), context.px(10), context.px(4))
            }, lp().apply { if (i > 0) marginStart = context.px(8) })
        }
        visibility = if (childCount == 0) GONE else VISIBLE
        refresh()
    }

    fun setFocused(f: Boolean) { focused = f; refresh() }

    private fun refresh() {
        val fg = context.color(if (focused) R.color.on_accent else R.color.text_dim)
        val stroke = context.color(if (focused) R.color.on_accent else R.color.stroke_strong)
        for (i in 0 until childCount) (getChildAt(i) as TextView).apply {
            setTextColor(fg)
            background = rounded(Color.TRANSPARENT, context.pxf(8), context.px(2), stroke)
        }
    }
}
