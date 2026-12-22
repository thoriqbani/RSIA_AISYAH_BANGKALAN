-- =====================================================================
-- Tabel log upload hasil radiologi/USG non-DICOM (JPG/PNG -> DICOM Orthanc)
-- Jalankan di database SIMRS Khanza sebelum memakai DlgInputHasilRadiologiLuar
-- Hak akses menggunakan privilege existing: satu_sehat_kirim_imagingstudy / periksa_radiologi
-- (tidak perlu ALTER TABLE user)
-- =====================================================================

CREATE TABLE IF NOT EXISTS `radiologi_hasil_luar` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `no_rawat` varchar(17) NOT NULL,
  `no_rkm_medis` varchar(15) NOT NULL,
  `nm_pasien` varchar(50) NOT NULL,
  `jenis_pemeriksaan` enum('Radiologi','USG') NOT NULL DEFAULT 'USG',
  `modality` varchar(5) NOT NULL DEFAULT 'US',
  `nama_pemeriksaan` varchar(100) DEFAULT NULL,
  `tgl_periksa` date NOT NULL,
  `sumber_hasil` enum('Internal RS','Rujukan Luar') NOT NULL DEFAULT 'Internal RS',
  `asal_faskes` varchar(100) DEFAULT NULL,
  `lokasi_gambar` varchar(150) NOT NULL,
  `status_konversi` enum('Belum','Sukses','Gagal') NOT NULL DEFAULT 'Belum',
  `orthanc_instance_id` varchar(100) DEFAULT NULL,
  `keterangan_error` text,
  `tgl_input` datetime NOT NULL,
  `user_input` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `no_rawat` (`no_rawat`),
  CONSTRAINT `radiologi_hasil_luar_ibfk_1` FOREIGN KEY (`no_rawat`) REFERENCES `reg_periksa` (`no_rawat`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1;
