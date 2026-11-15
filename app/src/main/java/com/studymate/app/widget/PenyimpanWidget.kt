package com.studymate.app.widget

import android.content.Context
import com.studymate.app.data.model.Tugas
import org.json.JSONArray
import org.json.JSONObject

/** Data ringkas satu item tugas untuk ditampilkan di widget. */
data class ItemWidget(
    val id: String,
    val judul: String,
    val namaMataKuliah: String,
    val prioritas: String,
    val tenggatWaktu: Long
)

/** Ringkasan jumlah dan daftar tugas aktif untuk dirender widget. */
data class RingkasanWidget(
    val sudahMasuk: Boolean,
    val uidPemilik: String,
    val jumlahAktif: Int,
    val daftarTerdekat: List<ItemWidget>
)

/** Pengelola penyimpanan lokal (`SharedPreferences`) untuk data tugas ringkas pada widget. */
object PenyimpanWidget {

    private const val NAMA_PREFS = "studymate_widget_cache"
    private const val KUNCI_MASUK = "sudah_masuk"
    private const val KUNCI_UID = "uid_pemilik"
    private const val KUNCI_JUMLAH = "jumlah_aktif"
    private const val KUNCI_ITEM = "item_terdekat"
    private const val KUNCI_INDEKS_PREFIX = "indeks_widget_"
    private const val KUNCI_SLOT_PREFIX = "slot_widget_"
    private const val MAKS_ITEM = 10

    /** Menyimpan daftar tugas aktif pengguna ke penyimpanan lokal widget. */
    fun simpan(context: Context, uid: String, daftarTugas: List<Tugas>) {
        val aktif = daftarTugas
            .filter { !it.sudahSelesai && it.idPengguna == uid }
            .sortedBy { it.tenggatWaktu }

        val array = JSONArray()
        aktif.take(MAKS_ITEM).forEach { tugas ->
            array.put(
                JSONObject().apply {
                    put("id", tugas.id)
                    put("judul", tugas.judul)
                    put("matkul", tugas.namaMataKuliah)
                    put("prioritas", tugas.prioritas)
                    put("tenggat", tugas.tenggatWaktu)
                }
            )
        }

        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KUNCI_MASUK, true)
            .putString(KUNCI_UID, uid)
            .putInt(KUNCI_JUMLAH, aktif.size)
            .putString(KUNCI_ITEM, array.toString())
            .apply()
    }

    /** Membaca ringkasan status login dan daftar tugas untuk widget. */
    fun baca(context: Context): RingkasanWidget {
        val prefs = context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE)
        val masuk = prefs.getBoolean(KUNCI_MASUK, false)
        val uid = prefs.getString(KUNCI_UID, "").orEmpty()
        if (!masuk || uid.isBlank()) {
            return RingkasanWidget(false, "", 0, emptyList())
        }

        val jumlah = prefs.getInt(KUNCI_JUMLAH, 0)
        val raw = prefs.getString(KUNCI_ITEM, "[]").orEmpty()
        val daftar = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { idx ->
                val obj = array.getJSONObject(idx)
                ItemWidget(
                    id = obj.optString("id"),
                    judul = obj.optString("judul"),
                    namaMataKuliah = obj.optString("matkul"),
                    prioritas = obj.optString("prioritas", Tugas.PRIORITAS_SEDANG),
                    tenggatWaktu = obj.optLong("tenggat")
                )
            }
        }.getOrDefault(emptyList())

        return RingkasanWidget(true, uid, jumlah, daftar)
    }

    /** Mengambil indeks tugas aktif yang sedang dipilih pada instance widget. */
    fun bacaIndeks(context: Context, idWidget: Int, totalItem: Int): Int {
        if (totalItem <= 0) return 0
        val prefs = context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE)
        val tersimpan = prefs.getInt(KUNCI_INDEKS_PREFIX + idWidget, 0)
        return Math.floorMod(tersimpan, totalItem)
    }

    /** Menggeser indeks item aktif pada widget secara melingkar sesuai `selisih`. */
    fun geserIndeks(context: Context, idWidget: Int, selisih: Int, totalItem: Int): Int {
        if (totalItem <= 0) return 0
        val sekarang = bacaIndeks(context, idWidget, totalItem)
        val baru = Math.floorMod(sekarang + selisih, totalItem)
        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KUNCI_INDEKS_PREFIX + idWidget, baru)
            .apply()
        return baru
    }

    /** Menghapus state indeks dan slot tampilan saat instance widget dihapus. */
    fun hapusIndeks(context: Context, idWidget: Int) {
        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE).edit()
            .remove(KUNCI_INDEKS_PREFIX + idWidget)
            .remove(KUNCI_SLOT_PREFIX + idWidget)
            .apply()
    }

    /** Membaca indeks slot halaman tampilan widget saat ini. */
    fun bacaSlot(context: Context, idWidget: Int): Int =
        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE)
            .getInt(KUNCI_SLOT_PREFIX + idWidget, 0)
            .coerceIn(0, 1)

    /** Menukar slot tampilan widget antara dua mode tampilan. */
    fun toggleSlot(context: Context, idWidget: Int): Int {
        val baru = 1 - bacaSlot(context, idWidget)
        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KUNCI_SLOT_PREFIX + idWidget, baru)
            .apply()
        return baru
    }

    /** Menghapus seluruh cache data widget saat pengguna keluar akun. */
    fun kosongkan(context: Context) {
        context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
