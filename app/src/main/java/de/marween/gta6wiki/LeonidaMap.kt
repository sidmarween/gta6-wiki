package de.marween.gta6wiki

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

/**
 * Eigene, schematische Übersichtskarte von Leonida (keine Spielgrafik).
 * Lage der Regionen grob nach den bekannten Infos; antippen öffnet den Eintrag.
 */
class LeonidaMap(ctx: Context, private val onRegion: (String) -> Unit) : View(ctx) {

    private class Area(
        val entryId: String,
        val name: String,
        val color: Int,
        val points: List<Pair<Float, Float>>,
        val label: Pair<Float, Float>
    ) {
        val path = Path()
        val region = Region()
    }

    // Koordinaten in einem 100 x 130 Raster
    private val areas = listOf(
        Area("r_kalaga", "Mount Kalaga", Color.parseColor("#2F6B4A"),
            listOf(12f to 6f, 50f to 3f, 88f to 7f, 92f to 30f, 8f to 30f), 50f to 17f),
        Area("r_gellhorn", "Port Gellhorn", Color.parseColor("#6B4A8E"),
            listOf(8f to 30f, 36f to 30f, 34f to 60f, 16f to 62f, 4f to 46f), 20f to 45f),
        Area("r_ambrosia", "Ambrosia", Color.parseColor("#8E6B2F"),
            listOf(36f to 30f, 92f to 30f, 86f to 58f, 34f to 60f), 62f to 53f),
        Area("r_grass", "Grassrivers", Color.parseColor("#3E7A5C"),
            listOf(16f to 62f, 55f to 60f, 55f to 96f, 32f to 99f, 20f to 82f), 37f to 79f),
        Area("r_vc", "Vice City", Color.parseColor("#B0306E"),
            listOf(55f to 60f, 86f to 58f, 83f to 93f, 55f to 96f), 70f to 77f),
    )

    // Inselkette der Keys
    private val keys = listOf(66f to 104f, 59f to 109f, 52f to 113f, 45f to 116f, 38f to 119f, 31f to 121f, 24f to 122f)
    private val keysHit = Region()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#120A1F")
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setShadowLayer(4f, 0f, 1f, Color.BLACK)
    }
    private var scale = 1f
    private var pressed: String? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = View.MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (w * 1.3f).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scale = w / 100f
        val clip = Region(0, 0, w, h)
        for (a in areas) {
            a.path.reset()
            a.points.forEachIndexed { i, (x, y) ->
                if (i == 0) a.path.moveTo(x * scale, y * scale) else a.path.lineTo(x * scale, y * scale)
            }
            a.path.close()
            a.region.setPath(a.path, clip)
        }
        keysHit.set((18 * scale).toInt(), (98 * scale).toInt(), (74 * scale).toInt(), (128 * scale).toInt())
        stroke.strokeWidth = 0.8f * scale
        text.textSize = 4.2f * scale
    }

    override fun onDraw(canvas: Canvas) {
        // Meer
        canvas.drawColor(Color.parseColor("#123A4A"))
        fill.color = Color.parseColor("#174A5C")
        for (i in 0 until 14) {
            canvas.drawRect(0f, i * 10f * scale, width.toFloat(), (i * 10f + 0.6f) * scale, fill)
        }

        for (a in areas) {
            fill.color = if (pressed == a.entryId) lighten(a.color) else a.color
            canvas.drawPath(a.path, fill)
            canvas.drawPath(a.path, stroke)
        }

        // Lake Leonida
        fill.color = Color.parseColor("#2A8FA8")
        canvas.drawOval(RectF(52f * scale, 36f * scale, 72f * scale, 47f * scale), fill)
        text.textSize = 2.8f * scale
        canvas.drawText("Lake Leonida", 62f * scale, 42.5f * scale, text)

        // Keys
        fill.color = if (pressed == "r_keys") lighten(Color.parseColor("#C8A060")) else Color.parseColor("#C8A060")
        for ((x, y) in keys) canvas.drawOval(RectF((x - 3) * scale, (y - 1.6f) * scale, (x + 3) * scale, (y + 1.6f) * scale), fill)

        // Beschriftung
        text.textSize = 4.2f * scale
        for (a in areas) canvas.drawText(a.name, a.label.first * scale, a.label.second * scale, text)
        canvas.drawText("Leonida Keys", 46f * scale, 106f * scale, text)
        text.textSize = 3f * scale
        canvas.drawText("Key Lento", 31f * scale, 127f * scale, text)
        canvas.drawText("Golf", 8f * scale, 75f * scale, text)
        canvas.drawText("Atlantik", 94f * scale, 70f * scale, text)
    }

    private fun lighten(c: Int): Int = Color.rgb(
        (Color.red(c) + 50).coerceAtMost(255),
        (Color.green(c) + 50).coerceAtMost(255),
        (Color.blue(c) + 50).coerceAtMost(255)
    )

    private fun hit(x: Int, y: Int): String? {
        for (a in areas) if (a.region.contains(x, y)) return a.entryId
        if (keysHit.contains(x, y)) return "r_keys"
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val id = hit(e.x.toInt(), e.y.toInt())
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressed = id; invalidate(); return id != null }
            MotionEvent.ACTION_UP -> {
                val p = pressed
                pressed = null
                invalidate()
                if (p != null && p == id) { performClick(); onRegion(p) }
                return true
            }
            MotionEvent.ACTION_CANCEL -> { pressed = null; invalidate() }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
