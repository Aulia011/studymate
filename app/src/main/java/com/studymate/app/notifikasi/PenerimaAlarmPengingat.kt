package com.studymate.app.notifikasi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.studymate.app.R
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.model.Tugas
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.preferensi.PengaturanAplikasi
import com.studymate.app.ui.detail.DetailTugasActivity
import com.studymate.app.ui.utama.MainActivity
import com.studymate.app.util.Waktu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** BroadcastReceiver untuk mengeksekusi alarm pengingat tugas/kuliah dan menjadwalkan ulang setelah boot. */
class PenerimaAlarmPengingat : BroadcastReceiver() {

    /** Memproses broadcast alarm masuk atau menyusun ulang alarm ketika perangkat selesai boot. */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            jadwalkanUlangSetelahBoot(context)
            return
        }

        val uidPemilik = intent.getStringExtra(KUNCI_UID_PEMILIK).orEmpty()
        val idItem = intent.getStringExtra(KUNCI_ID_ITEM).orEmpty()
        val tipeItem = intent.getStringExtra(KUNCI_TIPE_ITEM) ?: PenjadwalPengingat.TIPE_TUGAS
        val jenis = intent.getStringExtra(KUNCI_JENIS).orEmpty()
        val judul = intent.getStringExtra(KUNCI_JUDUL).orEmpty()
        val tenggat = intent.getLongExtra(KUNCI_TENGGAT, 0L)
        val ruangan = intent.getStringExtra(KUNCI_RUANGAN).orEmpty()
        val hariJadwal = intent.getIntExtra(KUNCI_HARI_JADWAL, 0)
        val jamMulai = intent.getIntExtra(KUNCI_JAM_MULAI, 0)
        val ingatkanMenit = intent.getIntExtra(KUNCI_INGATKAN_MENIT, 0)

        if (uidPemilik.isBlank() || idItem.isBlank() || judul.isBlank()) return
        val uidAktif = FirebaseAuth.getInstance().currentUser?.uid
        if (uidAktif != uidPemilik) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val suara = PengaturanAplikasi(context).ambilSuaraAktif()
                if (tipeItem == PenjadwalPengingat.TIPE_JADWAL) {
                    val jamMulaiTeks = Waktu.formatMenitHarian(jamMulai)
                    val judulNotif = context.getString(R.string.notifikasi_kuliah_judul, judul)
                    val pesan = context.getString(R.string.notifikasi_kuliah_pesan, jamMulaiTeks, ruangan)
                    val intentBuka = Intent(context, MainActivity::class.java).apply {
                        putExtra(MainActivity.EKSTRA_TAB_AWAL, MainActivity.TAB_JADWAL)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    NotifikasiTugas.tampilkan(
                        context = context,
                        kunciNotif = "jadwal_$idItem",
                        judulNotif = judulNotif,
                        pesan = pesan,
                        suara = suara,
                        intentBuka = intentBuka
                    )
                    if (hariJadwal in 1..7 && ingatkanMenit > 0) {
                        PenjadwalPengingat(context).jadwalkanJadwal(
                            JadwalKuliah(
                                id = idItem,
                                idPengguna = uidPemilik,
                                namaMataKuliah = judul,
                                hari = hariJadwal,
                                jamMulaiMenit = jamMulai,
                                ruangan = ruangan,
                                ingatkanMenitSebelum = ingatkanMenit
                            )
                        )
                    }
                } else {
                    val jamTenggat = Waktu.formatJam(tenggat)
                    val pesan = formatPesanTugas(context, jenis, jamTenggat, tenggat, judul)
                    val judulNotif = context.getString(R.string.notifikasi_judul, judul)
                    val intentBuka = Intent(context, DetailTugasActivity::class.java).apply {
                        putExtra(DetailTugasActivity.EKSTRA_ID_TUGAS, idItem)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    NotifikasiTugas.tampilkan(
                        context = context,
                        kunciNotif = "tugas_${idItem}_$jenis",
                        judulNotif = judulNotif,
                        pesan = pesan,
                        suara = suara,
                        intentBuka = intentBuka
                    )
                }
            } catch (e: Throwable) {
                Log.e("PenerimaAlarm", "Gagal memproses pengingat $idItem", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    /** Mengambil seluruh tugas dan jadwal pengguna aktif dari Firestore untuk menjadwalkan ulang alarm pasca-boot. */
    private fun jadwalkanUlangSetelahBoot(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = FirebaseFirestore.getInstance()
                val penjadwal = PenjadwalPengingat(context)
                val tugasDocs = db.collection("users").document(uid).collection("tasks").get().await()
                tugasDocs.documents.mapNotNull { doc ->
                    doc.toObject(Tugas::class.java)?.copy(id = doc.id, idPengguna = uid)
                }.forEach { penjadwal.jadwalkanTugas(it) }

                val jadwalDocs = db.collection("users").document(uid).collection("schedules").get().await()
                jadwalDocs.documents.mapNotNull { doc ->
                    doc.toObject(JadwalKuliah::class.java)?.copy(id = doc.id, idPengguna = uid)
                }.forEach { penjadwal.jadwalkanJadwal(it) }
            } catch (e: Throwable) {
                Log.w("PenerimaAlarm", "Gagal menjadwalkan ulang setelah boot", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val KUNCI_UID_PEMILIK = "uid_pemilik"
        const val KUNCI_ID_ITEM = "id_item"
        const val KUNCI_TIPE_ITEM = "tipe_item"
        const val KUNCI_JENIS = "jenis"
        const val KUNCI_JUDUL = "judul"
        const val KUNCI_TENGGAT = "tenggat"
        const val KUNCI_RUANGAN = "ruangan"
        const val KUNCI_HARI_JADWAL = "hari_jadwal"
        const val KUNCI_JAM_MULAI = "jam_mulai"
        const val KUNCI_INGATKAN_MENIT = "ingatkan_menit"

        /** Membentuk teks isi notifikasi tugas berdasarkan jenis pengingat dan waktu tenggat. */
        fun formatPesanTugas(
            context: Context,
            jenis: String,
            jamTenggat: String,
            tenggat: Long,
            judul: String
        ): String = when {
            jenis == PenjadwalPengingat.JENIS_MANUAL -> context.getString(
                R.string.notifikasi_pesan_manual,
                judul,
                Waktu.formatTanggalRingkas(tenggat)
            )
            jenis == "M_1440" -> context.getString(R.string.notifikasi_pesan_h1, jamTenggat, judul)
            jenis == "M_120" -> context.getString(R.string.notifikasi_pesan_2jam, jamTenggat, judul)
            jenis == "M_0" -> context.getString(R.string.notifikasi_pesan_pas, judul)
            jenis.startsWith("M_") -> {
                val menit = jenis.removePrefix("M_").toIntOrNull() ?: 0
                if (menit > 0) {
                    context.getString(R.string.notifikasi_pesan_menit, menit, jamTenggat, judul)
                } else {
                    context.getString(R.string.notifikasi_pesan_pas, judul)
                }
            }
            else -> context.getString(R.string.notifikasi_pesan_pas, judul)
        }
    }
}

