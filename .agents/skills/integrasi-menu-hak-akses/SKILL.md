---
name: integrasi-menu-hak-akses
description: >-
  Panduan praktis dan cepat menambahkan menu/file baru ke FrmUtama beserta dialog pelayanan (DlgRawatInap, DlgRawatJalan,
  DlgKamarInap, DlgKasirRalan, DlgIGD, DlgReg), hak akses baru di DlgUser.java, DlgUpdateUser.java, akses.java,
  serta query database ALTER TABLE user ADD COLUMN AFTER ... Jika initComponents di dialog pelayanan penuh atau mencapai
  batas method bytecode Java (64 KB), gunakan pemisahan method init sekunder terpusat/ditumpuk (misal initComponents2 atau init[NamaModul])
  yang dikonsolidasikan dalam 1 kesatuan agar tidak terlalu banyak method init terpecah-pecah.
---

# Panduan Cepat Integrasi Menu & Hak Akses Baru

Skill ini digunakan untuk menambahkan file / form baru ke `FrmUtama.java` dengan hak akses baru tanpa perlu menganalisis file secara berulang dan mendalam (terutama `FrmUtama.java` yang berukuran 28.000+ baris). Cukup lakukan modifikasi langsung pada titik-titik fungsi berikut:

---

## 0. Cek Ketersediaan Hak Akses (Wajib Cek Sebelum Buat Baru)

> [!IMPORTANT]
> **SEBELUM membuat kolom database baru dan memodifikasi DlgUser / DlgUpdateUser / akses.java:**
> 1. **Cek terlebih dahulu di `akses.java`** apakah sudah ada hak akses yang mewakili atau mencakup form/menu tersebut (misalnya hak akses fitur serumpun, form terkait, atau nama yang sama).
>    - Contoh: `RMSkriningTOLAC` memakai hak akses yang sudah ada yaitu `akses.getpenilaian_pre_operasi()`.
>    - Contoh: form turunan skrining/asesmen yang memakai hak akses modul induknya.
> 2. **JIKA SUDAH ADA HAK AKSES YANG COCOK:**
>    - **Gunakan hak akses yang ada tersebut** (panggil `akses.get[nama_akses_yang_ada]()`).
>    - **TIDAK PERLU** membuat migrasi SQL `ALTER TABLE user`, tidak perlu menambah array di `DlgUser.java`, `DlgUpdateUser.java`, maupun variabel baru di `akses.java`.
>    - Langsung hubungkan tombol/menu ke hak akses tersebut di `FrmUtama.java` atau dialog pelayanan.
> 3. **JIKA BENAR-BENAR BELUM ADA HAK AKSES:**
>    - Baru lakukan langkah 1 s/d 5 (buat migrasi SQL `ALTER TABLE user`, daftarkan di `DlgUser.java`, `DlgUpdateUser.java`, dan `akses.java`).

---

## 1. Sinkronisasi Database (`ALTER TABLE user`)

> [!IMPORTANT]
> **Urutan kolom di tabel `user` pada database HARUS 100% identik dan berurutan sama persis dengan urutan array `String[] kolom` di `DlgUser.java` dan `DlgUpdateUser.java`.**
> Karena query `SELECT` dan `INSERT` di SIMKES Khanza membaca index posisi kolom secara langsung, posisi kolom baru di database tidak boleh sembarangan.

Setiap kali menambahkan hak akses baru di `DlgUser.java` & `DlgUpdateUser.java`, **WAJIB** membuatkan script migrasi SQL dengan klausa `AFTER <kolom_sebelumnya>`:

```sql
ALTER TABLE user ADD COLUMN nama_hak_akses_baru enum('false','true') NOT NULL DEFAULT 'false' AFTER kolom_sebelumnya;
```

**Contoh:**
Jika kolom terakhir saat ini adalah `pengelolaan_alur_pasien` dan Anda menambahkan `checklist_kriteria_keluar_isolasi`, maka script SQL-nya:
```sql
ALTER TABLE user ADD COLUMN checklist_kriteria_keluar_isolasi enum('false','true') NOT NULL DEFAULT 'false' AFTER pengelolaan_alur_pasien;
```

---

## 2. `DlgUser.java` (src/setting/DlgUser.java)

Tambahkan di 2 tempat di akhir array yang bersesuaian:

1. **`String[] kolom = { ... }`** (Nama field hak akses di database tabel `user`):
   - Tambahkan nama field baru di urutan paling akhir array `kolom` (atau setelah kolom terkait sesuai query database):
   ```java
   "pengelolaan_alur_pasien",
   "nama_hak_akses_baru"
   ```

2. **`Object[] row = { ... }`** (Judul yang tampil pada header tabel user):
   - Tambahkan prefix kategori menu dan judul di akhir array `row`:
   ```java
   "[M]Pengelolaan Alur Pasien",
   "[M]Judul Menu Tampilan Baru"
   ```
   *(Kategori umum: `[M]` Medis/Rekam Medis, `[A]` Pelayanan/Registrasi, `[C]` Kepegawaian, `[D]` Farmasi/Apotek, `[E]` Logistik/Non Medis, `[G]` Inventaris/CSSD, `[J]` Laporan/RL, `[K]` Keuangan/Kasir, `[L]` BPJS/SatuSehat/Bridging, `[P]` Surat/Persetujuan)*

> **PENTING:** Tidak perlu menganalisis method lain di DlgUser karena logic simpan/baca data sudah membaca dinamis dari array `kolom`.

---

## 3. `DlgUpdateUser.java` (src/setting/DlgUpdateUser.java)

Tambahkan di 2 tempat dengan urutan yang sama persis seperti di `DlgUser.java`:

1. **`String[] kolom = { ... }`** (Nama field hak akses):
   - Tambahkan nama field baru di akhir array `kolom`:
   ```java
   "pengelolaan_alur_pasien",
   "nama_hak_akses_baru"
   ```

2. **`String[] namaMenu = { ... }`** (Judul menu untuk tampilan update user):
   - Tambahkan judul tampilan di akhir array `namaMenu`:
   ```java
   "[M]Pengelolaan Alur Pasien",
   "[M]Judul Menu Tampilan Baru"
   ```

---

## 4. `akses.java` (src/fungsi/akses.java)

Ikuti pola 5 titik perubahan:

1. **Deklarasi Variabel Private Boolean**:
   ```java
   private static boolean ..., nama_hak_akses_baru=false;
   ```
2. **Method Reset Admin / Set True untuk Admin (`setAksesAdmin`)**:
   ```java
   akses.nama_hak_akses_baru = true;
   ```
3. **Method Pembacaan Query Login User (`setAkses`)**:
   ```java
   akses.nama_hak_akses_baru = rs2.getBoolean("nama_hak_akses_baru");
   ```
4. **Method Reset / Logout (`setAkses` / set false)**:
   ```java
   akses.nama_hak_akses_baru = false;
   ```
5. **Getter Function** (di bagian bawah kelas):
   ```java
   public static boolean getnama_hak_akses_baru() {
       return akses.nama_hak_akses_baru;
   }
   ```

---

## 5. `FrmUtama.java` (src/simrskhanza/FrmUtama.java)

> **JANGAN MEMBACA / MENGANALISIS SELURUH FILE FRMUTAMA.JAVA (28.000+ BARIS).**
> Langsung navigasi dan sisipkan ke **5 TITIK FUNGSI PASTI** berikut:

### Titik 1: Import Class Form Baru (Baris ~1000 - 1300)
Tambahkan import form di bagian atas daftar import:
```java
import rekammedis.NamaFormBaru;
```

### Titik 2: Action Performer Method (Baris ~20.000 - 24.000)
Tambahkan method action handler pemanggil form:
```java
private void btnNamaMenuBaruActionPerformed(java.awt.event.ActionEvent evt) {
    isTutup();
    DlgHome.dispose();
    this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    NamaFormBaru aplikasi = new NamaFormBaru(this, false);
    aplikasi.setSize(PanelUtama.getWidth(), PanelUtama.getHeight());
    aplikasi.setLocationRelativeTo(PanelUtama);
    aplikasi.setVisible(true);
    aplikasi.isCek();
    this.setCursor(Cursor.getDefaultCursor());
}
```

### Titik 3: Deklarasi Variabel Button (Baris ~24.900 - 25.150)
Tambahkan variabel tombol di blok deklarasi button:
```java
private widget.ButtonBig btnNamaMenuBaru;
```

### Titik 4: Inisialisasi Tombol di Method `initKhanza()` / `initKhanza2()` / `initKhanza<N>()`
Ikuti aturan overflow batas bytecode JVM (65.535 byte; batas aman 60.000 byte):
- Jika `initKhanza()` sudah penuh/melebihi batas aman → masukkan ke `initKhanza2()`.
- Jika `initKhanza2()` sudah penuh/melebihi batas aman → buat dan masukkan ke `initKhanza3()`, dan seterusnya (`initKhanza<N>()`).
- Saat membuat `initKhanza<N>()` baru, panggil secara berurutan di konstruktor tepat setelah `initKhanza<N-1>();`.
- Jangan buat method init terpisah per satu tombol.

Tambahkan pembuatan ButtonBig dengan icon 48x48 dan method reference listener:
```java
btnNamaMenuBaru = initButtonBig("/48x48/iconfinder_document-open_118911.png", "Judul Tampilan Menu", "btnNamaMenuBaru", this::btnNamaMenuBaruActionPerformed);
```
*(Icon dapat dipilih dari icon 48x48 yang relevan di folder `/picture/` atau `/48x48/`)*

### Titik 5: Pengecekan Hak Akses & Penambahan Menu di Method `isTampil[Kategori]()` (Baris ~26.480 - 28.240)
Tambahkan baris `checkAndAddMenu(...)` ke dalam method kategori menu yang sesuai:
```java
checkAndAddMenu(btnNamaMenuBaru, akses.getnama_hak_akses_baru());
```

**Daftar Method Kategori di FrmUtama.java:**
- `isTampilRekamMedis()` : Berkas RM, Resume, Rencana Pulang, CPPT, dll.
- `isTampilPenilaian()` : Penilaian Awal/Lanjutan Medis & Keperawatan.
- `isTampilObservasi()` : Lembar Observasi, Monitoring, EWS, MEOWS, PEWS.
- `isTampilPemeriksaanKhusus()` : Endoskopi, USG, EKG, Echo, MCU, dll.
- `isTampilTindakanMedis()` : Checklist Pre/Post Op, Sign In/Out, Lap Operasi.
- `isTampilSuratMasukKeluar()` : Surat Keterangan Medis, Persetujuan/Penolakan, Surat Sakit.
- `isTampilFarmasi()` : Obat, Resep, Telaah Resep, MESO, PTO, Konseling.
- `isTampilPoli()` : Pelayanan Poliklinik/Rawat Jalan.
- `isTampilRegistrasi()` / `isTampilRegistrasiTagihan()` : Pendaftaran & Kasir.
- `isTampilKepegawaianConsolidated()` : Data Pegawai, Cuti, Penggajian, Presensi.
- `isTampilIPSRS()` / `isTampilInventaris()` / `isTampilDapur()` : Non-medis & Logistik.
- `isTampilIntegrasi()` : Satu Sehat, BPJS / Mobile JKN, InHealth, SISRUTE, Bank.

*(Catatan: `checkAndAddMenu` secara otomatis menangani filter pencarian cepat `TCari` dan hak akses user).*

---

## 6. Penambahan Menu Form di Dialog Pelayanan Utama (`DlgRawatInap`, `DlgRawatJalan`, `DlgKamarInap`, `DlgKasirRalan`, `DlgIGD`, `DlgReg`)

Ketika user meminta menambahkan form menu baru ke dialog pelayanan (misalnya form skrining, asesmen, atau surat baru):

### Aturan Batas Bytecode & Konsolidasi `initComponents2` (PENTING!)
> [!IMPORTANT]
> Java Virtual Machine (JVM) memiliki batas ukuran method bytecode maksimal **64 KB** per method. Karena file-file dialog pelayanan ini sudah sangat besar (14.000–24.000+ baris), method `initComponents()` bawaan NetBeans GUI Builder sering kali sudah mendekati atau melebihi batas 64 KB ("*code too large*").
>
> **ATURAN WAJIB:**
> 1. **DILARANG membuat method init baru terpisah untuk setiap 1 form** (seperti `initSuratA()`, `initSuratB()`, `initFormX()`, dll.) karena akan membuat terlalu banyak method init terpecah dan berantakan.
> 2. **TUMPUK JADI SATU KESATUAN:**
>    - Gunakan wadah method sekunder yang sudah ada sebagai satu kesatuan.
>    - Jika belum ada atau jika method yang ada sudah penuh, gunakan method sekunder terpusat: `initComponents2()` atau method konsolidasi modul yang sudah ada di dialog tersebut (misal `initRawatInap()`, `initRawatJalan()`, `initIGD()`, `initKamarInap()`, `initKasirRalan()`, `initRegistrasi()`).
>    - Letakkan inisialisasi tombol menu / menu item baru ke dalam method konsolidasi tersebut, dipanggil sekali saja di konstruktor utama setelah `initComponents()`.
>    - Jika wadah method konsolidasi tersebut sudah mencapai batas kapasitas (panjang/penuh), buat method kelanjutannya dengan nama yang selaras (contoh: `initComponents2()` ➡️ `initComponents3()`), tetap **sebagai 1 wadah tumpukan** (bukan 1 method per tombol).

### Karakteristik Masing-Masing Dialog Pelayanan:

| Dialog | Tipe Menu Komponen | Wadah Method Konsolidasi Utama | Pemanggilan di Konstruktor |
| :--- | :--- | :--- | :--- |
| **`DlgRawatInap.java`** | `widget.Button` di `FormMenu` (Accordion) | `initRawatInap()` (atau `initComponents2()`) | `initRawatInap();` setelah `initComponents();` |
| **`DlgRawatJalan.java`** | `widget.Button` di `FormMenu` (Accordion) | `initRawatJalan()` (atau `initComponents2()`) | `initRawatJalan();` setelah `initComponents();` |
| **`DlgKamarInap.java`** | `javax.swing.JMenuItem` di `jPopupMenu1` | `initKamarInap()` (atau `initComponents2()`) | `initKamarInap();` setelah `initComponents();` |
| **`DlgKasirRalan.java`** | `javax.swing.JMenuItem` di `jPopupMenu1` / `MnSuratSurat` | `initKasirRalan()` / gabung ke satu init utama | `initKasirRalan();` setelah `initComponents();` |
| **`DlgIGD.java`** | `javax.swing.JMenuItem` di `jPopupMenu1` / `MnDataRM` | `initIGD()` (atau `initComponents2()`) | `initIGD();` setelah `initComponents();` |
| **`DlgReg.java`** | `javax.swing.JMenuItem` di `jPopupMenu1` / `MnDataRM` / `MnSuratSurat` | `initRegistrasi()` (atau `initComponents2()`) | `initRegistrasi();` setelah `initComponents();` |

---

### Pola Integrasi:

#### A. Untuk DlgRawatInap & DlgRawatJalan (`widget.Button` di `FormMenu`)
1. **Import Form**:
   ```java
   import rekammedis.NamaFormBaru;
   ```
2. **Deklarasi Button**:
   ```java
   private widget.Button BtnNamaMenuBaru;
   ```
3. **Inisialisasi Tombol (Ditumpuk di `initRawatInap()` / `initRawatJalan()` / `initComponents2()`)**:
   ```java
   BtnNamaMenuBaru = createMenuButton("Judul Tombol", "BtnNamaMenuBaru", this::BtnNamaMenuBaruActionPerformed);
   FormMenu.add(BtnNamaMenuBaru);
   ```
4. **Action Event Handler**:
   ```java
   private void BtnNamaMenuBaruActionPerformed(java.awt.event.ActionEvent evt) {
       if (TPasien.getText().trim().equals("") || TNoRw.getText().trim().equals("")) {
           JOptionPane.showMessageDialog(null, "Maaf, Silahkan anda pilih dulu dengan menklik data pada table...!!!");
           TCari.requestFocus();
       } else {
           this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
           NamaFormBaru form = new NamaFormBaru(null, false);
           form.isCek();
           form.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
           form.setLocationRelativeTo(internalFrame1);
           form.setNoRm(TNoRw.getText(), DTPCari2.getDate()); // sesuaikan parameter form
           form.emptTeks();
           form.tampil();
           form.setVisible(true);
           this.setCursor(Cursor.getDefaultCursor());
       }
   }
   ```
5. **Update Hak Akses / Visibility & Penambahan Tinggi FormMenu (PENTING AGAR TIDAK MENTOK!)**:
   - `FormMenu` pada `DlgRawatJalan` dan `DlgRawatInap` menggunakan panel accordion scrollable dengan perhitungan tinggi dinamis: `FormMenu.setPreferredSize(new Dimension(..., (tinggi + BASE_HEIGHT)))`.
   - **Ada 2 hal yang HARUS diperhatikan dan ditambah agar menu tidak mentok/terpotong di bagian bawah:**
     
     **a. Penambahan Tinggi per Item (`tinggi += 24`):**
     - **Di `DlgRawatInap.java`** (menggunakan helper `updateVisibility` yang otomatis menambah `tinggi += 24` jika bernilai true):
       ```java
       updateVisibility(BtnNamaMenuBaru, akses.getnama_hak_akses_baru());
       ```
       *(Catatan: Helper `updateVisibility(btn, boolean)` di DlgRawatInap otomatis menjalankan `btn.setVisible(visible); if (visible) tinggi += 24;`)*.
     - **Di `DlgRawatJalan.java`** (ditaruh di dalam method `isCek()`):
       ```java
       BtnNamaMenuBaru.setVisible(akses.getnama_hak_akses_baru());
       if (akses.getnama_hak_akses_baru() == true) {
           tinggi = tinggi + 24;
       }
       ```

     **b. Penambahan Base Height / Total Height pada `FormMenu.setPreferredSize(...)` (Jika Mentok):**
     - Di akhir method `isCek()` pada kedua file terdapat pemanggilan `FormMenu.setPreferredSize(...)`:
       - `DlgRawatJalan.java`: `FormMenu.setPreferredSize(new Dimension(195, (tinggi + 650)));`
       - `DlgRawatInap.java`: `FormMenu.setPreferredSize(new Dimension(125, (tinggi + 750)));`
       - Serta di `initComponents()` pada deklarasi `FormMenu.setPreferredSize(...)` (misal tinggi awal 4000).
     - **Jika menu di bagian bawah mentok / terpotong saat di-scroll:**
       - Tambah nilai penambah di `isCek()` (misal dari `(tinggi + 650)` dinaikkan menjadi `(tinggi + 850)` atau lebih sesuai jumlah tombol menu baru yang masuk).
       - Atau jika di `initComponents()` / `isMenu()` ada hardcoded height, pastikan nilainya cukup longgar (misal dinaikkan jadi 5000/6000) agar semua button sampai tombol paling bawah dapat di-scroll dengan leluasa dan tidak tertutup footer/bawah layar.



#### B. Untuk DlgKamarInap, DlgKasirRalan, DlgIGD, & DlgReg (`JMenuItem` di Popup Menu)
1. **Import Form**:
   ```java
   import rekammedis.NamaFormBaru; // atau import surat.NamaSuratBaru;
   ```
2. **Deklarasi JMenuItem**:
   ```java
   private javax.swing.JMenuItem MnNamaMenuBaru;
   ```
3. **Inisialisasi Menu Item (Ditumpuk di method init konsolidasi dialog, misal `initIGD()`, `initRegistrasi()`, `initKamarInap()`, atau `initComponents2()`)**:
   - Jika dialog memiliki helper `createMenuItem(...)` (seperti di `DlgKamarInap`), gunakan:
     ```java
     MnNamaMenuBaru = createMenuItem("Judul Menu", "MnNamaMenuBaru", 230, this::MnNamaMenuBaruActionPerformed);
     MnSubMenuKategori.add(MnNamaMenuBaru); // contoh MnDataRM / MnRMIGD / MnSuratSurat
     ```
   - Jika inisialisasi manual Swing:
     ```java
     MnNamaMenuBaru = new javax.swing.JMenuItem();
     MnNamaMenuBaru.setBackground(new java.awt.Color(255, 255, 254));
     MnNamaMenuBaru.setFont(new java.awt.Font("Tahoma", 0, 11));
     MnNamaMenuBaru.setForeground(new java.awt.Color(50, 50, 50));
     MnNamaMenuBaru.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
     MnNamaMenuBaru.setText("Judul Menu");
     MnNamaMenuBaru.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
     MnNamaMenuBaru.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
     MnNamaMenuBaru.setName("MnNamaMenuBaru");
     MnNamaMenuBaru.setPreferredSize(new java.awt.Dimension(250, 26));
     MnNamaMenuBaru.addActionListener(this::MnNamaMenuBaruActionPerformed);
     MnSubMenuKategori.add(MnNamaMenuBaru); // tambahkan ke submenu / popup yang sesuai
     ```
4. **Action Event Handler**:
   ```java
   private void MnNamaMenuBaruActionPerformed(java.awt.event.ActionEvent evt) {
       if (tabMode.getRowCount() == 0) {
           JOptionPane.showMessageDialog(null, "Maaf, data registrasi sudah habis...!!!!");
           TCari.requestFocus();
       } else if (tbPetugas.getSelectedRow() == -1) {
           JOptionPane.showMessageDialog(null, "Maaf, Silahkan anda pilih dulu data pasien dengan menklik data pada table...!!!");
           tbPetugas.requestFocus();
       } else {
           this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
           String norwt = tbPetugas.getValueAt(tbPetugas.getSelectedRow(), 2).toString(); // sesuaikan index kolom no_rawat
           NamaFormBaru form = new NamaFormBaru(null, false);
           form.isCek();
           form.emptTeks();
           form.setNoRm(norwt);
           form.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
           form.setLocationRelativeTo(internalFrame1);
           form.setVisible(true);
           this.setCursor(Cursor.getDefaultCursor());
       }
   }
   ```

---

## Ringkasan Alur Cepat (0 Analisis)

0. **Cek Hak Akses yang Ada** ➡️ Cek di `akses.java` apakah sudah ada hak akses yang cocok/serumpun. Jika ADA, pakai yang ada (langsung lompat ke langkah 5 & 6). Jika BELUM ADA, lanjut ke langkah 1 s/d 5.
1. **Database Script** ➡️ Buat `ALTER TABLE user ADD COLUMN <field_baru> enum('false','true') NOT NULL DEFAULT 'false' AFTER <field_sebelumnya>;`
2. `DlgUser.java` ➡️ Tambah di urutan array `kolom` & `row` (sesuai posisi kolom database).
3. `DlgUpdateUser.java` ➡️ Tambah di urutan array `kolom` & `namaMenu` (sesuai posisi kolom database).
4. `akses.java` ➡️ Deklarasi bool, `setAksesAdmin` (true), `setAkses` (rs2.getBoolean), `setAkses` (false), dan `getter`.
5. `FrmUtama.java` ➡️ Import, Action Event Handler, Deklarasi Button, `initKhanza()` → `initKhanza2()` → `initKhanza3()` (ikuti aturan batas bytecode di `AGENTS.md`), dan `isTampil[Kategori]()`.
6. **Dialog Pelayanan (`DlgRawatInap`, `DlgRawatJalan`, `DlgKamarInap`, `DlgKasirRalan`, `DlgIGD`, `DlgReg`)**:
   - Tumpuk inisialisasi menu ke dalam **1 kesatuan method init sekunder** (seperti `initRawatInap()`, `initRawatJalan()`, `initIGD()`, `initKamarInap()`, `initKasirRalan()`, `initRegistrasi()`, atau `initComponents2()`).
   - Jangan buat method init terpisah per item agar file rapi dan terhindar dari bytecode 64 KB limit.
   - Panggil event handler dan tambahkan pengecekan visibilitas hak akses yang sesuai.
   - **Khusus `DlgRawatJalan` dan `DlgRawatInap`**: **WAJIB menambahkan tinggi FormMenu** saat tombol menu bertambah:
     1. Tambahkan tinggi per item (`tinggi += 24`) saat menu aktif (melalui `if (akses.get...()) tinggi = tinggi + 24;` di `isCek()` pada DlgRawatJalan, atau via `updateVisibility(...)` pada DlgRawatInap).
     2. Jika menu di bagian bawah mentok / terpotong saat di-scroll, naikkan base height di `FormMenu.setPreferredSize(new Dimension(..., (tinggi + BASE_HEIGHT)))` (misal dari `tinggi + 650` jadi `tinggi + 850` atau lebih) serta cek hardcoded height di `initComponents()` agar tidak mentok.
