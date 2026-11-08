package com.studymate.app.ui.form

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.FileProvider
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.ActivityTambahEditTugasBinding
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.pesanValidasi
import com.studymate.app.ui.umum.tampilkanGambarLokal
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.umum.transisiHalus
import com.studymate.app.ui.umum.transisiTutupHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.util.DialogGambar
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.PabrikViewModelBerstatus
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.util.Waktu
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

/** Formulir layar penuh untuk membuat atau menyunting tugas kuliah beserta pengingat dan lampiran gambar. */
class TambahEditTugasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTambahEditTugasBinding

    private val idTugas: String? by lazy {
        intent.getStringExtra(EKSTRA_ID_TUGAS)?.takeIf { it.isNotBlank() }
    }

    private val sedangMengedit: Boolean get() = !idTugas.isNullOrBlank()

    private val viewModel: ViewModelFormTugas by viewModels {
        PabrikViewModelBerstatus { handle ->
            ViewModelFormTugas(
                handle,
                idTugas,
                wadahAplikasi.tugasRepository,
                wadahAplikasi.jadwalRepository,
                wadahAplikasi.repositoriAutentikasi,
                wadahAplikasi.penjadwalPengingat
            )
        }
    }

    private var berkasKamera: Pair<File, Uri>? = null
    private var jalurKameraTertunda: String? = null
    private var formulirTerisi = false
    private var saranTerakhir: List<String> = emptyList()
    private var aktifTerakhir: Boolean? = null
    private var lampiranTerakhir: String? = "__INIT__"
    private var kesalahanTerakhir: Map<BidangForm, KesalahanValidasi>? = null

    private val ambilFoto = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { berhasil ->
        val berkas = berkasKamera ?: jalurKameraTertunda?.let { jalur ->
            val f = File(jalur)
            if (!f.exists()) {
                null
            } else {
                runCatching {
                    f to FileProvider.getUriForFile(this, "${packageName}.berkas", f)
                }.getOrNull()
            }
        }
        berkasKamera = null
        jalurKameraTertunda = null
        if (!berhasil || berkas == null) {
            berkas?.first?.delete()
            return@registerForActivityResult
        }
        prosesLampiran(berkas.second, berkas.first)
    }

    private val pilihGambar = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) prosesLampiran(uri)
    }

    private val pilihGambarKonten = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) prosesLampiran(uri)
    }

    /** Menyiapkan toolbar, pendengar input, pemulihan path kamera, dan pengamat state formulir. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        jalurKameraTertunda = savedInstanceState?.getString(KUNCI_KAMERA)
        binding = ActivityTambahEditTugasBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()

        binding.toolbarForm.setNavigationOnClickListener {
            it.umpanBalikKetuk()
            finish()
            transisiTutupHalus()
        }
        binding.toolbarForm.title = getString(
            if (sedangMengedit) R.string.judul_form_edit else R.string.judul_form_tambah
        )

        pasangPendengarFormulir()
        binding.tombolSimpanTugas.pasangEfekTekan()
        binding.tombolSimpanTugas.setOnClickListener {
            it.umpanBalikKonfirmasi()
            sembunyikanPapanKetik()
            viewModel.simpan()
        }

        amatiState()
    }

    /** Mengamati aliran `stateUi` untuk memperbarui tampilan formulir. */
    private fun amatiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateUi.collect(::tampilkanState)
            }
        }
    }

    /** Memasang listener perubahan input teks, dropdown mata kuliah, pilihan prioritas/kategori, dan lampiran. */
    private fun pasangPendengarFormulir() {
        binding.inputJudul.editText?.doAfterTextChanged {
            viewModel.ubahJudul(it?.toString().orEmpty())
        }
        (binding.inputMataKuliah.editText as? MaterialAutoCompleteTextView)?.let { kolomMatkul ->
            kolomMatkul.setOnClickListener {
                if ((kolomMatkul.adapter?.count ?: 0) > 0) kolomMatkul.showDropDown()
            }
            kolomMatkul.setOnFocusChangeListener { v, punyaFokus ->
                if (punyaFokus && (kolomMatkul.adapter?.count ?: 0) > 0) {
                    v.post { kolomMatkul.showDropDown() }
                }
            }
            kolomMatkul.setOnItemClickListener { _, viewItem, _, _ ->
                viewItem?.umpanBalikKetuk()
            }
        }
        binding.inputMataKuliah.editText?.doAfterTextChanged {
            viewModel.ubahMataKuliah(it?.toString().orEmpty())
        }
        binding.inputCatatan.editText?.doAfterTextChanged {
            viewModel.ubahCatatan(it?.toString().orEmpty())
        }

        binding.inputTanggal.setEndIconOnClickListener { pilihTanggal(untukManual = false) }
        binding.inputTanggal.editText?.setOnClickListener { pilihTanggal(untukManual = false) }
        binding.inputTanggal.setOnClickListener { pilihTanggal(untukManual = false) }
        binding.inputJam.setEndIconOnClickListener { pilihJam(untukManual = false) }
        binding.inputJam.editText?.setOnClickListener { pilihJam(untukManual = false) }
        binding.inputJam.setOnClickListener { pilihJam(untukManual = false) }
        pasangIkonAkhir()

        binding.grupKategori.setOnCheckedStateChangeListener { group, idTerpilih ->
            group.umpanBalikKetuk()
            val kategori = when (idTerpilih.firstOrNull()) {
                R.id.chipKategoriKelompok -> Tugas.KATEGORI_KELOMPOK
                R.id.chipKategoriPraktikum -> Tugas.KATEGORI_PRAKTIKUM
                R.id.chipKategoriKuis -> Tugas.KATEGORI_KUIS
                R.id.chipKategoriUtsUas -> Tugas.KATEGORI_UTS_UAS
                else -> Tugas.KATEGORI_INDIVIDU
            }
            viewModel.ubahKategori(kategori)
        }

        binding.grupPrioritas.addOnButtonCheckedListener { group, idTombol, dicek ->
            if (!dicek) return@addOnButtonCheckedListener
            group.umpanBalikKetuk()
            val prioritas = when (idTombol) {
                R.id.tombolPrioritasTinggi -> Tugas.PRIORITAS_TINGGI
                R.id.tombolPrioritasRendah -> Tugas.PRIORITAS_RENDAH
                else -> Tugas.PRIORITAS_SEDANG
            }
            viewModel.ubahPrioritas(prioritas)
        }

        binding.chipPengingatPas.setOnCheckedChangeListener { _, dicek ->
            viewModel.ubahPengingatMenit(Tugas.PENGINGAT_SAAT_TENGGAT, dicek)
        }
        binding.chipPengingat30Menit.setOnCheckedChangeListener { _, dicek ->
            viewModel.ubahPengingatMenit(Tugas.PENGINGAT_30_MENIT, dicek)
        }
        binding.chipPengingat2Jam.setOnCheckedChangeListener { _, dicek ->
            viewModel.ubahPengingatMenit(Tugas.PENGINGAT_2_JAM, dicek)
        }
        binding.chipPengingat1Hari.setOnCheckedChangeListener { _, dicek ->
            viewModel.ubahPengingatMenit(Tugas.PENGINGAT_1_HARI, dicek)
        }

        binding.barisNotifManual.setOnClickListener {
            binding.sakelarNotifManual.isChecked = !binding.sakelarNotifManual.isChecked
        }
        binding.sakelarNotifManual.setOnCheckedChangeListener { _, aktif ->
            viewModel.ubahNotifManualAktif(aktif)
        }
        binding.inputTanggalNotifManual.editText?.setOnClickListener { pilihTanggal(untukManual = true) }
        binding.inputTanggalNotifManual.setOnClickListener { pilihTanggal(untukManual = true) }
        binding.inputJamNotifManual.editText?.setOnClickListener { pilihJam(untukManual = true) }
        binding.inputJamNotifManual.setOnClickListener { pilihJam(untukManual = true) }

        binding.tombolAmbilFoto.setOnClickListener {
            it.umpanBalikKetuk()
            ambilDariKamera()
        }
        binding.tombolPilihGaleri.setOnClickListener {
            it.umpanBalikKetuk()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pilihGambar.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } else {
                pilihGambarKonten.launch("image/*")
            }
        }
        binding.gambarLampiran.setOnClickListener {
            DialogGambar.tampilkan(this, viewModel.stateUi.value.uriLampiran)
        }
        binding.tombolHapusLampiran.setOnClickListener {
            viewModel.ubahLampiran(null)
        }
    }

    /** Memasang tombol hapus isi cepat di ujung kanan kolom tanggal dan jam. */
    private fun pasangIkonAkhir() {
        binding.inputTanggal.endIconMode = TextInputLayout.END_ICON_CUSTOM
        binding.inputTanggal.setEndIconDrawable(R.drawable.ic_panah_bawah)
        binding.inputTanggal.setEndIconContentDescription(R.string.pilih_tanggal)

        binding.inputJam.endIconMode = TextInputLayout.END_ICON_CUSTOM
        binding.inputJam.setEndIconDrawable(R.drawable.ic_panah_bawah)
        binding.inputJam.setEndIconContentDescription(R.string.pilih_jam)
    }

    /** Merender saran mata kuliah, validasi kesalahan, progres simpan, dan pratinjau lampiran. */
    private fun tampilkanState(state: StateUiForm) {
        if (state.gagalMemuat) {
            Toast.makeText(this, R.string.tugas_tidak_ditemukan, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        if (state.saranMataKuliah != saranTerakhir) {
            saranTerakhir = state.saranMataKuliah
            (binding.inputMataKuliah.editText as? MaterialAutoCompleteTextView)?.setAdapter(
                ArrayAdapter(this, android.R.layout.simple_list_item_1, state.saranMataKuliah)
            )
        }

        binding.inputTanggal.editText?.let { kolom ->
            val teks = state.tanggal?.let(Waktu::formatTanggal).orEmpty()
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }
        binding.inputJam.editText?.let { kolom ->
            val teks = if (state.jam != null && state.menit != null) {
                Waktu.formatJamMenit(state.jam, state.menit)
            } else ""
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }

        if (binding.wadahNotifManual.isVisible != state.notifManualAktif) {
            (binding.wadahNotifManual.parent as? android.view.ViewGroup)?.transisiHalus(150L)
            binding.wadahNotifManual.isVisible = state.notifManualAktif
        }
        binding.inputTanggalNotifManual.editText?.let { kolom ->
            val teks = state.tanggalNotifManual?.let(Waktu::formatTanggal).orEmpty()
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }
        binding.inputJamNotifManual.editText?.let { kolom ->
            val teks = if (state.jamNotifManual != null && state.menitNotifManual != null) {
                Waktu.formatJamMenit(state.jamNotifManual, state.menitNotifManual)
            } else ""
            if (kolom.text?.toString() != teks) kolom.setText(teks)
        }

        if (lampiranTerakhir != state.uriLampiran) {
            lampiranTerakhir = state.uriLampiran
            tampilkanLampiran(state.uriLampiran)
        }
        if (kesalahanTerakhir != state.kesalahan) {
            kesalahanTerakhir = state.kesalahan
            tampilkanKesalahan(state.kesalahan)
        }

        val sibuk = state.sedangMemuat || state.sedangMenyimpan
        if (binding.progresFormulir.isVisible != sibuk) {
            binding.progresFormulir.isVisible = sibuk
        }
        val formulirAktif = state.dataSiap && !sibuk
        if (aktifTerakhir != formulirAktif) {
            aktifTerakhir = formulirAktif
            binding.tombolSimpanTugas.isEnabled = formulirAktif
            binding.inputJudul.isEnabled = formulirAktif
            binding.inputMataKuliah.isEnabled = formulirAktif
            binding.inputTanggal.isEnabled = formulirAktif
            binding.inputJam.isEnabled = formulirAktif
            binding.inputCatatan.isEnabled = formulirAktif
            binding.grupKategori.isEnabled = formulirAktif
            binding.grupPrioritas.isEnabled = formulirAktif
            binding.tombolPrioritasTinggi.isEnabled = formulirAktif
            binding.tombolPrioritasSedang.isEnabled = formulirAktif
            binding.tombolPrioritasRendah.isEnabled = formulirAktif
            binding.tombolAmbilFoto.isEnabled = formulirAktif
            binding.tombolPilihGaleri.isEnabled = formulirAktif
        }

        if (state.dataSiap && !formulirTerisi) {
            formulirTerisi = true
            isiFormulir(state)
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
                if (sedangMengedit) R.string.tugas_diperbarui else R.string.tugas_tersimpan,
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    /** Mengisi seluruh widget formulir dari state saat mode tambah atau edit baru dimuat. */
    private fun isiFormulir(state: StateUiForm) {
        binding.inputJudul.editText?.let { kolom ->
            if (kolom.text?.toString() != state.judul) kolom.setText(state.judul)
        }
        binding.inputMataKuliah.editText?.let { kolom ->
            if (kolom.text?.toString() != state.mataKuliah) {
                if (kolom is MaterialAutoCompleteTextView) {
                    kolom.setText(state.mataKuliah, false)
                } else {
                    kolom.setText(state.mataKuliah)
                }
            }
        }
        binding.inputCatatan.editText?.let { kolom ->
            if (kolom.text?.toString() != state.catatan) kolom.setText(state.catatan)
        }
        binding.grupKategori.check(
            when (state.kategori) {
                Tugas.KATEGORI_KELOMPOK -> R.id.chipKategoriKelompok
                Tugas.KATEGORI_PRAKTIKUM -> R.id.chipKategoriPraktikum
                Tugas.KATEGORI_KUIS -> R.id.chipKategoriKuis
                Tugas.KATEGORI_UTS_UAS -> R.id.chipKategoriUtsUas
                else -> R.id.chipKategoriIndividu
            }
        )
        binding.grupPrioritas.check(
            when (state.prioritas) {
                Tugas.PRIORITAS_TINGGI -> R.id.tombolPrioritasTinggi
                Tugas.PRIORITAS_RENDAH -> R.id.tombolPrioritasRendah
                else -> R.id.tombolPrioritasSedang
            }
        )
        binding.chipPengingatPas.isChecked = state.pengingatMenit.contains(Tugas.PENGINGAT_SAAT_TENGGAT)
        binding.chipPengingat30Menit.isChecked = state.pengingatMenit.contains(Tugas.PENGINGAT_30_MENIT)
        binding.chipPengingat2Jam.isChecked = state.pengingatMenit.contains(Tugas.PENGINGAT_2_JAM)
        binding.chipPengingat1Hari.isChecked = state.pengingatMenit.contains(Tugas.PENGINGAT_1_HARI)
        binding.sakelarNotifManual.isChecked = state.notifManualAktif
    }

    /** Menampilkan atau menyembunyikan kartu pratinjau gambar lampiran beserta tombol hapus. */
    private fun tampilkanLampiran(uriLampiran: String?) {
        val ada = !uriLampiran.isNullOrBlank()
        binding.gambarLampiran.isVisible = ada
        binding.tombolHapusLampiran.isVisible = ada
        binding.teksBelumAdaLampiran.isVisible = !ada
        binding.gambarLampiran.tampilkanGambarLokal(lifecycleScope, uriLampiran)
    }

    /** Menampilkan pesan kesalahan validasi pada kolom judul, mata kuliah, tanggal, dan notif manual. */
    private fun tampilkanKesalahan(kesalahan: Map<BidangForm, KesalahanValidasi>) {
        binding.inputJudul.error = kesalahan[BidangForm.JUDUL]?.let { getString(pesanValidasi(it)) }
        binding.inputMataKuliah.error = kesalahan[BidangForm.MATA_KULIAH]
            ?.let { getString(pesanValidasi(it)) }
        binding.inputTanggal.error = kesalahan[BidangForm.TANGGAL]
            ?.let { getString(pesanValidasi(it)) }
        binding.inputJam.error = kesalahan[BidangForm.JAM]?.let { getString(pesanValidasi(it)) }

        val errManual = kesalahan[BidangForm.NOTIF_MANUAL]
        binding.teksErrorNotifManual.isVisible = errManual != null
        binding.teksErrorNotifManual.text = errManual?.let { getString(pesanValidasi(it)) }
    }

    /** Membuka dialog pemilih tanggal untuk tenggat tugas atau pengingat manual. */
    private fun pilihTanggal(untukManual: Boolean) {
        val state = viewModel.stateUi.value
        val awalWaktu = if (untukManual) state.tanggalNotifManual else state.tanggal
        val kalender = Calendar.getInstance().apply {
            timeInMillis = awalWaktu ?: System.currentTimeMillis()
        }
        DatePickerDialog(
            this,
            { _, tahun, bulan, hari ->
                val dipilih = Calendar.getInstance().apply {
                    set(Calendar.YEAR, tahun)
                    set(Calendar.MONTH, bulan)
                    set(Calendar.DAY_OF_MONTH, hari)
                }.timeInMillis.let(Waktu::awalHari)
                if (untukManual) viewModel.ubahTanggalNotifManual(dipilih)
                else viewModel.ubahTanggal(dipilih)
            },
            kalender.get(Calendar.YEAR),
            kalender.get(Calendar.MONTH),
            kalender.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = Waktu.awalHari(System.currentTimeMillis())
        }.show()
    }

    /** Membuka dialog pemilih jam 24-jam untuk tenggat tugas atau pengingat manual. */
    private fun pilihJam(untukManual: Boolean) {
        val state = viewModel.stateUi.value
        val jamAwal = if (untukManual) (state.jamNotifManual ?: 19) else (state.jam ?: 23)
        val menitAwal = if (untukManual) (state.menitNotifManual ?: 0) else (state.menit ?: 59)
        TimePickerDialog(
            this,
            { _, jam, menit ->
                if (untukManual) viewModel.ubahJamNotifManual(jam, menit)
                else viewModel.ubahJam(jam, menit)
            },
            jamAwal,
            menitAwal,
            true
        ).show()
    }

    /** Menyimpan path berkas kamera sementara agar aman saat Activity dibuat ulang. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KUNCI_KAMERA, berkasKamera?.first?.absolutePath ?: jalurKameraTertunda)
    }

    /** Menyiapkan file sementara FileProvider dan meluncurkan aplikasi kamera perangkat. */
    private fun ambilDariKamera() {
        val berkas = PenyimpanGambar.buatBerkasKamera(this)
        berkasKamera = berkas
        jalurKameraTertunda = berkas.first.absolutePath
        runCatching { ambilFoto.launch(berkas.second) }.onFailure {
            berkasKamera = null
            jalurKameraTertunda = null
            berkas.first.delete()
            Toast.makeText(this, R.string.lampiran_gagal, Toast.LENGTH_SHORT).show()
        }
    }

    /** Mengompres gambar dari URI terpilih di IO thread lalu menyimpannya ke state lampiran. */
    private fun prosesLampiran(uri: Uri, berkasKameraSementara: File? = null) {
        lifecycleScope.launch {
            val tersimpan = withContext(Dispatchers.IO) {
                try {
                    PenyimpanGambar.simpanDariUri(this@TambahEditTugasActivity, uri)
                } finally {
                    berkasKameraSementara?.delete()
                }
            }
            if (tersimpan == null) {
                Toast.makeText(this@TambahEditTugasActivity, R.string.lampiran_gagal, Toast.LENGTH_SHORT)
                    .show()
            } else {
                viewModel.ubahLampiran(tersimpan)
            }
        }
    }

    /** Menutup papan ketik lunak dari view yang sedang memegang fokus. */
    private fun sembunyikanPapanKetik() {
        val fokus = currentFocus ?: return
        getSystemService(Context.INPUT_METHOD_SERVICE)
            ?.let { it as InputMethodManager }
            ?.hideSoftInputFromWindow(fokus.windowToken, 0)
    }

    companion object {
        const val EKSTRA_ID_TUGAS = "ekstra_id_tugas_form"
        private const val KUNCI_KAMERA = "kunci_kamera_tertunda"
    }
}

