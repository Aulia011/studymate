package com.studymate.app.ui.utama

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.studymate.app.R
import com.studymate.app.databinding.ActivityMainBinding
import com.studymate.app.ui.auth.LoginActivity
import com.studymate.app.ui.dashboard.DashboardFragment
import com.studymate.app.ui.form.TambahEditTugasActivity
import com.studymate.app.ui.jadwal.JadwalFragment
import com.studymate.app.ui.jadwal.TambahEditJadwalActivity
import com.studymate.app.ui.kalender.KalenderFragment
import com.studymate.app.ui.profil.ProfilFragment
import com.studymate.app.ui.tugas.TugasFragment
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch

/** Host navigasi utama berisi lima tab bawah (Beranda, Tugas, Kalender, Jadwal, Profil) dan FAB tambah. */
class MainActivity : AppCompatActivity() {

    /** Daftar tab navigasi utama beserta posisi urutannya. */
    private enum class Tab {
        BERANDA,
        TUGAS,
        JADWAL,
        KALENDER,
        PROFIL
    }

    private lateinit var binding: ActivityMainBinding
    private var tabAktif = Tab.BERANDA

    private val permintaanIzinNotifikasi = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { diberikan ->
        if (!diberikan) tampilkanPesanIzinDitolak()
    }

    /** Menyiapkan navigasi bawah, FAB tambah tugas/jadwal, tombol kembali, serta izin notifikasi. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (wadahAplikasi.repositoriAutentikasi.uidSaatIni().isNullOrBlank()) {
            arahkanKeLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.wadahFragment.terapkanInsetSistem(atas = true, bawah = false)

        binding.tombolTambahTugas.pasangEfekTekan(0.94f)
        binding.tombolTambahTugas.setOnClickListener { view ->
            view.umpanBalikKetuk()
            val tujuan = if (tabAktif == Tab.JADWAL) {
                TambahEditJadwalActivity::class.java
            } else {
                TambahEditTugasActivity::class.java
            }
            startActivity(Intent(this, tujuan))
            transisiMasukHalus()
        }

        val ekstraTab = intent.getStringExtra(EKSTRA_TAB_AWAL)
        val tabAwal = savedInstanceState
            ?.getString(KUNCI_TAB)
            ?.let { tersimpan -> Tab.values().firstOrNull { it.name == tersimpan } }
            ?: ekstraTab?.let { nama -> Tab.values().firstOrNull { it.name == nama } }
            ?: Tab.BERANDA

        binding.navigasiBawah.selectedItemId = idMenu(tabAwal)
        tampilkanTab(tabAwal)
        binding.navigasiBawah.setOnItemSelectedListener { item ->
            binding.navigasiBawah.umpanBalikKetuk()
            tampilkanTab(tabDariMenu(item.itemId))
            true
        }
        binding.navigasiBawah.setOnItemReselectedListener { }

        tanganiTombolKembali()
        amatiSesiAktif()
        mintaIzinNotifikasi()
    }

    /** Mengawasi sesi autentikasi agar langsung kembali ke layar login bila UID menjadi kosong. */
    private fun amatiSesiAktif() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                wadahAplikasi.repositoriAutentikasi.uidAktif().collect { uid ->
                    if (uid.isNullOrBlank()) {
                        arahkanKeLogin()
                    }
                }
            }
        }
    }

    /** Mengarahkan pengguna ke [LoginActivity] dan membersihkan back-stack utama. */
    private fun arahkanKeLogin() {
        if (isFinishing || isDestroyed) return
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    /** Menampilkan fragment untuk [tab] terpilih memakai hide/show dan animasi geser arah. */
    private fun tampilkanTab(tab: Tab) {
        val tabSebelumnya = tabAktif
        val pertamaKali = supportFragmentManager.fragments.isEmpty()
        tabAktif = tab
        val manajer = supportFragmentManager
        val transaksi = manajer.beginTransaction().setReorderingAllowed(true)
        if (!pertamaKali && tab != tabSebelumnya) {
            if (tab.ordinal > tabSebelumnya.ordinal) {
                transaksi.setCustomAnimations(R.anim.tab_masuk_kanan, R.anim.tab_keluar_kiri)
            } else {
                transaksi.setCustomAnimations(R.anim.tab_masuk_kiri, R.anim.tab_keluar_kanan)
            }
        }
        manajer.fragments.forEach { transaksi.hide(it) }

        val tag = tab.name
        val fragment = manajer.findFragmentByTag(tag) ?: buatFragment(tab)
        if (fragment.isAdded) {
            transaksi.show(fragment)
        } else {
            transaksi.add(R.id.wadahFragment, fragment, tag)
        }
        if (manajer.isStateSaved) {
            transaksi.commitAllowingStateLoss()
        } else {
            transaksi.commit()
        }

        val tampilFab = tab != Tab.PROFIL
        if (tampilFab && !binding.tombolTambahTugas.isVisible) {
            binding.tombolTambahTugas.apply {
                animate().cancel()
                scaleX = 0.7f
                scaleY = 0.7f
                alpha = 0f
                isVisible = true
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(150L).withLayer().start()
            }
        } else if (!tampilFab && binding.tombolTambahTugas.isVisible) {
            binding.tombolTambahTugas.animate().cancel()
            binding.tombolTambahTugas.animate()
                .scaleX(0.7f)
                .scaleY(0.7f)
                .alpha(0f)
                .setDuration(120L)
                .withLayer()
                .withEndAction {
                    if (tabAktif == Tab.PROFIL) binding.tombolTambahTugas.isVisible = false
                }
                .start()
        }
        binding.tombolTambahTugas.contentDescription = getString(
            if (tab == Tab.JADWAL) R.string.tambah_jadwal else R.string.tambah_tugas
        )
    }

    /** Membuat instance fragment sesuai enum [Tab]. */
    private fun buatFragment(tab: Tab) = when (tab) {
        Tab.BERANDA -> DashboardFragment()
        Tab.TUGAS -> TugasFragment()
        Tab.JADWAL -> JadwalFragment()
        Tab.KALENDER -> KalenderFragment()
        Tab.PROFIL -> ProfilFragment()
    }

    /** Memetakan ID item menu navigasi bawah menjadi enum [Tab]. */
    private fun tabDariMenu(idMenu: Int): Tab = when (idMenu) {
        R.id.menuTugas -> Tab.TUGAS
        R.id.menuJadwal -> Tab.JADWAL
        R.id.menuKalender -> Tab.KALENDER
        R.id.menuProfil -> Tab.PROFIL
        else -> Tab.BERANDA
    }

    /** Mengembalikan ID resource menu navigasi yang sesuai dengan [tab]. */
    private fun idMenu(tab: Tab): Int = when (tab) {
        Tab.BERANDA -> R.id.menuBeranda
        Tab.TUGAS -> R.id.menuTugas
        Tab.JADWAL -> R.id.menuJadwal
        Tab.KALENDER -> R.id.menuKalender
        Tab.PROFIL -> R.id.menuProfil
    }

    /** Mendaftarkan callback tombol kembali agar berpindah ke Beranda sebelum menutup app. */
    private fun tanganiTombolKembali() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            /** Mengarahkan tombol back ke tab Beranda bila masih di tab lain. */
            override fun handleOnBackPressed() {
                if (tabAktif != Tab.BERANDA) {
                    binding.navigasiBawah.selectedItemId = R.id.menuBeranda
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    /** Menyimpan nama tab aktif agar tetap terjaga saat konfigurasi berubah. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KUNCI_TAB, tabAktif.name)
    }

    /** Meminta izin notifikasi runtime pada Android 13+ bila belum pernah diberikan. */
    private fun mintaIzinNotifikasi() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val izin = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, izin) == PackageManager.PERMISSION_GRANTED) {
            return
        }

        if (shouldShowRequestPermissionRationale(izin)) {
            Snackbar.make(binding.root, R.string.izin_notifikasi_pesan, Snackbar.LENGTH_LONG)
                .setAction(R.string.izin) {
                    permintaanIzinNotifikasi.launch(izin)
                }
                .show()
        } else {
            permintaanIzinNotifikasi.launch(izin)
        }
    }

    /** Menampilkan Snackbar penolakan izin notifikasi beserta pintasan ke Pengaturan. */
    private fun tampilkanPesanIzinDitolak() {
        Snackbar.make(binding.root, R.string.izin_notifikasi_ditolak, Snackbar.LENGTH_LONG)
            .setAction(R.string.pengaturan) { bukaPengaturanAplikasi() }
            .show()
    }

    /** Membuka halaman detail pengaturan aplikasi sistem agar pengguna dapat mengaktifkan izin. */
    private fun bukaPengaturanAplikasi() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
        )
    }

    companion object {
        private const val KUNCI_TAB = "tab_aktif"
        const val EKSTRA_TAB_AWAL = "ekstra_tab_awal"
        const val TAB_JADWAL = "JADWAL"
    }
}

