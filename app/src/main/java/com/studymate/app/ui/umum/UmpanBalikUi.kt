package com.studymate.app.ui.umum

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.transition.ChangeBounds
import androidx.transition.Fade
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import com.studymate.app.R
import com.studymate.app.util.PenyimpanGambar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val interpolatorHalus = DecelerateInterpolator(1.5f)

/** Memberikan umpan balik haptik ringan saat elemen diketuk. */
fun View.umpanBalikKetuk() {
    runCatching {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        performHapticFeedback(flag)
    }
}

/** Memberikan umpan balik haptik konfirmasi saat aksi berhasil diselesaikan. */
fun View.umpanBalikKonfirmasi() {
    runCatching {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        performHapticFeedback(flag)
    }
}

@SuppressLint("ClickableViewAccessibility")
/** Menambahkan efek skala tekan yang halus dan cepat saat pengguna menyentuh view. */
fun View.pasangEfekTekan(skalaTekan: Float = 0.96f) {
    setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(skalaTekan)
                    .scaleY(skalaTekan)
                    .setDuration(75L)
                    .setInterpolator(interpolatorHalus)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(110L)
                    .setInterpolator(interpolatorHalus)
                    .start()
            }
        }
        false
    }
}

/** Menganimasikan kemunculan view secara bertahap memakai hardware layer sementara. */
fun View.animasikanMuncul(urutan: Int = 0) {
    val offsetY = 8f * resources.displayMetrics.density
    animate().cancel()
    alpha = 0f
    translationY = offsetY
    animate()
        .alpha(1f)
        .translationY(0f)
        .setStartDelay((urutan * 22L).coerceAtMost(90L))
        .setDuration(165L)
        .setInterpolator(interpolatorHalus)
        .withLayer()
        .start()
}

/** Menjalankan transisi perubahan ukuran dan fade pada `ViewGroup` target. */
fun ViewGroup.transisiHalus(durasiMs: Long = 150L) {
    val transisi = TransitionSet().apply {
        ordering = TransitionSet.ORDERING_TOGETHER
        addTransition(ChangeBounds())
        addTransition(Fade(Fade.IN))
        duration = durasiMs
        interpolator = interpolatorHalus
    }
    TransitionManager.beginDelayedTransition(this, transisi)
}

@Suppress("DEPRECATION")
/** Menerapkan animasi transisi masuk antar-Activity sesuai versi Android perangkat. */
fun Activity.transisiMasukHalus() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(
            Activity.OVERRIDE_TRANSITION_OPEN,
            R.anim.layar_masuk,
            R.anim.layar_keluar
        )
    } else {
        overridePendingTransition(R.anim.layar_masuk, R.anim.layar_keluar)
    }
}

@Suppress("DEPRECATION")
/** Menerapkan animasi transisi keluar saat menutup Activity. */
fun Activity.transisiTutupHalus() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(
            Activity.OVERRIDE_TRANSITION_CLOSE,
            R.anim.layar_kembali_masuk,
            R.anim.layar_kembali_keluar
        )
    } else {
        overridePendingTransition(R.anim.layar_kembali_masuk, R.anim.layar_kembali_keluar)
    }
}

/** Menampilkan foto profil dari Base64 secara asinkron atau fallback inisial pengguna. */
fun tampilkanAvatar(
    fotoView: ImageView,
    inisialView: TextView,
    fotoBase64: String?,
    inisial: String,
    scope: CoroutineScope? = null
) {
    val kunci = fotoBase64?.takeIf { it.isNotBlank() }?.let { "${it.hashCode()}_${it.length}" }
    if (kunci != null && fotoView.tag == kunci && fotoView.drawable != null) {
        fotoView.isVisible = true
        inisialView.isVisible = false
        return
    }
    fotoView.tag = kunci

    val dariCache = PenyimpanGambar.avatarDariCache(fotoBase64)
    if (dariCache != null) {
        fotoView.setImageBitmap(dariCache)
        fotoView.isVisible = true
        inisialView.isVisible = false
        return
    }

    if (kunci != null && scope != null) {
        fotoView.setImageDrawable(null)
        fotoView.isVisible = false
        inisialView.isVisible = true
        inisialView.text = inisial
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                PenyimpanGambar.decodeAvatarBitmap(fotoBase64)
            }
            if (fotoView.tag == kunci && bitmap != null) {
                fotoView.setImageBitmap(bitmap)
                fotoView.isVisible = true
                inisialView.isVisible = false
            }
        }
        return
    }

    val bitmap = PenyimpanGambar.decodeAvatarBitmap(fotoBase64)
    if (bitmap != null) {
        fotoView.setImageBitmap(bitmap)
        fotoView.isVisible = true
        inisialView.isVisible = false
    } else {
        fotoView.setImageDrawable(null)
        fotoView.isVisible = false
        inisialView.isVisible = true
        inisialView.text = inisial
    }
}

/** Memuat dan merender gambar lampiran lokal secara asinkron ke [ImageView]. */
fun ImageView.tampilkanGambarLokal(scope: CoroutineScope, uriLampiran: String?) {
    if (uriLampiran.isNullOrBlank()) {
        tag = null
        setImageDrawable(null)
        return
    }
    if (tag == uriLampiran && drawable != null) return
    tag = uriLampiran
    val konteks = context.applicationContext
    scope.launch {
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                PenyimpanGambar.bacaBitmap(konteks, Uri.parse(uriLampiran))
            }.getOrNull()
        }
        if (tag == uriLampiran) {
            if (bitmap != null) {
                setImageBitmap(bitmap)
            } else {
                setImageURI(Uri.parse(uriLampiran))
            }
        }
    }
}

/** Menambahkan padding inset status bar dan navigation bar secara dinamis pada view. */
fun View.terapkanInsetSistem(atas: Boolean = true, bawah: Boolean = true) {
    val awalKiri = paddingLeft
    val awalAtas = paddingTop
    val awalKanan = paddingRight
    val awalBawah = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bar = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        v.setPadding(
            awalKiri + bar.left,
            awalAtas + if (atas) bar.top else 0,
            awalKanan + bar.right,
            awalBawah + if (bawah) bar.bottom else 0
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}
