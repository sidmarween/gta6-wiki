package de.marween.gta6wiki

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * Eigene, neutrale Controller-Zeichnung mit Beschriftung jeder Taste.
 * Links/rechts stehen die Aktionen, Linien zeigen auf die Taste.
 */
class ControllerView(ctx: Context, private val onSelect: (Key) -> Unit) : View(ctx) {

    var xbox = false
        set(v) { field = v; requestLayout(); invalidate() }
    var actions: Map<Key, String> = emptyMap()
        set(v) { field = v; requestLayout(); invalidate() }
    var selected: Key? = null
        set(v) { field = v; invalidate() }

    /** Eigenes Controller-Bild (PS5-Zeichnung des Nutzers), nur im PS5-Modus genutzt */
    var image: android.graphics.Bitmap? = null
        set(v) { field = v; requestLayout(); invalidate() }

    private val useImage get() = image != null && !xbox

    /** Tastenpositionen auf der Nutzer-Grafik (Anteil von Breite/Höhe, Bild 735 x 517) */
    private val imgPos = mapOf(
        Key.L2 to (0.205f to 0.065f), Key.L1 to (0.250f to 0.105f),
        Key.R2 to (0.795f to 0.065f), Key.R1 to (0.750f to 0.105f),
        Key.UP to (0.225f to 0.230f), Key.DOWN to (0.225f to 0.385f),
        Key.LEFT to (0.172f to 0.307f), Key.RIGHT to (0.278f to 0.307f),
        Key.TRI to (0.768f to 0.210f), Key.CRO to (0.768f to 0.400f),
        Key.SQ to (0.705f to 0.305f), Key.CIR to (0.830f to 0.305f),
        Key.LS to (0.357f to 0.485f), Key.RS to (0.633f to 0.485f),
        Key.TOUCH to (0.500f to 0.210f), Key.MENU to (0.700f to 0.175f)
    )

    private val dens = ctx.resources.displayMetrics.density
    private val sp = ctx.resources.displayMetrics.scaledDensity
    private fun d(v: Float) = v * dens

    private val leftKeys = listOf(Key.L2, Key.L1, Key.UP, Key.LEFT, Key.RIGHT, Key.DOWN, Key.LS)
    private val rightKeys = listOf(Key.R2, Key.R1, Key.TRI, Key.SQ, Key.CIR, Key.CRO, Key.RS)
    private val bottomKeys = listOf(Key.TOUCH, Key.MENU)

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val actPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private class Label(val key: Key, val rect: RectF, val name: StaticLayout, val act: StaticLayout, val anchorX: Float, val anchorY: Float)

    private val labels = ArrayList<Label>()
    private val btnPos = HashMap<Key, Pair<Float, Float>>()
    private var body = RectF()

    // Farben
    private val bodyCol = Color.parseColor("#2B2140")
    private val bodyEdge = Color.parseColor("#4A3A6A")
    private val pink = Color.parseColor("#FF3FA4")
    private val dim = Color.parseColor("#7A6A95")
    private val textCol = Color.parseColor("#F5ECFF")
    private val faceCol = mapOf(
        Key.TRI to Color.parseColor("#3FE0A0"),
        Key.CIR to Color.parseColor("#FF5A5A"),
        Key.SQ to Color.parseColor("#E07AFF"),
        Key.CRO to Color.parseColor("#5AA8FF")
    )
    private val xboxFace = mapOf(
        Key.TRI to Color.parseColor("#F2C230"),
        Key.CIR to Color.parseColor("#E8473F"),
        Key.SQ to Color.parseColor("#3A8DE0"),
        Key.CRO to Color.parseColor("#5CB84A")
    )

    private fun layout(text: String, paint: TextPaint, w: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, w.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .build()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = View.MeasureSpec.getSize(widthMeasureSpec)
        build(w)
        val bottom = labels.maxOfOrNull { it.rect.bottom } ?: 0f
        setMeasuredDimension(w, (bottom + d(8f)).toInt())
    }

    /** Berechnet Controller-Lage und Beschriftungen für die Breite w */
    private fun build(w: Int) {
        labels.clear()
        btnPos.clear()
        if (w <= 0) return
        namePaint.textSize = 11f * sp
        actPaint.textSize = 10.5f * sp
        val colW = (w * 0.27f).toInt()
        val gap = d(6f)

        // Spalten-Beschriftungen vorbereiten (Höhe messen)
        fun mk(k: Key, x: Float, width: Int): Pair<StaticLayout, StaticLayout> {
            val act = actions[k]
            return Pair(
                layout(Controls.keyName(k, xbox), namePaint, width),
                layout(if (act.isNullOrBlank()) "–" else act, actPaint, width)
            )
        }
        val leftL = leftKeys.map { mk(it, 0f, colW) }
        val rightL = rightKeys.map { mk(it, 0f, colW) }
        val colH = { ls: List<Pair<StaticLayout, StaticLayout>> ->
            ls.sumOf { (it.first.height + it.second.height).toDouble() }.toFloat() + gap * (ls.size - 1)
        }
        val colHeight = maxOf(colH(leftL), colH(rightL))

        // Controller in der Mitte, vertikal mittig zur Spalte
        val img = image
        val bx0 = if (useImage) w * 0.27f else w * 0.29f
        val bw = if (useImage) w * 0.46f else w * 0.42f
        val bh = if (useImage && img != null) bw * img.height / img.width else bw * 0.66f
        val by0 = (colHeight * 0.42f - bh * 0.25f).coerceAtLeast(d(40f))
        body = RectF(bx0, by0, bx0 + bw, by0 + bh)

        fun at(u: Float, v: Float) = Pair(bx0 + u * bw, by0 + v * bh)
        btnPos[Key.L2] = at(0.2f, -0.20f)
        btnPos[Key.L1] = at(0.2f, -0.07f)
        btnPos[Key.R2] = at(0.8f, -0.20f)
        btnPos[Key.R1] = at(0.8f, -0.07f)
        val dpad = if (xbox) at(0.33f, 0.66f) else at(0.22f, 0.36f)
        val lstick = if (xbox) at(0.2f, 0.36f) else at(0.35f, 0.70f)
        val r = bw * 0.075f
        btnPos[Key.UP] = Pair(dpad.first, dpad.second - r)
        btnPos[Key.DOWN] = Pair(dpad.first, dpad.second + r)
        btnPos[Key.LEFT] = Pair(dpad.first - r, dpad.second)
        btnPos[Key.RIGHT] = Pair(dpad.first + r, dpad.second)
        btnPos[Key.LS] = lstick
        val face = at(0.79f, 0.36f)
        btnPos[Key.TRI] = Pair(face.first, face.second - r)
        btnPos[Key.CRO] = Pair(face.first, face.second + r)
        btnPos[Key.SQ] = Pair(face.first - r, face.second)
        btnPos[Key.CIR] = Pair(face.first + r, face.second)
        btnPos[Key.RS] = at(0.65f, 0.70f)
        btnPos[Key.TOUCH] = at(0.40f, 0.20f)
        btnPos[Key.MENU] = at(0.60f, 0.20f)
        if (useImage) {
            for ((k, uv) in imgPos) btnPos[k] = Pair(bx0 + uv.first * bw, by0 + uv.second * bh)
        }

        // Spalten anordnen
        fun place(keys: List<Key>, ls: List<Pair<StaticLayout, StaticLayout>>, x: Float, left: Boolean) {
            var y = d(4f)
            keys.forEachIndexed { i, k ->
                val (n, a) = ls[i]
                val h = (n.height + a.height).toFloat()
                val rect = RectF(x, y, x + colW, y + h)
                val ax = if (left) rect.right else rect.left
                labels.add(Label(k, rect, n, a, ax, y + n.height / 2f))
                y += h + gap
            }
        }
        place(leftKeys, leftL, d(2f), true)
        place(rightKeys, rightL, w - colW - d(2f), false)

        // Unten: Touchpad/Ansicht und Menü
        val bw2 = ((w - d(16f)) / 2f).toInt()
        val bottomTop = maxOf(colHeight + d(14f), body.bottom + bh * 0.35f + d(14f))
        bottomKeys.forEachIndexed { i, k ->
            val (n, a) = mk(k, 0f, bw2)
            val x = d(4f) + i * (bw2 + d(8f))
            val rect = RectF(x, bottomTop, x + bw2, bottomTop + n.height + a.height)
            labels.add(Label(k, rect, n, a, x + bw2 / 2f, bottomTop))
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = build(w)

    override fun onDraw(c: Canvas) {
        if (labels.isEmpty()) build(width)
        val img = image
        if (useImage && img != null) {
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            c.drawRoundRect(body, d(10f), d(10f), p)
            c.drawBitmap(img, null, body, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawBody(c)
        }

        // Linien
        p.style = Paint.Style.STROKE
        for (l in labels) {
            val b = btnPos[l.key] ?: continue
            val used = !actions[l.key].isNullOrBlank()
            val sel = selected == l.key
            p.color = when { sel -> pink; used -> Color.argb(150, 200, 180, 230); else -> Color.argb(50, 200, 180, 230) }
            p.strokeWidth = if (sel) d(2f) else d(1f)
            val path = Path()
            if (l.key in bottomKeys) {
                path.moveTo(l.anchorX, l.anchorY)
                path.lineTo(l.anchorX, l.anchorY - d(10f))
                path.lineTo(b.first, b.second)
            } else {
                path.moveTo(l.anchorX, l.anchorY)
                val elbow = if (l.anchorX < b.first) l.anchorX + d(6f) else l.anchorX - d(6f)
                path.lineTo(elbow, l.anchorY)
                path.lineTo(b.first, b.second)
            }
            c.drawPath(path, p)
            p.style = Paint.Style.FILL
            c.drawCircle(b.first, b.second, if (sel) d(3.5f) else d(2f), p)
            p.style = Paint.Style.STROKE
        }

        if (useImage) {
            // Markierung direkt auf der Zeichnung
            selected?.let { k ->
                btnPos[k]?.let { (x, y) ->
                    p.style = Paint.Style.FILL
                    p.color = Color.argb(90, 255, 63, 164)
                    c.drawCircle(x, y, body.width() * 0.055f, p)
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = d(2.5f)
                    p.color = pink
                    c.drawCircle(x, y, body.width() * 0.055f, p)
                }
            }
        } else {
            drawButtons(c)
        }

        // Beschriftungen
        for (l in labels) {
            val used = !actions[l.key].isNullOrBlank()
            val sel = selected == l.key
            if (sel) {
                p.style = Paint.Style.FILL
                p.color = Color.argb(60, 255, 63, 164)
                c.drawRoundRect(RectF(l.rect.left - d(3f), l.rect.top - d(2f), l.rect.right + d(3f), l.rect.bottom + d(2f)), d(6f), d(6f), p)
            }
            namePaint.color = if (sel) pink else if (used) Color.parseColor("#FF9A3C") else dim
            actPaint.color = if (used) textCol else dim
            c.save(); c.translate(l.rect.left, l.rect.top); l.name.draw(c); c.restore()
            c.save(); c.translate(l.rect.left, l.rect.top + l.name.height); l.act.draw(c); c.restore()
        }
    }

    private fun drawBody(c: Canvas) {
        val b = body
        val bw = b.width(); val bh = b.height()
        // Schultertasten
        p.style = Paint.Style.FILL
        fun shoulder(cx: Float, cy: Float, k: Key, h: Float) {
            p.color = if (selected == k) pink else if (actions[k].isNullOrBlank()) Color.parseColor("#3A2F52") else Color.parseColor("#55457A")
            c.drawRoundRect(RectF(cx - bw * 0.13f, cy - h / 2, cx + bw * 0.13f, cy + h / 2), d(6f), d(6f), p)
            glyphPaint.color = Color.WHITE
            glyphPaint.textSize = bh * 0.09f
            c.drawText(Controls.glyph(k, xbox), cx, cy + glyphPaint.textSize * 0.35f, glyphPaint)
        }
        val l2 = btnPos[Key.L2]!!; val l1 = btnPos[Key.L1]!!
        val r2 = btnPos[Key.R2]!!; val r1 = btnPos[Key.R1]!!
        shoulder(l2.first, l2.second, Key.L2, bh * 0.13f)
        shoulder(r2.first, r2.second, Key.R2, bh * 0.13f)
        shoulder(l1.first, l1.second, Key.L1, bh * 0.10f)
        shoulder(r1.first, r1.second, Key.R1, bh * 0.10f)

        // Gehäuse: Mittelteil + zwei Griffe (eigene, neutrale Form)
        val path = Path()
        path.addRoundRect(RectF(b.left, b.top, b.right, b.top + bh * 0.78f), bh * 0.28f, bh * 0.28f, Path.Direction.CW)
        path.addOval(RectF(b.left - bw * 0.02f, b.top + bh * 0.35f, b.left + bw * 0.34f, b.top + bh * 1.28f), Path.Direction.CW)
        path.addOval(RectF(b.right - bw * 0.34f, b.top + bh * 0.35f, b.right + bw * 0.02f, b.top + bh * 1.28f), Path.Direction.CW)
        p.color = bodyCol
        c.drawPath(path, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = d(1.5f)
        p.color = bodyEdge
        c.drawPath(path, p)
        p.style = Paint.Style.FILL
    }

    private fun drawButtons(c: Canvas) {
        val bw = body.width(); val bh = body.height()
        val r = bw * 0.045f
        p.style = Paint.Style.FILL
        fun col(k: Key, base: Int) = if (selected == k) pink else if (actions[k].isNullOrBlank()) Color.parseColor("#3A2F52") else base

        // Steuerkreuz
        val up = btnPos[Key.UP]!!; val dn = btnPos[Key.DOWN]!!
        val cx = up.first; val cy = (up.second + dn.second) / 2
        val arm = bw * 0.075f; val t = bw * 0.035f
        p.color = Color.parseColor("#1A1328")
        c.drawRoundRect(RectF(cx - t, cy - arm - t, cx + t, cy + arm + t), d(3f), d(3f), p)
        c.drawRoundRect(RectF(cx - arm - t, cy - t, cx + arm + t, cy + t), d(3f), d(3f), p)
        glyphPaint.textSize = bh * 0.08f
        for (k in listOf(Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT)) {
            val pos = btnPos[k]!!
            p.color = col(k, Color.parseColor("#6A5A90"))
            c.drawCircle(pos.first, pos.second, t * 0.85f, p)
            glyphPaint.color = Color.WHITE
            c.drawText(Controls.glyph(k, xbox), pos.first, pos.second + glyphPaint.textSize * 0.35f, glyphPaint)
        }

        // Tasten rechts
        val colors = if (xbox) xboxFace else faceCol
        glyphPaint.textSize = bh * 0.11f
        for (k in listOf(Key.TRI, Key.CIR, Key.SQ, Key.CRO)) {
            val pos = btnPos[k]!!
            p.color = Color.parseColor("#1A1328")
            c.drawCircle(pos.first, pos.second, r * 1.1f, p)
            p.color = col(k, Color.parseColor("#3E3058"))
            c.drawCircle(pos.first, pos.second, r, p)
            glyphPaint.color = if (selected == k) Color.WHITE else colors[k]!!
            c.drawText(Controls.glyph(k, xbox), pos.first, pos.second + glyphPaint.textSize * 0.36f, glyphPaint)
        }

        // Sticks
        for (k in listOf(Key.LS, Key.RS)) {
            val pos = btnPos[k]!!
            p.color = Color.parseColor("#1A1328")
            c.drawCircle(pos.first, pos.second, r * 1.7f, p)
            p.color = col(k, Color.parseColor("#55457A"))
            c.drawCircle(pos.first, pos.second, r * 1.3f, p)
            glyphPaint.color = Color.WHITE
            glyphPaint.textSize = bh * 0.09f
            c.drawText(Controls.glyph(k, xbox), pos.first, pos.second + glyphPaint.textSize * 0.35f, glyphPaint)
        }

        // Touchpad/Ansicht + Menü
        for (k in listOf(Key.TOUCH, Key.MENU)) {
            val pos = btnPos[k]!!
            p.color = col(k, Color.parseColor("#55457A"))
            val hw = if (k == Key.TOUCH && !xbox) bw * 0.09f else bw * 0.035f
            c.drawRoundRect(RectF(pos.first - hw, pos.second - bh * 0.05f, pos.first + hw, pos.second + bh * 0.05f), d(4f), d(4f), p)
            glyphPaint.color = Color.WHITE
            glyphPaint.textSize = bh * 0.07f
            c.drawText(Controls.glyph(k, xbox), pos.first, pos.second + glyphPaint.textSize * 0.35f, glyphPaint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        var hit: Key? = labels.firstOrNull { it.rect.contains(e.x, e.y) }?.key
        if (hit == null) {
            var best = d(26f)
            for ((k, pos) in btnPos) {
                val dist = hypot(e.x - pos.first, e.y - pos.second)
                if (dist < best) { best = dist; hit = k }
            }
        }
        if (hit != null) {
            selected = hit
            performClick()
            onSelect(hit)
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
