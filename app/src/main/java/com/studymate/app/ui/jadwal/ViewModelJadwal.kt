package com.studymate.app.ui.jadwal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.JadwalRepository
import com.studymate.app.data.repository.RepositoriAutentikasi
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

/** Event satu kali pada halaman jadwal untuk umpan balik penghapusan atau error. */
enum class EventJadwal {
    JADWAL_DIHAPUS,
    GAGAL_MENGUBAH
}

/** State UI daftar jadwal kuliah berdasarkan hari terpilih. */
data class StateUiJadwal(
    val sedangMemuat: Boolean = true,
    val hariTerpilih: Int = Waktu.hariIso(),
    val daftarTampil: List<JadwalKuliah> = emptyList(),
    val pesanKesalahan: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel daftar jadwal kuliah yang menyaring kelas per hari ISO dan mengelola penghapusan. */
class ViewModelJadwal(
    private val jadwalRepository: JadwalRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiJadwal())
    val stateUi: StateFlow<StateUiJadwal> = _stateUi.asStateFlow()

    private val _event = MutableStateFlow<EventJadwal?>(null)
    val event: StateFlow<EventJadwal?> = _event.asStateFlow()

    private var pekerjaanMuatan: Job? = null
    private var semuaJadwal: List<JadwalKuliah> = emptyList()

    init {
        muatData()
    }

    /** Mengamati daftar jadwal kuliah pengguna dan menyaringnya sesuai hari terpilih. */
    fun muatData() {
        pekerjaanMuatan?.cancel()
        pekerjaanMuatan = viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, pesanKesalahan = false) }
            repositoriAutentikasi.uidAktif()
                .flatMapLatest { uid ->
                    if (uid.isNullOrBlank()) flowOf(emptyList())
                    else jadwalRepository.amatiJadwalPengguna(uid)
                }
                .catch {
                    _stateUi.update { it.copy(sedangMemuat = false, pesanKesalahan = true) }
                }
                .collect { daftar ->
                    semuaJadwal = daftar
                    _stateUi.update { state ->
                        state.copy(
                            sedangMemuat = false,
                            daftarTampil = daftar
                                .filter { it.hari == state.hariTerpilih }
                                .sortedBy { it.jamMulaiMenit },
                            pesanKesalahan = false
                        )
                    }
                }
        }
    }

    /** Mengubah filter hari aktif (1=Senin..7=Minggu) dan menyegarkan daftar jadwal tampil. */
    fun pilihHari(hariIso: Int) {
        _stateUi.update { state ->
            state.copy(
                hariTerpilih = hariIso,
                daftarTampil = semuaJadwal
                    .filter { it.hari == hariIso }
                    .sortedBy { it.jamMulaiMenit }
            )
        }
    }

    /** Menghapus jadwal kuliah terpilih dan membatalkan alarm pengingat mingguannya. */
    fun hapusJadwal(jadwal: JadwalKuliah) {
        val uid = repositoriAutentikasi.uidSaatIni() ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    jadwalRepository.hapusJadwal(uid, jadwal.id)
                }
                penjadwalPengingat.batalkanJadwal(jadwal.id)
                _event.value = EventJadwal.JADWAL_DIHAPUS
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventJadwal.GAGAL_MENGUBAH
            }
        }
    }

    /** Mereset event UI setelah ditangani oleh fragment. */
    fun eventDitangani() {
        _event.value = null
    }
}

