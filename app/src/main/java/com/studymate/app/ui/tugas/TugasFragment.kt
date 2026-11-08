package com.studymate.app.ui.tugas

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.FragmentTugasBinding
import com.studymate.app.ui.detail.DetailTugasActivity
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.util.FilterTugas
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.util.UrutanTugas
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch

/** Fragment daftar tugas dengan pencarian real-time, filter chip, pengurutan, dan toggle selesai. */
class TugasFragment : Fragment(R.layout.fragment_tugas) {

    private var _binding: FragmentTugasBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ViewModelTugas by viewModels {
        PabrikViewModel {
            val wadah = requireContext().wadahAplikasi
            ViewModelTugas(
                wadah.tugasRepository,
                wadah.repositoriAutentikasi,
                wadah.penjadwalPengingat
            )
        }
    }

    private val adapter by lazy {
        AdapterTugas(
            saatDiklik = { tugas -> bukaDetail(tugas.id) },
            saatStatusDiubah = { tugas, selesai ->
                viewModel.ubahStatusSelesai(tugas, selesai)
            },
            saatTekanLama = ::konfirmasiHapus
        )
    }

    /** Menyiapkan RecyclerView tugas, kolom pencarian, chip filter, tombol urutkan, dan kolektor state. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentTugasBinding.bind(view)

        binding.daftarTugas.setItemViewCacheSize(12)
        binding.daftarTugas.adapter = adapter
        binding.inputCari.editText?.doAfterTextChanged {
            viewModel.ubahKataKunci(it?.toString().orEmpty())
        }
        binding.grupFilter.setOnCheckedStateChangeListener { group, idTerpilih ->
            group.umpanBalikKetuk()
            val filter = when (idTerpilih.firstOrNull()) {
                R.id.chipBelumSelesai -> FilterTugas.BELUM_SELESAI
                R.id.chipSelesai -> FilterTugas.SELESAI
                R.id.chipIndividu -> FilterTugas.INDIVIDU
                R.id.chipKelompok -> FilterTugas.KELOMPOK
                else -> FilterTugas.SEMUA
            }
            viewModel.ubahFilter(filter)
        }
        binding.tombolUrutkan.setOnClickListener {
            it.umpanBalikKetuk()
            tampilkanPilihanUrutan()
        }
        binding.statusData.tombolAksiStatus.text = getString(R.string.coba_lagi)
        binding.statusData.tombolAksiStatus.setOnClickListener { viewModel.muatData() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.stateUi.collect(::tampilkanState) }
                launch { viewModel.event.collect(::tampilkanEvent) }
            }
        }
    }

    /** Menyinkronkan daftar tampil, kondisi loading/kosong/error, filter chip, dan label urutan. */
    private fun tampilkanState(state: StateUiTugas) {
        adapter.submitList(state.daftarTampil)
        binding.teksJumlahAktif.text = getString(R.string.tugas_aktif, state.jumlahAktif)
        binding.tombolUrutkan.text = getString(
            when (state.urutan) {
                UrutanTugas.TENGGAT_TERDEKAT -> R.string.urutkan_deadline
                UrutanTugas.PRIORITAS_TERTINGGI -> R.string.urutkan_prioritas
                UrutanTugas.JUDUL_A_Z -> R.string.urutkan_judul
            }
        )
        sinkronkanKataKunci(state.kataKunci)
        sinkronkanFilter(state.filter)

        when {
            state.sedangMemuat -> {
                binding.daftarTugas.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            state.pesanKesalahan -> {
                binding.daftarTugas.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
                binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
                binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
                binding.statusData.tombolAksiStatus.isVisible = true
            }
            state.daftarTampil.isEmpty() -> {
                binding.daftarTugas.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_kosong_tugas)
                val adaPenyaring = state.kataKunci.isNotBlank() ||
                    state.filter != FilterTugas.SEMUA
                binding.statusData.teksJudulStatus.setText(
                    if (adaPenyaring) {
                        R.string.state_kosong_pencarian_judul
                    } else {
                        R.string.state_kosong_tugas_judul
                    }
                )
                binding.statusData.teksPesanStatus.setText(
                    if (adaPenyaring) {
                        R.string.state_kosong_pencarian_pesan
                    } else {
                        R.string.state_kosong_tugas_pesan
                    }
                )
                binding.statusData.tombolAksiStatus.isVisible = false
            }
            else -> {
                binding.daftarTugas.isVisible = true
                binding.statusData.root.isVisible = false
            }
        }
    }

    /** Menjaga teks kolom cari tetap sinkron dengan state ViewModel tanpa memicu loop listener. */
    private fun sinkronkanKataKunci(kataKunci: String) {
        val editTeks = binding.inputCari.editText ?: return
        if (editTeks.text?.toString() != kataKunci) {
            editTeks.setText(kataKunci)
            editTeks.setSelection(kataKunci.length)
        }
    }

    /** Menyinkronkan chip filter aktif sesuai enum [FilterTugas] pada state. */
    private fun sinkronkanFilter(filter: FilterTugas) {
        val idChip = when (filter) {
            FilterTugas.SEMUA -> R.id.chipSemua
            FilterTugas.BELUM_SELESAI -> R.id.chipBelumSelesai
            FilterTugas.SELESAI -> R.id.chipSelesai
            FilterTugas.INDIVIDU -> R.id.chipIndividu
            FilterTugas.KELOMPOK -> R.id.chipKelompok
        }
        if (binding.grupFilter.checkedChipId != idChip) {
            binding.grupFilter.check(idChip)
        }
    }

    /** Menampilkan pesan Toast untuk aksi penyelesaian atau penghapusan tugas. */
    private fun tampilkanEvent(event: EventTugas?) {
        val pesan = when (event) {
            EventTugas.TUGAS_DIHAPUS -> R.string.tugas_dihapus
            EventTugas.DITANDAI_SELESAI -> R.string.tugas_ditandai_selesai
            EventTugas.DIBUKA_KEMBALI -> R.string.tugas_dibuka_kembali
            EventTugas.GAGAL_MENGUBAH -> R.string.gagal_memperbarui
            null -> return
        }
        Toast.makeText(requireContext(), pesan, Toast.LENGTH_SHORT).show()
        viewModel.eventDitangani()
    }

    /** Menampilkan dialog pilihan kriteria pengurutan daftar tugas (deadline, prioritas, judul). */
    private fun tampilkanPilihanUrutan() {
        val daftarOpsi = arrayOf(
            getString(R.string.urutkan_deadline),
            getString(R.string.urutkan_prioritas),
            getString(R.string.urutkan_judul)
        )
        val urutanSekarang = viewModel.stateUi.value.urutan
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.urutkan)
            .setSingleChoiceItems(daftarOpsi, urutanSekarang.ordinal) { dialog, pilihan ->
                viewModel.ubahUrutan(UrutanTugas.values()[pilihan])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    /** Menampilkan dialog konfirmasi sebelum menghapus satu tugas. */
    private fun konfirmasiHapus(tugas: Tugas) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.hapus_tugas_judul)
            .setMessage(getString(R.string.hapus_tugas_pesan, tugas.judul))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ -> viewModel.hapusTugas(tugas) }
            .show()
    }

    /** Membuka layar [DetailTugasActivity] untuk tugas terpilih. */
    private fun bukaDetail(idTugas: String) {
        startActivity(
            Intent(requireContext(), DetailTugasActivity::class.java)
                .putExtra(DetailTugasActivity.EKSTRA_ID_TUGAS, idTugas)
        )
        activity?.transisiMasukHalus()
    }

    /** Melepas adapter RecyclerView dan membersihkan referensi binding view. */
    override fun onDestroyView() {
        super.onDestroyView()
        binding.daftarTugas.adapter = null
        _binding = null
    }
}

