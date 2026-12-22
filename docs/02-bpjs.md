# Dokumentasi Ekosistem BPJS Kesehatan

Integrasi BPJS Kesehatan di SIMRS Khanza RSIA Aisyah Bangkalan mencakup beberapa layanan terpisah yang masing-masing memiliki kredensial (`Cons-ID`, `Secret Key`, `User Key`, dan `URL`) di `setting/database.xml`.

---

## 1. Mekanisme Autentikasi & Dekripsi Umum

Mayoritas API BPJS (VClaim, Aplicare, Apotek BPJS, Mobile JKN, ICare, SmartKlaim) menggunakan pola autentikasi yang sama (contoh implementasi: `src/bridging/ApiBPJS.java`):

- **HTTP Headers**:
  - `X-Cons-ID`: `CONSIDAPI*`
  - `X-Timestamp`: Unix timestamp UTC (`utc`)
  - `X-Signature`: HMAC-SHA256 dari `consId + "&" + timestamp` dengan kunci `SECRETKEYAPI*` (Base64)
  - `user_key`: `USERKEYAPI*`
- **Dekripsi Response**:
  - Payload `response` terenkripsi didekripsi menggunakan `ApiBPJSEnc.decrypt(...)` (AES dengan key turunan `ApiBPJSAesKeySpec`) lalu didekompresi menggunakan `ApiBPJSLZString._decompress(...)`.

---

## 2. Modul & Konfigurasi per Layanan BPJS

### 2.1 VClaim / SEP (Rujukan, Kontrol, SPRI, Klaim)

- **Class API**: `src/bridging/ApiBPJS.java`
- **Key `setting/database.xml`**: `URLAPIBPJS`, `CONSIDAPIBPJS`, `SECRETKEYAPIBPJS`, `USERKEYAPIBPJS`, `DIAGNOSARUJUKANMASUKAPIBPJS`, `JADIKANBOOKINGSURATKONTROLAPIBPJS`

**Form & Tabel Mapping:**

| Form UI (`src/bridging/`) | Tabel Database | Keterangan |
| --- | --- | --- |
| `BPJSMapingPoli` | `maping_poli_bpjs` | Mapping kode poli SIMRS ↔ kode poli BPJS. |
| `BPJSMapingDokterDPJP` | `maping_dokter_dpjpvclaim` | Mapping kode dokter SIMRS ↔ kode DPJP VClaim. |

**Form Operasional & Referensi Utama:**
- **Peserta & NIK**: `BPJSPeserta`, `BPJSNik`, `BPJSCekKartu`, `BPJSCekNIK`, `BPJSCekNIK2`, `BPJSDataFingerPrintPasien`
- **SEP & Rujukan**: `BPJSDataSEP`, `BPJSCekDetailSEP`, `BPJSCekDetailSEP2`, `BPJSCekDataSEPInternal`, `BPJSRujukanKeluar`, `BPJSRujukanKhusus`, `BPJSCekNoRujukanPCare`, `BPJSCekNoRujukanRS`, `BPJSCekRiwayatRujukanPCare`, `BPJSCekRiwayatRujukanRS`, `BPJSCekTanggalRujukan`
- **Surat Kontrol & SPRI**: `BPJSSuratKontrol`, `BPJSSPRI`, `BPJSCekSKDP`
- **PRB & Jasa Raharja**: `BPJSProgramPRB`, `BPJSPotensiPRB`, `BPJSCekKlaimJasaRaharja`, `BPJSCekSuplesiJasaRaharja`, `BPJSCekDataIndukKecelakaan`
- **Monitoring & Histori**: `BPJSMonitoringKlaim`, `BPJSHistoriPelayanan`, `BPJSCekHistoriPelayanan`
- **Referensi HFIS & Master**: `BPJSCekReferensiPoli`, `BPJSCekReferensiDokter`, `BPJSCekReferensiDokterDPJP`, `BPJSCekReferensiPoliHFIS`, `BPJSCekReferensiDokterHFIS`, `BPJSCekReferensiJadwalHFIS`, `BPJSCekReferensiFaskes`, `BPJSCekReferensiPenyakit`, `BPJSCekReferensiProsedur`, `BPJSCekReferensiKelasRawat`, `BPJSCekReferensiRuangRawat`, `BPJSCekReferensiCaraKeluar`, `BPJSCekReferensiPascaPulang`, wilayah (`Propinsi`, `Kabupaten`, `Kecamatan`), dan PRB (`DiagnosaPRB`, `ObatPRB`).

---

### 2.2 Mobile JKN & Antrean Online (FKTL / RS)

- **Class API**: `src/bridging/ApiMobileJKN.java`
- **Service Background**:
  - `KhanzaHMSServiceMobileJKN`
  - `KhanzaHMSServiceMobileJKNERM` (varian dengan integrasi ERM)
- **Web Service Lokal (PHP)**: `api-bpjsfktl/` (`index.php`, `conf.php`, `.htaccess`)
- **Key `setting/database.xml`**: `URLAPIMOBILEJKN`, `CONSIDAPIMOBILEJKN`, `SECRETKEYAPIMOBILEJKN`, `USERKEYAPIMOBILEJKN`, `ADDANTRIANAPIMOBILEJKN`
- **Form UI**: `BPJSTaskIDMobileJKN`, `BPJSAntreanPerTanggal`, `BPJSCekKodeBooking`, `MobileJKNReferensiPendaftaran`, `MobileJKNPembatalanPendaftaran`

> [!TIP]
> Pastikan `BPJSMapingPoli`, `BPJSMapingDokterDPJP`, dan jadwal dokter HFIS sinkron sebelum mengaktifkan pengiriman *Task ID* Mobile JKN agar kode booking dan estimasi dilayani valid.

---

### 2.3 Aplicare (Ketersediaan Tempat Tidur)

- **Class API**: `src/bridging/ApiBPJSAplicare.java`
- **Service Background**: `KhanzaHMSServiceAplicare`
- **Key `setting/database.xml`**: `URLAPIAPLICARE`, `CONSIDAPIAPLICARE`, `SECRETKEYAPIAPLICARE`, `USERKEYAPIAPLICARE`
- **Form UI**: `AplicareCekReferensiKamar`, `AplicareKetersediaanKamar`

---

### 2.4 Apotek BPJS

- **Class API**: `src/bridging/ApiApotekBPJS.java`
- **Key `setting/database.xml`**: `URLAPIAPOTEKBPJS`, `CONSIDAPIAPOTEKBPJS`, `SECRETKEYAPIAPOTEKBPJS`, `USERKEYAPIAPOTEKBPJS`, `KODEPPKAPOTEKBPJS`, `JADIKANPIUTANGAPOTEKBPJS`
- **Mapping**:
  - `ApotekBPJSMapingObat` → tabel `maping_obat_apotek_bpjs`
- **Form Operasional & Referensi**:
  - Referensi: `ApotekBPJSCekReferensiDPHO`, `ApotekBPJSCekReferensiObat`, `ApotekBPJSCekReferensiPoli`, `ApotekBPJSCekReferensiFaskes`, `ApotekBPJSCekReferensiSpesialistik`, `ApotekBPJSCekReferensiSettingPPK`
  - Pelayanan & Resep: `ApotekBPJSInputResepObat`, `ApotekBPJSResepObat`, `ApotekBPJSDaftarResepObat`, `ApotekBPJSDaftarPelayananObat`, `ApotekBPJSKunjunganSEP`, `ApotekBPJSRiwayatPelayananObat`, `ApotekBPJSPermintaanIterResep`, `ApotekBPJSDaftarPermintaanResepIterasi`, `ApotekBPJSRekapPesertaPRB`, `ApotekBPJSMonitoringKlaim`

---

### 2.5 ICare BPJS

- **Class API**: `src/bridging/ApiICareBPJS.java`
- **Key `setting/database.xml`**: `URLAPIICARE`, `CONSIDAPIICARE`, `SECRETKEYAPIICARE`, `USERKEYAPIICARE`
- **Form UI**: `ICareRiwayatPerawatan`, `ICareRiwayatPerawatanFKTP`

---

### 2.6 SmartKlaim BPJS (FHIR)

- **Class API**: `src/bridging/ApiBPJSSmartClaim.java`
- **Key `setting/database.xml`**: `URLAPISMARTCLAIM`, `CONSIDAPISMARTCLAIM`, `SECRETKEYAPISMARTCLAIM`, `USERKEYAPISMARTCLAIM`
- **Form & Tabel Mapping**:
  - `SmartKlaimBPJSMappingPenyakit` → tabel `mapping_penyakit_smart_klaim_bpjs`
  - `SmartKlaimBPJSMappingProsedur` → tabel `mapping_prosedur_smart_klaim_bpjs`
- **Form Pengiriman**: `SmartKlaimBPJSKirimFHIR`
- **Keterkaitan SATUSEHAT**: `SatuSehatKlaimBPJSEKE`

---

### 2.7 PCare & Mobile JKN FKTP *(Opsional / Jika Digunakan untuk FKTP)*

- **Class API**: `src/bridging/ApiPcare.java`, `src/bridging/ApiMobileJKNFKTP.java`
- **Service Background**: `KhanzaHMSServicePCare`, `KhanzaHMSServiceMobileJKNFKTP`
- **Web Service Lokal (PHP)**: `api-bpjsfktp/`
- **Key `setting/database.xml`**: `URLAPIPCARE`, `CONSIDAPIPCARE`, `SECRETKEYAPIPCARE`, `USERKEYAPIPCARE`, `USERPCARE`, `PASSPCARE`, `DIVREGPCARE`, `KACABPCARE`, serta `URLMOBILEJKNFKTP`, `CONSIDMOBILEJKNFKTP`, `SECRETKEYMOBILEJKNFKTP`, `USERKEYMOBILEJKNFKTP`, `USERMOBILEJKNFKTP`, `PASSMOBILEJKNFKTP`, `ADDANTRIANAPIMOBILEJKNFKTP`.
- **Tabel & Form Mapping PCare**:
  - `PCareMapingPoli` → `maping_poliklinik_pcare`
  - `PCareMapingDokter` → `maping_dokter_pcare`
  - `PCareMapingObat` → `maping_obat_pcare`
  - `PCareMapingTindakanRalan` → `maping_tindakan_pcare`
  - `PCareMapingTindakanRanap` → `maping_tindakan_ranap_pcare`

---

## 3. Troubleshooting Cepat BPJS

| Gejala | Penyebab Umum | Solusi |
| --- | --- | --- |
| Error signature / `401` | Selisih jam server (`X-Timestamp`) atau salah `SECRETKEY*`/`USERKEY*` | Sinkronkan jam NTP server & cek ulang key di `setting/database.xml`. |
| Gagal dekripsi response | Format respons tidak terenkripsi atau `Cons-ID`/`Secret` tidak cocok | Cek `metaData.code` & `metaData.message` serta pastikan environment URL sesuai. |
| SEP / Surat Kontrol gagal | Poli atau DPJP belum ter-mapping | Lengkapi `BPJSMapingPoli` dan `BPJSMapingDokterDPJP`. |
| Task ID Mobile JKN ditolak | Urutan waktu *task* tidak berurutan atau kode booking tidak terdaftar | Cek log pada `BPJSTaskIDMobileJKN` dan `BPJSAntreanPerTanggal`. |
| Obat Apotek BPJS gagal kirim | Obat belum dipetakan ke kode DPHO | Lengkapi `ApotekBPJSMapingObat` sesuai `ApotekBPJSCekReferensiDPHO`. |
