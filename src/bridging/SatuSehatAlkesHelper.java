package bridging;

import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Helper bersama untuk pengiriman 6 resource Alkes SATUSEHAT FHIR
 * (Device, DeviceRequest, DeviceDispense, DeviceUseStatement, SupplyRequest, SupplyDelivery).
 * Tabel tracking `satu_sehat_alkes` dibuat via patch_satusehat_rme_dke_thor2.sql.
 */
final class SatuSehatAlkesHelper {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SatuSehatAlkesHelper() {}

    static String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    static String nz(String s) {
        return s == null ? "" : s;
    }

    static String getId(Connection koneksi, String noRawat, String col) {
        try (PreparedStatement ps = koneksi.prepareStatement("select " + col + " from satu_sehat_alkes where no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return nz(rs.getString(1));
            }
        } catch (Exception e) {
            System.out.println("Notif getId satu_sehat_alkes (" + col + "): " + e);
        }
        return "";
    }

    static void saveId(sekuel Sequel, String noRawat, String col, String idVal) {
        if (idVal == null || idVal.trim().isEmpty()) return;
        Sequel.queryu2tf(
            "insert into satu_sehat_alkes (no_rawat," + col + ") values(?,?) on duplicate key update " + col + "=values(" + col + ")",
            2,
            new String[]{noRawat, idVal.trim()}
        );
    }

    static String postResource(ApiSatuSehat api, String link, String resourceType, String jsonBody) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity requestEntity = new HttpEntity(jsonBody, headers);
            System.out.println("URL : " + link + "/" + resourceType);
            System.out.println("Request JSON : " + jsonBody);
            String resp = api.getRest().exchange(link + "/" + resourceType, HttpMethod.POST, requestEntity, String.class).getBody();
            System.out.println("Result JSON : " + resp);
            return MAPPER.readTree(resp).path("id").asText();
        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            System.out.println("Notifikasi Bridging " + resourceType + " (" + e.getStatusCode() + ") : " + e.getResponseBodyAsString());
            return "";
        } catch (Exception e) {
            System.out.println("Notifikasi Bridging " + resourceType + " : " + e);
            return "";
        }
    }

    static String getPatientId(Connection koneksi, SatuSehatCekNIK cek, String noRawat) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select p.no_ktp from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String ktp = nz(rs.getString("no_ktp")).trim();
                    return ktp.isEmpty() ? "" : nz(cek.tampilIDPasien(ktp));
                }
            }
        } catch (Exception e) {
            System.out.println("Notif getPatientId Alkes: " + e);
        }
        return "";
    }

    static String getPractitionerId(Connection koneksi, SatuSehatCekNIK cek, String noRawat) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select pg.no_ktp from reg_periksa rp inner join pegawai pg on rp.kd_dokter=pg.nik where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String ktp = nz(rs.getString("no_ktp")).trim();
                    return ktp.isEmpty() ? "" : nz(cek.tampilIDParktisi(ktp));
                }
            }
        } catch (Exception e) {
            System.out.println("Notif getPractitionerId Alkes: " + e);
        }
        return "";
    }

    static String[] ensureDeviceChain(
            Connection koneksi, sekuel Sequel, ApiSatuSehat api, String link,
            String noRawat, String idPatient, String idPractitioner, String idEncounter,
            String authoredIso, String manufacturer, String modelName, String deviceName, String udiSerial) {
        String idDevice = getId(koneksi, noRawat, "id_device");
        String idReq = getId(koneksi, noRawat, "id_device_request");
        String idUse = getId(koneksi, noRawat, "id_device_use_statement");

        if (link == null || link.trim().isEmpty()) {
            return new String[]{idDevice, idReq, idUse};
        }

        String orgId = "";
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception ignored) {}

        if (idDevice.isEmpty() && !nz(idPatient).trim().isEmpty()) {
            String jsonDev = "{" +
                "\"resourceType\": \"Device\"," +
                "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/device/" + orgId + "\", \"value\": \"" + escJson(udiSerial) + "\"}]," +
                "\"status\": \"active\"," +
                "\"manufacturer\": \"" + escJson(manufacturer) + "\"," +
                "\"serialNumber\": \"" + escJson(udiSerial) + "\"," +
                (nz(udiSerial).isEmpty() ? "" : "\"lotNumber\": \"" + escJson(udiSerial) + "\",") +
                "\"modelNumber\": \"" + escJson(modelName) + "\"," +
                "\"deviceName\": [{\"name\": \"" + escJson(deviceName) + "\", \"type\": \"user-friendly-name\"}]," +
                "\"type\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"49062001\", \"display\": \"Device\"}]}," +
                "\"patient\": {\"reference\": \"Patient/" + idPatient + "\"}," +
                "\"owner\": {\"reference\": \"Organization/" + orgId + "\"}" +
            "}";
            idDevice = postResource(api, link, "Device", jsonDev);
            saveId(Sequel, noRawat, "id_device", idDevice);
        }

        if (!idDevice.isEmpty() && idReq.isEmpty() && !nz(idEncounter).trim().isEmpty() && !nz(idPractitioner).trim().isEmpty()) {
            String jsonReq = "{" +
                "\"resourceType\": \"DeviceRequest\"," +
                "\"status\": \"active\"," +
                "\"intent\": \"order\"," +
                "\"priority\": \"routine\"," +
                "\"codeReference\": {\"reference\": \"Device/" + idDevice + "\"}," +
                "\"subject\": {\"reference\": \"Patient/" + idPatient + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"authoredOn\": \"" + escJson(authoredIso) + "\"," +
                "\"requester\": {\"reference\": \"Practitioner/" + idPractitioner + "\"}," +
                "\"performer\": {\"reference\": \"Practitioner/" + idPractitioner + "\"}" +
            "}";
            idReq = postResource(api, link, "DeviceRequest", jsonReq);
            saveId(Sequel, noRawat, "id_device_request", idReq);
        }

        if (!idDevice.isEmpty() && idUse.isEmpty() && !nz(idPatient).trim().isEmpty() && !nz(idPractitioner).trim().isEmpty()) {
            String jsonUse = "{" +
                "\"resourceType\": \"DeviceUseStatement\"," +
                "\"status\": \"completed\"," +
                "\"subject\": {\"reference\": \"Patient/" + idPatient + "\"}," +
                "\"recordedOn\": \"" + escJson(authoredIso) + "\"," +
                "\"timingPeriod\": {\"start\": \"" + escJson(authoredIso) + "\", \"end\": \"" + escJson(authoredIso) + "\"}," +
                "\"source\": {\"reference\": \"Practitioner/" + idPractitioner + "\"}," +
                "\"device\": {\"reference\": \"Device/" + idDevice + "\"}" +
            "}";
            idUse = postResource(api, link, "DeviceUseStatement", jsonUse);
            saveId(Sequel, noRawat, "id_device_use_statement", idUse);
        }

        return new String[]{idDevice, idReq, idUse};
    }
}
