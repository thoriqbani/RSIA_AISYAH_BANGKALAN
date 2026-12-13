package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.akses;
import fungsi.koneksiDB;
import java.awt.Desktop;
import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Service Bridging SATUSEHAT Rekam Medis Elektronik (SSRME) Versi 2.0
 * Standar Acuan: Juknis Kemenkes RI Versi 2.0 (1 September 2026)
 * Dilengkapi dengan 21 Adendum Revisi Hasil Audit Forensik Kepatuhan Kemenkes.
 * 
 * @author RSIA ESTO EBHU SUMENEP
 */
public class SatuSehatSSRME {
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final ObjectMapper mapper = new ObjectMapper();
    private final fungsi.sekuel Sequel = new fungsi.sekuel();
    private static Boolean hasRequestIdCol = null;

    public SatuSehatSSRME() {
        super();
    }

    /**
     * Mendapatkan base URL SatuSehat dari URLAUTHSATUSEHAT dengan memotong /oauth2/v1
     * Sesuai Adendum 10.
     */
    public String getBaseUrl() {
        String url = koneksiDB.URLAUTHSATUSEHAT();
        if (url != null) {
            url = url.trim();
            while (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }
            if (url.toLowerCase().endsWith("/oauth2/v1")) {
                url = url.substring(0, url.length() - "/oauth2/v1".length());
            }
            while (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }
        } else {
            url = "";
        }
        return url;
    }

    /**
     * Memastikan tabel audit trail satu_sehat_ssrme_akses dan kolom request_id tersedia.
     * Sesuai Adendum 21: Tangani kegagalan ALTER jika user DB tidak memiliki privilege.
     */
    public static synchronized void checkOrCreateTable() {
        Connection conn = null;
        Statement stmt = null;
        try {
            conn = koneksiDB.condb();
            if (conn == null || conn.isClosed()) {
                return;
            }
            stmt = conn.createStatement();

            // Cek apakah kolom request_id ada
            ResultSet rsCol = stmt.executeQuery("SHOW COLUMNS FROM satu_sehat_ssrme_akses LIKE 'request_id'");
            if (rsCol.next()) {
                hasRequestIdCol = true;
                rsCol.close();
            } else {
                rsCol.close();
                try {
                    stmt.executeUpdate("ALTER TABLE satu_sehat_ssrme_akses ADD COLUMN `request_id` VARCHAR(100) DEFAULT '' AFTER `nip_user`");
                    hasRequestIdCol = true;
                } catch (Exception exAlter) {
                    System.out.println("Peringatan: Gagal ALTER TABLE satu_sehat_ssrme_akses untuk menambah request_id (Adendum 21): " + exAlter.getMessage());
                    hasRequestIdCol = false;
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi checkOrCreateTable SSRME: " + e);
        } finally {
            try {
                if (stmt != null) stmt.close();
            } catch (Exception ignored) {}
        }
    }

    /**
     * Memeriksa keberadaan kolom request_id pada tabel satu_sehat_ssrme_akses.
     */
    public static boolean hasRequestIdColumn() {
        if (hasRequestIdCol == null) {
            checkOrCreateTable();
        }
        return hasRequestIdCol != null && hasRequestIdCol;
    }

    /**
     * Mencatat audit trail ke tabel satu_sehat_ssrme_akses.
     * Mengimplementasikan Adendum 3, 5, 13, 14, 15, 19, 21.
     * Mengembalikan boolean: true jika sukses, false jika gagal (Kritis untuk Adendum 14).
     */
    public boolean simpanLogAkses(
            String noRawat, String noRkmMedis, String nmPasien, String noKtpPasien, String patientId,
            String kdDokter, String nmDokter, String noKtpDokter, String practitionerId,
            String tipeAkses, String alasanEmergency, String namaPengantar, String kontakPengantar,
            String shlinkId, String verificationUrl, String shlinkUrl, String expiredAt,
            String statusAkses, String keterangan, String nipUser, String requestId) {
        
        Connection conn = null;
        PreparedStatement ps = null;
        try {
            // Adendum 15: Ambil koneksi saat dipakai
            conn = koneksiDB.condb();
            if (conn == null || conn.isClosed()) {
                System.out.println("Error simpanLogAkses SSRME: Koneksi DB null atau tertutup");
                return false;
            }

            // Adendum 19: Jika tipe NORMAL, bersihkan data emergency sisa
            if (!"EMERGENCY".equalsIgnoreCase(tipeAkses)) {
                tipeAkses = "NORMAL";
                alasanEmergency = "";
                namaPengantar = "";
                kontakPengantar = "";
            }

            // Adendum 13: Batasi panjang karakter sesuai batasan skema kolom
            if (noRawat != null && noRawat.length() > 17) noRawat = noRawat.substring(0, 17);
            if (noRkmMedis != null && noRkmMedis.length() > 15) noRkmMedis = noRkmMedis.substring(0, 15);
            if (nmPasien != null && nmPasien.length() > 100) nmPasien = nmPasien.substring(0, 100);
            if (noKtpPasien != null && noKtpPasien.length() > 20) noKtpPasien = noKtpPasien.substring(0, 20);
            if (patientId != null && patientId.length() > 50) patientId = patientId.substring(0, 50);
            if (kdDokter != null && kdDokter.length() > 20) kdDokter = kdDokter.substring(0, 20);
            if (nmDokter != null && nmDokter.length() > 100) nmDokter = nmDokter.substring(0, 100);
            if (noKtpDokter != null && noKtpDokter.length() > 20) noKtpDokter = noKtpDokter.substring(0, 20);
            if (practitionerId != null && practitionerId.length() > 50) practitionerId = practitionerId.substring(0, 50);
            if (alasanEmergency != null && alasanEmergency.length() > 255) alasanEmergency = alasanEmergency.substring(0, 255);
            if (namaPengantar != null && namaPengantar.length() > 100) namaPengantar = namaPengantar.substring(0, 100);
            if (kontakPengantar != null && kontakPengantar.length() > 50) kontakPengantar = kontakPengantar.substring(0, 50);
            if (shlinkId != null && shlinkId.length() > 100) shlinkId = shlinkId.substring(0, 100);
            if (expiredAt != null && expiredAt.length() > 50) expiredAt = expiredAt.substring(0, 50);
            if (statusAkses != null && statusAkses.length() > 30) statusAkses = statusAkses.substring(0, 30);
            if (nipUser != null && nipUser.length() > 20) nipUser = nipUser.substring(0, 20);
            if (requestId != null && requestId.length() > 100) requestId = requestId.substring(0, 100);

            // Adendum 21: Jika tabel lama belum punya kolom request_id, titipkan di kolom keterangan
            boolean withReqId = hasRequestIdColumn();
            String finalKeterangan = keterangan == null ? "" : keterangan;
            if (!withReqId && requestId != null && !requestId.trim().isEmpty()) {
                finalKeterangan = "[ReqID: " + requestId.trim() + "] " + finalKeterangan;
            }

            if (withReqId) {
                ps = conn.prepareStatement(
                    "INSERT INTO satu_sehat_ssrme_akses (" +
                    "  no_rawat, no_rkm_medis, nm_pasien, no_ktp_pasien, patient_id, " +
                    "  kd_dokter, nm_dokter, no_ktp_dokter, practitioner_id, " +
                    "  tipe_akses, alasan_emergency, nama_pengantar, kontak_pengantar, " +
                    "  shlink_id, verification_url, shlink_url, expired_at, status_akses, " +
                    "  keterangan, waktu_akses, nip_user, request_id" +
                    ") VALUES (?,?,?,?,?, ?,?,?,?, ?,?,?,?, ?,?,?,?,?, ?,NOW(),?,?)"
                );
                ps.setString(1, noRawat == null ? "" : noRawat);
                ps.setString(2, noRkmMedis == null ? "" : noRkmMedis);
                ps.setString(3, nmPasien == null ? "" : nmPasien);
                ps.setString(4, noKtpPasien == null ? "" : noKtpPasien);
                ps.setString(5, patientId == null ? "" : patientId);
                ps.setString(6, kdDokter == null ? "" : kdDokter);
                ps.setString(7, nmDokter == null ? "" : nmDokter);
                ps.setString(8, noKtpDokter == null ? "" : noKtpDokter);
                ps.setString(9, practitionerId == null ? "" : practitionerId);
                ps.setString(10, tipeAkses);
                ps.setString(11, alasanEmergency == null ? "" : alasanEmergency);
                ps.setString(12, namaPengantar == null ? "" : namaPengantar);
                ps.setString(13, kontakPengantar == null ? "" : kontakPengantar);
                ps.setString(14, shlinkId == null ? "" : shlinkId);
                ps.setString(15, verificationUrl == null ? "" : verificationUrl);
                ps.setString(16, shlinkUrl == null ? "" : shlinkUrl);
                ps.setString(17, expiredAt == null ? "" : expiredAt);
                ps.setString(18, statusAkses == null ? "" : statusAkses);
                ps.setString(19, finalKeterangan);
                ps.setString(20, nipUser == null ? "" : nipUser);
                ps.setString(21, requestId == null ? "" : requestId);
            } else {
                ps = conn.prepareStatement(
                    "INSERT INTO satu_sehat_ssrme_akses (" +
                    "  no_rawat, no_rkm_medis, nm_pasien, no_ktp_pasien, patient_id, " +
                    "  kd_dokter, nm_dokter, no_ktp_dokter, practitioner_id, " +
                    "  tipe_akses, alasan_emergency, nama_pengantar, kontak_pengantar, " +
                    "  shlink_id, verification_url, shlink_url, expired_at, status_akses, " +
                    "  keterangan, waktu_akses, nip_user" +
                    ") VALUES (?,?,?,?,?, ?,?,?,?, ?,?,?,?, ?,?,?,?,?, ?,NOW(),?)"
                );
                ps.setString(1, noRawat == null ? "" : noRawat);
                ps.setString(2, noRkmMedis == null ? "" : noRkmMedis);
                ps.setString(3, nmPasien == null ? "" : nmPasien);
                ps.setString(4, noKtpPasien == null ? "" : noKtpPasien);
                ps.setString(5, patientId == null ? "" : patientId);
                ps.setString(6, kdDokter == null ? "" : kdDokter);
                ps.setString(7, nmDokter == null ? "" : nmDokter);
                ps.setString(8, noKtpDokter == null ? "" : noKtpDokter);
                ps.setString(9, practitionerId == null ? "" : practitionerId);
                ps.setString(10, tipeAkses);
                ps.setString(11, alasanEmergency == null ? "" : alasanEmergency);
                ps.setString(12, namaPengantar == null ? "" : namaPengantar);
                ps.setString(13, kontakPengantar == null ? "" : kontakPengantar);
                ps.setString(14, shlinkId == null ? "" : shlinkId);
                ps.setString(15, verificationUrl == null ? "" : verificationUrl);
                ps.setString(16, shlinkUrl == null ? "" : shlinkUrl);
                ps.setString(17, expiredAt == null ? "" : expiredAt);
                ps.setString(18, statusAkses == null ? "" : statusAkses);
                ps.setString(19, finalKeterangan);
                ps.setString(20, nipUser == null ? "" : nipUser);
            }

            int rows = ps.executeUpdate();
            return rows > 0;
        } catch (Exception e) {
            System.out.println("Error simpanLogAkses SSRME: " + e.getMessage());
            return false;
        } finally {
            try {
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
        }
    }

    /**
     * Ekstraksi Request ID dari objek JSON response maupun Header HTTP.
     * Sesuai Adendum 5.
     */
    public String extractRequestId(JsonNode rootNode, HttpHeaders headers) {
        String reqId = "";
        if (rootNode != null) {
            if (rootNode.has("request_id") && !rootNode.path("request_id").asText().isEmpty()) {
                reqId = rootNode.path("request_id").asText();
            } else if (rootNode.has("requestId") && !rootNode.path("requestId").asText().isEmpty()) {
                reqId = rootNode.path("requestId").asText();
            } else if (rootNode.has("data") && rootNode.path("data").has("request_id")) {
                reqId = rootNode.path("data").path("request_id").asText();
            } else if (rootNode.has("fault") && rootNode.path("fault").has("detail")) {
                reqId = rootNode.path("fault").path("detail").path("request_id").asText();
            }
        }
        if (reqId.isEmpty() && headers != null) {
            if (headers.containsKey("X-Request-Id")) {
                reqId = headers.getFirst("X-Request-Id");
            } else if (headers.containsKey("Request-Id")) {
                reqId = headers.getFirst("Request-Id");
            }
        }
        return reqId == null ? "" : reqId;
    }

    /**
     * Permintaan Consent Handle Link (CHLink) ke SATUSEHAT Platform.
     * Endpoint: POST /ssrme/v2/ntl/chl
     * Sesuai Skenario A & B, serta Adendum 3, 5, 8, 21.
     */
    public Map<String, Object> requestCHLink(
            String noRawat, String noRkmMedis, String nmPasien, String noKtpPasien, String patientId,
            String kdDokter, String nmDokter, String noKtpDokter, String practitionerId,
            String tipeAkses, String alasanEmergency, String namaPengantar, String kontakPengantar,
            String nipUser) {
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("verificationUrl", "");
        result.put("shlinkId", "");
        result.put("expiredAt", "");
        result.put("requestId", "");
        result.put("message", "");

        String baseUrl = getBaseUrl();
        if (baseUrl.isEmpty()) {
            result.put("message", "URL SatuSehat belum dikonfigurasi di setting/database.xml");
            return result;
        }

        String orgId = koneksiDB.IDSATUSEHAT();
        if (orgId == null || orgId.trim().isEmpty()) {
            result.put("message", "ID Organisasi SatuSehat (IDSATUSEHAT) belum dikonfigurasi");
            return result;
        }

        String token = api.TokenSatuSehat();
        if (token == null || token.trim().isEmpty()) {
            result.put("message", "Gagal mendapatkan access token SATUSEHAT. Periksa kredensial OAuth.");
            return result;
        }

        String endpointUrl = baseUrl + "/ssrme/v2/ntl/chl";
        String reqId = "";
        try {
            if ((nmPasien == null || nmPasien.trim().isEmpty()) && noRkmMedis != null && !noRkmMedis.trim().isEmpty()) {
                nmPasien = Sequel.cariIsi("select nm_pasien from pasien where no_rkm_medis=?", noRkmMedis.trim());
            }
            if ((nmPasien == null || nmPasien.trim().isEmpty()) && noRawat != null && !noRawat.trim().isEmpty()) {
                nmPasien = Sequel.cariIsi("select p.nm_pasien from reg_periksa r inner join pasien p on r.no_rkm_medis=p.no_rkm_medis where r.no_rawat=?", noRawat.trim());
            }
            if ((nmDokter == null || nmDokter.trim().isEmpty()) && kdDokter != null && !kdDokter.trim().isEmpty()) {
                nmDokter = Sequel.cariIsi("select nm_dokter from dokter where kd_dokter=?", kdDokter.trim());
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + token);

            Map<String, Object> payload = new HashMap<>();
            payload.put("patient_id", patientId != null ? patientId.trim() : "");
            payload.put("patient_name", nmPasien != null ? nmPasien.trim() : "");
            payload.put("practitioner_id", practitionerId != null ? practitionerId.trim() : "");
            payload.put("practitioner_name", nmDokter != null ? nmDokter.trim() : "");
            payload.put("organization_id", orgId);
            payload.put("no_rawat", noRawat != null ? noRawat.trim() : "");

            boolean isEmergency = "EMERGENCY".equalsIgnoreCase(tipeAkses);
            if (isEmergency) {
                payload.put("type_medical_summary", "EMERGENCY");
                payload.put("reason", (alasanEmergency != null && !alasanEmergency.trim().isEmpty()) ? alasanEmergency.trim() : "Akses Gawat Darurat SSRME");
                payload.put("alasan_emergency", (alasanEmergency != null && !alasanEmergency.trim().isEmpty()) ? alasanEmergency.trim() : "Akses Gawat Darurat SSRME");
                payload.put("nama_pengantar", namaPengantar != null ? namaPengantar.trim() : "");
                payload.put("kontak_pengantar", kontakPengantar != null ? kontakPengantar.trim() : "");
            } else {
                payload.put("reason", "Akses Ringkasan Rekam Medis Elektronik Nasional");
            }

            String jsonPayload = mapper.writeValueAsString(payload);
            System.out.println("URL Request Consent CHLink : " + endpointUrl);
            System.out.println("Payload Request Consent CHLink : " + jsonPayload);
            HttpEntity<String> requestEntity = new HttpEntity<>(jsonPayload, headers);

            ResponseEntity<String> response = api.getRest().exchange(endpointUrl, HttpMethod.POST, requestEntity, String.class);
            String responseBody = response.getBody();
            System.out.println("Response CHLink : " + responseBody);
            reqId = extractRequestId(null, response.getHeaders());

            JsonNode root = null;
            try {
                root = mapper.readTree(responseBody);
                String nodeReqId = extractRequestId(root, response.getHeaders());
                if (!nodeReqId.isEmpty()) {
                    reqId = nodeReqId;
                }
            } catch (Exception parseEx) {
                // Adendum 21: Tangani respons non-JSON
                result.put("message", "Respons SatuSehat bukan format JSON valid: " + responseBody);
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, "", "", "", "",
                    "GAGAL_CHLINK", "Respons non-JSON: " + responseBody, nipUser, reqId);
                return result;
            }

            // Ekstraksi data
            JsonNode dataNode = root.has("data") ? root.path("data") : root;
            String verificationUrl = dataNode.path("verificationUrl").asText();
            if (verificationUrl.isEmpty()) {
                verificationUrl = dataNode.path("verification_url").asText();
            }
            String shlinkId = dataNode.path("shlinkId").asText();
            if (shlinkId.isEmpty()) {
                shlinkId = dataNode.path("shlink_id").asText();
            }
            String expiredAt = dataNode.path("expiredAt").asText();
            if (expiredAt.isEmpty()) {
                expiredAt = dataNode.path("expired_at").asText();
            }

            // Adendum 8: Respons sukses tanpa verificationUrl dianggap gagal
            if (verificationUrl == null || verificationUrl.trim().isEmpty()) {
                result.put("message", "Permintaan berhasil tetapi verificationUrl kosong dari server SatuSehat");
                result.put("requestId", reqId);
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "",
                    expiredAt, "GAGAL_CHLINK", "verificationUrl kosong", nipUser, reqId);
                return result;
            }

            result.put("success", true);
            result.put("verificationUrl", verificationUrl);
            result.put("shlinkId", shlinkId);
            result.put("expiredAt", expiredAt);
            result.put("requestId", reqId);
            result.put("message", "Request Consent CHLink berhasil didapatkan");

            simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId,
                verificationUrl, "", expiredAt, "REQUEST_CHLINK", "Request Consent berhasil", nipUser, reqId);

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            String errBody = e.getResponseBodyAsString();
            JsonNode errRoot = null;
            try {
                errRoot = mapper.readTree(errBody);
                reqId = extractRequestId(errRoot, null);
            } catch (Exception ignored) {}

            String errMsg = "Error " + e.getStatusCode().value() + " " + e.getStatusText();
            if (errRoot != null) {
                if (errRoot.has("message")) {
                    errMsg += ": " + errRoot.path("message").asText();
                } else if (errRoot.has("fault") && errRoot.path("fault").has("faultstring")) {
                    errMsg += ": " + errRoot.path("fault").path("faultstring").asText();
                }
            } else if (!errBody.isEmpty()) {
                errMsg += ": " + errBody;
            }

            if (errMsg.toLowerCase().contains("resume medis belum dibagikan") || errBody.toLowerCase().contains("resume medis belum dibagikan")) {
                errMsg = "Resume Medis belum dibagikan oleh pasien di aplikasi SATUSEHAT Mobile.\n\n" +
                         "Penjelasan dari SATUSEHAT Kemenkes:\n" +
                         "Pasien belum memberikan persetujuan pembagian data / belum ada resume medis yang dibagikan pasien di aplikasi SATUSEHAT Mobile.\n\n" +
                         "Langkah yang dapat dilakukan:\n" +
                         "1. Minta pasien/keluarga membuka aplikasi SATUSEHAT Mobile di ponsel pasien.\n" +
                         "2. Masuk ke menu 'Resume Medis' dan aktifkan izin pembagian data resume medis.\n" +
                         "3. Pastikan akun SATUSEHAT Mobile pasien sudah terverifikasi (Centang Biru / KYC).\n" +
                         "4. Apabila pasien dalam kondisi gawat darurat (IGD/Cito), Anda dapat memilih Tipe Akses 'EMERGENCY'.";
            }

            result.put("message", errMsg);
            result.put("requestId", reqId);
            System.out.println("Error Request Consent CHLink HTTP Error: " + errMsg);

            simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, "", "", "", "",
                "GAGAL_CHLINK", errMsg, nipUser, reqId);
        } catch (Exception e) {
            String errMsg = "Kegagalan koneksi CHLink: " + e.getMessage();
            result.put("message", errMsg);
            result.put("requestId", reqId);
            System.out.println("Error Request Consent CHLink HTTP Error: " + errMsg);

            simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, "", "", "", "",
                "GAGAL_CHLINK", errMsg, nipUser, reqId);
        }

        return result;
    }

    /**
     * Permintaan Smart Health Link (SHLink) untuk membuka rekam medis pasien.
     * Endpoint: POST /ssrme/v2/ntl/shl
     * Sesuai Skenario A & B, serta Adendum 3, 4, 6, 7, 8, 9, 14, 17, 21.
     */
    public Map<String, Object> requestSHLink(
            String noRawat, String noRkmMedis, String nmPasien, String noKtpPasien, String patientId,
            String kdDokter, String nmDokter, String noKtpDokter, String practitionerId,
            String tipeAkses, String alasanEmergency, String namaPengantar, String kontakPengantar,
            String shlinkId, String nipUser) {
        return requestSHLink(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId,
            kdDokter, nmDokter, noKtpDokter, practitionerId,
            tipeAkses, alasanEmergency, namaPengantar, kontakPengantar,
            shlinkId, nipUser, true, false);
    }

    /**
     * Permintaan Smart Health Link (SHLink) dengan opsi kontrol buka browser & mode polling senyap.
     */
    public Map<String, Object> requestSHLink(
            String noRawat, String noRkmMedis, String nmPasien, String noKtpPasien, String patientId,
            String kdDokter, String nmDokter, String noKtpDokter, String practitionerId,
            String tipeAkses, String alasanEmergency, String namaPengantar, String kontakPengantar,
            String shlinkId, String nipUser, boolean openBrowser, boolean silentPoll) {

        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("shlinkUrl", "");
        result.put("requestId", "");
        result.put("message", "");
        result.put("consentRequired", false);
        result.put("hasWarning", false);
        result.put("warningMessage", "");

        String baseUrl = getBaseUrl();
        if (baseUrl.isEmpty()) {
            result.put("message", "URL SatuSehat belum dikonfigurasi di setting/database.xml");
            return result;
        }

        String orgId = koneksiDB.IDSATUSEHAT();
        if (orgId == null || orgId.trim().isEmpty()) {
            result.put("message", "ID Organisasi SatuSehat (IDSATUSEHAT) belum dikonfigurasi");
            return result;
        }

        boolean isEmergency = "EMERGENCY".equalsIgnoreCase(tipeAkses);

        // Adendum 3: EMERGENCY wajib Alasan + Nama Pengantar/Wali
        if (isEmergency) {
            if (alasanEmergency == null || alasanEmergency.trim().isEmpty()) {
                result.put("message", "Alasan darurat wajib diisi untuk akses EMERGENCY");
                return result;
            }
            if (namaPengantar == null || namaPengantar.trim().isEmpty()) {
                result.put("message", "Nama wali / pengantar pasien wajib diisi untuk akses EMERGENCY");
                return result;
            }
        }

        // Adendum 14: Audit-sebelum-akses: Bila log EMERGENCY gagal disimpan, akses EMERGENCY dibatalkan
        if (isEmergency && !silentPoll) {
            boolean auditPreCheck = simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId,
                kdDokter, nmDokter, noKtpDokter, practitionerId, tipeAkses, alasanEmergency, namaPengantar,
                kontakPengantar, shlinkId, "", "", "", "PERSIAPAN_EMERGENCY", "Memulai inisiasi akses darurat SSRME", nipUser, "");
            
            if (!auditPreCheck) {
                result.put("message", "AKSES EMERGENCY DIBATALKAN: Sistem audit trail database gagal menyimpan log verifikasi pra-akses!");
                return result;
            }
        }

        // Adendum 7: Alur EMERGENCY mengikuti diagram juknis: CHLink(+EMERGENCY) lalu SHLink(+EMERGENCY)
        if (isEmergency && (shlinkId == null || shlinkId.trim().isEmpty())) {
            Map<String, Object> chlRes = requestCHLink(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId,
                kdDokter, nmDokter, noKtpDokter, practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, nipUser);
            if (chlRes.containsKey("shlinkId") && !chlRes.get("shlinkId").toString().isEmpty()) {
                shlinkId = chlRes.get("shlinkId").toString();
            }
        }

        String token = api.TokenSatuSehat();
        if (token == null || token.trim().isEmpty()) {
            result.put("message", "Gagal mendapatkan access token SATUSEHAT. Periksa kredensial OAuth.");
            return result;
        }

        String endpointUrl = baseUrl + "/ssrme/v2/ntl/shl";
        String reqId = "";
        try {
            if ((nmPasien == null || nmPasien.trim().isEmpty()) && noRkmMedis != null && !noRkmMedis.trim().isEmpty()) {
                nmPasien = Sequel.cariIsi("select nm_pasien from pasien where no_rkm_medis=?", noRkmMedis.trim());
            }
            if ((nmPasien == null || nmPasien.trim().isEmpty()) && noRawat != null && !noRawat.trim().isEmpty()) {
                nmPasien = Sequel.cariIsi("select p.nm_pasien from reg_periksa r inner join pasien p on r.no_rkm_medis=p.no_rkm_medis where r.no_rawat=?", noRawat.trim());
            }
            if ((nmDokter == null || nmDokter.trim().isEmpty()) && kdDokter != null && !kdDokter.trim().isEmpty()) {
                nmDokter = Sequel.cariIsi("select nm_dokter from dokter where kd_dokter=?", kdDokter.trim());
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + token);

            Map<String, Object> payload = new HashMap<>();
            payload.put("patient_id", patientId != null ? patientId.trim() : "");
            payload.put("patient_name", nmPasien != null ? nmPasien.trim() : "");
            payload.put("practitioner_id", practitionerId != null ? practitionerId.trim() : "");
            payload.put("practitioner_name", nmDokter != null ? nmDokter.trim() : "");
            payload.put("organization_id", orgId);
            payload.put("no_rawat", noRawat != null ? noRawat.trim() : "");

            if (isEmergency) {
                payload.put("type_medical_summary", "EMERGENCY");
            }

            if (shlinkId != null && !shlinkId.trim().isEmpty()) {
                payload.put("shlink_id", shlinkId.trim());
                payload.put("shlinkId", shlinkId.trim());
            }

            if (isEmergency) {
                payload.put("reason", (alasanEmergency != null && !alasanEmergency.trim().isEmpty()) ? alasanEmergency.trim() : "Akses Gawat Darurat SSRME");
                payload.put("alasan_emergency", (alasanEmergency != null && !alasanEmergency.trim().isEmpty()) ? alasanEmergency.trim() : "Akses Gawat Darurat SSRME");
                payload.put("nama_pengantar", namaPengantar != null ? namaPengantar.trim() : "");
                payload.put("kontak_pengantar", kontakPengantar != null ? kontakPengantar.trim() : "");
            } else {
                payload.put("reason", "Akses Ringkasan Rekam Medis Elektronik Nasional");
            }

            String jsonPayload = mapper.writeValueAsString(payload);
            System.out.println("URL Request SHLink : " + endpointUrl);
            System.out.println("Payload Request SHLink : " + jsonPayload);
            HttpEntity<String> requestEntity = new HttpEntity<>(jsonPayload, headers);

            ResponseEntity<String> response = api.getRest().exchange(endpointUrl, HttpMethod.POST, requestEntity, String.class);
            String responseBody = response.getBody();
            System.out.println("Response SHLink : " + responseBody);
            reqId = extractRequestId(null, response.getHeaders());

            JsonNode root = null;
            try {
                root = mapper.readTree(responseBody);
                String nodeReqId = extractRequestId(root, response.getHeaders());
                if (!nodeReqId.isEmpty()) {
                    reqId = nodeReqId;
                }
            } catch (Exception parseEx) {
                // Adendum 21: Tangani respons non-JSON
                result.put("message", "Respons SatuSehat bukan format JSON valid: " + responseBody);
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "", "",
                    "GAGAL_SHLINK", "Respons non-JSON: " + responseBody, nipUser, reqId);
                return result;
            }

            // Adendum 4: partial/warnings SHLink ditampilkan sebagai peringatan data tidak lengkap
            String warningMsg = "";
            boolean hasWarn = false;
            if (root.has("warnings") && !root.path("warnings").isMissingNode()) {
                hasWarn = true;
                warningMsg = root.path("warnings").toString();
            } else if (root.has("partial") && root.path("partial").asBoolean()) {
                hasWarn = true;
                warningMsg = "Sebagian data rekam medis pasien belum lengkap dari sumber SatuSehat.";
            }

            // Ekstraksi shlinkUrl
            JsonNode dataNode = root.has("data") ? root.path("data") : root;
            String shlinkUrl = dataNode.path("shlinkUrl").asText();
            if (shlinkUrl.isEmpty()) {
                shlinkUrl = dataNode.path("shlink_url").asText();
            }

            // Adendum 8: Respons sukses tanpa shlinkUrl dianggap gagal
            if (shlinkUrl == null || shlinkUrl.trim().isEmpty()) {
                result.put("message", "Permintaan berhasil tetapi shlinkUrl kosong dari server SatuSehat");
                result.put("requestId", reqId);
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "", "",
                    "GAGAL_SHLINK", "shlinkUrl kosong", nipUser, reqId);
                return result;
            }

            // Adendum 9: Browser hanya membuka URL https; fallback Runtime.exec dihapus
            if (!shlinkUrl.toLowerCase().startsWith("https://")) {
                result.put("message", "Keamanan dibatalkan: URL SHLink tidak menggunakan protokol aman HTTPS (" + shlinkUrl + ")");
                result.put("requestId", reqId);
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", shlinkUrl, "",
                    "GAGAL_SHLINK", "Protokol bukan HTTPS", nipUser, reqId);
                return result;
            }

            // Simpan audit log BUKA_SSRME
            boolean logSaved = simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", shlinkUrl, "",
                "BUKA_SSRME", hasWarn ? "[Peringatan Partial: " + warningMsg + "]" : "Akses Berhasil Dibuka", nipUser, reqId);

            // Adendum 14: Jika EMERGENCY dan log gagal disimpan, batalkan akses
            if (isEmergency && !logSaved) {
                result.put("message", "AKSES EMERGENCY DIBATALKAN: Gagal menyimpan log audit final BUKA_SSRME ke database!");
                return result;
            }

            // Buka di browser eksternal jika diminta (atau tampilkan di WebView oleh pemanggil)
            if (openBrowser) {
                boolean opened = bukaBrowser(shlinkUrl);
                if (!opened) {
                    result.put("message", "SHLink berhasil didapatkan namun gagal membuka browser sistem otomatis. Silakan salin tautan.");
                } else {
                    result.put("message", "Rekam medis SatuSehat berhasil dibuka di browser" + (hasWarn ? " (Catatan: " + warningMsg + ")" : ""));
                }
            } else {
                result.put("message", "Rekam medis SatuSehat berhasil dimuat" + (hasWarn ? " (Catatan: " + warningMsg + ")" : ""));
            }

            result.put("success", true);
            result.put("shlinkUrl", shlinkUrl);
            result.put("requestId", reqId);
            result.put("hasWarning", hasWarn);
            result.put("warningMessage", warningMsg);

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            String errBody = e.getResponseBodyAsString();
            JsonNode errRoot = null;
            try {
                errRoot = mapper.readTree(errBody);
                reqId = extractRequestId(errRoot, null);
            } catch (Exception ignored) {}

            int statusCode = e.getStatusCode().value();
            String codeVal = "";
            String messageVal = "";
            if (errRoot != null) {
                if (errRoot.has("data") && errRoot.path("data").has("code")) {
                    codeVal = errRoot.path("data").path("code").asText();
                } else if (errRoot.has("code")) {
                    codeVal = errRoot.path("code").asText();
                }
                if (errRoot.has("message")) {
                    messageVal = errRoot.path("message").asText();
                } else if (errRoot.has("fault") && errRoot.path("fault").has("faultstring")) {
                    messageVal = errRoot.path("fault").path("faultstring").asText();
                }
            }

            // Adendum 6 & 17: HTTP 403 dianggap consent diperlukan hanya bila message/code consent required
            boolean isConsentRequired = (statusCode == 403 || statusCode == 401) &&
                ("CONSENT_REQUIRED".equalsIgnoreCase(codeVal) ||
                 messageVal.toLowerCase().contains("consent required") ||
                 errBody.toLowerCase().contains("consent required") ||
                 errBody.toLowerCase().contains("consent_required"));

            if (isConsentRequired) {
                result.put("consentRequired", true);
                if (isEmergency) {
                    // Adendum 17: 403 CONSENT_REQUIRED pada mode EMERGENCY menampilkan pesan khusus + Request ID
                    result.put("message", "Akses Darurat Ditolak SatuSehat: Platform tetap meminta persetujuan pasien (CONSENT_REQUIRED)." +
                        (reqId.isEmpty() ? "" : " [Request ID: " + reqId + "]") +
                        " Periksa izin bypass emergency instansi Faskes Anda ke Kemenkes.");
                } else {
                    result.put("message", "Persetujuan Pasien Diperlukan (CONSENT_REQUIRED). Pasien belum menyetujui akses di SATUSEHAT Mobile." +
                        (reqId.isEmpty() ? "" : " [Request ID: " + reqId + "]"));
                }

                if (!silentPoll) {
                    simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                        practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "", "",
                        "DITOLAK_CONSENT", result.get("message").toString(), nipUser, reqId);
                }
            } else {
                String errMsg = "Error " + statusCode + " " + e.getStatusText() + (messageVal.isEmpty() ? "" : ": " + messageVal);
                if (errMsg.toLowerCase().contains("resume medis belum dibagikan") || errBody.toLowerCase().contains("resume medis belum dibagikan")) {
                    errMsg = "Resume Medis belum dibagikan oleh pasien di aplikasi SATUSEHAT Mobile.\n\n" +
                             "Penjelasan dari SATUSEHAT Kemenkes:\n" +
                             "Pasien belum memberikan persetujuan pembagian data / belum ada resume medis yang dibagikan pasien di aplikasi SATUSEHAT Mobile.\n\n" +
                             "Langkah yang dapat dilakukan:\n" +
                             "1. Minta pasien/keluarga membuka aplikasi SATUSEHAT Mobile di ponsel pasien.\n" +
                             "2. Masuk ke menu 'Resume Medis' dan aktifkan izin pembagian data resume medis.\n" +
                             "3. Pastikan akun SATUSEHAT Mobile pasien sudah terverifikasi (Centang Biru / KYC).\n" +
                             "4. Apabila pasien dalam kondisi gawat darurat (IGD/Cito), Anda dapat memilih Tipe Akses 'EMERGENCY'.";
                }
                if (reqId != null && !reqId.isEmpty()) {
                    errMsg += " [Request ID: " + reqId + "]";
                }
                result.put("message", errMsg);

                if (!silentPoll) {
                    simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                        practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "", "",
                        "GAGAL_SHLINK", errMsg, nipUser, reqId);
                }
            }
            result.put("requestId", reqId);

        } catch (Exception e) {
            String errMsg = "Kegagalan komunikasi SHLink: " + e.getMessage();
            result.put("message", errMsg);
            result.put("requestId", reqId);
            System.out.println("Error Request SHLink HTTP Error: " + errMsg);

            if (!silentPoll) {
                simpanLogAkses(noRawat, noRkmMedis, nmPasien, noKtpPasien, patientId, kdDokter, nmDokter, noKtpDokter,
                    practitionerId, tipeAkses, alasanEmergency, namaPengantar, kontakPengantar, shlinkId, "", "", "",
                    "GAGAL_SHLINK", errMsg, nipUser, reqId);
            }
        }

        return result;
    }

    /**
     * Membuka URL di peramban (browser) desktop secara aman.
     * Sesuai Adendum 9: Hanya membuka URL dengan skema HTTPS dan tanpa fallback Runtime.exec.
     */
    public static boolean bukaBrowser(String url) {
        if (url == null || url.trim().isEmpty()) {
            return false;
        }
        url = url.trim();
        if (!url.toLowerCase().startsWith("https://")) {
            System.out.println("Peringatan Keamanan: Percobaan membuka URL non-HTTPS dibatalkan: " + url);
            return false;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return true;
            } else {
                System.out.println("Peringatan: Desktop Browse tidak didukung di sistem ini.");
                return false;
            }
        } catch (Exception e) {
            System.out.println("Gagal membuka peramban: " + e.getMessage());
            return false;
        }
    }
}
