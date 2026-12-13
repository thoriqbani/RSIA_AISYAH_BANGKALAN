package fungsi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
import org.apache.http.HttpResponse;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.conn.ssl.SSLSocketFactory;
import org.apache.http.entity.StringEntity;
import org.apache.http.util.EntityUtils;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

public class ApiSatuSehat {        
    private String key,clientid,urlauth,token="";
    private long millis, expire;
    private SSLContext sslContext;
    private SSLSocketFactory sslFactory;
    private Scheme scheme;
    private HttpComponentsClientHttpRequestFactory factory;
    private ApiBPJSAesKeySpec mykey;
    private HttpHeaders header ;
    private JsonNode root;
    private HttpEntity requestEntity;
    private final ObjectMapper mapper = new ObjectMapper();
    
    public ApiSatuSehat(){
        refreshCredentials();
    }

    public synchronized void refreshCredentials(){
        try {
            key = koneksiDB.SECRETKEYSATUSEHAT().trim();
            clientid = koneksiDB.CLIENTIDSATUSEHAT().trim();
            urlauth = koneksiDB.URLAUTHSATUSEHAT().trim();
            token = "";
            expire = 0;
        } catch (Exception ex) {
            System.out.println("Notifikasi ApiSatuSehat : "+ex);
        }
    }

    public synchronized String TokenSatuSehat(){
        if (token == null || token.isEmpty() || System.currentTimeMillis() >= expire) {
            try {
                if (key == null || key.isEmpty() || clientid == null || clientid.isEmpty() || urlauth == null || urlauth.isEmpty()) {
                    refreshCredentials();
                }
                header = new HttpHeaders();
                header.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
                requestEntity = new HttpEntity("client_id="+URLEncoder.encode(clientid, StandardCharsets.UTF_8.name())+"&client_secret="+URLEncoder.encode(key, StandardCharsets.UTF_8.name()),header);
                root = mapper.readTree(getRest().exchange(urlauth+"/accesstoken?grant_type=client_credentials", HttpMethod.POST, requestEntity, String.class).getBody());
                token=root.path("access_token").asText();
                long expiresIn = root.path("expires_in").asLong(0);
                expire = System.currentTimeMillis() + Math.max(60000L, expiresIn * 1000L - 60000L);
            } catch (Exception ex) {
                System.out.println("Notifikasi TokenSatuSehat : "+ex);
            }
        }
        return token;
    }

    public synchronized void invalidateToken(){
        token = "";
        expire = 0;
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

    public HttpClient getHttpClient() throws NoSuchAlgorithmException, KeyManagementException {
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
        factory.setConnectTimeout(15000);
        factory.setReadTimeout(30000);
        factory.getHttpClient().getConnectionManager().getSchemeRegistry().register(scheme);
        return factory.getHttpClient();
    }
    
    public RestTemplate getRest() throws NoSuchAlgorithmException, KeyManagementException {
        return new RestTemplate(new HttpComponentsClientHttpRequestFactory(getHttpClient()));
    }

    public String patch(String url, String jsonBody, String contentType) throws Exception {
        HttpClient client = getHttpClient();
        HttpPatch httpPatch = new HttpPatch(url);
        httpPatch.setHeader("Authorization", "Bearer " + TokenSatuSehat());
        httpPatch.setHeader("Content-Type", (contentType != null && !contentType.isEmpty()) ? contentType : "application/json-patch+json");
        httpPatch.setEntity(new StringEntity(jsonBody, "UTF-8"));
        HttpResponse resp = client.execute(httpPatch);
        int statusCode = resp.getStatusLine().getStatusCode();
        String responseBody = "";
        if (resp.getEntity() != null) {
            responseBody = EntityUtils.toString(resp.getEntity(), "UTF-8");
        }
        if (statusCode >= 200 && statusCode < 300) {
            return responseBody;
        } else {
            throw new Exception("HTTP " + statusCode + ": " + responseBody);
        }
    }

}
