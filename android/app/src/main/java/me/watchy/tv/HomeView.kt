package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.graphics.ColorUtils
import coil.dispose

/** ScrollViews that never scroll or move focus by themselves: Home drives both by hand. */
private class RowScroller(ctx: Context) : HorizontalScrollView(ctx) {
    override fun executeKeyEvent(event: KeyEvent): Boolean = false
    override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect?): Int = 0
}

private class PageScroller(ctx: Context) : ScrollView(ctx) {
    override fun executeKeyEvent(event: KeyEvent): Boolean = false
    override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect?): Int = 0
}

/**
 * Home, streaming style (Figma ice-tv/Home frames). Sits right of the 96 px rail, so local x = screen x − 96.
 * Hero for one featured game (first live, else next) with Watch and Broadcasts; rows below:
 * "Live now", "Up next", then one row per team with 2+ games (max 6). Focus moves by hand
 * (Left/Right in a row, Up/Down between rows keeping the column) so the row scroll rule
 * (one pitch when a card's right edge would pass x=1800) and the 420 px backdrop hold.
 */
@SuppressLint("ViewConstructor")
class HomeView(ctx: Context, private val host: Host) : FrameLayout(ctx) {
    interface Host {
        fun play(c: Channel)
        fun openRail(from: View)
        fun openGuide()
        fun retry()
    }

    /** Set by the activity when the feed can't be reached. With no games, Home shows the offline state. */
    var error: String? = null

    private enum class State { LOADING, EMPTY, OFFLINE, GAMES }

    private inner class Row(val name: String, val games: List<Game>, val view: View, val scroller: RowScroller, val cards: List<View>) {
        var k = 0 // scrolled by k pitches
    }

    private var state = State.LOADING
    private var games: List<Game>? = null
    private var featured: Game? = null
    private var boundHour24: Boolean? = null
    private var shown: Game? = null
    private var compact = false
    private val rows = mutableListOf<Row>()
    private val rowK = HashMap<String, Int>()
    private val pitch = ctx.px(440) + ctx.px(8) // outer card 440 (416 + ring room) + 8 = 448

    // Hero backdrop (1824×620 from x=96): team colours, matchup art or logo pair, scrims, bottom fade.
    private val tint = View(ctx)
    private val art = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val pair = LinearLayout(ctx).apply { gravity = Gravity.CENTER; visibility = GONE }

    private val badgeView = ctx.badge(true)
    private val overline = ctx.text("", Type.OVERLINE).oneLine()
    private val title = ctx.text("", Type.DISPLAY).oneLine()
    private val meta = ctx.text("", Type.BODY, R.color.text_dim).oneLine()
    // Game description (team streaks, player notes): up to 3 lines, ellipsized, only with a preview.
    private val desc = ctx.text("", Type.BODY).multiline(3).apply { visibility = GONE }
    private val heroText = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val watch = TvButton(ctx, "Watch", primary = true, icon = R.drawable.ic_ph_play, iconSize = 32)
    private val broadcasts = TvButton(ctx, "Broadcasts", primary = false, icon = R.drawable.ic_ph_list_bullets)
    private val actions = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(watch, lp(ctx.px(280), ctx.px(100)).apply { marginEnd = ctx.px(24) })
        addView(broadcasts, lp(ctx.px(280), ctx.px(100)))
    }
    private val hero = FrameLayout(ctx).apply {
        addView(tint, LayoutParams(MATCH, MATCH))
        addView(art, LayoutParams(MATCH, MATCH))
        addView(pair, LayoutParams(ctx.px(1000), MATCH, Gravity.END))
        addView(View(ctx).apply { setBackgroundColor(ctx.color(R.color.scrim)) }, LayoutParams(ctx.px(604), MATCH))
        addView(View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ctx.color(R.color.scrim), Color.TRANSPARENT))
        }, LayoutParams(ctx.px(668), MATCH).apply { leftMargin = ctx.px(604) })
        addView(View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, ctx.color(R.color.bg)))
        }, LayoutParams(MATCH, ctx.px(160), Gravity.BOTTOM))
        addView(heroText.apply {
            addView(LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(badgeView, lp().apply { marginEnd = ctx.px(16) })
                addView(overline)
            })
            addView(title, lp(ctx.px(1400)).apply { topMargin = ctx.px(20) })
            addView(meta, lp(ctx.px(1400)).apply { topMargin = ctx.px(12) })
            addView(desc, lp(ctx.px(1300)).apply { topMargin = ctx.px(12) })
        }, flp(WRAP, WRAP).apply { leftMargin = ctx.px(56); topMargin = ctx.px(TEXT_TOP) })
        addView(actions, flp(WRAP, WRAP).apply { leftMargin = ctx.px(56); topMargin = ctx.px(470) })
    }

    private val rowsBox = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        clipToPadding = false
        setPadding(0, ctx.px(ROW_TOP), 0, ctx.px(1080))
    }
    private val page = PageScroller(ctx).apply {
        isVerticalScrollBarEnabled = false
        isFocusable = false
        overScrollMode = OVER_SCROLL_NEVER
        clipChildren = false
        addView(rowsBox, LayoutParams(MATCH, WRAP))
    }
    private val message = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        visibility = GONE
    }

    init {
        setBackgroundColor(ctx.color(R.color.bg))
        addView(hero, LayoutParams(MATCH, ctx.px(620)))
        addView(page, LayoutParams(MATCH, MATCH))
        addView(message, LayoutParams(MATCH, MATCH))

        watch.setOnClickListener { featured?.let { g -> host.play(Account.pickFeed(g)) } }
        broadcasts.setOnClickListener { featured?.let { g -> BroadcastPicker.show(context, g, host::play) } }
        watch.setOnFocusChangeListener { _, f -> if (f) onHeroFocus() }
        broadcasts.setOnFocusChangeListener { _, f -> if (f) onHeroFocus() }
        watch.setOnKeyListener { v, code, e ->
            if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { host.openRail(v); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { broadcasts.requestFocus(); true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { focusCard(0, rows.firstOrNull()?.k ?: 0); true }
                KeyEvent.KEYCODE_DPAD_UP -> true
                else -> false
            }
        }
        broadcasts.setOnKeyListener { v, code, e ->
            if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { if (watch.visibility == VISIBLE) watch.requestFocus() else host.openRail(v); true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { focusCard(0, rows.firstOrNull()?.k ?: 0); true }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP -> true
                else -> false
            }
        }
        show(State.LOADING)
    }

    fun bind(list: List<Game>?) {
        val next = when {
            list == null -> State.LOADING
            list.isEmpty() -> if (error != null) State.OFFLINE else State.EMPTY
            else -> State.GAMES
        }
        val hour24 = Account.prefs.hour24
        if (next == state && list == games && hour24 == boundHour24) return // unchanged: keep focus and scroll
        boundHour24 = hour24
        val hadFocus = hasFocus()
        val focused = findFocus()
        val focusedRow = rows.firstOrNull { focused != null && focused in it.cards }
        val focusedGame = (focused?.tag as? Game)?.title
        val onBroadcasts = focused === broadcasts
        games = list
        rows.forEach { rowK[it.name] = it.k }

        if (next != State.GAMES || list == null) {
            rows.clear(); rowsBox.removeAllViews()
            show(next)
            if (hadFocus) focusDefault()
            return
        }
        val feat = list.firstOrNull { it.live } ?: list.first()
        featured = feat
        watch.visibility = if (feat.live) VISIBLE else GONE
        buildRows(list)
        show(State.GAMES)
        shown = null
        val r = focusedRow?.let { fr -> rows.indexOfFirst { it.name == fr.name } } ?: -1
        val i = if (r >= 0) rows[r].games.indexOfFirst { it.title == focusedGame } else -1
        when {
            r >= 0 && i >= 0 -> focusCard(r, i)
            focusedGame != null -> rows.indexOfFirst { row -> row.games.any { it.title == focusedGame } }.let { rr ->
                if (rr >= 0) focusCard(rr, rows[rr].games.indexOfFirst { it.title == focusedGame }) else focusHero()
            }
            onBroadcasts -> { setCompact(false); setShown(feat); broadcasts.requestFocus() }
            hadFocus -> focusHero()
            else -> { setCompact(false); setShown(feat) }
        }
    }

    /** Initial focus for Home: Watch (or Broadcasts when nothing is live), or the state's button. */
    fun focusDefault() {
        when (state) {
            State.GAMES -> focusHero()
            State.EMPTY, State.OFFLINE -> if (message.childCount > 0) message.getChildAt(message.childCount - 1).requestFocus()
            State.LOADING -> {}
        }
    }

    /** Back: from a row, scroll to the top and focus Watch. False on the hero (the app exits). */
    fun onBack(): Boolean {
        val f = findFocus() ?: return false
        if (rows.any { f in it.cards }) { focusHero(); return true }
        return false
    }

    fun focusHero() {
        if (state != State.GAMES) return
        setCompact(false)
        page.smoothScrollTo(0, 0)
        (if (watch.visibility == VISIBLE) watch else broadcasts).requestFocus()
        featured?.let { setShown(it) }
    }

    private fun onHeroFocus() {
        setCompact(false)
        page.smoothScrollTo(0, 0)
        featured?.let { setShown(it) }
    }

    private fun show(s: State) {
        state = s
        hero.visibility = if (s == State.GAMES) VISIBLE else GONE
        page.visibility = if (s == State.GAMES) VISIBLE else GONE
        message.visibility = if (s == State.EMPTY || s == State.OFFLINE) VISIBLE else GONE
        message.removeAllViews()
        if (s != State.EMPTY && s != State.OFFLINE) return
        val ctx = context
        val offline = s == State.OFFLINE
        message.addView(ctx.text(if (offline) "Can't reach Watchy" else "No games today", Type.TITLE3).apply { gravity = Gravity.CENTER })
        message.addView(ctx.text(
            if (offline) "Check your internet connection. We'll keep trying." else "Check the Guide for upcoming games.",
            Type.BODY, R.color.text_dim,
        ).apply { gravity = Gravity.CENTER }, lp().apply { topMargin = ctx.px(16) })
        val button = TvButton(ctx, if (offline) "Try again" else "Open Guide", primary = true)
        button.setOnClickListener { if (offline) host.retry() else host.openGuide() }
        button.setOnKeyListener { v, code, e ->
            if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_LEFT) { host.openRail(v); true }
            else e.action == KeyEvent.ACTION_DOWN && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        message.addView(button, lp(ctx.px(400), ctx.px(100)).apply { topMargin = ctx.px(48) })
    }

    // ---- Rows

    private fun buildRows(list: List<Game>) {
        rows.clear()
        rowsBox.removeAllViews()
        val sections = mutableListOf("Live now" to list.filter { it.live }, "Up next" to list.filter { !it.live })
        // One row per team with 2+ games, favourite teams first, then by the team's first game, at most 6.
        val byTeam = LinkedHashMap<String, MutableList<Game>>()
        for (g in list) for (t in listOfNotNull(g.away, g.home).distinct()) if (Assets.isTeam(t)) byTeam.getOrPut(t) { mutableListOf() }.add(g)
        val fav = Account.prefs.favouriteTeams
        byTeam.filterValues { it.size >= 2 }.entries.sortedBy { if (it.key in fav) 0 else 1 }.take(6).forEach { (t, gs) -> sections += (Assets.teamName(t) ?: t) to gs }
        for ((name, items) in sections) {
            if (items.isEmpty()) continue
            addRow(name, items)
        }
    }

    private fun addRow(name: String, items: List<Game>) {
        val ctx = context
        val r = rows.size
        val strip = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(ctx.px(56 - RING_OUT), 0, ctx.px(600), 0)
        }
        val cards = items.mapIndexed { i, g -> card(g, r, i) }
        cards.forEach { strip.addView(it, lp(ctx.px(440), ctx.px(258)).apply { marginEnd = ctx.px(8) }) }
        val scroller = RowScroller(ctx).apply {
            isHorizontalScrollBarEnabled = false
            isFocusable = false
            overScrollMode = OVER_SCROLL_NEVER
            clipChildren = false
            clipToPadding = false
            setPadding(0, ctx.px(24 - RING_OUT), 0, ctx.px(24 - RING_OUT))
            addView(strip, LayoutParams(WRAP, WRAP))
        }
        val view = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            addView(LinearLayout(ctx).apply {
                gravity = Gravity.BOTTOM
                addView(ctx.text(name, Type.TITLE3).oneLine())
                addView(ctx.text("${items.size} ${if (items.size == 1) "game" else "games"}", Type.BODY_S, R.color.text_faint),
                    lp().apply { marginStart = ctx.px(16) })
            }, lp(MATCH, ctx.px(48)).apply { marginStart = ctx.px(56) })
            addView(scroller, lp(MATCH).apply { topMargin = ctx.px(16) })
        }
        rowsBox.addView(view, lp(MATCH).apply { bottomMargin = ctx.px(46) })
        val row = Row(name, items, view, scroller, cards)
        row.k = (rowK[name] ?: 0).coerceIn(0, (items.size - 1).coerceAtLeast(0))
        rows += row
        scroller.post { scroller.scrollTo(row.k * pitch, 0) }
    }

    private fun card(g: Game, r: Int, i: Int): View {
        val ctx = context
        val inner = FrameLayout(ctx).apply {
            background = rounded(ctx.color(R.color.surface), ctx.pxf(16))
            clipToOutline = true
        }
        val tintV = View(ctx).apply { background = teamTint(g) }
        val img = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val cardPair = LinearLayout(ctx).apply { gravity = Gravity.CENTER; visibility = GONE }
        inner.addView(tintV, LayoutParams(MATCH, MATCH))
        inner.addView(img, LayoutParams(MATCH, MATCH))
        inner.addView(cardPair, LayoutParams(MATCH, ctx.px(160)))
        img.loadPath(ctx, Assets.matchup(g.away, g.home)) { fillPair(cardPair, g, ctx.px(72), Type.BODY) }
        // Bottom scrim: flat from y=140 down, fading in above it.
        inner.addView(View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, ctx.color(R.color.scrim)))
        }, LayoutParams(MATCH, ctx.px(60)).apply { topMargin = ctx.px(80) })
        inner.addView(View(ctx).apply { setBackgroundColor(ctx.color(R.color.scrim)) }, LayoutParams(MATCH, ctx.px(94), Gravity.BOTTOM))
        inner.addView(ctx.badge(g.live), LayoutParams(WRAP, WRAP).apply { leftMargin = ctx.px(16); topMargin = ctx.px(16) })
        inner.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(ctx.text(g.title, Type.MATCHUP).oneLine())
            addView(ctx.text(g.start?.let { fmtDayTime(it) } ?: "Now", Type.BODY_S, R.color.text_dim).oneLine(), lp().apply { topMargin = ctx.px(4) })
        }, LayoutParams(MATCH, WRAP, Gravity.BOTTOM or Gravity.START).apply { leftMargin = ctx.px(16); rightMargin = ctx.px(16); bottomMargin = ctx.px(16) })

        val card = FrameLayout(ctx).apply {
            tag = g
            isFocusable = true
            isClickable = true
            setPadding(ctx.px(RING_OUT), ctx.px(RING_OUT), ctx.px(RING_OUT), ctx.px(RING_OUT))
            foreground = ctx.focusRing(16)
            contentDescription = "${g.title}, ${if (g.live) "live" else "soon"}${g.start?.let { ", " + fmtDayTime(it) } ?: ""}"
            addView(inner, LayoutParams(MATCH, MATCH))
            setOnClickListener { host.play(Account.pickFeed(g)) }
        }
        card.tileFocus { f -> if (f) onCardFocus(r, g) }
        card.setOnKeyListener { v, code, e ->
            if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            val row = rows.getOrNull(r) ?: return@setOnKeyListener false
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { if (i == 0) host.openRail(v) else focusCard(r, i - 1); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { if (i + 1 < row.cards.size) focusCard(r, i + 1); true }
                KeyEvent.KEYCODE_DPAD_UP -> { if (r == 0) focusHero() else focusCard(r - 1, rows[r - 1].k + (i - row.k)); true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { if (r + 1 < rows.size) focusCard(r + 1, rows[r + 1].k + (i - row.k)); true }
                else -> false
            }
        }
        return card
    }

    /** Focuses card [i] of row [r] (clamped), scrolling the row by whole pitches so it fits. */
    private fun focusCard(r: Int, i: Int) {
        val row = rows.getOrNull(r) ?: return
        if (row.cards.isEmpty()) return
        val idx = i.coerceIn(0, row.cards.size - 1)
        // Card i's right edge at x = 152 + (i − k)·448 + 416 must stay ≤ 1800, its left edge ≥ 152.
        val k = row.k.coerceAtLeast(idx - MAX_SLOT).coerceAtMost(idx).coerceAtLeast(0)
        if (k != row.k) { row.k = k; row.scroller.smoothScrollTo(k * pitch, 0) }
        row.cards[idx].requestFocus()
    }

    private fun onCardFocus(r: Int, g: Game) {
        setCompact(true)
        setShown(g)
        val row = rows.getOrNull(r) ?: return
        // After layout (a refresh may have just rebuilt the rows).
        row.view.post { if (compact) page.smoothScrollTo(0, (row.view.top - context.px(ROW_TOP_COMPACT)).coerceAtLeast(0)) }
        rows.forEachIndexed { j, other -> other.view.animate().alpha(if (j < r) 0f else 1f).setDuration(150).start() }
    }

    private fun setCompact(c: Boolean) {
        if (c == compact) return
        compact = c
        actions.visibility = if (c) INVISIBLE else VISIBLE
        hero.animate().translationY(if (c) -context.pxf(190) else 0f).setDuration(200).start()
        if (!c) rows.forEach { it.view.animate().alpha(1f).setDuration(150).start() }
        shown?.let { overline.text = overlineFor(it) }
        applyDesc()
    }

    /** The description shows in the hero only (not as the rows backdrop); the text moves up 120 px to fit 3 lines above the buttons. */
    private fun applyDesc() {
        val on = !compact && desc.text.isNotEmpty()
        desc.visibility = if (on) VISIBLE else GONE
        val p = heroText.layoutParams as FrameLayout.LayoutParams
        val top = context.px(if (on) TEXT_TOP - 120 else TEXT_TOP)
        if (p.topMargin != top) { p.topMargin = top; heroText.layoutParams = p }
    }

    // ---- Hero content

    private fun setShown(g: Game) {
        if (g == shown) { overline.text = overlineFor(g); return }
        shown = g
        val ctx = context
        tint.background = teamTint(g)
        pair.visibility = GONE
        val matchup = Assets.matchup(g.away, g.home)
        if (matchup != null) {
            art.visibility = VISIBLE
            art.loadPath(ctx, matchup) { art.visibility = INVISIBLE; fillPair(pair, g, ctx.px(200), Type.TITLE3) }
        } else {
            art.dispose(); art.setImageDrawable(null); art.visibility = INVISIBLE
            fillPair(pair, g, ctx.px(200), Type.TITLE3)
        }
        val live = g.live
        badgeView.text = if (live) "Live" else "Soon"
        badgeView.setTextColor(ctx.color(if (live) R.color.on_live else R.color.on_soon))
        badgeView.background = rounded(ctx.color(if (live) R.color.live else R.color.soon), ctx.pxf(8))
        overline.text = overlineFor(g)
        title.text = heroTitle(g)
        val pv = g.preview
        meta.text = if (pv != null) Previews.line1(pv) else metaLine(g)
        desc.text = pv?.let { Previews.body(it) }.orEmpty()
        applyDesc()
    }

    private fun overlineFor(g: Game) = when {
        compact -> "NHL"
        g.live -> "NHL · Featured"
        else -> "Starting soon"
    }

    private fun heroTitle(g: Game): String {
        val a = Assets.teamName(g.away)
        val h = Assets.teamName(g.home)
        return if (a != null && h != null) "$a at $h" else g.title
    }

    private fun metaLine(g: Game): String {
        val n = g.feeds.size
        val count = "$n ${if (n == 1) "broadcast" else "broadcasts"}"
        val first = if (g.live) {
            g.desc?.trim()?.lineSequence()?.firstOrNull()?.ifBlank { null } ?: g.start?.let { "Started at ${fmtTime(it)}" }
        } else g.start?.let { "Starts at ${fmtTime(it)}" }
        return listOfNotNull(first, count).joinToString(" · ")
    }

    /** Art fallback: the two team logos with "vs", or nothing (team colours stay behind). */
    private fun fillPair(into: LinearLayout, g: Game, logo: Int, type: Type) {
        into.removeAllViews()
        if (!Assets.isTeam(g.away) || !Assets.isTeam(g.home)) { into.visibility = GONE; return }
        val ctx = context
        into.visibility = VISIBLE
        into.addView(ImageView(ctx).apply { loadPath(ctx, Assets.teamLogo(g.away)) }, lp(logo, logo))
        into.addView(ctx.text("vs", type, R.color.text_faint), lp().apply { setMargins(ctx.px(24), 0, ctx.px(24), 0) })
        into.addView(ImageView(ctx).apply { loadPath(ctx, Assets.teamLogo(g.home)) }, lp(logo, logo))
    }

    /** Last fallback: the teams' colours, dimmed, under the art. */
    private fun teamTint(g: Game): GradientDrawable {
        val bg = context.color(R.color.surface)
        val a = Assets.teamColor(g.away)?.let { ColorUtils.blendARGB(bg, it, 0.35f) } ?: bg
        val h = Assets.teamColor(g.home)?.let { ColorUtils.blendARGB(bg, it, 0.35f) } ?: bg
        return GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(a, h))
    }

    /** Header text of each rendered row (for tests). */
    val rowNames: List<String> get() = rows.map { it.name }

    companion object {
        private const val TEXT_TOP = 232         // hero badge/title/meta column (112 with a description)
        private const val ROW_TOP = 762          // first row header in the full hero layout
        private const val ROW_TOP_COMPACT = 284  // focused row header under the 420 px backdrop
        private const val MAX_SLOT = 2           // cards 0..2 of the viewport fit inside x ≤ 1800
    }
}
