package com.studymate.app.util

import android.content.Context
import android.graphics.Matrix
import android.graphics.PointF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/** [AppCompatImageView] yang mendukung pinch-to-zoom, ketuk ganda untuk zoom, dan geser gambar saat diperbesar. */
class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val matriks = Matrix()
    private val nilaiMatriks = FloatArray(9)
    private var mode = NONE
    private val titikAwal = PointF()

    private var skalaMinimal = 1f
    private var skalaMaksimal = 5f

    private val detektorSkala: ScaleGestureDetector
    private val detektorKetuk: GestureDetector

    init {
        scaleType = ScaleType.MATRIX
        detektorSkala = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            /** Mengubah faktor pembesaran gambar sesuai gestur cubitan pengguna. */
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val faktorSkala = detector.scaleFactor
                matriks.getValues(nilaiMatriks)
                val skalaSaatIni = nilaiMatriks[Matrix.MSCALE_X]
                val targetSkala = (skalaSaatIni * faktorSkala).coerceIn(skalaMinimal, skalaMaksimal)
                val faktorDisesuaikan = targetSkala / skalaSaatIni
                matriks.postScale(faktorDisesuaikan, faktorDisesuaikan, detector.focusX, detector.focusY)
                sesuaikanBatas()
                imageMatrix = matriks
                return true
            }
        })

        detektorKetuk = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            /** Mengatur ulang atau memperbesar gambar 2x saat pengguna mengetuk dua kali. */
            override fun onDoubleTap(e: MotionEvent): Boolean {
                matriks.getValues(nilaiMatriks)
                val skalaSaatIni = nilaiMatriks[Matrix.MSCALE_X]
                val target = if (skalaSaatIni > skalaMinimal * 1.4f) skalaMinimal else skalaMinimal * 2.5f
                val faktor = target / skalaSaatIni
                matriks.postScale(faktor, faktor, e.x, e.y)
                sesuaikanBatas()
                imageMatrix = matriks
                return true
            }
        })
    }

    /** Menyetel ulang skala gambar ke mode fit-center saat ukuran view berubah. */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetSkala()
    }

    /** Menghitung matriks fit-center awal dan batas rentang zoom 1x hingga 5x. */
    fun resetSkala() {
        val d = drawable ?: return
        val dw = d.intrinsicWidth.toFloat()
        val dh = d.intrinsicHeight.toFloat()
        if (dw <= 0 || dh <= 0 || width <= 0 || height <= 0) return

        val skala = minOf(width.toFloat() / dw, height.toFloat() / dh)
        val dx = (width - dw * skala) / 2f
        val dy = (height - dh * skala) / 2f

        matriks.reset()
        matriks.postScale(skala, skala)
        matriks.postTranslate(dx, dy)
        skalaMinimal = skala
        skalaMaksimal = skala * 5f
        imageMatrix = matriks
    }

    /** Menyesuaikan posisi gambar ulang setelah drawable dipasang. */
    override fun setImageDrawable(drawable: android.graphics.drawable.Drawable?) {
        super.setImageDrawable(drawable)
        post { resetSkala() }
    }

    /** Menyesuaikan posisi gambar ulang setelah URI gambar dipasang. */
    override fun setImageURI(uri: android.net.Uri?) {
        super.setImageURI(uri)
        post { resetSkala() }
    }

    /** Memproses gestur ketuk ganda, pinch-zoom, dan geser (drag) ketika gambar sedang diperbesar. */
    override fun onTouchEvent(event: MotionEvent): Boolean {
        detektorKetuk.onTouchEvent(event)
        detektorSkala.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                titikAwal.set(event.x, event.y)
                mode = DRAG
            }
            MotionEvent.ACTION_MOVE -> {
                if (mode == DRAG && !detektorSkala.isInProgress) {
                    val dx = event.x - titikAwal.x
                    val dy = event.y - titikAwal.y
                    matriks.getValues(nilaiMatriks)
                    val skalaSaatIni = nilaiMatriks[Matrix.MSCALE_X]
                    if (skalaSaatIni > skalaMinimal * 1.01f) {
                        matriks.postTranslate(dx, dy)
                        sesuaikanBatas()
                        imageMatrix = matriks
                        titikAwal.set(event.x, event.y)
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                mode = NONE
            }
        }
        return true
    }

    /** Menjaga posisi gambar tetap berada di dalam batas viewport atau terpusat jika lebih kecil. */
    private fun sesuaikanBatas() {
        val d = drawable ?: return
        matriks.getValues(nilaiMatriks)
        val transX = nilaiMatriks[Matrix.MTRANS_X]
        val transY = nilaiMatriks[Matrix.MTRANS_Y]
        val skalaX = nilaiMatriks[Matrix.MSCALE_X]
        val skalaY = nilaiMatriks[Matrix.MSCALE_Y]

        val lebarGambar = d.intrinsicWidth * skalaX
        val tinggiGambar = d.intrinsicHeight * skalaY

        var deltaX = 0f
        var deltaY = 0f

        if (lebarGambar < width) {
            deltaX = (width - lebarGambar) / 2f - transX
        } else if (transX > 0) {
            deltaX = -transX
        } else if (transX + lebarGambar < width) {
            deltaX = width - (transX + lebarGambar)
        }

        if (tinggiGambar < height) {
            deltaY = (height - tinggiGambar) / 2f - transY
        } else if (transY > 0) {
            deltaY = -transY
        } else if (transY + tinggiGambar < height) {
            deltaY = height - (transY + tinggiGambar)
        }

        matriks.postTranslate(deltaX, deltaY)
    }

    companion object {
        private const val NONE = 0
        private const val DRAG = 1
    }
}

