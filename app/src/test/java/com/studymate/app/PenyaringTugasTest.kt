package com.studymate.app

import com.studymate.app.data.model.Tugas
import com.studymate.app.util.FilterTugas
import com.studymate.app.util.PenyaringTugas
import com.studymate.app.util.UrutanTugas
import org.junit.Assert.assertEquals
import org.junit.Test

class PenyaringTugasTest {

    private val tugasBasisData = Tugas(
        id = "t1",
        idPengguna = "u1",
        judul = "Laporan Basis Data",
        namaMataKuliah = "Basis Data",
        tenggatWaktu = 3_000,
        kategori = Tugas.KATEGORI_KELOMPOK,
        prioritas = Tugas.PRIORITAS_SEDANG
    )

    private val tugasMobile = Tugas(
        id = "t2",
        idPengguna = "u1",
        judul = "Proyek Pemrograman Mobile",
        namaMataKuliah = "Pemrograman Mobile",
        tenggatWaktu = 1_000,
        kategori = Tugas.KATEGORI_INDIVIDU,
        prioritas = Tugas.PRIORITAS_TINGGI
    )

    private val tugasSelesai = Tugas(
        id = "t3",
        idPengguna = "u1",
        judul = "Kuis Algoritma",
        namaMataKuliah = "Algoritma",
        tenggatWaktu = 2_000,
        kategori = Tugas.KATEGORI_KUIS,
        prioritas = Tugas.PRIORITAS_RENDAH,
        status = Tugas.STATUS_SELESAI
    )

    private val semuaTugas = listOf(tugasBasisData, tugasMobile, tugasSelesai)

    @Test
    fun pencarianMencocokkanJudulDanMataKuliah() {
        assertEquals(
            listOf(tugasMobile),
            PenyaringTugas.saring(semuaTugas, "pemrograman", FilterTugas.SEMUA)
        )
        assertEquals(
            listOf(tugasSelesai),
            PenyaringTugas.saring(semuaTugas, "algoritma", FilterTugas.SEMUA)
        )
    }

    @Test
    fun filterBelumSelesaiMengecualikanTugasSelesai() {
        assertEquals(
            listOf(tugasBasisData, tugasMobile),
            PenyaringTugas.saring(semuaTugas, "", FilterTugas.BELUM_SELESAI)
        )
    }

    @Test
    fun filterIndividuDanKelompokSesuaiKategori() {
        assertEquals(
            listOf(tugasMobile),
            PenyaringTugas.saring(semuaTugas, "", FilterTugas.INDIVIDU)
        )
        assertEquals(
            listOf(tugasBasisData),
            PenyaringTugas.saring(semuaTugas, "", FilterTugas.KELOMPOK)
        )
    }

    @Test
    fun urutanTenggatTerdekatDariYangPalingCepat() {
        assertEquals(
            listOf("t2", "t3", "t1"),
            PenyaringTugas.urutkan(semuaTugas, UrutanTugas.TENGGAT_TERDEKAT).map { it.id }
        )
    }

    @Test
    fun urutanPrioritasMenempatkanTinggiLebihDulu() {
        assertEquals(
            listOf("t2", "t1", "t3"),
            PenyaringTugas.urutkan(semuaTugas, UrutanTugas.PRIORITAS_TERTINGGI).map { it.id }
        )
    }

    @Test
    fun urutanJudulMenggunakanAbjad() {
        assertEquals(
            listOf("t3", "t1", "t2"),
            PenyaringTugas.urutkan(semuaTugas, UrutanTugas.JUDUL_A_Z).map { it.id }
        )
    }

    @Test
    fun prosesMenggabungkanPencarianFilterDanUrutan() {
        assertEquals(
            listOf("t2"),
            PenyaringTugas.proses(
                semuaTugas,
                "mobile",
                FilterTugas.BELUM_SELESAI,
                UrutanTugas.PRIORITAS_TERTINGGI
            ).map { it.id }
        )
    }
}

