package com.studymate.app.ui.kalender

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.studymate.app.R
import com.studymate.app.data.model.Tugas
import com.studymate.app.databinding.ItemHariKalenderBinding
import com.studymate.app.ui.umum.umpanBalikKetuk

/** Adapter grid kalender untuk menampilkan tanggal per minggu/bulan beserta titik indikator tugas. */
class AdapterHariKalender(
    private val saatDiklik: (HariKalender) -> Unit
) : ListAdapter<HariKalender, AdapterHariKalender.PemegangHari>(PembandingHari) {

    /** Membuat ViewHolder sel tanggal kalender baru. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PemegangHari {
        val binding = ItemHariKalenderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PemegangHari(binding)
    }

    /** Mengikat data sel [HariKalender] pada [position]. */
    override fun onBindViewHolder(holder: PemegangHari, position: Int) {
        holder.ikat(getItem(position))
    }

    /** ViewHolder satu sel tanggal pada grid kalender dengan warna status di-cache. */
    inner class PemegangHari(
        private val binding: ItemHariKalenderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val warnaUtama = MaterialColors.getColor(
            binding.teksTanggal,
            com.google.android.material.R.attr.colorPrimary
        )
        private val warnaDiAtasUtama = MaterialColors.getColor(
            binding.teksTanggal,
            com.google.android.material.R.attr.colorOnPrimary
        )
        private val warnaTeks = MaterialColors.getColor(
            binding.teksTanggal,
            com.google.android.material.R.attr.colorOnSurface
        )
        private val warnaSekunder = MaterialColors.getColor(
            binding.teksTanggal,
            com.google.android.material.R.attr.colorOnSurfaceVariant
        )
        private val tintSelesai = ColorStateList.valueOf(
            MaterialColors.getColor(
                binding.teksTanggal,
                com.google.android.material.R.attr.colorOutline
            )
        )
        private val tintTinggi = ColorStateList.valueOf(
            ContextCompat.getColor(binding.root.context, R.color.prioritas_tinggi_teks)
        )
        private val tintSedang = ColorStateList.valueOf(
            ContextCompat.getColor(binding.root.context, R.color.prioritas_sedang_teks)
        )
        private val tintRendah = ColorStateList.valueOf(
            ContextCompat.getColor(binding.root.context, R.color.prioritas_rendah_teks)
        )

        /** Mengatur teks tanggal, gaya pilihan/hari ini, serta maksimal tiga titik indikator prioritas. */
        fun ikat(hari: HariKalender) {
            val teks = binding.teksTanggal
            teks.text = hari.tanggal.toString()

            teks.alpha = if (hari.dalamBulan || hari.terpilih) 1f else 0.5f

            when {
                hari.terpilih -> {
                    teks.setBackgroundResource(R.drawable.bg_hari_terpilih)
                    teks.setTextColor(warnaDiAtasUtama)
                    teks.setTypeface(null, Typeface.BOLD)
                }
                hari.hariIni -> {
                    teks.setBackgroundResource(R.drawable.bg_hari_ini)
                    teks.setTextColor(warnaUtama)
                    teks.setTypeface(null, Typeface.BOLD)
                }
                else -> {
                    teks.background = null
                    teks.setTextColor(if (hari.akhirPekan) warnaSekunder else warnaTeks)
                    teks.setTypeface(null, Typeface.NORMAL)
                }
            }

            if (hari.semuaSelesai) {
                binding.titikSatu.visibility = View.VISIBLE
                ViewCompat.setBackgroundTintList(binding.titikSatu, tintSelesai)
                binding.titikDua.isVisible = false
                binding.titikTiga.isVisible = false
            } else {
                aturTitik(binding.titikSatu, hari.daftarPrioritas.getOrNull(0), true)
                aturTitik(binding.titikDua, hari.daftarPrioritas.getOrNull(1), false)
                aturTitik(binding.titikTiga, hari.daftarPrioritas.getOrNull(2), false)
            }

            binding.root.setOnClickListener { view ->
                view.umpanBalikKetuk()
                saatDiklik(hari)
            }
        }

        /** Menampilkan dan mewarnai satu titik indikator prioritas tugas pada sel tanggal. */
        private fun aturTitik(
            viewTitik: View,
            prioritas: String?,
            pertama: Boolean
        ) {
            if (prioritas != null) {
                viewTitik.visibility = View.VISIBLE
                val tint = when (prioritas) {
                    Tugas.PRIORITAS_TINGGI -> tintTinggi
                    Tugas.PRIORITAS_SEDANG -> tintSedang
                    else -> tintRendah
                }
                ViewCompat.setBackgroundTintList(viewTitik, tint)
            } else {
                viewTitik.visibility = if (pertama) View.INVISIBLE else View.GONE
            }
        }
    }

    /** DiffUtil pembanding sel kalender agar hanya tanggal berubah yang dirender ulang. */
    private object PembandingHari : DiffUtil.ItemCallback<HariKalender>() {
        /** Memeriksa apakah dua sel mewakili tanggal epoch yang sama. */
        override fun areItemsTheSame(lama: HariKalender, baru: HariKalender): Boolean =
            lama.waktu == baru.waktu

        /** Memeriksa apakah isi dan indikator tugas pada kedua sel masih identik. */
        override fun areContentsTheSame(lama: HariKalender, baru: HariKalender): Boolean =
            lama == baru
    }
}
