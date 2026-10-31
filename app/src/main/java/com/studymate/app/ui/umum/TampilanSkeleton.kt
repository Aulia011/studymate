package com.studymate.app.ui.umum

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/** Wadah skeleton loader ringan dengan animasi pulse alpha yang berhenti otomatis saat tersembunyi. */
class TampilanSkeleton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var animatorPulse: ObjectAnimator? = null

    /** Memulai pulse animasi ketika view menempel di jendela dan terlihat. */
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        perbaruiAnimasi()
    }

    /** Menghentikan animasi saat view dilepas dari jendela agar bebas bocor memori. */
    override fun onDetachedFromWindow() {
        hentikanAnimasi()
        super.onDetachedFromWindow()
    }

    /** Menyesuaikan status animasi tiap kali visibilitas diri atau induknya berubah. */
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        perbaruiAnimasi()
    }

    /** Menghentikan animasi ketika jendela aplikasi berpindah ke latar belakang. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        perbaruiAnimasi()
    }

    private fun perbaruiAnimasi() {
        val animasiAktif = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            ValueAnimator.areAnimatorsEnabled()
        val harusJalan = isAttachedToWindow &&
            windowVisibility == View.VISIBLE &&
            isShown &&
            animasiAktif

        if (!harusJalan) {
            hentikanAnimasi()
            return
        }
        if (animatorPulse?.isRunning == true) return

        animatorPulse = ObjectAnimator.ofFloat(this, View.ALPHA, 1f, 0.45f).apply {
            duration = 700L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun hentikanAnimasi() {
        animatorPulse?.cancel()
        animatorPulse = null
        alpha = 1f
    }
}
