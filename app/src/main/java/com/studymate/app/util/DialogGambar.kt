package com.studymate.app.util

import android.app.Dialog
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import com.studymate.app.databinding.DialogGambarPenuhBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Utilitas penampil dialog pratinjau gambar lampiran beresolusi layar penuh. */
object DialogGambar {

    /** Memuat bitmap dari [uriLampiran] di thread IO dan menampilkannya pada dialog fullscreen yang bisa di-zoom. */
    fun tampilkan(context: Context, uriLampiran: String?) {
        if (uriLampiran.isNullOrBlank()) return
        val dialog = Dialog(context)
        val isi = DialogGambarPenuhBinding.inflate(LayoutInflater.from(context))
        val pekerjaan = Job()
        val aplikasi = context.applicationContext
        CoroutineScope(pekerjaan + Dispatchers.Main).launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    PenyimpanGambar.bacaBitmap(aplikasi, Uri.parse(uriLampiran))
                }.getOrNull()
            }
            if (dialog.isShowing) {
                if (bitmap != null) {
                    isi.gambarPenuh.setImageBitmap(bitmap)
                } else {
                    isi.gambarPenuh.setImageURI(Uri.parse(uriLampiran))
                }
            }
        }
        dialog.setOnDismissListener { pekerjaan.cancel() }
        dialog.setContentView(isi.root)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        isi.root.setOnClickListener { dialog.dismiss() }
        isi.tombolTutupGambar.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}

