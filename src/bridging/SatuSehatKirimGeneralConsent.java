package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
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
 * Bridging SATUSEHAT untuk General Consent (Persetujuan Umum)
 * Sesuai Standar SATUSEHAT Kemenkes Use Case 51 (TTE - Pra TTE General Consent):
 * 1. POST /Consent (Consent - General Consent, LOINC/Kemkes general-consent)
 * 2. POST /Composition (Composition - General Consent, LOINC 89004-6)
 *
 * RSIA Esto Ebhu
 */
public class SatuSehatKirimGeneralConsent {

    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekNik = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();

    public static class ResponKirim {
        public boolean sukses = false;
        public String idConsent = "";
        public String idComposition = "";
        public String pesan = "";
    }

    /**
     * Mengirim Consent & Composition General Consent ke SATUSEHAT
     * @param noSurat Nomor Surat Persetujuan Umum
     * @return ResponKirim status dan ID yang didapatkan
     */
    public ResponKirim kirim(String noSurat) {
        ResponKirim hasil = new ResponKirim();
        if (noSurat == null || noSurat.trim().equals("")) {
            hasil.pesan = "Nomor surat persetujuan umum kosong.";
            return hasil;
        }

        String noRawat = "";
        String nipPetugas = "";
        String namaPj = "";

        // 1. Ambil data surat persetujuan umum
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select no_rawat, nip, nama_pj, tanggal from surat_persetujuan_umum where no_surat=? limit 1")) {
            ps.setString(1, noSurat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    noRawat = nz(rs.getString("no_rawat"));
                    nipPetugas = nz(rs.getString("nip"));
                    namaPj = nz(rs.getString("nama_pj"));
                } else {
                    hasil.pesan = "Data Surat Persetujuan Umum tidak ditemukan di database.";
                    return hasil;
                }
            }
        } catch (Exception e) {
            hasil.pesan = "Gagal membaca surat persetujuan umum: " + e.getMessage();
            return hasil;
        }

        // 2. Ambil data Pasien & Kunjungan
        String noRkmMedis = "";
        String nmPasien = "";
        String ktpPasien = "";
        String nmPoli = "Poliklinik";
        String kdPoli = "";
        String tglRegistrasi = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select rp.no_rkm_medis, p.nm_pasien, p.no_ktp, ifnull(pl.nm_poli,'Poliklinik') as nm_poli, "
                + "rp.kd_poli, date_format(rp.tgl_registrasi, '%d %M %Y') as tgl_reg "
                + "from reg_periksa rp "
                + "join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
                + "left join poliklinik pl on pl.kd_poli=rp.kd_poli "
                + "where rp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    noRkmMedis = nz(rs.getString("no_rkm_medis"));
                    nmPasien = nz(rs.getString("nm_pasien"));
                    ktpPasien = nz(rs.getString("no_ktp"));
                    nmPoli = nz(rs.getString("nm_poli"));
                    kdPoli = nz(rs.getString("kd_poli"));
                    tglRegistrasi = nz(rs.getString("tgl_reg"));
                } else {
                    hasil.pesan = "Data pasien/registrasi periksa tidak ditemukan untuk No. Rawat: " + noRawat;
                    return hasil;
                }
            }
        } catch (Exception e) {
            hasil.pesan = "Gagal membaca data pasien: " + e.getMessage();
            return hasil;
        }

        // 3. Ambil ID Encounter SATUSEHAT
        String idEncounter = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select id_encounter from satu_sehat_encounter where no_rawat=? and ifnull(id_encounter,'')<>'' limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idEncounter = nz(rs.getString("id_encounter"));
                }
            }
        } catch (Exception e) {
            hasil.pesan = "Gagal membaca id_encounter: " + e.getMessage();
            return hasil;
        }

        if (idEncounter.equals("")) {
            hasil.pesan = "Encounter belum terkirim ke SATUSEHAT untuk No. Rawat: " + noRawat + ".\nSilakan kirim data Encounter terlebih dahulu.";
            return hasil;
        }

        // 4. Ambil ID Pasien (IHS Patient)
        String idPasien = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select id_pasien from satu_sehat_pasien where no_rkm_medis=? and ifnull(id_pasien,'')<>'' limit 1")) {
            ps.setString(1, noRkmMedis);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idPasien = nz(rs.getString("id_pasien"));
                }
            }
        } catch (Exception e) {
            // lewati
        }

        if (idPasien.equals("")) {
            if (!ktpPasien.equals("")) {
                idPasien = nz(cekNik.tampilIDPasien(ktpPasien));
            }
        }

        if (idPasien.equals("")) {
            hasil.pesan = "ID Pasien (IHS Patient) SATUSEHAT belum ditemukan.\nPastikan NIK Pasien (" + ktpPasien + ") valid dan terdaftar di SATUSEHAT.";
            return hasil;
        }

        // 5. Ambil data Petugas / Praktisi
        String nmPetugas = "";
        String ktpPetugas = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(pg.nama, ifnull(pt.nama,'')) as nama, ifnull(pg.no_ktp,'') as no_ktp "
                + "from pegawai pg "
                + "left join petugas pt on pt.nip=pg.nik "
                + "where pg.nik=? or pt.nip=? limit 1")) {
            ps.setString(1, nipPetugas);
            ps.setString(2, nipPetugas);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    nmPetugas = nz(rs.getString("nama"));
                    ktpPetugas = nz(rs.getString("no_ktp"));
                }
            }
        } catch (Exception e) {
            // lewati
        }

        if (nmPetugas.equals("")) {
            nmPetugas = Sequel.cariIsi("select nama from pegawai where nik='" + nipPetugas + "'");
            ktpPetugas = Sequel.cariIsi("select no_ktp from pegawai where nik='" + nipPetugas + "'");
        }

        String idPractitioner = "";
        if (!ktpPetugas.equals("")) {
            idPractitioner = nz(cekNik.tampilIDParktisi(ktpPetugas));
        }

        if (idPractitioner.equals("")) {
            hasil.pesan = "ID Praktisi (IHS Practitioner) untuk petugas/perekam (" + nmPetugas + ") belum ditemukan.\nPastikan NIK Petugas (" + ktpPetugas + ") valid dan terdaftar di Kemenkes.";
            return hasil;
        }

        // 6. Organization ID & Nama Instansi
        String idOrg = "";
        try {
            idOrg = nz(koneksiDB.IDSATUSEHAT());
        } catch (Exception e) {
            // lewati
        }
        if (idOrg.equals("")) {
            hasil.pesan = "ID Organization SATUSEHAT belum dikonfigurasi di setting database.";
            return hasil;
        }

        String nmRs = Sequel.cariIsi("select nama_instansi from setting limit 1");
        if (nmRs == null || nmRs.trim().equals("")) {
            nmRs = fungsi.akses.getnamars();
        }
        if (nmRs == null || nmRs.trim().equals("")) {
            nmRs = "RS ESTO EBHU";
        }

        // Format waktu ISO 8601 (WIB)
        Date now = new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        String tglIso = sdf.format(now);

        // 7. Cek apakah Composition & Consent sudah pernah dibuat sebelumnya di tabel lokal
        String existingComposition = "";
        String existingConsent = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(id_composition,'') as id_composition, ifnull(id_consent,'') as id_consent "
                + "from satu_sehat_general_consent where no_surat=? limit 1")) {
            ps.setString(1, noSurat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingComposition = nz(rs.getString("id_composition"));
                    existingConsent = nz(rs.getString("id_consent"));
                }
            }
        } catch (Exception e) {
            // lewati
        }

        String link = "";
        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            hasil.pesan = "URL SATUSEHAT belum dikonfigurasi: " + e.getMessage();
            return hasil;
        }

        String token = "";
        try {
            token = api.TokenSatuSehat();
        } catch (Exception e) {
            hasil.pesan = "Gagal mengambil token SATUSEHAT: " + e.getMessage();
            return hasil;
        }

        // ==========================================
        // POST /Composition (General Consent Document)
        // ==========================================
        String idComposition = existingComposition;
        if (idComposition.equals("")) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + token);

                String jsonComposition =
                    "{\n" +
                    "  \"resourceType\": \"Composition\",\n" +
                    "  \"status\": \"final\",\n" +
                    "  \"type\": {\n" +
                    "    \"coding\": [\n" +
                    "      {\n" +
                    "        \"system\": \"http://terminology.kemkes.go.id\",\n" +
                    "        \"code\": \"general-consent-doc\",\n" +
                    "        \"display\": \"General Consent Document\"\n" +
                    "      }\n" +
                    "    ]\n" +
                    "  },\n" +
                    "  \"subject\": {\n" +
                    "    \"reference\": \"Patient/" + idPasien + "\",\n" +
                    "    \"display\": \"" + escapeJson(nmPasien) + "\"\n" +
                    "  },\n" +
                    "  \"encounter\": {\n" +
                    "    \"reference\": \"Encounter/" + idEncounter + "\"\n" +
                    "  },\n" +
                    "  \"date\": \"" + tglIso + "\",\n" +
                    "  \"author\": [\n" +
                    "    {\n" +
                    "      \"reference\": \"Practitioner/" + idPractitioner + "\",\n" +
                    "      \"display\": \"" + escapeJson(nmPetugas) + "\"\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"title\": \"Dokumen Persetujuan Umum\",\n" +
                    "  \"attester\": [\n" +
                    "    {\n" +
                    "      \"mode\": \"legal\",\n" +
                    "      \"time\": \"" + tglIso + "\",\n" +
                    "      \"party\": {\n" +
                    "        \"reference\": \"Practitioner/" + idPractitioner + "\",\n" +
                    "        \"display\": \"Validator\"\n" +
                    "      }\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"custodian\": {\n" +
                    "    \"reference\": \"Organization/" + idOrg + "\"\n" +
                    "  },\n" +
                    "  \"section\": [\n" +
                    "    {\n" +
                    "      \"title\": \"Persetujuan Umum\",\n" +
                    "      \"text\": {\n" +
                    "        \"status\": \"generated\",\n" +
                    "        \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\"><p>Pasien/penanggung jawab telah menerima penjelasan dan memahami peraturan, tata tertib, hak dan kewajiban pasien di " + escapeJson(nmRs) + " serta menyatakan kesediaan untuk mematuhinya.</p>   <p>Pasien menyetujui untuk menerima pelayanan kesehatan, pemeriksaan, perawatan, dan tindakan medis yang diperlukan selama masa perawatan oleh dokter, dokter gigi, dokter spesialis, dokter spesialis gigi, tenaga kesehatan, serta tenaga kesehatan dalam pendidikan sesuai kompetensinya.</p>   <p>Pasien bersedia memberikan data kesehatan yang benar, menerima edukasi kesehatan, serta memahami bahwa " + escapeJson(nmRs) + " merupakan rumah sakit pendidikan yang dapat menggunakan data rekam medis dan/atau spesimen yang tidak lagi dipergunakan untuk kepentingan pendidikan dan penelitian sesuai persetujuan yang diberikan dengan tetap menjaga kerahasiaan identitas pasien.</p>   <p>Pasien memahami tanggung jawab atas barang berharga pribadi sesuai ketentuan rumah sakit dan memahami bahwa tindakan medis berisiko tinggi, operasi, prosedur invasif, anestesi, transfusi darah, maupun tindakan khusus lainnya akan memerlukan persetujuan atau penolakan tersendiri melalui formulir informed consent.</p>   <p>Pasien memberikan kewenangan kepada rumah sakit untuk menyampaikan informasi kesehatan kepada pihak yang ditunjuk oleh pasien dan kepada pihak penjamin, asuransi, BPJS, atau instansi lain yang berwenang sesuai ketentuan peraturan perundang-undangan.</p>   <p>Pasien menyatakan kesediaan menggunakan produk darah yang disediakan rumah sakit apabila diperlukan serta bersedia mengikuti tata laksana khusus apabila menderita penyakit menular atau wabah.</p>   <p>Bagi peserta BPJS, pasien menyetujui penggunaan obat sesuai Formularium Nasional atau Formularium " + escapeJson(nmRs) + ", memahami konsekuensi apabila meminta obat di luar ketentuan tersebut, serta bersedia mematuhi peraturan terkait perubahan kelas perawatan dan pembiayaan sesuai ketentuan yang berlaku.</p>   <p>Dengan menandatangani dokumen ini, pasien/penanggung jawab menyatakan telah memahami seluruh informasi yang diberikan dan memberikan persetujuan umum terhadap pelayanan kesehatan selama masa perawatan di " + escapeJson(nmRs) + ".</p> </div>\"\n" +
                    "      }\n" +
                    "    }\n" +
                    "  ]\n" +
                    "}";

                System.out.println("URL : " + link + "/Composition");
                System.out.println("Request JSON : " + jsonComposition);
                HttpEntity<String> requestEntity = new HttpEntity<>(jsonComposition, headers);
                ResponseEntity<String> response = api.getRest().exchange(link + "/Composition", HttpMethod.POST, requestEntity, String.class);
                String body = response.getBody();
                System.out.println("Result JSON : " + body);
                JsonNode root = mapper.readTree(body);
                idComposition = nz(root.path("id").asText());
                if (idComposition.equals("")) {
                    hasil.pesan = "Gagal kirim Composition: respons SATUSEHAT tidak memuat field id.\n" + body;
                    System.out.println(hasil.pesan);
                    return hasil;
                }
            } catch (HttpStatusCodeException ex) {
                String errBody = ex.getResponseBodyAsString();
                System.out.println("Error SATUSEHAT Composition (" + ex.getStatusCode() + ") : " + errBody);
                hasil.pesan = "Gagal kirim Composition (" + ex.getStatusCode() + "):\n" + errBody;
                return hasil;
            } catch (Exception ex) {
                System.out.println("Error saat POST Composition : " + ex);
                hasil.pesan = "Error saat POST Composition: " + ex.getMessage();
                return hasil;
            }
        }

        // ==========================================
        // POST /Consent (General Consent)
        // ==========================================
        String idConsent = existingConsent;
        if (idConsent.equals("") || idConsent.equals("-")) {
            try {
                java.util.Calendar cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
                cal.setTime(now);
                cal.add(java.util.Calendar.DAY_OF_YEAR, 7);
                String tglIsoEnd = sdf.format(cal.getTime());

                cal.setTime(now);
                cal.add(java.util.Calendar.YEAR, -1);
                String tglIsoStartData = sdf.format(cal.getTime());

                String idOrgKlinik = "";
                if (!kdPoli.equals("")) {
                    idOrgKlinik = nz(Sequel.cariIsi("select id_lokasi_satusehat from maping_poli_bpjs where kd_poli_rs='" + kdPoli + "' limit 1"));
                }
                if (idOrgKlinik.equals("")) {
                    idOrgKlinik = idOrg;
                }

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + token);

                String jsonConsent =
                    "{\n" +
                    "  \"resourceType\": \"Consent\",\n" +
                    "  \"status\": \"active\",\n" +
                    "  \"scope\": {\n" +
                    "    \"coding\": [\n" +
                    "      {\n" +
                    "        \"system\": \"http://terminology.hl7.org/CodeSystem/consentscope\",\n" +
                    "        \"code\": \"patient-privacy\",\n" +
                    "        \"display\": \"Privacy Consent\"\n" +
                    "      }\n" +
                    "    ]\n" +
                    "  },\n" +
                    "  \"category\": [\n" +
                    "    {\n" +
                    "      \"coding\": [\n" +
                    "        {\n" +
                    "          \"system\": \"http://terminology.kemkes.go.id\",\n" +
                    "          \"code\": \"general-consent\",\n" +
                    "          \"display\": \"General Consent\"\n" +
                    "        }\n" +
                    "      ]\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"patient\": {\n" +
                    "    \"reference\": \"Patient/" + idPasien + "\"\n" +
                    "  },\n" +
                    "  \"dateTime\": \"" + tglIso + "\",\n" +
                    "  \"performer\": [\n" +
                    "    {\n" +
                    "      \"reference\": \"Patient/" + idPasien + "\",\n" +
                    "      \"display\": \"" + escapeJson(nmPasien) + "\"\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"organization\": [\n" +
                    "    {\n" +
                    "      \"reference\": \"Organization/" + idOrg + "\",\n" +
                    "      \"display\": \"" + escapeJson(nmRs) + "\"\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"policy\": [\n" +
                    "    {\n" +
                    "      \"uri\": \"http://satusehat.kemkes.go.id/fhir/consent-policy\"\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"verification\": [\n" +
                    "    {\n" +
                    "      \"verified\": true,\n" +
                    "      \"verifiedWith\": {\n" +
                    "        \"reference\": \"Patient/" + idPasien + "\"\n" +
                    "      },\n" +
                    "      \"verificationDate\": \"" + tglIso + "\"\n" +
                    "    }\n" +
                    "  ],\n" +
                    "  \"provision\": {\n" +
                    "    \"type\": \"permit\",\n" +
                    "    \"period\": {\n" +
                    "      \"start\": \"" + tglIso + "\",\n" +
                    "      \"end\": \"" + tglIsoEnd + "\"\n" +
                    "    },\n" +
                    "    \"actor\": [\n" +
                    "      {\n" +
                    "        \"role\": {\n" +
                    "          \"coding\": [\n" +
                    "            {\n" +
                    "              \"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\n" +
                    "              \"code\": \"CST\",\n" +
                    "              \"display\": \"custodian\"\n" +
                    "            }\n" +
                    "          ]\n" +
                    "        },\n" +
                    "        \"reference\": {\n" +
                    "          \"reference\": \"Organization/" + idOrg + "\",\n" +
                    "          \"display\": \"" + escapeJson(nmRs) + "\"\n" +
                    "        }\n" +
                    "      },\n" +
                    "      {\n" +
                    "        \"role\": {\n" +
                    "          \"coding\": [\n" +
                    "            {\n" +
                    "              \"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\n" +
                    "              \"code\": \"IRCP\",\n" +
                    "              \"display\": \"information recipient\"\n" +
                    "            }\n" +
                    "          ]\n" +
                    "        },\n" +
                    "        \"reference\": {\n" +
                    "          \"reference\": \"Organization/" + idOrgKlinik + "\",\n" +
                    "          \"display\": \"" + escapeJson(nmPoli) + "\"\n" +
                    "        }\n" +
                    "      }\n" +
                    "    ],\n" +
                    "    \"action\": [\n" +
                    "      {\n" +
                    "        \"coding\": [\n" +
                    "          {\n" +
                    "            \"system\": \"http://terminology.hl7.org/CodeSystem/consentaction\",\n" +
                    "            \"code\": \"use\",\n" +
                    "            \"display\": \"Use\"\n" +
                    "          }\n" +
                    "        ]\n" +
                    "      }\n" +
                    "    ],\n" +
                    "    \"dataPeriod\": {\n" +
                    "      \"start\": \"" + tglIsoStartData + "\",\n" +
                    "      \"end\": \"" + tglIso + "\"\n" +
                    "    },\n" +
                    "    \"data\": [\n" +
                    "      {\n" +
                    "        \"meaning\": \"dependents\",\n" +
                    "        \"reference\": {\n" +
                    "          \"reference\": \"Encounter/" + idEncounter + "\",\n" +
                    "          \"display\": \"Kunjungan " + escapeJson(nmPasien) + " No. Rawat " + escapeJson(noRawat) + "\"\n" +
                    "        }\n" +
                    "      }\n" +
                    "    ]\n" +
                    "  }\n" +
                    "}";

                System.out.println("URL : " + link + "/Consent");
                System.out.println("Request JSON Consent : " + jsonConsent);
                HttpEntity<String> reqConsent = new HttpEntity<>(jsonConsent, headers);
                ResponseEntity<String> respConsent = api.getRest().exchange(link + "/Consent", HttpMethod.POST, reqConsent, String.class);
                String bodyConsent = respConsent.getBody();
                System.out.println("Result JSON Consent : " + bodyConsent);
                JsonNode rootConsent = mapper.readTree(bodyConsent);
                idConsent = nz(rootConsent.path("id").asText());
            } catch (HttpStatusCodeException ex) {
                String errBody = ex.getResponseBodyAsString();
                System.out.println("Error SATUSEHAT Consent (" + ex.getStatusCode() + ") : " + errBody);
                hasil.pesan = "Composition berhasil (" + idComposition + "), namun gagal kirim Consent (" + ex.getStatusCode() + "):\n" + errBody;
            } catch (Exception ex) {
                System.out.println("Error saat POST Consent : " + ex);
                hasil.pesan = "Composition berhasil (" + idComposition + "), namun error POST Consent: " + ex.getMessage();
            }
        }

        // ==========================================
        // SIMPAN KE DATABASE LOKAL
        // ==========================================
        String finalConsent = idConsent.equals("") ? "-" : idConsent;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_general_consent (no_surat, no_rawat, id_consent, id_composition, tgl_kirim) "
                + "values (?,?,?,?,now()) "
                + "on duplicate key update no_rawat=values(no_rawat), id_consent=values(id_consent), id_composition=values(id_composition), tgl_kirim=now()")) {
            ps.setString(1, noSurat);
            ps.setString(2, noRawat);
            ps.setString(3, finalConsent);
            ps.setString(4, idComposition);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_general_consent: " + e);
        }

        hasil.sukses = true;
        hasil.idConsent = finalConsent;
        hasil.idComposition = idComposition;
        hasil.pesan = "Berhasil mengirim Dokumen General Consent ke SATUSEHAT!\n"
                + "ID Composition: " + idComposition
                + (!finalConsent.equals("-") ? ("\nID Consent: " + finalConsent) : "");
        return hasil;
    }

    private String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
