# Product Requirements Document (PRD): StudyMate

## 1. Ringkasan Eksekutif

**StudyMate** adalah aplikasi mobile Android native berbasis Kotlin untuk membantu mahasiswa mengelola jadwal perkuliahan mingguan, daftar tugas beserta tenggat waktu dan lampirannya, kalender deadline, pengingat terjadwal di perangkat, serta ringkasan tugas mendesak melalui App Widget. Aplikasi ini dibangun dengan arsitektur **MVVM + Repository Pattern**, menggunakan **Firebase Authentication** (Email/Kata Sandi dan Google Sign-In) dan **Cloud Firestore** sebagai backend utama dengan dukungan cache offline bawaan SDK.

* **Platform**: Android Native (Min SDK 24 / Nougat, Target SDK 34, Compile SDK 34)
* **Package ID**: `com.studymate.app`
* **Versi**: `2.1.0` (`versionCode = 3`)

---

## 2. Masalah & Tujuan

### Latar Belakang Masalah
Mahasiswa sering menghadapi kendala berikut:
1. Tenggat waktu tugas praktikum, individu, dan kelompok tersebar di banyak kanal sehingga rawan terlewat.
2. Jadwal kuliah mingguan dan ruangan kelas perlu diakses cepat termasuk saat kondisi jaringan kampus tidak stabil.
3. Foto materi, papan tulis, atau soal dari kamera/galeri kerap hilang atau tidak terbawa ketika berganti perangkat.

### Tujuan & Pemilihan Stack Backend
Aplikasi menggunakan **Firebase Authentication** dan **Cloud Firestore** sebagai layanan backend:
1. **Cache Offline Bawaan SDK**: Perubahan tetap tersimpan di disk lokal ketika perangkat offline dan tersinkron otomatis saat koneksi pulih, tanpa perlu mengelola dua basis data terpisah.
2. **Isolasi Multi-Akun per `uid`**: Data pengguna ditempatkan pada subkoleksi `users/{uid}/tasks`, `users/{uid}/schedules`, dan `users/{uid}/attachments` yang dijaga langsung oleh Firestore Security Rules.
3. **Autentikasi Ganda**: Mendukung pendaftaran serta masuk via Email/Kata Sandi maupun **Masuk dengan Google** melalui Jetpack Credential Manager.

### Ruang Lingkup di Luar Rilis Ini (Out of Scope)
* Tidak memakai Firebase Cloud Storage biner (`gs://`) ataupun Firebase Cloud Messaging (FCM) server-side; gambar lampiran disinkronkan sebagai JPEG terkompresi Base64 di `users/{uid}/attachments/{taskId}`, sedangkan pengingat memakai `AlarmManager` lokal (`RTC_WAKEUP`).
* Tidak menyediakan kolaborasi tim real-time antar-akun berbeda maupun integrasi SSO portal akademik kampus.

---

## 3. Arsitektur & Alur Aplikasi

### Lapisan Arsitektur
1. **Application & Dependency Container (`StudyMateApp`, `WadahAplikasi`)**:
   Menginisialisasi tema tersimpan secara sinkron di awal startup, mendaftarkan tiga saluran notifikasi Android O+, dan menyediakan singleton `FirebaseAuth`, `FirebaseFirestore`, repository, preferensi, serta penjadwal pengingat.
2. **Presentation Layer (`ui/`)**:
   * **Auth & Pembuka**: `SplashActivity`, `LoginActivity`, `RegisterActivity` bersama `ViewModelAuth`.
   * **Navigasi Utama (`MainActivity`, 5 Tab)**: `DashboardFragment`, `TugasFragment`, `JadwalFragment`, `KalenderFragment`, dan `ProfilFragment` menggunakan teknik `hide/show` fragment agar state daftar tetap terjaga saat berpindah tab.
   * **Detail & Form**: `DetailTugasActivity` (`ViewModelDetail`), `TambahEditTugasActivity` (`ViewModelFormTugas`), `TambahEditJadwalActivity` (`ViewModelFormJadwal`).
   * **Komponen Pendukung UI**: `TampilanSkeleton` (`status_data.xml`), `PemetaanPesan`, `PemetaanTugas`, `UmpanBalikUi`.
3. **Data Layer (`data/`)**:
   * **Model**: `Pengguna`, `Tugas`, `JadwalKuliah`.
   * **Repository**: `RepositoriAutentikasi`, `AutentikasiFirebase`, `TugasRepository`, `JadwalRepository`.
   * **Preferensi & Pengingat**: `PengaturanAplikasi` (Preferences DataStore + cache tema cepat), `PenjadwalPengingat` (`AlarmManager`).
4. **Domain Util, Notifikasi, & Widget (`util/`, `notifikasi/`, `widget/`)**:
   * **Logika Murni**: `Validasi`, `PenyaringTugas`, `Waktu`.
   * **Media**: `PenyimpanGambar`, `DialogGambar`, `ZoomableImageView`.
   * **Notifikasi & Widget**: `NotifikasiTugas`, `PenerimaAlarmPengingat`, `WidgetStudyMate`, `PenyimpanWidget`.

### Stack Teknologi
* **Bahasa**: Kotlin `1.9.22` (JVM 17 Target), AGP `8.2.2`, Google Services `4.4.2`
* **Antarmuka**: XML Layout, Material Components (`1.11.0`), ConstraintLayout (`2.1.4`), RecyclerView (`1.3.2`), ViewBinding
* **Asinkronisitas**: Kotlin Coroutines & Flow (`kotlinx-coroutines-android:1.7.3`)
* **Backend**: Firebase BoM `33.7.0` (`firebase-auth`, `firebase-firestore`), Jetpack Credentials (`1.3.0`), `googleid:1.1.1`
* **Preferensi Lokal**: Jetpack Preferences DataStore (`1.0.0`)
* **Testing**: JUnit `4.13.2`, `kotlinx-coroutines-test:1.7.3`

---

## 4. Struktur Data Cloud Firestore

### Koleksi 1: `users/{uid}` (`Pengguna`)
```kotlin
data class Pengguna(
    val uid: String = "",
    val namaLengkap: String = "",
    val email: String = "",
    val programStudi: String = "",
    val semester: Int = 1,
    val fotoProfil: String? = null,
    val diperbaruiPada: Long = System.currentTimeMillis()
)
```

### Subkoleksi 2: `users/{uid}/tasks/{idTugas}` (`Tugas`)
```kotlin
data class Tugas(
    val id: String = "",
    val idPengguna: String = "",
    val judul: String = "",
    val namaMataKuliah: String = "",
    val tenggatWaktu: Long = 0L,
    val kategori: String = "Individu", // Individu | Kelompok | Praktikum | Kuis | UTS/UAS
    val prioritas: String = "MEDIUM",  // HIGH | MEDIUM | LOW
    val status: String = "PENDING",    // PENDING | IN_PROGRESS | COMPLETED
    val catatan: String? = null,
    val uriLampiran: String? = null,
    val adaLampiran: Boolean = false,
    val pengingatMenit: List<Int> = listOf(1440, 120, 0),
    val waktuPengingatManual: Long? = null,
    val dibuatPada: Long = System.currentTimeMillis(),
    val diperbaruiPada: Long = System.currentTimeMillis()
)
```

### Subkoleksi 3: `users/{uid}/attachments/{taskId}`
Menyimpan `taskId` (`String`), `base64` (`String`, JPEG terkompresi `<= 420.000` byte), dan `diperbaruiPada` (`Long`) agar daftar tugas tetap ringan dimuat dan lampiran hanya diunduh saat pengguna membuka layar detail atau edit di perangkat lain.

### Subkoleksi 4: `users/{uid}/schedules/{idJadwal}` (`JadwalKuliah`)
```kotlin
data class JadwalKuliah(
    val id: String = "",
    val idPengguna: String = "",
    val namaMataKuliah: String = "",
    val hari: Int = 1, // ISO 1 (Senin) .. 7 (Minggu)
    val jamMulaiMenit: Int = 480,
    val jamSelesaiMenit: Int = 600,
    val ruangan: String = "",
    val dosen: String? = null,
    val ingatkanMenitSebelum: Int = 15, // 0, 15, 30, 60
    val diperbaruiPada: Long = System.currentTimeMillis()
)
```

### Firestore Security Rules
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;

      match /tasks/{taskId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }

      match /schedules/{scheduleId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }

      match /attachments/{taskId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
  }
}
```

---

## 5. Spesifikasi Fungsional

1. **Autentikasi & Profil Pengguna**:
   * Registrasi dengan nama minimal 3 karakter, email valid, program studi, semester `1..14`, serta kata sandi minimal 6 karakter. Pembuatan profil Firestore bersifat atomik: bila penulisan profil gagal, akun Auth baru dibatalkan.
   * Login dengan Email/Kata Sandi maupun Google Credential Manager (`masukDenganGoogle`).
   * Keluar akun aman: seluruh alarm dibatalkan, cache widget dikosongkan, `clearCredentialState()` dijalankan sebelum `signOut()`, dan listener Firestore terlepas tanpa crash.
   * Edit profil nama, program studi, semester, serta unggah foto profil avatar JPEG `224x224` dari galeri.

2. **Navigasi Utama (5 Tab Bottom Navigation)**:
   * **Tab 1: Beranda (`DashboardFragment`)**: Avatar/inisial, sapaan waktu, ringkasan jumlah tugas Mendatang, Terlambat, dan Selesai, daftar kuliah hari ini, serta hingga 3 tugas paling mendesak.
   * **Tab 2: Tugas (`TugasFragment`)**: Daftar tugas real-time via `RecyclerView`, checkbox toggle selesai langsung, pencarian kata kunci (`judul` dan `namaMataKuliah`), filter chip (`Semua`, `Belum Selesai`, `Selesai`, `Individu`, `Kelompok`), pengurutan (`Tenggat Terdekat`, `Prioritas Tertinggi`, `Judul A-Z`), dan FAB tambah tugas.
   * **Tab 3: Jadwal (`JadwalFragment`)**: Daftar jadwal kuliah mingguan Senin-Minggu dengan filter chip hari, informasi jam mulai-selesai, ruangan, nama dosen opsional, pengingat kelas, serta FAB tambah jadwal.
   * **Tab 4: Kalender (`KalenderFragment`)**: Tampilan grid kalender bulanan/mingguan lengkap dengan titik indikator tugas pada tiap tanggal, navigasi bulan/minggu, tombol ke hari ini, dan panel daftar tugas untuk tanggal terpilih.
   * **Tab 5: Profil (`ProfilFragment`)**: Pengaturan edit identitas, foto profil, ganti tema Terang/Gelap sinkron, pemilihan suara notifikasi (`Cerah`, `Lembut`, `Sistem`) beserta pratinjau audio, dan tombol keluar dengan dialog konfirmasi.

3. **Detail Tugas, Lampiran Kamera/Galeri, & Zoom Gambar**:
   * `DetailTugasActivity` menampilkan badge prioritas, status, tenggat waktu beserta hitung mundur detik real-time, catatan, serta pratinjau lampiran gambar yang dipulihkan otomatis dari Firestore jika dibuka di perangkat lain.
   * Mengetuk gambar lampiran membuka `DialogGambar` dengan `ZoomableImageView` (cubit zoom, geser, ketuk ganda).

4. **Pengingat Lokal (`AlarmManager`), Boot Reschedule, & App Widget**:
   * Pengingat otomatis tugas (H-1 / 24 jam, H-2 jam, tepat tenggat), pengingat kustom opsional, dan pengingat mingguan jadwal kuliah via `AlarmManager` (`RTC_WAKEUP`).
   * Validasi `uidPemilik == currentUser.uid` sebelum notifikasi ditampilkan agar notifikasi akun lama tidak muncul sesudah berganti akun.
   * Reschedule otomatis pada `ACTION_BOOT_COMPLETED`.
   * `WidgetStudyMate` beranda menampilkan daftar tugas aktif dengan navigasi prev/next carousel dan checkbox selesai cepat.
