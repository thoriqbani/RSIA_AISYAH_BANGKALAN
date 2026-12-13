package bridging;

import static bridging.SatuSehatFhirClient.baseUrl;
import static bridging.SatuSehatFhirClient.esc;
import static bridging.SatuSehatFhirClient.nowIsoUtc;
import static bridging.SatuSehatFhirClient.nz;
import static bridging.SatuSehatFhirClient.orgId;
import static bridging.SatuSehatFhirClient.toUtcIso;
import static bridging.SatuSehatFhirClient.todayDate;

import bridging.SatuSehatFhirClient.FhirResponse;
import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpMethod;

/**
 * Helper FHIR SATUSEHAT untuk seluruh siklus Klaim, Eligibilitas, & Pembayaran:
 * - Coverage (GET / POST / PUT)
 * - CoverageEligibilityRequest (GET / GET $everything / POST)
 * - ChargeItemResponse (POST) & BillingStatus (POST)
 * - Claim (POST Asuransi Swasta & BPJS-K, GET by identifier, GET $everything)
 * - ClaimResponse (POST Asuransi Swasta / Purifikasi / Verifikasi, GET)
 * - PaymentReconciliation (POST Asuransi & OOP, GET by detail-request)
 * - PaymentNotice (POST Asuransi & OOP, GET by request)
 * - CommunicationRequest (POST) & Communication (POST)
 */
public final class SatuSehatKlaimPembayaranHelper {

    public static final String ORG_BPJS_DEFAULT = "100071505";

    private SatuSehatKlaimPembayaranHelper() {}

    public static void ensureTables(Connection kon) {
        SatuSehatFhirClient.ensureTables(kon,
            "CREATE TABLE IF NOT EXISTS `satu_sehat_coverage` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`no_peserta` varchar(60) NOT NULL,"
            + "`org_asuransi` varchar(50) NOT NULL,"
            + "`jenis_payor` varchar(30) NOT NULL DEFAULT 'ASURANSI_SWASTA',"
            + "`id_coverage` varchar(60) DEFAULT NULL,"
            + "`status` varchar(30) DEFAULT 'active',"
            + "`plan_code` varchar(50) DEFAULT NULL,"
            + "`plan_name` varchar(150) DEFAULT NULL,"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`no_peserta`,`org_asuransi`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1",
            "CREATE TABLE IF NOT EXISTS `satu_sehat_coverage_eligibility` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`no_eligibilitas` varchar(60) NOT NULL,"
            + "`org_asuransi` varchar(50) NOT NULL,"
            + "`id_coverage` varchar(60) DEFAULT NULL,"
            + "`id_cer_request` varchar(60) DEFAULT NULL,"
            + "`id_cer_response` varchar(60) DEFAULT NULL,"
            + "`status` varchar(30) DEFAULT 'active',"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`no_eligibilitas`,`org_asuransi`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1",
            "CREATE TABLE IF NOT EXISTS `satu_sehat_claim_fhir` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`no_klaim` varchar(60) NOT NULL,"
            + "`org_asuransi` varchar(50) NOT NULL,"
            + "`jenis_klaim` varchar(25) NOT NULL DEFAULT 'SWASTA',"
            + "`id_claim` varchar(60) DEFAULT NULL,"
            + "`id_claim_response` varchar(60) DEFAULT NULL,"
            + "`id_billing_status` varchar(60) DEFAULT NULL,"
            + "`status` varchar(30) DEFAULT 'active',"
            + "`total_klaim` double DEFAULT 0,"
            + "`total_disetujui` double DEFAULT 0,"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`no_klaim`,`org_asuransi`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1",
            "CREATE TABLE IF NOT EXISTS `satu_sehat_chargeitem_response` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`id_chargeitem` varchar(60) NOT NULL,"
            + "`id_chargeitem_response` varchar(60) DEFAULT NULL,"
            + "`status_code` varchar(30) DEFAULT 'CIR000001',"
            + "`status_display` varchar(60) DEFAULT 'Dijamin',"
            + "`unit_price_override` double DEFAULT 0,"
            + "`factor_override` double DEFAULT 1,"
            + "`total_dijamin` double DEFAULT 0,"
            + "`excess` double DEFAULT 0,"
            + "`override_reason` varchar(255) DEFAULT NULL,"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`id_chargeitem`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1",
            "CREATE TABLE IF NOT EXISTS `satu_sehat_payment` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`jenis_bayar` varchar(20) NOT NULL DEFAULT 'OOP',"
            + "`ref_target` varchar(80) NOT NULL,"
            + "`id_payment_reconciliation` varchar(60) DEFAULT NULL,"
            + "`id_payment_notice` varchar(60) DEFAULT NULL,"
            + "`nominal` double DEFAULT 0,"
            + "`tgl_bayar` date DEFAULT NULL,"
            + "`status_bayar` varchar(30) DEFAULT 'paid',"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`jenis_bayar`,`ref_target`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1",
            "CREATE TABLE IF NOT EXISTS `satu_sehat_claim_communication` ("
            + "`id` int NOT NULL AUTO_INCREMENT,"
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`id_claim` varchar(60) DEFAULT NULL,"
            + "`id_comm_request` varchar(60) DEFAULT NULL,"
            + "`id_communication` varchar(60) DEFAULT NULL,"
            + "`arah` varchar(20) NOT NULL DEFAULT 'REQUEST',"
            + "`pesan` text,"
            + "`pengirim_org` varchar(50) DEFAULT NULL,"
            + "`penerima_org` varchar(50) DEFAULT NULL,"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`id`),"
            + "KEY `idx_ss_comm_rawat` (`no_rawat`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
        );
    }

    public static final class VisitContext {
        public String noRawat = "";
        public String noRm = "";
        public String nmPasien = "";
        public String nikPasien = "";
        public String ihsPasien = "";
        public String tglRegistrasi = "";
        public String jamReg = "";
        public String statusLanjut = "";
        public String kdPoli = "";
        public String nmPoli = "";
        public String kdDokter = "";
        public String nmDokter = "";
        public String ktpDokter = "";
        public String ihsDokter = "";
        public String kdPj = "";
        public String pngJawab = "";
        public String noPeserta = "";
        public String noSep = "";
        public String idEncounter = "";
        public String idLocation = "";
        public String idAccount = "";
        public String idInvoice = "";
        public String idCoverage = "";
        public String idCoverageEligReq = "";
        public String idCoverageEligResp = "";
        public String idClaim = "";
        public String idClaimResponse = "";
        public String idBillingStatus = "";
        public String idPaymentReconciliation = "";
        public String idPaymentNotice = "";
        public long totalBiaya = 0L;
    }

    public static VisitContext loadContext(Connection kon, SatuSehatCekNIK cek, String noRawat, boolean resolveIhsOnline) {
        ensureTables(kon);
        VisitContext ctx = new VisitContext();
        ctx.noRawat = nz(noRawat);
        String sql = "SELECT rp.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi, rp.jam_reg, rp.status_lanjut, "
                + "rp.kd_poli, IFNULL(pl.nm_poli,'') nm_poli, rp.kd_dokter, IFNULL(d.nm_dokter,'') nm_dokter, "
                + "IFNULL(pg.no_ktp,'') ktp_dokter, rp.kd_pj, IFNULL(pj.png_jawab,'') png_jawab, "
                + "p.nm_pasien, IFNULL(p.no_ktp,'') nik_pasien, IFNULL(p.no_peserta,'') no_peserta, "
                + "IFNULL(sse.id_encounter,'') id_encounter, "
                + "IFNULL(mlr.id_lokasi_satusehat,'') id_lokasi_ralan, "
                + "IFNULL(bs.no_sep,'') no_sep "
                + "FROM reg_periksa rp "
                + "INNER JOIN pasien p ON p.no_rkm_medis=rp.no_rkm_medis "
                + "LEFT JOIN poliklinik pl ON pl.kd_poli=rp.kd_poli "
                + "LEFT JOIN dokter d ON d.kd_dokter=rp.kd_dokter "
                + "LEFT JOIN pegawai pg ON pg.nik=rp.kd_dokter "
                + "LEFT JOIN penjab pj ON pj.kd_pj=rp.kd_pj "
                + "LEFT JOIN satu_sehat_encounter sse ON sse.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_mapping_lokasi_ralan mlr ON mlr.kd_poli=rp.kd_poli "
                + "LEFT JOIN bridging_sep bs ON bs.no_rawat=rp.no_rawat "
                + "WHERE rp.no_rawat=? LIMIT 1";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, ctx.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ctx.noRm = nz(rs.getString("no_rkm_medis"));
                    ctx.tglRegistrasi = nz(rs.getString("tgl_registrasi"));
                    ctx.jamReg = nz(rs.getString("jam_reg"));
                    ctx.statusLanjut = nz(rs.getString("status_lanjut"));
                    ctx.kdPoli = nz(rs.getString("kd_poli"));
                    ctx.nmPoli = nz(rs.getString("nm_poli"));
                    ctx.kdDokter = nz(rs.getString("kd_dokter"));
                    ctx.nmDokter = nz(rs.getString("nm_dokter"));
                    ctx.ktpDokter = nz(rs.getString("ktp_dokter"));
                    ctx.kdPj = nz(rs.getString("kd_pj"));
                    ctx.pngJawab = nz(rs.getString("png_jawab"));
                    ctx.nmPasien = nz(rs.getString("nm_pasien"));
                    ctx.nikPasien = nz(rs.getString("nik_pasien"));
                    ctx.noPeserta = nz(rs.getString("no_peserta"));
                    ctx.idEncounter = nz(rs.getString("id_encounter"));
                    ctx.idLocation = nz(rs.getString("id_lokasi_ralan"));
                    ctx.noSep = nz(rs.getString("no_sep"));
                }
            }
        } catch (Exception e) {
            System.out.println("Notif loadContext KlaimPembayaran : " + e);
        }

        if ("Ranap".equalsIgnoreCase(ctx.statusLanjut)) {
            String locRanap = querySingle(kon,
                "SELECT ml.id_lokasi_satusehat FROM kamar_inap ki "
                + "INNER JOIN satu_sehat_mapping_lokasi_ranap ml ON ml.kd_kamar=ki.kd_kamar "
                + "WHERE ki.no_rawat=? ORDER BY ki.tgl_masuk DESC, ki.jam_masuk DESC LIMIT 1", ctx.noRawat);
            if (!locRanap.isEmpty()) ctx.idLocation = locRanap;
        }

        ctx.idAccount = querySingle(kon, "SELECT id_account FROM satu_sehat_account WHERE no_rawat=? LIMIT 1", ctx.noRawat);
        if (ctx.idAccount.isEmpty()) {
            ctx.idAccount = querySingle(kon, "SELECT id_account FROM satu_sehat_jkn_sep WHERE no_rawat=? LIMIT 1", ctx.noRawat);
        }
        ctx.idInvoice = querySingle(kon, "SELECT id_invoice FROM satu_sehat_invoice WHERE no_rawat=? LIMIT 1", ctx.noRawat);
        ctx.idCoverage = querySingle(kon, "SELECT id_coverage FROM satu_sehat_coverage WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idCoverageEligReq = querySingle(kon, "SELECT id_cer_request FROM satu_sehat_coverage_eligibility WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idCoverageEligResp = querySingle(kon, "SELECT id_cer_response FROM satu_sehat_coverage_eligibility WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        if (ctx.idCoverageEligResp.isEmpty()) {
            ctx.idCoverageEligResp = querySingle(kon, "SELECT id_coverage_eligibility_response FROM satu_sehat_jkn_sep WHERE no_rawat=? LIMIT 1", ctx.noRawat);
        }
        ctx.idClaim = querySingle(kon, "SELECT id_claim FROM satu_sehat_claim_fhir WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idClaimResponse = querySingle(kon, "SELECT id_claim_response FROM satu_sehat_claim_fhir WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idBillingStatus = querySingle(kon, "SELECT id_billing_status FROM satu_sehat_claim_fhir WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idPaymentReconciliation = querySingle(kon, "SELECT id_payment_reconciliation FROM satu_sehat_payment WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.idPaymentNotice = querySingle(kon, "SELECT id_payment_notice FROM satu_sehat_payment WHERE no_rawat=? ORDER BY tgl_kirim DESC LIMIT 1", ctx.noRawat);
        ctx.totalBiaya = hitungTotalTagihan(kon, ctx.noRawat, ctx.statusLanjut);

        if (resolveIhsOnline && cek != null) {
            if (!ctx.nikPasien.isEmpty()) {
                try { ctx.ihsPasien = nz(cek.tampilIDPasien(ctx.nikPasien)); } catch (Exception ignored) {}
            }
            if (!ctx.ktpDokter.isEmpty()) {
                try { ctx.ihsDokter = nz(cek.tampilIDParktisi(ctx.ktpDokter)); } catch (Exception ignored) {}
            }
        }
        return ctx;
    }

    private static long hitungTotalTagihan(Connection kon, String noRawat, String statusLanjut) {
        long tot = 0L;
        try {
            String q = "Ranap".equalsIgnoreCase(statusLanjut)
                ? "SELECT IFNULL(SUM(totalbiaya),0) FROM billing WHERE no_rawat=?"
                : "SELECT IFNULL(SUM(totalbiaya),0) FROM billing WHERE no_rawat=?";
            try (PreparedStatement ps = kon.prepareStatement(q)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) tot = Math.round(rs.getDouble(1));
                }
            }
            if (tot <= 0) {
                try (PreparedStatement ps = kon.prepareStatement(
                        "SELECT IFNULL((SELECT SUM(biaya_rawat) FROM rawat_jl_dr WHERE no_rawat=?),0) + "
                        + "IFNULL((SELECT SUM(biaya_rawat) FROM rawat_jl_pr WHERE no_rawat=?),0) + "
                        + "IFNULL((SELECT SUM(biaya_rawat) FROM rawat_inap_dr WHERE no_rawat=?),0) + "
                        + "IFNULL((SELECT SUM(biaya_rawat) FROM rawat_inap_pr WHERE no_rawat=?),0)")) {
                    ps.setString(1, noRawat);
                    ps.setString(2, noRawat);
                    ps.setString(3, noRawat);
                    ps.setString(4, noRawat);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) tot = Math.round(rs.getDouble(1));
                    }
                }
            }
        } catch (Exception ignored) {}
        return tot;
    }

    private static String querySingle(Connection kon, String sql, String param) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? nz(rs.getString(1)) : "";
            }
        } catch (Exception e) {
            return "";
        }
    }

    // =========================================================================
    // 1. COVERAGE (GET / POST / PUT)
    // =========================================================================

    public static FhirResponse cariCoverage(ApiSatuSehat api, String noRawat, String ihsPasien,
            String orgAsuransi, String noPeserta) {
        String org = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        String path = "/Coverage?patient=" + nz(ihsPasien)
                + "&identifier=https://sys-ids.kemkes.go.id/insurance-subscriber/" + org + "|" + nz(noPeserta);
        return SatuSehatFhirClient.send(api, noRawat, "Coverage", "GET Coverage", HttpMethod.GET, path, null);
    }

    public static FhirResponse kirimCoverage(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String jenisPayor, String orgAsuransi, String noPeserta, String planCode, String planName,
            String kelasValue, String kelasName, String existingCoverageId) {
        ensureTables(kon);
        String org = nz(orgAsuransi).isEmpty()
                ? ("BPJS-K".equalsIgnoreCase(jenisPayor) ? ORG_BPJS_DEFAULT : orgId())
                : nz(orgAsuransi);
        boolean isBpjs = "BPJS-K".equalsIgnoreCase(jenisPayor);
        String typeCode = isBpjs ? "PUBLICPOL" : "SOCIAL";
        String typeDisplay = isBpjs ? "public healthcare" : "social service program";

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"Coverage\",");
        if (!nz(existingCoverageId).isEmpty()) {
            sb.append("\"id\":\"").append(esc(existingCoverageId)).append("\",");
        }
        sb.append("\"identifier\":[{\"system\":\"https://sys-ids.kemkes.go.id/insurance-subscriber/")
          .append(esc(org)).append("\",\"value\":\"").append(esc(noPeserta)).append("\"}],");
        sb.append("\"status\":\"active\",");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\":\"")
          .append(typeCode).append("\",\"display\":\"").append(typeDisplay).append("\"}]},");
        if (!isBpjs) {
            sb.append("\"policyHolder\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
            sb.append("\"subscriber\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        }
        sb.append("\"subscriberId\":\"").append(esc(noPeserta)).append("\",");
        sb.append("\"beneficiary\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        sb.append("\"payor\":[{\"reference\":\"Organization/").append(esc(org)).append("\"}]");

        if (isBpjs) {
            String grpVal = nz(planCode).isEmpty() ? "ppu-pegawai-swasta" : nz(planCode);
            String grpName = nz(planName).isEmpty() ? "Peserta JKN" : nz(planName);
            String clsVal = nz(kelasValue).isEmpty() ? "1" : nz(kelasValue);
            String clsName = nz(kelasName).isEmpty() ? ("Kelas " + clsVal) : nz(kelasName);
            sb.append(",\"class\":[")
              .append("{\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/coverage-class\",\"code\":\"group\",\"display\":\"Group\"}]},\"value\":\"").append(esc(grpVal)).append("\",\"name\":\"").append(esc(grpName)).append("\"},")
              .append("{\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/coverage-class\",\"code\":\"class\",\"display\":\"Class\"}]},\"value\":\"").append(esc(clsVal)).append("\",\"name\":\"").append(esc(clsName)).append("\"}")
              .append("]");
            if (!orgId().isEmpty()) {
                sb.append(",\"extension\":[{\"url\":\"http://fhir.kemkes.go.id/r4/structureDefinition/primaryCareProvider\",\"valueReference\":{\"reference\":\"Organization/")
                  .append(esc(orgId())).append("\"}}]");
            }
        } else if (!nz(planCode).isEmpty() || !nz(planName).isEmpty()) {
            String pVal = nz(planCode).isEmpty() ? "PLAN-01" : nz(planCode);
            String pName = nz(planName).isEmpty() ? "Manfaat Rawat Jalan/Inap" : nz(planName);
            sb.append(",\"class\":[{\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/coverage-class\",\"code\":\"plan\",\"display\":\"Plan\"}]},\"value\":\"")
              .append(esc(pVal)).append("\",\"name\":\"").append(esc(pName)).append("\"}]");
        }
        sb.append("}");

        boolean isUpdate = !nz(existingCoverageId).isEmpty();
        HttpMethod method = isUpdate ? HttpMethod.PUT : HttpMethod.POST;
        String path = isUpdate ? ("/Coverage/" + nz(existingCoverageId)) : "/Coverage";
        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "Coverage",
                isUpdate ? "PUT Coverage" : "POST Coverage", method, path, sb.toString());
        if (res.ok) {
            String covId = !res.id.isEmpty() ? res.id : nz(existingCoverageId);
            saveSql(kon,
                "INSERT INTO satu_sehat_coverage (no_rawat,no_peserta,org_asuransi,jenis_payor,id_coverage,status,plan_code,plan_name,tgl_kirim) "
                + "VALUES (?,?,?,?,?,'active',?,?,NOW()) ON DUPLICATE KEY UPDATE "
                + "jenis_payor=VALUES(jenis_payor),id_coverage=VALUES(id_coverage),plan_code=VALUES(plan_code),plan_name=VALUES(plan_name),tgl_kirim=NOW()",
                ctx.noRawat, nz(noPeserta), org, nz(jenisPayor), covId, nz(planCode), nz(planName));
        }
        return res;
    }

    // =========================================================================
    // 2. COVERAGE ELIGIBILITY REQUEST (GET / GET $everything / POST)
    // =========================================================================

    public static FhirResponse cariCoverageEligibilityRequest(ApiSatuSehat api, String noRawat,
            String orgAsuransi, String noEligibilitas, String ihsPasien) {
        String path = "/CoverageEligibilityRequest?identifier=https://sys-ids.kemkes.go.id/insurance-number/"
                + nz(orgAsuransi) + "|" + nz(noEligibilitas) + "&patient=" + nz(ihsPasien);
        return SatuSehatFhirClient.send(api, noRawat, "CoverageEligibilityRequest",
                "GET CER", HttpMethod.GET, path, null);
    }

    public static FhirResponse getCoverageEligibilityEverything(ApiSatuSehat api, String noRawat, String cerId) {
        return SatuSehatFhirClient.send(api, noRawat, "CoverageEligibilityRequest",
                "GET CER $everything", HttpMethod.GET, "/CoverageEligibilityRequest/" + nz(cerId) + "/$everything", null);
    }

    public static FhirResponse kirimCoverageEligibilityRequest(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String orgAsuransi, String noEligibilitas, String idCoverage, String informasiTambahan) {
        ensureTables(kon);
        String orgFaskes = orgId();
        String orgAsur = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        String tglServiced = ctx.tglRegistrasi.isEmpty() ? todayDate() : ctx.tglRegistrasi;
        String createdUtc = toUtcIso(ctx.tglRegistrasi + " " + ctx.jamReg);
        String encounterClassCode = "Ranap".equalsIgnoreCase(ctx.statusLanjut) ? "IMP" : "AMB";
        String encounterClassDisplay = "Ranap".equalsIgnoreCase(ctx.statusLanjut) ? "inpatient encounter" : "ambulatory";

        List<String> supportRefs = collectClinicalSupportingRefs(kon, ctx.noRawat);
        StringBuilder supArr = new StringBuilder();
        int seq = 0;
        for (String ref : supportRefs) {
            seq++;
            if (seq > 1) supArr.append(",");
            supArr.append("{\"sequence\":").append(seq).append(",\"information\":{\"reference\":\"").append(esc(ref)).append("\"}}");
        }
        seq++;
        if (seq > 1) supArr.append(",");
        supArr.append("{\"sequence\":").append(seq).append(",\"information\":{\"reference\":\"#QRID-00001\",\"display\":\"Questionnaire Response SEP\"}}");

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"CoverageEligibilityRequest\",");
        sb.append("\"identifier\":[{\"system\":\"https://sys-ids.kemkes.go.id/insurance-number/")
          .append(esc(orgAsur)).append("\",\"value\":\"").append(esc(noEligibilitas)).append("\"}],");
        sb.append("\"status\":\"active\",");
        sb.append("\"priority\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/processpriority\",\"code\":\"normal\"}]},");
        sb.append("\"purpose\":[\"validation\"],");
        sb.append("\"patient\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        sb.append("\"servicedDate\":\"").append(esc(tglServiced)).append("\",");
        sb.append("\"created\":\"").append(createdUtc).append("\",");
        if (!ctx.ihsDokter.isEmpty()) {
            sb.append("\"enterer\":{\"reference\":\"Practitioner/").append(esc(ctx.ihsDokter)).append("\"},");
        }
        if (!orgFaskes.isEmpty()) {
            sb.append("\"provider\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        }
        sb.append("\"insurer\":{\"reference\":\"Organization/").append(esc(orgAsur)).append("\"},");
        if (!ctx.idLocation.isEmpty()) {
            sb.append("\"facility\":{\"reference\":\"Location/").append(esc(ctx.idLocation)).append("\"},");
        }
        if (!nz(idCoverage).isEmpty()) {
            sb.append("\"insurance\":[{\"focal\":true,\"coverage\":{\"reference\":\"Coverage/").append(esc(idCoverage)).append("\"}}],");
        }
        sb.append("\"supportingInfo\":[").append(supArr).append("],");
        sb.append("\"contained\":[{");
        sb.append("\"resourceType\":\"QuestionnaireResponse\",\"id\":\"QRID-00001\",");
        sb.append("\"questionnaire\":\"https://fhir.kemkes.go.id/Questionnaire/Q0018\",");
        sb.append("\"status\":\"completed\",");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\",\"display\":\"").append(esc(ctx.nmPasien)).append("\"},");
        sb.append("\"authored\":\"").append(createdUtc).append("\",");
        if (!ctx.ihsDokter.isEmpty()) {
            sb.append("\"author\":{\"reference\":\"Practitioner/").append(esc(ctx.ihsDokter)).append("\"},");
        }
        sb.append("\"source\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        if (!ctx.idEncounter.isEmpty()) {
            sb.append("\"encounter\":{\"reference\":\"Encounter/").append(esc(ctx.idEncounter)).append("\"},");
        }
        sb.append("\"item\":[");
        sb.append("{\"linkId\":\"1\",\"text\":\"Jenis Pelayanan\",\"answer\":[{\"valueCoding\":{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\":\"")
          .append(encounterClassCode).append("\",\"display\":\"").append(encounterClassDisplay).append("\"}}]}");
        if (!ctx.ihsDokter.isEmpty()) {
            sb.append(",{\"linkId\":\"2\",\"text\":\"ID Dokter\",\"answer\":[{\"valueReference\":{\"reference\":\"Practitioner/").append(esc(ctx.ihsDokter)).append("\"}}]}");
        }
        sb.append(",{\"linkId\":\"7\",\"text\":\"Informasi Lainnya\",\"answer\":[{\"valueString\":\"")
          .append(esc(nz(informasiTambahan).isEmpty() ? ("Permintaan eligibilitas peserta " + ctx.nmPoli) : informasiTambahan))
          .append("\"}]}");
        sb.append("]}]");
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "CoverageEligibilityRequest",
                "POST CER", HttpMethod.POST, "/CoverageEligibilityRequest", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_coverage_eligibility (no_rawat,no_eligibilitas,org_asuransi,id_coverage,id_cer_request,status,tgl_kirim) "
                + "VALUES (?,?,?,?,?,'active',NOW()) ON DUPLICATE KEY UPDATE "
                + "id_coverage=VALUES(id_coverage),id_cer_request=VALUES(id_cer_request),tgl_kirim=NOW()",
                ctx.noRawat, nz(noEligibilitas), orgAsur, nz(idCoverage), res.id);
        }
        return res;
    }

    private static List<String> collectClinicalSupportingRefs(Connection kon, String noRawat) {
        List<String> refs = new ArrayList<>();
        addRefsFromTable(kon, refs, "SELECT id_condition FROM satu_sehat_condition WHERE no_rawat=? AND IFNULL(id_condition,'')<>'' LIMIT 3", "Condition", noRawat);
        addRefsFromTable(kon, refs, "SELECT id_observation FROM satu_sehat_observation WHERE no_rawat=? AND IFNULL(id_observation,'')<>'' LIMIT 3", "Observation", noRawat);
        addRefsFromTable(kon, refs, "SELECT id_careplan FROM satu_sehat_careplan WHERE no_rawat=? AND IFNULL(id_careplan,'')<>'' LIMIT 2", "CarePlan", noRawat);
        return refs;
    }

    private static void addRefsFromTable(Connection kon, List<String> target, String sql, String prefix, String noRawat) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = nz(rs.getString(1));
                    if (!id.isEmpty()) target.add(prefix + "/" + id);
                }
            }
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // 3. CHARGE ITEM RESPONSE & BILLING STATUS
    // =========================================================================

    public static FhirResponse kirimChargeItemResponse(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String orgAsuransi, String noIdentitas, String idChargeItem, String idCoverage,
            String statusCode, String statusDisplay, long unitPriceOverride, double factorOverride,
            long totalDijamin, long excess, String overrideReason) {
        ensureTables(kon);
        String orgAsur = nz(orgAsuransi).isEmpty() ? orgId() : nz(orgAsuransi);
        String stCode = nz(statusCode).isEmpty() ? "CIR000001" : nz(statusCode);
        String stDisp = nz(statusDisplay).isEmpty() ? "Dijamin" : nz(statusDisplay);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"ChargeItemResponse\",");
        sb.append("\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/chargeItemResponse/")
          .append(esc(orgAsur)).append("\",\"value\":\"").append(esc(nz(noIdentitas).isEmpty() ? idChargeItem : noIdentitas)).append("\"}],");
        sb.append("\"status\":{\"coding\":[{\"code\":\"").append(esc(stCode)).append("\",\"display\":\"").append(esc(stDisp))
          .append("\",\"system\":\"http://terminology.kemkes.go.id/CodeSystem/chargeItemResponse-status\"}]},");
        sb.append("\"chargeItem\":{\"reference\":\"ChargeItem/").append(esc(idChargeItem)).append("\"},");
        if (!nz(idCoverage).isEmpty()) {
            sb.append("\"coverage\":{\"reference\":\"Coverage/").append(esc(idCoverage)).append("\"},");
        }
        sb.append("\"subject\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        if (!ctx.idEncounter.isEmpty()) {
            sb.append("\"encounter\":{\"reference\":\"Encounter/").append(esc(ctx.idEncounter)).append("\"},");
        }
        sb.append("\"quantity\":{\"value\":1},");
        if (unitPriceOverride > 0) {
            sb.append("\"unitPriceOverride\":{\"amount\":{\"value\":").append(unitPriceOverride).append(",\"currency\":\"IDR\"}},");
        }
        if (factorOverride > 0) {
            sb.append("\"factorOverride\":").append(factorOverride).append(",");
        }
        if (!nz(overrideReason).isEmpty()) {
            sb.append("\"overrideReason\":{\"text\":\"").append(esc(overrideReason)).append("\"},");
        }
        sb.append("\"total\":{\"amount\":{\"value\":").append(totalDijamin).append(",\"currency\":\"IDR\"}}");
        if (excess > 0) {
            sb.append(",\"excess\":{\"amount\":{\"value\":").append(excess).append(",\"currency\":\"IDR\"}}");
        }
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "ChargeItemResponse",
                "POST ChargeItemResponse", HttpMethod.POST, "/ChargeItemResponse", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_chargeitem_response "
                + "(no_rawat,id_chargeitem,id_chargeitem_response,status_code,status_display,unit_price_override,factor_override,total_dijamin,excess,override_reason,tgl_kirim) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,NOW()) ON DUPLICATE KEY UPDATE "
                + "id_chargeitem_response=VALUES(id_chargeitem_response),status_code=VALUES(status_code),status_display=VALUES(status_display),"
                + "unit_price_override=VALUES(unit_price_override),factor_override=VALUES(factor_override),total_dijamin=VALUES(total_dijamin),"
                + "excess=VALUES(excess),override_reason=VALUES(override_reason),tgl_kirim=NOW()",
                ctx.noRawat, idChargeItem, res.id, stCode, stDisp,
                String.valueOf(unitPriceOverride), String.valueOf(factorOverride),
                String.valueOf(totalDijamin), String.valueOf(excess), nz(overrideReason));
        }
        return res;
    }

    public static FhirResponse kirimBillingStatus(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String orgAsuransi, String noBilling, String idCoverageEligReq) {
        ensureTables(kon);
        String orgAsur = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        String orgFaskes = orgId();

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"BillingStatus\",");
        sb.append("\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/billingstatus/")
          .append(esc(orgAsur)).append("\",\"value\":\"").append(esc(noBilling)).append("\"}],");
        sb.append("\"status\":\"final\",");
        sb.append("\"insurer\":{\"reference\":\"Organization/").append(esc(orgAsur)).append("\"},");
        sb.append("\"recipient\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"}");
        if (!nz(idCoverageEligReq).isEmpty()) {
            sb.append(",\"request\":{\"reference\":\"CoverageEligibilityRequest/").append(esc(idCoverageEligReq)).append("\"}");
        }
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "BillingStatus",
                "POST BillingStatus", HttpMethod.POST, "/BillingStatus", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "UPDATE satu_sehat_claim_fhir SET id_billing_status=? WHERE no_rawat=?",
                res.id, ctx.noRawat);
        }
        return res;
    }

    // =========================================================================
    // 4. CLAIM & CLAIM RESPONSE (POST / GET / $everything)
    // =========================================================================

    public static FhirResponse cariClaim(ApiSatuSehat api, String noRawat, String orgAsuransi, String noKlaim) {
        String org = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        String path = "/Claim/?identifier=http://sys-ids.kemkes.go.id/claim-number/" + org + "|" + nz(noKlaim);
        return SatuSehatFhirClient.send(api, noRawat, "Claim", "GET Claim", HttpMethod.GET, path, null);
    }

    public static FhirResponse getClaimEverything(ApiSatuSehat api, String noRawat, String idClaim) {
        return SatuSehatFhirClient.send(api, noRawat, "Claim", "GET Claim $everything",
                HttpMethod.GET, "/Claim/" + nz(idClaim) + "/$everything", null);
    }

    public static FhirResponse kirimClaim(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String jenisKlaim, String orgAsuransi, String noKlaim, String noBatch,
            String idCoverage, String idInvoice, long totalKlaim) {
        ensureTables(kon);
        boolean isBpjs = "BPJS-K".equalsIgnoreCase(jenisKlaim);
        String orgFaskes = orgId();
        String orgAsur = nz(orgAsuransi).isEmpty() ? (isBpjs ? ORG_BPJS_DEFAULT : orgFaskes) : nz(orgAsuransi);
        String startUtc = toUtcIso(ctx.tglRegistrasi + " " + ctx.jamReg);
        String endUtc = nowIsoUtc();
        long totalVal = totalKlaim > 0 ? totalKlaim : Math.max(0L, ctx.totalBiaya);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"Claim\",");
        sb.append("\"identifier\":[");
        if (isBpjs && !nz(noBatch).isEmpty()) {
            sb.append("{\"system\":\"http://sys-ids.kemkes.go.id/claim-batch-number/").append(esc(orgAsur))
              .append("\",\"value\":\"").append(esc(noBatch)).append("\"},");
        }
        sb.append("{\"system\":\"http://sys-ids.kemkes.go.id/claim-number/").append(esc(orgAsur))
          .append("\",\"value\":\"").append(esc(noKlaim)).append("\"}],");
        sb.append("\"status\":\"active\",");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/claim-type\",\"code\":\"institutional\",\"display\":\"Institutional\"}]},");
        sb.append("\"use\":\"claim\",");
        sb.append("\"patient\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        sb.append("\"billablePeriod\":{\"start\":\"").append(startUtc).append("\",\"end\":\"").append(endUtc).append("\"},");
        sb.append("\"created\":\"").append(endUtc).append("\",");
        if (!ctx.ihsDokter.isEmpty()) {
            sb.append("\"enterer\":{");
            if (!ctx.ktpDokter.isEmpty()) {
                sb.append("\"identifier\":{\"system\":\"https://fhir.kemkes.go.id/id/nik\",\"value\":\"").append(esc(ctx.ktpDokter)).append("\"},");
            }
            sb.append("\"reference\":\"Practitioner/").append(esc(ctx.ihsDokter)).append("\"},");
        }
        sb.append("\"insurer\":{\"reference\":\"Organization/").append(esc(orgAsur)).append("\"},");
        sb.append("\"provider\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"priority\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/processpriority\",\"code\":\"normal\",\"display\":\"Normal\"}]},");
        sb.append("\"payee\":{\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/payeetype\",\"code\":\"provider\",\"display\":\"Provider\"}]},\"party\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"}},");
        if (!ctx.idLocation.isEmpty()) {
            sb.append("\"facility\":{\"reference\":\"Location/").append(esc(ctx.idLocation)).append("\"},");
        }

        // supportingInfo: Invoice & Encounter
        StringBuilder sup = new StringBuilder();
        int seq = 0;
        if (!nz(idInvoice).isEmpty()) {
            seq++;
            sup.append("{\"sequence\":").append(seq)
               .append(",\"category\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/claiminformationcategory\",\"code\":\"invoice\",\"display\":\"Invoice\"}]}")
               .append(",\"valueReference\":{\"reference\":\"Invoice/").append(esc(idInvoice)).append("\"}}");
        }
        if (!ctx.idEncounter.isEmpty()) {
            seq++;
            if (seq > 1) sup.append(",");
            sup.append("{\"sequence\":").append(seq)
               .append(",\"category\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/claiminformationcategory\",\"code\":\"encounter\",\"display\":\"Encounter\"}]}")
               .append(",\"valueReference\":{\"reference\":\"Encounter/").append(esc(ctx.idEncounter)).append("\"}}");
        }
        if (sup.length() > 0) {
            sb.append("\"supportingInfo\":[").append(sup).append("],");
        }

        String diagJson = buildDiagnosisArray(kon, ctx.noRawat);
        if (!diagJson.isEmpty()) {
            sb.append("\"diagnosis\":[").append(diagJson).append("],");
        }
        String procJson = buildProcedureArray(kon, ctx.noRawat);
        if (!procJson.isEmpty()) {
            sb.append("\"procedure\":[").append(procJson).append("],");
        }

        sb.append("\"insurance\":[{\"sequence\":1,\"focal\":true,");
        if (!nz(idCoverage).isEmpty()) {
            sb.append("\"coverage\":{\"reference\":\"Coverage/").append(esc(idCoverage)).append("\"},");
        }
        sb.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/claim-number/").append(esc(orgAsur))
          .append("\",\"value\":\"").append(esc(noKlaim)).append("\"}}],");
        sb.append("\"total\":{\"value\":").append(totalVal).append(",\"currency\":\"IDR\"}");
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "Claim",
                "POST Claim (" + jenisKlaim + ")", HttpMethod.POST, "/Claim", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_claim_fhir (no_rawat,no_klaim,org_asuransi,jenis_klaim,id_claim,status,total_klaim,tgl_kirim) "
                + "VALUES (?,?,?,?,?,'active',?,NOW()) ON DUPLICATE KEY UPDATE "
                + "jenis_klaim=VALUES(jenis_klaim),id_claim=VALUES(id_claim),total_klaim=VALUES(total_klaim),tgl_kirim=NOW()",
                ctx.noRawat, nz(noKlaim), orgAsur, nz(jenisKlaim), res.id, String.valueOf(totalVal));
        }
        return res;
    }

    private static String buildDiagnosisArray(Connection kon, String noRawat) {
        StringBuilder sb = new StringBuilder();
        try (PreparedStatement ps = kon.prepareStatement(
                "SELECT dp.kd_penyakit, p.nm_penyakit FROM diagnosa_pasien dp "
                + "INNER JOIN penyakit p ON p.kd_penyakit=dp.kd_penyakit "
                + "WHERE dp.no_rawat=? ORDER BY dp.prioritas ASC")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                int seq = 0;
                while (rs.next()) {
                    seq++;
                    if (seq > 1) sb.append(",");
                    sb.append("{\"sequence\":").append(seq)
                      .append(",\"diagnosisCodeableConcept\":{\"coding\":[{\"system\":\"http://hl7.org/fhir/sid/icd-10\",\"code\":\"")
                      .append(esc(rs.getString("kd_penyakit"))).append("\",\"display\":\"")
                      .append(esc(rs.getString("nm_penyakit"))).append("\"}]}")
                      .append(",\"type\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/ex-diagnosistype\",\"code\":\"discharge\",\"display\":\"Discharge Diagnosis\"}]}]}");
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private static String buildProcedureArray(Connection kon, String noRawat) {
        StringBuilder sb = new StringBuilder();
        try (PreparedStatement ps = kon.prepareStatement(
                "SELECT pp.kode, ic.deskripsi_panjang FROM prosedur_pasien pp "
                + "INNER JOIN icd9 ic ON ic.kode=pp.kode "
                + "WHERE pp.no_rawat=? ORDER BY pp.prioritas ASC")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                int seq = 0;
                while (rs.next()) {
                    seq++;
                    if (seq > 1) sb.append(",");
                    sb.append("{\"sequence\":").append(seq)
                      .append(",\"procedureCodeableConcept\":{\"coding\":[{\"system\":\"http://hl7.org/fhir/sid/icd-9-cm\",\"code\":\"")
                      .append(esc(rs.getString("kode"))).append("\",\"display\":\"")
                      .append(esc(rs.getString("deskripsi_panjang"))).append("\"}]}}");
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    public static FhirResponse cariClaimResponseByRequest(ApiSatuSehat api, String noRawat, String idClaim) {
        return SatuSehatFhirClient.send(api, noRawat, "ClaimResponse", "GET ClaimResponse",
                HttpMethod.GET, "/ClaimResponse/?request=" + nz(idClaim), null);
    }

    public static FhirResponse cariClaimResponseByIdentifier(ApiSatuSehat api, String noRawat, String orgAsuransi, String noKlaim) {
        String org = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        return SatuSehatFhirClient.send(api, noRawat, "ClaimResponse", "GET ClaimResponse",
                HttpMethod.GET, "/ClaimResponse/?identifier=http://sys-ids.kemkes.go.id/claim-number/" + org + "|" + nz(noKlaim), null);
    }

    public static FhirResponse kirimClaimResponse(Connection kon, ApiSatuSehat api, VisitContext ctx,
            String modeRespon, String orgAsuransi, String noKlaim, String noBatch, String idClaim,
            long submittedAmount, long benefitAmount, long copayAmount, String catatan) {
        ensureTables(kon);
        String orgFaskes = orgId();
        String orgAsur = nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi);
        String nowUtc = nowIsoUtc();
        String tglPay = todayDate();
        boolean isPurifikasi = "BPJS_PURIFIKASI".equalsIgnoreCase(modeRespon);
        boolean isVerifikasi = "BPJS_VERIFIKASI".equalsIgnoreCase(modeRespon);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"ClaimResponse\",");
        sb.append("\"status\":\"active\",");
        sb.append("\"identifier\":[");
        if ((isPurifikasi || isVerifikasi) && !nz(noBatch).isEmpty()) {
            sb.append("{\"system\":\"http://sys-ids.kemkes.go.id/claim-batch-number/").append(esc(orgAsur))
              .append("\",\"value\":\"").append(esc(noBatch)).append("\"},");
        }
        sb.append("{\"system\":\"http://sys-ids.kemkes.go.id/claim-number/").append(esc(orgAsur))
          .append("\",\"value\":\"").append(esc(noKlaim)).append("\"}],");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/claim-type\",\"code\":\"institutional\",\"display\":\"Institutional\"}]},");
        if (isPurifikasi) {
            sb.append("\"subType\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"purifikasi\",\"display\":\"Purifikasi\"}]},");
        } else if (isVerifikasi) {
            sb.append("\"subType\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"verifikasi\",\"display\":\"Verifikasi\"}]},");
        }
        sb.append("\"use\":\"claim\",");
        sb.append("\"patient\":{\"reference\":\"Patient/").append(esc(ctx.ihsPasien)).append("\"},");
        sb.append("\"created\":\"").append(nowUtc).append("\",");
        sb.append("\"insurer\":{\"reference\":\"Organization/").append(esc(orgAsur)).append("\"},");
        sb.append("\"requestor\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"request\":{\"reference\":\"Claim/").append(esc(idClaim)).append("\"},");
        sb.append("\"outcome\":\"complete\",");
        if (!nz(catatan).isEmpty()) {
            sb.append("\"disposition\":\"").append(esc(catatan)).append("\",");
        }
        sb.append("\"payeeType\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/payeetype\",\"code\":\"provider\",\"display\":\"Provider\"}]},");
        if (isPurifikasi) {
            sb.append("\"adjudication\":[{\"category\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"TK000046\",\"display\":\"Status Purifikasi\"}]},")
              .append("\"reason\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"TK000047\",\"display\":\"Lolos Purifikasi\"}]}}]");
        } else {
            sb.append("\"adjudication\":[{\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"309010003\",\"display\":\"Report payment claim status\"}]},")
              .append("\"reason\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/claimresponse-adjudication\",\"code\":\"CRA000001\",\"display\":\"Layak\"}],\"text\":\"")
              .append(esc(nz(catatan).isEmpty() ? "Pengajuan klaim layak" : catatan)).append("\"},")
              .append("\"amount\":{\"value\":").append(submittedAmount).append(",\"currency\":\"IDR\"},\"value\":1}],");
            sb.append("\"item\":[{\"itemSequence\":1,\"adjudication\":[")
              .append("{\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/adjudication\",\"code\":\"eligible\",\"display\":\"Eligible Amount\"}]},\"amount\":{\"value\":").append(benefitAmount).append(",\"currency\":\"IDR\"}},")
              .append("{\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/adjudication\",\"code\":\"copay\",\"display\":\"CoPay\"}]},\"amount\":{\"value\":").append(copayAmount).append(",\"currency\":\"IDR\"}}")
              .append("]}],");
            sb.append("\"total\":[")
              .append("{\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/adjudication\",\"code\":\"submitted\",\"display\":\"Submitted Amount\"}]},\"amount\":{\"value\":").append(submittedAmount).append(",\"currency\":\"IDR\"}},")
              .append("{\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/adjudication\",\"code\":\"benefit\",\"display\":\"Benefit Amount\"}]},\"amount\":{\"value\":").append(benefitAmount).append(",\"currency\":\"IDR\"}}")
              .append("],");
            sb.append("\"payment\":{\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/ex-paymenttype\",\"code\":\"complete\",\"display\":\"Complete\"}]},\"date\":\"")
              .append(tglPay).append("\",\"amount\":{\"value\":").append(benefitAmount).append(",\"currency\":\"IDR\"}}");
        }
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "ClaimResponse",
                "POST ClaimResponse", HttpMethod.POST, "/ClaimResponse", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "UPDATE satu_sehat_claim_fhir SET id_claim_response=?, total_disetujui=? WHERE no_rawat=? AND id_claim=?",
                res.id, String.valueOf(benefitAmount), ctx.noRawat, idClaim);
        }
        return res;
    }

    // =========================================================================
    // 5. PAYMENT RECONCILIATION & PAYMENT NOTICE (ASURANSI & OUT-OF-POCKET)
    // =========================================================================

    public static FhirResponse cariPaymentReconciliation(ApiSatuSehat api, String noRawat, String idClaim) {
        return SatuSehatFhirClient.send(api, noRawat, "PaymentReconciliation", "GET PaymentReconciliation",
                HttpMethod.GET, "/PaymentReconciliation?detail-request=" + nz(idClaim), null);
    }

    public static FhirResponse kirimPaymentReconciliation(Connection kon, ApiSatuSehat api, VisitContext ctx,
            boolean isOutOfPocket, String orgAsuransi, String idClaim, String idClaimResponse,
            String idInvoice, long paymentAmount, String tglBayar, String catatan) {
        ensureTables(kon);
        String orgFaskes = orgId();
        String orgIssuer = isOutOfPocket ? orgFaskes : (nz(orgAsuransi).isEmpty() ? ORG_BPJS_DEFAULT : nz(orgAsuransi));
        String startUtc = toUtcIso(ctx.tglRegistrasi + " " + ctx.jamReg);
        String endUtc = nowIsoUtc();
        String payDate = nz(tglBayar).isEmpty() ? todayDate() : nz(tglBayar);
        String disp = nz(catatan).isEmpty() ? "Pembayaran telah berhasil diproses" : nz(catatan);
        String refTarget = isOutOfPocket ? ("Invoice/" + nz(idInvoice)) : ("Claim/" + nz(idClaim));

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"PaymentReconciliation\",");
        sb.append("\"status\":\"active\",");
        sb.append("\"period\":{\"start\":\"").append(startUtc).append("\",\"end\":\"").append(endUtc).append("\"},");
        sb.append("\"created\":\"").append(endUtc).append("\",");
        sb.append("\"paymentIssuer\":{\"reference\":\"Organization/").append(esc(orgIssuer)).append("\"},");
        if (!isOutOfPocket) {
            sb.append("\"requestor\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        }
        sb.append("\"outcome\":\"complete\",");
        sb.append("\"disposition\":\"").append(esc(disp)).append("\",");
        sb.append("\"paymentDate\":\"").append(esc(payDate)).append("\",");
        sb.append("\"paymentAmount\":{\"value\":").append(paymentAmount).append(",\"currency\":\"IDR\"},");
        sb.append("\"detail\":[{");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/payment-type\",\"code\":\"payment\",\"display\":\"Payment\"}]},");
        sb.append("\"request\":{\"reference\":\"").append(esc(refTarget)).append("\"}");
        if (!isOutOfPocket && !nz(idClaimResponse).isEmpty()) {
            sb.append(",\"response\":{\"reference\":\"ClaimResponse/").append(esc(idClaimResponse)).append("\"}");
        }
        sb.append("}],");
        sb.append("\"processNote\":[{\"type\":\"display\",\"text\":\"").append(esc(disp)).append("\"}]");
        sb.append("}");

        String jenis = isOutOfPocket ? "OOP" : "ASURANSI";
        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "PaymentReconciliation",
                "POST PaymentReconcil (" + jenis + ")", HttpMethod.POST, "/PaymentReconciliation", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_payment (no_rawat,jenis_bayar,ref_target,id_payment_reconciliation,nominal,tgl_bayar,status_bayar,tgl_kirim) "
                + "VALUES (?,?,?,?,?,?,'active',NOW()) ON DUPLICATE KEY UPDATE "
                + "id_payment_reconciliation=VALUES(id_payment_reconciliation),nominal=VALUES(nominal),tgl_bayar=VALUES(tgl_bayar),tgl_kirim=NOW()",
                ctx.noRawat, jenis, refTarget, res.id, String.valueOf(paymentAmount), payDate);
        }
        return res;
    }

    public static FhirResponse cariPaymentNotice(ApiSatuSehat api, String noRawat, String idClaim) {
        return SatuSehatFhirClient.send(api, noRawat, "PaymentNotice", "GET PaymentNotice",
                HttpMethod.GET, "/PaymentNotice?request=" + nz(idClaim), null);
    }

    public static FhirResponse kirimPaymentNotice(Connection kon, ApiSatuSehat api, VisitContext ctx,
            boolean isOutOfPocket, String idClaim, String idClaimResponse, String idInvoice,
            String idPaymentReconciliation, long amount, String tglBayar) {
        ensureTables(kon);
        String orgFaskes = orgId();
        String nowUtc = nowIsoUtc();
        String payDate = nz(tglBayar).isEmpty() ? todayDate() : nz(tglBayar);
        String refTarget = isOutOfPocket ? ("Invoice/" + nz(idInvoice)) : ("Claim/" + nz(idClaim));

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"PaymentNotice\",");
        sb.append("\"status\":\"active\",");
        sb.append("\"request\":{\"reference\":\"").append(esc(refTarget)).append("\"},");
        if (!isOutOfPocket && !nz(idClaimResponse).isEmpty()) {
            sb.append("\"response\":{\"reference\":\"ClaimResponse/").append(esc(idClaimResponse)).append("\"},");
        }
        sb.append("\"created\":\"").append(nowUtc).append("\",");
        sb.append("\"paymentDate\":\"").append(esc(payDate)).append("\",");
        sb.append("\"provider\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"payee\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"recipient\":{\"reference\":\"Organization/").append(esc(orgFaskes)).append("\"},");
        sb.append("\"amount\":{\"value\":").append(amount).append(",\"currency\":\"IDR\"},");
        sb.append("\"payment\":{\"reference\":\"PaymentReconciliation/").append(esc(idPaymentReconciliation)).append("\"},");
        sb.append("\"paymentStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/payment-status\",\"code\":\"paid\",\"display\":\"Paid\"}]}");
        sb.append("}");

        String jenis = isOutOfPocket ? "OOP" : "ASURANSI";
        FhirResponse res = SatuSehatFhirClient.send(api, ctx.noRawat, "PaymentNotice",
                "POST PaymentNotice (" + jenis + ")", HttpMethod.POST, "/PaymentNotice", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_payment (no_rawat,jenis_bayar,ref_target,id_payment_reconciliation,id_payment_notice,nominal,tgl_bayar,status_bayar,tgl_kirim) "
                + "VALUES (?,?,?,?,?,?,?,'paid',NOW()) ON DUPLICATE KEY UPDATE "
                + "id_payment_notice=VALUES(id_payment_notice),nominal=VALUES(nominal),tgl_bayar=VALUES(tgl_bayar),status_bayar='paid',tgl_kirim=NOW()",
                ctx.noRawat, jenis, refTarget, nz(idPaymentReconciliation), res.id, String.valueOf(amount), payDate);
        }
        return res;
    }

    // =========================================================================
    // 6. COMMUNICATION REQUEST & COMMUNICATION
    // =========================================================================

    public static FhirResponse kirimCommunicationRequest(Connection kon, ApiSatuSehat api, String noRawat,
            String idClaim, String senderOrg, String recipientOrg, String pesan) {
        ensureTables(kon);
        String sender = nz(senderOrg).isEmpty() ? ORG_BPJS_DEFAULT : nz(senderOrg);
        String recip = nz(recipientOrg).isEmpty() ? orgId() : nz(recipientOrg);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"CommunicationRequest\",");
        sb.append("\"status\":\"active\",");
        sb.append("\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/communication-category\",\"code\":\"notification\",\"display\":\"Notification\"}]}],");
        sb.append("\"payload\":[{\"contentString\":\"").append(esc(pesan)).append("\"}],");
        sb.append("\"about\":[{\"reference\":\"Claim/").append(esc(idClaim)).append("\"}],");
        sb.append("\"sender\":{\"reference\":\"Organization/").append(esc(sender)).append("\"},");
        sb.append("\"recipient\":[{\"reference\":\"Organization/").append(esc(recip)).append("\"}]");
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, noRawat, "CommunicationRequest",
                "POST CommRequest", HttpMethod.POST, "/CommunicationRequest", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_claim_communication (no_rawat,id_claim,id_comm_request,arah,pesan,pengirim_org,penerima_org,tgl_kirim) "
                + "VALUES (?,?,?,'REQUEST',?,?,?,NOW())",
                noRawat, nz(idClaim), res.id, nz(pesan), sender, recip);
        }
        return res;
    }

    public static FhirResponse kirimCommunication(Connection kon, ApiSatuSehat api, String noRawat,
            String idClaim, String idCommRequest, String idInResponseTo,
            String senderOrg, String recipientOrg, String pesan) {
        ensureTables(kon);
        String sender = nz(senderOrg).isEmpty() ? orgId() : nz(senderOrg);
        String recip = nz(recipientOrg).isEmpty() ? ORG_BPJS_DEFAULT : nz(recipientOrg);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"Communication\",");
        sb.append("\"status\":\"completed\",");
        if (!nz(idCommRequest).isEmpty()) {
            sb.append("\"basedOn\":[{\"reference\":\"CommunicationRequest/").append(esc(idCommRequest)).append("\"}],");
        }
        sb.append("\"payload\":[{\"contentString\":\"").append(esc(pesan)).append("\"}],");
        sb.append("\"about\":[{\"reference\":\"Claim/").append(esc(idClaim)).append("\"}],");
        if (!nz(idInResponseTo).isEmpty()) {
            sb.append("\"inResponseTo\":[{\"reference\":\"Communication/").append(esc(idInResponseTo)).append("\"}],");
        }
        sb.append("\"sender\":{\"reference\":\"Organization/").append(esc(sender)).append("\"},");
        sb.append("\"recipient\":[{\"reference\":\"Organization/").append(esc(recip)).append("\"}]");
        sb.append("}");

        FhirResponse res = SatuSehatFhirClient.send(api, noRawat, "Communication",
                "POST Communication", HttpMethod.POST, "/Communication", sb.toString());
        if (res.ok && !res.id.isEmpty()) {
            saveSql(kon,
                "INSERT INTO satu_sehat_claim_communication (no_rawat,id_claim,id_comm_request,id_communication,arah,pesan,pengirim_org,penerima_org,tgl_kirim) "
                + "VALUES (?,?,?,?,'REPLY',?,?,?,NOW())",
                noRawat, nz(idClaim), nz(idCommRequest), res.id, nz(pesan), sender, recip);
        }
        return res;
    }

    private static void saveSql(Connection kon, String sql, String... params) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif saveSql KlaimPembayaran : " + e);
        }
    }

    public static String prettyJson(JsonNode node, String rawFallback) {
        try {
            if (node != null) {
                return SatuSehatFhirClient.mapper().writerWithDefaultPrettyPrinter().writeValueAsString(node);
            }
        } catch (Exception ignored) {}
        return nz(rawFallback);
    }
}
