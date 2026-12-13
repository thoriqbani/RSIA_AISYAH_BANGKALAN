package khanzahmsservicesatusehat;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sinkronisasi penunjang Radiologi & Laboratorium (PK & MB):
 * ServiceRequest, Specimen, Observation, DiagnosticReport — Ralan + Ranap + dukungan IHS Bayi,
 * tanpa syarat nota_jalan/nota_inap.
 */
public class ServicePenunjangSync {
    private final SatuSehatSyncContext ctx;

    public ServicePenunjangSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        List<String> targets = collectTargetNoRawat(tgl1, tgl2);
        if (targets.isEmpty()) {
            return;
        }
        String inClause = "where reg_periksa.no_rawat in (" + buildInPlaceholders(targets.size()) + ") ";

        syncServiceRequestRadiologi(targets, inClause);
        syncSpecimenRadiologi(targets, inClause);
        syncObservationRadiologi(targets, inClause);
        syncDiagnosticReportRadiologi(targets, inClause);

        syncServiceRequestLab(targets, inClause, false);
        syncServiceRequestLab(targets, inClause, true);
        syncSpecimenLab(targets, inClause, false);
        syncSpecimenLab(targets, inClause, true);
        syncObservationLab(targets, inClause, false);
        syncObservationLab(targets, inClause, true);
        syncDiagnosticReportLab(targets, inClause, false);
        syncDiagnosticReportLab(targets, inClause, true);
    }

    private void syncServiceRequestRadiologi(List<String> targets, String inClause) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, reg_periksa.kd_dokter, pegawai.nama, pegawai.no_ktp as ktpdokter, " +
            "satu_sehat_encounter.id_encounter, permintaan_radiologi.noorder, permintaan_radiologi.tgl_permintaan, permintaan_radiologi.jam_permintaan, permintaan_radiologi.diagnosa_klinis, " +
            "jns_perawatan_radiologi.nm_perawatan, satu_sehat_mapping_radiologi.code, satu_sehat_mapping_radiologi.system, satu_sehat_mapping_radiologi.display, " +
            "permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_radiologi on permintaan_radiologi.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_pemeriksaan_radiologi on permintaan_pemeriksaan_radiologi.noorder=permintaan_radiologi.noorder " +
            "inner join jns_perawatan_radiologi on jns_perawatan_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_mapping_radiologi on satu_sehat_mapping_radiologi.kd_jenis_prw=jns_perawatan_radiologi.kd_jenis_prw " +
            "left join satu_sehat_servicerequest_radiologi on satu_sehat_servicerequest_radiologi.noorder=permintaan_pemeriksaan_radiologi.noorder " +
            "and satu_sehat_servicerequest_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            inClause +
            "and ifnull(satu_sehat_servicerequest_radiologi.id_servicerequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String json = "{" +
                        "\"resourceType\": \"ServiceRequest\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + kdPrw + "\"}]," +
                        "\"status\": \"active\",\"intent\": \"order\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"363679005\",\"display\": \"Imaging\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("system")) + "\",\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\"}],\"text\": \"" + ctx.esc(rs.getString("nm_perawatan")) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"authoredOn\": \"" + ctx.clampIsoDateTime(rs.getString("tgl_permintaan"), rs.getString("jam_permintaan")) + "\"," +
                        "\"requester\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}," +
                        "\"performer\": [{\"reference\": \"Organization/" + ctx.getOrgId() + "\",\"display\": \"Ruang Radiologi/Petugas Radiologi\"}]," +
                        "\"reasonCode\": [{\"text\": \"" + ctx.esc(rs.getString("diagnosa_klinis")) + "\"}]" +
                    "}";
                    String idSr = ctx.postForId("/ServiceRequest", json);
                    if (!idSr.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_servicerequest_radiologi", "?,?,?", "ServiceRequest Radiologi", 3, new String[]{noOrder, kdPrw, idSr});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ServiceRequest Radiologi] Error: " + e.getMessage());
        }
    }

    private void syncSpecimenRadiologi(List<String> targets, String inClause) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "permintaan_radiologi.noorder, permintaan_radiologi.tgl_sampel, permintaan_radiologi.jam_sampel, " +
            "satu_sehat_mapping_radiologi.sampel_code, satu_sehat_mapping_radiologi.sampel_system, satu_sehat_mapping_radiologi.sampel_display, " +
            "satu_sehat_servicerequest_radiologi.id_servicerequest, permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join permintaan_radiologi on permintaan_radiologi.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_pemeriksaan_radiologi on permintaan_pemeriksaan_radiologi.noorder=permintaan_radiologi.noorder " +
            "inner join satu_sehat_mapping_radiologi on satu_sehat_mapping_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_servicerequest_radiologi on satu_sehat_servicerequest_radiologi.noorder=permintaan_pemeriksaan_radiologi.noorder " +
            "and satu_sehat_servicerequest_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "left join satu_sehat_specimen_radiologi on satu_sehat_specimen_radiologi.noorder=permintaan_pemeriksaan_radiologi.noorder " +
            "and satu_sehat_specimen_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            inClause +
            "and ifnull(satu_sehat_specimen_radiologi.id_specimen,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String json = "{" +
                        "\"resourceType\": \"Specimen\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/specimen/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + kdPrw + "\"}]," +
                        "\"status\": \"available\"," +
                        "\"type\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("sampel_system")) + "\",\"code\": \"" + ctx.esc(rs.getString("sampel_code")) + "\",\"display\": \"" + ctx.esc(rs.getString("sampel_display")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"request\": [{\"reference\": \"ServiceRequest/" + rs.getString("id_servicerequest") + "\"}]," +
                        "\"receivedTime\": \"" + ctx.clampIsoDateTime(rs.getString("tgl_sampel"), rs.getString("jam_sampel")) + "\"" +
                    "}";
                    String idSpec = ctx.postForId("/Specimen", json);
                    if (!idSpec.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_specimen_radiologi", "?,?,?", "Specimen Radiologi", 3, new String[]{noOrder, kdPrw, idSpec});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Specimen Radiologi] Error: " + e.getMessage());
        }
    }

    private void syncObservationRadiologi(List<String> targets, String inClause) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, permintaan_radiologi.noorder, " +
            "permintaan_radiologi.tgl_hasil, permintaan_radiologi.jam_hasil, jns_perawatan_radiologi.nm_perawatan, satu_sehat_mapping_radiologi.code, " +
            "satu_sehat_mapping_radiologi.system, satu_sehat_mapping_radiologi.display, hasil_radiologi.hasil, permintaan_pemeriksaan_radiologi.kd_jenis_prw, " +
            "satu_sehat_specimen_radiologi.id_specimen, periksa_radiologi.kd_dokter, pegawai.no_ktp as ktppraktisi, satu_sehat_encounter.id_encounter " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_radiologi on permintaan_radiologi.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_pemeriksaan_radiologi on permintaan_pemeriksaan_radiologi.noorder=permintaan_radiologi.noorder " +
            "inner join jns_perawatan_radiologi on jns_perawatan_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_mapping_radiologi on satu_sehat_mapping_radiologi.kd_jenis_prw=jns_perawatan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_specimen_radiologi on satu_sehat_specimen_radiologi.noorder=permintaan_pemeriksaan_radiologi.noorder " +
            "and satu_sehat_specimen_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join periksa_radiologi on periksa_radiologi.no_rawat=permintaan_radiologi.no_rawat and periksa_radiologi.tgl_periksa=permintaan_radiologi.tgl_hasil " +
            "and periksa_radiologi.jam=permintaan_radiologi.jam_hasil and periksa_radiologi.dokter_perujuk=permintaan_radiologi.dokter_perujuk " +
            "inner join hasil_radiologi on periksa_radiologi.no_rawat=hasil_radiologi.no_rawat and periksa_radiologi.tgl_periksa=hasil_radiologi.tgl_periksa " +
            "and periksa_radiologi.jam=hasil_radiologi.jam " +
            "inner join pegawai on periksa_radiologi.kd_dokter=pegawai.nik " +
            "left join satu_sehat_observation_radiologi on satu_sehat_specimen_radiologi.noorder=satu_sehat_observation_radiologi.noorder " +
            "and satu_sehat_specimen_radiologi.kd_jenis_prw=satu_sehat_observation_radiologi.kd_jenis_prw " +
            inClause +
            "and ifnull(satu_sehat_observation_radiologi.id_observation,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String json = "{" +
                        "\"resourceType\": \"Observation\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/observation/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + kdPrw + "\"}]," +
                        "\"status\": \"final\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\": \"imaging\",\"display\": \"Imaging\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("system")) + "\",\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"specimen\": {\"reference\": \"Specimen/" + rs.getString("id_specimen") + "\"}," +
                        "\"effectiveDateTime\": \"" + ctx.clampIsoDateTime(rs.getString("tgl_hasil"), rs.getString("jam_hasil")) + "\"," +
                        "\"valueString\": \"" + ctx.escHtml(rs.getString("hasil")) + "\"" +
                    "}";
                    String idObs = ctx.postForId("/Observation", json);
                    if (!idObs.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_observation_radiologi", "?,?,?", "Observation Radiologi", 3, new String[]{noOrder, kdPrw, idObs});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Observation Radiologi] Error: " + e.getMessage());
        }
    }

    private void syncDiagnosticReportRadiologi(List<String> targets, String inClause) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, periksa_radiologi.kd_dokter, pegawai.no_ktp as ktpdokter, " +
            "satu_sehat_encounter.id_encounter, permintaan_radiologi.noorder, permintaan_radiologi.tgl_hasil, permintaan_radiologi.jam_hasil, " +
            "satu_sehat_mapping_radiologi.code, satu_sehat_mapping_radiologi.system, satu_sehat_mapping_radiologi.display, " +
            "satu_sehat_servicerequest_radiologi.id_servicerequest, permintaan_pemeriksaan_radiologi.kd_jenis_prw, satu_sehat_specimen_radiologi.id_specimen, " +
            "satu_sehat_observation_radiologi.id_observation, hasil_radiologi.hasil " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_radiologi on permintaan_radiologi.no_rawat=reg_periksa.no_rawat " +
            "inner join permintaan_pemeriksaan_radiologi on permintaan_pemeriksaan_radiologi.noorder=permintaan_radiologi.noorder " +
            "inner join satu_sehat_mapping_radiologi on satu_sehat_mapping_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_servicerequest_radiologi on satu_sehat_servicerequest_radiologi.noorder=permintaan_pemeriksaan_radiologi.noorder " +
            "and satu_sehat_servicerequest_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
            "inner join satu_sehat_specimen_radiologi on satu_sehat_servicerequest_radiologi.noorder=satu_sehat_specimen_radiologi.noorder " +
            "and satu_sehat_servicerequest_radiologi.kd_jenis_prw=satu_sehat_specimen_radiologi.kd_jenis_prw " +
            "inner join periksa_radiologi on periksa_radiologi.no_rawat=permintaan_radiologi.no_rawat and periksa_radiologi.tgl_periksa=permintaan_radiologi.tgl_hasil " +
            "and periksa_radiologi.jam=permintaan_radiologi.jam_hasil and periksa_radiologi.dokter_perujuk=permintaan_radiologi.dokter_perujuk " +
            "inner join hasil_radiologi on periksa_radiologi.no_rawat=hasil_radiologi.no_rawat and periksa_radiologi.tgl_periksa=hasil_radiologi.tgl_periksa " +
            "and periksa_radiologi.jam=hasil_radiologi.jam " +
            "inner join satu_sehat_observation_radiologi on satu_sehat_specimen_radiologi.noorder=satu_sehat_observation_radiologi.noorder " +
            "and satu_sehat_specimen_radiologi.kd_jenis_prw=satu_sehat_observation_radiologi.kd_jenis_prw " +
            "inner join pegawai on periksa_radiologi.kd_dokter=pegawai.nik " +
            "left join satu_sehat_diagnosticreport_radiologi on satu_sehat_servicerequest_radiologi.noorder=satu_sehat_diagnosticreport_radiologi.noorder " +
            "and satu_sehat_servicerequest_radiologi.kd_jenis_prw=satu_sehat_diagnosticreport_radiologi.kd_jenis_prw " +
            inClause +
            "and ifnull(satu_sehat_diagnosticreport_radiologi.id_diagnosticreport,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String eff = ctx.clampIsoDateTime(rs.getString("tgl_hasil"), rs.getString("jam_hasil"));
                    String json = "{" +
                        "\"resourceType\": \"DiagnosticReport\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/diagnostic/" + ctx.getOrgId() + "/rad\",\"use\": \"official\",\"value\": \"" + noOrder + "." + kdPrw + "\"}]," +
                        "\"status\": \"final\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\": \"RAD\",\"display\": \"Radiology\"}]}]," +
                        "\"code\": {\"coding\": [{\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\",\"system\": \"" + ctx.esc(rs.getString("system")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"effectiveDateTime\": \"" + eff + "\",\"issued\": \"" + eff + "\"," +
                        "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"specimen\": [{\"reference\": \"Specimen/" + rs.getString("id_specimen") + "\"}]," +
                        "\"result\": [{\"reference\": \"Observation/" + rs.getString("id_observation") + "\"}]," +
                        "\"basedOn\": [{\"reference\": \"ServiceRequest/" + rs.getString("id_servicerequest") + "\"}]," +
                        "\"conclusion\": \"" + ctx.escHtml(rs.getString("hasil")) + "\"" +
                    "}";
                    String idDr = ctx.postForId("/DiagnosticReport", json);
                    if (!idDr.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_diagnosticreport_radiologi", "?,?,?", "DiagnosticReport Radiologi", 3, new String[]{noOrder, kdPrw, idDr});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[DiagnosticReport Radiologi] Error: " + e.getMessage());
        }
    }

    private void syncServiceRequestLab(List<String> targets, String inClause, boolean isMb) {
        String tblPerm = isMb ? "permintaan_labmb" : "permintaan_lab";
        String tblDet = isMb ? "permintaan_detail_permintaan_labmb" : "permintaan_detail_permintaan_lab";
        String tblMap = isMb ? "satu_sehat_servicerequest_lab_mb" : "satu_sehat_servicerequest_lab";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, reg_periksa.kd_dokter, pegawai.nama, pegawai.no_ktp as ktpdokter, " +
            "satu_sehat_encounter.id_encounter, p.noorder, p.tgl_permintaan, p.jam_permintaan, p.diagnosa_klinis, " +
            "template_laboratorium.Pemeriksaan, satu_sehat_mapping_lab.code, satu_sehat_mapping_lab.system, satu_sehat_mapping_lab.display, " +
            "d.id_template, d.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblPerm + " p on p.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblDet + " d on d.noorder=p.noorder " +
            "inner join template_laboratorium on template_laboratorium.id_template=d.id_template " +
            "inner join satu_sehat_mapping_lab on satu_sehat_mapping_lab.id_template=template_laboratorium.id_template " +
            "left join " + tblMap + " sr on sr.noorder=d.noorder and sr.id_template=d.id_template and sr.kd_jenis_prw=d.kd_jenis_prw " +
            inClause +
            "and ifnull(sr.id_servicerequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String idTemplate = rs.getString("id_template");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String json = "{" +
                        "\"resourceType\": \"ServiceRequest\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + idTemplate + "\"}]," +
                        "\"status\": \"active\",\"intent\": \"order\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"108252007\",\"display\": \"Laboratory procedure\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("system")) + "\",\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\"}],\"text\": \"" + ctx.esc(rs.getString("Pemeriksaan")) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"authoredOn\": \"" + ctx.clampIsoDateTime(rs.getString("tgl_permintaan"), rs.getString("jam_permintaan")) + "\"," +
                        "\"requester\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}," +
                        "\"performer\": [{\"reference\": \"Organization/" + ctx.getOrgId() + "\",\"display\": \"Ruang Laborat/Petugas Laborat\"}]," +
                        "\"reasonCode\": [{\"text\": \"" + ctx.esc(rs.getString("diagnosa_klinis")) + "\"}]" +
                    "}";
                    String idSr = ctx.postForId("/ServiceRequest", json);
                    if (!idSr.isEmpty()) {
                        ctx.Sequel.menyimpantf2(tblMap, "?,?,?,?", "ServiceRequest Lab", 4, new String[]{noOrder, kdPrw, idTemplate, idSr});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ServiceRequest Lab " + (isMb ? "MB" : "PK") + "] Error: " + e.getMessage());
        }
    }

    private void syncSpecimenLab(List<String> targets, String inClause, boolean isMb) {
        String tblPerm = isMb ? "permintaan_labmb" : "permintaan_lab";
        String tblDet = isMb ? "permintaan_detail_permintaan_labmb" : "permintaan_detail_permintaan_lab";
        String tblSr = isMb ? "satu_sehat_servicerequest_lab_mb" : "satu_sehat_servicerequest_lab";
        String tblSpec = isMb ? "satu_sehat_specimen_lab_mb" : "satu_sehat_specimen_lab";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, p.noorder, p.tgl_sampel, p.jam_sampel, " +
            "satu_sehat_mapping_lab.sampel_code, satu_sehat_mapping_lab.sampel_system, satu_sehat_mapping_lab.sampel_display, " +
            "sr.id_servicerequest, d.id_template, d.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join " + tblPerm + " p on p.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblDet + " d on d.noorder=p.noorder " +
            "inner join satu_sehat_mapping_lab on satu_sehat_mapping_lab.id_template=d.id_template " +
            "inner join " + tblSr + " sr on sr.noorder=d.noorder and sr.id_template=d.id_template and sr.kd_jenis_prw=d.kd_jenis_prw " +
            "left join " + tblSpec + " sp on sp.noorder=sr.noorder and sp.id_template=sr.id_template and sp.kd_jenis_prw=sr.kd_jenis_prw " +
            inClause +
            "and ifnull(sp.id_specimen,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String idTemplate = rs.getString("id_template");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String json = "{" +
                        "\"resourceType\": \"Specimen\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/specimen/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + idTemplate + "\"}]," +
                        "\"status\": \"available\"," +
                        "\"type\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("sampel_system")) + "\",\"code\": \"" + ctx.esc(rs.getString("sampel_code")) + "\",\"display\": \"" + ctx.esc(rs.getString("sampel_display")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"request\": [{\"reference\": \"ServiceRequest/" + rs.getString("id_servicerequest") + "\"}]," +
                        "\"receivedTime\": \"" + ctx.clampIsoDateTime(rs.getString("tgl_sampel"), rs.getString("jam_sampel")) + "\"" +
                    "}";
                    String idSpec = ctx.postForId("/Specimen", json);
                    if (!idSpec.isEmpty()) {
                        ctx.Sequel.menyimpantf2(tblSpec, "?,?,?,?", "Specimen Lab", 4, new String[]{noOrder, kdPrw, idTemplate, idSpec});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Specimen Lab " + (isMb ? "MB" : "PK") + "] Error: " + e.getMessage());
        }
    }

    private void syncObservationLab(List<String> targets, String inClause, boolean isMb) {
        String tblPerm = isMb ? "permintaan_labmb" : "permintaan_lab";
        String tblDet = isMb ? "permintaan_detail_permintaan_labmb" : "permintaan_detail_permintaan_lab";
        String tblSpec = isMb ? "satu_sehat_specimen_lab_mb" : "satu_sehat_specimen_lab";
        String tblObs = isMb ? "satu_sehat_observation_lab_mb" : "satu_sehat_observation_lab";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, p.noorder, p.tgl_hasil, p.jam_hasil, " +
            "template_laboratorium.Pemeriksaan, template_laboratorium.satuan, satu_sehat_mapping_lab.code, satu_sehat_mapping_lab.system, satu_sehat_mapping_lab.display, " +
            "detail_periksa_lab.nilai, detail_periksa_lab.nilai_rujukan, detail_periksa_lab.keterangan, d.id_template, sp.id_specimen, " +
            "periksa_lab.kd_dokter, pegawai.no_ktp as ktppraktisi, satu_sehat_encounter.id_encounter, detail_periksa_lab.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblPerm + " p on p.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblDet + " d on d.noorder=p.noorder " +
            "inner join template_laboratorium on template_laboratorium.id_template=d.id_template " +
            "inner join satu_sehat_mapping_lab on satu_sehat_mapping_lab.id_template=template_laboratorium.id_template " +
            "inner join " + tblSpec + " sp on sp.noorder=d.noorder and sp.id_template=d.id_template and sp.kd_jenis_prw=d.kd_jenis_prw " +
            "inner join periksa_lab on periksa_lab.no_rawat=p.no_rawat and periksa_lab.tgl_periksa=p.tgl_hasil and periksa_lab.jam=p.jam_hasil and periksa_lab.dokter_perujuk=p.dokter_perujuk " +
            "inner join detail_periksa_lab on periksa_lab.no_rawat=detail_periksa_lab.no_rawat and periksa_lab.tgl_periksa=detail_periksa_lab.tgl_periksa " +
            "and periksa_lab.jam=detail_periksa_lab.jam and detail_periksa_lab.id_template=d.id_template " +
            "inner join pegawai on periksa_lab.kd_dokter=pegawai.nik " +
            "left join " + tblObs + " ob on sp.noorder=ob.noorder and sp.id_template=ob.id_template and sp.kd_jenis_prw=ob.kd_jenis_prw " +
            inClause +
            "and ifnull(ob.id_observation,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String idTemplate = rs.getString("id_template");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String ket = SatuSehatSyncContext.safe(rs.getString("keterangan"));
                    String hasilText = "Hasil Lab : " + SatuSehatSyncContext.safe(rs.getString("nilai")) + " " + SatuSehatSyncContext.safe(rs.getString("satuan"))
                        + ", Nilai Rujukan : " + SatuSehatSyncContext.safe(rs.getString("nilai_rujukan")) + (ket.isEmpty() ? "" : ", Keterangan : " + ket);

                    String effLab = ctx.clampIsoDateTime(rs.getString("tgl_hasil"), rs.getString("jam_hasil"));
                    String json = "{" +
                        "\"resourceType\": \"Observation\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/observation/" + ctx.getOrgId() + "\",\"value\": \"" + noOrder + "." + idTemplate + "\"}]," +
                        "\"status\": \"final\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\": \"laboratory\",\"display\": \"Laboratory\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("system")) + "\",\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"specimen\": {\"reference\": \"Specimen/" + rs.getString("id_specimen") + "\"}," +
                        "\"effectiveDateTime\": \"" + effLab + "\",\"issued\": \"" + effLab + "\"," +
                        "\"valueString\": \"" + ctx.escHtml(hasilText) + "\"" +
                    "}";
                    String idObs = ctx.postForId("/Observation", json);
                    if (!idObs.isEmpty()) {
                        ctx.Sequel.menyimpantf2(tblObs, "?,?,?,?", "Observation Lab", 4, new String[]{noOrder, kdPrw, idTemplate, idObs});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Observation Lab " + (isMb ? "MB" : "PK") + "] Error: " + e.getMessage());
        }
    }

    private void syncDiagnosticReportLab(List<String> targets, String inClause, boolean isMb) {
        String tblPerm = isMb ? "permintaan_labmb" : "permintaan_lab";
        String tblDet = isMb ? "permintaan_detail_permintaan_labmb" : "permintaan_detail_permintaan_lab";
        String tblSr = isMb ? "satu_sehat_servicerequest_lab_mb" : "satu_sehat_servicerequest_lab";
        String tblSpec = isMb ? "satu_sehat_specimen_lab_mb" : "satu_sehat_specimen_lab";
        String tblObs = isMb ? "satu_sehat_observation_lab_mb" : "satu_sehat_observation_lab";
        String tblDr = isMb ? "satu_sehat_diagnosticreport_lab_mb" : "satu_sehat_diagnosticreport_lab";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, periksa_lab.kd_dokter, pegawai.no_ktp as ktpdokter, " +
            "satu_sehat_encounter.id_encounter, p.noorder, p.tgl_hasil, p.jam_hasil, satu_sehat_mapping_lab.code, satu_sehat_mapping_lab.system, satu_sehat_mapping_lab.display, " +
            "sr.id_servicerequest, d.id_template, sp.id_specimen, ob.id_observation, ifnull(saran_kesan_lab.kesan,'') as kesan, template_laboratorium.kd_jenis_prw " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblPerm + " p on p.no_rawat=reg_periksa.no_rawat " +
            "inner join " + tblDet + " d on d.noorder=p.noorder " +
            "inner join template_laboratorium on template_laboratorium.id_template=d.id_template " +
            "inner join satu_sehat_mapping_lab on satu_sehat_mapping_lab.id_template=template_laboratorium.id_template " +
            "inner join " + tblSr + " sr on sr.noorder=d.noorder and sr.id_template=d.id_template and sr.kd_jenis_prw=d.kd_jenis_prw " +
            "inner join " + tblSpec + " sp on sr.noorder=sp.noorder and sr.id_template=sp.id_template and sr.kd_jenis_prw=sp.kd_jenis_prw " +
            "inner join periksa_lab on periksa_lab.no_rawat=p.no_rawat and periksa_lab.tgl_periksa=p.tgl_hasil and periksa_lab.jam=p.jam_hasil and periksa_lab.dokter_perujuk=p.dokter_perujuk " +
            "inner join saran_kesan_lab on periksa_lab.no_rawat=saran_kesan_lab.no_rawat and periksa_lab.tgl_periksa=saran_kesan_lab.tgl_periksa and periksa_lab.jam=saran_kesan_lab.jam " +
            "inner join " + tblObs + " ob on sp.noorder=ob.noorder and sp.id_template=ob.id_template and sp.kd_jenis_prw=ob.kd_jenis_prw " +
            "inner join pegawai on periksa_lab.kd_dokter=pegawai.nik " +
            "left join " + tblDr + " dr on sr.noorder=dr.noorder and sr.id_template=dr.id_template and sr.kd_jenis_prw=dr.kd_jenis_prw " +
            inClause +
            "and ifnull(dr.id_diagnosticreport,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            setTargetNoRawat(ps, targets);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noOrder = rs.getString("noorder");
                    String idTemplate = rs.getString("id_template");
                    String kdPrw = rs.getString("kd_jenis_prw");
                    String eff = ctx.clampIsoDateTime(rs.getString("tgl_hasil"), rs.getString("jam_hasil"));
                    String json = "{" +
                        "\"resourceType\": \"DiagnosticReport\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/diagnostic/" + ctx.getOrgId() + "/lab\",\"use\": \"official\",\"value\": \"" + noOrder + "." + idTemplate + "\"}]," +
                        "\"status\": \"final\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\": \"LAB\",\"display\": \"Laboratory\"}]}]," +
                        "\"code\": {\"coding\": [{\"code\": \"" + ctx.esc(rs.getString("code")) + "\",\"display\": \"" + ctx.esc(rs.getString("display")) + "\",\"system\": \"" + ctx.esc(rs.getString("system")) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"effectiveDateTime\": \"" + eff + "\",\"issued\": \"" + eff + "\"," +
                        "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"specimen\": [{\"reference\": \"Specimen/" + rs.getString("id_specimen") + "\"}]," +
                        "\"result\": [{\"reference\": \"Observation/" + rs.getString("id_observation") + "\"}]," +
                        "\"basedOn\": [{\"reference\": \"ServiceRequest/" + rs.getString("id_servicerequest") + "\"}]," +
                        "\"conclusion\": \"" + ctx.escHtml(rs.getString("kesan")) + "\"" +
                    "}";
                    String idDr = ctx.postForId("/DiagnosticReport", json);
                    if (!idDr.isEmpty()) {
                        ctx.Sequel.menyimpantf2(tblDr, "?,?,?,?", "DiagnosticReport Lab", 4, new String[]{noOrder, kdPrw, idTemplate, idDr});
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[DiagnosticReport Lab " + (isMb ? "MB" : "PK") + "] Error: " + e.getMessage());
        }
    }

    private List<String> collectTargetNoRawat(String tgl1, String tgl2) {
        Set<String> nrs = new LinkedHashSet<>();
        String sql =
            "select no_rawat from reg_periksa where tgl_registrasi between ? and ? " +
            "union select no_rawat from mutasi_berkas where kembali >= ? and kembali < date_add(?, interval 1 day) " +
            "union select no_rawat from kamar_inap where tgl_keluar between ? and ?";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            ps.setString(5, tgl1);
            ps.setString(6, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nr = SatuSehatSyncContext.safe(rs.getString(1));
                    if (!nr.isEmpty()) nrs.add(nr);
                }
            }
        } catch (Exception e) {
            ctx.log("[Penunjang Target] Error: " + e.getMessage());
        }
        return new ArrayList<>(nrs);
    }

    private static String buildInPlaceholders(int count) {
        StringBuilder sb = new StringBuilder(count * 2);
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append(",");
            sb.append("?");
        }
        return sb.toString();
    }

    private static void setTargetNoRawat(PreparedStatement ps, List<String> targets) throws Exception {
        for (int i = 0; i < targets.size(); i++) {
            ps.setString(i + 1, targets.get(i));
        }
    }
}
