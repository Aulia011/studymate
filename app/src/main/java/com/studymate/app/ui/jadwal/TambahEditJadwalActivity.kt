package com.studymate.app.ui.jadwal

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.studymate.app.R
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.databinding.ActivityTambahEditJadwalBinding
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.pesanValidasi
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.umum.transisiTutupHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.util.PabrikViewModelBerstatus
import com.studymate.app.util.Waktu
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch

/** Layar formulir untuk menambah atau menyunting jadwal kuliah mingguan serta pengingatnya. */
class TambahEditJadwalActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTambahEditJadwalBinding

    private val idJadwal: String? by lazy {
        intent.getStringExtra(EKSTRA_ID_JADWAL)?.takeIf { it.isNotBlank() }
    }

    private val sedangMengedit: Boolean get() = !idJadwal.isNullOrBlank()

    private val viewModel: ViewModelFormJadwal by viewModels {
        PabrikViewModelBerstatus { handle ->
            val wadah = wadahAplikasi
            ViewModelFormJadwal(
                handle,
                idJadwal,
                wadah.jadwalRepository,
                wadah.repositoriAutentikasi,
                wadah.penjadwalPengingat
            )
        }
    }

    private var formulirTerisi = false

    /** Mengatur toolbar, chip hari, listener input jadwal, dan pengamat state. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTambahEditJadwalBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()

        binding.toolbarJadwal.setNavigationOnClickListener {
            it.umpanBalikKetuk()
            finish()
            transisiTutupHalus()
        }
        binding.toolbarJadwal.title = getString(
            if (sedangMengedit) R.string.edit_jadwal else R.string.tambah_jadwal
        )

        pasangLabelHari()
        pasangPendengar()

        binding.tombolSimpanJadwal.pasangEfekTekan()
        binding.tombolSimpanJadwal.setOnClickListener {
            it.umpanBalikKonfirmasi()
            viewModel.simpan()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateUi.collect(::tampilkanState)
            }
        }
    }

    /** Memasang label singkat hari ke tujuh chip pemilih hari kuliah. */
    private fun pasangLabelHari() {
        val panjang = resources.getStringArray(R.array.hari_panjang)
        binding.chipFormSenin.text = panjang[1]
        binding.chipFormSelasa.text = panjang[2]
        binding.chipFormRabu.text = panjang[3]
        binding.chipFormKamis.text = panjang[4]
        binding.chipFormJumat.text = panjang[5]
        binding.chipFormSabtu.text = panjang[6]
        binding.chipFormMinggu.text = panjang[0]
    }

    /** Menghubungkan listener input mata kuliah, ruangan, dosen, jam, dan opsi pengingat. */
    private fun pasangPendengar() {
        binding.inputMatkulJadwal.editText?.doAfterTextChanged {
            viewModel.ubahMataKuliah(it?.toString().orEmpty())
        }
        binding.inputRuangan.editText?.doAfterTextChanged {
            viewModel.ubahRuangan(it?.toString().orEmpty())
        }
        binding.inputDosen.editText?.doAfterTextChanged {
            viewModel.ubahDosen(it?.toString().orEmpty())
        }

        binding.inputJamMulai.editText?.setOnClickListener { pilihJam(true) }
        binding.inputJamMulai.setOnClickListener { pilihJam(true) }
        binding.inputJamSelesai.editText?.setOnClickListener { pilihJam(false) }
        binding.inputJamSelesai.setOnClickListener { pilihJam(false) }

        binding.grupHariFormJadwal.setOnCheckedStateChangeListener { group, idTerpilih ->
            group.umpanBalikKetuk()
            val hari = when (idTerpilih.firstOrNull()) {
                R.id.chipFormSelasa -> JadwalKuliah.HARI_SELASA
                R.id.chipFormRabu -> JadwalKuliah.HARI_RABU
                R.id.chipFormKamis -> JadwalKuliah.HARI_KAMIS
                R.id.chipFormJumat -> JadwalKuliah.HARI_JUMAT
                R.id.chipFormSabtu -> JadwalKuliah.HARI_SABTU
                R.id.chipFormMinggu -> JadwalKuliah.HARI_MINGGU
                else -> JadwalKuliah.HARI_SENIN
            }
            viewModel.ubahHari(hari)
        }

        binding.grupPengingatJadwal.setOnCheckedStateChangeListener { _, idTerpilih ->
            val menit = when (idTerpilih.firstOrNull()) {
                R.id.chipKuliahMati -> 0
                R.id.chipKuliah30 -> 30
                R.id.chipKuliah60 -> 60
                else -> 15
            }
            viewModel.ubahIngatkan(menit)
        }
    }

    /** Membuka dialog pemilih jam untuk waktu mulai atau waktu selesai kuliah. */
    private fun pilihJam(untukMulai: Boolean) {
        val state = viewModel.stateUi.value
        val menitSaatIni = if (untukMulai) state.jamMulaiMenit else state.jamSelesaiMenit
        TimePickerDialog(
            this,
            { _, jam, menit ->
                if (untukMulai) viewModel.ubahJamMulai(jam, menit)
                else viewModel.ubahJamSelesai(jam, menit)
            },
            menitSaatIni / 60,
            menitSaatIni % 60,
            true
        ).show()
    }

    /** Merender data formulir jadwal, kesalahan validasi, serta menutup layar setelah tersimpan. */
    private fun tampilkanState(state: StateUiFormJadwal) {
        if (state.gagalMemuat) {
            Toast.makeText(this, R.string.state_error_judul, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.inputJamMulai.editText?.let { kolom ->
            val teks = Waktu.formatMenitHarian(state.jamMulaiMenit)
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }
        binding.inputJamSelesai.editText?.let { kolom ->
            val teks = Waktu.formatMenitHarian(state.jamSelesaiMenit)
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }

        binding.inputMatkulJadwal.error = state.kesalahan[BidangFormJadwal.MATA_KULIAH]
            ?.let { getString(pesanValidasi(it)) }
        binding.inputJamSelesai.error = state.kesalahan[BidangFormJadwal.JAM_SELESAI]
            ?.let { getString(pesanValidasi(it)) }
        binding.inputRuangan.error = state.kesalahan[BidangFormJadwal.RUANGAN]
            ?.let { getString(pesanValidasi(it)) }

        val sibuk = state.sedangMemuat || state.sedangMenyimpan
        binding.progresJadwal.isVisible = sibuk
        binding.tombolSimpanJadwal.isEnabled = state.dataSiap && !sibuk

        if (state.dataSiap && !formulirTerisi) {
            formulirTerisi = true
            binding.inputMatkulJadwal.editText?.setText(state.namaMataKuliah)
            binding.inputRuangan.editText?.setText(state.ruangan)
            binding.inputDosen.editText?.setText(state.dosen)
            binding.grupHariFormJadwal.check(
                when (state.hari) {
                    JadwalKuliah.HARI_SELASA -> R.id.chipFormSelasa
                    JadwalKuliah.HARI_RABU -> R.id.chipFormRabu
                    JadwalKuliah.HARI_KAMIS -> R.id.chipFormKamis
                    JadwalKuliah.HARI_JUMAT -> R.id.chipFormJumat
                    JadwalKuliah.HARI_SABTU -> R.id.chipFormSabtu
                    JadwalKuliah.HARI_MINGGU -> R.id.chipFormMinggu
                    else -> R.id.chipFormSenin
                }
            )
            binding.grupPengingatJadwal.check(
                when (state.ingatkanMenitSebelum) {
                    0 -> R.id.chipKuliahMati
                    30 -> R.id.chipKuliah30
                    60 -> R.id.chipKuliah60
                    else -> R.id.chipKuliah15
                }
            )
        }

        if (state.gagalMenyimpan) {
            Snackbar.make(binding.root, R.string.gagal_menyimpan, Snackbar.LENGTH_LONG)
                .setAction(R.string.coba_lagi) { viewModel.simpan() }
                .show()
            viewModel.hapusPesanKesalahan()
        }

        if (state.berhasil) {
            Toast.makeText(
                this,
                if (sedangMengedit) R.string.jadwal_diperbarui else R.string.jadwal_tersimpan,
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    companion object {
        const val EKSTRA_ID_JADWAL = "ekstra_id_jadwal"
    }
}

