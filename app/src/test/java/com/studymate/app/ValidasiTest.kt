package com.studymate.app

import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.Validasi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidasiTest {

    @Test
    fun emailValidDiterima() {
        assertNull(Validasi.periksaEmail("budi@kampus.ac.id"))
    }

    @Test
    fun emailTanpaAtAtauDomainDitolak() {
        assertEquals(
            KesalahanValidasi.EMAIL_TIDAK_VALID,
            Validasi.periksaEmail("budi.kampus")
        )
    }

    @Test
    fun emailKosongDitolak() {
        assertEquals(KesalahanValidasi.EMAIL_KOSONG, Validasi.periksaEmail("   "))
    }

    @Test
    fun kataSandiKurangDariEnamDitolak() {
        assertEquals(
            KesalahanValidasi.KATA_SANDI_PENDEK,
            Validasi.periksaKataSandi("12345")
        )
    }

    @Test
    fun kataSandiEnamKarakterDiterima() {
        assertNull(Validasi.periksaKataSandi("123456"))
    }

    @Test
    fun namaDuaKarakterDitolak() {
        assertEquals(KesalahanValidasi.NAMA_PENDEK, Validasi.periksaNama("Al"))
    }

    @Test
    fun semesterDiLuarRentangDitolak() {
        assertEquals(KesalahanValidasi.SEMESTER_KOSONG, Validasi.periksaSemester(null))
        assertEquals(KesalahanValidasi.SEMESTER_KOSONG, Validasi.periksaSemester(0))
        assertEquals(KesalahanValidasi.SEMESTER_KOSONG, Validasi.periksaSemester(15))
    }

    @Test
    fun semesterDalamRentangDiterima() {
        assertNull(Validasi.periksaSemester(5))
    }

    @Test
    fun judulTugasLebihDariDelapanPuluhKarakterDitolak() {
        assertEquals(
            KesalahanValidasi.JUDUL_PANJANG,
            Validasi.periksaJudulTugas("a".repeat(81))
        )
    }

    @Test
    fun tenggatKosongDitolak() {
        assertEquals(
            KesalahanValidasi.TANGGAL_KOSONG,
            Validasi.periksaTenggat(null, 1_000L)
        )
    }

    @Test
    fun tenggatDiMasaLaluDitolak() {
        assertEquals(
            KesalahanValidasi.DEADLINE_LAMPAU,
            Validasi.periksaTenggat(999L, 1_000L)
        )
    }

    @Test
    fun tenggatDiMasaDepanDiterima() {
        assertNull(Validasi.periksaTenggat(1_001L, 1_000L))
    }

    @Test
    fun pengingatManualDiMasaLaluDitolak() {
        assertEquals(
            KesalahanValidasi.NOTIF_MANUAL_LAMPAU,
            Validasi.periksaPengingatManual(999L, 1_000L)
        )
        assertEquals(
            KesalahanValidasi.NOTIF_MANUAL_KOSONG,
            Validasi.periksaPengingatManual(null, 1_000L)
        )
        assertNull(Validasi.periksaPengingatManual(2_000L, 1_000L))
    }

    @Test
    fun rentangJamJadwalHarusValid() {
        assertEquals(
            KesalahanValidasi.JAM_SELESAI_TIDAK_VALID,
            Validasi.periksaRentangJam(600, 600)
        )
        assertEquals(
            KesalahanValidasi.JAM_SELESAI_TIDAK_VALID,
            Validasi.periksaRentangJam(620, 600)
        )
        assertNull(Validasi.periksaRentangJam(480, 600))
    }
}

