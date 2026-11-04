package com.studymate.app.util

import com.studymate.app.data.model.Tugas

/** Kriteria filter daftar tugas di halaman tugas. */
enum class FilterTugas {
    SEMUA,
    BELUM_SELESAI,
    SELESAI,
    INDIVIDU,
    KELOMPOK
}

/** Opsi pengurutan daftar tugas di halaman tugas. */
enum class UrutanTugas {
    TENGGAT_TERDEKAT,
    PRIORITAS_TERTINGGI,
    JUDUL_A_Z
}

/** Utilitas penyaringan kata kunci, filter kategori/status, dan pengurutan daftar tugas. */
object PenyaringTugas {

    /** Menyaring [daftarTugas] berdasarkan [kataKunci] pada judul/mata kuliah dan status [filter]. */
    fun saring(
        daftarTugas: List<Tugas>,
        kataKunci: String,
        filter: FilterTugas
    ): List<Tugas> {
        val kunci = kataKunci.trim()
        return daftarTugas.filter { tugas ->
            val cocokKunci = kunci.isEmpty() ||
                tugas.judul.contains(kunci, ignoreCase = true) ||
                tugas.namaMataKuliah.contains(kunci, ignoreCase = true)

            val cocokFilter = when (filter) {
                FilterTugas.SEMUA -> true
                FilterTugas.BELUM_SELESAI -> !tugas.sudahSelesai
                FilterTugas.SELESAI -> tugas.sudahSelesai
                FilterTugas.INDIVIDU -> tugas.kategori == Tugas.KATEGORI_INDIVIDU
                FilterTugas.KELOMPOK -> tugas.kategori == Tugas.KATEGORI_KELOMPOK
            }

            cocokKunci && cocokFilter
        }
    }

    /** Mengurutkan [daftarTugas] sesuai pilihan [urutan]. */
    fun urutkan(daftarTugas: List<Tugas>, urutan: UrutanTugas): List<Tugas> =
        when (urutan) {
            UrutanTugas.TENGGAT_TERDEKAT -> daftarTugas.sortedBy { it.tenggatWaktu }
            UrutanTugas.PRIORITAS_TERTINGGI -> daftarTugas.sortedWith(
                compareBy<Tugas> { peringkatPrioritas(it.prioritas) }
                    .thenBy { it.tenggatWaktu }
            )
            UrutanTugas.JUDUL_A_Z -> daftarTugas.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.judul }
            )
        }

    /** Menjalankan [saring] lalu [urutkan] dalam satu alur. */
    fun proses(
        daftarTugas: List<Tugas>,
        kataKunci: String,
        filter: FilterTugas,
        urutan: UrutanTugas
    ): List<Tugas> = urutkan(saring(daftarTugas, kataKunci, filter), urutan)

    /** Mengubah konstanta string [prioritas] menjadi bobot numerik untuk pengurutan. */
    fun peringkatPrioritas(prioritas: String): Int = when (prioritas) {
        Tugas.PRIORITAS_TINGGI -> 0
        Tugas.PRIORITAS_SEDANG -> 1
        else -> 2
    }
}

