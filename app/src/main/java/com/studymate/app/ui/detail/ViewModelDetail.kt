package com.studymate.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.util.PenyimpanGambar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State UI layar detail tugas beserta status pemrosesan dan lampiran gambar. */
data class StateUiDetail(
    val sedangMemuat: Boolean = true,
    val tugas: Tugas? = null,
    val gagalMemuat: Boolean = false
)

/** Event satu kali pada layar detail tugas untuk toast dan penutupan layar. */
enum class EventDetail {
    STATUS_DIPERBARUI,
    TUGAS_DIHAPUS,
    GAGAL_MENGUBAH
}

/** ViewModel detail tugas yang memuat tugas, lampiran terpisah, serta aksi selesai/hapus. */
class ViewModelDetail(
    private val idTugas: String,
    private val repositoriTugas: TugasRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiDetail())
    val stateUi: StateFlow<StateUiDetail> = _stateUi.asStateFlow()

    private val _event = MutableStateFlow<EventDetail?>(null)
    val event: StateFlow<EventDetail?> = _event.asStateFlow()

    private var pekerjaanMuatan: Job? = null

    init {
        muatData()
    }

    /** Mengamati data tugas dan melengkapi path/Base64 lampiran secara lazy dari subkoleksi. */
    fun muatData() {
        val uid = repositoriAutentikasi.uidSaatIni()
        if (uid.isNullOrBlank() || idTugas.isBlank()) {
            _stateUi.update { it.copy(sedangMemuat = false, tugas = null, gagalMemuat = true) }
            return
        }

        pekerjaanMuatan?.cancel()
        pekerjaanMuatan = viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, gagalMemuat = false) }
            repositoriTugas.amatiTugasPengguna(uid)
                .map { daftar -> daftar.firstOrNull { it.id == idTugas } }
                .catch {
                    val cadangan = runCatching {
                        withContext(Dispatchers.IO) {
                            repositoriTugas.ambilTugasBerdasarkanId(uid, idTugas)
                        }
                    }.getOrNull()
                    if (cadangan != null && cadangan.idPengguna == uid) {
                        val uriSiap = withContext(Dispatchers.IO) {
                            repositoriTugas.ambilAtauPulihkanLampiran(uid, cadangan)
                        }
                        _stateUi.update {
                            it.copy(
                                sedangMemuat = false,
                                tugas = cadangan.copy(uriLampiran = uriSiap),
                                gagalMemuat = false
                            )
                        }
                    } else {
                        _stateUi.update { it.copy(sedangMemuat = false, gagalMemuat = true) }
                    }
                }
                .collect { tugas ->
                    if (tugas == null || tugas.idPengguna != uid) {
                        _stateUi.update {
                            it.copy(sedangMemuat = false, tugas = null, gagalMemuat = true)
                        }
                        return@collect
                    }
                    val uriLokal = withContext(Dispatchers.IO) {
                        repositoriTugas.ambilAtauPulihkanLampiran(uid, tugas)
                    } ?: tugas.uriLampiran
                    _stateUi.update {
                        it.copy(
                            sedangMemuat = false,
                            tugas = tugas.copy(uriLampiran = uriLokal),
                            gagalMemuat = false
                        )
                    }
                }
        }
    }

    /** Mengubah status selesai tugas beserta pembaruan alarm pengingatnya. */
    fun ubahStatusSelesai(selesai: Boolean) {
        val tugas = _stateUi.value.tugas ?: return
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
                _stateUi.update { it.copy(tugas = diperbarui) }
                _event.value = EventDetail.STATUS_DIPERBARUI
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventDetail.GAGAL_MENGUBAH
            }
        }
    }

    /** Menghapus tugas aktif dari repositori, membatalkan alarm, dan menutup layar detail. */
    fun hapusTugas() {
        val tugas = _stateUi.value.tugas ?: return
        val uid = repositoriAutentikasi.uidSaatIni() ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositoriTugas.hapusTugas(uid, tugas.id)
                    PenyimpanGambar.hapus(tugas.uriLampiran)
                }
                penjadwalPengingat.batalkanTugas(tugas.id)
                _event.value = EventDetail.TUGAS_DIHAPUS
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventDetail.GAGAL_MENGUBAH
            }
        }
    }

    /** Mereset event satu kali setelah ditangani UI. */
    fun eventDitangani() {
        _event.value = null
    }
}

