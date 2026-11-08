package com.studymate.app.ui.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.repository.JadwalRepository
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.util.Validasi
import com.studymate.app.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Penanda bidang input formulir tugas untuk menampilkan pesan validasi spesifik. */
enum class BidangForm {
    JUDUL,
    MATA_KULIAH,
    TANGGAL,
    JAM,
    NOTIF_MANUAL
}

/** Snapshot seluruh nilai formulir tugas, status validasi, loading, dan penyimpanan. */
data class StateUiForm(
    val dataSiap: Boolean = false,
    val sedangMemuat: Boolean = false,
    val sedangMenyimpan: Boolean = false,
    val judul: String = "",
    val mataKuliah: String = "",
    val saranMataKuliah: List<String> = emptyList(),
    val tanggal: Long? = null,
    val jam: Int? = null,
    val menit: Int? = null,
    val kategori: String = Tugas.KATEGORI_INDIVIDU,
    val prioritas: String = Tugas.PRIORITAS_SEDANG,
    val catatan: String = "",
    val uriLampiran: String? = null,
    val pengingatMenit: Set<Int> = setOf(
        Tugas.PENGINGAT_1_HARI,
        Tugas.PENGINGAT_2_JAM,
        Tugas.PENGINGAT_SAAT_TENGGAT
    ),
    val notifManualAktif: Boolean = false,
    val tanggalNotifManual: Long? = null,
    val jamNotifManual: Int? = null,
    val menitNotifManual: Int? = null,
    val kesalahan: Map<BidangForm, KesalahanValidasi> = emptyMap(),
    val gagalMemuat: Boolean = false,
    val gagalMenyimpan: Boolean = false,
    val berhasil: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
/** ViewModel formulir tambah/edit tugas lengkap dengan auto-saran mata kuliah dan `SavedStateHandle`. */
class ViewModelFormTugas(
    private val savedStateHandle: SavedStateHandle,
    private val idTugas: String?,
    private val repositoriTugas: TugasRepository,
    private val repositoriJadwal: JadwalRepository,
    private val repositoriAutentikasi: RepositoriAutentikasi,
    private val penjadwalPengingat: PenjadwalPengingat
) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiForm())
    val stateUi: StateFlow<StateUiForm> = _stateUi.asStateFlow()

    private var tugasAwal: Tugas? = null
    private val lampiranBaruDalamSesi = mutableSetOf<String>()
    private val sedangMengedit: Boolean get() = !idTugas.isNullOrBlank()

    init {
        muatData()
        muatSaranMataKuliah()
    }

    /** Menggabungkan daftar mata kuliah dari jadwal dan riwayat tugas sebagai saran dropdown. */
    private fun muatSaranMataKuliah() {
        viewModelScope.launch {
            repositoriAutentikasi.uidAktif()
                .flatMapLatest { uid ->
                    if (uid.isNullOrBlank()) {
                        flowOf(emptyList())
                    } else {
                        combine(
                            repositoriJadwal.amatiJadwalPengguna(uid).catch { emit(emptyList()) },
                            repositoriTugas.amatiTugasPengguna(uid).catch { emit(emptyList()) }
                        ) { jadwal, tugas ->
                            (jadwal.map { it.namaMataKuliah.trim() } +
                                tugas.map { it.namaMataKuliah.trim() })
                                .filter { it.isNotBlank() }
                                .distinctBy { it.lowercase() }
                                .sorted()
                        }
                    }
                }
                .catch { emit(emptyList()) }
                .collect { daftarMatkul ->
                    _stateUi.update { it.copy(saranMataKuliah = daftarMatkul) }
                }
        }
    }

    /** Memuat data tugas existing untuk mode edit atau menyiapkan nilai awal tugas baru. */
    fun muatData() {
        if (!sedangMengedit) {
            _stateUi.update { pulihkanStatus(it.copy(dataSiap = true)) }
            return
        }

        val idTarget = idTugas ?: return
        val uid = repositoriAutentikasi.uidSaatIni()
        if (uid.isNullOrBlank()) {
            _stateUi.update { it.copy(sedangMemuat = false, dataSiap = false, gagalMemuat = true) }
            return
        }

        viewModelScope.launch {
            _stateUi.update { it.copy(sedangMemuat = true, gagalMemuat = false) }
            try {
                val tugasMentah = withContext(Dispatchers.IO) {
                    repositoriTugas.ambilTugasBerdasarkanId(uid, idTarget)
                }
                if (tugasMentah == null) {
                    _stateUi.update {
                        it.copy(sedangMemuat = false, dataSiap = false, gagalMemuat = true)
                    }
                    return@launch
                }
                val uriPulih = withContext(Dispatchers.IO) {
                    repositoriTugas.ambilAtauPulihkanLampiran(uid, tugasMentah)
                }
                val tugas = tugasMentah.copy(uriLampiran = uriPulih ?: tugasMentah.uriLampiran)
                tugasAwal = tugas
                _stateUi.update { current ->
                    pulihkanStatus(current.copy(sedangMemuat = false, dataSiap = true), tugas)
                }
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _stateUi.update {
                    it.copy(sedangMemuat = false, dataSiap = false, gagalMemuat = true)
                }
            }
        }
    }

    /** Memulihkan draft formulir dari [SavedStateHandle] apabila proses Activity sempat dihentikan. */
    private fun pulihkanStatus(awal: StateUiForm, tugas: Tugas? = null): StateUiForm {
        val dasar = if (tugas == null) {
            awal.copy(
                tanggal = defaultTanggal(),
                jam = DEFAULT_JAM,
                menit = DEFAULT_MENIT,
                tanggalNotifManual = Waktu.awalHari(System.currentTimeMillis()),
                jamNotifManual = 19,
                menitNotifManual = 0
            )
        } else {
            val manual = tugas.waktuPengingatManual
            awal.copy(
                judul = tugas.judul,
                mataKuliah = tugas.namaMataKuliah,
                tanggal = Waktu.awalHari(tugas.tenggatWaktu),
                jam = jamDari(tugas.tenggatWaktu),
                menit = menitDari(tugas.tenggatWaktu),
                kategori = tugas.kategori,
                prioritas = tugas.prioritas,
                catatan = tugas.catatan.orEmpty(),
                uriLampiran = tugas.uriLampiran,
                pengingatMenit = tugas.pengingatMenit.toSet(),
                notifManualAktif = manual != null,
                tanggalNotifManual = manual?.let(Waktu::awalHari)
                    ?: Waktu.awalHari(System.currentTimeMillis()),
                jamNotifManual = manual?.let(::jamDari) ?: 19,
                menitNotifManual = manual?.let(::menitDari) ?: 0
            )
        }

        if (!savedStateHandle.contains(KUNCI_JUDUL)) return dasar

        val pengingatTersimpan = savedStateHandle.get<IntArray>(KUNCI_PENGINGAT)?.toSet()
            ?: dasar.pengingatMenit

        return dasar.copy(
            judul = savedStateHandle[KUNCI_JUDUL] ?: dasar.judul,
            mataKuliah = savedStateHandle[KUNCI_MATA_KULIAH] ?: dasar.mataKuliah,
            tanggal = savedStateHandle[KUNCI_TANGGAL] ?: dasar.tanggal,
            jam = savedStateHandle[KUNCI_JAM] ?: dasar.jam,
            menit = savedStateHandle[KUNCI_MENIT] ?: dasar.menit,
            kategori = savedStateHandle[KUNCI_KATEGORI] ?: dasar.kategori,
            prioritas = savedStateHandle[KUNCI_PRIORITAS] ?: dasar.prioritas,
            catatan = savedStateHandle[KUNCI_CATATAN] ?: dasar.catatan,
            uriLampiran = savedStateHandle.get<String>(KUNCI_LAMPIRAN) ?: dasar.uriLampiran,
            pengingatMenit = pengingatTersimpan,
            notifManualAktif = savedStateHandle[KUNCI_MANUAL_AKTIF] ?: dasar.notifManualAktif,
            tanggalNotifManual = savedStateHandle[KUNCI_MANUAL_TANGGAL] ?: dasar.tanggalNotifManual,
            jamNotifManual = savedStateHandle[KUNCI_MANUAL_JAM] ?: dasar.jamNotifManual,
            menitNotifManual = savedStateHandle[KUNCI_MANUAL_MENIT] ?: dasar.menitNotifManual
        )
    }

    /** Memperbarui judul tugas di state dan menghapus error judul jika ada. */
    fun ubahJudul(nilai: String) {
        savedStateHandle[KUNCI_JUDUL] = nilai
        _stateUi.update { it.copy(judul = nilai) }
        hapusKesalahan(BidangForm.JUDUL)
    }

    /** Memperbarui nama mata kuliah di state dan menghapus error mata kuliah jika ada. */
    fun ubahMataKuliah(nilai: String) {
        savedStateHandle[KUNCI_MATA_KULIAH] = nilai
        _stateUi.update { it.copy(mataKuliah = nilai) }
        hapusKesalahan(BidangForm.MATA_KULIAH)
    }

    /** Memperbarui tanggal tenggat tugas dan menghapus error tanggal terkait. */
    fun ubahTanggal(nilai: Long) {
        savedStateHandle[KUNCI_TANGGAL] = nilai
        _stateUi.update { it.copy(tanggal = nilai) }
        hapusKesalahan(BidangForm.TANGGAL)
        hapusKesalahan(BidangForm.JAM)
    }

    /** Memperbarui jam dan menit tenggat tugas di state. */
    fun ubahJam(jam: Int, menit: Int) {
        savedStateHandle[KUNCI_JAM] = jam
        savedStateHandle[KUNCI_MENIT] = menit
        _stateUi.update { it.copy(jam = jam, menit = menit) }
        hapusKesalahan(BidangForm.JAM)
    }

    /** Mengubah kategori tugas terpilih. */
    fun ubahKategori(kategori: String) {
        savedStateHandle[KUNCI_KATEGORI] = kategori
        _stateUi.update { it.copy(kategori = kategori) }
    }

    /** Mengubah tingkat prioritas tugas terpilih. */
    fun ubahPrioritas(prioritas: String) {
        savedStateHandle[KUNCI_PRIORITAS] = prioritas
        _stateUi.update { it.copy(prioritas = prioritas) }
    }

    /** Memperbarui teks catatan tambahan tugas. */
    fun ubahCatatan(catatan: String) {
        savedStateHandle[KUNCI_CATATAN] = catatan
        _stateUi.update { it.copy(catatan = catatan) }
    }

    /** Menetapkan atau menghapus path berkas lampiran lokal dan melacak file baru. */
    fun ubahLampiran(uriLampiran: String?) {
        val uriLama = _stateUi.value.uriLampiran
        if (!uriLampiran.isNullOrBlank() && uriLampiran != tugasAwal?.uriLampiran) {
            lampiranBaruDalamSesi.add(uriLampiran)
        }
        if (uriLama != null && uriLama != uriLampiran && lampiranBaruDalamSesi.remove(uriLama)) {
            viewModelScope.launch(Dispatchers.IO) {
                PenyimpanGambar.hapus(uriLama)
            }
        }
        savedStateHandle[KUNCI_LAMPIRAN] = uriLampiran
        _stateUi.update { it.copy(uriLampiran = uriLampiran) }
    }

    /** Mengaktifkan atau menonaktifkan offset pengingat otomatis berdasarkan menit sebelum tenggat. */
    fun ubahPengingatMenit(menit: Int, aktif: Boolean) {
        val baru = _stateUi.value.pengingatMenit.toMutableSet()
        if (aktif) baru.add(menit) else baru.remove(menit)
        savedStateHandle[KUNCI_PENGINGAT] = baru.toIntArray()
        _stateUi.update { it.copy(pengingatMenit = baru) }
    }

    /** Mengaktifkan atau menonaktifkan jadwal pengingat manual pada jam tertentu. */
    fun ubahNotifManualAktif(aktif: Boolean) {
        savedStateHandle[KUNCI_MANUAL_AKTIF] = aktif
        _stateUi.update { it.copy(notifManualAktif = aktif) }
        hapusKesalahan(BidangForm.NOTIF_MANUAL)
    }

    /** Mengubah tanggal jadwal pengingat manual dan menghapus error terkait. */
    fun ubahTanggalNotifManual(tanggal: Long) {
        savedStateHandle[KUNCI_MANUAL_TANGGAL] = tanggal
        _stateUi.update { it.copy(tanggalNotifManual = tanggal) }
        hapusKesalahan(BidangForm.NOTIF_MANUAL)
    }

    /** Mengubah jam dan menit jadwal pengingat manual. */
    fun ubahJamNotifManual(jam: Int, menit: Int) {
        savedStateHandle[KUNCI_MANUAL_JAM] = jam
        savedStateHandle[KUNCI_MANUAL_MENIT] = menit
        _stateUi.update { it.copy(jamNotifManual = jam, menitNotifManual = menit) }
        hapusKesalahan(BidangForm.NOTIF_MANUAL)
    }

    /** Menghapus pesan kesalahan umum pada state formulir. */
    fun hapusPesanKesalahan() {
        _stateUi.update { it.copy(kesalahan = emptyMap(), gagalMenyimpan = false) }
    }

    /** Memvalidasi seluruh input tugas, memproses lampiran, menyimpan ke repositori, lalu menjadwalkan alarm. */
    fun simpan() {
        val state = _stateUi.value
        if (state.sedangMenyimpan) return
        val uid = repositoriAutentikasi.uidSaatIni() ?: return

        val sekarang = System.currentTimeMillis()
        val waktuManual = if (state.notifManualAktif &&
            state.tanggalNotifManual != null &&
            state.jamNotifManual != null &&
            state.menitNotifManual != null
        ) {
            Waktu.gabungTanggalDanJam(
                state.tanggalNotifManual,
                state.jamNotifManual,
                state.menitNotifManual
            )
        } else {
            null
        }

        val kesalahan = buildMap {
            Validasi.periksaJudulTugas(state.judul)?.let { put(BidangForm.JUDUL, it) }
            Validasi.periksaMataKuliah(state.mataKuliah)?.let {
                put(BidangForm.MATA_KULIAH, it)
            }
            when {
                state.tanggal == null -> put(BidangForm.TANGGAL, KesalahanValidasi.TANGGAL_KOSONG)
                state.jam == null || state.menit == null ->
                    put(BidangForm.JAM, KesalahanValidasi.JAM_KOSONG)
                else -> {
                    val tenggat = Waktu.gabungTanggalDanJam(state.tanggal, state.jam, state.menit)
                    Validasi.periksaTenggat(tenggat, sekarang)?.let { put(BidangForm.JAM, it) }
                }
            }
            if (state.notifManualAktif) {
                Validasi.periksaPengingatManual(waktuManual, sekarang)?.let {
                    put(BidangForm.NOTIF_MANUAL, it)
                }
            }
        }

        if (kesalahan.isNotEmpty()) {
            _stateUi.update { it.copy(kesalahan = kesalahan, gagalMenyimpan = false) }
            return
        }

        val tanggal = state.tanggal ?: return
        val jam = state.jam ?: return
        val menit = state.menit ?: return
        val tenggat = Waktu.gabungTanggalDanJam(tanggal, jam, menit)
        val catatan = state.catatan.trim().ifBlank { null }

        viewModelScope.launch {
            _stateUi.update {
                it.copy(sedangMenyimpan = true, kesalahan = emptyMap(), gagalMenyimpan = false)
            }
            try {
                val awal = tugasAwal
                val tugasBaru = Tugas(
                    id = awal?.id.orEmpty(),
                    idPengguna = uid,
                    judul = state.judul.trim(),
                    namaMataKuliah = state.mataKuliah.trim(),
                    tenggatWaktu = tenggat,
                    kategori = state.kategori,
                    prioritas = state.prioritas,
                    status = awal?.status ?: Tugas.STATUS_BELUM_SELESAI,
                    catatan = catatan,
                    uriLampiran = state.uriLampiran,
                    pengingatMenit = state.pengingatMenit.sortedDescending(),
                    waktuPengingatManual = waktuManual,
                    dibuatPada = awal?.dibuatPada ?: sekarang,
                    diperbaruiPada = sekarang
                )

                val lampiranBerubah = if (awal == null) {
                    !state.uriLampiran.isNullOrBlank()
                } else {
                    state.uriLampiran != awal.uriLampiran
                }
                val tersimpan = withContext(Dispatchers.IO) {
                    val hasil = repositoriTugas.simpanTugas(
                        uid = uid,
                        tugas = tugasBaru,
                        sinkronLampiran = lampiranBerubah
                    )
                    if (awal != null && awal.uriLampiran != hasil.uriLampiran) {
                        PenyimpanGambar.hapus(awal.uriLampiran)
                    }
                    hasil
                }

                penjadwalPengingat.jadwalkanTugas(tersimpan)
                tersimpan.uriLampiran?.let { lampiranBaruDalamSesi.remove(it) }
                _stateUi.update { it.copy(sedangMenyimpan = false, berhasil = true) }
            } catch (kesalahan: CancellationException) {
                throw kesalahan
            } catch (kesalahan: Exception) {
                _stateUi.update { it.copy(sedangMenyimpan = false, gagalMenyimpan = true) }
            }
        }
    }

    /** Membersihkan file lampiran baru yang belum jadi disimpan apabila pengguna membatalkan form. */
    override fun onCleared() {
        super.onCleared()
        if (!_stateUi.value.berhasil && lampiranBaruDalamSesi.isNotEmpty()) {
            val sisaTemp = lampiranBaruDalamSesi.toList()
            lampiranBaruDalamSesi.clear()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                sisaTemp.forEach(PenyimpanGambar::hapus)
            }
        }
    }

    /** Menghapus error pada satu [bidang] beserta flag perubahan yang belum tersimpan. */
    private fun hapusKesalahan(bidang: BidangForm) {
        _stateUi.update { state ->
            if (!state.kesalahan.containsKey(bidang)) state
            else state.copy(kesalahan = state.kesalahan - bidang)
        }
    }

    /** Mengembalikan timestamp awal hari ini + 1 hari sebagai default tanggal tenggat. */
    private fun defaultTanggal(): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis.let(Waktu::awalHari)

    /** Mengekstrak nilai jam 24-jam dari timestamp epoch milidetik. */
    private fun jamDari(waktu: Long): Int = Calendar.getInstance().apply {
        timeInMillis = waktu
    }.get(Calendar.HOUR_OF_DAY)

    /** Mengekstrak nilai menit (0-59) dari timestamp epoch milidetik. */
    private fun menitDari(waktu: Long): Int = Calendar.getInstance().apply {
        timeInMillis = waktu
    }.get(Calendar.MINUTE)

    companion object {
        private const val KUNCI_JUDUL = "form_judul"
        private const val KUNCI_MATA_KULIAH = "form_mata_kuliah"
        private const val KUNCI_TANGGAL = "form_tanggal"
        private const val KUNCI_JAM = "form_jam"
        private const val KUNCI_MENIT = "form_menit"
        private const val KUNCI_KATEGORI = "form_kategori"
        private const val KUNCI_PRIORITAS = "form_prioritas"
        private const val KUNCI_CATATAN = "form_catatan"
        private const val KUNCI_LAMPIRAN = "form_lampiran"
        private const val KUNCI_PENGINGAT = "form_pengingat"
        private const val KUNCI_MANUAL_AKTIF = "form_manual_aktif"
        private const val KUNCI_MANUAL_TANGGAL = "form_manual_tanggal"
        private const val KUNCI_MANUAL_JAM = "form_manual_jam"
        private const val KUNCI_MANUAL_MENIT = "form_manual_menit"

        private const val DEFAULT_JAM = 23
        private const val DEFAULT_MENIT = 59
    }
}

