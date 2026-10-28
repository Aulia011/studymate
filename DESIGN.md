# Design System & Guidelines: StudyMate

## 1. Filosofi Visual

StudyMate menggunakan antarmuka Material Design 3 (`Theme.Material3.DayNight.NoActionBar`) yang mengutamakan keterbacaan jadwal dan prioritas tugas pada mode Terang maupun Gelap:
* Hierarki visual dibangun melalui kontras permukaan datar (`cardElevation = 0dp`, border hairline `1dp`), tipografi jelas, dan jarak konsisten, bukan bayangan tebal atau gradien dekoratif.
* Seluruh warna dan ikon memakai token tema serta `ikon_utama` agar kontras terjaga di mode Terang maupun Gelap tanpa efek auto-invert sistem (`android:forceDarkAllowed="false"`).

---

## 2. Palet Warna (Material 3 Tokens)

Seluruh warna didefinisikan pada [colors.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values/colors.xml) untuk mode Terang dan [values-night/colors.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values-night/colors.xml) untuk mode Gelap.

### Warna Inti & Permukaan

| Token | Mode Terang | Mode Gelap | Fungsi |
| :--- | :--- | :--- | :--- |
| `md_theme_primary` | `#1F4EAD` | `#ADC6FF` | Tombol primer, FAB, tautan, indikator aktif navigasi |
| `md_theme_onPrimary` | `#FFFFFF` | `#002E69` | Teks dan ikon di atas warna primer |
| `md_theme_primaryContainer` | `#E3EBFF` | `#1E3A6E` | Latar kontainer aksen dan chip terpilih |
| `md_theme_onPrimaryContainer` | `#001947` | `#DCE6FF` | Konten di atas `primaryContainer` |
| `md_theme_secondary` | `#4B5E82` | `#ADC6FF` | Aksen sekunder dan ikon komponen tonal |
| `md_theme_onSecondary` | `#FFFFFF` | `#002E69` | Teks di atas warna sekunder |
| `md_theme_secondaryContainer` | `#E3EBFF` | `#1E3A6E` | Kontainer tombol sekunder (`Tombol.Sekunder`) |
| `md_theme_onSecondaryContainer` | `#001947` | `#DCE6FF` | Konten di atas `secondaryContainer` |
| `md_theme_surface` / `background` | `#F7F8FA` | `#111317` | Latar dasar layar, status bar, dan navigation bar |
| `md_theme_surfaceVariant` | `#FFFFFF` | `#1B1E24` | Permukaan kartu (`Kartu.StudyMate`) |
| `md_theme_onSurface` / `ikon_utama` | `#16181D` | `#E6E8EE` | Teks judul, isi utama, ikon toolbar, menu, dan aksi |
| `md_theme_onSurfaceVariant` | `#4B5260` | `#B8BECB` | Subjudul, metadata mata kuliah, dan label sekunder |
| `md_theme_outline` | `#646C7C` | `#8E95A5` | Garis tepi input aktif dan batas komponen |
| `md_theme_outlineVariant` | `#E2E6EE` | `#2C313B` | Garis tepi kartu (`1dp`) dan garis pemisah tipis |
| `md_theme_error` | `#B91C1C` | `#FCA5A5` | Error validasi form dan peringatan overdue |
| `md_theme_errorContainer` | `#FEE2E2` | `#451A1A` | Latar tombol aksi destruktif (`Tombol.Bahaya`) |
| `md_theme_onErrorContainer` | `#7F1D1D` | `#FECACA` | Teks dan ikon pada `Tombol.Bahaya` |

### Warna Semantik Prioritas, Avatar, Splash, & Widget

| Token | Mode Terang | Mode Gelap | Penggunaan |
| :--- | :--- | :--- | :--- |
| `prioritas_tinggi_teks` | `#991B1B` | `#FCA5A5` | Teks dan titik (`bg_titik_prioritas`) prioritas Tinggi |
| `prioritas_sedang_teks` | `#92400E` | `#FCD34D` | Teks dan titik prioritas Sedang |
| `prioritas_rendah_teks` | `#166534` | `#6EE7B7` | Teks dan titik prioritas Rendah |
| `status_selesai_teks` | `#4B5563` | `#9CA3AF` | Tugas selesai / teks tercoret |
| `latar_avatar` / `teks_avatar` | `#E3EBFF` / `#001947` | `#1E3A6E` / `#DCE6FF` | Avatar inisial pada Beranda dan Profil |
| `splash_latar` / `splash_teks` | `#1F4EAD` | `#1F4EAD` / `#FFFFFF` | Latar dan teks layar Splash (`Theme.StudyMate.Splash`) |
| `widget_latar` / `widget_kartu_item` | `#FFFFFF` / `#F3F5F9` | `#1B1E24` / `#242831` | Latar dan baris kartu pada `WidgetStudyMate` |
| `widget_teks_utama` / `widget_aksen` | `#16181D` / `#1F4EAD` | `#E6E8EE` / `#ADC6FF` | Kontras teks dan tombol aksen App Widget |

---

## 3. Tipografi, Skala Dimensi, & Breakpoint

Seluruh komponen memanfaatkan hirarki `TextAppearance.Material3.*` dengan definisi style pada [themes.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values/themes.xml):
* `Teks.JudulHalaman`: `TextAppearance.Material3.HeadlineSmall` tebal, warna `?attr/colorOnSurface`.
* `Teks.Subjudul`: `TextAppearance.Material3.BodyMedium`, warna `?attr/colorOnSurfaceVariant`.

Dimensi dasar berada pada [dimens.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values/dimens.xml) dengan penyesuaian otomatis untuk layar lebar dan tinggi:
* **Skala spasi**: `4dp`, `8dp`, `12dp`, `16dp`, `24dp`, `32dp`, `48dp`.
* **Target sentuh minimum (`sentuh_minimal`)**: `48dp` pada seluruh tombol (`Tombol.Primer`, `Tombol.Sekunder`, `Tombol.Teks`, `Tombol.Bahaya`) dan checkbox tugas.
* **Hierarki radius sudut**:
  * Kolom input (`radius_kecil`): `8dp`
  * Tombol (`radius_sedang`): `10dp`
  * Kartu (`radius_besar`): `12dp`
  * Avatar (`Bentuk.Lingkaran`): `50%`
* **Breakpoint Tablet / Layar Lebar ([values-w600dp/dimens.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values-w600dp/dimens.xml))**:
  `padding_layar_horizontal` naik dari `16dp` ke `48dp`, dan `padding_auth_horizontal` naik dari `24dp` ke `80dp`.
* **Breakpoint Layar Tinggi ([values-h680dp/dimens.xml](file:///c:/Users/DELL/Downloads/studymate/app/src/main/res/values-h680dp/dimens.xml))**:
  `tinggi_kalender_sel` naik dari `40dp` ke `48dp`.

---

## 4. Komponen UI & Konsistensi Tema

1. **Kontras Ikon pada Terang & Gelap**:
   * Seluruh drawable vektor menggunakan `@color/ikon_utama` (`#16181D` terang, `#E6E8EE` gelap) atau di-tint eksplisit melalui `?attr/colorOnSurface` / `?attr/colorOnSurfaceVariant` di XML agar tidak pernah berwarna gelap di atas latar gelap atau sebaliknya.
   * `Theme.StudyMate` menetapkan `colorControlNormal = ?attr/colorOnSurface`, `actionMenuTextColor = ?attr/colorOnSurface`, `windowLightStatusBar` sesuai mode tema, dan `android:forceDarkAllowed="false"`.
2. **Kartu Ringkasan Beranda (`fragment_dashboard.xml`)**:
   Satu `Kartu.StudyMate` (`kartuRingkasan`) membagi 3 kolom metrik sejajar (`Mendatang`, `Terlambat`, `Selesai`) yang dipisahkan garis vertikal `1dp` (`?attr/colorOutlineVariant`).
3. **Kartu Item Tugas (`item_tugas.xml` & `item_tugas_ringkas.xml`)**:
   Memakai style `Kartu.StudyMate` (`strokeWidth = 1dp`, `cardElevation = 0dp`) berisi `MaterialCheckBox` berdimensi `48dp`, judul tugas (`maxLines = 2`), baris mata kuliah & kategori, serta baris info prioritas dengan titik `8dp` (`bg_titik_prioritas`), label prioritas (`prioritas_*_teks`), deadline, dan sisa waktu menggunakan `ConstraintLayout Flow`.
4. **Loading, Empty, & Error State (`status_data.xml` & `TampilanSkeleton.kt`)**:
   * **Loading**: `TampilanSkeleton` merender struktur kartu dan header tiruan (`bg_skeleton_blok`, `bg_skeleton_kartu`) dengan animasi pulse alpha `1.0f -> 0.45f` (`700ms` bolak-balik) yang aktif hanya ketika view terlihat dan otomatis berhenti saat dilepas.
   * **Empty & Error**: Menampilkan ilustrasi ikon `64dp`, judul status, pesan kontekstual, serta tombol aksi sekunder (`tombolAksiStatus`) saat diperlukan.
5. **Umpan Balik Interaksi (`UmpanBalikUi.kt`) & Transisi**:
   Perpindahan 5 tab utama pada `MainActivity` memakai animasi geser terarah (`tab_masuk_kanan`, `tab_masuk_kiri`, `tab_keluar_kanan`, `tab_keluar_kiri`) mengikuti arah indeks tab.
