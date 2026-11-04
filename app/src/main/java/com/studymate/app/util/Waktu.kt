package com.studymate.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Representasi selisih waktu tenggat yang telah dipecah per komponen. */
data class SisaWaktu(
    val hari: Long,
    val jam: Long,
    val menit: Long,
    val detik: Long,
    val sudahLewat: Boolean
) {
    val totalDetik: Long
        get() = hari * 86_400 + jam * 3_600 + menit * 60 + detik
}

/** Utilitas perhitungan dan pemformatan tanggal/waktu lokal Indonesia dengan formatter & kalender `ThreadLocal`. */
object Waktu {

    private val lokalIndonesia = Locale("id", "ID")
    private val tlTanggalWaktu = buatFormatter("EEEE, d MMMM yyyy, HH:mm z")
    private val tlTanggalRingkas = buatFormatter("EEE, d MMM yyyy, HH:mm z")
    private val tlRingkasWidget = buatFormatter("d MMM HH:mm")
    private val tlTanggal = buatFormatter("d MMM yyyy")
    private val tlJam = buatFormatter("HH:mm")
    private val tlKalender = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance()
    }

    /** Membuat [ThreadLocal] berisi [SimpleDateFormat] lokal Indonesia untuk [pola]. */
    private fun buatFormatter(pola: String) = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat(pola, lokalIndonesia)
    }

    /** Mengambil instance [Calendar] `ThreadLocal` yang telah disetel ke epoch [waktu]. */
    private fun kalender(waktu: Long): Calendar = tlKalender.get()!!.apply {
        timeInMillis = waktu
    }

    /** Menghitung sisa waktu antara [tenggatWaktu] dan [sekarang] beserta penanda keterlambatan. */
    fun hitungSisaWaktu(tenggatWaktu: Long, sekarang: Long): SisaWaktu {
        val selisih = tenggatWaktu - sekarang
        val totalDetik = abs(selisih) / 1000
        return SisaWaktu(
            hari = totalDetik / 86_400,
            jam = (totalDetik % 86_400) / 3_600,
            menit = (totalDetik % 3_600) / 60,
            detik = totalDetik % 60,
            sudahLewat = selisih < 0
        )
    }

    /** Memformat [waktu] menjadi tanggal dan jam lengkap beserta zona waktu. */
    fun formatTanggalWaktu(waktu: Long): String = tlTanggalWaktu.get()!!.format(Date(waktu))

    /** Memformat [waktu] secara ringkas beserta hari dan jam untuk kartu tugas. */
    fun formatTanggalRingkas(waktu: Long): String = tlTanggalRingkas.get()!!.format(Date(waktu))

    /** Memformat [waktu] menjadi format padat untuk widget layar utama. */
    fun formatRingkasWidget(waktu: Long): String = tlRingkasWidget.get()!!.format(Date(waktu))

    /** Memformat [waktu] menjadi tanggal pendek tanpa jam. */
    fun formatTanggal(waktu: Long): String = tlTanggal.get()!!.format(Date(waktu))

    /** Memformat [waktu] menjadi string jam `HH:mm`. */
    fun formatJam(waktu: Long): String = tlJam.get()!!.format(Date(waktu))

    /** Memformat pasangan [jam] dan [menit] menjadi string dua digit `HH:mm`. */
    fun formatJamMenit(jam: Int, menit: Int): String =
        String.format(lokalIndonesia, "%02d:%02d", jam, menit)

    /** Mengonversi jumlah menit sejak pukul 00:00 ([totalMenit]) menjadi `HH:mm`. */
    fun formatMenitHarian(totalMenit: Int): String {
        val aman = totalMenit.coerceIn(0, 23 * 60 + 59)
        return formatJamMenit(aman / 60, aman % 60)
    }

    /** Mengembalikan epoch milidetik pukul 00:00:00.000 pada hari yang sama dengan [waktu]. */
    fun awalHari(waktu: Long): Long = kalender(waktu).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Menggabungkan epoch [tanggal] dengan [jam] dan [menit] target. */
    fun gabungTanggalDanJam(tanggal: Long, jam: Int, menit: Int): Long = kalender(tanggal).apply {
        set(Calendar.HOUR_OF_DAY, jam)
        set(Calendar.MINUTE, menit)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Memeriksa apakah [waktuPertama] dan [waktuKedua] jatuh pada hari kalender yang sama. */
    fun tanggalSama(waktuPertama: Long, waktuKedua: Long): Boolean {
        val kal = kalender(waktuPertama)
        val tahunPertama = kal.get(Calendar.YEAR)
        val hariPertama = kal.get(Calendar.DAY_OF_YEAR)
        kal.timeInMillis = waktuKedua
        return tahunPertama == kal.get(Calendar.YEAR) &&
            hariPertama == kal.get(Calendar.DAY_OF_YEAR)
    }

    /** Mengembalikan indeks bulan berbasis 0 (`Calendar.MONTH`) untuk [waktu]. */
    fun bulan(waktu: Long): Int = kalender(waktu).get(Calendar.MONTH)

    /** Mengembalikan nilai tahun kalender untuk [waktu]. */
    fun tahun(waktu: Long): Int = kalender(waktu).get(Calendar.YEAR)

    /** Mengonversi hari pada [waktu] ke penomoran ISO (Senin=1 sampai Minggu=7). */
    fun hariIso(waktu: Long = System.currentTimeMillis()): Int {
        val hariKalender = kalender(waktu).get(Calendar.DAY_OF_WEEK)
        return if (hariKalender == Calendar.SUNDAY) 7 else hariKalender - 1
    }

    /** Menghitung epoch alarm pengingat jadwal kuliah terdekat setelah [sekarang]. */
    fun hitungPengingatKelasBerikutnya(
        hariIso: Int,
        jamMulaiMenit: Int,
        ingatkanMenitSebelum: Int,
        sekarang: Long
    ): Long? {
        if (ingatkanMenitSebelum <= 0 || hariIso !in 1..7) return null
        val targetDayOfWeek = if (hariIso == 7) Calendar.SUNDAY else hariIso + 1
        val kalender = kalender(sekarang).apply {
            set(Calendar.HOUR_OF_DAY, jamMulaiMenit / 60)
            set(Calendar.MINUTE, jamMulaiMenit % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val selisihHari = (targetDayOfWeek - kalender.get(Calendar.DAY_OF_WEEK) + 7) % 7
        kalender.add(Calendar.DAY_OF_YEAR, selisihHari)
        kalender.add(Calendar.MINUTE, -ingatkanMenitSebelum)

        if (kalender.timeInMillis <= sekarang) {
            kalender.add(Calendar.DAY_OF_YEAR, 7)
        }
        return kalender.timeInMillis
    }
}

