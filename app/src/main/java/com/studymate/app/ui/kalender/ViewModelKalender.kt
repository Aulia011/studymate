package com.studymate.app.ui.kalender

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.ui.tugas.EventTugas
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Model satu sel hari pada grid kalender beserta daftar warna titik prioritas tugasnya. */
data class HariKalender(
    val waktu: Long,
    val tanggal: Int,
    val dalamBulan: Boolean,
    val hariIni: Boolean,
    val terpilih: Boolean,
    val akhirPekan: Boolean,
    val jumlahTugas: Int,
    val daftarPrioritas: List<String>,
    val semuaSelesai: Boolean
)

/** Snapshot state UI kalender meliputi periode aktif, tanggal terpilih, sel grid, dan agenda. */
data class StateUiKalender(
    val sedangMemuat: Boolean = true,
    val bulan: Int = 0,
    val tahun: Int = 0,
    val modeMinggu: Boolean = false,
    val tanggalTerpilih: Long = 0L,
    val hari: List<HariKalender> = emptyList(),
    val tugasTanggalTerpilih: List<Tugas> = emptyList(),
    val pesanKesalahan: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel halaman kalender yang menyusun sel mingguan/bulanan dan agenda tugas per tanggal. */
class ViewModelKalender(
    private val repositoriTugas: TugasRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiKalender())
    val stateUi: StateFlow<StateUiKalender> = _stateUi.asStateFlow()

    private val _event = MutableStateFlow<EventTugas?>(null)
    val event: StateFlow<EventTugas?> = _event.asStateFlow()

    private var pekerjaanMuatan: Job? = null
    private var semuaTugas: List<Tugas> = emptyList()
    private var tugasDikelompokkanUntuk: List<Tugas>? = null
    private var cacheTugasPerHari: Map<Long, List<Tugas>> = emptyMap()

    init {
        val hariIni = Waktu.awalHari(System.currentTimeMillis())
        _stateUi.update {
            it.copy(
                tanggalTerpilih = hariIni,
                bulan = Waktu.bulan(hariIni),
                tahun = Waktu.tahun(hariIni)
            )
        }
        muatData()
    }

    /** Mengamati daftar tugas pengguna dan mengelompokkannya berdasarkan awal hari tenggat. */
    fun muatData() {
        pekerjaanMuatan?.cancel()
        pekerjaanMuatan = viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, pesanKesalahan = false) }
            repositoriAutentikasi.uidAktif()
                .flatMapLatest { uid ->
                    if (uid.isNullOrBlank()) flowOf(emptyList())
                    else repositoriTugas.amatiTugasPengguna(uid)
                }
                .catch {
                    _stateUi.update { it.copy(sedangMemuat = false, pesanKesalahan = true) }
                }
                .collect { daftar ->
                    semuaTugas = daftar
                    _stateUi.update {
                        it.copy(sedangMemuat = false, pesanKesalahan = false)
                            .denganIsiKalender(daftar)
                    }
                }
        }
    }

    /** Memilih tanggal baru di kalender dan memperbarui daftar tugas untuk tanggal tersebut. */
    fun pilihTanggal(waktu: Long) {
        val tanggalBaru = Waktu.awalHari(waktu)
        _stateUi.update {
            it.copy(
                tanggalTerpilih = tanggalBaru,
                bulan = Waktu.bulan(tanggalBaru),
                tahun = Waktu.tahun(tanggalBaru)
            ).denganIsiKalender(semuaTugas)
        }
    }

    /** Mengalihkan tampilan kalender antara mode mingguan dan mode bulanan. */
    fun toggleModeKalender() {
        _stateUi.update { state ->
            state.copy(modeMinggu = !state.modeMinggu).denganIsiKalender(semuaTugas)
        }
    }

    /** Memindahkan periode kalender mundur satu minggu atau satu bulan. */
    fun periodeSebelumnya() = geserPeriode(-1)

    /** Memindahkan periode kalender maju satu minggu atau satu bulan. */
    fun periodeBerikutnya() = geserPeriode(1)

    /** Mengembalikan fokus kalender ke tanggal hari ini. */
    fun keHariIni() {
        val hariIni = Waktu.awalHari(System.currentTimeMillis())
        _stateUi.update {
            it.copy(
                bulan = Waktu.bulan(hariIni),
                tahun = Waktu.tahun(hariIni),
                tanggalTerpilih = hariIni
            ).denganIsiKalender(semuaTugas)
        }
    }

    /** Menggeser periode bulan/minggu sebesar [selisih] dan memilih tanggal padanannya. */
    private fun geserPeriode(selisih: Int) {
        _stateUi.update { state ->
            if (state.modeMinggu) {
                val kalender = Calendar.getInstance().apply {
                    timeInMillis = state.tanggalTerpilih
                    add(Calendar.DAY_OF_YEAR, selisih * 7)
                }
                val tanggalBaru = Waktu.awalHari(kalender.timeInMillis)
                state.copy(
                    tanggalTerpilih = tanggalBaru,
                    bulan = Waktu.bulan(tanggalBaru),
                    tahun = Waktu.tahun(tanggalBaru)
                ).denganIsiKalender(semuaTugas)
            } else {
                val bulanBaru = state.bulan + selisih
                val tahunBaru = state.tahun + Math.floorDiv(bulanBaru, 12)
                val bulanNormal = Math.floorMod(bulanBaru, 12)
                val tanggalPertama = Calendar.getInstance().apply {
                    clear()
                    set(tahunBaru, bulanNormal, 1)
                }.timeInMillis
                state.copy(
                    bulan = bulanNormal,
                    tahun = tahunBaru,
                    tanggalTerpilih = tanggalPertama
                ).denganIsiKalender(semuaTugas)
            }
        }
    }

    /** Mengubah status selesai satu tugas dari daftar agenda kalender serta alarm pengingatnya. */
    fun ubahStatusSelesai(tugas: Tugas, selesai: Boolean) {
        val uid = repositoriAutentikasi.uidSaatIni() ?: return
        viewModelScope.launch {
            try {
                val diperbarui = withContext(Dispatchers.IO) {
                    repositoriTugas.ubahStatusSelesai(uid, tugas, selesai)
                }
                if (selesai) {
                    penjadwalPengingat.batalkanTugas(tugas.id)
                } else {
                    penjadwalPengingat.jadwalkanTugas(diperbarui)
                }
                _event.value = if (selesai) EventTugas.DITANDAI_SELESAI else EventTugas.DIBUKA_KEMBALI
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventTugas.GAGAL_MENGUBAH
            }
        }
    }

    /** Menghapus tugas dari repositori dan membatalkan alarm pengingat terkait. */
    fun hapusTugas(tugas: Tugas) {
        val uid = repositoriAutentikasi.uidSaatIni() ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositoriTugas.hapusTugas(uid, tugas.id)
                    PenyimpanGambar.hapus(tugas.uriLampiran)
                }
                penjadwalPengingat.batalkanTugas(tugas.id)
                _event.value = EventTugas.TUGAS_DIHAPUS
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventTugas.GAGAL_MENGUBAH
            }
        }
    }

    /** Mereset event UI setelah ditampilkan kepada pengguna. */
    fun eventDitangani() {
        _event.value = null
    }

    /** Mengelompokkan daftar tugas berdasarkan timestamp awal hari tenggat dan mengurutkan tiap hari. */
    private fun kelompokkanTugas(daftarTugas: List<Tugas>): Map<Long, List<Tugas>> {
        if (daftarTugas === tugasDikelompokkanUntuk) return cacheTugasPerHari
        val hasil = daftarTugas.groupBy { Waktu.awalHari(it.tenggatWaktu) }
        tugasDikelompokkanUntuk = daftarTugas
        cacheTugasPerHari = hasil
        return hasil
    }

    /** Menghitung ulang sel grid 7-kolom, label bulan, dan daftar tugas untuk tanggal terpilih. */
    private fun StateUiKalender.denganIsiKalender(daftarTugas: List<Tugas>): StateUiKalender {
        val tugasPerHari = kelompokkanTugas(daftarTugas)
        val hariIni = Waktu.awalHari(System.currentTimeMillis())

        val (kalMulai, jumlahSel) = if (modeMinggu) {
            val acuan = Calendar.getInstance().apply {
                timeInMillis = if (tanggalTerpilih > 0L) tanggalTerpilih else hariIni
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val jarakSenin = (acuan.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            acuan.add(Calendar.DAY_OF_YEAR, -jarakSenin)
            acuan to 7
        } else {
            val awalBulan = Calendar.getInstance().apply {
                clear()
                set(tahun, bulan, 1)
            }
            val jarakSenin = (awalBulan.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            val hariDiBulan = awalBulan.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalSel = ((jarakSenin + hariDiBulan + 6) / 7) * 7
            awalBulan.add(Calendar.DAY_OF_MONTH, -jarakSenin)
            awalBulan to totalSel
        }

        val daftarHari = buildList(jumlahSel) {
            repeat(jumlahSel) {
                val waktuSel = Waktu.awalHari(kalMulai.timeInMillis)
                val tugasHari = tugasPerHari[waktuSel].orEmpty()
                val aktif = tugasHari.filter { !it.sudahSelesai }
                val semuaSelesai = tugasHari.isNotEmpty() && aktif.isEmpty()
                val daftarPrioritas = if (semuaSelesai) {
                    emptyList()
                } else {
                    aktif.sortedBy { urutanPrioritas(it.prioritas) }
                        .map { it.prioritas }
                        .take(3)
                }
                val hariMinggu = kalMulai.get(Calendar.DAY_OF_WEEK)
                add(
                    HariKalender(
                        waktu = waktuSel,
                        tanggal = kalMulai.get(Calendar.DAY_OF_MONTH),
                        dalamBulan = kalMulai.get(Calendar.MONTH) == bulan &&
                            kalMulai.get(Calendar.YEAR) == tahun,
                        hariIni = Waktu.tanggalSama(waktuSel, hariIni),
                        terpilih = Waktu.tanggalSama(waktuSel, tanggalTerpilih),
                        akhirPekan = hariMinggu == Calendar.SATURDAY || hariMinggu == Calendar.SUNDAY,
                        jumlahTugas = tugasHari.size,
                        daftarPrioritas = daftarPrioritas,
                        semuaSelesai = semuaSelesai
                    )
                )
                kalMulai.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val tugasTerpilih = tugasPerHari[Waktu.awalHari(tanggalTerpilih)]
            .orEmpty()
            .sortedWith(compareBy<Tugas> { it.sudahSelesai }.thenBy { it.tenggatWaktu })

        return copy(hari = daftarHari, tugasTanggalTerpilih = tugasTerpilih)
    }

    /** Mengonversi prioritas string menjadi bobot urut (0 = tinggi, 2 = rendah). */
    private fun urutanPrioritas(prioritas: String): Int = when (prioritas) {
        Tugas.PRIORITAS_TINGGI -> 0
        Tugas.PRIORITAS_SEDANG -> 1
        else -> 2
    }
}
