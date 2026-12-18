---
name: jrxml-surat-formatting
description: >-
  Panduan dan aturan konvensi format pelaporan JRXML (JasperReports) untuk surat dan dokumen medis,
  khususnya format kapitalisasi nama RS (Title Case / Kapital Huruf Depan kata) dan format tanggal
  lokal Indonesia (contoh: 08 Januari 2026). Gunakan skill ini setiap kali membuat atau memodifikasi file .jrxml.
---

# Konvensi Formatting JRXML Surat & Dokumen RS

Skill ini menetapkan standardisasi saat membuat atau memodifikasi template JasperReports (`.jrxml`) di sistem SIMKES Khanza / RS Aisyiyah.

---

## 1. Aturan Format Nama RS (Title Case / Huruf Kapital Tiap Kata)

Ketika menampilkan nama Rumah Sakit / RSIA di dalam teks surat/laporan, pastikan kata depannya menggunakan huruf kapital (Title Case), **BUKAN UPPERCASE SEMUA** dan **bukan lowercase**.

### Contoh Penggunaan Teks / Ekspresi:
- Standar penamaan:
  - Singkatan: **RS Aisyiyah** (bukan `RS AISYIYAH` atau `rs aisyiyah`).
  - Bentuk panjang: **Rumah Sakit Aisyiyah** (huruf **R** dan **S** wajib kapital: **R**umah **S**akit, bukan `rumah sakit` atau `RUMAH SAKIT`).
  - Berlaku untuk semua kata dalam nama RS: setiap awal kata harus berhuruf besar / Title Case.
- Jika nama RS statis dalam teks:
  ```xml
  <text><![CDATA[Tetap di RS Aisyiyah dengan persetujuan Pasien/Keluarga]]></text>
  <!-- atau jika menggunakan bentuk panjang: -->
  <text><![CDATA[Tetap di Rumah Sakit Aisyiyah dengan persetujuan Pasien/Keluarga]]></text>
  ```
- Jika menggunakan parameter `$P{namars}` dan ingin memastikan tampilan Title Case / huruf besar di awal kata secara dinamis di ekspresi JasperReports (Java):
  ```xml
  <textFieldExpression><![CDATA[
      $P{namars} == null ? "" :
      org.apache.commons.text.WordUtils.capitalizeFully($P{namars})
  ]]></textFieldExpression>
  ```
  *Catatan*: Jika library Apache Commons Text tidak tersedia dalam runtime JasperReports, alternatif aman menggunakan format teks string baku:
  ```xml
  <textFieldExpression><![CDATA["RS Aisyiyah"]]></textFieldExpression>
  ```
  atau jika nama RS sudah baku dari database / parameter, pastikan tidak menggunakan `.toUpperCase()` pada bagian isi surat (kecuali khusus kop surat resmi jika memang diharuskan).

---

## 2. Aturan Format Tanggal Indonesia (`08 Januari 2026`)

Setiap penulisan atau pemformatan tanggal pada file `.jrxml` wajib mengikuti konvensi tanggal Indonesia lengkap dengan 2 digit hari dan nama bulan berbahasa Indonesia:
- **Pola**: `dd MMMM yyyy`
- **Locale**: `new java.util.Locale("id", "ID")` atau `new java.util.Locale("id")`
- **Contoh Hasil**: `08 Januari 2026`

### Implementasi JasperReports:

1. **Untuk Field Tanggal (`java.util.Date` / `java.sql.Date`)**:
   ```xml
   <textFieldExpression><![CDATA[$F{tanggal} != null ? new java.text.SimpleDateFormat("dd MMMM yyyy", new java.util.Locale("id", "ID")).format($F{tanggal}) : "-"]]></textFieldExpression>
   ```

2. **Untuk Tanggal Saat Ini (`new Date()` / Tanggal Cetak)**:
   ```xml
   <textFieldExpression><![CDATA[new java.text.SimpleDateFormat("dd MMMM yyyy", new java.util.Locale("id", "ID")).format(new java.util.Date())]]></textFieldExpression>
   ```

3. **Format Tanggal beserta Tempat / Kota**:
   ```xml
   <textFieldExpression><![CDATA[$P{kotars} + ", " + ($F{tanggal} != null ? new java.text.SimpleDateFormat("dd MMMM yyyy", new java.util.Locale("id", "ID")).format($F{tanggal}) : "...........................")]]></textFieldExpression>
   ```

4. **Format Tanggal dengan Jam / Waktu (WIB)**:
   ```xml
   <textFieldExpression><![CDATA[$P{kotars} + ", tgl " + ($F{tanggal} != null ? new java.text.SimpleDateFormat("dd MMMM yyyy", new java.util.Locale("id", "ID")).format($F{tanggal}) : "...........................") + " pukul " + ($F{tanggal} != null ? new java.text.SimpleDateFormat("HH:mm").format($F{tanggal}) : "..........") + " WIB"]]></textFieldExpression>
   ```

---

## 3. Checklist Sebelum Menyimpan File JRXML

- [ ] Pastikan tidak ada hardcoded nama RS yang semuanya uppercase seperti `RS AISYIYAH` di dalam isi/body surat (gunakan `RS Aisyiyah` atau Title Case).
- [ ] Pastikan pemformatan tanggal menyertakan `new java.util.Locale("id", "ID")` agar nama bulan muncul dalam bahasa Indonesia (misalnya `Januari`, `Maret`, `Agustus`, `Desember`), bukan bahasa Inggris.
- [ ] Format hari menggunakan `dd` (2 digit, misal `08`) agar seragam.
