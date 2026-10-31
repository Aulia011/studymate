package com.studymate.app.data.repository

import com.studymate.app.data.model.Pengguna
import com.studymate.app.util.KesalahanValidasi
import kotlinx.coroutines.flow.Flow

/** Hasil operasi autentikasi pengguna (registrasi, masuk email, atau masuk Google). */
sealed interface HasilAutentikasi {
    data class Berhasil(val pengguna: Pengguna) : HasilAutentikasi
    /** Menandakan autentikasi gagal beserta jenis kesalahan validasi/jaringan. */
    data class Gagal(val kesalahan: KesalahanValidasi) : HasilAutentikasi
}

/** Kontrak manajemen autentikasi, profil pengguna, dan aliran status sesi aktif. */
interface RepositoriAutentikasi {

    /** Mengalirkan UID pengguna aktif secara reaktif atau `null` saat belum masuk. */
    fun uidAktif(): Flow<String?>

    /** Mengembalikan UID pengguna yang sedang aktif saat ini secara sinkron. */
    fun uidSaatIni(): String?

    /** Mendaftarkan akun baru sekaligus membuat dokumen profil awal di Firestore. */
    suspend fun daftar(
        namaLengkap: String,
        email: String,
        kataSandi: String,
        programStudi: String,
        semester: Int?
    ): HasilAutentikasi

    /** Masuk menggunakan email dan kata sandi pengguna. */
    suspend fun masuk(email: String, kataSandi: String): HasilAutentikasi

    /** Masuk menggunakan ID Token Google Sign-In dan menyiapkan profil jika pengguna baru. */
    suspend fun masukDenganGoogle(idToken: String): HasilAutentikasi

    /** Menyimpan pembaruan profil pengguna ke Firestore. */
    suspend fun perbaruiProfil(pengguna: Pengguna)

    /** Mengakhiri sesi, membersihkan pengingat lokal, serta mengosongkan data widget. */
    suspend fun keluar()

    /** Mengalirkan profil [Pengguna] aktif secara real-time dari Firestore. */
    fun alirkanPenggunaAktif(): Flow<Pengguna?>
}

