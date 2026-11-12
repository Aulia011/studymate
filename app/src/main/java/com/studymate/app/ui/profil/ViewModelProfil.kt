package com.studymate.app.ui.profil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.Pengguna
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.preferensi.PengaturanAplikasi
import com.studymate.app.data.preferensi.SuaraNotifikasi
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.Validasi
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

/** Snapshot state UI halaman profil berisi data akun, statistik tugas, dan preferensi aplikasi. */
data class StateUiProfil(
    val sedangMemuat: Boolean = true,
    val pengguna: Pengguna? = null,
    val jumlahSelesai: Int = 0,
    val jumlahAktif: Int = 0,
    val temaGelap: Boolean = false,
    val suaraNotifikasi: SuaraNotifikasi = SuaraNotifikasi.CERAH,
    val pesanKesalahan: Boolean = false,
    val sedangMenyimpanProfil: Boolean = false,
    val kesalahanNama: KesalahanValidasi? = null,
    val kesalahanProdi: KesalahanValidasi? = null,
    val kesalahanSemester: KesalahanValidasi? = null
)

/** Event satu kali pada halaman profil untuk feedback pembaruan atau keluar akun. */
enum class EventProfil {
    PROFIL_DIPERBARUI,
    FOTO_DIPERBARUI,
    FOTO_DIHAPUS,
    GAGAL_MENYIMPAN,
    SESI_BERAKHIR
}

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel halaman profil untuk menyunting data akun, foto profil Base64, tema, dan logout. */
class ViewModelProfil(
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val repositoriTugas: TugasRepository,
    private val pengaturanAplikasi: PengaturanAplikasi
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiProfil())
    val stateUi: StateFlow<StateUiProfil> = _stateUi.asStateFlow()

    private val _event = MutableStateFlow<EventProfil?>(null)
    val event: StateFlow<EventProfil?> = _event.asStateFlow()

    private var pekerjaanMuatan: Job? = null

    init {
        muatData()
    }

    /** Mengamati aliran profil pengguna, jumlah tugas, pengaturan tema, dan suara notifikasi. */
    fun muatData() {
        pekerjaanMuatan?.cancel()
        pekerjaanMuatan = viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, pesanKesalahan = false) }

            launch {
                pengaturanAplikasi.temaGelap
                    .catch { emit(false) }
                    .collect { gelap -> _stateUi.update { it.copy(temaGelap = gelap) } }
            }
            launch {
                pengaturanAplikasi.suaraNotifikasi
                    .catch { emit(SuaraNotifikasi.CERAH) }
                    .collect { suara -> _stateUi.update { it.copy(suaraNotifikasi = suara) } }
            }
            launch {
                repositoriAutentikasi.uidAktif()
                    .flatMapLatest { uid ->
                        if (uid.isNullOrBlank()) flowOf(emptyList())
                        else repositoriTugas.amatiTugasPengguna(uid)
                    }
                    .catch { emit(emptyList()) }
                    .collect { daftarTugas ->
                        _stateUi.update {
                            it.copy(
                                jumlahSelesai = daftarTugas.count(Tugas::sudahSelesai),
                                jumlahAktif = daftarTugas.count { t -> !t.sudahSelesai }
                            )
                        }
                    }
            }

            repositoriAutentikasi.alirkanPenggunaAktif()
                .catch {
                    _stateUi.update { it.copy(sedangMemuat = false, pesanKesalahan = true) }
                }
                .collect { pengguna ->
                    _stateUi.update {
                        it.copy(
                            sedangMemuat = false,
                            pengguna = pengguna,
                            pesanKesalahan = false
                        )
                    }
                }
        }
    }

    /** Memvalidasi dan menyimpan perubahan nama, program studi, serta semester pengguna. */
    fun simpanProfil(namaLengkap: String, programStudi: String, semesterTeks: String) {
        val semester = semesterTeks.trim().toIntOrNull()
        val kesalahanNama = Validasi.periksaNama(namaLengkap)
        val kesalahanProdi = Validasi.periksaProgramStudi(programStudi)
        val kesalahanSemester = Validasi.periksaSemester(semester)

        if (kesalahanNama != null || kesalahanProdi != null || kesalahanSemester != null) {
            _stateUi.update {
                it.copy(
                    kesalahanNama = kesalahanNama,
                    kesalahanProdi = kesalahanProdi,
                    kesalahanSemester = kesalahanSemester
                )
            }
            return
        }

        val pengguna = _stateUi.value.pengguna ?: return
        val semesterValid = semester ?: return
        viewModelScope.launch {
            _stateUi.update {
                it.copy(
                    sedangMenyimpanProfil = true,
                    kesalahanNama = null,
                    kesalahanProdi = null,
                    kesalahanSemester = null
                )
            }
            try {
                val diperbarui = pengguna.copy(
                    namaLengkap = namaLengkap.trim(),
                    programStudi = programStudi,
                    semester = semesterValid
                )
                withContext(Dispatchers.IO) {
                    repositoriAutentikasi.perbaruiProfil(diperbarui)
                }
                _stateUi.update {
                    it.copy(sedangMenyimpanProfil = false, pengguna = diperbarui)
                }
                _event.value = EventProfil.PROFIL_DIPERBARUI
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _stateUi.update { it.copy(sedangMenyimpanProfil = false) }
                _event.value = EventProfil.GAGAL_MENYIMPAN
            }
        }
    }

    /** Menyimpan preferensi mode gelap/terang secara lokal. */
    fun ubahTema(gelap: Boolean) {
        viewModelScope.launch {
            pengaturanAplikasi.simpanTemaGelap(gelap)
        }
    }

    /** Memperbarui atau menghapus foto profil Base64 pengguna pada repositori autentikasi. */
    fun perbaruiFotoProfil(fotoBase64: String?) {
        val pengguna = _stateUi.value.pengguna ?: return
        viewModelScope.launch {
            try {
                val diperbarui = pengguna.copy(fotoProfil = fotoBase64)
                withContext(Dispatchers.IO) {
                    repositoriAutentikasi.perbaruiProfil(diperbarui)
                }
                _stateUi.update { it.copy(pengguna = diperbarui) }
                _event.value = if (fotoBase64 == null) {
                    EventProfil.FOTO_DIHAPUS
                } else {
                    EventProfil.FOTO_DIPERBARUI
                }
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _event.value = EventProfil.GAGAL_MENYIMPAN
            }
        }
    }

    /** Menyimpan pilihan nada notifikasi dan memperbarui saluran notifikasi Android 8+. */
    fun ubahSuaraNotifikasi(suara: SuaraNotifikasi) {
        viewModelScope.launch {
            pengaturanAplikasi.simpanSuaraNotifikasi(suara)
        }
    }

    /** Mereset pesan kesalahan validasi dialog edit profil sebelum dialog dibuka kembali. */
    fun hapusKesalahanProfil() {
        _stateUi.update {
            it.copy(
                kesalahanNama = null,
                kesalahanProdi = null,
                kesalahanSemester = null
            )
        }
    }

    /** Mengeluarkan sesi pengguna, membatalkan cache widget/pengingat, dan memicu pindah ke Login. */
    fun keluar() {
        viewModelScope.launch {
            repositoriAutentikasi.keluar()
            _event.value = EventProfil.SESI_BERAKHIR
        }
    }

    /** Mereset event UI setelah ditangani oleh fragment. */
    fun eventDitangani() {
        _event.value = null
    }
}

