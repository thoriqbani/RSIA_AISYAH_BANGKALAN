package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.LogSatuSehat;
import fungsi.koneksiDB;
import java.sql.Connection;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Shared HTTP & DDL helper untuk modul-modul resource FHIR SATUSEHAT tambahan
 * (Klaim/Pembayaran, UPD BiologicallyDerivedProduct, dan VisionPrescription).
 */
public final class SatuSehatFhirClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SatuSehatFhirClient() {}

    public static final class FhirResponse {
        public final boolean ok;
        public final int statusCode;
        public final String id;
        public final String body;
        public final JsonNode json;
        public final String error;

        public FhirResponse(boolean ok, int statusCode, String id, String body, JsonNode json, String error) {
            this.ok = ok;
            this.statusCode = statusCode;
            this.id = id == null ? "" : id;
            this.body = body == null ? "" : body;
            this.json = json;
            this.error = error == null ? "" : error;
        }

        /** Mengambil id resource pertama dari Bundle entry hasil pencarian GET, atau id langsung jika single resource. */
        public String firstResourceId() {
            if (!id.isEmpty()) return id;
            if (json != null && json.path("entry").isArray() && json.path("entry").size() > 0) {
                return nz(json.path("entry").get(0).path("resource").path("id").asText());
            }
            return "";
        }
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ");
    }

    public static String baseUrl() {
        try {
            String u = koneksiDB.URLFHIRSATUSEHAT();
            if (u == null) return "";
            u = u.trim();
            while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
            return u;
        } catch (Exception e) {
            return "";
        }
    }

    public static String orgId() {
        try {
            return nz(koneksiDB.IDSATUSEHAT());
        } catch (Exception e) {
            return "";
        }
    }

    public static String nowIsoUtc() {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'+00:00'");
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date());
    }

    public static String todayDate() {
        return new SimpleDateFormat("yyyy-MM-dd").format(new Date());
    }

    public static String toUtcIso(String tglDanJam) {
        String s = nz(tglDanJam);
        if (s.isEmpty()) return nowIsoUtc();
        try {
            if (s.length() == 10) s = s + " 08:00:00";
            String iso = s.replace(" ", "T");
            if (!iso.contains("+") && !iso.endsWith("Z")) iso = iso + "+07:00";
            String utc = fungsi.IsoTime.toUtc(iso);
            return nz(utc).isEmpty() ? nowIsoUtc() : utc;
        } catch (Exception e) {
            return nowIsoUtc();
        }
    }

    public static void ensureTables(Connection koneksi, String... ddls) {
        if (koneksi == null || ddls == null) return;
        try (Statement st = koneksi.createStatement()) {
            for (String ddl : ddls) {
                if (ddl != null && !ddl.trim().isEmpty()) {
                    st.executeUpdate(ddl);
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi ensureTables SatuSehat : " + e);
        }
    }

    public static FhirResponse patch(ApiSatuSehat api, String noRawat, String resourceType,
            String aksi, String relativePath, String body) {
        String base = baseUrl();
        if (base.isEmpty()) {
            return new FhirResponse(false, 0, "", "", null, "URLFHIRSATUSEHAT belum dikonfigurasi");
        }
        String path = nz(relativePath);
        if (!path.startsWith("/")) path = "/" + path;
        String url = base + path;
        try {
            String resp = api.patch(url, body == null ? "[]" : body, "application/json-patch+json");
            return handleSuccess(noRawat, resourceType, aksi, body, 200, resp);
        } catch (Exception ex) {
            String errMsg = nz(ex.getMessage()).isEmpty() ? ex.toString() : ex.getMessage();
            LogSatuSehat.catat(nz(noRawat), resourceType, aksi, nz(body), "", "", "ERROR", errMsg);
            return new FhirResponse(false, 0, "", "", null, errMsg);
        }
    }

    public static FhirResponse send(ApiSatuSehat api, String noRawat, String resourceType,
            String aksi, HttpMethod method, String relativePath, String body) {
        String base = baseUrl();
        if (base.isEmpty()) {
            return new FhirResponse(false, 0, "", "", null, "URLFHIRSATUSEHAT belum dikonfigurasi");
        }
        String path = nz(relativePath);
        if (!path.startsWith("/")) path = "/" + path;
        String url = base + path;

        try {

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> entity = (method == HttpMethod.GET || method == HttpMethod.DELETE)
                    ? new HttpEntity<String>(headers)
                    : new HttpEntity<String>(body == null ? "" : body, headers);

            ResponseEntity<String> resp = api.getRest().exchange(url, method, entity, String.class);
            return handleSuccess(noRawat, resourceType, aksi, body,
                    resp.getStatusCode() != null ? resp.getStatusCode().value() : 200,
                    resp.getBody());
        } catch (HttpStatusCodeException ex) {
            int code = ex.getStatusCode() != null ? ex.getStatusCode().value() : 400;
            String respBody = ex.getResponseBodyAsString();
            String errMsg = extractErrorMessage(respBody, "HTTP " + code);
            LogSatuSehat.catat(nz(noRawat), resourceType, aksi, nz(body), "", respBody, "GAGAL", errMsg);
            return new FhirResponse(false, code, "", respBody, safeParse(respBody), errMsg);
        } catch (Exception ex) {
            String errMsg = nz(ex.getMessage()).isEmpty() ? ex.toString() : ex.getMessage();
            LogSatuSehat.catat(nz(noRawat), resourceType, aksi, nz(body), "", "", "ERROR", errMsg);
            return new FhirResponse(false, 0, "", "", null, errMsg);
        }
    }

    private static FhirResponse handleSuccess(String noRawat, String resourceType, String aksi,
            String reqBody, int statusCode, String respBody) {
        JsonNode root = safeParse(respBody);
        String id = root != null ? nz(root.path("id").asText()) : "";
        String logId = !id.isEmpty() ? id : (root != null && root.path("entry").isArray() && root.path("entry").size() > 0
                ? nz(root.path("entry").get(0).path("resource").path("id").asText()) : "");
        LogSatuSehat.catat(nz(noRawat), resourceType, aksi, nz(reqBody), logId, nz(respBody), "SUKSES", "");
        return new FhirResponse(true, statusCode, id, respBody, root, "");
    }

    private static JsonNode safeParse(String json) {
        if (nz(json).isEmpty()) return null;
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    private static String extractErrorMessage(String respBody, String fallback) {
        JsonNode node = safeParse(respBody);
        if (node != null && node.path("issue").isArray() && node.path("issue").size() > 0) {
            JsonNode issue = node.path("issue").get(0);
            String diag = nz(issue.path("diagnostics").asText());
            String det = nz(issue.path("details").path("text").asText());
            String combined = !diag.isEmpty() ? diag : det;
            if (!combined.isEmpty()) return combined;
        }
        if (!nz(respBody).isEmpty()) {
            return respBody.length() > 300 ? respBody.substring(0, 300) : respBody;
        }
        return fallback;
    }
}
