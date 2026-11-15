package com.studymate.app.data.pengingat

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.data.model.Tugas
import com.studymate.app.notifikasi.PenerimaAlarmPengingat
import com.studymate.app.util.Waktu
import java.util.concurrent.TimeUnit

/** Menjadwalkan dan membatalkan alarm pengingat exact melalui [AlarmManager] untuk tugas dan jadwal kuliah. */
class PenjadwalPengingat(private val context: Context) {

    private val prefs = context.getSharedPreferences(NAMA_PREFS, Context.MODE_PRIVATE)

    /** Menjadwalkan semua pengingat bawaan dan pengingat manual yang masih di masa depan untuk [tugas]. */
    fun jadwalkanTugas(tugas: Tugas) {
        batalkanTugas(tugas.id)
        if (tugas.id.isBlank() || tugas.idPengguna.isBlank() || tugas.sudahSelesai) return

        val sekarang = System.currentTimeMillis()
        val jadwalAlarm = mutableListOf<Pair<String, Long>>()

        tugas.pengingatMenit.distinct().forEach { menit ->
            val waktu = tugas.tenggatWaktu - TimeUnit.MINUTES.toMillis(menit.toLong())
            if (waktu > sekarang) {
                jadwalAlarm.add("M_$menit" to waktu)
            }
        }

        tugas.waktuPengingatManual?.let { waktuManual ->
            if (waktuManual > sekarang) {
                jadwalAlarm.add(JENIS_MANUAL to waktuManual)
            }
        }

        jadwalAlarm.forEach { (jenis, waktu) ->
            val kunci = kunciUnik(TIPE_TUGAS, tugas.id, jenis)
            val kodeRequest = kunci.hashCode()
            val intent = buatIntentAlarm(
                uidPemilik = tugas.idPengguna,
                idItem = tugas.id,
                tipeItem = TIPE_TUGAS,
                jenis = jenis,
                judul = tugas.judul,
                tenggatWaktu = tugas.tenggatWaktu,
                ruangan = "",
                hariJadwal = 0,
                jamMulaiMenit = 0,
                ingatkanMenit = 0
            )
            pasangAlarm(kodeRequest, waktu, intent)
            simpanKodeAlarm(kunci, kodeRequest)
        }
    }

    /** Menjadwalkan alarm kelas mingguan terdekat sebelum jam mulai untuk [jadwal]. */
    fun jadwalkanJadwal(jadwal: JadwalKuliah) {
        batalkanJadwal(jadwal.id)
        if (jadwal.id.isBlank() || jadwal.idPengguna.isBlank() || jadwal.ingatkanMenitSebelum <= 0) {
            return
        }

        val waktuBerikutnya = Waktu.hitungPengingatKelasBerikutnya(
            hariIso = jadwal.hari,
            jamMulaiMenit = jadwal.jamMulaiMenit,
            ingatkanMenitSebelum = jadwal.ingatkanMenitSebelum,
            sekarang = System.currentTimeMillis()
        ) ?: return

        val kunci = kunciUnik(TIPE_JADWAL, jadwal.id, JENIS_KULIAH)
        val kodeRequest = kunci.hashCode()
        val intent = buatIntentAlarm(
            uidPemilik = jadwal.idPengguna,
            idItem = jadwal.id,
            tipeItem = TIPE_JADWAL,
            jenis = JENIS_KULIAH,
            judul = jadwal.namaMataKuliah,
            tenggatWaktu = 0L,
            ruangan = jadwal.ruangan,
            hariJadwal = jadwal.hari,
            jamMulaiMenit = jadwal.jamMulaiMenit,
            ingatkanMenit = jadwal.ingatkanMenitSebelum
        )
        pasangAlarm(kodeRequest, waktuBerikutnya, intent)
        simpanKodeAlarm(kunci, kodeRequest)
    }

    /** Membatalkan seluruh alarm pengingat yang terdaftar untuk tugas dengan [idTugas]. */
    fun batalkanTugas(idTugas: String) {
        batalkanBerdasarkanPrefix("${TIPE_TUGAS}_${idTugas}_")
    }

    /** Membatalkan alarm pengingat yang terdaftar untuk jadwal kuliah dengan [idJadwal]. */
    fun batalkanJadwal(idJadwal: String) {
        batalkanBerdasarkanPrefix("${TIPE_JADWAL}_${idJadwal}_")
    }

    /** Membatalkan seluruh alarm StudyMate yang tersimpan pada perangkat, biasanya saat logout. */
    fun batalkanSemua() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        prefs.all.forEach { (_, nilai) ->
            val kode = nilai as? Int ?: return@forEach
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                kode,
                Intent(context, PenerimaAlarmPengingat::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager?.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        prefs.edit().clear().apply()
    }

    /** Membatalkan seluruh [PendingIntent] yang cocok dengan [prefix] kunci pada registry lokal. */
    private fun batalkanBerdasarkanPrefix(prefix: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val editor = prefs.edit()
        prefs.all.forEach { (kunci, nilai) ->
            if (!kunci.startsWith(prefix)) return@forEach
            val kode = nilai as? Int
            if (kode != null) {
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    kode,
                    Intent(context, PenerimaAlarmPengingat::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pendingIntent != null) {
                    alarmManager?.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            }
            editor.remove(kunci)
        }
        editor.apply()
    }

    /** Memasang alarm exact (atau fallback set biasa jika izin ditolak) pada [waktu] target. */
    private fun pasangAlarm(kodeRequest: Int, waktu: Long, intent: Intent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            kodeRequest,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    waktu,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, waktu, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.w("PenjadwalPengingat", "Tidak memiliki izin exact alarm, gunakan set biasa", e)
            alarmManager.set(AlarmManager.RTC_WAKEUP, waktu, pendingIntent)
        }
    }

    /** Membentuk [Intent] broadcast lengkap untuk diproses oleh [PenerimaAlarmPengingat]. */
    private fun buatIntentAlarm(
        uidPemilik: String,
        idItem: String,
        tipeItem: String,
        jenis: String,
        judul: String,
        tenggatWaktu: Long,
        ruangan: String,
        hariJadwal: Int,
        jamMulaiMenit: Int,
        ingatkanMenit: Int
    ): Intent = Intent(context, PenerimaAlarmPengingat::class.java).apply {
        putExtra(PenerimaAlarmPengingat.KUNCI_UID_PEMILIK, uidPemilik)
        putExtra(PenerimaAlarmPengingat.KUNCI_ID_ITEM, idItem)
        putExtra(PenerimaAlarmPengingat.KUNCI_TIPE_ITEM, tipeItem)
        putExtra(PenerimaAlarmPengingat.KUNCI_JENIS, jenis)
        putExtra(PenerimaAlarmPengingat.KUNCI_JUDUL, judul)
        putExtra(PenerimaAlarmPengingat.KUNCI_TENGGAT, tenggatWaktu)
        putExtra(PenerimaAlarmPengingat.KUNCI_RUANGAN, ruangan)
        putExtra(PenerimaAlarmPengingat.KUNCI_HARI_JADWAL, hariJadwal)
        putExtra(PenerimaAlarmPengingat.KUNCI_JAM_MULAI, jamMulaiMenit)
        putExtra(PenerimaAlarmPengingat.KUNCI_INGATKAN_MENIT, ingatkanMenit)
    }

    /** Mencatat request code alarm ke SharedPreferences agar dapat dibatalkan nanti. */
    private fun simpanKodeAlarm(kunci: String, kodeRequest: Int) {
        prefs.edit().putInt(kunci, kodeRequest).apply()
    }

    /** Menghasilkan kunci registry unik per kombinasi tipe, ID item, dan jenis pengingat. */
    private fun kunciUnik(tipe: String, idItem: String, jenis: String): String =
        "${tipe}_${idItem}_$jenis"

    companion object {
        const val TIPE_TUGAS = "TUGAS"
        const val TIPE_JADWAL = "JADWAL"
        const val JENIS_MANUAL = "MANUAL"
        const val JENIS_KULIAH = "KULIAH"
        private const val NAMA_PREFS = "studymate_alarm_registry"
    }
}

