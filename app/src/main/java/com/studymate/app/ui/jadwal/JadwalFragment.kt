package com.studymate.app.ui.jadwal

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studymate.app.R
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.databinding.FragmentJadwalBinding
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch

/** Fragment tab jadwal kuliah dengan filter hari dan daftar kelas per hari. */
class JadwalFragment : Fragment(R.layout.fragment_jadwal) {

    private var _binding: FragmentJadwalBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ViewModelJadwal by viewModels {
        PabrikViewModel {
            val wadah = requireContext().wadahAplikasi
            ViewModelJadwal(
                wadah.jadwalRepository,
                wadah.repositoriAutentikasi,
                wadah.penjadwalPengingat
            )
        }
    }

    private val adapter by lazy {
        AdapterJadwal(
            saatDiklik = { jadwal ->
                view?.umpanBalikKetuk()
                startActivity(
                    Intent(requireContext(), TambahEditJadwalActivity::class.java)
                        .putExtra(TambahEditJadwalActivity.EKSTRA_ID_JADWAL, jadwal.id)
                )
                activity?.transisiMasukHalus()
            },
            saatTekanLama = ::konfirmasiHapus
        )
    }

    /** Menyiapkan RecyclerView jadwal, chip filter hari, dan kolektor state UI. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentJadwalBinding.bind(view)

        pasangLabelHari()
        binding.daftarJadwal.setItemViewCacheSize(12)
        binding.daftarJadwal.adapter = adapter
        binding.grupHariKuliah.setOnCheckedStateChangeListener { group, idTerpilih ->
            group.umpanBalikKetuk()
            val hari = when (idTerpilih.firstOrNull()) {
                R.id.chipSelasa -> JadwalKuliah.HARI_SELASA
                R.id.chipRabu -> JadwalKuliah.HARI_RABU
                R.id.chipKamis -> JadwalKuliah.HARI_KAMIS
                R.id.chipJumat -> JadwalKuliah.HARI_JUMAT
                R.id.chipSabtu -> JadwalKuliah.HARI_SABTU
                R.id.chipMinggu -> JadwalKuliah.HARI_MINGGU
                else -> JadwalKuliah.HARI_SENIN
            }
            viewModel.pilihHari(hari)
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

    /** Memasang label singkat nama hari (Sen-Min) ke masing-masing chip filter. */
    private fun pasangLabelHari() {
        val singkat = resources.getStringArray(R.array.hari_singkat)
        // hari_singkat dimulai dari Minggu [0], Senin [1]..Sabtu [6]
        binding.chipSenin.text = singkat[1]
        binding.chipSelasa.text = singkat[2]
        binding.chipRabu.text = singkat[3]
        binding.chipKamis.text = singkat[4]
        binding.chipJumat.text = singkat[5]
        binding.chipSabtu.text = singkat[6]
        binding.chipMinggu.text = singkat[0]
    }

    /** Menyinkronkan chip hari aktif dan visibilitas loading/kosong/daftar jadwal. */
    private fun tampilkanState(state: StateUiJadwal) {
        val chipHari = when (state.hariTerpilih) {
            JadwalKuliah.HARI_SELASA -> R.id.chipSelasa
            JadwalKuliah.HARI_RABU -> R.id.chipRabu
            JadwalKuliah.HARI_KAMIS -> R.id.chipKamis
            JadwalKuliah.HARI_JUMAT -> R.id.chipJumat
            JadwalKuliah.HARI_SABTU -> R.id.chipSabtu
            JadwalKuliah.HARI_MINGGU -> R.id.chipMinggu
            else -> R.id.chipSenin
        }
        if (binding.grupHariKuliah.checkedChipId != chipHari) {
            binding.grupHariKuliah.check(chipHari)
        }

        adapter.submitList(state.daftarTampil)

        when {
            state.sedangMemuat -> {
                binding.daftarJadwal.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            state.pesanKesalahan -> {
                binding.daftarJadwal.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
                binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
                binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
                binding.statusData.tombolAksiStatus.isVisible = true
            }
            state.daftarTampil.isEmpty() -> {
                binding.daftarJadwal.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_jadwal)
                binding.statusData.teksJudulStatus.setText(R.string.state_kosong_jadwal_judul)
                binding.statusData.teksPesanStatus.setText(R.string.state_kosong_jadwal_pesan)
                binding.statusData.tombolAksiStatus.isVisible = false
            }
            else -> {
                binding.daftarJadwal.isVisible = true
                binding.statusData.root.isVisible = false
            }
        }
    }

    /** Menampilkan dialog konfirmasi sebelum menghapus satu jadwal kuliah. */
    private fun konfirmasiHapus(jadwal: JadwalKuliah) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.hapus_jadwal_judul)
            .setMessage(getString(R.string.hapus_jadwal_pesan, jadwal.namaMataKuliah))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ -> viewModel.hapusJadwal(jadwal) }
            .show()
    }

    /** Menampilkan pesan Toast untuk event penghapusan atau kegagalan pembaruan jadwal. */
    private fun tampilkanEvent(event: EventJadwal?) {
        val pesan = when (event) {
            EventJadwal.JADWAL_DIHAPUS -> R.string.jadwal_dihapus
            EventJadwal.GAGAL_MENGUBAH -> R.string.gagal_memperbarui
            null -> return
        }
        Toast.makeText(requireContext(), pesan, Toast.LENGTH_SHORT).show()
        viewModel.eventDitangani()
    }

    /** Melepas adapter RecyclerView dan membersihkan binding view fragment. */
    override fun onDestroyView() {
        super.onDestroyView()
        binding.daftarJadwal.adapter = null
        _binding = null
    }
}

