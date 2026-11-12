package com.studymate.app.ui.profil

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studymate.app.R
import com.studymate.app.data.preferensi.SuaraNotifikasi
import com.studymate.app.databinding.DialogEditProfilBinding
import com.studymate.app.databinding.FragmentProfilBinding
import com.studymate.app.notifikasi.NotifikasiTugas
import com.studymate.app.ui.auth.LoginActivity
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.pesanValidasi
import com.studymate.app.ui.umum.tampilkanAvatar
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Fragment profil pengguna yang mengelola foto profil, data akademik, tema gelap, dan suara notifikasi. */
class ProfilFragment : Fragment(R.layout.fragment_profil) {

    private var _binding: FragmentProfilBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ViewModelProfil by viewModels {
        PabrikViewModel {
            val wadah = requireContext().wadahAplikasi
            ViewModelProfil(
                wadah.repositoriAutentikasi,
                wadah.tugasRepository,
                wadah.pengaturanAplikasi
            )
        }
    }

    private var dialogEdit: AlertDialog? = null
    private var isiDialog: DialogEditProfilBinding? = null
    private var berkasKamera: Pair<File, Uri>? = null
    private var jalurKameraTertunda: String? = null

    private val ambilFotoKamera = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { berhasil ->
        val ctx = context
        val jalurTertunda = jalurKameraTertunda
        val berkas = berkasKamera ?: if (ctx != null && !jalurTertunda.isNullOrBlank()) {
            val f = File(jalurTertunda)
            if (!f.exists()) {
                null
            } else {
                runCatching {
                    f to FileProvider.getUriForFile(ctx, "${ctx.packageName}.berkas", f)
                }.getOrNull()
            }
        } else {
            null
        }
        berkasKamera = null
        jalurKameraTertunda = null
        if (!berhasil || berkas == null) {
            berkas?.first?.delete()
            return@registerForActivityResult
        }
        prosesFotoProfil(berkas.second, berkas.first)
    }

    private val pilihFotoGaleri = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) prosesFotoProfil(uri)
    }

    private val pilihFotoGaleriKonten = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) prosesFotoProfil(uri)
    }

    /** Menghubungkan tombol ubah foto, edit profil, sakelar tema/suara, keluar, dan kolektor state. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        jalurKameraTertunda = savedInstanceState?.getString(KUNCI_KAMERA_PROFIL)
        _binding = FragmentProfilBinding.bind(view)

        binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
        binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
        binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
        binding.statusData.tombolAksiStatus.setOnClickListener { viewModel.muatData() }

        binding.wadahAvatarProfil.pasangEfekTekan()
        binding.wadahAvatarProfil.setOnClickListener {
            it.umpanBalikKetuk()
            bukaDialogPilihFoto()
        }
        binding.tombolUbahFoto.pasangEfekTekan()
        binding.tombolUbahFoto.setOnClickListener {
            it.umpanBalikKetuk()
            bukaDialogPilihFoto()
        }
        binding.tombolEditProfil.pasangEfekTekan()
        binding.tombolEditProfil.setOnClickListener {
            it.umpanBalikKetuk()
            bukaDialogEdit()
        }
        binding.tombolKeluar.pasangEfekTekan()
        binding.tombolKeluar.setOnClickListener {
            it.umpanBalikKetuk()
            konfirmasiKeluar()
        }
        binding.barisTema.setOnClickListener {
            it.umpanBalikKetuk()
            binding.sakelarTema.isChecked = !binding.sakelarTema.isChecked
        }
        binding.barisSuaraNotif.setOnClickListener {
            it.umpanBalikKetuk()
            bukaDialogSuaraNotifikasi()
        }
        binding.tombolUjiSuara.setOnClickListener {
            it.umpanBalikKetuk()
            NotifikasiTugas.putarPratinjau(requireContext(), viewModel.stateUi.value.suaraNotifikasi)
        }
        pasangPendengarTema()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.stateUi.collect(::tampilkanState) }
                launch { viewModel.event.collect(::tampilkanEvent) }
            }
        }
    }

    /** Memasang listener perubahan tema terang/gelap pada komponen switch. */
    private fun pasangPendengarTema() {
        binding.sakelarTema.setOnCheckedChangeListener { _, gelap ->
            viewModel.ubahTema(gelap)
            AppCompatDelegate.setDefaultNightMode(
                if (gelap) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
    }

    /** Merender profil, avatar, ringkasan statistik, tema, suara notifikasi, dan dialog edit. */
    private fun tampilkanState(state: StateUiProfil) {
        when {
            state.sedangMemuat -> {
                binding.gulirProfil.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            state.pesanKesalahan -> {
                binding.gulirProfil.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.tombolAksiStatus.isVisible = true
            }
            else -> {
                binding.gulirProfil.isVisible = true
                binding.statusData.root.isVisible = false
            }
        }

        val pengguna = state.pengguna
        if (pengguna != null) {
            tampilkanAvatar(
                binding.gambarAvatarProfil,
                binding.teksAvatarProfil,
                pengguna.fotoProfil,
                pengguna.inisial,
                viewLifecycleOwner.lifecycleScope
            )
            binding.teksNamaProfil.text = pengguna.namaLengkap
            binding.teksEmailProfil.text = pengguna.email
            binding.teksProgramStudiProfil.text = getString(
                R.string.dashboard_subjudul,
                pengguna.semester,
                pengguna.programStudi
            )
        }
        binding.teksJumlahSelesai.text = state.jumlahSelesai.toString()
        binding.teksJumlahAktif.text = state.jumlahAktif.toString()

        binding.teksSuaraNotifAktif.text = getString(
            when (state.suaraNotifikasi) {
                SuaraNotifikasi.CERAH -> R.string.suara_cerah_nama
                SuaraNotifikasi.LEMBUT -> R.string.suara_lembut_nama
                SuaraNotifikasi.SISTEM -> R.string.suara_sistem_nama
            }
        )

        binding.sakelarTema.setOnCheckedChangeListener(null)
        binding.sakelarTema.isChecked = state.temaGelap
        pasangPendengarTema()

        perbaruiDialog(state)
    }

    /** Menampilkan dialog pilihan nada notifikasi beserta pratinjau audionya. */
    private fun bukaDialogSuaraNotifikasi() {
        val opsiSuara = SuaraNotifikasi.values()
        val labelOpsi = arrayOf(
            getString(R.string.suara_cerah_nama),
            getString(R.string.suara_lembut_nama),
            getString(R.string.suara_sistem_nama)
        )
        var pilihanTerpilih = opsiSuara.indexOf(viewModel.stateUi.value.suaraNotifikasi)
            .coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pilih_suara_notifikasi)
            .setSingleChoiceItems(labelOpsi, pilihanTerpilih) { _, idx ->
                pilihanTerpilih = idx
                val suaraDipilih = opsiSuara[idx]
                NotifikasiTugas.putarPratinjau(requireContext(), suaraDipilih)
            }
            .setNegativeButton(R.string.batal) { _, _ -> NotifikasiTugas.hentikanPratinjau() }
            .setPositiveButton(R.string.simpan) { _, _ ->
                NotifikasiTugas.hentikanPratinjau()
                viewModel.ubahSuaraNotifikasi(opsiSuara[pilihanTerpilih])
            }
            .setOnDismissListener { NotifikasiTugas.hentikanPratinjau() }
            .show()
    }

    /** Menyinkronkan error validasi dan status loading pada dialog edit profil bila sedang terbuka. */
    private fun perbaruiDialog(state: StateUiProfil) {
        val isi = isiDialog ?: return
        if (dialogEdit?.isShowing != true) return

        isi.inputNamaProfil.error = state.kesalahanNama?.let { getString(pesanValidasi(it)) }
        isi.inputProgramStudiProfil.error = state.kesalahanProdi
            ?.let { getString(pesanValidasi(it)) }
        isi.inputSemesterProfil.error = state.kesalahanSemester
            ?.let { getString(pesanValidasi(it)) }

        isi.progresProfil.isVisible = state.sedangMenyimpanProfil
        isi.tombolSimpanProfil.isEnabled = !state.sedangMenyimpanProfil
        isi.tombolBatalProfil.isEnabled = !state.sedangMenyimpanProfil
        isi.inputNamaProfil.isEnabled = !state.sedangMenyimpanProfil
        isi.inputProgramStudiProfil.isEnabled = !state.sedangMenyimpanProfil
        isi.inputSemesterProfil.isEnabled = !state.sedangMenyimpanProfil
    }

    /** Membuka dialog penyuntingan nama, program studi, dan semester pengguna. */
    private fun bukaDialogEdit() {
        val pengguna = viewModel.stateUi.value.pengguna ?: return
        viewModel.hapusKesalahanProfil()

        val isi = DialogEditProfilBinding.inflate(layoutInflater)
        isiDialog = isi

        val daftarProdi = resources.getStringArray(R.array.daftar_program_studi)
        val daftarSemester = resources.getStringArray(R.array.daftar_semester)

        val kolomProdi = isi.inputProgramStudiProfil.editText as? AutoCompleteTextView
        val kolomSemester = isi.inputSemesterProfil.editText as? AutoCompleteTextView

        kolomProdi?.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, daftarProdi)
        )
        kolomProdi?.setText(pengguna.programStudi, false)
        kolomSemester?.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, daftarSemester)
        )
        kolomSemester?.setText(pengguna.semester.toString(), false)
        isi.inputNamaProfil.editText?.setText(pengguna.namaLengkap)

        kolomProdi?.setOnClickListener { kolomProdi.showDropDown() }
        kolomSemester?.setOnClickListener { kolomSemester.showDropDown() }
        isi.tombolBatalProfil.setOnClickListener { dialogEdit?.dismiss() }
        isi.tombolSimpanProfil.setOnClickListener {
            viewModel.simpanProfil(
                isi.inputNamaProfil.editText?.text?.toString().orEmpty(),
                kolomProdi?.text?.toString().orEmpty(),
                kolomSemester?.text?.toString().orEmpty()
            )
        }

        dialogEdit = MaterialAlertDialogBuilder(requireContext())
            .setView(isi.root)
            .setOnDismissListener {
                isiDialog = null
                dialogEdit = null
            }
            .create()
        dialogEdit?.show()
    }

    /** Membuka pilihan sumber foto profil: kamera, galeri, atau hapus foto saat ini. */
    private fun bukaDialogPilihFoto() {
        val punyaFoto = !viewModel.stateUi.value.pengguna?.fotoProfil.isNullOrBlank()
        val opsi = mutableListOf(
            getString(R.string.ambil_foto),
            getString(R.string.pilih_galeri)
        )
        if (punyaFoto) {
            opsi.add(getString(R.string.hapus_foto_profil))
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pilih_foto_profil)
            .setItems(opsi.toTypedArray()) { _, indeks ->
                when (indeks) {
                    0 -> ambilDariKamera()
                    1 -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pilihFotoGaleri.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } else {
                            pilihFotoGaleriKonten.launch("image/*")
                        }
                    }
                    2 -> viewModel.perbaruiFotoProfil(null)
                }
            }
            .show()
    }

    /** Menyimpan path sementara berkas kamera sebelum aktivitas direkonstruksi sistem. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(
            KUNCI_KAMERA_PROFIL,
            berkasKamera?.first?.absolutePath ?: jalurKameraTertunda
        )
    }

    /** Membuat berkas sementara FileProvider dan membuka kamera untuk memotret foto profil. */
    private fun ambilDariKamera() {
        val konteks = requireContext()
        val (berkas, uri) = PenyimpanGambar.buatBerkasKamera(konteks)
        berkasKamera = berkas to uri
        jalurKameraTertunda = berkas.absolutePath
        runCatching { ambilFotoKamera.launch(uri) }.onFailure {
            berkasKamera = null
            jalurKameraTertunda = null
            berkas.delete()
            Toast.makeText(konteks, R.string.gagal_memuat_foto, Toast.LENGTH_SHORT).show()
        }
    }

    /** Mengompres gambar terpilih ke Base64 di background thread lalu mengunggahnya ke profil. */
    private fun prosesFotoProfil(uri: Uri, berkasSementara: File? = null) {
        val konteks = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val base64 = withContext(Dispatchers.IO) {
                try {
                    PenyimpanGambar.encodeAvatarBase64(konteks, uri)
                } finally {
                    berkasSementara?.delete()
                }
            }
            if (base64.isNullOrBlank()) {
                if (isAdded) {
                    Toast.makeText(konteks, R.string.gagal_memuat_foto, Toast.LENGTH_SHORT).show()
                }
            } else {
                viewModel.perbaruiFotoProfil(base64)
            }
        }
    }

    /** Menampilkan dialog konfirmasi sebelum mengeluarkan sesi pengguna dari aplikasi. */
    private fun konfirmasiKeluar() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.keluar_judul)
            .setMessage(R.string.keluar_pesan)
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.ya_keluar) { _, _ -> viewModel.keluar() }
            .show()
    }

    /** Menangani event satu kali seperti toast sukses/gagal dan navigasi kembali ke layar login. */
    private fun tampilkanEvent(event: EventProfil?) {
        when (event) {
            EventProfil.PROFIL_DIPERBARUI -> {
                dialogEdit?.dismiss()
                view?.umpanBalikKonfirmasi()
                Toast.makeText(requireContext(), R.string.profil_diperbarui, Toast.LENGTH_SHORT)
                    .show()
                viewModel.eventDitangani()
            }
            EventProfil.FOTO_DIPERBARUI -> {
                view?.umpanBalikKonfirmasi()
                Toast.makeText(requireContext(), R.string.foto_profil_diperbarui, Toast.LENGTH_SHORT)
                    .show()
                viewModel.eventDitangani()
            }
            EventProfil.FOTO_DIHAPUS -> {
                view?.umpanBalikKetuk()
                Toast.makeText(requireContext(), R.string.foto_profil_dihapus, Toast.LENGTH_SHORT)
                    .show()
                viewModel.eventDitangani()
            }
            EventProfil.GAGAL_MENYIMPAN -> {
                Toast.makeText(requireContext(), R.string.gagal_memperbarui, Toast.LENGTH_SHORT)
                    .show()
                viewModel.eventDitangani()
            }
            EventProfil.SESI_BERAKHIR -> {
                viewModel.eventDitangani()
                val aktivitas = activity ?: return
                if (aktivitas.isFinishing || aktivitas.isDestroyed) return
                val intent = Intent(aktivitas, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                aktivitas.transisiMasukHalus()
                aktivitas.finish()
            }
            null -> Unit
        }
    }

    /** Menghentikan audio pratinjau, menutup dialog edit, dan melepas referensi binding view. */
    override fun onDestroyView() {
        NotifikasiTugas.hentikanPratinjau()
        dialogEdit?.dismiss()
        dialogEdit = null
        isiDialog = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val KUNCI_KAMERA_PROFIL = "kunci_kamera_profil"
    }
}

