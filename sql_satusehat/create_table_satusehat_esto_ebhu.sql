-+++- =============================================================================
-- CREATE TABLE Satu Sehat (dari RSIA_ESTO_EBHU -> RSIA_AISYAH_BANGKALAN)
-- Dibuat otomatis berdasarkan tabel yang belum ada di sik.sql
-- =============================================================================

-- Sumber: patch_log_satusehat.sql
CREATE TABLE IF NOT EXISTS `log_satusehat` (
  `no_rawat` varchar(20) DEFAULT NULL,
  `jenis_resource` varchar(60) DEFAULT NULL,
  `aksi` varchar(30) DEFAULT NULL,
  `request_json` text,
  `response_id` varchar(100) DEFAULT NULL,
  `response_message` text,
  `status` varchar(20) DEFAULT NULL,
  `error_exception` text,
  `percobaan_ke` int(11) DEFAULT 1,
  `tanggal` datetime DEFAULT NULL,
  `user` varchar(50) DEFAULT NULL,
  KEY `idx_log_satusehat_no_rawat` (`no_rawat`),
  KEY `idx_log_satusehat_tanggal` (`tanggal`),
  KEY `idx_log_satusehat_jenis` (`jenis_resource`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satu_sehat_akta_kelahiran.sql
CREATE TABLE IF NOT EXISTS satu_sehat_akta_kelahiran (
  no_rawat varchar(17) NOT NULL,
  no_kk varchar(20) NOT NULL DEFAULT '',
  tgl_perkawinan date DEFAULT NULL,
  nik_ibu varchar(20) DEFAULT '',
  nama_ibu varchar(100) DEFAULT '',
  no_hp_ibu varchar(20) DEFAULT '',
  email_ibu varchar(100) DEFAULT '',
  nik_ayah varchar(20) DEFAULT '',
  nama_ayah varchar(100) DEFAULT '',
  tgl_lahir_ayah date DEFAULT NULL,
  no_hp_ayah varchar(20) DEFAULT '',
  nik_pelapor varchar(20) DEFAULT '',
  nama_pelapor varchar(100) DEFAULT '',
  tgl_lahir_pelapor date DEFAULT NULL,
  no_hp_pelapor varchar(20) DEFAULT '',
  email_pelapor varchar(100) DEFAULT '',
  nik_saksi varchar(20) DEFAULT '',
  nama_saksi varchar(100) DEFAULT '',
  tgl_lahir_saksi date DEFAULT NULL,
  dokumen_buku_nikah varchar(255) DEFAULT '',
  dokumen_surat_lahir varchar(255) DEFAULT '',
  dokumen_surat_kuasa varchar(255) DEFAULT '',
  task_id varchar(60) DEFAULT '',
  no_transaksi varchar(40) DEFAULT '',
  status enum('Draft','Terkirim','Diproses','Selesai','Ditolak') DEFAULT 'Draft',
  catatan text,
  tgl_simpan datetime DEFAULT CURRENT_TIMESTAMP,
  tgl_kirim datetime DEFAULT NULL,
  PRIMARY KEY (no_rawat),
  KEY idx_no_transaksi (no_transaksi),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satu_sehat_akta_kelahiran.sql
CREATE TABLE IF NOT EXISTS satu_sehat_akta_kelahiran_progres (
  id int(11) NOT NULL AUTO_INCREMENT,
  no_rawat varchar(17) NOT NULL,
  no_transaksi varchar(40) NOT NULL DEFAULT '',
  tahap tinyint(4) NOT NULL DEFAULT 1,
  nama_tahap varchar(100) NOT NULL,
  status_tahap varchar(50) NOT NULL DEFAULT 'In Progress',
  keterangan text,
  waktu_update datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_rawat_trx (no_rawat, no_transaksi)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satu_sehat_akta_kelahiran.sql
CREATE TABLE IF NOT EXISTS satu_sehat_akta_kelahiran_resource (
  no_rawat varchar(17) NOT NULL,
  encounter_ibu_id varchar(60) DEFAULT '',
  patient_bayi_id varchar(60) DEFAULT '',
  episode_of_care_id varchar(60) DEFAULT '',
  encounter_bayi_id varchar(60) DEFAULT '',
  obs_berat_lahir_id varchar(60) DEFAULT '',
  obs_panjang_lahir_id varchar(60) DEFAULT '',
  obs_lokasi_lahir_id varchar(60) DEFAULT '',
  obs_penolong_id varchar(60) DEFAULT '',
  obs_jam_lahir_id varchar(60) DEFAULT '',
  obs_anakke_id varchar(60) DEFAULT '',
  obs_goldar_id varchar(60) DEFAULT '',
  obs_rhesus_id varchar(60) DEFAULT '',
  rp_ibu_id varchar(60) DEFAULT '',
  rp_ayah_id varchar(60) DEFAULT '',
  rp_pelapor_id varchar(60) DEFAULT '',
  rp_saksi_id varchar(60) DEFAULT '',
  doc_buku_nikah_id varchar(60) DEFAULT '',
  doc_surat_lahir_id varchar(60) DEFAULT '',
  doc_surat_kuasa_id varchar(60) DEFAULT '',
  task_id varchar(60) DEFAULT '',
  tgl_update datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (no_rawat)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_alkes` (
  `no_rawat` varchar(17) NOT NULL,
  `id_device` varchar(50) DEFAULT NULL,
  `id_device_request` varchar(50) DEFAULT NULL,
  `id_device_dispense` varchar(50) DEFAULT NULL,
  `id_device_use_statement` varchar(50) DEFAULT NULL,
  `id_supply_request` varchar(50) DEFAULT NULL,
  `id_supply_delivery` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satu_sehat_akta_kelahiran.sql
CREATE TABLE IF NOT EXISTS satu_sehat_bayi_baru_lahir (
  no_rawat varchar(17) NOT NULL,
  ihs_bayi varchar(60) DEFAULT NULL,
  tgl_kirim datetime DEFAULT NULL,
  PRIMARY KEY (no_rawat),
  KEY idx_ihs_bayi (ihs_bayi)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_biologically_derived_product` (
  `no_kantong` varchar(30) NOT NULL,
  `no_donor` varchar(30) DEFAULT NULL,
  `kode_komponen` varchar(15) DEFAULT NULL,
  `id_biologically_derived_product` varchar(60) DEFAULT NULL,
  `status_produk` varchar(20) DEFAULT 'available',
  `status_detail` varchar(30) DEFAULT 'TERSEDIA',
  `tgl_kirim` datetime DEFAULT NULL,
  `tgl_update` datetime DEFAULT NULL,
  PRIMARY KEY (`no_kantong`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS satu_sehat_cache_ihs_pasien (
  no_ktp varchar(20) NOT NULL,
  ihs_number varchar(50) NOT NULL,
  PRIMARY KEY (no_ktp)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS satu_sehat_cache_ihs_praktisi (
  no_ktp varchar(20) NOT NULL,
  ihs_number varchar(50) NOT NULL,
  PRIMARY KEY (no_ktp)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_kptl.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_chargeitem` (
  `no_rawat` varchar(17) NOT NULL,
  `kd_jenis_prw` varchar(15) NOT NULL,
  `id_chargeitem` varchar(50) NOT NULL,
  PRIMARY KEY (`no_rawat`, `kd_jenis_prw`),
  KEY `id_chargeitem` (`id_chargeitem`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_chargeitem_response` (
  `no_rawat` varchar(17) NOT NULL,
  `id_chargeitem` varchar(60) NOT NULL,
  `id_chargeitem_response` varchar(60) DEFAULT NULL,
  `status_code` varchar(30) DEFAULT 'CIR000001',
  `status_display` varchar(60) DEFAULT 'Dijamin',
  `unit_price_override` double DEFAULT 0,
  `factor_override` double DEFAULT 1,
  `total_dijamin` double DEFAULT 0,
  `excess` double DEFAULT 0,
  `override_reason` varchar(255) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `id_chargeitem`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_claim_communication` (
  `id` int NOT NULL AUTO_INCREMENT,
  `no_rawat` varchar(17) NOT NULL,
  `id_claim` varchar(60) DEFAULT NULL,
  `id_comm_request` varchar(60) DEFAULT NULL,
  `id_communication` varchar(60) DEFAULT NULL,
  `arah` varchar(20) NOT NULL DEFAULT 'REQUEST',
  `pesan` text,
  `pengirim_org` varchar(50) DEFAULT NULL,
  `penerima_org` varchar(50) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ss_comm_rawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_claim_fhir` (
  `no_rawat` varchar(17) NOT NULL,
  `no_klaim` varchar(60) NOT NULL,
  `org_asuransi` varchar(50) NOT NULL,
  `jenis_klaim` varchar(25) NOT NULL DEFAULT 'SWASTA',
  `id_claim` varchar(60) DEFAULT NULL,
  `id_claim_response` varchar(60) DEFAULT NULL,
  `id_billing_status` varchar(60) DEFAULT NULL,
  `status` varchar(30) DEFAULT 'active',
  `total_klaim` double DEFAULT 0,
  `total_disetujui` double DEFAULT 0,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `no_klaim`, `org_asuransi`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_ranap_usecase.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_composition_awal_ranap` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis_pengkajian` varchar(20) NOT NULL,
  `id_composition` varchar(50) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `jenis_pengkajian`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_ralan_usecase.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_condition_keluhan` (
  `no_rawat` varchar(17) NOT NULL,
  `keluhan` text,
  `id_condition` varchar(50) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_coverage` (
  `no_rawat` varchar(17) NOT NULL,
  `no_peserta` varchar(60) NOT NULL,
  `org_asuransi` varchar(50) NOT NULL,
  `jenis_payor` varchar(30) NOT NULL DEFAULT 'ASURANSI_SWASTA',
  `id_coverage` varchar(60) DEFAULT NULL,
  `status` varchar(30) DEFAULT 'active',
  `plan_code` varchar(50) DEFAULT NULL,
  `plan_name` varchar(150) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `no_peserta`, `org_asuransi`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_coverage_eligibility` (
  `no_rawat` varchar(17) NOT NULL,
  `no_eligibilitas` varchar(60) NOT NULL,
  `org_asuransi` varchar(50) NOT NULL,
  `id_coverage` varchar(60) DEFAULT NULL,
  `id_cer_request` varchar(60) DEFAULT NULL,
  `id_cer_response` varchar(60) DEFAULT NULL,
  `status` varchar(30) DEFAULT 'active',
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `no_eligibilitas`, `org_asuransi`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_dke_task` (
  `no_rawat` varchar(17) NOT NULL,
  `id_task` varchar(50) DEFAULT NULL,
  `status` varchar(30) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_keperawatan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_familymemberhistory` (
  `no_rawat` varchar(17) NOT NULL,
  `sumber` varchar(45) NOT NULL,
  `tanggal` datetime NOT NULL,
  `id_familymemberhistory` varchar(60) DEFAULT NULL,
  `status_kirim` varchar(30) DEFAULT NULL,
  `pesan_error` text DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `sumber`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: create_table_satu_sehat_keperawatan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_goal` (
  `no_rawat` varchar(17) NOT NULL,
  `sumber` varchar(45) NOT NULL,
  `tanggal` datetime NOT NULL,
  `id_goal` varchar(60) DEFAULT NULL,
  `lifecycle_status` varchar(20) DEFAULT 'planned',
  `status_kirim` varchar(30) DEFAULT NULL,
  `pesan_error` text DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `sumber`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satusehat_imunisasi_variasi.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_immunization_variasi` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `no_rawat` VARCHAR(17) DEFAULT '',
  `no_rkm_medis` VARCHAR(15) NOT NULL,
  `tgl_beri` DATE NOT NULL,
  `jam_beri` TIME NOT NULL DEFAULT '00:00:00',
  `kode_vaksin` VARCHAR(30) NOT NULL,
  `system_vaksin` VARCHAR(100) NOT NULL DEFAULT 'http://sys-ids.kemkes.go.id/kfa',
  `display_vaksin` VARCHAR(1000) NOT NULL,
  `kode_lokal` VARCHAR(25) DEFAULT '',
  `mode_pelaporan` VARCHAR(30) NOT NULL DEFAULT 'NAKES',
  `status_fhir` VARCHAR(20) NOT NULL DEFAULT 'completed',
  `jenis_program` VARCHAR(20) NOT NULL DEFAULT 'IM-Program',
  `ketepatan_waktu` VARCHAR(20) DEFAULT '',
  `status_reason_code` VARCHAR(20) DEFAULT '',
  `status_reason_text` VARCHAR(200) DEFAULT '',
  `nama_kader` VARCHAR(100) DEFAULT '',
  `faskes_asal` VARCHAR(120) DEFAULT '',
  `dose_number` INT NOT NULL DEFAULT 1,
  `no_lot` VARCHAR(40) DEFAULT '',
  `tgl_expired` DATE DEFAULT NULL,
  `route_code` VARCHAR(40) DEFAULT '',
  `route_system` VARCHAR(100) DEFAULT '', 
  `route_display` VARCHAR(80) DEFAULT '',
  `dose_val` VARCHAR(20) DEFAULT '',
  `dose_code` VARCHAR(20) DEFAULT '',
  `dose_system` VARCHAR(100) DEFAULT '',
  `dose_unit` VARCHAR(30) DEFAULT '',
  `id_encounter` VARCHAR(64) DEFAULT '',
  `id_lokasi` VARCHAR(64) DEFAULT '',
  `nm_poli` VARCHAR(80) DEFAULT '',
  `kd_dokter` VARCHAR(20) DEFAULT '',
  `nm_dokter` VARCHAR(100) DEFAULT '',
  `ktp_praktisi` VARCHAR(25) DEFAULT '',
  `kipi_ada` TINYINT(1) NOT NULL DEFAULT 0,
  `kipi_dilaporkan_pasien` TINYINT(1) NOT NULL DEFAULT 0,
  `kipi_tanggal` DATE DEFAULT NULL,
  `kipi_kode` VARCHAR(30) DEFAULT '',
  `kipi_display` VARCHAR(120) DEFAULT '',
  `id_observation_kipi` VARCHAR(64) DEFAULT '',
  `id_immunization` VARCHAR(64) DEFAULT '',
  `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_rm_tgl` (`no_rkm_medis`, `tgl_beri`),
  KEY `idx_norawat` (`no_rawat`),
  KEY `idx_id_imm` (`id_immunization`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_kptl.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_invoice` (
  `no_rawat` varchar(17) NOT NULL,
  `id_invoice` varchar(50) NOT NULL,
  PRIMARY KEY (`no_rawat`),
  KEY `id_invoice` (`id_invoice`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_jkn_sep` (
  `no_rawat` varchar(17) NOT NULL,
  `no_sep` varchar(40) NOT NULL,
  `id_account` varchar(50) DEFAULT NULL,
  `id_coverage_eligibility_response` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `no_sep`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_kptl.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_kptl` (
  `kode_kptl` varchar(50) NOT NULL,
  `nama_kptl` varchar(300) NOT NULL,
  `kategori` varchar(100) DEFAULT '',
  PRIMARY KEY (`kode_kptl`),
  KEY `nama_kptl` (`nama_kptl`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_kyc` (
  `id_kyc` BIGINT NOT NULL AUTO_INCREMENT,
  `tanggal` DATETIME NOT NULL,
  `no_rawat` VARCHAR(17) DEFAULT '',
  `no_rkm_medis` VARCHAR(15) NOT NULL,
  `nm_pasien` VARCHAR(100) NOT NULL,
  `no_ktp_pasien` VARCHAR(20) NOT NULL,
  `jk` ENUM('L','P') DEFAULT 'L',
  `tgl_lahir` DATE DEFAULT NULL,
  `no_tlp` VARCHAR(40) DEFAULT '',
  `agent_nik` VARCHAR(20) NOT NULL,
  `agent_name` VARCHAR(100) NOT NULL,
  `token` VARCHAR(255) DEFAULT '',
  `validation_url` TEXT,
  `challenge_code` VARCHAR(50) DEFAULT '',
  `status` ENUM('SUKSES_GENERATE','TERVERIFIKASI','EXPIRED','GAGAL') DEFAULT 'SUKSES_GENERATE',
  `keterangan` TEXT,
  `nip_petugas` VARCHAR(20) DEFAULT '',
  PRIMARY KEY (`id_kyc`),
  KEY `no_rkm_medis` (`no_rkm_medis`),
  KEY `no_ktp_pasien` (`no_ktp_pasien`),
  KEY `tanggal` (`tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_laporan_operasi` (
  `no_rawat` varchar(17) NOT NULL,
  `tanggal` datetime NOT NULL,
  `id_composition` varchar(50) DEFAULT NULL,
  `id_obs_signin` varchar(50) DEFAULT NULL,
  `id_obs_timeout` varchar(50) DEFAULT NULL,
  `id_obs_signout` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_laporan_persalinan` (
  `no_rawat` varchar(17) NOT NULL,
  `id_composition` varchar(50) DEFAULT NULL,
  `id_obs_bb` varchar(50) DEFAULT NULL,
  `id_obs_pb` varchar(50) DEFAULT NULL,
  `id_obs_apgar1` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_episode_of_care.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_mapping_diagnosa_episode` (
  `kd_penyakit` varchar(15) NOT NULL,
  `kode_episode` varchar(20) NOT NULL,
  PRIMARY KEY (`kd_penyakit`),
  KEY `kode_episode` (`kode_episode`),
  CONSTRAINT `satu_sehat_mapping_diagnosa_episode_ibfk_1` FOREIGN KEY (`kd_penyakit`) REFERENCES `penyakit` (`kd_penyakit`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `satu_sehat_mapping_diagnosa_episode_ibfk_2` FOREIGN KEY (`kode_episode`) REFERENCES `satu_sehat_ref_episodeofcare_type` (`kode`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satu_sehat_mapping_dokter.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_mapping_dokter` (
  `kd_dokter` varchar(20) NOT NULL,
  `id_dokter` varchar(50) NOT NULL DEFAULT '',
  PRIMARY KEY (`kd_dokter`),
  KEY `idx_ss_map_dokter_id` (`id_dokter`),
  CONSTRAINT `fk_ss_mapping_dokter_pegawai`
    FOREIGN KEY (`kd_dokter`) REFERENCES `pegawai` (`nik`)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci ROW_FORMAT=DYNAMIC;

-- Sumber: patch_satusehat_ralan_usecase.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_mapping_healthcareservice` (
  `kd_poli` char(5) NOT NULL,
  `id_healthcareservice` varchar(50) NOT NULL,
  `nm_healthcareservice` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`kd_poli`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_kptl.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_mapping_tindakan` (
  `kd_jenis_prw` varchar(15) NOT NULL,
  `sumber` enum('Ralan','Ranap') NOT NULL DEFAULT 'Ralan',
  `kode_kptl` varchar(50) NOT NULL,
  `nama_kptl` varchar(300) NOT NULL,
  PRIMARY KEY (`kd_jenis_prw`, `sumber`),
  KEY `kode_kptl` (`kode_kptl`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_medication_batch` (
  `kode_brng` varchar(15) NOT NULL,
  `no_batch` varchar(20) NOT NULL,
  `no_faktur` varchar(20) NOT NULL,
  `tgl_kadaluarsa` date DEFAULT NULL,
  `id_medication` varchar(40) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`kode_brng`,`no_batch`,`no_faktur`),
  KEY `idx_id_medication` (`id_medication`),
  CONSTRAINT `satu_sehat_medication_batch_ibfk_1` FOREIGN KEY (`kode_brng`) REFERENCES `databarang` (`kode_brng`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satu_sehat_medicationadministration.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_medicationadministration` (
  `no_rawat` varchar(17) NOT NULL,
  `waktu_simpan` varchar(30) NOT NULL,
  `tgl_pemberian` date NOT NULL,
  `slot_ke` tinyint(2) NOT NULL,
  `kode_brng` varchar(15) NOT NULL,
  `jam_pemberian` time NOT NULL,
  `id_medicationadministration` varchar(50) NOT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `waktu_simpan`, `slot_ke`),
  KEY `idx_tgl_pemberian` (`tgl_pemberian`),
  KEY `idx_kode_brng` (`kode_brng`),
  KEY `idx_id_medadmin` (`id_medicationadministration`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satu_sehat_neonatus.sql
CREATE TABLE IF NOT EXISTS satu_sehat_neonatus_resource (
  no_rawat varchar(17) NOT NULL,
  jenis_item varchar(60) NOT NULL,
  resource_type varchar(40) NOT NULL,
  id_resource varchar(80) DEFAULT NULL,
  kode varchar(60) DEFAULT NULL,
  keterangan varchar(255) DEFAULT NULL,
  status_kirim varchar(30) DEFAULT NULL,
  pesan_error text DEFAULT NULL,
  tgl_kirim datetime DEFAULT NULL,
  PRIMARY KEY (no_rawat, jenis_item),
  KEY idx_id_resource (id_resource)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satusehat_rme_dke_thor2.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_obat_kronis` (
  `no_resep` varchar(14) NOT NULL,
  `kode_brng` varchar(15) NOT NULL,
  `claim_dispense_type` varchar(40) DEFAULT NULL,
  `id_medication_dispense` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_resep`, `kode_brng`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_observation_anc` (
  `no_rawat` varchar(17) NOT NULL,
  `tgl_perawatan` date NOT NULL,
  `jam_rawat` time NOT NULL,
  `status` enum('Ralan','Ranap') NOT NULL,
  `kode_loinc` varchar(20) NOT NULL,
  `nama_pemeriksaan` varchar(100) NOT NULL,
  `nilai` varchar(100) DEFAULT NULL,
  `id_observation` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`,`tgl_perawatan`,`jam_rawat`,`status`,`kode_loinc`),
  KEY `id_observation` (`id_observation`),
  CONSTRAINT `satu_sehat_observation_anc_ibfk_1` FOREIGN KEY (`no_rawat`) REFERENCES `reg_periksa` (`no_rawat`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_payment` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis_bayar` varchar(20) NOT NULL DEFAULT 'OOP',
  `ref_target` varchar(80) NOT NULL,
  `id_payment_reconciliation` varchar(60) DEFAULT NULL,
  `id_payment_notice` varchar(60) DEFAULT NULL,
  `nominal` double DEFAULT 0,
  `tgl_bayar` date DEFAULT NULL,
  `status_bayar` varchar(30) DEFAULT 'paid',
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `jenis_bayar`, `ref_target`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_persetujuan_penolakan_tindakan` (
  `no_pernyataan` varchar(20) NOT NULL COMMENT 'Nomor surat/pernyataan persetujuan penolakan tindakan',
  `no_rawat` varchar(17) NOT NULL COMMENT 'Nomor rawat pasien',
  `id_consent` varchar(64) DEFAULT NULL COMMENT 'ID Resource Consent SATUSEHAT',
  `id_composition` varchar(64) DEFAULT NULL COMMENT 'ID Resource Composition Informed Consent SATUSEHAT',
  `tgl_kirim` datetime DEFAULT NULL COMMENT 'Waktu pengiriman data ke SATUSEHAT',
  PRIMARY KEY (`no_pernyataan`),
  KEY `no_rawat` (`no_rawat`),
  KEY `id_consent` (`id_consent`),
  KEY `id_composition` (`id_composition`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_radiologi_usg` (
  `no_rawat` varchar(17) NOT NULL,
  `kd_jenis_prw` varchar(15) NOT NULL,
  `acsn` varchar(60) DEFAULT NULL,
  `id_servicerequest` varchar(60) DEFAULT NULL,
  `id_imagingstudy` varchar(60) DEFAULT NULL,
  `id_observation` varchar(60) DEFAULT NULL,
  `id_diagnosticreport` varchar(60) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`,`kd_jenis_prw`),
  CONSTRAINT `satu_sehat_radiologi_usg_ibfk_1` FOREIGN KEY (`no_rawat`) REFERENCES `reg_periksa` (`no_rawat`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_episode_of_care.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_ref_episodeofcare_type` (
  `kode` varchar(20) NOT NULL,
  `system_url` varchar(200) NOT NULL,
  `display` varchar(100) NOT NULL,
  `keterangan` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`kode`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: sik.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_resep_jalan` (
  `no_resep` varchar(15) NOT NULL,
  `id_documentreference` varchar(50) NOT NULL,
  PRIMARY KEY (`no_resep`),
  KEY `id_documentreference` (`id_documentreference`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_keperawatan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_riskassessment` (
  `no_rawat` varchar(17) NOT NULL,
  `sumber` varchar(45) NOT NULL,
  `tanggal` datetime NOT NULL,
  `id_riskassessment` varchar(60) DEFAULT NULL,
  `status_kirim` varchar(30) DEFAULT NULL,
  `pesan_error` text DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `sumber`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satusehat_ranap_usecase.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_servicerequest_konsultasi` (
  `no_permintaan` varchar(20) NOT NULL,
  `no_rawat` varchar(17) NOT NULL,
  `jenis_permintaan` varchar(40) DEFAULT NULL,
  `id_servicerequest` varchar(50) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_permintaan`),
  KEY `idx_ss_sr_konsul_rawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_ralan_usecase.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_servicerequest_kontrol` (
  `no_rawat` varchar(17) NOT NULL,
  `no_surat` varchar(50) DEFAULT NULL,
  `sumber` varchar(30) DEFAULT NULL,
  `tgl_kontrol` date DEFAULT NULL,
  `id_servicerequest` varchar(50) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS satu_sehat_shk (
  no_rawat varchar(17) NOT NULL,
  tanggal datetime NOT NULL,
  id_servicerequest varchar(60) DEFAULT NULL,
  id_specimen varchar(60) DEFAULT NULL,
  id_observation_tsh varchar(60) DEFAULT NULL,
  id_observation_ft4 varchar(60) DEFAULT NULL,
  id_observation_kesimpulan varchar(60) DEFAULT NULL,
  id_diagnosticreport varchar(60) DEFAULT NULL,
  status_kirim varchar(30) DEFAULT NULL,
  pesan_error text DEFAULT NULL,
  tgl_kirim datetime DEFAULT NULL,
  PRIMARY KEY (no_rawat, tanggal)
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: patch_satu_sehat_smpk.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_smpk` (
  `no_rawat` varchar(17) NOT NULL,
  `id_obs_usia` varchar(64) DEFAULT '',
  `id_obs_tgl_meninggal` varchar(64) DEFAULT '',
  `id_obs_cara_mati` varchar(64) DEFAULT '',
  `id_obs_doa` varchar(64) DEFAULT '',
  `id_obs_eks_tgl` varchar(64) DEFAULT '',
  `id_obs_eks_desk` varchar(64) DEFAULT '',
  `id_obs_eks_tempat` varchar(64) DEFAULT '',
  `id_obs_bayi_kembar` varchar(64) DEFAULT '',
  `id_obs_bayi_lahir_mati` varchar(64) DEFAULT '',
  `id_obs_bayi_bertahan` varchar(64) DEFAULT '',
  `id_obs_bayi_waktu_lahir` varchar(64) DEFAULT '',
  `id_obs_bayi_berat` varchar(64) DEFAULT '',
  `id_obs_bayi_usia_hamil` varchar(64) DEFAULT '',
  `id_obs_bayi_usia_ibu` varchar(64) DEFAULT '',
  `id_obs_bayi_kondisi_ibu` varchar(64) DEFAULT '',
  `id_obs_pr_hamil_1thn` varchar(64) DEFAULT '',
  `id_obs_pr_kondisi` varchar(64) DEFAULT '',
  `id_obs_pr_kontribusi` varchar(64) DEFAULT '',
  `id_obs_penyebab_a` varchar(64) DEFAULT '',
  `id_obs_penyebab_b` varchar(64) DEFAULT '',
  `id_obs_penyebab_c` varchar(64) DEFAULT '',
  `id_obs_penyebab_d` varchar(64) DEFAULT '',
  `id_obs_kondisi_lain` varchar(64) DEFAULT '',
  `id_obs_operasi_4mgg` varchar(64) DEFAULT '',
  `id_obs_tgl_operasi` varchar(64) DEFAULT '',
  `id_obs_alasan_operasi` varchar(64) DEFAULT '',
  `id_obs_dasar_diagnosis` varchar(64) DEFAULT '',
  `id_obs_hasil_autopsi` varchar(64) DEFAULT '',
  `id_composition` varchar(64) DEFAULT '',
  `verif_icd_a` varchar(150) DEFAULT '',
  `verif_icd_b` varchar(150) DEFAULT '',
  `verif_icd_c` varchar(150) DEFAULT '',
  `verif_icd_d` varchar(150) DEFAULT '',
  `verif_icd_lain` varchar(150) DEFAULT '',
  `status_kirim` varchar(30) DEFAULT 'Belum',
  `pesan_error` text DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`),
  KEY `idx_ss_smpk_comp` (`id_composition`),
  CONSTRAINT `fk_satu_sehat_smpk_reg` FOREIGN KEY (`no_rawat`) REFERENCES `reg_periksa` (`no_rawat`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_ssrme_akses` (
  `id_akses` BIGINT NOT NULL AUTO_INCREMENT,
  `no_rawat` VARCHAR(17) NOT NULL,
  `no_rkm_medis` VARCHAR(15) NOT NULL,
  `nm_pasien` VARCHAR(100) NOT NULL,
  `no_ktp_pasien` VARCHAR(20) NOT NULL,
  `patient_id` VARCHAR(50) NOT NULL,
  `kd_dokter` VARCHAR(20) NOT NULL,
  `nm_dokter` VARCHAR(100) NOT NULL,
  `no_ktp_dokter` VARCHAR(20) NOT NULL,
  `practitioner_id` VARCHAR(50) NOT NULL,
  `tipe_akses` ENUM('NORMAL','EMERGENCY') DEFAULT 'NORMAL',
  `alasan_emergency` VARCHAR(255) DEFAULT '',
  `nama_pengantar` VARCHAR(100) DEFAULT '',
  `kontak_pengantar` VARCHAR(50) DEFAULT '',
  `shlink_id` VARCHAR(100) DEFAULT '',
  `verification_url` TEXT,
  `shlink_url` TEXT,
  `expired_at` VARCHAR(50) DEFAULT '',
  `status_akses` VARCHAR(30) DEFAULT 'REQUEST_CHLINK',
  `keterangan` TEXT,
  `waktu_akses` DATETIME NOT NULL,
  `nip_user` VARCHAR(20) DEFAULT '',
  `request_id` VARCHAR(100) DEFAULT '',
  PRIMARY KEY (`id_akses`),
  KEY `idx_ssrme_no_rawat` (`no_rawat`),
  KEY `idx_ssrme_no_rkm_medis` (`no_rkm_medis`),
  KEY `idx_ssrme_waktu_akses` (`waktu_akses`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_tables_from_src.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_tte` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis` varchar(30) NOT NULL,
  `tipe_resource` varchar(30) NOT NULL,
  `id_resource` varchar(50) NOT NULL,
  `id_provenance` varchar(50) DEFAULT NULL,
  `id_task` varchar(50) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'Draft',
  `tgl_buat` datetime DEFAULT NULL,
  `tgl_tte` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`,`id_resource`),
  KEY `id_task` (`id_task`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: create_table_satu_sehat_tte_pra.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_tte_pra` (
  `no_rawat` varchar(17) NOT NULL COMMENT 'Nomor rawat kunjungan pasien',
  `kode_jenis` varchar(60) NOT NULL COMMENT 'Kode jenis dokumen Pra-TTE (enum JenisDokumen)',
  `no_dokumen` varchar(40) NOT NULL DEFAULT '' COMMENT 'Nomor surat atau timestamp dokumen lokal',
  `resource_type` varchar(30) NOT NULL COMMENT 'Composition | Observation',
  `id_resource` varchar(64) NOT NULL COMMENT 'ID Resource FHIR dari SATUSEHAT',
  `id_consent` varchar(64) NOT NULL DEFAULT '' COMMENT 'ID Resource Consent jika dokumen berpasangan',
  `id_related_person` varchar(64) NOT NULL DEFAULT '' COMMENT 'ID Resource RelatedPerson wali jika ada',
  `id_practitioner` varchar(64) NOT NULL DEFAULT '' COMMENT 'IHS Practitioner penanda/pembuat',
  `nama_penanda` varchar(150) NOT NULL DEFAULT '' COMMENT 'Nama penanda tangan',
  `signer_type` varchar(30) NOT NULL DEFAULT 'Practitioner' COMMENT 'Practitioner | Patient | RelatedPerson | Organization',
  `signer_id` varchar(64) NOT NULL DEFAULT '' COMMENT 'IHS ID penanda sesuai signer_type',
  `tgl_kirim` datetime DEFAULT NULL COMMENT 'Waktu pengiriman ke SATUSEHAT',
  PRIMARY KEY (`no_rawat`,`kode_jenis`,`no_dokumen`),
  KEY `idx_pra_id_resource` (`id_resource`),
  KEY `idx_pra_norawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Sumber: patch_satusehat_resource_tambahan.sql
CREATE TABLE IF NOT EXISTS `satu_sehat_vision_prescription` (
  `no_rawat` varchar(17) NOT NULL,
  `tanggal` datetime NOT NULL,
  `product_code` varchar(20) DEFAULT 'lens',
  `sphere_od` double DEFAULT 0,
  `cylinder_od` double DEFAULT 0,
  `axis_od` int DEFAULT 0,
  `add_od` double DEFAULT 0,
  `sphere_os` double DEFAULT 0,
  `cylinder_os` double DEFAULT 0,
  `axis_os` int DEFAULT 0,
  `add_os` double DEFAULT 0,
  `pd` double DEFAULT 0,
  `catatan` varchar(255) DEFAULT NULL,
  `id_vision_prescription` varchar(60) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- =============================================================================
-- TABEL DENGAN CREATE TABLE TERTANAM DI SOURCE CODE JAVA
-- =============================================================================

CREATE TABLE IF NOT EXISTS `satu_sehat_composition_anc` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis_dokumen` varchar(40) NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  `title` varchar(150) DEFAULT NULL,
  `coding_code` varchar(30) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `jenis_dokumen`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_composition_rme` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis_dokumen` varchar(100) NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `jenis_dokumen`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_resource_rme` (
  `no_rawat` varchar(17) NOT NULL,
  `jenis_dokumen` varchar(100) NOT NULL,
  `kode_resource` varchar(80) NOT NULL,
  `resource_type` varchar(30) DEFAULT NULL,
  `id_resource` varchar(80) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `jenis_dokumen`, `kode_resource`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_eke_webhook` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `no_sep` varchar(40) DEFAULT '',
  `no_rawat` varchar(17) DEFAULT '',
  `task_code` varchar(64) DEFAULT '',
  `task_service` varchar(150) DEFAULT '',
  `code` varchar(64) DEFAULT '',
  `status` varchar(40) DEFAULT 'requested',
  `catatan` text,
  `waktu` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_eke_sep` (`no_sep`),
  KEY `idx_eke_rawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_ranap_resource` (
  `no_rawat` varchar(20) NOT NULL,
  `jenis_item` varchar(80) NOT NULL,
  `kunci_unik` varchar(80) NOT NULL,
  `resource_type` varchar(40) NOT NULL,
  `id_resource` varchar(80) NOT NULL,
  `tgl_kirim` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`no_rawat`, `jenis_item`, `kunci_unik`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_triase_igd` (
  `no_rawat` varchar(17) NOT NULL,
  `id_observation_cara_masuk` varchar(80) DEFAULT '',
  `id_observation_transportasi` varchar(80) DEFAULT '',
  `id_observation_alasan_kedatangan` varchar(80) DEFAULT '',
  `id_observation_macam_kasus` varchar(80) DEFAULT '',
  `id_observation_nyeri` varchar(80) DEFAULT '',
  `id_observation_skala` varchar(80) DEFAULT '',
  `id_observation_kebutuhan_khusus` varchar(80) DEFAULT '',
  `id_observation_catatan` varchar(80) DEFAULT '',
  `id_condition_keluhan` varchar(80) DEFAULT '',
  `id_careplan_keputusan` varchar(80) DEFAULT '',
  `id_composition` varchar(80) DEFAULT '',
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- =============================================================================
-- TABEL TAMBAHAN BERDASARKAN QUERY SQL PADA SOURCE CODE JAVA
-- =============================================================================

CREATE TABLE IF NOT EXISTS `satu_sehat_account` (
  `no_rawat` varchar(17) NOT NULL,
  `id_account` varchar(80) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_allergy` (
  `no_rawat` varchar(17) NOT NULL,
  `allergy_code` varchar(50) NOT NULL DEFAULT '',
  `id_allergy` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `allergy_code`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_allergyintolerance` (
  `no_rawat` varchar(17) NOT NULL,
  `id_allergy` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_composition` (
  `no_rawat` varchar(17) NOT NULL,
  `id_composition` varchar(80) NOT NULL,
  `status` varchar(30) DEFAULT 'final',
  `coding_code` varchar(30) DEFAULT NULL,
  `coding_system` varchar(100) DEFAULT 'http://loinc.org',
  `coding_display` varchar(150) DEFAULT NULL,
  `title` varchar(200) DEFAULT NULL,
  `tgl_composition` datetime DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `id_composition`),
  KEY `idx_ssc_coding` (`no_rawat`, `coding_code`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_condition_anc` (
  `no_rawat` varchar(17) NOT NULL,
  `kategori` varchar(50) NOT NULL,
  `kode_snomed` varchar(30) NOT NULL DEFAULT '',
  `kode_icd10` varchar(20) NOT NULL DEFAULT '',
  `nama_kondisi` varchar(200) DEFAULT NULL,
  `id_condition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `kategori`, `kode_snomed`, `kode_icd10`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_general_consent` (
  `no_surat` varchar(30) NOT NULL,
  `no_rawat` varchar(17) DEFAULT NULL,
  `id_consent` varchar(80) DEFAULT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  `tgl_kirim` datetime DEFAULT NULL,
  PRIMARY KEY (`no_surat`),
  KEY `idx_ssgc_rawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_imagingstudy` (
  `no_rawat` varchar(17) NOT NULL,
  `id_studies` varchar(100) NOT NULL DEFAULT '',
  `id_series` varchar(100) NOT NULL DEFAULT '',
  `id_imagingstudy` varchar(80) DEFAULT NULL,
  `noorder` varchar(30) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `id_studies`, `id_series`),
  KEY `idx_ssis_noorder` (`noorder`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_laporan_anestesi` (
  `no_rawat` varchar(17) NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_laporan_eswl` (
  `no_rawat` varchar(17) NOT NULL,
  `mulai` datetime NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `mulai`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_laporan_tindakan` (
  `no_rawat` varchar(17) NOT NULL,
  `tanggal` datetime NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_mapping_diet` (
  `kd_diet` varchar(10) NOT NULL,
  `kode_snomed` varchar(30) DEFAULT NULL,
  `display_snomed` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`kd_diet`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_nutrition_order` (
  `no_rawat` varchar(17) NOT NULL,
  `tanggal` date NOT NULL,
  `id_nutrition_order` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`, `tanggal`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_observation` (
  `no_rawat` varchar(17) NOT NULL,
  `id_observation` varchar(80) NOT NULL,
  PRIMARY KEY (`no_rawat`, `id_observation`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_pasien` (
  `no_rkm_medis` varchar(15) NOT NULL,
  `id_pasien` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`no_rkm_medis`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_provenance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `no_rawat` varchar(17) NOT NULL,
  `jenis_dokumen` varchar(100) NOT NULL,
  `target_ref` varchar(120) NOT NULL,
  `id_provenance` varchar(80) DEFAULT NULL,
  `task_uuid` varchar(80) DEFAULT NULL,
  `status_tte` varchar(40) DEFAULT NULL,
  `id_practitioner` varchar(50) DEFAULT NULL,
  `peran` varchar(50) DEFAULT NULL,
  `urutan` int DEFAULT 1,
  `id_provenance_sebelumnya` varchar(80) DEFAULT NULL,
  `trace_id` varchar(100) DEFAULT NULL,
  `version_id` varchar(50) DEFAULT NULL,
  `version_id_terkini` varchar(50) DEFAULT NULL,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_ssp_rawat_target` (`no_rawat`, `target_ref`),
  KEY `idx_ssp_task` (`task_uuid`),
  KEY `idx_ssp_prov` (`id_provenance`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_provenance_bundle` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dibuat_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `jenis_kiriman` varchar(50) DEFAULT NULL,
  `no_rawat` varchar(17) DEFAULT NULL,
  `task_uuid` varchar(80) DEFAULT NULL,
  `id_practitioner` varchar(50) DEFAULT NULL,
  `jml_dokumen` int DEFAULT 0,
  `http_status` int DEFAULT 0,
  `berhasil` tinyint(1) DEFAULT 0,
  `request_json` longtext,
  `response_json` longtext,
  `galat` text,
  PRIMARY KEY (`id`),
  KEY `idx_sspb_rawat` (`no_rawat`),
  KEY `idx_sspb_task` (`task_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_qr_telaah_farmasi` (
  `no_resep` varchar(20) NOT NULL,
  `id_questionnaireresponse` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_resep`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_questionnaireresponse` (
  `no_rawat` varchar(17) NOT NULL,
  `id_questionnaireresponse` varchar(80) DEFAULT NULL,
  `tgl_perawatan` date NOT NULL,
  `jam` time NOT NULL,
  PRIMARY KEY (`no_rawat`, `tgl_perawatan`, `jam`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_ref_allergy` (
  `kode` varchar(50) NOT NULL,
  `display` varchar(200) DEFAULT NULL,
  `system` varchar(150) DEFAULT NULL,
  `kategori` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`kode`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_ref_allergy_reaction` (
  `kode` varchar(50) NOT NULL,
  `display` varchar(200) DEFAULT NULL,
  `system` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`kode`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_resep_pulang` (
  `no_rawat` varchar(17) NOT NULL,
  `id_documentreference` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_rme_rawat_inap` (
  `no_rawat` varchar(17) NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_rme_rawat_jalan` (
  `no_rawat` varchar(17) NOT NULL,
  `id_composition` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_servicerequest_spri` (
  `no_surat` varchar(30) NOT NULL,
  `no_rawat` varchar(17) DEFAULT NULL,
  `id_servicerequest` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_surat`),
  KEY `idx_ss_sr_spri_rawat` (`no_rawat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_spri` (
  `no_surat` varchar(30) NOT NULL,
  `id_servicerequest` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`no_surat`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_task_webhook` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event` varchar(100) DEFAULT NULL,
  `payload` longtext,
  `diproses` tinyint(1) NOT NULL DEFAULT 0,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_sstw_diproses` (`diproses`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `satu_sehat_tte_model` (
  `id` int NOT NULL AUTO_INCREMENT,
  `jenis_dokumen` varchar(100) NOT NULL,
  `urutan` int NOT NULL DEFAULT 1,
  `peran` varchar(50) DEFAULT NULL,
  `kategori_penanda` varchar(50) DEFAULT NULL,
  `wajib` tinyint(1) DEFAULT 1,
  PRIMARY KEY (`id`),
  KEY `idx_sstm_jenis` (`jenis_dokumen`, `urutan`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;
