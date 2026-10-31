package com.studymate.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studymate.app.data.repository.HasilAutentikasi
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.Validasi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Identitas field formulir autentikasi untuk penandaan error spesifik. */
enum class BidangAuth {
    NAMA,
    EMAIL,
    KATA_SANDI,
    PROGRAM_STUDI,
    SEMESTER
}

/** Snapshot state UI layar login dan registrasi. */
data class StateUiAuth(
    val sedangMemuat: Boolean = false,
    val kesalahan: Map<BidangAuth, KesalahanValidasi> = emptyMap(),
    val kesalahanUmum: KesalahanValidasi? = null,
    val berhasilMasuk: Boolean = false,
    val berhasilDaftar: Boolean = false
)

/** ViewModel autentikasi untuk proses masuk, daftar akun baru, dan login Google. */
class ViewModelAuth(private val repositoriAutentikasi: RepositoriAutentikasi) : ViewModel() {

    private val _stateUi = MutableStateFlow(StateUiAuth())
    val stateUi: StateFlow<StateUiAuth> = _stateUi.asStateFlow()

    /** Memvalidasi kredensial email/kata sandi lalu melakukan proses masuk. */
    fun masuk(email: String, kataSandi: String) {
        val kesalahanEmail = Validasi.periksaEmail(email)
        val kesalahanKataSandi = Validasi.periksaKataSandi(kataSandi)
        val kesalahan = buildMap {
            kesalahanEmail?.let { put(BidangAuth.EMAIL, it) }
            kesalahanKataSandi?.let { put(BidangAuth.KATA_SANDI, it) }
        }

        if (kesalahan.isNotEmpty()) {
            _stateUi.update { it.copy(kesalahan = kesalahan, kesalahanUmum = null) }
            return
        }

        viewModelScope.launch {
            _stateUi.update {
                it.copy(sedangMemuat = true, kesalahan = emptyMap(), kesalahanUmum = null)
            }
            when (val hasil = repositoriAutentikasi.masuk(email, kataSandi)) {
                is HasilAutentikasi.Berhasil -> _stateUi.update {
                    it.copy(sedangMemuat = false, berhasilMasuk = true)
                }
                is HasilAutentikasi.Gagal -> _stateUi.update {
                    it.copy(sedangMemuat = false, kesalahanUmum = hasil.kesalahan)
                }
            }
        }
    }

    /** Memvalidasi data pendaftaran lalu membuat akun mahasiswa baru. */
    fun daftar(
        namaLengkap: String,
        email: String,
        kataSandi: String,
        programStudi: String,
        semester: Int?
    ) {
        val kesalahan = buildMap {
            Validasi.periksaNama(namaLengkap)?.let { put(BidangAuth.NAMA, it) }
            Validasi.periksaEmail(email)?.let { put(BidangAuth.EMAIL, it) }
            Validasi.periksaKataSandi(kataSandi)?.let { put(BidangAuth.KATA_SANDI, it) }
            Validasi.periksaProgramStudi(programStudi)?.let { put(BidangAuth.PROGRAM_STUDI, it) }
            Validasi.periksaSemester(semester)?.let { put(BidangAuth.SEMESTER, it) }
        }

        if (kesalahan.isNotEmpty()) {
            _stateUi.update { it.copy(kesalahan = kesalahan, kesalahanUmum = null) }
            return
        }

        viewModelScope.launch {
            _stateUi.update {
                it.copy(sedangMemuat = true, kesalahan = emptyMap(), kesalahanUmum = null)
            }
            when (
                val hasil = repositoriAutentikasi.daftar(
                    namaLengkap,
                    email,
                    kataSandi,
                    programStudi,
                    semester
                )
            ) {
                is HasilAutentikasi.Berhasil -> _stateUi.update {
                    it.copy(sedangMemuat = false, berhasilDaftar = true)
                }
                is HasilAutentikasi.Gagal -> _stateUi.update {
                    it.copy(sedangMemuat = false, kesalahanUmum = hasil.kesalahan)
                }
            }
        }
    }

    /** Menghapus pesan kesalahan umum dan kesalahan per-bidang pada state UI. */
    fun hapusPesanKesalahan() {
        _stateUi.update { it.copy(kesalahanUmum = null, kesalahan = emptyMap()) }
    }

    /** Menandai proses autentikasi Google sedang berjalan di UI. */
    fun mulaiMuatGoogle() {
        _stateUi.update {
            it.copy(sedangMemuat = true, kesalahan = emptyMap(), kesalahanUmum = null)
        }
    }

    /** Mengirimkan token ID Google untuk masuk atau menautkan akun ke Firebase. */
    fun masukDenganGoogle(idToken: String) {
        viewModelScope.launch {
            _stateUi.update {
                it.copy(sedangMemuat = true, kesalahan = emptyMap(), kesalahanUmum = null)
            }
            when (val hasil = repositoriAutentikasi.masukDenganGoogle(idToken)) {
                is HasilAutentikasi.Berhasil -> _stateUi.update {
                    it.copy(sedangMemuat = false, berhasilMasuk = true)
                }
                is HasilAutentikasi.Gagal -> _stateUi.update {
                    it.copy(sedangMemuat = false, kesalahanUmum = hasil.kesalahan)
                }
            }
        }
    }

    /** Memetakan error autentikasi Google ke pesan kesalahan UI dan mematikan loading. */
    fun tanganiKesalahanGoogle(kesalahan: KesalahanValidasi) {
        _stateUi.update {
            it.copy(sedangMemuat = false, kesalahanUmum = kesalahan)
        }
    }
}

