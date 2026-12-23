package khanzahmsservicesatusehat;

import fungsi.SatuSehatBundelKelengkapan;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinkronisasi resource klinis SATUSEHAT:
 * Condition (O09->Z35), Procedure, Observation TTV (14 tabel RME lintas Ralan/IGD/Ranap),
 * Observation ANC & INC (Persalinan), ClinicalImpression, CarePlan, Diet Gizi, AllergyIntolerance.
 */
public class ServiceKlinisSync {
    private final SatuSehatSyncContext ctx;

    public ServiceKlinisSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        syncCondition(tgl1, tgl2);
        syncProcedure(tgl1, tgl2);
        syncObservationTTV(tgl1, tgl2);
        syncAncAndInc(tgl1, tgl2);
        new ServiceKeperawatanDanAncCompositionSync(ctx).sync(tgl1, tgl2);
        new ServiceNeonatusSync(ctx).sync(tgl1, tgl2);
        syncClinicalImpression(tgl1, tgl2);
        syncCarePlan(tgl1, tgl2);
        syncDietGizi(tgl1, tgl2);
        syncAllergyIntolerance(tgl1, tgl2);
        syncServiceRequestKontrol(tgl1, tgl2);
        syncServiceRequestKonsultasi(tgl1, tgl2);
        syncPengkajianAwalRanap(tgl1, tgl2);
        new ServiceRanapSync(ctx).sync(tgl1, tgl2);
    }

    private void syncCondition(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "reg_periksa.tgl_registrasi, reg_periksa.jam_reg, " +
            "satu_sehat_encounter.id_encounter, diagnosa_pasien.kd_penyakit, ifnull(penyakit.nm_penyakit,'') as nm_penyakit, diagnosa_pasien.status " +
            "from diagnosa_pasien " +
            "inner join reg_periksa on diagnosa_pasien.no_rawat=reg_periksa.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join penyakit on diagnosa_pasien.kd_penyakit=penyakit.kd_penyakit " +
            "left join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat " +
            "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit and satu_sehat_condition.status=diagnosa_pasien.status " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_condition.id_condition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idEncounter.isEmpty() || idPasien.isEmpty()) continue;

                    String kdPenyakit = rs.getString("kd_penyakit");
                    String nmPenyakit = SatuSehatSyncContext.safe(rs.getString("nm_penyakit"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String stts = rs.getString("status");

                    String kdSs = SatuSehatSyncContext.safe(kdPenyakit).replace(" ", "").toUpperCase();
                    if (kdSs.startsWith("O09")) kdSs = kdSs.replaceFirst("O09", "Z35");

                    String tglReg = SatuSehatSyncContext.safe(rs.getString("tgl_registrasi"));
                    String jamReg = SatuSehatSyncContext.safe(rs.getString("jam_reg"));
                    String tglIso = tglReg.length() >= 10 ? tglReg.substring(0, 10) + "T" + (jamReg.length() >= 8 ? jamReg.substring(0, 8) : "00:00:00") + "+07:00" : "";
                    String tglJson = tglIso.isEmpty() ? "" : ",\"onsetDateTime\": \"" + tglIso + "\",\"recordedDate\": \"" + tglIso + "\"";

                    String json = "{" +
                        "\"resourceType\": \"Condition\"," +
                        "\"clinicalStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\": \"active\",\"display\": \"Active\"}]}," +
                        "\"verificationStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\",\"code\": \"confirmed\",\"display\": \"Confirmed\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\": \"encounter-diagnosis\",\"display\": \"Encounter Diagnosis\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"http://hl7.org/fhir/sid/icd-10\",\"code\": \"" + ctx.esc(kdSs) + "\",\"display\": \"" + ctx.esc(nmPenyakit) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\",\"display\": \"Diagnosa " + ctx.esc(nmPasien) + " selama kunjungan\"}" +
                        tglJson +
                    "}";

                    String idCond = ctx.postForId("/Condition", json);
                    if (!idCond.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{noRawat, kdPenyakit, stts, idCond});
                        ctx.log("[Condition] " + noRawat + " (" + kdPenyakit + ") -> " + idCond);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Condition] Error: " + e.getMessage());
        }
    }

    private void syncProcedure(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "reg_periksa.tgl_registrasi, reg_periksa.jam_reg, satu_sehat_encounter.id_encounter, " +
            "prosedur_pasien.kode, ifnull(icd9.deskripsi_panjang,'') as deskripsi, prosedur_pasien.status " +
            "from prosedur_pasien " +
            "inner join reg_periksa on prosedur_pasien.no_rawat=reg_periksa.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join icd9 on prosedur_pasien.kode=icd9.kode " +
            "left join satu_sehat_procedure on satu_sehat_procedure.no_rawat=prosedur_pasien.no_rawat " +
            "and satu_sehat_procedure.kode=prosedur_pasien.kode and satu_sehat_procedure.status=prosedur_pasien.status " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_procedure.id_procedure,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idEncounter.isEmpty() || idPasien.isEmpty()) continue;

                    String kode = rs.getString("kode");
                    String deskripsi = SatuSehatSyncContext.safe(rs.getString("deskripsi"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String stts = rs.getString("status");
                    String startIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));

                    String json = "{" +
                        "\"resourceType\": \"Procedure\"," +
                        "\"status\": \"completed\"," +
                        "\"category\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"103693007\",\"display\": \"Diagnostic procedure\"}],\"text\": \"Diagnostic procedure\"}," +
                        "\"code\": {\"coding\": [{\"system\": \"http://hl7.org/fhir/sid/icd-9-cm\",\"code\": \"" + ctx.esc(kode) + "\",\"display\": \"" + ctx.esc(deskripsi) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\",\"display\": \"Prosedur " + ctx.esc(nmPasien) + " selama kunjungan\"}," +
                        "\"performedPeriod\": {\"start\": \"" + startIso + "\",\"end\": \"" + startIso + "\"}" +
                    "}";

                    String idProc = ctx.postForId("/Procedure", json);
                    if (!idProc.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_procedure", "?,?,?,?", "Prosedur", 4, new String[]{noRawat, kode, stts, idProc});
                        ctx.log("[Procedure] " + noRawat + " (" + kode + ") -> " + idProc);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Procedure] Error: " + e.getMessage());
        }
    }

    private void syncObservationTTV(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "reg_periksa.kd_dokter, reg_periksa.status_lanjut, satu_sehat_encounter.id_encounter " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and reg_periksa.stts <> 'Belum'";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String noRm = rs.getString("no_rkm_medis");
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    if (idEncounter.isEmpty()) continue;

                    List<SatuSehatBundelKelengkapan.TtvRow> daftarTtv = SatuSehatBundelKelengkapan.getDaftarTTV(ctx.getConnection(), noRawat);
                    if (daftarTtv.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(noRawat, noRm, rs.getString("no_ktp"), nmPasien);
                    if (idPasien.isEmpty()) continue;

                    String defaultDokter = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                    if ("Ranap".equalsIgnoreCase(rs.getString("status_lanjut"))) {
                        String dpjp = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select kd_dokter from dpjp_ranap where no_rawat=? limit 1", noRawat));
                        if (!dpjp.isEmpty()) defaultDokter = dpjp;
                    }
                    sendTtvRows(noRawat, idEncounter, idPasien, nmPasien, noRm, defaultDokter, daftarTtv);
                }
            }
        } catch (Exception e) {
            ctx.log("[ObservationTTV] Error: " + e.getMessage());
        }
    }

    private void sendTtvRows(String noRawat, String idEncounter, String idPasien, String nmPasien, String noRm, String defaultKdDokter, List<SatuSehatBundelKelengkapan.TtvRow> rows) {
        for (SatuSehatBundelKelengkapan.TtvRow row : rows) {
            String status = row.status;
            String tgl = row.tglPerawatan;
            String jam = row.jamRawat;
            String effectiveDt = ctx.clampIsoDateTime(tgl, jam);
            String idDokter = ctx.resolvePractitioner("", row.nip, defaultKdDokter);
            if (idDokter.isEmpty()) continue;

            boolean isBayi = false;
            try {
                String umurHariStr = ctx.Sequel.cariIsi("select TIMESTAMPDIFF(DAY, tgl_lahir, ?) from pasien where no_rkm_medis=?", tgl, noRm);
                if (!umurHariStr.isEmpty() && Integer.parseInt(umurHariStr) <= 365) {
                    isBayi = true;
                }
            } catch (Exception ignored) {}
            if (!isBayi && nmPasien.toUpperCase().startsWith("BY")) {
                isBayi = true;
            }
            String area = "Ranap".equals(status) ? "Rawat Inap" : "Rawat Jalan/IGD";

            Double valSuhu = cleanDouble(row.suhu);
            if (valSuhu != null && valSuhu > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvsuhu", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "8310-5", "Body temperature", "Suhu Badan di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valSuhu), "degree Celsius", "Cel");
            }

            Double valResp = cleanDouble(row.respirasi);
            if (valResp != null && valResp > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvrespirasi", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "9279-1", "Respiratory rate", "Respirasi di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valResp), "breaths/minute", "/min");
            }

            Double valNadi = cleanDouble(row.nadi);
            if (valNadi != null && valNadi > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvnadi", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "8867-4", "Heart rate", "Nadi di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valNadi), "beats/minute", "/min");
            }

            Double valSpo2 = cleanDouble(row.spo2);
            if (valSpo2 != null && valSpo2 > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvspo2", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "59408-5", "Oxygen saturation", "SpO2 di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valSpo2), "percent saturation", "%");
            }

            Double valGcs = cleanGCS(row.gcs);
            if (valGcs != null && valGcs >= 3 && valGcs <= 15) {
                sendSingleTtvQuantity("satu_sehat_observationttvgcs", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "9269-2", "Glasgow coma score total", "GCS di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valGcs.intValue()), "", "{score}");
            }

            String valKesadaran = cleanKesadaran(row.kesadaran);
            if (valKesadaran != null && !valKesadaran.isEmpty() && cariIdObservation("satu_sehat_observationttvkesadaran", noRawat, tgl, jam, status).isEmpty()) {
                String json = "{" +
                    "\"resourceType\": \"Observation\"," +
                    "\"status\": \"final\"," +
                    "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"exam\", \"display\": \"Exam\"}]}]," +
                    "\"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"1104441000000107\", \"display\": \"ACVPU (Alert Confusion Voice Pain Unresponsive) scale score\"}]}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                    "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                    "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Kesadaran di " + area + ", Pasien " + ctx.esc(nmPasien) + " Pada Tanggal " + tgl + " Jam " + jam + "\"}," +
                    "\"effectiveDateTime\": \"" + effectiveDt + "\",\"issued\": \"" + effectiveDt + "\"," +
                    "\"valueCodeableConcept\": {\"text\": \"" + valKesadaran + "\"}" +
                "}";
                String idObs = ctx.postForId("/Observation", json);
                if (!idObs.isEmpty()) simpanObservationLokal("satu_sehat_observationttvkesadaran", noRawat, tgl, jam, status, idObs);
            }

            double[] valTensi = cleanTensi(row.tensi);
            if (valTensi != null && cariIdObservation("satu_sehat_observationttvtensi", noRawat, tgl, jam, status).isEmpty()) {
                String json = "{" +
                    "\"resourceType\": \"Observation\"," +
                    "\"status\": \"final\"," +
                    "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                    "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"35094-2\", \"display\": \"Blood pressure panel\"}], \"text\": \"Blood pressure systolic & diastolic\"}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                    "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                    "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Tensi di " + area + ", Pasien " + ctx.esc(nmPasien) + " Pada Tanggal " + tgl + " Jam " + jam + "\"}," +
                    "\"effectiveDateTime\": \"" + effectiveDt + "\",\"issued\": \"" + effectiveDt + "\"," +
                    "\"component\": [" +
                        "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8480-6\", \"display\": \"Systolic blood pressure\"}]}, \"valueQuantity\": {\"value\": " + valTensi[0] + ", \"unit\": \"mmHg\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"mm[Hg]\"}}," +
                        "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8462-4\", \"display\": \"Diastolic blood pressure\"}]}, \"valueQuantity\": {\"value\": " + valTensi[1] + ", \"unit\": \"mmHg\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"mm[Hg]\"}}" +
                    "]" +
                "}";
                String idObs = ctx.postForId("/Observation", json);
                if (!idObs.isEmpty()) simpanObservationLokal("satu_sehat_observationttvtensi", noRawat, tgl, jam, status, idObs);
            }

            Double valTb = cleanDouble(row.tinggi);
            if (valTb != null && valTb > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvtb", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "8302-2", "Body height", "Tinggi Badan di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valTb), "centimeter", "cm");
            }

            Double valBb = cleanDouble(row.berat);
            if (valBb != null && valBb > 0) {
                String[] bbData = cleanBB(valBb, isBayi);
                sendSingleTtvQuantity("satu_sehat_observationttvbb", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "29463-7", "Body Weight", "Berat Badan di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    bbData[0], bbData[1], bbData[2]);
            }

            Double valLp = cleanDouble(row.lp);
            if (valLp != null && valLp > 0) {
                sendSingleTtvQuantity("satu_sehat_observationttvlp", noRawat, tgl, jam, status, idEncounter, idPasien, idDokter, effectiveDt,
                    "8280-0", "Waist Circumference at umbilicus by Tape measure", "Lingkar Perut di " + area + ", Pasien " + nmPasien + " Pada Tanggal " + tgl + " Jam " + jam,
                    String.valueOf(valLp), "centimeter", "cm");
            }
        }
    }

    private void sendSingleTtvQuantity(String table, String noRawat, String tgl, String jam, String status,
            String idEncounter, String idPasien, String idDokter, String effectiveDt,
            String loinc, String loincDisplay, String encDisplay, String valueJsonNum, String unit, String ucumCode) {
        if (!cariIdObservation(table, noRawat, tgl, jam, status).isEmpty()) return;
        String unitPart = (unit == null || unit.isEmpty()) ? "" : "\"unit\": \"" + unit + "\", ";
        String json = "{" +
            "\"resourceType\": \"Observation\"," +
            "\"status\": \"final\"," +
            "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
            "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + loinc + "\", \"display\": \"" + loincDisplay + "\"}]}," +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
            "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"" + ctx.esc(encDisplay) + "\"}," +
            "\"effectiveDateTime\": \"" + effectiveDt + "\",\"issued\": \"" + effectiveDt + "\"," +
            "\"valueQuantity\": {\"value\": " + valueJsonNum + ", " + unitPart + "\"system\": \"http://unitsofmeasure.org\", \"code\": \"" + ucumCode + "\"}" +
        "}";
        String idObs = ctx.postForId("/Observation", json);
        if (!idObs.isEmpty()) {
            simpanObservationLokal(table, noRawat, tgl, jam, status, idObs);
        }
    }

    private String cariIdObservation(String tabel, String noRawat, String tglPerawatan, String jamRawat, String status) {
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select id_observation from " + tabel + " where no_rawat=? and tgl_perawatan=? and jam_rawat=? and status=? limit 1")) {
            ps.setString(1, noRawat);
            ps.setString(2, tglPerawatan);
            ps.setString(3, jamRawat);
            ps.setString(4, status);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return SatuSehatSyncContext.safe(rs.getString(1));
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void simpanObservationLokal(String tabel, String noRawat, String tglPerawatan, String jamRawat, String status, String idObservation) {
        if (!ctx.Sequel.menyimpantf2(tabel, "?,?,?,?,?", "Observation " + tabel, 5, new String[]{noRawat, tglPerawatan, jamRawat, status, idObservation})) {
            ctx.Sequel.mengedittf2(tabel, "no_rawat=? and tgl_perawatan=? and jam_rawat=? and status=?", "id_observation=?", 5,
                new String[]{idObservation, noRawat, tglPerawatan, jamRawat, status});
        }
    }

    private void syncAncAndInc(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, reg_periksa.status_lanjut, " +
            "satu_sehat_encounter.id_encounter " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and (" +
            "  exists (select 1 from penilaian_awal_keperawatan_kebidanan where no_rawat=reg_periksa.no_rawat) or " +
            "  exists (select 1 from penilaian_awal_keperawatan_kebidanan_ranap where no_rawat=reg_periksa.no_rawat) or " +
            "  exists (select 1 from penilaian_medis_ralan_kandungan where no_rawat=reg_periksa.no_rawat) or " +
            "  exists (select 1 from penilaian_medis_ranap_kandungan where no_rawat=reg_periksa.no_rawat) or " +
            "  exists (select 1 from catatan_persalinan where no_rawat=reg_periksa.no_rawat) or " +
            "  exists (select 1 from penilaian_bayi_baru_lahir where no_rawat=reg_periksa.no_rawat)" +
            ")";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String noRm = rs.getString("no_rkm_medis");
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String nik = SatuSehatSyncContext.safe(rs.getString("no_ktp"));
                    String statusLanjut = rs.getString("status_lanjut");
                    String idEncounter = rs.getString("id_encounter");

                    String idPasien = ctx.resolvePatient(noRawat, noRm, nik, nmPasien);
                    if (idPasien.isEmpty()) continue;

                    sendAncForVisit(noRawat, idEncounter, idPasien, statusLanjut);
                    sendIncForVisit(noRawat, idEncounter, idPasien, nmPasien, statusLanjut);
                }
            }
        } catch (Exception e) {
            ctx.log("[ANC/INC] Error: " + e.getMessage());
        }
    }

    private void sendAncForVisit(String noRawat, String idEncounter, String idPasien, String statusLanjut) {
        String g = "", p = "", a = "", hidup = "", hpht = "", usiaHamil = "", tp = "", tfu = "", tbj = "", djj = "";
        String tglAsuhan = "", nipPetugas = "", kdDokter = "";
        boolean isRanap = "Ranap".equalsIgnoreCase(statusLanjut);

        String query = isRanap
            ? "select p.riwayat_persalinan_g, p.riwayat_persalinan_p, p.riwayat_persalinan_a, p.riwayat_persalinan_hidup, " +
              "p.riwayat_hamil_hpht, p.riwayat_hamil_usiahamil, p.riwayat_hamil_tp, " +
              "coalesce(nullif(p.pemeriksaan_kebidanan_tfu,''), m.tfu, '') as tfu, " +
              "coalesce(nullif(p.pemeriksaan_kebidanan_tbj,''), m.tbj, '') as tbj, " +
              "coalesce(nullif(p.pemeriksaan_kebidanan_djj,''), m.djj, '') as djj, " +
              "p.tanggal, coalesce(nullif(p.nip1,''), p.nip2, '') as nip, coalesce(nullif(p.kd_dokter,''), m.kd_dokter, reg.kd_dokter) as kd_dokter " +
              "from penilaian_awal_keperawatan_kebidanan_ranap p " +
              "inner join reg_periksa reg on p.no_rawat=reg.no_rawat " +
              "left join penilaian_medis_ranap_kandungan m on p.no_rawat=m.no_rawat where p.no_rawat=? limit 1"
            : "select p.g, p.p, p.a, p.hidup, p.hpht, p.usia_kehamilan, p.tp, " +
              "coalesce(nullif(p.tfu,''), m.tfu, '') as tfu, " +
              "coalesce(nullif(p.tbj,''), m.tbj, '') as tbj, " +
              "coalesce(nullif(p.bjj,''), m.djj, '') as djj, " +
              "p.tanggal, p.nip, coalesce(m.kd_dokter, reg.kd_dokter) as kd_dokter " +
              "from penilaian_awal_keperawatan_kebidanan p " +
              "inner join reg_periksa reg on p.no_rawat=reg.no_rawat " +
              "left join penilaian_medis_ralan_kandungan m on p.no_rawat=m.no_rawat where p.no_rawat=? limit 1";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(query)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    g = SatuSehatSyncContext.safe(rs.getString(1));
                    p = SatuSehatSyncContext.safe(rs.getString(2));
                    a = SatuSehatSyncContext.safe(rs.getString(3));
                    hidup = SatuSehatSyncContext.safe(rs.getString(4));
                    hpht = SatuSehatSyncContext.safe(rs.getString(5));
                    usiaHamil = SatuSehatSyncContext.safe(rs.getString(6));
                    tp = SatuSehatSyncContext.safe(rs.getString(7));
                    tfu = SatuSehatSyncContext.safe(rs.getString("tfu"));
                    tbj = SatuSehatSyncContext.safe(rs.getString("tbj"));
                    djj = SatuSehatSyncContext.safe(rs.getString("djj"));
                    tglAsuhan = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                    nipPetugas = SatuSehatSyncContext.safe(rs.getString("nip"));
                    kdDokter = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                }
            }
        } catch (Exception ignored) {}

        if (tglAsuhan.isEmpty()) {
            String tblM = isRanap ? "penilaian_medis_ranap_kandungan" : "penilaian_medis_ralan_kandungan";
            try (PreparedStatement psM = ctx.getConnection().prepareStatement("select tfu, tbj, djj, tanggal, kd_dokter from " + tblM + " where no_rawat=? limit 1")) {
                psM.setString(1, noRawat);
                try (ResultSet rsM = psM.executeQuery()) {
                    if (rsM.next()) {
                        tfu = SatuSehatSyncContext.safe(rsM.getString("tfu"));
                        tbj = SatuSehatSyncContext.safe(rsM.getString("tbj"));
                        djj = SatuSehatSyncContext.safe(rsM.getString("djj"));
                        tglAsuhan = SatuSehatSyncContext.safe(rsM.getString("tanggal"));
                        kdDokter = SatuSehatSyncContext.safe(rsM.getString("kd_dokter"));
                    }
                }
            } catch (Exception ignored) {}
        }

        if (tglAsuhan.isEmpty() && g.isEmpty() && tfu.isEmpty() && hpht.isEmpty()) return;

        String defDokter = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat));
        String idPraktisi = ctx.resolvePractitioner("", kdDokter.isEmpty() ? nipPetugas : kdDokter, defDokter);
        if (idPraktisi.isEmpty()) return;

        String tglIso = ctx.clampIsoDateTime(tglAsuhan);
        String tglPerawatan = tglIso.substring(0, 10);
        String jamRawat = tglIso.substring(11, 19);

        Integer gVal = parseInt(g);
        if (gVal != null) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11996-6", "[#] Pregnancies", "Gravida", tglIso, "integer", gVal, "");
        Integer pVal = parseInt(p);
        if (pVal != null) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11977-6", "[#] Parity", "Paritas", tglIso, "integer", pVal, "");
        Integer aVal = parseInt(a);
        if (aVal != null) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11612-9", "[#] Abortions", "Abortus", tglIso, "integer", aVal, "");
        Integer hVal = parseInt(hidup);
        if (hVal != null) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11638-4", "[#] Living children", "Anak Hidup", tglIso, "integer", hVal, "");
        if (hpht.matches("\\d{4}-\\d{2}-\\d{2}") && !hpht.startsWith("0000")) {
            sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "8665-2", "Last menstrual period start date", "HPHT", tglIso, "dateTime", hpht, "");
        }
        Double usiaVal = cleanDouble(usiaHamil);
        if (usiaVal != null && usiaVal > 0) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11884-4", "Gestational age Estimated", "Usia Kehamilan", tglIso, "quantity", usiaVal, "wk");
        if (tp.matches("\\d{4}-\\d{2}-\\d{2}") && !tp.startsWith("0000")) {
            sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11778-8", "Delivery date Estimated", "Taksiran Persalinan", tglIso, "dateTime", tp, "");
        }
        Double tfuVal = cleanDouble(tfu);
        if (tfuVal != null && tfuVal > 0) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11881-0", "Uterus Fundal height Tape measure", "Tinggi Fundus Uteri", tglIso, "quantity", tfuVal, "cm");
        Double tbjVal = cleanDouble(tbj);
        if (tbjVal != null && tbjVal > 0) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "11727-5", "Estimated weight of fetus", "Taksiran Berat Janin", tglIso, "quantity", tbjVal, "g");
        Double djjVal = cleanDouble(djj);
        if (djjVal != null && djjVal > 0) sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "55283-6", "Fetal Heart rate", "Denyut Jantung Janin", tglIso, "quantity", djjVal, "/min");

        sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi, "82810-3", "Pregnancy status", "Status Kehamilan", tglIso, "concept", "77386006:Pregnant", "");
    }

    private void sendIncForVisit(String noRawat, String idEncounter, String idPasien, String nmPasien, String statusLanjut) {
        String waktuMulai = "", waktuSelesai = "", kdDokter = "", nipPetugas = "";
        String macamPersalinan = "", apgar = "", bb = "", pb = "", ketuban = "", kontraksi = "", statusLahir = "", catatan = "";

        try (PreparedStatement psInc = ctx.getConnection().prepareStatement(
                "select cp.waktu_mulai, cp.waktu_selesai, cp.kd_dokter, cp.nip, cp.apgar_score, cp.bb, cp.pb, " +
                "cp.status_lahir, cp.ketuban, cp.kontraksi_uterus, cp.catatan, coalesce(nullif(pbn.macam_persalinan,''), 'Spontan') as macam_persalinan " +
                "from catatan_persalinan cp " +
                "left join reg_periksa r on r.no_rawat=cp.no_rawat " +
                "left join penilaian_bayi_baru_lahir pbn on pbn.no_rkm_medis_ibu=r.no_rkm_medis " +
                "where cp.no_rawat=? limit 1")) {
            psInc.setString(1, noRawat);
            try (ResultSet rsInc = psInc.executeQuery()) {
                if (rsInc.next()) {
                    waktuMulai = SatuSehatSyncContext.safe(rsInc.getString("waktu_mulai"));
                    waktuSelesai = SatuSehatSyncContext.safe(rsInc.getString("waktu_selesai"));
                    kdDokter = SatuSehatSyncContext.safe(rsInc.getString("kd_dokter"));
                    nipPetugas = SatuSehatSyncContext.safe(rsInc.getString("nip"));
                    apgar = SatuSehatSyncContext.safe(rsInc.getString("apgar_score"));
                    bb = SatuSehatSyncContext.safe(rsInc.getString("bb"));
                    pb = SatuSehatSyncContext.safe(rsInc.getString("pb"));
                    statusLahir = SatuSehatSyncContext.safe(rsInc.getString("status_lahir"));
                    ketuban = SatuSehatSyncContext.safe(rsInc.getString("ketuban"));
                    kontraksi = SatuSehatSyncContext.safe(rsInc.getString("kontraksi_uterus"));
                    catatan = SatuSehatSyncContext.safe(rsInc.getString("catatan"));
                    macamPersalinan = SatuSehatSyncContext.safe(rsInc.getString("macam_persalinan"));
                }
            }
        } catch (Exception ignored) {}

        if (macamPersalinan.isEmpty() || (waktuMulai.isEmpty() && waktuSelesai.isEmpty())) {
            try (PreparedStatement psBbl = ctx.getConnection().prepareStatement(
                    "select pbn.tanggal, pbn.jam, pbn.macam_persalinan, pbn.bblahir as bb, pbn.panjang_badan as pb, pbn.n1 as apgar, r.kd_dokter " +
                    "from penilaian_bayi_baru_lahir pbn inner join reg_periksa r on r.no_rawat=pbn.no_rawat " +
                    "where pbn.no_rawat=? or pbn.no_rkm_medis_ibu=(select no_rkm_medis from reg_periksa where no_rawat=?) limit 1")) {
                psBbl.setString(1, noRawat);
                psBbl.setString(2, noRawat);
                try (ResultSet rsBbl = psBbl.executeQuery()) {
                    if (rsBbl.next()) {
                        waktuMulai = rsBbl.getString("tanggal") + " " + rsBbl.getString("jam");
                        if (macamPersalinan.isEmpty()) macamPersalinan = SatuSehatSyncContext.safe(rsBbl.getString("macam_persalinan"));
                        if (bb.isEmpty()) bb = SatuSehatSyncContext.safe(rsBbl.getString("bb"));
                        if (pb.isEmpty()) pb = SatuSehatSyncContext.safe(rsBbl.getString("pb"));
                        if (apgar.isEmpty()) apgar = SatuSehatSyncContext.safe(rsBbl.getString("apgar"));
                        if (kdDokter.isEmpty()) kdDokter = SatuSehatSyncContext.safe(rsBbl.getString("kd_dokter"));
                    }
                }
            } catch (Exception ignored) {}
        }

        if (macamPersalinan.isEmpty() && apgar.isEmpty()) return;

        String defDokter = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat));
        String idPraktisi = ctx.resolvePractitioner("", kdDokter.isEmpty() ? nipPetugas : kdDokter, defDokter);
        if (idPraktisi.isEmpty()) return;

        String wPakai = !waktuSelesai.isEmpty() ? waktuSelesai : waktuMulai;
        String tglIso = ctx.clampIsoDateTime(wPakai);
        String tglPerawatan = tglIso.substring(0, 10);
        String jamRawat = tglIso.substring(11, 19);

        String snomed = "5174000:Spontaneous vaginal delivery";
        String mpLow = macamPersalinan.toLowerCase(Locale.ROOT);
        if (mpLow.contains("sc") || mpLow.contains("sectio") || mpLow.contains("caesar")) {
            snomed = "11466000:Cesarean section";
        } else if (mpLow.contains("vakum") || mpLow.contains("vacuum")) {
            snomed = "39499002:Vacuum extraction delivery";
        } else if (mpLow.contains("forceps") || mpLow.contains("tang") || mpLow.contains("cunam")) {
            snomed = "24545003:Forceps delivery";
        }

        sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi,
            "57071-3", "Obstetric delivery method", "Cara Persalinan (" + macamPersalinan + ")", tglIso, "concept", snomed, "");

        String apgarDigits = apgar.replaceAll("[^0-9]", "");
        if (!apgarDigits.isEmpty()) {
            try {
                int valApgar = Integer.parseInt(apgarDigits);
                if (valApgar >= 0 && valApgar <= 10) {
                    sendObsAnc(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idPasien, idPraktisi,
                        "9272-6", "1 minute Apgar Measure", "APGAR Score Menit 1", tglIso, "integer", valApgar, "{score}");
                }
            } catch (Exception ignored) {}
        }

        String compId = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
            "select id_composition from satu_sehat_composition where no_rawat=? and (coding_code='57074-7' or title like '%Persalinan%') limit 1", noRawat));
        if (compId.isEmpty()) {
            StringBuilder nar = new StringBuilder("<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\"><p><b>Laporan Persalinan (INC)</b></p>");
            nar.append("<p>Ibu: ").append(ctx.escHtml(nmPasien)).append("</p>");
            nar.append("<p>Cara Persalinan: ").append(ctx.escHtml(macamPersalinan)).append("</p>");
            if (!statusLahir.isEmpty()) nar.append("<p>Status Lahir: ").append(ctx.escHtml(statusLahir)).append("</p>");
            if (!bb.isEmpty()) nar.append("<p>BB Bayi: ").append(ctx.escHtml(bb)).append(" g</p>");
            if (!pb.isEmpty()) nar.append("<p>PB Bayi: ").append(ctx.escHtml(pb)).append(" cm</p>");
            if (!apgar.isEmpty()) nar.append("<p>APGAR: ").append(ctx.escHtml(apgar)).append("</p>");
            if (!ketuban.isEmpty()) nar.append("<p>Ketuban: ").append(ctx.escHtml(ketuban)).append("</p>");
            if (!kontraksi.isEmpty()) nar.append("<p>Kontraksi: ").append(ctx.escHtml(kontraksi)).append("</p>");
            if (!catatan.isEmpty()) nar.append("<p>Catatan: ").append(ctx.escHtml(catatan)).append("</p>");
            nar.append("</div>");

            String jsonComp = "{" +
                "\"resourceType\": \"Composition\"," +
                "\"identifier\": {\"system\": \"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat.replaceAll("/", "") + "-INC\"}," +
                "\"status\": \"final\"," +
                "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"57074-7\",\"display\": \"Labor and delivery note\"}]}," +
                "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"LP173421-1\",\"display\": \"Report\"}]}]," +
                "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"date\": \"" + tglIso + "\"," +
                "\"author\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
                "\"title\": \"Laporan Persalinan (Intranatal Care / INC)\"," +
                "\"section\": [{\"title\": \"Catatan Persalinan\",\"code\": {\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"57074-7\",\"display\": \"Labor and delivery note\"}]},\"text\": {\"status\": \"additional\",\"div\": \"" + nar + "\"}}]" +
            "}";
            String resId = ctx.postForId("/Composition", jsonComp);
            if (!resId.isEmpty()) {
                try (PreparedStatement psSave = ctx.getConnection().prepareStatement(
                        "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, coding_system, coding_display, title, tgl_composition, tgl_kirim) " +
                        "values (?, ?, 'final', '57074-7', 'http://loinc.org', 'Labor and delivery note', 'Laporan Persalinan (INC)', now(), now()) " +
                        "on duplicate key update id_composition=values(id_composition), tgl_kirim=now()")) {
                    psSave.setString(1, noRawat);
                    psSave.setString(2, resId);
                    psSave.executeUpdate();
                } catch (Exception ignored) {}
            }
        }
    }

    private void sendObsAnc(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
            String idEncounter, String idPasien, String idPraktisi,
            String kodeLoinc, String displayLoinc, String namaPemeriksaan,
            String tglIso, String tipeValue, Object val, String unit) {
        String existing = ctx.Sequel.cariIsi("select id_observation from satu_sehat_observation_anc where no_rawat=? and kode_loinc=? and ifnull(id_observation,'')!='' limit 1", noRawat, kodeLoinc);
        if (existing != null && !existing.trim().isEmpty()) return;

        String valueJson;
        if ("integer".equalsIgnoreCase(tipeValue)) {
            valueJson = "\"valueInteger\": " + val;
        } else if ("quantity".equalsIgnoreCase(tipeValue)) {
            valueJson = "\"valueQuantity\": {\"value\": " + val + ", \"unit\": \"" + unit + "\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"" + unit + "\"}";
        } else if ("dateTime".equalsIgnoreCase(tipeValue)) {
            String v = val.toString().trim();
            if (v.matches("^\\d{4}-\\d{2}-\\d{2}$")) v = v + "T00:00:00+07:00";
            valueJson = "\"valueDateTime\": \"" + v + "\"";
        } else if ("concept".equalsIgnoreCase(tipeValue)) {
            String[] parts = val.toString().split(":");
            String cCode = parts[0];
            String cDisp = parts.length > 1 ? parts[1] : parts[0];
            valueJson = "\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"" + cCode + "\", \"display\": \"" + cDisp + "\"}]}";
        } else {
            valueJson = "\"valueString\": \"" + ctx.esc(String.valueOf(val)) + "\"";
        }

        String json = "{" +
            "\"resourceType\": \"Observation\"," +
            "\"status\": \"final\"," +
            "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"exam\", \"display\": \"Exam\"}]}]," +
            "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + kodeLoinc + "\", \"display\": \"" + displayLoinc + "\"}]}," +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\": \"" + tglIso + "\",\"issued\": \"" + tglIso + "\"," +
            "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
            valueJson +
        "}";
        String idObs = ctx.postForId("/Observation", json);
        if (!idObs.isEmpty()) {
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "replace into satu_sehat_observation_anc (no_rawat, tgl_perawatan, jam_rawat, status, kode_loinc, nama_pemeriksaan, nilai, id_observation) values (?,?,?,?,?,?,?,?)")) {
                ps.setString(1, noRawat);
                ps.setString(2, tglPerawatan);
                ps.setString(3, jamRawat);
                ps.setString(4, statusLanjut);
                ps.setString(5, kodeLoinc);
                ps.setString(6, namaPemeriksaan);
                ps.setString(7, String.valueOf(val));
                ps.setString(8, idObs);
                ps.executeUpdate();
            } catch (Exception ignored) {}
        }
    }

    private void syncClinicalImpression(String tgl1, String tgl2) {
        syncClinicalImpressionByType(tgl1, tgl2, "Ralan", "pemeriksaan_ralan");
        syncClinicalImpressionByType(tgl1, tgl2, "Ranap", "pemeriksaan_ranap");
    }

    private void syncClinicalImpressionByType(String tgl1, String tgl2, String statusLanjut, String tbl) {
        String dateFilter = "Ranap".equals(statusLanjut)
            ? "inner join kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat where " + tbl + ".penilaian<>'' and kamar_inap.tgl_keluar between ? and ?"
            : "left join mutasi_berkas on mutasi_berkas.no_rawat=reg_periksa.no_rawat where " + tbl + ".penilaian<>'' and (reg_periksa.tgl_registrasi between ? and ? or date_format(mutasi_berkas.kembali,'%Y-%m-%d') between ? and ?)";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, satu_sehat_encounter.id_encounter, " +
            "pegawai.no_ktp as ktppraktisi, " + tbl + ".nip, " + tbl + ".tgl_perawatan, " + tbl + ".jam_rawat, " + tbl + ".penilaian, " +
            tbl + ".keluhan, " + tbl + ".pemeriksaan, satu_sehat_condition.kd_penyakit, penyakit.nm_penyakit, satu_sehat_condition.id_condition " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join satu_sehat_condition on satu_sehat_condition.no_rawat=reg_periksa.no_rawat and satu_sehat_condition.status=? " +
            "inner join penyakit on penyakit.kd_penyakit=satu_sehat_condition.kd_penyakit " +
            "inner join " + tbl + " on " + tbl + ".no_rawat=reg_periksa.no_rawat " +
            "inner join pegawai on " + tbl + ".nip=pegawai.nik " +
            "left join satu_sehat_clinicalimpression on satu_sehat_clinicalimpression.no_rawat=" + tbl + ".no_rawat " +
            "and satu_sehat_clinicalimpression.tgl_perawatan=" + tbl + ".tgl_perawatan " +
            "and satu_sehat_clinicalimpression.jam_rawat=" + tbl + ".jam_rawat " +
            "and satu_sehat_clinicalimpression.status=? " +
            dateFilter + " and ifnull(satu_sehat_clinicalimpression.id_clinicalimpression,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, statusLanjut);
            ps.setString(2, statusLanjut);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            if (!"Ranap".equals(statusLanjut)) {
                ps.setString(5, tgl1);
                ps.setString(6, tgl2);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("nip"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String dtIso = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"), rs.getString("jam_rawat"));
                    String kdPenyakit = SatuSehatSyncContext.safe(rs.getString("kd_penyakit")).replace(" ", "").toUpperCase();
                    if (kdPenyakit.startsWith("O09")) kdPenyakit = kdPenyakit.replaceFirst("O09", "Z35");

                    String json = "{" +
                        "\"resourceType\": \"ClinicalImpression\"," +
                        "\"status\": \"completed\"," +
                        "\"description\": \"" + ctx.escHtml(SatuSehatSyncContext.safe(rs.getString("keluhan")) + ", " + SatuSehatSyncContext.safe(rs.getString("pemeriksaan"))) + "\"," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"effectiveDateTime\": \"" + dtIso + "\",\"date\": \"" + dtIso + "\"," +
                        "\"assessor\": {\"reference\": \"Practitioner/" + idDokter + "\"}," +
                        "\"summary\": \"" + ctx.escHtml(rs.getString("penilaian")) + "\"," +
                        "\"finding\": [{\"itemCodeableConcept\": {\"coding\": [{\"system\": \"http://hl7.org/fhir/sid/icd-10\",\"code\": \"" + ctx.esc(kdPenyakit) + "\",\"display\": \"" + ctx.esc(rs.getString("nm_penyakit")) + "\"}]},\"itemReference\": {\"reference\": \"Condition/" + rs.getString("id_condition") + "\"}}]," +
                        "\"prognosisCodeableConcept\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/clinical-term\",\"code\": \"PR000001\",\"display\": \"Prognosis\"}]}]" +
                    "}";
                    String idCi = ctx.postForId("/ClinicalImpression", json);
                    if (!idCi.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_clinicalimpression", "?,?,?,?,?", "Clinical Impression", 5,
                            new String[]{noRawat, rs.getString("tgl_perawatan"), rs.getString("jam_rawat"), statusLanjut, idCi});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ClinicalImpression " + statusLanjut + "] Error: " + e.getMessage());
        }
    }

    private void syncCarePlan(String tgl1, String tgl2) {
        syncCarePlanByType(tgl1, tgl2, "Ralan", "pemeriksaan_ralan", "736271009", "Outpatient care plan");
        syncCarePlanByType(tgl1, tgl2, "Ranap", "pemeriksaan_ranap", "736353004", "Inpatient care plan");
    }

    private void syncCarePlanByType(String tgl1, String tgl2, String statusLanjut, String tbl, String catCode, String catDisplay) {
        String dateFilter = "Ranap".equals(statusLanjut)
            ? "inner join kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat where " + tbl + ".rtl<>'' and kamar_inap.tgl_keluar between ? and ?"
            : "left join mutasi_berkas on mutasi_berkas.no_rawat=reg_periksa.no_rawat where " + tbl + ".rtl<>'' and (reg_periksa.tgl_registrasi between ? and ? or date_format(mutasi_berkas.kembali,'%Y-%m-%d') between ? and ?)";

        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "satu_sehat_encounter.id_encounter, " + tbl + ".rtl, " + tbl + ".nip, pegawai.nama, pegawai.no_ktp as ktppraktisi, " +
            tbl + ".tgl_perawatan, " + tbl + ".jam_rawat " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tbl + " on " + tbl + ".no_rawat=reg_periksa.no_rawat " +
            "inner join pegawai on " + tbl + ".nip=pegawai.nik " +
            "left join satu_sehat_careplan on satu_sehat_careplan.no_rawat=" + tbl + ".no_rawat " +
            "and satu_sehat_careplan.tgl_perawatan=" + tbl + ".tgl_perawatan and satu_sehat_careplan.jam_rawat=" + tbl + ".jam_rawat " +
            dateFilter + " and ifnull(satu_sehat_careplan.id_careplan,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!"Ranap".equals(statusLanjut)) {
                ps.setString(3, tgl1);
                ps.setString(4, tgl2);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("nip"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String createdIso = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"), rs.getString("jam_rawat"));
                    String json = "{" +
                        "\"resourceType\": \"CarePlan\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/careplan/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat + "\"}]," +
                        "\"title\": \"Instruksi Medik dan Keperawatan Pasien\"," +
                        "\"status\": \"active\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"" + catCode + "\",\"display\": \"" + catDisplay + "\"}]}]," +
                        "\"intent\": \"plan\"," +
                        "\"description\": \"" + ctx.escHtml(rs.getString("rtl")) + "\"," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\",\"display\": \"Kunjungan " + ctx.esc(rs.getString("nm_pasien")) + " No.Rawat " + noRawat + "\"}," +
                        "\"created\": \"" + createdIso + "\"," +
                        "\"author\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}" +
                    "}";
                    String idCp = ctx.postForId("/CarePlan", json);
                    if (!idCp.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_careplan", "?,?,?,?,?", "CarePlan", 5,
                            new String[]{noRawat, rs.getString("tgl_perawatan"), rs.getString("jam_rawat"), statusLanjut, idCp});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[CarePlan " + statusLanjut + "] Error: " + e.getMessage());
        }
    }

    private void syncDietGizi(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "satu_sehat_encounter.id_encounter, catatan_adime_gizi.instruksi, catatan_adime_gizi.nip, " +
            "pegawai.nama, pegawai.no_ktp as ktppraktisi, catatan_adime_gizi.tanggal " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join catatan_adime_gizi on catatan_adime_gizi.no_rawat=reg_periksa.no_rawat " +
            "inner join pegawai on catatan_adime_gizi.nip=pegawai.nik " +
            "left join satu_sehat_diet on satu_sehat_diet.no_rawat=catatan_adime_gizi.no_rawat and satu_sehat_diet.tanggal=catatan_adime_gizi.tanggal " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where catatan_adime_gizi.instruksi<>'' and (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_diet.id_diet,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("nip"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String dateIso = ctx.clampIsoDateTime(rs.getString("tanggal"));
                    String json = "{" +
                        "\"resourceType\": \"Composition\"," +
                        "\"identifier\": {\"system\": \"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat + "\"}," +
                        "\"status\": \"final\"," +
                        "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"18842-5\",\"display\": \"Discharge summary\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"LP173421-1\",\"display\": \"Report\"}]}]," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"date\": \"" + dateIso + "\"," +
                        "\"author\": [{\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}]," +
                        "\"title\": \"Modul Gizi\"," +
                        "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                        "\"section\": [{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\",\"code\": \"42344-2\",\"display\": \"Discharge diet (narrative)\"}]},\"text\": {\"status\": \"additional\",\"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + ctx.escHtml(rs.getString("instruksi")) + "</div>\"}}]" +
                    "}";
                    String idDiet = ctx.postForId("/Composition", json);
                    if (!idDiet.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_diet", "?,?,?", "Diet/Gizi", 3, new String[]{noRawat, rs.getString("tanggal"), idDiet});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[DietGizi] Error: " + e.getMessage());
        }
    }

    private void syncAllergyIntolerance(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "satu_sehat_encounter.id_encounter, alergi_pasien.allergy_code, satu_sehat_ref_allergy.system, " +
            "satu_sehat_ref_allergy.display, alergi_pasien.note, alergi_pasien.tgl_perawatan, " +
            "alergi_pasien.nippetugas, petugas.no_ktp as ktppetugas, alergi_pasien.category " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join alergi_pasien on reg_periksa.no_rawat=alergi_pasien.no_rawat " +
            "inner join satu_sehat_ref_allergy on alergi_pasien.allergy_code=satu_sehat_ref_allergy.kode " +
            "inner join pegawai as petugas on petugas.nik=alergi_pasien.nippetugas " +
            "left join satu_sehat_allergyintolerance on reg_periksa.no_rawat=satu_sehat_allergyintolerance.no_rawat " +
            "where reg_periksa.tgl_registrasi between ? and ? and ifnull(satu_sehat_allergyintolerance.id_allergy,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppetugas"), rs.getString("nippetugas"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String cat = SatuSehatSyncContext.safe(rs.getString("category"))
                        .replace("Makanan", "food").replace("Medication", "medication")
                        .replace("Lingkungan", "environment").replace("Biologis", "biologic").toLowerCase(Locale.ROOT);
                    if (cat.isEmpty()) cat = "medication";

                    String recordedIso = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"));
                    String json = "{" +
                        "\"resourceType\": \"AllergyIntolerance\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/allergy/" + ctx.getOrgId() + "\",\"use\": \"official\",\"value\": \"" + noRawat.replace("/", "") + "\"}]," +
                        "\"clinicalStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\": \"active\",\"display\": \"Active\"}]}," +
                        "\"verificationStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/allergyintolerance-verification\",\"code\": \"confirmed\",\"display\": \"Confirmed\"}]}," +
                        "\"category\": [\"" + ctx.esc(cat) + "\"]," +
                        "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("system")) + "\",\"code\": \"" + ctx.esc(rs.getString("allergy_code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\"}],\"text\": \"" + ctx.esc(rs.getString("note")) + "\"}," +
                        "\"patient\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\",\"display\": \"Kunjungan " + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"recordedDate\": \"" + recordedIso + "\"," +
                        "\"recorder\": {\"reference\": \"Practitioner/" + idDokter + "\"}" +
                    "}";
                    String idAllergy = ctx.postForId("/AllergyIntolerance", json);
                    if (!idAllergy.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_allergyintolerance", "?,?", "AllergyIntolerance", 2, new String[]{noRawat, idAllergy});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[AllergyIntolerance] Error: " + e.getMessage());
        }
    }

    private static Double cleanDouble(String val) {
        if (val == null) return null;
        val = val.trim().replace(",", ".");
        Matcher m = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)").matcher(val);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); } catch (Exception ignored) {}
        }
        return null;
    }

    private static Integer parseInt(String val) {
        Double d = cleanDouble(val);
        return d == null ? null : d.intValue();
    }

    private static double[] cleanTensi(String val) {
        if (val == null || !val.contains("/")) return null;
        String[] parts = val.split("/");
        if (parts.length < 2) return null;
        Double s = cleanDouble(parts[0]);
        Double d = cleanDouble(parts[1]);
        return (s != null && d != null && s > 0 && d > 0) ? new double[]{s, d} : null;
    }

    private static Double cleanGCS(String val) {
        if (val == null || val.trim().isEmpty() || val.trim().equals("-")) return null;
        val = val.trim();
        int eVal = 0, mVal = 0, vVal = 0;
        Matcher me = Pattern.compile("[eE]\\s*([1-4])").matcher(val);
        if (me.find()) eVal = Integer.parseInt(me.group(1));
        Matcher mm = Pattern.compile("[mM]\\s*([1-6])").matcher(val);
        if (mm.find()) mVal = Integer.parseInt(mm.group(1));
        Matcher mv = Pattern.compile("[vV]\\s*([1-5])").matcher(val);
        if (mv.find()) vVal = Integer.parseInt(mv.group(1));
        int total = eVal + mVal + vVal;
        if (total >= 3 && total <= 15 && (eVal > 0 || mVal > 0 || vVal > 0)) return (double) total;
        if (val.matches("^[1-6]\\s*[,/\\s-]\\s*[1-6]\\s*[,/\\s-]\\s*[1-6]$")) {
            String[] parts = val.split("[,/\\s-]+");
            if (parts.length == 3) {
                int sum = Integer.parseInt(parts[0]) + Integer.parseInt(parts[1]) + Integer.parseInt(parts[2]);
                if (sum >= 3 && sum <= 15) return (double) sum;
            }
        }
        Double d = cleanDouble(val);
        return (d != null && d >= 3 && d <= 15) ? (double) Math.round(d) : null;
    }

    private static String cleanKesadaran(String val) {
        if (val == null || val.trim().isEmpty() || val.trim().equals("-")) return null;
        String lower = val.trim().toLowerCase();
        if (lower.contains("compos") || lower.contains("sadar") || lower.contains("alert")) return "Alert";
        if (lower.contains("somno") || lower.contains("apatis") || lower.contains("voice") || lower.contains("mengantuk")) return "Voice";
        if (lower.contains("sopor") || lower.contains("stupor") || lower.contains("pain") || lower.contains("nyeri")) return "Pain";
        if (lower.contains("koma") || lower.contains("coma") || lower.contains("unresponsive")) return "Unresponsive";
        return "Alert";
    }

    private static String[] cleanBB(double nilaiBB, boolean isBayi) {
        if (isBayi) {
            String v = (nilaiBB > 0 && nilaiBB <= 25)
                ? String.format(Locale.US, "%.0f", nilaiBB * 1000.0)
                : String.format(Locale.US, "%.0f", nilaiBB);
            return new String[]{v, "g", "g"};
        }
        String v = (nilaiBB > 250)
            ? String.format(Locale.US, "%.2f", nilaiBB / 1000.0)
            : String.format(Locale.US, "%.2f", nilaiBB);
        return new String[]{v, "kilogram", "kg"};
    }

    private void syncServiceRequestKontrol(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.status_lanjut, " +
            "ifnull(dpjp_ranap.kd_dokter, reg_periksa.kd_dokter) as kd_dokter, " +
            "ifnull(dpjp.nama, pegawai.nama) as nm_dokter, " +
            "ifnull(dpjp.no_ktp, pegawai.no_ktp) as ktp_dokter, " +
            "satu_sehat_encounter.id_encounter " +
            "from satu_sehat_encounter " +
            "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "left join (select no_rawat, max(kd_dokter) as kd_dokter from dpjp_ranap group by no_rawat) dpjp_ranap on dpjp_ranap.no_rawat=reg_periksa.no_rawat " +
            "left join pegawai dpjp on dpjp.nik=dpjp_ranap.kd_dokter " +
            "left join satu_sehat_servicerequest_kontrol ssk on ssk.no_rawat=reg_periksa.no_rawat " +
            "where reg_periksa.tgl_registrasi between ? and ? " +
            "and ifnull(satu_sehat_encounter.id_encounter,'')<>'' " +
            "and ifnull(ssk.id_servicerequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String noRm = rs.getString("no_rkm_medis");
                    boolean isRanap = "Ranap".equalsIgnoreCase(rs.getString("status_lanjut"));
                    fungsi.SatuSehatEpisodeOfCareHelper.KontrolDetail kd =
                            fungsi.SatuSehatEpisodeOfCareHelper.resolveRencanaKontrolDetail(ctx.getConnection(), noRawat, noRm, isRanap);
                    if (kd == null) continue;

                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idPasien = ctx.resolvePatient(noRawat, noRm, rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idEncounter.isEmpty() || idPasien.isEmpty()) continue;

                    String idDokter = ctx.resolvePractitioner(rs.getString("ktp_dokter"), rs.getString("kd_dokter"), "");
                    String authoredIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String occIso = kd.tglKontrol + "T08:00:00+07:00";

                    String json = "{\"resourceType\":\"ServiceRequest\","
                            + (kd.noSurat.isEmpty() ? "" : "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\",\"value\":\"" + ctx.esc(kd.noSurat) + "\"}],")
                            + "\"status\":\"active\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"386125008\",\"display\":\"Evaluation (procedure)\"}]}],"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"185389009\",\"display\":\"Follow-up visit\"}],\"text\":\"" + ctx.esc(kd.text) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + ctx.esc(rs.getString("nm_pasien")) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                            + "\"authoredOn\":\"" + authoredIso + "\","
                            + (idDokter.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokter + "\",\"display\":\"" + ctx.esc(rs.getString("nm_dokter")) + "\"},")
                            + "\"performer\":[{\"reference\":\"Organization/" + ctx.getOrgId() + "\"}],"
                            + "\"occurrenceDateTime\":\"" + occIso + "\","
                            + "\"patientInstruction\":\"" + ctx.esc(kd.text) + "\"}";

                    String idSr = ctx.postForId("/ServiceRequest", json);
                    if (!idSr.isEmpty()) {
                        try (PreparedStatement w = ctx.getConnection().prepareStatement(
                                "replace into satu_sehat_servicerequest_kontrol (no_rawat,no_surat,sumber,tgl_kontrol,id_servicerequest,tgl_kirim) values (?,?,?,?,?,now())")) {
                            w.setString(1, noRawat);
                            w.setString(2, kd.noSurat);
                            w.setString(3, kd.sumber);
                            w.setString(4, kd.tglKontrol);
                            w.setString(5, idSr);
                            w.executeUpdate();
                        } catch (Exception ignored) {}
                        ctx.log("[ServiceRequest Kontrol] " + noRawat + " (" + kd.tglKontrol + ") -> " + idSr);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ServiceRequest Kontrol] Error: " + e.getMessage());
        }
    }

    private void syncServiceRequestKonsultasi(String tgl1, String tgl2) {
        String sql =
            "select km.no_permintaan, km.no_rawat, km.tanggal, ifnull(km.jenis_permintaan,'Konsultasi') jenis, " +
            "ifnull(km.kd_dokter,'') kd_req, ifnull(pg1.no_ktp,'') ktp_req, ifnull(pg1.nama,'') nm_req, " +
            "ifnull(km.kd_dokter_dikonsuli,'') kd_perf, ifnull(pg2.no_ktp,'') ktp_perf, ifnull(pg2.nama,'') nm_perf, " +
            "ifnull(km.diagnosa_kerja,'') diag, ifnull(km.uraian_konsultasi,'') uraian, " +
            "rp.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, sse.id_encounter " +
            "from konsultasi_medik km " +
            "inner join reg_periksa rp on rp.no_rawat=km.no_rawat " +
            "inner join pasien on pasien.no_rkm_medis=rp.no_rkm_medis " +
            "inner join satu_sehat_encounter sse on sse.no_rawat=km.no_rawat " +
            "left join pegawai pg1 on pg1.nik=km.kd_dokter " +
            "left join pegawai pg2 on pg2.nik=km.kd_dokter_dikonsuli " +
            "left join satu_sehat_servicerequest_konsultasi sk on sk.no_permintaan=km.no_permintaan " +
            "where date(km.tanggal) between ? and ? and ifnull(sse.id_encounter,'')<>'' and ifnull(sk.id_servicerequest,'')=''";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noPerm = rs.getString("no_permintaan");
                    String noRawat = rs.getString("no_rawat");
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idP = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idEnc.isEmpty() || idP.isEmpty()) continue;

                    String idReq = ctx.resolvePractitioner(rs.getString("ktp_req"), rs.getString("kd_req"), "");
                    String idPerf = ctx.resolvePractitioner(rs.getString("ktp_perf"), rs.getString("kd_perf"), "");
                    String tglStr = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                    String authoredIso = tglStr.length() >= 19 ? tglStr.substring(0, 10) + "T" + tglStr.substring(11, 19) + "+07:00" : ctx.clampIsoDateTime(tgl1, "08:00:00");
                    String diag = SatuSehatSyncContext.safe(rs.getString("diag")).replace('\r', ' ').replace('\n', ' ').trim();
                    String uraian = SatuSehatSyncContext.safe(rs.getString("uraian")).replace('\r', ' ').replace('\n', ' ').trim();
                    String jenis = rs.getString("jenis");

                    String json = "{\"resourceType\":\"ServiceRequest\","
                            + "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\",\"value\":\"" + ctx.esc(noPerm) + "\"}],"
                            + "\"status\":\"active\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"11429006\",\"display\":\"Consultation\"}]}],"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"11429006\",\"display\":\"Consultation\"}],\"text\":\"" + ctx.esc(jenis) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(rs.getString("nm_pasien")) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"authoredOn\":\"" + authoredIso + "\","
                            + (idReq.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idReq + "\",\"display\":\"" + ctx.esc(rs.getString("nm_req")) + "\"},")
                            + "\"performer\":[" + (idPerf.isEmpty() ? "{\"reference\":\"Organization/" + ctx.getOrgId() + "\"}" : "{\"reference\":\"Practitioner/" + idPerf + "\",\"display\":\"" + ctx.esc(rs.getString("nm_perf")) + "\"}") + "]"
                            + (diag.isEmpty() || "-".equals(diag) ? "" : ",\"reasonCode\":[{\"text\":\"" + ctx.esc(diag) + "\"}]")
                            + (uraian.isEmpty() || "-".equals(uraian) ? "" : ",\"note\":[{\"text\":\"" + ctx.esc(uraian) + "\"}]")
                            + "}";
                    String idSr = ctx.postForId("/ServiceRequest", json);
                    if (!idSr.isEmpty()) {
                        try (PreparedStatement w = ctx.getConnection().prepareStatement(
                                "replace into satu_sehat_servicerequest_konsultasi (no_permintaan,no_rawat,jenis_permintaan,id_servicerequest,tgl_kirim) values (?,?,?,?,now())")) {
                            w.setString(1, noPerm);
                            w.setString(2, noRawat);
                            w.setString(3, jenis);
                            w.setString(4, idSr);
                            w.executeUpdate();
                        } catch (Exception ignored) {}
                        ctx.log("[ServiceRequest Konsultasi] " + noPerm + " -> " + idSr);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ServiceRequest Konsultasi] Error: " + e.getMessage());
        }
    }

    private void syncPengkajianAwalRanap(String tgl1, String tgl2) {
        syncJenisAwalRanap(tgl1, tgl2, "MEDIS", "47039-3", "Inpatient Admission history and physical note",
                "Pengkajian Awal Medis Rawat Inap",
                "select m.no_rawat, m.tanggal tgl, m.kd_dokter kd_p, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_p, " +
                "rp.no_rkm_medis, p.nm_pasien, p.no_ktp, sse.id_encounter, " +
                "concat('Keluhan Utama: ',m.keluhan_utama,' | RPS: ',m.rps,' | Diagnosis: ',m.diagnosis,' | Tata Laksana: ',m.tata) narasi " +
                "from penilaian_medis_ranap m " +
                "inner join reg_periksa rp on rp.no_rawat=m.no_rawat " +
                "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
                "inner join satu_sehat_encounter sse on sse.no_rawat=m.no_rawat " +
                "left join pegawai pg on pg.nik=m.kd_dokter " +
                "left join satu_sehat_composition_awal_ranap sc on sc.no_rawat=m.no_rawat and sc.jenis_pengkajian='MEDIS' " +
                "where date(m.tanggal) between ? and ? and ifnull(sse.id_encounter,'')<>'' and ifnull(sc.id_composition,'')=''");

        syncJenisAwalRanap(tgl1, tgl2, "KEPERAWATAN", "34746-8", "Nurse Note",
                "Pengkajian Awal Keperawatan Rawat Inap",
                "select k.no_rawat, k.tanggal tgl, k.nip1 kd_p, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_p, " +
                "rp.no_rkm_medis, p.nm_pasien, p.no_ktp, sse.id_encounter, " +
                "concat('RPS: ',k.rps,' | RPD: ',k.rpd,' | Cara Masuk: ',k.cara_masuk,' | Keadaan: ',k.pemeriksaan_keadaan_umum) narasi " +
                "from penilaian_awal_keperawatan_ranap k " +
                "inner join reg_periksa rp on rp.no_rawat=k.no_rawat " +
                "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
                "inner join satu_sehat_encounter sse on sse.no_rawat=k.no_rawat " +
                "left join pegawai pg on pg.nik=k.nip1 " +
                "left join satu_sehat_composition_awal_ranap sc on sc.no_rawat=k.no_rawat and sc.jenis_pengkajian='KEPERAWATAN' " +
                "where date(k.tanggal) between ? and ? and ifnull(sse.id_encounter,'')<>'' and ifnull(sc.id_composition,'')=''");
    }

    private void syncJenisAwalRanap(String tgl1, String tgl2, String jenis, String loincCode, String loincDisp, String title, String sql) {
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idP = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idPrak = ctx.resolvePractitioner(rs.getString("ktp"), rs.getString("kd_p"), "");
                    if (idEnc.isEmpty() || idP.isEmpty() || idPrak.isEmpty()) continue;

                    String tgl = SatuSehatSyncContext.safe(rs.getString("tgl"));
                    String dateIso = tgl.length() >= 19 ? tgl.substring(0, 10) + "T" + tgl.substring(11, 19) + "+07:00" : ctx.clampIsoDateTime(tgl1, "08:00:00");
                    String narasi = SatuSehatSyncContext.safe(rs.getString("narasi")).replace('\r', ' ').replace('\n', ' ').trim();
                    if (narasi.isEmpty()) narasi = title;

                    String json = "{\"resourceType\":\"Composition\","
                            + "\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\",\"value\":\"" + ctx.esc(noRawat + "-" + jenis) + "\"},"
                            + "\"status\":\"final\","
                            + "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + loincDisp + "\"}]},"
                            + "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + ctx.esc(rs.getString("nm_pasien")) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"date\":\"" + dateIso + "\","
                            + "\"author\":[{\"reference\":\"Practitioner/" + idPrak + "\",\"display\":\"" + ctx.esc(rs.getString("nm_p")) + "\"}],"
                            + "\"title\":\"" + ctx.esc(title) + "\","
                            + "\"custodian\":{\"reference\":\"Organization/" + ctx.getOrgId() + "\"},"
                            + "\"section\":[{\"title\":\"" + ctx.esc(title) + "\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + loincDisp + "\"}]},"
                            + "\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + ctx.esc(narasi.replace("<", "&lt;").replace(">", "&gt;")) + "</div>\"}}]}";
                    String idComp = ctx.postForId("/Composition", json);
                    if (!idComp.isEmpty()) {
                        try (PreparedStatement w = ctx.getConnection().prepareStatement(
                                "replace into satu_sehat_composition_awal_ranap (no_rawat,jenis_pengkajian,id_composition,tgl_kirim) values (?,?,?,now())")) {
                            w.setString(1, noRawat);
                            w.setString(2, jenis);
                            w.setString(3, idComp);
                            w.executeUpdate();
                        } catch (Exception ignored) {}
                        ctx.log("[" + title + "] " + noRawat + " -> " + idComp);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[" + title + "] Error: " + e.getMessage());
        }
    }
}
