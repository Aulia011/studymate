package com.studymate.app.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.studymate.app.data.model.Tugas
import com.studymate.app.util.PenyimpanGambar
import com.studymate.app.widget.PenyimpanWidget
import com.studymate.app.widget.WidgetStudyMate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await
import java.io.File

/** Mengelola CRUD tugas beserta sinkronisasi lampiran terkompresi di Firestore dan widget layar utama. */
class TugasRepository(
    private val context: Context,
    private val firestore: FirebaseFirestore
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var aliranTerakhir: Pair<String, SharedFlow<List<Tugas>>>? = null

    /** Mengembalikan referensi subkoleksi `tasks` milik [uid]. */
    private fun koleksiTugas(uid: String) =
        firestore.collection("users").document(uid).collection("tasks")

    /** Mengembalikan referensi subkoleksi `attachments` milik [uid]. */
    private fun koleksiLampiran(uid: String) =
        firestore.collection("users").document(uid).collection("attachments")

    /** Mengamati daftar tugas [uid] secara real-time, memperbarui widget, dan berbagi satu listener lewat `shareIn`. */
    @Synchronized
    fun amatiTugasPengguna(uid: String): Flow<List<Tugas>> {
        val ada = aliranTerakhir
        if (ada != null && ada.first == uid) return ada.second

        val baru = callbackFlow {
            val listener = koleksiTugas(uid)
                .orderBy("tenggatWaktu", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            hapusCacheAliran(uid)
                            close()
                        } else {
                            close(error)
                        }
                        return@addSnapshotListener
                    }
                    val daftar = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(Tugas::class.java)?.copy(id = doc.id, idPengguna = uid)
                    }.orEmpty()

                    PenyimpanWidget.simpan(context, uid, daftar)
                    WidgetStudyMate.perbaruiSemua(context)
                    trySend(daftar)
                }
            awaitClose { listener.remove() }
        }.catch { error ->
            Log.w("TugasRepository", "Gagal mengamati tugas pengguna", error)
            hapusCacheAliran(uid)
            emit(emptyList())
        }.onCompletion {
            hapusCacheAliran(uid)
        }.shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = 0L,
                replayExpirationMillis = 0L
            ),
            replay = 1
        )
        aliranTerakhir = uid to baru
        return baru
    }

    /** Menghapus cache aliran jika [uid] sesuai saat aliran berhenti dengan error. */
    @Synchronized
    private fun hapusCacheAliran(uid: String) {
        if (aliranTerakhir?.first == uid) aliranTerakhir = null
    }

    /** Mengambil detail tugas dari cache aktif terlebih dahulu atau dari Firestore jika belum tersedia. */
    suspend fun ambilTugasBerdasarkanId(uid: String, idTugas: String): Tugas? {
        if (uid.isBlank() || idTugas.isBlank()) return null
        val tersimpanDiCache = aliranTerakhir
            ?.takeIf { it.first == uid }
            ?.second
            ?.replayCache
            ?.firstOrNull()
            ?.firstOrNull { it.id == idTugas }
        if (tersimpanDiCache != null) return tersimpanDiCache

        val doc = koleksiTugas(uid).document(idTugas).get().await()
        return doc.toObject(Tugas::class.java)?.copy(id = doc.id, idPengguna = uid)
    }

    /** Memulihkan URI lampiran lokal, atau mengunduh Base64 dari Firestore jika belum ada di perangkat. */
    suspend fun ambilAtauPulihkanLampiran(uid: String, tugas: Tugas): String? {
        if (PenyimpanGambar.berkasLokalAda(tugas.uriLampiran)) {
            return tugas.uriLampiran
        }
        val berkasSync = berkasSyncLokal(tugas.id)
        if (berkasSync.exists() && berkasSync.length() > 0L) {
            return Uri.fromFile(berkasSync).toString()
        }
        if (!tugas.adaLampiran || uid.isBlank() || tugas.id.isBlank()) return null

        return runCatching {
            val doc = koleksiLampiran(uid).document(tugas.id).get().await()
            val base64 = doc.getString(FIELD_BASE64)
            PenyimpanGambar.simpanLampiranDariBase64(context, tugas.id, base64)
        }.onFailure { e ->
            Log.w(TAG, "Gagal memulihkan lampiran ${tugas.id} dari Firestore", e)
        }.getOrNull()
    }

    /** Menghasilkan path file cache lokal hasil unduhan lampiran sinkronisasi untuk [idTugas]. */
    private fun berkasSyncLokal(idTugas: String): File {
        val folder = File(context.filesDir, "lampiran")
        val namaAman = idTugas.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(folder, "sync_${namaAman}.jpg")
    }

    /** Menyimpan atau memperbarui [tugas] serta mengunggah atau menghapus lampiran di Firestore secara non-blocking. */
    fun simpanTugas(uid: String, tugas: Tugas, sinkronLampiran: Boolean = true): Tugas {
        val ref = if (tugas.id.isBlank()) {
            koleksiTugas(uid).document()
        } else {
            koleksiTugas(uid).document(tugas.id)
        }
        val punyaLampiran = !tugas.uriLampiran.isNullOrBlank() || tugas.adaLampiran
        val uriBersih = tugas.uriLampiran?.takeIf { it.isNotBlank() }
        val data = tugas.copy(
            id = ref.id,
            idPengguna = uid,
            uriLampiran = uriBersih,
            adaLampiran = if (sinkronLampiran) uriBersih != null else punyaLampiran,
            diperbaruiPada = System.currentTimeMillis()
        )
        // Non-blocking: Firestore local cache & offline queue menyimpan segera tanpa freeze UI saat offline.
        ref.set(data).addOnFailureListener { e ->
            Log.w(TAG, "Sinkronisasi tugas ${data.id} tertunda/gagal", e)
        }

        if (sinkronLampiran) {
            val refLampiran = koleksiLampiran(uid).document(data.id)
            if (uriBersih != null) {
                val base64 = PenyimpanGambar.encodeLampiranBase64(context, uriBersih)
                if (!base64.isNullOrBlank()) {
                    refLampiran.set(
                        mapOf(
                            FIELD_BASE64 to base64,
                            "diperbaruiPada" to data.diperbaruiPada
                        )
                    ).addOnFailureListener { e ->
                        Log.w(TAG, "Sinkronisasi lampiran ${data.id} tertunda/gagal", e)
                    }
                }
            } else {
                berkasSyncLokal(data.id).delete()
                refLampiran.delete().addOnFailureListener { e ->
                    Log.w(TAG, "Hapus lampiran ${data.id} di server gagal", e)
                }
            }
        }
        return data
    }

    /** Menghapus dokumen [idTugas], file cache lampiran lokal, dan dokumen lampiran Firestore. */
    fun hapusTugas(uid: String, idTugas: String) {
        if (uid.isBlank() || idTugas.isBlank()) return
        koleksiTugas(uid).document(idTugas).delete().addOnFailureListener { e ->
            Log.w(TAG, "Hapus tugas $idTugas di server gagal", e)
        }
        berkasSyncLokal(idTugas).delete()
        koleksiLampiran(uid).document(idTugas).delete().addOnFailureListener { e ->
            Log.w(TAG, "Hapus lampiran $idTugas di server gagal", e)
        }
    }

    /** Memperbarui status selesai atau belum selesai untuk [tugas] milik [uid] di Firestore. */
    fun ubahStatusSelesai(uid: String, tugas: Tugas, selesai: Boolean): Tugas {
        val statusBaru = if (selesai) Tugas.STATUS_SELESAI else Tugas.STATUS_BELUM_SELESAI
        val diperbarui = tugas.copy(
            idPengguna = uid,
            status = statusBaru,
            diperbaruiPada = System.currentTimeMillis()
        )
        koleksiTugas(uid).document(diperbarui.id).set(diperbarui).addOnFailureListener { e ->
            Log.w(TAG, "Ubah status tugas ${diperbarui.id} gagal", e)
        }
        return diperbarui
    }

    companion object {
        private const val TAG = "TugasRepository"
        private const val FIELD_BASE64 = "dataBase64"
    }
}

