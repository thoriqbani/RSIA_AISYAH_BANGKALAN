# Dokumentasi Integrasi Lainnya

Selain SATUSEHAT dan ekosistem BPJS, repositori `RSIA_AISYAH_BANGKALAN` memuat integrasi Kemenkes lain, INACBG/E-Klaim, bridging Laboratorium & Radiologi/DICOM, Asuransi Mandiri Inhealth, DUKCAPIL, E-Sign/TTE, Perbankan, serta Duta Parking.

---

## 1. Integrasi Kementerian Kesehatan

### 1.1 SIRS Yankes / SIRANAP
- **Service Background**: `KhanzaHMSServiceSIRSYankes` (`SirsApi.java`)
- **Class API**: `src/bridging/ApiKemenkesSirs.java`
- **Form UI**: `SiranapKetersediaanKamar`
- **Key `setting/database.xml`**: `URLAPISIRS`, `IDSIRS`, `PASSSIRS`

### 1.2 SPGDT
- **Service Background**: `KhanzaHMSServiceSPDGT` (`SPDGTApi.java`)

### 1.3 SISRUTE (Sistem Rujukan Terintegrasi)
- **Class API**: `src/bridging/ApiKemenkesSisrute.java`
- **Key `setting/database.xml`**: `URLAPISISRUTE`, `IDSISRUTE`, `PASSSISRUTE`, `ALARMRSISRUTE`
- **Form UI**: `SisruteRujukanKeluar`, `SisruteRujukanMasukan`, serta form `SisruteCekReferensi*` (AlasanRujuk, Diagnosa, Faskes, KriteriaAlat/Jenis/Kelas/Khusus/Layanan/Rujukan/Sarana/SDM, Pelayanan).

### 1.4 SITT (TB) & Pelaporan Corona
- **SITT / TB**:
  - Class API: `src/bridging/ApiKemenkesSITT.java`
  - Form: `DlgDataTB`
  - Key XML: `URLAPISITT`, `IDSITT`, `PASSSITT`, `KABUPATENSITT`
- **Corona / COVID-19**:
  - Class API: `src/bridging/ApiKemenkesCorona.java`
  - Form: `CoronaPasien`, `CoronaDiagnosa`, `CoronaReferensi*`
  - Key XML: `URLAPICORONA`, `IDCORONA`, `PASSCORONA`

---

## 2. INACBG / E-Klaim

- **Form UI (`src/bridging/`)**:
  - `INACBGHybrid`
  - `INACBGCoderNIK`, `INACBGCariCoderNIK`
  - `INACBGPerawatanCorona`

---

## 3. Radiologi / DICOM & Laboratorium (LIS)

### 3.1 Radiologi & PACS / DICOM
- **Orthanc PACS**:
  - Class API: `src/bridging/ApiOrthanc.java` (juga tersedia di `KhanzaHMSServiceSatuSehat/src/fungsi/ApiOrthanc.java`)
  - Form UI: `OrthancDICOM`, `OrthancDataACSN`, `DicomWriter`
  - Key XML: `URLORTHANC`, `PORTORTHANC`, `USERORTHANC`, `PASSORTHANC`
- **Hasil Radiologi/USG Non-DICOM (JPG/PNG → DICOM Orthanc)**:
  - Form UI: `DlgInputHasilRadiologiLuar`
  - Tabel DB: `radiologi_hasil_luar` (patch: `sql_satusehat/create_table_radiologi_hasil_luar.sql`)
- **CareStream**:
  - Class API: `src/bridging/ApiCareStream.java`
  - Key XML: `URLCARESTREAM`
- **Web Service Radiologi (PHP)**:
  - Folder: `api-bridgingradiologi/` (`index.php`, `conf.php`, `.htaccess`)

### 3.2 LIS (Laboratory Information System)

| Vendor / Sistem | Koneksi / API (`src/bridging/`) | Prefix Key `setting/database.xml` |
| --- | --- | --- |
| LICA | `ApiLICA.java` | `HOSTWSLICA`, `KEYWSLICA` |
| MEDQLAB | `ApiMEDQLAB.java` | `URLAPIMEDQLAB`, `CONSIDAPIMEDQLAB`, `SECRETKEYAPIMEDQLAB` |
| SOFTMEDIX | `ApiSOFTMEDIX.java` | `URLAPISOFTMEDIX`, `USERIDSOFTMEDIX`, `KEYSOFTMEDIX`, `PRODUCTSOFTMEDIX`, `VERSIONSOFTMEDIX` |
| Sysmex | `koneksiDBSysmex.java` | `HOSTSYSMEX`, `PORTSYSMEX`, `DATABASESYSMEX`, `USERSYSMEX`, `PASSYSMEX` |
| ELIMS | `koneksiDBELIMS.java` | `HOSTELIMS`, `PORTELIMS`, `DATABASEELIMS`, `USERELIMS`, `PASELIMS` |
| SLIMS | `koneksiDBSLIMS.java` | `HOSTSLIMS`, `PORTSLIMS`, `DATABASESLIMS`, `USERSLIMS`, `PASSLIMS` |
| SMARTLAB | `koneksiDBSMARTLAB.java` | `HOSTSMARTLAB`, `PORTSMARTLAB`, `DATABASESMARTLAB`, `USERSMARTLAB`, `PASSMARTLAB` |
| VANSLAB | `koneksiDBVANSLAB.java` | `HOSTVANSLAB`, `PORTVANSLAB`, `DATABASEVANSLAB`, `USERVANSLAB`, `PASVANSLAB` |
| FUJI | `koneksiDBFUJI.java` | `HOSTFUJI`, `PORTFUJI`, `DATABASEFUJI`, `USERFUJI`, `PASFUJI` |

---

## 4. Mandiri Inhealth

- **Key `setting/database.xml`**: `URLAPIINHEALTH`, `TOKENINHEALTH`
- **Form & Tabel Mapping**:
  - `InhealthMapingPoli` → `inhealth_maping_poli`
  - `InhealthMapingDokter` → `inhealth_maping_dokter`
- **Form Operasional & Referensi**:
  - `InhealthCekEligibilitas`, `InhealthDataSJP`, `InhealthTagihan`
  - `InhealthTindakanRalan`, `InhealthTindakanRanap`, `InhealthTindakanLaborat`, `InhealthTindakanRadiologi`, `InhealthTindakanOperasi`
  - `InhealthCekMappingPoli`, `InhealthCekReferensiPoli`, `InhealthCekReferensiFaskes`, `InhealthReferensiJenpelRuang`, `InhealthCariReferensiJenpelRuang`

---

## 5. Kependudukan (DUKCAPIL) & E-Sign / TTE

- **DUKCAPIL**:
  - Class: `DUKCAPILCekNIK`, `DUKCAPILJakartaCekNik`, `DUKCAPILJakartaPostLahir`
  - Key XML: `URLDUKCAPIL`, `USERDUKCAPIL`, `PASSDUKCAPIL`, `IPUSERDUKCAPIL`, `URLDUKCAPILJAKARTA`, `USERDUKCAPILJAKARTA`, `PASSDUKCAPILJAKARTA`, `VAR1DUKCAPILJAKARTA`, `VAR2DUKCAPILJAKARTA`
- **E-Sign / Sertisign / TTE**:
  - Folder root: `esign/`, form `UploadPDFTte`, serta modul TTE SATUSEHAT (`SatuSehatBridgingTTE`, `SatuSehatKirimTTE`, `SatuSehatKirimDokumenTTE`, `DlgSatuSehatPraTTE`).
  - Key XML: `URLAPIESIGN`, `USERNAMEAPIESIGN`, `PASSAPIESIGN`, `URLAKSESFILEESIGN`, `SFTPFILEESIGNHOST`, `SFTPFILEESIGNPORT`, `SFTPFILEESIGNUSER`, `SFTPFILEESIGNPAS`, `SFTPFILEESIGNFOLDER`, `URLAPISERTISIGN`, `APIKEYSERTISIGN`, `URLDOKUMENSERTISIGN`.

---

## 6. Perbankan & Parkir

- **Bank Mandiri (Host-to-Host / SFTP)**:
  - Service Background: `KhanzaHMSServiceMandiri`
  - Form UI: `AkunRekeningBankMandiri`, `MandiriBankTujuanTransfer`, `MandiriKodeTransaksiTujuanTransfer`, `MandiriMetodePembayaran` (+ varian `Cari*`)
  - Key XML: `SFTPMANDIRIHOST`, `SFTPMANDIRIPORT`, `SFTPMANDIRIUSER`, `SFTPMANDIRIPAS`, `SFTPMANDIRIPATHACK`, `SFTPMANDIRIPATHMT940`, `SFTPMANDIRIPATHPEMBAYARANPAJAK`, `SFTPMANDIRIPATHPEMBAYARANPIHAKKETIGA`, `SFTPMANDIRIPATHPEMBAYARANVIRTUALACCOUNT`
- **BRI**: `ApiBRI.java`, `BRIApiIntegrasi`
- **Bank Daerah**:
  - Bank Jabar (`bjb/`): `AkunRekeningBankJabar`
  - Bank Jateng (`bankjateng/`): `AkunRekeningBankJateng`
  - Bank Papua (`bankpapua/`): `AkunRekeningBankPapua`
- **Duta Parking**: `koneksiDBDutaParking.java`, `DutaParkingRekapKeluar` (key XML: `*DUTAPARKING`).
