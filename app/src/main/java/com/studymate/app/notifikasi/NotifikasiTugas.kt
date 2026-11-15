package com.studymate.app.notifikasi

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.studymate.app.R
import com.studymate.app.data.preferensi.SuaraNotifikasi

/** Helper untuk membuat saluran notifikasi, pratinjau suara, dan menampilkan notifikasi pengingat. */
object NotifikasiTugas {

    private var pemutarPratinjau: MediaPlayer? = null

    /** Membuat ketiga saluran notifikasi StudyMate (cerah, lembut, sistem) pada Android O+. */
    fun buatSemuaSaluran(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val atributAudio = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        val deskripsi = context.getString(R.string.saluran_pengingat_deskripsi)
        val daftarSaluran = listOf(
            Triple(
                SuaraNotifikasi.CERAH.idSaluran,
                context.getString(R.string.saluran_pengingat_cerah),
                uriSuara(context, SuaraNotifikasi.CERAH)
            ),
            Triple(
                SuaraNotifikasi.LEMBUT.idSaluran,
                context.getString(R.string.saluran_pengingat_lembut),
                uriSuara(context, SuaraNotifikasi.LEMBUT)
            ),
            Triple(
                SuaraNotifikasi.SISTEM.idSaluran,
                context.getString(R.string.saluran_pengingat_sistem),
                uriSuara(context, SuaraNotifikasi.SISTEM)
            )
        )

        daftarSaluran.forEach { (idSaluran, nama, uri) ->
            val saluran = NotificationChannel(
                idSaluran,
                nama,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = deskripsi
                enableVibration(true)
                setSound(uri, atributAudio)
            }
            manager.createNotificationChannel(saluran)
        }
    }

    /** Mengembalikan [Uri] audio sesuai pilihan [suara] notifikasi. */
    fun uriSuara(context: Context, suara: SuaraNotifikasi): Uri = when (suara) {
        SuaraNotifikasi.CERAH -> Uri.parse(
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.notif_chime_cerah}"
        )
        SuaraNotifikasi.LEMBUT -> Uri.parse(
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.notif_lembut}"
        )
        SuaraNotifikasi.SISTEM -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    /** Memutar pratinjau nada [suara] di halaman pengaturan profil. */
    fun putarPratinjau(context: Context, suara: SuaraNotifikasi) {
        hentikanPratinjau()
        try {
            if (suara == SuaraNotifikasi.SISTEM) {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
                return
            }
            val rawRes = if (suara == SuaraNotifikasi.CERAH) {
                R.raw.notif_chime_cerah
            } else {
                R.raw.notif_lembut
            }
            val player = MediaPlayer.create(context.applicationContext, rawRes) ?: return
            pemutarPratinjau = player
            player.setOnCompletionListener {
                it.release()
                if (pemutarPratinjau === it) pemutarPratinjau = null
            }
            player.start()
        } catch (e: Throwable) {
            Log.w("NotifikasiTugas", "Gagal memutar pratinjau suara", e)
        }
    }

    /** Menghentikan dan melepas [MediaPlayer] pratinjau jika masih berjalan. */
    fun hentikanPratinjau() {
        try {
            pemutarPratinjau?.release()
        } catch (_: Throwable) {
        } finally {
            pemutarPratinjau = null
        }
    }

    /** Menampilkan notifikasi pengingat jika izin POST_NOTIFICATIONS terpenuhi. */
    fun tampilkan(
        context: Context,
        kunciNotif: String,
        judulNotif: String,
        pesan: String,
        suara: SuaraNotifikasi,
        intentBuka: Intent
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val idNumerik = kunciNotif.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            idNumerik,
            intentBuka,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, suara.idSaluran)
            .setSmallIcon(R.drawable.ic_notifikasi)
            .setContentTitle(judulNotif)
            .setContentText(pesan)
            .setStyle(NotificationCompat.BigTextStyle().bigText(pesan))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(uriSuara(context, suara))
        }

        NotificationManagerCompat.from(context).notify(idNumerik, builder.build())
    }
}

