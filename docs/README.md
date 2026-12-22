# Dokumentasi Integrasi & Bridging — SIMRS Khanza RSIA Aisyah Bangkalan

Dokumentasi ini merangkum konfigurasi, tabel mapping, alur pengiriman otomatis (*background service*), modul pengiriman manual, serta *troubleshooting* untuk seluruh integrasi eksternal yang tersedia pada repositori `RSIA_AISYAH_BANGKALAN`.

## Daftar Isi

1. [SATUSEHAT (Kemenkes FHIR R4)](./01-satusehat.md) — Autentikasi OAuth2, tabel & form mapping, urutan sinkronisasi `KhanzaHMSServiceSatuSehat`, daftar modul kirim manual, fitur khusus RSIA (ANC/INC/PNC, Neonatus, SHK, Akta Kelahiran), TTE/KYC/SSRME, dan SQL patch.
2. [Ekosistem BPJS Kesehatan](./02-bpjs.md) — VClaim/SEP, Mobile JKN & Antrean Online, Aplicare, Apotek BPJS, ICare, SmartKlaim FHIR, dan PCare.
3. [Integrasi Lainnya](./03-integrasi-lainnya.md) — Kemenkes (SIRS/SIRANAP, SPDGT, SISRUTE, SITT/TB, Corona), INACBG/E-Klaim, Radiologi/DICOM (Orthanc, CareStream) & LIS Laboratorium, Mandiri Inhealth, DUKCAPIL, E-Sign/TTE, Perbankan, serta Duta Parking.

## Peta Service Background

Seluruh layanan otomatis berada di root repositori sebagai proyek Java terpisah:

| Service | Fungsi Utama |
| --- | --- |
| `KhanzaHMSServiceSatuSehat` | Sinkronisasi otomatis resource FHIR R4 ke SATUSEHAT (Encounter, Klinis, EpisodeOfCare, Penunjang, Farmasi, Dokumen RME). |
| `KhanzaHMSServiceMobileJKN` | Sinkronisasi antrean & *task ID* Mobile JKN (FKTL / RS). |
| `KhanzaHMSServiceMobileJKNERM` | Varian Mobile JKN dengan integrasi ERM. |
| `KhanzaHMSServiceMobileJKNFKTP` | Sinkronisasi antrean Mobile JKN untuk FKTP. |
| `KhanzaHMSServiceAplicare` | Pembaruan otomatis ketersediaan tempat tidur ke BPJS Aplicare. |
| `KhanzaHMSServicePCare` | Sinkronisasi layanan BPJS PCare (FKTP). |
| `KhanzaHMSServiceSIRSYankes` | Pembaruan data RS/kamar ke SIRS Yankes (SIRANAP Kemenkes). |
| `KhanzaHMSServiceSPDGT` | Integrasi SPGDT Kemenkes. |
| `KhanzaHMSServiceMandiri` | Layanan integrasi pembayaran/SFTP Bank Mandiri. |

## API Web (PHP) di Root Repositori

| Folder | Fungsi |
| --- | --- |
| `api-bpjsfktl/` | Endpoint web service lokal untuk Mobile JKN / Antrean Online RS (FKTL). |
| `api-bpjsfktp/` | Endpoint web service lokal untuk Mobile JKN FKTP. |
| `api-bridgingradiologi/` | Endpoint bridging hasil radiologi. |

## Konfigurasi Terpusat

Seluruh kredensial, URL endpoint, dan parameter integrasi disimpan pada `setting/database.xml` (dibaca oleh `fungsi.koneksiDB`).

> [!IMPORTANT]
> **Keamanan:** Jangan pernah menuliskan nilai asli `CLIENTIDSATUSEHAT`, `SECRETKEYSATUSEHAT`, `CONSID*`, `SECRETKEY*`, `USERKEY*`, password database, atau kredensial SFTP ke dalam dokumentasi maupun *commit* publik. Selalu referensikan hanya **nama key** XML-nya.

## Alur Kerja Umum Sebelum Pengiriman Data

1. **Pastikan konfigurasi di `setting/database.xml`** lengkap dan URL mengarah ke environment yang benar (*sandbox/staging* atau *production*).
2. **Lengkapi master referensi** (NIK pasien, NIK dokter/praktisi, kode poli, kode kamar, kode obat/alkes, kode lab/radiologi).
3. **Lakukan mapping** dari master internal SIMRS Khanza ke kode standar eksternal (misal: SATUSEHAT IHS/KFA/LOINC/SNOMED/KPTL, kode poli/DPJP BPJS, kode DPHO Apotek BPJS).
4. **Uji kirim manual** melalui form di SIMRS (menu Bridging) untuk memastikan tidak ada error validasi.
5. **Jalankan *background service*** untuk pengiriman terjadwal/otomatis dan pantau log secara berkala.
