package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.conn.ssl.SSLSocketFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;


public class ApiSatuSehat {
    private String key,clientid,urlauth,token="";
    private long millis;
    private static volatile String tokenCache;
    private static volatile long tokenCacheKedaluwarsaMillis = 0L;
    private static final Object TOKEN_LOCK = new Object();

    private SSLContext sslContext;
    private SSLSocketFactory sslFactory;
    private Scheme scheme;
    private HttpComponentsClientHttpRequestFactory factory;
    private ApiBPJSAesKeySpec mykey;
    private HttpHeaders header ;
    private JsonNode root;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper().configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true);
    
    public ApiSatuSehat(){
        try {
            key = koneksiDB.SECRETKEYSATUSEHAT().trim();
            clientid = koneksiDB.CLIENTIDSATUSEHAT().trim();
            urlauth = koneksiDB.URLAUTHSATUSEHAT().trim();
        } catch (Exception ex) {
            System.out.println("Notifikasi : "+ex);
        }
    }


    public String TokenSatuSehat(){
        synchronized (TOKEN_LOCK) {
            long sekarang = System.currentTimeMillis();
            if (tokenCache != null && !tokenCache.equals("") && sekarang < tokenCacheKedaluwarsaMillis) {
                token = tokenCache;
                return token;
            }
            try {
                header = new HttpHeaders();
                header.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
                requestEntity = new HttpEntity("client_id="+URLEncoder.encode(clientid, StandardCharsets.UTF_8.name())+"&client_secret="+URLEncoder.encode(key, StandardCharsets.UTF_8.name()),header);
                root = mapper.readTree(getRest().exchange(urlauth+"/accesstoken?grant_type=client_credentials", HttpMethod.POST, requestEntity, String.class).getBody());
                token=root.path("access_token").asText();

                long masaBerlakuDetik = 300;
                String expiresInMentah = root.path("expires_in").asText();
                try {
                    if (!expiresInMentah.equals("")) {
                        masaBerlakuDetik = Long.parseLong(expiresInMentah.trim());
                    }
                } catch (NumberFormatException nfe) {
                    // Gunakan default konservatif 300 detik jika expires_in tidak terbaca.
                }
                long jedaAmanDetik = Math.max(30, masaBerlakuDetik - 60);
                if (!token.equals("")) {
                    tokenCache = token;
                    tokenCacheKedaluwarsaMillis = sekarang + jedaAmanDetik * 1000L;
                }
            } catch (Exception ex) {
                System.out.println("Notifikasi : "+ex);
            }
            return token;
        }
    }

        
    public long GetUTCdatetimeAsString(){    
        millis = System.currentTimeMillis();   
        return millis/1000;
    }
    
    public String Decrypt(String data,String utc)throws NoSuchPaddingException, NoSuchAlgorithmException, InvalidAlgorithmParameterException, InvalidKeyException, BadPaddingException, IllegalBlockSizeException {
        System.out.println(data);
        mykey = ApiBPJSEnc.generateKey(clientid+key+utc);
        data=ApiBPJSEnc.decrypt(data, mykey.getKey(), mykey.getIv());
        data=ApiBPJSLZString.decompressFromEncodedURIComponent(data);
        System.out.println(data);
        return data;
    }
    
    public org.apache.http.client.HttpClient getHttpClient() throws NoSuchAlgorithmException, KeyManagementException {
        sslContext = SSLContext.getInstance("SSL");
        TrustManager[] trustManagers= {
            new X509TrustManager() {
                public X509Certificate[] getAcceptedIssuers() {return null;}
                public void checkServerTrusted(X509Certificate[] arg0, String arg1)throws CertificateException {}
                public void checkClientTrusted(X509Certificate[] arg0, String arg1)throws CertificateException {}
            }
        };
        sslContext.init(null,trustManagers , new SecureRandom());
        sslFactory=new SSLSocketFactory(sslContext,SSLSocketFactory.ALLOW_ALL_HOSTNAME_VERIFIER);
        scheme=new Scheme("https",443,sslFactory);
        factory=new HttpComponentsClientHttpRequestFactory();
        factory.getHttpClient().getConnectionManager().getSchemeRegistry().register(scheme);
        return factory.getHttpClient();
    }

    public RestTemplate getRest() throws NoSuchAlgorithmException, KeyManagementException {
        return new RestTemplate(new HttpComponentsClientHttpRequestFactory(getHttpClient()));
    }

    public String patch(String url, String jsonBody, String contentType) throws Exception {
        org.apache.http.client.HttpClient client = getHttpClient();
        org.apache.http.client.methods.HttpPatch httpPatch = new org.apache.http.client.methods.HttpPatch(url);
        httpPatch.setHeader("Authorization", "Bearer " + TokenSatuSehat());
        httpPatch.setHeader("Content-Type", (contentType != null && !contentType.isEmpty()) ? contentType : "application/json-patch+json");
        httpPatch.setEntity(new org.apache.http.entity.StringEntity(jsonBody, "UTF-8"));
        org.apache.http.HttpResponse resp = client.execute(httpPatch);
        int statusCode = resp.getStatusLine().getStatusCode();
        String responseBody = "";
        if (resp.getEntity() != null) {
            responseBody = org.apache.http.util.EntityUtils.toString(resp.getEntity(), "UTF-8");
        }
        if (statusCode >= 200 && statusCode < 300) {
            return responseBody;
        } else {
            throw new Exception("HTTP " + statusCode + ": " + responseBody);
        }
    }

    /**
     * Alias kompatibilitas untuk modul Rujukan SATUSEHAT yang memanggil Patch().
     */
    public String Patch(String url, String jsonBody, String contentType) throws Exception {
        return patch(url, jsonBody, contentType);
    }

    // ====================================================================
    //  HELPER untuk RUJUKAN SATUSEHAT (FHIR R4) - Playbook Rujukan v5.1
    // ====================================================================

    /**
     * Token getter dengan caching (menggunakan cache thread-safe di TokenSatuSehat).
     */
    public String getValidToken() {
        return TokenSatuSehat();
    }

    /**
     * Force refresh token. Bersihkan cache dan request baru.
     */
    public String forceRefreshToken() {
        synchronized (TOKEN_LOCK) {
            tokenCache = null;
            tokenCacheKedaluwarsaMillis = 0L;
        }
        return TokenSatuSehat();
    }

    /**
     * UTC datetime saat ini dalam format ISO-8601 dengan offset +00:00.
     */
    public String getUtcDatetimeNow() {
        ZonedDateTime nowUtc = ZonedDateTime.now(ZoneOffset.UTC);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx");
        return nowUtc.format(fmt);
    }

    /**
     * Membangun HttpHeaders standar untuk endpoint FHIR SATUSEHAT.
     */
    public HttpHeaders buildAuthHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.add("Authorization", "Bearer " + getValidToken());
        return h;
    }

    /** Base URL FHIR SATUSEHAT, e.g. "https://api-satusehat-stg.dto.kemkes.go.id/fhir-r4/v1". */
    public String getBaseUrl() {
        try {
            return koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception ex) {
            System.out.println("Notifikasi : " + ex);
            return "";
        }
    }

    /** Organization ID Fasyankes Perujuk (UUID dari registrasi SATUSEHAT). */
    public String getOrgIdPerujuk() {
        try {
            return koneksiDB.IDSATUSEHAT();
        } catch (Exception ex) {
            System.out.println("Notifikasi : " + ex);
            return "";
        }
    }

    /** ObjectMapper Jackson (shared instance). */
    public ObjectMapper getMapper() {
        return mapper;
    }

    public String orgRef(String orgId) {
        return "Organization/" + safe(orgId);
    }

    public String patientRef(String patientIhsId) {
        return "Patient/" + safe(patientIhsId);
    }

    public String practitionerRef(String practitionerIhsId) {
        return "Practitioner/" + safe(practitionerIhsId);
    }

    public String encounterRef(String encounterId) {
        return "Encounter/" + safe(encounterId);
    }

    public String taskRef(String taskId) {
        return "Task/" + safe(taskId);
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
