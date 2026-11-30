package de.marween.gta6wiki

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.hypot

/**
 * Zeigt die vom Nutzer gewählte Karte: mit zwei Fingern zoomen, mit einem Finger verschieben,
 * Region antippen öffnet ihren Eintrag. Doppeltippen = Zoom zurücksetzen.
 */
class ZoomMapView(ctx: Context, private val bmp: Bitmap, private val onRegion: (String) -> Unit) : View(ctx) {

    /** Regionen auf der Nutzer-Karte (Anteil von Breite/Höhe) */
    private val spots = listOf(
        Triple("r_kalaga", 0.45f, 0.20f),
        Triple("r_gellhorn", 0.21f, 0.30f),
        Triple("r_ambrosia", 0.51f, 0.27f),
        Triple("r_vc", 0.75f, 0.49f),
        Triple("r_grass", 0.45f, 0.76f),
        Triple("r_keys", 0.42f, 0.89f),
        Triple("r_keys", 0.57f, 0.87f)
    )

    private val m = Matrix()
    private var base = 1f
    private var zoom = 1f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dens = ctx.resources.displayMetrics.density

    private val scaleDet = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val f = d.scaleFactor
            val nz = (zoom * f).coerceIn(1f, 8f)
            val rf = nz / zoom
            zoom = nz
            m.postScale(rf, rf, d.focusX, d.focusY)
            clamp(); invalidate()
            return true
        }
    })

    private val gestDet = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            m.postTranslate(-dx, -dy); clamp(); invalidate(); return true
        }
        override fun onDoubleTap(e: MotionEvent): Boolean { reset(); return true }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            val inv = Matrix(); m.invert(inv)
            val pt = floatArrayOf(e.x, e.y); inv.mapPoints(pt)
            val u = pt[0] / bmp.width; val v = pt[1] / bmp.height
            val hit = spots.minByOrNull { hypot(it.second - u, it.third - v) }
            if (hit != null && hypot(hit.second - u, hit.third - v) < 0.09f) {
                performClick(); onRegion(hit.first)
            }
            return true
        }
    })

    override fun onMeasure(w: Int, h: Int) {
        val width = View.MeasureSpec.getSize(w)
        setMeasuredDimension(width, (width * bmp.height.toFloat() / bmp.width).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = reset()

    private fun reset() {
        if (width == 0) return
        base = width.toFloat() / bmp.width
        zoom = 1f
        m.reset(); m.postScale(base, base)
        invalidate()
    }

    /** Karte nicht aus dem Bild schieben */
    private fun clamp() {
        val v = FloatArray(9); m.getValues(v)
        val s = v[Matrix.MSCALE_X]
        val iw = bmp.width * s; val ih = bmp.height * s
        var tx = v[Matrix.MTRANS_X]; var ty = v[Matrix.MTRANS_Y]
        tx = tx.coerceIn(width - iw, 0f); ty = ty.coerceIn(height - ih, 0f)
        v[Matrix.MTRANS_X] = tx; v[Matrix.MTRANS_Y] = ty
        m.setValues(v)
    }

    override fun onDraw(c: Canvas) {
        c.drawBitmap(bmp, m, paint)
        // Markierungen der antippbaren Regionen
        val pt = FloatArray(2)
        for ((_, u, v) in spots) {
            pt[0] = u * bmp.width; pt[1] = v * bmp.height
            m.mapPoints(pt)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(200, 255, 63, 164)
            c.drawCircle(pt[0], pt[1] - 14 * dens, 5 * dens, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * dens
            paint.color = Color.WHITE
            c.drawCircle(pt[0], pt[1] - 14 * dens, 5 * dens, paint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        // Die Seite soll nicht scrollen, während man auf der Karte wischt
        if (e.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        scaleDet.onTouchEvent(e)
        if (!scaleDet.isInProgress) gestDet.onTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL)
            parent?.requestDisallowInterceptTouchEvent(false)
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
