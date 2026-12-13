package fungsi;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Helper DTO & Query TTV Gabungan lintas tabel RME untuk Service SATUSEHAT.
 */
public class SatuSehatBundelKelengkapan {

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
    }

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
}
