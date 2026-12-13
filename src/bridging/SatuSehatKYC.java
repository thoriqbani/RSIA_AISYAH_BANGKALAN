package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Service Bridging SATUSEHAT Verifikasi Profil / Know Your Customer (KYC)
 * Sesuai Standar DTO Kementerian Kesehatan Republik Indonesia
 * 
 * Alur Kriptografi (Hybrid RSA & AES):
 * 1. Pembangkitan Kunci RSA 2048-bit lokal (Public & Private Key).
 * 2. Pembangkitan Symmetric Key AES-256 & IV 12-byte.
 * 3. Enkripsi Payload JSON (agent_name, agent_nik, public_key) dengan AES-256-GCM.
 * 4. Enkripsi AES Key dengan Public Key SATUSEHAT (RSA OAEP SHA-256).
 * 5. Penggabungan & transmisi payload Base64 (-----BEGIN ENCRYPTED MESSAGE-----).
 * 6. Dekripsi respons balasan SATUSEHAT menggunakan RSA Private Key lokal & AES-GCM.
 * 
 * @author RSIA ESTO EBHU SUMENEP
 */
public class SatuSehatKYC {
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final ObjectMapper mapper = new ObjectMapper();

    public static final String BEGIN_MSG = "-----BEGIN ENCRYPTED MESSAGE-----";
    public static final String END_MSG = "-----END ENCRYPTED MESSAGE-----";

    // Public Key SATUSEHAT Kemenkes RI (Default Production/Staging)
    public static final String DEFAULT_SATUSEHAT_PUBLIC_KEY = 
        "-----BEGIN PUBLIC KEY-----\n" +
        "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAxLwvebfOrPLIODIxAwFp\n" +
        "4Qhksdtn7bEby5OhkQNLTdClGAbTe2tOO5Tiib9pcdruKxTodo481iGXTHR5033I\n" +
        "A5X55PegFeoY95NH5Noj6UUhyTFfRuwnhtGJgv9buTeBa4pLgHakfebqzKXr0Lce\n" +
        "/Ff1MnmQAdJTlvpOdVWJggsb26fD3cXyxQsbgtQYntmek2qvex/gPM9Nqa5qYrXx\n" +
        "8KuGuqHIFQa5t7UUH8WcxlLVRHWOtEQ3+Y6TQr8sIpSVszfhpjh9+Cag1EgaMzk+\n" +
        "HhAxMtXZgpyHffGHmPJ9eXbBO008tUzrE88fcuJ5pMF0LATO6ayXTKgZVU0WO/4e\n" +
        "iQIDAQAB\n" +
        "-----END PUBLIC KEY-----";

    public SatuSehatKYC() {
        checkOrCreateTable();
    }

    /**
     * Memastikan tabel penyimpanan log KYC satu_sehat_kyc tersedia.
     */
    public static synchronized void checkOrCreateTable() {
        // Pembuatan tabel dipindahkan ke create_tables_from_src.sql
    }

    /**
     * Mendapatkan Public Key SATUSEHAT dari file, database setting, atau fallback bawaan.
     */
    public PublicKey getSatuSehatPublicKey() throws Exception {
        String pem = "";
        
        // 1. Cek file setting/publickey.pem atau setting/rsa_public_satusehat.pub
        File f1 = new File("setting/publickey.pem");
        File f2 = new File("setting/rsa_public_satusehat.pub");
        if (f1.exists() && f1.length() > 0) {
            try (InputStream is = new FileInputStream(f1)) {
                pem = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } else if (f2.exists() && f2.length() > 0) {
            try (InputStream is = new FileInputStream(f2)) {
                pem = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        // 2. Cek database setting
        if (pem == null || pem.trim().isEmpty()) {
            pem = koneksiDB.SATUSEHATKYCPUBLICKEY();
        }

        // 3. Fallback ke official SATUSEHAT key
        if (pem == null || pem.trim().isEmpty()) {
            pem = DEFAULT_SATUSEHAT_PUBLIC_KEY;
        }

        pem = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                 .replace("-----END PUBLIC KEY-----", "")
                 .replaceAll("\\s+", "");

        byte[] decoded = Base64.getDecoder().decode(pem);
        X509EncodedKeySpec spec = new X509EncodedKeySpec(decoded);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(spec);
    }

    /**
     * Generate URL Validasi KYC Pasien SATUSEHAT Mobile.
     * Menggunakan Enkripsi Hibrida RSA 2048-bit + AES-256-GCM.
     */
    public Map<String, Object> generateUrl(String agentName, String agentNik, String noRawat, 
            String noRkmMedis, String nmPasien, String noKtpPasien, String jk, 
            String tglLahir, String noTlp, String nipPetugas) {

        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", "");
        result.put("url", "");
        result.put("token", "");
        result.put("id_kyc", 0L);

        // 1. Validasi input
        if (agentNik == null || agentNik.trim().isEmpty()) {
            result.put("message", "NIK Petugas/Agent tidak boleh kosong.");
            return result;
        }
        if (agentName == null || agentName.trim().isEmpty()) {
            result.put("message", "Nama Petugas/Agent tidak boleh kosong.");
            return result;
        }
        if (noKtpPasien == null || noKtpPasien.trim().isEmpty()) {
            result.put("message", "NIK Pasien tidak boleh kosong.");
            return result;
        }

        // 2. Cek token SATUSEHAT
        String tokenOAuth = api.TokenSatuSehat();
        if (tokenOAuth == null || tokenOAuth.trim().isEmpty()) {
            result.put("message", "Gagal mendapatkan access token SATUSEHAT. Periksa konfigurasi OAuth2.");
            return result;
        }

        try {
            // 3. Pembangkitan KeyPair RSA Lokal (2048-bit)
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            KeyPair clientKeyPair = kpg.generateKeyPair();
            PublicKey clientPublicKey = clientKeyPair.getPublic();
            PrivateKey clientPrivateKey = clientKeyPair.getPrivate();

            String clientPubKeyPem = "-----BEGIN PUBLIC KEY-----\n" +
                Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(clientPublicKey.getEncoded()) +
                "\n-----END PUBLIC KEY-----";

            // 4. Susun Payload JSON mentah
            Map<String, String> payloadMap = new HashMap<>();
            payloadMap.put("agent_name", agentName.trim());
            payloadMap.put("agent_nik", agentNik.trim());
            payloadMap.put("public_key", clientPubKeyPem);
            String jsonPayload = mapper.writeValueAsString(payloadMap);

            // 5. Pembangkitan Symmetric Key AES-256 & IV 12-byte
            KeyGenerator kg = KeyGenerator.getInstance("AES");
            kg.init(256);
            SecretKey aesKey = kg.generateKey();

            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);

            // 6. Enkripsi pesan dengan AES-GCM (128-bit authentication tag otomatis di akhir)
            Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
            aesCipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(128, iv));
            byte[] cipherTextWithTag = aesCipher.doFinal(jsonPayload.getBytes(StandardCharsets.UTF_8));

            // 7. Enkripsi AES Key menggunakan Public Key SATUSEHAT (RSA OAEP SHA-256)
            PublicKey satuSehatPubKey = getSatuSehatPublicKey();
            Cipher rsaCipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            OAEPParameterSpec oaepSpec = new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
            rsaCipher.init(Cipher.ENCRYPT_MODE, satuSehatPubKey, oaepSpec);
            byte[] encryptedAesKey = rsaCipher.doFinal(aesKey.getEncoded());

            // 8. Penggabungan: [encryptedAesKey (256 bytes)] [iv (12 bytes)] [cipherTextWithTag]
            ByteBuffer buf = ByteBuffer.allocate(encryptedAesKey.length + iv.length + cipherTextWithTag.length);
            buf.put(encryptedAesKey);
            buf.put(iv);
            buf.put(cipherTextWithTag);
            byte[] mergedPayload = buf.array();

            String b64Msg = Base64.getEncoder().encodeToString(mergedPayload);
            String requestBody = BEGIN_MSG + "\r\n" + b64Msg + "\r\n" + END_MSG;

            // 9. Kirim HTTP POST ke endpoint KYC
            String urlKyc = koneksiDB.URLKYCSATUSEHAT().trim();
            if (urlKyc.endsWith("/")) {
                urlKyc = urlKyc.substring(0, urlKyc.length() - 1);
            }
            String endpoint = urlKyc + "/generate-url";

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + tokenOAuth);
            headers.setContentType(MediaType.TEXT_PLAIN);

            HttpEntity<String> requestEntity = new HttpEntity<>(requestBody, headers);
            ResponseEntity<String> response = api.getRest().exchange(
                new URI(endpoint), HttpMethod.POST, requestEntity, String.class
            );

            String responseBody = response.getBody();
            if (responseBody == null || responseBody.trim().isEmpty()) {
                throw new Exception("Server SATUSEHAT mengembalikan respons kosong.");
            }

            // 10. Dekripsi Respons dari Server SATUSEHAT
            String cleanRespB64 = responseBody
                .replace(BEGIN_MSG, "")
                .replace(END_MSG, "")
                .replaceAll("\\s+", "");
            byte[] srvRespBytes = Base64.getDecoder().decode(cleanRespB64);

            if (srvRespBytes.length < 268) { // 256 (key) + 12 (iv)
                throw new Exception("Ukuran respons terenkripsi tidak valid: " + srvRespBytes.length + " bytes.");
            }

            ByteBuffer srvBuf = ByteBuffer.wrap(srvRespBytes);
            byte[] clientEncAesKey = new byte[256];
            srvBuf.get(clientEncAesKey);
            byte[] clientIv = new byte[12];
            srvBuf.get(clientIv);
            byte[] clientCipher = new byte[srvBuf.remaining()];
            srvBuf.get(clientCipher);

            // Dekripsi AES Key SATUSEHAT menggunakan RSA Private Key lokal
            rsaCipher.init(Cipher.DECRYPT_MODE, clientPrivateKey, oaepSpec);
            byte[] clientDecryptedAesKeyBytes = rsaCipher.doFinal(clientEncAesKey);
            SecretKey clientRespAesKey = new SecretKeySpec(clientDecryptedAesKeyBytes, "AES");

            // Dekripsi data balasan menggunakan AES Key
            aesCipher.init(Cipher.DECRYPT_MODE, clientRespAesKey, new GCMParameterSpec(128, clientIv));
            String decryptedJson = new String(aesCipher.doFinal(clientCipher), StandardCharsets.UTF_8);

            System.out.println("Sukses dekripsi KYC response: " + decryptedJson);
            JsonNode rootResp = mapper.readTree(decryptedJson);

            String validUrl = "";
            String kycToken = "";

            if (rootResp.has("data")) {
                JsonNode dataNode = rootResp.path("data");
                validUrl = dataNode.has("url") ? dataNode.path("url").asText() : "";
                kycToken = dataNode.has("token") ? dataNode.path("token").asText() : "";
            } else if (rootResp.has("url")) {
                validUrl = rootResp.path("url").asText();
                kycToken = rootResp.has("token") ? rootResp.path("token").asText() : "";
            }

            if (validUrl.isEmpty()) {
                throw new Exception("URL verifikasi tidak ditemukan dalam payload respons: " + decryptedJson);
            }

            result.put("success", true);
            result.put("message", "URL Validasi KYC Pasien berhasil digenerate.");
            result.put("url", validUrl);
            result.put("token", kycToken);

            // 11. Simpan ke database log KYC
            long idKyc = simpanLogKYC(noRawat, noRkmMedis, nmPasien, noKtpPasien, jk, tglLahir, noTlp, 
                agentNik, agentName, kycToken, validUrl, "", "SUKSES_GENERATE", "URL Validasi berhasil dibuat", nipPetugas);
            result.put("id_kyc", idKyc);

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            String errBody = e.getResponseBodyAsString();
            String errMsg = "Error " + e.getStatusCode().value() + " " + e.getStatusText() + ": " + errBody;
            result.put("message", errMsg);
            System.out.println("Error HTTP SATUSEHAT KYC: " + errMsg);
            simpanLogKYC(noRawat, noRkmMedis, nmPasien, noKtpPasien, jk, tglLahir, noTlp, 
                agentNik, agentName, "", "", "", "GAGAL", errMsg, nipPetugas);
        } catch (Exception e) {
            String errMsg = "Kegagalan proses KYC SATUSEHAT: " + e.getMessage();
            result.put("message", errMsg);
            System.out.println("Exception KYC: " + errMsg);
            simpanLogKYC(noRawat, noRkmMedis, nmPasien, noKtpPasien, jk, tglLahir, noTlp, 
                agentNik, agentName, "", "", "", "GAGAL", errMsg, nipPetugas);
        }

        return result;
    }

    /**
     * Request Challenge Code (Kode Verifikasi ke SSM Pasien).
     * Endpoint: POST /kyc/v1/challenge-code
     */
    public Map<String, Object> requestChallengeCode(String patientNik, String noRawat, 
            String noRkmMedis, String nmPasien, String agentNik, String agentName, String nipPetugas) {

        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", "");
        result.put("challenge_code", "");

        if (patientNik == null || patientNik.trim().isEmpty()) {
            result.put("message", "NIK Pasien tidak boleh kosong.");
            return result;
        }

        String tokenOAuth = api.TokenSatuSehat();
        if (tokenOAuth == null || tokenOAuth.trim().isEmpty()) {
            result.put("message", "Gagal mendapatkan access token SATUSEHAT.");
            return result;
        }

        try {
            String urlKyc = koneksiDB.URLKYCSATUSEHAT().trim();
            if (urlKyc.endsWith("/")) {
                urlKyc = urlKyc.substring(0, urlKyc.length() - 1);
            }
            String endpoint = urlKyc + "/challenge-code";

            Map<String, Object> rootReq = new HashMap<>();
            Map<String, String> meta = new HashMap<>();
            meta.put("method", "request_per_nik");
            rootReq.put("metadata", meta);

            Map<String, String> data = new HashMap<>();
            data.put("nik", patientNik.trim());
            rootReq.put("data", data);

            String jsonBody = mapper.writeValueAsString(rootReq);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + tokenOAuth);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> requestEntity = new HttpEntity<>(jsonBody, headers);
            ResponseEntity<String> response = api.getRest().exchange(
                new URI(endpoint), HttpMethod.POST, requestEntity, String.class
            );

            JsonNode rootResp = mapper.readTree(response.getBody());
            String challengeCode = "";

            if (rootResp.has("data") && rootResp.path("data").has("challenge_code")) {
                challengeCode = rootResp.path("data").path("challenge_code").asText();
            } else if (rootResp.has("challenge_code")) {
                challengeCode = rootResp.path("challenge_code").asText();
            }

            result.put("success", true);
            result.put("challenge_code", challengeCode);
            result.put("message", "Challenge code berhasil digenerate: " + challengeCode);

            simpanLogKYC(noRawat, noRkmMedis, nmPasien, patientNik, "", null, "", 
                agentNik, agentName, "", "", challengeCode, "SUKSES_GENERATE", "Challenge code dikirim ke SSM", nipPetugas);

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            String errBody = e.getResponseBodyAsString();
            String errMsg = "Error " + e.getStatusCode().value() + ": " + errBody;
            result.put("message", errMsg);
        } catch (Exception e) {
            result.put("message", "Kegagalan request challenge code: " + e.getMessage());
        }

        return result;
    }

    /**
     * Menyimpan rekaman riwayat transaksi KYC ke tabel database satu_sehat_kyc.
     */
    public long simpanLogKYC(String noRawat, String noRkmMedis, String nmPasien, String noKtpPasien, 
            String jk, String tglLahir, String noTlp, String agentNik, String agentName, 
            String token, String validationUrl, String challengeCode, String status, 
            String keterangan, String nipPetugas) {

        long generatedId = 0;
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = koneksiDB.condb();
            if (conn == null || conn.isClosed()) {
                return 0;
            }
            String sql = "INSERT INTO satu_sehat_kyc (" +
                "tanggal, no_rawat, no_rkm_medis, nm_pasien, no_ktp_pasien, jk, tgl_lahir, no_tlp, " +
                "agent_nik, agent_name, token, validation_url, challenge_code, status, keterangan, nip_petugas" +
                ") VALUES (NOW(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, noRawat == null ? "" : noRawat);
            ps.setString(2, noRkmMedis == null ? "" : noRkmMedis);
            ps.setString(3, nmPasien == null ? "" : nmPasien);
            ps.setString(4, noKtpPasien == null ? "" : noKtpPasien);
            ps.setString(5, (jk == null || jk.trim().isEmpty()) ? "L" : jk);
            
            if (tglLahir != null && !tglLahir.trim().isEmpty() && !tglLahir.equals("0000-00-00")) {
                ps.setString(6, tglLahir);
            } else {
                ps.setNull(6, java.sql.Types.DATE);
            }

            ps.setString(7, noTlp == null ? "" : noTlp);
            ps.setString(8, agentNik == null ? "" : agentNik);
            ps.setString(9, agentName == null ? "" : agentName);
            ps.setString(10, token == null ? "" : token);
            ps.setString(11, validationUrl == null ? "" : validationUrl);
            ps.setString(12, challengeCode == null ? "" : challengeCode);
            ps.setString(13, status == null ? "SUKSES_GENERATE" : status);
            ps.setString(14, keterangan == null ? "" : keterangan);
            ps.setString(15, nipPetugas == null ? "" : nipPetugas);

            ps.executeUpdate();
            rs = ps.getGeneratedKeys();
            if (rs != null && rs.next()) {
                generatedId = rs.getLong(1);
            }
        } catch (Exception e) {
            System.out.println("Notifikasi simpanLogKYC: " + e.getMessage());
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception e) {}
        }
        return generatedId;
    }

    /**
     * Update status KYC pasien (misal setelah petugas selesai memverifikasi).
     */
    public boolean updateStatusKYC(long idKyc, String status, String keterangan) {
        Connection conn = null;
        PreparedStatement ps = null;
        try {
            conn = koneksiDB.condb();
            if (conn == null || conn.isClosed()) {
                return false;
            }
            String sql = "UPDATE satu_sehat_kyc SET status = ?, keterangan = ? WHERE id_kyc = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, status);
            ps.setString(2, keterangan);
            ps.setLong(3, idKyc);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            System.out.println("Notifikasi updateStatusKYC: " + e.getMessage());
            return false;
        } finally {
            try {
                if (ps != null) ps.close();
            } catch (Exception e) {}
        }
    }
}

