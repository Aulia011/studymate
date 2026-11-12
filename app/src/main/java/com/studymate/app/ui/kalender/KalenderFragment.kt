package com.studymate.app.ui.kalender

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.FragmentKalenderBinding
import com.studymate.app.ui.detail.DetailTugasActivity
import com.studymate.app.ui.tugas.AdapterTugas
import com.studymate.app.ui.tugas.EventTugas
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.transisiHalus
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

/** Fragment kalender tenggat tugas dengan mode mingguan/bulanan, gestur geser, dan agenda harian. */
class KalenderFragment : Fragment(R.layout.fragment_kalender) {

    private var _binding: FragmentKalenderBinding? = null
    private val binding get() = _binding!!
    private var modeMingguTerakhir: Boolean? = null

    private val viewModel: ViewModelKalender by viewModels {
        PabrikViewModel {
            val wadah = requireContext().wadahAplikasi
            ViewModelKalender(
                wadah.tugasRepository,
                wadah.repositoriAutentikasi,
                wadah.penjadwalPengingat
            )
        }
    }

    private val adapterHari by lazy {
        AdapterHariKalender(saatDiklik = { hari -> viewModel.pilihTanggal(hari.waktu) })
    }

    private val adapterTugas by lazy {
        AdapterTugas(
            saatDiklik = { tugas -> bukaDetail(tugas.id) },
            saatStatusDiubah = { tugas, selesai -> viewModel.ubahStatusSelesai(tugas, selesai) },
            saatTekanLama = ::konfirmasiHapus
        )
    }

    /** Menginisialisasi grid kalender, daftar agenda tanggal, tombol navigasi, dan kolektor state. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentKalenderBinding.bind(view)

        pasangLabelHari()
        binding.daftarHari.layoutManager = GridLayoutManager(requireContext(), 7)
        binding.daftarHari.itemAnimator = null
        binding.daftarHari.setItemViewCacheSize(42)
        binding.daftarHari.adapter = adapterHari
        binding.daftarTugasTanggal.setItemViewCacheSize(12)
        binding.daftarTugasTanggal.adapter = adapterTugas
        binding.daftarTugasTanggal.isNestedScrollingEnabled = true

        pasangGesturGeserKalender()

        binding.tombolBulanSebelumnya.setOnClickListener {
            it.umpanBalikKetuk()
            viewModel.periodeSebelumnya()
        }
        binding.tombolBulanBerikutnya.setOnClickListener {
            it.umpanBalikKetuk()
            viewModel.periodeBerikutnya()
        }
        binding.tombolHariIni.pasangEfekTekan()
        binding.tombolHariIni.setOnClickListener {
            it.umpanBalikKetuk()
            viewModel.keHariIni()
        }
        binding.tombolModeKalender.pasangEfekTekan()
        binding.tombolModeKalender.setOnClickListener {
            it.umpanBalikKetuk()
            viewModel.toggleModeKalender()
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

    /** Mengisi label tujuh kolom nama hari singkat di header kalender. */
    private fun pasangLabelHari() {
        val singkat = resources.getStringArray(R.array.hari_singkat)
        // Minggu [0], Senin [1]..Sabtu [6] -> tampilkan Senin..Minggu
        binding.labelHari1.text = singkat[1]
        binding.labelHari2.text = singkat[2]
        binding.labelHari3.text = singkat[3]
        binding.labelHari4.text = singkat[4]
        binding.labelHari5.text = singkat[5]
        binding.labelHari6.text = singkat[6]
        binding.labelHari7.text = singkat[0]
    }

    @SuppressLint("ClickableViewAccessibility")
    /** Menambahkan deteksi usapan horizontal pada grid kalender untuk berpindah minggu/bulan. */
    private fun pasangGesturGeserKalender() {
        val detektor = GestureDetector(
            requireContext(),
            object : GestureDetector.SimpleOnGestureListener() {
                /** Menggeser periode ke sebelumnya atau berikutnya saat swipe horizontal cukup jauh. */
                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null) return false
                    val dx = e2.x - e1.x
                    val dy = e2.y - e1.y
                    if (abs(dx) > abs(dy) && abs(dx) > 90f && abs(velocityX) > 150f) {
                        binding.daftarHari.umpanBalikKetuk()
                        if (dx < 0) viewModel.periodeBerikutnya() else viewModel.periodeSebelumnya()
                        return true
                    }
                    return false
                }
            }
        )
        binding.daftarHari.setOnTouchListener { _, event ->
            detektor.onTouchEvent(event)
            false
        }
    }

    /** Memperbarui judul bulan, tombol mode mingguan/bulanan, grid hari, dan daftar tugas terpilih. */
    private fun tampilkanState(state: StateUiKalender) {
        if (modeMingguTerakhir != null && modeMingguTerakhir != state.modeMinggu) {
            (binding.daftarHari.parent as? android.view.ViewGroup)?.transisiHalus(150L)
        }
        modeMingguTerakhir = state.modeMinggu

        val namaBulan = resources.getStringArray(R.array.nama_bulan)
        binding.teksBulanTahun.text = getString(
            R.string.bulan_tahun,
            namaBulan[state.bulan],
            state.tahun
        )
        binding.tombolModeKalender.setText(
            if (state.modeMinggu) R.string.kalender_mode_bulan else R.string.kalender_mode_minggu
        )
        binding.tombolBulanSebelumnya.contentDescription = getString(
            if (state.modeMinggu) R.string.kalender_minggu_sebelumnya
            else R.string.kalender_bulan_sebelumnya
        )
        binding.tombolBulanBerikutnya.contentDescription = getString(
            if (state.modeMinggu) R.string.kalender_minggu_berikutnya
            else R.string.kalender_bulan_berikutnya
        )

        adapterHari.submitList(state.hari)
        adapterTugas.submitList(state.tugasTanggalTerpilih)

        binding.teksTanggalTerpilih.text = tanggalLengkap(state.tanggalTerpilih)
        binding.teksJumlahTugasTanggal.text = getString(
            R.string.kalender_jumlah_tugas_hari,
            state.tugasTanggalTerpilih.size
        )
        binding.teksKosongTanggal.isVisible = state.tugasTanggalTerpilih.isEmpty()

        when {
            state.sedangMemuat -> {
                binding.wadahKontenKalender.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = true
                binding.statusData.wadahPesanData.isVisible = false
            }
            state.pesanKesalahan -> {
                binding.wadahKontenKalender.isVisible = false
                binding.statusData.root.isVisible = true
                binding.statusData.progresData.isVisible = false
                binding.statusData.wadahPesanData.isVisible = true
                binding.statusData.gambarStatus.setImageResource(R.drawable.ic_peringatan)
                binding.statusData.teksJudulStatus.setText(R.string.state_error_judul)
                binding.statusData.teksPesanStatus.setText(R.string.state_error_pesan)
                binding.statusData.tombolAksiStatus.isVisible = true
            }
            else -> {
                binding.wadahKontenKalender.isVisible = true
                binding.statusData.root.isVisible = false
            }
        }
    }

    /** Memformat timestamp hari terpilih ke string tanggal lengkap (hari, tanggal bulan tahun). */
    private fun tanggalLengkap(waktu: Long): String {
        if (waktu <= 0L) return ""
        val kalender = Calendar.getInstance().apply { timeInMillis = waktu }
        val namaHari = resources.getStringArray(R.array.hari_panjang)
        val namaBulan = resources.getStringArray(R.array.nama_bulan)
        return getString(
            R.string.tanggal_lengkap,
            namaHari[kalender.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY],
            kalender.get(Calendar.DAY_OF_MONTH),
            namaBulan[kalender.get(Calendar.MONTH)],
            kalender.get(Calendar.YEAR)
        )
    }

    /** Menampilkan pesan Toast untuk aksi penyelesaian atau penghapusan tugas di kalender. */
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

    /** Menampilkan dialog konfirmasi sebelum menghapus tugas dari agenda kalender. */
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

    /** Membersihkan adapter RecyclerView, flag mode, dan referensi binding saat view dihancurkan. */
    override fun onDestroyView() {
        super.onDestroyView()
        modeMingguTerakhir = null
        binding.daftarHari.adapter = null
        binding.daftarTugasTanggal.adapter = null
        _binding = null
    }
}
