package com.studymate.app.ui.jadwal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.JadwalRepository
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.Validasi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Penanda bidang input formulir jadwal kuliah untuk penandaan kesalahan validasi. */
enum class BidangFormJadwal {
    MATA_KULIAH,
    JAM_SELESAI,
    RUANGAN
}

/** Snapshot seluruh nilai input dan status penyimpanan formulir jadwal kuliah. */
data class StateUiFormJadwal(
    val dataSiap: Boolean = false,
    val sedangMemuat: Boolean = false,
    val sedangMenyimpan: Boolean = false,
    val namaMataKuliah: String = "",
    val hari: Int = JadwalKuliah.HARI_SENIN,
    val jamMulaiMenit: Int = 8 * 60,
    val jamSelesaiMenit: Int = 10 * 60,
    val ruangan: String = "",
    val dosen: String = "",
    val ingatkanMenitSebelum: Int = 15,
    val kesalahan: Map<BidangFormJadwal, KesalahanValidasi> = emptyMap(),
    val gagalMemuat: Boolean = false,
    val gagalMenyimpan: Boolean = false,
    val berhasil: Boolean = false
)

/** ViewModel formulir tambah/edit jadwal kuliah dengan pemulihan draft melalui `SavedStateHandle`. */
class ViewModelFormJadwal(
    private val savedStateHandle: SavedStateHandle,
    private val idJadwal: String?,
    private val jadwalRepository: JadwalRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiFormJadwal())
    val stateUi: StateFlow<StateUiFormJadwal> = _stateUi.asStateFlow()

    private var jadwalAwal: JadwalKuliah? = null
    private val sedangMengedit: Boolean get() = !idJadwal.isNullOrBlank()

    init {
        muatData()
    }

    /** Memuat jadwal existing pada mode edit atau menyiapkan state awal jadwal baru. */
    fun muatData() {
        if (!sedangMengedit) {
            _stateUi.value = pulihkan(StateUiFormJadwal(dataSiap = true))
            return
        }
        val idTarget = idJadwal ?: return
        val uid = repositoriAutentikasi.uidSaatIni() ?: run {
            _stateUi.update { it.copy(sedangMemuat = false, gagalMemuat = true) }
            return
        }

        viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, gagalMemuat = false) }
            try {
                val jadwal = withContext(Dispatchers.IO) {
                    jadwalRepository.ambilJadwalBerdasarkanId(uid, idTarget)
                }
                if (jadwal == null) {
                    _stateUi.update { it.copy(sedangMemuat = false, gagalMemuat = true) }
                    return@launch
                }
                jadwalAwal = jadwal
                _stateUi.value = pulihkan(StateUiFormJadwal(dataSiap = true), jadwal)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _stateUi.update { it.copy(sedangMemuat = false, gagalMemuat = true) }
            }
        }
    }

    /** Memulihkan draft perubahan formulir jadwal dari [SavedStateHandle] bila tersedia. */
    private fun pulihkan(awal: StateUiFormJadwal, jadwal: JadwalKuliah? = null): StateUiFormJadwal {
        val dasar = jadwal?.let {
            awal.copy(
                namaMataKuliah = it.namaMataKuliah,
                hari = it.hari,
                jamMulaiMenit = it.jamMulaiMenit,
                jamSelesaiMenit = it.jamSelesaiMenit,
                ruangan = it.ruangan,
                dosen = it.dosen.orEmpty(),
                ingatkanMenitSebelum = it.ingatkanMenitSebelum
            )
        } ?: awal

        if (!savedStateHandle.contains(KUNCI_MATKUL)) return dasar

        return dasar.copy(
            namaMataKuliah = savedStateHandle[KUNCI_MATKUL] ?: dasar.namaMataKuliah,
            hari = savedStateHandle[KUNCI_HARI] ?: dasar.hari,
            jamMulaiMenit = savedStateHandle[KUNCI_MULAI] ?: dasar.jamMulaiMenit,
            jamSelesaiMenit = savedStateHandle[KUNCI_SELESAI] ?: dasar.jamSelesaiMenit,
            ruangan = savedStateHandle[KUNCI_RUANG] ?: dasar.ruangan,
            dosen = savedStateHandle[KUNCI_DOSEN] ?: dasar.dosen,
            ingatkanMenitSebelum = savedStateHandle[KUNCI_INGATKAN] ?: dasar.ingatkanMenitSebelum
        )
    }

    /** Memperbarui nama mata kuliah dan menghapus error validasinya jika ada. */
    fun ubahMataKuliah(nilai: String) {
        savedStateHandle[KUNCI_MATKUL] = nilai
        _stateUi.update { it.copy(namaMataKuliah = nilai) }
        hapusKesalahan(BidangFormJadwal.MATA_KULIAH)
    }

    /** Mengubah kode hari ISO (1-7) untuk jadwal kuliah yang disunting. */
    fun ubahHari(hari: Int) {
        savedStateHandle[KUNCI_HARI] = hari
        _stateUi.update { it.copy(hari = hari) }
    }

    /** Mengubah jam mulai kuliah dan menghapus error validasi jam jika ada. */
    fun ubahJamMulai(jam: Int, menit: Int) {
        val total = jam * 60 + menit
        savedStateHandle[KUNCI_MULAI] = total
        _stateUi.update { it.copy(jamMulaiMenit = total) }
        hapusKesalahan(BidangFormJadwal.JAM_SELESAI)
    }

    /** Mengubah jam selesai kuliah dan menghapus error validasi jam jika ada. */
    fun ubahJamSelesai(jam: Int, menit: Int) {
        val total = jam * 60 + menit
        savedStateHandle[KUNCI_SELESAI] = total
        _stateUi.update { it.copy(jamSelesaiMenit = total) }
        hapusKesalahan(BidangFormJadwal.JAM_SELESAI)
    }

    /** Memperbarui nama ruang kuliah dan menghapus error validasi ruangan jika ada. */
    fun ubahRuangan(nilai: String) {
        savedStateHandle[KUNCI_RUANG] = nilai
        _stateUi.update { it.copy(ruangan = nilai) }
        hapusKesalahan(BidangFormJadwal.RUANGAN)
    }

    /** Memperbarui nama dosen pengampu pada state formulir. */
    fun ubahDosen(nilai: String) {
        savedStateHandle[KUNCI_DOSEN] = nilai
        _stateUi.update { it.copy(dosen = nilai) }
    }

    /** Mengubah waktu pengingat kuliah (menit sebelum kelas dimulai, 0 untuk nonaktif). */
    fun ubahIngatkan(menit: Int) {
        savedStateHandle[KUNCI_INGATKAN] = menit
        _stateUi.update { it.copy(ingatkanMenitSebelum = menit) }
    }

    /** Menghapus pesan kesalahan umum pada state formulir jadwal. */
    fun hapusPesanKesalahan() {
        _stateUi.update { it.copy(kesalahan = emptyMap(), gagalMenyimpan = false) }
    }

    /** Memvalidasi kolom jadwal, menyimpan ke repositori, dan menjadwalkan alarm pengingat kuliah. */
    fun simpan() {
        val state = _stateUi.value
        if (state.sedangMenyimpan) return
        val uid = repositoriAutentikasi.uidSaatIni() ?: return

        val kesalahan = buildMap {
            Validasi.periksaMataKuliah(state.namaMataKuliah)?.let {
                put(BidangFormJadwal.MATA_KULIAH, it)
            }
            Validasi.periksaRentangJam(state.jamMulaiMenit, state.jamSelesaiMenit)?.let {
                put(BidangFormJadwal.JAM_SELESAI, it)
            }
            Validasi.periksaRuangan(state.ruangan)?.let {
                put(BidangFormJadwal.RUANGAN, it)
            }
        }

        if (kesalahan.isNotEmpty()) {
            _stateUi.update { it.copy(kesalahan = kesalahan, gagalMenyimpan = false) }
            return
        }

        viewModelScope.launch {
            _stateUi.update {
                it.copy(sedangMenyimpan = true, kesalahan = emptyMap(), gagalMenyimpan = false)
            }
            try {
                val jadwalBaru = JadwalKuliah(
                    id = jadwalAwal?.id.orEmpty(),
                    idPengguna = uid,
                    namaMataKuliah = state.namaMataKuliah.trim(),
                    hari = state.hari,
                    jamMulaiMenit = state.jamMulaiMenit,
                    jamSelesaiMenit = state.jamSelesaiMenit,
                    ruangan = state.ruangan.trim(),
                    dosen = state.dosen.trim().ifBlank { null },
                    ingatkanMenitSebelum = state.ingatkanMenitSebelum
                )
                val tersimpan = withContext(Dispatchers.IO) {
                    jadwalRepository.simpanJadwal(uid, jadwalBaru)
                }
                penjadwalPengingat.jadwalkanJadwal(tersimpan)
                _stateUi.update { it.copy(sedangMenyimpan = false, berhasil = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _stateUi.update { it.copy(sedangMenyimpan = false, gagalMenyimpan = true) }
            }
        }
    }

    /** Menghapus entri kesalahan untuk satu [bidang] pada peta validasi state. */
    private fun hapusKesalahan(bidang: BidangFormJadwal) {
        _stateUi.update { state ->
            if (!state.kesalahan.containsKey(bidang)) state
            else state.copy(kesalahan = state.kesalahan - bidang)
        }
    }

    companion object {
        private const val KUNCI_MATKUL = "jadwal_matkul"
        private const val KUNCI_HARI = "jadwal_hari"
        private const val KUNCI_MULAI = "jadwal_mulai"
        private const val KUNCI_SELESAI = "jadwal_selesai"
        private const val KUNCI_RUANG = "jadwal_ruang"
        private const val KUNCI_DOSEN = "jadwal_dosen"
        private const val KUNCI_INGATKAN = "jadwal_ingatkan"
    }
}

