package com.studymate.app.data.model

/** Model entitas jadwal kuliah mingguan milik pengguna di Firestore. */
data class JadwalKuliah(
    val id: String = "",
    val idPengguna: String = "",
    val namaMataKuliah: String = "",
    val hari: Int = HARI_SENIN,
    val jamMulaiMenit: Int = 480,
    val jamSelesaiMenit: Int = 600,
    val ruangan: String = "",
    val dosen: String? = null,
    val ingatkanMenitSebelum: Int = 15,
    val diperbaruiPada: Long = System.currentTimeMillis()
) {
    companion object {
        const val HARI_SENIN = 1
        const val HARI_SELASA = 2
        const val HARI_RABU = 3
        const val HARI_KAMIS = 4
        const val HARI_JUMAT = 5
        const val HARI_SABTU = 6
        const val HARI_MINGGU = 7

        val daftarPengingat = listOf(0, 15, 30, 60)
    }
}

