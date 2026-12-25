-- Patch Imunisasi & Vaksin (Tab Imunisasi Ralan/Ranap, Penolakan Vaksin, Observasi KIPI, & SatuSehat)
-- Aman dijalankan berulang (idempotent; memeriksa information_schema sebelum ALTER TABLE).

-- 1. Kolom tambahan pada master_imunisasi (default takaran/rute/lokasi, status aktif, & mapping SatuSehat)
SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN aktif TINYINT(1) NOT NULL DEFAULT 1','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='aktif');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN dosis_volume_default DECIMAL(10,2) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='dosis_volume_default');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN dosis_satuan_default VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='dosis_satuan_default');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN rute_default VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='rute_default');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN lokasi_default VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='lokasi_default');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN vaksin_code VARCHAR(30) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='vaksin_code');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN vaksin_system VARCHAR(150) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='vaksin_system');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE master_imunisasi ADD COLUMN vaksin_display VARCHAR(150) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='master_imunisasi' AND column_name='vaksin_display');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2. Kolom tindakan & SatuSehat pada riwayat_imunisasi
SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN no_rawat VARCHAR(17) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='no_rawat');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN tgl_imunisasi DATE NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='tgl_imunisasi');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN jam_imunisasi TIME NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='jam_imunisasi');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN berat_badan VARCHAR(10) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='berat_badan');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN tb VARCHAR(10) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='tb');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN panjang_badan VARCHAR(10) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='panjang_badan');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN kd_dokter VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='kd_dokter');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN nm_dokter VARCHAR(50) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='nm_dokter');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN nip_dokter VARCHAR(30) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='nip_dokter');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN kd_perawat VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='kd_perawat');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN nm_perawat VARCHAR(50) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='nm_perawat');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN status_kirim TINYINT(1) NOT NULL DEFAULT 0','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='status_kirim');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN id_immunization VARCHAR(64) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='id_immunization');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN satusehat_id VARCHAR(64) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='satusehat_id');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN user VARCHAR(30) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='user');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN dosis_volume DECIMAL(10,2) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='dosis_volume');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN dosis_satuan VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='dosis_satuan');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN rute VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='rute');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN lokasi_suntik VARCHAR(20) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='lokasi_suntik');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN no_lot VARCHAR(40) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='no_lot');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN tgl_expired DATE NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='tgl_expired');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD COLUMN produsen VARCHAR(60) NULL','SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='produsen');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s=(SELECT IF(COUNT(*)=0,"ALTER TABLE riwayat_imunisasi ADD COLUMN sumber ENUM('TINDAKAN','ANAMNESIS') NOT NULL DEFAULT 'TINDAKAN'",'SELECT 1') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND column_name='sumber');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx=(SELECT IF(COUNT(*)=0,'ALTER TABLE riwayat_imunisasi ADD KEY idx_sumber (sumber)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='riwayat_imunisasi' AND index_name='idx_sumber');
PREPARE st_idx FROM @idx; EXECUTE st_idx; DEALLOCATE PREPARE st_idx;

-- Backfill data historis yang diinput lewat popup Riwayat Imunisasi di Pengkajian Awal Keperawatan Bayi/Anak
UPDATE riwayat_imunisasi
SET sumber = 'ANAMNESIS'
WHERE sumber = 'TINDAKAN'
  AND status_kirim = 0
  AND dosis_volume IS NULL
  AND (dosis_satuan IS NULL OR dosis_satuan = '')
  AND (rute IS NULL OR rute = '')
  AND (lokasi_suntik IS NULL OR lokasi_suntik = '')
  AND (no_lot IS NULL OR no_lot = '')
  AND tgl_expired IS NULL
  AND (produsen IS NULL OR produsen = '')
  AND berat_badan IS NULL
  AND tb IS NULL
  AND panjang_badan IS NULL
  AND (kd_dokter IS NULL OR kd_dokter = '')
  AND (kd_perawat IS NULL OR kd_perawat = '');

-- 3. Tabel penolakan vaksin & observasi pasca-vaksin / KIPI
CREATE TABLE IF NOT EXISTS `imunisasi_penolakan` (
  `no_rawat` varchar(20) NOT NULL,
  `no_rkm_medis` varchar(15) NOT NULL,
  `kode_imunisasi` varchar(3) NOT NULL,
  `no_imunisasi` tinyint NOT NULL DEFAULT 1,
  `tgl_penolakan` date NOT NULL,
  `jam_penolakan` time NOT NULL,
  `alasan_kode` varchar(20) NOT NULL DEFAULT 'PATOBJ',
  `alasan_display` varchar(100) NOT NULL DEFAULT 'Patient objection',
  `alasan_ket` varchar(255) DEFAULT NULL,
  `hubungan_penolak` varchar(30) NOT NULL DEFAULT 'Ibu',
  `nama_penolak` varchar(100) NOT NULL,
  `no_ktp_penolak` varchar(25) DEFAULT NULL,
  `alamat_penolak` varchar(200) DEFAULT NULL,
  `no_telp_penolak` varchar(30) DEFAULT NULL,
  `kd_dokter` varchar(20) DEFAULT NULL,
  `kd_perawat` varchar(20) DEFAULT NULL,
  `id_immunization_ss` varchar(80) DEFAULT NULL,
  `status_kirim` tinyint(1) NOT NULL DEFAULT 0,
  `user_input` varchar(30) DEFAULT NULL,
  PRIMARY KEY (`no_rawat`,`kode_imunisasi`,`no_imunisasi`),
  KEY `idx_penolakan_rm` (`no_rkm_medis`),
  KEY `idx_penolakan_tgl` (`tgl_penolakan`),
  KEY `idx_penolakan_kirim` (`status_kirim`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `imunisasi_observasi` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `no_rawat` varchar(20) NOT NULL,
  `no_rkm_medis` varchar(15) NOT NULL,
  `tgl_observasi` date NOT NULL,
  `jam_observasi` time NOT NULL,
  `kode_imunisasi` varchar(3) DEFAULT NULL,
  `no_imunisasi` tinyint DEFAULT NULL,
  `kode_brng` varchar(15) DEFAULT NULL,
  `no_batch` varchar(40) DEFAULT NULL,
  `durasi_menit` smallint NOT NULL DEFAULT 15,
  `status_kipi` enum('Tidak Ada Reaksi','Ada Reaksi KIPI') NOT NULL DEFAULT 'Tidak Ada Reaksi',
  `gejala_kode` varchar(30) DEFAULT NULL,
  `gejala_display` varchar(150) DEFAULT NULL,
  `td` varchar(20) DEFAULT NULL,
  `nadi` varchar(20) DEFAULT NULL,
  `suhu` varchar(20) DEFAULT NULL,
  `respirasi` varchar(20) DEFAULT NULL,
  `catatan` varchar(500) DEFAULT NULL,
  `tindak_lanjut` varchar(255) DEFAULT NULL,
  `kd_petugas` varchar(20) DEFAULT NULL,
  `id_observation_ss` varchar(80) DEFAULT NULL,
  `id_immunization_ss` varchar(80) DEFAULT NULL,
  `status_kirim` tinyint(1) NOT NULL DEFAULT 0,
  `user_input` varchar(30) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_obs_rawat` (`no_rawat`),
  KEY `idx_obs_rm` (`no_rkm_medis`),
  KEY `idx_obs_tgl` (`tgl_observasi`),
  KEY `idx_obs_kirim` (`status_kirim`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;
