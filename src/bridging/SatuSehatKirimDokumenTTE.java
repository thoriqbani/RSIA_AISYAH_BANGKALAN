package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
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
 * Pengirim resource Pra-TTE SATUSEHAT (Use Case 51 Postman Collection v2, 19 Oktober 2026)
 * untuk dokumen RME Fasyankes (e..q) & dokumen Asuransi (01..04) yang belum memiliki dialog
 * sender terpisah.
 *
 * Mendukung:
 * - POST /Composition (16 tipe dokumen Composition Pra-TTE & Asuransi)
 * - POST /Observation (Perhitungan Cairan LOINC 104103-7 + 6 component LOINC)
 * - POST /Consent     (otomatis untuk dokumen yang mensyaratkan Consent)
 * - POST /RelatedPerson (opsional bila penanda/penerima informasi adalah Wali)
 *
 * Hasil ID disimpan ke {@code satu_sehat_tte_pra} (dan {@code satu_sehat_composition} untuk
 * Composition) agar otomatis terdeteksi di {@link satusehattte.DlgTTESatuSehat}.
 */
public class SatuSehatKirimDokumenTTE {

    public enum JenisDokumen {
        DNR("DNR", "Pernyataan DNR", "Composition",
                "http://terminology.kemkes.go.id", "dnr-doc", "Do Not Resuscitate Document",
                "Pernyataan Do Not Resuscitate (DNR)", "Pernyataan Do Not Resuscitate (DNR)",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "adr", "Advanced Care Directive",
                "http://terminology.hl7.org/CodeSystem/consentcategorycodes", "dnr", "Do Not Resuscitate",
                "permit", false),
        APS("APS", "Lembar Pasien Pulang APS", "Composition",
                "http://terminology.kemkes.go.id", "dama-doc", "Discharge Against Medical Advice Document",
                "Lembar Pasien Pulang APS", "Pernyataan Pulang Atas Permintaan Sendiri",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "treatment", "Treatment",
                "http://terminology.kemkes.go.id", "dama", "Discharge Against Medical Advice",
                "permit", false),
        PENGHENTIAN_TERAPI("PENGHENTIAN_TERAPI", "Penghentian / Penundaan Terapi Bantuan Hidup", "Composition",
                "http://terminology.kemkes.go.id", "term-susp-lst-doc",
                "Termination or Suspension of Life Support Therapy Document",
                "Pernyataan Penghentian atau Penundaan Terapi Bantuan Hidup",
                "Pernyataan Penghentian atau Penundaan Terapi Bantuan Hidup",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "adr", "Advanced Care Directive",
                "http://terminology.hl7.org/CodeSystem/consentcategorycodes", "hcd", "Health Care Directive",
                "permit", false),
        LAYANAN_JENAZAH("LAYANAN_JENAZAH", "Formulir Layanan Jenazah", "Composition",
                "http://terminology.kemkes.go.id", "mortuary-service-doc", "Mortuary Service Document",
                "Formulir Layanan Jenazah", "Persetujuan Layanan Jenazah",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "treatment", "Treatment",
                "http://loinc.org", "64293-4", "Procedure consent Document",
                "permit", false),
        LIMBAH_PATOLOGIS("LIMBAH_PATOLOGIS", "Serah Terima Limbah Patologis", "Composition",
                "http://terminology.kemkes.go.id", "pwh-doc", "Pathological Waste Handover Document",
                "Serah Terima Limbah Patologis", "Persetujuan Serah Terima Limbah Patologis",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "treatment", "Treatment",
                "http://loinc.org", "64293-4", "Procedure consent Document",
                "permit", false),
        AKHIR_HAYAT("AKHIR_HAYAT", "Pengkajian Pasien Menjelang Akhir Hayat", "Composition",
                "http://loinc.org", "85435-6", "Palliative care Note",
                "Pengkajian Pasien Menjelang Akhir Hayat", "Pengkajian Pasien Menjelang Akhir Hayat",
                false, "", "", "", "", "", "", "", false),
        KAMAR_PEMULIHAN("KAMAR_PEMULIHAN", "Catatan Kamar Pemulihan", "Composition",
                "http://loinc.org", "67860-7", "Postoperative evaluation and management note",
                "Catatan Kamar Pemulihan", "Catatan Kamar Pemulihan",
                false, "", "", "", "", "", "", "", false),
        SEDASI_ANESTESI("SEDASI_ANESTESI", "Catatan Sedasi dan Anestesi", "Composition",
                "http://loinc.org", "84061-1", "Anesthesiology Postoperative evaluation and management note",
                "Catatan Sedasi Anestesi", "Catatan Sedasi dan Anestesi",
                false, "", "", "", "", "", "", "", false),
        PERHITUNGAN_CAIRAN("PERHITUNGAN_CAIRAN", "Perhitungan Cairan", "Observation",
                "http://loinc.org", "104103-7", "Cumulative fluid balance",
                "Perhitungan Cairan", "Perhitungan Cairan",
                false, "", "", "", "", "", "", "", false),
        GRAFIK_INTENSIF("GRAFIK_INTENSIF", "Proof Grafik Intensif", "Composition",
                "http://loinc.org", "77440-6", "Critical care medicine Flowsheet",
                "Proof Grafik Intensif", "Proof Grafik Intensif",
                false, "", "", "", "", "", "", "", false),
        NAIK_KELAS("NAIK_KELAS", "Pernyataan Naik Kelas", "Composition",
                "http://terminology.kemkes.go.id", "upgrade-class-doc", "Upgrade Class Document",
                "Dokumen Pernyataan Naik Kelas", "Pernyataan Naik Kelas Perawatan",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "treatment", "Treatment",
                "http://terminology.kemkes.go.id", "upgrade-class", "Upgrade Class",
                "permit", false),
        KESANGGUPAN_BIAYA("KESANGGUPAN_BIAYA", "Pernyataan Kesanggupan Biaya", "Composition",
                "http://terminology.kemkes.go.id", "finance-doc", "Financial Responsibility Document",
                "Pernyataan Kesanggupan Biaya", "Pernyataan Kesanggupan Biaya",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "treatment", "Treatment",
                "http://terminology.kemkes.go.id", "finance", "Financial Responsibility Agreement",
                "permit", false),
        LEMBAR_EDUKASI("LEMBAR_EDUKASI", "Lembar Edukasi", "Composition",
                "http://loinc.org", "34895-3", "Education note",
                "Lembar Edukasi", "Lembar Edukasi Pasien Terintegrasi",
                false, "", "", "", "", "", "", "", false),
        ASURANSI_KUASA_MEDIK("ASURANSI_KUASA_MEDIK",
                "Asuransi - Surat Kuasa Pelepasan Informasi dan Data Medik", "Composition",
                "http://terminology.kemkes.go.id", "surat-pelepasan-informasi-medik",
                "Surat Kuasa Pelepasan Informasi dan Data Medik",
                "Surat Kuasa Pelepasan Informasi dan Data Medik",
                "Surat Kuasa Pelepasan Informasi dan Data Medik",
                true, "http://terminology.hl7.org/CodeSystem/consentscope", "patient-privacy", "Privacy Consent",
                "http://terminology.hl7.org/CodeSystem/consentcategorycodes", "npp", "Notice of Privacy Practices",
                "permit", true),
        ASURANSI_JAMINAN_AWAL("ASURANSI_JAMINAN_AWAL",
                "Asuransi - Surat Jaminan Awal", "Composition",
                "http://terminology.kemkes.go.id", "surat-jaminan-awal", "Surat Jaminan Awal",
                "Surat Jaminan Awal", "Surat Jaminan Awal",
                false, "", "", "", "", "", "", "", true),
        ASURANSI_JAMINAN_AKHIR("ASURANSI_JAMINAN_AKHIR",
                "Asuransi - Surat Jaminan Akhir", "Composition",
                "http://terminology.kemkes.go.id", "surat-jaminan-akhir", "Surat Jaminan Akhir",
                "Surat Jaminan Akhir", "Surat Jaminan Akhir",
                false, "", "", "", "", "", "", "", true),
        ASURANSI_EXCESS("ASURANSI_EXCESS",
                "Asuransi - Surat Pernyataan Excess", "Composition",
                "http://terminology.kemkes.go.id", "surat-pernyataan-excess", "Surat Pernyataan Excess",
                "Surat Pernyataan Excess", "Surat Pernyataan Excess",
                false, "", "", "", "", "", "", "", true);

        public final String kode;
        public final String label;
        public final String resourceType;
        public final String codingSystem;
        public final String codingCode;
        public final String codingDisplay;
        public final String title;
        public final String sectionTitle;
        public final boolean butuhConsent;
        public final String scopeSystem;
        public final String scopeCode;
        public final String scopeDisplay;
        public final String catSystem;
        public final String catCode;
        public final String catDisplay;
        public final String provisionType;
        public final boolean asuransi;

        JenisDokumen(String kode, String label, String resourceType,
                String codingSystem, String codingCode, String codingDisplay,
                String title, String sectionTitle, boolean butuhConsent,
                String scopeSystem, String scopeCode, String scopeDisplay,
                String catSystem, String catCode, String catDisplay,
                String provisionType, boolean asuransi) {
            this.kode = kode;
            this.label = label;
            this.resourceType = resourceType;
            this.codingSystem = codingSystem;
            this.codingCode = codingCode;
            this.codingDisplay = codingDisplay;
            this.title = title;
            this.sectionTitle = sectionTitle;
            this.butuhConsent = butuhConsent;
            this.scopeSystem = scopeSystem;
            this.scopeCode = scopeCode;
            this.scopeDisplay = scopeDisplay;
            this.catSystem = catSystem;
            this.catCode = catCode;
            this.catDisplay = catDisplay;
            this.provisionType = provisionType;
            this.asuransi = asuransi;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Data pengisi opsional untuk Wali (RelatedPerson), Asuransi, dan Perhitungan Cairan. */
    public static class InputDokumen {
        public String noRawat = "";
        public String noDokumen = "";
        public String narasiTeks = "";
        public String kdDokterAtauNip = "";
        public String namaWali = "";
        public String nikWali = "";
        public String jkWali = "female";
        public String tglLahirWali = "";
        public String hpWali = "";
        public String alamatWali = "";
        public String orgIdAsuransi = "";
        public String orgNamaAsuransi = "";
        public boolean ditemukanDataLokal = false;
        // Nilai perhitungan cairan (Observation 104103-7) dalam mL
        public double intakeEnteral = 0;
        public double intakeIv = 0;
        public double outputUrine = 0;
        public double outputStool = 0;
        public double outputEmesis = 0;
        public double outputLain = 0;
        public double balanceTotal = 0;
    }

    /** Ringkasan satu baris dokumen lokal untuk tabel pilihan di {@link DlgSatuSehatPraTTE}. */
    public static class BarisDokumenLokal {
        public String noDokumen = "";
        public String noRawat = "";
        public String noRm = "";
        public String nmPasien = "";
        public String tanggal = "";
        public String petugas = "";
        public String ringkasan = "";
        public String idEncounter = "";
        public String idResource = "";
        public String idConsent = "";
        public String statusTte = "";
    }

    public static class ResponKirim {
        public boolean sukses = false;
        public String idResource = "";
        public String idConsent = "";
        public String idRelatedPerson = "";
        public String pesan = "";
    }

    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekNik = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();
    private static volatile boolean tabelDicek = false;

    /** Siapkan pratinjau InputDokumen yang ditarik otomatis dari tabel RME/Surat lokal bila tersedia. */
    public InputDokumen muatDataAwal(String noRawat, JenisDokumen jenis) {
        return muatDataAwal(noRawat, jenis, true);
    }

    /**
     * Siapkan pratinjau InputDokumen dari tabel RME/Surat lokal.
     * Bila {@code izinkanTemplateFallback} bernilai false dan data lokal tidak ditemukan,
     * narasi tidak diisi template generik dan {@code ditemukanDataLokal} tetap false.
     */
    public InputDokumen muatDataAwal(String noRawat, JenisDokumen jenis, boolean izinkanTemplateFallback) {
        InputDokumen in = new InputDokumen();
        in.noRawat = nz(noRawat);
        String nmRs = namaRumahSakit();
        String[] psData = infoPasien(in.noRawat);
        String nmPasien = psData[1];
        String tglLahirPasien = psData[3];
        String alamatPasien = psData[4];
        String tglReg = psData[5];

        switch (jenis) {
            case DNR:
                muatDnr(in, nmPasien);
                break;
            case APS:
                muatAps(in, nmPasien);
                break;
            case PENGHENTIAN_TERAPI:
                muatPenundaanTerapi(in, nmPasien);
                break;
            case LAYANAN_JENAZAH:
                muatLayananJenazah(in, nmPasien);
                break;
            case LIMBAH_PATOLOGIS:
                muatLimbahPatologis(in, nmPasien);
                break;
            case AKHIR_HAYAT:
                muatAkhirHayat(in, nmPasien);
                break;
            case KAMAR_PEMULIHAN:
                muatAldrette(in, nmPasien);
                break;
            case SEDASI_ANESTESI:
                muatSedasiAnestesi(in, nmPasien);
                break;
            case PERHITUNGAN_CAIRAN:
                muatCairan(in, nmPasien);
                break;
            case GRAFIK_INTENSIF:
                muatGrafikIcu(in, nmPasien);
                break;
            case NAIK_KELAS:
                muatNaikKelas(in, nmPasien);
                break;
            case KESANGGUPAN_BIAYA:
                muatKesanggupanBiaya(in, nmPasien);
                break;
            case LEMBAR_EDUKASI:
                muatEdukasi(in, nmPasien);
                break;
            default:
                break;
        }

        if (jenis.asuransi) {
            isiDefaultAsuransi(in);
        }
        if (in.kdDokterAtauNip.equals("")) {
            in.kdDokterAtauNip = cariDokterUtama(in.noRawat);
        }
        if (in.noDokumen.equals("")) {
            in.noDokumen = in.noRawat;
        }
        if (in.narasiTeks.equals("") && (izinkanTemplateFallback || !punyaTabelLokal(jenis))) {
            in.narasiTeks = templateDefaultNarasi(jenis, nmRs, nmPasien, tglLahirPasien, alamatPasien, tglReg);
        }
        return in;
    }

    /** Tarik satu record lokal spesifik berdasarkan pasangan (noRawat, noDokumen). */
    public InputDokumen muatDataByKunci(JenisDokumen jenis, String noRawat, String noDokumen) {
        String nr = nz(noRawat);
        String nd = nz(noDokumen);
        InputDokumen in = null;
        switch (jenis) {
            case DNR:
                if (!nd.equals("")) {
                    in = muatDnrByNoPernyataan(nd);
                }
                break;
            case APS:
                if (!nd.equals("")) {
                    in = muatApsByNoSurat(nd);
                }
                break;
            case PENGHENTIAN_TERAPI:
                if (!nd.equals("")) {
                    in = muatPenundaanTerapiByNoSurat(nd);
                }
                break;
            case LAYANAN_JENAZAH:
                if (!nd.equals("")) {
                    in = muatLayananJenazahByKey(nr, nd);
                }
                break;
            case LIMBAH_PATOLOGIS:
                if (!nd.equals("")) {
                    in = muatLimbahPatologisByNoPernyataan(nd);
                }
                break;
            case AKHIR_HAYAT:
                if (!nd.equals("")) {
                    in = muatAkhirHayatByTanggal(nr, nd);
                }
                break;
            case KAMAR_PEMULIHAN:
                if (!nd.equals("")) {
                    in = muatAldretteByTanggal(nr, nd);
                }
                break;
            case SEDASI_ANESTESI:
                if (!nd.equals("")) {
                    in = muatSedasiAnestesiByTanggal(nr, nd);
                }
                break;
            case PERHITUNGAN_CAIRAN:
                if (!nd.equals("")) {
                    in = muatCairanByWaktu(nr, nd);
                }
                break;
            case GRAFIK_INTENSIF:
                if (!nd.equals("")) {
                    in = muatGrafikIcuByWaktu(nr, nd);
                }
                break;
            case NAIK_KELAS:
                if (!nd.equals("")) {
                    in = muatNaikKelasByNoSurat(nd);
                }
                break;
            case KESANGGUPAN_BIAYA:
                if (!nd.equals("")) {
                    in = muatKesanggupanBiayaByNoSurat(nd);
                }
                break;
            case LEMBAR_EDUKASI:
                if (!nd.equals("")) {
                    in = muatEdukasiByTanggal(nr, nd);
                }
                break;
            default:
                break;
        }
        if (in != null) {
            if (in.kdDokterAtauNip.equals("")) {
                in.kdDokterAtauNip = cariDokterUtama(in.noRawat);
            }
            if (in.noDokumen.equals("")) {
                in.noDokumen = in.noRawat;
            }
            return in;
        }
        return muatDataAwal(nr, jenis, true);
    }

    /** True bila jenis dokumen memiliki tabel surat/RME lokal khusus untuk ditarik otomatis. */
    public boolean punyaTabelLokal(JenisDokumen jenis) {
        if (jenis == null) return false;
        switch (jenis) {
            case DNR:
            case APS:
            case PENGHENTIAN_TERAPI:
            case LAYANAN_JENAZAH:
            case LIMBAH_PATOLOGIS:
            case AKHIR_HAYAT:
            case KAMAR_PEMULIHAN:
            case SEDASI_ANESTESI:
            case PERHITUNGAN_CAIRAN:
            case GRAFIK_INTENSIF:
            case NAIK_KELAS:
            case KESANGGUPAN_BIAYA:
            case LEMBAR_EDUKASI:
                return true;
            default:
                return false;
        }
    }

    /**
     * Ambil daftar data pasien yang benar-benar memiliki record dokumen lokal untuk {@code jenis}
     * (atau daftar kunjungan ber-Encounter untuk jenis yang belum memiliki tabel lokal khusus).
     */
    public java.util.List<BarisDokumenLokal> daftarDataLokal(JenisDokumen jenis, String tglDari, String tglSampai, String kataKunci) {
        java.util.List<BarisDokumenLokal> hasil = new java.util.ArrayList<>();
        if (jenis == null) {
            return hasil;
        }
        String dari = nz(tglDari);
        String sampai = nz(tglSampai);
        String cari = nz(kataKunci);
        String filterCari = cari.equals("") ? "" :
                " and (r.no_rawat like ? or p.no_rkm_medis like ? or p.nm_pasien like ? or doc_key like ? or doc_petugas like ?) ";
        String subSelect;
        boolean dateTimeRange = false;

        switch (jenis) {
            case DNR:
                dateTimeRange = true;
                subSelect = "select s.no_pernyataan as doc_key, s.no_rawat, s.tanggal as doc_tgl, "
                        + "ifnull(d.nm_dokter, ifnull(pt.nama,'')) as doc_petugas, "
                        + "concat('Pembuat: ', ifnull(s.pembuat_pernyataan,'-'), ' (', ifnull(s.hubungan_pembuat_pernyataan,'-'), ')') as doc_ringkasan "
                        + "from surat_penolakan_resusitasi s "
                        + "left join dokter d on d.kd_dokter=s.kd_dokter "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case APS:
                subSelect = "select s.no_surat as doc_key, s.no_rawat, s.tgl_pulang as doc_tgl, "
                        + "ifnull(pt.nama,'') as doc_petugas, "
                        + "concat('PJ: ', ifnull(s.nama_pj,'-'), ' (', ifnull(s.hubungan,'-'), ')') as doc_ringkasan "
                        + "from surat_pulang_atas_permintaan_sendiri s "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tgl_pulang between ? and ?";
                break;
            case PENGHENTIAN_TERAPI:
                dateTimeRange = true;
                subSelect = "select s.no_surat as doc_key, s.no_rawat, s.tanggal as doc_tgl, "
                        + "ifnull(d.nm_dokter, ifnull(pt.nama,'')) as doc_petugas, "
                        + "concat('PJ: ', ifnull(s.nama_pj,'-'), ' | ', ifnull(s.pelayanan_dilakukan,'-')) as doc_ringkasan "
                        + "from persetujuan_penundaan_pelayanan s "
                        + "left join dokter d on d.kd_dokter=s.kd_dokter "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case LAYANAN_JENAZAH:
                subSelect = "select pm.no_rkm_medis as doc_key, "
                        + "(select r2.no_rawat from reg_periksa r2 "
                        + " left join satu_sehat_encounter se2 on se2.no_rawat=r2.no_rawat "
                        + " and ifnull(se2.id_encounter,'')<>'' and se2.id_encounter<>'-' "
                        + " where r2.no_rkm_medis=pm.no_rkm_medis "
                        + " order by (se2.id_encounter is not null) desc, r2.tgl_registrasi desc, r2.jam_reg desc limit 1) as no_rawat, "
                        + "concat(pm.tanggal,' ',ifnull(pm.jam,'00:00:00')) as doc_tgl, "
                        + "ifnull(d.nm_dokter,'') as doc_petugas, "
                        + "concat('Meninggal: ', ifnull(pm.temp_meninggal,'-'), ' | ', ifnull(pm.keterangan,'-')) as doc_ringkasan "
                        + "from pasien_mati pm "
                        + "left join dokter d on d.kd_dokter=pm.kd_dokter "
                        + "where pm.tanggal between ? and ?";
                break;
            case LIMBAH_PATOLOGIS:
                subSelect = "select s.no_pernyataan as doc_key, s.no_rawat, s.tanggal as doc_tgl, "
                        + "ifnull(pt.nama,'') as doc_petugas, "
                        + "concat(ifnull(s.jenis_barang,'-'), ' | Penerima: ', ifnull(s.nama_pj,'-')) as doc_ringkasan "
                        + "from surat_serah_terima_barang_anggota_tubuh s "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case AKHIR_HAYAT:
                dateTimeRange = true;
                subSelect = "select date_format(a.tanggal,'%Y-%m-%d %H:%i:%s') as doc_key, a.no_rawat, "
                        + "date_format(a.tanggal,'%Y-%m-%d %H:%i:%s') as doc_tgl, "
                        + "ifnull(pg.nama, ifnull(pt.nama,'')) as doc_petugas, "
                        + "concat('Caregiver: ', ifnull(a.caregiver,'-'), ' | ', ifnull(a.keputusan_asuhan,'-')) as doc_ringkasan "
                        + "from asesmen_akhir_kehidupan_terminal a "
                        + "left join pegawai pg on pg.nik=a.nip "
                        + "left join petugas pt on pt.nip=a.nip "
                        + "where a.tanggal between ? and ?";
                break;
            case KAMAR_PEMULIHAN:
                dateTimeRange = true;
                subSelect = "select date_format(s.tanggal,'%Y-%m-%d %H:%i:%s') as doc_key, s.no_rawat, "
                        + "date_format(s.tanggal,'%Y-%m-%d %H:%i:%s') as doc_tgl, "
                        + "ifnull(d.nm_dokter, ifnull(pt.nama,'')) as doc_petugas, "
                        + "concat('Skor Aldrette: ', ifnull(s.penilaian_totalnilai,'-'), ' | ', ifnull(s.keluar,'-')) as doc_ringkasan "
                        + "from skor_aldrette_pasca_anestesi s "
                        + "left join dokter d on d.kd_dokter=s.kd_dokter "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case SEDASI_ANESTESI:
                dateTimeRange = true;
                subSelect = "select date_format(s.tanggal,'%Y-%m-%d %H:%i:%s') as doc_key, s.no_rawat, "
                        + "date_format(s.tanggal,'%Y-%m-%d %H:%i:%s') as doc_tgl, "
                        + "ifnull(d.nm_dokter, ifnull(pt.nama,'')) as doc_petugas, "
                        + "concat(ifnull(s.tindakan_jenis_pembedahan,'-'), ' | ASA: ', ifnull(s.status_fisik_asa,'-')) as doc_ringkasan "
                        + "from catatan_anestesi_sedasi s "
                        + "left join dokter d on d.kd_dokter=s.kd_dokter_anestesi "
                        + "left join petugas pt on pt.nip=s.nip_perawat_anestesi "
                        + "where s.tanggal between ? and ?";
                break;
            case PERHITUNGAN_CAIRAN:
                subSelect = "select concat(c.tgl_perawatan,' ',c.jam_rawat) as doc_key, c.no_rawat, "
                        + "concat(c.tgl_perawatan,' ',c.jam_rawat) as doc_tgl, "
                        + "ifnull(pt.nama, ifnull(pg.nama,'')) as doc_petugas, "
                        + "concat('Balance: ', ifnull(c.keseimbangan,'0'), ' mL | Urine: ', ifnull(c.urine,'0'), ' mL') as doc_ringkasan "
                        + "from catatan_keseimbangan_cairan c "
                        + "left join petugas pt on pt.nip=c.nip "
                        + "left join pegawai pg on pg.nik=c.nip "
                        + "where c.tgl_perawatan between ? and ?";
                break;
            case GRAFIK_INTENSIF:
                subSelect = "select concat(i.tgl_perawatan,' ',i.jam_rawat) as doc_key, i.no_rawat, "
                        + "concat(i.tgl_perawatan,' ',i.jam_rawat) as doc_tgl, "
                        + "ifnull(pt.nama, ifnull(pg.nama,'')) as doc_petugas, "
                        + "concat('Dx: ', ifnull(i.dx_medis,'-')) as doc_ringkasan "
                        + "from catatan_observasi_icu i "
                        + "left join petugas pt on pt.nip=i.nip "
                        + "left join pegawai pg on pg.nik=i.nip "
                        + "where i.tgl_perawatan between ? and ?";
                break;
            case NAIK_KELAS:
                subSelect = "select s.no_surat as doc_key, s.no_rawat, s.tanggal as doc_tgl, "
                        + "ifnull(pt.nama,'') as doc_petugas, "
                        + "concat('Hak: ', ifnull(s.hak_kelas,'-'), ' -> Kelas: ', ifnull(s.kelas,'-'), "
                        + "if(ifnull(s.ruang,'')='','',concat(' (',s.ruang,')')), ' | PJ: ', ifnull(s.nama_pj,'-')) as doc_ringkasan "
                        + "from surat_persetujuan_rawat_inap s "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case KESANGGUPAN_BIAYA:
                subSelect = "select s.no_surat as doc_key, s.no_rawat, s.tanggal as doc_tgl, "
                        + "ifnull(pt.nama,'') as doc_petugas, "
                        + "concat('PJ: ', ifnull(s.nama_pj,'-'), ' (', ifnull(s.hubungan,'-'), ') | Pasien Umum') as doc_ringkasan "
                        + "from surat_pernyataan_pasien_umum s "
                        + "left join petugas pt on pt.nip=s.nip "
                        + "where s.tanggal between ? and ?";
                break;
            case LEMBAR_EDUKASI:
                dateTimeRange = true;
                subSelect = "select date_format(e.tanggal,'%Y-%m-%d %H:%i:%s') as doc_key, e.no_rawat, "
                        + "date_format(e.tanggal,'%Y-%m-%d %H:%i:%s') as doc_tgl, "
                        + "ifnull(pg.nama,'') as doc_petugas, "
                        + "concat(ifnull(e.materi_edukasi,'-'), ' (', ifnull(e.diberikan_pada,'-'), ')') as doc_ringkasan "
                        + "from pelaksanaan_informasi_edukasi e "
                        + "left join pegawai pg on pg.nik=e.nik "
                        + "where e.tanggal between ? and ?";
                break;
            default:
                subSelect = "select rp.no_rawat as doc_key, rp.no_rawat, concat(rp.tgl_registrasi,' ',rp.jam_reg) as doc_tgl, "
                        + "ifnull(dr.nm_dokter,'') as doc_petugas, "
                        + "concat('Penjamin: ', ifnull(pj.png_jawab,'-'), ' (Input manual)') as doc_ringkasan "
                        + "from reg_periksa rp "
                        + "inner join satu_sehat_encounter se2 on se2.no_rawat=rp.no_rawat and ifnull(se2.id_encounter,'')<>'' and se2.id_encounter<>'-' "
                        + "left join dokter dr on dr.kd_dokter=rp.kd_dokter "
                        + "left join penjab pj on pj.kd_pj=rp.kd_pj "
                        + "where rp.tgl_registrasi between ? and ?";
                break;
        }

        String sql = "select src.doc_key, src.no_rawat, r.no_rkm_medis, p.nm_pasien, src.doc_tgl, "
                + "src.doc_petugas, src.doc_ringkasan, "
                + "ifnull(se.id_encounter,'') as id_encounter, "
                + "ifnull(nullif(tp.id_resource,''),'') as id_resource, "
                + "ifnull(nullif(tp.id_consent,''),'') as id_consent, "
                + "ifnull((select sp.status_tte from satu_sehat_provenance sp "
                + "        where sp.no_rawat=src.no_rawat "
                + "        and sp.target_ref=concat(tp.resource_type, '/', tp.id_resource) "
                + "        order by sp.updated_at desc limit 1), '') as status_tte "
                + "from (" + subSelect + ") src "
                + "join reg_periksa r on r.no_rawat=src.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join satu_sehat_encounter se on se.no_rawat=src.no_rawat "
                + "left join satu_sehat_tte_pra tp on tp.no_rawat=src.no_rawat and tp.kode_jenis=? and tp.no_dokumen=src.doc_key "
                + "where 1=1 "
                + filterCari.replace("doc_key", "src.doc_key").replace("doc_petugas", "src.doc_petugas")
                + "order by src.doc_tgl desc limit 500";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            ps.setString(idx++, dateTimeRange ? (dari + " 00:00:00") : dari);
            ps.setString(idx++, dateTimeRange ? (sampai + " 23:59:59") : sampai);
            ps.setString(idx++, jenis.kode);
            if (!cari.equals("")) {
                String like = "%" + cari + "%";
                ps.setString(idx++, like);
                ps.setString(idx++, like);
                ps.setString(idx++, like);
                ps.setString(idx++, like);
                ps.setString(idx++, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BarisDokumenLokal b = new BarisDokumenLokal();
                    b.noDokumen = nz(rs.getString("doc_key"));
                    b.noRawat = nz(rs.getString("no_rawat"));
                    b.noRm = nz(rs.getString("no_rkm_medis"));
                    b.nmPasien = nz(rs.getString("nm_pasien"));
                    b.tanggal = nz(rs.getString("doc_tgl"));
                    b.petugas = nz(rs.getString("doc_petugas"));
                    b.ringkasan = nz(rs.getString("doc_ringkasan"));
                    b.idEncounter = nz(rs.getString("id_encounter"));
                    b.idResource = nz(rs.getString("id_resource"));
                    b.idConsent = nz(rs.getString("id_consent"));
                    b.statusTte = nz(rs.getString("status_tte"));
                    hasil.add(b);
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi daftarDataLokal (" + jenis.kode + ") : " + e.getMessage());
        }
        return hasil;
    }

    public ResponKirim kirim(JenisDokumen jenis, InputDokumen input) {
        ResponKirim hasil = new ResponKirim();
        if (input == null || nz(input.noRawat).equals("")) {
            hasil.pesan = "No. Rawat wajib diisi.";
            return hasil;
        }
        String noRawat = nz(input.noRawat);
        String noDok = nz(input.noDokumen).equals("") ? noRawat : nz(input.noDokumen);

        String[] psInfo = infoPasien(noRawat);
        String noRm = psInfo[0];
        String nmPasien = psInfo[1];
        String ktpPasien = psInfo[2];
        String kdPoli = psInfo[6];
        String nmPoli = psInfo[7];
        if (noRm.equals("")) {
            hasil.pesan = "Data registrasi pasien tidak ditemukan untuk No. Rawat: " + noRawat;
            return hasil;
        }

        String idEncounter = Sequel.cariIsi(
                "select id_encounter from satu_sehat_encounter where no_rawat=? and ifnull(id_encounter,'')<>'' and id_encounter<>'-' limit 1",
                noRawat);
        if (idEncounter.equals("")) {
            hasil.pesan = "Encounter belum terkirim ke SATUSEHAT untuk No. Rawat: " + noRawat;
            return hasil;
        }

        String idPasien = Sequel.cariIsi(
                "select id_pasien from satu_sehat_pasien where no_rkm_medis=? and ifnull(id_pasien,'')<>'' limit 1",
                noRm);
        if (idPasien.equals("") && !ktpPasien.equals("")) {
            idPasien = nz(cekNik.tampilIDPasien(ktpPasien));
        }
        if (idPasien.equals("")) {
            hasil.pesan = "IHS Patient belum ditemukan untuk pasien " + nmPasien + " (NIK: " + ktpPasien + ").";
            return hasil;
        }

        String idOrg = "";
        try {
            idOrg = nz(koneksiDB.IDSATUSEHAT());
        } catch (Exception e) {
            // abaikan
        }
        if (idOrg.equals("")) {
            hasil.pesan = "Organization ID SATUSEHAT belum dikonfigurasi.";
            return hasil;
        }
        String nmRs = namaRumahSakit();

        // Resolusi praktisi (dokter/petugas)
        String kdPeg = nz(input.kdDokterAtauNip).equals("") ? cariDokterUtama(noRawat) : nz(input.kdDokterAtauNip);
        String[] peg = infoPegawai(kdPeg);
        String nmPract = peg[0];
        String ktpPract = peg[1];
        String idPract = ktpPract.equals("") ? "" : nz(cekNik.tampilIDParktisi(ktpPract));
        if (idPract.equals("") && !(jenis.asuransi && jenis != JenisDokumen.ASURANSI_KUASA_MEDIK)) {
            hasil.pesan = "IHS Practitioner untuk " + (nmPract.equals("") ? kdPeg : nmPract)
                    + " belum ditemukan (NIK: " + ktpPract + ").";
            return hasil;
        }

        String link;
        String token;
        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
            token = api.TokenSatuSehat();
        } catch (Exception e) {
            hasil.pesan = "Gagal mengambil konfigurasi/token SATUSEHAT: " + e.getMessage();
            return hasil;
        }

        Date now = new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        String tglIso = sdf.format(now);

        // 1. Cek apakah sudah pernah dikirim di satu_sehat_tte_pra (idempoten)
        String existingResource = "";
        String existingConsent = "";
        String existingRelatedPerson = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(id_resource,'') as id_resource, ifnull(id_consent,'') as id_consent, "
                + "ifnull(id_related_person,'') as id_related_person "
                + "from satu_sehat_tte_pra where no_rawat=? and kode_jenis=? and no_dokumen=? limit 1")) {
            ps.setString(1, noRawat);
            ps.setString(2, jenis.kode);
            ps.setString(3, noDok);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingResource = nz(rs.getString("id_resource"));
                    existingConsent = nz(rs.getString("id_consent"));
                    existingRelatedPerson = nz(rs.getString("id_related_person"));
                }
            }
        } catch (Exception ignored) {}

        // 2. Opsional: POST /RelatedPerson jika data wali diisi dan belum ada
        String idRelatedPerson = existingRelatedPerson;
        if (idRelatedPerson.equals("") && !bersihDash(input.nikWali).equals("") && !bersihDash(input.namaWali).equals("")) {
            try {
                idRelatedPerson = kirimRelatedPerson(link, token, idPasien, input);
            } catch (Exception ex) {
                hasil.pesan = "Gagal kirim RelatedPerson Wali: " + ex.getMessage();
                return hasil;
            }
        }

        // 3. POST resource utama (Observation atau Composition) jika belum ada
        String idResource = existingResource;
        if (idResource.equals("") || idResource.equals("-")) {
            idResource = "";
            try {
                ObjectNode body = jenis.resourceType.equals("Observation")
                        ? bangunObservationCairan(idPasien, idPract, idEncounter, tglIso, input)
                        : bangunComposition(jenis, idPasien, nmPasien, idEncounter, idPract, nmPract,
                                idOrg, nmRs, tglIso, input);
                JsonNode resp = postFhir(link + "/" + jenis.resourceType, token, body);
                idResource = nz(resp.path("id").asText());
                if (idResource.equals("")) {
                    hasil.pesan = "SATUSEHAT tidak mengembalikan ID " + jenis.resourceType + ".";
                    return hasil;
                }
            } catch (HttpStatusCodeException ex) {
                hasil.pesan = "Gagal kirim " + jenis.resourceType + " (" + ex.getStatusCode() + "):\n"
                        + ex.getResponseBodyAsString();
                return hasil;
            } catch (Exception ex) {
                hasil.pesan = "Gagal kirim " + jenis.resourceType + ": " + ex.getMessage();
                return hasil;
            }
        }

        // 4. Jika Composition, arsipkan juga ke satu_sehat_composition agar konsisten
        if (jenis.resourceType.equals("Composition")) {
            simpanCompositionLokal(noRawat, idResource, jenis);
        }

        // 5. Opsional: POST /Consent jika dokumen berpasangan dengan Consent dan belum ada
        String idConsent = existingConsent;
        if (jenis.butuhConsent && (idConsent.equals("") || idConsent.equals("-"))) {
            try {
                String idOrgKlinik = "";
                if (!kdPoli.equals("")) {
                    idOrgKlinik = nz(Sequel.cariIsi(
                            "select id_lokasi_satusehat from maping_poli_bpjs where kd_poli_rs='" + kdPoli + "' limit 1"));
                }
                if (idOrgKlinik.equals("")) {
                    idOrgKlinik = idOrg;
                }
                String recipientRef = (jenis.asuransi && !nz(input.orgIdAsuransi).equals(""))
                        ? ("Organization/" + nz(input.orgIdAsuransi))
                        : ("Organization/" + idOrgKlinik);
                String recipientDisp = (jenis.asuransi && !nz(input.orgNamaAsuransi).equals(""))
                        ? nz(input.orgNamaAsuransi)
                        : (nmPoli.equals("") ? nmRs : nmPoli);
                ObjectNode consentBody = bangunConsent(jenis, idPasien, nmPasien, idRelatedPerson,
                        nz(input.namaWali), idEncounter, noRawat, idOrg, nmRs,
                        recipientRef, recipientDisp, now, sdf);
                JsonNode respConsent = postFhir(link + "/Consent", token, consentBody);
                idConsent = nz(respConsent.path("id").asText());
            } catch (Exception ex) {
                hasil.pesan = jenis.resourceType + " berhasil (" + idResource
                        + "), namun gagal kirim Consent: " + ex.getMessage();
            }
        }

        // 5. Tentukan signer default untuk TTE (Practitioner atau Organization Asuransi)
        String signerType = "Practitioner";
        String signerId = idPract;
        String namaPenanda = nmPract;
        if (jenis.asuransi && jenis != JenisDokumen.ASURANSI_KUASA_MEDIK && !nz(input.orgIdAsuransi).equals("")) {
            signerType = "Organization";
            signerId = nz(input.orgIdAsuransi);
            namaPenanda = nz(input.orgNamaAsuransi).equals("") ? "Asuransi" : nz(input.orgNamaAsuransi);
        }

        simpanPraLokal(noRawat, jenis.kode, noDok, jenis.resourceType, idResource,
                idConsent, idRelatedPerson, idPract, namaPenanda, signerType, signerId);

        hasil.sukses = true;
        hasil.idResource = idResource;
        hasil.idConsent = idConsent;
        hasil.idRelatedPerson = idRelatedPerson;
        hasil.pesan = "Berhasil mengirim " + jenis.label + " ke SATUSEHAT!\n"
                + "ID " + jenis.resourceType + ": " + idResource
                + (!idConsent.equals("") ? ("\nID Consent: " + idConsent) : "")
                + (!idRelatedPerson.equals("") ? ("\nID RelatedPerson: " + idRelatedPerson) : "");
        return hasil;
    }

    private ObjectNode bangunComposition(JenisDokumen jenis, String idPasien, String nmPasien,
            String idEncounter, String idPract, String nmPract, String idOrg, String nmRs,
            String tglIso, InputDokumen input) {
        ObjectNode comp = mapper.createObjectNode();
        comp.put("resourceType", "Composition");
        comp.put("status", "final");

        ObjectNode typeCoding = comp.putObject("type").putArray("coding").addObject();
        typeCoding.put("system", jenis.codingSystem);
        typeCoding.put("code", jenis.codingCode);
        typeCoding.put("display", jenis.codingDisplay);

        ObjectNode subj = comp.putObject("subject");
        subj.put("reference", "Patient/" + idPasien);
        subj.put("display", nmPasien);

        comp.putObject("encounter").put("reference", "Encounter/" + idEncounter);
        comp.put("date", tglIso);

        ArrayNode authors = comp.putArray("author");
        if (jenis.asuransi && jenis != JenisDokumen.ASURANSI_KUASA_MEDIK && !nz(input.orgIdAsuransi).equals("")) {
            ObjectNode au = authors.addObject();
            au.put("reference", "Organization/" + nz(input.orgIdAsuransi));
            au.put("display", nz(input.orgNamaAsuransi).equals("") ? "Asuransi" : nz(input.orgNamaAsuransi));
        } else {
            ObjectNode au = authors.addObject();
            au.put("reference", "Practitioner/" + idPract);
            au.put("display", nmPract);
        }

        comp.put("title", jenis.title);

        ArrayNode attesters = comp.putArray("attester");
        ObjectNode att = attesters.addObject();
        att.put("mode", "legal");
        att.put("time", tglIso);
        ObjectNode party = att.putObject("party");
        if (!idPract.equals("")) {
            party.put("reference", "Practitioner/" + idPract);
        }
        party.put("display", nmPract.equals("") ? "Validator" : nmPract);

        comp.putObject("custodian").put("reference", "Organization/" + idOrg);

        ArrayNode sections = comp.putArray("section");
        ObjectNode sec = sections.addObject();
        sec.put("title", jenis.sectionTitle);
        ObjectNode text = sec.putObject("text");
        text.put("status", "generated");
        text.put("div", toXhtmlDiv(input.narasiTeks));
        return comp;
    }

    private ObjectNode bangunObservationCairan(String idPasien, String idPract, String idEncounter,
            String tglIso, InputDokumen in) {
        ObjectNode obs = mapper.createObjectNode();
        obs.put("resourceType", "Observation");
        obs.put("status", "final");

        ObjectNode catCoding = obs.putArray("category").addObject().putArray("coding").addObject();
        catCoding.put("system", "http://terminology.hl7.org/CodeSystem/observation-category");
        catCoding.put("code", "vital-signs");
        catCoding.put("display", "Vital Signs");

        ObjectNode codeCoding = obs.putObject("code").putArray("coding").addObject();
        codeCoding.put("system", "http://loinc.org");
        codeCoding.put("code", "104103-7");
        codeCoding.put("display", "Cumulative fluid balance");

        obs.putObject("subject").put("reference", "Patient/" + idPasien);
        obs.putArray("performer").addObject().put("reference", "Practitioner/" + idPract);
        obs.putObject("encounter").put("reference", "Encounter/" + idEncounter);
        obs.put("effectiveDateTime", tglIso);
        obs.put("issued", tglIso);

        ArrayNode comps = obs.putArray("component");
        tambahKomponenCairan(comps, "8953-2", "Fluid intake enteral tube Measured", in.intakeEnteral);
        tambahKomponenCairan(comps, "8975-5", "Fluid intake intravascular Measured", in.intakeIv);
        tambahKomponenCairan(comps, "9187-6", "Urine output", in.outputUrine);
        tambahKomponenCairan(comps, "9217-1", "Output.stool [Volume]", in.outputStool);
        tambahKomponenCairan(comps, "9137-1", "Fluid output emesis", in.outputEmesis);
        tambahKomponenCairan(comps, "9161-1", "Fluid output miscellaneous Measured", in.outputLain);

        double total = in.balanceTotal;
        if (total == 0 && (in.intakeEnteral + in.intakeIv + in.outputUrine + in.outputStool + in.outputEmesis + in.outputLain) != 0) {
            total = (in.intakeEnteral + in.intakeIv) - (in.outputUrine + in.outputStool + in.outputEmesis + in.outputLain);
        }
        ObjectNode vq = obs.putObject("valueQuantity");
        vq.put("value", total);
        vq.put("unit", "mL");
        vq.put("system", "http://unitsofmeasure.org");
        vq.put("code", "mL");
        return obs;
    }

    private void tambahKomponenCairan(ArrayNode comps, String loinc, String display, double nilai) {
        ObjectNode c = comps.addObject();
        ObjectNode cc = c.putObject("code").putArray("coding").addObject();
        cc.put("system", "http://loinc.org");
        cc.put("code", loinc);
        cc.put("display", display);
        ObjectNode vq = c.putObject("valueQuantity");
        vq.put("value", nilai);
        vq.put("unit", "mL");
        vq.put("system", "http://unitsofmeasure.org");
        vq.put("code", "mL");
    }

    private ObjectNode bangunConsent(JenisDokumen jenis, String idPasien, String nmPasien,
            String idRelatedPerson, String nmWali, String idEncounter, String noRawat,
            String idOrg, String nmRs, String recipientRef, String recipientDisp,
            Date now, SimpleDateFormat sdf) {
        String tglIso = sdf.format(now);
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_YEAR, 7);
        String tglEnd = sdf.format(cal.getTime());

        cal.setTime(now);
        cal.add(Calendar.YEAR, -1);
        String tglDataStart = sdf.format(cal.getTime());

        String signerRef = !idRelatedPerson.equals("") ? ("RelatedPerson/" + idRelatedPerson) : ("Patient/" + idPasien);
        String signerDisp = !idRelatedPerson.equals("") ? (nmWali.equals("") ? nmPasien : nmWali) : nmPasien;

        ObjectNode cons = mapper.createObjectNode();
        cons.put("resourceType", "Consent");
        cons.put("status", "active");

        ObjectNode sc = cons.putObject("scope").putArray("coding").addObject();
        sc.put("system", jenis.scopeSystem);
        sc.put("code", jenis.scopeCode);
        sc.put("display", jenis.scopeDisplay);

        ObjectNode cat = cons.putArray("category").addObject().putArray("coding").addObject();
        cat.put("system", jenis.catSystem);
        cat.put("code", jenis.catCode);
        cat.put("display", jenis.catDisplay);

        cons.putObject("patient").put("reference", "Patient/" + idPasien);
        cons.put("dateTime", tglIso);

        ObjectNode perf = cons.putArray("performer").addObject();
        perf.put("reference", signerRef);
        perf.put("display", signerDisp);

        ObjectNode org = cons.putArray("organization").addObject();
        org.put("reference", "Organization/" + idOrg);
        org.put("display", nmRs);

        cons.putArray("policy").addObject().put("uri", "http://satusehat.kemkes.go.id/fhir/consent-policy");

        ObjectNode ver = cons.putArray("verification").addObject();
        ver.put("verified", true);
        ver.putObject("verifiedWith").put("reference", signerRef);
        ver.put("verificationDate", tglIso);

        ObjectNode prov = cons.putObject("provision");
        prov.put("type", jenis.provisionType);
        ObjectNode per = prov.putObject("period");
        per.put("start", tglIso);
        per.put("end", tglEnd);

        ArrayNode actors = prov.putArray("actor");
        ObjectNode a1 = actors.addObject();
        ObjectNode r1 = a1.putObject("role").putArray("coding").addObject();
        r1.put("system", "http://terminology.hl7.org/CodeSystem/v3-ParticipationType");
        r1.put("code", "CST");
        r1.put("display", "custodian");
        ObjectNode ref1 = a1.putObject("reference");
        ref1.put("reference", "Organization/" + idOrg);
        ref1.put("display", nmRs);

        ObjectNode a2 = actors.addObject();
        ObjectNode r2 = a2.putObject("role").putArray("coding").addObject();
        r2.put("system", "http://terminology.hl7.org/CodeSystem/v3-ParticipationType");
        r2.put("code", "IRCP");
        r2.put("display", "information recipient");
        ObjectNode ref2 = a2.putObject("reference");
        ref2.put("reference", recipientRef);
        ref2.put("display", recipientDisp);

        ObjectNode act = prov.putArray("action").addObject().putArray("coding").addObject();
        act.put("system", "http://terminology.hl7.org/CodeSystem/consentaction");
        act.put("code", "use");
        act.put("display", "Use");

        ObjectNode dp = prov.putObject("dataPeriod");
        dp.put("start", tglDataStart);
        dp.put("end", tglIso);

        ObjectNode data = prov.putArray("data").addObject();
        data.put("meaning", "dependents");
        ObjectNode dRef = data.putObject("reference");
        dRef.put("reference", "Encounter/" + idEncounter);
        dRef.put("display", "Kunjungan " + nmPasien + " (" + noRawat + ")");
        return cons;
    }

    private String kirimRelatedPerson(String link, String token, String idPasien, InputDokumen in) throws Exception {
        ObjectNode rp = mapper.createObjectNode();
        rp.put("resourceType", "RelatedPerson");
        ArrayNode idents = rp.putArray("identifier");
        ObjectNode idNik = idents.addObject();
        idNik.put("system", "https://fhir.kemkes.go.id/id/nik");
        idNik.put("use", "official");
        idNik.put("value", nz(in.nikWali));
        rp.put("active", true);
        rp.putObject("patient").put("reference", "Patient/" + idPasien);
        ObjectNode rel = rp.putArray("relationship").addObject().putArray("coding").addObject();
        rel.put("system", "http://terminology.hl7.org/CodeSystem/v3-RoleCode");
        rel.put("code", "FAMMEMB");
        rel.put("display", "Family Member");
        ObjectNode nm = rp.putArray("name").addObject();
        nm.put("use", "official");
        nm.put("text", nz(in.namaWali));
        if (!nz(in.hpWali).equals("")) {
            ObjectNode tc = rp.putArray("telecom").addObject();
            tc.put("system", "phone");
            tc.put("value", nz(in.hpWali));
            tc.put("use", "mobile");
        }
        rp.put("gender", nz(in.jkWali).equalsIgnoreCase("male") ? "male" : "female");
        if (!nz(in.tglLahirWali).equals("")) {
            rp.put("birthDate", nz(in.tglLahirWali));
        }
        if (!nz(in.alamatWali).equals("")) {
            ObjectNode adr = rp.putArray("address").addObject();
            adr.put("use", "home");
            adr.put("country", "ID");
            adr.putArray("line").add(nz(in.alamatWali));
        }
        JsonNode resp = postFhir(link + "/RelatedPerson", token, rp);
        return nz(resp.path("id").asText());
    }

    private JsonNode postFhir(String url, String token, ObjectNode body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("Authorization", "Bearer " + token);
        String payload = mapper.writeValueAsString(body);
        System.out.println("URL SATUSEHAT : " + url);
        System.out.println("Request JSON : " + payload);
        HttpEntity<String> req = new HttpEntity<>(payload, headers);
        ResponseEntity<String> resp = api.getRest().exchange(url, HttpMethod.POST, req, String.class);
        String bodyStr = resp.getBody();
        System.out.println("Result JSON : " + bodyStr);
        return mapper.readTree(bodyStr);
    }

    private void simpanCompositionLokal(String noRawat, String idComp, JenisDokumen jenis) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, "
                + "coding_system, coding_display, title, tgl_composition, tgl_kirim) "
                + "values (?,?,'final',?,?,?,?,now(),now()) "
                + "on duplicate key update title=values(title), tgl_kirim=now()")) {
            ps.setString(1, noRawat);
            ps.setString(2, idComp);
            ps.setString(3, jenis.codingCode);
            ps.setString(4, jenis.codingSystem);
            ps.setString(5, jenis.codingDisplay);
            ps.setString(6, jenis.title);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_composition : " + e.getMessage());
        }
    }

    private void simpanPraLokal(String noRawat, String kodeJenis, String noDok, String resourceType,
            String idResource, String idConsent, String idRelatedPerson, String idPract,
            String namaPenanda, String signerType, String signerId) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_tte_pra (no_rawat, kode_jenis, no_dokumen, resource_type, "
                + "id_resource, id_consent, id_related_person, id_practitioner, nama_penanda, "
                + "signer_type, signer_id, tgl_kirim) values (?,?,?,?,?,?,?,?,?,?,?,now()) "
                + "on duplicate key update resource_type=values(resource_type), id_resource=values(id_resource), "
                + "id_consent=values(id_consent), id_related_person=values(id_related_person), "
                + "id_practitioner=values(id_practitioner), nama_penanda=values(nama_penanda), "
                + "signer_type=values(signer_type), signer_id=values(signer_id), tgl_kirim=now()")) {
            ps.setString(1, noRawat);
            ps.setString(2, kodeJenis);
            ps.setString(3, noDok);
            ps.setString(4, resourceType);
            ps.setString(5, idResource);
            ps.setString(6, nz(idConsent));
            ps.setString(7, nz(idRelatedPerson));
            ps.setString(8, nz(idPract));
            ps.setString(9, nz(namaPenanda));
            ps.setString(10, nz(signerType));
            ps.setString(11, nz(signerId));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_tte_pra : " + e.getMessage());
        }
    }

    /**
     * Kirim Dokumen DNR (Composition dnr-doc + Consent dnr) langsung berdasarkan
     * {@code surat_penolakan_resusitasi.no_pernyataan}. Dipanggil dari {@link surat.SuratPenolakanResusitasi}.
     */
    public ResponKirim kirimDnr(String noPernyataan) {
        ResponKirim hasil = new ResponKirim();
        String noPer = nz(noPernyataan);
        if (noPer.equals("")) {
            hasil.pesan = "Nomor pernyataan DNR kosong.";
            return hasil;
        }
        InputDokumen in = muatDnrByNoPernyataan(noPer);
        if (in == null || nz(in.noRawat).equals("")) {
            hasil.pesan = "Data Surat Penolakan Resusitasi (DNR) tidak ditemukan untuk No. Pernyataan: " + noPer;
            return hasil;
        }
        return kirim(JenisDokumen.DNR, in);
    }

    private static final String SQL_DNR_SELECT =
            "select s.no_pernyataan, s.no_rawat, s.tanggal, s.pembuat_pernyataan, "
            + "s.alamat_pembuat_pernyataan, s.tgl_lahir_pembuat_pernyataan, "
            + "s.jk_pembuat_pernyataan, s.hubungan_pembuat_pernyataan, s.saksi_keluarga, "
            + "s.kd_dokter, ifnull(d.nm_dokter,'') as nm_dokter, "
            + "s.nip, ifnull(pt.nama,'') as nm_petugas, "
            + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, "
            + "ifnull(p.tmp_lahir,'') as tmp_lahir, ifnull(p.umur,'') as umur_pasien, "
            + "ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
            + "concat(ifnull(p.alamat,''), "
            + "if(ifnull(kl.nm_kel,'')='' or kl.nm_kel='-','',concat(', ',kl.nm_kel)), "
            + "if(ifnull(kc.nm_kec,'')='' or kc.nm_kec='-','',concat(', ',kc.nm_kec)), "
            + "if(ifnull(kb.nm_kab,'')='' or kb.nm_kab='-','',concat(', ',kb.nm_kab)), "
            + "if(ifnull(pr.nm_prop,'')='' or pr.nm_prop='-','',concat(', ',pr.nm_prop))) as alamat_pasien "
            + "from surat_penolakan_resusitasi s "
            + "join reg_periksa r on r.no_rawat=s.no_rawat "
            + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
            + "left join dokter d on d.kd_dokter=s.kd_dokter "
            + "left join petugas pt on pt.nip=s.nip "
            + "left join kelurahan kl on kl.kd_kel=p.kd_kel "
            + "left join kecamatan kc on kc.kd_kec=p.kd_kec "
            + "left join kabupaten kb on kb.kd_kab=p.kd_kab "
            + "left join propinsi pr on pr.kd_prop=p.kd_prop ";

    public InputDokumen muatDnrByNoPernyataan(String noPernyataan) {
        InputDokumen in = new InputDokumen();
        if (!muatDnrQuery(in, "where s.no_pernyataan=? limit 1", nz(noPernyataan))) {
            return null;
        }
        return in;
    }

    private boolean muatDnrQuery(InputDokumen in, String whereClause, String param) {
        try (PreparedStatement ps = koneksi.prepareStatement(SQL_DNR_SELECT + whereClause)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.noRawat = nz(rs.getString("no_rawat"));
                isiInputDnr(in, rs, nz(rs.getString("nm_pasien")));
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatDnrQuery : " + e.getMessage());
            return false;
        }
    }

    /**
     * Kirim Pengkajian Pasien Menjelang Akhir Hayat (Composition LOINC 85435-6) berdasarkan
     * kunci {@code asesmen_akhir_kehidupan_terminal (no_rawat, tanggal)}.
     */
    public ResponKirim kirimAkhirHayat(String noRawat, String tanggal) {
        ResponKirim hasil = new ResponKirim();
        String nr = nz(noRawat);
        String tgl = nz(tanggal);
        if (nr.equals("") || tgl.equals("")) {
            hasil.pesan = "No. Rawat dan Tanggal Asesmen Akhir Hayat wajib diisi.";
            return hasil;
        }
        InputDokumen in = muatAkhirHayatByTanggal(nr, tgl);
        if (in == null || nz(in.noRawat).equals("")) {
            hasil.pesan = "Data Pengkajian Akhir Hayat tidak ditemukan untuk No. Rawat: " + nr + " tanggal " + tgl;
            return hasil;
        }
        return kirim(JenisDokumen.AKHIR_HAYAT, in);
    }

    private static final String SQL_AKHIR_HAYAT_SELECT =
            "select a.*, p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, "
            + "ifnull(p.tmp_lahir,'') as tmp_lahir, ifnull(p.umur,'') as umur_pasien, "
            + "ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
            + "r.umurdaftar, r.sttsumur, "
            + "concat(ifnull(p.alamat,''), "
            + "if(ifnull(kl.nm_kel,'')='' or kl.nm_kel='-','',concat(', ',kl.nm_kel)), "
            + "if(ifnull(kc.nm_kec,'')='' or kc.nm_kec='-','',concat(', ',kc.nm_kec)), "
            + "if(ifnull(kb.nm_kab,'')='' or kb.nm_kab='-','',concat(', ',kb.nm_kab)), "
            + "if(ifnull(pr.nm_prop,'')='' or pr.nm_prop='-','',concat(', ',pr.nm_prop))) as alamat_pasien, "
            + "ifnull((select dr.nm_dokter from dpjp_ranap dj join dokter dr on dr.kd_dokter=dj.kd_dokter where dj.no_rawat=a.no_rawat limit 1), "
            + "ifnull(dk.nm_dokter,'')) as dpjp, "
            + "ifnull(pg.nama, ifnull(pt.nama,'')) as nama_petugas, "
            + "ifnull((select bangsal.nm_bangsal from kamar_inap join kamar on kamar_inap.kd_kamar=kamar.kd_kamar "
            + "join bangsal on kamar.kd_bangsal=bangsal.kd_bangsal where kamar_inap.no_rawat=a.no_rawat "
            + "order by kamar_inap.tgl_masuk desc, kamar_inap.jam_masuk desc limit 1), ifnull(poliklinik.nm_poli,'')) as ruangan "
            + "from asesmen_akhir_kehidupan_terminal a "
            + "join reg_periksa r on r.no_rawat=a.no_rawat "
            + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
            + "left join dokter dk on dk.kd_dokter=r.kd_dokter "
            + "left join poliklinik on poliklinik.kd_poli=r.kd_poli "
            + "left join pegawai pg on pg.nik=a.nip "
            + "left join petugas pt on pt.nip=a.nip "
            + "left join kelurahan kl on kl.kd_kel=p.kd_kel "
            + "left join kecamatan kc on kc.kd_kec=p.kd_kec "
            + "left join kabupaten kb on kb.kd_kab=p.kd_kab "
            + "left join propinsi pr on pr.kd_prop=p.kd_prop ";

    public InputDokumen muatAkhirHayatByTanggal(String noRawat, String tanggal) {
        InputDokumen in = new InputDokumen();
        if (!muatAkhirHayatQuery(in, "where a.no_rawat=? and a.tanggal=? limit 1", nz(noRawat), nz(tanggal))) {
            return null;
        }
        return in;
    }

    private boolean muatAkhirHayatQuery(InputDokumen in, String whereClause, String... params) {
        try (PreparedStatement ps = koneksi.prepareStatement(SQL_AKHIR_HAYAT_SELECT + whereClause)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.noRawat = nz(rs.getString("no_rawat"));
                isiInputAkhirHayat(in, rs, nz(rs.getString("nm_pasien")));
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatAkhirHayatQuery : " + e.getMessage());
            return false;
        }
    }

    /**
     * Kirim Lembar Edukasi (Composition LOINC 34895-3) berdasarkan baris spesifik di pelaksanaan_informasi_edukasi.
     */
    public ResponKirim kirimEdukasi(String noRawat, String tanggal) {
        ResponKirim hasil = new ResponKirim();
        String nr = nz(noRawat);
        String tgl = nz(tanggal);
        if (nr.equals("") || tgl.equals("")) {
            hasil.pesan = "No. Rawat dan Tanggal Pelaksanaan Edukasi wajib diisi.";
            return hasil;
        }
        InputDokumen in = muatEdukasiByTanggal(nr, tgl);
        if (in == null || nz(in.noRawat).equals("")) {
            hasil.pesan = "Data Pelaksanaan Informasi & Edukasi tidak ditemukan untuk No. Rawat: " + nr + " tanggal " + tgl;
            return hasil;
        }
        return kirim(JenisDokumen.LEMBAR_EDUKASI, in);
    }

    private static final String SQL_EDUKASI_SELECT =
            "select e.no_rawat, e.tanggal, e.nik, ifnull(pg.nama,'') as nm_petugas, "
            + "ifnull(pg.jbtn,'') as jbtn_petugas, e.materi_edukasi, e.keterangan, "
            + "e.diberikan_pada, e.keterangan_diberikan_pada, e.lama_edukasi, "
            + "e.metode_edukasi, e.hasil_verifikasi, e.status, "
            + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, "
            + "ifnull(p.tmp_lahir,'') as tmp_lahir, ifnull(p.umur,'') as umur_pasien, "
            + "ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
            + "r.umurdaftar, r.sttsumur, r.tgl_registrasi, r.jam_reg, "
            + "concat(ifnull(p.alamat,''), "
            + "if(ifnull(kl.nm_kel,'')='' or kl.nm_kel='-','',concat(', ',kl.nm_kel)), "
            + "if(ifnull(kc.nm_kec,'')='' or kc.nm_kec='-','',concat(', ',kc.nm_kec)), "
            + "if(ifnull(kb.nm_kab,'')='' or kb.nm_kab='-','',concat(', ',kb.nm_kab)), "
            + "if(ifnull(pr.nm_prop,'')='' or pr.nm_prop='-','',concat(', ',pr.nm_prop))) as alamat_pasien, "
            + "ifnull((select dr.nm_dokter from dpjp_ranap dj join dokter dr on dr.kd_dokter=dj.kd_dokter where dj.no_rawat=e.no_rawat limit 1), "
            + "ifnull(dr2.nm_dokter,'')) as nm_dpjp "
            + "from pelaksanaan_informasi_edukasi e "
            + "join reg_periksa r on r.no_rawat=e.no_rawat "
            + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
            + "left join pegawai pg on pg.nik=e.nik "
            + "left join dokter dr2 on dr2.kd_dokter=r.kd_dokter "
            + "left join kelurahan kl on kl.kd_kel=p.kd_kel "
            + "left join kecamatan kc on kc.kd_kec=p.kd_kec "
            + "left join kabupaten kb on kb.kd_kab=p.kd_kab "
            + "left join propinsi pr on pr.kd_prop=p.kd_prop ";

    public InputDokumen muatEdukasiByTanggal(String noRawat, String tanggal) {
        InputDokumen in = new InputDokumen();
        if (!muatEdukasiQuery(in, "where e.no_rawat=? and e.tanggal=? limit 1", nz(noRawat), nz(tanggal))) {
            return null;
        }
        return in;
    }

    private boolean muatEdukasiQuery(InputDokumen in, String whereClause, String... params) {
        try (PreparedStatement ps = koneksi.prepareStatement(SQL_EDUKASI_SELECT + whereClause)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.noRawat = nz(rs.getString("no_rawat"));
                isiInputEdukasi(in, rs, nz(rs.getString("nm_pasien")));
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatEdukasiQuery : " + e.getMessage());
            return false;
        }
    }

    // ==================== EKSTRAKSI DATA DARI TABEL LOKAL ====================

    private void muatDnr(InputDokumen in, String nmPasien) {
        muatDnrQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    private void isiInputDnr(InputDokumen in, ResultSet rs, String nmPasien) throws Exception {
        in.ditemukanDataLokal = true;
        in.noDokumen = nz(rs.getString("no_pernyataan"));
        String kdDokter = nz(rs.getString("kd_dokter"));
        String nmDokter = nz(rs.getString("nm_dokter"));
        String nipPetugas = nz(rs.getString("nip"));
        String nmPetugas = nz(rs.getString("nm_petugas"));
        in.kdDokterAtauNip = !kdDokter.equals("") ? kdDokter : nipPetugas;

        in.namaWali = bersihDash(rs.getString("pembuat_pernyataan"));
        in.alamatWali = bersihDash(rs.getString("alamat_pembuat_pernyataan"));
        in.tglLahirWali = bersihDash(rs.getString("tgl_lahir_pembuat_pernyataan"));
        String jkPembuatKode = nz(rs.getString("jk_pembuat_pernyataan"));
        in.jkWali = ("L".equalsIgnoreCase(jkPembuatKode) || "Laki-laki".equalsIgnoreCase(jkPembuatKode)) ? "male" : "female";
        String jkPembuatTeks = ("L".equalsIgnoreCase(jkPembuatKode) || "Laki-laki".equalsIgnoreCase(jkPembuatKode)) ? "Laki-laki" : "Perempuan";

        String hub = nz(rs.getString("hubungan_pembuat_pernyataan"));
        String tglRaw = nz(rs.getString("tanggal"));
        String tglIndo = formatTanggalIndo(rs.getDate("tanggal"), tglRaw);
        String tglLahirPembuatIndo = formatTanggalIndo(rs.getDate("tgl_lahir_pembuat_pernyataan"), in.tglLahirWali);
        String saksi = nz(rs.getString("saksi_keluarga"));

        String noRm = nz(rs.getString("no_rkm_medis"));
        String namaPasien = !nz(rs.getString("nm_pasien")).equals("") ? nz(rs.getString("nm_pasien")) : nmPasien;
        String jkPasienKode = nz(rs.getString("jk_pasien"));
        String jkPasienTeks = "L".equalsIgnoreCase(jkPasienKode) ? "Laki-laki" : ("P".equalsIgnoreCase(jkPasienKode) ? "Perempuan" : jkPasienKode);
        String tmpLahirPasien = nz(rs.getString("tmp_lahir"));
        String tglLahirPasienIndo = formatTanggalIndo(rs.getDate("tgl_lahir"), nz(rs.getString("tgl_lahir")));
        String umurPasien = nz(rs.getString("umur_pasien"));
        String nikPasien = nz(rs.getString("no_ktp_pasien"));
        String noTelp = nz(rs.getString("no_tlp_pasien"));
        String alamatPasien = nz(rs.getString("alamat_pasien"));

        String nmRs = namaRumahSakit();
        String kotaRs = kotaRumahSakit();
        boolean diriSendiri = hub.equalsIgnoreCase("Diri Sendiri") || hub.equalsIgnoreCase("Saya Sendiri");
        String dasarKeputusan = diriSendiri ? "Pasien" : ("Anggota keluarga pasien (" + hub + ")");

        StringBuilder sb = new StringBuilder();
        sb.append("SURAT PERNYATAAN JANGAN DILAKUKAN RESUSITASI (DO NOT RESUSCITATE)\n");
        sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
          .append(" | No. Pernyataan: ").append(valOrDash(in.noDokumen))
          .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
          .append(" | Tanggal: ").append(valOrDash(tglIndo)).append("\n");

        sb.append("Saya yang bertanda tangan di bawah ini:\n");
        sb.append("Nama: ").append(valOrDash(in.namaWali)).append("\n");
        sb.append("Tanggal Lahir / Jenis Kelamin: ").append(valOrDash(tglLahirPembuatIndo))
          .append(" / ").append(valOrDash(jkPembuatTeks)).append("\n");
        sb.append("Alamat: ").append(valOrDash(in.alamatWali)).append("\n");
        sb.append("No. HP / Telepon: ").append(valOrDash(noTelp)).append("\n");
        sb.append("Hubungan dengan Pasien: ").append(valOrDash(hub)).append("\n");

        sb.append("Terhadap Pasien:\n");
        sb.append("Nama Pasien: ").append(valOrDash(namaPasien)).append("\n");
        sb.append("No. Rekam Medis (No. RM): ").append(valOrDash(noRm)).append("\n");
        sb.append("Tempat / Tanggal Lahir / Umur: ")
          .append(tmpLahirPasien.equals("") ? "" : (tmpLahirPasien + ", "))
          .append(valOrDash(tglLahirPasienIndo))
          .append(umurPasien.equals("") ? "" : (" / " + umurPasien)).append("\n");
        sb.append("Jenis Kelamin Pasien: ").append(valOrDash(jkPasienTeks)).append("\n");
        sb.append("NIK Pasien: ").append(valOrDash(nikPasien)).append("\n");
        sb.append("Alamat Pasien: ").append(valOrDash(alamatPasien)).append("\n");

        sb.append("Dengan ini menyatakan bahwa saya membuat keputusan dan menyetujui perintah do not resuscitation (jangan diresusitasi) pada pasien tersebut. Saya membuat pernyataan ini dengan sesungguhnya, tanpa paksaan dari manapun bahwa saya:\n");
        sb.append("1. Telah diberikan informasi dan penjelasan serta peringatan akan bahaya dan resiko serta kemungkinan kemungkinan yang timbul apabila tidak dilakukan RESUSITASI.\n");
        sb.append("2. Telah saya pahami sepenuhnya tentang informasi dan penjelasan yang diberikan oleh dokter ataupun petugas paramedis.\n");
        sb.append("3. Atas tanggung jawab dan resiko saya sendiri tetap menolak untuk dilakukan tindakan medis berupa resusitasi yang diajukan dokter/perawat.\n");
        sb.append("Saya menyatakan bahwa jika jantung pasien/keluarga saya berhenti berdetak atau berhenti bernapas, tidak ada prosedur medis untuk mengembalikan pernapasan atau jantung berfungsi kembali yang akan dilakukan oleh staf Rumah Sakit.\n");
        sb.append("Saya memahami bahwa keputusan ini tidak akan mencegah pasien menerima pelayanan kesehatan lainnya atau pemberian oksigen dan langkah-langkah perawatan maupun pengendalian nyeri lainnya untuk meningkatkan kenyamanan.\n");
        sb.append("Saya memberikan izin agar informasi ini diberikan kepada seluruh staf rumah sakit, dan saya memahami bahwa saya dapat mencabut pernyataan ini setiap saat.\n");
        sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
          .append(" | Yang Menyatakan (Pasien/Keluarga): ").append(valOrDash(in.namaWali))
          .append(" | Saksi I (Keluarga): ").append(valOrDash(saksi))
          .append(" | Mengetahui DPJP: ").append(valOrDash(nmDokter)).append(" (Kode Dokter: ").append(valOrDash(kdDokter)).append(")")
          .append(" | Saksi II (Petugas): ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").\n");

        sb.append("SURAT PERINTAH JANGAN DILAKUKAN RESUSITASI (DO NOT RESUSCITATE)\n");
        sb.append("Formulir ini adalah perintah dokter penanggung jawab pasien kepada seluruh staf klinis rumah sakit, agar tidak dilakukan resusitasi pada pasien ini bila terjadi henti jantung (bila tak ada denyut nadi) dan henti nafas (tak ada pernafasan spontan).\n");
        sb.append("Formulir ini juga memberikan perintah kepada staf medis untuk tetap melakukan usaha suportif sebelum terjadi henti nafas/henti jantung yang meliputi pembukaan jalan nafas secara non invasif, pemberian oksigen, mengontrol perdarahan, memposisikan pasien dengan nyaman, serta pemberian obat-obatan anti nyeri tetap dilakukan terhadap pasien.\n");
        sb.append("Alasan: Pasien menolak dilakukan resusitasi.\n");
        sb.append("Saya dokter yang bertanda tangan di bawah ini (").append(valOrDash(nmDokter)).append(") menyatakan bahwa keputusan DNR di atas diambil setelah pasien diberikan penjelasan dan menandatangani formulir surat pernyataan jangan dilakukan resusitasi (do not resuscitation) yang diperoleh dari: ").append(dasarKeputusan).append(".\n");
        sb.append("Ditetapkan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
          .append(" | DPJP: ").append(valOrDash(nmDokter)).append(" (").append(valOrDash(kdDokter)).append(")")
          .append(" | Pasien/Wali: ").append(valOrDash(in.namaWali))
          .append(" | Saksi I (Petugas): ").append(valOrDash(nmPetugas)).append(" (").append(valOrDash(nipPetugas)).append(")")
          .append(" | Saksi II (Keluarga): ").append(valOrDash(saksi)).append(".");
        in.narasiTeks = sb.toString();
    }

    private static final String SQL_ALAMAT_PASIEN =
            "concat(ifnull(p.alamat,''), "
            + "if(ifnull(kl.nm_kel,'')='' or kl.nm_kel='-','',concat(', ',kl.nm_kel)), "
            + "if(ifnull(kc.nm_kec,'')='' or kc.nm_kec='-','',concat(', ',kc.nm_kec)), "
            + "if(ifnull(kb.nm_kab,'')='' or kb.nm_kab='-','',concat(', ',kb.nm_kab)), "
            + "if(ifnull(pr.nm_prop,'')='' or pr.nm_prop='-','',concat(', ',pr.nm_prop))) as alamat_pasien";

    private static final String SQL_JOIN_WILAYAH_PASIEN =
            "left join kelurahan kl on kl.kd_kel=p.kd_kel "
            + "left join kecamatan kc on kc.kd_kec=p.kd_kec "
            + "left join kabupaten kb on kb.kd_kab=p.kd_kab "
            + "left join propinsi pr on pr.kd_prop=p.kd_prop ";

    private void muatAps(InputDokumen in, String nmPasien) {
        muatApsQuery(in, "where s.no_rawat=? order by s.tgl_pulang desc limit 1", in.noRawat);
    }

    public InputDokumen muatApsByNoSurat(String noSurat) {
        InputDokumen in = new InputDokumen();
        if (!muatApsQuery(in, "where s.no_surat=? limit 1", nz(noSurat))) {
            return null;
        }
        return in;
    }

    private boolean muatApsQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select s.no_surat, s.no_rawat, s.tgl_pulang, s.rs_pilihan, s.nama_pj, s.lahir, "
                + "s.umur, s.jkpj, s.alamat, s.hubungan, s.saksi_keluarga, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from surat_pulang_atas_permintaan_sendiri s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_surat"));
                String nipPetugas = nz(rs.getString("nip"));
                in.kdDokterAtauNip = nipPetugas;
                in.namaWali = bersihDash(rs.getString("nama_pj"));
                in.alamatWali = bersihDash(rs.getString("alamat"));
                in.tglLahirWali = bersihDash(rs.getString("lahir"));
                String jkPjKode = nz(rs.getString("jkpj"));
                in.jkWali = ("L".equalsIgnoreCase(jkPjKode) || "Laki-laki".equalsIgnoreCase(jkPjKode)) ? "male" : "female";

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglPulangIndo = tglIndoKolom(rs, "tgl_pulang");
                String tglLahirPjIndo = tglIndoKolom(rs, "lahir");
                String umurPj = nz(rs.getString("umur"));
                String hub = nz(rs.getString("hubungan"));
                String rsPilihan = nz(rs.getString("rs_pilihan"));
                String saksi = nz(rs.getString("saksi_keluarga"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("SURAT PERNYATAAN PULANG ATAS PERMINTAAN SENDIRI\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | Nomor: ").append(valOrDash(in.noDokumen))
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal Pulang: ").append(valOrDash(tglPulangIndo)).append("\n");

                sb.append("Yang bertanda tangan di bawah ini:\n");
                sb.append("Nama: ").append(valOrDash(in.namaWali)).append("\n");
                sb.append("Tanggal Lahir / Jenis Kelamin: ").append(valOrDash(tglLahirPjIndo))
                  .append(" / ").append(teksJk(jkPjKode))
                  .append(umurPj.equals("") ? "" : (" | Usia: " + umurPj + " Th")).append("\n");
                sb.append("Alamat: ").append(valOrDash(in.alamatWali)).append("\n");
                sb.append("Hubungan dengan Pasien: ").append(valOrDash(hub)).append("\n");

                sb.append("Terhadap Pasien a/n:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);

                sb.append("Dengan ini menyatakan bahwa dengan sadar tanpa paksaan dari pihak manapun meminta kepada pihak Rumah Sakit untuk PULANG ATAS PERMINTAAN SENDIRI yang merupakan hak saya / pasien dengan alasan / RS Pilihan: ")
                  .append(valOrDash(rsPilihan)).append(".\n");
                sb.append("1. Saya telah memahami sepenuhnya penjelasan yang diberikan dari pihak Rumah Sakit mengenai penyakit dan kemungkinan / konsekuensi terbaik sampai dengan terburuk atas keputusan yang saya ambil, serta tanggung jawab saya dalam mengambil keputusan ini.\n");
                sb.append("2. Apabila terjadi sesuatu hal berkaitan dengan putusan yang telah diambil, maka hal tersebut adalah menjadi tanggung jawab pasien / keluarga sepenuhnya dan tidak akan menyangkutpautkan / menuntut Rumah Sakit ini.\n");
                sb.append("3. Atas keputusan saya ini, rumah sakit telah memberikan penjelasan mengenai alternatif pengobatan selanjutnya.\n");
                sb.append("4. Hak saya untuk menolak atau tidak melanjutkan pengobatan, konsekuensi, tanggung jawab, serta alternatif pelayanan di ")
                  .append(valOrDash(rsPilihan)).append(" telah dijelaskan dan saya pahami.\n");
                sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglPulangIndo))
                  .append(" | Pembuat Pernyataan: ").append(valOrDash(in.namaWali))
                  .append(" | Saksi I (Keluarga): ").append(valOrDash(saksi))
                  .append(" | Saksi II (Perawat / Petugas): ").append(valOrDash(nmPetugas))
                  .append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatApsQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatPenundaanTerapi(InputDokumen in, String nmPasien) {
        muatPenundaanTerapiQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatPenundaanTerapiByNoSurat(String noSurat) {
        InputDokumen in = new InputDokumen();
        if (!muatPenundaanTerapiQuery(in, "where s.no_surat=? limit 1", nz(noSurat))) {
            return null;
        }
        return in;
    }

    private boolean muatPenundaanTerapiQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select s.no_surat, s.no_rawat, s.tanggal, s.nama_pj, s.umur_pj, s.no_ktppj, s.alamatpj, "
                + "s.no_telppj, s.hubungan, s.ruang, s.dokter_pengirim, s.pelayanan_dilakukan, s.ditunda_karena, "
                + "s.keterangan_ditunda, s.alternatif_diberikan, s.keterangan_alternatif_diberikan, "
                + "s.kd_dokter, ifnull(d.nm_dokter,'') as nm_dokter, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from persetujuan_penundaan_pelayanan s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join dokter d on d.kd_dokter=s.kd_dokter "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_surat"));
                String kdDokter = nz(rs.getString("kd_dokter"));
                String nmDokter = nz(rs.getString("nm_dokter"));
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = !kdDokter.equals("") ? kdDokter : nipPetugas;

                in.namaWali = bersihDash(rs.getString("nama_pj"));
                in.nikWali = bersihDash(rs.getString("no_ktppj"));
                in.alamatWali = bersihDash(rs.getString("alamatpj"));
                in.hpWali = bersihDash(rs.getString("no_telppj"));

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglJamIndo = tglJamIndoKolom(rs, "tanggal");
                String hub = nz(rs.getString("hubungan"));
                String umurPj = nz(rs.getString("umur_pj"));
                String pelayanan = nz(rs.getString("pelayanan_dilakukan"));
                String ditundaKarena = nz(rs.getString("ditunda_karena"));
                String ketDitunda = nz(rs.getString("keterangan_ditunda"));
                String alasanLengkap = valOrDash(ditundaKarena) + (ketDitunda.equals("") ? "" : (" (" + ketDitunda + ")"));
                String alternatif = nz(rs.getString("alternatif_diberikan"));
                String ketAlternatif = nz(rs.getString("keterangan_alternatif_diberikan"));
                String altLengkap = valOrDash(alternatif) + (ketAlternatif.equals("") ? "" : (" (" + ketAlternatif + ")"));
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("PERNYATAAN PEMBERIAN INFORMASI PENUNDAAN / KELAMBATAN PELAYANAN / PENGHENTIAN TERAPI\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | Nomor: ").append(valOrDash(in.noDokumen))
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal: ").append(valOrDash(tglJamIndo)).append("\n");
                sb.append("Ruang: ").append(valOrDash(rs.getString("ruang")))
                  .append(" | Dokter Pengirim: ").append(valOrDash(rs.getString("dokter_pengirim")))
                  .append(" | DPJP: ").append(valOrDash(nmDokter)).append("\n");

                sb.append("Identitas Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);

                sb.append("Rincian Pemberian Informasi:\n");
                sb.append("1. Penundaan / Kelambatan Pelayanan / Perawatan / Pengobatan: ").append(valOrDash(pelayanan)).append("\n");
                sb.append("2. Alasan Penundaan: ").append(alasanLengkap).append("\n");
                sb.append("3. Alternatif yang Tersedia: ").append(altLengkap).append("\n");
                sb.append("Petugas (").append(valOrDash(nmPetugas)).append(") menyatakan telah menerangkan hal-hal di atas secara benar dan jujur serta memberikan kesempatan untuk bertanya dan/atau berdiskusi.\n");
                sb.append("Pasien / Wali (").append(valOrDash(in.namaWali)).append(") menyatakan telah menerima informasi sebagaimana di atas, memahami serta menerima keadaannya.\n");

                sb.append("PERSETUJUAN PENUNDAAN PELAYANAN / KETIDAKTERSEDIAAN TEMPAT TIDUR\n");
                sb.append("Yang bertanda tangan di bawah ini: Nama ").append(valOrDash(in.namaWali))
                  .append(", Umur ").append(valOrDash(umurPj)).append(" tahun")
                  .append(", NIK ").append(valOrDash(in.nikWali))
                  .append(", No. HP ").append(valOrDash(in.hpWali))
                  .append(", Alamat ").append(valOrDash(in.alamatWali))
                  .append(", Hubungan dengan pasien: ").append(valOrDash(hub)).append(".\n");
                sb.append("Dengan ini menyatakan persetujuan terhadap penundaan pelayanan/perawatan/pengobatan dengan pertimbangan ")
                  .append(alasanLengkap).append(" terhadap pasien bernama ").append(valOrDash(rs.getString("nm_pasien")))
                  .append(" (No. RM: ").append(valOrDash(rs.getString("no_rkm_medis"))).append(").\n");
                sb.append("Saya memahami bahwa penundaan pelayanan / perawatan / pengobatan tersebut sebagaimana telah dijelaskan kepada saya mengandung risiko dan komplikasi yang mungkin timbul, serta telah mendapat kesempatan untuk bertanya dan jawaban yang memuaskan.\n");
                sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglJamIndo))
                  .append(" | Saksi Keperawatan: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(")")
                  .append(" | Dokter: ").append(valOrDash(nmDokter)).append(" (Kode: ").append(valOrDash(kdDokter)).append(")")
                  .append(" | Pasien / Wali: ").append(valOrDash(in.namaWali)).append(".");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatPenundaanTerapiQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatLayananJenazah(InputDokumen in, String nmPasien) {
        muatLayananJenazahQuery(in, "where r.no_rawat=? limit 1", in.noRawat);
    }

    public InputDokumen muatLayananJenazahByKey(String noRawat, String noRm) {
        InputDokumen in = new InputDokumen();
        String nr = nz(noRawat);
        if (!nr.equals("") && muatLayananJenazahQuery(in, "where r.no_rawat=? limit 1", nr)) {
            return in;
        }
        if (!nz(noRm).equals("") && muatLayananJenazahQuery(in,
                "where pm.no_rkm_medis=? order by r.tgl_registrasi desc, r.jam_reg desc limit 1", nz(noRm))) {
            return in;
        }
        return null;
    }

    private boolean muatLayananJenazahQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select r.no_rawat, pm.tanggal, pm.jam, pm.no_rkm_medis, pm.keterangan, pm.temp_meninggal, "
                + "pm.icd1, pm.icd2, pm.icd3, pm.icd4, pm.kd_dokter, ifnull(d.nm_dokter,'') as nm_dokter, "
                + "p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.agama,'') as agama, ifnull(p.umur,'') as umur_pasien, "
                + "ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, " + SQL_ALAMAT_PASIEN + " "
                + "from pasien_mati pm "
                + "join pasien p on p.no_rkm_medis=pm.no_rkm_medis "
                + "join reg_periksa r on r.no_rkm_medis=pm.no_rkm_medis "
                + "left join dokter d on d.kd_dokter=pm.kd_dokter "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_rkm_medis"));
                String kdDokter = nz(rs.getString("kd_dokter"));
                String nmDokter = nz(rs.getString("nm_dokter"));
                in.kdDokterAtauNip = kdDokter;

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglMeninggalIndo = tglIndoKolom(rs, "tanggal");
                String jam = nz(rs.getString("jam"));
                String umurPasien = nz(rs.getString("umur_pasien"));

                StringBuilder icd = new StringBuilder();
                for (String col : new String[]{"icd1", "icd2", "icd3", "icd4"}) {
                    String val = bersihDash(rs.getString(col));
                    if (!val.equals("")) {
                        if (icd.length() > 0) icd.append(", ");
                        icd.append(val);
                    }
                }

                StringBuilder sb = new StringBuilder();
                sb.append("KETERANGAN DOKTER (IZIN PENGANGKUTAN JENAZAH) / FORMULIR LAYANAN JENAZAH\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | No. RM: ").append(valOrDash(in.noDokumen)).append("\n");
                sb.append("Yang bertanda tangan di bawah ini: ").append(valOrDash(nmDokter))
                  .append(", Dokter pada ").append(nmRs).append(", menerangkan bahwa penderita:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);
                sb.append("Agama: ").append(valOrDash(rs.getString("agama"))).append("\n");
                sb.append("Telah meninggal dunia pada tanggal ").append(valOrDash(tglMeninggalIndo))
                  .append(", Jam: ").append(valOrDash(jam))
                  .append(" | Tempat Meninggal: ").append(valOrDash(rs.getString("temp_meninggal"))).append("\n");
                sb.append("Keterangan / Penyebab Kematian: ").append(valOrDash(rs.getString("keterangan")))
                  .append(icd.length() == 0 ? "" : (" (ICD: " + icd + ")")).append("\n");
                sb.append("Adapun penderita tersebut tidak menderita penyakit menular, dan dari pihak kami tidak keberatan apabila mayat penderita itu akan diangkut untuk pengurusan penguburan oleh keluarga yang bersangkutan.\n");
                sb.append("Ditetapkan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglMeninggalIndo))
                  .append(" | Dokter: ").append(valOrDash(nmDokter)).append(" (Kode: ").append(valOrDash(kdDokter)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatLayananJenazahQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatLimbahPatologis(InputDokumen in, String nmPasien) {
        muatLimbahPatologisQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatLimbahPatologisByNoPernyataan(String noPernyataan) {
        InputDokumen in = new InputDokumen();
        if (!muatLimbahPatologisQuery(in, "where s.no_pernyataan=? limit 1", nz(noPernyataan))) {
            return null;
        }
        return in;
    }

    private boolean muatLimbahPatologisQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select s.no_pernyataan, s.no_rawat, s.tanggal, s.jenis_barang, s.uraian_barang, "
                + "s.jumlah_barang, s.kondisi_barang, s.wadah_label, s.nama_pj, s.no_ktppj, "
                + "s.alamatpj, s.no_telppj, s.hubungan, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from surat_serah_terima_barang_anggota_tubuh s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_pernyataan"));
                String nipPetugas = nz(rs.getString("nip"));
                in.kdDokterAtauNip = nipPetugas;
                in.namaWali = bersihDash(rs.getString("nama_pj"));
                in.nikWali = bersihDash(rs.getString("no_ktppj"));
                in.alamatWali = bersihDash(rs.getString("alamatpj"));
                in.hpWali = bersihDash(rs.getString("no_telppj"));

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglIndo = tglIndoKolom(rs, "tanggal");
                String nmPetugas = nz(rs.getString("nm_petugas"));
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("FORMULIR SERAH TERIMA BARANG / ANGGOTA TUBUH PASIEN (LIMBAH PATOLOGIS)\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | Nomor: ").append(valOrDash(in.noDokumen))
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Waktu Serah Terima: ").append(valOrDash(tglIndo)).append("\n");

                sb.append("DATA PASIEN:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);

                sb.append("DATA YANG DISERAHKAN:\n");
                sb.append("Jenis: ").append(valOrDash(rs.getString("jenis_barang"))).append("\n");
                sb.append("Uraian: ").append(valOrDash(rs.getString("uraian_barang"))).append("\n");
                sb.append("Jumlah: ").append(valOrDash(rs.getString("jumlah_barang")))
                  .append(" | Kondisi: ").append(valOrDash(rs.getString("kondisi_barang")))
                  .append(" | Wadah / Label: ").append(valOrDash(rs.getString("wadah_label"))).append("\n");

                sb.append("DATA PENERIMA:\n");
                sb.append("Nama: ").append(valOrDash(in.namaWali))
                  .append(" | No. KTP / SIM: ").append(valOrDash(in.nikWali))
                  .append(" | No. Telp / HP: ").append(valOrDash(in.hpWali)).append("\n");
                sb.append("Alamat: ").append(valOrDash(in.alamatWali))
                  .append(" | Hubungan dengan Pasien: ").append(valOrDash(rs.getString("hubungan"))).append("\n");

                sb.append("PERNYATAAN:\n");
                sb.append("Barang / anggota tubuh tersebut telah diterima dalam kondisi sesuai keterangan di atas, dan tanggung jawab beralih kepada penerima setelah serah terima dilakukan.\n");
                sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
                  .append(" | Yang Menyatakan (Penerima): ").append(valOrDash(in.namaWali))
                  .append(" | Petugas: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatLimbahPatologisQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatAkhirHayat(InputDokumen in, String nmPasien) {
        muatAkhirHayatQuery(in, "where a.no_rawat=? order by a.tanggal desc limit 1", in.noRawat);
    }

    private void isiInputAkhirHayat(InputDokumen in, ResultSet rs, String nmPasien) throws Exception {
        String tglRaw = hapusMillis(rs.getString("tanggal"));
        in.noDokumen = tglRaw;
        String nipPetugas = nz(rs.getString("nip"));
        in.kdDokterAtauNip = nipPetugas;
        String nmPetugas = nz(rs.getString("nama_petugas"));
        String nmDpjp = nz(rs.getString("dpjp"));
        String ruangan = nz(rs.getString("ruangan"));

        String noRm = nz(rs.getString("no_rkm_medis"));
        String namaPasien = !nz(rs.getString("nm_pasien")).equals("") ? nz(rs.getString("nm_pasien")) : nmPasien;
        String jkPasienKode = nz(rs.getString("jk_pasien"));
        String jkPasienTeks = "L".equalsIgnoreCase(jkPasienKode) ? "Laki-laki" : ("P".equalsIgnoreCase(jkPasienKode) ? "Perempuan" : jkPasienKode);
        String tmpLahirPasien = nz(rs.getString("tmp_lahir"));
        String tglLahirPasienIndo = formatTanggalIndo(rs.getDate("tgl_lahir"), nz(rs.getString("tgl_lahir")));
        String umurDaftar = nz(rs.getString("umurdaftar"));
        String sttsUmur = nz(rs.getString("sttsumur"));
        String umurTeks = !umurDaftar.equals("") ? (umurDaftar + " " + sttsUmur).trim() : nz(rs.getString("umur_pasien"));
        String nikPasien = nz(rs.getString("no_ktp_pasien"));
        String noTelp = nz(rs.getString("no_tlp_pasien"));
        String alamatPasien = nz(rs.getString("alamat_pasien"));
        String tglAsesmenIndo = formatTanggalJamIndo(rs.getTimestamp("tanggal"), tglRaw);

        String nmRs = namaRumahSakit();
        String kotaRs = kotaRumahSakit();
        String caregiver = nz(rs.getString("caregiver"));
        String hubCaregiver = nz(rs.getString("hubungan_caregiver"));

        StringBuilder sb = new StringBuilder();
        sb.append("PENGKAJIAN AKHIR HAYAT (Standar Akreditasi Rumah Sakit / STARKES PAP 5 & HPK 2.2)\n");
        sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
          .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
          .append(" | Ruangan: ").append(valOrDash(ruangan))
          .append(" | Tgl. Asesmen: ").append(valOrDash(tglAsesmenIndo))
          .append(" | DPJP: ").append(valOrDash(nmDpjp)).append("\n");

        sb.append("Identitas Pasien:\n");
        sb.append("Nama Pasien: ").append(valOrDash(namaPasien)).append(" (").append(valOrDash(jkPasienTeks)).append(")\n");
        sb.append("No. Rekam Medis (No. RM): ").append(valOrDash(noRm)).append("\n");
        sb.append("Tempat / Tanggal Lahir / Umur: ")
          .append(tmpLahirPasien.equals("") ? "" : (tmpLahirPasien + ", "))
          .append(valOrDash(tglLahirPasienIndo))
          .append(umurTeks.equals("") ? "" : (" / " + umurTeks)).append("\n");
        sb.append("NIK Pasien: ").append(valOrDash(nikPasien))
          .append(" | No. Telepon / HP: ").append(valOrDash(noTelp)).append("\n");
        sb.append("Alamat Pasien: ").append(valOrDash(alamatPasien)).append("\n");

        sb.append("A. SKALA PENILAIAN GEJALA PALIATIF (Skor 0-10; 0=Tidak Mengganggu, 10=Sangat Mengganggu):\n");
        sb.append("1. Tidur: ").append(valOrDash(rs.getString("skor_tidur")))
          .append(" | 2. Makan: ").append(valOrDash(rs.getString("skor_makan")))
          .append(" | 3. Mual: ").append(valOrDash(rs.getString("skor_mual")))
          .append(" | 4. Gangguan Usus: ").append(valOrDash(rs.getString("skor_usus"))).append("\n");
        sb.append("5. Sesak Nafas: ").append(valOrDash(rs.getString("skor_nafas")))
          .append(" | 6. Kelelahan: ").append(valOrDash(rs.getString("skor_lelah")))
          .append(" | 7. Skala Nyeri: ").append(valOrDash(rs.getString("skor_nyeri"))).append("\n");
        sb.append("Total Skor: ").append(valOrDash(rs.getString("total_skor")))
          .append(" (Kategori: ").append(valOrDash(rs.getString("kategori_gejala"))).append(")")
          .append(" | Rekomendasi Paket Asuhan: ").append(valOrDash(rs.getString("paket_asuhan"))).append("\n");

        sb.append("B. SKOR KEPARAHAN MASALAH (24 JAM TERAKHIR) & MANAJEMEN GEJALA:\n");
        sb.append("- Nyeri: ").append(valOrDash(rs.getString("b_nyeri"))).append(" -> ").append(valOrDash(rs.getString("b_nyeri_paket"))).append("\n");
        sb.append("- Gejala Lain (Death Rattle/Gasping/Delirium): ").append(valOrDash(rs.getString("b_gejala_lain"))).append(" -> ").append(valOrDash(rs.getString("b_gejala_lain_paket"))).append("\n");
        sb.append("- Psikologis / Spiritual: ").append(valOrDash(rs.getString("b_psiko_spiritual"))).append(" -> ").append(valOrDash(rs.getString("b_psiko_spiritual_paket"))).append("\n");
        sb.append("- Keluarga / Caregiver: ").append(valOrDash(rs.getString("b_keluarga"))).append(" -> ").append(valOrDash(rs.getString("b_keluarga_paket"))).append("\n");

        sb.append("C & D. ORIENTASI & KEPRIHATINAN SPIRITUAL PASIEN DAN KELUARGA:\n");
        sb.append("- Butuh Pelayanan Spiritual / Rohani: ").append(valOrDash(rs.getString("spiritual_butuh"))).append("\n");
        sb.append("- Jenis Kepercayaan / Agama Pasien: ").append(valOrDash(rs.getString("jenis_kepercayaan"))).append("\n");
        sb.append("- Keprihatinan Spiritual (Putus asa / Merasa bersalah / Distress Spiritual): ").append(valOrDash(rs.getString("keprihatinan_spiritual"))).append("\n");

        sb.append("E. STATUS PSIKOSOSIAL DAN LINGKUNGAN RUMAH:\n");
        sb.append("- Hubungan dengan Keluarga: ").append(valOrDash(rs.getString("hubungan_keluarga"))).append("\n");
        sb.append("- Kelayakan Tempat Tinggal / Hambatan Adat Lingkungan: ").append(valOrDash(rs.getString("kelayakan_tinggal"))).append("\n");
        sb.append("- Kesiapan & Kesanggupan Merawat Pasien di Rumah: ").append(valOrDash(rs.getString("perawatan_rumah"))).append("\n");
        sb.append("- Reaksi Emosional Pasien terhadap Penyakit: ").append(valOrDash(rs.getString("reaksi_penyakit"))).append("\n");

        sb.append("F. KEBUTUHAN BANTUAN PELAYANAN & PENGAMBILAN KEPUTUSAN MEDIS (HPK 2.2):\n");
        sb.append("- Pihak Keluarga Yang Dihubungi / Wali Pengambil Keputusan: ").append(valOrDash(rs.getString("pihak_dihubungi"))).append("\n");
        sb.append("- Kebutuhan Alternatif Pelayanan (ICU / Hospis / Rawat Rumah): ").append(valOrDash(rs.getString("kebutuhan_alternatif"))).append("\n");
        sb.append("- Faktor Risiko Keluarga Ditinggalkan (Bereavement Risk): ").append(valOrDash(rs.getString("faktor_risiko_keluarga"))).append("\n");
        sb.append("- Potensi Reaksi Duka Cita Patologis: ").append(valOrDash(rs.getString("potensi_reaksi_patologis"))).append("\n");
        sb.append("- Status Keputusan Asuhan Medis (STARKES HPK 2.2): ").append(valOrDash(rs.getString("keputusan_asuhan"))).append("\n");

        sb.append("G. TANDA / GEJALA YANG MENGARAH PADA AKHIR HAYAT:\n");
        sb.append("- Tanda Akhir Hayat: ").append(valOrDash(rs.getString("tanda_akhir_hayat")))
          .append(nz(rs.getString("tanda_lainnya")).equals("") ? "" : (" | Lainnya: " + nz(rs.getString("tanda_lainnya")))).append("\n");

        sb.append("H. PENGKAJIAN FISIK:\n");
        sb.append("- Kesadaran: ").append(valOrDash(rs.getString("kesadaran")))
          .append(" | GCS: ").append(valOrDash(rs.getString("gcs"))).append("\n");
        sb.append("- Pernapasan (RR): ").append(valOrDash(rs.getString("rr"))).append(" x/mnt")
          .append(" | Pola Napas: ").append(valOrDash(rs.getString("pola_napas"))).append("\n");
        sb.append("- Sirkulasi: TD ").append(valOrDash(rs.getString("td"))).append(" mmHg")
          .append(" | Nadi ").append(valOrDash(rs.getString("nadi"))).append(" x/mnt")
          .append(" | Akral: ").append(valOrDash(rs.getString("akral"))).append("\n");
        sb.append("- Skala Nyeri (0-10): ").append(valOrDash(rs.getString("skor_nyeri")))
          .append(" | Lokasi Nyeri: ").append(valOrDash(rs.getString("lokasi_nyeri"))).append("\n");
        sb.append("- Status Nutrisi & Hidrasi: ").append(valOrDash(rs.getString("status_nutrisi")))
          .append(" / ").append(valOrDash(rs.getString("status_hidrasi"))).append("\n");
        sb.append("- Eliminasi (Urine / BAB): ").append(valOrDash(rs.getString("eliminasi_urine")))
          .append(" / ").append(valOrDash(rs.getString("eliminasi_bab"))).append("\n");
        sb.append("- Kondisi Kulit / Risiko Dekubitus: ").append(valOrDash(rs.getString("kondisi_kulit")))
          .append(" / ").append(valOrDash(rs.getString("risiko_dekubitus"))).append("\n");
        sb.append("- Gejala Lain (mual, sesak, cemas, dll): ").append(valOrDash(rs.getString("gejala_lain_fisik"))).append("\n");

        sb.append("I. PENGKAJIAN PSIKOLOGIS PASIEN & KELUARGA:\n");
        sb.append("- Psikologis: ").append(valOrDash(rs.getString("psikologis"))).append("\n");
        sb.append("- Uraian / Respon Emosional Pasien & Keluarga: ").append(valOrDash(rs.getString("uraian_emosional"))).append("\n");

        sb.append("J. PENGKAJIAN SOSIAL:\n");
        sb.append("- Caregiver / Penanggung Jawab Utama: ").append(valOrDash(caregiver))
          .append(" | Hubungan dengan Pasien: ").append(valOrDash(hubCaregiver)).append("\n");
        sb.append("- Dukungan Keluarga & Lingkungan: ").append(valOrDash(rs.getString("dukungan_keluarga"))).append("\n");
        String ketKendala = nz(rs.getString("ket_kendala"));
        sb.append("- Kendala Sosial / Ekonomi: ").append(valOrDash(rs.getString("kendala_sosial_ekonomi")))
          .append(ketKendala.equals("") ? "" : (" - " + ketKendala)).append("\n");

        sb.append("K. PENGKAJIAN SPIRITUAL, AGAMA & BUDAYA:\n");
        sb.append("- Agama / Kepercayaan: ").append(valOrDash(rs.getString("jenis_kepercayaan")))
          .append(" | Suku / Budaya: ").append(valOrDash(rs.getString("suku_budaya"))).append("\n");
        sb.append("- Kebutuhan Ritual Keagamaan: ").append(valOrDash(rs.getString("kebutuhan_ritual"))).append("\n");
        sb.append("- Permintaan Pendampingan Rohaniwan: ").append(valOrDash(rs.getString("pendampingan_rohaniwan"))).append("\n");
        sb.append("- Nilai / Pantangan Budaya Khusus: ").append(valOrDash(rs.getString("pantangan_budaya"))).append("\n");

        sb.append("L. PREFERENSI & KEPUTUSAN PERAWATAN:\n");
        sb.append("- Preferensi Keputusan: ").append(valOrDash(rs.getString("preferensi_keputusan"))).append("\n");
        sb.append("- Tempat Meninggal yang Diinginkan: ").append(valOrDash(rs.getString("tempat_meninggal"))).append("\n");
        sb.append("- Keterangan Tambahan Keputusan: ").append(valOrDash(rs.getString("ket_keputusan"))).append("\n");

        sb.append("M. KEBUTUHAN EDUKASI KELUARGA:\n");
        sb.append("- Edukasi Keluarga: ").append(valOrDash(rs.getString("edukasi_keluarga")))
          .append(nz(rs.getString("edukasi_lainnya")).equals("") ? "" : (" | Lainnya: " + nz(rs.getString("edukasi_lainnya")))).append("\n");

        sb.append("N. RENCANA ASUHAN / TINDAK LANJUT:\n");
        sb.append(valOrDash(rs.getString("rencana_asuhan"))).append("\n");

        sb.append("O. CATATAN TAMBAHAN:\n");
        sb.append(valOrDash(rs.getString("catatan_tambahan"))).append("\n");

        sb.append("Ditetapkan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglAsesmenIndo))
          .append(" | Perawat / Petugas Penilai: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(")")
          .append(" | DPJP: ").append(valOrDash(nmDpjp))
          .append(" | Keluarga / Wali: ").append(valOrDash(caregiver))
          .append(hubCaregiver.equals("") ? "" : (" (" + hubCaregiver + ")")).append(".");
        in.ditemukanDataLokal = true;
        in.narasiTeks = sb.toString();
    }

    private void muatAldrette(InputDokumen in, String nmPasien) {
        muatAldretteQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatAldretteByTanggal(String noRawat, String tanggal) {
        InputDokumen in = new InputDokumen();
        if (!muatAldretteQuery(in, "where s.no_rawat=? and s.tanggal=? limit 1", nz(noRawat), nz(tanggal))) {
            return null;
        }
        return in;
    }

    private boolean muatAldretteQuery(InputDokumen in, String whereClause, String... params) {
        String sql = "select s.no_rawat, s.tanggal, s.penilaian_skala1, s.penilaian_nilai1, "
                + "s.penilaian_skala2, s.penilaian_nilai2, s.penilaian_skala3, s.penilaian_nilai3, "
                + "s.penilaian_skala4, s.penilaian_nilai4, s.penilaian_skala5, s.penilaian_nilai5, "
                + "s.penilaian_totalnilai, s.keluar, s.instruksi, "
                + "s.kd_dokter, ifnull(d.nm_dokter,'') as nm_dokter, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from skor_aldrette_pasca_anestesi s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join dokter d on d.kd_dokter=s.kd_dokter "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = hapusMillis(rs.getString("tanggal"));
                String kdDokter = nz(rs.getString("kd_dokter"));
                String nmDokter = nz(rs.getString("nm_dokter"));
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = !kdDokter.equals("") ? kdDokter : nipPetugas;

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglJamIndo = tglJamIndoKolom(rs, "tanggal");
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("MONITORING SKOR ALDRETTE PASCA ANESTESI (CATATAN KAMAR PEMULIHAN)\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal & Jam: ").append(valOrDash(tglJamIndo)).append("\n");
                sb.append("Identitas Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, false);

                sb.append("Kriteria Penilaian Skor Aldrette:\n");
                sb.append("1. Aktivitas: ").append(valOrDash(rs.getString("penilaian_skala1")))
                  .append(" (Skor: ").append(valOrDash(rs.getString("penilaian_nilai1"))).append(")\n");
                sb.append("2. Respirasi: ").append(valOrDash(rs.getString("penilaian_skala2")))
                  .append(" (Skor: ").append(valOrDash(rs.getString("penilaian_nilai2"))).append(")\n");
                sb.append("3. Tekanan Darah: ").append(valOrDash(rs.getString("penilaian_skala3")))
                  .append(" (Skor: ").append(valOrDash(rs.getString("penilaian_nilai3"))).append(")\n");
                sb.append("4. Kesadaran: ").append(valOrDash(rs.getString("penilaian_skala4")))
                  .append(" (Skor: ").append(valOrDash(rs.getString("penilaian_nilai4"))).append(")\n");
                sb.append("5. Warna Kulit: ").append(valOrDash(rs.getString("penilaian_skala5")))
                  .append(" (Skor: ").append(valOrDash(rs.getString("penilaian_nilai5"))).append(")\n");
                sb.append("TOTAL SKOR: ").append(valOrDash(rs.getString("penilaian_totalnilai")))
                  .append(" (Pasien bisa dipindahkan ke ruang perawatan bila skor minimal 8)\n");
                sb.append("Keluar: ").append(valOrDash(rs.getString("keluar"))).append("\n");
                sb.append("Instruksi / Tindakan di Ruang Pemulihan (RR): ").append(valOrDash(rs.getString("instruksi"))).append("\n");
                sb.append("Ditetapkan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglJamIndo))
                  .append(" | Perawat RR / Anestesi: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(")")
                  .append(" | Dokter Anestesi: ").append(valOrDash(nmDokter)).append(" (Kode: ").append(valOrDash(kdDokter)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatAldretteQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatSedasiAnestesi(InputDokumen in, String nmPasien) {
        muatSedasiAnestesiQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatSedasiAnestesiByTanggal(String noRawat, String tanggal) {
        InputDokumen in = new InputDokumen();
        if (!muatSedasiAnestesiQuery(in, "where s.no_rawat=? and s.tanggal=? limit 1", nz(noRawat), nz(tanggal))) {
            return null;
        }
        return in;
    }

    private boolean muatSedasiAnestesiQuery(InputDokumen in, String whereClause, String... params) {
        String sql = "select s.*, "
                + "ifnull(da.nm_dokter,'') as dokteranestesi, ifnull(db.nm_dokter,'') as dokterbedah, "
                + "ifnull(pa.nama,'') as petugasanestesi, ifnull(pb.nama,'') as petugasbedah, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.gol_darah,'') as gol_darah, "
                + "ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from catatan_anestesi_sedasi s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join dokter da on da.kd_dokter=s.kd_dokter_anestesi "
                + "left join dokter db on db.kd_dokter=s.kd_dokter_bedah "
                + "left join petugas pa on pa.nip=s.nip_perawat_anestesi "
                + "left join petugas pb on pb.nip=s.nip_perawat_ok "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = hapusMillis(rs.getString("tanggal"));
                String kdDokterAnestesi = nz(rs.getString("kd_dokter_anestesi"));
                String nipPerawatAnestesi = nz(rs.getString("nip_perawat_anestesi"));
                in.kdDokterAtauNip = !kdDokterAnestesi.equals("") ? kdDokterAnestesi : nipPerawatAnestesi;

                String nmRs = namaRumahSakit();
                String tglJamIndo = tglJamIndoKolom(rs, "tanggal");
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("CATATAN ANASTESI - SEDASI\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal: ").append(valOrDash(tglJamIndo)).append("\n");
                sb.append("Identitas Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, false);
                sb.append("Tim Medis & Diagnosa:\n");
                sb.append("- DPJP Anestesi: ").append(valOrDash(rs.getString("dokteranestesi")))
                  .append(" | Perawat Anestesi: ").append(valOrDash(rs.getString("petugasanestesi"))).append("\n");
                sb.append("- DPJP Bedah: ").append(valOrDash(rs.getString("dokterbedah")))
                  .append(" | Perawat Bedah: ").append(valOrDash(rs.getString("petugasbedah"))).append("\n");
                sb.append("- Diagnosa Pra-Bedah: ").append(valOrDash(rs.getString("diagnosa_pre_bedah")))
                  .append(" | Tindakan: ").append(valOrDash(rs.getString("tindakan_jenis_pembedahan")))
                  .append(" | Diagnosa Pasca-Bedah: ").append(valOrDash(rs.getString("diagnosa_pasca_bedah"))).append("\n");

                sb.append("I. PENGKAJIAN PRA INDUKSI:\n");
                sb.append("- Jam: ").append(valOrDash(rs.getString("pre_induksi_jam")))
                  .append(" | Kesadaran: ").append(valOrDash(rs.getString("pre_induksi_kesadaran")))
                  .append(" | TD: ").append(valOrDash(rs.getString("pre_induksi_td"))).append(" mmHg")
                  .append(" | Nadi: ").append(valOrDash(rs.getString("pre_induksi_nadi"))).append(" x/m")
                  .append(" | RR: ").append(valOrDash(rs.getString("pre_induksi_rr"))).append(" x/m")
                  .append(" | Suhu: ").append(valOrDash(rs.getString("pre_induksi_suhu"))).append(" C")
                  .append(" | SpO2: ").append(valOrDash(rs.getString("pre_induksi_o2"))).append("\n");
                sb.append("- Antropometri & Darah: TB ").append(valOrDash(rs.getString("pre_induksi_tb"))).append(" cm")
                  .append(" | BB ").append(valOrDash(rs.getString("pre_induksi_bb"))).append(" kg")
                  .append(" | Gol. Darah ").append(valOrDash(rs.getString("gol_darah")))
                  .append(" | Rhesus ").append(valOrDash(rs.getString("pre_induksi_rhesus"))).append("\n");
                sb.append("- Lab Pra Induksi: HB ").append(valOrDash(rs.getString("pre_induksi_hb"))).append(" gr/dl")
                  .append(" | HT ").append(valOrDash(rs.getString("pre_induksi_ht"))).append(" %")
                  .append(" | Leko ").append(valOrDash(rs.getString("pre_induksi_leko"))).append(" /ul")
                  .append(" | Trombo ").append(valOrDash(rs.getString("pre_induksi_trombo"))).append(" /ul")
                  .append(" | BT-CT ").append(valOrDash(rs.getString("pre_induksi_btct"))).append(" menit")
                  .append(" | GDS ").append(valOrDash(rs.getString("pre_induksi_gds"))).append(" mg/dl\n");
                sb.append("- Lain-lain: ").append(valOrDash(rs.getString("pre_induksi_lainlain"))).append("\n");

                sb.append("II. TEKNIK & ALAT KHUSUS:\n");
                sb.append("- TCI: ").append(valOrDash(rs.getString("teknik_alat_tci")))
                  .append(" | Glidescope: ").append(valOrDash(rs.getString("teknik_alat_glidescopi")))
                  .append(" | Stimulator Saraf: ").append(valOrDash(rs.getString("teknik_alat_stimulator_saraf")))
                  .append(" | CPB: ").append(valOrDash(rs.getString("teknik_alat_cpb")))
                  .append(" | Hipotensi: ").append(valOrDash(rs.getString("teknik_alat_hiopotensi")))
                  .append(" | Bronkoskopi: ").append(valOrDash(rs.getString("teknik_alat_broncoskopy")))
                  .append(" | USG: ").append(valOrDash(rs.getString("teknik_alat_usg")))
                  .append(" | Ventilator: ").append(valOrDash(rs.getString("teknik_alat_ventilasi")))
                  .append(" | Lainnya: ").append(valOrDash(rs.getString("teknik_alat_lainlain"))).append("\n");

                sb.append("III. MONITORING:\n");
                sb.append("- EtCO2: ").append(valOrDash(rs.getString("monitoring_etco")))
                  .append(" | Stetoskop: ").append(valOrDash(rs.getString("monitoring_stetoskop")))
                  .append(" | Cath A. Pulmo: ").append(valOrDash(rs.getString("monitoring_cath_a_pulmo")))
                  .append(" | NGT: ").append(valOrDash(rs.getString("monitoring_ngt")))
                  .append(" | SpO2: ").append(valOrDash(rs.getString("monitoring_spo2")))
                  .append(" | NIBP: ").append(valOrDash(rs.getString("monitoring_nibp")))
                  .append(" | Kateter Urine: ").append(valOrDash(rs.getString("monitoring_kateter")))
                  .append(" | BIS: ").append(valOrDash(rs.getString("monitoring_bis")))
                  .append(" | Temp: ").append(valOrDash(rs.getString("monitoring_temp"))).append("\n");
                sb.append("- CVP: ").append(valOrDashKet(rs, "monitoring_cvp", "monitoring_cvp_keterangan"))
                  .append(" | Arteri Line: ").append(valOrDashKet(rs, "monitoring_arteri", "monitoring_arteri_keterangan"))
                  .append(" | EKG Lead: ").append(valOrDashKet(rs, "monitoring_ekg", "monitoring_ekg_keterangan"))
                  .append(" | Lain-lain: ").append(valOrDash(rs.getString("monitoring_lainlain"))).append("\n");

                sb.append("IV. STATUS FISIK:\n");
                sb.append("- Angka ASA: ").append(valOrDash(rs.getString("status_fisik_asa")))
                  .append(" | Alergi: ").append(valOrDashKet(rs, "status_fisik_alergi", "status_fisik_alergi_keterangan"))
                  .append(" | Penyulit Pra Anestesi/Sedasi: ").append(valOrDash(rs.getString("status_fisik_penyulit_sedasi"))).append("\n");

                sb.append("V. PERENCANAAN:\n");
                sb.append("- Lanjut Tindakan: ").append(valOrDash(rs.getString("perencanaan_lanjut")))
                  .append(" | Sedasi: ").append(valOrDashKet(rs, "perencanaan_lanjut_sedasi", "perencanaan_lanjut_sedasi_keterangan"))
                  .append(" | Spinal: ").append(valOrDash(rs.getString("perencanaan_lanjut_spinal")))
                  .append(" | Epidural: ").append(valOrDash(rs.getString("perencanaan_lanjut_epidural"))).append("\n");
                sb.append("- Anestesi Umum: ").append(valOrDashKet(rs, "perencanaan_lanjut_anestesi_umum", "perencanaan_lanjut_anestesi_umum_keterangan"))
                  .append(" | Blok Perifer: ").append(valOrDashKet(rs, "perencanaan_lanjut_blok_perifer", "perencanaan_lanjut_blok_perifer_keterangan")).append("\n");
                sb.append("- Batal Tindakan: ").append(valOrDash(rs.getString("perencanaan_batal")))
                  .append(" | Alasan Batal Tindakan: ").append(valOrDash(rs.getString("perencanaan_batal_alasan"))).append(".");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatSedasiAnestesiQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatCairan(InputDokumen in, String nmPasien) {
        muatCairanQuery(in, "where c.no_rawat=? order by c.tgl_perawatan desc, c.jam_rawat desc limit 1", in.noRawat);
    }

    public InputDokumen muatCairanByWaktu(String noRawat, String tglJam) {
        String[] parts = pecahTglJam(tglJam);
        if (parts[0].equals("")) return null;
        InputDokumen in = new InputDokumen();
        String where = parts[1].equals("")
                ? "where c.no_rawat=? and c.tgl_perawatan=? order by c.jam_rawat desc limit 1"
                : "where c.no_rawat=? and c.tgl_perawatan=? and c.jam_rawat=? limit 1";
        boolean ok = parts[1].equals("")
                ? muatCairanQuery(in, where, nz(noRawat), parts[0])
                : muatCairanQuery(in, where, nz(noRawat), parts[0], parts[1]);
        return ok ? in : null;
    }

    private boolean muatCairanQuery(InputDokumen in, String whereClause, String... params) {
        String sql = "select c.no_rawat, c.tgl_perawatan, c.jam_rawat, c.infus, c.tranfusi, c.minum, c.urine, "
                + "c.drain, c.ngt, c.iwl, c.keseimbangan, c.keterangan, c.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, r.tgl_registrasi, r.jam_reg, " + SQL_ALAMAT_PASIEN + " "
                + "from catatan_keseimbangan_cairan c "
                + "join reg_periksa r on r.no_rawat=c.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=c.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("tgl_perawatan")) + " " + nz(rs.getString("jam_rawat"));
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = nipPetugas;

                in.intakeEnteral = parseAngka(rs.getString("minum")) + parseAngka(rs.getString("ngt"));
                in.intakeIv = parseAngka(rs.getString("infus")) + parseAngka(rs.getString("tranfusi"));
                in.outputUrine = parseAngka(rs.getString("urine"));
                in.outputLain = parseAngka(rs.getString("drain")) + parseAngka(rs.getString("iwl"));
                in.balanceTotal = parseAngka(rs.getString("keseimbangan"));

                String nmRs = namaRumahSakit();
                String tglPerawatanIndo = tglIndoKolom(rs, "tgl_perawatan");
                String tglMasukIndo = tglIndoKolom(rs, "tgl_registrasi");
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("FORMULIR CATATAN KESEIMBANGAN CAIRAN\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tgl/Jam Masuk: ").append(valOrDash(tglMasukIndo)).append(" ").append(nz(rs.getString("jam_reg")))
                  .append(" | Tgl/Jam Catatan: ").append(valOrDash(tglPerawatanIndo)).append(" ").append(nz(rs.getString("jam_rawat"))).append("\n");
                sb.append("Identitas Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, false);
                sb.append("Input Cairan (mL): Infus=").append(valOrDash(rs.getString("infus")))
                  .append(" | Tranfusi=").append(valOrDash(rs.getString("tranfusi")))
                  .append(" | Minum=").append(valOrDash(rs.getString("minum")))
                  .append(" | NGT/Oral=").append(valOrDash(rs.getString("ngt")))
                  .append(" (Enteral=").append(in.intakeEnteral).append(" mL, IV=").append(in.intakeIv).append(" mL)\n");
                sb.append("Output Cairan (mL): Urine/Feses=").append(valOrDash(rs.getString("urine")))
                  .append(" | Drain=").append(valOrDash(rs.getString("drain")))
                  .append(" | IWL=").append(valOrDash(rs.getString("iwl"))).append("\n");
                sb.append("Keseimbangan Cairan (Balance): ").append(valOrDash(rs.getString("keseimbangan"))).append(" mL\n");
                sb.append("Keterangan: ").append(valOrDash(rs.getString("keterangan")))
                  .append(" | Petugas: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatCairanQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatGrafikIcu(InputDokumen in, String nmPasien) {
        muatGrafikIcuQuery(in, "where i.no_rawat=? order by i.tgl_perawatan desc, i.jam_rawat desc limit 1", in.noRawat);
    }

    public InputDokumen muatGrafikIcuByWaktu(String noRawat, String tglJam) {
        String[] parts = pecahTglJam(tglJam);
        if (parts[0].equals("")) return null;
        InputDokumen in = new InputDokumen();
        String where = parts[1].equals("")
                ? "where i.no_rawat=? and i.tgl_perawatan=? order by i.jam_rawat desc limit 1"
                : "where i.no_rawat=? and i.tgl_perawatan=? and i.jam_rawat=? limit 1";
        boolean ok = parts[1].equals("")
                ? muatGrafikIcuQuery(in, where, nz(noRawat), parts[0])
                : muatGrafikIcuQuery(in, where, nz(noRawat), parts[0], parts[1]);
        return ok ? in : null;
    }

    private boolean muatGrafikIcuQuery(InputDokumen in, String whereClause, String... params) {
        String sql = "select i.no_rawat, i.tgl_perawatan, i.jam_rawat, i.bb, i.tb, i.iwl_24jam, i.dx_medis, i.nip, "
                + "ifnull(pt.nama, ifnull(pg.nama,'')) as nm_petugas, "
                + "ifnull(h.tekanan_darah,'') as td, ifnull(h.temperatur,'') as temperatur, "
                + "ifnull(h.hr,'') as hr, ifnull(h.rr,'') as rr, ifnull(h.map,'') as map, "
                + "ifnull(h.spo2,'') as spo2, ifnull(h.cvp,'') as cvp, ifnull(h.ekg,'') as ekg, "
                + "ifnull(nf.type_nafas,'') as type_nafas, ifnull(nf.resp_rate,'') as resp_rate, "
                + "ifnull(nf.fi_o2,'') as fi_o2, ifnull(nf.tidal_volume,'') as tidal_volume, "
                + "ifnull(nf.minute_volume,'') as minute_volume, ifnull(nf.peep,'') as peep, "
                + "ifnull(nf.pip,'') as pip, ifnull(nf.tin,'') as tin, ifnull(nf.i_e,'') as i_e, "
                + "ifnull(nf.ukuran_ett,'') as ukuran_ett, ifnull(nf.o2_saturasi,'') as o2_saturasi, "
                + "ifnull(nu.kesadaran,'') as kesadaran, ifnull(nu.gcs,'') as gcs, "
                + "ifnull(nu.pupil_rl,'') as pupil_rl, ifnull(nu.reaksi_pupil_rl,'') as reaksi_pupil_rl, "
                + "ifnull(nu.skor_rass,'') as skor_rass, ifnull(nu.skor_cpot,'') as skor_cpot, "
                + "ifnull(bl.metabolisme_irigasi,'') as metabolisme_irigasi, ifnull(bl.minum_makan,'') as minum_makan, "
                + "ifnull(bl.infus_obat,'') as infus_obat, ifnull(bl.transfusi_jenis,'') as transfusi_jenis, "
                + "ifnull(bl.drain_bleeding,'') as drain_bleeding, ifnull(bl.muntahan_ngt,'') as muntahan_ngt, "
                + "ifnull(bl.urine,'') as urine, ifnull(bl.urine_kgbb,'') as urine_kgbb, "
                + "ifnull(bl.bab,'') as bab, ifnull(bl.iwl,'') as iwl, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, r.tgl_registrasi, " + SQL_ALAMAT_PASIEN + " "
                + "from catatan_observasi_icu i "
                + "join reg_periksa r on r.no_rawat=i.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=i.nip "
                + "left join pegawai pg on pg.nik=i.nip "
                + "left join catatan_observasi_icu_hemodinamik h on h.no_rawat=i.no_rawat and h.tgl_perawatan=i.tgl_perawatan and h.jam_rawat=i.jam_rawat "
                + "left join catatan_observasi_icu_pernafasan nf on nf.no_rawat=i.no_rawat and nf.tgl_perawatan=i.tgl_perawatan and nf.jam_rawat=i.jam_rawat "
                + "left join catatan_observasi_icu_neuro nu on nu.no_rawat=i.no_rawat and nu.tgl_perawatan=i.tgl_perawatan and nu.jam_rawat=i.jam_rawat "
                + "left join catatan_observasi_icu_balance bl on bl.no_rawat=i.no_rawat and bl.tgl_perawatan=i.tgl_perawatan and bl.jam_rawat=i.jam_rawat "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                String tglPerawatan = nz(rs.getString("tgl_perawatan"));
                String jamRawat = nz(rs.getString("jam_rawat"));
                in.noDokumen = tglPerawatan + " " + jamRawat;
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = nipPetugas;

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglIndo = tglIndoKolom(rs, "tgl_perawatan");
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("CATATAN OBSERVASI DAN VENTILATOR RAWAT INTENSIF (ICU)\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal / Jam Observasi: ").append(valOrDash(tglIndo)).append(" ").append(jamRawat).append("\n");
                sb.append("Identitas Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, false);
                sb.append("Data Awal: BB=").append(valOrDash(rs.getString("bb"))).append(" Kg")
                  .append(" | TB=").append(valOrDash(rs.getString("tb"))).append(" cm")
                  .append(" | IWL 24 Jam=").append(valOrDash(rs.getString("iwl_24jam"))).append(" cc")
                  .append(" | Diagnosa Medis=").append(valOrDash(rs.getString("dx_medis"))).append("\n");

                sb.append("HAEMODINAMIK: TD=").append(valOrDash(rs.getString("td")))
                  .append(" | Temp=").append(valOrDash(rs.getString("temperatur")))
                  .append(" | HR=").append(valOrDash(rs.getString("hr")))
                  .append(" | RR=").append(valOrDash(rs.getString("rr")))
                  .append(" | MAP=").append(valOrDash(rs.getString("map")))
                  .append(" | SpO2=").append(valOrDash(rs.getString("spo2")))
                  .append(" | CVP=").append(valOrDash(rs.getString("cvp")))
                  .append(" | EKG=").append(valOrDash(rs.getString("ekg"))).append("\n");

                sb.append("PERNAFASAN & VENTILATOR: Mode=").append(valOrDash(rs.getString("type_nafas")))
                  .append(" | Resp.Rate=").append(valOrDash(rs.getString("resp_rate")))
                  .append(" | FiO2=").append(valOrDash(rs.getString("fi_o2")))
                  .append(" | Tidal Vol=").append(valOrDash(rs.getString("tidal_volume")))
                  .append(" | Minute Vol=").append(valOrDash(rs.getString("minute_volume")))
                  .append(" | PEEP=").append(valOrDash(rs.getString("peep")))
                  .append(" | PIP=").append(valOrDash(rs.getString("pip")))
                  .append(" | TIN=").append(valOrDash(rs.getString("tin")))
                  .append(" | I:E=").append(valOrDash(rs.getString("i_e")))
                  .append(" | Ukuran ETT=").append(valOrDash(rs.getString("ukuran_ett")))
                  .append(" | O2 Saturasi=").append(valOrDash(rs.getString("o2_saturasi"))).append("\n");

                sb.append("NEURO & SKORING: Kesadaran=").append(valOrDash(rs.getString("kesadaran")))
                  .append(" | GCS=").append(valOrDash(rs.getString("gcs")))
                  .append(" | Pupil R/L=").append(valOrDash(rs.getString("pupil_rl")))
                  .append(" | Reaksi Pupil R/L=").append(valOrDash(rs.getString("reaksi_pupil_rl")))
                  .append(" | Skor RASS=").append(valOrDash(rs.getString("skor_rass")))
                  .append(" | Skor CPOT=").append(valOrDash(rs.getString("skor_cpot"))).append("\n");

                sb.append("BALANCE CAIRAN: Masuk (Metab/Irigasi=").append(valOrDash(rs.getString("metabolisme_irigasi")))
                  .append(", Minum/Makan=").append(valOrDash(rs.getString("minum_makan")))
                  .append(", Infus/Obat=").append(valOrDash(rs.getString("infus_obat")))
                  .append(", Transfusi=").append(valOrDash(rs.getString("transfusi_jenis")))
                  .append(") | Keluar (Drain/Bleeding=").append(valOrDash(rs.getString("drain_bleeding")))
                  .append(", Muntahan/NGT=").append(valOrDash(rs.getString("muntahan_ngt")))
                  .append(", Urine=").append(valOrDash(rs.getString("urine"))).append(" cc [")
                  .append(valOrDash(rs.getString("urine_kgbb"))).append(" cc/kgBB/j]")
                  .append(", BAB=").append(valOrDash(rs.getString("bab")))
                  .append(", IWL=").append(valOrDash(rs.getString("iwl"))).append(")\n");

                String penunjang = muatIcuPenunjangRingkas(in.noRawat, tglPerawatan, jamRawat);
                if (!penunjang.equals("")) {
                    sb.append("PEMERIKSAAN PENUNJANG: ").append(penunjang).append("\n");
                }
                String alat = muatIcuAlatRingkas(in.noRawat);
                if (!alat.equals("")) {
                    sb.append("PEMASANGAN ALAT INVASIF: ").append(alat).append("\n");
                }
                sb.append("Ditetapkan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
                  .append(" | Perawat Penanggung Jawab: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatGrafikIcuQuery : " + e.getMessage());
        }
        return false;
    }

    private String muatIcuPenunjangRingkas(String noRawat, String tgl, String jam) {
        StringBuilder out = new StringBuilder();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select pemeriksaan, hasil from catatan_observasi_icu_penunjang "
                + "where no_rawat=? and tgl_perawatan=? and jam_rawat=?")) {
            ps.setString(1, noRawat);
            ps.setString(2, tgl);
            ps.setString(3, jam);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (out.length() > 0) out.append("; ");
                    out.append(valOrDash(rs.getString("pemeriksaan"))).append(": ").append(valOrDash(rs.getString("hasil")));
                }
            }
        } catch (Exception ignored) {}
        return out.toString();
    }

    private String muatIcuAlatRingkas(String noRawat) {
        StringBuilder out = new StringBuilder();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select infus_tgl, infus_ket, dc_tgl, dc_ket, ngt_tgl, ngt_ket, "
                + "cvc_tgl, cvc_ket, arteri_line_tgl, arteri_line_ket, ett_tgl, ett_ket "
                + "from catatan_observasi_icu_alat where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String[][] pairs = {
                        {"Infus", "infus_tgl", "infus_ket"},
                        {"DC", "dc_tgl", "dc_ket"},
                        {"NGT", "ngt_tgl", "ngt_ket"},
                        {"CVC", "cvc_tgl", "cvc_ket"},
                        {"Arteri Line", "arteri_line_tgl", "arteri_line_ket"},
                        {"ETT", "ett_tgl", "ett_ket"}
                    };
                    for (String[] p : pairs) {
                        String t = nz(rs.getString(p[1]));
                        String k = nz(rs.getString(p[2]));
                        if (!t.equals("") || !k.equals("")) {
                            if (out.length() > 0) out.append(" | ");
                            out.append(p[0]).append(": ").append(t.equals("") ? "-" : t)
                               .append(k.equals("") ? "" : (" (" + k + ")"));
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return out.toString();
    }

    private void muatNaikKelas(InputDokumen in, String nmPasien) {
        muatNaikKelasQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatNaikKelasByNoSurat(String noSurat) {
        InputDokumen in = new InputDokumen();
        if (!muatNaikKelasQuery(in, "where s.no_surat=? limit 1", nz(noSurat))) {
            return null;
        }
        return in;
    }

    private boolean muatNaikKelasQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select s.no_surat, s.no_rawat, s.tanggal, s.nama_pj, s.no_ktppj, s.pendidikan_pj, "
                + "s.alamatpj, s.no_telppj, s.ruang, s.kelas, s.hubungan, s.hak_kelas, "
                + "s.nama_alamat_keluarga_terdekat, s.bayar_secara, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from surat_persetujuan_rawat_inap s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_surat"));
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = nipPetugas;
                in.namaWali = bersihDash(rs.getString("nama_pj"));
                in.nikWali = bersihDash(rs.getString("no_ktppj"));
                in.alamatWali = bersihDash(rs.getString("alamatpj"));
                in.hpWali = bersihDash(rs.getString("no_telppj"));

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglIndo = tglIndoKolom(rs, "tanggal");
                String hakKelas = nz(rs.getString("hak_kelas"));
                String kelas = nz(rs.getString("kelas"));
                String ruang = nz(rs.getString("ruang"));
                String hub = nz(rs.getString("hubungan"));
                String bayarSecara = nz(rs.getString("bayar_secara"));
                String kelTerdekat = nz(rs.getString("nama_alamat_keluarga_terdekat"));
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("SURAT PERSETUJUAN RAWAT INAP / PERNYATAAN NAIK KELAS PERAWATAN\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Surat: ").append(valOrDash(in.noDokumen))
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal: ").append(valOrDash(tglIndo)).append("\n");

                sb.append("Saya yang bertanda tangan di bawah ini:\n");
                sb.append("Nama: ").append(valOrDash(in.namaWali))
                  .append(" | NIK: ").append(valOrDash(in.nikWali))
                  .append(" | Pendidikan: ").append(valOrDash(rs.getString("pendidikan_pj"))).append("\n");
                sb.append("Alamat: ").append(valOrDash(in.alamatWali))
                  .append(" | No. HP: ").append(valOrDash(in.hpWali))
                  .append(" | Hubungan dengan pasien: ").append(valOrDash(hub)).append("\n");

                sb.append("Dengan ini menyatakan dengan sesungguhnya memberikan persetujuan dilakukan rawat inap di ")
                  .append(nmRs).append(" serta setuju untuk:\n");
                sb.append("1. Memberikan keterangan tentang riwayat penyakit dan kesehatannya.\n");
                sb.append("2. Menjalani pemeriksaan fisik.\n");
                sb.append("3. Menjalani pemeriksaan penunjang.\n");
                sb.append("4. Mendapatkan tindakan medis non operatif serta tindakan perawatan yang dibutuhkan terkait dengan perawatan pasien.\n");
                sb.append("5. Memenuhi semua persyaratan administrasi yang diperlukan.\n");
                sb.append("6. Mentaati seluruh peraturan yang ditetapkan ").append(nmRs).append(".\n");
                sb.append("7. Bersedia mengganti peralatan yang hilang (peralatan makan, minum, sprei, selimut, dan lain-lain yang terdaftar dalam ruang rawat inap pasien) akibat kelalaian pasien dan keluarga.\n");

                sb.append("Terhadap Pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);
                sb.append("Hak Kelas Perawatan: ").append(valOrDash(hakKelas)).append("\n");
                sb.append("Kelas Perawatan yang Diinginkan: ").append(valOrDash(kelas))
                  .append(ruang.equals("") ? "" : (" (" + ruang + ")")).append("\n");
                sb.append("Cara Pembayaran: ").append(valOrDash(bayarSecara)).append("\n");
                sb.append("Bersedia menanggung selisih biaya perawatan apabila naik kelas perawatan (dari ")
                  .append(valOrDash(hakKelas)).append(" ke ").append(valOrDash(kelas)).append(").\n");
                sb.append("Demikian pernyataan ini dibuat dengan sesungguhnya tanpa adanya paksaan dari pihak manapun juga.\n");
                sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
                  .append(" | Yang Menyatakan (Pasien/Keluarga): ").append(valOrDash(in.namaWali))
                  .append(" | Saksi I (Keluarga): ").append(valOrDash(kelTerdekat))
                  .append(" | Saksi II (Petugas): ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatNaikKelasQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatKesanggupanBiaya(InputDokumen in, String nmPasien) {
        muatKesanggupanBiayaQuery(in, "where s.no_rawat=? order by s.tanggal desc limit 1", in.noRawat);
    }

    public InputDokumen muatKesanggupanBiayaByNoSurat(String noSurat) {
        InputDokumen in = new InputDokumen();
        if (!muatKesanggupanBiayaQuery(in, "where s.no_surat=? limit 1", nz(noSurat))) {
            return null;
        }
        return in;
    }

    private boolean muatKesanggupanBiayaQuery(InputDokumen in, String whereClause, String param) {
        String sql = "select s.no_surat, s.no_rawat, s.tanggal, s.nama_pj, s.no_ktppj, s.tempat_lahirpj, "
                + "s.lahirpj, s.jkpj, s.alamatpj, s.hubungan, s.no_telp, s.nip, ifnull(pt.nama,'') as nm_petugas, "
                + "p.no_rkm_medis, p.nm_pasien, p.jk as jk_pasien, p.tgl_lahir, ifnull(p.tmp_lahir,'') as tmp_lahir, "
                + "ifnull(p.pekerjaan,'') as pekerjaan, ifnull(p.no_ktp,'') as no_ktp_pasien, ifnull(p.no_tlp,'') as no_tlp_pasien, "
                + "r.umurdaftar, r.sttsumur, " + SQL_ALAMAT_PASIEN + " "
                + "from surat_pernyataan_pasien_umum s "
                + "join reg_periksa r on r.no_rawat=s.no_rawat "
                + "join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join petugas pt on pt.nip=s.nip "
                + SQL_JOIN_WILAYAH_PASIEN + whereClause;
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                in.ditemukanDataLokal = true;
                in.noRawat = nz(rs.getString("no_rawat"));
                in.noDokumen = nz(rs.getString("no_surat"));
                String nipPetugas = nz(rs.getString("nip"));
                String nmPetugas = nz(rs.getString("nm_petugas"));
                in.kdDokterAtauNip = nipPetugas;
                in.namaWali = bersihDash(rs.getString("nama_pj"));
                in.nikWali = bersihDash(rs.getString("no_ktppj"));
                in.tglLahirWali = bersihDash(rs.getString("lahirpj"));
                String jkPjKode = nz(rs.getString("jkpj"));
                in.jkWali = ("L".equalsIgnoreCase(jkPjKode) || "Laki-laki".equalsIgnoreCase(jkPjKode)) ? "male" : "female";
                in.alamatWali = bersihDash(rs.getString("alamatpj"));
                in.hpWali = bersihDash(rs.getString("no_telp"));

                String nmRs = namaRumahSakit();
                String kotaRs = kotaRumahSakit();
                String tglIndo = tglIndoKolom(rs, "tanggal");
                String tglLahirPjIndo = tglIndoKolom(rs, "lahirpj");
                String tmpLahirPj = nz(rs.getString("tempat_lahirpj"));
                String hub = nz(rs.getString("hubungan"));
                String umurPasien = (nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"))).trim();

                StringBuilder sb = new StringBuilder();
                sb.append("SURAT PERNYATAAN PASIEN UMUM (KESANGGUPAN PEMBIAYAAN)\n");
                sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
                  .append(" | No. Surat: ").append(valOrDash(in.noDokumen))
                  .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
                  .append(" | Tanggal: ").append(valOrDash(tglIndo)).append("\n");

                sb.append("Yang bertanda tangan di bawah ini:\n");
                sb.append("Nama: ").append(valOrDash(in.namaWali)).append("\n");
                sb.append("Tempat / Tanggal Lahir / Jenis Kelamin: ")
                  .append(tmpLahirPj.equals("") ? "" : (tmpLahirPj + ", "))
                  .append(valOrDash(tglLahirPjIndo))
                  .append(" / ").append(teksJk(jkPjKode)).append("\n");
                sb.append("NIK: ").append(valOrDash(in.nikWali))
                  .append(" | No. HP: ").append(valOrDash(in.hpWali)).append("\n");
                sb.append("Alamat: ").append(valOrDash(in.alamatWali)).append("\n");
                sb.append("Selaku ").append(valOrDash(hub)).append(" dari pasien:\n");
                appendIdentitasPasien(sb, rs, umurPasien, true);

                sb.append("Dengan ini saya menyatakan sanggup menjadi pasien dengan pembiayaan umum atas permintaan sendiri dan tidak akan menggunakan kartu BPJS/KIS/asuransi lain. Saya juga tidak bersedia mendaftar menjadi peserta Penerima Bantuan Iuran Daerah (PBID) dalam rangka Universal Health Coverage (UHC) dan bersedia menerima segala konsekuensi apapun di kemudian hari. Saya juga telah diberi informasi mengenai biaya tindakan/perawatan oleh petugas RS.\n");
                sb.append("Demikian surat pernyataan ini dibuat dengan penuh rasa tanggung jawab dan tidak ada tekanan dari pihak manapun serta dapat dipertanggungjawabkan secara hukum.\n");
                sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglIndo))
                  .append(" | Yang Menyatakan: ").append(valOrDash(in.namaWali))
                  .append(" | Saksi Petugas: ").append(valOrDash(nmPetugas)).append(" (NIP: ").append(valOrDash(nipPetugas)).append(").");
                in.narasiTeks = sb.toString();
                return true;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatKesanggupanBiayaQuery : " + e.getMessage());
        }
        return false;
    }

    private void muatEdukasi(InputDokumen in, String nmPasien) {
        muatEdukasiQuery(in, "where e.no_rawat=? order by e.tanggal desc limit 1", in.noRawat);
    }

    private void isiInputEdukasi(InputDokumen in, ResultSet rs, String nmPasien) throws Exception {
        String tglRaw = hapusMillis(rs.getString("tanggal"));
        in.noDokumen = tglRaw;
        String nikPetugas = nz(rs.getString("nik"));
        String nmPetugas = nz(rs.getString("nm_petugas"));
        String jbtnPetugas = nz(rs.getString("jbtn_petugas"));
        in.kdDokterAtauNip = nikPetugas;

        String noRm = nz(rs.getString("no_rkm_medis"));
        String namaPasien = !nz(rs.getString("nm_pasien")).equals("") ? nz(rs.getString("nm_pasien")) : nmPasien;
        String jkPasienKode = nz(rs.getString("jk_pasien"));
        String jkPasienTeks = "L".equalsIgnoreCase(jkPasienKode) ? "Laki-laki" : ("P".equalsIgnoreCase(jkPasienKode) ? "Perempuan" : jkPasienKode);
        String tmpLahirPasien = nz(rs.getString("tmp_lahir"));
        String tglLahirPasienIndo = formatTanggalIndo(rs.getDate("tgl_lahir"), nz(rs.getString("tgl_lahir")));
        String umurDaftar = nz(rs.getString("umurdaftar"));
        String sttsUmur = nz(rs.getString("sttsumur"));
        String umurTeks = !umurDaftar.equals("") ? (umurDaftar + " " + sttsUmur).trim() : nz(rs.getString("umur_pasien"));
        String nikPasien = nz(rs.getString("no_ktp_pasien"));
        String noTelp = nz(rs.getString("no_tlp_pasien"));
        String alamatPasien = nz(rs.getString("alamat_pasien"));
        String tglRegIndo = formatTanggalIndo(rs.getDate("tgl_registrasi"), nz(rs.getString("tgl_registrasi")));
        String jamReg = nz(rs.getString("jam_reg"));
        String nmDpjp = nz(rs.getString("nm_dpjp"));

        String tglEdukasiIndo = formatTanggalJamIndo(rs.getTimestamp("tanggal"), tglRaw);
        String materi = nz(rs.getString("materi_edukasi"));
        String ket = nz(rs.getString("keterangan"));
        String diberikanPada = nz(rs.getString("diberikan_pada"));
        String ketDiberikanPada = nz(rs.getString("keterangan_diberikan_pada"));
        String lama = nz(rs.getString("lama_edukasi"));
        String metode = nz(rs.getString("metode_edukasi"));
        String hasilVerifikasi = nz(rs.getString("hasil_verifikasi"));
        String status = nz(rs.getString("status"));

        String nmRs = namaRumahSakit();
        String kotaRs = kotaRumahSakit();
        String penerimaLabel = valOrDash(ketDiberikanPada)
                + (diberikanPada.equals("") ? "" : (" (" + diberikanPada + ")"));

        StringBuilder sb = new StringBuilder();
        sb.append("PELAKSANAAN INFORMASI DAN EDUKASI (LEMBAR EDUKASI PASIEN TERINTEGRASI)\n");
        sb.append("Fasilitas Pelayanan Kesehatan: ").append(nmRs)
          .append(" | No. Rawat: ").append(valOrDash(in.noRawat))
          .append(" | Tgl. Masuk: ").append(valOrDash(tglRegIndo))
          .append(jamReg.equals("") ? "" : (" " + jamReg))
          .append(" | Dokter (DPJP): ").append(valOrDash(nmDpjp)).append("\n");

        sb.append("Identitas Pasien:\n");
        sb.append("Nama Pasien: ").append(valOrDash(namaPasien)).append("\n");
        sb.append("No. Rekam Medis (No. RM): ").append(valOrDash(noRm)).append("\n");
        sb.append("Tempat / Tanggal Lahir / Umur: ")
          .append(tmpLahirPasien.equals("") ? "" : (tmpLahirPasien + ", "))
          .append(valOrDash(tglLahirPasienIndo))
          .append(umurTeks.equals("") ? "" : (" / " + umurTeks)).append("\n");
        sb.append("Jenis Kelamin: ").append(valOrDash(jkPasienTeks)).append("\n");
        sb.append("NIK Pasien: ").append(valOrDash(nikPasien)).append("\n");
        sb.append("No. Telepon / HP: ").append(valOrDash(noTelp)).append("\n");
        sb.append("Alamat Pasien: ").append(valOrDash(alamatPasien)).append("\n");

        sb.append("Detail Pelaksanaan Informasi & Edukasi:\n");
        sb.append("Tanggal & Jam Edukasi: ").append(valOrDash(tglEdukasiIndo)).append("\n");
        sb.append("Materi Edukasi: ").append(valOrDash(materi)).append("\n");
        sb.append("Keterangan / Evaluasi: ").append(valOrDash(ket)).append("\n");
        sb.append("Lama / Durasi Edukasi: ").append(valOrDash(lama)).append("\n");
        sb.append("Status Edukasi: ").append(valOrDash(status)).append("\n");
        sb.append("Edukasi Kepada (Hubungan): ").append(valOrDash(diberikanPada)).append("\n");
        sb.append("Keterangan Penerima Edukasi: ").append(valOrDash(ketDiberikanPada)).append("\n");
        sb.append("Metode Edukasi: ").append(valOrDash(metode)).append("\n");
        sb.append("Hasil Verifikasi / Hasil Edukasi: ").append(valOrDash(hasilVerifikasi)).append("\n");
        sb.append("Pemberi Edukasi (PPA / Petugas): ").append(valOrDash(nmPetugas))
          .append(" (Kode/NIK: ").append(valOrDash(nikPetugas))
          .append(jbtnPetugas.equals("") ? "" : (", PPA/Jabatan: " + jbtnPetugas))
          .append(")\n");

        sb.append("Pernyataan Penerima Informasi & Edukasi:\n");
        sb.append("Bahwa saya telah mendapatkan penjelasan dan materi informasi & edukasi mengenai \"")
          .append(valOrDash(materi)).append("\" di ").append(nmRs)
          .append(". Demikian pernyataan ini dibuat dalam keadaan penuh kesadaran untuk digunakan sebagaimana mestinya.\n");
        sb.append("Dinyatakan di ").append(kotaRs.equals("") ? nmRs : kotaRs).append(", ").append(valOrDash(tglEdukasiIndo))
          .append(" | Penerima Edukasi: ").append(penerimaLabel)
          .append(" | Pemberi Edukasi: ").append(valOrDash(nmPetugas)).append(" (").append(valOrDash(nikPetugas)).append(").");
        in.ditemukanDataLokal = true;
        in.narasiTeks = sb.toString();
    }

    private void isiDefaultAsuransi(InputDokumen in) {
        if (nz(in.noRawat).equals("") || !nz(in.orgNamaAsuransi).equals("")) {
            return;
        }
        String penjab = Sequel.cariIsi(
                "select ifnull(pj.png_jawab,'') from reg_periksa r "
                + "join penjab pj on pj.kd_pj=r.kd_pj where r.no_rawat=? limit 1", in.noRawat);
        if (!penjab.equals("") && !penjab.equals("-")) {
            in.orgNamaAsuransi = penjab;
        }
    }

    private static String[] pecahTglJam(String tglJam) {
        String s = nz(tglJam);
        if (s.equals("")) return new String[]{"", ""};
        int sp = s.indexOf(' ');
        if (sp == -1) return new String[]{s, ""};
        return new String[]{s.substring(0, sp).trim(), s.substring(sp + 1).trim()};
    }

    private static String bersihDash(String s) {
        String t = nz(s);
        return t.equals("-") ? "" : t;
    }

    private static String hapusMillis(String s) {
        String t = nz(s);
        int dot = t.indexOf('.');
        return dot > 0 ? t.substring(0, dot) : t;
    }

    private String templateDefaultNarasi(JenisDokumen jenis, String nmRs, String nmPasien,
            String tglLahir, String alamat, String tglReg) {
        return jenis.label + " untuk pasien " + nmPasien + " (Tgl Lahir: " + tglLahir
                + ", Alamat: " + alamat + ") pada kunjungan " + tglReg + " di " + nmRs + ".";
    }

    private String[] infoPasien(String noRawat) {
        String[] out = {"", "", "", "", "", "", "", ""};
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select rp.no_rkm_medis, p.nm_pasien, p.no_ktp, date_format(p.tgl_lahir,'%d-%m-%Y') as tgl_lahir, "
                + "p.alamat, date_format(rp.tgl_registrasi,'%d-%m-%Y') as tgl_reg, rp.kd_poli, "
                + "ifnull(pl.nm_poli,'Poliklinik') as nm_poli "
                + "from reg_periksa rp join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
                + "left join poliklinik pl on pl.kd_poli=rp.kd_poli where rp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    out[0] = nz(rs.getString("no_rkm_medis"));
                    out[1] = nz(rs.getString("nm_pasien"));
                    out[2] = nz(rs.getString("no_ktp"));
                    out[3] = nz(rs.getString("tgl_lahir"));
                    out[4] = nz(rs.getString("alamat"));
                    out[5] = nz(rs.getString("tgl_reg"));
                    out[6] = nz(rs.getString("kd_poli"));
                    out[7] = nz(rs.getString("nm_poli"));
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private String[] infoPegawai(String kd) {
        String[] out = {"", ""};
        if (nz(kd).equals("")) return out;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(pg.nama, ifnull(pt.nama, ifnull(dr.nm_dokter,''))) as nama, "
                + "ifnull(pg.no_ktp,'') as no_ktp "
                + "from pegawai pg "
                + "left join petugas pt on pt.nip=pg.nik "
                + "left join dokter dr on dr.kd_dokter=pg.nik "
                + "where pg.nik=? or pt.nip=? or dr.kd_dokter=? limit 1")) {
            ps.setString(1, kd);
            ps.setString(2, kd);
            ps.setString(3, kd);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    out[0] = nz(rs.getString("nama"));
                    out[1] = nz(rs.getString("no_ktp"));
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private String cariDokterUtama(String noRawat) {
        String kd = Sequel.cariIsi("select kd_dokter from dpjp_ranap where no_rawat=? limit 1", noRawat);
        if (kd.equals("")) {
            kd = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=? limit 1", noRawat);
        }
        return kd;
    }

    private String namaRumahSakit() {
        String nm = Sequel.cariIsi("select nama_instansi from setting limit 1");
        if (nm.equals("")) {
            nm = fungsi.akses.getnamars();
        }
        return nm.equals("") ? "Rumah Sakit" : nm;
    }

    private String kotaRumahSakit() {
        String kota = Sequel.cariIsi("select kabupaten from setting limit 1");
        if (kota.equals("")) {
            kota = nz(fungsi.akses.getkabupatenrs());
        }
        return kota;
    }

    private static String formatTanggalIndo(java.sql.Date d, String fallback) {
        if (d != null) {
            return new SimpleDateFormat("dd MMMM yyyy", new Locale("id", "ID")).format(d);
        }
        return nz(fallback);
    }

    private static String formatTanggalJamIndo(java.sql.Timestamp ts, String fallback) {
        if (ts != null) {
            return new SimpleDateFormat("dd MMMM yyyy HH:mm:ss", new Locale("id", "ID")).format(ts);
        }
        return nz(fallback);
    }

    private static String tglIndoKolom(ResultSet rs, String col) {
        String raw = "";
        try {
            raw = nz(rs.getString(col));
        } catch (Exception ignored) {}
        try {
            java.sql.Date d = rs.getDate(col);
            if (d != null) {
                return formatTanggalIndo(d, raw);
            }
        } catch (Exception ignored) {}
        return raw;
    }

    private static String tglJamIndoKolom(ResultSet rs, String col) {
        String raw = "";
        try {
            raw = hapusMillis(rs.getString(col));
        } catch (Exception ignored) {}
        try {
            java.sql.Timestamp ts = rs.getTimestamp(col);
            if (ts != null) {
                return formatTanggalJamIndo(ts, raw);
            }
        } catch (Exception ignored) {}
        return raw;
    }

    private static String teksJk(String kode) {
        String k = nz(kode);
        if ("L".equalsIgnoreCase(k) || "Laki-laki".equalsIgnoreCase(k)) return "Laki-laki";
        if ("P".equalsIgnoreCase(k) || "Perempuan".equalsIgnoreCase(k)) return "Perempuan";
        return k;
    }

    private static String valOrDash(String s) {
        String t = nz(s);
        return t.equals("") ? "-" : t;
    }

    private static String valOrDashKet(ResultSet rs, String col, String ketCol) {
        String v = "";
        String k = "";
        try { v = nz(rs.getString(col)); } catch (Exception ignored) {}
        try { k = nz(rs.getString(ketCol)); } catch (Exception ignored) {}
        String base = valOrDash(v);
        return k.equals("") ? base : (base + " (" + k + ")");
    }

    private static void appendIdentitasPasien(StringBuilder sb, ResultSet rs, String umurPasien, boolean sertakanPekerjaan) throws Exception {
        String namaPasien = nz(rs.getString("nm_pasien"));
        String noRm = nz(rs.getString("no_rkm_medis"));
        String jkTeks = teksJk(rs.getString("jk_pasien"));
        String tmpLahir = nz(rs.getString("tmp_lahir"));
        String tglLahirIndo = tglIndoKolom(rs, "tgl_lahir");
        String nik = nz(rs.getString("no_ktp_pasien"));
        String telp = nz(rs.getString("no_tlp_pasien"));
        String alamat = nz(rs.getString("alamat_pasien"));

        sb.append("Nama Pasien: ").append(valOrDash(namaPasien))
          .append(" | No. RM: ").append(valOrDash(noRm))
          .append(" | Jenis Kelamin: ").append(valOrDash(jkTeks)).append("\n");
        sb.append("Tempat / Tanggal Lahir / Umur: ")
          .append(tmpLahir.equals("") ? "" : (tmpLahir + ", "))
          .append(valOrDash(tglLahirIndo))
          .append(nz(umurPasien).equals("") ? "" : (" / " + nz(umurPasien))).append("\n");
        if (sertakanPekerjaan) {
            sb.append("Pekerjaan: ").append(valOrDash(rs.getString("pekerjaan")))
              .append(" | NIK Pasien: ").append(valOrDash(nik))
              .append(" | No. HP: ").append(valOrDash(telp)).append("\n");
        } else {
            sb.append("NIK Pasien: ").append(valOrDash(nik))
              .append(" | No. HP: ").append(valOrDash(telp)).append("\n");
        }
        sb.append("Alamat Pasien: ").append(valOrDash(alamat)).append("\n");
    }

    private static String toXhtmlDiv(String text) {
        String safe = (text == null ? "" : text)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        String[] paras = safe.split("\\r?\\n");
        StringBuilder sb = new StringBuilder("<div xmlns=\"http://www.w3.org/1999/xhtml\">");
        for (String p : paras) {
            String t = p.trim();
            if (!t.equals("")) {
                sb.append("<p>").append(t).append("</p>");
            }
        }
        if (paras.length == 0 || safe.trim().equals("")) {
            sb.append("<p>-</p>");
        }
        sb.append("</div>");
        return sb.toString();
    }

    private static double parseAngka(String s) {
        if (s == null) return 0;
        String t = s.trim().replaceAll("[^0-9.-]", "");
        if (t.equals("") || t.equals("-") || t.equals(".")) return 0;
        try {
            return Double.parseDouble(t);
        } catch (Exception e) {
            return 0;
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }
}
