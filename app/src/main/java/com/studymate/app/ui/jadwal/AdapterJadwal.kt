package com.studymate.app.ui.jadwal

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studymate.app.R
import com.studymate.app.data.model.JadwalKuliah
import com.studymate.app.databinding.ItemJadwalBinding
import com.studymate.app.ui.umum.animasikanMuncul
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.util.Waktu

/** Adapter RecyclerView untuk menampilkan daftar jadwal kuliah beserta aksi klik dan tekan lama. */
class AdapterJadwal(
    private val saatDiklik: (JadwalKuliah) -> Unit,
    private val saatTekanLama: (JadwalKuliah) -> Unit
) : ListAdapter<JadwalKuliah, AdapterJadwal.PemegangJadwal>(PembandingJadwal) {

    private var posisiTeranimasi = -1

    /** Membuat ViewHolder kartu jadwal kuliah baru. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PemegangJadwal {
        val binding = ItemJadwalBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PemegangJadwal(binding)
    }

    /** Mengikat data [JadwalKuliah] pada posisi adapter dan menganimasikan item pertama kali muncul. */
    override fun onBindViewHolder(holder: PemegangJadwal, position: Int) {
        holder.ikat(getItem(position))
        val pos = holder.bindingAdapterPosition
        if (pos != RecyclerView.NO_POSITION && pos > posisiTeranimasi && pos < 10) {
            posisiTeranimasi = pos
            holder.itemView.animasikanMuncul(pos)
        }
    }

    /** ViewHolder satu item kartu jadwal kuliah dengan tint bar hari yang di-cache. */
    inner class PemegangJadwal(
        private val binding: ItemJadwalBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        /** Mengisi teks mata kuliah, jam, ruangan, dosen, pengingat, serta warna bar hari. */
        fun ikat(jadwal: JadwalKuliah) {
            binding.root.animate().cancel()
            val konteks = binding.root.context
            binding.teksWaktuJadwal.text = "${Waktu.formatMenitHarian(jadwal.jamMulaiMenit)} - ${Waktu.formatMenitHarian(jadwal.jamSelesaiMenit)}"
            binding.teksMataKuliahJadwal.text = jadwal.namaMataKuliah

            val dosen = jadwal.dosen?.takeIf { it.isNotBlank() }
            binding.teksInfoRuangDosen.text = if (dosen != null) {
                "${jadwal.ruangan}  •  $dosen"
            } else {
                jadwal.ruangan
            }

            if (jadwal.ingatkanMenitSebelum > 0) {
                binding.teksBadgePengingatJadwal.isVisible = true
                binding.teksBadgePengingatJadwal.text = konteks.getString(
                    R.string.label_badge_pengingat_kuliah,
                    jadwal.ingatkanMenitSebelum
                )
            } else {
                binding.teksBadgePengingatJadwal.isVisible = false
            }

            binding.root.setOnClickListener { view ->
                view.umpanBalikKetuk()
                saatDiklik(jadwal)
            }
            binding.root.setOnLongClickListener {
                saatTekanLama(jadwal)
                true
            }
        }
    }

    /** DiffUtil pembanding item jadwal agar RecyclerView hanya memperbarui baris yang berubah. */
    private object PembandingJadwal : DiffUtil.ItemCallback<JadwalKuliah>() {
        /** Memeriksa apakah dua objek jadwal merujuk pada ID dokumen yang sama. */
        override fun areItemsTheSame(lama: JadwalKuliah, baru: JadwalKuliah): Boolean =
            lama.id == baru.id

        /** Memeriksa apakah seluruh isi properti jadwal masih identik. */
        override fun areContentsTheSame(lama: JadwalKuliah, baru: JadwalKuliah): Boolean =
            lama == baru
    }
}

