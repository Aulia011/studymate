package com.studymate.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.studymate.app.data.model.Pengguna
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.Validasi
import com.studymate.app.widget.PenyimpanWidget
import com.studymate.app.widget.WidgetStudyMate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** Implementasi [RepositoriAutentikasi] berbasis Firebase Auth, Firestore, dan Credential Manager. */
@OptIn(ExperimentalCoroutinesApi::class)
class AutentikasiFirebase(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val penjadwalPengingat: PenjadwalPengingat
) : RepositoriAutentikasi {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val aliranUidAktif: Flow<String?> = callbackFlow {
        val pendengar = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid)
        }
        auth.addAuthStateListener(pendengar)
        awaitClose { auth.removeAuthStateListener(pendengar) }
    }.distinctUntilChanged()
        .catch { emit(null) }
        .shareIn(scope, SharingStarted.WhileSubscribed(0L, 0L), replay = 1)

    private val aliranPenggunaAktif: Flow<Pengguna?> =
        aliranUidAktif.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) {
                flowOf(null)
            } else {
                amatiDokumenPengguna(uid)
                    .retryWhen { sebab, percobaan ->
                        val masihLogin = auth.currentUser?.uid == uid
                        val ditolakIzin = (sebab as? FirebaseFirestoreException)?.code ==
                            FirebaseFirestoreException.Code.PERMISSION_DENIED
                        if (masihLogin && !ditolakIzin && percobaan < 3) {
                            delay(1_500L * (percobaan + 1))
                            true
                        } else {
                            false
                        }
                    }
                    .catch {
                        val firebaseUser = auth.currentUser
                        emit(
                            if (firebaseUser != null && firebaseUser.uid == uid) {
                                profilCadangan(uid, firebaseUser, firebaseUser.email.orEmpty())
                            } else {
                                null
                            }
                        )
                    }
            }
        }.catch { emit(null) }
            .shareIn(scope, SharingStarted.WhileSubscribed(0L, 0L), replay = 1)

    /** Mengalirkan UID pengguna aktif secara reaktif dengan listener tunggal bersama. */
    override fun uidAktif(): Flow<String?> = aliranUidAktif

    /** Mengembalikan UID pengguna Firebase yang sedang masuk saat ini. */
    override fun uidSaatIni(): String? = auth.currentUser?.uid

    /** Mendaftarkan akun email/kata sandi dan membatalkan akun Auth bila pembuatan profil Firestore gagal. */
    override suspend fun daftar(
        namaLengkap: String,
        email: String,
        kataSandi: String,
        programStudi: String,
        semester: Int?
    ): HasilAutentikasi {
        val kesalahan = Validasi.periksaNama(namaLengkap)
            ?: Validasi.periksaEmail(email)
            ?: Validasi.periksaKataSandi(kataSandi)
            ?: Validasi.periksaProgramStudi(programStudi)
            ?: Validasi.periksaSemester(semester)
        if (kesalahan != null) return HasilAutentikasi.Gagal(kesalahan)
        val semesterValid = semester ?: return HasilAutentikasi.Gagal(KesalahanValidasi.SEMESTER_KOSONG)

        val emailBersih = email.trim().lowercase()
        val namaBersih = namaLengkap.trim()

        return try {
            val hasil = auth.createUserWithEmailAndPassword(emailBersih, kataSandi).await()
            val user = hasil.user ?: return HasilAutentikasi.Gagal(KesalahanValidasi.GALAT_UMUM)

            runCatching {
                user.updateProfile(userProfileChangeRequest { displayName = namaBersih }).await()
            }

            val pengguna = Pengguna(
                uid = user.uid,
                namaLengkap = namaBersih,
                email = emailBersih,
                programStudi = programStudi,
                semester = semesterValid,
                diperbaruiPada = System.currentTimeMillis()
            )
            // Atomicity: jika pembuatan profil Firestore gagal, batalkan akun Auth agar tidak yatim.
            try {
                withTimeout(5_000) {
                    firestore.collection("users").document(user.uid).set(pengguna).await()
                }
            } catch (e: TimeoutCancellationException) {
                batalkanAkunGagalDaftar(user)
                return HasilAutentikasi.Gagal(KesalahanValidasi.JARINGAN_GAGAL)
            } catch (e: Exception) {
                batalkanAkunGagalDaftar(user)
                return HasilAutentikasi.Gagal(KesalahanValidasi.GALAT_UMUM)
            }
            HasilAutentikasi.Berhasil(pengguna)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HasilAutentikasi.Gagal(petakanKesalahanAuth(e))
        }
    }

    /** Menghapus akun Auth yang baru dibuat jika inisialisasi dokumen profil gagal. */
    private suspend fun batalkanAkunGagalDaftar(user: FirebaseUser) {
        runCatching { user.delete().await() }
        runCatching { auth.signOut() }
    }

    /** Memvalidasi kredensial lalu masuk ke Firebase Auth dan memuat profil dari Firestore. */
    override suspend fun masuk(email: String, kataSandi: String): HasilAutentikasi {
        val kesalahan = Validasi.periksaEmail(email)
            ?: Validasi.periksaKataSandi(kataSandi)
        if (kesalahan != null) return HasilAutentikasi.Gagal(kesalahan)

        val emailBersih = email.trim().lowercase()

        return try {
            val hasil = auth.signInWithEmailAndPassword(emailBersih, kataSandi).await()
            val user = hasil.user ?: return HasilAutentikasi.Gagal(KesalahanValidasi.KREDENSIAL_SALAH)

            val doc = withTimeoutOrNull(3_000) {
                runCatching {
                    firestore.collection("users").document(user.uid).get().await()
                }.getOrNull()
            }

            val pengguna = doc?.toObject(Pengguna::class.java)?.copy(uid = user.uid)
                ?: profilCadangan(user.uid, user, emailBersih)

            HasilAutentikasi.Berhasil(pengguna)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HasilAutentikasi.Gagal(petakanKesalahanAuth(e))
        }
    }

    /** Menukar ID Token Google dengan kredensial Firebase dan membuat profil awal jika belum ada. */
    override suspend fun masukDenganGoogle(idToken: String): HasilAutentikasi {
        if (idToken.isBlank()) return HasilAutentikasi.Gagal(KesalahanValidasi.GOOGLE_GAGAL)
        return try {
            val kredensial = GoogleAuthProvider.getCredential(idToken, null)
            val hasil = auth.signInWithCredential(kredensial).await()
            val user = hasil.user ?: return HasilAutentikasi.Gagal(KesalahanValidasi.GOOGLE_GAGAL)

            val doc = withTimeoutOrNull(3_000) {
                runCatching {
                    firestore.collection("users").document(user.uid).get().await()
                }.getOrNull()
            }

            val profilTersimpan = doc?.toObject(Pengguna::class.java)?.copy(uid = user.uid)
            val pengguna = if (profilTersimpan != null) {
                profilTersimpan
            } else {
                val profilBaru = profilCadangan(user.uid, user, user.email.orEmpty())
                withTimeoutOrNull(3_000) {
                    runCatching {
                        firestore.collection("users").document(user.uid).set(profilBaru).await()
                    }
                }
                profilBaru
            }

            HasilAutentikasi.Berhasil(pengguna)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HasilAutentikasi.Gagal(petakanKesalahanAuth(e))
        }
    }

    /** Menyimpan perubahan dokumen [pengguna] ke koleksi `users` Firestore. */
    override suspend fun perbaruiProfil(pengguna: Pengguna) {
        val data = pengguna.copy(diperbaruiPada = System.currentTimeMillis())
        firestore.collection("users").document(data.uid).set(data)
    }

    /** Membatalkan seluruh alarm, mengosongkan widget, membersihkan sesi Credential Manager, lalu keluar dari Firebase Auth. */
    override suspend fun keluar() {
        withContext(NonCancellable) {
            penjadwalPengingat.batalkanSemua()
            PenyimpanWidget.kosongkan(context)
            WidgetStudyMate.perbaruiSemua(context)
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            auth.signOut()
        }
    }

    /** Mengalirkan dokumen [Pengguna] aktif secara real-time. */
    override fun alirkanPenggunaAktif(): Flow<Pengguna?> = aliranPenggunaAktif

    /** Membuka snapshot listener Firestore pada dokumen profil [uid] dan menyediakan fallback jika dokumen kosong. */
    private fun amatiDokumenPengguna(uid: String): Flow<Pengguna?> = callbackFlow {
        var sudahKirim = false
        val listener = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val firebaseUser = auth.currentUser
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        (firebaseUser == null || firebaseUser.uid != uid)
                    ) {
                        trySend(null)
                        close()
                        return@addSnapshotListener
                    }
                    if (!sudahKirim && firebaseUser != null && firebaseUser.uid == uid) {
                        trySend(profilCadangan(uid, firebaseUser, firebaseUser.email.orEmpty()))
                        sudahKirim = true
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val profil = snapshot?.toObject(Pengguna::class.java)?.copy(uid = uid)
                if (profil != null) {
                    sudahKirim = true
                    trySend(profil)
                } else {
                    val firebaseUser = auth.currentUser
                    if (firebaseUser != null && firebaseUser.uid == uid) {
                        sudahKirim = true
                        trySend(profilCadangan(uid, firebaseUser, firebaseUser.email.orEmpty()))
                    } else {
                        trySend(null)
                    }
                }
            }
        awaitClose { listener.remove() }
    }

    /** Membentuk objek [Pengguna] cadangan dari metadata [FirebaseUser] jika dokumen belum tersedia. */
    private fun profilCadangan(
        uid: String,
        firebaseUser: FirebaseUser,
        emailCadangan: String
    ): Pengguna {
        val email = firebaseUser.email ?: emailCadangan
        return Pengguna(
            uid = uid,
            namaLengkap = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@"),
            email = email,
            programStudi = "Mahasiswa",
            semester = 1
        )
    }

    /** Memetakan exception Firebase Auth menjadi enum [KesalahanValidasi] yang ramah pengguna. */
    private fun petakanKesalahanAuth(e: Exception): KesalahanValidasi = when (e) {
        is FirebaseAuthUserCollisionException -> KesalahanValidasi.EMAIL_TERDAFTAR
        is FirebaseAuthWeakPasswordException -> KesalahanValidasi.KATA_SANDI_PENDEK
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> KesalahanValidasi.KREDENSIAL_SALAH
        is FirebaseTooManyRequestsException -> KesalahanValidasi.TERLALU_BANYAK_PERCOBAAN
        is FirebaseNetworkException -> KesalahanValidasi.JARINGAN_GAGAL
        else -> KesalahanValidasi.GALAT_UMUM
    }
}

