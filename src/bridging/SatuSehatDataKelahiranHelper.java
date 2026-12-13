package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.LogSatuSehat;
import fungsi.akses;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper class untuk menjalankan Tahap 2 - 4 Bridging Kelahiran SATUSEHAT
 * RSIA ESTO EBHU
 */
public class SatuSehatDataKelahiranHelper {
    private sekuel Sequel = new sekuel();
    private Connection koneksi = koneksiDB.condb();
    private ApiSatuSehat api = new ApiSatuSehat();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private SatuSehatEpisodeOfCareHelper episodeHelper = new SatuSehatEpisodeOfCareHelper();
    private ObjectMapper mapper = new ObjectMapper();
    private HttpHeaders headers;
    private HttpEntity requestEntity;

    public static class HasilKirimKelahiran {
        public boolean sukses = false;
        public String pesan = "";
        public String ihsIbu = "";
        public String ihsBayi = "";
        public String encounterIbuId = "";
        public String encounterBayiId = "";
        public String episodeOfCareId = "";
        public String obsBeratId = "";
        public String obsPanjangId = "";
        public String obsLokasiId = "";
        public String obsPenolongId = "";
        public String obsJamLahirId = "";
        public String obsAnakKeId = "";
        public String obsGoldarId = "";
        public String obsRhesusId = "";
    }

    /**
     * Memproses Tahap 2 sampai 4 secara berurutan:
     * Tahap 2: IHS Ibu + Encounter Ranap Ibu
     * Tahap 3: Patient Bayi (GET/POST NIK Ibu), EpisodeOfCare Neonate, Encounter Bayi
     * Tahap 4: Observation BB, PB, Jam Lahir, Anak Ke-, Lokasi, Penolong, Goldar, Rhesus
     */
    public HasilKirimKelahiran prosesKirimTahap2Sampai4(String noRawatBayi) {
        HasilKirimKelahiran hasil = new HasilKirimKelahiran();
        if (noRawatBayi == null || noRawatBayi.trim().isEmpty()) {
            hasil.pesan = "No. Rawat Bayi tidak valid!";
            return hasil;
        }

        try {
            // 1. Ambil data bayi dan relasi ibu
            String queryData = 
                "select rp.no_rawat, pb.no_rkm_medis, p.nm_pasien as nm_bayi, p.jk, p.tgl_lahir, p.gol_darah, " +
                "ifnull(pb.jam_lahir, '00:00:00') as jam_lahir, ifnull(pb.berat_badan, '') as bb, " +
                "ifnull(pb.panjang_badan, '') as pb, ifnull(pb.lingkar_kepala, '') as lk, " +
                "ifnull(pb.proses_lahir, '') as proses_lahir, ifnull(pb.penolong, '') as kd_penolong, " +
                "ifnull(pb.anakke, '') as anakke, 'Tidak Tahu' as rhesus, " +
                "'' as nik_ibu_pb, " +
                "ifnull(bim.no_rkm_medis_ibu, '') as rm_ibu_map, ifnull(bim.nik_ibu, '') as nik_ibu_map, " +
                "ifnull(pbb.no_rkm_medis_ibu, '') as rm_ibu_pbb, " +
                "ifnull(p.nm_ibu, '') as nm_ibu_p " +
                "from reg_periksa rp " +
                "inner join pasien p on p.no_rkm_medis = rp.no_rkm_medis " +
                "left join pasien_bayi pb on pb.no_rkm_medis = rp.no_rkm_medis " +
                "left join bayi_ibu_mapping bim on bim.no_rkm_medis_bayi = rp.no_rkm_medis " +
                "left join penilaian_bayi_baru_lahir pbb on pbb.no_rawat = rp.no_rawat " +
                "where rp.no_rawat = ? limit 1";

            PreparedStatement ps = koneksi.prepareStatement(queryData);
            ps.setString(1, noRawatBayi);
            ResultSet rs = ps.executeQuery();

            if (!rs.next()) {
                rs.close(); ps.close();
                hasil.pesan = "Data pasien bayi tidak ditemukan di database untuk no_rawat: " + noRawatBayi;
                return hasil;
            }

            String noRkmBayi = rs.getString("no_rkm_medis");
            String nmBayi = rs.getString("nm_bayi");
            String jkBayi = rs.getString("jk");
            String tglLahirBayi = rs.getString("tgl_lahir");
            String jamLahirBayi = rs.getString("jam_lahir");
            String bbLahir = rs.getString("bb");
            String pbLahir = rs.getString("pb");
            String anakKe = rs.getString("anakke");
            String kdPenolong = rs.getString("kd_penolong");
            String golDarah = rs.getString("gol_darah");
            String rhesus = rs.getString("rhesus");
            String rmIbu = rs.getString("rm_ibu_map");
            if (rmIbu.isEmpty()) rmIbu = rs.getString("rm_ibu_pbb");
            String nikIbu = rs.getString("nik_ibu_map");
            if (nikIbu.isEmpty()) nikIbu = rs.getString("nik_ibu_pb");
            String nmIbu = rs.getString("nm_ibu_p");
            rs.close(); ps.close();

            // Cari NIK & Nama Ibu dari database pasien jika belum ada
            if ((nikIbu.isEmpty() || nmIbu.isEmpty()) && !rmIbu.isEmpty()) {
                String qIbu = Sequel.cariIsi("select concat(no_ktp, '#', nm_pasien) from pasien where no_rkm_medis=?", rmIbu);
                if (qIbu != null && qIbu.contains("#")) {
                    String[] parts = qIbu.split("#");
                    if (nikIbu.isEmpty() && parts.length > 0) nikIbu = parts[0];
                    if (nmIbu.isEmpty() && parts.length > 1) nmIbu = parts[1];
                }
            }

            // Validasi data penting (Manifest Poin 6.a: "Tidak ada nilai karangan")
            if (bbLahir.isEmpty() || pbLahir.isEmpty() || anakKe.isEmpty() || jkBayi.isEmpty() || jamLahirBayi.isEmpty() || jamLahirBayi.equals("00:00:00")) {
                hasil.pesan = "Data fisik kelahiran belum lengkap! Berat (" + bbLahir + "), Panjang (" + pbLahir + "), Jam Lahir (" + jamLahirBayi + "), dan Anak Ke- (" + anakKe + ") wajib diisi di Kelahiran Bayi.";
                return hasil;
            }

            if (nikIbu.isEmpty() || nikIbu.length() < 16) {
                hasil.pesan = "NIK Ibu tidak valid atau kosong (" + nikIbu + "). NIK Ibu 16 digit diperlukan untuk mendaftarkan IHS Bayi.";
                return hasil;
            }

            // ── TAHAP 2: IHS Ibu + Encounter Ranap Ibu ─────────────────────────────
            String ihsIbu = cekViaSatuSehat.tampilIDPasien(nikIbu);
            if (ihsIbu == null || ihsIbu.isEmpty()) {
                hasil.pesan = "Gagal mendapatkan IHS Number Ibu untuk NIK " + nikIbu;
                return hasil;
            }
            hasil.ihsIbu = ihsIbu;

            // Cari no_rawat ibu untuk ambil encounter ranap ibu
            String noRawatIbu = "";
            if (!rmIbu.isEmpty()) {
                noRawatIbu = Sequel.cariIsi("select no_rawat from reg_periksa where no_rkm_medis=? order by tgl_registrasi desc limit 1", rmIbu);
            }
            String encounterIbuId = "";
            if (!noRawatIbu.isEmpty()) {
                encounterIbuId = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawatIbu);
            }
            hasil.encounterIbuId = encounterIbuId;

            // ── TAHAP 3: Patient Bayi + EpisodeOfCare Neonate + Encounter Bayi ──────
            // 1. Patient Bayi
            String ihsBayi = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=? or no_rawat=?", noRawatBayi, noRkmBayi);
            if (ihsBayi == null || ihsBayi.isEmpty()) {
                ihsBayi = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu);
            }
            if (ihsBayi == null || ihsBayi.isEmpty()) {
                ihsBayi = daftarkanPatientBayi(nikIbu, nmIbu, jkBayi, tglLahirBayi, noRawatBayi);
            }
            if (ihsBayi == null || ihsBayi.isEmpty()) {
                hasil.pesan = "Gagal mendaftarkan Patient Bayi ke SatuSehat menggunakan NIK Ibu!";
                return hasil;
            }
            hasil.ihsBayi = ihsBayi;
            Sequel.queryu2tf("replace into satu_sehat_bayi_baru_lahir(no_rawat,ihs_bayi,tgl_kirim) values(?,?,now())", 2, new String[]{noRawatBayi, ihsBayi});

            // 2. EpisodeOfCare Neonate
            String tglStartIso = tglLahirBayi + "T" + jamLahirBayi + "+07:00";
            String episodeId = episodeHelper.getOrCreateEpisodeOfCareNeonate(noRawatBayi, ihsBayi, nmBayi, tglStartIso);
            hasil.episodeOfCareId = episodeId;

            // 3. Encounter Bayi
            String encounterBayiId = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawatBayi);
            if (encounterBayiId == null || encounterBayiId.isEmpty()) {
                encounterBayiId = buatEncounterBayi(noRawatBayi, ihsBayi, nmBayi, episodeId, tglStartIso);
            }
            hasil.encounterBayiId = encounterBayiId;

            // ── TAHAP 4: Observasi Kelahiran (Fisik, Penolong, Goldar, Rhesus) ──────
            // Resolusi IHS Dokter/Penolong dari tabel pegawai (bukan dokter.no_ktp)
            String ktpDokter = "";
            if (!kdPenolong.isEmpty()) {
                ktpDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdPenolong);
            }
            if (ktpDokter == null || ktpDokter.isEmpty()) {
                ktpDokter = Sequel.cariIsi(
                    "select pg.no_ktp from reg_periksa rp inner join pegawai pg on rp.kd_dokter=pg.nik where rp.no_rawat=?",
                    noRawatBayi
                );
            }
            String ihsDokter = "";
            if (ktpDokter != null && !ktpDokter.trim().isEmpty()) {
                ihsDokter = cekViaSatuSehat.tampilIDParktisi(ktpDokter.trim());
            }
            String performerRef = (ihsDokter != null && !ihsDokter.isEmpty())
                ? "Practitioner/" + ihsDokter
                : "Organization/" + koneksiDB.IDSATUSEHAT();

            String namaRS = akses.getnamars();
            if (namaRS == null || namaRS.trim().isEmpty()) {
                namaRS = Sequel.cariIsi("select nama_instansi from setting limit 1");
            }

            // 1. Berat Lahir
            hasil.obsBeratId = kirimObservationKuantitas(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                "8339-4", "Birth weight", "http://loinc.org", Double.parseDouble(bbLahir), "g", "g", "obs_berat_lahir");

            // 2. Panjang Lahir
            hasil.obsPanjangId = kirimObservationKuantitas(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                "89269-5", "Body length at birth", "http://loinc.org", Double.parseDouble(pbLahir), "cm", "cm", "obs_panjang_lahir");

            // 3. Jam Lahir (LOINC 57715-5, valueTime sesuai Playbook Neonatus)
            String jamFmt = jamLahirBayi.length() == 5 ? jamLahirBayi + ":00" : (jamLahirBayi.length() >= 8 ? jamLahirBayi.substring(0, 8) : jamLahirBayi);
            hasil.obsJamLahirId = kirimObservationTime(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                "57715-5", "Birth time", "http://loinc.org", jamFmt, "obs_jam_lahir");

            // 4. Anak Ke- (SNOMED 365475008 sesuai Playbook Neonatus)
            int anakKeInt = 1;
            try { anakKeInt = Integer.parseInt(anakKe.trim()); } catch (Exception ignored) {}
            hasil.obsAnakKeId = kirimObservationInteger(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                "365475008", "Place in family order", "http://snomed.info/sct", anakKeInt, "obs_anakke");

            // 5. Lokasi Lahir
            hasil.obsLokasiId = kirimObservationString(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                "OC000013", "Lokasi Lahir", "http://terminology.kemkes.go.id/CodeSystem/clinical-term", namaRS, "obs_lokasi_lahir");

            // 6. Penolong Persalinan (Subjek Ibu)
            if (ihsDokter != null && !ihsDokter.isEmpty()) {
                hasil.obsPenolongId = kirimObservationPenolong(noRawatBayi, ihsIbu, nmIbu, encounterIbuId.isEmpty() ? encounterBayiId : encounterIbuId,
                    tglStartIso, ihsDokter, "obs_penolong");
            }

            // 7. Golongan Darah (jika terisi dan bukan '-')
            if (golDarah != null && !golDarah.trim().isEmpty() && !golDarah.trim().equals("-")) {
                String codeGoldar = "LA19711-3"; // O
                if (golDarah.equalsIgnoreCase("A")) codeGoldar = "LA19710-5";
                else if (golDarah.equalsIgnoreCase("B")) codeGoldar = "LA19709-7";
                else if (golDarah.equalsIgnoreCase("AB")) codeGoldar = "LA19712-1";

                hasil.obsGoldarId = kirimObservationCodeableConcept(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                    "883-9", "ABO group [Type] in Blood", "http://loinc.org", codeGoldar, golDarah, "http://loinc.org", "obs_goldar");
            }

            // 8. Rhesus (jika terisi dan bukan 'Tidak Tahu')
            if (rhesus != null && (rhesus.equals("+") || rhesus.equals("-"))) {
                String codeRh = rhesus.equals("+") ? "LA6576-8" : "LA6577-6";
                String displayRh = rhesus.equals("+") ? "Positive" : "Negative";
                hasil.obsRhesusId = kirimObservationCodeableConcept(noRawatBayi, ihsBayi, nmBayi, encounterBayiId, performerRef, tglStartIso,
                    "10331-7", "Rh [Type] in Blood", "http://loinc.org", codeRh, displayRh, "http://loinc.org", "obs_rhesus");
            }

            // Simpan seluruh ID resource ke database
            simpanResourceKelahiran(noRawatBayi, hasil);

            hasil.sukses = true;
            hasil.pesan = "Kirim Data Kelahiran (Tahap 2-4) Berhasil!\n" +
                          "• IHS Bayi: " + ihsBayi + "\n" +
                          "• EpisodeOfCare: " + episodeId + "\n" +
                          "• Encounter Bayi: " + (encounterBayiId.isEmpty() ? "(Lokal)" : encounterBayiId) + "\n" +
                          "• Observasi BB & PB tersimpan.";
            return hasil;

        } catch (Exception e) {
            System.out.println("Error prosesKirimTahap2Sampai4: " + e);
            e.printStackTrace();
            hasil.pesan = "Terjadi galat: " + e.getMessage();
            return hasil;
        }
    }

    private String daftarkanPatientBayi(String nikIbu, String nmIbu, String jk, String tglLahir, String noRawat) {
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String gender = jk.equalsIgnoreCase("P") ? "female" : "male";
            String jsonPayload = 
                "{" +
                    "\"resourceType\":\"Patient\"," +
                    "\"meta\":{\"profile\":[\"https://fhir.kemkes.go.id/r4/StructureDefinition/Patient\"]}," +
                    "\"identifier\":[{" +
                        "\"use\":\"official\"," +
                        "\"system\":\"https://fhir.kemkes.go.id/id/nik-ibu\"," +
                        "\"value\":\"" + nikIbu + "\"" +
                    "}]," +
                    "\"name\":[{\"use\":\"official\",\"text\":\"By Ny " + nmIbu.replace("\"", "\\\"") + "\"}]," +
                    "\"gender\":\"" + gender + "\"," +
                    "\"birthDate\":\"" + tglLahir + "\"," +
                    "\"multipleBirthInteger\":1," +
                    "\"address\":[{" +
                        "\"use\":\"home\"," +
                        "\"line\":[\"-\"]," +
                        "\"city\":\"" + koneksiDB.KABUPATENSATUSEHAT() + "\"," +
                        "\"postalCode\":\"" + koneksiDB.KODEPOSSATUSEHAT() + "\"," +
                        "\"country\":\"ID\"," +
                        "\"extension\":[{" +
                            "\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/administrativeCode\"," +
                            "\"extension\":[" +
                                "{\"url\":\"province\",\"valueCode\":\"" + koneksiDB.PROPINSISATUSEHAT() + "\"}," +
                                "{\"url\":\"city\",\"valueCode\":\"" + koneksiDB.KABUPATENSATUSEHAT() + "\"}," +
                                "{\"url\":\"district\",\"valueCode\":\"" + koneksiDB.KECAMATANSATUSEHAT() + "\"}," +
                                "{\"url\":\"village\",\"valueCode\":\"" + koneksiDB.KELURAHANSATUSEHAT() + "\"}" +
                            "]" +
                        "}]" +
                    "}]" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/Patient", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            LogSatuSehat.catat(noRawat, "Patient-Bayi", "POST", jsonPayload, id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            return id;
        } catch (Exception e) {
            System.out.println("Gagal daftarkan Patient Bayi: " + e);
            LogSatuSehat.catat(noRawat, "Patient-Bayi", "POST", "", "", e.getMessage(), "Gagal", e.toString());
            return "";
        }
    }

    private String buatEncounterBayi(String noRawat, String ihsBayi, String nmBayi, String episodeId, String tglStartIso) {
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            String orgId = koneksiDB.IDSATUSEHAT();

            String jsonPayload = 
                "{" +
                    "\"resourceType\":\"Encounter\"," +
                    "\"status\":\"arrived\"," +
                    "\"class\":{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                        "\"code\":\"IMP\"," +
                        "\"display\":\"inpatient encounter\"" +
                    "}," +
                    "\"subject\":{" +
                        "\"reference\":\"Patient/" + ihsBayi + "\"," +
                        "\"display\":\"" + nmBayi.replace("\"", "\\\"") + "\"" +
                    "}," +
                    (!episodeId.isEmpty() ? 
                    "\"episodeOfCare\":[{\"reference\":\"EpisodeOfCare/" + episodeId + "\"}]," : "") +
                    "\"period\":{\"start\":\"" + tglStartIso + "\"}," +
                    "\"serviceProvider\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"identifier\":[{" +
                        "\"system\":\"http://sys-ids.kemkes.go.id/encounter/" + orgId + "\"," +
                        "\"value\":\"" + noRawat + "\"" +
                    "}]" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/Encounter", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            if (!id.isEmpty()) {
                Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{noRawat, id});
            }
            LogSatuSehat.catat(noRawat, "Encounter-Bayi", "POST", jsonPayload, id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            return id;
        } catch (Exception e) {
            System.out.println("Gagal buat Encounter Bayi: " + e);
            LogSatuSehat.catat(noRawat, "Encounter-Bayi", "POST", "", "", e.getMessage(), "Gagal", e.toString());
            return "";
        }
    }

    private String postObservation(String noRawat, String jsonPayload, String label) {
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            LogSatuSehat.catat(noRawat, label, "POST", jsonPayload, id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            return id;
        } catch (Exception e) {
            String detail = (e instanceof HttpStatusCodeException)
                ? ((HttpStatusCodeException) e).getResponseBodyAsString()
                : e.getMessage();
            System.out.println("Gagal kirim Observation " + label + ": " + e + (detail != null && !detail.isEmpty() ? " | " + detail : ""));
            LogSatuSehat.catat(noRawat, label, "POST", jsonPayload, "", detail != null ? detail : e.getMessage(), "Gagal", e.toString());
            return "";
        }
    }

    private String kirimObservationKuantitas(String noRawat, String ihsPasien, String nmPasien, String encounterId, String performerRef,
            String tglIso, String code, String display, String system, double value, String unit, String unitCode, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"vital-signs\"," +
                        "\"display\":\"Vital Signs\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + system + "\"," +
                        "\"code\":\"" + code + "\"," +
                        "\"display\":\"" + display + "\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsPasien + "\"," +
                    "\"display\":\"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"" + performerRef + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"," +
                "\"valueQuantity\":{" +
                    "\"value\":" + value + "," +
                    "\"unit\":\"" + unit + "\"," +
                    "\"system\":\"http://unitsofmeasure.org\"," +
                    "\"code\":\"" + unitCode + "\"" +
                "}" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private String kirimObservationString(String noRawat, String ihsPasien, String nmPasien, String encounterId, String performerRef,
            String tglIso, String code, String display, String system, String valueText, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"exam\"," +
                        "\"display\":\"Exam\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + system + "\"," +
                        "\"code\":\"" + code + "\"," +
                        "\"display\":\"" + display + "\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsPasien + "\"," +
                    "\"display\":\"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"" + performerRef + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"," +
                "\"valueString\":\"" + valueText.replace("\"", "\\\"") + "\"" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private String kirimObservationTime(String noRawat, String ihsPasien, String nmPasien, String encounterId, String performerRef,
            String tglIso, String code, String display, String system, String valueTime, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"survey\"," +
                        "\"display\":\"Survey\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + system + "\"," +
                        "\"code\":\"" + code + "\"," +
                        "\"display\":\"" + display + "\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsPasien + "\"," +
                    "\"display\":\"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"" + performerRef + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"," +
                "\"valueTime\":\"" + valueTime + "\"" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private String kirimObservationInteger(String noRawat, String ihsPasien, String nmPasien, String encounterId, String performerRef,
            String tglIso, String code, String display, String system, int val, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"survey\"," +
                        "\"display\":\"Survey\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + system + "\"," +
                        "\"code\":\"" + code + "\"," +
                        "\"display\":\"" + display + "\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsPasien + "\"," +
                    "\"display\":\"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"" + performerRef + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"," +
                "\"valueInteger\":" + val + "" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private String kirimObservationCodeableConcept(String noRawat, String ihsPasien, String nmPasien, String encounterId, String performerRef,
            String tglIso, String code, String display, String system, String valCode, String valDisplay, String valSystem, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"exam\"," +
                        "\"display\":\"Exam\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + system + "\"," +
                        "\"code\":\"" + code + "\"," +
                        "\"display\":\"" + display + "\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsPasien + "\"," +
                    "\"display\":\"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"" + performerRef + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"," +
                "\"valueCodeableConcept\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"" + valSystem + "\"," +
                        "\"code\":\"" + valCode + "\"," +
                        "\"display\":\"" + valDisplay + "\"" +
                    "}]" +
                "}" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private String kirimObservationPenolong(String noRawat, String ihsIbu, String nmIbu, String encounterId,
            String tglIso, String ihsDokter, String label) {
        String jsonPayload = 
            "{" +
                "\"resourceType\":\"Observation\"," +
                "\"status\":\"final\"," +
                "\"category\":[{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\":\"exam\"," +
                        "\"display\":\"Exam\"" +
                    "}]" +
                "}]," +
                "\"code\":{" +
                    "\"coding\":[{" +
                        "\"system\":\"http://snomed.info/sct\"," +
                        "\"code\":\"365475008\"," +
                        "\"display\":\"Finding of delivery assistant\"" +
                    "}]" +
                "}," +
                "\"subject\":{" +
                    "\"reference\":\"Patient/" + ihsIbu + "\"," +
                    "\"display\":\"" + nmIbu.replace("\"", "\\\"") + "\"" +
                "}," +
                (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                "\"performer\":[{\"reference\":\"Practitioner/" + ihsDokter + "\"}]," +
                "\"effectiveDateTime\":\"" + tglIso + "\"," +
                "\"issued\":\"" + tglIso + "\"" +
            "}";
        return postObservation(noRawat, jsonPayload, label);
    }

    private void simpanResourceKelahiran(String noRawat, HasilKirimKelahiran h) {
        try {
            String sql = "insert into satu_sehat_akta_kelahiran_resource " +
                "(no_rawat, encounter_ibu_id, patient_bayi_id, episode_of_care_id, encounter_bayi_id, " +
                "obs_berat_lahir_id, obs_panjang_lahir_id, obs_lokasi_lahir_id, obs_penolong_id, " +
                "obs_jam_lahir_id, obs_anakke_id, obs_goldar_id, obs_rhesus_id, tgl_update) " +
                "values (?,?,?,?,?,?,?,?,?,?,?,?,?,now()) " +
                "on duplicate key update " +
                "encounter_ibu_id=values(encounter_ibu_id), patient_bayi_id=values(patient_bayi_id), " +
                "episode_of_care_id=values(episode_of_care_id), encounter_bayi_id=values(encounter_bayi_id), " +
                "obs_berat_lahir_id=values(obs_berat_lahir_id), obs_panjang_lahir_id=values(obs_panjang_lahir_id), " +
                "obs_lokasi_lahir_id=values(obs_lokasi_lahir_id), obs_penolong_id=values(obs_penolong_id), " +
                "obs_jam_lahir_id=values(obs_jam_lahir_id), obs_anakke_id=values(obs_anakke_id), " +
                "obs_goldar_id=values(obs_goldar_id), obs_rhesus_id=values(obs_rhesus_id), tgl_update=now()";

            PreparedStatement ps = koneksi.prepareStatement(sql);
            ps.setString(1, noRawat);
            ps.setString(2, h.encounterIbuId);
            ps.setString(3, h.ihsBayi);
            ps.setString(4, h.episodeOfCareId);
            ps.setString(5, h.encounterBayiId);
            ps.setString(6, h.obsBeratId);
            ps.setString(7, h.obsPanjangId);
            ps.setString(8, h.obsLokasiId);
            ps.setString(9, h.obsPenolongId);
            ps.setString(10, h.obsJamLahirId);
            ps.setString(11, h.obsAnakKeId);
            ps.setString(12, h.obsGoldarId);
            ps.setString(13, h.obsRhesusId);
            ps.executeUpdate();
            ps.close();
        } catch (Exception e) {
            System.out.println("Error simpanResourceKelahiran: " + e);
        }
    }
}
