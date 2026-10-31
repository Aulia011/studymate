package com.studymate.app.data.preferensi

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStorePengaturan by preferencesDataStore(name = "pengaturan_studymate")

/** Pilihan nada suara saluran notifikasi pengingat StudyMate. */
enum class SuaraNotifikasi(val kode: String, val idSaluran: String) {
    CERAH("CERAH", "studymate_pengingat_cerah_v1"),
    LEMBUT("LEMBUT", "studymate_pengingat_lembut_v1"),
    SISTEM("SISTEM", "studymate_pengingat_sistem_v1");

    companion object {
        /** Memetakan kode string tersimpan menjadi enum [SuaraNotifikasi], default [CERAH]. */
        fun dariKode(kode: String?): SuaraNotifikasi =
            values().firstOrNull { it.kode == kode } ?: CERAH
    }
}

/** Pengelola preferensi aplikasi (tema gelap dan suara notifikasi) berbasis DataStore dan cache cepat. */
class PengaturanAplikasi(private val context: Context) {

    private val prefsCepat = context.getSharedPreferences("studymate_tema_cepat", Context.MODE_PRIVATE)

    /** Nama kunci penyimpanan preferensi tema dan suara notifikasi. */
    private object Kunci {
        val TEMA_GELAP = booleanPreferencesKey("tema_gelap")
        val SUARA_NOTIFIKASI = stringPreferencesKey("suara_notifikasi")
        const val TEMA_GELAP_PREF = "tema_gelap"
    }

    val temaGelap: Flow<Boolean> =
        context.dataStorePengaturan.data.map { it[Kunci.TEMA_GELAP] ?: false }

    val suaraNotifikasi: Flow<SuaraNotifikasi> =
        context.dataStorePengaturan.data.map {
            SuaraNotifikasi.dariKode(it[Kunci.SUARA_NOTIFIKASI])
        }

    /** Membaca cache tema gelap secara sinkron untuk cold start, atau `null` jika belum bermigrasi. */
    fun temaGelapSinkron(): Boolean? =
        if (prefsCepat.contains(Kunci.TEMA_GELAP_PREF)) {
            prefsCepat.getBoolean(Kunci.TEMA_GELAP_PREF, false)
        } else {
            null
        }

    /** Menyimpan cache sinkron tema gelap ke SharedPreferences. */
    fun simpanCacheTemaSinkron(gelap: Boolean) {
        prefsCepat.edit().putBoolean(Kunci.TEMA_GELAP_PREF, gelap).apply()
    }

    /** Menyimpan preferensi tema gelap ke cache sinkron dan DataStore. */
    suspend fun simpanTemaGelap(gelap: Boolean) {
        simpanCacheTemaSinkron(gelap)
        context.dataStorePengaturan.edit { it[Kunci.TEMA_GELAP] = gelap }
    }

    /** Menyimpan pilihan saluran suara notifikasi ke DataStore. */
    suspend fun simpanSuaraNotifikasi(suara: SuaraNotifikasi) {
        context.dataStorePengaturan.edit { it[Kunci.SUARA_NOTIFIKASI] = suara.kode }
    }

    /** Mengambil preferensi suara notifikasi aktif satu kali secara suspend. */
    suspend fun ambilSuaraAktif(): SuaraNotifikasi = suaraNotifikasi.first()
}

