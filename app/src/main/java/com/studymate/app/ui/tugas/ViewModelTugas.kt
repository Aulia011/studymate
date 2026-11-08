package com.studymate.app.ui.tugas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.util.FilterTugas
import com.studymate.app.util.PenyaringTugas
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.util.UrutanTugas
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

/** Event satu kali pada halaman daftar tugas untuk menampilkan Toast umpan balik. */
enum class EventTugas {
    TUGAS_DIHAPUS,
    DITANDAI_SELESAI,
    DIBUKA_KEMBALI,
    GAGAL_MENGUBAH
}

/** Snapshot state UI halaman daftar tugas beserta kriteria saring dan urut aktif. */
data class StateUiTugas(
    val sedangMemuat: Boolean = true,
    val semuaTugas: List<Tugas> = emptyList(),
    val daftarTampil: List<Tugas> = emptyList(),
    val kataKunci: String = "",
    val filter: FilterTugas = FilterTugas.SEMUA,
    val urutan: UrutanTugas = UrutanTugas.TENGGAT_TERDEKAT,
    val jumlahAktif: Int = 0,
    val pesanKesalahan: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel daftar tugas dengan penyaringan, pencarian, pengurutan di background thread, dan SavedState. */
class ViewModelTugas(
    private val repositoriTugas: TugasRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiTugas())
    val stateUi: StateFlow<StateUiTugas> = _stateUi.asStateFlow()

    private val _event = MutableStateFlow<EventTugas?>(null)
    val event: StateFlow<EventTugas?> = _event.asStateFlow()

    private var pekerjaanMuatan: Job? = null
    private var semuaTugas: List<Tugas> = emptyList()

    init {
        muatData()
    }

    /** Mengamati daftar tugas pengguna dan memproses saring/cari/urut di dispatcher Default. */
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
                    _stateUi.update { state ->
                        state.copy(
                            sedangMemuat = false,
                            semuaTugas = daftar,
                            daftarTampil = PenyaringTugas.proses(
                                daftar,
                                state.kataKunci,
                                state.filter,
                                state.urutan
                            ),
                            jumlahAktif = daftar.count { tugas -> !tugas.sudahSelesai },
                            pesanKesalahan = false
                        )
                    }
                }
        }
    }

    /** Memperbarui kata kunci pencarian tugas dan menyimpannya ke [SavedStateHandle]. */
    fun ubahKataKunci(kataKunci: String) {
        _stateUi.update { state ->
            state.copy(
                kataKunci = kataKunci,
                daftarTampil = PenyaringTugas.proses(
                    semuaTugas,
                    kataKunci,
                    state.filter,
                    state.urutan
                )
            )
        }
    }

    /** Memperbarui filter kategori/status aktif dan menyimpannya ke [SavedStateHandle]. */
    fun ubahFilter(filter: FilterTugas) {
        _stateUi.update { state ->
            state.copy(
                filter = filter,
                daftarTampil = PenyaringTugas.proses(
                    semuaTugas,
                    state.kataKunci,
                    filter,
                    state.urutan
                )
            )
        }
    }

    /** Mengubah kriteria pengurutan daftar tugas dan menyimpannya ke [SavedStateHandle]. */
    fun ubahUrutan(urutan: UrutanTugas) {
        _stateUi.update { state ->
            state.copy(
                urutan = urutan,
                daftarTampil = PenyaringTugas.proses(
                    semuaTugas,
                    state.kataKunci,
                    state.filter,
                    urutan
                )
            )
        }
    }

    /** Mengubah status selesai tugas di repositori serta menjadwalkan ulang atau membatalkan alarmnya. */
    fun ubahStatusSelesai(tugas: Tugas, selesai: Boolean) {
        val uid = repositoriAutentikasi.uidSaatIni() ?: return
        viewModelScope.launch {
            try {
                val tugasDiperbarui = withContext(Dispatchers.IO) {
                    repositoriTugas.ubahStatusSelesai(uid, tugas, selesai)
                }
                if (selesai) {
                    penjadwalPengingat.batalkanTugas(tugas.id)
                } else {
                    penjadwalPengingat.jadwalkanTugas(tugasDiperbarui)
                }
                _event.value = if (selesai) EventTugas.DITANDAI_SELESAI else EventTugas.DIBUKA_KEMBALI
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventTugas.GAGAL_MENGUBAH
            }
        }
    }

    /** Menghapus tugas dari repositori, membatalkan alarmnya, dan menghapus berkas lampiran lokal. */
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

    /** Mereset event UI setelah ditangani oleh fragment. */
    fun eventDitangani() {
        _event.value = null
    }
}

