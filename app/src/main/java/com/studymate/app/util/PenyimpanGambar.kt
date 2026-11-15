package com.studymate.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/** Pengelola kompresi, penyimpanan lokal, caching avatar, dan konversi Base64 untuk gambar StudyMate. */
object PenyimpanGambar {

    private const val TAG = "PenyimpanGambar"
    private const val UKURAN_MAKSIMAL = 1280
    private const val BATAS_BYTE_LAMPIRAN = 420_000
    private val cacheAvatar = LruCache<String, Bitmap>(24)

    /** Membuat berkas sementara kamera di cache dan URI [FileProvider]-nya. */
    fun buatBerkasKamera(context: Context): Pair<File, Uri> {
        val folder = File(context.cacheDir, "kamera").apply { mkdirs() }
        val berkas = File.createTempFile("foto_", ".jpg", folder)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.berkas",
            berkas
        )
        return berkas to uri
    }

    /** Membaca gambar dari [uri], mengompresnya menjadi JPEG, dan menyimpannya di folder `filesDir/lampiran`. */
    fun simpanDariUri(context: Context, uri: Uri): String? {
        return try {
            val bitmap = bacaBitmap(context, uri) ?: return null
            val folder = File(context.filesDir, "lampiran").apply { mkdirs() }
            val berkas = File(folder, "lampiran_${System.currentTimeMillis()}.jpg")

            FileOutputStream(berkas).use { aliran ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, aliran)
            }
            bitmap.recycle()
            Uri.fromFile(berkas).toString()
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal simpan dari uri: $uri", e)
            null
        }
    }

    /** Mendekode [uri] dengan downsampling dan perbaikan rotasi EXIF agar hemat memori. */
    fun bacaBitmap(context: Context, uri: Uri): Bitmap? {
        val (berkasDecode, adalahSementara) = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val langsung = File(uri.path!!)
            if (!langsung.exists() || langsung.length() <= 0L) return null
            langsung to false
        } else {
            val salinan = salinKeBerkasSementara(context, uri) ?: return null
            salinan to true
        }
        return try {
            val opsiBatasi = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(berkasDecode.absolutePath, opsiBatasi)
            if (opsiBatasi.outWidth <= 0 || opsiBatasi.outHeight <= 0) {
                Log.w(TAG, "Dimensi gambar tidak valid untuk uri: $uri")
                return null
            }

            var sampel = 1
            while (opsiBatasi.outWidth / sampel > UKURAN_MAKSIMAL * 2 ||
                opsiBatasi.outHeight / sampel > UKURAN_MAKSIMAL * 2
            ) {
                sampel *= 2
            }

            val opsiBaca = BitmapFactory.Options().apply { inSampleSize = sampel }
            val bitmap = BitmapFactory.decodeFile(berkasDecode.absolutePath, opsiBaca)
                ?: return null

            val bitmapTegak = perbaikiOrientasi(berkasDecode, bitmap)
            val dimensiTerbesar = maxOf(bitmapTegak.width, bitmapTegak.height)
            if (dimensiTerbesar <= UKURAN_MAKSIMAL) return bitmapTegak

            val rasio = UKURAN_MAKSIMAL.toFloat() / dimensiTerbesar
            val bitmapKecil = Bitmap.createScaledBitmap(
                bitmapTegak,
                (bitmapTegak.width * rasio).toInt().coerceAtLeast(1),
                (bitmapTegak.height * rasio).toInt().coerceAtLeast(1),
                true
            )
            if (bitmapKecil !== bitmapTegak) bitmapTegak.recycle()
            bitmapKecil
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal membaca bitmap dari uri: $uri", e)
            null
        } finally {
            if (adalahSementara) berkasDecode.delete()
        }
    }

    /** Menyalin konten dari [uri] ke file sementara agar aman dibaca dimensi dan EXIF-nya. */
    private fun salinKeBerkasSementara(context: Context, uri: Uri): File? {
        val folder = File(context.cacheDir, "decode_tmp").apply { mkdirs() }
        val target = File.createTempFile("img_", ".tmp", folder)
        return try {
            val tersalin = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val asal = File(uri.path!!)
                if (asal.exists() && asal.length() > 0L) {
                    FileInputStream(asal).use { masuk ->
                        FileOutputStream(target).use { keluar -> masuk.copyTo(keluar) }
                    }
                    true
                } else {
                    false
                }
            } else {
                salinDariContentResolver(context, uri, target)
            }

            if (!tersalin || target.length() <= 0L) {
                Log.w(TAG, "Berkas gambar kosong atau tidak terbaca: $uri")
                target.delete()
                null
            } else {
                target
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal menyalin gambar sementara: $uri", e)
            target.delete()
            null
        }
    }

    /** Membaca aliran byte dari [ContentResolver] melalui `openInputStream` atau fallback file descriptor. */
    private fun salinDariContentResolver(context: Context, uri: Uri, target: File): Boolean {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { masuk ->
                FileOutputStream(target).use { keluar -> masuk.copyTo(keluar) }
                return target.length() > 0L
            }
        }
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { masuk ->
                    FileOutputStream(target).use { keluar -> masuk.copyTo(keluar) }
                }
                target.length() > 0L
            } ?: false
        }.getOrDefault(false)
    }

    /** Memutar atau membalik [bitmap] berdasarkan tag orientasi EXIF pada [berkas]. */
    private fun perbaikiOrientasi(berkas: File, bitmap: Bitmap): Bitmap {
        val orientasi = runCatching {
            ExifInterface(berkas.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matriks = Matrix()
        when (orientasi) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matriks.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matriks.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matriks.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriks.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matriks.preScale(1f, -1f)
            else -> return bitmap
        }

        return runCatching {
            val diputar = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matriks,
                true
            )
            if (diputar !== bitmap) bitmap.recycle()
            diputar
        }.getOrDefault(bitmap)
    }

    /** Menghapus file lampiran lokal jika [uriLampiran] berskema `file://`. */
    fun hapus(uriLampiran: String?) {
        val uri = uriLampiran?.let(Uri::parse) ?: return
        if (uri.scheme != "file") return
        val jalur = uri.path ?: return
        File(jalur).delete()
    }

    /** Memotong foto profil menjadi persegi 224x224 dan mengenkodenya sebagai JPEG Base64. */
    fun encodeAvatarBase64(context: Context, uri: Uri): String? {
        return try {
            val bitmap = bacaBitmap(context, uri) ?: return null
            val sisi = minOf(bitmap.width, bitmap.height).coerceAtLeast(1)
            val kiri = (bitmap.width - sisi) / 2
            val atas = (bitmap.height - sisi) / 2
            val kotak = Bitmap.createBitmap(bitmap, kiri, atas, sisi, sisi)
            val avatar = Bitmap.createScaledBitmap(kotak, 224, 224, true)
            if (kotak !== bitmap) kotak.recycle()
            if (avatar !== bitmap && !bitmap.isRecycled) bitmap.recycle()

            val aliran = ByteArrayOutputStream()
            avatar.compress(Bitmap.CompressFormat.JPEG, 76, aliran)
            avatar.recycle()
            Base64.encodeToString(aliran.toByteArray(), Base64.NO_WRAP)
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal encode avatar: $uri", e)
            null
        }
    }

    /** Mengambil bitmap avatar yang sudah tersimpan di [cacheAvatar] tanpa dekode ulang. */
    fun avatarDariCache(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val kunci = "${base64.hashCode()}_${base64.length}"
        return cacheAvatar.get(kunci)?.takeIf { !it.isRecycled }
    }

    /** Mendekode string avatar [base64] menjadi [Bitmap] dan menyimpannya di [LruCache]. */
    fun decodeAvatarBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val kunci = "${base64.hashCode()}_${base64.length}"
        cacheAvatar.get(kunci)?.takeIf { !it.isRecycled }?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                cacheAvatar.put(kunci, bmp)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal decode avatar base64: ${e.message}")
            null
        }
    }

    /** Memeriksa apakah file lokal yang dirujuk [uriLampiran] benar-benar ada dan tidak kosong. */
    fun berkasLokalAda(uriLampiran: String?): Boolean {
        val uri = uriLampiran?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return false
        if (uri.scheme != "file") return false
        val berkas = uri.path?.let(::File) ?: return false
        return berkas.exists() && berkas.length() > 0L
    }

    /** Mengompres gambar lampiran hingga di bawah batas ukuran Firestore dan mengenkodenya ke Base64. */
    fun encodeLampiranBase64(context: Context, uriLampiran: String?): String? {
        val uri = uriLampiran?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return null
        var bitmap = bacaBitmap(context, uri) ?: return null
        return try {
            val aliran = ByteArrayOutputStream()
            for (kualitas in intArrayOf(78, 62, 48)) {
                aliran.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, kualitas, aliran)
                if (aliran.size() <= BATAS_BYTE_LAMPIRAN) {
                    return Base64.encodeToString(aliran.toByteArray(), Base64.NO_WRAP)
                }
            }
            val skala = minOf(960f / maxOf(bitmap.width, bitmap.height), 1f)
            if (skala < 1f) {
                val kecil = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * skala).toInt().coerceAtLeast(1),
                    (bitmap.height * skala).toInt().coerceAtLeast(1),
                    true
                )
                bitmap.recycle()
                bitmap = kecil
                aliran.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 55, aliran)
            }
            if (aliran.size() > BATAS_BYTE_LAMPIRAN * 2) return null
            Base64.encodeToString(aliran.toByteArray(), Base64.NO_WRAP)
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal encode lampiran: $uriLampiran", e)
            null
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** Menyimpan payload [base64] lampiran hasil sinkronisasi Firestore ke penyimpanan lokal untuk [idTugas]. */
    fun simpanLampiranDariBase64(context: Context, idTugas: String, base64: String?): String? {
        if (base64.isNullOrBlank() || idTugas.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            val folder = File(context.filesDir, "lampiran").apply { mkdirs() }
            val namaAman = idTugas.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val berkas = File(folder, "sync_${namaAman}.jpg")
            FileOutputStream(berkas).use { it.write(bytes) }
            Uri.fromFile(berkas).toString()
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal menyimpan lampiran dari cloud ($idTugas)", e)
            null
        }
    }
}
