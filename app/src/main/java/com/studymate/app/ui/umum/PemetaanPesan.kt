package com.studymate.app.ui.umum

import androidx.annotation.StringRes
import com.studymate.app.R
import com.studymate.app.util.KesalahanValidasi

/** Memetakan kode kesalahan validasi ke resource string pesan untuk pengguna. */
@StringRes
fun pesanValidasi(kesalahan: KesalahanValidasi): Int = when (kesalahan) {
    KesalahanValidasi.EMAIL_KOSONG -> R.string.error_email_kosong
    KesalahanValidasi.EMAIL_TIDAK_VALID -> R.string.error_email_format
    KesalahanValidasi.KATA_SANDI_KOSONG -> R.string.error_kata_sandi_kosong
    KesalahanValidasi.KATA_SANDI_PENDEK -> R.string.error_kata_sandi_pendek
    KesalahanValidasi.NAMA_KOSONG -> R.string.error_nama_kosong
    KesalahanValidasi.NAMA_PENDEK -> R.string.error_nama_pendek
    KesalahanValidasi.PRODI_KOSONG -> R.string.error_prodi_kosong
    KesalahanValidasi.SEMESTER_KOSONG -> R.string.error_semester_kosong
    KesalahanValidasi.EMAIL_TERDAFTAR -> R.string.error_email_terdaftar
    KesalahanValidasi.KREDENSIAL_SALAH -> R.string.error_kredensial
    KesalahanValidasi.JARINGAN_GAGAL -> R.string.error_jaringan
    KesalahanValidasi.TERLALU_BANYAK_PERCOBAAN -> R.string.error_terlalu_banyak_coba
    KesalahanValidasi.GALAT_UMUM -> R.string.error_generik
    KesalahanValidasi.JUDUL_KOSONG -> R.string.error_judul_kosong
    KesalahanValidasi.JUDUL_PANJANG -> R.string.error_judul_panjang
    KesalahanValidasi.MATA_KULIAH_KOSONG -> R.string.error_mata_kuliah_kosong
    KesalahanValidasi.TANGGAL_KOSONG -> R.string.error_tanggal_kosong
    KesalahanValidasi.JAM_KOSONG -> R.string.error_jam_kosong
    KesalahanValidasi.DEADLINE_LAMPAU -> R.string.error_deadline_lampau
    KesalahanValidasi.NOTIF_MANUAL_KOSONG -> R.string.error_notif_manual_kosong
    KesalahanValidasi.NOTIF_MANUAL_LAMPAU -> R.string.error_notif_manual_lampau
    KesalahanValidasi.RUANGAN_KOSONG -> R.string.error_ruangan_kosong
    KesalahanValidasi.JAM_SELESAI_TIDAK_VALID -> R.string.error_jam_selesai_tidak_valid
    KesalahanValidasi.GOOGLE_BELUM_KONFIGURASI -> R.string.google_oauth_belum_dikonfigurasi
    KesalahanValidasi.GOOGLE_DIBATALKAN -> R.string.google_oauth_dibatalkan
    KesalahanValidasi.GOOGLE_GAGAL -> R.string.google_oauth_gagal
}

