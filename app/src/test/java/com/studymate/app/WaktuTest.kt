package com.studymate.app

import com.studymate.app.util.Waktu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WaktuTest {

    @Test
    fun sisaWaktuMemecahHariJamMenitDetik() {
        val sekarang = 1_000_000L
        val tenggat = sekarang + 86_400_000L + 7_200_000L + 180_000L + 4_000L

        val sisa = Waktu.hitungSisaWaktu(tenggat, sekarang)

        assertEquals(1L, sisa.hari)
        assertEquals(2L, sisa.jam)
        assertEquals(3L, sisa.menit)
        assertEquals(4L, sisa.detik)
        assertFalse(sisa.sudahLewat)
    }

    @Test
    fun tenggatLewatDitandaiDanDurasiTetapPositif() {
        val sekarang = 10_000_000L
        val sisa = Waktu.hitungSisaWaktu(sekarang - 7_200_000L, sekarang)

        assertTrue(sisa.sudahLewat)
        assertEquals(2L, sisa.jam)
        assertEquals(0L, sisa.menit)
    }

    @Test
    fun tenggatTepatSekarangBelumTerlambat() {
        val sisa = Waktu.hitungSisaWaktu(5_000L, 5_000L)

        assertFalse(sisa.sudahLewat)
        assertEquals(0L, sisa.totalDetik)
    }

    @Test
    fun tanggalSamaMembedakanHariBerikutnya() {
        val hariIni = Waktu.awalHari(1_700_000_000_000L)
        val besok = hariIni + 86_400_000L

        assertTrue(Waktu.tanggalSama(hariIni, hariIni + 3_600_000L))
        assertFalse(Waktu.tanggalSama(hariIni, besok))
    }

    @Test
    fun pengingatJadwalKuliahMajuKeMingguDepanJikaSudahLewat() {
        val seninPagi = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 9, 9, 0, 0) // Senin 09:00
        }.timeInMillis

        val nonaktif = Waktu.hitungPengingatKelasBerikutnya(1, 8 * 60, 0, seninPagi)
        assertNull(nonaktif)

        val berikutnya = Waktu.hitungPengingatKelasBerikutnya(1, 8 * 60, 15, seninPagi)
        assertNotNull(berikutnya)
        assertTrue(berikutnya!! > seninPagi)
    }
}

