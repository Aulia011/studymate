package com.studymate.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.model.Pengguna
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.repository.JadwalRepository
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Snapshot state UI halaman beranda berisi statistik tugas, deadline mendesak, dan kuliah hari ini. */
data class StateUiDashboard(
    val sedangMemuat: Boolean = true,
    val pengguna: Pengguna? = null,
    val jumlahMendatang: Int = 0,
    val jumlahTerlambat: Int = 0,
    val jumlahSelesai: Int = 0,
    val kuliahHariIni: List<JadwalKuliah> = emptyList(),
    val deadlineTerdekat: List<Tugas> = emptyList(),
    val pesanKesalahan: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel beranda yang menggabungkan stream pengguna, tugas, dan jadwal kuliah di background thread. */
class ViewModelDashboard(
    private val repositoriTugas: TugasRepository,
    private val repositoriJadwal: JadwalRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiDashboard())
    val stateUi: StateFlow<StateUiDashboard> = _stateUi.asStateFlow()

    private var pekerjaanMuatan: Job? = null

    init {
        muatData()
    }

    /** Mengamati aliran profil, tugas, dan jadwal hari ini lalu memetakan ringkasan ke `stateUi`. */
    fun muatData() {
        pekerjaanMuatan?.cancel()
        pekerjaanMuatan = viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, pesanKesalahan = false) }

            launch {
                repositoriAutentikasi.alirkanPenggunaAktif()
                    .catch { /* Tangani error tanpa memblokir stream jadwal/tugas */ }
                    .collect { pengguna ->
                        _stateUi.update { it.copy(pengguna = pengguna) }
                    }
            }

            try {
                repositoriAutentikasi.uidAktif()
                    .flatMapLatest { uid ->
                        if (uid.isNullOrBlank()) {
                            flowOf(Pair(emptyList<Tugas>(), emptyList<JadwalKuliah>()))
                        } else {
                            combine(
                                repositoriTugas.amatiTugasPengguna(uid),
                                repositoriJadwal.amatiJadwalPengguna(uid)
                            ) { daftarTugas, daftarJadwal ->
                                Pair(daftarTugas, daftarJadwal)
                            }
                        }
                    }
                    .map { (daftarTugas, daftarJadwal) ->
                        val sekarang = System.currentTimeMillis()
                        val hariIniIso = Waktu.hariIso(sekarang)
                        var jumlahMendatang = 0
                        var jumlahTerlambat = 0
                        var jumlahSelesai = 0
                        val calonDeadline = ArrayList<Tugas>()

                        for (tugas in daftarTugas) {
                            if (tugas.sudahSelesai) {
                                jumlahSelesai++
                            } else if (tugas.tenggatWaktu >= sekarang) {
                                jumlahMendatang++
                                calonDeadline.add(tugas)
                            } else {
                                jumlahTerlambat++
                            }
                        }

                        val kuliahHariIni = daftarJadwal
                            .filter { j -> j.hari == hariIniIso }
                            .sortedBy { j -> j.jamMulaiMenit }
                        val deadlineTerdekat = calonDeadline
                            .sortedBy { t -> t.tenggatWaktu }
                            .take(3)

                        Triple(
                            Triple(jumlahMendatang, jumlahTerlambat, jumlahSelesai),
                            kuliahHariIni,
                            deadlineTerdekat
                        )
                    }
                    .flowOn(Dispatchers.Default)
                    .catch {
                        _stateUi.update {
                            it.copy(sedangMemuat = false, pesanKesalahan = true)
                        }
                    }
                    .collect { (hitungan, kuliahHariIni, deadlineTerdekat) ->
                        _stateUi.update {
                            it.copy(
                                sedangMemuat = false,
                                jumlahMendatang = hitungan.first,
                                jumlahTerlambat = hitungan.second,
                                jumlahSelesai = hitungan.third,
                                kuliahHariIni = kuliahHariIni,
                                deadlineTerdekat = deadlineTerdekat,
                                pesanKesalahan = false
                            )
                        }
                    }
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _stateUi.update {
                    it.copy(sedangMemuat = false, pesanKesalahan = true)
                }
            }
        }
    }
}

