package khanzahmsservicesatusehat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.ApiSatuSehat;
import fungsi.SatuSehatCekNIK;
import fungsi.SatuSehatEpisodeOfCareHelper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Shared context, connection lifecycle, FHIR HTTP helpers, and headless-safe logger
 * for all KhanzaHMSServiceSatuSehat background sync modules.
 */
public class SatuSehatSyncContext {
    private static final int MAX_LOG_CHARS = 150000;

    public final sekuel Sequel = new sekuel();
    public final ApiSatuSehat api = new ApiSatuSehat();
    public final SatuSehatCekNIK cekNik = new SatuSehatCekNIK();
    public final SatuSehatEpisodeOfCareHelper episodeHelper = new SatuSehatEpisodeOfCareHelper();
    public final ObjectMapper mapper = new ObjectMapper();

    private final JTextArea logArea;
    private volatile Connection koneksi;
    private String link = "";
    private String orgId = "";

    public SatuSehatSyncContext(JTextArea logArea) {
        this.logArea = logArea;
        this.koneksi = koneksiDB.condb();
        refreshConfig();
    }

    public void refreshConfig() {
        try {
            link = safe(koneksiDB.URLFHIRSATUSEHAT());
            orgId = safe(koneksiDB.IDSATUSEHAT());
            api.refreshCredentials();
        } catch (Exception e) {
            log("Notif refresh config SATUSEHAT: " + e.getMessage());
        }
    }

    public Connection getConnection() {
        koneksiDB.ensureAlive();
        koneksi = koneksiDB.condb();
        return koneksi;
    }

    public String getLink() {
        if (link.isEmpty()) {
            link = safe(koneksiDB.URLFHIRSATUSEHAT());
        }
        return link;
    }

    public String getOrgId() {
        if (orgId.isEmpty()) {
            orgId = safe(koneksiDB.IDSATUSEHAT());
        }
        return orgId;
    }

    public void log(String message) {
        if (message == null) return;
        System.out.println(message);
        if (logArea != null) {
            SwingUtilities.invokeLater(() -> {
                logArea.append(message + "\n");
                int len = logArea.getDocument().getLength();
                if (len > MAX_LOG_CHARS) {
                    try {
                        logArea.replaceRange("", 0, len - (MAX_LOG_CHARS / 2));
                    } catch (Exception ignored) {}
                }
                logArea.setCaretPosition(logArea.getDocument().getLength());
            });
        }
    }

    public HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
        return headers;
    }

    public JsonNode postFhir(String resourcePath, String payload) {
        return exchangeFhir(resourcePath, HttpMethod.POST, payload);
    }

    public JsonNode putFhir(String resourcePath, String payload) {
        return exchangeFhir(resourcePath, HttpMethod.PUT, payload);
    }

    private JsonNode exchangeFhir(String resourcePath, HttpMethod method, String payload) {
        String baseUrl = getLink();
        if (baseUrl.isEmpty()) {
            log("URLFHIRSATUSEHAT kosong.");
            return null;
        }
        String url = baseUrl + (resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath);
        try {
            HttpEntity<String> entity = new HttpEntity<>(payload, authHeaders());
            String resp = api.getRest().exchange(url, method, entity, String.class).getBody();
            if (resp != null && !resp.isEmpty()) {
                return mapper.readTree(resp);
            }
        } catch (HttpStatusCodeException ex) {
            int code = ex.getStatusCode().value();
            if (code == 401) {
                api.invalidateToken();
                try {
                    HttpEntity<String> retryEntity = new HttpEntity<>(payload, authHeaders());
                    String respRetry = api.getRest().exchange(url, method, retryEntity, String.class).getBody();
                    if (respRetry != null && !respRetry.isEmpty()) {
                        return mapper.readTree(respRetry);
                    }
                } catch (Exception retryEx) {
                    log("HTTP Retry Error [" + method + " " + resourcePath + "]: " + retryEx.getMessage());
                }
            } else if (code == 429) {
                try {
                    Thread.sleep(2000L);
                    HttpEntity<String> retryEntity = new HttpEntity<>(payload, authHeaders());
                    String respRetry = api.getRest().exchange(url, method, retryEntity, String.class).getBody();
                    if (respRetry != null && !respRetry.isEmpty()) {
                        return mapper.readTree(respRetry);
                    }
                } catch (Exception retryEx) {
                    log("HTTP 429 Retry Error [" + method + " " + resourcePath + "]: " + retryEx.getMessage());
                }
            } else {
                String body = ex.getResponseBodyAsString();
                if (body != null && body.length() > 350) body = body.substring(0, 350) + "...";
                log("HTTP " + ex.getStatusCode() + " [" + method + " " + resourcePath + "]: " + body);
            }
        } catch (Exception ex) {
            log("Error [" + method + " " + resourcePath + "]: " + ex.getMessage());
        }
        return null;
    }

    public String postForId(String resourcePath, String payload) {
        JsonNode node = postFhir(resourcePath, payload);
        return node == null ? "" : safe(node.path("id").asText());
    }

    public String putForId(String resourcePath, String payload) {
        JsonNode node = putFhir(resourcePath, payload);
        return node == null ? "" : safe(node.path("id").asText());
    }

    public String resolvePatient(String noRawat, String noRkmMedis, String nik, String nmPasien) {
        return safe(cekNik.resolvePatientIHS(noRawat, noRkmMedis, nik, nmPasien));
    }

    public String resolvePatientByNikOrVisit(String noRawat, String nik) {
        String id = "";
        if (nik != null && !nik.trim().isEmpty()) {
            id = safe(cekNik.tampilIDPasien(nik.trim()));
        }
        if (id.isEmpty() && noRawat != null && !noRawat.trim().isEmpty()) {
            id = safe(Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=? limit 1", noRawat.trim()));
        }
        if (id.isEmpty() && noRawat != null && !noRawat.trim().isEmpty()) {
            String noRm = safe(Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=? limit 1", noRawat.trim()));
            String nm = safe(Sequel.cariIsi("select nm_pasien from pasien where no_rkm_medis=? limit 1", noRm));
            id = safe(cekNik.resolvePatientIHS(noRawat.trim(), noRm, nik, nm));
        }
        return id;
    }

    public String resolvePractitioner(String ktp, String nipOrKdDokter, String fallbackKdDokter) {
        if (ktp != null && !ktp.trim().isEmpty() && !ktp.trim().equals("-")) {
            String id = safe(cekNik.tampilIDParktisi(ktp.trim()));
            if (!id.isEmpty()) return id;
        }
        String id = resolvePractitionerByCode(nipOrKdDokter);
        if (!id.isEmpty()) return id;
        return resolvePractitionerByCode(fallbackKdDokter);
    }

    private String resolvePractitionerByCode(String code) {
        if (code == null || code.trim().isEmpty()) return "";
        String trimmed = code.trim();
        String ktpDb = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=? limit 1", trimmed));
        if (!ktpDb.isEmpty() && !ktpDb.equals("-")) {
            String id = safe(cekNik.tampilIDParktisi(ktpDb));
            if (!id.isEmpty()) return id;
        }
        return safe(Sequel.cariIsi(
            "select c.ihs_number from satu_sehat_cache_ihs_praktisi c " +
            "inner join pegawai p on p.no_ktp=c.no_ktp where p.nik=? limit 1",
            trimmed
        ));
    }

    public String lookupEncounterId(String noRawat, String noRkmMedis, String tglReferensi) {
        String id = safe(Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=? limit 1", noRawat));
        if (!id.isEmpty() || noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
            return id;
        }
        try (PreparedStatement ps = getConnection().prepareStatement(
                "select s2.id_encounter from satu_sehat_encounter s2 " +
                "join reg_periksa r2 on r2.no_rawat=s2.no_rawat " +
                "where r2.no_rkm_medis=? and s2.id_encounter is not null and s2.id_encounter<>'' " +
                "order by abs(datediff(r2.tgl_registrasi, ?)) asc, r2.tgl_registrasi desc limit 1")) {
            ps.setString(1, noRkmMedis.trim());
            ps.setString(2, (tglReferensi != null && tglReferensi.length() >= 10) ? tglReferensi.substring(0, 10) : "2026-01-01");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return safe(rs.getString(1));
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public String clampIsoDateTime(String tgl, String jam) {
        String jamFmt = (jam == null || jam.trim().isEmpty()) ? "00:00:00" : jam.trim();
        if (jamFmt.length() == 5) jamFmt = jamFmt + ":00";
        String tglFmt = (tgl == null || tgl.trim().isEmpty() || tgl.trim().startsWith("0000"))
            ? new SimpleDateFormat("yyyy-MM-dd").format(new Date()) : tgl.trim();
        String defaultIso = tglFmt + "T" + jamFmt + "+07:00";
        try {
            SimpleDateFormat sdfParse = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            sdfParse.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            Date parsed = sdfParse.parse(tglFmt + " " + jamFmt);
            Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
            if (parsed != null && parsed.after(nowSafe)) {
                SimpleDateFormat sdfOut = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                sdfOut.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
                return sdfOut.format(nowSafe);
            }
        } catch (Exception ignored) {}
        return defaultIso;
    }

    public String clampIsoDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty() || dateTimeStr.trim().startsWith("0000")) {
            SimpleDateFormat sdfOut = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            sdfOut.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            return sdfOut.format(new Date(System.currentTimeMillis() - 15000L));
        }
        String clean = dateTimeStr.split("\\.")[0].trim();
        if (clean.length() >= 19) {
            return clampIsoDateTime(clean.substring(0, 10), clean.substring(11, 19));
        } else if (clean.length() >= 10) {
            return clampIsoDateTime(clean.substring(0, 10), "08:00:00");
        }
        return clampIsoDateTime("", "");
    }

    public String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    public String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replaceAll("(\r\n|\r|\n|\n\r)", "<br>").replace("\t", " ").replace("\"", "'");
    }

    public static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
