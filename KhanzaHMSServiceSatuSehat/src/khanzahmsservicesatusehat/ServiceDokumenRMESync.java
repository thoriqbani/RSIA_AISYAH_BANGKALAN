package khanzahmsservicesatusehat;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Sinkronisasi Dokumen RME, Administrasi, dan Consent SATUSEHAT:
 * - Resume Medis Ralan (LOINC 34133-9) -> satu_sehat_rme_rawat_jalan
 * - Resume Medis Ranap (LOINC 18842-5) -> satu_sehat_rme_rawat_inap
 * - Composition Bundel fallback (Ralan/IGD/Ranap w/ Condition/Procedure/TTV/LabRad/ANC) -> satu_sehat_composition
 * - SPRI BPJS (ServiceRequest inpatient-admission) -> satu_sehat_spri
 * - Laporan Operasi (SSC Observations + Composition 11504-8) -> satu_sehat_laporan_operasi
 * - Laporan Tindakan (Composition 28570-0) -> satu_sehat_laporan_tindakan
 * - Resume Anestesi (Composition 11488-4) -> satu_sehat_laporan_anestesi
 * - General Consent (Composition + Consent) -> satu_sehat_general_consent
 * - Informed Consent (TINDAKAN/ANESTESI/ABORSI Composition + Consent) -> satu_sehat_persetujuan_penolakan_tindakan
 */
public class ServiceDokumenRMESync {
    private final SatuSehatSyncContext ctx;

    private enum JenisInformedConsent {
        TINDAKAN("64293-4", "Procedure consent Document", "Informed Consent Tindakan", "Persetujuan Tindakan Medis", "Penolakan Tindakan Medis"),
        ANESTESI("61359-6", "Anesthesia consent Document", "Informed Consent Anestesi", "Persetujuan Tindakan Anestesi", "Penolakan Tindakan Anestesi"),
        ABORSI("52027-0", "Abortion Consent Document", "Informed Consent Aborsi", "Persetujuan Tindakan Aborsi", "Penolakan Tindakan Aborsi");

        final String loincCode;
        final String loincDisplay;
        final String title;
        final String sectionPersetujuan;
        final String sectionPenolakan;

        JenisInformedConsent(String loincCode, String loincDisplay, String title, String sectionPersetujuan, String sectionPenolakan) {
            this.loincCode = loincCode;
            this.loincDisplay = loincDisplay;
            this.title = title;
            this.sectionPersetujuan = sectionPersetujuan;
            this.sectionPenolakan = sectionPenolakan;
        }
    }

    public ServiceDokumenRMESync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        syncResumeMedisRajal(tgl1, tgl2);
        syncResumeMedisRanap(tgl1, tgl2);
        syncCompositionRme(tgl1, tgl2);
        syncSpri(tgl1, tgl2);
        syncLaporanOperasi(tgl1, tgl2);
        syncLaporanTindakan(tgl1, tgl2);
        syncResumeAnestesi(tgl1, tgl2);
        syncGeneralConsent(tgl1, tgl2);
        syncInformedConsent(tgl1, tgl2);
    }

    // =========================================================================
    // 1. RESUME MEDIS RAJAL (LOINC 34133-9)
    // =========================================================================

    private void syncResumeMedisRajal(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp, resume_pasien.kd_dokter, ifnull(dokter.nm_dokter,'') as nm_dokter, " +
            "ifnull(pegawai.no_ktp,'') as ktpdokter, satu_sehat_encounter.id_encounter, " +
            "ifnull(resume_pasien.keluhan_utama,'') as keluhan_utama, " +
            "ifnull(resume_pasien.diagnosa_utama,'') as diagnosa_utama, ifnull(resume_pasien.kd_diagnosa_utama,'') as kd_diagnosa_utama, " +
            "ifnull(resume_pasien.diagnosa_sekunder,'') as diagnosa_sekunder, ifnull(resume_pasien.kd_diagnosa_sekunder,'') as kd_diagnosa_sekunder, " +
            "ifnull(resume_pasien.diagnosa_sekunder2,'') as diagnosa_sekunder2, ifnull(resume_pasien.kd_diagnosa_sekunder2,'') as kd_diagnosa_sekunder2, " +
            "ifnull(resume_pasien.diagnosa_sekunder3,'') as diagnosa_sekunder3, ifnull(resume_pasien.kd_diagnosa_sekunder3,'') as kd_diagnosa_sekunder3, " +
            "ifnull(resume_pasien.diagnosa_sekunder4,'') as diagnosa_sekunder4, ifnull(resume_pasien.kd_diagnosa_sekunder4,'') as kd_diagnosa_sekunder4, " +
            "ifnull(resume_pasien.prosedur_utama,'') as prosedur_utama, ifnull(resume_pasien.kd_prosedur_utama,'') as kd_prosedur_utama, " +
            "ifnull(resume_pasien.prosedur_sekunder,'') as prosedur_sekunder, ifnull(resume_pasien.kd_prosedur_sekunder,'') as kd_prosedur_sekunder, " +
            "ifnull(resume_pasien.prosedur_sekunder2,'') as prosedur_sekunder2, ifnull(resume_pasien.kd_prosedur_sekunder2,'') as kd_prosedur_sekunder2, " +
            "ifnull(resume_pasien.prosedur_sekunder3,'') as prosedur_sekunder3, ifnull(resume_pasien.kd_prosedur_sekunder3,'') as kd_prosedur_sekunder3, " +
            "ifnull(resume_pasien.jalannya_penyakit,'') as jalannya_penyakit, ifnull(resume_pasien.kondisi_pulang,'') as kondisi_pulang, " +
            "ifnull(resume_pasien.obat_pulang,'') as obat_pulang " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resume_pasien on resume_pasien.no_rawat=reg_periksa.no_rawat " +
            "left join dokter on dokter.kd_dokter=resume_pasien.kd_dokter " +
            "left join pegawai on pegawai.nik=resume_pasien.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_rme_rawat_jalan on satu_sehat_rme_rawat_jalan.no_rawat=reg_periksa.no_rawat " +
            "where reg_periksa.tgl_registrasi between ? and ? and ifnull(satu_sehat_rme_rawat_jalan.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    StringBuilder diagNarrative = new StringBuilder();
                    diagNarrative.append("Diagnosa Utama: ").append(ctx.escHtml(rs.getString("diagnosa_utama")))
                            .append(" (").append(ctx.escHtml(rs.getString("kd_diagnosa_utama"))).append(")");
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder"), rs.getString("kd_diagnosa_sekunder"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder2"), rs.getString("kd_diagnosa_sekunder2"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder3"), rs.getString("kd_diagnosa_sekunder3"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder4"), rs.getString("kd_diagnosa_sekunder4"));

                    StringBuilder prosNarrative = new StringBuilder();
                    appendDx(prosNarrative, "Prosedur Utama", rs.getString("prosedur_utama"), rs.getString("kd_prosedur_utama"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder"), rs.getString("kd_prosedur_sekunder"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder2"), rs.getString("kd_prosedur_sekunder2"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder3"), rs.getString("kd_prosedur_sekunder3"));

                    String condEntries = collectIdRefs("select id_condition from satu_sehat_condition where no_rawat=? and ifnull(id_condition,'')<>''", "Condition", noRawat);
                    String procEntries = collectIdRefs("select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''", "Procedure", noRawat);

                    String tglIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String keluhan = ctx.escHtml(rs.getString("keluhan_utama"));
                    String obatPulang = ctx.escHtml(rs.getString("obat_pulang"));
                    String kondisiPulang = ctx.escHtml(rs.getString("kondisi_pulang"));
                    String jalannya = ctx.escHtml(rs.getString("jalannya_penyakit"));

                    StringBuilder sb = new StringBuilder();
                    sb.append("{\"resourceType\":\"Composition\",");
                    sb.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(ctx.getOrgId()).append("\",\"value\":\"").append(noRawat.replace("/", "")).append("\"},");
                    sb.append("\"status\":\"final\",");
                    sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"34133-9\",\"display\":\"Summary of episode note\"}]},");
                    sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],");
                    sb.append("\"subject\":{\"reference\":\"Patient/").append(idPasien).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_pasien"))).append("\"},");
                    sb.append("\"encounter\":{\"reference\":\"Encounter/").append(rs.getString("id_encounter")).append("\",\"display\":\"Kunjungan ").append(ctx.esc(rs.getString("nm_pasien"))).append(" tanggal ").append(rs.getString("tgl_registrasi")).append(" no ").append(noRawat).append("\"},");
                    sb.append("\"date\":\"").append(tglIso).append("\",");
                    sb.append("\"author\":[{\"reference\":\"Practitioner/").append(idDokter).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_dokter"))).append("\"}],");
                    sb.append("\"title\":\"Resume Medis Rawat Jalan\",");
                    sb.append("\"custodian\":{\"reference\":\"Organization/").append(ctx.getOrgId()).append("\"},");
                    sb.append("\"section\":[");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10154-3\",\"display\":\"Chief complaint Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(keluhan.isEmpty() ? "-" : keluhan).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29548-5\",\"display\":\"Diagnosis\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(diagNarrative).append("</div>\"}").append(condEntries.isEmpty() ? "" : ",\"entry\":[" + condEntries + "]").append("},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10223-6\",\"display\":\"Surgical procedure Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(prosNarrative.length() > 0 ? prosNarrative.toString() : "-").append("</div>\"}").append(procEntries.isEmpty() ? "" : ",\"entry\":[" + procEntries + "]").append("},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10160-0\",\"display\":\"History of Medication use Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(obatPulang.isEmpty() ? "-" : obatPulang).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8648-8\",\"display\":\"Hospital course Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Kondisi Pulang: ").append(kondisiPulang).append(jalannya.isEmpty() ? "" : ". Perjalanan Penyakit: " + jalannya).append("</div>\"}}");
                    sb.append("]}");

                    String newId = ctx.postForId("/Composition", sb.toString());
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_rme_rawat_jalan", "?,?", "No.Rawat", 2, new String[]{ noRawat, newId });
                        simpanCompositionLokal(noRawat, newId, "34133-9", "Summary of episode note", "Resume Medis Rawat Jalan");
                        ctx.log("[ResumeMedisRajal] Terkirim " + noRawat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ResumeMedisRajal] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 2. RESUME MEDIS RANAP (LOINC 18842-5)
    // =========================================================================

    private void syncResumeMedisRanap(String tgl1, String tgl2) {
        String sql =
            "select distinct reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp, resume_pasien_ranap.kd_dokter, ifnull(dokter.nm_dokter,'') as nm_dokter, " +
            "ifnull(pegawai.no_ktp,'') as ktpdokter, satu_sehat_encounter.id_encounter, " +
            "ifnull(resume_pasien_ranap.diagnosa_awal,'') as diagnosa_awal, ifnull(resume_pasien_ranap.alasan,'') as alasan, " +
            "ifnull(resume_pasien_ranap.keluhan_utama,'') as keluhan_utama, ifnull(resume_pasien_ranap.pemeriksaan_fisik,'') as pemeriksaan_fisik, " +
            "ifnull(resume_pasien_ranap.jalannya_penyakit,'') as jalannya_penyakit, ifnull(resume_pasien_ranap.pemeriksaan_penunjang,'') as pemeriksaan_penunjang, " +
            "ifnull(resume_pasien_ranap.hasil_laborat,'') as hasil_laborat, ifnull(resume_pasien_ranap.tindakan_dan_operasi,'') as tindakan_dan_operasi, " +
            "ifnull(resume_pasien_ranap.obat_di_rs,'') as obat_di_rs, ifnull(resume_pasien_ranap.obat_pulang,'') as obat_pulang, " +
            "ifnull(resume_pasien_ranap.diagnosa_utama,'') as diagnosa_utama, ifnull(resume_pasien_ranap.kd_diagnosa_utama,'') as kd_diagnosa_utama, " +
            "ifnull(resume_pasien_ranap.diagnosa_sekunder,'') as diagnosa_sekunder, ifnull(resume_pasien_ranap.kd_diagnosa_sekunder,'') as kd_diagnosa_sekunder, " +
            "ifnull(resume_pasien_ranap.diagnosa_sekunder2,'') as diagnosa_sekunder2, ifnull(resume_pasien_ranap.kd_diagnosa_sekunder2,'') as kd_diagnosa_sekunder2, " +
            "ifnull(resume_pasien_ranap.diagnosa_sekunder3,'') as diagnosa_sekunder3, ifnull(resume_pasien_ranap.kd_diagnosa_sekunder3,'') as kd_diagnosa_sekunder3, " +
            "ifnull(resume_pasien_ranap.diagnosa_sekunder4,'') as diagnosa_sekunder4, ifnull(resume_pasien_ranap.kd_diagnosa_sekunder4,'') as kd_diagnosa_sekunder4, " +
            "ifnull(resume_pasien_ranap.prosedur_utama,'') as prosedur_utama, ifnull(resume_pasien_ranap.kd_prosedur_utama,'') as kd_prosedur_utama, " +
            "ifnull(resume_pasien_ranap.prosedur_sekunder,'') as prosedur_sekunder, ifnull(resume_pasien_ranap.kd_prosedur_sekunder,'') as kd_prosedur_sekunder, " +
            "ifnull(resume_pasien_ranap.prosedur_sekunder2,'') as prosedur_sekunder2, ifnull(resume_pasien_ranap.kd_prosedur_sekunder2,'') as kd_prosedur_sekunder2, " +
            "ifnull(resume_pasien_ranap.prosedur_sekunder3,'') as prosedur_sekunder3, ifnull(resume_pasien_ranap.kd_prosedur_sekunder3,'') as kd_prosedur_sekunder3, " +
            "ifnull(resume_pasien_ranap.alergi,'') as alergi, ifnull(resume_pasien_ranap.diet,'') as diet, " +
            "ifnull(resume_pasien_ranap.edukasi,'') as edukasi, ifnull(resume_pasien_ranap.cara_keluar,'') as cara_keluar, " +
            "ifnull(resume_pasien_ranap.keadaan,'') as keadaan, ifnull(resume_pasien_ranap.dilanjutkan,'') as dilanjutkan, " +
            "ifnull(resume_pasien_ranap.kontrol,'') as kontrol " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resume_pasien_ranap on resume_pasien_ranap.no_rawat=reg_periksa.no_rawat " +
            "left join dokter on dokter.kd_dokter=resume_pasien_ranap.kd_dokter " +
            "left join pegawai on pegawai.nik=resume_pasien_ranap.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_rme_rawat_inap on satu_sehat_rme_rawat_inap.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_rme_rawat_inap.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    StringBuilder diagNarrative = new StringBuilder();
                    diagNarrative.append("Diagnosa Utama: ").append(ctx.escHtml(rs.getString("diagnosa_utama")))
                            .append(" (").append(ctx.escHtml(rs.getString("kd_diagnosa_utama"))).append(")");
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder"), rs.getString("kd_diagnosa_sekunder"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder2"), rs.getString("kd_diagnosa_sekunder2"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder3"), rs.getString("kd_diagnosa_sekunder3"));
                    appendDx(diagNarrative, "Diagnosa Sekunder", rs.getString("diagnosa_sekunder4"), rs.getString("kd_diagnosa_sekunder4"));

                    StringBuilder prosNarrative = new StringBuilder();
                    appendDx(prosNarrative, "Prosedur Utama", rs.getString("prosedur_utama"), rs.getString("kd_prosedur_utama"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder"), rs.getString("kd_prosedur_sekunder"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder2"), rs.getString("kd_prosedur_sekunder2"));
                    appendDx(prosNarrative, "Prosedur Sekunder", rs.getString("prosedur_sekunder3"), rs.getString("kd_prosedur_sekunder3"));
                    String tindakanOp = ctx.escHtml(rs.getString("tindakan_dan_operasi"));
                    if (!tindakanOp.isEmpty()) {
                        if (prosNarrative.length() > 0) prosNarrative.append("<br>");
                        prosNarrative.append("Tindakan/Operasi: ").append(tindakanOp);
                    }

                    String condEntries = collectIdRefs("select id_condition from satu_sehat_condition where no_rawat=? and ifnull(id_condition,'')<>''", "Condition", noRawat);
                    String procEntries = collectIdRefs("select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''", "Procedure", noRawat);
                    String tglIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));

                    StringBuilder sb = new StringBuilder();
                    sb.append("{\"resourceType\":\"Composition\",");
                    sb.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(ctx.getOrgId()).append("\",\"value\":\"").append(noRawat.replace("/", "")).append("\"},");
                    sb.append("\"status\":\"final\",");
                    sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18842-5\",\"display\":\"Discharge summary\"}]},");
                    sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],");
                    sb.append("\"subject\":{\"reference\":\"Patient/").append(idPasien).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_pasien"))).append("\"},");
                    sb.append("\"encounter\":{\"reference\":\"Encounter/").append(rs.getString("id_encounter")).append("\",\"display\":\"Kunjungan ").append(ctx.esc(rs.getString("nm_pasien"))).append(" tanggal ").append(rs.getString("tgl_registrasi")).append(" no ").append(noRawat).append("\"},");
                    sb.append("\"date\":\"").append(tglIso).append("\",");
                    sb.append("\"author\":[{\"reference\":\"Practitioner/").append(idDokter).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_dokter"))).append("\"}],");
                    sb.append("\"title\":\"Resume Medis Rawat Inap\",");
                    sb.append("\"custodian\":{\"reference\":\"Organization/").append(ctx.getOrgId()).append("\"},");
                    sb.append("\"section\":[");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10154-3\",\"display\":\"Chief complaint Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Alasan Masuk: ").append(orDash(ctx.escHtml(rs.getString("alasan")))).append("<br>Diagnosa Awal: ").append(orDash(ctx.escHtml(rs.getString("diagnosa_awal")))).append("<br>Keluhan Utama: ").append(orDash(ctx.escHtml(rs.getString("keluhan_utama")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29545-1\",\"display\":\"Physical findings Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("pemeriksaan_fisik")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29548-5\",\"display\":\"Diagnosis\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(diagNarrative).append("</div>\"}").append(condEntries.isEmpty() ? "" : ",\"entry\":[" + condEntries + "]").append("},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10223-6\",\"display\":\"Surgical procedure Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(prosNarrative.length() > 0 ? prosNarrative.toString() : "-").append("</div>\"}").append(procEntries.isEmpty() ? "" : ",\"entry\":[" + procEntries + "]").append("},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8648-8\",\"display\":\"Hospital course Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("jalannya_penyakit")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"30954-2\",\"display\":\"Relevant diagnostic tests/laboratory data Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Pemeriksaan Penunjang: ").append(orDash(ctx.escHtml(rs.getString("pemeriksaan_penunjang")))).append("<br>Hasil Laborat: ").append(orDash(ctx.escHtml(rs.getString("hasil_laborat")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10160-0\",\"display\":\"History of Medication use Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Obat Selama di RS: ").append(orDash(ctx.escHtml(rs.getString("obat_di_rs")))).append("<br>Obat Pulang: ").append(orDash(ctx.escHtml(rs.getString("obat_pulang")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"48765-2\",\"display\":\"Allergies and adverse reactions Document\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("alergi")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"42344-2\",\"display\":\"Discharge diet (narrative)\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("diet")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Edukasi: ").append(orDash(ctx.escHtml(rs.getString("edukasi"))))
                      .append("<br>Cara Keluar: ").append(orDash(ctx.escHtml(rs.getString("cara_keluar"))))
                      .append("<br>Keadaan Pulang: ").append(orDash(ctx.escHtml(rs.getString("keadaan"))))
                      .append("<br>Dilanjutkan: ").append(orDash(ctx.escHtml(rs.getString("dilanjutkan"))));
                    String kontrol = SatuSehatSyncContext.safe(rs.getString("kontrol"));
                    if (!kontrol.isEmpty() && !kontrol.startsWith("0000-00-00")) {
                        sb.append("<br>Kontrol: ").append(ctx.escHtml(kontrol));
                    }
                    sb.append("</div>\"}}]}");

                    String newId = ctx.postForId("/Composition", sb.toString());
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_rme_rawat_inap", "?,?", "No.Rawat", 2, new String[]{ noRawat, newId });
                        simpanCompositionLokal(noRawat, newId, "18842-5", "Discharge summary", "Resume Medis Rawat Inap");
                        ctx.log("[ResumeMedisRanap] Terkirim " + noRawat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ResumeMedisRanap] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 3. BUNDEL COMPOSITION FALLBACK (Ralan/IGD/Ranap w/ linked clinical data)
    // =========================================================================

    private void syncCompositionRme(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, reg_periksa.tgl_registrasi, reg_periksa.jam_reg, " +
            "reg_periksa.kd_poli, reg_periksa.kd_dokter, pasien.nm_pasien, pasien.no_ktp, satu_sehat_encounter.id_encounter, " +
            "ifnull((select id_composition from satu_sehat_rme_rawat_jalan j where j.no_rawat=reg_periksa.no_rawat limit 1),'') as comp_ralan, " +
            "ifnull((select id_composition from satu_sehat_rme_rawat_inap i where i.no_rawat=reg_periksa.no_rawat limit 1),'') as comp_ranap, " +
            "ifnull((select id_composition from satu_sehat_triase_igd t where t.no_rawat=reg_periksa.no_rawat limit 1),'') as comp_igd, " +
            "case when exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat) then 2 " +
            "when reg_periksa.kd_poli='IGDK' then 1 else 0 end as sel_tab " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_composition on satu_sehat_composition.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_composition.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    int selTab = rs.getInt("sel_tab");

                    String existingRalan = SatuSehatSyncContext.safe(rs.getString("comp_ralan"));
                    String existingRanap = SatuSehatSyncContext.safe(rs.getString("comp_ranap"));
                    String existingIgd = SatuSehatSyncContext.safe(rs.getString("comp_igd"));
                    if (!existingRalan.isEmpty()) {
                        simpanCompositionLokal(noRawat, existingRalan, "34133-9", "Summary of episode note", "Resume Medis Rawat Jalan");
                        continue;
                    }
                    if (!existingRanap.isEmpty()) {
                        simpanCompositionLokal(noRawat, existingRanap, "18842-5", "Discharge summary", "Resume Medis Rawat Inap");
                        continue;
                    }
                    if (!existingIgd.isEmpty()) {
                        simpanCompositionLokal(noRawat, existingIgd, "75500-9", "Emergency department triage assessment note", "Resume Triase IGD");
                        continue;
                    }

                    String condEntries = collectIdRefs("select id_condition from satu_sehat_condition where no_rawat=? and ifnull(id_condition,'')<>''", "Condition", noRawat);
                    if (condEntries.isEmpty()) continue; // Minimal SATUSEHAT Composition butuh Condition diagnosis

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String kdDokter = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                    if (selTab == 2) {
                        String dpjp = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select kd_dokter from dpjp_ranap where no_rawat=? limit 1", noRawat));
                        if (!dpjp.isEmpty()) kdDokter = dpjp;
                    }
                    String nmDokter = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select nama from pegawai where nik=? limit 1", kdDokter));
                    String idDokter = ctx.resolvePractitioner("", kdDokter, rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String loincCode = selTab == 2 ? "18842-5" : (selTab == 1 ? "75500-9" : "34133-9");
                    String loincDisplay = selTab == 2 ? "Discharge summary" : (selTab == 1 ? "Emergency department triage assessment note" : "Summary of episode note");
                    String docTitle = selTab == 2 ? "Resume Medis Rawat Inap" : (selTab == 1 ? "Triase Gawat Darurat" : "Resume Medis Rawat Jalan");

                    String procEntries = collectIdRefs("select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''", "Procedure", noRawat);
                    StringBuilder ttvEntries = new StringBuilder();
                    String[] ttvTables = {
                        "satu_sehat_observationttvsuhu", "satu_sehat_observationttvtensi", "satu_sehat_observationttvnadi",
                        "satu_sehat_observationttvrespirasi", "satu_sehat_observationttvspo2", "satu_sehat_observationttvbb",
                        "satu_sehat_observationttvtb", "satu_sehat_observationttvgcs", "satu_sehat_observationttvkesadaran", "satu_sehat_observationttvlp"
                    };
                    for (String tbl : ttvTables) {
                        String part = collectIdRefs("select id_observation from " + tbl + " where no_rawat=? and ifnull(id_observation,'')<>''", "Observation", noRawat);
                        if (!part.isEmpty()) {
                            if (ttvEntries.length() > 0) ttvEntries.append(",");
                            ttvEntries.append(part);
                        }
                    }

                    StringBuilder labRadEntries = new StringBuilder();
                    appendCsv(labRadEntries, collectIdRefs("select distinct o.id_observation from satu_sehat_observation_lab o inner join permintaan_lab pl on o.noorder=pl.noorder where pl.no_rawat=? and ifnull(o.id_observation,'')<>''", "Observation", noRawat));
                    appendCsv(labRadEntries, collectIdRefs("select distinct o.id_observation from satu_sehat_observation_lab_mb o inner join permintaan_labmb pl on o.noorder=pl.noorder where pl.no_rawat=? and ifnull(o.id_observation,'')<>''", "Observation", noRawat));
                    appendCsv(labRadEntries, collectIdRefs("select distinct o.id_observation from satu_sehat_observation_radiologi o inner join permintaan_radiologi pr on o.noorder=pr.noorder where pr.no_rawat=? and ifnull(o.id_observation,'')<>''", "Observation", noRawat));
                    String ancEntries = collectIdRefs("select distinct id_observation from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')<>''", "Observation", noRawat);

                    String keluhan = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                        selTab == 2 ? "select keluhan from pemeriksaan_ranap where no_rawat=? and keluhan!='' limit 1"
                                    : "select keluhan from pemeriksaan_ralan where no_rawat=? and keluhan!='' limit 1",
                        noRawat
                    ));
                    if (keluhan.isEmpty()) keluhan = "Pemeriksaan pasien " + rs.getString("nm_pasien");

                    String compDateIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String json = "{" +
                        "\"resourceType\": \"Composition\"," +
                        "\"identifier\": {\"system\": \"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\", \"value\": \"" + noRawat.replace("/", "") + "\"}," +
                        "\"status\": \"final\"," +
                        "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + loincCode + "\", \"display\": \"" + loincDisplay + "\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"LP173421-1\", \"display\": \"Report\"}]}]," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\", \"display\": \"Kunjungan " + ctx.esc(rs.getString("nm_pasien")) + " No. Rawat " + noRawat + "\"}," +
                        "\"date\": \"" + compDateIso + "\"," +
                        "\"author\": [{\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(nmDokter) + "\"}]," +
                        "\"title\": \"" + docTitle + "\"," +
                        "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                        "\"section\": [" +
                            "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"10154-3\", \"display\": \"Chief complaint Narrative\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + ctx.escHtml(keluhan) + "</div>\"}}," +
                            "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"29548-5\", \"display\": \"Diagnosis\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Diagnosa Pasien</div>\"}, \"entry\": [" + condEntries + "]}" +
                            (procEntries.isEmpty() ? "" : ",{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"10223-6\", \"display\": \"Surgical procedure Narrative\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Prosedur Pasien</div>\"}, \"entry\": [" + procEntries + "]}") +
                            (ttvEntries.length() == 0 ? "" : ",{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8716-3\", \"display\": \"Vital signs\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Tanda Vital Pasien</div>\"}, \"entry\": [" + ttvEntries + "]}") +
                            (labRadEntries.length() == 0 ? "" : ",{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"30954-2\", \"display\": \"Relevant diagnostic tests/laboratory data\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Pemeriksaan Penunjang (Lab &amp; Radiologi)</div>\"}, \"entry\": [" + labRadEntries + "]}") +
                            (ancEntries.isEmpty() ? "" : ",{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11996-6\", \"display\": \"Pregnancies [Number]\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Status Obstetri &amp; Antenatal Care (ANC)</div>\"}, \"entry\": [" + ancEntries + "]}") +
                        "]" +
                    "}";

                    String newId = ctx.postForId("/Composition", json);
                    if (!newId.isEmpty()) {
                        simpanCompositionLokal(noRawat, newId, loincCode, loincDisplay, docTitle);
                        if (selTab == 2) {
                            ctx.Sequel.menyimpantf2("satu_sehat_rme_rawat_inap", "?,?", "No.Rawat", 2, new String[]{ noRawat, newId });
                        } else if (selTab == 0) {
                            ctx.Sequel.menyimpantf2("satu_sehat_rme_rawat_jalan", "?,?", "No.Rawat", 2, new String[]{ noRawat, newId });
                        }
                        ctx.log("[CompositionRME] Terkirim " + noRawat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[CompositionRME] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 4. SPRI, LAPORAN OPERASI, LAPORAN TINDAKAN, RESUME ANESTESI
    // =========================================================================

    private void syncSpri(String tgl1, String tgl2) {
        if (!hasTable("satu_sehat_spri")) return;
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "reg_periksa.kd_dokter, pegawai.nama, pegawai.no_ktp as ktpdokter, satu_sehat_encounter.id_encounter, " +
            "bridging_surat_pri_bpjs.no_surat, bridging_surat_pri_bpjs.tgl_surat, bridging_surat_pri_bpjs.diagnosa, bridging_surat_pri_bpjs.tgl_rencana " +
            "from bridging_surat_pri_bpjs " +
            "inner join reg_periksa on reg_periksa.no_rawat=bridging_surat_pri_bpjs.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_spri on satu_sehat_spri.no_surat=bridging_surat_pri_bpjs.no_surat " +
            "where bridging_surat_pri_bpjs.tgl_surat between ? and ? and ifnull(satu_sehat_spri.id_servicerequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noSurat = rs.getString("no_surat");
                    String authoredOn = ctx.clampIsoDateTime(rs.getString("tgl_surat"), "08:00:00");
                    String occurrenceIso = ctx.clampIsoDateTime(rs.getString("tgl_rencana"), "08:00:00");
                    String json = "{" +
                        "\"resourceType\": \"ServiceRequest\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\", \"value\": \"" + ctx.esc(noSurat) + "\"}]," +
                        "\"status\": \"active\"," +
                        "\"intent\": \"order\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"inpatient-admission\", \"display\": \"Admisi Rawat Inap\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"spri\", \"display\": \"Surat Perintah Rawat Inap\"}], \"text\": \"Surat Perintah Rawat Inap\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\", \"display\": \"SPRI No." + ctx.esc(noSurat) + " atas nama pasien " + ctx.esc(rs.getString("nm_pasien")) + " No.RM " + rs.getString("no_rkm_medis") + " No.Rawat " + noRawat + "\"}," +
                        "\"authoredOn\": \"" + authoredOn + "\"," +
                        "\"requester\": {\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}," +
                        "\"performer\": [{\"reference\": \"Organization/" + ctx.getOrgId() + "\"}]," +
                        "\"reasonCode\": [{\"text\": \"" + ctx.esc(rs.getString("diagnosa")).replace("\"", "'") + "\"}]," +
                        "\"occurrenceDateTime\": \"" + occurrenceIso + "\"" +
                    "}";

                    String newId = ctx.postForId("/ServiceRequest", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_spri", "?,?", "No.Surat", 2, new String[]{ noSurat, newId });
                        ctx.log("[SPRI] Terkirim " + noSurat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[SPRI] Error: " + e.getMessage());
        }
    }

    private void syncLaporanOperasi(String tgl1, String tgl2) {
        if (!hasTable("satu_sehat_laporan_operasi")) return;
        String sql =
            "select op.tgl_operasi, op.no_rawat, r.no_rkm_medis, p.nm_pasien, p.no_ktp, op.nama_prosedur, op.kd_operator, " +
            "coalesce(nullif(sse.id_encounter,''), " +
            "(select s2.id_encounter from satu_sehat_encounter s2 join reg_periksa r2 on r2.no_rawat=s2.no_rawat " +
            "where r2.no_rkm_medis=r.no_rkm_medis and ifnull(s2.id_encounter,'')<>'' order by abs(datediff(r2.tgl_registrasi, r.tgl_registrasi)) asc, r2.tgl_registrasi desc limit 1), '') as id_encounter " +
            "from (" +
            "  select rlo.no_rawat, date(rlo.tanggal) as tgl_operasi, ifnull(rlo.nama_prosedur,'Tindakan Operasi') as nama_prosedur, ifnull(rlo.kd_dokter_op,'') as kd_operator " +
            "  from rm_laporan_operasi rlo " +
            "  union " +
            "  select o.no_rawat, date(o.tgl_operasi) as tgl_operasi, ifnull(po.nm_perawatan,'Tindakan Operasi') as nama_prosedur, ifnull(o.operator1,'') as kd_operator " +
            "  from operasi o left join paket_operasi po on po.kode_paket=o.kode_paket " +
            "  where o.no_rawat not in (select no_rawat from rm_laporan_operasi)" +
            ") op " +
            "join reg_periksa r on r.no_rawat=op.no_rawat " +
            "join pasien p on p.no_rkm_medis=r.no_rkm_medis " +
            "left join satu_sehat_encounter sse on sse.no_rawat=op.no_rawat " +
            "left join satu_sehat_laporan_operasi sslo on sslo.no_rawat=op.no_rawat " +
            "left join satu_sehat_composition ssc on ssc.no_rawat=op.no_rawat and ssc.coding_code in ('11504-8','11524-6') " +
            "where op.tgl_operasi between ? and ? and ifnull(sslo.id_composition,'')='' and ifnull(ssc.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    if (idEncounter.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner("", rs.getString("kd_operator"), ctx.Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=? limit 1", noRawat));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String tindakan = SatuSehatSyncContext.safe(rs.getString("nama_prosedur"));
                    String tglIso = ctx.clampIsoDateTime(rs.getString("tgl_operasi"), "09:00:00");

                    boolean hasSignIn = ctx.Sequel.cariInteger("select count(no_rawat) from signin_sebelum_anestesi where no_rawat=?", noRawat) > 0
                            || ctx.Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;
                    boolean hasTimeOut = ctx.Sequel.cariInteger("select count(no_rawat) from timeout_sebelum_insisi where no_rawat=?", noRawat) > 0
                            || ctx.Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;
                    boolean hasSignOut = ctx.Sequel.cariInteger("select count(no_rawat) from signout_sebelum_menutup_luka where no_rawat=?", noRawat) > 0
                            || ctx.Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;

                    String idObsSignIn = hasSignIn ? kirimObsChecklist("http://terminology.kemkes.go.id", "surgical-sign-in", "Surgical Sign In", idPasien, idEncounter, idDokter, tglIso) : "";
                    String idObsTimeOut = hasTimeOut ? kirimObsChecklist("http://snomed.info/sct", "415682000", "Surgical Time Out", idPasien, idEncounter, idDokter, tglIso) : "";
                    String idObsSignOut = hasSignOut ? kirimObsChecklist("http://terminology.kemkes.go.id", "surgical-sign-out", "Surgical Sign Out", idPasien, idEncounter, idDokter, tglIso) : "";

                    String procRefs = collectIdRefs("select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''", "Procedure", noRawat);
                    StringBuilder sscSubSections = new StringBuilder();
                    if (!idObsSignIn.isEmpty()) {
                        sscSubSections.append("{\"title\": \"Sign In\", \"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"surgical-sign-in\", \"display\": \"Surgical Sign In\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsSignIn).append("\"}]}");
                    }
                    if (!idObsTimeOut.isEmpty()) {
                        if (sscSubSections.length() > 0) sscSubSections.append(",");
                        sscSubSections.append("{\"title\": \"Time Out\", \"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"415682000\", \"display\": \"Surgical Time Out\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsTimeOut).append("\"}]}");
                    }
                    if (!idObsSignOut.isEmpty()) {
                        if (sscSubSections.length() > 0) sscSubSections.append(",");
                        sscSubSections.append("{\"title\": \"Sign Out\", \"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"surgical-sign-out\", \"display\": \"Surgical Sign Out\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsSignOut).append("\"}]}");
                    }

                    String eventJson = !procRefs.isEmpty() ? "\"event\": [{\"detail\": [" + procRefs + "]}]," : "";
                    String sscSectionJson = sscSubSections.length() > 0
                            ? ",{\"title\": \"Surgical Safety Checklist Section\", \"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"78503-0\", \"display\": \"Surgical safety checklist\"}]}, \"section\": [" + sscSubSections + "]}"
                            : "";

                    String jsonComp = "{" +
                        "\"resourceType\": \"Composition\"," +
                        "\"identifier\": {\"system\": \"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\", \"value\": \"" + noRawat.replaceAll("/", "") + "-OP\"}," +
                        "\"status\": \"final\"," +
                        "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11504-8\", \"display\": \"Surgical operation note\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"LP173421-1\", \"display\": \"Report\"}]}]," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                        "\"date\": \"" + tglIso + "\"," +
                        "\"author\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"title\": \"Laporan Operasi " + ctx.esc(tindakan) + "\"," +
                        eventJson +
                        "\"section\": [{" +
                            "\"title\": \"Catatan Operasi Bedah\"," +
                            "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11504-8\", \"display\": \"Surgical operation note\"}]}," +
                            "\"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Laporan Operasi Bedah: " + ctx.escHtml(tindakan) + "</div>\"}" +
                        "}" + sscSectionJson + "]" +
                    "}";

                    String compId = ctx.postForId("/Composition", jsonComp);
                    if (!compId.isEmpty()) {
                        String tglDb = tglIso.substring(0, 19).replace("T", " ");
                        ctx.Sequel.queryu2tf(
                            "insert into satu_sehat_laporan_operasi (no_rawat,tanggal,id_composition,id_obs_signin,id_obs_timeout,id_obs_signout) values(?,?,?,?,?,?) " +
                            "on duplicate key update id_composition=values(id_composition),id_obs_signin=values(id_obs_signin),id_obs_timeout=values(id_obs_timeout),id_obs_signout=values(id_obs_signout)",
                            6, new String[]{ noRawat, tglDb, compId, idObsSignIn, idObsTimeOut, idObsSignOut }
                        );
                        simpanCompositionLokal(noRawat, compId, "11504-8", "Surgical operation note", "Laporan Operasi " + tindakan);
                        ctx.log("[LaporanOperasi] Terkirim " + noRawat + " -> " + compId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[LaporanOperasi] Error: " + e.getMessage());
        }
    }

    private String kirimObsChecklist(String system, String code, String display, String idPasien, String idEncounter, String idDokter, String tglIso) {
        String jsonObs = "{" +
            "\"resourceType\": \"Observation\"," +
            "\"status\": \"final\"," +
            "\"category\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/observation-category\", \"code\": \"survey\", \"display\": \"Survey\"}]}]," +
            "\"code\": {\"coding\": [{\"system\": \"" + system + "\", \"code\": \"" + code + "\", \"display\": \"" + ctx.esc(display) + "\"}]}," +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\": \"" + tglIso + "\"," +
            "\"issued\": \"" + tglIso + "\"," +
            "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
            "\"valueBoolean\": true" +
        "}";
        return ctx.postForId("/Observation", jsonObs);
    }

    private void syncLaporanTindakan(String tgl1, String tgl2) {
        if (!hasTable("satu_sehat_laporan_tindakan")) return;

        String sql =
            "select reg_periksa.no_rawat, pasien.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "laporan_tindakan.kd_dokter, ifnull(dokter.nm_dokter,'') as nm_dokter, ifnull(pegawai.no_ktp,'') as ktpdokter, " +
            "coalesce(nullif(satu_sehat_encounter.id_encounter,''), " +
            "(select s2.id_encounter from satu_sehat_encounter s2 join reg_periksa r2 on r2.no_rawat=s2.no_rawat where r2.no_rkm_medis=reg_periksa.no_rkm_medis and ifnull(s2.id_encounter,'')<>'' order by abs(datediff(r2.tgl_registrasi, reg_periksa.tgl_registrasi)) asc, r2.tgl_registrasi desc limit 1), '') as id_encounter, " +
            "laporan_tindakan.tanggal, ifnull(laporan_tindakan.diagnosa_pra_tindakan,'') as diagnosa_pra_tindakan, " +
            "ifnull(laporan_tindakan.diagnosa_pasca_tindakan,'') as diagnosa_pasca_tindakan, ifnull(laporan_tindakan.tindakan_medik,'') as tindakan_medik, " +
            "ifnull(laporan_tindakan.uraian,'') as uraian, ifnull(laporan_tindakan.hasil,'') as hasil, ifnull(laporan_tindakan.kesimpulan,'') as kesimpulan " +
            "from laporan_tindakan " +
            "inner join reg_periksa on reg_periksa.no_rawat=laporan_tindakan.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "left join dokter on laporan_tindakan.kd_dokter=dokter.kd_dokter " +
            "left join pegawai on pegawai.nik=laporan_tindakan.kd_dokter " +
            "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_laporan_tindakan on satu_sehat_laporan_tindakan.no_rawat=laporan_tindakan.no_rawat and satu_sehat_laporan_tindakan.tanggal=laporan_tindakan.tanggal " +
            "where date(laporan_tindakan.tanggal) between ? and ? and ifnull(satu_sehat_laporan_tindakan.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    if (idEncounter.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String tanggal = rs.getString("tanggal");
                    String tglIso = ctx.clampIsoDateTime(tanggal);
                    String procEntries = collectIdRefs("select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''", "Procedure", noRawat);

                    StringBuilder sb = new StringBuilder();
                    sb.append("{\"resourceType\":\"Composition\",");
                    sb.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(ctx.getOrgId()).append("\",\"value\":\"").append((noRawat + "." + tanggal).replaceAll("[/ :]", "")).append("\"},");
                    sb.append("\"status\":\"final\",");
                    sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"28570-0\",\"display\":\"Procedure note\"}]},");
                    sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],");
                    sb.append("\"subject\":{\"reference\":\"Patient/").append(idPasien).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_pasien"))).append("\"},");
                    sb.append("\"encounter\":{\"reference\":\"Encounter/").append(idEncounter).append("\",\"display\":\"Laporan tindakan ").append(ctx.esc(rs.getString("nm_pasien"))).append(" tanggal ").append(tanggal).append(" no ").append(noRawat).append("\"},");
                    sb.append("\"date\":\"").append(tglIso).append("\",");
                    sb.append("\"author\":[{\"reference\":\"Practitioner/").append(idDokter).append("\",\"display\":\"").append(ctx.esc(rs.getString("nm_dokter"))).append("\"}],");
                    sb.append("\"title\":\"Laporan Tindakan Medis\",");
                    sb.append("\"custodian\":{\"reference\":\"Organization/").append(ctx.getOrgId()).append("\"},");
                    if (!procEntries.isEmpty()) sb.append("\"event\":[{\"detail\":[").append(procEntries).append("]}],");
                    sb.append("\"section\":[");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10219-4\",\"display\":\"Preoperative Diagnosis\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("diagnosa_pra_tindakan")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10218-6\",\"display\":\"Postoperative Diagnosis\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("diagnosa_pasca_tindakan")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10223-6\",\"display\":\"Surgical procedure Narrative\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Tindakan Medik: ").append(orDash(ctx.escHtml(rs.getString("tindakan_medik")))).append("<br>Uraian: ").append(orDash(ctx.escHtml(rs.getString("uraian")))).append("</div>\"}").append(procEntries.isEmpty() ? "" : ",\"entry\":[" + procEntries + "]").append("},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"59776-5\",\"display\":\"Procedure Findings\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("hasil")))).append("</div>\"}},");
                    sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"51848-0\",\"display\":\"Assessment\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(orDash(ctx.escHtml(rs.getString("kesimpulan")))).append("</div>\"}}");
                    sb.append("]}");

                    String newId = ctx.postForId("/Composition", sb.toString());
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_laporan_tindakan", "?,?,?", "Laporan Tindakan", 3, new String[]{ noRawat, tanggal, newId });
                        ctx.log("[LaporanTindakan] Terkirim " + noRawat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[LaporanTindakan] Error: " + e.getMessage());
        }
    }

    private void syncResumeAnestesi(String tgl1, String tgl2) {
        if (ctx.Sequel.cariInteger("select count(*) from information_schema.tables where table_schema=database() and table_name='satu_sehat_laporan_anestesi'") == 0) return;

        String sql =
            "select distinct reg_periksa.no_rawat, reg_periksa.no_rkm_medis, reg_periksa.tgl_registrasi, reg_periksa.jam_reg, " +
            "reg_periksa.kd_dokter, pasien.nm_pasien, pasien.no_ktp, satu_sehat_encounter.id_encounter " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_laporan_anestesi ssla on ssla.no_rawat=reg_periksa.no_rawat " +
            "where reg_periksa.tgl_registrasi between ? and ? " +
            "and (exists (select 1 from operasi o where o.no_rawat=reg_periksa.no_rawat) or exists (select 1 from rm_laporan_operasi rlo where rlo.no_rawat=reg_periksa.no_rawat)) " +
            "and ifnull(ssla.id_composition,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String kdAnest = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select dokter_anestesi from operasi where no_rawat=? limit 1", noRawat));
                    String idDokter = ctx.resolvePractitioner("", kdAnest, rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String tglIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String jsonComp = "{" +
                        "\"resourceType\": \"Composition\"," +
                        "\"identifier\": {\"system\": \"http://sys-ids.kemkes.go.id/composition/" + ctx.getOrgId() + "\", \"value\": \"" + noRawat.replaceAll("/", "") + "-ANESTESI\"}," +
                        "\"status\": \"final\"," +
                        "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11488-4\", \"display\": \"Anesthesia records\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"LP173421-1\", \"display\": \"Report\"}]}]," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"date\": \"" + tglIso + "\"," +
                        "\"author\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                        "\"title\": \"Resume Anestesi Pasca Operasi\"," +
                        "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                        "\"section\": [{\"title\": \"Catatan Anestesi\", \"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11488-4\", \"display\": \"Anesthesia records\"}]}, \"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Resume Anestesi Pasien Pasca Operasi</div>\"}}]" +
                    "}";

                    String idComp = ctx.postForId("/Composition", jsonComp);
                    if (!idComp.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_laporan_anestesi", "?,?", "No.Rawat", 2, new String[]{ noRawat, idComp });
                        simpanCompositionLokal(noRawat, idComp, "11488-4", "Anesthesia records", "Resume Anestesi");
                        ctx.log("[ResumeAnestesi] Terkirim " + noRawat + " -> " + idComp);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ResumeAnestesi] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 5. GENERAL CONSENT & INFORMED CONSENT (PRA-TTE)
    // =========================================================================

    private void syncGeneralConsent(String tgl1, String tgl2) {
        if (ctx.Sequel.cariInteger("select count(*) from information_schema.tables where table_schema=database() and table_name='satu_sehat_general_consent'") == 0) return;

        String nmRs = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select nama_instansi from setting limit 1"));
        if (nmRs.isEmpty()) nmRs = "Rumah Sakit";

        String sql =
            "select spu.no_surat, spu.no_rawat, spu.nip, spu.nama_pj, spu.tanggal, " +
            "rp.no_rkm_medis, rp.kd_poli, p.nm_pasien, p.no_ktp, ifnull(pl.nm_poli,'Poliklinik') as nm_poli, " +
            "ifnull(sse.id_encounter,'') as id_encounter, " +
            "coalesce(nullif(pg.nama,''), pt.nama, '') as nm_petugas, ifnull(pg.no_ktp,'') as ktp_petugas, " +
            "ifnull(ssgc.id_composition,'') as existing_comp, ifnull(ssgc.id_consent,'') as existing_consent " +
            "from surat_persetujuan_umum spu " +
            "inner join reg_periksa rp on rp.no_rawat=spu.no_rawat " +
            "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
            "inner join satu_sehat_encounter sse on sse.no_rawat=spu.no_rawat " +
            "left join poliklinik pl on pl.kd_poli=rp.kd_poli " +
            "left join pegawai pg on pg.nik=spu.nip " +
            "left join petugas pt on pt.nip=spu.nip " +
            "left join satu_sehat_general_consent ssgc on ssgc.no_surat=spu.no_surat " +
            "where date(spu.tanggal) between ? and ? " +
            "and (ifnull(ssgc.id_composition,'')='' or ifnull(ssgc.id_consent,'')='' or ssgc.id_consent='-')";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noSurat = rs.getString("no_surat");
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String nmPasien = rs.getString("nm_pasien");
                    String nmPoli = rs.getString("nm_poli");
                    String kdPoli = SatuSehatSyncContext.safe(rs.getString("kd_poli"));
                    String nmPetugas = SatuSehatSyncContext.safe(rs.getString("nm_petugas"));
                    if (nmPetugas.isEmpty()) nmPetugas = "Petugas Rekam Medis";

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), nmPasien);
                    String idPractitioner = ctx.resolvePractitioner(rs.getString("ktp_petugas"), rs.getString("nip"), "");
                    if (idPasien.isEmpty() || idPractitioner.isEmpty() || idEncounter.isEmpty()) continue;

                    String tglIso = ctx.clampIsoDateTime(rs.getString("tanggal"));
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
                    sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
                    Date baseDate = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").parse(tglIso);
                    Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
                    cal.setTime(baseDate);
                    cal.add(Calendar.DAY_OF_YEAR, 7);
                    String tglIsoEnd = sdf.format(cal.getTime());
                    cal.setTime(baseDate);
                    cal.add(Calendar.YEAR, -1);
                    String tglIsoStartData = sdf.format(cal.getTime());

                    String idComp = SatuSehatSyncContext.safe(rs.getString("existing_comp"));
                    if (idComp.isEmpty()) {
                        String jsonComp = "{" +
                            "\"resourceType\": \"Composition\"," +
                            "\"status\": \"final\"," +
                            "\"type\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"general-consent-doc\", \"display\": \"General Consent Document\"}]}," +
                            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                            "\"date\": \"" + tglIso + "\"," +
                            "\"author\": [{\"reference\": \"Practitioner/" + idPractitioner + "\", \"display\": \"" + ctx.esc(nmPetugas) + "\"}]," +
                            "\"title\": \"Dokumen Persetujuan Umum\"," +
                            "\"attester\": [{\"mode\": \"legal\", \"time\": \"" + tglIso + "\", \"party\": {\"reference\": \"Practitioner/" + idPractitioner + "\", \"display\": \"Validator\"}}]," +
                            "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                            "\"section\": [{\"title\": \"Persetujuan Umum\", \"text\": {\"status\": \"generated\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\"><p>Pasien/penanggung jawab telah menerima penjelasan dan memahami peraturan, tata tertib, hak dan kewajiban pasien di " + ctx.esc(nmRs) + " serta menyatakan kesediaan untuk mematuhinya.</p><p>Pasien memberikan persetujuan umum terhadap pelayanan kesehatan, penggunaan informasi jaminan/BPJS sesuai ketentuan, serta penanganan kerahasiaan rekam medis selama masa perawatan di " + ctx.esc(nmRs) + ".</p></div>\"}}]" +
                        "}";
                        idComp = ctx.postForId("/Composition", jsonComp);
                        if (idComp.isEmpty()) continue;
                    }

                    String idConsent = SatuSehatSyncContext.safe(rs.getString("existing_consent"));
                    if (idConsent.isEmpty() || idConsent.equals("-")) {
                        String idOrgKlinik = kdPoli.isEmpty() ? "" : SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_lokasi_satusehat from maping_poli_bpjs where kd_poli_rs=? limit 1", kdPoli));
                        if (idOrgKlinik.isEmpty()) idOrgKlinik = ctx.getOrgId();

                        String jsonConsent = "{" +
                            "\"resourceType\": \"Consent\"," +
                            "\"status\": \"active\"," +
                            "\"scope\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/consentscope\", \"code\": \"patient-privacy\", \"display\": \"Privacy Consent\"}]}," +
                            "\"category\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"general-consent\", \"display\": \"General Consent\"}]}]," +
                            "\"patient\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                            "\"dateTime\": \"" + tglIso + "\"," +
                            "\"performer\": [{\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}]," +
                            "\"organization\": [{\"reference\": \"Organization/" + ctx.getOrgId() + "\", \"display\": \"" + ctx.esc(nmRs) + "\"}]," +
                            "\"policy\": [{\"uri\": \"http://satusehat.kemkes.go.id/fhir/consent-policy\"}]," +
                            "\"verification\": [{\"verified\": true, \"verifiedWith\": {\"reference\": \"Patient/" + idPasien + "\"}, \"verificationDate\": \"" + tglIso + "\"}]," +
                            "\"provision\": {" +
                                "\"type\": \"permit\"," +
                                "\"period\": {\"start\": \"" + tglIso + "\", \"end\": \"" + tglIsoEnd + "\"}," +
                                "\"actor\": [" +
                                    "{\"role\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\", \"code\": \"CST\", \"display\": \"custodian\"}]}, \"reference\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\", \"display\": \"" + ctx.esc(nmRs) + "\"}}," +
                                    "{\"role\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\", \"code\": \"IRCP\", \"display\": \"information recipient\"}]}, \"reference\": {\"reference\": \"Organization/" + idOrgKlinik + "\", \"display\": \"" + ctx.esc(nmPoli) + "\"}}" +
                                "]," +
                                "\"action\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/consentaction\", \"code\": \"use\", \"display\": \"Use\"}]}]," +
                                "\"dataPeriod\": {\"start\": \"" + tglIsoStartData + "\", \"end\": \"" + tglIso + "\"}," +
                                "\"data\": [{\"meaning\": \"dependents\", \"reference\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Kunjungan " + ctx.esc(nmPasien) + " No. Rawat " + ctx.esc(noRawat) + "\"}}]" +
                            "}" +
                        "}";
                        idConsent = ctx.postForId("/Consent", jsonConsent);
                    }

                    String finalConsent = idConsent.isEmpty() ? "-" : idConsent;
                    ctx.Sequel.queryu2tf(
                        "insert into satu_sehat_general_consent (no_surat, no_rawat, id_consent, id_composition, tgl_kirim) values (?,?,?,?,now()) " +
                        "on duplicate key update no_rawat=values(no_rawat), id_consent=values(id_consent), id_composition=values(id_composition), tgl_kirim=now()",
                        4, new String[]{ noSurat, noRawat, finalConsent, idComp }
                    );
                    ctx.log("[GeneralConsent] Terkirim " + noSurat + " (" + noRawat + ")");
                }
            }
        } catch (Exception e) {
            ctx.log("[GeneralConsent] Error: " + e.getMessage());
        }
    }

    private void syncInformedConsent(String tgl1, String tgl2) {
        if (ctx.Sequel.cariInteger("select count(*) from information_schema.tables where table_schema=database() and table_name='satu_sehat_persetujuan_penolakan_tindakan'") == 0) return;

        String nmRs = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select nama_instansi from setting limit 1"));
        if (nmRs.isEmpty()) nmRs = "Rumah Sakit";

        String sql =
            "select p.no_pernyataan, p.no_rawat, p.tanggal, p.kd_dokter, p.nip, " +
            "ifnull(p.diagnosa,'') as diagnosa, ifnull(p.tindakan,'') as tindakan, ifnull(p.indikasi_tindakan,'') as indikasi_tindakan, " +
            "ifnull(p.tujuan,'') as tujuan, ifnull(p.risiko,'') as risiko, ifnull(p.komplikasi,'') as komplikasi, " +
            "ifnull(p.penerima_informasi,'') as penerima_informasi, ifnull(p.pernyataan,'Persetujuan') as pernyataan, " +
            "rp.no_rkm_medis, rp.kd_poli, ps.nm_pasien, ps.no_ktp, ifnull(pl.nm_poli,'Poliklinik') as nm_poli, " +
            "sse.id_encounter, coalesce(nullif(d.nm_dokter,''), pt.nama, '') as nm_dokter, ifnull(pg.no_ktp,'') as ktp_dokter, " +
            "ifnull(ssic.id_composition,'') as existing_comp, ifnull(ssic.id_consent,'') as existing_consent " +
            "from persetujuan_penolakan_tindakan p " +
            "inner join reg_periksa rp on rp.no_rawat=p.no_rawat " +
            "inner join pasien ps on ps.no_rkm_medis=rp.no_rkm_medis " +
            "inner join satu_sehat_encounter sse on sse.no_rawat=p.no_rawat " +
            "left join poliklinik pl on pl.kd_poli=rp.kd_poli " +
            "left join dokter d on d.kd_dokter=p.kd_dokter " +
            "left join petugas pt on pt.nip=p.nip " +
            "left join pegawai pg on (pg.nik=p.kd_dokter or pg.id=p.kd_dokter) " +
            "left join satu_sehat_persetujuan_penolakan_tindakan ssic on ssic.no_pernyataan=p.no_pernyataan " +
            "where date(p.tanggal) between ? and ? " +
            "and (ifnull(ssic.id_composition,'')='' or ifnull(ssic.id_consent,'')='' or ssic.id_consent='-')";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noPernyataan = rs.getString("no_pernyataan");
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = rs.getString("id_encounter");
                    String nmPasien = rs.getString("nm_pasien");
                    String nmDokter = SatuSehatSyncContext.safe(rs.getString("nm_dokter"));
                    if (nmDokter.isEmpty()) nmDokter = "Dokter Pelaksana";

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), nmPasien);
                    String idPractitioner = ctx.resolvePractitioner(rs.getString("ktp_dokter"), rs.getString("kd_dokter"), rs.getString("nip"));
                    if (idPasien.isEmpty() || idPractitioner.isEmpty()) continue;

                    String tindakan = rs.getString("tindakan");
                    String diagnosa = rs.getString("diagnosa");
                    JenisInformedConsent jenisIc = deteksiJenis(tindakan, diagnosa);
                    boolean isPenolakan = rs.getString("pernyataan").toLowerCase().contains("penolakan");
                    String sectionTitle = isPenolakan ? jenisIc.sectionPenolakan : jenisIc.sectionPersetujuan;
                    String provisionType = isPenolakan ? "deny" : "permit";

                    String tglIso = ctx.clampIsoDateTime(rs.getString("tanggal"));
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
                    sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
                    Date baseDate = sdf.parse(tglIso);
                    Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
                    cal.setTime(baseDate);
                    cal.add(Calendar.DAY_OF_YEAR, 7);
                    String tglIsoEnd = sdf.format(cal.getTime());
                    cal.setTime(baseDate);
                    cal.add(Calendar.YEAR, -1);
                    String tglIsoStartData = sdf.format(cal.getTime());

                    String idComp = SatuSehatSyncContext.safe(rs.getString("existing_comp"));
                    if (idComp.isEmpty()) {
                        String narasi = "<div xmlns=\"http://www.w3.org/1999/xhtml\">" +
                            "<p><b>" + ctx.escHtml(jenisIc.title) + " (" + ctx.escHtml(rs.getString("pernyataan")) + ")</b> - No: " + ctx.escHtml(noPernyataan) + "</p>" +
                            "<p>Diagnosa: " + orDash(ctx.escHtml(diagnosa)) + "<br/>Tindakan: " + orDash(ctx.escHtml(tindakan)) +
                            "<br/>Indikasi: " + orDash(ctx.escHtml(rs.getString("indikasi_tindakan"))) + "<br/>Tujuan: " + orDash(ctx.escHtml(rs.getString("tujuan"))) +
                            "<br/>Risiko/Komplikasi: " + orDash(ctx.escHtml(rs.getString("risiko"))) + " / " + orDash(ctx.escHtml(rs.getString("komplikasi"))) +
                            "<br/>Penerima Informasi: " + orDash(ctx.escHtml(rs.getString("penerima_informasi"))) + "</p></div>";

                        String jsonComp = "{" +
                            "\"resourceType\": \"Composition\"," +
                            "\"status\": \"final\"," +
                            "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + jenisIc.loincCode + "\", \"display\": \"" + jenisIc.loincDisplay + "\"}]}," +
                            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                            "\"date\": \"" + tglIso + "\"," +
                            "\"author\": [{\"reference\": \"Practitioner/" + idPractitioner + "\", \"display\": \"" + ctx.esc(nmDokter) + "\"}]," +
                            "\"title\": \"" + ctx.esc(jenisIc.title) + "\"," +
                            "\"attester\": [{\"mode\": \"legal\", \"time\": \"" + tglIso + "\", \"party\": {\"reference\": \"Practitioner/" + idPractitioner + "\", \"display\": \"Validator\"}}]," +
                            "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                            "\"section\": [{\"title\": \"" + ctx.esc(sectionTitle) + "\", \"text\": {\"status\": \"generated\", \"div\": \"" + ctx.esc(narasi) + "\"}}]" +
                        "}";
                        idComp = ctx.postForId("/Composition", jsonComp);
                        if (idComp.isEmpty()) continue;
                    }

                    String idConsent = SatuSehatSyncContext.safe(rs.getString("existing_consent"));
                    if (idConsent.isEmpty() || idConsent.equals("-")) {
                        String kdPoli = SatuSehatSyncContext.safe(rs.getString("kd_poli"));
                        String idOrgKlinik = kdPoli.isEmpty() ? "" : SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_lokasi_satusehat from maping_poli_bpjs where kd_poli_rs=? limit 1", kdPoli));
                        if (idOrgKlinik.isEmpty()) idOrgKlinik = ctx.getOrgId();

                        String jsonConsent = "{" +
                            "\"resourceType\": \"Consent\"," +
                            "\"status\": \"active\"," +
                            "\"scope\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/consentscope\", \"code\": \"treatment\", \"display\": \"Treatment\"}]}," +
                            "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + jenisIc.loincCode + "\", \"display\": \"" + jenisIc.loincDisplay + "\"}]}]," +
                            "\"patient\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                            "\"dateTime\": \"" + tglIso + "\"," +
                            "\"performer\": [{\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}]," +
                            "\"organization\": [{\"reference\": \"Organization/" + ctx.getOrgId() + "\", \"display\": \"" + ctx.esc(nmRs) + "\"}]," +
                            "\"policy\": [{\"uri\": \"http://satusehat.kemkes.go.id/fhir/consent-policy\"}]," +
                            "\"verification\": [{\"verified\": true, \"verifiedWith\": {\"reference\": \"Patient/" + idPasien + "\"}, \"verificationDate\": \"" + tglIso + "\"}]," +
                            "\"provision\": {" +
                                "\"type\": \"" + provisionType + "\"," +
                                "\"period\": {\"start\": \"" + tglIso + "\", \"end\": \"" + tglIsoEnd + "\"}," +
                                "\"actor\": [" +
                                    "{\"role\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\", \"code\": \"CST\", \"display\": \"custodian\"}]}, \"reference\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\", \"display\": \"" + ctx.esc(nmRs) + "\"}}," +
                                    "{\"role\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\", \"code\": \"IRCP\", \"display\": \"information recipient\"}]}, \"reference\": {\"reference\": \"Organization/" + idOrgKlinik + "\", \"display\": \"" + ctx.esc(rs.getString("nm_poli")) + "\"}}" +
                                "]," +
                                "\"action\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/consentaction\", \"code\": \"use\", \"display\": \"Use\"}]}]," +
                                "\"dataPeriod\": {\"start\": \"" + tglIsoStartData + "\", \"end\": \"" + tglIso + "\"}," +
                                "\"data\": [{\"meaning\": \"dependents\", \"reference\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Kunjungan " + ctx.esc(nmPasien) + " No. Rawat " + ctx.esc(noRawat) + "\"}}]" +
                            "}" +
                        "}";
                        idConsent = ctx.postForId("/Consent", jsonConsent);
                    }

                    String finalConsent = idConsent.isEmpty() ? "-" : idConsent;
                    ctx.Sequel.queryu2tf(
                        "insert into satu_sehat_persetujuan_penolakan_tindakan (no_pernyataan, no_rawat, id_consent, id_composition, tgl_kirim) values (?,?,?,?,now()) " +
                        "on duplicate key update no_rawat=values(no_rawat), id_consent=values(id_consent), id_composition=values(id_composition), tgl_kirim=now()",
                        4, new String[]{ noPernyataan, noRawat, finalConsent, idComp }
                    );
                    ctx.log("[InformedConsent] Terkirim " + noPernyataan + " (" + jenisIc.loincCode + ")");
                }
            }
        } catch (Exception e) {
            ctx.log("[InformedConsent] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private JenisInformedConsent deteksiJenis(String tindakan, String diagnosa) {
        String gabung = ((tindakan == null ? "" : tindakan) + " " + (diagnosa == null ? "" : diagnosa)).toLowerCase(Locale.ROOT);
        if (gabung.contains("aborsi") || gabung.contains("abortus") || gabung.contains("terminasi kehamilan")
                || gabung.contains("terminasi janin") || gabung.contains("kuretase") || gabung.contains("curettage")
                || gabung.contains("kuret")) {
            return JenisInformedConsent.ABORSI;
        }
        if (gabung.contains("anestesi") || gabung.contains("anastesi") || gabung.contains("pembiusan")
                || gabung.contains("sedasi") || gabung.contains("sedation") || gabung.contains("spinal")
                || gabung.contains("epidural") || gabung.contains("general anesthesia")
                || gabung.contains("infiltrasi") || gabung.contains("blok saraf")
                || gabung.contains("ga ") || gabung.contains("sab ")) {
            return JenisInformedConsent.ANESTESI;
        }
        return JenisInformedConsent.TINDAKAN;
    }

    private void appendDx(StringBuilder sb, String label, String nama, String kode) {
        String n = ctx.escHtml(nama);
        String k = ctx.escHtml(kode);
        if (!n.isEmpty()) {
            if (sb.length() > 0) sb.append("<br>");
            sb.append(label).append(": ").append(n).append(" (").append(k).append(")");
        }
    }

    private String orDash(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s.trim();
    }

    private String collectIdRefs(String sql, String resourceType, String noRawat) {
        StringBuilder sb = new StringBuilder();
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = SatuSehatSyncContext.safe(rs.getString(1));
                    if (!id.isEmpty()) {
                        if (sb.length() > 0) sb.append(",");
                        sb.append("{\"reference\": \"").append(resourceType).append("/").append(id).append("\"}");
                    }
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private void appendCsv(StringBuilder sb, String part) {
        if (part != null && !part.isEmpty()) {
            if (sb.length() > 0) sb.append(",");
            sb.append(part);
        }
    }

    private boolean hasTable(String tableName) {
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(
                "select 1 from information_schema.tables where table_schema=database() and table_name=? limit 1")) {
            pst.setString(1, tableName);
            try (ResultSet rst = pst.executeQuery()) {
                return rst.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private void simpanCompositionLokal(String noRawat, String idComp, String code, String display, String title) {
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, coding_system, coding_display, title, tgl_composition, tgl_kirim) " +
                "values (?, ?, 'final', ?, 'http://loinc.org', ?, ?, now(), now()) " +
                "on duplicate key update id_composition=values(id_composition), coding_code=values(coding_code), " +
                "coding_display=values(coding_display), title=values(title), tgl_kirim=now()")) {
            ps.setString(1, noRawat);
            ps.setString(2, idComp);
            ps.setString(3, code);
            ps.setString(4, display);
            ps.setString(5, title);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }
}
