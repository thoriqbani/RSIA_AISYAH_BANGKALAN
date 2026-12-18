---
name: bpjs-webapps-no-library
description: >-
  Panduan dan aturan ketat pengembangan webapps serta antarmuka website di SIMKES Khanza / RS Aisyiyah
  tanpa menggunakan library atau framework pihak ketiga (No External Libraries / No CDN / Pure Vanilla HTML, CSS, JS, PHP),
  sesuai instruksi dan kepatuhan regulasi BPJS Kesehatan serta keandalan intranet rumah sakit.
  Gunakan skill ini setiap kali membuat, memodifikasi, atau merefaktor file webapps (*.php, *.html, *.js, *.css).
---

# Panduan Pengembangan Webapps Tanpa Library (Kepatuhan BPJS & SIMRS Khanza)

Skill ini menetapkan standardisasi pemrograman web di lingkungan SIMKES Khanza RS Aisyiyah.
Sesuai regulasi kepatuhan BPJS Kesehatan dan arsitektur intranet rumah sakit yang tertutup/offline, **seluruh kode webapps dilarang keras menggunakan library, framework, maupun CDN pihak ketiga**.

---

## 1. Prinsip Utama & Alasan Regulasi

1. **Kepatuhan BPJS Kesehatan & Privasi Data Medis**:
   - Data medis pasien tidak boleh berinteraksi dengan atau memuat skrip dari pihak ketiga yang berpotensi melacak, menyusupkan script (supply-chain attack), atau membocorkan informasi kesehatan pasien.
2. **Lingkungan Intranet / Offline-Ready**:
   - Komputer poli, bangsal, atau tablet rekam medis sering beroperasi di jaringan lokal tertutup tanpa akses internet langsung. Memuat file dari CDN (Google Fonts, cdnjs, jsdelivr, dll.) akan menyebabkan *timeout*, tampilan berantakan, atau kegagalan fungsi.
3. **Performa & Kemudahan Perawatan**:
   - Kode native (Vanilla) ringan, cepat dieksekusi oleh browser lawas maupun baru, serta tidak memiliki risiko *breaking changes* akibat pembaruan dependensi pihak ketiga.

---

## 2. Larangan Mutlak (Strict Prohibitions)

| Komponen | Yang DILARANG | Solusi Wajib (Pure Vanilla) |
| :--- | :--- | :--- |
| **CSS Framework** | Bootstrap, Tailwind CSS, Bulma, Foundation, Semantic UI | Vanilla CSS (Internal `<style>` atau file `.css` lokal) |
| **JS Framework/Lib** | jQuery, React, Vue, Angular, Alpine, Axios | Native ES5/ES6, `fetch()`, `XMLHttpRequest` |
| **Webcam / Kamera** | WebcamJS, WebCam-Easy | Native `navigator.mediaDevices.getUserMedia` + HTML5 `<video>` & `<canvas>` |
| **Tanda Tangan Digital**| SignaturePad, jSignature | Native HTML5 `<canvas>` (Pointer/Mouse/Touch Events) |
| **Dialog / Notifikasi** | SweetAlert, SweetAlert2, Toastr, Bootstrap Modal | Native HTML/CSS Modal Dialog, Custom Toast, `alert()`, `confirm()` |
| **Ikon** | FontAwesome CDN, Bootstrap Icons CDN, Material Icons CDN | Inline SVG murni, gambar lokal, atau karakter Unicode |
| **Font Eksternal** | Google Fonts (`fonts.googleapis.com`), Adobe Fonts | System font stack native OS |
| **Pustaka Grafik** | Chart.js, Highcharts, ApexCharts | Native HTML5 Canvas / SVG bar chart buatan tangan |
| **Paket Dependency** | `npm install ...`, `composer require ...` | PHP Native & helper bawaan SIMKES Khanza |

---

## 3. Implementasi Pola Kode Native (Vanilla Snippets)

### A. Akses Kamera & Tangkap Foto (Pengganti WebcamJS)
Gunakan API native `navigator.mediaDevices.getUserMedia`:

```javascript
let videoStream = null;

async function startCamera(videoElementId) {
    const video = document.getElementById(videoElementId);
    try {
        videoStream = await navigator.mediaDevices.getUserMedia({
            video: {
                width: { ideal: 1280 },
                height: { ideal: 720 },
                facingMode: "user"
            },
            audio: false
        });
        video.srcObject = videoStream;
        await video.play();
    } catch (err) {
        console.error("Gagal membuka kamera:", err);
        alert("Tidak dapat mengakses kamera. Pastikan izin kamera aktif!");
    }
}

function takeSnapshot(videoElementId, hiddenInputId, previewImgId) {
    const video = document.getElementById(videoElementId);
    if (!video || !video.videoWidth) return null;

    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    const ctx = canvas.getContext('2d');
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);

    // Kualitas JPEG 85-90% optimal untuk SIMRS
    const dataUri = canvas.toDataURL('image/jpeg', 0.85);

    if (hiddenInputId) document.getElementById(hiddenInputId).value = dataUri;
    if (previewImgId) document.getElementById(previewImgId).src = dataUri;

    return dataUri;
}

function stopCamera() {
    if (videoStream) {
        videoStream.getTracks().forEach(track => track.stop());
        videoStream = null;
    }
}
```

---

### B. Tanda Tangan Digital Native (Pengganti SignaturePad)
Mendukung mouse, stylus, dan touch screen menggunakan Pointer Events:

```html
<canvas id="signatureCanvas" width="500" height="220" style="border:1px solid #ccc; background:#fff; touch-action:none; border-radius:6px; cursor:crosshair;"></canvas>
<div style="margin-top:6px;">
    <button type="button" onclick="clearSignature('signatureCanvas', 'inputTtd')">Hapus Tanda Tangan</button>
</div>
<input type="hidden" id="inputTtd" name="tanda_tangan" value="">

<script>
function initSignaturePad(canvasId, inputHiddenId) {
    const canvas = document.getElementById(canvasId);
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    let drawing = false;

    ctx.lineWidth = 2.5;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = '#000000';

    function getPos(e) {
        const rect = canvas.getBoundingClientRect();
        return {
            x: e.clientX - rect.left,
            y: e.clientY - rect.top
        };
    }

    canvas.addEventListener('pointerdown', (e) => {
        drawing = true;
        const pos = getPos(e);
        ctx.beginPath();
        ctx.moveTo(pos.x, pos.y);
    });

    canvas.addEventListener('pointermove', (e) => {
        if (!drawing) return;
        const pos = getPos(e);
        ctx.lineTo(pos.x, pos.y);
        ctx.stroke();
    });

    const stopDrawing = () => {
        if (drawing) {
            drawing = false;
            if (inputHiddenId) {
                document.getElementById(inputHiddenId).value = canvas.toDataURL('image/png');
            }
        }
    };

    canvas.addEventListener('pointerup', stopDrawing);
    canvas.addEventListener('pointerleave', stopDrawing);
    canvas.addEventListener('pointercancel', stopDrawing);
}

function clearSignature(canvasId, inputHiddenId) {
    const canvas = document.getElementById(canvasId);
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    if (inputHiddenId) {
        document.getElementById(inputHiddenId).value = "";
    }
}
</script>
```

---

### C. Komunikasi Data / AJAX (Pengganti Axios / jQuery.ajax)
Gunakan native `fetch` dengan `FormData` atau format JSON:

```javascript
// Mengirim data via POST native
async function simpanDataForm(urlTarget, formDataObj) {
    try {
        const response = await fetch(urlTarget, {
            method: 'POST',
            body: formDataObj
        });

        if (!response.ok) {
            throw new Error('Terjadi kesalahan server: ' + response.status);
        }

        const result = await response.json(); // atau response.text()
        return result;
    } catch (err) {
        console.error('Gagal simpan:', err);
        throw err;
    }
}
```

---

### D. Modal Dialog Native (Pengganti Bootstrap Modal / SweetAlert)
Gunakan HTML/CSS overlay murni:

```html
<!-- Struktur Modal -->
<div id="customModal" style="display:none; position:fixed; top:0; left:0; width:100%; height:100%; background:rgba(0,0,0,0.5); z-index:9999; align-items:center; justify-content:center;">
    <div style="background:#fff; border-radius:8px; padding:20px; max-width:500px; width:90%; box-shadow:0 10px 25px rgba(0,0,0,0.3);">
        <h3 id="modalTitle" style="margin-top:0;">Pemberitahuan</h3>
        <p id="modalMessage">Pesan informasi di sini...</p>
        <div style="text-align:right; margin-top:20px;">
            <button type="button" onclick="closeModal()" style="padding:8px 16px; border:none; background:#007bff; color:#fff; border-radius:4px; cursor:pointer;">Tutup</button>
        </div>
    </div>
</div>

<script>
function showModal(title, message) {
    document.getElementById('modalTitle').innerText = title;
    document.getElementById('modalMessage').innerText = message;
    const modal = document.getElementById('customModal');
    modal.style.display = 'flex';
}

function closeModal() {
    const modal = document.getElementById('customModal');
    modal.style.display = 'none';
}
</script>
```

---

### E. Tipografi & System Font Stack (Pengganti Google Fonts)
Gunakan font lokal bawaan sistem operasi agar cepat dan tidak memerlukan koneksi internet:

```css
body {
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    color: #212529;
    background-color: #f8f9fa;
    margin: 0;
    padding: 0;
}
```

---

### F. Ikon Native Inline SVG (Pengganti FontAwesome)
Sertakan ikon sebagai SVG inline:

```html
<!-- Ikon Kamera -->
<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align:middle;">
    <path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"></path>
    <circle cx="12" cy="13" r="4"></circle>
</svg>

<!-- Ikon Ceklis (Sukses) -->
<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align:middle;">
    <polyline points="20 6 9 17 4 12"></polyline>
</svg>
```

---

## 4. Checklist Kepatuhan Sebelum Menyimpan Kode Web

- [ ] **Bebas CDN**: Tidak ada URL eksternal yang dipanggil via `<script src="https://...">` atau `<link href="https://...">`.
- [ ] **Bebas Library Luar**: Tidak ada pemanggilan jQuery (`$`), Axios, Bootstrap CSS/JS, WebcamJS, atau SignaturePad.
- [ ] **Offline 100%**: Halaman dapat dimuat dan semua fitur interaktif (kamera, tanda tangan, modal, validasi) berfungsi normal tanpa koneksi internet.
- [ ] **Aman dari Injeksi**: Input PHP disaring dengan `validTeks()`, `bukaquery2()`, atau `htmlspecialchars()`.
- [ ] **Sesuai Standar SIMRS Khanza**: Memanfaatkan file konfigurasi lokal `conf/conf.php`.
