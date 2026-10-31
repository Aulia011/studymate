package com.studymate.app.ui.umum

import android.content.Context
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.util.Waktu

/** Mengembalikan resource string label untuk tingkat prioritas tugas. */
@StringRes
fun labelPrioritas(prioritas: String): Int = when (prioritas) {
    Tugas.PRIORITAS_TINGGI -> R.string.prioritas_tinggi
    Tugas.PRIORITAS_SEDANG -> R.string.prioritas_sedang
    else -> R.string.prioritas_rendah
}

/** Mengembalikan resource string label untuk kategori tugas. */
@StringRes
fun labelKategori(kategori: String): Int = when (kategori) {
    Tugas.KATEGORI_INDIVIDU -> R.string.kategori_individu
    Tugas.KATEGORI_KELOMPOK -> R.string.kategori_kelompok
    Tugas.KATEGORI_PRAKTIKUM -> R.string.kategori_praktikum
    Tugas.KATEGORI_KUIS -> R.string.kategori_kuis
    else -> R.string.kategori_uts_uas
}

/** Mengembalikan resource warna teks sesuai tingkat prioritas tugas. */
@ColorRes
fun warnaTeksPrioritas(prioritas: String): Int = when (prioritas) {
    Tugas.PRIORITAS_TINGGI -> R.color.prioritas_tinggi_teks
    Tugas.PRIORITAS_SEDANG -> R.color.prioritas_sedang_teks
    else -> R.color.prioritas_rendah_teks
}

/** Memformat sisa waktu atau keterlambatan tenggat tugas ke teks ramah pengguna. */
fun teksSisaWaktu(context: Context, tenggatWaktu: Long, sekarang: Long): String {
    val sisa = Waktu.hitungSisaWaktu(tenggatWaktu, sekarang)
    return when {
        sisa.sudahLewat && sisa.hari > 0 -> context.getString(R.string.terlambat_hari, sisa.hari)
        sisa.sudahLewat && sisa.jam > 0 -> context.getString(R.string.terlambat_jam, sisa.jam)
        sisa.sudahLewat -> context.getString(R.string.tenggat_lewat)
        sisa.totalDetik == 0L -> context.getString(R.string.sisa_waktu_sekarang)
        sisa.hari > 0 -> context.getString(R.string.sisa_waktu_hari, sisa.hari, sisa.jam)
        sisa.jam > 0 -> context.getString(R.string.sisa_waktu_jam, sisa.jam, sisa.menit)
        sisa.menit > 0 -> context.getString(R.string.sisa_waktu_menit, sisa.menit)
        else -> context.getString(R.string.sisa_waktu_kurang_menit)
    }
}

/** Menyusun ringkasan seluruh opsi pengingat aktif pada suatu tugas. */
fun ringkasPengingatTugas(context: Context, tugas: Tugas): String {
    val bagian = mutableListOf<String>()
    if (tugas.pengingatMenit.contains(Tugas.PENGINGAT_1_HARI)) {
        bagian.add(context.getString(R.string.pengingat_1_hari))
    }
    if (tugas.pengingatMenit.contains(Tugas.PENGINGAT_2_JAM)) {
        bagian.add(context.getString(R.string.pengingat_2_jam))
    }
    if (tugas.pengingatMenit.contains(Tugas.PENGINGAT_30_MENIT)) {
        bagian.add(context.getString(R.string.pengingat_30_menit))
    }
    if (tugas.pengingatMenit.contains(Tugas.PENGINGAT_SAAT_TENGGAT)) {
        bagian.add(context.getString(R.string.pengingat_saat_tenggat))
    }
    tugas.waktuPengingatManual?.let { waktuManual ->
        bagian.add(context.getString(R.string.ringkas_notif_manual, Waktu.formatRingkasWidget(waktuManual)))
    }
    return if (bagian.isEmpty()) {
        context.getString(R.string.tidak_ada_pengingat_aktif)
    } else {
        context.getString(R.string.pengingat_aktif, bagian.joinToString(", "))
    }
}

