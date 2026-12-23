package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * Helper bersama untuk menyusun payload dan melengkapi relasi resource Radiologi SATUSEHAT
 * (ServiceRequest, ImagingStudy, Observation, DiagnosticReport) serta resolusi data Orthanc/SIMRS.
 */
final class SatuSehatRadiologiHelper {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SatuSehatRadiologiHelper() {}

    static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    static String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\r\n", "<br>")
                    .replace("\r", "<br>")
                    .replace("\n", "<br>")
                    .replace("\t", " ");
    }

    static String formatIsoWib(String tglJam) {
        String clean = nz(tglJam);
        if (clean.length() >= 19) {
            return clean.substring(0, 10) + "T" + clean.substring(11, 19) + "+07:00";
        } else if (clean.length() >= 10) {
            return clean.substring(0, 10) + "T08:00:00+07:00";
        }
        return new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + "T08:00:00+07:00";
    }

    static String[] resolveRadiologiCoding(Connection koneksi, String kdJenisPrw, String nmPerawatan) {
        String system = "";
        String code = "";
        String display = "";
        if (!nz(kdJenisPrw).isEmpty()) {
            try (PreparedStatement psMap = koneksi.prepareStatement(
                    "select system, code, display from satu_sehat_mapping_radiologi where kd_jenis_prw=? limit 1")) {
                psMap.setString(1, kdJenisPrw);
                try (ResultSet rsMap = psMap.executeQuery()) {
                    if (rsMap.next()) {
                        system = nz(rsMap.getString("system"));
                        code = nz(rsMap.getString("code"));
                        display = nz(rsMap.getString("display"));
                    }
                }
            } catch (Exception e) {
                System.out.println("Notif resolveRadiologiCoding: " + e);
            }
        }
        if (code.isEmpty()) {
            String upper = nz(nmPerawatan).toUpperCase();
            system = "http://loinc.org";
            if (upper.contains("USG") || upper.contains("SONO")) {
                code = "11525-3";
                display = "US Pelvis";
            } else {
                code = "36643-5";
                display = "XR Chest 2 Views";
            }
        }
        return new String[]{system, code, display};
    }

    static String[] resolveDokterIhs(Connection koneksi, SatuSehatCekNIK cekViaSatuSehat, String noRawat, String noOrder) {
        String ktpDokter = "";
        String nmDokter = "";
        try {
            if (!nz(noOrder).isEmpty()) {
                try (PreparedStatement psDok = koneksi.prepareStatement(
                        "select pegawai.no_ktp, pegawai.nama from permintaan_radiologi " +
                        "inner join pegawai on permintaan_radiologi.dokter_perujuk=pegawai.nik " +
                        "where permintaan_radiologi.noorder=? limit 1")) {
                    psDok.setString(1, noOrder);
                    try (ResultSet rsDok = psDok.executeQuery()) {
                        if (rsDok.next()) {
                            ktpDokter = nz(rsDok.getString("no_ktp"));
                            nmDokter = nz(rsDok.getString("nama"));
                        }
                    }
                }
            }
            if (ktpDokter.isEmpty()) {
                try (PreparedStatement psPeriksa = koneksi.prepareStatement(
                        "select pegawai.no_ktp, pegawai.nama from periksa_radiologi " +
                        "inner join pegawai on periksa_radiologi.kd_dokter=pegawai.nik " +
                        "where periksa_radiologi.no_rawat=? order by periksa_radiologi.tgl_periksa desc, periksa_radiologi.jam desc limit 1")) {
                    psPeriksa.setString(1, noRawat);
                    try (ResultSet rsPeriksa = psPeriksa.executeQuery()) {
                        if (rsPeriksa.next()) {
                            ktpDokter = nz(rsPeriksa.getString("no_ktp"));
                            nmDokter = nz(rsPeriksa.getString("nama"));
                        }
                    }
                }
            }
            if (ktpDokter.isEmpty()) {
                try (PreparedStatement psDokUsg = koneksi.prepareStatement(
                        "select pegawai.no_ktp, pegawai.nama from hasil_pemeriksaan_usg " +
                        "inner join pegawai on hasil_pemeriksaan_usg.kd_dokter=pegawai.nik " +
                        "where hasil_pemeriksaan_usg.no_rawat=? limit 1")) {
                    psDokUsg.setString(1, noRawat);
                    try (ResultSet rsDokUsg = psDokUsg.executeQuery()) {
                        if (rsDokUsg.next()) {
                            ktpDokter = nz(rsDokUsg.getString("no_ktp"));
                            nmDokter = nz(rsDokUsg.getString("nama"));
                        }
                    }
                }
            }
            if (ktpDokter.isEmpty()) {
                try (PreparedStatement psReg = koneksi.prepareStatement(
                        "select pegawai.no_ktp, pegawai.nama from reg_periksa " +
                        "inner join pegawai on reg_periksa.kd_dokter=pegawai.nik " +
                        "where reg_periksa.no_rawat=? limit 1")) {
                    psReg.setString(1, noRawat);
                    try (ResultSet rsReg = psReg.executeQuery()) {
                        if (rsReg.next()) {
                            ktpDokter = nz(rsReg.getString("no_ktp"));
                            nmDokter = nz(rsReg.getString("nama"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notif resolveDokterIhs: " + e);
        }
        String idDokter = ktpDokter.isEmpty() ? "" : nz(cekViaSatuSehat.tampilIDParktisi(ktpDokter));
        return new String[]{idDokter, nmDokter};
    }

    static String resolveDiagnosaKlinis(sekuel Sequel, String noRawat, String noOrder, String fallback) {
        String diag = "";
        if (!nz(noOrder).isEmpty()) {
            diag = nz(Sequel.cariIsi("select diagnosa_klinis from permintaan_radiologi where noorder=? limit 1", noOrder));
        }
        if (diag.isEmpty()) {
            diag = nz(Sequel.cariIsi("select diagnosa_klinis from hasil_pemeriksaan_usg where no_rawat=? limit 1", noRawat));
        }
        return diag.isEmpty() ? nz(fallback) : diag;
    }

    static String resolveHasilBacaan(Connection koneksi, sekuel Sequel, String noRawat, String nmPerawatan) {
        String hasil = "";
        try {
            try (PreparedStatement psUsg = koneksi.prepareStatement(
                    "select diagnosa_klinis, usiakehamilanhpht, janin, jumlahjanin, letakjanin, presentasi, frekuensi_hr, " +
                    "tafsiran_berat_janin, plasenta_berimplatansi, jumlah_air_ketuban, kesimpulan " +
                    "from hasil_pemeriksaan_usg where no_rawat=? limit 1")) {
                psUsg.setString(1, noRawat);
                try (ResultSet rsUsg = psUsg.executeQuery()) {
                    if (rsUsg.next()) {
                        StringBuilder sb = new StringBuilder();
                        appendIfPresent(sb, "Diagnosa Klinis", rsUsg.getString("diagnosa_klinis"));
                        appendIfPresent(sb, "Usia Kehamilan", rsUsg.getString("usiakehamilanhpht"));
                        appendIfPresent(sb, "Janin", rsUsg.getString("janin"));
                        appendIfPresent(sb, "Jumlah Janin", rsUsg.getString("jumlahjanin"));
                        appendIfPresent(sb, "Letak Janin", rsUsg.getString("letakjanin"));
                        appendIfPresent(sb, "Presentasi", rsUsg.getString("presentasi"));
                        appendIfPresent(sb, "DJJ", rsUsg.getString("frekuensi_hr"));
                        appendIfPresent(sb, "TBJ", rsUsg.getString("tafsiran_berat_janin"));
                        appendIfPresent(sb, "Plasenta", rsUsg.getString("plasenta_berimplatansi"));
                        appendIfPresent(sb, "Air Ketuban", rsUsg.getString("jumlah_air_ketuban"));
                        appendIfPresent(sb, "Kesimpulan", rsUsg.getString("kesimpulan"));
                        hasil = sb.toString().trim();
                    }
                }
            }
            if (hasil.isEmpty()) {
                hasil = nz(Sequel.cariIsi("select hasil from hasil_radiologi where no_rawat=? order by tgl_periksa desc, jam desc limit 1", noRawat));
            }
            if (hasil.isEmpty()) {
                hasil = nz(Sequel.cariIsi("select concat_ws('; ', nullif(pemeriksaan,''), nullif(penilaian,'')) from pemeriksaan_ralan where no_rawat=? order by tgl_perawatan desc, jam_rawat desc limit 1", noRawat));
            }
            if (hasil.isEmpty()) {
                hasil = nz(Sequel.cariIsi("select concat_ws('; ', nullif(pemeriksaan,''), nullif(penilaian,'')) from pemeriksaan_ranap where no_rawat=? order by tgl_perawatan desc, jam_rawat desc limit 1", noRawat));
            }
        } catch (Exception e) {
            System.out.println("Notif resolveHasilBacaan: " + e);
        }
        if (hasil.isEmpty()) {
            hasil = "Hasil pemeriksaan " + (nz(nmPerawatan).isEmpty() ? "Radiologi/USG" : nz(nmPerawatan)) + " selesai (terlampir pada ImagingStudy)";
        }
        return hasil;
    }

    private static void appendIfPresent(StringBuilder sb, String label, String val) {
        String clean = nz(val);
        if (!clean.isEmpty() && !clean.equals("-")) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(label).append(": ").append(clean);
        }
    }

    /**
     * Mengambil informasi pemeriksaan radiologi/USG dari SIMRS berdasarkan no_rawat:
     * [0]=noOrder, [1]=kdJenisPrw, [2]=nmPerawatan, [3]=tglPeriksa
     */
    static String[] resolvePemeriksaanInfo(Connection koneksi, String noRawat) {
        String noOrder = "";
        String kdJenisPrw = "";
        String nmPerawatan = "";
        String tglPeriksa = "";
        try {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select pr.noorder, ppr.kd_jenis_prw, jpr.nm_perawatan, " +
                    "concat(if(pr.tgl_hasil='0000-00-00',pr.tgl_permintaan,pr.tgl_hasil),' ',if(pr.jam_hasil='00:00:00',pr.jam_permintaan,pr.jam_hasil)) as tgl " +
                    "from permintaan_radiologi pr " +
                    "inner join permintaan_pemeriksaan_radiologi ppr on pr.noorder=ppr.noorder " +
                    "left join jns_perawatan_radiologi jpr on ppr.kd_jenis_prw=jpr.kd_jenis_prw " +
                    "where pr.no_rawat=? order by pr.tgl_permintaan desc, pr.jam_permintaan desc limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        noOrder = nz(rs.getString("noorder"));
                        kdJenisPrw = nz(rs.getString("kd_jenis_prw"));
                        nmPerawatan = nz(rs.getString("nm_perawatan"));
                        tglPeriksa = nz(rs.getString("tgl"));
                    }
                }
            }
            if (kdJenisPrw.isEmpty()) {
                try (PreparedStatement ps = koneksi.prepareStatement(
                        "select p.kd_jenis_prw, jpr.nm_perawatan, concat(p.tgl_periksa,' ',p.jam) as tgl " +
                        "from periksa_radiologi p left join jns_perawatan_radiologi jpr on p.kd_jenis_prw=jpr.kd_jenis_prw " +
                        "where p.no_rawat=? order by p.tgl_periksa desc, p.jam desc limit 1")) {
                    ps.setString(1, noRawat);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            kdJenisPrw = nz(rs.getString("kd_jenis_prw"));
                            nmPerawatan = nz(rs.getString("nm_perawatan"));
                            tglPeriksa = nz(rs.getString("tgl"));
                        }
                    }
                }
            }
            if (kdJenisPrw.isEmpty()) {
                try (PreparedStatement ps = koneksi.prepareStatement(
                        "select date_format(tanggal,'%Y-%m-%d %H:%i:%s') as tgl from hasil_pemeriksaan_usg where no_rawat=? limit 1")) {
                    ps.setString(1, noRawat);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            kdJenisPrw = "USG-ANC";
                            nmPerawatan = "USG Kebidanan / ANC";
                            tglPeriksa = nz(rs.getString("tgl"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notif resolvePemeriksaanInfo: " + e);
        }
        if (kdJenisPrw.isEmpty()) {
            kdJenisPrw = "USG-ANC";
        }
        if (nmPerawatan.isEmpty()) {
            nmPerawatan = "Pemeriksaan Radiologi/USG";
        }
        return new String[]{noOrder, kdJenisPrw, nmPerawatan, tglPeriksa};
    }

    static List<String> getDistinctImagingStudyIds(Connection koneksi, String noRawat, String fallbackImagingStudyId) {
        Set<String> ids = new LinkedHashSet<>();
        if (!nz(fallbackImagingStudyId).isEmpty()) {
            ids.add(nz(fallbackImagingStudyId));
        }
        if (!nz(noRawat).isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select id_imagingstudy from satu_sehat_imagingstudy where no_rawat=? and ifnull(id_imagingstudy,'')<>''")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String id = nz(rs.getString(1));
                        if (!id.isEmpty()) {
                            ids.add(id);
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("Notif getDistinctImagingStudyIds: " + e);
            }
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select id_imagingstudy from satu_sehat_radiologi_usg where no_rawat=? and ifnull(id_imagingstudy,'')<>''")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String id = nz(rs.getString(1));
                        if (!id.isEmpty()) {
                            ids.add(id);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return new ArrayList<>(ids);
    }

    static String lookupServiceRequestId(sekuel Sequel, String noRawat, String noOrder, String kdJenisPrw) {
        String id = "";
        if (!nz(noOrder).isEmpty() && !nz(kdJenisPrw).isEmpty()) {
            id = nz(Sequel.cariIsi("select id_servicerequest from satu_sehat_servicerequest_radiologi where noorder=? and kd_jenis_prw=? limit 1", noOrder, kdJenisPrw));
        }
        if (id.isEmpty() && !nz(noRawat).isEmpty() && !nz(kdJenisPrw).isEmpty()) {
            id = nz(Sequel.cariIsi("select id_servicerequest from satu_sehat_radiologi_usg where no_rawat=? and kd_jenis_prw=? limit 1", noRawat, kdJenisPrw));
        }
        if (id.isEmpty() && !nz(noRawat).isEmpty()) {
            id = nz(Sequel.cariIsi("select id_servicerequest from satu_sehat_radiologi_usg where no_rawat=? and ifnull(id_servicerequest,'')<>'' limit 1", noRawat));
        }
        return id;
    }

    static String buildServiceRequestJson(
            String orgId, String acsnValue, String[] coding, String nmPerawatan,
            String idPatient, String idEncounter, String nmPasien, String noRm, String noRawat,
            String authoredIso, String idDokter, String nmDokter, String diagnosaKlinis) {
        return "{" +
            "\"resourceType\":\"ServiceRequest\"," +
            "\"identifier\":[" +
                "{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\",\"value\":\"" + escapeJson(acsnValue) + "\"}," +
                "{\"system\":\"http://sys-ids.kemkes.go.id/acsn/" + orgId + "\",\"value\":\"" + escapeJson(acsnValue) + "\"}" +
            "]," +
            "\"status\":\"active\"," +
            "\"intent\":\"order\"," +
            "\"priority\":\"routine\"," +
            "\"occurrenceDateTime\":\"" + authoredIso + "\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"363679005\",\"display\":\"Imaging\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + escapeJson(coding[0]) + "\",\"code\":\"" + escapeJson(coding[1]) + "\",\"display\":\"" + escapeJson(coding[2]) + "\"}],\"text\":\"" + escapeJson(nmPerawatan) + "\"}," +
            "\"subject\":{\"reference\":\"Patient/" + idPatient + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\",\"display\":\"Permintaan " + escapeJson(nmPerawatan) + " atas nama pasien " + escapeJson(nmPasien) + " No.RM " + escapeJson(noRm) + " No.Rawat " + escapeJson(noRawat) + "\"}," +
            "\"authoredOn\":\"" + authoredIso + "\"," +
            "\"requester\":{\"reference\":\"Practitioner/" + idDokter + "\",\"display\":\"" + escapeJson(nmDokter) + "\"}," +
            "\"performer\":[{\"reference\":\"Organization/" + orgId + "\",\"display\":\"Ruang Radiologi/USG\"}]," +
            "\"reasonCode\":[{\"text\":\"" + escapeJson(diagnosaKlinis) + "\"}]" +
        "}";
    }

    static String buildImagingStudyJson(
            String existingId, String idServiceRequest, String idPatient, String idEncounter,
            String startedTime, int instanceCount, String studyUidValue, String orgId, String acsnValue,
            String modality, String seriesUidValue, String instanceJson, String endpointId) {
        return "{" +
            "\"resourceType\":\"ImagingStudy\"," +
            (nz(existingId).isEmpty() ? "" : "\"id\":\"" + nz(existingId) + "\",") +
            "\"status\":\"available\"," +
            (nz(idServiceRequest).isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"ServiceRequest/" + nz(idServiceRequest) + "\"}],") +
            "\"subject\":{\"reference\":\"Patient/" + idPatient + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"started\":\"" + startedTime + "\"," +
            "\"description\":\"" + escapeJson(modality + " - " + acsnValue) + "\"," +
            (nz(endpointId).isEmpty() ? "" : "\"endpoint\":[{\"reference\":\"Endpoint/" + nz(endpointId) + "\"}],") +
            "\"numberOfSeries\":1," +
            "\"numberOfInstances\":" + instanceCount + "," +
            "\"identifier\":[" +
                "{\"system\":\"urn:dicom:uid\",\"value\":\"" + escapeJson(studyUidValue) + "\"}," +
                "{\"system\":\"http://sys-ids.kemkes.go.id/acsn/" + orgId + "\",\"value\":\"" + escapeJson(acsnValue) + "\"}" +
            "]," +
            "\"modality\":[{" +
                "\"system\":\"http://dicom.nema.org/resources/ontology/DCM\"," +
                "\"code\":\"" + escapeJson(modality) + "\"" +
            "}]," +
            "\"series\":[{" +
                "\"uid\":\"" + escapeJson(seriesUidValue) + "\"," +
                "\"number\":1," +
                "\"modality\":{" +
                    "\"system\":\"http://dicom.nema.org/resources/ontology/DCM\"," +
                    "\"code\":\"" + escapeJson(modality) + "\"" +
                "}," +
                "\"instance\":[" + instanceJson + "]" +
            "}]" +
        "}";
    }

    static String buildObservationRadiologiJson(
            String existingId, String orgId, String acsnValue, String[] coding,
            String idPatient, String idDokter, String idEncounter, String displayEncounter,
            String idServiceRequest, String idImagingStudy, String idSpecimen, String idDevice,
            String authoredIso, String hasilBacaan) {
        return "{" +
            "\"resourceType\":\"Observation\"," +
            (nz(existingId).isEmpty() ? "" : "\"id\":\"" + nz(existingId) + "\",") +
            "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/observation/" + orgId + "\",\"value\":\"" + escapeJson(acsnValue) + "\"}]," +
            "\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"imaging\",\"display\":\"Imaging\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + escapeJson(coding[0]) + "\",\"code\":\"" + escapeJson(coding[1]) + "\",\"display\":\"" + escapeJson(coding[2]) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPatient + "\"}," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idDokter + "\"}]," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\",\"display\":\"" + escapeJson(displayEncounter) + "\"}," +
            (nz(idServiceRequest).isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"ServiceRequest/" + nz(idServiceRequest) + "\"}],") +
            (nz(idImagingStudy).isEmpty() ? "" : "\"partOf\":[{\"reference\":\"ImagingStudy/" + nz(idImagingStudy) + "\"}],") +
            (nz(idSpecimen).isEmpty() ? "" : "\"specimen\":{\"reference\":\"Specimen/" + nz(idSpecimen) + "\"},") +
            "\"effectiveDateTime\":\"" + authoredIso + "\"," +
            "\"issued\":\"" + authoredIso + "\"," +
            (nz(idDevice).isEmpty() ? "" : "\"device\":{\"reference\":\"Device/" + nz(idDevice) + "\"},") +
            "\"valueString\":\"" + escapeJson(hasilBacaan) + "\"" +
        "}";
    }

    static String buildDiagnosticReportRadiologiJson(
            String existingId, String orgId, String acsnValue, String[] coding,
            String idPatient, String idEncounter, String authoredIso, String idDokter,
            String idSpecimen, List<String> imagingStudyIds, String idObservation,
            String idServiceRequest, String conclusion, List<String> mediaIds) {
        StringBuilder imgRefBuilder = new StringBuilder();
        if (imagingStudyIds != null) {
            for (String imgId : imagingStudyIds) {
                String cleanId = nz(imgId);
                if (!cleanId.isEmpty()) {
                    if (imgRefBuilder.length() > 0) {
                        imgRefBuilder.append(",");
                    }
                    imgRefBuilder.append("{\"reference\":\"ImagingStudy/").append(cleanId).append("\"}");
                }
            }
        }
        StringBuilder mediaRefBuilder = new StringBuilder();
        if (mediaIds != null) {
            for (String mediaId : mediaIds) {
                String cleanId = nz(mediaId);
                if (!cleanId.isEmpty()) {
                    if (mediaRefBuilder.length() > 0) {
                        mediaRefBuilder.append(",");
                    }
                    mediaRefBuilder.append("{\"link\":{\"reference\":\"Media/").append(cleanId).append("\"}}");
                }
            }
        }
        String cleanConclusion = nz(conclusion).isEmpty() ? "-" : nz(conclusion);
        String presentedData = Base64.getEncoder().encodeToString(cleanConclusion.getBytes(StandardCharsets.UTF_8));
        return "{" +
            "\"resourceType\":\"DiagnosticReport\"," +
            (nz(existingId).isEmpty() ? "" : "\"id\":\"" + nz(existingId) + "\",") +
            "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/diagnostic/" + orgId + "/rad\",\"use\":\"official\",\"value\":\"" + escapeJson(acsnValue) + "\"}]," +
            "\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\":\"RAD\",\"display\":\"Radiology\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + escapeJson(coding[0]) + "\",\"code\":\"" + escapeJson(coding[1]) + "\",\"display\":\"" + escapeJson(coding[2]) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPatient + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + authoredIso + "\"," +
            "\"issued\":\"" + authoredIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idDokter + "\"}]," +
            (nz(idSpecimen).isEmpty() ? "" : "\"specimen\":[{\"reference\":\"Specimen/" + nz(idSpecimen) + "\"}],") +
            (imgRefBuilder.length() == 0 ? "" : "\"imagingStudy\":[" + imgRefBuilder.toString() + "],") +
            (mediaRefBuilder.length() == 0 ? "" : "\"media\":[" + mediaRefBuilder.toString() + "],") +
            (nz(idObservation).isEmpty() ? "" : "\"result\":[{\"reference\":\"Observation/" + nz(idObservation) + "\"}],") +
            (nz(idServiceRequest).isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"ServiceRequest/" + nz(idServiceRequest) + "\"}],") +
            "\"conclusion\":\"" + escapeJson(cleanConclusion) + "\"," +
            "\"presentedForm\":[{\"contentType\":\"text/plain\",\"language\":\"id\",\"data\":\"" + presentedData + "\",\"title\":\"Hasil Pemeriksaan Radiologi\"}]" +
        "}";
    }

    /**
     * Mengirim atau memperbarui resource ImagingStudy ke SATUSEHAT dan menyimpan ID lokal.
     */
    static String sendOrUpdateImagingStudy(
            ApiSatuSehat api, String linkSS, HttpHeaders headersSS, sekuel Sequel,
            String noRawatStr, String studyId, String seriesId, String existingId, String jsonPayload) throws Exception {
        String endpointUrl = linkSS + "/ImagingStudy" + (nz(existingId).isEmpty() ? "" : "/" + nz(existingId));
        HttpMethod httpMethod = nz(existingId).isEmpty() ? HttpMethod.POST : HttpMethod.PUT;
        String resSS = api.getRest().exchange(endpointUrl, httpMethod, new HttpEntity<>(jsonPayload, headersSS), String.class).getBody();
        JsonNode resNode = MAPPER.readTree(resSS);
        String createdId = nz(resNode.path("id").asText());
        if (!createdId.isEmpty() && nz(existingId).isEmpty()) {
            Sequel.menyimpan("satu_sehat_imagingstudy", "?,?,?,?", "SATUSEHAT ImagingStudy", 4, new String[]{
                noRawatStr, studyId, seriesId, createdId
            });
        }
        return !createdId.isEmpty() ? createdId : nz(existingId);
    }

    /**
     * Opsional: mengirim preview citra JPEG Orthanc sebagai resource Media (jika didukung server).
     * Mengembalikan ID Media jika berhasil, atau string kosong bila gagal/tidak tersedia agar tidak memblokir DiagnosticReport.
     */
    static String tryPostMediaPreview(
            ApiSatuSehat api, ApiOrthanc apiDicom, String linkSS, HttpHeaders headersSS,
            String firstInstanceId, String idPatient, String idEncounter, String idDokter, String authoredIso, String title) {
        if (nz(firstInstanceId).isEmpty() || apiDicom == null) {
            return "";
        }
        try {
            String base64Jpg = apiDicom.getInstanceBase64(firstInstanceId);
            if (base64Jpg == null || base64Jpg.trim().isEmpty()) {
                return "";
            }
            String mediaPayload = "{" +
                "\"resourceType\":\"Media\"," +
                "\"status\":\"completed\"," +
                "\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/media-type\",\"code\":\"image\",\"display\":\"Image\"}]}," +
                "\"subject\":{\"reference\":\"Patient/" + idPatient + "\"}," +
                "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
                "\"createdDateTime\":\"" + authoredIso + "\"," +
                (nz(idDokter).isEmpty() ? "" : "\"operator\":{\"reference\":\"Practitioner/" + idDokter + "\"},") +
                "\"content\":{\"contentType\":\"image/jpeg\",\"data\":\"" + base64Jpg + "\",\"title\":\"" + escapeJson(title) + "\"}" +
            "}";
            String resMedia = api.getRest().exchange(linkSS + "/Media", HttpMethod.POST, new HttpEntity<>(mediaPayload, headersSS), String.class).getBody();
            String mediaId = nz(MAPPER.readTree(resMedia).path("id").asText());
            if (!mediaId.isEmpty()) {
                System.out.println("SATUSEHAT Media Preview terkirim: " + mediaId);
            }
            return mediaId;
        } catch (org.springframework.web.client.HttpStatusCodeException ex) {
            System.out.println("Info optional Media Radiologi dilewati (HTTP " + ex.getStatusCode() + "): " + ex.getResponseBodyAsString());
            return "";
        } catch (Exception e) {
            System.out.println("Info optional Media Radiologi dilewati: " + e.getMessage());
            return "";
        }
    }

    /**
     * Mengambil instance preview pertama dari Orthanc (langsung atau via satu_sehat_imagingstudy)
     * lalu mengirimkannya sebagai resource Media untuk ditautkan ke DiagnosticReport.media.
     */
    static List<String> resolveMediaPreviewIds(
            Connection koneksi, ApiSatuSehat api, ApiOrthanc apiDicom, String linkSS, HttpHeaders headersSS,
            String noRawat, String preferredSeriesId, String firstInstanceId,
            String idPatient, String idEncounter, String idDokter, String authoredIso, String title) {
        List<String> mediaIds = new ArrayList<>();
        String instanceId = nz(firstInstanceId);
        String seriesId = nz(preferredSeriesId);
        if (seriesId.equals("-")) {
            seriesId = "";
        }
        if (instanceId.isEmpty() && seriesId.isEmpty() && !nz(noRawat).isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select id_series from satu_sehat_imagingstudy where no_rawat=? and ifnull(id_series,'')<>'' and id_series<>'-' limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        seriesId = nz(rs.getString(1));
                    }
                }
            } catch (Exception e) {
                System.out.println("Notif lookup series preview Media: " + e);
            }
        }
        if (instanceId.isEmpty() && seriesId.isEmpty()) {
            return mediaIds;
        }
        ApiOrthanc orthanc = (apiDicom != null) ? apiDicom : new ApiOrthanc();
        if (instanceId.isEmpty()) {
            List<String> instances = orthanc.getSeriesInstances(seriesId);
            if (instances != null && !instances.isEmpty()) {
                instanceId = nz(instances.get(0));
            }
        }
        String mediaId = tryPostMediaPreview(
            api, orthanc, linkSS, headersSS, instanceId, idPatient, idEncounter, idDokter, authoredIso, title
        );
        if (!mediaId.isEmpty()) {
            mediaIds.add(mediaId);
        }
        return mediaIds;
    }

    static void simpanRadiologiUsgLokal(
            Connection koneksi, String noRawat, String kdJenisPrw, String acsn,
            String idSR, String idImg, String idObs, String idDR) {
        try (PreparedStatement psSave = koneksi.prepareStatement(
                "REPLACE INTO satu_sehat_radiologi_usg (no_rawat, kd_jenis_prw, acsn, id_servicerequest, id_imagingstudy, id_observation, id_diagnosticreport, tgl_kirim) " +
                "VALUES (?,?,?,?,?,?,?,now())")) {
            psSave.setString(1, noRawat);
            psSave.setString(2, kdJenisPrw);
            psSave.setString(3, acsn);
            psSave.setString(4, nz(idSR));
            psSave.setString(5, nz(idImg));
            psSave.setString(6, nz(idObs));
            psSave.setString(7, nz(idDR));
            psSave.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpanRadiologiUsgLokal: " + e);
        }
    }
}
