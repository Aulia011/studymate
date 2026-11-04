package com.studymate.app.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.studymate.app.data.model.JadwalKuliah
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

/** Mengelola sinkronisasi CRUD jadwal kuliah pengguna dengan subkoleksi Firestore. */
class JadwalRepository(private val firestore: FirebaseFirestore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var aliranTerakhir: Pair<String, SharedFlow<List<JadwalKuliah>>>? = null

    /** Mengembalikan referensi subkoleksi `schedules` milik [uid]. */
    private fun koleksiJadwal(uid: String) =
        firestore.collection("users").document(uid).collection("schedules")

    /** Mengamati daftar jadwal kuliah [uid] secara real-time dan berbagi satu listener lewat `shareIn`. */
    @Synchronized
    fun amatiJadwalPengguna(uid: String): Flow<List<JadwalKuliah>> {
        val ada = aliranTerakhir
        if (ada != null && ada.first == uid) return ada.second

        val baru = callbackFlow {
            val listener = koleksiJadwal(uid)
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
                        doc.toObject(JadwalKuliah::class.java)?.copy(id = doc.id, idPengguna = uid)
                    }.orEmpty()
                        .sortedWith(compareBy<JadwalKuliah> { it.hari }.thenBy { it.jamMulaiMenit })
                    trySend(daftar)
                }
            awaitClose { listener.remove() }
        }.catch { error ->
            Log.w("JadwalRepository", "Gagal mengamati jadwal pengguna", error)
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

    /** Mengambil detail satu jadwal dari cache aktif terlebih dahulu atau dari Firestore jika belum ada. */
    suspend fun ambilJadwalBerdasarkanId(uid: String, idJadwal: String): JadwalKuliah? {
        if (uid.isBlank() || idJadwal.isBlank()) return null
        val tersimpanDiCache = aliranTerakhir
            ?.takeIf { it.first == uid }
            ?.second
            ?.replayCache
            ?.firstOrNull()
            ?.firstOrNull { it.id == idJadwal }
        if (tersimpanDiCache != null) return tersimpanDiCache

        val doc = koleksiJadwal(uid).document(idJadwal).get().await()
        return doc.toObject(JadwalKuliah::class.java)?.copy(id = doc.id, idPengguna = uid)
    }

    /** Menyimpan atau memperbarui [jadwal] ke Firestore secara non-blocking dan mengembalikan salinan lengkap ber-ID. */
    fun simpanJadwal(uid: String, jadwal: JadwalKuliah): JadwalKuliah {
        val ref = if (jadwal.id.isBlank()) {
            koleksiJadwal(uid).document()
        } else {
            koleksiJadwal(uid).document(jadwal.id)
        }
        val data = jadwal.copy(
            id = ref.id,
            idPengguna = uid,
            diperbaruiPada = System.currentTimeMillis()
        )
        ref.set(data).addOnFailureListener { e ->
            Log.w("JadwalRepository", "Sinkronisasi jadwal ${data.id} tertunda/gagal", e)
        }
        return data
    }

    /** Menghapus dokumen jadwal kuliah [idJadwal] milik [uid] dari Firestore. */
    fun hapusJadwal(uid: String, idJadwal: String) {
        if (uid.isBlank() || idJadwal.isBlank()) return
        koleksiJadwal(uid).document(idJadwal).delete().addOnFailureListener { e ->
            Log.w("JadwalRepository", "Hapus jadwal $idJadwal di server gagal", e)
        }
    }
}

