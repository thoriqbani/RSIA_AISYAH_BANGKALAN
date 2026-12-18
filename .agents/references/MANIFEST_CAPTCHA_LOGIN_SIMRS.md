# MANIFEST TEKNIS: FITUR KODE KEAMANAN CAPTCHA PADA POPUP LOGIN SIMRS KHANZA
**RSIA ESTO EBHU SUMENEP**

- **Modul**: Form Login Utama SIMRS Khanza (`DlgLogin` / `frmUtama`)
- **Target File**:
  1. `src/simrskhanza/frmUtama.java`
  2. `src/simrskhanza/frmUtama.form`
  3. `src/fungsi/AuditDigitalEngine.java`
- **File Binary**:
  1. `dist/SIMRSKhanza.jar`
  2. `dist/KHANZAthoriq2.jar`
- **Tanggal Rilis**: 13 Oktober 2026
- **Status**: **BUILD SUCCESSFUL** (Terverifikasi & Siap Deploy Produksi)

---

## 1. Deskripsi Fitur & Latar Belakang
Untuk memperkuat keamanan akses ke dalam SIMRS Khanza dan mencegah upaya serangan otomatisasi (seperti bot login, dictionary attack, dan skrip injeksi kredensial), diterapkan fitur Kode Keamanan Captcha dinamis pada form popup login utama (`DlgLogin`).

### Desain & Estetika Antarmuka:
1. Ukuran popup login (`DlgLogin`) diperluas tingginya dari 180 px menjadi 215 px, sehingga panel form login di sisi kiri dan panel *7 Budi Utama RS Esto Ebhu* di sisi kanan tetap simetris, serasi, dan nyaman dipandang.
2. Badge kode Captcha (`lblCaptcha`) memiliki latar kontras lembut (`#E6F0FA`) dengan border biru lembut (`#A0BEDC`) dan font tebal (`#0050A0`) yang mudah dibaca oleh mata staf medis.
3. Tombol reload/refresh icon instan (`BtnRefreshCaptcha`) memungkinkan pengguna mengganti kode captcha secara langsung kapan pun diperlukan.
4. Input teks Captcha (`edCaptcha`) dibatasi maksimal 5 karakter sesuai panjang kode.

---

## 2. Cara Kerja & Mekanisme Teknis

### 1. Generator Kode Acak Anti-Ambigu (`generateCaptcha()`):
- Sistem membangkitkan 5 karakter alfanumerik acak dari kumpulan karakter terpilih:
  `"23456789ABCDEFGHJKLMNPQRSTUVWXYZ"`.
- Karakter ambigu sengaja dihilangkan:
  - Angka `'0'` dan huruf kapital `'O'` (menghindari salah ketik nol vs huruf O).
  - Angka `'1'` dan huruf kapital `'I'` (menghindari salah ketik angka 1 vs huruf I).
- Validasi bersifat case-insensitive (huruf besar maupun kecil tetap dianggap valid).

### 2. Alur Validasi Input:
- Urutan validasi pada tombol Log-in (`BtnLogin`):
  1. Pengecekan field ID User kosong.
  2. Pengecekan field Password kosong.
  3. Pengecekan field Kode Captcha kosong.
  4. Verifikasi kecocokan teks Captcha dengan kode aktif:
     - Jika salah: Sistem mencatat sebagai kegagalan percobaan, menampilkan pesan peringatan kesalahan, kode captcha otomatis di-refresh baru, dan fokus kursor diarahkan kembali ke `edCaptcha`.
     - Jika benar: Sistem melanjutkan ke proses otentikasi username & password di DB.

### 3. Navigasi Cepat Keyboard (UX Friendly):
- Tekan **Enter** pada `edAdmin` $\rightarrow$ kursor pindah ke `edPwd`.
- Tekan **Enter** pada `edPwd` $\rightarrow$ kursor pindah ke `edCaptcha`.
- Tekan **Enter** pada `edCaptcha` $\rightarrow$ mengeksekusi proses Login (`BtnLogin`).

### 4. Integrasi dengan Sistem Penguncian (Lock Out) & Audit Digital:
- Kesalahan input Captcha terintegrasi dengan counter kesalahan login (`MAKS_GAGAL_LOGIN = 3`).
- Saat status Lock Out aktif, field `edCaptcha` dan tombol refresh ikut dinonaktifkan (*disabled*) demi mencegah bypass.
- Saat masa Lock Out berakhir (*Auto Unlock*), form terbuka kembali dan kode Captcha otomatis diperbarui dengan kombinasi baru.
- Kegagalan berulang tercatat ke sistem Audit Digital RS (`AuditDigitalEngine.checkLoginFailed`).
