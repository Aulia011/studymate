package com.studymate.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.studymate.app.notifikasi.NotifikasiTugas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Titik masuk aplikasi untuk menginisialisasi dependency container, tema, dan saluran notifikasi. */
class StudyMateApp : Application() {

    lateinit var wadah: WadahAplikasi
        private set

    /** Menyiapkan container dependensi, menerapkan tema tersimpan, dan membuat saluran notifikasi. */
    override fun onCreate() {
        super.onCreate()
        wadah = WadahAplikasi(this)

        val temaCache = wadah.pengaturanAplikasi.temaGelapSinkron()
        terapkanTema(temaCache ?: false)
        if (temaCache == null) {
            // Migrasi satu kali dari DataStore untuk pengguna lama tanpa recreate asinkron jika tema terang.
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                val temaGelap = wadah.pengaturanAplikasi.temaGelap.first()
                wadah.pengaturanAplikasi.simpanCacheTemaSinkron(temaGelap)
                if (temaGelap) {
                    withContext(Dispatchers.Main) { terapkanTema(true) }
                }
            }
        }

        NotifikasiTugas.buatSemuaSaluran(this)
    }

    /** Menerapkan mode malam gelap atau terang secara global jika berbeda dengan status saat ini. */
    private fun terapkanTema(gelap: Boolean) {
        val modeTarget = if (gelap) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        if (AppCompatDelegate.getDefaultNightMode() != modeTarget) {
            AppCompatDelegate.setDefaultNightMode(modeTarget)
        }
    }
}

