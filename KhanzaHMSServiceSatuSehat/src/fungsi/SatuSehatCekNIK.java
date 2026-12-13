package fungsi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.File;
import java.io.FileReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Resolver & registrasi Patient/Practitioner IHS Number untuk Service SATUSEHAT (headless-safe).
 */
public class SatuSehatCekNIK {
    private String link="",json="";
    public String birthDate="",province="",provincename="",city="",cityname="",district="",districtname="",village="",
                  villagename="",rt="",rw="",line="",postalCode="",gender="",noktp="",idpasien="",maritalStatus="",
                  name="",phone="",email="",lastErrorCreatePatient="";
    private final ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers ;
    private HttpEntity requestEntity;
    private final ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private Connection koneksi = null;
    private PreparedStatement psCache;
    private ResultSet rsCache;
    private final sekuel Sequel=new sekuel();
    private boolean cacheInitialized=false;

    public Connection getConnection() {
        try {
            if (koneksi == null || koneksi.isClosed() || !koneksi.isValid(1)) {
                koneksi = koneksiDB.condb();
            }
        } catch (Exception e) {
            koneksi = koneksiDB.condb();
        }
        return koneksi;
    }

    public SatuSehatCekNIK(){
        super();
        try {
            link=koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : "+e);
        }
    }

    private File resolveCacheFile(String fileName) {
        File f1 = new File("./cache/" + fileName);
        if (f1.exists()) {
            return f1;
        }
        File f2 = new File("../cache/" + fileName);
        if (f2.exists()) {
            return f2;
        }
        return f1;
    }

    private JsonNode readCacheTree(String fileName, String rootField) {
        File f = resolveCacheFile(fileName);
        if (!f.exists()) {
            return mapper.createArrayNode();
        }
        try (FileReader fr = new FileReader(f)) {
            return mapper.readTree(fr).path(rootField);
        } catch (Exception e) {
            System.out.println("Notif cache wilayah (" + fileName + "): " + e);
            return mapper.createArrayNode();
        }
    }

    public void tampil(String cari) {
        try{
            birthDate="";province="";provincename="";city="";cityname="";district="";districtname="";village="";villagename="";
            rt="";rw="";line="";postalCode="";gender="";noktp="";idpasien="";maritalStatus="";name="";phone="";email="";
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            json=api.getRest().exchange(link+"/Patient?identifier=https://fhir.kemkes.go.id/id/nik|"+cari, HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            for(JsonNode list:root.path("entry")){
                idpasien=list.path("resource").path("id").asText();
                noktp=cari;
                try{
                    json=api.getRest().exchange(link+"/Patient/"+idpasien, HttpMethod.GET, requestEntity, String.class).getBody();
                    root = mapper.readTree(json);
                    gender = root.path("gender").asText().toLowerCase().equals("male")?"Laki-laki":"Perempuan";
                    birthDate = root.path("birthDate").asText();
                    maritalStatus = root.path("maritalStatus").path("text").asText().toLowerCase().equals("married")?"Menikah":"Belum Menikah";
                    for(JsonNode listname:root.path("name")){
                        name=listname.path("text").asText();
                    }
                    for(JsonNode listtelecom:root.path("telecom")){
                        if(listtelecom.path("system").asText().equals("phone")){
                            phone=listtelecom.path("value").asText();
                        }else if(listtelecom.path("system").asText().equals("email")){
                            email=listtelecom.path("value").asText();
                        }
                    }
                    for(JsonNode listaddress:root.path("address")){
                        line=listaddress.path("line").get(0).asText();
                        postalCode=listaddress.path("postalCode").asText();
                        for(JsonNode listextension:listaddress.path("extension")){
                            for(JsonNode listextensionextension:listextension.path("extension")){
                                if(listextensionextension.path("url").asText().equals("province")){
                                    province=listextensionextension.path("valueCode").asText();
                                }else if(listextensionextension.path("url").asText().equals("city")){
                                    city=listextensionextension.path("valueCode").asText();
                                }else if(listextensionextension.path("url").asText().equals("district")){
                                    district=listextensionextension.path("valueCode").asText();
                                }else if(listextensionextension.path("url").asText().equals("village")){
                                    village=listextensionextension.path("valueCode").asText();
                                }else if(listextensionextension.path("url").asText().equals("rt")){
                                    rt=listextensionextension.path("valueCode").asText();
                                }else if(listextensionextension.path("url").asText().equals("rw")){
                                    rw=listextensionextension.path("valueCode").asText();
                                }
                            }
                        }
                    }
                }catch(Exception e){
                    System.out.println("Notifikasi : "+e);
                }
                lookupRegionNames();
            }
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
        }

        if(name.equals("")){
            System.out.println("Info SatuSehatCekNIK: Belum ada data di Server Satu Sehat untuk "+cari);
        }
    }

    private void lookupRegionNames() {
        for(JsonNode listkelurahan:readCacheTree("kelurahan.iyem","kelurahan")){
            if(listkelurahan.path("id").asText().toLowerCase().equals(village)&&listkelurahan.path("id_kecamatan").asText().equals(district)){
                villagename=listkelurahan.path("nama").asText();
            }
        }
        for(JsonNode listkcamatan:readCacheTree("kecamatan.iyem","kecamatan")){
            if(listkcamatan.path("id").asText().toLowerCase().equals(district)&&listkcamatan.path("id_kabupaten").asText().equals(city)){
                districtname=listkcamatan.path("nama").asText();
            }
        }
        for(JsonNode listkabupaten:readCacheTree("kabupaten.iyem","kabupaten")){
            if(listkabupaten.path("id").asText().toLowerCase().equals(city)&&listkabupaten.path("id_propinsi").asText().equals(province)){
                cityname=listkabupaten.path("nama").asText();
            }
        }
        for(JsonNode listpropinsi:readCacheTree("propinsi.iyem","propinsi")){
            if(listpropinsi.path("id").asText().toLowerCase().equals(province)){
                provincename=listpropinsi.path("nama").asText();
            }
        }
    }

    private void initCache(){
        cacheInitialized=true;
    }

    public String tampilIDPasien(String cari) {
        idpasien="";
        lastErrorCreatePatient="";
        if(cari==null) return idpasien;
        cari = cari.trim();
        if(cari.equals("") || cari.equals("-") || cari.matches("^0+$")) return idpasien;

        initCache();
        try{
            psCache=getConnection().prepareStatement("select ihs_number from satu_sehat_cache_ihs_pasien where no_ktp=? ");
            psCache.setString(1,cari);
            rsCache=psCache.executeQuery();
            if(rsCache.next()){
                idpasien=rsCache.getString("ihs_number");
                rsCache.close(); psCache.close();
                if(idpasien != null && !idpasien.trim().isEmpty()){
                    return idpasien.trim();
                }
            }
            rsCache.close(); psCache.close();
        }catch(Exception e){ 
            System.out.println("Notif cache read: "+e); 
            koneksi = null;
        }

        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            json=api.getRest().exchange(link+"/Patient?identifier=https://fhir.kemkes.go.id/id/nik|"+cari, HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            for(JsonNode list:root.path("entry")){
                idpasien=list.path("resource").path("id").asText();
            }
            if(!idpasien.equals("")){
                try{
                    Sequel.queryu2tf("insert into satu_sehat_cache_ihs_pasien values(?,?) on duplicate key update ihs_number=values(ihs_number)",2,new String[]{cari,idpasien});
                }catch(Exception e){ System.out.println("Notif cache save: "+e); }
            }
        }catch(Exception e){
            idpasien="";
            System.out.println("Notifikasi : "+e);
        }

        if(idpasien.equals("")){
            if(cari.matches("\\d{16}")){
                System.out.println("Patient NIK "+cari+" tidak ditemukan di Satu Sehat, mencoba create baru...");
                idpasien = createPatientByNIK(cari);
            } else {
                lastErrorCreatePatient = "NIK tidak valid 16 digit (" + cari + ")";
            }
        }

        return idpasien;
    }

    public String tampilIDPasienByNikIbu(String nikIbu) {
        return tampilIDPasienByNikIbu(nikIbu, "", "");
    }

    public String tampilIDPasienByNikIbu(String nikIbu, String tglLahir, String gender) {
        if(nikIbu==null) return "";
        nikIbu = nikIbu.trim();
        if(nikIbu.equals("") || !nikIbu.matches("\\d{16}")) return "";
        tglLahir = (tglLahir == null) ? "" : tglLahir.trim();
        gender = (gender == null) ? "" : gender.trim().toLowerCase();

        if(!tglLahir.isEmpty()){
            String id = queryPatientByNikIbuUrl(
                link+"/Patient?identifier=https://fhir.kemkes.go.id/id/nik-ibu|"+nikIbu+"&birthdate="+tglLahir,
                tglLahir, gender
            );
            if(!id.isEmpty()) return id;
        }
        return queryPatientByNikIbuUrl(
            link+"/Patient?identifier=https://fhir.kemkes.go.id/id/nik-ibu|"+nikIbu,
            tglLahir, gender
        );
    }

    private String queryPatientByNikIbuUrl(String url, String tglLahir, String gender) {
        String idBayi="";
        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            json=api.getRest().exchange(url, HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            JsonNode entries = root.path("entry");
            if(entries.isArray() && entries.size() > 0){
                for(JsonNode list : entries){
                    JsonNode res = list.path("resource");
                    String candId = res.path("id").asText();
                    String candBirth = res.path("birthDate").asText();
                    String candGender = res.path("gender").asText().toLowerCase();
                    boolean birthOk = tglLahir.isEmpty() || candBirth.isEmpty() || candBirth.equals(tglLahir);
                    boolean genderOk = gender.isEmpty() || candGender.isEmpty() || candGender.equals(gender);
                    if(!candId.isEmpty() && birthOk && genderOk){
                        idBayi = candId;
                        break;
                    }
                }
                if(idBayi.isEmpty() && entries.size() == 1 && tglLahir.isEmpty()){
                    idBayi = entries.get(0).path("resource").path("id").asText();
                }
            }
        }catch(Exception e){
            idBayi="";
            System.out.println("Notifikasi nik-ibu : "+e);
        }
        return idBayi;
    }

    public String createPatientBayiByNikIbu(String nikIbu, String nmIbu, String jk, String tglLahir, String noRawat, String noRkmBayi) {
        lastErrorCreatePatient = "";
        if(nikIbu == null) return "";
        nikIbu = nikIbu.trim();
        if(!nikIbu.matches("\\d{16}")){
            lastErrorCreatePatient = "NIK Ibu tidak valid 16 digit (" + nikIbu + ")";
            return "";
        }
        if(tglLahir == null || !tglLahir.trim().matches("\\d{4}-\\d{2}-\\d{2}")){
            lastErrorCreatePatient = "Tanggal lahir bayi tidak valid (" + tglLahir + ")";
            return "";
        }
        tglLahir = tglLahir.trim();
        String gender = (jk != null && (jk.equalsIgnoreCase("P") || jk.equalsIgnoreCase("Perempuan") || jk.equalsIgnoreCase("female"))) ? "female" : "male";

        String existing = tampilIDPasienByNikIbu(nikIbu, tglLahir, gender);
        if(!existing.isEmpty()){
            simpanMappingIhsBayi(noRawat, noRkmBayi, existing, nikIbu, nmIbu);
            return existing;
        }

        return postPatientBayiByNikIbu(nikIbu, nmIbu, jk, tglLahir, noRawat, noRkmBayi);
    }

    private String postPatientBayiByNikIbu(String nikIbu, String nmIbu, String jk, String tglLahir, String noRawat, String noRkmBayi) {
        if(!isUsiaBayiBaruLahir(tglLahir)){
            lastErrorCreatePatient = "Usia bayi dari tgl_lahir (" + tglLahir + ") sudah lebih dari 60 hari (Rule 10397). Wajib gunakan NIK anak.";
            return "";
        }
        String gender = (jk != null && (jk.equalsIgnoreCase("P") || jk.equalsIgnoreCase("Perempuan") || jk.equalsIgnoreCase("female"))) ? "female" : "male";

        if(nmIbu == null || nmIbu.trim().isEmpty() || nmIbu.trim().equals("-")){
            String nmDb = Sequel.cariIsi("select nm_pasien from pasien where no_ktp=? limit 1", nikIbu);
            nmIbu = (nmDb != null && !nmDb.trim().isEmpty()) ? nmDb.trim() : "Ibu";
        } else {
            nmIbu = nmIbu.trim();
        }

        String nmIbuClean = nmIbu.replaceAll("(?i)^(NY\\.?|TN\\.?|NN\\.?)\\s*", "").trim().replaceAll("\"", "'");
        if(nmIbuClean.isEmpty()) nmIbuClean = "Ibu";

        String rsProp = koneksiDB.PROPINSISATUSEHAT();
        String rsKab = koneksiDB.KABUPATENSATUSEHAT();
        String rsKec = koneksiDB.KECAMATANSATUSEHAT();
        String rsKel = koneksiDB.KELURAHANSATUSEHAT();
        String rsPos = koneksiDB.KODEPOSSATUSEHAT();
        if(rsProp == null || rsProp.trim().isEmpty()) rsProp = "35";
        if(rsKab == null || rsKab.trim().isEmpty()) rsKab = "3529";
        if(rsKec == null || rsKec.trim().isEmpty()) rsKec = "352901";
        if(rsKel == null || rsKel.trim().isEmpty()) rsKel = "3529012005";
        if(rsPos == null) rsPos = "";

        String jsonPayload =
            "{" +
                "\"resourceType\":\"Patient\"," +
                "\"meta\":{\"profile\":[\"https://fhir.kemkes.go.id/r4/StructureDefinition/Patient\"]}," +
                "\"identifier\":[{" +
                    "\"use\":\"official\"," +
                    "\"system\":\"https://fhir.kemkes.go.id/id/nik-ibu\"," +
                    "\"value\":\"" + nikIbu + "\"" +
                "}]," +
                "\"name\":[{\"use\":\"official\",\"text\":\"By Ny " + nmIbuClean + "\"}]," +
                "\"gender\":\"" + gender + "\"," +
                "\"birthDate\":\"" + tglLahir + "\"," +
                "\"multipleBirthInteger\":1," +
                "\"address\":[{" +
                    "\"use\":\"home\"," +
                    "\"line\":[\"-\"]," +
                    "\"city\":\"" + rsKab + "\"," +
                    "\"postalCode\":\"" + rsPos + "\"," +
                    "\"country\":\"ID\"," +
                    "\"extension\":[{" +
                        "\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/administrativeCode\"," +
                        "\"extension\":[" +
                            "{\"url\":\"province\",\"valueCode\":\"" + rsProp + "\"}," +
                            "{\"url\":\"city\",\"valueCode\":\"" + rsKab + "\"}," +
                            "{\"url\":\"district\",\"valueCode\":\"" + rsKec + "\"}," +
                            "{\"url\":\"village\",\"valueCode\":\"" + rsKel + "\"}" +
                        "]" +
                    "}]" +
                "}]" +
            "}";

        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/Patient", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            LogSatuSehat.catat(noRawat != null ? noRawat : noRkmBayi, "Patient-Bayi", "POST", jsonPayload, id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            if(!id.isEmpty()){
                simpanMappingIhsBayi(noRawat, noRkmBayi, id, nikIbu, nmIbuClean);
            }
            return id;
        }catch(HttpStatusCodeException e){
            lastErrorCreatePatient = "HTTP " + e.getStatusCode() + ": " + e.getResponseBodyAsString();
            System.out.println("Notifikasi Create Patient Bayi HTTP Error: " + lastErrorCreatePatient);
            LogSatuSehat.catat(noRawat != null ? noRawat : noRkmBayi, "Patient-Bayi", "POST", jsonPayload, "", lastErrorCreatePatient, "Gagal", e.toString());
        }catch(Exception e){
            lastErrorCreatePatient = e.getMessage() != null ? e.getMessage() : e.toString();
            System.out.println("Notifikasi Create Patient Bayi: " + lastErrorCreatePatient);
            LogSatuSehat.catat(noRawat != null ? noRawat : noRkmBayi, "Patient-Bayi", "POST", jsonPayload, "", lastErrorCreatePatient, "Gagal", e.toString());
        }
        return "";
    }

    private boolean isUsiaBayiBaruLahir(String tglLahir) {
        if(tglLahir == null || !tglLahir.trim().matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        try{
            long hari = ChronoUnit.DAYS.between(LocalDate.parse(tglLahir.trim()), LocalDate.now());
            return hari >= 0 && hari <= 60;
        }catch(Exception e){
            return false;
        }
    }

    private void simpanMappingIhsBayi(String noRawat, String noRkmBayi, String ihsBayi, String nikIbu, String nmIbu) {
        if(ihsBayi == null || ihsBayi.trim().isEmpty()) return;
        try{
            if(noRawat != null && !noRawat.trim().isEmpty() && !noRawat.trim().equals("-")){
                Sequel.queryu2tf("replace into satu_sehat_bayi_baru_lahir(no_rawat,ihs_bayi,tgl_kirim) values(?,?,now())", 2, new String[]{noRawat.trim(), ihsBayi.trim()});
            }
            if(noRkmBayi != null && !noRkmBayi.trim().isEmpty()){
                Sequel.queryu2tf("replace into satu_sehat_bayi_baru_lahir(no_rawat,ihs_bayi,tgl_kirim) values(?,?,now())", 2, new String[]{noRkmBayi.trim(), ihsBayi.trim()});
                if(nikIbu != null && nikIbu.trim().matches("\\d{16}")){
                    String rmIbu = Sequel.cariIsi("select no_rkm_medis from pasien where no_ktp=? and no_rkm_medis<>? limit 1", nikIbu.trim(), noRkmBayi.trim());
                    Sequel.queryu2tf(
                        "replace into bayi_ibu_mapping (no_rkm_medis_bayi, no_rkm_medis_ibu, nik_ibu, nama_ibu) values (?,?,?,?)",
                        4, new String[]{noRkmBayi.trim(), rmIbu != null ? rmIbu : "", nikIbu.trim(), nmIbu != null ? nmIbu : ""}
                    );
                }
            }
        }catch(Exception e){
            System.out.println("Notif simpanMappingIhsBayi: " + e);
        }
    }

    public String resolvePatientIHS(String noRawat, String noRkmMedis, String noKtpPasien, String nmPasien) {
        lastErrorCreatePatient = "";
        noRawat = noRawat == null ? "" : noRawat.trim();
        noRkmMedis = noRkmMedis == null ? "" : noRkmMedis.trim();
        noKtpPasien = noKtpPasien == null ? "" : noKtpPasien.trim();
        nmPasien = nmPasien == null ? "" : nmPasien.trim();

        String jk = "", tglLahir = "", nmIbuDb = "";
        if(!noRkmMedis.isEmpty()){
            PreparedStatement psP = null;
            ResultSet rsP = null;
            try{
                psP = getConnection().prepareStatement("select nm_pasien, no_ktp, jk, tgl_lahir, nm_ibu from pasien where no_rkm_medis=? limit 1");
                psP.setString(1, noRkmMedis);
                rsP = psP.executeQuery();
                if(rsP.next()){
                    if(nmPasien.isEmpty() && rsP.getString("nm_pasien") != null) nmPasien = rsP.getString("nm_pasien").trim();
                    if(noKtpPasien.isEmpty() && rsP.getString("no_ktp") != null) noKtpPasien = rsP.getString("no_ktp").trim();
                    if(rsP.getString("jk") != null) jk = rsP.getString("jk").trim();
                    if(rsP.getString("tgl_lahir") != null) tglLahir = rsP.getString("tgl_lahir").trim();
                    if(rsP.getString("nm_ibu") != null) nmIbuDb = rsP.getString("nm_ibu").trim();
                }
            }catch(Exception e){
                System.out.println("Notif resolvePatientIHS read pasien: " + e);
            }finally{
                try{ if(rsP != null) rsP.close(); }catch(Exception ignored){}
                try{ if(psP != null) psP.close(); }catch(Exception ignored){}
            }
        }

        String errNikPasien = "";
        if(noKtpPasien.matches("\\d{16}") && !noKtpPasien.matches("^0+$")){
            String id = tampilIDPasien(noKtpPasien);
            if(!id.isEmpty()) return id;
            errNikPasien = lastErrorCreatePatient;
        }

        if(!noRawat.isEmpty() || !noRkmMedis.isEmpty()){
            String cachedBayi = Sequel.cariIsi(
                "select ihs_bayi from satu_sehat_bayi_baru_lahir where (no_rawat=? or no_rawat=?) and ihs_bayi is not null and ihs_bayi<>'' limit 1",
                noRawat.isEmpty() ? noRkmMedis : noRawat,
                noRkmMedis.isEmpty() ? noRawat : noRkmMedis
            );
            if(cachedBayi != null && !cachedBayi.trim().isEmpty()){
                return cachedBayi.trim();
            }
        }

        String nmLower = nmPasien.toLowerCase();
        boolean isBayi = nmLower.startsWith("by ") || nmLower.startsWith("by.") || nmLower.startsWith("bayi ")
                || (!noRkmMedis.isEmpty() && Sequel.cariInteger("select count(1) from pasien_bayi where no_rkm_medis=?", noRkmMedis) > 0)
                || (!noRawat.isEmpty() && Sequel.cariInteger("select count(1) from penilaian_bayi_baru_lahir where no_rawat=?", noRawat) > 0)
                || (!noRkmMedis.isEmpty() && Sequel.cariInteger("select count(1) from bayi_ibu_mapping where no_rkm_medis_bayi=?", noRkmMedis) > 0);
        boolean umurBayiBaruLahir = isUsiaBayiBaruLahir(tglLahir);
        if(umurBayiBaruLahir){
            isBayi = true;
        }

        String nikIbu = "", nmIbu = nmIbuDb;
        if(!noRkmMedis.isEmpty()){
            PreparedStatement psBim = null;
            ResultSet rsBim = null;
            try{
                psBim = getConnection().prepareStatement(
                    "select coalesce(nullif(bim.nik_ibu,''), nullif(ibu.no_ktp,''), '') as nik_ibu, " +
                    "coalesce(nullif(ibu.nm_pasien,''), nullif(bim.nama_ibu,''), '') as nm_ibu " +
                    "from bayi_ibu_mapping bim left join pasien ibu on ibu.no_rkm_medis=bim.no_rkm_medis_ibu " +
                    "where bim.no_rkm_medis_bayi=? limit 1"
                );
                psBim.setString(1, noRkmMedis);
                rsBim = psBim.executeQuery();
                if(rsBim.next()){
                    if(rsBim.getString("nik_ibu") != null) nikIbu = rsBim.getString("nik_ibu").trim();
                    if(rsBim.getString("nm_ibu") != null && !rsBim.getString("nm_ibu").trim().isEmpty()) nmIbu = rsBim.getString("nm_ibu").trim();
                }
            }catch(Exception ignored){
            }finally{
                try{ if(rsBim != null) rsBim.close(); }catch(Exception ignored){}
                try{ if(psBim != null) psBim.close(); }catch(Exception ignored){}
            }
        }
        if(nikIbu.isEmpty() && !noRawat.isEmpty()){
            nikIbu = Sequel.cariIsi("select ibu.no_ktp from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=? limit 1", noRawat);
            if(nmIbu.isEmpty()){
                nmIbu = Sequel.cariIsi("select ibu.nm_pasien from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=? limit 1", noRawat);
            }
        }
        if(nikIbu.isEmpty() && !noRawat.isEmpty()){
            nikIbu = Sequel.cariIsi("select p.no_ktp from ranap_gabung rg inner join reg_periksa rp on rp.no_rawat=rg.no_rawat inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis where rg.no_rawat2=? limit 1", noRawat);
        }
        if(nikIbu.isEmpty() && isBayi && !nmIbuDb.isEmpty() && !nmIbuDb.equals("-")){
            PreparedStatement psIbu = null;
            ResultSet rsIbu = null;
            try{
                psIbu = getConnection().prepareStatement("select no_ktp from pasien where nm_pasien=? and jk='P' and no_ktp regexp '^[0-9]{16}$' limit 2");
                psIbu.setString(1, nmIbuDb);
                rsIbu = psIbu.executeQuery();
                if(rsIbu.next()){
                    String cand = rsIbu.getString(1);
                    if(!rsIbu.next()){
                        nikIbu = cand;
                    }
                }
            }catch(Exception ignored){
            }finally{
                try{ if(rsIbu != null) rsIbu.close(); }catch(Exception ignored){}
                try{ if(psIbu != null) psIbu.close(); }catch(Exception ignored){}
            }
        }
        if(nikIbu.isEmpty() && isBayi && noKtpPasien.matches("\\d{16}") && !noRkmMedis.isEmpty()){
            String ibuLain = Sequel.cariIsi("select no_ktp from pasien where no_ktp=? and no_rkm_medis<>? and jk='P' limit 1", noKtpPasien, noRkmMedis);
            if(ibuLain != null && !ibuLain.trim().isEmpty()){
                nikIbu = ibuLain.trim();
            }
        }

        if(nikIbu != null && nikIbu.trim().matches("\\d{16}")){
            nikIbu = nikIbu.trim();
            String genderFhir = jk.equalsIgnoreCase("P") ? "female" : (jk.equalsIgnoreCase("L") ? "male" : "");
            String idBayi = tampilIDPasienByNikIbu(nikIbu, tglLahir, genderFhir);
            if(idBayi.isEmpty() && umurBayiBaruLahir){
                idBayi = postPatientBayiByNikIbu(nikIbu, nmIbu, jk, tglLahir, noRawat, noRkmMedis);
            }
            if(!idBayi.isEmpty()){
                simpanMappingIhsBayi(noRawat, noRkmMedis, idBayi, nikIbu, nmIbu);
                return idBayi;
            }
        }

        if(!errNikPasien.isEmpty()){
            lastErrorCreatePatient = "NIK " + noKtpPasien + " (tgl_lahir SIMRS: " + tglLahir + ") ditolak SATUSEHAT: " + errNikPasien;
        } else if(lastErrorCreatePatient.isEmpty() && isBayi){
            if(nikIbu == null || nikIbu.trim().isEmpty()){
                lastErrorCreatePatient = "Bayi belum memiliki NIK & belum terhubung ke NIK Ibu.";
            } else if(!umurBayiBaruLahir){
                lastErrorCreatePatient = "Bayi berusia > 60 hari (Rule 10397) dan belum terdaftar via nik-ibu.";
            }
        }
        return "";
    }

    public String createPatientByNIK(String nik) {
        String ihsNumber="";
        lastErrorCreatePatient="";
        if(nik==null||nik.equals("")||nik.length()<16) return ihsNumber;

        try{
            psCache=getConnection().prepareStatement(
                "select p.nm_pasien,p.no_ktp,p.jk,p.tmp_lahir,p.tgl_lahir,p.alamat,p.no_tlp,p.email,p.stts_nikah,"+
                "kel.nm_kel,kec.nm_kec,kab.nm_kab,prop.nm_prop "+
                "from pasien p "+
                "left join kelurahan kel on kel.kd_kel=p.kd_kel "+
                "left join kecamatan kec on kec.kd_kec=p.kd_kec "+
                "left join kabupaten kab on kab.kd_kab=p.kd_kab "+
                "left join propinsi prop on prop.kd_prop=p.kd_prop "+
                "where p.no_ktp=? limit 1");
            psCache.setString(1,nik);
            rsCache=psCache.executeQuery();

            if(!rsCache.next()){
                rsCache.close(); psCache.close();
                return ihsNumber;
            }

            String nmPasien=rsCache.getString("nm_pasien");
            String jk=rsCache.getString("jk");
            String tglLahir=rsCache.getString("tgl_lahir");
            String alamat=rsCache.getString("alamat");
            String noTlp=rsCache.getString("no_tlp");
            String emailPasien=rsCache.getString("email");
            String sttsNikah=rsCache.getString("stts_nikah");
            String nmKel=rsCache.getString("nm_kel");
            String nmKec=rsCache.getString("nm_kec");
            String nmKab=rsCache.getString("nm_kab");
            String nmProp=rsCache.getString("nm_prop");
            rsCache.close(); psCache.close();

            if(nmPasien==null||nmPasien.equals("")){
                return ihsNumber;
            }

            String gender = "male";
            if(jk!=null && (jk.equalsIgnoreCase("P") || jk.equalsIgnoreCase("Perempuan") || jk.equalsIgnoreCase("W") || jk.equalsIgnoreCase("Wanita"))) {
                gender = "female";
            }

            String maritalCode = "S";
            if(sttsNikah!=null){
                String sttsUpper = sttsNikah.trim().toUpperCase();
                if(!sttsUpper.contains("BELUM") && !sttsUpper.contains("TIDAK")){
                    if(sttsUpper.contains("MENIKAH") || sttsUpper.equals("KAWIN")) maritalCode = "M";
                    else if(sttsUpper.contains("JANDA")) maritalCode = "W";
                    else if(sttsUpper.contains("DUDHA") || sttsUpper.contains("DUDA")) maritalCode = "D";
                }
            }

            String rsProp = koneksiDB.PROPINSISATUSEHAT();
            String rsKab = koneksiDB.KABUPATENSATUSEHAT();
            String rsKec = koneksiDB.KECAMATANSATUSEHAT();
            String rsKel = koneksiDB.KELURAHANSATUSEHAT();
            if(rsProp==null || rsProp.trim().isEmpty()) rsProp = "35";
            if(rsKab==null || rsKab.trim().isEmpty()) rsKab = "3529";
            if(rsKec==null || rsKec.trim().isEmpty()) rsKec = "352901";
            if(rsKel==null || rsKel.trim().isEmpty()) rsKel = "3529012005";

            String nikProp="", nikKab="", nikKec="";
            if(nik!=null && nik.matches("^\\d{6,}.*")){
                nikProp = nik.substring(0,2);
                nikKab = nik.substring(0,4);
                nikKec = nik.substring(0,6);
                if(nikProp.equals("95") && nikKab.equals("9529")){
                    nikProp = rsProp;
                    nikKab = rsKab;
                    nikKec = rsProp + nik.substring(2,6);
                }
            }

            String kodeProp="",kodeKab="",kodeKec="",kodeKel="";
            try{
                String propCari = nmProp!=null?nmProp.trim().toUpperCase():"";
                String kabCari = nmKab!=null?nmKab.trim().toUpperCase():"";
                String kecCari = nmKec!=null?nmKec.trim().toUpperCase():"";
                String kelCari = nmKel!=null?nmKel.trim().toUpperCase():"";

                for(JsonNode prop:readCacheTree("propinsi.iyem","propinsi")){
                    if(!propCari.equals("") && prop.path("nama").asText().toUpperCase().contains(propCari)){
                        String id = prop.path("id").asText();
                        if(id.length() == 2) {
                            kodeProp = id;
                            break;
                        }
                    }
                }
                if(kodeProp.equals("")) kodeProp = !nikProp.isEmpty()?nikProp:rsProp;

                for(JsonNode kab:readCacheTree("kabupaten.iyem","kabupaten")){
                    String nmKabCache=kab.path("nama").asText().toUpperCase();
                    if(!kabCari.equals("") && (nmKabCache.contains(kabCari)||kabCari.contains(nmKabCache))){
                        if(kab.path("id_propinsi").asText().equals(kodeProp)){
                            String id = kab.path("id").asText();
                            if(id.length() == 4) {
                                kodeKab = id;
                                break;
                            }
                        }
                    }
                }
                if(kodeKab.equals("")) kodeKab = !nikKab.isEmpty() && nikKab.startsWith(kodeProp)?nikKab:rsKab;

                for(JsonNode kec:readCacheTree("kecamatan.iyem","kecamatan")){
                    String nmKecCache=kec.path("nama").asText().toUpperCase();
                    if(!kecCari.equals("") && (nmKecCache.contains(kecCari)||kecCari.contains(nmKecCache))){
                        if(kec.path("id_kabupaten").asText().equals(kodeKab)){
                            String id = kec.path("id").asText();
                            if(id.length() == 6) {
                                kodeKec = id;
                                break;
                            }
                        }
                    }
                }
                if(kodeKec.equals("")){
                    kodeKec = (!nikKec.isEmpty() && nikKec.length() == 6 && nikKec.startsWith(kodeKab)) ? nikKec : rsKec;
                }

                for(JsonNode kel:readCacheTree("kelurahan.iyem","kelurahan")){
                    String nmKelCache=kel.path("nama").asText().toUpperCase();
                    if(!kelCari.equals("") && (nmKelCache.contains(kelCari)||kelCari.contains(nmKelCache))){
                        if(kel.path("id_kecamatan").asText().equals(kodeKec)){
                            String id = kel.path("id").asText();
                            if(id.length() == 10 && id.startsWith(kodeKec)) {
                                kodeKel = id;
                                break;
                            }
                        }
                    }
                }

                if(kodeProp.length() != 2) kodeProp = rsProp;
                if(kodeKab.length() != 4 || !kodeKab.startsWith(kodeProp)) kodeKab = rsKab;
                if(kodeKec.length() != 6 || !kodeKec.startsWith(kodeKab)) kodeKec = rsKec;
                if(kodeKel.length() != 10 || !kodeKel.startsWith(kodeKec)){
                    if(kodeKec.equals(rsKec)){
                        kodeKel = rsKel;
                    } else {
                        kodeKel = rsKel;
                        kodeKec = rsKec;
                        kodeKab = rsKab;
                        kodeProp = rsProp;
                    }
                }
            }catch(Exception e){
                kodeProp = rsProp;
                kodeKab = rsKab;
                kodeKec = rsKec;
                kodeKel = rsKel;
                System.out.println("Notif mapping wilayah: "+e);
            }

            if(tglLahir == null || tglLahir.trim().isEmpty() || tglLahir.trim().startsWith("0000-00-00")){
                String parsed = parseBirthDateFromNIK(nik, "");
                if(!parsed.isEmpty()) tglLahir = parsed;
            }

            String effectiveBirthDate = tglLahir;
            String payload = buildPatientJsonByNIK(
                nik, nmPasien, gender, effectiveBirthDate, alamat, nmKab, noTlp, emailPasien,
                kodeProp, kodeKab, kodeKec, kodeKel, maritalCode, true
            );
            ihsNumber = postPatientByNIKJson(nik, payload);

            if(ihsNumber.isEmpty() && lastErrorCreatePatient != null && lastErrorCreatePatient.toUpperCase().contains("TANGGAL_LAHIR TIDAK SESUAI")){
                String nikBirthDate = parseBirthDateFromNIK(nik, tglLahir);
                if(!nikBirthDate.isEmpty() && !nikBirthDate.equals(tglLahir != null ? tglLahir.trim() : "")){
                    effectiveBirthDate = nikBirthDate;
                    lastErrorCreatePatient = "";
                    String retryPayload = buildPatientJsonByNIK(
                        nik, nmPasien, gender, effectiveBirthDate, alamat, nmKab, noTlp, emailPasien,
                        kodeProp, kodeKab, kodeKec, kodeKel, maritalCode, true
                    );
                    ihsNumber = postPatientByNIKJson(nik, retryPayload);
                }
            }

            if(ihsNumber.isEmpty() && lastErrorCreatePatient != null && lastErrorCreatePatient.toUpperCase().contains("FAILED TO CREATE PATIENT")){
                lastErrorCreatePatient = "";
                String minimalPayload = buildPatientJsonByNIK(
                    nik, nmPasien, gender, effectiveBirthDate, alamat, nmKab, noTlp, emailPasien,
                    kodeProp, kodeKab, kodeKec, kodeKel, maritalCode, false
                );
                ihsNumber = postPatientByNIKJson(nik, minimalPayload);
            }

            if(ihsNumber.isEmpty() && lastErrorCreatePatient != null && lastErrorCreatePatient.toUpperCase().contains("PATIENT DATA EXISTS")){
                String existingId = tampilIDPasienByNameBirthGender(nik, normalizePatientName(nmPasien), effectiveBirthDate, gender);
                if(!existingId.isEmpty()){
                    ihsNumber = existingId;
                    lastErrorCreatePatient = "";
                }
            }
        }catch(Exception e){
            lastErrorCreatePatient = e.getMessage() != null ? e.getMessage() : e.toString();
            System.out.println("Notifikasi Create Patient : "+e);
            koneksi = null;
        }
        return ihsNumber;
    }

    private String buildPatientJsonByNIK(String nik, String nmPasien, String gender, String tglLahir, String alamat,
            String nmKab, String noTlp, String emailPasien, String kodeProp, String kodeKab, String kodeKec, String kodeKel,
            String maritalCode, boolean includeOptionalDemographics) {
        try {
            ObjectNode rootNode = mapper.createObjectNode();
            rootNode.put("resourceType", "Patient");

            ObjectNode metaNode = rootNode.putObject("meta");
            ArrayNode profileArr = metaNode.putArray("profile");
            profileArr.add("https://fhir.kemkes.go.id/r4/StructureDefinition/Patient");

            ArrayNode idArr = rootNode.putArray("identifier");
            ObjectNode idObj = idArr.addObject();
            idObj.put("use", "official");
            idObj.put("system", "https://fhir.kemkes.go.id/id/nik");
            idObj.put("value", nik);

            rootNode.put("active", true);

            String cleanName = normalizePatientName(nmPasien);
            ArrayNode nameArr = rootNode.putArray("name");
            ObjectNode nameObj = nameArr.addObject();
            nameObj.put("use", "official");
            nameObj.put("text", cleanName);

            if(includeOptionalDemographics){
                ArrayNode telecomArr = mapper.createArrayNode();
                if(noTlp != null && !noTlp.trim().isEmpty() && !noTlp.trim().equals("-")){
                    ObjectNode phoneObj = telecomArr.addObject();
                    phoneObj.put("system", "phone");
                    phoneObj.put("value", noTlp.trim());
                    phoneObj.put("use", "mobile");
                }
                if(emailPasien != null && !emailPasien.trim().isEmpty() && !emailPasien.trim().equals("-") && emailPasien.contains("@")){
                    ObjectNode emailObj = telecomArr.addObject();
                    emailObj.put("system", "email");
                    emailObj.put("value", emailPasien.trim());
                    emailObj.put("use", "home");
                }
                if(telecomArr.size() > 0){
                    rootNode.set("telecom", telecomArr);
                }
            }

            rootNode.put("gender", gender);
            if(tglLahir != null && !tglLahir.trim().isEmpty()){
                rootNode.put("birthDate", tglLahir.trim());
            }
            rootNode.put("multipleBirthBoolean", false);

            String cleanAlamat = (alamat != null && !alamat.trim().isEmpty() && !alamat.trim().equals("-")) ? alamat.trim() : "-";
            String cleanCity = (nmKab != null && !nmKab.trim().isEmpty() && !nmKab.trim().equals("-")) ? nmKab.trim() : "";
            String rsPos = "";
            try {
                rsPos = koneksiDB.KODEPOSSATUSEHAT();
                if(rsPos == null) rsPos = "";
                rsPos = rsPos.trim();
            } catch(Exception ignored){}

            ArrayNode addrArr = rootNode.putArray("address");
            ObjectNode addrObj = addrArr.addObject();
            addrObj.put("use", "home");
            addrObj.putArray("line").add(cleanAlamat);
            if(!cleanCity.isEmpty()){
                addrObj.put("city", cleanCity);
            }
            if(!rsPos.isEmpty()){
                addrObj.put("postalCode", rsPos);
            }
            addrObj.put("country", "ID");

            ArrayNode addrExtArr = addrObj.putArray("extension");
            ObjectNode adminExt = addrExtArr.addObject();
            adminExt.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/administrativeCode");
            ArrayNode adminItems = adminExt.putArray("extension");
            addAdminCodeExt(adminItems, "province", kodeProp);
            addAdminCodeExt(adminItems, "city", kodeKab);
            addAdminCodeExt(adminItems, "district", kodeKec);
            addAdminCodeExt(adminItems, "village", kodeKel);
            if(includeOptionalDemographics){
                String rtVal = extractRtRw(cleanAlamat, "RT");
                String rwVal = extractRtRw(cleanAlamat, "RW");
                if(!rtVal.isEmpty()) addAdminCodeExt(adminItems, "rt", rtVal);
                if(!rwVal.isEmpty()) addAdminCodeExt(adminItems, "rw", rwVal);

                String maritalDisplay = "Never Married";
                if("M".equals(maritalCode)) maritalDisplay = "Married";
                else if("W".equals(maritalCode)) maritalDisplay = "Widowed";
                else if("D".equals(maritalCode)) maritalDisplay = "Divorced";

                ObjectNode maritalObj = rootNode.putObject("maritalStatus");
                ObjectNode maritalCoding = maritalObj.putArray("coding").addObject();
                maritalCoding.put("system", "http://terminology.hl7.org/CodeSystem/v3-MaritalStatus");
                maritalCoding.put("code", maritalCode);
                maritalCoding.put("display", maritalDisplay);
                maritalObj.put("text", maritalDisplay);

                ObjectNode commObj = rootNode.putArray("communication").addObject();
                ObjectNode langObj = commObj.putObject("language");
                ObjectNode langCoding = langObj.putArray("coding").addObject();
                langCoding.put("system", "urn:ietf:bcp:47");
                langCoding.put("code", "id-ID");
                langCoding.put("display", "Indonesian");
                langObj.put("text", "Indonesian");
                commObj.put("preferred", true);
            }

            ObjectNode citExt = rootNode.putArray("extension").addObject();
            citExt.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/citizenshipStatus");
            citExt.put("valueCode", "WNI");

            return mapper.writeValueAsString(rootNode);
        } catch (Exception e) {
            throw new RuntimeException("Gagal menyusun JSON Patient SATUSEHAT: " + e.getMessage(), e);
        }
    }

    private void addAdminCodeExt(ArrayNode items, String url, String valueCode) {
        if(valueCode == null || valueCode.trim().isEmpty()) return;
        ObjectNode node = items.addObject();
        node.put("url", url);
        node.put("valueCode", valueCode.trim());
    }

    private String extractRtRw(String alamat, String label) {
        if(alamat == null || alamat.isEmpty()) return "";
        try {
            Matcher m = Pattern.compile("(?i)\\b" + label + "[\\s.:]*0*(\\d{1,3})\\b").matcher(alamat);
            if(m.find()){
                int num = Integer.parseInt(m.group(1));
                if(num > 0 && num <= 999){
                    return String.format("%03d", num);
                }
            }
        } catch(Exception ignored){}
        return "";
    }

    private String postPatientByNIKJson(String nik, String payload) {
        String ihsNumber = "";
        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
            json = payload;
            requestEntity = new HttpEntity(json,headers);
            json=api.getRest().exchange(link+"/Patient", HttpMethod.POST, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            ihsNumber = root.path("id").asText();

            if(!ihsNumber.equals("")){
                lastErrorCreatePatient = "";
                Sequel.queryu2tf("insert into satu_sehat_cache_ihs_pasien values(?,?) on duplicate key update ihs_number=values(ihs_number)",2,new String[]{nik,ihsNumber});
            }
        }catch(HttpStatusCodeException e){
            lastErrorCreatePatient = "HTTP " + e.getStatusCode() + ": " + e.getResponseBodyAsString();
            System.out.println("Notifikasi Create Patient HTTP Error: "+lastErrorCreatePatient);
        }catch(Exception e){
            lastErrorCreatePatient = e.getMessage() != null ? e.getMessage() : e.toString();
            System.out.println("Notifikasi Create Patient : "+e);
        }
        return ihsNumber;
    }

    private String normalizePatientName(String nmPasien) {
        if(nmPasien == null) return "";
        String cleanName = nmPasien.trim()
            .replaceAll("(?i)^(NY\\.?|TN\\.?|NN\\.?|AN\\.?|SDR\\.?|SDRI\\.?|BY\\.?)\\s*", "")
            .replaceAll("\\s+", " ")
            .trim();
        return cleanName.isEmpty() ? nmPasien.trim() : cleanName;
    }

    private String tampilIDPasienByNameBirthGender(String nik, String cleanName, String birthDate, String gender) {
        if(cleanName == null || cleanName.trim().isEmpty() || birthDate == null || birthDate.trim().isEmpty() || gender == null || gender.trim().isEmpty()){
            return "";
        }
        String foundId = "";
        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            String encName = URLEncoder.encode(cleanName.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20");
            String urlStr = link + "/Patient?name=" + encName + "&birthdate=" + birthDate.trim() + "&gender=" + gender.trim();
            json = api.getRest().exchange(URI.create(urlStr), HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            JsonNode entries = root.path("entry");
            if(entries.isArray() && entries.size() > 0){
                String targetName = cleanName.trim().toUpperCase();
                for(JsonNode item : entries){
                    JsonNode res = item.path("resource");
                    String candId = res.path("id").asText();
                    if(candId.isEmpty()) continue;
                    if(entries.size() == 1){
                        foundId = candId;
                        break;
                    }
                    JsonNode names = res.path("name");
                    if(names.isArray()){
                        for(JsonNode n : names){
                            if(n.path("text").asText().trim().equalsIgnoreCase(targetName)){
                                foundId = candId;
                                break;
                            }
                        }
                    }
                    if(!foundId.isEmpty()) break;
                }
                if(foundId.isEmpty() && entries.size() > 0){
                    foundId = entries.get(0).path("resource").path("id").asText();
                }
                if(!foundId.isEmpty() && nik != null && !nik.trim().isEmpty()){
                    Sequel.queryu2tf("insert into satu_sehat_cache_ihs_pasien values(?,?) on duplicate key update ihs_number=values(ihs_number)", 2, new String[]{nik.trim(), foundId});
                }
            }
        }catch(Exception e){
            System.out.println("Notifikasi search name+birthdate+gender : " + e);
        }
        return foundId;
    }

    private String parseBirthDateFromNIK(String nik, String simrsBirthDate) {
        if(nik == null || !nik.trim().matches("\\d{16}")) return "";
        try{
            String s = nik.trim();
            int dd = Integer.parseInt(s.substring(6, 8));
            if(dd > 40) dd -= 40;
            int mm = Integer.parseInt(s.substring(8, 10));
            int yy = Integer.parseInt(s.substring(10, 12));
            if(dd < 1 || dd > 31 || mm < 1 || mm > 12) return "";

            int nowYear = LocalDate.now().getYear();
            int cand20 = 2000 + yy;
            int cand19 = 1900 + yy;
            int year;
            if(cand20 > nowYear){
                year = cand19;
            } else {
                int simrsYear = -1;
                if(simrsBirthDate != null && simrsBirthDate.trim().matches("\\d{4}-.*")){
                    try{ simrsYear = Integer.parseInt(simrsBirthDate.trim().substring(0, 4)); }catch(Exception ignored){}
                }
                if(simrsYear > 0){
                    year = (Math.abs(cand20 - simrsYear) <= Math.abs(cand19 - simrsYear)) ? cand20 : cand19;
                } else {
                    year = cand20;
                }
            }
            return LocalDate.of(year, mm, dd).toString();
        }catch(Exception e){
            return "";
        }
    }

    public String tampilIDParktisi(String cari) {
        idpasien="";
        if(cari==null||cari.trim().isEmpty()||cari.trim().equals("-")) return idpasien;
        cari = cari.trim();

        initCache();
        try{
            psCache=getConnection().prepareStatement("select ihs_number from satu_sehat_cache_ihs_praktisi where no_ktp=? ");
            psCache.setString(1,cari);
            rsCache=psCache.executeQuery();
            if(rsCache.next()){
                idpasien=rsCache.getString("ihs_number");
                rsCache.close(); psCache.close();
                if(idpasien != null && !idpasien.trim().isEmpty()){
                    return idpasien.trim();
                }
            }
            rsCache.close(); psCache.close();
        }catch(Exception e){ 
            System.out.println("Notif cache read: "+e); 
            koneksi = null;
        }

        try{
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            json=api.getRest().exchange(link+"/Practitioner?identifier=https://fhir.kemkes.go.id/id/nik|"+cari, HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            response = root.path("entry");
            for(JsonNode list:response){
               idpasien=list.path("resource").path("id").asText();
            }
            if(!idpasien.equals("")){
                try{
                    Sequel.queryu2tf("insert into satu_sehat_cache_ihs_praktisi values(?,?) on duplicate key update ihs_number=values(ihs_number)",2,new String[]{cari,idpasien});
                }catch(Exception e){ System.out.println("Notif cache save: "+e); }
            }
        }catch(Exception e){
            idpasien="";
            System.out.println("Notifikasi : "+e);
        }
        return idpasien;
    }

    public boolean cekPractitionerRoleEligible(String idPraktisi) {
        if (idPraktisi == null || idPraktisi.trim().isEmpty()) return false;
        try {
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);
            String url = link + "/PractitionerRole?organization=" + koneksiDB.IDSATUSEHAT() + "&practitioner=" + idPraktisi.trim();
            json = api.getRest().exchange(url, HttpMethod.GET, requestEntity, String.class).getBody();
            root = mapper.readTree(json);
            JsonNode entry = root.path("entry");
            return (entry.isArray() && entry.size() > 0) || root.path("total").asInt(0) > 0;
        } catch (Exception e) {
            System.out.println("Notifikasi cekPractitionerRoleEligible : " + e);
            return false;
        }
    }
}
