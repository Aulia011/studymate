# Entity-Relationship Diagram (ERD) & Desain Penyimpanan: StudyMate

Aplikasi StudyMate menggunakan **Cloud Firestore** sebagai basis data utama dengan pola subkoleksi terisolasi per akun pengguna di bawah root collection `users`, ditambah **Preferences DataStore** dan **SharedPreferences** untuk pengaturan serta cache lokal berlatensi rendah.

---

## 1. Entity-Relationship Diagram (Cloud Firestore)

```mermaid
erDiagram
    USERS ||--o{ TASKS : "subkoleksi users/{uid}/tasks"
    USERS ||--o{ SCHEDULES : "subkoleksi users/{uid}/schedules"
    USERS ||--o{ ATTACHMENTS : "subkoleksi users/{uid}/attachments"
    TASKS ||--o| ATTACHMENTS : "lampiran Base64 (taskId == tasks.id)"

    USERS {
        string uid PK "Firebase Auth UID"
        string namaLengkap "Min 3 karakter"
        string email "Alamat email akun"
        string programStudi "Wajib terisi"
        int semester "Rentang 1..14"
        string fotoProfil "Nullable, JPEG 224x224 Base64"
        long diperbaruiPada "Epoch ms"
    }

    TASKS {
        string id PK "Firestore document ID"
        string idPengguna FK "Harus sama dengan uid pemilik"
        string judul "Maks 80 karakter"
        string namaMataKuliah "Wajib terisi"
        long tenggatWaktu "Epoch ms"
        string kategori "Individu | Kelompok | Praktikum | Kuis | UTS/UAS"
        string prioritas "HIGH | MEDIUM | LOW"
        string status "PENDING | IN_PROGRESS | COMPLETED"
        string catatan "Nullable"
        string uriLampiran "Nullable, file:// lokal"
        boolean adaLampiran "Penanda ada dokumen attachments di Firestore"
        array pengingatMenit "Default: [1440, 120, 0]"
        long waktuPengingatManual "Nullable, epoch ms"
        long dibuatPada "Epoch ms"
        long diperbaruiPada "Epoch ms"
    }

    SCHEDULES {
        string id PK "Firestore document ID"
        string idPengguna FK "Harus sama dengan uid pemilik"
        string namaMataKuliah "Wajib terisi"
        int hari "ISO 1 (Senin) .. 7 (Minggu)"
        int jamMulaiMenit "Menit sejak 00:00 (misal 480 = 08:00)"
        int jamSelesaiMenit "Harus > jamMulaiMenit"
        string ruangan "Wajib terisi"
        string dosen "Nullable"
        int ingatkanMenitSebelum "0 | 15 | 30 | 60"
        long diperbaruiPada "Epoch ms"
    }

    ATTACHMENTS {
        string taskId PK "Identik dengan id dokumen di tasks"
        string base64 "JPEG terkompresi <= 420.000 byte"
        long diperbaruiPada "Epoch ms"
    }
```

---

## 2. Hierarki Dokumen Cloud Firestore

```text
/users (Root Collection)
 └── /{uid} (Document Pengguna: uid, namaLengkap, email, programStudi, semester, fotoProfil, diperbaruiPada)
      ├── /tasks (Subcollection)
      │    └── /{idTugas} (Document Tugas)
      ├── /attachments (Subcollection)
      │    └── /{idTugas} (Document Lampiran: taskId, base64, diperbaruiPada)
      └── /schedules (Subcollection)
           └── /{idJadwal} (Document JadwalKuliah)
```

### Pertimbangan Pemisahan Subkoleksi `attachments`
* Layar Beranda, Daftar Tugas, dan Kalender mendengarkan perubahan `/tasks` secara real-time. Memisahkan payload gambar Base64 ke `/attachments/{taskId}` membuat sinkronisasi daftar tugas tetap ringan dan cepat.
* Dokumen `/attachments/{taskId}` hanya dibaca ketika pengguna membuka `DetailTugasActivity` atau `TambahEditTugasActivity` pada perangkat lain yang belum memiliki salinan berkas lokal di `filesDir/lampiran`.

---

## 3. Kamus Data & Konstanta Model

### `Pengguna` (`data/model/Pengguna.kt`)
| Field | Tipe | Keterangan & Nilai Default |
| :--- | :--- | :--- |
| `uid` | `String` | Primary Key sesuai `FirebaseAuth.currentUser?.uid`. |
| `namaLengkap` | `String` | Nama pengguna, minimal `3` karakter validasi form. |
| `email` | `String` | Email akun aktif. |
| `programStudi` | `String` | Nama program studi atau jurusan. |
| `semester` | `Int` | Semester aktif (`1` sampai `14`), default `1`. |
| `fotoProfil` | `String?` | Base64 JPEG `224x224` terkompresi (`quality = 76`), default `null`. |
| `diperbaruiPada` | `Long` | Timestamp epoch milidetik pembaruan terakhir. |
| `inisial` (`@Exclude`) | `String` | Properti turunan (maksimal 2 huruf kapital dari `namaLengkap`, fallback `"SM"`). Tidak disimpan ke Firestore. |

### `Tugas` (`data/model/Tugas.kt`)
| Field | Tipe | Keterangan & Nilai Default |
| :--- | :--- | :--- |
| `id` | `String` | Document ID otomatis Firestore atau UUID saat dibuat offline. |
| `idPengguna` | `String` | Foreign Key `uid` pemilik data. |
| `judul` | `String` | Judul tugas, maksimal `80` karakter. |
| `namaMataKuliah` | `String` | Nama mata kuliah terkait. |
| `tenggatWaktu` | `Long` | Timestamp epoch milidetik batas pengumpulan. |
| `kategori` | `String` | `Individu`, `Kelompok`, `Praktikum`, `Kuis`, atau `UTS/UAS`. Default `"Individu"`. |
| `prioritas` | `String` | `HIGH`, `MEDIUM`, atau `LOW`. Default `"MEDIUM"`. |
| `status` | `String` | `PENDING`, `IN_PROGRESS`, atau `COMPLETED`. Default `"PENDING"`. |
| `catatan` | `String?` | Catatan tambahan tugas (nullable). |
| `uriLampiran` | `String?` | URI `file://` menuju gambar terkompresi pada `filesDir/lampiran/`. |
| `adaLampiran` | `Boolean` | Penanda bahwa gambar lampiran tersedia di subkoleksi `attachments`. |
| `pengingatMenit` | `List<Int>` | Offset pengingat sebelum tenggat dalam menit; default `[1440, 120, 0]`. |
| `waktuPengingatManual` | `Long?` | Waktu pengingat khusus pilihan pengguna (epoch ms, nullable). |
| `dibuatPada` / `diperbaruiPada` | `Long` | Timestamp pembuatan dan pembaruan terakhir (epoch ms). |
| `sudahSelesai` (`@Exclude`) | `Boolean` | Properti turunan `status == "COMPLETED"`. Tidak disimpan ke Firestore. |

### `JadwalKuliah` (`data/model/JadwalKuliah.kt`)
| Field | Tipe | Keterangan & Nilai Default |
| :--- | :--- | :--- |
| `id` | `String` | Document ID Firestore. |
| `idPengguna` | `String` | Foreign Key `uid` pemilik jadwal. |
| `namaMataKuliah` | `String` | Nama mata kuliah. |
| `hari` | `Int` | Hari ISO (`1` = Senin hingga `7` = Minggu). |
| `jamMulaiMenit` | `Int` | Menit dari `00:00`, default `480` (`08:00`). |
| `jamSelesaiMenit` | `Int` | Harus lebih besar dari `jamMulaiMenit`, default `600` (`10:00`). |
| `ruangan` | `String` | Nama atau kode ruang kelas. |
| `dosen` | `String?` | Nama dosen pengampu (nullable). |
| `ingatkanMenitSebelum` | `Int` | Pilihan `0`, `15`, `30`, atau `60` menit sebelum mulai; default `15`. |
| `diperbaruiPada` | `Long` | Timestamp pembaruan terakhir (epoch ms). |

---

## 4. Penyimpanan Lokal Perangkat

| Media | Nama Store / Folder | Isi Data |
| :--- | :--- | :--- |
| **Preferences DataStore** | `pengaturan_studymate` | Preferensi `tema_gelap` (`Boolean`) dan `suara_notifikasi` (`CERAH`, `LEMBUT`, `SISTEM`). |
| **SharedPreferences** | `studymate_tema_cepat` | Salinan sinkron `tema_gelap` agar `StudyMateApp.onCreate()` menerapkan tema tanpa kedipan/recreate saat cold start. |
| **SharedPreferences** | `studymate_widget_cache` | Flag `sudah_masuk`, `uid_pemilik`, `jumlah_aktif`, JSON array `item_terdekat` (maks 10 item), serta state posisi slide per widget. |
| **SharedPreferences** | `studymate_pengingat_prefs` | Pemetaan kunci pengingat unik ke `requestCode` `PendingIntent` agar seluruh alarm bisa dibatalkan akurat saat tugas dihapus atau pengguna logout. |
| **Internal Files** | `filesDir/lampiran/` | Berkas gambar JPEG lampiran (`lampiran_*.jpg`, `sync_*.jpg`) milik aplikasi. |

---

## 5. Keamanan & Isolasi Multi-Akun

1. **Verifikasi Sisi Server (`firestore.rules`)**: Setiap operasi baca/tulis pada `/users/{userId}` serta subkoleksi `tasks`, `schedules`, dan `attachments` hanya diizinkan jika `request.auth != null && request.auth.uid == userId`.
2. **Pemutusan Aliran Data Saat Logout**: Listener real-time di `TugasRepository` dan `JadwalRepository` diikat ke `uidAktif()` memakai `flatMapLatest` dan `SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L)`, disertai penanganan `FirebaseFirestoreException.Code.PERMISSION_DENIED` agar proses `signOut()` memutus stream akun lama secara bersih tanpa meninggalkan jejak data di memori atau widget.
