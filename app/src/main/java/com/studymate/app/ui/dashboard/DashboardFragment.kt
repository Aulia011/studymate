package com.studymate.app.ui.dashboard

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.studymate.app.R
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.FragmentDashboardBinding
import com.studymate.app.databinding.ItemJadwalRingkasBinding
import com.studymate.app.databinding.ItemTugasRingkasBinding
import com.studymate.app.ui.detail.DetailTugasActivity
import com.studymate.app.ui.jadwal.TambahEditJadwalActivity
import com.studymate.app.ui.umum.animasikanMuncul
import com.studymate.app.ui.umum.labelPrioritas
import com.studymate.app.ui.umum.tampilkanAvatar
import com.studymate.app.ui.umum.teksSisaWaktu
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.warnaTeksPrioritas
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.util.Waktu
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch
import java.util.Calendar

/** Fragment beranda yang menampilkan sapaan, ringkasan statistik, kuliah hari ini, dan deadline terdekat. */
class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private var kuliahTerakhir: List<JadwalKuliah>? = null
    private var deadlineTerakhir: List<Tugas>? = null

    private val viewModel: ViewModelDashboard by viewModels {
        PabrikViewModel {
            val wadah = requireContext().wadahAplikasi
            ViewModelDashboard(
                wadah.tugasRepository,
                wadah.jadwalRepository,
                wadah.repositoriAutentikasi
            )
        }
    }

    /** Menghubungkan binding, tombol coba lagi/lihat semua, dan kolektor state UI. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentDashboardBinding.bind(view)

        binding.statusData.tombolAksiStatus.setOnClickListener { viewModel.muatData() }
        binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
        binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
        binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)

        binding.tombolLihatSemua.setOnClickListener {
            requireActivity().findViewById<BottomNavigationView>(R.id.navigasiBawah)
                ?.selectedItemId = R.id.menuTugas
        }
        binding.tombolLihatJadwal.setOnClickListener {
            requireActivity().findViewById<BottomNavigationView>(R.id.navigasiBawah)
                ?.selectedItemId = R.id.menuJadwal
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateUi.collect(::tampilkanState)
            }
        }
    }

    /** Mengatur visibilitas loading, pesan error, atau konten utama beranda. */
    private fun tampilkanState(state: StateUiDashboard) {
        binding.gulirDashboard.isVisible = !state.sedangMemuat && !state.pesanKesalahan
        when {
            state.sedangMemuat -> {
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            state.pesanKesalahan -> {
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.tombolAksiStatus.isVisible = true
            }
            else -> {
                val baruTampil = binding.statusData.root.isVisible
                binding.statusData.root.isVisible = false
                tampilkanKonten(state)
                if (baruTampil) {
                    binding.wadahAvatarDashboard.animasikanMuncul(0)
                    binding.kartuRingkasan.animasikanMuncul(1)
                    binding.wadahKuliahHariIni.animasikanMuncul(2)
                    binding.wadahDeadline.animasikanMuncul(3)
                }
            }
        }
    }

    /** Mengisi kartu sapaan, statistik, daftar kuliah hari ini, dan daftar deadline mendesak secara selektif. */
    private fun tampilkanKonten(state: StateUiDashboard) {
        val pengguna = state.pengguna
        if (pengguna == null) {
            binding.teksSapaan.text = getString(sapaanSekarang())
            binding.teksProgramStudi.isVisible = false
            tampilkanAvatar(
                binding.gambarAvatarDashboard,
                binding.avatarDashboard,
                null,
                "..."
            )
        } else {
            val namaDepan = pengguna.namaLengkap.substringBefore(" ")
            binding.teksSapaan.text = getString(
                R.string.sapaan_pengguna,
                getString(sapaanSekarang()),
                namaDepan
            )
            binding.teksProgramStudi.isVisible = true
            binding.teksProgramStudi.text = getString(
                R.string.dashboard_subjudul,
                pengguna.semester,
                pengguna.programStudi
            )
            tampilkanAvatar(
                binding.gambarAvatarDashboard,
                binding.avatarDashboard,
                pengguna.fotoProfil,
                pengguna.inisial,
                viewLifecycleOwner.lifecycleScope
            )
        }

        binding.teksJumlahMendatang.text = state.jumlahMendatang.toString()
        binding.teksJumlahTerlambat.text = state.jumlahTerlambat.toString()
        binding.teksJumlahSelesai.text = state.jumlahSelesai.toString()

        if (kuliahTerakhir != state.kuliahHariIni) {
            kuliahTerakhir = state.kuliahHariIni
            binding.wadahKuliahHariIni.removeAllViews()
            binding.teksKosongKuliahHariIni.isVisible = state.kuliahHariIni.isEmpty()
            state.kuliahHariIni.forEach { jadwal ->
                val item = ItemJadwalRingkasBinding.inflate(
                    layoutInflater,
                    binding.wadahKuliahHariIni,
                    false
                )
                item.teksJamKuliah.text = "${Waktu.formatMenitHarian(jadwal.jamMulaiMenit)} - ${Waktu.formatMenitHarian(jadwal.jamSelesaiMenit)}"
                item.teksMatkulRingkas.text = jadwal.namaMataKuliah
                item.teksRuangRingkas.text = jadwal.ruangan
                item.root.setOnClickListener { view ->
                    view.umpanBalikKetuk()
                    startActivity(
                        Intent(requireContext(), TambahEditJadwalActivity::class.java)
                            .putExtra(TambahEditJadwalActivity.EKSTRA_ID_JADWAL, jadwal.id)
                    )
                    activity?.transisiMasukHalus()
                }
                binding.wadahKuliahHariIni.addView(item.root)
            }
        }

        if (deadlineTerakhir != state.deadlineTerdekat) {
            deadlineTerakhir = state.deadlineTerdekat
            val sekarang = System.currentTimeMillis()
            binding.wadahDeadline.removeAllViews()
            binding.teksKosongDeadline.isVisible = state.deadlineTerdekat.isEmpty()
            state.deadlineTerdekat.forEach { tugas ->
                val item = ItemTugasRingkasBinding.inflate(
                    layoutInflater,
                    binding.wadahDeadline,
                    false
                )
                item.teksJudul.text = tugas.judul
                item.teksMataKuliah.text = tugas.namaMataKuliah
                item.teksPrioritas.text = getString(labelPrioritas(tugas.prioritas))
                val warnaPrioritas = ContextCompat.getColor(
                    requireContext(),
                    warnaTeksPrioritas(tugas.prioritas)
                )
                item.teksPrioritas.setTextColor(warnaPrioritas)
                ViewCompat.setBackgroundTintList(
                    item.titikPrioritas,
                    ColorStateList.valueOf(warnaPrioritas)
                )
                item.teksSisaWaktu.text = teksSisaWaktu(
                    requireContext(),
                    tugas.tenggatWaktu,
                    sekarang
                )
                item.root.setOnClickListener { bukaDetail(tugas.id) }
                binding.wadahDeadline.addView(item.root)
            }
        }
    }

    /** Membuka layar [DetailTugasActivity] untuk tugas yang diketuk pengguna. */
    private fun bukaDetail(idTugas: String) {
        view?.umpanBalikKetuk()
        startActivity(
            Intent(requireContext(), DetailTugasActivity::class.java)
                .putExtra(DetailTugasActivity.EKSTRA_ID_TUGAS, idTugas)
        )
        activity?.transisiMasukHalus()
    }

    /** Mengembalikan resource string sapaan sesuai jam lokal saat ini. */
    private fun sapaanSekarang(): Int {
        val jam = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (jam) {
            in 4..10 -> R.string.sapaan_pagi
            in 11..14 -> R.string.sapaan_siang
            in 15..17 -> R.string.sapaan_sore
            else -> R.string.sapaan_malam
        }
    }

    /** Membersihkan cache tampilan dan referensi binding saat view fragment dihancurkan. */
    override fun onDestroyView() {
        super.onDestroyView()
        kuliahTerakhir = null
        deadlineTerakhir = null
        _binding = null
    }
}

