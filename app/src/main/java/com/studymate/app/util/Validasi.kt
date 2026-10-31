package com.studymate.app.util

/** Kode alasan kegagalan validasi form autentikasi, tugas, dan jadwal. */
enum class KesalahanValidasi {
    EMAIL_KOSONG,
    EMAIL_TIDAK_VALID,
    KATA_SANDI_KOSONG,
    KATA_SANDI_PENDEK,
    NAMA_KOSONG,
    NAMA_PENDEK,
    PRODI_KOSONG,
    SEMESTER_KOSONG,
    EMAIL_TERDAFTAR,
    KREDENSIAL_SALAH,
    JARINGAN_GAGAL,
    TERLALU_BANYAK_PERCOBAAN,
    GALAT_UMUM,
    JUDUL_KOSONG,
    JUDUL_PANJANG,
    MATA_KULIAH_KOSONG,
    TANGGAL_KOSONG,
    JAM_KOSONG,
    DEADLINE_LAMPAU,
    NOTIF_MANUAL_KOSONG,
    NOTIF_MANUAL_LAMPAU,
    RUANGAN_KOSONG,
    JAM_SELESAI_TIDAK_VALID,
    GOOGLE_BELUM_KONFIGURASI,
    GOOGLE_DIBATALKAN,
    GOOGLE_GAGAL
}

/** Kumpulan aturan validasi input sisi klien untuk autentikasi, tugas, dan jadwal kuliah. */
object Validasi {

    private val polaEmail = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** Memeriksa kekosongan dan format alamat [email]. */
    fun periksaEmail(email: String): KesalahanValidasi? = when {
        email.isBlank() -> KesalahanValidasi.EMAIL_KOSONG
        !polaEmail.matches(email.trim()) -> KesalahanValidasi.EMAIL_TIDAK_VALID
        else -> null
    }

    /** Memeriksa bahwa [kataSandi] terisi dan minimal 6 karakter. */
    fun periksaKataSandi(kataSandi: String): KesalahanValidasi? = when {
        kataSandi.isBlank() -> KesalahanValidasi.KATA_SANDI_KOSONG
        kataSandi.length < 6 -> KesalahanValidasi.KATA_SANDI_PENDEK
        else -> null
    }

    /** Memeriksa bahwa [nama] terisi dan minimal 3 karakter non-spasi. */
    fun periksaNama(nama: String): KesalahanValidasi? = when {
        nama.isBlank() -> KesalahanValidasi.NAMA_KOSONG
        nama.trim().length < 3 -> KesalahanValidasi.NAMA_PENDEK
        else -> null
    }

    /** Memeriksa bahwa [programStudi] tidak kosong. */
    fun periksaProgramStudi(programStudi: String): KesalahanValidasi? =
        if (programStudi.isBlank()) KesalahanValidasi.PRODI_KOSONG else null

    /** Memeriksa bahwa [semester] berada pada rentang valid 1 sampai 14. */
    fun periksaSemester(semester: Int?): KesalahanValidasi? =
        if (semester == null || semester !in 1..14) KesalahanValidasi.SEMESTER_KOSONG else null

    /** Memeriksa kekosongan dan batas maksimal 80 karakter pada [judul] tugas. */
    fun periksaJudulTugas(judul: String): KesalahanValidasi? = when {
        judul.isBlank() -> KesalahanValidasi.JUDUL_KOSONG
        judul.trim().length > 80 -> KesalahanValidasi.JUDUL_PANJANG
        else -> null
    }

    /** Memeriksa bahwa [namaMataKuliah] tidak kosong. */
    fun periksaMataKuliah(namaMataKuliah: String): KesalahanValidasi? =
        if (namaMataKuliah.isBlank()) KesalahanValidasi.MATA_KULIAH_KOSONG else null

    /** Memastikan [tenggatWaktu] sudah dipilih dan masih di masa depan dibanding [sekarang]. */
    fun periksaTenggat(tenggatWaktu: Long?, sekarang: Long): KesalahanValidasi? = when {
        tenggatWaktu == null -> KesalahanValidasi.TANGGAL_KOSONG
        tenggatWaktu <= sekarang -> KesalahanValidasi.DEADLINE_LAMPAU
        else -> null
    }

    /** Memastikan [waktuManual] pengingat manual sudah dipilih dan belum terlewat dari [sekarang]. */
    fun periksaPengingatManual(waktuManual: Long?, sekarang: Long): KesalahanValidasi? = when {
        waktuManual == null -> KesalahanValidasi.NOTIF_MANUAL_KOSONG
        waktuManual <= sekarang -> KesalahanValidasi.NOTIF_MANUAL_LAMPAU
        else -> null
    }

    /** Memeriksa bahwa [ruangan] kuliah tidak kosong. */
    fun periksaRuangan(ruangan: String): KesalahanValidasi? =
        if (ruangan.isBlank()) KesalahanValidasi.RUANGAN_KOSONG else null

    /** Memastikan [jamSelesaiMenit] lebih besar dari [jamMulaiMenit]. */
    fun periksaRentangJam(jamMulaiMenit: Int, jamSelesaiMenit: Int): KesalahanValidasi? =
        if (jamSelesaiMenit <= jamMulaiMenit) KesalahanValidasi.JAM_SELESAI_TIDAK_VALID else null
}

