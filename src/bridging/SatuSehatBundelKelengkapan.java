package bridging;

import fungsi.koneksiDB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Pemeriksa Status Kelengkapan Dokumen Bundel SATUSEHAT per Kunjungan Pasien
 * Sesuai Standar Integrasi RME Kemenkes & JKN 2026.
 * RSIA ESTO EBHU
 * 
 * Dioptimalkan dengan Single Query Terpadu (1 kali request ke server database)
 * untuk menghindari query berulang (N+1 roundtrip) dan menjaga performa tetap optimal.
 */
public class SatuSehatBundelKelengkapan {

    /**
     * DTO penyimpan seluruh data kelengkapan bundel dari 1 query terpadu.
     */
    public static class StatusBundel {
        public String noRawat = "";
        public boolean ranap = false;

        // 1. Encounter
        public String idEncounter = "";
        public boolean encounterTerkirim = false;

        // 2. Condition (Diagnosa)
        public int totalDiag = 0;
        public int sentDiag = 0;

        // 3. Procedure (Tindakan)
        public int totalProc = 0;
        public int sentProc = 0;

        // 4. Observation TTV (dukungan multi-pemeriksaan tanpa limit)
        public int jmlPemeriksaanTTV = 0;
        public int adaSuhu = 0, sentSuhu = 0;
        public int adaTensi = 0, sentTensi = 0;
        public int adaNadi = 0, sentNadi = 0;
        public int adaRespirasi = 0, sentRespirasi = 0;
        public int adaSpO2 = 0, sentSpO2 = 0;
        public int adaBB = 0, sentBB = 0;
        public int adaTB = 0, sentTB = 0;
        public int adaGCS = 0, sentGCS = 0;
        public int adaKesadaran = 0, sentKesadaran = 0;
        public int adaLP = 0, sentLP = 0;

        // Backward compatibility
        public String suhu = "";
        public String tensi = "";
        public String nadi = "";
        public String respirasi = "";
        public String spo2 = "";
        public String berat = "";
        public String tinggi = "";
        public boolean isSentSuhu = false;
        public boolean isSentTensi = false;
        public boolean isSentNadi = false;
        public boolean isSentRespirasi = false;
        public boolean isSentSpO2 = false;
        public boolean isSentBB = false;
        public boolean isSentTB = false;

        // 5. Lab PK
        public int labPKOrders = 0;
        public int sentLabPKObs = 0;
        public int sentLabPKDr = 0;

        // 6. Lab MB
        public int labMBOrders = 0;
        public int sentLabMBObs = 0;
        public int sentLabMBDr = 0;

        // 7. Radiologi
        public int radOrders = 0;
        public int sentRadObs = 0;
        public int sentRadDr = 0;

        // Summary Observasi TTV + Lab + Rad
        public int totalObsAda = 0;
        public int totalObsKirim = 0;

        // 8. ClinicalImpression (S) & 9. CarePlan (P)
        public String keluhan = "";
        public boolean sentCI = false;
        public String instruksi = "";
        public boolean sentCP = false;

        // 13. MedicationRequest (Resep)
        public int jmlResep = 0;
        public boolean sentResep = false;

        // 14. Laporan Tindakan (Composition)
        public int jmlTindakan = 0;
        public boolean sentTindakan = false;

        // 15. Laporan Anestesi (Composition)
        public int jmlAnestesi = 0;
        public boolean sentAnestesi = false;

        // 16. Informed Consent / Persetujuan Tindakan
        public int jmlConsent = 0;
        public int sentConsent = 0;

        // 17. Resume Medis (Composition)
        public String idComposition = "";
        public boolean sentResume = false;

        // 18. TTE Resume
        public String statusTTE = "";

        public String getColEncounter() {
            return encounterTerkirim ? "Terkirim" : "Belum";
        }

        public String getColCondition() {
            if (totalDiag == 0) return "-";
            if (sentDiag >= totalDiag && sentDiag > 0) return "Terkirim (" + sentDiag + "/" + totalDiag + ")";
            if (sentDiag > 0) return "Sebagian (" + sentDiag + "/" + totalDiag + ")";
            return "Belum (0/" + totalDiag + ")";
        }

        public String getColProcedure() {
            if (totalProc == 0) return "-";
            if (sentProc >= totalProc && sentProc > 0) return "Terkirim (" + sentProc + "/" + totalProc + ")";
            if (sentProc > 0) return "Sebagian (" + sentProc + "/" + totalProc + ")";
            return "Belum (0/" + totalProc + ")";
        }

        public String getColObservation() {
            if (totalObsAda == 0) return "-";
            if (totalObsKirim >= totalObsAda && totalObsKirim > 0) return "Terkirim (" + totalObsKirim + "/" + totalObsAda + ")";
            if (totalObsKirim > 0) return "Sebagian (" + totalObsKirim + "/" + totalObsAda + ")";
            return "Belum (0/" + totalObsAda + ")";
        }

        public String getColComposition() {
            return sentResume ? "Terkirim" : "Belum";
        }

        public String getStatusBundel() {
            boolean diagOk = (totalDiag == 0 || sentDiag >= totalDiag);
            boolean procOk = (totalProc == 0 || sentProc >= totalProc);
            String colObs = getColObservation();
            boolean obsOk = colObs.equals("-") || colObs.startsWith("Terkirim");

            if (encounterTerkirim && diagOk && procOk && obsOk && sentResume) {
                return "Sudah Terkirim";
            } else if (encounterTerkirim || sentDiag > 0 || sentProc > 0 || colObs.startsWith("Terkirim") || colObs.startsWith("Sebagian") || sentResume) {
                return "Sebagian";
            }
            return "Belum Terkirim";
        }
    }

    /**
     * DTO satu baris pemeriksaan TTV gabungan lintas tabel RME (CPPT Ralan/Ranap, Triase IGD, Asesmen Keperawatan & Medis).
     */
    public static class TtvRow {
        public String status = "";
        public String tglPerawatan = "";
        public String jamRawat = "";
        public String suhu = "";
        public String tensi = "";
        public String nadi = "";
        public String respirasi = "";
        public String spo2 = "";
        public String gcs = "";
        public String kesadaran = "";
        public String tinggi = "";
        public String berat = "";
        public String lp = "";
        public String nip = "";
        public String sumber = "";
        public String bbIfAny() { return berat == null ? "" : berat; }
        public String tbIfAny() { return tinggi == null ? "" : tinggi; }
    }

    /**
     * SQL UNION 14 tabel klinis (9 Ralan/IGD + 5 Ranap) untuk 1 no_rawat (14 parameter ?).
     */
    public static String getUnionTtvSingleVisitSql() {
        return "SELECT 'Ralan' as status, tgl_perawatan, jam_rawat, suhu_tubuh, tensi, nadi, respirasi, spo2, gcs, kesadaran, tinggi, berat, lingkar_perut, nip, 'CPPT Ralan' as src, 1 as prio FROM pemeriksaan_ralan WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(d.tgl_kunjungan), TIME(d.tgl_kunjungan), d.suhu, d.tekanan_darah, d.nadi, d.pernapasan, d.saturasi_o2, d.gcs, d.kesadaran, d.tb, d.bb, '', COALESCE(p1.nik, p2.nik, r.kd_dokter), 'Triase IGD', 2 FROM data_triase_igd d INNER JOIN reg_periksa r ON r.no_rawat=d.no_rawat LEFT JOIN data_triase_igdprimer p1 ON p1.no_rawat=d.no_rawat LEFT JOIN data_triase_igdsekunder p2 ON p2.no_rawat=d.no_rawat WHERE d.no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis IGD', 2 FROM penilaian_medis_igd WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, '', gcs, '', tb, bb, '', nip, 'Asesmen Kep Ralan', 3 FROM penilaian_awal_keperawatan_ralan WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, '', gcs, '', tb, bb, '', nip, 'Asesmen Kep Kebidanan', 3 FROM penilaian_awal_keperawatan_kebidanan WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, '', gcs, '', tb, bb, lp, nip, 'Asesmen Kep Bayi/Anak', 3 FROM penilaian_awal_keperawatan_ralan_bayi WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis Ralan', 2 FROM penilaian_medis_ralan WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis Kandungan', 2 FROM penilaian_medis_ralan_kandungan WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ralan', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis Anak', 2 FROM penilaian_medis_ralan_anak WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ranap', tgl_perawatan, jam_rawat, suhu_tubuh, tensi, nadi, respirasi, spo2, gcs, kesadaran, tinggi, berat, '', nip, 'CPPT Ranap', 1 FROM pemeriksaan_ranap WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ranap', DATE(tanggal), TIME(tanggal), pemeriksaan_suhu, pemeriksaan_td, pemeriksaan_nadi, pemeriksaan_rr, pemeriksaan_spo2, pemeriksaan_gcs, '', pemeriksaan_tb, pemeriksaan_bb, '', nip1, 'Asesmen Kep Ranap', 3 FROM penilaian_awal_keperawatan_ranap WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ranap', DATE(tanggal), TIME(tanggal), pemeriksaan_kebidanan_suhu, pemeriksaan_kebidanan_td, pemeriksaan_kebidanan_nadi, pemeriksaan_kebidanan_rr, pemeriksaan_kebidanan_spo2, pemeriksaan_kebidanan_gcs, '', pemeriksaan_kebidanan_tb, pemeriksaan_kebidanan_bb, '', nip1, 'Asesmen Kep Kebidanan Ranap', 3 FROM penilaian_awal_keperawatan_kebidanan_ranap WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ranap', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis Ranap', 2 FROM penilaian_medis_ranap WHERE no_rawat=? "
             + "UNION ALL "
             + "SELECT 'Ranap', DATE(tanggal), TIME(tanggal), suhu, td, nadi, rr, spo, gcs, kesadaran, tb, bb, '', kd_dokter, 'Asesmen Medis Kandungan Ranap', 2 FROM penilaian_medis_ranap_kandungan WHERE no_rawat=?";
    }

    /**
     * Mengambil seluruh daftar pemeriksaan TTV untuk 1 kunjungan (sudah terdeduplikasi per status, tgl_perawatan, jam_rawat)
     * secara berurutan kronologis.
     */
    public static java.util.List<TtvRow> getDaftarTTV(Connection conn, String noRawat) {
        java.util.List<TtvRow> list = new java.util.ArrayList<>();
        if (noRawat == null || noRawat.trim().isEmpty()) return list;
        String sql = "SELECT status, tgl_perawatan, jam_rawat, "
            + "MAX(CASE WHEN suhu_tubuh NOT IN ('','-','0') THEN suhu_tubuh ELSE '' END) AS suhu_tubuh, "
            + "MAX(CASE WHEN tensi NOT IN ('','-','0') THEN tensi ELSE '' END) AS tensi, "
            + "MAX(CASE WHEN nadi NOT IN ('','-','0') THEN nadi ELSE '' END) AS nadi, "
            + "MAX(CASE WHEN respirasi NOT IN ('','-','0') THEN respirasi ELSE '' END) AS respirasi, "
            + "MAX(CASE WHEN spo2 NOT IN ('','-','0') THEN spo2 ELSE '' END) AS spo2, "
            + "MAX(CASE WHEN gcs NOT IN ('','-','0') THEN gcs ELSE '' END) AS gcs, "
            + "MAX(CASE WHEN kesadaran NOT IN ('','-') THEN kesadaran ELSE '' END) AS kesadaran, "
            + "MAX(CASE WHEN tinggi NOT IN ('','-','0') THEN tinggi ELSE '' END) AS tinggi, "
            + "MAX(CASE WHEN berat NOT IN ('','-','0') THEN berat ELSE '' END) AS berat, "
            + "MAX(CASE WHEN lingkar_perut NOT IN ('','-','0') THEN lingkar_perut ELSE '' END) AS lingkar_perut, "
            + "SUBSTRING_INDEX(GROUP_CONCAT(CASE WHEN nip NOT IN ('','-') THEN nip ELSE NULL END ORDER BY prio ASC SEPARATOR '|'), '|', 1) AS nip, "
            + "GROUP_CONCAT(DISTINCT src ORDER BY prio ASC SEPARATOR ', ') AS sumber "
            + "FROM (" + getUnionTtvSingleVisitSql() + ") u "
            + "GROUP BY status, tgl_perawatan, jam_rawat "
            + "ORDER BY tgl_perawatan ASC, jam_rawat ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 14; i++) {
                ps.setString(i, noRawat.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TtvRow row = new TtvRow();
                    row.status = rs.getString("status");
                    row.tglPerawatan = rs.getString("tgl_perawatan");
                    row.jamRawat = rs.getString("jam_rawat");
                    row.suhu = rs.getString("suhu_tubuh") != null ? rs.getString("suhu_tubuh").trim() : "";
                    row.tensi = rs.getString("tensi") != null ? rs.getString("tensi").trim() : "";
                    row.nadi = rs.getString("nadi") != null ? rs.getString("nadi").trim() : "";
                    row.respirasi = rs.getString("respirasi") != null ? rs.getString("respirasi").trim() : "";
                    row.spo2 = rs.getString("spo2") != null ? rs.getString("spo2").trim() : "";
                    row.gcs = rs.getString("gcs") != null ? rs.getString("gcs").trim() : "";
                    row.kesadaran = rs.getString("kesadaran") != null ? rs.getString("kesadaran").trim() : "";
                    row.tinggi = rs.getString("tinggi") != null ? rs.getString("tinggi").trim() : "";
                    row.berat = rs.getString("berat") != null ? rs.getString("berat").trim() : "";
                    row.lp = rs.getString("lingkar_perut") != null ? rs.getString("lingkar_perut").trim() : "";
                    row.nip = rs.getString("nip") != null ? rs.getString("nip").trim() : "";
                    row.sumber = rs.getString("sumber") != null ? rs.getString("sumber").trim() : "";
                    if (!row.suhu.isEmpty() || !row.tensi.isEmpty() || !row.nadi.isEmpty() || !row.respirasi.isEmpty()
                            || !row.spo2.isEmpty() || !row.gcs.isEmpty() || !row.kesadaran.isEmpty()
                            || !row.tinggi.isEmpty() || !row.berat.isEmpty() || !row.lp.isEmpty()) {
                        list.add(row);
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Error SatuSehatBundelKelengkapan.getDaftarTTV: " + e.getMessage());
        }
        return list;
    }

    /**
     * Mengambil seluruh status kelengkapan bundel SATUSEHAT dalam 1 kali query optimal.
     */
    public static StatusBundel getStatus(String noRawat, boolean ranap) {
        StatusBundel d = new StatusBundel();
        d.noRawat = (noRawat == null ? "" : noRawat.trim());
        d.ranap = ranap;
        if (d.noRawat.isEmpty()) return d;

        String tbl = ranap ? "pemeriksaan_ranap" : "pemeriksaan_ralan";
        String sql = "SELECT "
            // 1. Encounter
            + "(SELECT id_encounter FROM satu_sehat_encounter WHERE no_rawat=? LIMIT 1) AS id_encounter, "
            // 2. Condition (Diagnosa)
            + "(SELECT count(kd_penyakit) FROM diagnosa_pasien WHERE no_rawat=?) AS jml_diag, "
            + "(SELECT count(kd_penyakit) FROM satu_sehat_condition WHERE no_rawat=?) AS sent_diag, "
            // 3. Procedure (Tindakan)
            + "(SELECT count(kode) FROM prosedur_pasien WHERE no_rawat=?) AS jml_proc, "
            + "(SELECT count(kode) FROM satu_sehat_procedure WHERE no_rawat=?) AS sent_proc, "
            // 4. Observation TTV - Data RME gabungan seluruh tabel klinis (tanpa limit, ralan + ranap + triase + asesmen)
            + "IFNULL(ttv.jml_pemeriksaan, 0) AS jml_pemeriksaan_ttv, "
            + "IFNULL(ttv.ada_suhu, 0) AS ada_suhu, "
            + "IFNULL(ttv.ada_tensi, 0) AS ada_tensi, "
            + "IFNULL(ttv.ada_nadi, 0) AS ada_nadi, "
            + "IFNULL(ttv.ada_respirasi, 0) AS ada_respirasi, "
            + "IFNULL(ttv.ada_spo2, 0) AS ada_spo2, "
            + "IFNULL(ttv.ada_bb, 0) AS ada_bb, "
            + "IFNULL(ttv.ada_tb, 0) AS ada_tb, "
            + "IFNULL(ttv.ada_gcs, 0) AS ada_gcs, "
            + "IFNULL(ttv.ada_kesadaran, 0) AS ada_kesadaran, "
            + "IFNULL(ttv.ada_lp, 0) AS ada_lp, "
            // 4b. Observation TTV - Status Terkirim di SATUSEHAT
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvsuhu WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_suhu, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvtensi WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_tensi, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvnadi WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_nadi, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvrespirasi WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_respirasi, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvspo2 WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_spo2, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvbb WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_bb, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvtb WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_tb, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvgcs WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_gcs, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvkesadaran WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_kesadaran, "
            + "(SELECT count(no_rawat) FROM satu_sehat_observationttvlp WHERE no_rawat=? AND ifnull(id_observation,'')!='') AS sent_lp, "
            // 5. Lab PK
            + "(SELECT count(p.id_template) FROM permintaan_detail_permintaan_lab p INNER JOIN permintaan_lab pl ON p.noorder=pl.noorder WHERE pl.no_rawat=?) AS lab_pk_req, "
            + "(SELECT count(dp.id_template) FROM detail_periksa_lab dp INNER JOIN periksa_lab pl ON dp.no_rawat=pl.no_rawat AND dp.kd_jenis_prw=pl.kd_jenis_prw AND dp.tgl_periksa=pl.tgl_periksa AND dp.jam=pl.jam WHERE pl.no_rawat=? AND pl.kategori='PK') AS lab_pk_detail, "
            + "(SELECT count(kd_jenis_prw) FROM periksa_lab WHERE no_rawat=? AND kategori='PK') AS lab_pk_periksa, "
            + "(SELECT count(o.id_observation) FROM satu_sehat_observation_lab o INNER JOIN permintaan_lab pl ON o.noorder=pl.noorder WHERE pl.no_rawat=? AND ifnull(o.id_observation,'')!='') AS sent_lab_pk_obs, "
            + "(SELECT count(dr.id_diagnosticreport) FROM satu_sehat_diagnosticreport_lab dr INNER JOIN permintaan_lab pl ON dr.noorder=pl.noorder WHERE pl.no_rawat=? AND ifnull(dr.id_diagnosticreport,'')!='') AS sent_lab_pk_dr, "
            // 6. Lab MB
            + "(SELECT count(p.id_template) FROM permintaan_detail_permintaan_labmb p INNER JOIN permintaan_labmb pl ON p.noorder=pl.noorder WHERE pl.no_rawat=?) AS lab_mb_req, "
            + "(SELECT count(dp.id_template) FROM detail_periksa_lab dp INNER JOIN periksa_lab pl ON dp.no_rawat=pl.no_rawat AND dp.kd_jenis_prw=pl.kd_jenis_prw AND dp.tgl_periksa=pl.tgl_periksa AND dp.jam=pl.jam WHERE pl.no_rawat=? AND pl.kategori='MB') AS lab_mb_detail, "
            + "(SELECT count(kd_jenis_prw) FROM periksa_lab WHERE no_rawat=? AND kategori='MB') AS lab_mb_periksa, "
            + "(SELECT count(o.id_observation) FROM satu_sehat_observation_lab_mb o INNER JOIN permintaan_labmb pl ON o.noorder=pl.noorder WHERE pl.no_rawat=? AND ifnull(o.id_observation,'')!='') AS sent_lab_mb_obs, "
            + "(SELECT count(dr.id_diagnosticreport) FROM satu_sehat_diagnosticreport_lab_mb dr INNER JOIN permintaan_labmb pl ON dr.noorder=pl.noorder WHERE pl.no_rawat=? AND ifnull(dr.id_diagnosticreport,'')!='') AS sent_lab_mb_dr, "
            // 7. Radiologi
            + "(SELECT count(p.kd_jenis_prw) FROM permintaan_pemeriksaan_radiologi p INNER JOIN permintaan_radiologi pr ON p.noorder=pr.noorder WHERE pr.no_rawat=?) AS rad_req, "
            + "(SELECT count(kd_jenis_prw) FROM periksa_radiologi WHERE no_rawat=?) AS rad_periksa, "
            + "(SELECT count(o.id_observation) FROM satu_sehat_observation_radiologi o INNER JOIN permintaan_radiologi pr ON o.noorder=pr.noorder WHERE pr.no_rawat=? AND ifnull(o.id_observation,'')!='') AS sent_rad_obs, "
            + "(SELECT count(dr.id_diagnosticreport) FROM satu_sehat_diagnosticreport_radiologi dr INNER JOIN permintaan_radiologi pr ON dr.noorder=pr.noorder WHERE pr.no_rawat=? AND ifnull(dr.id_diagnosticreport,'')!='') AS sent_rad_dr, "
            // 8. ClinicalImpression & 9. CarePlan
            + "(SELECT keluhan FROM " + tbl + " WHERE no_rawat=? AND keluhan!='' LIMIT 1) AS keluhan, "
            + "(SELECT count(no_rawat) FROM satu_sehat_clinicalimpression WHERE no_rawat=?) AS sent_ci, "
            + "(SELECT instruksi FROM " + tbl + " WHERE no_rawat=? AND instruksi!='' LIMIT 1) AS instruksi, "
            + "(SELECT count(no_rawat) FROM satu_sehat_careplan WHERE no_rawat=?) AS sent_cp, "
            // 13. Resep
            + "(SELECT count(no_rawat) FROM resep_obat WHERE no_rawat=?) AS jml_resep, "
            + "(SELECT count(mr.no_resep) FROM satu_sehat_medicationrequest mr INNER JOIN resep_obat ro ON mr.no_resep=ro.no_resep WHERE ro.no_rawat=?) AS sent_resep, "
            // 14. Laporan Tindakan
            + "(SELECT count(no_rawat) FROM laporan_tindakan WHERE no_rawat=?) AS jml_tindakan, "
            + "(SELECT count(no_rawat) FROM satu_sehat_laporan_tindakan WHERE no_rawat=?) AS sent_tindakan, "
            // 15. Laporan Anestesi
            + "(SELECT count(no_rawat) FROM laporan_anestesi WHERE no_rawat=?) AS jml_anestesi, "
            + "(SELECT count(no_rawat) FROM satu_sehat_laporan_anestesi WHERE no_rawat=?) AS sent_anestesi, "
            // 16. Informed Consent / Persetujuan Tindakan
            + "(SELECT count(no_rawat) FROM persetujuan_penolakan_tindakan WHERE no_rawat=?) AS jml_consent, "
            + "(SELECT count(no_rawat) FROM satu_sehat_persetujuan_penolakan_tindakan WHERE no_rawat=? AND ifnull(id_consent,'')!='') AS sent_consent, "
            // 17. Composition (Dokumen RME / Resume Medis / Triase / Laporan / Informed Consent)
            + "(SELECT id_composition FROM satu_sehat_composition WHERE no_rawat=? AND id_composition!='' LIMIT 1) AS comp_gen, "
            + "(SELECT id_composition FROM satu_sehat_rme_rawat_jalan WHERE no_rawat=? AND id_composition!='' LIMIT 1) AS comp_ralan, "
            + "(SELECT id_composition FROM satu_sehat_rme_rawat_inap WHERE no_rawat=? AND id_composition!='' LIMIT 1) AS comp_ranap, "
            + "(SELECT id_composition FROM satu_sehat_triase_igd WHERE no_rawat=? AND id_composition!='' LIMIT 1) AS comp_igd, "
            + "(SELECT id_composition FROM satu_sehat_laporan_tindakan WHERE no_rawat=? AND id_composition!='' LIMIT 1) AS comp_tindakan, "
            + "(SELECT id_composition FROM satu_sehat_persetujuan_penolakan_tindakan WHERE no_rawat=? AND ifnull(id_composition,'')!='' LIMIT 1) AS comp_consent, "
            // 18. TTE
            + "(SELECT status FROM satu_sehat_tte WHERE no_rawat=? AND (jenis LIKE 'Resume Medis%' OR jenis LIKE '%Consent%') LIMIT 1) AS status_tte "
            + "FROM ("
            + "  SELECT COUNT(*) AS jml_pemeriksaan, "
            + "    SUM(CASE WHEN suhu_tubuh NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_suhu, "
            + "    SUM(CASE WHEN tensi NOT IN ('','-','0') AND tensi LIKE '%/%' THEN 1 ELSE 0 END) AS ada_tensi, "
            + "    SUM(CASE WHEN nadi NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_nadi, "
            + "    SUM(CASE WHEN respirasi NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_respirasi, "
            + "    SUM(CASE WHEN spo2 NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_spo2, "
            + "    SUM(CASE WHEN berat NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_bb, "
            + "    SUM(CASE WHEN tinggi NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_tb, "
            + "    SUM(CASE WHEN gcs NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_gcs, "
            + "    SUM(CASE WHEN kesadaran NOT IN ('','-') THEN 1 ELSE 0 END) AS ada_kesadaran, "
            + "    SUM(CASE WHEN lingkar_perut NOT IN ('','-','0') THEN 1 ELSE 0 END) AS ada_lp "
            + "  FROM ("
            + "    SELECT status, tgl_perawatan, jam_rawat, "
            + "      MAX(CASE WHEN suhu_tubuh NOT IN ('','-','0') THEN suhu_tubuh ELSE '' END) AS suhu_tubuh, "
            + "      MAX(CASE WHEN tensi NOT IN ('','-','0') THEN tensi ELSE '' END) AS tensi, "
            + "      MAX(CASE WHEN nadi NOT IN ('','-','0') THEN nadi ELSE '' END) AS nadi, "
            + "      MAX(CASE WHEN respirasi NOT IN ('','-','0') THEN respirasi ELSE '' END) AS respirasi, "
            + "      MAX(CASE WHEN spo2 NOT IN ('','-','0') THEN spo2 ELSE '' END) AS spo2, "
            + "      MAX(CASE WHEN berat NOT IN ('','-','0') THEN berat ELSE '' END) AS berat, "
            + "      MAX(CASE WHEN tinggi NOT IN ('','-','0') THEN tinggi ELSE '' END) AS tinggi, "
            + "      MAX(CASE WHEN gcs NOT IN ('','-','0') THEN gcs ELSE '' END) AS gcs, "
            + "      MAX(CASE WHEN kesadaran NOT IN ('','-') THEN kesadaran ELSE '' END) AS kesadaran, "
            + "      MAX(CASE WHEN lingkar_perut NOT IN ('','-','0') THEN lingkar_perut ELSE '' END) AS lingkar_perut "
            + "    FROM (" + getUnionTtvSingleVisitSql() + ") u "
            + "    GROUP BY status, tgl_perawatan, jam_rawat"
            + "  ) dedup"
            + ") ttv";

        try {
            Connection conn = koneksiDB.condb();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 1; i <= 62; i++) {
                    ps.setString(i, d.noRawat);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        d.idEncounter = rs.getString("id_encounter");
                        if (d.idEncounter == null) d.idEncounter = "";
                        d.encounterTerkirim = !d.idEncounter.trim().isEmpty();

                        d.totalDiag = rs.getInt("jml_diag");
                        d.sentDiag = rs.getInt("sent_diag");

                        d.totalProc = rs.getInt("jml_proc");
                        d.sentProc = rs.getInt("sent_proc");

                        d.jmlPemeriksaanTTV = rs.getInt("jml_pemeriksaan_ttv");
                        d.adaSuhu = rs.getInt("ada_suhu");
                        d.sentSuhu = rs.getInt("sent_suhu");
                        d.adaTensi = rs.getInt("ada_tensi");
                        d.sentTensi = rs.getInt("sent_tensi");
                        d.adaNadi = rs.getInt("ada_nadi");
                        d.sentNadi = rs.getInt("sent_nadi");
                        d.adaRespirasi = rs.getInt("ada_respirasi");
                        d.sentRespirasi = rs.getInt("sent_respirasi");
                        d.adaSpO2 = rs.getInt("ada_spo2");
                        d.sentSpO2 = rs.getInt("sent_spo2");
                        d.adaBB = rs.getInt("ada_bb");
                        d.sentBB = rs.getInt("sent_bb");
                        d.adaTB = rs.getInt("ada_tb");
                        d.sentTB = rs.getInt("sent_tb");
                        d.adaGCS = rs.getInt("ada_gcs");
                        d.sentGCS = rs.getInt("sent_gcs");
                        d.adaKesadaran = rs.getInt("ada_kesadaran");
                        d.sentKesadaran = rs.getInt("sent_kesadaran");
                        d.adaLP = rs.getInt("ada_lp");
                        d.sentLP = rs.getInt("sent_lp");

                        // Backward compatibility fields
                        d.suhu = d.adaSuhu > 0 ? String.valueOf(d.adaSuhu) : "";
                        d.tensi = d.adaTensi > 0 ? String.valueOf(d.adaTensi) : "";
                        d.nadi = d.adaNadi > 0 ? String.valueOf(d.adaNadi) : "";
                        d.respirasi = d.adaRespirasi > 0 ? String.valueOf(d.adaRespirasi) : "";
                        d.spo2 = d.adaSpO2 > 0 ? String.valueOf(d.adaSpO2) : "";
                        d.berat = d.adaBB > 0 ? String.valueOf(d.adaBB) : "";
                        d.tinggi = d.adaTB > 0 ? String.valueOf(d.adaTB) : "";
                        d.isSentSuhu = d.sentSuhu >= d.adaSuhu && d.adaSuhu > 0;
                        d.isSentTensi = d.sentTensi >= d.adaTensi && d.adaTensi > 0;
                        d.isSentNadi = d.sentNadi >= d.adaNadi && d.adaNadi > 0;
                        d.isSentRespirasi = d.sentRespirasi >= d.adaRespirasi && d.adaRespirasi > 0;
                        d.isSentSpO2 = d.sentSpO2 >= d.adaSpO2 && d.adaSpO2 > 0;
                        d.isSentBB = d.sentBB >= d.adaBB && d.adaBB > 0;
                        d.isSentTB = d.sentTB >= d.adaTB && d.adaTB > 0;

                        // Lab PK
                        d.labPKOrders = rs.getInt("lab_pk_req");
                        if (d.labPKOrders == 0) d.labPKOrders = rs.getInt("lab_pk_detail");
                        if (d.labPKOrders == 0) d.labPKOrders = rs.getInt("lab_pk_periksa");
                        d.sentLabPKObs = rs.getInt("sent_lab_pk_obs");
                        d.sentLabPKDr = rs.getInt("sent_lab_pk_dr");

                        // Lab MB
                        d.labMBOrders = rs.getInt("lab_mb_req");
                        if (d.labMBOrders == 0) d.labMBOrders = rs.getInt("lab_mb_detail");
                        if (d.labMBOrders == 0) d.labMBOrders = rs.getInt("lab_mb_periksa");
                        d.sentLabMBObs = rs.getInt("sent_lab_mb_obs");
                        d.sentLabMBDr = rs.getInt("sent_lab_mb_dr");

                        // Radiologi
                        d.radOrders = rs.getInt("rad_req");
                        if (d.radOrders == 0) d.radOrders = rs.getInt("rad_periksa");
                        d.sentRadObs = rs.getInt("sent_rad_obs");
                        d.sentRadDr = rs.getInt("sent_rad_dr");

                        // Hitung total observasi TTV (tanpa limit, semua pemeriksaan dihitung)
                        if (d.adaSuhu > 0) { d.totalObsAda += d.adaSuhu; d.totalObsKirim += Math.min(d.sentSuhu, d.adaSuhu); }
                        if (d.adaTensi > 0) { d.totalObsAda += d.adaTensi; d.totalObsKirim += Math.min(d.sentTensi, d.adaTensi); }
                        if (d.adaNadi > 0) { d.totalObsAda += d.adaNadi; d.totalObsKirim += Math.min(d.sentNadi, d.adaNadi); }
                        if (d.adaRespirasi > 0) { d.totalObsAda += d.adaRespirasi; d.totalObsKirim += Math.min(d.sentRespirasi, d.adaRespirasi); }
                        if (d.adaSpO2 > 0) { d.totalObsAda += d.adaSpO2; d.totalObsKirim += Math.min(d.sentSpO2, d.adaSpO2); }
                        if (d.adaBB > 0) { d.totalObsAda += d.adaBB; d.totalObsKirim += Math.min(d.sentBB, d.adaBB); }
                        if (d.adaTB > 0) { d.totalObsAda += d.adaTB; d.totalObsKirim += Math.min(d.sentTB, d.adaTB); }
                        if (d.adaGCS > 0) { d.totalObsAda += d.adaGCS; d.totalObsKirim += Math.min(d.sentGCS, d.adaGCS); }
                        if (d.adaKesadaran > 0) { d.totalObsAda += d.adaKesadaran; d.totalObsKirim += Math.min(d.sentKesadaran, d.adaKesadaran); }
                        if (d.adaLP > 0) { d.totalObsAda += d.adaLP; d.totalObsKirim += Math.min(d.sentLP, d.adaLP); }

                        if (d.labPKOrders > 0) {
                            d.totalObsAda += d.labPKOrders;
                            d.totalObsKirim += d.sentLabPKObs;
                        }
                        if (d.labMBOrders > 0) {
                            d.totalObsAda += d.labMBOrders;
                            d.totalObsKirim += d.sentLabMBObs;
                        }
                        if (d.radOrders > 0) {
                            d.totalObsAda += d.radOrders;
                            d.totalObsKirim += d.sentRadObs;
                        }

                        // ClinicalImpression & CarePlan
                        d.keluhan = rs.getString("keluhan"); if (d.keluhan == null) d.keluhan = "";
                        d.sentCI = rs.getInt("sent_ci") > 0;
                        d.instruksi = rs.getString("instruksi"); if (d.instruksi == null) d.instruksi = "";
                        d.sentCP = rs.getInt("sent_cp") > 0;

                        // Resep
                        d.jmlResep = rs.getInt("jml_resep");
                        d.sentResep = rs.getInt("sent_resep") > 0;

                        // Laporan Tindakan
                        d.jmlTindakan = rs.getInt("jml_tindakan");
                        d.sentTindakan = rs.getInt("sent_tindakan") > 0;

                        // Laporan Anestesi
                        d.jmlAnestesi = rs.getInt("jml_anestesi");
                        d.sentAnestesi = rs.getInt("sent_anestesi") > 0;

                        // Informed Consent
                        d.jmlConsent = rs.getInt("jml_consent");
                        d.sentConsent = rs.getInt("sent_consent");

                        // Composition
                        String cg = rs.getString("comp_gen");
                        String cra = rs.getString("comp_ralan");
                        String cri = rs.getString("comp_ranap");
                        String cigd = rs.getString("comp_igd");
                        String ctin = rs.getString("comp_tindakan");
                        String ccon = rs.getString("comp_consent");

                        if (cg != null && !cg.trim().isEmpty()) d.idComposition = cg.trim();
                        else if (cra != null && !cra.trim().isEmpty()) d.idComposition = cra.trim();
                        else if (cri != null && !cri.trim().isEmpty()) d.idComposition = cri.trim();
                        else if (cigd != null && !cigd.trim().isEmpty()) d.idComposition = cigd.trim();
                        else if (ctin != null && !ctin.trim().isEmpty()) d.idComposition = ctin.trim();
                        else if (ccon != null && !ccon.trim().isEmpty()) d.idComposition = ccon.trim();

                        d.sentResume = !d.idComposition.isEmpty();

                        // TTE
                        d.statusTTE = rs.getString("status_tte");
                        if (d.statusTTE == null) d.statusTTE = "";
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Error SatuSehatBundelKelengkapan.getStatus: " + e.getMessage());
        }

        return d;
    }

    /**
     * Cek status ringkas Observation (TTV, Lab PK, Lab MB, Radiologi).
     * Mengembalikan: "Terkirim (X/Y)", "Sebagian (X/Y)", "Belum (0/Y)", atau "-"
     * Menggunakan hasil 1 query optimal.
     */
    public static String cekStatusObservation(String noRawat, boolean ranap) {
        if (noRawat == null || noRawat.trim().isEmpty()) return "-";
        return getStatus(noRawat, ranap).getColObservation();
    }

    /**
     * Menghasilkan teks ringkasan status kelengkapan 17 komponen bundel SATUSEHAT
     * per kunjungan pasien dengan tepat 1 query ke server database.
     */
    public static String ringkas(String noRawat, boolean ranap) {
        if (noRawat == null || noRawat.trim().isEmpty()) {
            return "Pilih kunjungan di tabel untuk melihat status detail.";
        }

        StatusBundel d = getStatus(noRawat, ranap);
        StringBuilder sb = new StringBuilder();
        int kurang = 0;

        try {
            // 1. Encounter
            if (d.encounterTerkirim) {
                sb.append(" [v] Encounter (terkirim)\n");
            } else {
                sb.append(" [ ] Encounter (belum terkirim)\n");
                kurang++;
            }

            // 2. Condition (Diagnosa)
            if (d.totalDiag == 0) {
                sb.append(" [ ] Condition (belum ada diagnosa di RME)\n");
                kurang++;
            } else {
                if (d.sentDiag >= d.totalDiag && d.sentDiag > 0) {
                    sb.append(" [v] Condition (").append(d.sentDiag).append("/").append(d.totalDiag).append(" terkirim)\n");
                } else if (d.sentDiag > 0) {
                    sb.append(" [ ] Condition (").append(d.sentDiag).append("/").append(d.totalDiag).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Condition (belum terkirim)\n");
                    kurang++;
                }
            }

            // 3. Procedure (Tindakan)
            if (d.totalProc == 0) {
                sb.append("  -  Procedure (prosedur) (tidak ada data)\n");
            } else {
                if (d.sentProc >= d.totalProc && d.sentProc > 0) {
                    sb.append(" [v] Procedure (").append(d.sentProc).append("/").append(d.totalProc).append(" terkirim)\n");
                } else if (d.sentProc > 0) {
                    sb.append(" [ ] Procedure (").append(d.sentProc).append("/").append(d.totalProc).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Procedure (belum terkirim)\n");
                    kurang++;
                }
            }

            // 4. Observation TTV (Suhu, Tensi, Nadi, Respirasi, SpO2, BB, TB, GCS, Kesadaran, LP - tanpa limit)
            try {
                Connection cTtv = koneksiDB.condb();
                java.util.List<TtvRow> listTtv = getDaftarTTV(cTtv, d.noRawat);
                if (!listTtv.isEmpty()) {
                    sb.append(" --- Daftar Pemeriksaan TTV (").append(listTtv.size()).append(" waktu pemeriksaan) ---\n");
                    int idxTtv = 1;
                    for (TtvRow tr : listTtv) {
                        sb.append("   ").append(idxTtv++).append(". [").append(tr.status).append("] ")
                          .append(tr.tglPerawatan).append(" ").append(tr.jamRawat)
                          .append(" (").append(tr.sumber).append("):");
                        if (!tr.tensi.isEmpty()) sb.append(" TD=").append(tr.tensi);
                        if (!tr.nadi.isEmpty()) sb.append(" N=").append(tr.nadi);
                        if (!tr.respirasi.isEmpty()) sb.append(" RR=").append(tr.respirasi);
                        if (!tr.suhu.isEmpty()) sb.append(" S=").append(tr.suhu);
                        if (!tr.spo2.isEmpty()) sb.append(" SpO2=").append(tr.spo2);
                        if (!tr.bbIfAny().isEmpty()) sb.append(" BB=").append(tr.berat);
                        if (!tr.tbIfAny().isEmpty()) sb.append(" TB=").append(tr.tinggi);
                        if (!tr.gcs.isEmpty()) sb.append(" GCS=").append(tr.gcs);
                        if (!tr.lp.isEmpty()) sb.append(" LP=").append(tr.lp);
                        sb.append("\n");
                    }
                }
            } catch (Exception ignored) {}
            kurang += formatTtvItem(sb, "Suhu", d.adaSuhu, d.sentSuhu);
            kurang += formatTtvItem(sb, "Tensi", d.adaTensi, d.sentTensi);
            kurang += formatTtvItem(sb, "Nadi", d.adaNadi, d.sentNadi);
            kurang += formatTtvItem(sb, "Respirasi", d.adaRespirasi, d.sentRespirasi);
            kurang += formatTtvItem(sb, "SpO2", d.adaSpO2, d.sentSpO2);
            kurang += formatTtvItem(sb, "BB", d.adaBB, d.sentBB);
            kurang += formatTtvItem(sb, "TB", d.adaTB, d.sentTB);
            if (d.adaGCS > 0) kurang += formatTtvItem(sb, "GCS", d.adaGCS, d.sentGCS);
            if (d.adaKesadaran > 0) kurang += formatTtvItem(sb, "Kesadaran", d.adaKesadaran, d.sentKesadaran);
            if (d.adaLP > 0) kurang += formatTtvItem(sb, "Lingkar Perut", d.adaLP, d.sentLP);

            // 4b. Status Obstetri & Antenatal Care (ANC)
            try {
                Connection c = koneksiDB.condb();
                int adaDataANC = 0;
                int sentANC = 0;
                try (PreparedStatement psCek = c.prepareStatement(
                    "select " +
                    "(select count(no_rawat) from penilaian_awal_keperawatan_kebidanan where no_rawat=?) + " +
                    "(select count(no_rawat) from penilaian_awal_keperawatan_kebidanan_ranap where no_rawat=?) + " +
                    "(select count(no_rawat) from penilaian_medis_ralan_kandungan where no_rawat=?) + " +
                    "(select count(no_rawat) from penilaian_medis_ranap_kandungan where no_rawat=?) as ada_anc, " +
                    "(select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')!='') as sent_anc"
                )) {
                    psCek.setString(1, d.noRawat);
                    psCek.setString(2, d.noRawat);
                    psCek.setString(3, d.noRawat);
                    psCek.setString(4, d.noRawat);
                    psCek.setString(5, d.noRawat);
                    try (ResultSet rsCek = psCek.executeQuery()) {
                        if (rsCek.next()) {
                            adaDataANC = rsCek.getInt("ada_anc");
                            sentANC = rsCek.getInt("sent_anc");
                        }
                    }
                }
                if (adaDataANC > 0) {
                    if (sentANC > 0) {
                        sb.append(" [v] Status Obstetri / ANC (").append(sentANC).append(" parameter terkirim)\n");
                    } else {
                        sb.append(" [ ] Status Obstetri / ANC (belum terkirim)\n");
                        kurang++;
                    }
                }
            } catch (Exception ignored) {}

            // 4c. Pelayanan Persalinan & Intranatal Care (INC)
            try {
                Connection c = koneksiDB.condb();
                int adaDataINC = 0;
                int sentObsINC = 0;
                String idCompINC = "";
                try (PreparedStatement psInc = c.prepareStatement(
                    "select " +
                    "(select count(no_rawat) from catatan_persalinan where no_rawat=?) + " +
                    "(select count(no_rawat) from penilaian_bayi_baru_lahir where no_rawat=?) + " +
                    "(select count(bbl.no_rawat) from penilaian_bayi_baru_lahir bbl inner join reg_periksa r on r.no_rkm_medis=bbl.no_rkm_medis_ibu where r.no_rawat=?) as ada_inc, " +
                    "(select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and kode_loinc in ('57071-3','9272-6','9274-2','9271-8') and ifnull(id_observation,'')!='') as sent_obs_inc, " +
                    "(select id_composition from satu_sehat_composition where no_rawat=? and (coding_code='57074-7' or title like '%Persalinan%') limit 1) as comp_inc"
                )) {
                    psInc.setString(1, d.noRawat);
                    psInc.setString(2, d.noRawat);
                    psInc.setString(3, d.noRawat);
                    psInc.setString(4, d.noRawat);
                    psInc.setString(5, d.noRawat);
                    try (ResultSet rsInc = psInc.executeQuery()) {
                        if (rsInc.next()) {
                            adaDataINC = rsInc.getInt("ada_inc");
                            sentObsINC = rsInc.getInt("sent_obs_inc");
                            idCompINC = rsInc.getString("comp_inc");
                            if (idCompINC == null) idCompINC = "";
                        }
                    }
                }
                if (adaDataINC > 0) {
                    boolean compSent = !idCompINC.trim().isEmpty();
                    if (compSent && sentObsINC > 0) {
                        sb.append(" [v] Pelayanan Persalinan / INC (Composition & ").append(sentObsINC).append(" Obs terkirim)\n");
                    } else if (compSent) {
                        sb.append(" [v] Pelayanan Persalinan / INC (Composition terkirim)\n");
                    } else if (sentObsINC > 0) {
                        sb.append(" [v] Pelayanan Persalinan / INC (").append(sentObsINC).append(" Obs terkirim)\n");
                    } else {
                        sb.append(" [ ] Pelayanan Persalinan / INC (belum terkirim)\n");
                        kurang++;
                    }
                }
            } catch (Exception ignored) {}

            // 4d. Data Use Case Neonatus (Penilaian BBL & Awal Medis Neonatus)
            try {
                Connection c = koneksiDB.condb();
                int adaNeo = 0;
                int sentNeo = 0;
                try (PreparedStatement psNeo = c.prepareStatement(
                    "select " +
                    "(select count(no_rawat) from penilaian_bayi_baru_lahir where no_rawat=?) + " +
                    "(select count(no_rawat) from penilaian_medis_ranap_neonatus where no_rawat=?) as ada_neo, " +
                    "(select count(jenis_item) from satu_sehat_neonatus_resource where no_rawat=? and status_kirim='Terkirim' and ifnull(id_resource,'')<>'') as sent_neo"
                )) {
                    psNeo.setString(1, d.noRawat);
                    psNeo.setString(2, d.noRawat);
                    psNeo.setString(3, d.noRawat);
                    try (ResultSet rsNeo = psNeo.executeQuery()) {
                        if (rsNeo.next()) {
                            adaNeo = rsNeo.getInt("ada_neo");
                            sentNeo = rsNeo.getInt("sent_neo");
                        }
                    }
                }
                if (adaNeo > 0) {
                    if (sentNeo > 0) {
                        sb.append(" [v] Use Case Neonatus (").append(sentNeo).append(" resource terkirim)\n");
                    } else {
                        sb.append(" [ ] Use Case Neonatus (belum terkirim)\n");
                        kurang++;
                    }
                }
            } catch (Exception ignored) {}

            // 5. Observation Lab PK
            if (d.labPKOrders == 0) {
                sb.append("  -  Observation Lab PK (tidak ada data)\n");
            } else {
                if (d.sentLabPKObs >= d.labPKOrders && d.sentLabPKObs > 0) {
                    sb.append(" [v] Observation Lab PK (").append(d.sentLabPKObs).append("/").append(d.labPKOrders).append(" terkirim)\n");
                } else if (d.sentLabPKObs > 0) {
                    sb.append(" [ ] Observation Lab PK (").append(d.sentLabPKObs).append("/").append(d.labPKOrders).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Observation Lab PK (belum terkirim)\n");
                    kurang++;
                }
            }

            // 6. Observation Lab MB
            if (d.labMBOrders == 0) {
                sb.append("  -  Observation Lab MB (tidak ada data)\n");
            } else {
                if (d.sentLabMBObs >= d.labMBOrders && d.sentLabMBObs > 0) {
                    sb.append(" [v] Observation Lab MB (").append(d.sentLabMBObs).append("/").append(d.labMBOrders).append(" terkirim)\n");
                } else if (d.sentLabMBObs > 0) {
                    sb.append(" [ ] Observation Lab MB (").append(d.sentLabMBObs).append("/").append(d.labMBOrders).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Observation Lab MB (belum terkirim)\n");
                    kurang++;
                }
            }

            // 7. Observation Radiologi
            if (d.radOrders == 0) {
                sb.append("  -  Observation Radiologi (tidak ada data)\n");
            } else {
                if (d.sentRadObs >= d.radOrders && d.sentRadObs > 0) {
                    sb.append(" [v] Observation Radiologi (").append(d.sentRadObs).append("/").append(d.radOrders).append(" terkirim)\n");
                } else if (d.sentRadObs > 0) {
                    sb.append(" [ ] Observation Radiologi (").append(d.sentRadObs).append("/").append(d.radOrders).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Observation Radiologi (belum terkirim)\n");
                    kurang++;
                }
            }

            // 8. ClinicalImpression (S)
            if (d.sentCI) {
                sb.append(" [v] ClinicalImpression (S) (terkirim)\n");
            } else if (!d.keluhan.trim().isEmpty()) {
                sb.append(" [ ] ClinicalImpression (S) (belum terkirim)\n");
                kurang++;
            } else {
                sb.append("  -  ClinicalImpression (S) (tidak ada data)\n");
            }

            // 9. CarePlan (P)
            if (d.sentCP) {
                sb.append(" [v] CarePlan (P) (terkirim)\n");
            } else {
                sb.append(" [ ] CarePlan (P) (belum terkirim)\n");
                kurang++;
            }

            // 10. DiagnosticReport Lab PK
            int targetPK = d.labPKOrders;
            if (targetPK == 0 && d.sentLabPKDr == 0) {
                sb.append("  -  DiagnosticReport Lab PK (tidak ada data)\n");
            } else {
                if (targetPK == 0) targetPK = d.sentLabPKDr;
                if (d.sentLabPKDr >= targetPK && d.sentLabPKDr > 0) {
                    sb.append(" [v] DiagnosticReport Lab PK (").append(d.sentLabPKDr).append("/").append(targetPK).append(" terkirim)\n");
                } else if (d.sentLabPKDr > 0) {
                    sb.append(" [ ] DiagnosticReport Lab PK (").append(d.sentLabPKDr).append("/").append(targetPK).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] DiagnosticReport Lab PK (belum terkirim)\n");
                    kurang++;
                }
            }

            // 11. DiagnosticReport Lab MB
            int targetMB = d.labMBOrders;
            if (targetMB == 0 && d.sentLabMBDr == 0) {
                sb.append("  -  DiagnosticReport Lab MB (tidak ada data)\n");
            } else {
                if (targetMB == 0) targetMB = d.sentLabMBDr;
                if (d.sentLabMBDr >= targetMB && d.sentLabMBDr > 0) {
                    sb.append(" [v] DiagnosticReport Lab MB (").append(d.sentLabMBDr).append("/").append(targetMB).append(" terkirim)\n");
                } else if (d.sentLabMBDr > 0) {
                    sb.append(" [ ] DiagnosticReport Lab MB (").append(d.sentLabMBDr).append("/").append(targetMB).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] DiagnosticReport Lab MB (belum terkirim)\n");
                    kurang++;
                }
            }

            // 12. DiagnosticReport Radiologi
            int targetRad = d.radOrders;
            if (targetRad == 0 && d.sentRadDr == 0) {
                sb.append("  -  DiagnosticReport Radiologi (tidak ada data)\n");
            } else {
                if (targetRad == 0) targetRad = d.sentRadDr;
                if (d.sentRadDr >= targetRad && d.sentRadDr > 0) {
                    sb.append(" [v] DiagnosticReport Radiologi (").append(d.sentRadDr).append("/").append(targetRad).append(" terkirim)\n");
                } else if (d.sentRadDr > 0) {
                    sb.append(" [ ] DiagnosticReport Radiologi (").append(d.sentRadDr).append("/").append(targetRad).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] DiagnosticReport Radiologi (belum terkirim)\n");
                    kurang++;
                }
            }

            // 13. MedicationRequest (Resep)
            if (d.jmlResep == 0) {
                sb.append("  -  MedicationRequest (resep) (tidak ada data)\n");
            } else {
                if (d.sentResep) {
                    sb.append(" [v] MedicationRequest (resep) (terkirim)\n");
                } else {
                    sb.append(" [ ] MedicationRequest (resep) (belum terkirim)\n");
                    kurang++;
                }
            }

            // 14. Laporan Tindakan (Composition)
            if (d.jmlTindakan == 0) {
                sb.append("  -  Laporan Tindakan (Composition) (tidak ada data)\n");
            } else {
                if (d.sentTindakan) {
                    sb.append(" [v] Laporan Tindakan (Composition) (terkirim)\n");
                } else {
                    sb.append(" [ ] Laporan Tindakan (Composition) (belum terkirim)\n");
                    kurang++;
                }
            }

            // 15. Laporan Anestesi (Composition)
            if (d.jmlAnestesi == 0) {
                sb.append("  -  Laporan Anestesi (Composition) (tidak ada data)\n");
            } else {
                if (d.sentAnestesi) {
                    sb.append(" [v] Laporan Anestesi (Composition) (terkirim)\n");
                } else {
                    sb.append(" [ ] Laporan Anestesi (Composition) (belum terkirim)\n");
                    kurang++;
                }
            }

            // 16. Informed Consent / Persetujuan Tindakan
            if (d.jmlConsent == 0) {
                sb.append("  -  Informed Consent (Persetujuan Tindakan) (tidak ada data)\n");
            } else {
                if (d.sentConsent >= d.jmlConsent && d.sentConsent > 0) {
                    sb.append(" [v] Informed Consent (Persetujuan Tindakan) (").append(d.sentConsent).append("/").append(d.jmlConsent).append(" terkirim)\n");
                } else if (d.sentConsent > 0) {
                    sb.append(" [ ] Informed Consent (Persetujuan Tindakan) (").append(d.sentConsent).append("/").append(d.jmlConsent).append(" terkirim)\n");
                    kurang++;
                } else {
                    sb.append(" [ ] Informed Consent (Persetujuan Tindakan) (belum terkirim)\n");
                    kurang++;
                }
            }

            // 17. Resume Medis (Composition)
            String jnsLabel = ranap ? "Resume Medis Ranap (Composition)" : "Resume Medis Rajal (Composition)";
            if (d.sentResume) {
                sb.append(" [v] ").append(jnsLabel).append(" (terkirim)\n");
            } else {
                sb.append(" [ ] ").append(jnsLabel).append(" (belum terkirim)\n");
                kurang++;
            }

            // 18. TTE Resume / Consent
            if ("Signed".equalsIgnoreCase(d.statusTTE)) {
                sb.append(" [v] TTE Resume: Signed\n");
            } else if ("Requested".equalsIgnoreCase(d.statusTTE) || "Diproses".equalsIgnoreCase(d.statusTTE)) {
                sb.append(" [ ] TTE Resume: menunggu tanda tangan dokter\n");
                kurang++;
            } else {
                sb.append(" [ ] TTE Resume: belum dibuat\n");
                kurang++;
            }

            sb.append("\n");
            if (kurang == 0) {
                sb.append("BUNDEL LENGKAP: Siap Klaim E-Klaim / BPJS");
            } else {
                sb.append("BUNDEL BELUM LENGKAP: ").append(kurang).append(" item kurang");
            }

        } catch (Exception e) {
            sb.append("\nError cek kelengkapan: ").append(e.getMessage());
        }

        return sb.toString();
    }

    private static int formatTtvItem(StringBuilder sb, String nama, int ada, int sent) {
        if (ada == 0) {
            sb.append("  -  Observation TTV - ").append(nama).append(" (tidak ada data)\n");
            return 0;
        } else if (sent >= ada) {
            sb.append(" [v] Observation TTV - ").append(nama).append(" (terkirim ").append(sent).append("/").append(ada).append(")\n");
            return 0;
        } else if (sent > 0) {
            sb.append(" [!] Observation TTV - ").append(nama).append(" (sebagian ").append(sent).append("/").append(ada).append(")\n");
            return 1;
        } else {
            sb.append(" [ ] Observation TTV - ").append(nama).append(" (belum terkirim 0/").append(ada).append(")\n");
            return 1;
        }
    }
}
