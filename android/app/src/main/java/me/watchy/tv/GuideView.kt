package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

private const val SLOT = 30 * 60_000L
private const val SPAN = 6 * SLOT // 3 hours on screen

/** Lays children out along a time axis; each child's tag is a LongArray(start, end). Draws the "now" line. */
private class TimeRow(ctx: Context, var from: Long, var drawNow: Boolean = true) : ViewGroup(ctx) {
    private val gap = ctx.px(8)
    private val nowPaint = Paint().apply { color = ctx.color(R.color.accent); strokeWidth = ctx.pxf(3) }
    init { setWillNotDraw(false); clipChildren = false }

    private fun x(t: Long) = ((t - from).coerceIn(0, SPAN).toDouble() / SPAN * width).toInt()

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        val height = MeasureSpec.getSize(h)
        for (i in 0 until childCount) {
            val c = getChildAt(i); val t = c.tag as LongArray
            val cw = (((t[1].coerceAtMost(from + SPAN) - t[0].coerceAtLeast(from)).toDouble() / SPAN) * width).toInt() - gap
            c.measure(MeasureSpec.makeMeasureSpec(cw.coerceAtLeast(0), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val c = getChildAt(i); val left = x((c.tag as LongArray)[0])
            c.layout(left, 0, left + c.measuredWidth, c.measuredHeight)
        }
    }

    // Drawn before the children: the now-line sits behind the cells (shows in the gaps only).
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.currentTimeMillis()
        if (drawNow && now in from..from + SPAN) { val nx = x(now).toFloat(); canvas.drawLine(nx, 0f, nx, height.toFloat(), nowPaint) }
    }
}

/**
 * TV-guide grid: one row per stream, programmes laid out on a shared time axis.
 * Ice restyle: content from x=152 (the rail is the activity's), clock is the activity's.
 */
@SuppressLint("ViewConstructor")
class GuideView(ctx: Context, private val onPlay: (Channel) -> Unit) : LinearLayout(ctx) {
    private val labelW = ctx.px(560)
    private val rowH = ctx.px(128)
    private var from = 0L
    private var boundHour24: Boolean? = null
    private var rows: List<Pair<Channel, List<Programme>>> = emptyList()

    private val dTitle = ctx.text("", Type.TITLE2).oneLine()
    private val dMeta = ctx.text("", Type.BODY, R.color.text_dim).multiline(2)
    private val header = TimeRow(ctx, 0, drawNow = false)
    private val status = FrameLayout(ctx)
    private val list = RecyclerView(ctx).apply {
        layoutManager = LinearLayoutManager(ctx)
        itemAnimator = null
        clipToPadding = false
        setPadding(0, 0, 0, ctx.px(80))
    }

    init {
        orientation = VERTICAL
        setPadding(ctx.px(56), ctx.px(56), ctx.px(96), 0)
        addView(LinearLayout(ctx).apply {
            orientation = VERTICAL
            minimumHeight = ctx.px(184)
            addView(dTitle, lp(MATCH).apply { marginEnd = ctx.px(240) }) // room for the clock
            addView(dMeta, lp(MATCH).apply { topMargin = ctx.px(16) })
        }, lp(MATCH).apply { bottomMargin = ctx.px(24) })
        addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ctx.text("Channel", Type.OVERLINE, R.color.text_faint), lp(labelW))
            addView(header, lp(0, ctx.px(48)).apply { weight = 1f })
        }, lp(MATCH))
        addView(View(ctx).apply { setBackgroundColor(ctx.color(R.color.stroke)) }, lp(MATCH, ctx.px(2)).apply { bottomMargin = ctx.px(12) })
        addView(FrameLayout(ctx).apply {
            addView(list, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(status, FrameLayout.LayoutParams(MATCH, MATCH))
        }, lp(MATCH, 0).apply { weight = 1f })
        list.adapter = Adapter()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun bind(channels: List<Channel>?, guide: Guide?) {
        val now = System.currentTimeMillis()
        val newFrom = now - now % SLOT
        val byCh = guide?.programmes.orEmpty().groupBy { it.c }
        val newRows = Games.build(channels.orEmpty(), guide).flatMap { g -> g.feeds.map { c ->
            c to byCh[c.id].orEmpty().filter { it.e > newFrom && it.s < newFrom + SPAN }.sortedBy { it.s }.let(::dedupe)
        } }
        val hour24 = Account.prefs.hour24
        if (channels != null && newFrom == from && newRows == rows && header.childCount > 0 && hour24 == boundHour24) { list.invalidate(); return }
        boundHour24 = hour24
        from = newFrom
        header.from = from
        header.removeAllViews()
        for (i in 0 until 6) {
            val s = from + i * SLOT
            header.addView(context.text(fmtTime(s), Type.CAPTION, R.color.text_dim).apply { tag = longArrayOf(s, s + SLOT); gravity = Gravity.CENTER_VERTICAL })
        }
        status.removeAllViews()
        if (channels == null) {
            status.addView(ProgressBar(context), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        } else if (channels.isEmpty()) {
            status.addView(context.text("Nothing on right now", Type.TITLE3, R.color.text_dim), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        }
        rows = newRows
        list.adapter!!.notifyDataSetChanged()
        if (rows.isEmpty()) { dTitle.text = ""; dMeta.text = "" }
        else rows.first().let { (c, ps) -> detail(c, ps.firstOrNull()) }
    }

    /** Focuses the first programme cell, once the list has laid out its rows. */
    fun focusDefault() {
        list.post { if (list.childCount > 0) list.getChildAt(0).requestFocus() }
    }

    // A "(starting soon)" placeholder overlapping the real programme is dropped.
    private fun dedupe(ps: List<Programme>): List<Programme> {
        val out = mutableListOf<Programme>()
        for (p in ps) {
            val last = out.lastOrNull()
            if (last != null && p.s < last.e) {
                if (last.soon && !p.soon) { out[out.size - 1] = p.copy(s = maxOf(p.s, last.s)) }
                continue
            }
            out += p
        }
        return out
    }

    private fun detail(c: Channel, p: Programme?) {
        dTitle.text = p?.let { Games.title(it) } ?: c.game
        dMeta.text = buildString {
            append(feedLabel(c))
            if (p != null) {
                append("  ·  ${Games.title(p)}, ${fmtTime(p.s)} – ${fmtTime(p.e)}")
                if (!p.d.isNullOrBlank()) append("\n${p.d}")
            }
        }
    }

    private inner class Holder(val root: LinearLayout, val icon: FrameLayout, val game: TextView, val prov: TextView, val tags: StreamTagsView, val row: TimeRow) : RecyclerView.ViewHolder(root)

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = rows.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val ctx = parent.context
            val icon = FrameLayout(ctx)
            val game = ctx.text("", Type.MATCHUP_S).oneLine()
            val prov = ctx.text("", Type.CAPTION, R.color.text_dim).oneLine()
            val tags = StreamTagsView(ctx)
            val row = TimeRow(ctx, from)
            val label = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, ctx.px(24), 0)
                addView(icon, lp(ctx.px(72), ctx.px(72)).apply { marginEnd = ctx.px(24) })
                addView(LinearLayout(ctx).apply {
                    orientation = VERTICAL
                    // Matchup with the stream tags at the top right, broadcaster under it.
                    addView(LinearLayout(ctx).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        addView(game, lp(0, WRAP).apply { weight = 1f })
                        addView(tags, lp().apply { marginStart = ctx.px(12) })
                    }, lp(MATCH))
                    addView(prov, lp(MATCH).apply { topMargin = ctx.px(6) })
                }, lp(0, WRAP).apply { weight = 1f })
            }
            val root = LinearLayout(ctx).apply {
                layoutParams = RecyclerView.LayoutParams(MATCH, rowH)
                setPadding(0, ctx.px(8), 0, ctx.px(8))
                addView(label, lp(labelW, MATCH))
                addView(row, lp(0, MATCH).apply { weight = 1f })
            }
            return Holder(root, icon, game, prov, tags, row)
        }

        override fun onBindViewHolder(h: Holder, pos: Int) {
            val (c, progs) = rows[pos]
            val ctx = h.root.context
            h.game.text = c.game
            h.prov.text = c.broadcaster
            h.tags.bind(c)
            h.icon.removeAllViews()
            h.icon.addView(ctx.avatar(c.broadcaster, ctx.px(72)), FrameLayout.LayoutParams(MATCH, MATCH))

            h.row.from = from
            h.row.removeAllViews()
            val blocks: List<Programme?> = progs.ifEmpty { listOf(null) }
            val now = System.currentTimeMillis()
            for (p in blocks) {
                val s = p?.s ?: from
                val e = p?.e ?: (from + SPAN)
                val cell = LinearLayout(ctx).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(ctx.px(24), 0, ctx.px(16), 0)
                    background = cellBg(ctx)
                    isActivated = p != null && now in p.s..p.e && !p.soon
                    isFocusable = true
                    tag = longArrayOf(s, e)
                    setOnClickListener { onPlay(c) }
                    setOnFocusChangeListener { _, f -> if (f) detail(c, p) }
                }
                val title = p?.let { Games.title(it) } ?: c.game
                cell.addView(ctx.text(title, Type.MATCHUP_S).oneLine().apply { duplicateParentStateIfFocused(ctx) })
                val meta = when {
                    p == null -> "Live stream"
                    p.soon -> "Starting soon"
                    now in p.s..p.e -> "Live · ${fmtTime(p.s)} – ${fmtTime(p.e)}"
                    else -> "${fmtTime(p.s)} – ${fmtTime(p.e)}"
                }
                cell.addView(ctx.text(meta, Type.CAPTION, R.color.text_dim).oneLine().apply { duplicateParentStateIfFocused(ctx) }, lp().apply { topMargin = ctx.px(6) })
                h.row.addView(cell)
            }
            h.row.requestLayout()
        }
    }
}

/** Detail line: "HOME FR · TVA Sports", or just the broadcaster when it has no tags. */
private fun feedLabel(c: Channel) = BroadcastPicker.roleLabel(c)?.let { "$it · ${c.broadcaster}" } ?: c.broadcaster

/** TV/Guide cell: Rest `surface`, Now `surface-hi` with an `accent-dim` edge, Focused `accent`. */
private fun cellBg(ctx: Context) = StateListDrawable().apply {
    val r = ctx.pxf(12)
    addState(intArrayOf(android.R.attr.state_focused), rounded(ctx.color(R.color.accent), r))
    addState(intArrayOf(android.R.attr.state_activated), rounded(ctx.color(R.color.surface_hi), r, ctx.px(2), ctx.color(R.color.accent_dim)))
    addState(intArrayOf(), rounded(ctx.color(R.color.surface), r))
}

/** `on-accent` text on the accent-filled focused cell. */
private fun TextView.duplicateParentStateIfFocused(ctx: Context) {
    isDuplicateParentStateEnabled = true
    val base = currentTextColor
    setTextColor(android.content.res.ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
        intArrayOf(ctx.color(R.color.on_accent), base),
    ))
}
