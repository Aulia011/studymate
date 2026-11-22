# Dokumentasi Teknis Lengkap StudyMate

Dokumen ini merangkum arsitektur, alur pengguna, sistem desain, struktur basis data, logika bisnis, serta standar kode aplikasi Android **StudyMate** (`com.studymate.app`). Seluruh isi disusun langsung dari kode sumber proyek pada modul `:app` versi `2.1.0` (`versionCode = 3`).

---

## 1. Ringkasan Proyek dan Spesifikasi Teknis

StudyMate adalah aplikasi pendamping kuliah berbasis Kotlin untuk mengelola tugas akademik, jadwal kelas mingguan, kalender deadline, pengingat terjadwal, serta widget layar utama.

| Aspek | Nilai di Proyek |
| :--- | :--- |
| Application ID / Namespace | `com.studymate.app` |
| Versi Aplikasi | `2.1.0` (`versionCode = 3`) |
| Versi Android | `minSdk = 24` (Android 7.0), `targetSdk = 34`, `compileSdk = 34` |
| Bahasa dan Toolchain | Kotlin (JVM Target 17), ViewBinding aktif, BuildConfig aktif |
| UI Toolkit | XML Layout, Material Components (`1.11.0`), ConstraintLayout, RecyclerView |
| Arsitektur | MVVM + Repository Pattern dengan Kotlin Coroutines & StateFlow |
| Backend dan Autentikasi | Firebase Authentication (Email/Kata Sandi & Google ID), Cloud Firestore (project `studymate-1234`) |
| Penyimpanan Lokal | Jetpack Preferences DataStore (`pengaturan_studymate`), SharedPreferences (cache tema, widget, kode alarm), `filesDir/lampiran` |
| Ukuran Kode Inti (`app/src`) | 50 file Kotlin utama (7.805 baris), 3 file unit test (252 baris), 89 file resource XML di `app/src/main/res` (4.673 baris) |

---

## 2. Arsitektur Aplikasi

Aplikasi memakai arsitektur berlapis (*layered architecture*) dengan *manual dependency injection* tanpa framework DI eksternal agar struktur dependensi mudah ditelusuri sejak aplikasi pertama kali dibuka.

```mermaid
flowchart TD
    App["StudyMateApp (Application)"] --> Wadah["WadahAplikasi (Service Locator)"]
    Wadah --> AuthRepo["AutentikasiFirebase : RepositoriAutentikasi"]
    Wadah --> TugasRepo["TugasRepository"]
    Wadah --> JadwalRepo["JadwalRepository"]
    Wadah --> Prefs["PengaturanAplikasi (DataStore + SharedPrefs)"]
    Wadah --> Alarm["PenjadwalPengingat (AlarmManager)"]

    UI["Activity / Fragment (ViewBinding)"] -->|"Amati StateFlow"| VM["ViewModel (SavedStateHandle / ViewModelProvider)"]
    VM --> AuthRepo
    VM --> TugasRepo
    VM --> JadwalRepo
    VM --> Prefs
    VM --> Domain["Util Domain: Validasi, PenyaringTugas, Waktu, PenyimpanGambar"]

    AuthRepo --> FBAuth["FirebaseAuth & CredentialManager"]
    AuthRepo --> Firestore["Cloud Firestore"]
    TugasRepo --> Firestore
    JadwalRepo --> Firestore

    TugasRepo --> WidgetCache["PenyimpanWidget"]
    WidgetCache --> Widget["WidgetStudyMate (AppWidgetProvider)"]
    Alarm --> Receiver["PenerimaAlarmPengingat (BroadcastReceiver)"]
    Receiver --> Notif["NotifikasiTugas (NotificationManager)"]
```

### Tanggung Jawab Tiap Lapisan

1. **Application & Dependency Container (`StudyMateApp`, `WadahAplikasi`)**
   `StudyMateApp.onCreate()` membentuk satu instance `WadahAplikasi`, menerapkan tema gelap/terang secara sinkron dari cache cepat sebelum UI pertama digambar, lalu mendaftarkan tiga saluran notifikasi Android O+. `WadahAplikasi` memegang singleton `FirebaseAuth`, `FirebaseFirestore`, repository, pengelola preferensi, dan penjadwal pengingat.
2. **Presentation Layer (`ui/`)**
   Activity dan Fragment hanya bertugas merender state, menerapkan animasi transisi serta inset sistem, memetakan kode `KesalahanValidasi` menjadi string lokal lewat `PemetaanPesan.kt`, dan meneruskan interaksi pengguna ke ViewModel. `MainActivity` memakai pendekatan *hide/show* fragment (`Beranda`, `Tugas`, `Jadwal`, `Kalender`, `Profil`) agar state scroll dan fragment tetap terjaga saat pengguna berpindah tab.
3. **ViewModel Layer**
   Setiap layar memiliki ViewModel yang mengekspos `StateFlow<StateUi*>` untuk state persisten dan `StateFlow` event satu kali (misalnya navigasi atau toast) yang di-reset setelah dikonsumsi. ViewModel menggabungkan aliran `uidAktif()` dengan stream Firestore menggunakan operator `flatMapLatest`.
4. **Repository Layer (`data/repository/`)**
   Menyatukan akses Firebase Auth, Cloud Firestore, cache aliran bersama (`SharedFlow`), kompresi lampiran Base64, dan pembaruan cache widget. Perubahan tugas atau jadwal ditulis non-blocking ke Firestore agar offline queue tetap responsif saat koneksi terputus.
5. **Domain & Platform Helpers (`util/`, `data/pengingat/`, `notifikasi/`, `widget/`)**
   Memisahkan logika murni yang bisa diuji di JVM (`Validasi`, `PenyaringTugas`, `Waktu`) dari integrasi sistem Android (`PenjadwalPengingat`, `PenyimpanGambar`, `NotifikasiTugas`, `WidgetStudyMate`).

---

## 3. Struktur Direktori dan Modul Inti

```text
app/src/main/java/com/studymate/app/
├── StudyMateApp.kt                  # Entry point aplikasi, tema awal, saluran notifikasi
├── WadahAplikasi.kt                 # Container dependensi manual
├── data/
│   ├── model/
│   │   ├── Pengguna.kt              # Profil pengguna & properti inisial
│   │   ├── Tugas.kt                 # Entitas tugas, kategori, prioritas, status, pengingat
│   │   └── JadwalKuliah.kt          # Entitas jadwal kuliah mingguan (hari 1..7, jam menit)
│   ├── pengingat/
│   │   └── PenjadwalPengingat.kt    # Wrapper AlarmManager & pelacakan kode PendingIntent
│   ├── preferensi/
│   │   └── PengaturanAplikasi.kt    # DataStore tema gelap, suara notifikasi, cache tema sinkron
│   └── repository/
│       ├── RepositoriAutentikasi.kt # Kontrak antarmuka autentikasi
│       ├── AutentikasiFirebase.kt   # Implementasi Firebase Auth, Google Credential Manager, Firestore user
│       ├── TugasRepository.kt       # Stream real-time tugas & sinkronisasi lampiran Base64
│       └── JadwalRepository.kt      # Stream real-time jadwal kuliah
├── notifikasi/
│   ├── NotifikasiTugas.kt           # Pembuatan 3 channel audio & builder notifikasi
│   └── PenerimaAlarmPengingat.kt    # Eksekutor alarm pengingat & rescheduler saat BOOT_COMPLETED
├── ui/
│   ├── auth/                        # LoginActivity, RegisterActivity, ViewModelAuth
│   ├── beranda/                     # SplashActivity
│   ├── dashboard/                   # DashboardFragment, ViewModelDashboard
│   ├── detail/                      # DetailTugasActivity, ViewModelDetail
│   ├── form/                        # TambahEditTugasActivity, ViewModelFormTugas
│   ├── jadwal/                      # JadwalFragment, TambahEditJadwalActivity, AdapterJadwal, ViewModel*
│   ├── kalender/                    # KalenderFragment, AdapterHariKalender, ViewModelKalender
│   ├── profil/                      # ProfilFragment, ViewModelProfil
│   ├── tugas/                       # TugasFragment, AdapterTugas, ViewModelTugas
│   ├── umum/                        # TampilanSkeleton, PemetaanPesan, PemetaanTugas, UmpanBalikUi
│   └── utama/                       # MainActivity (host 5 tab)
├── util/                            # Validasi, PenyaringTugas, Waktu, PenyimpanGambar, DialogGambar, ZoomableImageView, PabrikViewModel
└── widget/                          # WidgetStudyMate, PenyimpanWidget
```

---

## 4. Alur Flow Utama Aplikasi

### 4.1 Alur Cold Start dan Penentuan Tema

```mermaid
flowchart LR
    Start["Aplikasi Diluncurkan"] --> AppOnCreate["StudyMateApp.onCreate()"]
    AppOnCreate --> SyncRead["Baca cache tema sinkron (SharedPrefs)"]
    SyncRead -->|"Ada cache (true/false)"| ApplySync["Terapkan AppCompatDelegate sinkron"]
    SyncRead -->|"Null (pengguna baru / migrasi)"| ApplyLight["Set Mode Terang default lalu migrasi DataStore di IO"]
    ApplySync --> Splash["SplashActivity (delay 850 ms + animasi)"]
    ApplyLight --> Splash
    Splash --> CheckUid{"uidSaatIni() null/blank?"}
    CheckUid -->|"Tidak (sudah masuk)"| Main["MainActivity (Tab Beranda)"]
    CheckUid -->|"Ya (belum masuk)"| Login["LoginActivity"]
```

Cache tema sinkron di `SharedPreferences` (`studymate_tema_cepat`) mencegah `SplashActivity` mengalami `Activity.recreate()` mendadak di tengah animasi pembuka akibat pembacaan asinkron DataStore.

### 4.2 Alur Autentikasi Email, Google Credential Manager, dan Logout

```mermaid
sequenceDiagram
    actor User as Mahasiswa
    participant UI as LoginActivity / ProfilFragment
    participant CM as CredentialManager
    participant Repo as AutentikasiFirebase
    participant Auth as FirebaseAuth
    participant FS as Cloud Firestore

    User->>UI: Ketuk "Masuk dengan Google"
    UI->>UI: Ambil default_web_client_id
    UI->>CM: getCredential(GetGoogleIdOption)
    CM-->>UI: GoogleIdTokenCredential (idToken)
    UI->>Repo: masukDenganGoogle(idToken)
    Repo->>Auth: signInWithCredential(GoogleAuthProvider)
    Auth-->>Repo: FirebaseUser (uid)
    Repo->>FS: GET users/{uid} (timeout 3 detik)
    alt Dokumen profil belum ada
        Repo->>FS: SET users/{uid} (profilBaru dari FirebaseUser)
    end
    Repo-->>UI: HasilAutentikasi.Berhasil
    UI->>User: Buka MainActivity

    Note over User,FS: Alur Logout Aman
    User->>UI: Ketuk Keluar -> "Ya, Keluar"
    UI->>Repo: keluar()
    Repo->>Repo: Batalkan semua alarm + kosongkan Widget
    Repo->>CM: clearCredentialState() dalam NonCancellable
    Repo->>Auth: signOut()
    Auth-->>UI: aliranUidAktif emits null
    UI->>User: Buka LoginActivity (CLEAR_TASK)
```

Mekanisme penting pada alur sesi dan logout:
1. `MainActivity` memvalidasi `uidSaatIni()` di `onCreate()` dan mengawasi `uidAktif()` via `repeatOnLifecycle(STARTED)` agar setiap pencabutan sesi langsung mengarahkan pengguna ke `LoginActivity`.
2. Di `TugasRepository` dan `JadwalRepository`, `SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L)` melepas snapshot listener segera setelah collector berhenti, dan blok `PERMISSION_DENIED` + `.catch` di hulu `.shareIn()` mencegah crash pada dispatcher IO ketika `auth.signOut()` memutus otorisasi stream.
3. Pada proses login Google, `App` membutuhkan Web Client ID (`client_type: 3`) yang menghasilkan `default_web_client_id` serta Android OAuth Client (`client_type: 1`) yang cocok dengan package `com.studymate.app` dan SHA-1 keystore penandatangan di Firebase Console.

### 4.3 Alur Manajemen Tugas, Lampiran, dan Pengingat

```mermaid
flowchart TD
    Form["TambahEditTugasActivity"] --> Valid{"Validasi input: Judul <= 80, Matkul, Tenggat > sekarang"}
    Valid -->|"Gagal"| Err["Tampilkan error pada TextInputLayout"]
    Valid -->|"Lolos"| CekLampiran{"Ada gambar baru?"}
    CekLampiran -->|"Ya"| Kompres["PenyimpanGambar: Downsampling + Rotasi EXIF + JPEG 82% ke filesDir/lampiran"]
    CekLampiran -->|"Tidak"| SimpanRepo
    Kompres --> SimpanRepo["TugasRepository.simpanTugas()"]
    SimpanRepo --> FS1["Tulis users/{uid}/tasks/{id} (non-blocking)"]
    SimpanRepo --> FS2["Encode Base64 <= 420 KB ke users/{uid}/attachments/{id}"]
    SimpanRepo --> Alarm["PenjadwalPengingat.jadwalkanTugas() -> AlarmManager exact"]
    FS1 --> Stream["Snapshot Listener -> SharedFlow -> TugasFragment, DashboardFragment, KalenderFragment, Widget"]
```

Alur pemulihan lampiran lintas perangkat (`DetailTugasActivity`):
Jika pengguna membuka tugas di perangkat lain dan `uriLampiran` lokal (`file://`) belum ada di penyimpanan internal, `TugasRepository.ambilAtauPulihkanLampiran()` mengecek berkas cache `filesDir/lampiran/sync_{idTugas}.jpg`. Jika belum tersedia dan `adaLampiran == true`, aplikasi mengunduh field `base64` dari dokumen `users/{uid}/attachments/{idTugas}` lalu menulisnya sebagai berkas lokal untuk ditampilkan di pratinjau penuh (`DialogGambar` dengan `ZoomableImageView`).

### 4.4 Alur Pengingat Jadwal Kuliah dan Reschedule Pasca-Boot

1. Saat pengguna menyimpan jadwal pada `TambahEditJadwalActivity`, `PenjadwalPengingat.jadwalkanJadwal()` menghitung kemunculan kelas terdekat menggunakan `Waktu.hitungPengingatKelasBerikutnya()` berdasarkan hari ISO (`1..7`), `jamMulaiMenit`, dan `ingatkanMenitSebelum` (`0, 15, 30, 60`).
2. Ketika alarm berbunyi, `PenerimaAlarmPengingat` memeriksa kecocokan `uidPemilik == FirebaseAuth.currentUser?.uid` agar notifikasi akun sebelumnya tidak bocor ke akun lain yang sedang aktif.
3. Khusus tipe jadwal kuliah, `PenerimaAlarmPengingat` menampilkan notifikasi berarah ke tab Jadwal dan langsung menjadwalkan ulang alarm untuk minggu berikutnya.
4. Jika ponsel baru dinyalakan ulang (`ACTION_BOOT_COMPLETED`), `PenerimaAlarmPengingat` mengambil ulang dokumen `tasks` dan `schedules` milik `uid` aktif dari Firestore lalu memasang kembali seluruh alarm yang masih berlaku.

---

## 5. Sistem Desain (Design System)

Antarmuka StudyMate menggunakan sistem token Material 3 (`Theme.Material3.DayNight.NoActionBar`) yang seluruh warnanya didefinisikan pada `values/colors.xml` (mode terang) dan `values-night/colors.xml` (mode gelap).

### 5.1 Palet Warna Inti

| Token | Mode Terang (`colors.xml`) | Mode Gelap (`values-night/colors.xml`) | Fungsi UI |
| :--- | :--- | :--- | :--- |
| `md_theme_primary` | `#1F4EAD` | `#ADC6FF` | Tombol primer, FAB, indikator aktif navigasi |
| `md_theme_onPrimary` | `#FFFFFF` | `#002E69` | Teks dan ikon di atas warna primer |
| `md_theme_primaryContainer` | `#E3EBFF` | `#1E3A6E` | Latar kontainer aksen dan chip terpilih |
| `md_theme_onPrimaryContainer` | `#001947` | `#DCE6FF` | Konten di atas primary container |
| `md_theme_surface` | `#F7F8FA` | `#111317` | Latar dasar layar, status bar, navigation bar |
| `md_theme_surfaceVariant` | `#FFFFFF` | `#1B1E24` | Permukaan kartu (`Kartu.StudyMate`) |
| `md_theme_onSurface` | `#16181D` | `#E6E8EE` | Teks judul dan teks primer |
| `md_theme_onSurfaceVariant` | `#4B5260` | `#B8BECB` | Subjudul, metadata mata kuliah, teks sekunder |
| `md_theme_outlineVariant` | `#E2E6EE` | `#2C313B` | Garis tepi kartu 1dp dan pembatas |
| `md_theme_error` | `#B91C1C` | `#FCA5A5` | Error validasi form dan peringatan |
| `md_theme_errorContainer` | `#FEE2E2` | `#451A1A` | Latar tombol aksi destruktif (`Tombol.Bahaya`) |

Warna semantik prioritas dan status tugas:
- Prioritas Tinggi (`prioritas_tinggi_teks`): `#991B1B` (terang), `#FCA5A5` (gelap)
- Prioritas Sedang (`prioritas_sedang_teks`): `#92400E` (terang), `#FCD34D` (gelap)
- Prioritas Rendah (`prioritas_rendah_teks`): `#166534` (terang), `#6EE7B7` (gelap)
- Status Selesai (`status_selesai_teks`): `#4B5563` (terang), `#9CA3AF` (gelap)
- Splash Screen (`splash_latar` / `splash_teks`): `#1F4EAD` / `#FFFFFF`

### 5.2 Spasi, Radius, Komponen, dan Breakpoint Responsif

Seluruh dimensi dasar dikunci dalam `values/dimens.xml` dengan aturan override untuk layar lebar (`values-w600dp/dimens.xml`) dan layar tinggi (`values-h680dp/dimens.xml`):

- **Skala spasi:** `4dp`, `8dp`, `12dp`, `16dp`, `24dp`, `32dp`, `48dp`
- **Target sentuh minimum (`sentuh_minimal`):** `48dp` pada seluruh style `Tombol.Primer`, `Tombol.Sekunder`, `Tombol.Teks`, `Tombol.Bahaya`
- **Hierarki radius sudut:** Input (`radius_kecil = 8dp`), Tombol (`radius_sedang = 10dp`), Kartu (`radius_besar = 12dp`), Avatar (`Bentuk.Lingkaran = 50%`)
- **Karakter Kartu (`Kartu.StudyMate`):** Menggunakan gaya *outlined flat* (`cardElevation = 0dp`, `strokeWidth = 1dp`, tanpa animasi elevasi bawaan) sehingga hierarki dibentuk oleh kontras permukaan dan spasi, bukan bayangan tebal.
- **Responsivitas Tablet/Layar Tinggi:**
  - Pada lebar `>= 600dp`: `padding_layar_horizontal` meluas dari `16dp` ke `48dp`, dan `padding_auth_horizontal` meluas dari `24dp` ke `80dp`.
  - Pada tinggi `>= 680dp`: `tinggi_kalender_sel` naik dari `40dp` ke `48dp`.

### 5.3 Umpan Balik UI, Animasi, dan Skeleton Loader

1. **TampilanSkeleton (`TampilanSkeleton.kt` + `status_data.xml`):**
   Menampilkan kerangka memuat tanpa library pihak ketiga menggunakan blok `bg_skeleton_blok.xml` dan `bg_skeleton_kartu.xml`. Animasi pulse alpha (`1.0f` ke `0.45f`, durasi `700ms` berulang bolak-balik) otomatis aktif hanya saat view terpasang ke jendela, terlihat (`isShown`), jendela berada di depan, serta `ValueAnimator.areAnimatorsEnabled()` aktif (untuk API 26+). Saat disembunyikan atau dilepas, animator langsung dibatalkan untuk mencegah kebocoran memori.
2. **Transisi & Haptic Feedback (`UmpanBalikUi.kt`):**
   Perpindahan tab di `MainActivity` memakai animasi geser terarah (`tab_masuk_kanan` / `tab_masuk_kiri`) sesuai arah indeks tab. Interaksi tombol memakai konstanta getar ringan (`umpanBalikKetuk`, `umpanBalikKonfirmasi`).

---

## 6. Desain Basis Data (ERD) dan Keamanan Firestore

Aplikasi memakai **Cloud Firestore** sebagai basis data utama dengan struktur hierarkis per pengguna di bawah koleksi `users`. Tidak ada Firebase Realtime Database di proyek ini.

### 6.1 Entity-Relationship Diagram (Cloud Firestore)

```mermaid
erDiagram
    USERS {
        string uid PK "Firebase Auth UID"
        string namaLengkap
        string email
        string programStudi
        int semester "1..14"
        string fotoProfil "Nullable, JPEG 224x224 Base64"
        long diperbaruiPada "Epoch ms"
    }

    TASKS {
        string id PK "Firestore document ID"
        string idPengguna FK "UID pemilik"
        string judul "Maks 80 karakter"
        string namaMataKuliah
        long tenggatWaktu "Epoch ms"
        string kategori "Individu|Kelompok|Praktikum|Kuis|UTS/UAS"
        string prioritas "HIGH|MEDIUM|LOW"
        string status "PENDING|IN_PROGRESS|COMPLETED"
        string catatan "Nullable"
        string uriLampiran "Nullable, file:// lokal"
        boolean adaLampiran "Penanda lampiran di server"
        array pengingatMenit "Default: [1440, 120, 0]"
        long waktuPengingatManual "Nullable, epoch ms"
        long dibuatPada "Epoch ms"
        long diperbaruiPada "Epoch ms"
    }

    SCHEDULES {
        string id PK "Firestore document ID"
        string idPengguna FK "UID pemilik"
        string namaMataKuliah
        int hari "ISO 1 (Senin) .. 7 (Minggu)"
        int jamMulaiMenit "Menit sejak 00:00"
        int jamSelesaiMenit "Menit sejak 00:00"
        string ruangan
        string dosen "Nullable"
        int ingatkanMenitSebelum "0 | 15 | 30 | 60"
        long diperbaruiPada "Epoch ms"
    }

    ATTACHMENTS {
        string taskId PK "Sama dengan tasks.id"
        string base64 "JPEG terkompresi <= 420 KB"
        long diperbaruiPada "Epoch ms"
    }

    USERS ||--o{ TASKS : "memiliki subkoleksi /tasks"
    USERS ||--o{ SCHEDULES : "memiliki subkoleksi /schedules"
    USERS ||--o{ ATTACHMENTS : "memiliki subkoleksi /attachments"
    TASKS ||--o| ATTACHMENTS : "menyimpan biner Base64 lampiran"
```

**Alasan pemisahan koleksi `attachments`:**
Dokumen tugas di `users/{uid}/tasks` diunduh secara real-time oleh banyak layar (`DashboardFragment`, `TugasFragment`, `KalenderFragment`). Memisahkan string Base64 gambar ke `users/{uid}/attachments/{taskId}` menjaga payload sinkronisasi daftar tugas tetap kecil dan hanya mengunduh gambar ketika pengguna membuka layar detail atau form edit di perangkat lain.

### 6.2 Aturan Keamanan (`firestore.rules`) dan Indeks (`firestore.indexes.json`)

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

Semua query menggunakan indeks tunggal bawaan Firestore (misalnya `.orderBy("tenggatWaktu", Query.Direction.ASCENDING)` pada subkoleksi `tasks`), sehingga `firestore.indexes.json` saat ini tidak memerlukan indeks komposit tambahan (`"indexes": []`).

### 6.3 Penyimpanan Lokal Terstruktur

| Penyimpanan | Nama Berkas / Prefs | Data yang Disimpan |
| :--- | :--- | :--- |
| Preferences DataStore | `pengaturan_studymate` | `tema_gelap` (Boolean), `suara_notifikasi` (`CERAH`, `LEMBUT`, `SISTEM`) |
| SharedPreferences | `studymate_tema_cepat` | Cache sinkron `tema_gelap` agar tidak flicker saat cold start |
| SharedPreferences | `studymate_widget_cache` | `sudah_masuk`, `uid_pemilik`, `jumlah_aktif`, JSON array `item_terdekat` (maks 10), indeks & slot per `idWidget` |
| SharedPreferences | `studymate_pengingat_prefs` | Pemetaan kunci alarm unik (`{tipe}_{id}_{jenis}`) ke integer `requestCode` `PendingIntent` |
| Internal Storage | `filesDir/lampiran/` | Berkas gambar lokal (`lampiran_*.jpg`, `sync_*.jpg`) |
| Cache Directory | `cacheDir/kamera/`, `cacheDir/decode_tmp/` | Berkas sementara kamera (`FileProvider`) dan salinan decode aman EXIF |

---

## 7. Logika Bisnis dan Utilitas Inti

### 7.1 Validasi Input (`Validasi.kt`)

Seluruh formulir (Login, Register, Edit Profil, Tugas, Jadwal) memvalidasi input memakai fungsi murni yang mengembalikan `KesalahanValidasi?`:
- **Email:** Tidak kosong dan cocok dengan regex `^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$`.
- **Kata Sandi:** Tidak kosong dan minimal `6` karakter.
- **Nama Lengkap:** Tidak kosong dan minimal `3` karakter non-spasi (`trim()`).
- **Program Studi & Semester:** Program studi tidak kosong; semester wajib bernilai integer dalam rentang `1..14`.
- **Tugas:** Judul tidak kosong dan maksimal `80` karakter (`trim()`); mata kuliah tidak kosong; tenggat waktu wajib di masa depan (`tenggatWaktu > sekarang`); pengingat manual (jika diaktifkan) wajib terisi dan lebih besar dari `sekarang`.
- **Jadwal Kuliah:** Mata kuliah dan ruangan tidak kosong; `jamSelesaiMenit > jamMulaiMenit`.

### 7.2 Penyaringan dan Pengurutan Tugas (`PenyaringTugas.kt`)

`PenyaringTugas.proses()` menyaring daftar tugas secara *in-memory* tanpa memicu query Firestore ulang setiap kali chip atau kolom pencarian berubah:
1. **Pencarian kata kunci:** Mencocokkan substring case-insensitive terhadap `judul` maupun `namaMataKuliah`.
2. **Filter status/kategori (`FilterTugas`):** `SEMUA`, `BELUM_SELESAI`, `SELESAI`, `INDIVIDU`, atau `KELOMPOK`.
3. **Pengurutan (`UrutanTugas`):**
   - `TENGGAT_TERDEKAT`: ascending berdasarkan `tenggatWaktu`.
   - `PRIORITAS_TERTINGGI`: `HIGH (0) < MEDIUM (1) < LOW (2)`, lalu dipecah dengan `tenggatWaktu`.
   - `JUDUL_A_Z`: `String.CASE_INSENSITIVE_ORDER` pada `judul`.

### 7.3 Perhitungan Waktu dan Thread-Safety (`Waktu.kt`)

- Menggunakan `ThreadLocal<SimpleDateFormat>` dan `ThreadLocal<Calendar>` dengan `Locale("id", "ID")` sehingga aman dipanggil serentak dari coroutine background (`Default` / `IO`) maupun UI thread (`Main`) tanpa race condition yang sering terjadi pada `SimpleDateFormat` global.
- `hitungPengingatKelasBerikutnya()` mengubah hari ISO (`1..7`) menjadi konstanta `Calendar.DAY_OF_WEEK`, mengurangi jam mulai dengan `ingatkanMenitSebelum`, dan otomatis menggeser `+7 hari` jika waktu pengingat minggu ini sudah lewat.

### 7.4 Kompresi dan Keamanan Memori Gambar (`PenyimpanGambar.kt`)

1. **Decoding Hemat Memori:** Memakai `inJustDecodeBounds = true` untuk menghitung rasio `inSampleSize` kelipatan 2 sebelum mengalokasikan piksel, menormalisasi rotasi EXIF (`90`, `180`, `270`, flip), dan membatasi sisi terpanjang ke `1280px`.
2. **Foto Profil Avatar:** Dipotong persegi di tengah lalu diskalakan menjadi `224x224`, dikompresi JPEG kualitas `76`, dan disimpan ke Firestore sebagai Base64 (dengan `LruCache<String, Bitmap>(24)` untuk mencegah decode berulang di UI).
3. **Lampiran Tugas Base64:** Dibatasi di bawah `BATAS_BYTE_LAMPIRAN` (`420_000` byte) melalui penurunan kualitas bertahap (`78 -> 62 -> 48`) agar aman dari batas ukuran dokumen Firestore 1 MiB.

---

## 8. Best Practice Kode yang Diterapkan

Pola rekayasa perangkat lunak berikut diterapkan di seluruh codebase StudyMate:

1. **Pencegahan Memory Leak dan Crash Lifecycle**
   - Pemakaian `holder.bindingAdapterPosition` dengan pemeriksaan `!= RecyclerView.NO_POSITION` pada `AdapterTugas` dan `AdapterJadwal` menggantikan parameter `position` mentah pada listener klik/toggle.
   - Animasi `TampilanSkeleton` berhenti di `onDetachedFromWindow()` dan `onWindowVisibilityChanged()`.
   - Penjagaan `manajer.isStateSaved` sebelum `commit()` / `commitAllowingStateLoss()` di `MainActivity` mencegah `IllegalStateException` saat rotasi atau backgrounding.
   - `Fragment.isAdded` dan pengecekan `isFinishing`/`isDestroyed` sebelum membuka dialog atau memicu navigasi dari coroutine.
2. **Keamanan Concurrency dan Penanganan Sesi**
   - Satu aliran tunggal (`shareIn`) untuk daftar tugas dan jadwal mencegah duplikasi listener Firestore antar tab (`Dashboard`, `Tugas`, `Kalender`, `Profil`).
   - Penanganan eksplisit `FirebaseFirestoreException.Code.PERMISSION_DENIED` serta `stopTimeoutMillis = 0L` menjaga agar `signOut()` tidak meninggalkan listener menggantung yang menjatuhkan aplikasi di `Dispatchers.IO`.
   - Isolasi data widget (`uidPemilik == uidSaatIni`) mencegah data akun lama tampil di widget layar utama setelah pergantian akun.
3. **Menghindari NullPointerException Ekstrem (`!!`)**
   - Penanganan input dan `FileProvider` pada kamera memakai pengecekan `exists()` dan `runCatching`, sedangkan konversi argumen atau state memakai operator aman (`?.` / fallback default).
4. **Pemisahan Pure Logic untuk Unit Testing**
   - Aturan validasi, kalkulasi selisih tanggal/jadwal kuliah, dan filter/pengurutan tugas terpisah dari kelas Android Framework (`Activity`/`Context`) sehingga dapat diuji langsung lewat JUnit (`ValidasiTest`, `WaktuTest`, `PenyaringTugasTest`).

---

## 9. Ringkasan Verifikasi Build dan Perangkat Nyata

Hasil pemeriksaan terakhir sesudah perbaikan stabilitas logout pada commit/keadaan kode saat ini:

| Jenis Pemeriksaan | Target / Perangkat | Hasil Teramati |
| :--- | :--- | :--- |
| Unit Test (`./gradlew testDebugUnitTest`) | JVM lokal | 26 test dijalankan, 0 gagal, 0 dilewati (`PenyaringTugasTest`: 7, `ValidasiTest`: 14, `WaktuTest`: 5) |
| Static Analysis (`./gradlew :app:lintDebug`) | `:app` | 0 error, 60 warning |
| Debug APK (`./gradlew assembleDebug`) | `:app` | `app/build/outputs/apk/debug/app-debug.apk` (`11.969.731` byte), `BUILD SUCCESSFUL` |
| Login with Google + Logout + Re-login via ADB | `Infinix_X6855` (`138122551I005327`, Android 16 / SDK 36) | Login `aulia020897@gmail.com` masuk `MainActivity`, logout kembali ke `LoginActivity` tanpa crash (`logcat -b crash -d` kosong setelah 6 detik), pemilih akun Google muncul normal saat login ulang |
| Diagnosa Perangkat Lama | `MI_MAX_2` (`a7f8d810`, Android 7.1.1 / SDK 25) | Validasi SHA-1 & server Firebase lolos (`[28444]` hilang), namun `com.google.android.gms` v`26.42.31` melempar bug internal `ProtoDataStoreConfig` pada `gislamssettings.pb` di perangkat tersebut |
