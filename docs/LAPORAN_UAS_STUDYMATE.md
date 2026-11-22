# Laporan Proyek Ujian Akhir Semester (UAS)
## Mata Kuliah: Mobile Programming

---

### Identitas Proyek
* **Nama Aplikasi**: **StudyMate** (Pengelola Jadwal, Tugas, dan Deadline Kuliah)
* **Paket Aplikasi**: `com.studymate.app`
* **Versi**: `2.1.0` (`versionCode = 3`)
* **Platform & Bahasa**: Android Native (Kotlin `1.9.22`), Min SDK `24` (Nougat), Target SDK `34`
* **Arsitektur**: MVVM (Model-View-ViewModel) + Repository Pattern dengan Kotlin Coroutines & StateFlow
* **Backend & Penyimpanan**: **Firebase Authentication** (Email/Kata Sandi & Google Sign-In) + **Cloud Firestore** (dengan cache offline bawaan SDK) serta **Preferences DataStore** dan **SharedPreferences** untuk preferensi tema, alarm, dan widget

---

## 1. Deskripsi Aplikasi

**StudyMate** membantu mahasiswa mencatat jadwal perkuliahan mingguan, mengelola tugas kuliah beserta prioritas dan lampiran fotonya, memantau deadline pada tampilan kalender, serta menerima pengingat lokal terjadwal melalui `AlarmManager` (`RTC_WAKEUP`). Seluruh data tugas, jadwal, dan lampiran gambar disinkronkan per akun (`uid`) melalui Cloud Firestore dengan isolasi aturan keamanan sisi server, namun tetap responsif saat perangkat offline berkat cache lokal bawaan Firestore.

---

## 2. Pemenuhan Rubrik & Kebutuhan Soal UAS

| No | Fitur Wajib Soal UAS | Target Arsitektur | Spesifikasi Implementasi StudyMate |
| :--- | :--- | :--- | :--- |
| **1** | **Autentikasi Pengguna** (Login, Registrasi, Logout, Sesi) | Firebase Auth + Credential Manager + Firestore | Menggunakan `FirebaseAuth` untuk Email/Kata Sandi (`createUserWithEmailAndPassword`, `signInWithEmailAndPassword`) serta **Masuk dengan Google** melalui Jetpack `CredentialManager` (`GetGoogleIdOption` + `GoogleAuthProvider`), dilengkapi profil `users/{uid}` di Firestore dan logout aman (`clearCredentialState`, pembatalan alarm, pembersihan widget, `signOut`). |
| **2** | **Pengelolaan Data Utama (CRUD)** dengan Penyimpanan Persisten | Cloud Firestore + Offline Cache | Entitas `Tugas` (`users/{uid}/tasks/{id}`), `JadwalKuliah` (`users/{uid}/schedules/{id}`), dan lampiran `attachments` (`users/{uid}/attachments/{taskId}`) disimpan di Cloud Firestore dengan cache offline bawaan SDK serta dialog konfirmasi saat menghapus. |
| **3** | **Pencarian & Filter Data** | In-Memory Search, Filter, & Sort | Pencarian kata kunci real-time pada `judul` dan `namaMataKuliah`, filter chip (`Semua`, `Belum Selesai`, `Selesai`, `Individu`, `Kelompok`), serta pengurutan (`Tenggat Terdekat`, `Prioritas Tertinggi`, `Judul A-Z`) lewat `PenyaringTugas.kt`. |
| **4** | **Halaman Detail & Navigasi** (> 3 layar) | Multi-Activity + 5 Tab BottomNav | Terdiri atas 7 Activity (`SplashActivity`, `LoginActivity`, `RegisterActivity`, `MainActivity`, `DetailTugasActivity`, `TambahEditTugasActivity`, `TambahEditJadwalActivity`) dan 5 Fragment (`DashboardFragment`, `TugasFragment`, `JadwalFragment`, `KalenderFragment`, `ProfilFragment`). State form dijaga saat rotasi dengan `SavedStateHandle`. |
| **5** | **Integrasi Fitur Perangkat / Layanan** | Kamera, Galeri, Notifikasi, Widget | 1. **Kamera & Galeri**: Pengambilan lampiran gambar (`PenyimpanGambar.kt` + `FileProvider`), sinkronisasi JPEG Base64 antar perangkat, serta pratinjau zoom (`ZoomableImageView`). <br>2. **Notifikasi Terjadwal**: `AlarmManager` (`RTC_WAKEUP`), runtime permission `POST_NOTIFICATIONS` (API 33+), 3 pilihan nada dering (`NotifikasiTugas.kt`), dan reschedule saat `BOOT_COMPLETED`. <br>3. **App Widget**: `WidgetStudyMate` dengan carousel tugas mendesak dan toggle selesai langsung. |
| **6** | **Tampilan & UI/UX (Material 3)** | Material 3, Tema Terang/Gelap, Responsif | Memakai `Theme.Material3.DayNight.NoActionBar`, `ConstraintLayout`, `RecyclerView`, dukungan **Mode Terang & Gelap** dengan kontras ikon `@color/ikon_utama`, teks terpusat di `strings.xml`, serta loading skeleton (`TampilanSkeleton`), empty state, dan error state (`status_data.xml`). |
| **7** | **Validasi & Stabilitas** | Validasi Ketat & Unit Test | Validasi input form terpusat pada `Validasi.kt`, pemutusan stream Firestore aman saat logout (`PERMISSION_DENIED` + `WhileSubscribed(0L)`), dan 26 unit test JUnit (`PenyaringTugasTest`, `ValidasiTest`, `WaktuTest`). |
| **8** | **Deployment & Distribusi** | APK & Signing Config Rilis | Build debug APK siap uji (`app-debug.apk`) serta konfigurasi ProGuard (`isMinifyEnabled = true`, `isShrinkResources = true`) dan blok `signingConfigs` (`keystore.properties`) pada `app/build.gradle.kts`. |

---

## 3. Diagram Arsitektur & Struktur Data

### 3.1 Struktur Koleksi Cloud Firestore (ERD)

```mermaid
erDiagram
    USERS ||--o{ TASKS : "users/{uid}/tasks"
    USERS ||--o{ SCHEDULES : "users/{uid}/schedules"
    USERS ||--o{ ATTACHMENTS : "users/{uid}/attachments"
    TASKS ||--o| ATTACHMENTS : "lampiran Base64 (taskId == tasks.id)"

    USERS {
        string uid PK
        string namaLengkap
        string email
        string programStudi
        int semester
        string fotoProfil "Nullable, JPEG 224x224 Base64"
        long diperbaruiPada
    }

    TASKS {
        string id PK
        string idPengguna FK
        string judul
        string namaMataKuliah
        long tenggatWaktu
        string kategori
        string prioritas
        string status
        string catatan "Nullable"
        string uriLampiran "Nullable, file:// lokal"
        boolean adaLampiran
        int_array pengingatMenit
        long waktuPengingatManual "Nullable"
        long dibuatPada
        long diperbaruiPada
    }

    SCHEDULES {
        string id PK
        string idPengguna FK
        string namaMataKuliah
        int hari
        int jamMulaiMenit
        int jamSelesaiMenit
        string ruangan
        string dosen "Nullable"
        int ingatkanMenitSebelum
        long diperbaruiPada
    }

    ATTACHMENTS {
        string taskId PK
        string base64
        long diperbaruiPada
    }
```

### 3.2 Alur Navigasi Aplikasi (Flowchart)

```mermaid
flowchart TD
    Start([Buka Aplikasi]) --> Splash[SplashActivity]
    Splash --> CekSesi{uidSaatIni != null?}

    CekSesi -- Tidak --> Login[LoginActivity]
    Login <-->|Belum punya akun| Register[RegisterActivity]
    Login -->|Email / Google Sign-In| Main[MainActivity]
    Register -->|Registrasi & Profil Tersimpan| Main
    CekSesi -- Ya --> Main

    subgraph BottomNavigation ["MainActivity (5 Tab Bottom Navigation)"]
        Dashboard[DashboardFragment / Beranda]
        DaftarTugas[TugasFragment / Tugas]
        JadwalKuliah[JadwalFragment / Jadwal]
        Kalender[KalenderFragment / Kalender]
        Profil[ProfilFragment / Profil]
    end

    Main --> Dashboard
    Main --> DaftarTugas
    Main --> JadwalKuliah
    Main --> Kalender
    Main --> Profil

    Dashboard & DaftarTugas & Kalender -->|Ketuk Item Tugas| Detail[DetailTugasActivity]
    Dashboard & DaftarTugas -->|FAB Tambah Tugas| FormTugas[TambahEditTugasActivity]
    JadwalKuliah -->|FAB / Ketuk Item Jadwal| FormJadwal[TambahEditJadwalActivity]

    Detail -->|Ketuk Gambar| Zoom[DialogGambar / ZoomableImageView]
    Detail -->|Menu Edit| FormTugas
    Detail -->|Menu Hapus| DialogHapus[Konfirmasi Hapus -> Firestore, Lampiran, & Alarm] --> DaftarTugas

    Profil -->|Edit Identitas / Foto| DialogProfil[Dialog Edit Profil & Galeri]
    Profil -->|Toggle Tema| GantiTema[Switch Mode Terang / Gelap]
    Profil -->|Pilih Suara| DialogSuara[Dialog Nada Notifikasi & Pratinjau]
    Profil -->|Keluar| KeluarSesi[Batal Alarm, Kosongkan Widget, clearCredentialState, signOut] --> Login
```

---

## 4. Penerapan Keamanan, Isolasi Akun, & Integritas Data

1. **Atomicity Pembuatan Akun & Penghapusan Tugas**:
   * Pada registrasi email, bila penulisan dokumen `users/{uid}` ke Firestore gagal setelah `createUserWithEmailAndPassword` berhasil, akun Auth baru langsung dihapus agar tidak meninggalkan akun tanpa profil.
   * Saat menghapus tugas, aplikasi menghapus dokumen tugas sekaligus dokumen `attachments/{taskId}`, membatalkan semua alarm terkait lewat `PenjadwalPengingat`, menghapus berkas gambar lokal, dan menyegarkan cache widget.
2. **Isolasi Multi-Akun & Security Rules (`firestore.rules`)**:
   * Aturan server memastikan hanya pemilik terautentikasi (`request.auth != null && request.auth.uid == userId`) yang dapat membaca atau menulis `users/{userId}` serta seluruh subkoleksi `tasks`, `schedules`, dan `attachments`.
   * Stream real-time di `TugasRepository` dan `JadwalRepository` terikat pada `uidAktif()` menggunakan `flatMapLatest` dan `SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L)`, dengan penanganan eksplisit `PERMISSION_DENIED` ketika pengguna keluar akun.
3. **Isolasi Notifikasi & App Widget**:
   * `PenerimaAlarmPengingat` mencocokkan `uidPemilik` pada intent alarm terhadap `FirebaseAuth.currentUser?.uid`, sedangkan `PenyimpanWidget` menyimpan `uid_pemilik` agar data akun lama tidak tertinggal di widget layar utama setelah logout.
4. **Durability & Akses Offline**:
   * Operasi tulis tugas/jadwal berjalan non-blocking menuju local cache Firestore sehingga perubahan saat offline langsung tersaji di UI dan otomatis disinkronkan saat koneksi kembali aktif.

---

## 5. Hasil Verifikasi Build dan Pengujian

Seluruh pengujian dan kompilasi berikut dijalankan langsung terhadap kode sumber versi `2.1.0` (`com.studymate.app`):

1. **Unit Test Suite (`./gradlew testDebugUnitTest`)**:
   * Total **26 unit test** dijalankan: **0 gagal**, **0 dilewati**.
   * `PenyaringTugasTest`: 7 test (pencarian kata kunci, filter kategori/status, pengurutan tenggat/prioritas/judul).
   * `ValidasiTest`: 14 test (validasi email, kata sandi minimal 6 karakter, nama lengkap, program studi, semester `1..14`, panjang judul tugas, batas waktu lampau/manual, jam selesai jadwal).
   * `WaktuTest`: 5 test (selisih hari/jam/menit/detik, penanda overdue, rollover jadwal kelas mingguan).
2. **Static Analysis (`./gradlew :app:lintDebug`)**:
   * Tercatat **0 error** dan 60 warning pada laporan `app/build/reports/lint-results-debug.txt`.
3. **Packaging Debug APK (`./gradlew assembleDebug`)**:
   * Berkas keluaran: `app/build/outputs/apk/debug/app-debug.apk` (`11.969.731` byte), min SDK `24`, target SDK `34`.
4. **Pengujian Perangkat Nyata via ADB**:
   * **Alur Autentikasi Google & Logout**: Diverifikasi pada perangkat `Infinix_X6855` (Android 16 / SDK 36); login akun Google berhasil masuk ke `MainActivity`, logout kembali bersih ke `LoginActivity` tanpa crash pada `logcat`, dan pemilih akun kembali tampil normal saat login ulang.
   * **Kontras Mode Terang & Gelap**: Diperiksa langsung pada layar utama, menu toolbar, tab bar, form, dan profil di kedua mode tema tanpa ikon berbalik warna.
