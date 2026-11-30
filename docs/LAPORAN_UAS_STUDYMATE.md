# Laporan Proyek UAS Mobile Programming: StudyMate

## Identitas Mahasiswa dan Proyek

| Data | Keterangan |
| :--- | :--- |
| Nama | Muhammad Aulia |
| NIM | 240170144 |
| Mata Kuliah | Mobile Programming |
| Judul Aplikasi | StudyMate (Pengelola Jadwal, Tugas, dan Deadline Kuliah) |
| Package ID | `com.studymate.app` |
| Versi | `2.1.0` (`versionCode = 3`) |
| Link GitHub | https://github.com/Aulia011/Studymate |
| Link Download APK | https://github.com/Aulia011/Studymate/releases/download/v2.1.0/Studymate.apk |

---

## 1. Deskripsi Aplikasi

StudyMate adalah aplikasi Android native berbasis Kotlin untuk membantu mahasiswa mencatat jadwal kuliah mingguan, mengelola daftar tugas beserta tenggat dan lampiran fotonya, memantau jadwal deadline lewat kalender, serta menerima pengingat lokal melalui `AlarmManager` (`RTC_WAKEUP`). Seluruh data tugas, jadwal, dan lampiran gambar disimpan di Cloud Firestore berdasarkan `uid` pengguna agar tetap sinkron antar perangkat dan tetap bisa diakses saat koneksi internet tidak stabil lewat cache offline bawaan SDK Firestore.

Aplikasi ini dibangun dengan arsitektur MVVM dan Repository Pattern menggunakan Kotlin Coroutines, `StateFlow`, ViewBinding, `minSdk = 24`, dan `targetSdk = 34`.

### Ringkasan Fitur Utama

1. **Autentikasi Pengguna**: Pendaftaran dan masuk menggunakan Email/Kata Sandi melalui Firebase Authentication, serta masuk dengan akun Google melalui Jetpack Credential Manager. Sesi tersimpan otomatis dan proses keluar membersihkan alarm lokal, cache widget, serta kredensial aktif.
2. **Pengelolaan Data Utama (CRUD)**: Tambah, lihat, ubah, dan hapus untuk data Tugas dan Jadwal Kuliah dengan dialog konfirmasi penghapusan serta penyimpanan persisten di Cloud Firestore.
3. **Pencarian, Filter, dan Pengurutan**: Pencarian kata kunci pada judul tugas dan nama mata kuliah, penyaringan melalui chip (`Semua`, `Belum Selesai`, `Selesai`, `Individu`, `Kelompok`), serta pengurutan berdasarkan deadline terdekat, prioritas tertinggi, atau abjad judul.
4. **Halaman Detail dan Navigasi**: Aplikasi memiliki 7 Activity (`SplashActivity`, `LoginActivity`, `RegisterActivity`, `MainActivity`, `DetailTugasActivity`, `TambahEditTugasActivity`, `TambahEditJadwalActivity`) dan 5 tab pada `BottomNavigationView` (`Beranda`, `Tugas`, `Jadwal`, `Kalender`, `Profil`).
5. **Integrasi Fitur Perangkat**: Kamera dan galeri untuk lampiran foto tugas dan avatar profil (termasuk zoom gambar pada `ZoomableImageView`), notifikasi terjadwal dengan 3 pilihan nada dering dan penjadwalan ulang setelah perangkat restart (`BOOT_COMPLETED`), serta App Widget `WidgetStudyMate` di layar utama.

---

## 2. Desain UI

Antarmuka aplikasi memakai Material Design 3 (`Theme.Material3.DayNight.NoActionBar`) dengan kartu bergaya datar (`cardElevation = 0dp` dan garis tepi `1dp`) agar daftar jadwal dan prioritas tugas mudah dibaca di Mode Terang maupun Mode Gelap.

| Token Warna | Mode Terang | Mode Gelap | Fungsi |
| :--- | :--- | :--- | :--- |
| `md_theme_primary` | `#1F4EAD` | `#ADC6FF` | Tombol utama, FAB, indikator tab aktif |
| `md_theme_surface` | `#F7F8FA` | `#111317` | Latar layar, status bar, navigation bar |
| `md_theme_surfaceVariant` | `#FFFFFF` | `#1B1E24` | Permukaan kartu |
| `md_theme_onSurface` | `#16181D` | `#E6E8EE` | Teks utama dan ikon vektor |
| `prioritas_tinggi_teks` | `#991B1B` | `#FCA5A5` | Penanda prioritas tinggi |
| `prioritas_sedang_teks` | `#92400E` | `#FCD34D` | Penanda prioritas sedang |
| `prioritas_rendah_teks` | `#166534` | `#6EE7B7` | Penanda prioritas rendah |

Seluruh label antarmuka dan pesan validasi ditempatkan di `strings.xml`. Ukuran tombol dan area klik utama dibuat minimal `48dp` (`@dimen/sentuh_minimal`), dengan penyesuaian margin otomatis untuk layar lebar (`values-w600dp/dimens.xml`) dan layar tinggi (`values-h680dp/dimens.xml`). Layar data juga menampilkan skeleton loading (`TampilanSkeleton`), tampilan kosong saat belum ada data, dan tampilan error beserta tombol coba lagi (`status_data.xml`).

---

## 3. Struktur Data (ERD dan Koleksi Firestore)

Penyimpanan data utama berada di Cloud Firestore di bawah koleksi `users/{uid}` dengan tiga subkoleksi terpisah untuk setiap akun. Payload gambar lampiran dipisahkan ke subkoleksi `attachments` supaya proses muat daftar tugas tetap ringan.

```mermaid
erDiagram
    USERS ||--o{ TASKS : "users/{uid}/tasks"
    USERS ||--o{ SCHEDULES : "users/{uid}/schedules"
    USERS ||--o{ ATTACHMENTS : "users/{uid}/attachments"
    TASKS ||--o| ATTACHMENTS : "taskId == tasks.id"

    USERS {
        string uid PK
        string namaLengkap
        string email
        string programStudi
        int semester
        string fotoProfil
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
        string catatan
        string uriLampiran
        boolean adaLampiran
        int_array pengingatMenit
        long waktuPengingatManual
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
        string dosen
        int ingatkanMenitSebelum
        long diperbaruiPada
    }

    ATTACHMENTS {
        string taskId PK
        string dataBase64
        long diperbaruiPada
    }
```

Aturan keamanan di `firestore.rules` membatasi akses baca dan tulis pada `/users/{userId}` serta seluruh subkoleksinya hanya untuk pengguna yang sedang masuk (`request.auth != null && request.auth.uid == userId`). Selain Firestore, aplikasi memakai Preferences DataStore (`pengaturan_studymate`) untuk menyimpan preferensi tema gelap dan suara notifikasi, serta `SharedPreferences` untuk cache tema saat cold start, data widget, dan daftar kode alarm lokal.

---

## 4. Screenshot Aplikasi

Seluruh tangkapan layar diambil langsung dari berkas `app-debug.apk` yang dijalankan pada emulator Android (`sdk_gphone_x86`).

### 4.1 Layar Autentikasi

| Layar Masuk (`LoginActivity`) | Layar Daftar (`RegisterActivity`) |
| :---: | :---: |
| ![Layar Login](screenshots/login.jpeg) | ![Layar Registrasi](screenshots/daftar%20akun.jpeg) |

### 4.2 Halaman Utama (Beranda, Tugas, dan Jadwal)

| Beranda (`DashboardFragment`) | Daftar Tugas (`TugasFragment`) | Jadwal Kuliah (`JadwalFragment`) |
| :---: | :---: | :---: |
| ![Beranda](screenshots/dahsboard.jpeg) | ![Daftar Tugas](screenshots/daftar%20tudas.jpeg) | ![Jadwal Kuliah](screenshots/jadwal%20kuliah.jpeg) |

### 4.3 Kalender, Detail Tugas, dan Profil

| Kalender (`KalenderFragment`) | Detail Tugas (`DetailTugasActivity`) | Profil (`ProfilFragment`) |
| :---: | :---: | :---: |
| ![Kalender](screenshots/kalender.jpeg) | ![Detail Tugas](screenshots/detail%20tugas.jpeg) | ![Profil](screenshots/profil.jpeg) |

### 4.4 Formulir Input dan Mode Gelap

| Tambah Tugas (`TambahEditTugasActivity`) | Tambah Jadwal (`TambahEditJadwalActivity`) | Mode Gelap (`DashboardFragment`) |
| :---: | :---: | :---: |
| ![Tambah Tugas](screenshots/tambah%20tugas.jpeg) | ![Tambah Jadwal](screenshots/tambah%20jadwal.jpeg) | ![Mode Gelap](screenshots/mode%20gelap.jpeg) |

---

## 5. Pengujian dan Verifikasi

1. **Unit Test (`./gradlew testDebugUnitTest`)**: 26 unit test JUnit (`PenyaringTugasTest`: 7, `ValidasiTest`: 14, `WaktuTest`: 5) berjalan tanpa kegagalan.
2. **Lint (`./gradlew :app:lintDebug`)**: 0 error pada hasil analisis statis.
3. **Pengujian Aplikasi**: Build APK (`11.969.731` byte) telah diuji pada emulator Android (`sdk_gphone_x86`) dan perangkat nyata (`Infinix_X6855`, Android 16) untuk alur login, registrasi, tambah/lihat tugas dan jadwal, navigasi tab, dan pergantian tema terang/gelap.
