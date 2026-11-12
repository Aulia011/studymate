package com.studymate.app.ui.detail

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.ActivityDetailTugasBinding
import com.studymate.app.ui.form.TambahEditTugasActivity
import com.studymate.app.ui.umum.labelKategori
import com.studymate.app.ui.umum.labelPrioritas
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.ringkasPengingatTugas
import com.studymate.app.ui.umum.tampilkanGambarLokal
import com.studymate.app.ui.umum.teksSisaWaktu
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.umum.transisiTutupHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.ui.umum.warnaTeksPrioritas
import com.studymate.app.util.DialogGambar
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.util.Waktu
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Layar detail tugas lengkap beserta hitung mundur tenggat dan pratinjau lampiran zoomable. */
class DetailTugasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailTugasBinding

    private val idTugas: String by lazy {
        intent.getStringExtra(EKSTRA_ID_TUGAS).orEmpty()
    }

    private val viewModel: ViewModelDetail by viewModels {
        PabrikViewModel {
            ViewModelDetail(
                idTugas,
                wadahAplikasi.tugasRepository,
                wadahAplikasi.repositoriAutentikasi,
                wadahAplikasi.penjadwalPengingat
            )
        }
    }

    private var tugasTampil: Tugas? = null

    /** Menyiapkan toolbar, tombol edit/hapus/tandai selesai, dan pengamatan state tugas. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (idTugas.isBlank()) {
            finish()
            return
        }

        binding = ActivityDetailTugasBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()

        binding.toolbarDetail.setNavigationOnClickListener {
            it.umpanBalikKetuk()
            finish()
            transisiTutupHalus()
        }
        binding.toolbarDetail.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menuEditTugas -> {
                    bukaEdit()
                    true
                }
                R.id.menuHapusTugas -> {
                    konfirmasiHapus()
                    true
                }
                else -> false
            }
        }
        binding.tombolStatusSelesai.pasangEfekTekan()
        binding.tombolStatusSelesai.setOnClickListener { button ->
            val tugas = tugasTampil ?: return@setOnClickListener
            val menjadiSelesai = !tugas.sudahSelesai
            if (menjadiSelesai) button.umpanBalikKonfirmasi() else button.umpanBalikKetuk()
            viewModel.ubahStatusSelesai(menjadiSelesai)
        }
        binding.kartuLampiran.setOnClickListener {
            DialogGambar.tampilkan(this, tugasTampil?.uriLampiran)
        }

        binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
        binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
        binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
        binding.statusData.tombolAksiStatus.setOnClickListener { viewModel.muatData() }

        amatiState()
        jalankanHitunganMundur()
    }

    /** Mengamati aliran `stateUi` dan `event` sesuai siklus hidup STARTED. */
    private fun amatiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.stateUi.collect(::tampilkanState) }
                launch { viewModel.event.collect(::tampilkanEvent) }
            }
        }
    }

    /** Memperbarui teks hitung mundur setiap 15 detik selama tugas masih aktif. */
    private fun jalankanHitunganMundur() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    perbaruiHitunganMundur()
                    delay(15_000)
                }
            }
        }
    }

    /** Merender seluruh metadata, pengingat, lampiran, dan tombol aksi detail tugas. */
    private fun tampilkanState(state: StateUiDetail) {
        val tugas = state.tugas
        tugasTampil = tugas

        val adaKonten = tugas != null && !state.gagalMemuat
        binding.gulirDetail.isVisible = adaKonten
        binding.wadahAksiDetail.isVisible = adaKonten
        binding.statusData.root.isVisible = !adaKonten

        when {
            state.sedangMemuat -> {
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            else -> {
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
                binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
                binding.statusData.tombolAksiStatus.isVisible = true
                binding.statusData.tombolAksiStatus.setText(R.string.coba_lagi)
            }
        }

        if (tugas == null) return

        binding.teksJudul.text = tugas.judul
        binding.teksMataKuliah.text = tugas.namaMataKuliah
        binding.teksKategori.text = "·  ${getString(labelKategori(tugas.kategori))}"
        binding.teksPrioritas.text = getString(labelPrioritas(tugas.prioritas))
        val warnaPrioritas = ContextCompat.getColor(this, warnaTeksPrioritas(tugas.prioritas))
        binding.teksPrioritas.setTextColor(warnaPrioritas)
        ViewCompat.setBackgroundTintList(
            binding.titikPrioritas,
            ColorStateList.valueOf(warnaPrioritas)
        )
        binding.teksTenggatLengkap.text = Waktu.formatTanggalWaktu(tugas.tenggatWaktu)
        binding.teksRingkasanPengingat.text = ringkasPengingatTugas(this, tugas)

        val adaCatatan = !tugas.catatan.isNullOrBlank()
        binding.teksCatatan.isVisible = adaCatatan
        binding.teksKosongCatatan.isVisible = !adaCatatan
        binding.teksCatatan.text = tugas.catatan.orEmpty()

        val adaLampiran = !tugas.uriLampiran.isNullOrBlank()
        binding.gambarLampiran.isVisible = adaLampiran
        binding.teksKosongLampiran.isVisible = !adaLampiran
        binding.gambarLampiran.tampilkanGambarLokal(lifecycleScope, tugas.uriLampiran)
        binding.kartuLampiran.isClickable = adaLampiran
        binding.kartuLampiran.isFocusable = adaLampiran

        binding.tombolStatusSelesai.setText(
            if (tugas.sudahSelesai) R.string.batalkan_selesai else R.string.tandai_selesai
        )
        perbaruiHitunganMundur()
    }

    /** Menghitung ulang teks sisa waktu tenggat dan hanya menulis ke TextView saat berubah. */
    private fun perbaruiHitunganMundur() {
        val tugas = tugasTampil ?: return
        val teksBaru = if (tugas.sudahSelesai) {
            getString(R.string.status_selesai)
        } else {
            teksSisaWaktu(this, tugas.tenggatWaktu, System.currentTimeMillis())
        }
        if (binding.teksHitungMundur.text?.toString() != teksBaru) {
            binding.teksHitungMundur.text = teksBaru
        }
    }

    /** Menangani event satu kali seperti konfirmasi hapus, status selesai, atau gagal ubah. */
    private fun tampilkanEvent(event: EventDetail?) {
        when (event) {
            EventDetail.STATUS_DIPERBARUI -> {
                val selesai = tugasTampil?.sudahSelesai == true
                Toast.makeText(
                    this,
                    if (selesai) R.string.tugas_ditandai_selesai else R.string.tugas_dibuka_kembali,
                    Toast.LENGTH_SHORT
                ).show()
                viewModel.eventDitangani()
            }
            EventDetail.TUGAS_DIHAPUS -> {
                Toast.makeText(this, R.string.tugas_dihapus, Toast.LENGTH_SHORT).show()
                viewModel.eventDitangani()
                finish()
            }
            EventDetail.GAGAL_MENGUBAH -> {
                Toast.makeText(this, R.string.gagal_memperbarui, Toast.LENGTH_SHORT).show()
                viewModel.eventDitangani()
            }
            null -> Unit
        }
    }

    /** Membuka layar [TambahEditTugasActivity] untuk menyunting tugas yang sedang ditampilkan. */
    private fun bukaEdit() {
        val tugas = tugasTampil ?: return
        startActivity(
            Intent(this, TambahEditTugasActivity::class.java)
                .putExtra(TambahEditTugasActivity.EKSTRA_ID_TUGAS, tugas.id)
        )
    }

    /** Menampilkan dialog konfirmasi sebelum menghapus tugas aktif. */
    private fun konfirmasiHapus() {
        val tugas = tugasTampil ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.hapus_tugas_judul)
            .setMessage(getString(R.string.hapus_tugas_pesan, tugas.judul))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ -> viewModel.hapusTugas() }
            .show()
    }

    companion object {
        const val EKSTRA_ID_TUGAS = "ekstra_id_tugas"
    }
}

