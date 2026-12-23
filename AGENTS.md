# Aturan Repositori

## Batas Bytecode `initKhanza()` di `src/simrskhanza/frmUtama.java`

JVM membatasi ukuran bytecode maksimal **65.535 byte** per method (`error: code too large`). Saat menambahkan atau memindahkan inisialisasi tombol menu (`widget.ButtonBig`) di `src/simrskhanza/frmUtama.java`, wajib ikuti aturan berikut:

1. **Gunakan batas aman sebelum penuh (60.000 byte)** — jangan memaksa menambah tombol ke method `initKhanza*` yang sudah mendekati atau melewati 60.000 byte (batas keras JVM: 65.535 byte).
2. **Alur overflow berurutan**:
   - Tambahkan ke `initKhanza()` hanya jika masih di bawah batas aman.
   - Jika `initKhanza()` sudah penuh/melebihi batas aman → masukkan ke `initKhanza2()`.
   - Jika `initKhanza2()` sudah penuh/melebihi batas aman → buat dan gunakan `initKhanza3()`.
   - Jika `initKhanza3()` sudah penuh/melebihi batas aman → buat dan gunakan `initKhanza4()`, dan seterusnya (`initKhanza<N>()`).
3. **Pemanggilan berurutan di konstruktor**: Setiap membuat method `initKhanza<N>()` baru, wajib langsung panggil setelah pemanggilan sebelumnya di konstruktor `frmUtama` (contoh: `initKhanza();` → `initKhanza2();` → `initKhanza3();`).
4. **Jangan pecah per tombol**: Jangan membuat method init terpisah untuk satu tombol saja (misal `initMenuX()`); selalu tumpuk ke dalam `initKhanza<N>()` aktif yang masih muat.
5. **Kondisi saat ini** (per 22 Des 2026):
   - `initKhanza()` ≈ 65.456 byte (**penuh** — jangan tambah tombol baru di sini).
   - `initKhanza2()` ≈ 9.881 byte (**aktif** — gunakan ini sampai mendekati batas aman 60.000 byte, lalu lanjut ke `initKhanza3()`).
6. **Verifikasi ukuran bytecode (saat ragu)**: Cek dengan `javap -c -p build\classes\simrskhanza\frmUtama.class` dan pastikan kompilasi lolos (`ant -Djavac.includes=simrskhanza/frmUtama.java compile-single`).
