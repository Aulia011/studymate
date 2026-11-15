package com.studymate.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.studymate.app.R
import com.studymate.app.ui.auth.LoginActivity
import com.studymate.app.ui.detail.DetailTugasActivity
import com.studymate.app.ui.form.TambahEditTugasActivity
import com.studymate.app.ui.umum.teksSisaWaktu
import com.studymate.app.ui.umum.warnaTeksPrioritas
import com.studymate.app.ui.utama.MainActivity
import com.studymate.app.util.Waktu

/** AppWidget layar utama yang menampilkan ringkasan serta daftar tugas mendesak dengan toggle cepat. */
class WidgetStudyMate : AppWidgetProvider() {

    /** Menangani aksi broadcast widget seperti ganti halaman, tukar slot, dan toggle selesai. */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val aksi = intent.action ?: return
        if (aksi != ACTION_PREV && aksi != ACTION_NEXT) return

        val idWidget = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (idWidget == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val total = PenyimpanWidget.baca(context).daftarTerdekat.size
        if (total > 0) {
            val delta = if (aksi == ACTION_NEXT) 1 else -1
            PenyimpanWidget.geserIndeks(context, idWidget, delta, total)
            if (total > 1) {
                PenyimpanWidget.toggleSlot(context, idWidget)
            }
        }
        perbaruiWidget(context, AppWidgetManager.getInstance(context), idWidget)
    }

    /** Memperbarui seluruh instance widget ketika sistem memicu pembaruan berkala. */
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { idWidget ->
            perbaruiWidget(context, appWidgetManager, idWidget)
        }
    }

    /** Membersihkan preferensi state widget yang dihapus pengguna dari layar utama. */
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { idWidget ->
            PenyimpanWidget.hapusIndeks(context, idWidget)
        }
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        const val ACTION_PREV = "com.studymate.app.ACTION_WIDGET_PREV"
        const val ACTION_NEXT = "com.studymate.app.ACTION_WIDGET_NEXT"

        /** Memicu pembaruan tampilan pada seluruh instance [WidgetStudyMate] aktif. */
        fun perbaruiSemua(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val komponen = ComponentName(context, WidgetStudyMate::class.java)
            val semuaId = appWidgetManager.getAppWidgetIds(komponen)
            if (semuaId.isEmpty()) return
            semuaId.forEach { idWidget ->
                perbaruiWidget(context, appWidgetManager, idWidget)
            }
        }

        /** Menyusun `RemoteViews` dan memasang PendingIntent untuk satu instance widget. */
        private fun perbaruiWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            idWidget: Int
        ) {
            val uidSaatIni = FirebaseAuth.getInstance().currentUser?.uid
            val cache = PenyimpanWidget.baca(context)
            val validUntukUser = !uidSaatIni.isNullOrBlank() &&
                cache.sudahMasuk &&
                cache.uidPemilik == uidSaatIni

            val views = RemoteViews(context.packageName, R.layout.widget_studymate)

            val intentRoot = Intent(
                context,
                if (uidSaatIni.isNullOrBlank()) LoginActivity::class.java else MainActivity::class.java
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widgetRoot,
                PendingIntent.getActivity(
                    context,
                    1000 + idWidget,
                    intentRoot,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            val intentTambah = Intent(
                context,
                if (uidSaatIni.isNullOrBlank()) LoginActivity::class.java else TambahEditTugasActivity::class.java
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widgetTombolTambah,
                PendingIntent.getActivity(
                    context,
                    2000 + idWidget,
                    intentTambah,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            if (!validUntukUser || cache.daftarTerdekat.isEmpty()) {
                views.setTextViewText(R.id.widgetSubjudul, "")
                views.setViewVisibility(R.id.widgetFlipper, View.GONE)
                views.setViewVisibility(R.id.widgetNavigasi, View.GONE)
                views.setViewVisibility(R.id.widgetPesanKosong, View.VISIBLE)
                views.setTextViewText(
                    R.id.widgetPesanKosong,
                    context.getString(
                        if (uidSaatIni.isNullOrBlank()) R.string.widget_butuh_masuk
                        else R.string.widget_kosong
                    )
                )
                appWidgetManager.updateAppWidget(idWidget, views)
                return
            }

            val daftar = cache.daftarTerdekat
            val indeks = PenyimpanWidget.bacaIndeks(context, idWidget, daftar.size)
            val slot = PenyimpanWidget.bacaSlot(context, idWidget)
            val item = daftar[indeks]

            views.setTextViewText(
                R.id.widgetSubjudul,
                "·  " + context.getString(R.string.widget_jumlah_aktif, cache.jumlahAktif)
            )
            views.setViewVisibility(R.id.widgetPesanKosong, View.GONE)
            views.setViewVisibility(R.id.widgetFlipper, View.VISIBLE)
            views.setViewVisibility(R.id.widgetNavigasi, View.VISIBLE)

            isiSlot(context, views, slot, item, idWidget, System.currentTimeMillis())
            views.setDisplayedChild(R.id.widgetFlipper, slot)

            views.setTextViewText(
                R.id.widgetIndikator,
                context.getString(R.string.widget_posisi, indeks + 1, daftar.size)
            )

            val tampilNavigasi = daftar.size > 1
            views.setViewVisibility(
                R.id.widgetTombolPrev,
                if (tampilNavigasi) View.VISIBLE else View.INVISIBLE
            )
            views.setViewVisibility(
                R.id.widgetTombolNext,
                if (tampilNavigasi) View.VISIBLE else View.INVISIBLE
            )

            views.setOnClickPendingIntent(
                R.id.widgetTombolPrev,
                buatPendingBroadcast(context, ACTION_PREV, idWidget, 4000 + idWidget)
            )
            views.setOnClickPendingIntent(
                R.id.widgetTombolNext,
                buatPendingBroadcast(context, ACTION_NEXT, idWidget, 5000 + idWidget)
            )

            appWidgetManager.updateAppWidget(idWidget, views)
        }

        /** Mengisi satu slot baris tugas pada layout widget beserta aksi klik dan toggle selesai. */
        private fun isiSlot(
            context: Context,
            views: RemoteViews,
            slot: Int,
            item: ItemWidget,
            idWidget: Int,
            sekarang: Long
        ) {
            val idKartu = if (slot == 0) R.id.widgetKartu0 else R.id.widgetKartu1
            val idTitik = if (slot == 0) R.id.widgetTitikPrioritas0 else R.id.widgetTitikPrioritas1
            val idMatkul = if (slot == 0) R.id.widgetMataKuliah0 else R.id.widgetMataKuliah1
            val idSisa = if (slot == 0) R.id.widgetSisaWaktu0 else R.id.widgetSisaWaktu1
            val idJudul = if (slot == 0) R.id.widgetJudulTugas0 else R.id.widgetJudulTugas1
            val idTanggal = if (slot == 0) R.id.widgetTanggal0 else R.id.widgetTanggal1

            val warnaPrioritas = ContextCompat.getColor(context, warnaTeksPrioritas(item.prioritas))
            views.setInt(idTitik, "setColorFilter", warnaPrioritas)

            val matkul = item.namaMataKuliah.ifBlank { context.getString(R.string.app_name) }
            views.setTextViewText(idMatkul, matkul)
            views.setTextViewText(idJudul, item.judul)
            views.setTextViewText(idSisa, teksSisaWaktu(context, item.tenggatWaktu, sekarang))
            views.setTextViewText(idTanggal, Waktu.formatRingkasWidget(item.tenggatWaktu))

            val intentDetail = Intent(context, DetailTugasActivity::class.java).apply {
                putExtra(DetailTugasActivity.EKSTRA_ID_TUGAS, item.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                idKartu,
                PendingIntent.getActivity(
                    context,
                    3000 + idWidget * 2 + slot,
                    intentDetail,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }

        /** Membuat [PendingIntent] broadcast untuk aksi interaktif pada tombol widget. */
        private fun buatPendingBroadcast(
            context: Context,
            aksi: String,
            idWidget: Int,
            kodePermintaan: Int
        ): PendingIntent {
            val intent = Intent(context, WidgetStudyMate::class.java).apply {
                action = aksi
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, idWidget)
            }
            return PendingIntent.getBroadcast(
                context,
                kodePermintaan,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
