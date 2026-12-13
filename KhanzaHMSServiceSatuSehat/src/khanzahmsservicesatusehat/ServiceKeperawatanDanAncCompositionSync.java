package khanzahmsservicesatusehat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sinkronisasi otomatis:
 * 1. Resource Keperawatan (FamilyMemberHistory, Goal, RiskAssessment) lintas tabel pengkajian keperawatan.
 * 2. Composition RME Kandungan & Kebidanan (Awal Keperawatan Kebidanan & Awal Medis Kandungan Ralan/Ranap).
 */
public class ServiceKeperawatanDanAncCompositionSync {
    private final SatuSehatSyncContext ctx;

    public ServiceKeperawatanDanAncCompositionSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        ensureTables();
        syncKeperawatan(tgl1, tgl2);
        syncCompositionAncKandungan(tgl1, tgl2);
    }

    private void ensureTables() {
        try (Statement st = ctx.getConnection().createStatement()) {
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS `satu_sehat_composition_anc` (" +
                "  `no_rawat` varchar(17) NOT NULL," +
                "  `jenis_dokumen` varchar(40) NOT NULL," +
                "  `id_composition` varchar(80) DEFAULT NULL," +
                "  `title` varchar(150) DEFAULT NULL," +
                "  `coding_code` varchar(30) DEFAULT NULL," +
                "  `tgl_kirim` datetime DEFAULT NULL," +
                "  PRIMARY KEY (`no_rawat`, `jenis_dokumen`)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
            );
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // 1. KEPERAWATAN BASE (FamilyMemberHistory, Goal, RiskAssessment)
    // =========================================================================

    private static class KepItem {
        String noRawat, sumber, tanggal, nilai, ekstra, nip, kdDokter, noRm, nikPasien, nmPasien, idEncounter;
    }

    private void syncKeperawatan(String tgl1, String tgl2) {
        syncFamilyMemberHistory(tgl1, tgl2);
        syncGoal(tgl1, tgl2);
        syncRiskAssessment(tgl1, tgl2);
    }

    private void syncFamilyMemberHistory(String tgl1, String tgl2) {
        String[][] sources = new String[][]{
            {"ralan", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"ralan_bayi", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"ranap", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"kebidanan", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"kebidanan_ranap", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"}
        };
        for (KepItem item : collectKepItems(sources, tgl1, tgl2)) {
            if (!hasTextMeaningful(item.nilai) || isKepSent("satu_sehat_familymemberhistory", "id_familymemberhistory", item)) continue;
            String idPasien = ctx.resolvePatient(item.noRawat, item.noRm, item.nikPasien, item.nmPasien);
            if (idPasien.isEmpty()) continue;

            String json = "{"
                + "\"resourceType\":\"FamilyMemberHistory\","
                + "\"status\":\"completed\","
                + "\"relationship\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-RoleCode\",\"code\":\"FAMMEMB\",\"display\":\"family member\"}]},"
                + "\"deceasedBoolean\":false,"
                + "\"patient\":{\"reference\":\"Patient/" + ctx.esc(idPasien) + "\",\"display\":\"" + ctx.esc(item.nmPasien) + "\"},"
                + "\"date\":\"" + ctx.clampIsoDateTime(item.tanggal) + "\","
                + "\"condition\":[{"
                    + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"416471007\",\"display\":\"Family history of clinical finding\"}],\"text\":\"" + ctx.esc(item.nilai) + "\"},"
                    + "\"contributedToDeath\":false,"
                    + "\"onsetString\":\"" + ctx.esc(item.nilai) + "\""
                + "}]"
                + "}";
            String idRes = ctx.postForId("/FamilyMemberHistory", json);
            if (!idRes.isEmpty()) {
                saveKepTracking("satu_sehat_familymemberhistory", "id_familymemberhistory", item, idRes, null);
                ctx.log("[FamilyMemberHistory] " + item.noRawat + " (" + item.sumber + ") -> " + idRes);
            }
        }
    }

    private void syncGoal(String tgl1, String tgl2) {
        String[][] sources = new String[][]{
            {"ralan", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"igd", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"ranap", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"kebidanan_ranap", "SELECT p.no_rawat, p.tanggal, p.masalah_keperawatan AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"ranap_bayi", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"ralan_bayi", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"kebidanan", "SELECT p.no_rawat, p.tanggal, p.tindakan AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"}
        };
        for (KepItem item : collectKepItems(sources, tgl1, tgl2)) {
            if (!hasTextMeaningful(item.nilai) || isKepSent("satu_sehat_goal", "id_goal", item)) continue;
            String idPasien = ctx.resolvePatient(item.noRawat, item.noRm, item.nikPasien, item.nmPasien);
            if (idPasien.isEmpty()) continue;
            String idPraktisi = ctx.resolvePractitioner("", item.nip, item.kdDokter);
            String idCond = findConditionId(item.noRawat);
            String tglOnly = item.tanggal.length() >= 10 ? item.tanggal.substring(0, 10) : ctx.clampIsoDateTime(item.tanggal).substring(0, 10);

            StringBuilder sb = new StringBuilder();
            sb.append("{\"resourceType\":\"Goal\",\"lifecycleStatus\":\"planned\",")
              .append("\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-category\",\"code\":\"nursing\",\"display\":\"Nursing\"}]}],")
              .append("\"description\":{\"text\":\"").append(ctx.esc(item.nilai)).append("\"},")
              .append("\"subject\":{\"reference\":\"Patient/").append(ctx.esc(idPasien)).append("\"},")
              .append("\"statusDate\":\"").append(tglOnly).append("\"");
            if (!idPraktisi.isEmpty()) sb.append(",\"expressedBy\":{\"reference\":\"Practitioner/").append(ctx.esc(idPraktisi)).append("\"}");
            if (!idCond.isEmpty()) sb.append(",\"addresses\":[{\"reference\":\"Condition/").append(ctx.esc(idCond)).append("\"}]");
            sb.append("}");

            String idRes = ctx.postForId("/Goal", sb.toString());
            if (!idRes.isEmpty()) {
                saveKepTracking("satu_sehat_goal", "id_goal", item, idRes, "planned");
                ctx.log("[Goal] " + item.noRawat + " (" + item.sumber + ") -> " + idRes);
            }
        }
    }

    private void syncRiskAssessment(String tgl1, String tgl2) {
        String[][] sources = new String[][]{
            {"jatuh_ralan", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"jatuh_igd", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"jatuh_kebidanan", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"},
            {"dekubitus", "SELECT p.no_rawat, p.tanggal, CONCAT('Skor ',IFNULL(p.totalnilai,''),': ',IFNULL(p.kategorinilai,'')) AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_risiko_dekubitus p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE DATE(p.tanggal) BETWEEN ? AND ?"}
        };
        for (KepItem item : collectKepItems(sources, tgl1, tgl2)) {
            if (!hasTextMeaningful(item.nilai) || item.idEncounter.isEmpty() || isKepSent("satu_sehat_riskassessment", "id_riskassessment", item)) continue;
            String idPasien = ctx.resolvePatient(item.noRawat, item.noRm, item.nikPasien, item.nmPasien);
            if (idPasien.isEmpty()) continue;
            String idPraktisi = ctx.resolvePractitioner("", item.nip, item.kdDokter);
            String idCond = findConditionId(item.noRawat);
            String mitigation = item.nilai + (item.ekstra.isEmpty() ? "" : " (" + item.ekstra + ")");

            StringBuilder sb = new StringBuilder();
            sb.append("{\"resourceType\":\"RiskAssessment\",\"status\":\"final\",")
              .append("\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"709510001\",\"display\":\"Assessment of risk for disease\"}],\"text\":\"").append(ctx.esc(item.sumber)).append("\"},")
              .append("\"subject\":{\"reference\":\"Patient/").append(ctx.esc(idPasien)).append("\"},")
              .append("\"encounter\":{\"reference\":\"Encounter/").append(ctx.esc(item.idEncounter)).append("\"},")
              .append("\"occurrenceDateTime\":\"").append(ctx.clampIsoDateTime(item.tanggal)).append("\",");
            if (!idPraktisi.isEmpty()) sb.append("\"performer\":{\"reference\":\"Practitioner/").append(ctx.esc(idPraktisi)).append("\"},");
            if (!idCond.isEmpty()) sb.append("\"condition\":{\"reference\":\"Condition/").append(ctx.esc(idCond)).append("\"},");
            sb.append("\"mitigation\":\"").append(ctx.esc(mitigation)).append("\"}");

            String idRes = ctx.postForId("/RiskAssessment", sb.toString());
            if (!idRes.isEmpty()) {
                saveKepTracking("satu_sehat_riskassessment", "id_riskassessment", item, idRes, null);
                ctx.log("[RiskAssessment] " + item.noRawat + " (" + item.sumber + ") -> " + idRes);
            }
        }
    }

    private List<KepItem> collectKepItems(String[][] sources, String tgl1, String tgl2) {
        List<KepItem> out = new ArrayList<>();
        Connection kon = ctx.getConnection();
        for (String[] src : sources) {
            try (PreparedStatement ps = kon.prepareStatement(src[1])) {
                ps.setString(1, tgl1);
                ps.setString(2, tgl2);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        KepItem d = new KepItem();
                        d.sumber = src[0];
                        d.noRawat = SatuSehatSyncContext.safe(rs.getString("no_rawat"));
                        d.tanggal = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                        d.nilai = SatuSehatSyncContext.safe(rs.getString("nilai"));
                        d.ekstra = SatuSehatSyncContext.safe(rs.getString("ekstra"));
                        d.nip = SatuSehatSyncContext.safe(rs.getString("nip"));
                        d.kdDokter = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                        d.noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                        d.nikPasien = SatuSehatSyncContext.safe(rs.getString("no_ktp"));
                        d.nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                        d.idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                        out.add(d);
                    }
                }
            } catch (Exception ignored) {}
        }
        return out;
    }

    private boolean isKepSent(String table, String idCol, KepItem item) {
        String sql = "SELECT IFNULL(" + idCol + ",'') FROM " + table + " WHERE no_rawat=? AND sumber=? AND tanggal=?";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, item.noRawat);
            ps.setString(2, item.sumber);
            ps.setString(3, item.tanggal);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && !SatuSehatSyncContext.safe(rs.getString(1)).isEmpty();
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    private void saveKepTracking(String table, String idCol, KepItem item, String idVal, String lifecycle) {
        String sql = lifecycle == null
            ? "REPLACE INTO " + table + " (no_rawat,sumber,tanggal," + idCol + ",status_kirim,pesan_error,tgl_kirim) VALUES (?,?,?,?,?,?,NOW())"
            : "REPLACE INTO " + table + " (no_rawat,sumber,tanggal," + idCol + ",lifecycle_status,status_kirim,pesan_error,tgl_kirim) VALUES (?,?,?,?,?,?,?,NOW())";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, item.noRawat);
            ps.setString(2, item.sumber);
            ps.setString(3, item.tanggal);
            ps.setString(4, idVal);
            if (lifecycle == null) {
                ps.setString(5, "Terkirim");
                ps.setString(6, "");
            } else {
                ps.setString(5, lifecycle);
                ps.setString(6, "Terkirim");
                ps.setString(7, "");
            }
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private String findConditionId(String noRawat) {
        String id = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("SELECT id_condition FROM satu_sehat_condition WHERE no_rawat=? AND IFNULL(id_condition,'')<>'' LIMIT 1", noRawat));
        if (!id.isEmpty()) return id;
        return SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("SELECT id_condition FROM satu_sehat_condition_keluhan WHERE no_rawat=? AND IFNULL(id_condition,'')<>'' LIMIT 1", noRawat));
    }

    private boolean hasTextMeaningful(String s) {
        if (s == null) return false;
        String t = s.trim().toLowerCase();
        return !t.isEmpty() && !"-".equals(t) && !"--".equals(t) && !"tidak ada".equals(t) && !"tidak".equals(t);
    }

    // =========================================================================
    // 2. COMPOSITION RME KANDUNGAN & KEBIDANAN (Ralan & Ranap)
    // =========================================================================

    private void syncCompositionAncKandungan(String tgl1, String tgl2) {
        String sql =
            "SELECT reg.no_rawat, reg.no_rkm_medis, pas.nm_pasien, pas.no_ktp, reg.status_lanjut, enc.id_encounter, " +
            "reg.kd_dokter AS reg_dokter, " +
            "IFNULL(kr.tanggal,'') AS tgl_kr, IFNULL(kr.nip,'') AS nip_kr, " +
            "IFNULL(kn.tanggal,'') AS tgl_kn, COALESCE(NULLIF(kn.nip1,''), kn.nip2, '') AS nip_kn, " +
            "IFNULL(mr.tanggal,'') AS tgl_mr, IFNULL(mr.kd_dokter,'') AS dok_mr, CONCAT_WS(' | ', NULLIF(mr.tata,''), NULLIF(mr.konsul,'')) AS tata_mr, IFNULL(mr.keluhan_utama,'') AS kel_mr, IFNULL(mr.diagnosis,'') AS diag_mr, " +
            "IFNULL(mn.tanggal,'') AS tgl_mn, IFNULL(mn.kd_dokter,'') AS dok_mn, CONCAT_WS(' | ', NULLIF(mn.tata,''), NULLIF(mn.edukasi,'')) AS tata_mn, IFNULL(mn.keluhan_utama,'') AS kel_mn, IFNULL(mn.diagnosis,'') AS diag_mn " +
            "FROM reg_periksa reg " +
            "INNER JOIN pasien pas ON pas.no_rkm_medis=reg.no_rkm_medis " +
            "INNER JOIN satu_sehat_encounter enc ON enc.no_rawat=reg.no_rawat " +
            "LEFT JOIN penilaian_awal_keperawatan_kebidanan kr ON kr.no_rawat=reg.no_rawat " +
            "LEFT JOIN penilaian_awal_keperawatan_kebidanan_ranap kn ON kn.no_rawat=reg.no_rawat " +
            "LEFT JOIN penilaian_medis_ralan_kandungan mr ON mr.no_rawat=reg.no_rawat " +
            "LEFT JOIN penilaian_medis_ranap_kandungan mn ON mn.no_rawat=reg.no_rawat " +
            "LEFT JOIN (SELECT no_rawat, MAX(tgl_keluar) AS tgl_keluar FROM kamar_inap GROUP BY no_rawat) ki ON ki.no_rawat=reg.no_rawat " +
            "WHERE (reg.tgl_registrasi BETWEEN ? AND ? OR ki.tgl_keluar BETWEEN ? AND ?) " +
            "AND IFNULL(enc.id_encounter,'')<>'' " +
            "AND (kr.no_rawat IS NOT NULL OR kn.no_rawat IS NOT NULL OR mr.no_rawat IS NOT NULL OR mn.no_rawat IS NOT NULL)";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;
                    String idEnc = rs.getString("id_encounter");
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String regDokter = SatuSehatSyncContext.safe(rs.getString("reg_dokter"));

                    if (!SatuSehatSyncContext.safe(rs.getString("tgl_kr")).isEmpty()) {
                        sendCompositionAnc(noRawat, false, "KEPERAWATAN", "KEP_KANDUNGAN_RALAN", "34746-8", "Nursing Note",
                            "Penilaian Awal Keperawatan Rawat Jalan Kandungan", idEnc, idPasien, nmPasien,
                            rs.getString("nip_kr"), regDokter, rs.getString("tgl_kr"), "", "", "");
                    }
                    if (!SatuSehatSyncContext.safe(rs.getString("tgl_mr")).isEmpty()) {
                        sendCompositionAnc(noRawat, false, "MEDIS", "MEDIS_KANDUNGAN_RALAN", "34108-1", "Outpatient Note",
                            "Penilaian Awal Medis Rawat Jalan Kandungan", idEnc, idPasien, nmPasien,
                            rs.getString("dok_mr"), regDokter, rs.getString("tgl_mr"), rs.getString("kel_mr"), rs.getString("diag_mr"), rs.getString("tata_mr"));
                    }
                    if (!SatuSehatSyncContext.safe(rs.getString("tgl_kn")).isEmpty()) {
                        sendCompositionAnc(noRawat, true, "KEPERAWATAN", "KEP_KANDUNGAN_RANAP", "34746-8", "Nursing Note",
                            "Penilaian Awal Keperawatan Rawat Inap Kandungan", idEnc, idPasien, nmPasien,
                            rs.getString("nip_kn"), regDokter, rs.getString("tgl_kn"), "", "", "");
                    }
                    if (!SatuSehatSyncContext.safe(rs.getString("tgl_mn")).isEmpty()) {
                        sendCompositionAnc(noRawat, true, "MEDIS", "MEDIS_KANDUNGAN_RANAP", "47039-3", "Inpatient Admission history and physical note",
                            "Penilaian Awal Medis Rawat Inap Kandungan", idEnc, idPasien, nmPasien,
                            rs.getString("dok_mn"), regDokter, rs.getString("tgl_mn"), rs.getString("kel_mn"), rs.getString("diag_mn"), rs.getString("tata_mn"));
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Composition ANC/Kandungan] Error: " + e.getMessage());
        }
    }

    private void sendCompositionAnc(
            String noRawat, boolean isRanap, String jenisRanap, String jenisDokumen,
            String loincCode, String loincDisp, String title,
            String idEnc, String idPasien, String nmPasien,
            String kodeAuthor, String fallbackDokter, String tglAsuhan,
            String keluhan, String diag, String tata) {
        String existing = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
            "SELECT id_composition FROM satu_sehat_composition_anc WHERE no_rawat=? AND jenis_dokumen=? AND IFNULL(id_composition,'')<>'' LIMIT 1",
            noRawat, jenisDokumen
        ));
        if (!existing.isEmpty()) return;

        if (isRanap) {
            String exRanap = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                "SELECT id_composition FROM satu_sehat_composition_awal_ranap WHERE no_rawat=? AND jenis_pengkajian=? AND IFNULL(id_composition,'')<>'' LIMIT 1",
                noRawat, jenisRanap
            ));
            if (!exRanap.isEmpty()) {
                saveCompositionAncLocal(noRawat, jenisDokumen, exRanap, title, loincCode);
                return;
            }
        }

        String idAuthor = ctx.resolvePractitioner("", kodeAuthor, fallbackDokter);
        if (idAuthor.isEmpty()) return;

        String sections = buildCompositionSections(noRawat, keluhan, diag, tata);
        if (sections.isEmpty()) return;

        String tglIso = ctx.clampIsoDateTime(tglAsuhan);
        String orgId = ctx.getOrgId();

        StringBuilder payload = new StringBuilder();
        payload.append("{\"resourceType\":\"Composition\",");
        if (!orgId.isEmpty()) {
            payload.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(ctx.esc(orgId))
                   .append("\",\"value\":\"").append(ctx.esc(noRawat + "-" + jenisDokumen)).append("\"},");
        }
        payload.append("\"status\":\"final\",")
               .append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"").append(loincCode).append("\",\"display\":\"").append(ctx.esc(loincDisp)).append("\"}]},")
               .append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],")
               .append("\"subject\":{\"reference\":\"Patient/").append(ctx.esc(idPasien)).append("\",\"display\":\"").append(ctx.esc(nmPasien)).append("\"},")
               .append("\"encounter\":{\"reference\":\"Encounter/").append(ctx.esc(idEnc)).append("\"},")
               .append("\"date\":\"").append(tglIso).append("\",")
               .append("\"author\":[{\"reference\":\"Practitioner/").append(ctx.esc(idAuthor)).append("\"}],")
               .append("\"title\":\"").append(ctx.esc(title)).append("\",");
        if (!orgId.isEmpty()) {
            payload.append("\"custodian\":{\"reference\":\"Organization/").append(ctx.esc(orgId)).append("\"},");
        }
        payload.append("\"section\":[").append(sections).append("]}");

        String idComp = ctx.postForId("/Composition", payload.toString());
        if (!idComp.isEmpty()) {
            saveCompositionAncLocal(noRawat, jenisDokumen, idComp, title, loincCode);
            if (isRanap) {
                try (PreparedStatement psR = ctx.getConnection().prepareStatement(
                        "REPLACE INTO satu_sehat_composition_awal_ranap (no_rawat,jenis_pengkajian,id_composition,tgl_kirim) VALUES (?,?,?,NOW())")) {
                    psR.setString(1, noRawat);
                    psR.setString(2, jenisRanap);
                    psR.setString(3, idComp);
                    psR.executeUpdate();
                } catch (Exception ignored) {}
            }
            if ("MEDIS".equals(jenisRanap)) {
                try (PreparedStatement psC = ctx.getConnection().prepareStatement(
                        "INSERT INTO satu_sehat_composition (no_rawat,id_composition,status,coding_code,coding_system,coding_display,title,tgl_composition,tgl_kirim) " +
                        "VALUES (?,?,'final',?,'http://loinc.org',?,?,NOW(),NOW()) ON DUPLICATE KEY UPDATE tgl_kirim=NOW()")) {
                    psC.setString(1, noRawat);
                    psC.setString(2, idComp);
                    psC.setString(3, loincCode);
                    psC.setString(4, loincDisp);
                    psC.setString(5, title);
                    psC.executeUpdate();
                } catch (Exception ignored) {}
            }
            ctx.log("[" + title + "] " + noRawat + " -> " + idComp);
        }
    }

    private String buildCompositionSections(String noRawat, String keluhan, String diag, String tata) {
        Map<String, String> obsMap = new LinkedHashMap<>();
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "SELECT kode_loinc, id_observation FROM satu_sehat_observation_anc WHERE no_rawat=? AND IFNULL(id_observation,'')<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) obsMap.put(rs.getString("kode_loinc"), rs.getString("id_observation"));
            }
        } catch (Exception ignored) {}

        List<String> condIds = new ArrayList<>();
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "SELECT DISTINCT id_condition FROM satu_sehat_condition_anc WHERE no_rawat=? AND IFNULL(id_condition,'')<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) condIds.add(rs.getString("id_condition"));
            }
        } catch (Exception ignored) {}
        if (condIds.isEmpty()) {
            String cid = findConditionId(noRawat);
            if (!cid.isEmpty()) condIds.add(cid);
        }

        StringBuilder sec = new StringBuilder();
        appendSection(sec, "Status Obstetri & Antenatal", null, null, obsMap, new String[]{
            "11996-6", "11977-6", "11612-9", "11638-4", "8665-2", "11884-4", "11778-8", "82810-3", "32419-4", "56072-2", "89279-4", "TK000262", "TK000366"
        });
        appendSection(sec, "Tanda Vital", "8716-3", "Vital signs", obsMap, new String[]{
            "8480-6", "8462-4", "8867-4", "8310-5", "9279-1", "29463-7", "8302-2", "39156-5", "59408-5", "9269-2", "1104441000000107"
        });
        appendSection(sec, "Pemeriksaan Fisik", null, null, obsMap, new String[]{"10210-3"});
        appendSection(sec, "Pemeriksaan Janin", null, null, obsMap, new String[]{
            "11881-0", "11727-5", "55283-6", "44967-8", "11876-0", "11878-6", "56834-5", "55281-0", "55282-8"
        });
        appendSection(sec, "Pemeriksaan Laboratorium ANC", null, null, obsMap, new String[]{
            "883-9", "718-7", "2888-6", "5792-7", "2345-7", "5196-1", "56888-1", "31148-6"
        });

        if (!condIds.isEmpty()) {
            StringBuilder ce = new StringBuilder();
            for (String cid : condIds) {
                if (ce.length() > 0) ce.append(",");
                ce.append("{\"reference\":\"Condition/").append(ctx.esc(cid)).append("\"}");
            }
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Diagnosa & Riwayat Penyakit\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11450-4\",\"display\":\"Problem list - Reported\"}]},\"entry\":[").append(ce).append("]}");
        }

        String tataClean = SatuSehatSyncContext.safe(tata);
        if (!tataClean.isEmpty() && !"-".equals(tataClean)) {
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Rencana & Tata Laksana\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">")
               .append(ctx.escHtml(tataClean)).append("</div>\"}}");
        }

        if (sec.length() == 0) {
            String narasi = "Keluhan: " + SatuSehatSyncContext.safe(keluhan) + " | Diagnosis: " + SatuSehatSyncContext.safe(diag);
            sec.append("{\"title\":\"Ringkasan Klinis Kandungan\",\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">")
               .append(ctx.escHtml(narasi)).append("</div>\"}}");
        }
        return sec.toString();
    }

    private void appendSection(StringBuilder sec, String title, String loincCode, String loincDisp, Map<String, String> obsMap, String[] loincs) {
        StringBuilder entries = new StringBuilder();
        for (String code : loincs) {
            String id = obsMap.get(code);
            if (id != null && !id.trim().isEmpty()) {
                if (entries.length() > 0) entries.append(",");
                entries.append("{\"reference\":\"Observation/").append(ctx.esc(id.trim())).append("\"}");
            }
        }
        if (entries.length() == 0) return;
        if (sec.length() > 0) sec.append(",");
        sec.append("{\"title\":\"").append(ctx.esc(title)).append("\"");
        if (loincCode != null) {
            sec.append(",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"").append(loincCode).append("\",\"display\":\"").append(ctx.esc(loincDisp)).append("\"}]}");
        }
        sec.append(",\"entry\":[").append(entries).append("]}");
    }

    private void saveCompositionAncLocal(String noRawat, String jenisDokumen, String idComp, String title, String loincCode) {
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "REPLACE INTO satu_sehat_composition_anc (no_rawat,jenis_dokumen,id_composition,title,coding_code,tgl_kirim) VALUES (?,?,?,?,?,NOW())")) {
            ps.setString(1, noRawat);
            ps.setString(2, jenisDokumen);
            ps.setString(3, idComp);
            ps.setString(4, title);
            ps.setString(5, loincCode);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }
}
