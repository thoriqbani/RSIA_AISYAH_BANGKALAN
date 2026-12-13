package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper bersama untuk pengiriman data Skrining Hipotiroid Kongenital (SHK)
 * ke SATUSEHAT FHIR R4 (Use Case 10: SHK).
 * Mengirim ServiceRequest, Specimen (DBS), Observation (TSH, FT4, Kesimpulan),
 * dan DiagnosticReport secara idempoten dengan tracking pada tabel satu_sehat_shk.
 */
public class SatuSehatSHKHelper {

    public static class HasilKirimSHK {
        public boolean adaData = false;
        public boolean berhasil = false;
        public int totalResourceTerkirim = 0;
        public String idProcedure = "";
        public String idServiceRequest = "";
        public String idSpecimen = "";
        public String idObservationTsh = "";
        public String idObservationFt4 = "";
        public String idObservationKesimpulan = "";
        public String idDiagnosticReport = "";
        public String pesan = "";
    }

    public static void ensureTable(Connection koneksi) {
        String sql = "CREATE TABLE IF NOT EXISTS satu_sehat_shk (" +
            "no_rawat varchar(17) NOT NULL," +
            "tanggal datetime NOT NULL," +
            "id_procedure varchar(60) DEFAULT NULL," +
            "id_servicerequest varchar(60) DEFAULT NULL," +
            "id_specimen varchar(60) DEFAULT NULL," +
            "id_observation_tsh varchar(60) DEFAULT NULL," +
            "id_observation_ft4 varchar(60) DEFAULT NULL," +
            "id_observation_kesimpulan varchar(60) DEFAULT NULL," +
            "id_diagnosticreport varchar(60) DEFAULT NULL," +
            "status_kirim varchar(30) DEFAULT NULL," +
            "pesan_error text DEFAULT NULL," +
            "tgl_kirim datetime DEFAULT NULL," +
            "PRIMARY KEY (no_rawat, tanggal)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci";
        try (Statement st = koneksi.createStatement()) {
            st.execute(sql);
            try {
                st.execute("ALTER TABLE satu_sehat_shk ADD COLUMN id_procedure varchar(60) DEFAULT NULL AFTER tanggal");
            } catch (Exception ignored) {}
        } catch (Exception e) {
            System.out.println("Notif ensureTable satu_sehat_shk: " + e);
        }
    }

    public static HasilKirimSHK kirimSHK(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat,
            String tanggalFilter) {
        HasilKirimSHK hasil = new HasilKirimSHK();
        ensureTable(koneksi);

        try {
            if (link == null || link.trim().isEmpty()) {
                link = koneksiDB.URLFHIRSATUSEHAT();
            }

            String sql = "SELECT sh.no_rawat, sh.tanggal, sh.waktu_pengambilan, sh.kadar_tsh, sh.kadar_ft4, " +
                "sh.kesimpulan, sh.rekomendasi, sh.nip, reg.no_rkm_medis, ps.no_ktp AS nik_pasien, ps.nm_pasien, reg.kd_dokter, " +
                "ss.id_procedure, ss.id_servicerequest, ss.id_specimen, ss.id_observation_tsh, ss.id_observation_ft4, " +
                "ss.id_observation_kesimpulan, ss.id_diagnosticreport " +
                "FROM skrining_hipotiroid_kongenital sh " +
                "INNER JOIN reg_periksa reg ON sh.no_rawat=reg.no_rawat " +
                "INNER JOIN pasien ps ON reg.no_rkm_medis=ps.no_rkm_medis " +
                "LEFT JOIN satu_sehat_shk ss ON sh.no_rawat=ss.no_rawat AND sh.tanggal=ss.tanggal " +
                "WHERE sh.no_rawat=? " +
                (tanggalFilter != null && !tanggalFilter.trim().isEmpty() ? "AND sh.tanggal=? " : "") +
                "ORDER BY sh.tanggal DESC LIMIT 1";

            String tglShk = "", waktuPengambilan = "", kadarTsh = "", kadarFt4 = "";
            String kesimpulan = "", rekomendasi = "", nip = "", noRkmMedis = "", nikPasien = "", nmPasien = "", kdDokter = "";

            try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                if (tanggalFilter != null && !tanggalFilter.trim().isEmpty()) {
                    ps.setString(2, tanggalFilter);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        hasil.adaData = true;
                        tglShk = safe(rs.getString("tanggal"));
                        waktuPengambilan = safe(rs.getString("waktu_pengambilan"));
                        kadarTsh = safe(rs.getString("kadar_tsh"));
                        kadarFt4 = safe(rs.getString("kadar_ft4"));
                        kesimpulan = safe(rs.getString("kesimpulan"));
                        rekomendasi = safe(rs.getString("rekomendasi"));
                        nip = safe(rs.getString("nip"));
                        noRkmMedis = safe(rs.getString("no_rkm_medis"));
                        nikPasien = safe(rs.getString("nik_pasien"));
                        nmPasien = safe(rs.getString("nm_pasien"));
                        kdDokter = safe(rs.getString("kd_dokter"));

                        hasil.idProcedure = safe(rs.getString("id_procedure"));
                        hasil.idServiceRequest = safe(rs.getString("id_servicerequest"));
                        hasil.idSpecimen = safe(rs.getString("id_specimen"));
                        hasil.idObservationTsh = safe(rs.getString("id_observation_tsh"));
                        hasil.idObservationFt4 = safe(rs.getString("id_observation_ft4"));
                        hasil.idObservationKesimpulan = safe(rs.getString("id_observation_kesimpulan"));
                        hasil.idDiagnosticReport = safe(rs.getString("id_diagnosticreport"));
                    }
                }
            }

            if (!hasil.adaData) {
                hasil.pesan = "Data Skrining Hipotiroid Kongenital (SHK) belum diisi untuk " + noRawat;
                return hasil;
            }

            String idEncounter = safe(Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat));
            if (idEncounter.isEmpty() && !noRkmMedis.isEmpty()) {
                idEncounter = safe(Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRkmMedis));
            }
            if (idEncounter.isEmpty()) {
                hasil.pesan = "Encounter belum dikirim ke SATUSEHAT untuk No.Rawat " + noRawat;
                return hasil;
            }

            // Resolve Patient IHS (prioritaskan cache bayi baru lahir agar tidak gagal pada NIK lokal/kosong)
            String idPasien = "";
            if (!noRawat.isEmpty() || !noRkmMedis.isEmpty()) {
                idPasien = safe(Sequel.cariIsi(
                    "select ihs_bayi from satu_sehat_bayi_baru_lahir where (no_rawat=? or no_rawat=?) and ihs_bayi is not null and ihs_bayi<>'' limit 1",
                    noRawat.isEmpty() ? noRkmMedis : noRawat,
                    noRkmMedis.isEmpty() ? noRawat : noRkmMedis
                ));
            }
            if (idPasien.isEmpty()) {
                idPasien = safe(cekViaSatuSehat.resolvePatientIHS(noRawat, noRkmMedis, nikPasien, nmPasien));
            }
            if (idPasien.isEmpty()) {
                String detailErr = safe(cekViaSatuSehat.lastErrorCreatePatient);
                hasil.pesan = !detailErr.isEmpty()
                    ? detailErr
                    : "ID IHS Pasien tidak ditemukan (NIK: " + (nikPasien.isEmpty() ? "-" : nikPasien) + ")";
                simpanTracking(koneksi, noRawat, tglShk, hasil, "Gagal", hasil.pesan);
                return hasil;
            }

            // Resolve Practitioner IHS (coba petugas SHK dulu, fallback ke DPJP/dokter penanggung jawab)
            String idPraktisi = resolveIdPraktisi(Sequel, cekViaSatuSehat, nip, kdDokter);
            if (idPraktisi.isEmpty()) {
                hasil.pesan = "ID IHS Praktisi/Petugas tidak ditemukan";
                simpanTracking(koneksi, noRawat, tglShk, hasil, "Gagal", hasil.pesan);
                return hasil;
            }

            String tglIso = toIsoWib(tglShk);
            String orgId = koneksiDB.IDSATUSEHAT();
            String token = api.TokenSatuSehat();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + token);

            StringBuilder errBuf = new StringBuilder();

            // 0. Procedure SHK (SNOMED 400984005 - Congenital hypothyroidism screening test)
            if (hasil.idProcedure.isEmpty()) {
                String procPayload = "{" +
                    "\"resourceType\": \"Procedure\"," +
                    "\"status\": \"completed\"," +
                    "\"category\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"103693007\",\"display\": \"Diagnostic procedure\"}],\"text\": \"Diagnostic procedure\"}," +
                    "\"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"400984005\",\"display\": \"Congenital hypothyroidism screening test\"}]}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + escapeJson(nmPasien) + "\"}," +
                    "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                    "\"performedPeriod\": {\"start\": \"" + tglIso + "\",\"end\": \"" + tglIso + "\"}," +
                    "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + idPraktisi + "\"}}]" +
                "}";
                String idProc = postFhir(api, mapper, headers, link + "/Procedure", procPayload, errBuf);
                if (!idProc.isEmpty()) {
                    hasil.idProcedure = idProc;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 1. ServiceRequest (Permintaan Skrining SHK - LOINC 29575-8 sesuai Playbook Neonatus)
            if (hasil.idServiceRequest.isEmpty()) {
                String srPayload = "{" +
                    "\"resourceType\": \"ServiceRequest\"," +
                    "\"identifier\": [{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\"," +
                        "\"value\": \"SHK-" + escapeJson(noRawat) + "-" + tglIso.substring(0, 10) + "\"" +
                    "}]," +
                    "\"status\": \"active\"," +
                    "\"intent\": \"original-order\"," +
                    "\"priority\": \"routine\"," +
                    "\"category\": [{" +
                        "\"coding\": [{" +
                            "\"system\": \"http://snomed.info/sct\"," +
                            "\"code\": \"108252007\"," +
                            "\"display\": \"Laboratory procedure\"" +
                        "}]" +
                    "}]," +
                    "\"code\": {" +
                        "\"coding\": [{" +
                            "\"system\": \"http://loinc.org\"," +
                            "\"code\": \"29575-8\"," +
                            "\"display\": \"Thyrotropin [Units/volume] in DBS\"" +
                        "}]," +
                        "\"text\": \"Skrining Hipotiroid Kongenital (SHK)\"" +
                    "}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + escapeJson(nmPasien) + "\"}," +
                    "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                    "\"occurrenceDateTime\": \"" + tglIso + "\"," +
                    "\"authoredOn\": \"" + tglIso + "\"," +
                    "\"requester\": {\"reference\": \"Practitioner/" + idPraktisi + "\"}," +
                    "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
                    "\"reasonCode\": [{\"coding\": [{\"system\": \"http://hl7.org/fhir/sid/icd-10\",\"code\": \"Z13.7\",\"display\": \"Special screening examination for congenital malformations, deformations and chromosomal abnormalities\"}]}]" +
                    (!hasil.idProcedure.isEmpty() ? ",\"supportingInfo\": [{\"reference\": \"Procedure/" + hasil.idProcedure + "\",\"display\": \"Prosedur SHK\"}]" : "") +
                "}";
                String idSr = postFhir(api, mapper, headers, link + "/ServiceRequest", srPayload, errBuf);
                if (!idSr.isEmpty()) {
                    hasil.idServiceRequest = idSr;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 2. Specimen (Sampel Darah Tumit / Dried Blood Spot)
            if (hasil.idSpecimen.isEmpty() && !hasil.idServiceRequest.isEmpty()) {
                String spPayload = "{" +
                    "\"resourceType\": \"Specimen\"," +
                    "\"identifier\": [{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/specimen/" + orgId + "\"," +
                        "\"value\": \"DBS-" + escapeJson(noRawat) + "-" + tglIso.substring(0, 10) + "\"," +
                        "\"assigner\": {\"reference\": \"Organization/" + orgId + "\"}" +
                    "}]," +
                    "\"status\": \"available\"," +
                    "\"type\": {" +
                        "\"coding\": [{" +
                            "\"system\": \"http://snomed.info/sct\"," +
                            "\"code\": \"119294007\"," +
                            "\"display\": \"Dried blood specimen\"" +
                        "}]," +
                        "\"text\": \"Dried Blood Spot (DBS) Darah Tumit Bayi\"" +
                    "}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + escapeJson(nmPasien) + "\"}," +
                    "\"request\": [{\"reference\": \"ServiceRequest/" + hasil.idServiceRequest + "\"}]," +
                    "\"collection\": {" +
                        "\"collector\": {\"reference\": \"Practitioner/" + idPraktisi + "\"}," +
                        "\"collectedDateTime\": \"" + tglIso + "\"," +
                        "\"bodySite\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"76853006\",\"display\": \"Heel structure\"}]}," +
                        "\"method\": {" +
                            "\"coding\": [{" +
                                "\"system\": \"http://snomed.info/sct\"," +
                                "\"code\": \"82078001\"," +
                                "\"display\": \"Collection of blood specimen for laboratory\"" +
                            "}]," +
                            (waktuPengambilan.isEmpty() ? "" : "\"text\": \"Pengambilan " + escapeJson(waktuPengambilan) + "\"") +
                        "}" +
                    "}," +
                    "\"receivedTime\": \"" + tglIso + "\"" +
                "}";
                // Bersihkan koma trailing jika text kosong
                spPayload = spPayload.replace(",}", "}");
                String idSp = postFhir(api, mapper, headers, link + "/Specimen", spPayload, errBuf);
                if (!idSp.isEmpty()) {
                    hasil.idSpecimen = idSp;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 3. Observation - Kadar TSH DBS (LOINC 29575-8 sesuai Playbook Neonatus)
            Double tshVal = parseNumeric(kadarTsh);
            if (hasil.idObservationTsh.isEmpty() && tshVal != null) {
                String obsTshPayload = buildLabObservationJson(
                    idPasien, idEncounter, idPraktisi,
                    hasil.idServiceRequest, hasil.idSpecimen,
                    "29575-8", "Thyrotropin [Units/volume] in DBS",
                    "Kadar TSH DBS (Skrining Hipotiroid Kongenital)",
                    tglIso,
                    "\"valueQuantity\": {\"value\": " + tshVal + ", \"unit\": \"m[IU]/L\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"m[IU]/L\"}",
                    ""
                );
                String idObsTsh = postFhir(api, mapper, headers, link + "/Observation", obsTshPayload, errBuf);
                if (!idObsTsh.isEmpty()) {
                    hasil.idObservationTsh = idObsTsh;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 4. Observation - Kadar FT4 (LOINC 3024-7, opsional jika terisi)
            Double ft4Val = parseNumeric(kadarFt4);
            if (hasil.idObservationFt4.isEmpty() && ft4Val != null) {
                String obsFt4Payload = buildLabObservationJson(
                    idPasien, idEncounter, idPraktisi,
                    hasil.idServiceRequest, hasil.idSpecimen,
                    "3024-7", "Thyroxine (T4) free [Mass/volume] in Serum or Plasma",
                    "Kadar FT4 (Skrining Hipotiroid Kongenital)",
                    tglIso,
                    "\"valueQuantity\": {\"value\": " + ft4Val + ", \"unit\": \"ng/dL\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"ng/dL\"}",
                    ""
                );
                String idObsFt4 = postFhir(api, mapper, headers, link + "/Observation", obsFt4Payload, errBuf);
                if (!idObsFt4.isEmpty()) {
                    hasil.idObservationFt4 = idObsFt4;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 5. Observation - Kesimpulan SHK (LOINC 57740-3)
            if (hasil.idObservationKesimpulan.isEmpty() && !kesimpulan.isEmpty()) {
                String obsKesPayload = buildLabObservationJson(
                    idPasien, idEncounter, idPraktisi,
                    hasil.idServiceRequest, hasil.idSpecimen,
                    "57740-3", "Newborn screening panel - Dried blood spot",
                    "Kesimpulan Skrining Hipotiroid Kongenital",
                    tglIso,
                    "\"valueString\": \"" + escapeJson(kesimpulan) + "\"",
                    rekomendasi
                );
                String idObsKes = postFhir(api, mapper, headers, link + "/Observation", obsKesPayload, errBuf);
                if (!idObsKes.isEmpty()) {
                    hasil.idObservationKesimpulan = idObsKes;
                    hasil.totalResourceTerkirim++;
                }
            }

            // 6. DiagnosticReport (Laporan Hasil SHK)
            List<String> resultRefs = new ArrayList<>();
            if (!hasil.idObservationTsh.isEmpty()) resultRefs.add("{\"reference\": \"Observation/" + hasil.idObservationTsh + "\"}");
            if (!hasil.idObservationFt4.isEmpty()) resultRefs.add("{\"reference\": \"Observation/" + hasil.idObservationFt4 + "\"}");
            if (!hasil.idObservationKesimpulan.isEmpty()) resultRefs.add("{\"reference\": \"Observation/" + hasil.idObservationKesimpulan + "\"}");

            if (hasil.idDiagnosticReport.isEmpty() && !resultRefs.isEmpty()) {
                String conclusionText = kesimpulan + (!rekomendasi.isEmpty() ? (kesimpulan.isEmpty() ? "" : " | ") + "Rekomendasi: " + rekomendasi : "");
                String drPayload = "{" +
                    "\"resourceType\": \"DiagnosticReport\"," +
                    "\"identifier\": [{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/diagnostic/" + orgId + "/lab\"," +
                        "\"use\": \"official\"," +
                        "\"value\": \"DR-SHK-" + escapeJson(noRawat) + "-" + tglIso.substring(0, 10) + "\"" +
                    "}]," +
                    "\"status\": \"final\"," +
                    "\"category\": [{" +
                        "\"coding\": [{" +
                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0074\"," +
                            "\"code\": \"CH\"," +
                            "\"display\": \"Chemistry\"" +
                        "}]" +
                    "}]," +
                    "\"code\": {" +
                        "\"coding\": [{" +
                            "\"system\": \"http://loinc.org\"," +
                            "\"code\": \"29575-8\"," +
                            "\"display\": \"Thyrotropin [Units/volume] in DBS\"" +
                        "}]," +
                        "\"text\": \"Laporan Skrining Hipotiroid Kongenital (SHK)\"" +
                    "}," +
                    "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                    "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                    "\"effectiveDateTime\": \"" + tglIso + "\"," +
                    "\"issued\": \"" + tglIso + "\"," +
                    "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
                    (!hasil.idServiceRequest.isEmpty() ? "\"basedOn\": [{\"reference\": \"ServiceRequest/" + hasil.idServiceRequest + "\"}]," : "") +
                    (!hasil.idSpecimen.isEmpty() ? "\"specimen\": [{\"reference\": \"Specimen/" + hasil.idSpecimen + "\"}]," : "") +
                    "\"result\": [" + String.join(",", resultRefs) + "]" +
                    (!conclusionText.isEmpty() ? ",\"conclusion\": \"" + escapeJson(conclusionText) + "\"" : "") +
                "}";
                String idDr = postFhir(api, mapper, headers, link + "/DiagnosticReport", drPayload, errBuf);
                if (!idDr.isEmpty()) {
                    hasil.idDiagnosticReport = idDr;
                    hasil.totalResourceTerkirim++;
                }
            }

            boolean lengkap = !hasil.idProcedure.isEmpty() && !hasil.idServiceRequest.isEmpty()
                && !hasil.idSpecimen.isEmpty() && !hasil.idDiagnosticReport.isEmpty();
            hasil.berhasil = lengkap || hasil.totalResourceTerkirim > 0;
            String statusSimpan = lengkap ? "Terkirim Lengkap" : (hasil.berhasil ? "Terkirim Sebagian" : "Gagal");
            hasil.pesan = errBuf.length() > 0 ? errBuf.toString() : statusSimpan;

            simpanTracking(koneksi, noRawat, tglShk, hasil, statusSimpan, errBuf.toString());
        } catch (Exception e) {
            hasil.pesan = "Error kirimSHK: " + e.getMessage();
            System.out.println("Error SatuSehatSHKHelper.kirimSHK: " + e);
        }

        return hasil;
    }

    private static String buildLabObservationJson(
            String idPasien,
            String idEncounter,
            String idPraktisi,
            String idServiceRequest,
            String idSpecimen,
            String kodeLoinc,
            String displayLoinc,
            String textCode,
            String tglIso,
            String valueJson,
            String noteText) {
        return "{" +
            "\"resourceType\": \"Observation\"," +
            "\"status\": \"final\"," +
            "\"category\": [{" +
                "\"coding\": [{" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                    "\"code\": \"laboratory\"," +
                    "\"display\": \"Laboratory\"" +
                "}]" +
            "}]," +
            "\"code\": {" +
                "\"coding\": [{" +
                    "\"system\": \"http://loinc.org\"," +
                    "\"code\": \"" + kodeLoinc + "\"," +
                    "\"display\": \"" + displayLoinc + "\"" +
                "}]," +
                "\"text\": \"" + escapeJson(textCode) + "\"" +
            "}," +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\": \"" + tglIso + "\"," +
            "\"issued\": \"" + tglIso + "\"," +
            "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
            (!idServiceRequest.isEmpty() ? "\"basedOn\": [{\"reference\": \"ServiceRequest/" + idServiceRequest + "\"}]," : "") +
            (!idSpecimen.isEmpty() ? "\"specimen\": {\"reference\": \"Specimen/" + idSpecimen + "\"}," : "") +
            valueJson +
            (!noteText.isEmpty() ? ",\"note\": [{\"text\": \"" + escapeJson(noteText) + "\"}]" : "") +
        "}";
    }

    private static String postFhir(
            ApiSatuSehat api,
            ObjectMapper mapper,
            HttpHeaders headers,
            String url,
            String payload,
            StringBuilder errBuf) {
        try {
            HttpEntity<String> requestEntity = new HttpEntity<>(payload, headers);
            String responseBody = api.getRest().exchange(url, HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseBody);
            return safe(rootNode.path("id").asText());
        } catch (HttpStatusCodeException ex) {
            String err = "HTTP " + ex.getStatusCode() + " (" + url + "): " + ex.getResponseBodyAsString();
            System.out.println("Error SATUSEHAT SHK: " + err);
            if (errBuf.length() > 0) errBuf.append(" | ");
            errBuf.append(err);
        } catch (Exception ex) {
            String err = "Error (" + url + "): " + ex.getMessage();
            System.out.println("Error SATUSEHAT SHK: " + err);
            if (errBuf.length() > 0) errBuf.append(" | ");
            errBuf.append(err);
        }
        return "";
    }

    private static void simpanTracking(
            Connection koneksi,
            String noRawat,
            String tglShk,
            HasilKirimSHK hasil,
            String statusKirim,
            String pesanError) {
        String sql = "REPLACE INTO satu_sehat_shk " +
            "(no_rawat, tanggal, id_procedure, id_servicerequest, id_specimen, id_observation_tsh, id_observation_ft4, " +
            "id_observation_kesimpulan, id_diagnosticreport, status_kirim, pesan_error, tgl_kirim) " +
            "VALUES (?,?,?,?,?,?,?,?,?,?,?,NOW())";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            ps.setString(2, tglShk);
            ps.setString(3, emptyToNull(hasil.idProcedure));
            ps.setString(4, emptyToNull(hasil.idServiceRequest));
            ps.setString(5, emptyToNull(hasil.idSpecimen));
            ps.setString(6, emptyToNull(hasil.idObservationTsh));
            ps.setString(7, emptyToNull(hasil.idObservationFt4));
            ps.setString(8, emptyToNull(hasil.idObservationKesimpulan));
            ps.setString(9, emptyToNull(hasil.idDiagnosticReport));
            ps.setString(10, statusKirim);
            ps.setString(11, pesanError != null && pesanError.length() > 1000 ? pesanError.substring(0, 1000) : emptyToNull(pesanError));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpanTracking satu_sehat_shk: " + e);
        }
    }

    private static String resolveIdPraktisi(sekuel Sequel, SatuSehatCekNIK cekViaSatuSehat, String nip, String kdDokter) {
        if (!nip.isEmpty()) {
            String nikPetugas = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=?", nip));
            if (!nikPetugas.isEmpty()) {
                String idPetugas = safe(cekViaSatuSehat.tampilIDParktisi(nikPetugas));
                if (!idPetugas.isEmpty()) {
                    return idPetugas;
                }
            }
        }
        if (!kdDokter.isEmpty()) {
            String nikDokter = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter));
            if (!nikDokter.isEmpty()) {
                String idDokter = safe(cekViaSatuSehat.tampilIDParktisi(nikDokter));
                if (!idDokter.isEmpty()) {
                    return idDokter;
                }
            }
            String idMap = safe(Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter));
            if (!idMap.isEmpty()) {
                return idMap;
            }
        }
        return "";
    }

    private static String toIsoWib(String dtStr) {
        Date now = new Date(System.currentTimeMillis() - 15000);
        Date parsed = null;
        if (dtStr != null && !dtStr.trim().isEmpty()) {
            try {
                parsed = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(dtStr.split("\\.")[0].trim());
            } catch (Exception e1) {
                try {
                    parsed = new SimpleDateFormat("yyyy-MM-dd").parse(dtStr.trim());
                } catch (Exception ignored) {}
            }
        }
        if (parsed == null || parsed.after(now)) {
            parsed = now;
        }
        SimpleDateFormat sdfIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
        sdfIso.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        return sdfIso.format(parsed);
    }

    private static Double parseNumeric(String raw) {
        if (raw == null) return null;
        String clean = raw.trim().replace(",", ".");
        if (clean.isEmpty() || clean.equals("-")) return null;
        Matcher m = Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(clean);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ");
    }
}
