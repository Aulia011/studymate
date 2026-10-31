package com.studymate.app.ui.beranda

import android.content.Intent
import android.os.Bundle
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.studymate.app.BuildConfig
import com.studymate.app.R
import com.studymate.app.databinding.ActivitySplashBinding
import com.studymate.app.ui.auth.LoginActivity
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.utama.MainActivity
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Layar pembuka aplikasi yang menampilkan animasi merek lalu mengarahkan ke Login atau Main. */
class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    /** Memasang Android SplashScreen, menjalankan animasi masuk, lalu berpindah layar sesuai sesi. */
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()
        binding.teksVersi.text = getString(R.string.versi_aplikasi, BuildConfig.VERSION_NAME)

        siapkanKondisiAwalSplash()
        binding.root.post { animasikanMasukSplash() }

        lifecycleScope.launch {
            delay(850)
            val sudahMasuk = !wadahAplikasi.repositoriAutentikasi.uidSaatIni().isNullOrBlank()
            val tujuan = if (sudahMasuk) MainActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@SplashActivity, tujuan))
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }
    }

    /** Mengatur transparansi dan posisi awal elemen splash sebelum animasi dimulai. */
    private fun siapkanKondisiAwalSplash() {
        val offset = 24f * resources.displayMetrics.density
        binding.gambarLogo.apply {
            alpha = 0f
            scaleX = 0.72f
            scaleY = 0.72f
        }
        binding.teksNamaAplikasi.apply {
            alpha = 0f
            translationY = offset
        }
        binding.teksTagline.apply {
            alpha = 0f
            translationY = offset
        }
        binding.progresSplash.alpha = 0f
        binding.teksVersi.alpha = 0f
    }

    /** Memutar animasi masuk logo dan teks splash memakai hardware layer. */
    private fun animasikanMasukSplash() {
        val interpolator = DecelerateInterpolator(1.6f)
        val interpolatorLogo = OvershootInterpolator(1.25f)

        binding.gambarLogo.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(380L)
            .setInterpolator(interpolatorLogo)
            .withLayer()
            .start()

        binding.teksNamaAplikasi.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(80L)
            .setDuration(300L)
            .setInterpolator(interpolator)
            .withLayer()
            .start()

        binding.teksTagline.animate()
            .alpha(0.92f)
            .translationY(0f)
            .setStartDelay(140L)
            .setDuration(300L)
            .setInterpolator(interpolator)
            .withLayer()
            .start()

        binding.progresSplash.animate()
            .alpha(1f)
            .setStartDelay(190L)
            .setDuration(240L)
            .withLayer()
            .start()

        binding.teksVersi.animate()
            .alpha(0.85f)
            .setStartDelay(190L)
            .setDuration(240L)
            .withLayer()
            .start()
    }
}
