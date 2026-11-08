package com.studymate.app.ui.tugas

import android.content.res.ColorStateList
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.ItemTugasBinding
import com.studymate.app.ui.umum.animasikanMuncul
import com.studymate.app.ui.umum.labelKategori
import com.studymate.app.ui.umum.labelPrioritas
import com.studymate.app.ui.umum.teksSisaWaktu
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.ui.umum.warnaTeksPrioritas
import com.studymate.app.util.Waktu

/** Adapter RecyclerView daftar tugas dengan animasi centang, tint prioritas ter-cache, dan diffing. */
class AdapterTugas(
    private val saatDiklik: (Tugas) -> Unit,
    private val saatStatusDiubah: (Tugas, Boolean) -> Unit,
    private val saatTekanLama: (Tugas) -> Unit
) : ListAdapter<Tugas, AdapterTugas.PemegangTugas>(PembandingTugas) {

    private var posisiTeranimasi = -1

    /** Membuat ViewHolder kartu tugas baru. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PemegangTugas {
        val binding = ItemTugasBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PemegangTugas(binding)
    }

    /** Mengikat data [Tugas] pada posisi adapter dan memicu animasi muncul pada item awal. */
    override fun onBindViewHolder(holder: PemegangTugas, position: Int) {
        holder.ikat(getItem(position))
        val pos = holder.bindingAdapterPosition
        if (pos != RecyclerView.NO_POSITION && pos > posisiTeranimasi && pos < 10) {
            posisiTeranimasi = pos
            holder.itemView.animasikanMuncul(pos)
        }
    }

    /** ViewHolder satu item tugas dengan tint badge prioritas yang di-cache. */
    inner class PemegangTugas(
        private val binding: ItemTugasBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val warnaSelesai = ContextCompat.getColor(
            binding.root.context,
            R.color.status_selesai_teks
        )
        private val tintSelesai = ColorStateList.valueOf(warnaSelesai)
        private val warnaTinggi = ContextCompat.getColor(
            binding.root.context,
            R.color.prioritas_tinggi_teks
        )
        private val tintTinggi = ColorStateList.valueOf(warnaTinggi)
        private val warnaSedang = ContextCompat.getColor(
            binding.root.context,
            R.color.prioritas_sedang_teks
        )
        private val tintSedang = ColorStateList.valueOf(warnaSedang)
        private val warnaRendah = ContextCompat.getColor(
            binding.root.context,
            R.color.prioritas_rendah_teks
        )
        private val tintRendah = ColorStateList.valueOf(warnaRendah)

        /** Merender judul, mata kuliah, kategori, prioritas, sisa waktu, lampiran, dan status centang. */
        fun ikat(tugas: Tugas) {
            binding.root.animate().cancel()
            binding.kotakSelesai.animate().cancel()
            binding.kotakSelesai.scaleX = 1f
            binding.kotakSelesai.scaleY = 1f

            val konteks = binding.root.context
            val selesai = tugas.sudahSelesai

            binding.root.alpha = if (selesai) 0.68f else 1f
            binding.teksJudul.text = tugas.judul
            binding.teksMataKuliahKategori.text = "${tugas.namaMataKuliah}  ·  ${konteks.getString(labelKategori(tugas.kategori))}"
            binding.teksDeadline.text = "·  ${Waktu.formatTanggalRingkas(tugas.tenggatWaktu)}"

            binding.teksJudul.paintFlags = if (selesai) {
                binding.teksJudul.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.teksJudul.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            if (selesai) {
                binding.teksPrioritas.setText(R.string.status_selesai)
                binding.teksPrioritas.setTextColor(warnaSelesai)
                ViewCompat.setBackgroundTintList(binding.titikPrioritas, tintSelesai)
                binding.teksSisaWaktu.isVisible = false
            } else {
                binding.teksPrioritas.text = konteks.getString(labelPrioritas(tugas.prioritas))
                val (warnaPrioritas, tintPrioritas) = when (tugas.prioritas) {
                    Tugas.PRIORITAS_TINGGI -> warnaTinggi to tintTinggi
                    Tugas.PRIORITAS_SEDANG -> warnaSedang to tintSedang
                    else -> warnaRendah to tintRendah
                }
                binding.teksPrioritas.setTextColor(warnaPrioritas)
                ViewCompat.setBackgroundTintList(binding.titikPrioritas, tintPrioritas)
                binding.teksSisaWaktu.isVisible = true
                binding.teksSisaWaktu.text = teksSisaWaktu(
                    konteks,
                    tugas.tenggatWaktu,
                    System.currentTimeMillis()
                )
            }

            binding.kotakSelesai.setOnCheckedChangeListener(null)
            binding.kotakSelesai.isChecked = selesai
            binding.kotakSelesai.contentDescription = konteks.getString(
                if (selesai) R.string.batalkan_selesai else R.string.tandai_selesai
            )
            binding.kotakSelesai.setOnCheckedChangeListener { tombol, dicek ->
                if (dicek) tombol.umpanBalikKonfirmasi() else tombol.umpanBalikKetuk()
                tombol.animate()
                    .scaleX(1.18f)
                    .scaleY(1.18f)
                    .setDuration(80L)
                    .withLayer()
                    .withEndAction {
                        tombol.animate().scaleX(1f).scaleY(1f).setDuration(105L).withLayer().start()
                    }
                    .start()
                binding.root.animate()
                    .alpha(if (dicek) 0.68f else 1f)
                    .setDuration(150L)
                    .withLayer()
                    .start()
                saatStatusDiubah(tugas, dicek)
            }

            binding.root.setOnClickListener { view ->
                view.umpanBalikKetuk()
                saatDiklik(tugas)
            }
            binding.root.setOnLongClickListener {
                saatTekanLama(tugas)
                true
            }
        }
    }

    /** DiffUtil pembanding item tugas agar RecyclerView hanya merender item yang berubah. */
    private object PembandingTugas : DiffUtil.ItemCallback<Tugas>() {
        /** Memeriksa apakah dua objek tugas memiliki ID yang sama. */
        override fun areItemsTheSame(tugasLama: Tugas, tugasBaru: Tugas): Boolean =
            tugasLama.id == tugasBaru.id

        /** Memeriksa apakah seluruh isi bidang tugas masih identik. */
        override fun areContentsTheSame(tugasLama: Tugas, tugasBaru: Tugas): Boolean =
            tugasLama == tugasBaru
    }
}

