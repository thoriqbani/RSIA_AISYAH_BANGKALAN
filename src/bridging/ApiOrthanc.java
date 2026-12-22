package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Collections;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.swing.JOptionPane;
import org.apache.commons.codec.binary.Base64;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.conn.ssl.SSLSocketFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 *
 * @author windiartonugroho
 */
public class ApiOrthanc {
    private HttpHeaders headers ;
    private JsonNode root;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private SSLContext sslContext;
    private SSLSocketFactory sslFactory;
    private Scheme scheme;
    private HttpComponentsClientHttpRequestFactory factory;
    private String auth,authEncrypt,requestJson;
    private byte[] encodedBytes;
    private int i=1;
    
    public ApiOrthanc(){
        try {
            auth=koneksiDB.USERORTHANC()+":"+koneksiDB.PASSORTHANC();
            encodedBytes = Base64.encodeBase64(auth.getBytes());
            authEncrypt= new String(encodedBytes);
        } catch (Exception ex) {
            System.out.println("Notifikasi : "+ex);
        }
    }
    
    public String Auth(){
        return authEncrypt;
    }
    
    public JsonNode AmbilSeries(String Norm,String Tanggal1,String Tanggal2){
        System.out.println("Percobaan Mengambil Photo Pasien : "+Norm);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestJson = "{"+
                              "\"Level\": \"Study\","+
                              "\"Expand\": true,"+
                              "\"Query\": {"+
                                   "\"StudyDate\": \""+Tanggal1+"-"+Tanggal2+"\","+
                                   "\"PatientID\": \""+Norm+"\""+
                              "}"+
                          "}";
            System.out.println("Request JSON : "+requestJson);
            requestEntity = new HttpEntity(requestJson,headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/tools/find");
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/tools/find", HttpMethod.POST, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil data dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public JsonNode AmbilPng(String NoRawat,String Series){
        System.out.println("Percobaan Mengambil Gambar PNG : "+NoRawat+", Series : "+Series);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series);
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series, HttpMethod.GET, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
            i=1;
            for(JsonNode list:root.path("Instances")){
                 System.out.println("Mengambil Gambar PNG "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview");
                 headers = new HttpHeaders();
                 headers.add("Authorization", "Basic "+authEncrypt);
                 headers.add("Accept","image/png");
                 headers.setAccept(Collections.singletonList(MediaType.APPLICATION_OCTET_STREAM));
                 headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
                 HttpEntity<String> entity = new HttpEntity<>(headers);
                 ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview", HttpMethod.GET, entity, byte[].class);
                 Files.write(Paths.get("./gambarradiologi/"+NoRawat+i+".png"),response.getBody());
                 i++;
            }
            JOptionPane.showMessageDialog(null,"Pengambilan Gambar PNG dari Orthanc berhasil, silahkan lihat di dalam folder Aplikasi..!!");
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil Gambar PNG dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public JsonNode AmbilJpg(String NoRawat,String Series){
        System.out.println("Percobaan Mengambil Gambar JPG : "+NoRawat+", Series : "+Series);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series);
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series, HttpMethod.GET, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
            i=1;
            for(JsonNode list:root.path("Instances")){
                 System.out.println("Mengambil Gambar JPG "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview");
                 headers = new HttpHeaders();
                 headers.add("Authorization", "Basic "+authEncrypt);
                 headers.add("Accept","image/jpeg");
                 headers.setAccept(Collections.singletonList(MediaType.APPLICATION_OCTET_STREAM));
                 headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
                 HttpEntity<String> entity = new HttpEntity<>(headers);
                 ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview", HttpMethod.GET, entity, byte[].class);
                 Files.write(Paths.get("./gambarradiologi/"+NoRawat+i+".jpg"),response.getBody());
                 i++;
            }
            JOptionPane.showMessageDialog(null,"Pengambilan Gambar JPG dari Orthanc berhasil, silahkan lihat di dalam folder Aplikasi..!!");
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil Gambar JPG dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public JsonNode AmbilJpg2(String Series){
        System.out.println("Percobaan Mengambil Gambar JPG : "+Series+", Series : "+Series);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series);
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series, HttpMethod.GET, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
            for(JsonNode list:root.path("Instances")){
                 headers = new HttpHeaders();
                 headers.add("Authorization", "Basic "+authEncrypt);
                 headers.add("Accept","image/jpeg");
                 headers.setAccept(Collections.singletonList(MediaType.APPLICATION_OCTET_STREAM));
                 headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
                 HttpEntity<String> entity = new HttpEntity<>(headers);
                 ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview", HttpMethod.GET, entity, byte[].class);
                 Files.write(Paths.get("./gambarradiologi/"+Series+".jpg"),response.getBody());
            }
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil Gambar JPG dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public JsonNode AmbilBmp(String NoRawat,String Series){
        System.out.println("Percobaan Mengambil Gambar BMP : "+NoRawat+", Series : "+Series);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series);
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series, HttpMethod.GET, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
            i=1;
            for(JsonNode list:root.path("Instances")){
                 System.out.println("Mengambil Gambar BMP "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview");
                 headers = new HttpHeaders();
                 headers.add("Authorization", "Basic "+authEncrypt);
                 headers.add("Accept","image/bmp");
                 headers.setAccept(Collections.singletonList(MediaType.APPLICATION_OCTET_STREAM));
                 headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
                 HttpEntity<String> entity = new HttpEntity<>(headers);
                 ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/preview", HttpMethod.GET, entity, byte[].class);
                 Files.write(Paths.get("./gambarradiologi/"+NoRawat+i+".bmp"),response.getBody());
                 i++;
            }
            JOptionPane.showMessageDialog(null,"Pengambilan Gambar BMP dari Orthanc berhasil, silahkan lihat di dalam folder Aplikasi..!!");
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil Gambar BMP dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public JsonNode AmbilDcm(String NoRawat,String Series){
        System.out.println("Percobaan Mengambil Gambar DCM : "+NoRawat+", Series : "+Series);
        try{
            headers = new HttpHeaders();
            //System.out.println("Auth : "+authEncrypt);
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series);
            requestJson=getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+Series, HttpMethod.GET, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
            i=1;
            for(JsonNode list:root.path("Instances")){
                 System.out.println("Mengambil Gambar DCM "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/file");
                 headers = new HttpHeaders();
                 headers.add("Authorization", "Basic "+authEncrypt);
                 headers.setAccept(Collections.singletonList(MediaType.APPLICATION_OCTET_STREAM));
                 headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
                 HttpEntity<String> entity = new HttpEntity<>(headers);
                 ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+list.asText()+"/file", HttpMethod.GET, entity, byte[].class);
                 Files.write(Paths.get("./gambarradiologi/"+NoRawat+i+".dcm"),response.getBody());
                 i++;
            }
            JOptionPane.showMessageDialog(null,"Pengambilan Gambar DCM dari Orthanc berhasil, silahkan lihat di dalam folder Aplikasi..!!");
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
            JOptionPane.showMessageDialog(null,"Gagal mengambil Gambar DCM dari Orthanc, silahkan hubungi administrator ..!!");
        }
        return root;
    }
    
    public boolean UbahAccession(String studyId, String accessionBaru){
        System.out.println("Modify AccessionNumber Study : " + studyId);
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic " + authEncrypt);
            headers.setContentType(MediaType.APPLICATION_JSON);
            requestJson = "{" +
                                "\"Replace\": {" +
                                    "\"AccessionNumber\": \""+accessionBaru+"\"" +
                                "}," +
                                "\"KeepSource\": false"+
                            "}";
            System.out.println("Request JSON : " + requestJson);
            requestEntity = new HttpEntity(requestJson, headers);
            System.out.println("URL : "+koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/studies/"+studyId+"/modify");
            String response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/studies/"+studyId+"/modify",HttpMethod.POST,requestEntity, String.class).getBody();
            System.out.println("Response : " + response);
            return true;
        }catch(Exception e){
            System.out.println("Notifikasi : " + e);
            JOptionPane.showMessageDialog(null,"Gagal mengubah Accession Number di Orthanc..!!");
            return false;
        }
    }
    
    public boolean kirimKeModality(String studyId){
        System.out.println("Kirim Study ke Modality : " + studyId);
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic " + authEncrypt);
            headers.setContentType(MediaType.APPLICATION_JSON);
            requestJson = "[\"" + studyId + "\"]";
            requestEntity = new HttpEntity(requestJson, headers);
            System.out.println("URL : " + koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/modalities/DICOMROUTER/store");
            System.out.println("Request JSON : " + requestJson);
            String response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/modalities/DICOMROUTER/store",HttpMethod.POST,requestEntity,String.class).getBody();
            System.out.println("Response : " + response);
            JOptionPane.showMessageDialog(null,"Proses kirim ke Modality selesai..!!");
            return true;
        }catch(Exception e){
            System.out.println("Notifikasi : " + e);
            JOptionPane.showMessageDialog(null,"Gagal kirim ke Modality..!!");
            return false;
        }
    }

    public JsonNode KirimInstance(byte[] dicomBytes){
        root = null;
        if(dicomBytes == null || dicomBytes.length == 0){
            return null;
        }
        System.out.println("Percobaan Kirim Instance DICOM ke Orthanc, ukuran : "+dicomBytes.length+" bytes");
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            headers.setContentType(MediaType.valueOf("application/dicom"));
            requestEntity = new HttpEntity(dicomBytes,headers);
            String url = koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances";
            System.out.println("URL : "+url);
            requestJson=getRest().exchange(url, HttpMethod.POST, requestEntity, String.class).getBody();
            System.out.println("Result JSON : "+requestJson);
            root = mapper.readTree(requestJson);
        }catch(Exception e){
            System.out.println("Notifikasi KirimInstance : "+e);
            root = null;
        }
        return root;
    }

    public JsonNode AmbilDetailStudy(String studyId){
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            String resp = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/studies/"+studyId, HttpMethod.GET, requestEntity, String.class).getBody();
            return mapper.readTree(resp);
        }catch(Exception e){
            System.out.println("Notifikasi AmbilDetailStudy : "+e);
        }
        return null;
    }

    public JsonNode AmbilDetailSeries(String seriesId){
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            String resp = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+seriesId, HttpMethod.GET, requestEntity, String.class).getBody();
            return mapper.readTree(resp);
        }catch(Exception e){
            System.out.println("Notifikasi AmbilDetailSeries : "+e);
        }
        return null;
    }

    public JsonNode AmbilDetailInstance(String instanceId){
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            String resp = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+instanceId, HttpMethod.GET, requestEntity, String.class).getBody();
            return mapper.readTree(resp);
        }catch(Exception e){
            System.out.println("Notifikasi AmbilDetailInstance : "+e);
        }
        return null;
    }

    public java.util.List<String> getSeriesInstances(String seriesId){
        java.util.List<String> list = new java.util.ArrayList<>();
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            String responseStr = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/series/"+seriesId, HttpMethod.GET, requestEntity, String.class).getBody();
            JsonNode jsonNode = mapper.readTree(responseStr);
            JsonNode instances = jsonNode.path("Instances");
            if(instances.isArray()){
                for(JsonNode inst : instances){
                    list.add(inst.asText());
                }
            }
        }catch(Exception e){
            System.out.println("Notifikasi getSeriesInstances : "+e);
        }
        return list;
    }

    public String getInstanceBase64(String instanceId){
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            headers.setAccept(Collections.singletonList(MediaType.IMAGE_JPEG));
            HttpEntity<String> entity = new HttpEntity<>(headers);
            org.springframework.http.ResponseEntity<byte[]> response = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+instanceId+"/preview", HttpMethod.GET, entity, byte[].class);
            if(response.getBody() != null){
                return Base64.encodeBase64String(response.getBody());
            }
        }catch(Exception e){
            System.out.println("Notifikasi getInstanceBase64 : "+e);
        }
        return null;
    }

    public JsonNode AmbilSimplifiedTagsInstance(String instanceId){
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic "+authEncrypt);
            requestEntity = new HttpEntity(headers);
            String resp = getRest().exchange(koneksiDB.URLORTHANC()+":"+koneksiDB.PORTORTHANC()+"/instances/"+instanceId+"/simplified-tags", HttpMethod.GET, requestEntity, String.class).getBody();
            return mapper.readTree(resp);
        }catch(Exception e){
            System.out.println("Notifikasi AmbilSimplifiedTagsInstance : "+e);
        }
        return null;
    }

    private static String txtOrthanc(JsonNode n){
        return (n == null || n.isMissingNode() || n.isNull()) ? "" : n.asText().trim();
    }

    public String[] AmbilInfoDeviceSeries(String seriesId, String defaultModality){
        String modality = (defaultModality == null || defaultModality.trim().isEmpty()) ? "DR" : defaultModality.trim().toUpperCase();
        String manufacturer = modality.equals("US") ? "GE Healthcare" : "LG Electronics";
        String model = modality.equals("US") ? "Voluson USG" : "ASHK100G";
        String station = modality.equals("US") ? "USG_OBGYN" : "RADIOLOGI";
        String serial = "";

        if(seriesId != null && !seriesId.trim().isEmpty() && !seriesId.trim().equals("-")){
            try{
                JsonNode sNode = AmbilDetailSeries(seriesId.trim());
                if(sNode != null){
                    JsonNode mdt = sNode.path("MainDicomTags");
                    String mfg = txtOrthanc(mdt.path("Manufacturer"));
                    String mdl = txtOrthanc(mdt.path("ManufacturerModelName"));
                    String stn = txtOrthanc(mdt.path("StationName"));
                    String mod = txtOrthanc(mdt.path("Modality"));
                    String ser = txtOrthanc(mdt.path("DeviceSerialNumber"));
                    if(!mfg.isEmpty()) manufacturer = mfg;
                    if(!mdl.isEmpty()) model = mdl;
                    if(!stn.isEmpty()) station = stn;
                    if(!mod.isEmpty()) modality = mod.toUpperCase();
                    if(!ser.isEmpty()) serial = ser;

                    JsonNode instances = sNode.path("Instances");
                    if(instances.isArray() && instances.size() > 0){
                        String firstInst = txtOrthanc(instances.get(0));
                        if(!firstInst.isEmpty()){
                            JsonNode tags = AmbilSimplifiedTagsInstance(firstInst);
                            if(tags != null){
                                String tMfg = txtOrthanc(tags.path("Manufacturer"));
                                String tMdl = txtOrthanc(tags.path("ManufacturerModelName"));
                                String tStn = txtOrthanc(tags.path("StationName"));
                                String tMod = txtOrthanc(tags.path("Modality"));
                                String tSer = txtOrthanc(tags.path("DeviceSerialNumber"));
                                if(!tMfg.isEmpty()) manufacturer = tMfg;
                                if(!tMdl.isEmpty()) model = tMdl;
                                if(!tStn.isEmpty()) station = tStn;
                                if(!tMod.isEmpty()) modality = tMod.toUpperCase();
                                if(!tSer.isEmpty()) serial = tSer;
                            }
                        }
                    }
                }
            }catch(Exception e){
                System.out.println("Notifikasi AmbilInfoDeviceSeries : "+e);
            }
        }
        if(serial.isEmpty()){
            serial = "UDI-" + modality + "-" + model.replaceAll("[^A-Za-z0-9]", "");
        }
        return new String[]{manufacturer, model, station, serial, modality};
    }

    public String resolveSopClassUid(JsonNode instDetail, String instanceId, String modality){
        String sopClass = "";
        if(instDetail != null){
            sopClass = txtOrthanc(instDetail.path("MainDicomTags").path("SOPClassUID"));
        }
        if((sopClass.isEmpty() || !sopClass.matches("^[0-9.]+$")) && instanceId != null && !instanceId.trim().isEmpty()){
            JsonNode tags = AmbilSimplifiedTagsInstance(instanceId.trim());
            if(tags != null){
                sopClass = txtOrthanc(tags.path("SOPClassUID"));
            }
        }
        if(sopClass.matches("^[0-9.]+$")){
            return "urn:oid:" + sopClass;
        }
        String mod = (modality == null) ? "" : modality.trim().toUpperCase();
        switch(mod){
            case "US": return "urn:oid:1.2.840.10008.5.1.4.1.1.3.1";
            case "DX":
            case "DR": return "urn:oid:1.2.840.10008.5.1.4.1.1.1.1";
            case "CR": return "urn:oid:1.2.840.10008.5.1.4.1.1.1";
            case "CT": return "urn:oid:1.2.840.10008.5.1.4.1.1.2";
            case "MR": return "urn:oid:1.2.840.10008.5.1.4.1.1.4";
            case "ES":
            case "XC": return "urn:oid:1.2.840.10008.5.1.4.1.1.77.1.1";
            default:   return "urn:oid:1.2.840.10008.5.1.4.1.1.7";
        }
    }

    public boolean kirimKeModality(String modalityName, String resourceId){
        if(modalityName == null || modalityName.trim().isEmpty() || resourceId == null || resourceId.trim().isEmpty()){
            return false;
        }
        try{
            headers = new HttpHeaders();
            headers.add("Authorization", "Basic " + authEncrypt);
            headers.setContentType(MediaType.APPLICATION_JSON);
            String payload = "[\"" + resourceId.trim().replace("\"", "") + "\"]";
            HttpEntity<String> entity = new HttpEntity<>(payload, headers);
            String url = koneksiDB.URLORTHANC() + ":" + koneksiDB.PORTORTHANC() + "/modalities/" + modalityName.trim() + "/store";
            org.springframework.http.ResponseEntity<String> resp = getRest().exchange(url, HttpMethod.POST, entity, String.class);
            int statusCode = resp.getStatusCode().value();
            return statusCode >= 200 && statusCode < 300;
        }catch(Exception e){
            System.out.println("Notifikasi Orthanc kirimKeModality (" + modalityName + "): " + e);
            return false;
        }
    }

    public int kirimStudyByAcsnKeModality(String accessionNumber, String targetModality) {
        if (accessionNumber == null || accessionNumber.trim().isEmpty()) {
            return 0;
        }
        String urlOrthanc = koneksiDB.URLORTHANC() == null ? "" : koneksiDB.URLORTHANC().trim().replaceAll("/+$", "");
        String portOrthanc = koneksiDB.PORTORTHANC() == null ? "" : koneksiDB.PORTORTHANC().trim();
        if (urlOrthanc.isEmpty()) {
            return 0;
        }
        String modality = (targetModality == null || targetModality.trim().isEmpty()) ? "SATUSEHAT_ROUTER" : targetModality.trim();
        String baseUrl = urlOrthanc + (portOrthanc.isEmpty() ? "" : ":" + portOrthanc);
        try {
            HttpHeaders reqHeaders = new HttpHeaders();
            reqHeaders.setContentType(MediaType.APPLICATION_JSON);
            reqHeaders.add("Authorization", "Basic " + authEncrypt);

            String findBody = mapper.writeValueAsString(
                java.util.Map.of(
                    "Level", "Study",
                    "Query", java.util.Map.of("AccessionNumber", accessionNumber.trim())
                )
            );
            String findRes = getRest().exchange(baseUrl + "/tools/find", HttpMethod.POST, new HttpEntity<>(findBody, reqHeaders), String.class).getBody();
            JsonNode studyIds = mapper.readTree(findRes);
            if (studyIds == null || !studyIds.isArray() || studyIds.size() == 0) {
                System.out.println("Info Orthanc: study dengan AccessionNumber " + accessionNumber + " belum ada di Orthanc.");
                return 0;
            }

            java.util.Map<String, Object> storePayload = new java.util.HashMap<>();
            storePayload.put("Resources", studyIds);
            storePayload.put("Synchronous", false);
            String storeRes = getRest().exchange(
                baseUrl + "/modalities/" + modality + "/store",
                HttpMethod.POST,
                new HttpEntity<>(mapper.writeValueAsString(storePayload), reqHeaders),
                String.class
            ).getBody();
            System.out.println("Orthanc forward " + accessionNumber + " -> " + modality + " (" + studyIds.size() + " study): " + storeRes);
            return studyIds.size();
        } catch (Exception e) {
            System.out.println("Notifikasi Orthanc kirimStudyByAcsnKeModality (" + accessionNumber + "): " + e.getMessage());
            return 0;
        }
    }
    
    public RestTemplate getRest() throws NoSuchAlgorithmException, KeyManagementException {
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
        return new RestTemplate(factory);
    }
}
