package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper bersama untuk pengiriman resource SATUSEHAT FHIR R4 dari Pengkajian Keperawatan
 * (Rawat Jalan, IGD, Rawat Inap, Kebidanan, Dekubitus):
 * 1. FamilyMemberHistory (Riwayat Penyakit Keluarga - kolom rpk)
 * 2. Goal (Tujuan / Rencana Keperawatan)
 * 3. RiskAssessment (Penilaian Risiko Jatuh & Dekubitus)
 */
public class SatuSehatKeperawatanHelper {

    public static class HasilKirim {
        public int ditemukan = 0;
        public int terkirim = 0;
        public int sudahAda = 0;
        public int gagal = 0;
        public String pesanTerakhir = "";
    }

    private static class ItemData {
        String noRawat;
        String sumber;
        String tanggal;
        String nilai;
        String ekstra;
        String nip;
        String kdDokter;
        String noRkmMedis;
        String nikPasien;
        String nmPasien;
        String idEncounter;
    }

    public static int kirimSemuaKeperawatan(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat) {
        int total = 0;
        total += kirimFamilyMemberHistory(koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, "").terkirim;
        total += kirimGoal(koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, "").terkirim;
        total += kirimRiskAssessment(koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, "").terkirim;
        return total;
    }

    public static HasilKirim kirimFamilyMemberHistory(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat,
            String tanggalFilter) {
        HasilKirim hasil = new HasilKirim();
        if (link == null || link.trim().isEmpty()) {
            link = koneksiDB.URLFHIRSATUSEHAT();
        }

        List<ItemData> items = queryRpkItems(koneksi, noRawat, tanggalFilter);
        hasil.ditemukan = items.size();

        for (ItemData item : items) {
            if (!hasTextMeaningful(item.nilai)) continue;
            if (isAlreadySent(koneksi, "satu_sehat_familymemberhistory", "id_familymemberhistory", item)) {
                hasil.sudahAda++;
                continue;
            }

            String idPasien = resolvePatientId(cekViaSatuSehat, item);
            if (idPasien.isEmpty()) {
                hasil.gagal++;
                hasil.pesanTerakhir = "IHS Pasien tidak ditemukan (" + item.noRawat + ")";
                saveTracking(koneksi, "satu_sehat_familymemberhistory", "id_familymemberhistory", item, "", "Gagal", hasil.pesanTerakhir, null);
                continue;
            }

            String json = "{"
                + "\"resourceType\":\"FamilyMemberHistory\","
                + "\"status\":\"completed\","
                + "\"relationship\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-RoleCode\",\"code\":\"FAMMEMB\",\"display\":\"family member\"}]},"
                + "\"deceasedBoolean\":false,"
                + "\"patient\":{\"reference\":\"Patient/" + escapeJson(idPasien) + "\",\"display\":\"" + escapeJson(item.nmPasien) + "\"},"
                + "\"date\":\"" + toIsoWib(item.tanggal) + "\","
                + "\"condition\":[{"
                    + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"416471007\",\"display\":\"Family history of clinical finding\"}],\"text\":\"" + escapeJson(item.nilai) + "\"},"
                    + "\"contributedToDeath\":false,"
                    + "\"onsetString\":\"" + escapeJson(item.nilai) + "\""
                + "}]"
                + "}";

            String[] res = postFhir(api, mapper, link + "/FamilyMemberHistory", json);
            if (!res[0].isEmpty()) {
                hasil.terkirim++;
                saveTracking(koneksi, "satu_sehat_familymemberhistory", "id_familymemberhistory", item, res[0], "Terkirim", "", null);
            } else {
                hasil.gagal++;
                hasil.pesanTerakhir = res[1];
                saveTracking(koneksi, "satu_sehat_familymemberhistory", "id_familymemberhistory", item, "", "Gagal", res[1], null);
            }
        }
        return hasil;
    }

    public static HasilKirim kirimGoal(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat,
            String tanggalFilter) {
        HasilKirim hasil = new HasilKirim();
        if (link == null || link.trim().isEmpty()) {
            link = koneksiDB.URLFHIRSATUSEHAT();
        }

        List<ItemData> items = queryGoalItems(koneksi, noRawat, tanggalFilter);
        hasil.ditemukan = items.size();

        for (ItemData item : items) {
            if (!hasTextMeaningful(item.nilai)) continue;
            if (isAlreadySent(koneksi, "satu_sehat_goal", "id_goal", item)) {
                if (syncGoalProgressIfNeeded(koneksi, Sequel, api, cekViaSatuSehat, mapper, link, item)) {
                    hasil.terkirim++;
                } else {
                    hasil.sudahAda++;
                }
                continue;
            }

            String idPasien = resolvePatientId(cekViaSatuSehat, item);
            if (idPasien.isEmpty()) {
                hasil.gagal++;
                hasil.pesanTerakhir = "IHS Pasien tidak ditemukan (" + item.noRawat + ")";
                saveTracking(koneksi, "satu_sehat_goal", "id_goal", item, "", "Gagal", hasil.pesanTerakhir, "planned");
                continue;
            }

            String idPraktisi = resolveIdPraktisi(Sequel, cekViaSatuSehat, item.nip, item.kdDokter);
            String idCondition = findConditionId(koneksi, item.noRawat);
            String tglOnly = toDateOnly(item.tanggal);

            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"resourceType\":\"Goal\",");
            sb.append("\"lifecycleStatus\":\"planned\",");
            sb.append("\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-category\",\"code\":\"nursing\",\"display\":\"Nursing\"}]}],");
            sb.append("\"description\":{\"text\":\"").append(escapeJson(item.nilai)).append("\"},");
            sb.append("\"subject\":{\"reference\":\"Patient/").append(escapeJson(idPasien)).append("\"},");
            sb.append("\"statusDate\":\"").append(tglOnly).append("\"");
            if (!idPraktisi.isEmpty()) {
                sb.append(",\"expressedBy\":{\"reference\":\"Practitioner/").append(escapeJson(idPraktisi)).append("\"}");
            }
            if (!idCondition.isEmpty()) {
                sb.append(",\"addresses\":[{\"reference\":\"Condition/").append(escapeJson(idCondition)).append("\"}]");
            }
            sb.append(",\"target\":[{\"dueDate\":\"").append(tglOnly).append("\"}]");
            sb.append("}");

            String[] res = postFhir(api, mapper, link + "/Goal", sb.toString());
            if (!res[0].isEmpty()) {
                hasil.terkirim++;
                saveTracking(koneksi, "satu_sehat_goal", "id_goal", item, res[0], "Terkirim", "", "planned");
            } else {
                hasil.gagal++;
                hasil.pesanTerakhir = res[1];
                saveTracking(koneksi, "satu_sehat_goal", "id_goal", item, "", "Gagal", res[1], "planned");
            }
        }
        return hasil;
    }

    public static HasilKirim kirimRiskAssessment(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat,
            String tanggalFilter) {
        HasilKirim hasil = new HasilKirim();
        if (link == null || link.trim().isEmpty()) {
            link = koneksiDB.URLFHIRSATUSEHAT();
        }

        List<ItemData> items = queryRiskItems(koneksi, noRawat, tanggalFilter);
        hasil.ditemukan = items.size();

        for (ItemData item : items) {
            if (!hasTextMeaningful(item.nilai)) continue;
            if (isAlreadySent(koneksi, "satu_sehat_riskassessment", "id_riskassessment", item)) {
                hasil.sudahAda++;
                continue;
            }
            if (safe(item.idEncounter).isEmpty()) {
                hasil.gagal++;
                hasil.pesanTerakhir = "Encounter belum dikirim (" + item.noRawat + ")";
                saveTracking(koneksi, "satu_sehat_riskassessment", "id_riskassessment", item, "", "Gagal", hasil.pesanTerakhir, null);
                continue;
            }

            String idPasien = resolvePatientId(cekViaSatuSehat, item);
            if (idPasien.isEmpty()) {
                hasil.gagal++;
                hasil.pesanTerakhir = "IHS Pasien tidak ditemukan (" + item.noRawat + ")";
                saveTracking(koneksi, "satu_sehat_riskassessment", "id_riskassessment", item, "", "Gagal", hasil.pesanTerakhir, null);
                continue;
            }

            String idPraktisi = resolveIdPraktisi(Sequel, cekViaSatuSehat, item.nip, item.kdDokter);
            String idCondition = findConditionId(koneksi, item.noRawat);
            String mitigation = item.nilai + (safe(item.ekstra).isEmpty() ? "" : " (" + item.ekstra + ")");

            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"resourceType\":\"RiskAssessment\",");
            sb.append("\"status\":\"final\",");
            sb.append("\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"709510001\",\"display\":\"Assessment of risk for disease\"}],\"text\":\"").append(escapeJson(item.sumber)).append("\"},");
            sb.append("\"subject\":{\"reference\":\"Patient/").append(escapeJson(idPasien)).append("\"},");
            sb.append("\"encounter\":{\"reference\":\"Encounter/").append(escapeJson(item.idEncounter)).append("\"},");
            sb.append("\"occurrenceDateTime\":\"").append(toIsoWib(item.tanggal)).append("\",");
            if (!idPraktisi.isEmpty()) {
                sb.append("\"performer\":{\"reference\":\"Practitioner/").append(escapeJson(idPraktisi)).append("\"},");
            }
            if (!idCondition.isEmpty()) {
                sb.append("\"condition\":{\"reference\":\"Condition/").append(escapeJson(idCondition)).append("\"},");
                sb.append("\"reasonReference\":[{\"reference\":\"Condition/").append(escapeJson(idCondition)).append("\"}],");
            }
            sb.append("\"mitigation\":\"").append(escapeJson(mitigation)).append("\"");
            sb.append("}");

            String[] res = postFhir(api, mapper, link + "/RiskAssessment", sb.toString());
            if (!res[0].isEmpty()) {
                hasil.terkirim++;
                saveTracking(koneksi, "satu_sehat_riskassessment", "id_riskassessment", item, res[0], "Terkirim", "", null);
            } else {
                hasil.gagal++;
                hasil.pesanTerakhir = res[1];
                saveTracking(koneksi, "satu_sehat_riskassessment", "id_riskassessment", item, "", "Gagal", res[1], null);
            }
        }
        return hasil;
    }

    private static List<ItemData> queryRpkItems(Connection koneksi, String noRawat, String tanggalFilter) {
        List<ItemData> list = new ArrayList<>();
        String[][] sources = new String[][]{
            {"ralan", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"ralan_bayi", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"ranap", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"kebidanan", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"kebidanan_ranap", "SELECT p.no_rawat, p.tanggal, p.rpk AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"}
        };
        collectFromSources(koneksi, sources, noRawat, tanggalFilter, list);
        return list;
    }

    private static List<ItemData> queryGoalItems(Connection koneksi, String noRawat, String tanggalFilter) {
        List<ItemData> list = new ArrayList<>();
        String[][] sources = new String[][]{
            {"ralan", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"igd", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"ranap", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"kebidanan_ranap", "SELECT p.no_rawat, p.tanggal, p.masalah_keperawatan AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"ranap_bayi", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip1 AS nip, p.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"ralan_bayi", "SELECT p.no_rawat, p.tanggal, p.rencana AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"kebidanan", "SELECT p.no_rawat, p.tanggal, p.tindakan AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"}
        };
        collectFromSources(koneksi, sources, noRawat, tanggalFilter, list);
        return list;
    }

    private static List<ItemData> queryRiskItems(Connection koneksi, String noRawat, String tanggalFilter) {
        List<ItemData> list = new ArrayList<>();
        String[][] sources = new String[][]{
            {"jatuh_ralan", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"jatuh_igd", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"jatuh_kebidanan", "SELECT p.no_rawat, p.tanggal, p.hasil AS nilai, CONCAT(IFNULL(p.lapor,''),' ',IFNULL(p.ket_lapor,'')) AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"},
            {"dekubitus", "SELECT p.no_rawat, p.tanggal, CONCAT('Skor ',IFNULL(p.totalnilai,''),': ',IFNULL(p.kategorinilai,'')) AS nilai, '' AS ekstra, p.nip, reg.kd_dokter, reg.no_rkm_medis, ps.no_ktp, ps.nm_pasien, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_risiko_dekubitus p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat WHERE p.no_rawat=?"}
        };
        collectFromSources(koneksi, sources, noRawat, tanggalFilter, list);
        return list;
    }

    private static void collectFromSources(Connection koneksi, String[][] sources, String noRawat, String tanggalFilter, List<ItemData> out) {
        if (koneksi == null || safe(noRawat).isEmpty()) return;
        for (String[] src : sources) {
            String sql = src[1] + (safe(tanggalFilter).isEmpty() ? "" : " AND p.tanggal=?");
            try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                if (!safe(tanggalFilter).isEmpty()) {
                    ps.setString(2, tanggalFilter);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ItemData d = new ItemData();
                        d.noRawat = safe(rs.getString("no_rawat"));
                        d.sumber = src[0];
                        d.tanggal = safe(rs.getString("tanggal"));
                        d.nilai = safe(rs.getString("nilai"));
                        d.ekstra = safe(rs.getString("ekstra"));
                        d.nip = safe(rs.getString("nip"));
                        d.kdDokter = safe(rs.getString("kd_dokter"));
                        d.noRkmMedis = safe(rs.getString("no_rkm_medis"));
                        d.nikPasien = safe(rs.getString("no_ktp"));
                        d.nmPasien = safe(rs.getString("nm_pasien"));
                        d.idEncounter = safe(rs.getString("id_encounter"));
                        out.add(d);
                    }
                }
            } catch (Exception ignored) {
                // Abaikan jika tabel sumber belum tersedia pada schema tertentu
            }
        }
    }

    private static boolean isAlreadySent(Connection koneksi, String table, String idCol, ItemData item) {
        String sql = "SELECT IFNULL(" + idCol + ",'') FROM " + table + " WHERE no_rawat=? AND sumber=? AND tanggal=?";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, item.noRawat);
            ps.setString(2, item.sumber);
            ps.setString(3, item.tanggal);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && !safe(rs.getString(1)).isEmpty();
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void saveTracking(Connection koneksi, String table, String idCol, ItemData item, String idVal, String status, String err, String lifecycle) {
        String sql = lifecycle == null
            ? "REPLACE INTO " + table + " (no_rawat,sumber,tanggal," + idCol + ",status_kirim,pesan_error,tgl_kirim) VALUES (?,?,?,?,?,?,NOW())"
            : "REPLACE INTO " + table + " (no_rawat,sumber,tanggal," + idCol + ",lifecycle_status,status_kirim,pesan_error,tgl_kirim) VALUES (?,?,?,?,?,?,?,NOW())";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, item.noRawat);
            ps.setString(2, item.sumber);
            ps.setString(3, item.tanggal);
            ps.setString(4, idVal);
            if (lifecycle == null) {
                ps.setString(5, status);
                ps.setString(6, safe(err));
            } else {
                ps.setString(5, lifecycle);
                ps.setString(6, status);
                ps.setString(7, safe(err));
            }
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif saveTracking " + table + ": " + e);
        }
    }

    private static String resolvePatientId(SatuSehatCekNIK cekViaSatuSehat, ItemData item) {
        if (cekViaSatuSehat == null) return "";
        try {
            return safe(cekViaSatuSehat.resolvePatientIHS(item.noRawat, item.noRkmMedis, item.nikPasien, item.nmPasien));
        } catch (Exception e) {
            return "";
        }
    }

    private static String resolveIdPraktisi(sekuel Sequel, SatuSehatCekNIK cekViaSatuSehat, String nip, String kdDokter) {
        if (Sequel == null || cekViaSatuSehat == null) return "";
        try {
            if (!safe(nip).isEmpty()) {
                String nikPetugas = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=?", nip));
                if (!nikPetugas.isEmpty()) {
                    String idPetugas = safe(cekViaSatuSehat.tampilIDParktisi(nikPetugas));
                    if (!idPetugas.isEmpty()) return idPetugas;
                }
            }
            if (!safe(kdDokter).isEmpty()) {
                String nikDokter = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter));
                if (!nikDokter.isEmpty()) {
                    String idDokter = safe(cekViaSatuSehat.tampilIDParktisi(nikDokter));
                    if (!idDokter.isEmpty()) return idDokter;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static String findConditionId(Connection koneksi, String noRawat) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT IFNULL(id_condition,'') FROM satu_sehat_condition WHERE no_rawat=? AND IFNULL(id_condition,'')<>'' LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return safe(rs.getString(1));
            }
        } catch (Exception ignored) {}
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT IFNULL(id_condition,'') FROM satu_sehat_condition_keluhan WHERE no_rawat=? AND IFNULL(id_condition,'')<>'' LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return safe(rs.getString(1));
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static boolean syncGoalProgressIfNeeded(
            Connection koneksi, sekuel Sequel, ApiSatuSehat api, SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper, String link, ItemData item) {
        String idGoal = "", curLifecycle = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT IFNULL(id_goal,''), IFNULL(lifecycle_status,'planned') FROM satu_sehat_goal WHERE no_rawat=? AND sumber=? AND tanggal=? LIMIT 1")) {
            ps.setString(1, item.noRawat);
            ps.setString(2, item.sumber);
            ps.setString(3, item.tanggal);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idGoal = safe(rs.getString(1));
                    curLifecycle = safe(rs.getString(2));
                }
            }
        } catch (Exception ignored) {}
        if (idGoal.isEmpty() || "completed".equalsIgnoreCase(curLifecycle) || "cancelled".equalsIgnoreCase(curLifecycle)) {
            return false;
        }

        String targetLifecycle = "", achCode = "", achDisp = "", outCode = "", outDisp = "", statusDate = toDateOnly(item.tanggal);
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT stts_pulang, tgl_keluar FROM kamar_inap WHERE no_rawat=? AND stts_pulang NOT IN ('-','Pindah Kamar') ORDER BY tgl_keluar DESC, jam_keluar DESC LIMIT 1")) {
            ps.setString(1, item.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String stts = safe(rs.getString("stts_pulang")).toLowerCase();
                    String tglK = safe(rs.getString("tgl_keluar"));
                    if (!tglK.isEmpty() && !tglK.startsWith("0000")) statusDate = tglK;
                    if (stts.contains("membaik") || stts.contains("sembuh")) {
                        targetLifecycle = "completed";
                        achCode = "achieved"; achDisp = "Achieved";
                        outCode = "385641008"; outDisp = "Improved";
                    } else if (stts.contains("meninggal")) {
                        targetLifecycle = "cancelled";
                        achCode = "not-achieved"; achDisp = "Not Achieved";
                    } else {
                        targetLifecycle = "completed";
                        achCode = "not-achieved"; achDisp = "Not Achieved";
                    }
                }
            }
        } catch (Exception ignored) {}

        if (targetLifecycle.isEmpty() && "planned".equalsIgnoreCase(curLifecycle)) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "SELECT tgl_perawatan FROM pemeriksaan_ranap WHERE no_rawat=? AND (evaluasi<>'' OR penilaian<>'') AND CONCAT(tgl_perawatan,' ',jam_rawat) > ? ORDER BY tgl_perawatan DESC LIMIT 1")) {
                ps.setString(1, item.noRawat);
                ps.setString(2, item.tanggal);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String tglP = safe(rs.getString("tgl_perawatan"));
                        if (!tglP.isEmpty() && !tglP.startsWith("0000")) statusDate = tglP;
                        targetLifecycle = "active";
                        achCode = "in-progress"; achDisp = "In Progress";
                        outCode = "706907002"; outDisp = "Some progress toward goal";
                    }
                }
            } catch (Exception ignored) {}
        }

        if (targetLifecycle.isEmpty() || targetLifecycle.equalsIgnoreCase(curLifecycle)) {
            return false;
        }

        String idPasien = resolvePatientId(cekViaSatuSehat, item);
        if (idPasien.isEmpty()) return false;
        String idPraktisi = resolveIdPraktisi(Sequel, cekViaSatuSehat, item.nip, item.kdDokter);
        String idCondition = findConditionId(koneksi, item.noRawat);

        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"resourceType\":\"Goal\",");
        sb.append("\"id\":\"").append(escapeJson(idGoal)).append("\",");
        sb.append("\"lifecycleStatus\":\"").append(targetLifecycle).append("\",");
        sb.append("\"achievementStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-achievement\",\"code\":\"").append(achCode).append("\",\"display\":\"").append(achDisp).append("\"}]},");
        sb.append("\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-category\",\"code\":\"nursing\",\"display\":\"Nursing\"}]}],");
        sb.append("\"description\":{\"text\":\"").append(escapeJson(item.nilai)).append("\"},");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(escapeJson(idPasien)).append("\"},");
        sb.append("\"statusDate\":\"").append(statusDate).append("\"");
        if (!idPraktisi.isEmpty()) {
            sb.append(",\"expressedBy\":{\"reference\":\"Practitioner/").append(escapeJson(idPraktisi)).append("\"}");
        }
        if (!idCondition.isEmpty()) {
            sb.append(",\"addresses\":[{\"reference\":\"Condition/").append(escapeJson(idCondition)).append("\"}]");
        }
        if (!outCode.isEmpty()) {
            sb.append(",\"outcomeCode\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"").append(outCode).append("\",\"display\":\"").append(outDisp).append("\"}]}]");
        }
        sb.append("}");

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            api.getRest().exchange(link + "/Goal/" + idGoal, HttpMethod.PUT, new HttpEntity<>(sb.toString(), headers), String.class);
            saveTracking(koneksi, "satu_sehat_goal", "id_goal", item, idGoal, "Terkirim", "", targetLifecycle);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String[] postFhir(ApiSatuSehat api, ObjectMapper mapper, String url, String jsonBody) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);
            String resp = api.getRest().exchange(url, HttpMethod.POST, entity, String.class).getBody();
            JsonNode root = mapper.readTree(resp);
            String id = safe(root.path("id").asText());
            if (!id.isEmpty()) {
                return new String[]{id, ""};
            }
            return new String[]{"", "ID kosong dari response SATUSEHAT"};
        } catch (HttpStatusCodeException ex) {
            return new String[]{"", "HTTP " + ex.getStatusCode() + ": " + safe(ex.getResponseBodyAsString())};
        } catch (Exception e) {
            return new String[]{"", safe(e.getMessage())};
        }
    }

    private static boolean hasTextMeaningful(String s) {
        String v = safe(s).trim();
        if (v.isEmpty()) return false;
        String low = v.toLowerCase();
        return !low.equals("-") && !low.equals("tidak") && !low.equals("tidak ada")
            && !low.equals("nihil") && !low.equals("none") && !low.equals("null");
    }

    private static String toIsoWib(String dtStr) {
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            in.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            Date d = in.parse(dtStr);
            SimpleDateFormat out = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            out.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            return out.format(d);
        } catch (Exception e) {
            return safe(dtStr).replace(" ", "T") + "+07:00";
        }
    }

    private static String toDateOnly(String dtStr) {
        String s = safe(dtStr);
        return s.length() >= 10 ? s.substring(0, 10) : new SimpleDateFormat("yyyy-MM-dd").format(new Date());
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ");
    }
}
