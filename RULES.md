# Aturan Pengembangan & Kualitas Kode: StudyMate

Dokumen ini menjadi pedoman teknis menjaga konsistensi arsitektur, keamanan, UI/UX, dan keandalan aplikasi Android **StudyMate** (`com.studymate.app`).

---

## 1. Prinsip Arsitektur & Standar Kode

* **Struktur Paket (`com.studymate.app`)**: Seluruh kelas berada di dalam `com.studymate.app` sesuai `namespace` dan `applicationId` pada [app/build.gradle.kts](file:///c:/Users/DELL/Downloads/studymate/app/build.gradle.kts).
* **MVVM & Pemisahan Lapisan**:
  * **UI (`Activity` / `Fragment`)**: Hanya menangani ViewBinding, sistem inset, animasi, pengamatan `StateFlow` via `repeatOnLifecycle(Lifecycle.State.STARTED)`, serta pemetaan error ke `strings.xml`. Tidak ada logika query Firestore atau bisnis di UI.
  * **ViewModel**: Menyimpan `StateUi*` persisten, memanfaatkan `SavedStateHandle` pada form, dan menggabungkan aliran pengguna aktif dengan repository memakai `flatMapLatest`.
  * **Repository**: `AutentikasiFirebase` (`RepositoriAutentikasi`), `TugasRepository`, dan `JadwalRepository` membungkus seluruh akses Firebase Auth, Credential Manager, dan Cloud Firestore.
* **Hindari Duplikasi Logika**: Aturan validasi, penyaringan tugas, kalkulasi tanggal/waktu, dan pemetaan status tugas dipusatkan di `Validasi`, `PenyaringTugas`, `Waktu`, `PemetaanPesan`, dan `PemetaanTugas`.
* **Keamanan Lifecycle & Nullability**:
  * Gunakan `holder.bindingAdapterPosition` (dengan cek `!= RecyclerView.NO_POSITION`) pada listener klik di adapter `RecyclerView`.
  * Hindari operator `!!` yang berisiko crash pada input UI atau path berkas; gunakan safe-call (`?.`), `runCatching`, dan nilai fallback eksplisit.
  * Jaga `manajer.isStateSaved` saat commit fragment dan hentikan animator `TampilanSkeleton` ketika view dilepas (`onDetachedFromWindow`).

---

## 2. Aturan Autentikasi, Firestore, & Sesi Pengguna

* **Isolasi Per `uid`**: Seluruh dokumen pengguna disimpan di `users/{uid}`, `users/{uid}/tasks`, `users/{uid}/schedules`, dan `users/{uid}/attachments`.
* **Atomicity Registrasi**: Jika akun Firebase Auth berhasil dibuat tetapi penulisan dokumen `users/{uid}` gagal, proses registrasi wajib membersihkan/menghapus akun Auth yang baru dibuat agar tidak meninggalkan akun tanpa profil.
* **Standar Kata Sandi & Validasi**: Batas minimum kata sandi mengikuti standar Firebase Auth (`>= 6` karakter). Tidak boleh memperketat syarat password secara berbeda antara `Validasi.kt`, form UI, dan unit test.
* **Alur Google Sign-In**: Memanfaatkan Jetpack Credential Manager (`GetGoogleIdOption`) dengan `default_web_client_id` dari `google-services.json`, lalu hanya membuat dokumen profil `users/{uid}` apabila dokumen tersebut belum tersedia di Firestore.
* **Alur Logout Aman**:
  1. Batalkan seluruh alarm terjadwal (`PenjadwalPengingat.batalkanSemuaUntukLogout()`) dan kosongkan cache widget (`PenyimpanWidget.kosongkan()`).
  2. Panggil `credentialManager.clearCredentialState(...)` dalam konteks `NonCancellable` sebelum memanggil `firebaseAuth.signOut()`.
  3. `TugasRepository` dan `JadwalRepository` memakai `SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L)` dan menangani `FirebaseFirestoreException.Code.PERMISSION_DENIED` secara aman ketika stream ditutup saat logout.

---

## 3. Aturan UI/UX, Tema Terang/Gelap, & Responsivitas

* **Wajib `strings.xml`**: Seluruh teks UI, label tombol, chip filter, pesan validasi, dan `contentDescription` aksesibilitas diletakkan di `res/values/strings.xml`.
* **Kontras Terang & Gelap**:
  * Semua vektor ikon memakai `@color/ikon_utama` (`#16181D` terang, `#E6E8EE` gelap) atau atribut `?attr/colorOnSurface` / `?attr/colorOnSurfaceVariant`.
  * `Theme.StudyMate` menetapkan `android:forceDarkAllowed="false"`, `colorControlNormal = ?attr/colorOnSurface`, dan `windowLightStatusBar` sesuai `values/` vs `values-night/`.
* **Status Layar Lengkap**: Layar data menampilkan state loading (`TampilanSkeleton`), state kosong, dan state error dengan aksi coba lagi (`status_data.xml`).
* **Breakpoint & Target Sentuh**: Tombol dan kontrol klik utama minimal setinggi/selebar `48dp` (`@dimen/sentuh_minimal`); dimensi margin horizontal dan kalender menyesuaikan lewat `values-w600dp/dimens.xml` dan `values-h680dp/dimens.xml`.

---

## 4. Aturan Media, Pengingat, & Keamanan Repositori

* **Kompresi Gambar Memori-Aman**: `PenyimpanGambar` wajib membaca dimensi gambar dengan `inJustDecodeBounds = true`, menghitung `inSampleSize`, menormalkan orientasi EXIF, membatasi ukuran lampiran Base64 di bawah `420.000` byte, dan memakai `FileProvider` untuk foto kamera.
* **Pengingat & Isolasi Akun**: Semua pengingat tugas dan jadwal memakai `PenjadwalPengingat` (`AlarmManager` `RTC_WAKEUP`). `PenerimaAlarmPengingat` wajib mengecek kesesuaian `uidPemilik == FirebaseAuth.currentUser?.uid` sebelum menampilkan notifikasi dan memakai `ThreadLocal` `SimpleDateFormat` dari `Waktu.kt`.
* **Keamanan Kunci & Konfigurasi**:
  * Berkas kredensial admin (`*-firebase.json`), `local.properties`, `keystore.properties`, dan `*.jks` wajib tetap masuk dalam `.gitignore` dan tidak pernah di-commit ke Git.
  * Token pengguna (`idToken`, UID) maupun pesan raw yang berisi informasi sensitif tidak boleh ditulis ke log produksi.

---

## 5. Checklist Ringkas Sebelum Merilis Build

| Kategori | Kewajiban | Dilarang |
| :--- | :--- | :--- |
| **Build & Lint** | `./gradlew testDebugUnitTest :app:lintDebug assembleDebug` bebas error | Mengabaikan error lint atau test gagal sebelum merilis APK |
| **Kompatibilitas SDK** | Menjaga fallback API `24-27` (`BitmapFactory`, guard `NotificationChannel`, guard izin `POST_NOTIFICATIONS` API 33+) | Memanggil API `ImageDecoder` / `NotificationChannel` tanpa pengecekan versi SDK |
| **Tema & Ikon** | Verifikasi tampilan layar utama, form, detail, dan ikon menu pada mode Terang dan Gelap | Membiarkan ikon hard-coded berwarna gelap di latar mode gelap |
| **Repositori Git** | Menjaga riwayat commit tetap bersih tanpa file kunci rahasia atau artefak build | Memasukkan `build/`, `.gradle/`, `local.properties`, atau `*-firebase.json` |
