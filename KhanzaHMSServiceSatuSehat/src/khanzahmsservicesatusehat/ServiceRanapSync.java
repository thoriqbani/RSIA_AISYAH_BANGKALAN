package khanzahmsservicesatusehat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sinkronisasi resource Rawat Inap lanjutan Playbook 02 untuk background service
 * (berbagi tabel idempotensi satu_sehat_ranap_resource dengan SatuSehatRanapHelper).
 */
public class ServiceRanapSync {
    private final SatuSehatSyncContext ctx;
    private volatile boolean tableEnsured = false;

    private static final String[] MEDIS_ANAM_TABLES = {
        "penilaian_medis_ranap", "penilaian_medis_ranap_kandungan", "penilaian_medis_ranap_anak",
        "penilaian_medis_ranap_icu", "penilaian_medis_ranap_jantung", "penilaian_medis_ranap_psikiatrik"
    };

    public ServiceRanapSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        ensureTable();
        String sql =
            "select rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.no_ktp, rp.tgl_registrasi, rp.jam_reg, " +
            "rp.kd_dokter, rp.umurdaftar, rp.sttsumur, sse.id_encounter " +
            "from reg_periksa rp " +
            "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
            "inner join satu_sehat_encounter sse on sse.no_rawat=rp.no_rawat " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=rp.no_rawat " +
            "where rp.status_lanjut='Ranap' and ifnull(sse.id_encounter,'')<>'' " +
            "and (rp.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?)";

        int totalRanap = 0, totalSent = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    totalRanap++;
                    String noRawat = rs.getString("no_rawat");
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String idP = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), nmPasien);
                    if (idEnc.isEmpty() || idP.isEmpty()) continue;

                    String idDokDef = ctx.resolvePractitioner("", rs.getString("kd_dokter"), "");
                    String defIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    boolean isAnak = !"Th".equalsIgnoreCase(SatuSehatSyncContext.safe(rs.getString("sttsumur"))) || rs.getInt("umurdaftar") < 18;
                    Map<String, String> tracked = loadTracked(noRawat);

                    int sent = 0;
                    sent += syncLocationBeds(noRawat, tracked);
                    sent += syncAnamnesis(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    sent += syncAntropometriDanHeadToToe(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, isAnak, tracked);
                    sent += syncFungsional(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    sent += syncGoalProgress(noRawat, idP);
                    sent += syncCarePlanDanEdukasi(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    sent += syncKondisiHarian(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    sent += syncFarmasiDanAlkesPulang(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    sent += syncPemulanganPrognosisSpri(noRawat, idEnc, idP, nmPasien, idDokDef, defIso, tracked);
                    totalSent += sent;
                }
            }
        } catch (Exception e) {
            ctx.log("[RanapSync] Error: " + e.getMessage());
        }
        if (totalRanap > 0) {
            ctx.log("[RanapSync] Selesai: " + totalRanap + " kunjungan Ranap diperiksa, " + totalSent + " resource baru/update terkirim.");
        }
    }

    private void ensureTable() {
        if (tableEnsured) return;
        String sql = "CREATE TABLE IF NOT EXISTS satu_sehat_ranap_resource ("
                + "no_rawat varchar(20) NOT NULL,"
                + "jenis_item varchar(80) NOT NULL,"
                + "kunci_unik varchar(80) NOT NULL,"
                + "resource_type varchar(40) NOT NULL,"
                + "id_resource varchar(80) NOT NULL,"
                + "tgl_kirim datetime DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (no_rawat, jenis_item, kunci_unik)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=latin1";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.executeUpdate();
            tableEnsured = true;
        } catch (Exception ignored) {}
    }

    private Map<String, String> loadTracked(String noRawat) {
        Map<String, String> map = new HashMap<>();
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select jenis_item, kunci_unik, id_resource from satu_sehat_ranap_resource where no_rawat=? and id_resource<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString("jenis_item") + "::" + rs.getString("kunci_unik"), rs.getString("id_resource"));
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    private void saveTracked(String noRawat, String jenisItem, String kunciUnik, String resourceType, String idResource) {
        if (idResource == null || idResource.trim().isEmpty()) return;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "replace into satu_sehat_ranap_resource (no_rawat, jenis_item, kunci_unik, resource_type, id_resource) values (?,?,?,?,?)")) {
            ps.setString(1, noRawat);
            ps.setString(2, jenisItem);
            ps.setString(3, kunciUnik);
            ps.setString(4, resourceType);
            ps.setString(5, idResource);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private static boolean isMeaningful(String s) {
        String t = SatuSehatSyncContext.safe(s).toLowerCase();
        if (t.isEmpty()) return false;
        return !t.equals("-") && !t.equals("--") && !t.equals("0")
                && !t.equals("tidak ada") && !t.equals("tidak")
                && !t.equals("disangkal") && !t.equals("tidak diperiksa")
                && !t.equals("belum diperiksa") && !t.equals("nihil")
                && !t.equals("none") && !t.equals("normal tidak diperiksa");
    }

    private int postTracked(String noRawat, String jenis, String kunci, String resourceType, String json, Map<String, String> tracked) {
        String key = jenis + "::" + kunci;
        if (tracked.containsKey(key)) return 0;
        String id = ctx.postForId("/" + resourceType, json);
        if (!id.isEmpty()) {
            saveTracked(noRawat, jenis, kunci, resourceType, id);
            tracked.put(key, id);
            return 1;
        }
        return 0;
    }

    private int syncLocationBeds(String noRawat, Map<String, String> tracked) {
        int sent = 0;
        String sql = "select ml.id_lokasi_satusehat, ki.tgl_masuk, ki.stts_pulang "
                + "from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap ml on ml.kd_kamar=ki.kd_kamar "
                + "where ki.no_rawat=? order by ki.tgl_masuk asc, ki.jam_masuk asc";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idLok = SatuSehatSyncContext.safe(rs.getString("id_lokasi_satusehat"));
                    if (idLok.isEmpty()) continue;
                    String stts = SatuSehatSyncContext.safe(rs.getString("stts_pulang"));
                    boolean occupied = "-".equals(stts) || stts.isEmpty();
                    String flag = occupied ? "O" : "U";
                    String key = idLok + "|" + SatuSehatSyncContext.safe(rs.getString("tgl_masuk")) + "|" + flag;
                    if (tracked.containsKey("LOC_PATCH::" + key)) continue;
                    String patch = "[{\"op\":\"replace\",\"path\":\"/operationalStatus\","
                            + "\"value\":{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0116\",\"code\":\"" + flag + "\",\"display\":\"" + (occupied ? "Occupied" : "Unoccupied") + "\"}}]";
                    try {
                        ctx.api.patch(ctx.getLink() + "/Location/" + idLok, patch, "application/json-patch+json");
                        saveTracked(noRawat, "LOC_PATCH", key, "Location", idLok + ":" + flag);
                        tracked.put("LOC_PATCH::" + key, idLok);
                        sent++;
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        return sent;
    }

    private int syncAnamnesis(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        int sent = 0;
        boolean kuSent = tracked.containsKey("ANAM_KU::UTAMA") || !SatuSehatSyncContext.safe(
                ctx.Sequel.cariIsi("select id_condition from satu_sehat_condition_keluhan where no_rawat=? limit 1", noRawat)).isEmpty();
        boolean rpkSent = tracked.containsKey("ANAM_RPK::UTAMA") || !SatuSehatSyncContext.safe(
                ctx.Sequel.cariIsi("select id_familymemberhistory from satu_sehat_familymemberhistory where no_rawat=? limit 1", noRawat)).isEmpty();

        for (String tbl : MEDIS_ANAM_TABLES) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "select kd_dokter, tanggal, keluhan_utama, rps, rpd, rpk, rpo, alergi from " + tbl + " where no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String idDok = ctx.resolvePractitioner("", rs.getString("kd_dokter"), idDokDef);
                        String eff = ctx.clampIsoDateTime(rs.getString("tanggal"));
                        if (eff.isEmpty()) eff = defIso;
                        String ku = SatuSehatSyncContext.safe(rs.getString("keluhan_utama"));
                        if (!kuSent && isMeaningful(ku)) {
                            sent += postTracked(noRawat, "ANAM_KU", "UTAMA", "Condition",
                                    buildCond("active", "Active", "chief-complaint", "Chief Complaint", ku, idP, nama, idEnc, eff, idDok), tracked);
                            kuSent = true;
                        }
                        String rps = SatuSehatSyncContext.safe(rs.getString("rps"));
                        if (isMeaningful(rps)) {
                            sent += postTracked(noRawat, "ANAM_RPS", "UTAMA", "Condition",
                                    buildCond("active", "Active", "previous-condition", "Previous Condition", rps, idP, nama, idEnc, eff, idDok), tracked);
                        }
                        String rpd = SatuSehatSyncContext.safe(rs.getString("rpd"));
                        if (isMeaningful(rpd)) {
                            sent += postTracked(noRawat, "ANAM_RPD", "UTAMA", "Condition",
                                    buildCond("inactive", "Inactive", "previous-condition", "Previous Condition", rpd, idP, nama, idEnc, eff, idDok), tracked);
                        }
                        String rpk = SatuSehatSyncContext.safe(rs.getString("rpk"));
                        if (!rpkSent && isMeaningful(rpk)) {
                            String fmh = "{\"resourceType\":\"FamilyMemberHistory\",\"status\":\"completed\","
                                    + "\"relationship\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-RoleCode\",\"code\":\"FAMMEMB\",\"display\":\"family member\"}]},"
                                    + "\"deceasedBoolean\":false,\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                    + "\"date\":\"" + eff + "\",\"condition\":[{\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"416471007\",\"display\":\"Family history of clinical finding\"}],\"text\":\"" + ctx.esc(rpk) + "\"},\"contributedToDeath\":false,\"onsetString\":\"" + ctx.esc(rpk) + "\"}]}";
                            sent += postTracked(noRawat, "ANAM_RPK", "UTAMA", "FamilyMemberHistory", fmh, tracked);
                            rpkSent = true;
                        }
                        String rpo = SatuSehatSyncContext.safe(rs.getString("rpo"));
                        if (isMeaningful(rpo)) {
                            String ms = "{\"resourceType\":\"MedicationStatement\",\"status\":\"completed\","
                                    + "\"medicationCodeableConcept\":{\"text\":\"" + ctx.esc(rpo) + "\"},"
                                    + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                    + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + eff + "\"}";
                            sent += postTracked(noRawat, "MED_STATEMENT", "RPO", "MedicationStatement", ms, tracked);
                        }
                        String al = SatuSehatSyncContext.safe(rs.getString("alergi"));
                        if (isMeaningful(al)) {
                            String aj = "{\"resourceType\":\"AllergyIntolerance\","
                                    + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                                    + "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-verification\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]},"
                                    + "\"category\":[\"medication\"],\"code\":{\"text\":\"" + ctx.esc(al) + "\"},"
                                    + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"recordedDate\":\"" + eff + "\""
                                    + (idDok.isEmpty() ? "" : ",\"recorder\":{\"reference\":\"Practitioner/" + idDok + "\"}") + "}";
                            sent += postTracked(noRawat, "ALERGI", "AWAL_MEDIS", "AllergyIntolerance", aj, tracked);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return sent;
    }

    private String buildCond(String clinCode, String clinDisp, String catCode, String catDisp, String text,
            String idP, String nama, String idEnc, String eff, String idDok) {
        String sys = "problem-list-item".equals(catCode) ? "http://terminology.hl7.org/CodeSystem/condition-category" : "http://terminology.kemkes.go.id";
        return "{\"resourceType\":\"Condition\","
                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"" + clinCode + "\",\"display\":\"" + clinDisp + "\"}]},"
                + "\"category\":[{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + ctx.esc(text) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"recordedDate\":\"" + eff + "\","
                + (idDok.isEmpty() ? "" : "\"recorder\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                + "\"note\":[{\"text\":\"" + ctx.esc(text) + "\"}]}";
    }

    private int syncAntropometriDanHeadToToe(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, boolean isAnak, Map<String, String> tracked) {
        int sent = 0;
        // BSA Anak
        if (isAnak && !tracked.containsKey("ANTRO::BSA")) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "select tgl_perawatan, jam_rawat, berat, tinggi from pemeriksaan_ranap where no_rawat=? and berat<>'' and tinggi<>'' order by tgl_perawatan asc, jam_rawat asc limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        double bb = Double.parseDouble(SatuSehatSyncContext.safe(rs.getString("berat")).replace(",", "."));
                        double tb = Double.parseDouble(SatuSehatSyncContext.safe(rs.getString("tinggi")).replace(",", "."));
                        if (bb > 0 && tb > 0) {
                            double bsa = Math.sqrt((tb * bb) / 3600.0);
                            String eff = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"), rs.getString("jam_rawat"));
                            String j = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"vital-signs\",\"display\":\"Vital Signs\"}]}],"
                                    + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8277-6\",\"display\":\"Body surface area\"}]},"
                                    + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + eff + "\","
                                    + "\"valueQuantity\":{\"value\":" + String.format(Locale.US, "%.2f", bsa) + ",\"unit\":\"m2\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"m2\"}}";
                            sent += postTracked(noRawat, "ANTRO", "BSA", "Observation", j, tracked);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // Head-to-Toe 4 tabel umum
        String[][] organs11 = {
            {"kepala", "KEPALA", "10199-8", "Physical findings of Head Narrative"},
            {"mata", "MATA", "10197-2", "Physical findings of Eye Narrative"},
            {"gigi", "GIGI", "85910-8", "Physical findings of Teeth and gum Narrative"},
            {"tht", "THT", "10195-6", "Physical findings of Ear Narrative"},
            {"thoraks", "THORAKS", "11391-0", "Physical findings of Chest Narrative"},
            {"jantung", "JANTUNG", "10200-4", "Physical findings of Heart Narrative"},
            {"paru", "PARU", "10206-1", "Physical findings of Lung Narrative"},
            {"abdomen", "ABDOMEN", "10191-5", "Physical findings of Abdomen Narrative"},
            {"genital", "GENITAL", "11400-9", "Physical findings of Genitalia Narrative"},
            {"ekstremitas", "EKSTREMITAS", "10196-4", "Physical findings of Extremities Narrative"},
            {"kulit", "KULIT", "10203-8", "Physical findings of Skin Narrative"}
        };
        String[] tbl11 = {"penilaian_medis_ranap", "penilaian_medis_ranap_kandungan", "penilaian_medis_ranap_anak", "penilaian_medis_ranap_icu"};
        for (String tbl : tbl11) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "select kd_dokter, tanggal, kepala, mata, gigi, tht, thoraks, jantung, paru, abdomen, genital, ekstremitas, kulit from " + tbl + " where no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String idDok = ctx.resolvePractitioner("", rs.getString("kd_dokter"), idDokDef);
                        String eff = ctx.clampIsoDateTime(rs.getString("tanggal"));
                        if (eff.isEmpty()) eff = defIso;
                        for (String[] o : organs11) {
                            String v = SatuSehatSyncContext.safe(rs.getString(o[0]));
                            if (!isMeaningful(v)) continue;
                            sent += postTracked(noRawat, "HTT", o[1], "Observation", buildObsExam(o[2], o[3], idP, nama, idEnc, eff, idDok, v), tracked);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return sent;
    }

    private String buildObsExam(String code, String disp, String idP, String nama, String idEnc, String eff, String idDok, String val) {
        return "{\"resourceType\":\"Observation\",\"status\":\"final\","
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"Exam\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + code + "\",\"display\":\"" + disp + "\"}]},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + eff + "\","
                + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                + "\"valueString\":\"" + ctx.esc(val) + "\"}";
    }

    private int syncFungsional(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        int sent = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select tanggal, nip1, concat_ws(', ', riwayat_psiko_kondisi_psiko, riwayat_psiko_perilaku, riwayat_psiko_gangguan_jiwa) psiko, "
                + "ifnull(pengkajian_fungsi_kemampuan_sehari,'') adl from penilaian_awal_keperawatan_ranap where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String eff = ctx.clampIsoDateTime(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defIso;
                    String idPerf = ctx.resolvePractitioner("", rs.getString("nip1"), idDokDef);
                    String psiko = SatuSehatSyncContext.safe(rs.getString("psiko"));
                    if (isMeaningful(psiko)) {
                        sent += postTracked(noRawat, "FUNG", "PSIKOLOGIS", "Observation",
                                buildObsExam("8693-4", "Mental status Narrative", idP, nama, idEnc, eff, idPerf, psiko), tracked);
                    }
                    String adl = SatuSehatSyncContext.safe(rs.getString("adl"));
                    if (isMeaningful(adl)) {
                        sent += postTracked(noRawat, "FUNG", "ADL", "Observation",
                                buildObsExam("96761-2", "Total score Barthel Index", idP, nama, idEnc, eff, idPerf, adl), tracked);
                    }
                }
            }
        } catch (Exception ignored) {}
        return sent;
    }

    private int syncGoalProgress(String noRawat, String idP) {
        int updated = 0;
        // 1. POST /Goal awal bila belum pernah dikirim ke satu_sehat_goal
        String[][] goalSources = {
            {"ranap", "select tanggal, rencana as nilai, nip1 as nip, kd_dokter from penilaian_awal_keperawatan_ranap where no_rawat=?"},
            {"kebidanan_ranap", "select tanggal, masalah_keperawatan as nilai, nip1 as nip, kd_dokter from penilaian_awal_keperawatan_kebidanan_ranap where no_rawat=?"},
            {"ranap_bayi", "select tanggal, rencana as nilai, nip1 as nip, kd_dokter from penilaian_awal_keperawatan_ranap_bayi where no_rawat=?"}
        };
        for (String[] gs : goalSources) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(gs[1])) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String tgl = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                        String nilai = SatuSehatSyncContext.safe(rs.getString("nilai"));
                        if (!isMeaningful(nilai)) continue;
                        String sudah = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                                "select ifnull(id_goal,'') from satu_sehat_goal where no_rawat=? and sumber=? and tanggal=? limit 1",
                                noRawat, gs[0], tgl));
                        if (!sudah.isEmpty()) continue;

                        String idPrak = ctx.resolvePractitioner("", rs.getString("nip"), rs.getString("kd_dokter"));
                        String idCond = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                                "select ifnull(id_condition,'') from satu_sehat_condition where no_rawat=? and ifnull(id_condition,'')<>'' limit 1", noRawat));
                        if (idCond.isEmpty()) {
                            idCond = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                                    "select ifnull(id_condition,'') from satu_sehat_condition_keluhan where no_rawat=? and ifnull(id_condition,'')<>'' limit 1", noRawat));
                        }
                        String statusDate = tgl.length() >= 10 ? tgl.substring(0, 10) : "";
                        String json = "{\"resourceType\":\"Goal\",\"lifecycleStatus\":\"planned\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-category\",\"code\":\"nursing\",\"display\":\"Nursing\"}]}],"
                                + "\"description\":{\"text\":\"" + ctx.esc(nilai) + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"statusDate\":\"" + statusDate + "\""
                                + (idPrak.isEmpty() ? "" : ",\"expressedBy\":{\"reference\":\"Practitioner/" + idPrak + "\"}")
                                + (idCond.isEmpty() ? "" : ",\"addresses\":[{\"reference\":\"Condition/" + idCond + "\"}]")
                                + "}";
                        String newGoalId = ctx.postForId("/Goal", json);
                        if (!newGoalId.isEmpty()) {
                            try (PreparedStatement w = ctx.getConnection().prepareStatement(
                                    "replace into satu_sehat_goal (no_rawat,sumber,tanggal,id_goal,lifecycle_status,status_kirim,pesan_error,tgl_kirim) values (?,?,?,?,'planned','Terkirim','',now())")) {
                                w.setString(1, noRawat);
                                w.setString(2, gs[0]);
                                w.setString(3, tgl);
                                w.setString(4, newGoalId);
                                w.executeUpdate();
                            } catch (Exception ignored) {}
                            updated++;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // 2. PUT /Goal/:id untuk update progress & pencapaian tujuan perawatan
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select sumber, tanggal, id_goal, ifnull(lifecycle_status,'planned') lc from satu_sehat_goal where no_rawat=? and ifnull(id_goal,'')<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idGoal = SatuSehatSyncContext.safe(rs.getString("id_goal"));
                    String curLc = SatuSehatSyncContext.safe(rs.getString("lc"));
                    if ("completed".equalsIgnoreCase(curLc) || "cancelled".equalsIgnoreCase(curLc)) continue;
                    String sttsPulang = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                            "select stts_pulang from kamar_inap where no_rawat=? and stts_pulang not in ('-','Pindah Kamar') order by tgl_keluar desc, jam_keluar desc limit 1", noRawat));
                    String targetLc = "", achCode = "", achDisp = "";
                    if (!sttsPulang.isEmpty()) {
                        String low = sttsPulang.toLowerCase();
                        if (low.contains("membaik") || low.contains("sembuh")) {
                            targetLc = "completed"; achCode = "achieved"; achDisp = "Achieved";
                        } else if (low.contains("meninggal")) {
                            targetLc = "cancelled"; achCode = "not-achieved"; achDisp = "Not Achieved";
                        } else {
                            targetLc = "completed"; achCode = "not-achieved"; achDisp = "Not Achieved";
                        }
                    } else if ("planned".equalsIgnoreCase(curLc)) {
                        String adaEval = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                                "select tgl_perawatan from pemeriksaan_ranap where no_rawat=? and (evaluasi<>'' or penilaian<>'') limit 1", noRawat));
                        if (!adaEval.isEmpty()) {
                            targetLc = "active"; achCode = "in-progress"; achDisp = "In Progress";
                        }
                    }
                    if (targetLc.isEmpty() || targetLc.equalsIgnoreCase(curLc)) continue;
                    String json = "{\"resourceType\":\"Goal\",\"id\":\"" + idGoal + "\",\"lifecycleStatus\":\"" + targetLc + "\","
                            + "\"achievementStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-achievement\",\"code\":\"" + achCode + "\",\"display\":\"" + achDisp + "\"}]},"
                            + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/goal-category\",\"code\":\"nursing\",\"display\":\"Nursing\"}]}],"
                            + "\"description\":{\"text\":\"Tujuan Perawatan Ranap\"},\"subject\":{\"reference\":\"Patient/" + idP + "\"}}";
                    String resId = ctx.putForId("/Goal/" + idGoal, json);
                    if (!resId.isEmpty()) {
                        try (PreparedStatement u = ctx.getConnection().prepareStatement(
                                "update satu_sehat_goal set lifecycle_status=? where no_rawat=? and id_goal=?")) {
                            u.setString(1, targetLc);
                            u.setString(2, noRawat);
                            u.setString(3, idGoal);
                            u.executeUpdate();
                        } catch (Exception ignored) {}
                        updated++;
                    }
                }
            }
        } catch (Exception ignored) {}
        return updated;
    }

    private int syncCarePlanDanEdukasi(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        int sent = 0;
        for (String tbl : MEDIS_ANAM_TABLES) {
            String colTata = "penilaian_medis_ranap_jantung".equals(tbl) ? "terapi" : "tata";
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "select kd_dokter, tanggal, " + colTata + " as tata from " + tbl + " where no_rawat=? and " + colTata + "<>'' limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String tata = SatuSehatSyncContext.safe(rs.getString("tata"));
                        if (isMeaningful(tata)) {
                            String eff = ctx.clampIsoDateTime(rs.getString("tanggal"));
                            if (eff.isEmpty()) eff = defIso;
                            String idDok = ctx.resolvePractitioner("", rs.getString("kd_dokter"), idDokDef);
                            String cp = "{\"resourceType\":\"CarePlan\",\"status\":\"active\",\"intent\":\"plan\",\"title\":\"Rencana Rawat Pasien\","
                                    + "\"description\":\"" + ctx.esc(tata) + "\",\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"created\":\"" + eff + "\""
                                    + (idDok.isEmpty() ? "" : ",\"author\":{\"reference\":\"Practitioner/" + idDok + "\"}") + "}";
                            sent += postTracked(noRawat, "CP", "RENCANA_RAWAT", "CarePlan", cp, tracked);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return sent;
    }

    private int syncKondisiHarian(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        String lastKey = "", lastText = "", lastEff = defIso, lastNip = "";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select tgl_perawatan, jam_rawat, keluhan, penilaian, nip from pemeriksaan_ranap where no_rawat=? and (keluhan<>'' or penilaian<>'') order by tgl_perawatan asc, jam_rawat asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String k = SatuSehatSyncContext.safe(rs.getString("keluhan"));
                    String p = SatuSehatSyncContext.safe(rs.getString("penilaian"));
                    String txt = isMeaningful(k) && isMeaningful(p) ? (k + " | " + p) : (isMeaningful(p) ? p : k);
                    if (!isMeaningful(txt)) continue;
                    lastKey = SatuSehatSyncContext.safe(rs.getString("tgl_perawatan")) + " " + SatuSehatSyncContext.safe(rs.getString("jam_rawat"));
                    lastText = txt;
                    lastEff = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"), rs.getString("jam_rawat"));
                    lastNip = SatuSehatSyncContext.safe(rs.getString("nip"));
                }
            }
        } catch (Exception ignored) {}
        if (lastText.isEmpty() || lastKey.equals(tracked.get("COND_HARIAN_LAST::KEY"))) return 0;

        String idDok = ctx.resolvePractitioner("", lastNip, idDokDef);
        String existingId = SatuSehatSyncContext.safe(tracked.get("COND_HARIAN::UTAMA"));
        if (existingId.isEmpty()) {
            String newId = ctx.postForId("/Condition", buildCond("active", "Active", "problem-list-item", "Problem List Item", lastText, idP, nama, idEnc, lastEff, idDok));
            if (!newId.isEmpty()) {
                saveTracked(noRawat, "COND_HARIAN", "UTAMA", "Condition", newId);
                saveTracked(noRawat, "COND_HARIAN_LAST", "KEY", "Condition", lastKey);
                return 1;
            }
        } else {
            String putJson = "{\"resourceType\":\"Condition\",\"id\":\"" + existingId + "\","
                    + buildCond("active", "Active", "problem-list-item", "Problem List Item", lastText, idP, nama, idEnc, lastEff, idDok).substring(1);
            if (!ctx.putForId("/Condition/" + existingId, putJson).isEmpty()) {
                saveTracked(noRawat, "COND_HARIAN_LAST", "KEY", "Condition", lastKey);
                return 1;
            }
        }
        return 0;
    }

    private int syncFarmasiDanAlkesPulang(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        int sent = 0;
        // Obat Dibawa Pulang
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select rp.kode_brng, rp.tanggal, rp.jam, rp.jml_barang, rp.dosis, ifnull(ssm.id_medication,'') id_med, ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_display,'') obat_disp, ifnull(ssmo.denominator_code,'TAB') denom_code "
                + "from resep_pulang rp left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=rp.kode_brng left join satu_sehat_medication ssm on ssm.kode_brng=rp.kode_brng where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = SatuSehatSyncContext.safe(rs.getString("kode_brng")) + "|" + SatuSehatSyncContext.safe(rs.getString("tanggal")) + "|" + SatuSehatSyncContext.safe(rs.getString("jam"));
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_med"));
                    String obatCode = SatuSehatSyncContext.safe(rs.getString("obat_code"));
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;
                    String eff = ctx.clampIsoDateTime(rs.getString("tanggal"), rs.getString("jam"));
                    if (eff.isEmpty()) eff = defIso;
                    String medRef = !idMed.isEmpty()
                            ? "\"medicationReference\":{\"reference\":\"Medication/" + idMed + "\",\"display\":\"" + ctx.esc(rs.getString("obat_disp")) + "\"}"
                            : "\"medicationCodeableConcept\":{\"coding\":[{\"system\":\"http://sys-ids.kemkes.go.id/kfa\",\"code\":\"" + ctx.esc(obatCode) + "\",\"display\":\"" + ctx.esc(rs.getString("obat_disp")) + "\"}]}";
                    String mr = "{\"resourceType\":\"MedicationRequest\",\"status\":\"completed\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/medicationrequest-category\",\"code\":\"discharge\",\"display\":\"Discharge\"}]}],"
                            + medRef + ",\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"authoredOn\":\"" + eff + "\","
                            + (idDokDef.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokDef + "\"},")
                            + "\"dosageInstruction\":[{\"text\":\"" + ctx.esc(rs.getString("dosis")) + "\"}]}";
                    sent += postTracked(noRawat, "MED_REQ_PULANG", key, "MedicationRequest", mr, tracked);
                    String md = "{\"resourceType\":\"MedicationDispense\",\"status\":\"completed\","
                            + "\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/medicationdispense-category\",\"code\":\"discharge\",\"display\":\"Discharge\"}]},"
                            + medRef + ",\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                            + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"quantity\":{\"value\":" + rs.getDouble("jml_barang") + ",\"unit\":\"" + ctx.esc(rs.getString("denom_code")) + "\"},"
                            + "\"whenHandedOver\":\"" + eff + "\"}";
                    sent += postTracked(noRawat, "MED_DISP_PULANG", key, "MedicationDispense", md, tracked);
                }
            }
        } catch (Exception ignored) {}
        return sent;
    }

    private int syncPemulanganPrognosisSpri(String noRawat, String idEnc, String idP, String nama, String idDokDef, String defIso, Map<String, String> tracked) {
        int sent = 0;
        // SPRI
        if (!tracked.containsKey("SPRI::UTAMA")) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "select b.no_surat, b.tgl_surat, b.diagnosa, ifnull(ss.id_servicerequest,'') id_old "
                    + "from bridging_surat_pri_bpjs b left join satu_sehat_servicerequest_spri ss on ss.no_surat=b.no_surat where b.no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && SatuSehatSyncContext.safe(rs.getString("id_old")).isEmpty()) {
                        String eff = ctx.clampIsoDateTime(rs.getString("tgl_surat"), "08:00:00");
                        if (eff.isEmpty()) eff = defIso;
                        String sr = "{\"resourceType\":\"ServiceRequest\",\"status\":\"active\",\"intent\":\"order\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"3457005\",\"display\":\"Patient referral\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"737481003\",\"display\":\"Inpatient care management\"}],\"text\":\"SPRI " + ctx.esc(rs.getString("no_surat")) + " - " + ctx.esc(rs.getString("diagnosa")) + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"authoredOn\":\"" + eff + "\"}";
                        sent += postTracked(noRawat, "SPRI", "UTAMA", "ServiceRequest", sr, tracked);
                    }
                }
            } catch (Exception ignored) {}
        }
        return sent;
    }
}
