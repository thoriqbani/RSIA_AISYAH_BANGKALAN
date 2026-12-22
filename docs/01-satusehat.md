# Dokumentasi Bridging SATUSEHAT

Integrasi SATUSEHAT di RSIA Aisyah Bangkalan berbasis standar **HL7 FHIR R4** dan terdiri dari dua jalur:
- **Otomatis (*background service*)**: `KhanzaHMSServiceSatuSehat`
- **Manual / Operasional (UI SIMRS)**: form `SatuSehat*` di `src/bridging/`

---

## 1. Konfigurasi & Autentikasi

### Key pada `setting/database.xml`

| Key | Keterangan |
| --- | --- |
| `URLAUTHSATUSEHAT` | Base URL OAuth2 SATUSEHAT untuk mengambil *access token*. |
| `URLFHIRSATUSEHAT` | Base URL endpoint FHIR R4 SATUSEHAT. |
| `URLRMESATUSEHAT` | URL layanan RME SATUSEHAT. |
| `URLAPPLINKSATUSEHAT` | URL AppLink / KYC SATUSEHAT. |
| `CLIENTIDSATUSEHAT` | Client ID organisasi dari portal SATUSEHAT. |
| `SECRETKEYSATUSEHAT` | Client Secret organisasi. |
| `IDSATUSEHAT` | Organization ID utama faskes di SATUSEHAT. |
| `IDORGBPJSSATUSEHAT` | Organization ID terkait referensi BPJS (jika dipakai). |
| `PROPINSISATUSEHAT`, `KABUPATENSATUSEHAT`, `KECAMATANSATUSEHAT`, `KELURAHANSATUSEHAT`, `KODEPOSSATUSEHAT` | Kode wilayah administratif fasilitas. |

### Mekanisme Token (`src/bridging/ApiSatuSehat.java`)

- Metode: `POST {URLAUTHSATUSEHAT}/accesstoken?grant_type=client_credentials`
- Token di-*cache* secara *thread-safe* oleh `TokenSatuSehat()`.
- Header permintaan FHIR menggunakan `Authorization: Bearer <token>`.
- Mendukung `GET`, `POST`, `PUT`, dan `PATCH` ke `{URLFHIRSATUSEHAT}`.

---

## 2. Referensi & Master Mapping

Sebelum resource klinis bisa dikirim, data master internal SIMRS harus dipetakan ke kode standar SATUSEHAT.

### 2.1 Form Referensi (`src/bridging/`)

| Form | Fungsi |
| --- | --- |
| `SatuSehatReferensiPasien` | Cek/tarik IHS Number pasien berdasarkan NIK. |
| `SatuSehatReferensiPraktisi` | Cek/tarik IHS Number dokter/tenaga kesehatan berdasarkan NIK. |
| `SatuSehatReferensiKFA` | Pencarian kode obat & alkes KFA (*Kamus Farmasi dan Alat Kesehatan*). |
| `SatuSehatReferensiKPTL` | Pencarian kode tarif/tindakan KPTL. |
| `SatuSehatReferensiLOINC` | Pencarian kode pemeriksaan lab/radiologi/observasi LOINC. |
| `SatuSehatReferensiSnomed` | Pencarian kode klinis SNOMED CT. |
| `SatuSehatCariAllergy` | Pencarian referensi alergi. |
| `SatuSehatCariOrganisasi` | Pencarian struktur organisasi/departemen. |
| `SatuSehatCariKPTL` | Utilitas pencarian cepat KPTL. |

### 2.2 Tabel & Form Mapping

| Domain | Form UI (`src/bridging/`) | Tabel Database |
| --- | --- | --- |
| Organisasi / Departemen | `SatuSehatMapingOrganisasi` | `satu_sehat_mapping_departemen` |
| Lokasi — Poli Ralan | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ralan` |
| Lokasi — Kamar Ranap | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ranap` |
| Lokasi — Depo Farmasi | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_depo_farmasi` |
| Lokasi — Ruang Lab PK | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ruanglab` |
| Lokasi — Ruang Lab MB | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ruanglabmb` |
| Lokasi — Ruang Lab PA | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ruanglabpa` |
| Lokasi — Ruang OK | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ruangok` |
| Lokasi — Ruang Radiologi | `SatuSehatMapingLokasi` | `satu_sehat_mapping_lokasi_ruangrad` |
| Obat & Alkes (KFA) | `SatuSehatMapingObatAlkes` | `satu_sehat_mapping_obat` |
| Vaksin / Imunisasi | `SatuSehatMapingVaksin` | `satu_sehat_mapping_vaksin` |
| Laboratorium (LOINC) | `SatuSehatMapingLaborat` | `satu_sehat_mapping_lab` |
| Radiologi (LOINC) | `SatuSehatMapingRadiologi` | `satu_sehat_mapping_radiologi` |
| Diet Gizi | `SatuSehatMapingDiet` | `satu_sehat_mapping_diet` |
| Tindakan Medis | `SatuSehatMapingTindakan` | `satu_sehat_mapping_tindakan` |
| Episode of Care | `SatuSehatMapingEpisodeOfCare` | `satu_sehat_mapping_diagnosa_episode`, `satu_sehat_ref_episodeofcare_type` |
| Tarif Kamar (KPTL) | `SatuSehatMapingTarifKamarKPTL` | `satu_sehat_mapping_tarifkamar_kptl` |
| Tindakan Ralan (KPTL) | `SatuSehatMapingTindakanRalanKPTL` | `satu_sehat_mapping_tindakanralan_kptl` |
| Tindakan Ranap (KPTL) | `SatuSehatMapingTindakanRanapKPTL` | `satu_sehat_mapping_tindakanranap_kptl` |
| Tindakan Lab (KPTL) | `SatuSehatMapingTindakanLaboratKPTL` | `satu_sehat_mapping_tindakanlab_kptl` |
| Tindakan Radiologi (KPTL) | `SatuSehatMapingTindakanRadiologiKPTL` | `satu_sehat_mapping_tindakanradiologi_kptl` |
| Tindakan Operasi (KPTL) | `SatuSehatMapingTindakanOperasiKPTL` | `satu_sehat_mapping_tindakanoperasi_kptl` |

---

## 3. Urutan Pengiriman Otomatis (`KhanzaHMSServiceSatuSehat`)

Service ini diatur oleh `KhanzaHMSServiceSatuSehat/src/khanzahmsservicesatusehat/frmUtama.java` menggunakan timer (`javax.swing.Timer`) dan memanggil setiap modul sinkronisasi secara berurutan agar dependensi referensi FHIR terpenuhi:

```mermaid
flowchart LR
    A["1. MasterMedication"] --> B["2. Encounter"]
    B --> C["3. Klinis"]
    C --> D["4. EpisodeOfCare"]
    D --> E["5. Penunjang"]
    E --> F["6. Farmasi"]
    F --> G["7. DokumenRME"]
```

| Urutan | Class Service | Cakupan Resource & Keterangan |
| --- | --- | --- |
| 1 | `ServiceFarmasiSync.syncMasterMedication(true)` | Kirim/update master `Medication` dari `satu_sehat_mapping_obat` ke `satu_sehat_medication` (hanya yang belum punya `id_medication`). |
| 2 | `ServiceEncounterSync` | `Encounter` Ralan (`AMB`), IGD (`EMER`), Ranap (`IMP` via `kamar_inap` + `dpjp_ranap`), *serviceType* (Anak, Obgyn, Bedah, Jantung, default Penyakit Dalam), `location.extension` ServiceClass, auto-kirim `Condition` (O09→Z35), *guard* Rule 10457, `dischargeDisposition` Ranap, serta *auto-close* `EpisodeOfCare` ANC/PNC/NEO (guard Rule 10117). |
| 3 | `ServiceKlinisSync` | `Condition`, `Procedure`, `Observation` TTV (14 tabel RME lintas Ralan/IGD/Ranap), `Observation` ANC & INC (persalinan), memanggil `ServiceKeperawatanDanAncCompositionSync` (`FamilyMemberHistory`, `Goal`, `RiskAssessment`, Composition Kebidanan/Kandungan), memanggil `ServiceNeonatusSync` (Use Case 09 Neonatus & SHK), `ClinicalImpression`, `CarePlan`, Diet Gizi, `AllergyIntolerance`. |
| 4 | `ServiceEpisodeOfCareSync` | Sinkronisasi `EpisodeOfCare` berbasis `satu_sehat_mapping_diagnosa_episode` + penutupan otomatis status `SIAP TUTUP` via `PATCH` (`finished`/`cancelled`). |
| 5 | `ServicePenunjangSync` | `ServiceRequest`, `Specimen`, `Observation`, dan `DiagnosticReport` untuk Radiologi & Laboratorium (PK & MB), Ralan + Ranap + dukungan IHS Bayi. Tidak menunggu `nota_jalan`/`nota_inap`. |
| 6 | `ServiceFarmasiSync` | `Immunization`/Vaksin (`riwayat_imunisasi` + `detail_pemberian_obat` + Lot & Exp Rule 10307), `MedicationRequest` (Non-Racikan & Racikan), `MedicationDispense`, `MedicationAdministration`, `MedicationStatement`, Obat Kronis/PRB, dan `DocumentReference` Resep Pulang. |
| 7 | `ServiceDokumenRMESync` | Resume Medis Ralan (`LOINC 34133-9`), Resume Medis Ranap (`LOINC 18842-5`), Composition Bundel fallback, SPRI BPJS (`ServiceRequest`), Laporan Operasi (`11504-8`), Laporan Tindakan (`28570-0`), Resume Anestesi (`11488-4`), General Consent, serta Informed Consent (Tindakan `64293-4`, Anestesi `61359-6`, Aborsi `52027-0`). |

> [!NOTE]
> `ServiceRanapSync` juga tersedia pada package yang sama untuk sinkronisasi resource Rawat Inap lanjutan Playbook 02 (berbagi tabel idempotensi `satu_sehat_ranap_resource` dengan `SatuSehatRanapHelper`).

---

## 4. Modul Pengiriman Manual (`src/bridging/SatuSehatKirim*.java`)

Untuk kebutuhan *re-send*, *monitoring*, atau pengiriman kasus spesifik, gunakan form manual berikut:

| Kategori | Form / Class | Tabel ID Utama |
| --- | --- | --- |
| **Kunjungan & Episode** | `SatuSehatKirimEncounter`, `SatuSehatKirimEncounterBayi`, `SatuSehatKirimEpisodeOfCare` | `satu_sehat_encounter`, `satu_sehat_episodeofcare` |
| **Klinis Dasar** | `SatuSehatKirimCondition`, `SatuSehatKirimProcedure`, `SatuSehatKirimObservationTTV`, `SatuSehatKirimClinicalImpression`, `SatuSehatKirimCarePlan`, `SatuSehatKirimAllergyIntolerance`, `SatuSehatKirimDiet`, `SatuSehatKirimNutritionOrder`, `SatuSehatKirimFamilyMemberHistory`, `SatuSehatKirimGoal`, `SatuSehatKirimRiskAssessment` | `satu_sehat_condition`, `satu_sehat_procedure`, `satu_sehat_observationttv*` |
| **Maternal, Neonatal & Khusus RSIA** | `SatuSehatKirimANC`, `SatuSehatKirimLaporanPersalinan`, `SatuSehatKirimBayiBaruLahir`, `SatuSehatKirimSHK`, `SatuSehatKirimAktaKelahiran`, `SatuSehatKirimSMPK` | `satu_sehat_observation_anc`, `satu_sehat_composition_anc`, `satu_sehat_condition_anc`, `satu_sehat_laporan_persalinan`, `satu_sehat_bayi_baru_lahir`, `satu_sehat_neonatus_resource`, `satu_sehat_shk`, `satu_sehat_akta_kelahiran*` |
| **Penunjang Lab & Rad** | `SatuSehatKirimServiceRequestLabPK/MB`, `SatuSehatKirimSpecimenLabPK/MB`, `SatuSehatKirimObservationLabPK/MB`, `SatuSehatKirimDiagnosticReportLabPK/MB`, `SatuSehatKirimServiceRequestRadiologi`, `SatuSehatKirimSpecimenRadiologi`, `SatuSehatKirimObservationRadiologi`, `SatuSehatKirimDiagnosticReportRadiologi`, `SatuSehatKirimImagingStudy` | `satu_sehat_diagnosticreport_lab`, `satu_sehat_diagnosticreport_lab_mb`, `satu_sehat_servicerequest_radiologi`, `satu_sehat_specimen_radiologi`, `satu_sehat_observation_radiologi`, `satu_sehat_diagnosticreport_radiologi`, `satu_sehat_imagingstudy`, `satu_sehat_radiologi_usg` |
| **Farmasi & Imunisasi** | `SatuSehatKirimMedication`, `SatuSehatKirimMedicationRequest`, `SatuSehatKirimMedicationDispense`, `SatuSehatKirimMedicationAdministration`, `SatuSehatKirimMedicationStatement`, `SatuSehatKirimVaksin`, `SatuSehatKirimObatKronis`, `SatuSehatKirimResepJalan`, `SatuSehatKirimResepPulang`, `SatuSehatKirimQRTelaahFarmasi` | `satu_sehat_medication`, `satu_sehat_medication_batch`, `satu_sehat_medicationrequest*`, `satu_sehat_medicationdispense`, `satu_sehat_medicationadministration`, `satu_sehat_medicationstatement*`, `satu_sehat_obat_kronis`, `satu_sehat_resep_jalan`, `satu_sehat_resep_pulang` |
| **Alkes, Device & Darah** | `SatuSehatKirimDevice`, `SatuSehatKirimDeviceRequest`, `SatuSehatKirimDeviceDispense`, `SatuSehatKirimDeviceUseStatement`, `SatuSehatKirimSupplyRequest`, `SatuSehatKirimSupplyDelivery`, `SatuSehatKirimDarahUPD`, `SatuSehatKirimVisionPrescription` | `satu_sehat_alkes`, `satu_sehat_biologically_derived_product`, `satu_sehat_vision_prescription` |
| **Dokumen RME, Consent & TTE** | `SatuSehatKirimCompositionRME`, `SatuSehatKirimResumeMedisRajal`, `SatuSehatKirimResumeMedisRanap`, `SatuSehatKirimTriaseIGD`, `SatuSehatKirimSPRI`, `SatuSehatKirimLaporanOperasi`, `SatuSehatKirimLaporanTindakan`, `SatuSehatKirimResumeAnestesi`, `SatuSehatKirimGeneralConsent`, `SatuSehatKirimInformedConsent`, `SatuSehatKirimBundel`, `SatuSehatKirimTTE`, `SatuSehatKirimDokumenTTE`, `SatuSehatBridgingTTE` | `satu_sehat_composition*`, `satu_sehat_rme_rawat_jalan`, `satu_sehat_rme_rawat_inap`, `satu_sehat_triase_igd`, `satu_sehat_spri`, `satu_sehat_laporan_operasi`, `satu_sehat_laporan_tindakan`, `satu_sehat_laporan_anestesi`, `satu_sehat_general_consent`, `satu_sehat_persetujuan_penolakan_tindakan`, `satu_sehat_tte*` |
| **Klaim & Pembiayaan** | `SatuSehatKirimCoverage`, `SatuSehatKirimChargeItem`, `SatuSehatKirimInvoice`, `SatuSehatKirimClaim`, `SatuSehatKirimKlaimPembayaran`, `SatuSehatCekClaimResponse`, `SatuSehatKlaimBPJSEKE` | `satu_sehat_coverage*`, `satu_sehat_chargeitem`, `satu_sehat_payment`, `satu_sehat_claim_fhir`, `satu_sehat_claim_communication`, `satu_sehat_jkn_sep` |

### Utilitas Pendukung

- **Monitoring & Audit Log**: `SatuSehatMonitoring`, tabel `log_satusehat` (mencatat `no_rawat`, `jenis_resource`, `aksi`, `request_json`, `response_id`, `response_message`, `status`, `error_exception`, `percobaan_ke`, `tanggal`, `user`).
- **KYC & SSRME**: `SatuSehatKYC`, `DlgSatuSehatKYC`, `SatuSehatSSRME`, `SatuSehatSSRMERiwayat`, `SatuSehatSSRMEView`.
- **Provenance & TTE**: `SatuSehatProvenance`, `SatuSehatBundleProvenance`, `SatuSehatSignatureAssembler`, `SatuSehatSignatureFlow`, `SatuSehatSignatureVerifier`, `DlgSatuSehatPraTTE`.

---

## 5. SQL Patch Khusus (`sql_satusehat/`)

Pastikan script SQL berikut telah dijalankan saat *setup* / *upgrade* database:

- `alter_penilaian_bayi_baru_lahir_satusehat.sql` — Menambahkan kolom `id_observation_*` pada tabel `penilaian_bayi_baru_lahir`.
- `alter_penilaian_medis_igd_satusehat.sql` — Menambahkan kolom `id_observation_*` pada tabel `penilaian_medis_igd`.
- `create_table_radiologi_hasil_luar.sql` — Membuat tabel `radiologi_hasil_luar` untuk upload hasil radiologi/USG non-DICOM (JPG/PNG → DICOM Orthanc).
- `create_table_satusehat_esto_ebhu.sql` — Membuat tabel tambahan SATUSEHAT (termasuk `log_satusehat`).
- `patch_imunisasi_vaksin.sql` — Kolom tambahan `master_imunisasi` (dosis, rute, lokasi default, status aktif, `vaksin_code`) — *idempotent*.

---

## 6. Troubleshooting Cepat

| Gejala / Error | Kemungkinan Penyebab | Solusi |
| --- | --- | --- |
| Resource tidak terkirim sama sekali | `Encounter` belum punya `id_encounter` | Pastikan `ServiceEncounterSync` berhasil, NIK pasien & dokter valid, serta lokasi poli/kamar sudah ter-mapping. |
| `Medication` gagal / tidak ditemukan | Obat belum dipetakan ke KFA atau belum dikirim ke master `Medication` | Lengkapi `SatuSehatMapingObatAlkes`, lalu jalankan `btnKirimMedication` / `syncMasterMedication`. |
| Rule 10307 pada Imunisasi | Data `lotNumber` / *expiration date* vaksin belum terisi | Pastikan data batch/lot farmasi tersedia (`ImunisasiLotFarmasi`). |
| Rule 10457 pada `Encounter` | Referensi `Condition` pada `Encounter.diagnosis` tidak valid | Pastikan `Condition` terkirim dengan ID valid dan cocok dengan `id_encounter`. |
| Rule 10117 pada `EpisodeOfCare` PNC | Identifier PNC tidak sesuai | Periksa mapping dan data `EpisodeOfCare` pada `satu_sehat_episodeofcare`. |
| `Observation` / `DiagnosticReport` lab atau rad tidak terkirim | Item belum di-mapping ke LOINC | Lengkapi `SatuSehatMapingLaborat` / `SatuSehatMapingRadiologi`. |
| Tabel `satu_sehat_medication_batch` belum ada | Patch SQL batch obat belum dijalankan | Jalankan `patch_satu_sehat_medication_batch.sql` sesuai log service. |
