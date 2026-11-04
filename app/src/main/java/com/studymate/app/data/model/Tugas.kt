package com.studymate.app.data.model

import com.google.firebase.firestore.Exclude

/** Model entitas tugas akademik beserta kategori, prioritas, lampiran, dan pengingatnya. */
data class Tugas(
    val id: String = "",
    val idPengguna: String = "",
    val judul: String = "",
    val namaMataKuliah: String = "",
    val tenggatWaktu: Long = 0L,
    val kategori: String = KATEGORI_INDIVIDU,
    val prioritas: String = PRIORITAS_SEDANG,
    val status: String = STATUS_BELUM_SELESAI,
    val catatan: String? = null,
    val uriLampiran: String? = null,
    val adaLampiran: Boolean = false,
    val pengingatMenit: List<Int> = listOf(PENGINGAT_1_HARI, PENGINGAT_2_JAM, PENGINGAT_SAAT_TENGGAT),
    val waktuPengingatManual: Long? = null,
    val dibuatPada: Long = System.currentTimeMillis(),
    val diperbaruiPada: Long = System.currentTimeMillis()
) {
    @get:Exclude
    val sudahSelesai: Boolean
        get() = status == STATUS_SELESAI

    companion object {
        const val PRIORITAS_TINGGI = "HIGH"
        const val PRIORITAS_SEDANG = "MEDIUM"
        const val PRIORITAS_RENDAH = "LOW"

        const val STATUS_BELUM_SELESAI = "PENDING"
        const val STATUS_SEDANG_DIKERJAKAN = "IN_PROGRESS"
        const val STATUS_SELESAI = "COMPLETED"

        const val KATEGORI_INDIVIDU = "Individu"
        const val KATEGORI_KELOMPOK = "Kelompok"
        const val KATEGORI_PRAKTIKUM = "Praktikum"
        const val KATEGORI_KUIS = "Kuis"
        const val KATEGORI_UTS_UAS = "UTS/UAS"

        const val PENGINGAT_SAAT_TENGGAT = 0
        const val PENGINGAT_30_MENIT = 30
        const val PENGINGAT_2_JAM = 120
        const val PENGINGAT_1_HARI = 1440
    }
}

