package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fungsi.akses;
import fungsi.koneksiDB;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper & Dialog untuk variasi pelaporan Imunisasi SATUSEHAT sesuai Postman Collection
 * "00. FHIR Resource - Contoh Penggunaan / Resource / Immunization":
 * - Variasi Jenis Vaksin (reasonCode: IM-Dasar, IM-Baduta, IM-Pilihan, IM-Khusus, IM-Program + IM-Ideal/IM-Kejar)
 * - #01 Imunisasi tidak disetujui / ditunda (status: not-done + statusReason v3-ActReason)
 * - #02a KIPI terpantau Nakes (POST /Observation LOINC 31044-1 + Immunization.reaction.detail)
 * - #02b KIPI dilaporkan Pasien (Immunization.reaction.reported = true)
 * - #03 Riwayat dilaporkan oleh Kader (primarySource=false, reportOrigin=provider, performer.function=EP + Organization)
 * - #04 Self-reporting by Patient (primarySource=false, reportOrigin=recall, location.display)
 * - PATCH /Immunization/{id} status=entered-in-error (application/json-patch+json)
 */
public final class SatuSehatVaksinVariasiHelper {

    public static final String MODE_NAKES = "NAKES";
    public static final String MODE_NOT_DONE = "NOT_DONE";
    public static final String MODE_KADER = "KADER";
    public static final String MODE_SELF_REPORT = "SELF_REPORT";

    private static final Map<String, String> PROGRAM_DISPLAY = new LinkedHashMap<>();
    private static final Map<String, String> TIMING_DISPLAY = new LinkedHashMap<>();
    private static final Map<String, String> REASON_NOT_DONE_DISPLAY = new LinkedHashMap<>();
    private static final Map<String, String> KIPI_REACTION_LOINC = new LinkedHashMap<>();

    static {
        PROGRAM_DISPLAY.put("IM-Program", "Imunisasi Program");
        PROGRAM_DISPLAY.put("IM-Dasar", "Imunisasi Program Rutin Dasar");
        PROGRAM_DISPLAY.put("IM-Baduta", "Imunisasi Program Rutin Lanjutan Baduta");
        PROGRAM_DISPLAY.put("IM-Pilihan", "Imunisasi Pilihan");
        PROGRAM_DISPLAY.put("IM-Khusus", "Imunisasi Program Khusus");

        TIMING_DISPLAY.put("", "");
        TIMING_DISPLAY.put("IM-Ideal", "Imunisasi Ideal");
        TIMING_DISPLAY.put("IM-Kejar", "Imunisasi Kejar");

        REASON_NOT_DONE_DISPLAY.put("PATOBJ", "patient objection");
        REASON_NOT_DONE_DISPLAY.put("MEDPREC", "medical precaution");
        REASON_NOT_DONE_DISPLAY.put("IMMUNE", "immunity");
        REASON_NOT_DONE_DISPLAY.put("OSTOCK", "product out of stock");

        KIPI_REACTION_LOINC.put("LA7460-4", "Pain");
        KIPI_REACTION_LOINC.put("LA7425-7", "Fever");
        KIPI_REACTION_LOINC.put("LA7451-3", "Rash");
        KIPI_REACTION_LOINC.put("LA7415-8", "Swelling");
        KIPI_REACTION_LOINC.put("LA13421-5", "Redness");
        KIPI_REACTION_LOINC.put("LA7465-3", "Irritability");
        KIPI_REACTION_LOINC.put("LA26148-4", "Vomiting");
    }

    private SatuSehatVaksinVariasiHelper() {}

    public static class VaksinVariasiData {
        public long idVariasi = 0L;
        public String sumberAsal = "VARIASI"; // OBAT, RIWAYAT, ANAMNESIS, VARIASI
        public String noRawat = "";
        public String noRm = "";
        public String nmPasien = "";
        public String nikPasien = "";
        public String nikIbu = "";
        public String idEncounter = "";
        public String idLokasi = "";
        public String nmPoli = "";
        public String kdDokter = "";
        public String nmDokter = "";
        public String ktpPraktisi = "";
        public String kodeVaksin = "";
        public String systemVaksin = "http://sys-ids.kemkes.go.id/kfa";
        public String displayVaksin = "";
        public String kodeLokal = "";
        public String tglBeri = LocalDate.now().toString();
        public String jamBeri = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        public String noLot = "";
        public String tglExpired = "";
        public String routeCode = "IM";
        public String routeSystem = "http://terminology.hl7.org/CodeSystem/v3-RouteOfAdministration";
        public String routeDisplay = "Injection, intramuscular";
        public String doseVal = "0.5";
        public String doseCode = "mL";
        public String doseSystem = "http://unitsofmeasure.org";
        public String doseUnit = "mL";
        public int doseNumber = 1;

        public String modePelaporan = MODE_NAKES;
        public String statusFhir = "completed";
        public String jenisProgram = "IM-Program";
        public String ketepatanWaktu = "";
        public String statusReasonCode = "MEDPREC";
        public String statusReasonText = "";
        public String namaKader = "";
        public String faskesAsal = "";

        public boolean kipiAda = false;
        public boolean kipiDilaporkanPasien = false;
        public String kipiTanggal = LocalDate.now().toString();
        public String kipiKode = "LA7460-4";
        public String kipiDisplay = "Pain";
        public String idObservationKipi = "";
        public String idImmunization = "";
    }

    public static class HasilKirim {
        public boolean sukses = false;
        public String idImmunization = "";
        public String idObservationKipi = "";
        public String statusFhir = "";
        public String pesan = "";
    }

    private static volatile boolean schemaEnsured = false;

    public static void ensureSchema(Connection koneksi) {
        if (schemaEnsured) {
            return;
        }
        String ddl =
            "CREATE TABLE IF NOT EXISTS `satu_sehat_immunization_variasi` (" +
            "  `id` BIGINT NOT NULL AUTO_INCREMENT," +
            "  `no_rawat` VARCHAR(17) DEFAULT ''," +
            "  `no_rkm_medis` VARCHAR(15) NOT NULL," +
            "  `tgl_beri` DATE NOT NULL," +
            "  `jam_beri` TIME NOT NULL DEFAULT '00:00:00'," +
            "  `kode_vaksin` VARCHAR(30) NOT NULL," +
            "  `system_vaksin` VARCHAR(100) NOT NULL DEFAULT 'http://sys-ids.kemkes.go.id/kfa'," +
            "  `display_vaksin` VARCHAR(1000) NOT NULL," +
            "  `kode_lokal` VARCHAR(25) DEFAULT ''," +
            "  `mode_pelaporan` VARCHAR(30) NOT NULL DEFAULT 'NAKES'," +
            "  `status_fhir` VARCHAR(20) NOT NULL DEFAULT 'completed'," +
            "  `jenis_program` VARCHAR(20) NOT NULL DEFAULT 'IM-Program'," +
            "  `ketepatan_waktu` VARCHAR(20) DEFAULT ''," +
            "  `status_reason_code` VARCHAR(20) DEFAULT ''," +
            "  `status_reason_text` VARCHAR(200) DEFAULT ''," +
            "  `nama_kader` VARCHAR(100) DEFAULT ''," +
            "  `faskes_asal` VARCHAR(120) DEFAULT ''," +
            "  `dose_number` INT NOT NULL DEFAULT 1," +
            "  `no_lot` VARCHAR(40) DEFAULT ''," +
            "  `tgl_expired` DATE DEFAULT NULL," +
            "  `route_code` VARCHAR(40) DEFAULT ''," +
            "  `route_system` VARCHAR(100) DEFAULT ''," +
            "  `route_display` VARCHAR(80) DEFAULT ''," +
            "  `dose_val` VARCHAR(20) DEFAULT ''," +
            "  `dose_code` VARCHAR(20) DEFAULT ''," +
            "  `dose_system` VARCHAR(100) DEFAULT ''," +
            "  `dose_unit` VARCHAR(30) DEFAULT ''," +
            "  `id_encounter` VARCHAR(64) DEFAULT ''," +
            "  `id_lokasi` VARCHAR(64) DEFAULT ''," +
            "  `nm_poli` VARCHAR(80) DEFAULT ''," +
            "  `kd_dokter` VARCHAR(20) DEFAULT ''," +
            "  `nm_dokter` VARCHAR(100) DEFAULT ''," +
            "  `ktp_praktisi` VARCHAR(25) DEFAULT ''," +
            "  `kipi_ada` TINYINT(1) NOT NULL DEFAULT 0," +
            "  `kipi_dilaporkan_pasien` TINYINT(1) NOT NULL DEFAULT 0," +
            "  `kipi_tanggal` DATE DEFAULT NULL," +
            "  `kipi_kode` VARCHAR(30) DEFAULT ''," +
            "  `kipi_display` VARCHAR(120) DEFAULT ''," +
            "  `id_observation_kipi` VARCHAR(64) DEFAULT ''," +
            "  `id_immunization` VARCHAR(64) DEFAULT ''," +
            "  `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
            "  `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP," +
            "  PRIMARY KEY (`id`)," +
            "  KEY `idx_rm_tgl` (`no_rkm_medis`, `tgl_beri`)," +
            "  KEY `idx_norawat` (`no_rawat`)," +
            "  KEY `idx_id_imm` (`id_immunization`)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=latin1";
        try (Statement st = koneksi.createStatement()) {
            st.executeUpdate(ddl);
            try {
                st.executeUpdate("ALTER TABLE `satu_sehat_immunization_variasi` MODIFY COLUMN `display_vaksin` VARCHAR(1000) NOT NULL");
            } catch (Exception ignoreAlter) {
                // Abaikan jika kolom sudah berukuran cukup atau gagal alter
            }
            schemaEnsured = true;
        } catch (Exception e) {
            System.out.println("Notifikasi ensureSchema satu_sehat_immunization_variasi: " + e.getMessage());
        }
    }

    public static String getProgramDisplay(String code) {
        String c = nz(code);
        return PROGRAM_DISPLAY.getOrDefault(c, "Imunisasi Program");
    }

    public static String getTimingDisplay(String code) {
        return TIMING_DISPLAY.getOrDefault(nz(code), "");
    }

    public static String getNotDoneReasonDisplay(String code) {
        return REASON_NOT_DONE_DISPLAY.getOrDefault(nz(code), "medical precaution");
    }

    public static String labelMode(String mode) {
        switch (nz(mode)) {
            case MODE_NOT_DONE: return "Tidak Disetujui (not-done)";
            case MODE_KADER: return "Laporan Kader (provider/EP)";
            case MODE_SELF_REPORT: return "Self-Report Pasien (recall)";
            default: return "Nakes (Tindakan)";
        }
    }

    /**
     * Bangun JSON Observation KIPI sesuai template Postman:
     * "Observation #02a : KIPI terpantau Nakes" (LOINC 31044-1).
     */
    public static String buildObservationKipiJson(
            ObjectMapper mapper, VaksinVariasiData d,
            String idPasien, String idDokter, String orgId) throws Exception {
        ObjectNode root = mapper.createObjectNode();
        root.put("resourceType", "Observation");

        String obsIdent = "KIPI-" + (nz(d.noRawat).isEmpty() ? nz(d.noRm) : nz(d.noRawat).replace("/", ""))
                + "-" + System.currentTimeMillis();
        ObjectNode idObj = root.putArray("identifier").addObject();
        idObj.put("system", "http://sys-ids.kemkes.go.id/observation/" + nz(orgId));
        idObj.put("value", obsIdent);

        root.put("status", "final");
        ObjectNode catCoding = root.putArray("category").addObject().putArray("coding").addObject();
        catCoding.put("system", "http://terminology.hl7.org/CodeSystem/observation-category");
        catCoding.put("code", "exam");
        catCoding.put("display", "exam");

        ObjectNode codeCoding = root.putObject("code").putArray("coding").addObject();
        codeCoding.put("system", "http://loinc.org");
        codeCoding.put("code", "31044-1");
        codeCoding.put("display", "Immunization reaction");

        root.putObject("subject").put("reference", "Patient/" + nz(idPasien));
        if (!nz(d.idEncounter).isEmpty()) {
            root.putObject("encounter").put("reference", "Encounter/" + nz(d.idEncounter));
        }

        String tglKipi = nz(d.kipiTanggal).isEmpty() ? LocalDate.now().toString() : nz(d.kipiTanggal);
        String kipiIso = buildOccurrenceIso(tglKipi, d.jamBeri);
        root.put("effectiveDateTime", kipiIso);
        root.put("issued", kipiIso);

        ArrayNode performers = root.putArray("performer");
        if (!nz(idDokter).isEmpty()) {
            performers.addObject().put("reference", "Practitioner/" + nz(idDokter));
        }
        if (!nz(orgId).isEmpty()) {
            performers.addObject().put("reference", "Organization/" + nz(orgId));
        }

        String reacCode = nz(d.kipiKode).isEmpty() ? "LA7460-4" : nz(d.kipiKode);
        String reacDisp = nz(d.kipiDisplay).isEmpty()
                ? KIPI_REACTION_LOINC.getOrDefault(reacCode, "Pain")
                : nz(d.kipiDisplay);
        ObjectNode valCoding = root.putObject("valueCodeableConcept").putArray("coding").addObject();
        valCoding.put("system", "http://loinc.org");
        valCoding.put("code", reacCode);
        valCoding.put("display", reacDisp);

        return mapper.writeValueAsString(root);
    }

    /**
     * Bangun JSON Immunization sesuai seluruh variasi Postman:
     * NAKES (completed), NOT_DONE (not-done + statusReason), KADER (reportOrigin=provider, EP),
     * SELF_REPORT (reportOrigin=recall, location.display), serta KIPI reaction (#02a / #02b).
     */
    public static String buildImmunizationJson(
            ObjectMapper mapper, VaksinVariasiData d,
            String idPasien, String idDokter, String orgId,
            boolean isUpdate) throws Exception {
        ObjectNode root = mapper.createObjectNode();
        root.put("resourceType", "Immunization");
        if (isUpdate && !nz(d.idImmunization).isEmpty()) {
            root.put("id", nz(d.idImmunization));
        }

        String mode = nz(d.modePelaporan).isEmpty() ? MODE_NAKES : nz(d.modePelaporan);
        String status = MODE_NOT_DONE.equals(mode) ? "not-done"
                : ("entered-in-error".equalsIgnoreCase(nz(d.statusFhir)) ? "entered-in-error"
                : ("not-done".equalsIgnoreCase(nz(d.statusFhir)) ? "not-done" : "completed"));
        root.put("status", status);

        ObjectNode vacCoding = root.putObject("vaccineCode").putArray("coding").addObject();
        vacCoding.put("system", nz(d.systemVaksin).isEmpty() ? "http://sys-ids.kemkes.go.id/kfa" : nz(d.systemVaksin));
        vacCoding.put("code", nz(d.kodeVaksin));
        vacCoding.put("display", nz(d.displayVaksin));

        if ("not-done".equals(status)) {
            ObjectNode sr = root.putObject("statusReason");
            String rCode = nz(d.statusReasonCode).isEmpty() ? "MEDPREC" : nz(d.statusReasonCode);
            ObjectNode srCoding = sr.putArray("coding").addObject();
            srCoding.put("system", "http://terminology.hl7.org/CodeSystem/v3-ActReason");
            srCoding.put("code", rCode);
            srCoding.put("display", getNotDoneReasonDisplay(rCode));
            if (!nz(d.statusReasonText).isEmpty()) {
                sr.put("text", nz(d.statusReasonText));
            }
        }

        ObjectNode patientNode = root.putObject("patient");
        patientNode.put("reference", "Patient/" + nz(idPasien));
        if (!nz(d.nmPasien).isEmpty()) {
            patientNode.put("display", nz(d.nmPasien));
        }

        boolean isRiwayatLuar = MODE_KADER.equals(mode) || MODE_SELF_REPORT.equals(mode);
        if (!nz(d.idEncounter).isEmpty()) {
            root.putObject("encounter").put("reference", "Encounter/" + nz(d.idEncounter));
        }

        String tglOcc = buildOccurrenceIso(d.tglBeri, d.jamBeri);
        root.put("occurrenceDateTime", tglOcc);

        if (isRiwayatLuar) {
            root.put("recorded", nowIsoWib());
            root.put("primarySource", false);
            ObjectNode roCoding = root.putObject("reportOrigin").putArray("coding").addObject();
            roCoding.put("system", "http://terminology.hl7.org/CodeSystem/immunization-origin");
            if (MODE_KADER.equals(mode)) {
                roCoding.put("code", "provider");
                roCoding.put("display", "Other Provider");
            } else {
                roCoding.put("code", "recall");
                roCoding.put("display", "Parent/Guardian/Patient Recall");
            }
        } else {
            root.put("recorded", tglOcc);
            root.put("primarySource", true);
        }

        if (d.kipiAda) {
            ArrayNode reactions = root.putArray("reaction");
            ObjectNode rx = reactions.addObject();
            String tglKipi = nz(d.kipiTanggal).isEmpty() ? LocalDate.now().toString() : nz(d.kipiTanggal);
            rx.put("date", tglKipi);
            if (!d.kipiDilaporkanPasien && !nz(d.idObservationKipi).isEmpty()) {
                ObjectNode detail = rx.putObject("detail");
                detail.put("reference", "Observation/" + nz(d.idObservationKipi));
                if (!nz(d.kipiDisplay).isEmpty()) {
                    detail.put("display", nz(d.kipiDisplay));
                }
                rx.put("reported", false);
            } else {
                rx.put("reported", true);
            }
        }

        if (MODE_SELF_REPORT.equals(mode)) {
            String faskes = nz(d.faskesAsal);
            if (faskes.isEmpty()) {
                faskes = nz(akses.getnamars());
            }
            if (!faskes.isEmpty()) {
                root.putObject("location").put("display", faskes);
            }
        } else if (!MODE_KADER.equals(mode) && !nz(d.idLokasi).isEmpty()) {
            ObjectNode loc = root.putObject("location");
            loc.put("reference", "Location/" + nz(d.idLokasi));
            if (!nz(d.nmPoli).isEmpty()) {
                loc.put("display", nz(d.nmPoli));
            }
        }

        if (MODE_NAKES.equals(mode) && !"not-done".equals(status)) {
            if (!nz(d.tglExpired).isEmpty()) {
                root.put("expirationDate", nz(d.tglExpired));
            }
            if (!nz(d.noLot).isEmpty()) {
                root.put("lotNumber", nz(d.noLot));
            }
            if (!nz(d.routeCode).isEmpty()) {
                ObjectNode rCoding = root.putObject("route").putArray("coding").addObject();
                rCoding.put("system", nz(d.routeSystem).isEmpty()
                        ? "http://terminology.hl7.org/CodeSystem/v3-RouteOfAdministration" : nz(d.routeSystem));
                rCoding.put("code", nz(d.routeCode));
                rCoding.put("display", nz(d.routeDisplay));
            }
            if (!nz(d.doseVal).isEmpty()) {
                ObjectNode dq = root.putObject("doseQuantity");
                try {
                    dq.put("value", Double.parseDouble(nz(d.doseVal).replace(",", ".")));
                } catch (NumberFormatException nfe) {
                    dq.put("value", 1);
                }
                dq.put("unit", nz(d.doseUnit).isEmpty() ? "mL" : nz(d.doseUnit));
                dq.put("system", nz(d.doseSystem).isEmpty() ? "http://unitsofmeasure.org" : nz(d.doseSystem));
                dq.put("code", nz(d.doseCode).isEmpty() ? "mL" : nz(d.doseCode));
            }
        }

        ArrayNode performers = root.putArray("performer");
        if (isRiwayatLuar) {
            ObjectNode perf = performers.addObject();
            ObjectNode fn = perf.putObject("function");
            ObjectNode fnCoding = fn.putArray("coding").addObject();
            fnCoding.put("system", "http://terminology.hl7.org/CodeSystem/v2-0443");
            fnCoding.put("code", "EP");
            fnCoding.put("display", "Entering Provider (probably not the same as transcriptionist?)");
            if (MODE_KADER.equals(mode) && !nz(d.namaKader).isEmpty()) {
                fn.put("text", nz(d.namaKader));
            } else if (MODE_SELF_REPORT.equals(mode)) {
                fn.put("text", !nz(d.nmDokter).isEmpty() ? nz(d.nmDokter) : "Pasien/Keluarga (Self-Report)");
            }
            perf.putObject("actor").put("reference", "Organization/" + nz(orgId));
        } else if (!nz(idDokter).isEmpty()) {
            ObjectNode perf = performers.addObject();
            ObjectNode fnCoding = perf.putObject("function").putArray("coding").addObject();
            fnCoding.put("system", "http://terminology.hl7.org/CodeSystem/v2-0443");
            fnCoding.put("code", "AP");
            fnCoding.put("display", "Administering Provider");
            perf.putObject("actor").put("reference", "Practitioner/" + nz(idDokter));
        }

        ArrayNode reasonCodings = root.putArray("reasonCode").addObject().putArray("coding");
        String prog = nz(d.jenisProgram).isEmpty() ? "IM-Program" : nz(d.jenisProgram);
        ObjectNode rc1 = reasonCodings.addObject();
        rc1.put("system", "http://terminology.kemkes.go.id/CodeSystem/immunization-reason");
        rc1.put("code", prog);
        rc1.put("display", getProgramDisplay(prog));

        String timingDisp = getTimingDisplay(d.ketepatanWaktu);
        if (!timingDisp.isEmpty()) {
            ObjectNode rc2 = reasonCodings.addObject();
            rc2.put("system", "http://terminology.kemkes.go.id/CodeSystem/immunization-routine-timing");
            rc2.put("code", nz(d.ketepatanWaktu));
            rc2.put("display", timingDisp);
        }

        root.putArray("protocolApplied").addObject()
                .put("doseNumberPositiveInt", d.doseNumber > 0 ? d.doseNumber : 1);

        return mapper.writeValueAsString(root);
    }

    public static String buildPatchEnteredInErrorJson() {
        return "[{\"op\":\"replace\",\"path\":\"/status\",\"value\":\"entered-in-error\"}]";
    }

    private static String nowIsoWib() {
        return java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Jakarta"))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx"));
    }

    private static String buildOccurrenceIso(String tgl, String jam) {
        String t = nz(tgl);
        if (t.contains("T")) {
            return t;
        }
        if (t.isEmpty()) {
            t = LocalDate.now().toString();
        }
        String j = nz(jam).isEmpty() ? "08:00:00" : nz(jam);
        if (j.length() == 5) {
            j += ":00";
        }
        return t + "T" + j + "+07:00";
    }

    public static HasilKirim kirimVariasiKeSatuSehat(
            Connection koneksi, ApiSatuSehat api, ObjectMapper mapper,
            SatuSehatCekNIK cekNik, String link, VaksinVariasiData d) {
        HasilKirim hasil = new HasilKirim();
        try {
            String idPasien = "";
            if (!nz(d.nikPasien).isEmpty()) {
                idPasien = cekNik.tampilIDPasien(d.nikPasien);
            }
            if (idPasien.isEmpty() && !nz(d.nikIbu).isEmpty()) {
                idPasien = cekNik.tampilIDPasienByNikIbu(d.nikIbu);
            }
            if (idPasien.isEmpty()) {
                hasil.pesan = "IHS Patient tidak ditemukan (cek NIK pasien / NIK ibu).";
                return hasil;
            }

            String orgId = nz(koneksiDB.IDSATUSEHAT());
            String idDokter = "";
            if (!nz(d.ktpPraktisi).isEmpty()) {
                idDokter = cekNik.tampilIDParktisi(d.ktpPraktisi);
            }

            String mode = nz(d.modePelaporan).isEmpty() ? MODE_NAKES : nz(d.modePelaporan);
            boolean isRiwayatLuar = MODE_KADER.equals(mode) || MODE_SELF_REPORT.equals(mode);
            if (nz(d.idEncounter).isEmpty()) {
                hasil.pesan = "ID Encounter SATUSEHAT kosong (Encounter wajib dikirim lebih dulu).";
                return hasil;
            }
            if (!isRiwayatLuar && idDokter.isEmpty()) {
                hasil.pesan = "IHS Praktisi/Dokter tidak ditemukan (cek No.KTP Praktisi).";
                return hasil;
            }
            if (isRiwayatLuar && orgId.isEmpty()) {
                hasil.pesan = "Organization ID SATUSEHAT (IDSATUSEHAT) belum dikonfigurasi.";
                return hasil;
            }
            if (nz(d.kodeVaksin).isEmpty()) {
                hasil.pesan = "Kode Vaksin SATUSEHAT belum dipilih.";
                return hasil;
            }

            // Jika KIPI terpantau Nakes & belum ada Observation KIPI, kirim Observation dulu (#02a)
            if (d.kipiAda && !d.kipiDilaporkanPasien && nz(d.idObservationKipi).isEmpty()) {
                if (nz(d.idEncounter).isEmpty()) {
                    hasil.pesan = "Observation KIPI terpantau Nakes memerlukan ID Encounter.";
                    return hasil;
                }
                String obsJson = buildObservationKipiJson(mapper, d, idPasien, idDokter, orgId);
                HttpHeaders hObs = api.buildAuthHeaders();
                System.out.println("URL Obs KIPI : " + link + "/Observation");
                System.out.println("Request JSON : " + obsJson);
                String obsResp = api.getRest().exchange(
                        link + "/Observation", HttpMethod.POST, new HttpEntity<>(obsJson, hObs), String.class).getBody();
                System.out.println("Result JSON  : " + obsResp);
                String obsId = nz(mapper.readTree(obsResp).path("id").asText());
                if (obsId.isEmpty()) {
                    hasil.pesan = "Observation KIPI gagal mendapatkan ID dari SATUSEHAT.";
                    return hasil;
                }
                d.idObservationKipi = obsId;
                hasil.idObservationKipi = obsId;
                simpanVariasi(koneksi, d);
            } else {
                hasil.idObservationKipi = nz(d.idObservationKipi);
            }

            boolean isUpdate = !nz(d.idImmunization).isEmpty();
            String immJson = buildImmunizationJson(mapper, d, idPasien, idDokter, orgId, isUpdate);
            String endpoint = isUpdate ? (link + "/Immunization/" + nz(d.idImmunization)) : (link + "/Immunization");
            HttpMethod method = isUpdate ? HttpMethod.PUT : HttpMethod.POST;
            HttpHeaders hImm = api.buildAuthHeaders();
            System.out.println("URL Imm (" + mode + ") : " + endpoint);
            System.out.println("Request JSON : " + immJson);
            String immResp = api.getRest().exchange(
                    endpoint, method, new HttpEntity<>(immJson, hImm), String.class).getBody();
            System.out.println("Result JSON  : " + immResp);

            JsonNode respNode = mapper.readTree(immResp);
            String immId = nz(respNode.path("id").asText());
            if (immId.isEmpty() && isUpdate) {
                immId = nz(d.idImmunization);
            }
            d.idImmunization = immId;
            d.statusFhir = MODE_NOT_DONE.equals(mode) ? "not-done" : "completed";
            hasil.idImmunization = immId;
            hasil.statusFhir = d.statusFhir;
            hasil.sukses = !immId.isEmpty();
            hasil.pesan = hasil.sukses
                    ? ("Berhasil " + (isUpdate ? "update" : "kirim") + " Immunization (" + immId + ")"
                        + (hasil.idObservationKipi.isEmpty() ? "" : ("\nObservation KIPI: " + hasil.idObservationKipi)))
                    : "Response SATUSEHAT tidak mengembalikan ID Immunization.";

            if (hasil.sukses) {
                simpanVariasi(koneksi, d);
            }
        } catch (HttpStatusCodeException ex) {
            hasil.pesan = "HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString();
            System.out.println("Error Imm (" + nz(d.modePelaporan) + ") : " + hasil.pesan);
        } catch (Exception ex) {
            hasil.pesan = ex.getMessage() != null ? ex.getMessage() : ex.toString();
            System.out.println("Error Imm (" + nz(d.modePelaporan) + ") : " + hasil.pesan);
        }
        return hasil;
    }

    public static String patchEnteredInError(ApiSatuSehat api, String link, String idImmunization) throws Exception {
        String url = link + "/Immunization/" + nz(idImmunization);
        String body = buildPatchEnteredInErrorJson();
        System.out.println("URL PATCH : " + url);
        System.out.println("Body      : " + body);
        String resp = api.patch(url, body, "application/json-patch+json");
        System.out.println("Result    : " + resp);
        return resp;
    }

    public static long simpanVariasi(Connection koneksi, VaksinVariasiData d) {
        ensureSchema(koneksi);
        try {
            if (d.idVariasi <= 0 && !nz(d.idImmunization).isEmpty()) {
                try (PreparedStatement ps = koneksi.prepareStatement(
                        "select id from satu_sehat_immunization_variasi where id_immunization=? limit 1")) {
                    ps.setString(1, nz(d.idImmunization));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            d.idVariasi = rs.getLong(1);
                        }
                    }
                }
            }

            if (d.idVariasi > 0) {
                String sqlUpd =
                    "update satu_sehat_immunization_variasi set " +
                    "no_rawat=?, no_rkm_medis=?, tgl_beri=?, jam_beri=?, kode_vaksin=?, system_vaksin=?, display_vaksin=?, kode_lokal=?, " +
                    "mode_pelaporan=?, status_fhir=?, jenis_program=?, ketepatan_waktu=?, status_reason_code=?, status_reason_text=?, " +
                    "nama_kader=?, faskes_asal=?, dose_number=?, no_lot=?, tgl_expired=?, route_code=?, route_system=?, route_display=?, " +
                    "dose_val=?, dose_code=?, dose_system=?, dose_unit=?, id_encounter=?, id_lokasi=?, nm_poli=?, kd_dokter=?, nm_dokter=?, " +
                    "ktp_praktisi=?, kipi_ada=?, kipi_dilaporkan_pasien=?, kipi_tanggal=?, kipi_kode=?, kipi_display=?, id_observation_kipi=?, id_immunization=? " +
                    "where id=?";
                try (PreparedStatement ps = koneksi.prepareStatement(sqlUpd)) {
                    bindVariasiParams(ps, d);
                    ps.setLong(40, d.idVariasi);
                    ps.executeUpdate();
                }
            } else {
                String sqlIns =
                    "insert into satu_sehat_immunization_variasi (" +
                    "no_rawat, no_rkm_medis, tgl_beri, jam_beri, kode_vaksin, system_vaksin, display_vaksin, kode_lokal, " +
                    "mode_pelaporan, status_fhir, jenis_program, ketepatan_waktu, status_reason_code, status_reason_text, " +
                    "nama_kader, faskes_asal, dose_number, no_lot, tgl_expired, route_code, route_system, route_display, " +
                    "dose_val, dose_code, dose_system, dose_unit, id_encounter, id_lokasi, nm_poli, kd_dokter, nm_dokter, " +
                    "ktp_praktisi, kipi_ada, kipi_dilaporkan_pasien, kipi_tanggal, kipi_kode, kipi_display, id_observation_kipi, id_immunization) " +
                    "values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
                try (PreparedStatement ps = koneksi.prepareStatement(sqlIns, Statement.RETURN_GENERATED_KEYS)) {
                    bindVariasiParams(ps, d);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            d.idVariasi = keys.getLong(1);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi simpanVariasi: " + e);
        }
        return d.idVariasi;
    }

    private static String trunc(String s, int maxLen) {
        String v = nz(s);
        return v.length() > maxLen ? v.substring(0, maxLen) : v;
    }

    private static void bindVariasiParams(PreparedStatement ps, VaksinVariasiData d) throws Exception {
        ps.setString(1, trunc(d.noRawat, 17));
        ps.setString(2, trunc(d.noRm, 15));
        ps.setString(3, nz(d.tglBeri).isEmpty() ? LocalDate.now().toString() : nz(d.tglBeri));
        ps.setString(4, nz(d.jamBeri).isEmpty() ? "00:00:00" : nz(d.jamBeri));
        ps.setString(5, trunc(d.kodeVaksin, 30));
        ps.setString(6, trunc(nz(d.systemVaksin).isEmpty() ? "http://sys-ids.kemkes.go.id/kfa" : d.systemVaksin, 100));
        ps.setString(7, trunc(d.displayVaksin, 1000));
        ps.setString(8, trunc(d.kodeLokal, 25));
        ps.setString(9, trunc(nz(d.modePelaporan).isEmpty() ? MODE_NAKES : d.modePelaporan, 30));
        ps.setString(10, trunc(nz(d.statusFhir).isEmpty() ? "completed" : d.statusFhir, 20));
        ps.setString(11, trunc(nz(d.jenisProgram).isEmpty() ? "IM-Program" : d.jenisProgram, 20));
        ps.setString(12, trunc(d.ketepatanWaktu, 20));
        ps.setString(13, trunc(d.statusReasonCode, 20));
        ps.setString(14, trunc(d.statusReasonText, 200));
        ps.setString(15, trunc(d.namaKader, 100));
        ps.setString(16, trunc(d.faskesAsal, 120));
        ps.setInt(17, d.doseNumber > 0 ? d.doseNumber : 1);
        ps.setString(18, trunc(d.noLot, 40));
        if (nz(d.tglExpired).isEmpty()) {
            ps.setNull(19, java.sql.Types.DATE);
        } else {
            ps.setString(19, nz(d.tglExpired));
        }
        ps.setString(20, trunc(d.routeCode, 40));
        ps.setString(21, trunc(d.routeSystem, 100));
        ps.setString(22, trunc(d.routeDisplay, 80));
        ps.setString(23, trunc(d.doseVal, 20));
        ps.setString(24, trunc(d.doseCode, 20));
        ps.setString(25, trunc(d.doseSystem, 100));
        ps.setString(26, trunc(d.doseUnit, 30));
        ps.setString(27, trunc(d.idEncounter, 64));
        ps.setString(28, trunc(d.idLokasi, 64));
        ps.setString(29, trunc(d.nmPoli, 80));
        ps.setString(30, trunc(d.kdDokter, 20));
        ps.setString(31, trunc(d.nmDokter, 100));
        ps.setString(32, trunc(d.ktpPraktisi, 25));
        ps.setInt(33, d.kipiAda ? 1 : 0);
        ps.setInt(34, d.kipiDilaporkanPasien ? 1 : 0);
        if (nz(d.kipiTanggal).isEmpty()) {
            ps.setNull(35, java.sql.Types.DATE);
        } else {
            ps.setString(35, nz(d.kipiTanggal));
        }
        ps.setString(36, trunc(d.kipiKode, 30));
        ps.setString(37, trunc(d.kipiDisplay, 120));
        ps.setString(38, trunc(d.idObservationKipi, 64));
        ps.setString(39, trunc(d.idImmunization, 64));
    }

    public static void tandaiEnteredInErrorLokal(Connection koneksi, String idImmunization) {
        if (nz(idImmunization).isEmpty()) {
            return;
        }
        ensureSchema(koneksi);
        try (PreparedStatement ps = koneksi.prepareStatement(
                "update satu_sehat_immunization_variasi set status_fhir='entered-in-error' where id_immunization=?")) {
            ps.setString(1, nz(idImmunization));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi tandaiEnteredInErrorLokal: " + e);
        }
    }

    public static Map<String, VaksinVariasiData> muatPetaByIdImmunization(Connection koneksi) {
        ensureSchema(koneksi);
        Map<String, VaksinVariasiData> map = new LinkedHashMap<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select * from satu_sehat_immunization_variasi where id_immunization <> '' order by id desc");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                VaksinVariasiData d = fromResultSet(rs);
                if (!map.containsKey(d.idImmunization)) {
                    map.put(d.idImmunization, d);
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatPetaByIdImmunization: " + e);
        }
        return map;
    }

    public static Map<String, String> muatNikIbuByNoRawat(Connection koneksi, java.util.Collection<String> noRawats) {
        Map<String, String> map = new LinkedHashMap<>();
        if (noRawats == null || noRawats.isEmpty()) {
            return map;
        }
        List<String> keys = new ArrayList<>();
        for (String nr : noRawats) {
            String clean = nz(nr);
            if (!clean.isEmpty() && !map.containsKey(clean)) {
                map.put(clean, "");
                keys.add(clean);
            }
        }
        if (keys.isEmpty()) {
            return map;
        }
        final int batchSize = 400;
        for (int start = 0; start < keys.size(); start += batchSize) {
            int end = Math.min(start + batchSize, keys.size());
            List<String> sub = keys.subList(start, end);
            StringBuilder placeholders = new StringBuilder();
            for (int i = 0; i < sub.size(); i++) {
                if (i > 0) placeholders.append(',');
                placeholders.append('?');
            }
            String sql =
                "select pbb.no_rawat, ifnull(ibup.no_ktp,'') as no_ktp_ibu " +
                "from penilaian_bayi_baru_lahir pbb " +
                "inner join pasien ibup on ibup.no_rkm_medis=pbb.no_rkm_medis_ibu " +
                "where pbb.no_rawat in (" + placeholders + ")";
            try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
                for (int i = 0; i < sub.size(); i++) {
                    ps.setString(i + 1, sub.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String nr = nz(rs.getString(1));
                        String nikIbu = nz(rs.getString(2));
                        if (!nikIbu.isEmpty()) {
                            map.put(nr, nikIbu);
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("Notifikasi muatNikIbuByNoRawat: " + e);
            }
        }
        return map;
    }

    public static List<VaksinVariasiData> muatDaftarVariasi(
            Connection koneksi, String tgl1, String tgl2, String keyword) {
        ensureSchema(koneksi);
        List<VaksinVariasiData> list = new ArrayList<>();
        String q = nz(keyword);
        String sql =
            "select v.*, ifnull(p.nm_pasien,'') as nm_pasien, ifnull(p.no_ktp,'') as no_ktp_pasien, " +
            "ifnull(reg.tgl_registrasi, v.tgl_beri) as tgl_reg, ifnull(reg.jam_reg, v.jam_beri) as jam_reg, " +
            "ifnull(reg.stts,'') as stts_rawat, ifnull(reg.status_lanjut,'') as status_lanjut, " +
            "ifnull(sse.id_encounter, v.id_encounter) as enc_join " +
            "from satu_sehat_immunization_variasi v " +
            "inner join pasien p on p.no_rkm_medis=v.no_rkm_medis " +
            "left join reg_periksa reg on reg.no_rawat=v.no_rawat " +
            "left join satu_sehat_encounter sse on sse.no_rawat=v.no_rawat " +
            "where v.tgl_beri between ? and ? " +
            (q.isEmpty() ? "" :
                "and (v.no_rawat like ? or v.no_rkm_medis like ? or p.nm_pasien like ? or p.no_ktp like ? " +
                "or v.kode_vaksin like ? or v.display_vaksin like ? or v.mode_pelaporan like ? or v.jenis_program like ?) ") +
            "order by v.tgl_beri desc, v.jam_beri desc, v.id desc";
        List<String> noRawatTanpaNik = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String pat = "%" + q + "%";
                for (int i = 3; i <= 10; i++) {
                    ps.setString(i, pat);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    VaksinVariasiData d = fromResultSet(rs);
                    d.nmPasien = nz(rs.getString("nm_pasien"));
                    d.nikPasien = nz(rs.getString("no_ktp_pasien"));
                    if (!nz(rs.getString("enc_join")).isEmpty()) {
                        d.idEncounter = nz(rs.getString("enc_join"));
                    }
                    if (d.nikPasien.isEmpty() && !d.noRawat.isEmpty()) {
                        noRawatTanpaNik.add(d.noRawat);
                    }
                    list.add(d);
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatDaftarVariasi: " + e);
        }
        if (!noRawatTanpaNik.isEmpty()) {
            Map<String, String> petaIbu = muatNikIbuByNoRawat(koneksi, noRawatTanpaNik);
            for (VaksinVariasiData d : list) {
                if (d.nikPasien.isEmpty() && !d.noRawat.isEmpty()) {
                    d.nikIbu = nz(petaIbu.get(d.noRawat));
                }
            }
        }
        return list;
    }

    private static VaksinVariasiData fromResultSet(ResultSet rs) throws Exception {
        VaksinVariasiData d = new VaksinVariasiData();
        d.idVariasi = rs.getLong("id");
        d.sumberAsal = "VARIASI";
        d.noRawat = nz(rs.getString("no_rawat"));
        d.noRm = nz(rs.getString("no_rkm_medis"));
        d.tglBeri = nz(rs.getString("tgl_beri"));
        d.jamBeri = nz(rs.getString("jam_beri"));
        d.kodeVaksin = nz(rs.getString("kode_vaksin"));
        d.systemVaksin = nz(rs.getString("system_vaksin"));
        d.displayVaksin = nz(rs.getString("display_vaksin"));
        d.kodeLokal = nz(rs.getString("kode_lokal"));
        d.modePelaporan = nz(rs.getString("mode_pelaporan"));
        d.statusFhir = nz(rs.getString("status_fhir"));
        d.jenisProgram = nz(rs.getString("jenis_program"));
        d.ketepatanWaktu = nz(rs.getString("ketepatan_waktu"));
        d.statusReasonCode = nz(rs.getString("status_reason_code"));
        d.statusReasonText = nz(rs.getString("status_reason_text"));
        d.namaKader = nz(rs.getString("nama_kader"));
        d.faskesAsal = nz(rs.getString("faskes_asal"));
        d.doseNumber = rs.getInt("dose_number");
        d.noLot = nz(rs.getString("no_lot"));
        d.tglExpired = nz(rs.getString("tgl_expired"));
        d.routeCode = nz(rs.getString("route_code"));
        d.routeSystem = nz(rs.getString("route_system"));
        d.routeDisplay = nz(rs.getString("route_display"));
        d.doseVal = nz(rs.getString("dose_val"));
        d.doseCode = nz(rs.getString("dose_code"));
        d.doseSystem = nz(rs.getString("dose_system"));
        d.doseUnit = nz(rs.getString("dose_unit"));
        d.idEncounter = nz(rs.getString("id_encounter"));
        d.idLokasi = nz(rs.getString("id_lokasi"));
        d.nmPoli = nz(rs.getString("nm_poli"));
        d.kdDokter = nz(rs.getString("kd_dokter"));
        d.nmDokter = nz(rs.getString("nm_dokter"));
        d.ktpPraktisi = nz(rs.getString("ktp_praktisi"));
        d.kipiAda = rs.getInt("kipi_ada") == 1;
        d.kipiDilaporkanPasien = rs.getInt("kipi_dilaporkan_pasien") == 1;
        d.kipiTanggal = nz(rs.getString("kipi_tanggal"));
        d.kipiKode = nz(rs.getString("kipi_kode"));
        d.kipiDisplay = nz(rs.getString("kipi_display"));
        d.idObservationKipi = nz(rs.getString("id_observation_kipi"));
        d.idImmunization = nz(rs.getString("id_immunization"));
        return d;
    }

    /**
     * Dialog modal terstruktur untuk mengatur / mengirim Variasi Pelaporan Imunisasi & KIPI.
     * Mengembalikan true jika ada perubahan / pengiriman berhasil (agar tabel parent refresh).
     */
    public static boolean bukaDialogVariasi(
            Frame parent, Connection koneksi, ApiSatuSehat api, ObjectMapper mapper,
            SatuSehatCekNIK cekNik, String link, VaksinVariasiData initial, boolean fokusKipi) {
        ensureSchema(koneksi);
        final VaksinVariasiData data = (initial != null) ? initial : new VaksinVariasiData();
        final boolean[] changed = new boolean[]{false};

        final JDialog dlg = new JDialog(parent, true);
        dlg.setTitle("Variasi Pelaporan Imunisasi & KIPI SATUSEHAT");
        dlg.setSize(760, 620);
        dlg.setLocationRelativeTo(parent);

        widget.InternalFrame frame = new widget.InternalFrame();
        frame.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(240, 245, 235)),
                "::[ Variasi Pelaporan Imunisasi, Tidak Disetujui, Kader, Self-Report & KIPI ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new Font("Tahoma", Font.PLAIN, 11), new Color(50, 50, 50)));
        frame.setLayout(new BorderLayout(4, 4));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 5, 3, 5);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        widget.TextBox txtNoRawat = new widget.TextBox();
        widget.TextBox txtNoRm = new widget.TextBox();
        widget.TextBox txtPasien = new widget.TextBox();
        widget.TextBox txtNik = new widget.TextBox();
        widget.TextBox txtEncounter = new widget.TextBox();
        widget.Button btnCariReg = new widget.Button();
        btnCariReg.setText("Ambil Data");
        btnCariReg.setPreferredSize(new Dimension(95, 23));

        widget.ComboBox cbVaksin = new widget.ComboBox();
        List<String[]> refVaksin = muatReferensiVaksin(koneksi);
        cbVaksin.addItem("-- Gunakan Vaksin Terpilih / Manual --");
        for (String[] rv : refVaksin) {
            cbVaksin.addItem(rv[0] + " | " + rv[2] + " (" + rv[3] + ")");
        }

        widget.TextBox txtKodeVaksin = new widget.TextBox();
        widget.TextBox txtSystemVaksin = new widget.TextBox();
        widget.TextBox txtDisplayVaksin = new widget.TextBox();
        widget.TextBox txtTglBeri = new widget.TextBox();
        widget.TextBox txtDosisKe = new widget.TextBox();
        widget.TextBox txtKtpDokter = new widget.TextBox();
        widget.TextBox txtNmDokter = new widget.TextBox();

        widget.ComboBox cbMode = new widget.ComboBox();
        cbMode.addItem("NAKES - Imunisasi oleh Nakes (completed)");
        cbMode.addItem("NOT_DONE - Tidak Disetujui / Ditunda (not-done)");
        cbMode.addItem("KADER - Riwayat Dilaporkan Kader (provider / EP)");
        cbMode.addItem("SELF_REPORT - Self-Report Pasien/Ortu (recall)");

        widget.ComboBox cbProgram = new widget.ComboBox();
        for (Map.Entry<String, String> e : PROGRAM_DISPLAY.entrySet()) {
            cbProgram.addItem(e.getKey() + " - " + e.getValue());
        }

        widget.ComboBox cbTiming = new widget.ComboBox();
        cbTiming.addItem(" - Tidak Disertakan");
        cbTiming.addItem("IM-Ideal - Imunisasi Ideal");
        cbTiming.addItem("IM-Kejar - Imunisasi Kejar");

        widget.ComboBox cbAlasanNotDone = new widget.ComboBox();
        cbAlasanNotDone.addItem("MEDPREC - Medical precaution (kondisi medis)");
        cbAlasanNotDone.addItem("PATOBJ - Patient objection (ditolak pasien/wali)");
        cbAlasanNotDone.addItem("IMMUNE - Immunity (sudah kebal)");
        cbAlasanNotDone.addItem("OSTOCK - Product out of stock (stok kosong)");

        widget.TextBox txtAlasanDetail = new widget.TextBox();
        widget.TextBox txtNamaKader = new widget.TextBox();
        widget.TextBox txtFaskesAsal = new widget.TextBox();

        JCheckBox chkKipi = new JCheckBox("Laporkan KIPI (Kejadian Ikutan Pasca Imunisasi)");
        chkKipi.setOpaque(false);
        chkKipi.setFont(new Font("Tahoma", Font.BOLD, 11));

        widget.ComboBox cbSumberKipi = new widget.ComboBox();
        cbSumberKipi.addItem("NAKES - Terpantau Nakes (#02a: POST Observation + reaction)");
        cbSumberKipi.addItem("PASIEN - Dilaporkan Pasien (#02b: reaction.reported = true)");

        widget.TextBox txtTglKipi = new widget.TextBox();
        widget.ComboBox cbReaksiKipi = new widget.ComboBox();
        for (Map.Entry<String, String> e : KIPI_REACTION_LOINC.entrySet()) {
            cbReaksiKipi.addItem(e.getKey() + " - " + e.getValue());
        }
        widget.TextBox txtKipiDisplayCustom = new widget.TextBox();
        widget.TextBox txtIdObsKipi = new widget.TextBox();
        widget.TextBox txtIdImm = new widget.TextBox();
        txtIdObsKipi.setEditable(false);
        txtIdImm.setEditable(false);

        // Prefill values
        txtNoRawat.setText(nz(data.noRawat));
        txtNoRm.setText(nz(data.noRm));
        txtPasien.setText(nz(data.nmPasien));
        txtNik.setText(nz(data.nikPasien));
        txtEncounter.setText(nz(data.idEncounter));
        txtKodeVaksin.setText(nz(data.kodeVaksin));
        txtSystemVaksin.setText(nz(data.systemVaksin).isEmpty() ? "http://sys-ids.kemkes.go.id/kfa" : nz(data.systemVaksin));
        txtDisplayVaksin.setText(nz(data.displayVaksin));
        txtTglBeri.setText(nz(data.tglBeri).isEmpty() ? LocalDate.now().toString() :
                (data.tglBeri.length() >= 10 ? data.tglBeri.substring(0, 10) : data.tglBeri));
        txtDosisKe.setText(String.valueOf(data.doseNumber > 0 ? data.doseNumber : 1));
        txtKtpDokter.setText(nz(data.ktpPraktisi));
        txtNmDokter.setText(nz(data.nmDokter));
        txtAlasanDetail.setText(nz(data.statusReasonText));
        txtNamaKader.setText(nz(data.namaKader));
        txtFaskesAsal.setText(nz(data.faskesAsal).isEmpty() ? nz(akses.getnamars()) : nz(data.faskesAsal));

        if (MODE_NOT_DONE.equals(data.modePelaporan)) cbMode.setSelectedIndex(1);
        else if (MODE_KADER.equals(data.modePelaporan)) cbMode.setSelectedIndex(2);
        else if (MODE_SELF_REPORT.equals(data.modePelaporan)) cbMode.setSelectedIndex(3);
        else cbMode.setSelectedIndex(0);

        selectByPrefix(cbProgram, nz(data.jenisProgram).isEmpty() ? "IM-Program" : data.jenisProgram);
        selectByPrefix(cbTiming, nz(data.ketepatanWaktu));
        selectByPrefix(cbAlasanNotDone, nz(data.statusReasonCode).isEmpty() ? "MEDPREC" : data.statusReasonCode);

        chkKipi.setSelected(fokusKipi || data.kipiAda);
        cbSumberKipi.setSelectedIndex(data.kipiDilaporkanPasien ? 1 : 0);
        txtTglKipi.setText(nz(data.kipiTanggal).isEmpty() ? LocalDate.now().toString() : data.kipiTanggal);
        selectByPrefix(cbReaksiKipi, nz(data.kipiKode).isEmpty() ? "LA7460-4" : data.kipiKode);
        txtKipiDisplayCustom.setText(nz(data.kipiDisplay));
        txtIdObsKipi.setText(nz(data.idObservationKipi));
        txtIdImm.setText(nz(data.idImmunization));

        int r = 0;
        addRow(form, g, r++, "No. Rawat / Kunjungan :", wrapCari(txtNoRawat, btnCariReg));
        addRow(form, g, r++, "No. RM / Nama Pasien :", pairBox(txtNoRm, 90, txtPasien));
        addRow(form, g, r++, "NIK Pasien / ID Encounter :", pairBox(txtNik, 140, txtEncounter));
        addRow(form, g, r++, "Pilih Master Vaksin :", cbVaksin);
        addRow(form, g, r++, "Kode / System Vaksin :", pairBox(txtKodeVaksin, 100, txtSystemVaksin));
        addRow(form, g, r++, "Display Vaksin :", txtDisplayVaksin);
        addRow(form, g, r++, "Tgl. Beri / Dosis Ke :", pairBox(txtTglBeri, 110, txtDosisKe));
        addRow(form, g, r++, "KTP / Nama Dokter :", pairBox(txtKtpDokter, 140, txtNmDokter));
        addRow(form, g, r++, "Mode Pelaporan :", cbMode);
        addRow(form, g, r++, "Jenis Program (reasonCode) :", cbProgram);
        addRow(form, g, r++, "Ketepatan Waktu :", cbTiming);
        addRow(form, g, r++, "Alasan Tidak Diberikan :", cbAlasanNotDone);
        addRow(form, g, r++, "Keterangan Alasan :", txtAlasanDetail);
        addRow(form, g, r++, "Nama Kader (Mode Kader) :", txtNamaKader);
        addRow(form, g, r++, "Faskes Asal (Self-Report) :", txtFaskesAsal);

        g.gridx = 0; g.gridy = r++; g.gridwidth = 2;
        form.add(chkKipi, g);
        g.gridwidth = 1;

        addRow(form, g, r++, "Sumber Laporan KIPI :", cbSumberKipi);
        addRow(form, g, r++, "Tgl. KIPI (YYYY-MM-DD) :", txtTglKipi);
        addRow(form, g, r++, "Reaksi KIPI (LOINC) :", cbReaksiKipi);
        addRow(form, g, r++, "Display Reaksi (opsional) :", txtKipiDisplayCustom);
        addRow(form, g, r++, "ID Observation KIPI :", txtIdObsKipi);
        addRow(form, g, r++, "ID Immunization SS :", txtIdImm);

        Runnable syncFieldStates = () -> {
            String selMode = cbMode.getSelectedItem().toString().split(" ")[0];
            boolean isNotDone = MODE_NOT_DONE.equals(selMode);
            boolean isKader = MODE_KADER.equals(selMode);
            boolean isSelf = MODE_SELF_REPORT.equals(selMode);
            cbAlasanNotDone.setEnabled(isNotDone);
            txtAlasanDetail.setEnabled(isNotDone);
            txtNamaKader.setEnabled(isKader);
            txtFaskesAsal.setEnabled(isSelf);

            boolean kipiOn = chkKipi.isSelected();
            boolean kipiPasien = cbSumberKipi.getSelectedIndex() == 1;
            cbSumberKipi.setEnabled(kipiOn);
            txtTglKipi.setEnabled(kipiOn);
            cbReaksiKipi.setEnabled(kipiOn && !kipiPasien);
            txtKipiDisplayCustom.setEnabled(kipiOn && !kipiPasien);
        };
        cbMode.addActionListener(e -> syncFieldStates.run());
        chkKipi.addActionListener(e -> syncFieldStates.run());
        cbSumberKipi.addActionListener(e -> syncFieldStates.run());
        syncFieldStates.run();

        cbVaksin.addActionListener(e -> {
            int idx = cbVaksin.getSelectedIndex() - 1;
            if (idx >= 0 && idx < refVaksin.size()) {
                String[] rv = refVaksin.get(idx);
                txtKodeVaksin.setText(rv[0]);
                txtSystemVaksin.setText(rv[1]);
                txtDisplayVaksin.setText(rv[2]);
                data.kodeLokal = rv[3];
                if (!rv[4].isEmpty()) data.routeCode = rv[4];
                if (!rv[5].isEmpty()) data.routeSystem = rv[5];
                if (!rv[6].isEmpty()) data.routeDisplay = rv[6];
                if (!rv[7].isEmpty()) data.doseCode = rv[7];
                if (!rv[8].isEmpty()) data.doseSystem = rv[8];
                if (!rv[9].isEmpty()) data.doseUnit = rv[9];
            }
        });

        btnCariReg.addActionListener(e -> {
            String key = txtNoRawat.getText().trim();
            if (key.isEmpty()) key = txtNoRm.getText().trim();
            if (key.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "Masukkan No.Rawat atau No.RM terlebih dahulu.");
                return;
            }
            if (!isiDataKunjungan(koneksi, key, data, txtNoRawat, txtNoRm, txtPasien, txtNik, txtEncounter, txtKtpDokter, txtNmDokter)) {
                JOptionPane.showMessageDialog(dlg, "Data kunjungan / pasien tidak ditemukan untuk: " + key);
            }
        });

        JPanel panelBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 8));
        panelBtn.setOpaque(false);
        widget.Button btnSimpan = new widget.Button();
        btnSimpan.setText("Simpan Lokal");
        btnSimpan.setPreferredSize(new Dimension(115, 28));
        widget.Button btnKirim = new widget.Button();
        btnKirim.setText("Kirim / Update SATUSEHAT");
        btnKirim.setPreferredSize(new Dimension(185, 28));
        widget.Button btnPatch = new widget.Button();
        btnPatch.setText("PATCH entered-in-error");
        btnPatch.setPreferredSize(new Dimension(170, 28));
        btnPatch.setEnabled(!nz(data.idImmunization).isEmpty());
        widget.Button btnTutup = new widget.Button();
        btnTutup.setText("Tutup");
        btnTutup.setPreferredSize(new Dimension(85, 28));

        Runnable collectFromForm = () -> {
            data.noRawat = txtNoRawat.getText().trim();
            data.noRm = txtNoRm.getText().trim();
            data.nmPasien = txtPasien.getText().trim();
            data.nikPasien = txtNik.getText().trim();
            data.idEncounter = txtEncounter.getText().trim();
            data.kodeVaksin = txtKodeVaksin.getText().trim();
            data.systemVaksin = txtSystemVaksin.getText().trim();
            data.displayVaksin = txtDisplayVaksin.getText().trim();
            data.tglBeri = txtTglBeri.getText().trim();
            try { data.doseNumber = Integer.parseInt(txtDosisKe.getText().trim()); } catch (Exception ex) { data.doseNumber = 1; }
            data.ktpPraktisi = txtKtpDokter.getText().trim();
            data.nmDokter = txtNmDokter.getText().trim();

            data.modePelaporan = cbMode.getSelectedItem().toString().split(" ")[0].trim();
            data.statusFhir = MODE_NOT_DONE.equals(data.modePelaporan) ? "not-done" : "completed";
            data.jenisProgram = cbProgram.getSelectedItem().toString().split(" - ")[0].trim();
            String timRaw = cbTiming.getSelectedItem().toString().split(" - ")[0].trim();
            data.ketepatanWaktu = timRaw;
            data.statusReasonCode = cbAlasanNotDone.getSelectedItem().toString().split(" - ")[0].trim();
            data.statusReasonText = txtAlasanDetail.getText().trim();
            data.namaKader = txtNamaKader.getText().trim();
            data.faskesAsal = txtFaskesAsal.getText().trim();

            data.kipiAda = chkKipi.isSelected();
            data.kipiDilaporkanPasien = cbSumberKipi.getSelectedIndex() == 1;
            data.kipiTanggal = txtTglKipi.getText().trim();
            String[] rParts = cbReaksiKipi.getSelectedItem().toString().split(" - ", 2);
            data.kipiKode = rParts[0].trim();
            data.kipiDisplay = txtKipiDisplayCustom.getText().trim().isEmpty()
                    ? (rParts.length > 1 ? rParts[1].trim() : "Pain")
                    : txtKipiDisplayCustom.getText().trim();
        };

        btnSimpan.addActionListener(e -> {
            collectFromForm.run();
            if (data.noRm.isEmpty() || data.kodeVaksin.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "No.RM dan Kode Vaksin wajib diisi.");
                return;
            }
            simpanVariasi(koneksi, data);
            changed[0] = true;
            JOptionPane.showMessageDialog(dlg, "Data variasi imunisasi tersimpan lokal.");
        });

        btnKirim.addActionListener(e -> {
            collectFromForm.run();
            if (data.noRm.isEmpty() || data.kodeVaksin.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "No.RM dan Kode Vaksin wajib diisi.");
                return;
            }
            dlg.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                HasilKirim res = kirimVariasiKeSatuSehat(koneksi, api, mapper, cekNik, link, data);
                if (!nz(res.idObservationKipi).isEmpty()) {
                    txtIdObsKipi.setText(res.idObservationKipi);
                    changed[0] = true;
                }
                if (res.sukses) {
                    txtIdObsKipi.setText(res.idObservationKipi);
                    txtIdImm.setText(res.idImmunization);
                    btnPatch.setEnabled(true);
                    changed[0] = true;
                    JOptionPane.showMessageDialog(dlg, res.pesan, "Sukses", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(dlg, res.pesan, "Gagal", JOptionPane.WARNING_MESSAGE);
                }
            } finally {
                dlg.setCursor(Cursor.getDefaultCursor());
            }
        });

        btnPatch.addActionListener(e -> {
            if (nz(data.idImmunization).isEmpty()) {
                return;
            }
            if (JOptionPane.showConfirmDialog(dlg,
                    "Ubah status Immunization/" + data.idImmunization + " menjadi entered-in-error?",
                    "Konfirmasi PATCH", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
            dlg.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                patchEnteredInError(api, link, data.idImmunization);
                data.statusFhir = "entered-in-error";
                collectFromForm.run();
                data.statusFhir = "entered-in-error";
                simpanVariasi(koneksi, data);
                tandaiEnteredInErrorLokal(koneksi, data.idImmunization);
                changed[0] = true;
                JOptionPane.showMessageDialog(dlg, "Status Immunization berhasil di-PATCH menjadi entered-in-error.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Gagal PATCH: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            } finally {
                dlg.setCursor(Cursor.getDefaultCursor());
            }
        });

        btnTutup.addActionListener(e -> dlg.dispose());

        panelBtn.add(btnSimpan);
        panelBtn.add(btnKirim);
        panelBtn.add(btnPatch);
        panelBtn.add(btnTutup);

        frame.add(new JScrollPane(form), BorderLayout.CENTER);
        frame.add(panelBtn, BorderLayout.PAGE_END);
        dlg.setContentPane(frame);
        dlg.setVisible(true);
        return changed[0];
    }

    private static List<String[]> muatReferensiVaksin(Connection koneksi) {
        List<String[]> list = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(m.vaksin_code,''), ifnull(m.vaksin_system,''), ifnull(m.vaksin_display,''), " +
                "ifnull(m.kode_brng,''), ifnull(m.route_code,''), ifnull(m.route_system,''), ifnull(m.route_display,''), " +
                "ifnull(m.dose_quantity_code,''), ifnull(m.dose_quantity_system,''), ifnull(m.dose_quantity_unit,'') " +
                "from satu_sehat_mapping_vaksin m order by m.vaksin_display");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new String[]{
                    nz(rs.getString(1)), nz(rs.getString(2)), nz(rs.getString(3)), nz(rs.getString(4)),
                    nz(rs.getString(5)), nz(rs.getString(6)), nz(rs.getString(7)),
                    nz(rs.getString(8)), nz(rs.getString(9)), nz(rs.getString(10))
                });
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatReferensiVaksin: " + e);
        }
        return list;
    }

    private static boolean isiDataKunjungan(
            Connection koneksi, String key, VaksinVariasiData data,
            widget.TextBox txtNoRawat, widget.TextBox txtNoRm, widget.TextBox txtPasien,
            widget.TextBox txtNik, widget.TextBox txtEncounter,
            widget.TextBox txtKtpDokter, widget.TextBox txtNmDokter) {
        String sql =
            "select reg.no_rawat, reg.no_rkm_medis, p.nm_pasien, ifnull(p.no_ktp,'') as nik, " +
            "ifnull(sse.id_encounter,'') as id_enc, ifnull(sml.id_lokasi_satusehat,'') as id_lok, " +
            "ifnull(pol.nm_poli,'') as nm_poli, reg.kd_dokter, ifnull(pg.nama,'') as nm_dokter, " +
            "ifnull(pg.no_ktp,'') as ktp_dokter, ifnull(ibup.no_ktp,'') as nik_ibu " +
            "from reg_periksa reg " +
            "inner join pasien p on p.no_rkm_medis=reg.no_rkm_medis " +
            "left join satu_sehat_encounter sse on sse.no_rawat=reg.no_rawat " +
            "left join satu_sehat_mapping_lokasi_ralan sml on sml.kd_poli=reg.kd_poli " +
            "left join poliklinik pol on pol.kd_poli=reg.kd_poli " +
            "left join pegawai pg on pg.nik=reg.kd_dokter " +
            "left join (select no_rawat, no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=reg.no_rawat " +
            "left join pasien ibup on ibup.no_rkm_medis=pbb.no_rkm_medis_ibu " +
            "where reg.no_rawat=? or reg.no_rkm_medis=? " +
            "order by reg.tgl_registrasi desc, reg.jam_reg desc limit 1";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    data.noRawat = nz(rs.getString("no_rawat"));
                    data.noRm = nz(rs.getString("no_rkm_medis"));
                    data.nmPasien = nz(rs.getString("nm_pasien"));
                    data.nikPasien = nz(rs.getString("nik"));
                    data.nikIbu = nz(rs.getString("nik_ibu"));
                    data.idEncounter = nz(rs.getString("id_enc"));
                    data.idLokasi = nz(rs.getString("id_lok"));
                    data.nmPoli = nz(rs.getString("nm_poli"));
                    data.kdDokter = nz(rs.getString("kd_dokter"));
                    data.nmDokter = nz(rs.getString("nm_dokter"));
                    data.ktpPraktisi = nz(rs.getString("ktp_dokter"));

                    txtNoRawat.setText(data.noRawat);
                    txtNoRm.setText(data.noRm);
                    txtPasien.setText(data.nmPasien);
                    txtNik.setText(data.nikPasien);
                    txtEncounter.setText(data.idEncounter);
                    txtKtpDokter.setText(data.ktpPraktisi);
                    txtNmDokter.setText(data.nmDokter);
                    return true;
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi isiDataKunjungan: " + e);
        }
        return false;
    }

    private static void addRow(JPanel p, GridBagConstraints g, int row, String label, java.awt.Component comp) {
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        widget.Label l = new widget.Label();
        l.setText(label);
        l.setPreferredSize(new Dimension(175, 23));
        p.add(l, g);

        g.gridx = 1; g.weightx = 1.0;
        comp.setPreferredSize(new Dimension(380, 23));
        p.add(comp, g);
    }

    private static JPanel wrapCari(widget.TextBox box, widget.Button btn) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        p.setOpaque(false);
        p.add(box, BorderLayout.CENTER);
        p.add(btn, BorderLayout.EAST);
        return p;
    }

    private static JPanel pairBox(widget.TextBox left, int leftWidth, widget.TextBox right) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        p.setOpaque(false);
        left.setPreferredSize(new Dimension(leftWidth, 23));
        p.add(left, BorderLayout.WEST);
        p.add(right, BorderLayout.CENTER);
        return p;
    }

    private static void selectByPrefix(widget.ComboBox cb, String prefix) {
        for (int i = 0; i < cb.getItemCount(); i++) {
            String it = String.valueOf(cb.getItemAt(i));
            if ((prefix.isEmpty() && it.startsWith(" -")) || (!prefix.isEmpty() && it.startsWith(prefix + " "))) {
                cb.setSelectedIndex(i);
                return;
            }
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }
}
