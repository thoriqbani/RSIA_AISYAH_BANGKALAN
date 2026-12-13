package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.akses;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Bridging SATUSEHAT untuk Informed Consent (Persetujuan/Penolakan Tindakan Medis)
 * Mendukung 3 Variasi Dokumen Sesuai Standar SATUSEHAT Kemenkes RI:
 * 1. Informed Consent Tindakan (LOINC 64293-4: Procedure consent Document)
 * 2. Informed Consent Anestesi (LOINC 61359-6: Anesthesia consent Document)
 * 3. Informed Consent Aborsi   (LOINC 52027-0: Abortion Consent Document)
 *
 * Pada fase Pra-TTE, dokumen dikirim berpasangan:
 * - POST /Composition (Dokumen klinis final yang nantinya ditandatangani TTE)
 * - POST /Consent     (Persetujuan/penolakan perlakuan data medis dan tindakan klinis)
 *
 * RSIA Esto Ebhu
 */
public class SatuSehatKirimInformedConsent {

    public enum JenisInformedConsent {
        TINDAKAN("64293-4", "Procedure consent Document", "Informed Consent Tindakan", "Persetujuan Tindakan Medis", "Penolakan Tindakan Medis"),
        ANESTESI("61359-6", "Anesthesia consent Document", "Informed Consent Anestesi", "Persetujuan Tindakan Anestesi", "Penolakan Tindakan Anestesi"),
        ABORSI("52027-0", "Abortion Consent Document", "Informed Consent Aborsi", "Persetujuan Tindakan Aborsi", "Penolakan Tindakan Aborsi");

        public final String loincCode;
        public final String loincDisplay;
        public final String title;
        public final String sectionPersetujuan;
        public final String sectionPenolakan;

        JenisInformedConsent(String loincCode, String loincDisplay, String title, String sectionPersetujuan, String sectionPenolakan) {
            this.loincCode = loincCode;
            this.loincDisplay = loincDisplay;
            this.title = title;
            this.sectionPersetujuan = sectionPersetujuan;
            this.sectionPenolakan = sectionPenolakan;
        }
    }

    /**
     * Deteksi otomatis variasi Informed Consent dari nama tindakan atau diagnosis medis
     */
    public static JenisInformedConsent deteksiJenis(String tindakan, String diagnosa) {
        String t = (tindakan == null ? "" : tindakan).toLowerCase();
        String d = (diagnosa == null ? "" : diagnosa).toLowerCase();
        String gabung = t + " " + d;

        // 1. Cek Aborsi / Terminasi Kehamilan (indikasi medis kedaruratan / korban perkosaan)
        if (gabung.contains("aborsi") || gabung.contains("abortus") || gabung.contains("terminasi kehamilan")
                || gabung.contains("terminasi janin") || gabung.contains("kuretase") || gabung.contains("curettage")
                || gabung.contains("kuret")) {
            return JenisInformedConsent.ABORSI;
        }

        // 2. Cek Anestesi / Pembiusan / Sedasi
        if (gabung.contains("anestesi") || gabung.contains("anastesi") || gabung.contains("pembiusan")
                || gabung.contains("sedasi") || gabung.contains("sedation") || gabung.contains("spinal")
                || gabung.contains("epidural") || gabung.contains("general anesthesia")
                || gabung.contains("infiltrasi") || gabung.contains("blok saraf")
                || gabung.contains("ga ") || gabung.contains("sab ")) {
            return JenisInformedConsent.ANESTESI;
        }

        // 3. Default: Tindakan Medis / Pembedahan umum
        return JenisInformedConsent.TINDAKAN;
    }

    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekNik = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();

    public SatuSehatKirimInformedConsent() {
        // Pembuatan tabel dipindahkan ke create_tables_from_src.sql
    }

    public static class ResponKirim {
        public boolean sukses = false;
        public String idConsent = "-";
        public String idComposition = "";
        public String pesan = "";
        public JenisInformedConsent jenis = JenisInformedConsent.TINDAKAN;
    }

    /**
     * Mengirim Dokumen Informed Consent (Composition + Consent) ke SATUSEHAT (auto-detect jenis)
     * @param noPernyataan Nomor Pernyataan Persetujuan/Penolakan Tindakan
     * @return ResponKirim status dan ID yang didapatkan dari SATUSEHAT
     */
    public ResponKirim kirim(String noPernyataan) {
        return kirim(noPernyataan, null);
    }

    /**
     * Mengirim Dokumen Informed Consent ke SATUSEHAT dengan jenis yang ditentukan atau auto-detect jika null
     * @param noPernyataan Nomor Pernyataan Persetujuan/Penolakan Tindakan
     * @param jenisDipilih Jenis variasi Informed Consent (TINDAKAN, ANESTESI, ABORSI) atau null untuk auto-detect
     * @return ResponKirim status dan ID yang didapatkan dari SATUSEHAT
     */
    public ResponKirim kirim(String noPernyataan, JenisInformedConsent jenisDipilih) {
        ResponKirim hasil = new ResponKirim();
        if (noPernyataan == null || noPernyataan.trim().equals("")) {
            hasil.pesan = "Nomor pernyataan persetujuan/penolakan tindakan kosong.";
            return hasil;
        }

        String noRawat = "";
        String kdDokter = "";
        String nipPetugas = "";
        String diagnosa = "";
        String diagnosaKonfirmasi = "";
        String tindakan = "";
        String tindakanKonfirmasi = "";
        String indikasiTindakan = "";
        String indikasiKonfirmasi = "";
        String tataCara = "";
        String tataCaraKonfirmasi = "";
        String tujuan = "";
        String tujuanKonfirmasi = "";
        String risiko = "";
        String risikoKonfirmasi = "";
        String komplikasi = "";
        String komplikasiKonfirmasi = "";
        String prognosis = "";
        String prognosisKonfirmasi = "";
        String alternatifDanRisiko = "";
        String alternatifKonfirmasi = "";
        double biaya = 0;
        String biayaKonfirmasi = "";
        String lainLain = "";
        String lainLainKonfirmasi = "";
        String penerimaInformasi = "";
        String alasanDiwakilkan = "";
        String jkPenerima = "";
        String umurPenerima = "";
        String tglLahirPenerima = "-";
        String alamatPenerima = "";
        String noHp = "";
        String hubungan = "";
        String pernyataan = "";
        String saksiKeluarga = "";
        String nikPenerima = "";
        String nmDokterTercatat = "";
        String nmPetugasTercatat = "";
        Date tglPernyataanDate = new Date();
        SimpleDateFormat sdfTglIndo = new SimpleDateFormat("dd-MM-yyyy");

        // 1. Ambil data pernyataan persetujuan/penolakan tindakan lengkap beserta informasi edukasi
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select p.no_rawat, p.tanggal, p.diagnosa, p.diagnosa_konfirmasi, "
                + "p.tindakan, p.tindakan_konfirmasi, p.indikasi_tindakan, p.indikasi_tindakan_konfirmasi, "
                + "p.tata_cara, p.tata_cara_konfirmasi, p.tujuan, p.tujuan_konfirmasi, "
                + "p.risiko, p.risiko_konfirmasi, p.komplikasi, p.komplikasi_konfirmasi, "
                + "p.prognosis, p.prognosis_konfirmasi, p.alternatif_dan_risikonya, p.alternatif_konfirmasi, "
                + "p.biaya, p.biaya_konfirmasi, p.lain_lain, p.lain_lain_konfirmasi, "
                + "p.kd_dokter, p.nip, p.penerima_informasi, p.alasan_diwakilkan_penerima_informasi, "
                + "p.jk_penerima_informasi, p.tanggal_lahir_penerima_informasi, p.umur_penerima_informasi, "
                + "p.alamat_penerima_informasi, p.no_hp, p.hubungan_penerima_informasi, "
                + "p.pernyataan, p.saksi_keluarga, p.nik_penerima_informasi, "
                + "ifnull(d.nm_dokter, '') as nm_dokter, ifnull(pt.nama, '') as nm_petugas "
                + "from persetujuan_penolakan_tindakan p "
                + "left join dokter d on d.kd_dokter = p.kd_dokter "
                + "left join petugas pt on pt.nip = p.nip "
                + "where p.no_pernyataan=? limit 1")) {
            ps.setString(1, noPernyataan);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    noRawat = nz(rs.getString("no_rawat"));
                    kdDokter = nz(rs.getString("kd_dokter"));
                    nipPetugas = nz(rs.getString("nip"));
                    diagnosa = nz(rs.getString("diagnosa"));
                    diagnosaKonfirmasi = formatKonfirmasi(rs.getString("diagnosa_konfirmasi"));
                    tindakan = nz(rs.getString("tindakan"));
                    tindakanKonfirmasi = formatKonfirmasi(rs.getString("tindakan_konfirmasi"));
                    indikasiTindakan = nz(rs.getString("indikasi_tindakan"));
                    indikasiKonfirmasi = formatKonfirmasi(rs.getString("indikasi_tindakan_konfirmasi"));
                    tataCara = nz(rs.getString("tata_cara"));
                    tataCaraKonfirmasi = formatKonfirmasi(rs.getString("tata_cara_konfirmasi"));
                    tujuan = nz(rs.getString("tujuan"));
                    tujuanKonfirmasi = formatKonfirmasi(rs.getString("tujuan_konfirmasi"));
                    risiko = nz(rs.getString("risiko"));
                    risikoKonfirmasi = formatKonfirmasi(rs.getString("risiko_konfirmasi"));
                    komplikasi = nz(rs.getString("komplikasi"));
                    komplikasiKonfirmasi = formatKonfirmasi(rs.getString("komplikasi_konfirmasi"));
                    prognosis = nz(rs.getString("prognosis"));
                    prognosisKonfirmasi = formatKonfirmasi(rs.getString("prognosis_konfirmasi"));
                    alternatifDanRisiko = nz(rs.getString("alternatif_dan_risikonya"));
                    alternatifKonfirmasi = formatKonfirmasi(rs.getString("alternatif_konfirmasi"));
                    biaya = rs.getDouble("biaya");
                    biayaKonfirmasi = formatKonfirmasi(rs.getString("biaya_konfirmasi"));
                    lainLain = nz(rs.getString("lain_lain"));
                    lainLainKonfirmasi = formatKonfirmasi(rs.getString("lain_lain_konfirmasi"));

                    penerimaInformasi = nz(rs.getString("penerima_informasi"));
                    alasanDiwakilkan = nz(rs.getString("alasan_diwakilkan_penerima_informasi"));
                    jkPenerima = nz(rs.getString("jk_penerima_informasi"));
                    umurPenerima = nz(rs.getString("umur_penerima_informasi"));
                    alamatPenerima = nz(rs.getString("alamat_penerima_informasi"));
                    noHp = nz(rs.getString("no_hp"));
                    hubungan = nz(rs.getString("hubungan_penerima_informasi"));
                    pernyataan = nz(rs.getString("pernyataan"));
                    saksiKeluarga = nz(rs.getString("saksi_keluarga"));
                    nikPenerima = nz(rs.getString("nik_penerima_informasi"));
                    nmDokterTercatat = nz(rs.getString("nm_dokter"));
                    nmPetugasTercatat = nz(rs.getString("nm_petugas"));

                    java.sql.Date tglLahirPen = rs.getDate("tanggal_lahir_penerima_informasi");
                    if (tglLahirPen != null) {
                        tglLahirPenerima = sdfTglIndo.format(tglLahirPen);
                    }

                    try {
                        java.sql.Timestamp ts = rs.getTimestamp("tanggal");
                        if (ts != null) {
                            tglPernyataanDate = new Date(ts.getTime());
                        }
                    } catch (Exception e) {
                        // default current time
                    }
                } else {
                    hasil.pesan = "Data Persetujuan/Penolakan Tindakan tidak ditemukan di database.";
                    return hasil;
                }
            }
        } catch (Exception e) {
            hasil.pesan = "Gagal membaca persetujuan penolakan tindakan: " + e.getMessage();
            return hasil;
        }

        // Tentukan variasi Informed Consent
        JenisInformedConsent jenisIc = jenisDipilih;
        if (jenisIc == null) {
            jenisIc = deteksiJenis(tindakan, diagnosa);
        }
        hasil.jenis = jenisIc;

        // 2. Ambil data Pasien & Kunjungan
        String noRkmMedis = "";
        String nmPasien = "";
        String ktpPasien = "";
        String jkPasien = "";
        String usiaPasien = "";
        String alamatPasien = "";
        String tglLahirPasien = "-";
        String nmPoli = "Poliklinik";
        String kdPoli = "";

        try (PreparedStatement ps = koneksi.prepareStatement(
                "select rp.no_rkm_medis, p.nm_pasien, p.no_ktp, if(p.jk='L','Laki-laki','Perempuan') as jk_pasien, "
                + "p.tgl_lahir, rp.umurdaftar, rp.sttsumur, "
                + "concat(p.alamat,', ',ifnull(kl.nm_kel,''),', ',ifnull(kc.nm_kec,''),', ',ifnull(kb.nm_kab,''),', ',ifnull(pr.nm_prop,'')) as alamat_pasien, "
                + "ifnull(pl.nm_poli,'Poliklinik') as nm_poli, rp.kd_poli "
                + "from reg_periksa rp "
                + "join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
                + "left join poliklinik pl on pl.kd_poli=rp.kd_poli "
                + "left join kelurahan kl on kl.kd_kel=p.kd_kel "
                + "left join kecamatan kc on kc.kd_kec=p.kd_kec "
                + "left join kabupaten kb on kb.kd_kab=p.kd_kab "
                + "left join propinsi pr on pr.kd_prop=p.kd_prop "
                + "where rp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    noRkmMedis = nz(rs.getString("no_rkm_medis"));
                    nmPasien = nz(rs.getString("nm_pasien"));
                    ktpPasien = nz(rs.getString("no_ktp"));
                    jkPasien = nz(rs.getString("jk_pasien"));
                    usiaPasien = nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"));
                    alamatPasien = nz(rs.getString("alamat_pasien"));
                    nmPoli = nz(rs.getString("nm_poli"));
                    kdPoli = nz(rs.getString("kd_poli"));

                    java.sql.Date tglLahirP = rs.getDate("tgl_lahir");
                    if (tglLahirP != null) {
                        tglLahirPasien = sdfTglIndo.format(tglLahirP);
                    }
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
                "select id_encounter from satu_sehat_encounter where no_rawat=? and ifnull(id_encounter,'')<>'' and id_encounter<>'-' limit 1")) {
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

        if (idEncounter.equals("") || idEncounter.equals("-")) {
            hasil.pesan = "Encounter belum terkirim ke SATUSEHAT untuk No. Rawat: " + noRawat + ".\nSilakan kirim data Encounter terlebih dahulu di menu SATUSEHAT.";
            return hasil;
        }

        // 4. Ambil ID Pasien (IHS Patient)
        String idPasien = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select id_pasien from satu_sehat_pasien where no_rkm_medis=? and ifnull(id_pasien,'')<>'' and id_pasien<>'-' limit 1")) {
            ps.setString(1, noRkmMedis);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idPasien = nz(rs.getString("id_pasien"));
                }
            }
        } catch (Exception e) {
            // lewati
        }

        if (idPasien.equals("") || idPasien.equals("-")) {
            if (!ktpPasien.equals("")) {
                idPasien = nz(cekNik.tampilIDPasien(ktpPasien));
                if (!idPasien.equals("") && !idPasien.equals("-")) {
                    try (PreparedStatement ps = koneksi.prepareStatement(
                            "insert into satu_sehat_pasien (no_rkm_medis, id_pasien) values (?, ?) "
                            + "on duplicate key update id_pasien=values(id_pasien)")) {
                        ps.setString(1, noRkmMedis);
                        ps.setString(2, idPasien);
                        ps.executeUpdate();
                    } catch (Exception e) {
                        // lewati
                    }
                }
            }
        }

        if (idPasien.equals("") || idPasien.equals("-")) {
            hasil.pesan = "ID Pasien (IHS Patient) SATUSEHAT belum ditemukan untuk No. RM: " + noRkmMedis + " (" + nmPasien + ").\nPastikan NIK Pasien (" + ktpPasien + ") valid dan terdaftar di SATUSEHAT Kemenkes.";
            return hasil;
        }

        // 5. Ambil data Dokter / Praktisi
        String nmDokter = nmDokterTercatat;
        String ktpDokter = "";
        if (!kdDokter.equals("") && !kdDokter.equals("-")) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select ifnull(pg.nama, ifnull(d.nm_dokter,'')) as nama, ifnull(pg.no_ktp,'') as no_ktp "
                    + "from dokter d "
                    + "left join pegawai pg on (pg.nik=d.kd_dokter or pg.id=d.kd_dokter) "
                    + "where d.kd_dokter=? limit 1")) {
                ps.setString(1, kdDokter);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (nmDokter.equals("")) {
                            nmDokter = nz(rs.getString("nama"));
                        }
                        ktpDokter = nz(rs.getString("no_ktp"));
                    }
                }
            } catch (Exception e) {
                // lewati
            }

            if (ktpDokter.equals("")) {
                ktpDokter = nz(Sequel.cariIsi("select no_ktp from pegawai where nik='" + kdDokter + "' or id='" + kdDokter + "' limit 1"));
            }
            if (nmDokter.equals("")) {
                nmDokter = nz(Sequel.cariIsi("select nm_dokter from dokter where kd_dokter='" + kdDokter + "' limit 1"));
            }
        }

        String idPractitioner = "";
        if (!ktpDokter.equals("") && !ktpDokter.equals("-")) {
            idPractitioner = nz(cekNik.tampilIDParktisi(ktpDokter));
        }

        // Fallback ke NIP Petugas jika dokter belum memiliki IHS di SATUSEHAT
        String nmPetugas = nmPetugasTercatat;
        if (idPractitioner.equals("") && !nipPetugas.equals("") && !nipPetugas.equals("-")) {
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
                        if (nmPetugas.equals("")) {
                            nmPetugas = nz(rs.getString("nama"));
                        }
                        ktpPetugas = nz(rs.getString("no_ktp"));
                    }
                }
            } catch (Exception e) {
                // lewati
            }
            if (!ktpPetugas.equals("")) {
                String idPracPetugas = nz(cekNik.tampilIDParktisi(ktpPetugas));
                if (!idPracPetugas.equals("")) {
                    idPractitioner = idPracPetugas;
                    if (nmDokter.equals("")) {
                        nmDokter = nmPetugas;
                    }
                }
            }
        }

        if (idPractitioner.equals("")) {
            hasil.pesan = "ID Praktisi (IHS Practitioner) untuk dokter/petugas (" + (nmDokter.equals("") ? kdDokter : nmDokter)
                    + ") belum ditemukan.\nPastikan NIK Praktisi (" + (ktpDokter.equals("") ? "-" : ktpDokter)
                    + ") valid dan terdaftar di SATUSEHAT Kemenkes.";
            return hasil;
        }

        // 6. Organization ID & Nama Instansi (merujuk database sesuai aturan instansi)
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

        String nmRS = akses.getnamars();
        if (nmRS == null || nmRS.trim().equals("")) {
            nmRS = nz(Sequel.cariIsi("select nama_instansi from setting limit 1"));
        }
        if (nmRS.equals("")) {
            nmRS = "RSIA Esto Ebhu";
        }

        // 7. Format waktu ISO 8601 (WIB / Asia/Jakarta)
        Date now = new Date();
        Date tglPakai = tglPernyataanDate;
        if (tglPakai == null || tglPakai.after(now)) {
            tglPakai = now;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        String tglIso = sdf.format(tglPakai);

        // 8. Cek apakah Composition & Consent sudah pernah dibuat sebelumnya di tabel lokal
        String existingComposition = "";
        String existingConsent = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select id_consent, id_composition from satu_sehat_persetujuan_penolakan_tindakan where no_pernyataan=? limit 1")) {
            ps.setString(1, noPernyataan);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingConsent = nz(rs.getString("id_consent"));
                    existingComposition = nz(rs.getString("id_composition"));
                }
            }
        } catch (Exception e) {
            // lewati
        }

        if (!existingComposition.equals("") && !existingComposition.equals("-")
                && !existingConsent.equals("") && !existingConsent.equals("-")) {
            hasil.sukses = true;
            hasil.idConsent = existingConsent;
            hasil.idComposition = existingComposition;
            hasil.pesan = "Dokumen Informed Consent (" + jenisIc.title + ") sudah terkirim lengkap ke SATUSEHAT.\nID Composition: "
                    + existingComposition + "\nID Consent: " + existingConsent;
            return hasil;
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

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("Authorization", "Bearer " + token);

        boolean isPenolakan = pernyataan.equalsIgnoreCase("Penolakan");
        String sectionTitle = isPenolakan ? jenisIc.sectionPenolakan : jenisIc.sectionPersetujuan;
        String statusTeks = (isPenolakan ? "PENOLAKAN " : "PERSETUJUAN ") + jenisIc.title.toUpperCase();
        String kataAksi = isPenolakan ? "penolakan" : "persetujuan";

        String namaPemberi = cleanText(penerimaInformasi.equals("") ? nmPasien : penerimaInformasi);
        String usiaPemberi = cleanText(umurPenerima.replaceAll("[^0-9]", ""));
        if (usiaPemberi.equals("")) {
            usiaPemberi = cleanText(usiaPasien.replaceAll("[^0-9]", ""));
        }
        if (usiaPemberi.equals("")) {
            usiaPemberi = "0";
        }
        String jkPemberiDesc = jkPenerima.equalsIgnoreCase("L") ? "Laki-Laki" : (jkPenerima.equalsIgnoreCase("P") ? "Perempuan" : jkPasien);
        String alamatPemberiDesc = cleanText(alamatPenerima.equals("") ? alamatPasien : alamatPenerima);
        String hubunganDesc = cleanText(hubungan.equals("") ? "Diri Sendiri" : hubungan);
        String tindakanDesc = cleanText(tindakan.equals("") ? jenisIc.title : tindakan);
        String diagnosaDesc = cleanText(diagnosa.equals("") ? "-" : diagnosa);
        String indikasiDesc = cleanText(indikasiTindakan.equals("") ? "-" : indikasiTindakan);
        String tataCaraDesc = cleanText(tataCara.equals("") ? "-" : tataCara);
        String tujuanDesc = cleanText(tujuan.equals("") ? "-" : tujuan);
        String risikoDesc = cleanText(risiko.equals("") ? "-" : risiko);
        String komplikasiDesc = cleanText(komplikasi.equals("") ? "-" : komplikasi);
        String prognosisDesc = cleanText(prognosis.equals("") ? "-" : prognosis);
        String alternatifDesc = cleanText(alternatifDanRisiko.equals("") ? "-" : alternatifDanRisiko);
        String lainLainDesc = cleanText(lainLain.equals("") ? "-" : lainLain);
        String alasanDiwakilkanDesc = cleanText(alasanDiwakilkan.equals("") ? "-" : alasanDiwakilkan);
        String nikPemberiDesc = cleanText(nikPenerima.equals("") ? "-" : nikPenerima);
        String saksiKeluargaDesc = cleanText(saksiKeluarga.equals("") ? "-" : saksiKeluarga);
        String nmPetugasDesc = cleanText(nmPetugas.equals("") ? "-" : nmPetugas);

        String biayaStr = "Rp. 0";
        if (biaya > 0) {
            biayaStr = "Rp. " + String.format(Locale.GERMAN, "%,.0f", biaya);
        }

        // ==========================================
        // 9. POST /Composition (Sesuai Variasi Dokumen)
        // ==========================================
        String idComposition = existingComposition;
        if (idComposition.equals("") || idComposition.equals("-")) {
            try {
                // Klausul hukum narasi berdasarkan variasi jenis Informed Consent
                String klausulPernyataan;
                if (jenisIc == JenisInformedConsent.ANESTESI) {
                    if (isPenolakan) {
                        klausulPernyataan = "<p>Saya memahami bahwa tindakan anestesi/sedasi diperlukan untuk menunjang prosedur medis/pembedahan. Saya memahami risiko penolakan tindakan anestesi ini yang dapat berakibat pembedahan tidak dapat dilaksanakan, rasa nyeri hebat, maupun perburukan kondisi kesehatan.</p>"
                                + "<p>Dengan penuh kesadaran dan tanpa paksaan, saya menyatakan PENOLAKAN terhadap dilakukannya tindakan anestesi/sedasi tersebut serta bertanggung jawab atas segala konsekuensi medis yang mungkin timbul.</p>";
                    } else {
                        klausulPernyataan = "<p>Saya telah menerima penjelasan mengenai rencana teknik anestesi (umum/regional/lokal/sedasi), risiko alergi obat, gangguan pernapasan, mual/muntah, hingga risiko fatal, serta menyetujui perubahan teknik anestesi saat perioperatif dan tindakan resusitasi darurat bila diperlukan demi keselamatan jiwa.</p>"
                                + "<p>Dengan memahami seluruh penjelasan tersebut, saya memberikan persetujuan penuh untuk dilaksanakannya tindakan anestesi/sedasi secara sadar tanpa paksaan dari pihak manapun.</p>";
                    }
                } else if (jenisIc == JenisInformedConsent.ABORSI) {
                    if (isPenolakan) {
                        klausulPernyataan = "<p>Saya memahami indikasi medis dilakukannya tindakan terminasi kehamilan/aborsi sebagaimana telah dijelaskan oleh tim dokter, termasuk potensi bahaya terhadap keselamatan jiwa ibu dan/atau janin bila tindakan tidak dilakukan.</p>"
                                + "<p>Setelah memperoleh penjelasan dan konseling yang memadai, saya menyatakan PENOLAKAN atas tindakan aborsi/terminasi kehamilan ini dengan penuh kesadaran dan kehendak bebas.</p>";
                    } else {
                        klausulPernyataan = "<p>Saya menyatakan bahwa tindakan terminasi kehamilan (aborsi) ini dilakukan semata-mata atas dasar indikasi kedaruratan medis yang mengancam nyawa ibu/janin dengan kelainan genetik berat, atau indikasi kehamilan akibat perkosaan sesuai peraturan perundang-undangan Republik Indonesia yang berlaku.</p>"
                                + "<p>Saya telah menerima konseling pra-tindakan komprehensif mengenai tata cara, risiko komplikasi perdarahan, infeksi, syok, maupun pemantauan pasca-tindakan. Dengan ini saya memberikan PERSETUJUAN tertulis atas pelaksanaan tindakan medis tersebut secara sadar tanpa paksaan.</p>";
                    }
                } else {
                    // TINDAKAN UMUM / OPERASI
                    if (isPenolakan) {
                        klausulPernyataan = "<p>Saya memahami perlunya dan manfaat tindakan medis tersebut sebagaimana telah dijelaskan kepada saya, serta memahami sepenuhnya risiko, komplikasi, maupun konsekuensi kesehatan yang mungkin timbul akibat penolakan tindakan ini.</p>"
                                + "<p>Saya telah mendapat kesempatan bertanya dan mendapat penjelasan memuaskan. Dengan ini saya menyatakan penolakan untuk dilaksanakannya tindakan medis yang dimaksud atas kesadaran dan kehendak saya sendiri tanpa paksaan dari pihak manapun.</p>";
                    } else {
                        klausulPernyataan = "<p>Saya memahami perlunya dan manfaat tindakan medis tersebut sebagaimana telah dijelaskan kepada saya, termasuk risiko dan komplikasi yang mungkin timbul apabila tindakan tersebut dilakukan.</p>"
                                + "<p>Saya menyadari bahwa ilmu kedokteran bukanlah ilmu pasti, sehingga keberhasilan tindakan kedokteran sangat tergantung kepada izin Allah SWT / Tuhan Yang Maha Esa. Dengan memahami seluruh penjelasan tersebut, saya memberikan persetujuan untuk dilaksanakannya tindakan medis yang dimaksud secara sadar tanpa paksaan dari pihak manapun.</p>";
                    }
                }

                // Rakit dokumen narasi XHTML lengkap
                StringBuilder xhtml = new StringBuilder();
                xhtml.append("<div xmlns=\"http://www.w3.org/1999/xhtml\">");
                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td colspan=\"3\" align=\"center\"><b>PEMBERIAN INFORMASI / EDUKASI DAN PERNYATAAN ").append(escapeHtml(statusTeks)).append("</b><hr/></td></tr>");
                xhtml.append("<tr><td width=\"32%\"><b>Status Dokumen</b></td><td width=\"3%\">:</td><td><b>").append(escapeHtml(statusTeks)).append("</b></td></tr>");
                xhtml.append("<tr><td><b>Jenis Informed Consent</b></td><td>:</td><td><b>").append(escapeHtml(jenisIc.title)).append(" (LOINC ").append(escapeHtml(jenisIc.loincCode)).append(")</b></td></tr>");
                xhtml.append("<tr><td><b>ID Surat / No. Pernyataan</b></td><td>:</td><td>").append(escapeHtml(noPernyataan)).append("</td></tr>");
                xhtml.append("<tr><td><b>Dokter Pelaksana Tindakan</b></td><td>:</td><td>").append(escapeHtml(nmDokter)).append("</td></tr>");
                xhtml.append("<tr><td><b>Pemberi Informasi</b></td><td>:</td><td>").append(escapeHtml(nmDokter)).append("</td></tr>");
                xhtml.append("<tr><td><b>Penerima Informasi / Persetujuan</b></td><td>:</td><td>").append(escapeHtml(namaPemberi)).append("</td></tr>");
                xhtml.append("</table>");
                xhtml.append("<br/>");

                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td><b>A. Pemberian Informasi &amp; Edukasi (").append(escapeHtml(jenisIc.title)).append(")</b></td></tr>");
                xhtml.append("</table>");
                xhtml.append("<table border=\"1\" cellpadding=\"4\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<thead>");
                xhtml.append("<tr bgcolor=\"#f0f0f0\">");
                xhtml.append("<th width=\"5%\" align=\"center\">No.</th>");
                xhtml.append("<th width=\"28%\">Jenis Informasi</th>");
                xhtml.append("<th width=\"52%\">Isi Penjelasan / Materi Edukasi</th>");
                xhtml.append("<th width=\"15%\" align=\"center\">Konfirmasi</th>");
                xhtml.append("</tr>");
                xhtml.append("</thead>");
                xhtml.append("<tbody>");
                xhtml.append("<tr><td align=\"center\">1</td><td>Diagnosis (WD &amp; DD)</td><td>").append(escapeHtml(diagnosaDesc)).append("</td><td align=\"center\">").append(escapeHtml(diagnosaKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">2</td><td>Tindakan Kedokteran</td><td>").append(escapeHtml(tindakanDesc)).append("</td><td align=\"center\">").append(escapeHtml(tindakanKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">3</td><td>Indikasi Tindakan</td><td>").append(escapeHtml(indikasiDesc)).append("</td><td align=\"center\">").append(escapeHtml(indikasiKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">4</td><td>Tata Cara</td><td>").append(escapeHtml(tataCaraDesc)).append("</td><td align=\"center\">").append(escapeHtml(tataCaraKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">5</td><td>Tujuan</td><td>").append(escapeHtml(tujuanDesc)).append("</td><td align=\"center\">").append(escapeHtml(tujuanKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">6</td><td>Risiko</td><td>").append(escapeHtml(risikoDesc)).append("</td><td align=\"center\">").append(escapeHtml(risikoKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">7</td><td>Komplikasi</td><td>").append(escapeHtml(komplikasiDesc)).append("</td><td align=\"center\">").append(escapeHtml(komplikasiKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">8</td><td>Prognosis</td><td>").append(escapeHtml(prognosisDesc)).append("</td><td align=\"center\">").append(escapeHtml(prognosisKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">9</td><td>Alternatif &amp; Risikonya</td><td>").append(escapeHtml(alternatifDesc)).append("</td><td align=\"center\">").append(escapeHtml(alternatifKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">10</td><td>Lain-Lain</td><td>").append(escapeHtml(lainLainDesc)).append("</td><td align=\"center\">").append(escapeHtml(lainLainKonfirmasi)).append("</td></tr>");
                xhtml.append("<tr><td align=\"center\">11</td><td>Perkiraan Biaya</td><td>").append(escapeHtml(biayaStr)).append("</td><td align=\"center\">").append(escapeHtml(biayaKonfirmasi)).append("</td></tr>");
                xhtml.append("</tbody>");
                xhtml.append("</table>");
                xhtml.append("<br/>");

                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td><b>B. Pernyataan Dokter Pelaksana / Pemberi Informasi</b></td></tr>");
                xhtml.append("</table>");
                xhtml.append("<p>Dengan ini menyatakan bahwa saya (Dokter <b>").append(escapeHtml(nmDokter)).append("</b>) telah menerangkan hal-hal di atas secara benar, jelas dan memberikan kesempatan untuk bertanya dan/atau berdiskusi.</p>");
                xhtml.append("<br/>");

                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td><b>C. Identitas &amp; Pernyataan Penerima Informasi</b></td></tr>");
                xhtml.append("</table>");
                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td width=\"32%\">Nama Penerima Informasi</td><td width=\"3%\">:</td><td>").append(escapeHtml(namaPemberi)).append("</td></tr>");
                xhtml.append("<tr><td>NIK</td><td>:</td><td>").append(escapeHtml(nikPemberiDesc)).append("</td></tr>");
                xhtml.append("<tr><td>Tanggal Lahir / Umur</td><td>:</td><td>").append(escapeHtml(tglLahirPenerima)).append(" / ").append(escapeHtml(usiaPemberi)).append(" Th</td></tr>");
                xhtml.append("<tr><td>Jenis Kelamin</td><td>:</td><td>").append(escapeHtml(jkPemberiDesc)).append("</td></tr>");
                xhtml.append("<tr><td>Alamat</td><td>:</td><td>").append(escapeHtml(alamatPemberiDesc)).append("</td></tr>");
                xhtml.append("<tr><td>Hubungan dengan Pasien</td><td>:</td><td>").append(escapeHtml(hubunganDesc)).append("</td></tr>");
                xhtml.append("<tr><td>Alasan jika diwakilkan</td><td>:</td><td>").append(escapeHtml(alasanDiwakilkanDesc)).append("</td></tr>");
                xhtml.append("</table>");
                xhtml.append("<p><i>Dengan ini menyatakan bahwa saya telah menerima informasi sebagaimana di atas yang saya beri tanda di kolom kanannya serta telah diberi kesempatan untuk bertanya/berdiskusi dan telah memahaminya. (*Bila pasien tidak kompeten atau tidak mau menerima informasi, maka penerima informasi adalah wali atau keluarga terdekat).</i></p>");
                xhtml.append("<br/>");

                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td><b>D. Pernyataan ").append(escapeHtml(statusTeks)).append("</b></td></tr>");
                xhtml.append("</table>");
                xhtml.append("<p>Dengan ini saya menyatakan <b>").append(escapeHtml(kataAksi)).append("</b> untuk dilakukan tindakan medis / operasi / anestesi <b>").append(escapeHtml(tindakanDesc)).append("</b> terhadap:</p>");
                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td width=\"32%\">Nama Pasien</td><td width=\"3%\">:</td><td><b>").append(escapeHtml(nmPasien)).append("</b></td></tr>");
                xhtml.append("<tr><td>No. Rekam Medis</td><td>:</td><td>").append(escapeHtml(noRkmMedis)).append("</td></tr>");
                xhtml.append("<tr><td>NIK Pasien</td><td>:</td><td>").append(escapeHtml(ktpPasien)).append("</td></tr>");
                xhtml.append("<tr><td>Tanggal Lahir / Umur</td><td>:</td><td>").append(escapeHtml(tglLahirPasien)).append(" / ").append(escapeHtml(usiaPasien)).append("</td></tr>");
                xhtml.append("<tr><td>Jenis Kelamin</td><td>:</td><td>").append(escapeHtml(jkPasien)).append("</td></tr>");
                xhtml.append("<tr><td>Alamat Pasien</td><td>:</td><td>").append(escapeHtml(alamatPasien)).append("</td></tr>");
                xhtml.append("</table>");
                xhtml.append(klausulPernyataan);
                xhtml.append("<br/>");

                xhtml.append("<table border=\"0\" cellpadding=\"2\" cellspacing=\"0\" width=\"100%\">");
                xhtml.append("<tr><td><b>E. Saksi-Saksi</b></td></tr>");
                xhtml.append("<tr><td width=\"32%\">Saksi Petugas / RS</td><td width=\"3%\">:</td><td>").append(escapeHtml(nmPetugasDesc)).append(" (NIP: ").append(escapeHtml(nipPetugas.equals("") ? "-" : nipPetugas)).append(")</td></tr>");
                xhtml.append("<tr><td>Saksi Keluarga / Pihak Pasien</td><td>:</td><td>").append(escapeHtml(saksiKeluargaDesc)).append("</td></tr>");
                xhtml.append("</table>");
                xhtml.append("</div>");

                String narrativeDiv = escapeJsonValue(xhtml.toString());

                String jsonComposition =
                    "{\n" +
                    "    \"resourceType\": \"Composition\",\n" +
                    "    \"status\": \"final\",\n" +
                    "    \"type\": {\n" +
                    "        \"coding\": [\n" +
                    "            {\n" +
                    "                \"system\": \"http://loinc.org\",\n" +
                    "                \"code\": \"" + jenisIc.loincCode + "\",\n" +
                    "                \"display\": \"" + jenisIc.loincDisplay + "\"\n" +
                    "            }\n" +
                    "        ]\n" +
                    "    },\n" +
                    "    \"subject\": {\n" +
                    "        \"reference\": \"Patient/" + idPasien + "\",\n" +
                    "        \"display\": \"" + escapeJson(nmPasien) + "\"\n" +
                    "    },\n" +
                    "    \"encounter\": {\n" +
                    "        \"reference\": \"Encounter/" + idEncounter + "\"\n" +
                    "    },\n" +
                    "    \"date\": \"" + tglIso + "\",\n" +
                    "    \"author\": [\n" +
                    "        {\n" +
                    "            \"reference\": \"Practitioner/" + idPractitioner + "\",\n" +
                    "            \"display\": \"" + escapeJson(nmDokter) + "\"\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"title\": \"" + escapeJson(jenisIc.title) + "\",\n" +
                    "    \"attester\": [\n" +
                    "        {\n" +
                    "            \"mode\": \"legal\",\n" +
                    "            \"time\": \"" + tglIso + "\",\n" +
                    "            \"party\": {\n" +
                    "                \"reference\": \"Practitioner/" + idPractitioner + "\",\n" +
                    "                \"display\": \"Validator\"\n" +
                    "            }\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"custodian\": {\n" +
                    "        \"reference\": \"Organization/" + idOrg + "\"\n" +
                    "    },\n" +
                    "    \"section\": [\n" +
                    "        {\n" +
                    "            \"title\": \"" + escapeJson(sectionTitle) + "\",\n" +
                    "            \"text\": {\n" +
                    "                \"status\": \"generated\",\n" +
                    "                \"div\": \"" + narrativeDiv + "\"\n" +
                    "            }\n" +
                    "        }\n" +
                    "    ]\n" +
                    "}";

                System.out.println("URL SATUSEHAT : " + link + "/Composition");
                System.out.println("Request JSON Composition : " + jsonComposition);
                HttpEntity<String> reqComp = new HttpEntity<>(jsonComposition, headers);
                ResponseEntity<String> respComp = api.getRest().exchange(link + "/Composition", HttpMethod.POST, reqComp, String.class);
                String bodyComp = respComp.getBody();
                System.out.println("Result JSON Composition : " + bodyComp);
                JsonNode rootComp = mapper.readTree(bodyComp);
                idComposition = nz(rootComp.path("id").asText());
                if (idComposition.equals("")) {
                    hasil.pesan = "Gagal kirim Composition: respons SATUSEHAT tidak memuat field id.\n" + bodyComp;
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
        // 10. POST /Consent (Sesuai Standar Pra-TTE SATUSEHAT)
        // ==========================================
        String idConsent = existingConsent;
        if (idConsent.equals("") || idConsent.equals("-")) {
            try {
                Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
                cal.setTime(tglPakai);
                cal.add(Calendar.DAY_OF_YEAR, 7);
                String tglIsoEnd = sdf.format(cal.getTime());

                cal.setTime(tglPakai);
                cal.add(Calendar.YEAR, -1);
                String tglIsoStartData = sdf.format(cal.getTime());

                String provisionType = isPenolakan ? "deny" : "permit";

                String idOrgKlinik = "";
                if (!kdPoli.equals("")) {
                    idOrgKlinik = nz(Sequel.cariIsi("select id_lokasi_satusehat from maping_poli_bpjs where kd_poli_rs='" + kdPoli + "' limit 1"));
                }
                if (idOrgKlinik.equals("")) {
                    idOrgKlinik = idOrg;
                }

                String jsonConsent =
                    "{\n" +
                    "    \"resourceType\": \"Consent\",\n" +
                    "    \"status\": \"active\",\n" +
                    "    \"scope\": {\n" +
                    "        \"coding\": [\n" +
                    "            {\n" +
                    "                \"system\": \"http://terminology.hl7.org/CodeSystem/consentscope\",\n" +
                    "                \"code\": \"treatment\",\n" +
                    "                \"display\": \"Treatment\"\n" +
                    "            }\n" +
                    "        ]\n" +
                    "    },\n" +
                    "    \"category\": [\n" +
                    "        {\n" +
                    "            \"coding\": [\n" +
                    "                {\n" +
                    "                    \"system\": \"http://loinc.org\",\n" +
                    "                    \"code\": \"" + jenisIc.loincCode + "\",\n" +
                    "                    \"display\": \"" + jenisIc.loincDisplay + "\"\n" +
                    "                }\n" +
                    "            ]\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"patient\": {\n" +
                    "        \"reference\": \"Patient/" + idPasien + "\",\n" +
                    "        \"display\": \"" + escapeJson(nmPasien) + "\"\n" +
                    "    },\n" +
                    "    \"dateTime\": \"" + tglIso + "\",\n" +
                    "    \"performer\": [\n" +
                    "        {\n" +
                    "            \"reference\": \"Patient/" + idPasien + "\",\n" +
                    "            \"display\": \"" + escapeJson(nmPasien) + "\"\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"organization\": [\n" +
                    "        {\n" +
                    "            \"reference\": \"Organization/" + idOrg + "\",\n" +
                    "            \"display\": \"" + escapeJson(nmRS) + "\"\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"policy\": [\n" +
                    "        {\n" +
                    "            \"uri\": \"http://satusehat.kemkes.go.id/fhir/consent-policy\"\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"verification\": [\n" +
                    "        {\n" +
                    "            \"verified\": true,\n" +
                    "            \"verifiedWith\": {\n" +
                    "                \"reference\": \"Patient/" + idPasien + "\"\n" +
                    "            },\n" +
                    "            \"verificationDate\": \"" + tglIso + "\"\n" +
                    "        }\n" +
                    "    ],\n" +
                    "    \"provision\": {\n" +
                    "        \"type\": \"" + provisionType + "\",\n" +
                    "        \"period\": {\n" +
                    "            \"start\": \"" + tglIso + "\",\n" +
                    "            \"end\": \"" + tglIsoEnd + "\"\n" +
                    "        },\n" +
                    "        \"actor\": [\n" +
                    "            {\n" +
                    "                \"role\": {\n" +
                    "                    \"coding\": [\n" +
                    "                        {\n" +
                    "                            \"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\n" +
                    "                            \"code\": \"CST\",\n" +
                    "                            \"display\": \"custodian\"\n" +
                    "                        }\n" +
                    "                    ]\n" +
                    "                },\n" +
                    "                \"reference\": {\n" +
                    "                    \"reference\": \"Organization/" + idOrg + "\",\n" +
                    "                    \"display\": \"" + escapeJson(nmRS) + "\"\n" +
                    "                }\n" +
                    "            },\n" +
                    "            {\n" +
                    "                \"role\": {\n" +
                    "                    \"coding\": [\n" +
                    "                        {\n" +
                    "                            \"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\n" +
                    "                            \"code\": \"IRCP\",\n" +
                    "                            \"display\": \"information recipient\"\n" +
                    "                        }\n" +
                    "                    ]\n" +
                    "                },\n" +
                    "                \"reference\": {\n" +
                    "                    \"reference\": \"Organization/" + idOrgKlinik + "\",\n" +
                    "                    \"display\": \"" + escapeJson(nmPoli) + "\"\n" +
                    "                }\n" +
                    "            }\n" +
                    "        ],\n" +
                    "        \"action\": [\n" +
                    "            {\n" +
                    "                \"coding\": [\n" +
                    "                    {\n" +
                    "                        \"system\": \"http://terminology.hl7.org/CodeSystem/consentaction\",\n" +
                    "                        \"code\": \"use\",\n" +
                    "                        \"display\": \"Use\"\n" +
                    "                    }\n" +
                    "                ]\n" +
                    "            }\n" +
                    "        ],\n" +
                    "        \"dataPeriod\": {\n" +
                    "            \"start\": \"" + tglIsoStartData + "\",\n" +
                    "            \"end\": \"" + tglIso + "\"\n" +
                    "        },\n" +
                    "        \"data\": [\n" +
                    "            {\n" +
                    "                \"meaning\": \"dependents\",\n" +
                    "                \"reference\": {\n" +
                    "                    \"reference\": \"Encounter/" + idEncounter + "\",\n" +
                    "                    \"display\": \"Kunjungan " + escapeJson(nmPasien) + " No. Rawat " + escapeJson(noRawat) + "\"\n" +
                    "                }\n" +
                    "            }\n" +
                    "        ]\n" +
                    "    }\n" +
                    "}";

                System.out.println("URL SATUSEHAT : " + link + "/Consent");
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
        // 11. SIMPAN KE DATABASE LOKAL
        // ==========================================
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_persetujuan_penolakan_tindakan (no_pernyataan, no_rawat, id_consent, id_composition, tgl_kirim) "
                + "values (?,?,?,?,now()) "
                + "on duplicate key update no_rawat=values(no_rawat), id_consent=values(id_consent), id_composition=values(id_composition), tgl_kirim=now()")) {
            ps.setString(1, noPernyataan);
            ps.setString(2, noRawat);
            ps.setString(3, idConsent.equals("") ? "-" : idConsent);
            ps.setString(4, idComposition);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_persetujuan_penolakan_tindakan: " + e);
        }

        hasil.sukses = true;
        hasil.idConsent = idConsent.equals("") ? "-" : idConsent;
        hasil.idComposition = idComposition;
        hasil.pesan = "Berhasil mengirim Dokumen " + jenisIc.title + " ke SATUSEHAT!\n"
                + "ID Composition: " + idComposition
                + (!hasil.idConsent.equals("-") ? ("\nID Consent: " + hasil.idConsent) : "");
        return hasil;
    }

    private String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private String cleanText(String s) {
        if (s == null) return "";
        return s.replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        String clean = cleanText(s);
        return clean.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String escapeJsonValue(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        String clean = cleanText(s);
        return clean.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String formatKonfirmasi(String konf) {
        if (konf == null) return "-";
        String k = konf.trim();
        if (k.equalsIgnoreCase("true") || k.equalsIgnoreCase("ya") || k.equalsIgnoreCase("1")) {
            return "Ya";
        } else if (k.equalsIgnoreCase("false") || k.equalsIgnoreCase("tidak") || k.equalsIgnoreCase("0")) {
            return "Tidak";
        }
        return k.equals("") ? "-" : k;
    }
}
