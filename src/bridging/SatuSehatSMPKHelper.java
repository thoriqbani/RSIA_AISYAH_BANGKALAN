package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fungsi.LogSatuSehat;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper integrasi SATUSEHAT Use Case 48: Sertifikat Medis Penyebab Kematian (SMPK).
 * Menangani:
 * - Penyusunan dan penyimpanan data lokal {@code pasien_mati_smpk} & tracking {@code satu_sehat_smpk}
 * - Auto-prefill dari {@code pasien_mati}, {@code reg_periksa}, {@code pasien}, {@code pasien_bayi},
 *   dan {@code penilaian_bayi_baru_lahir}
 * - Pengiriman seluruh Observation SMPK + Composition (LOINC 64297-5) dengan contained Location
 * - Sinkronisasi ke {@code satu_sehat_composition} & {@code satu_sehat_tte_pra} untuk TTE
 * - Pengecekan hasil verifikasi kode ICD-10 oleh Central Koder Kemenkes (GET /Observation/:id)
 * - Registrasi Patient khusus jenazah tanpa identitas (nik-sementara) atau WNA (paspor)
 */
public class SatuSehatSMPKHelper {

    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();

    public static class DataSMPK {
        public String noRawat = "";
        public String noRm = "";
        public String nmPasien = "";
        public String jkPasien = "";
        public String tglLahir = "";
        public String noKtpPasien = "";
        public String tglRegistrasi = "";
        public String jamReg = "";
        public String idEncounter = "";
        public String ihsPasien = "";

        public String tglMeninggal = "";
        public String jamMeninggal = "00:00:00";
        public String kdDokter = "";
        public String nmDokter = "";
        public String ktpDokter = "";
        public String ihsDokter = "";

        public String isDoa = "Tidak";
        public String caraMatiKode = "39104002";
        public String caraMatiSystem = "http://snomed.info/sct";
        public String caraMatiDisplay = "Illness";
        public String tempatMeninggal = "Rumah Sakit";
        public String alamatMeninggal = "";

        public String penyebabA = "";
        public double intervalANilai = 0;
        public String intervalAUnit = "d";
        public String penyebabB = "";
        public double intervalBNilai = 0;
        public String intervalBUnit = "d";
        public String penyebabC = "";
        public double intervalCNilai = 0;
        public String intervalCUnit = "d";
        public String penyebabD = "";
        public double intervalDNilai = 0;
        public String intervalDUnit = "d";
        public String kondisiLain = "";
        public double intervalLainNilai = 0;
        public String intervalLainUnit = "mo";

        public String eksternalAda = "Tidak";
        public String eksternalTgl = "";
        public String eksternalDeskripsi = "";
        public String eksternalTempatKode = "";
        public String eksternalTempatDisplay = "";

        public String perempuanHamil1Thn = "-";
        public String perempuanKondisiKode = "";
        public String perempuanKondisiDisplay = "";
        public String perempuanHamilBerkontribusi = "-";

        public String janinBayiAktif = "Tidak";
        public String bayiKembar = "-";
        public String bayiLahirMati = "-";
        public double bayiBertahanJam = 0;
        public String bayiJamLahir = "";
        public double bayiBeratLahirGram = 0;
        public double bayiUsiaKehamilanMinggu = 0;
        public int bayiUsiaIbuTahun = 0;
        public String bayiKondisiIbuKode = "";
        public String bayiKondisiIbuDisplay = "";
        public String noRmIbu = "";
        public String nmIbu = "";
        public String ktpIbu = "";
        public String ihsIbu = "";

        public String operasi4Minggu = "Tidak";
        public String tglOperasi = "";
        public String alasanOperasi = "";
        public String dasarRekamMedis = "Ya";
        public String dasarPemeriksaanLuar = "Tidak";
        public String dasarAutopsiForensik = "Tidak";
        public String dasarAutopsiKlinis = "Tidak";
        public String dasarLainnya = "";
        public String hasilAutopsiSmpk = "-";
    }

    public static class TrackingSMPK {
        public String idObsUsia = "";
        public String idObsTglMeninggal = "";
        public String idObsCaraMati = "";
        public String idObsDoa = "";
        public String idObsEksTgl = "";
        public String idObsEksDesk = "";
        public String idObsEksTempat = "";
        public String idObsBayiKembar = "";
        public String idObsBayiLahirMati = "";
        public String idObsBayiBertahan = "";
        public String idObsBayiWaktuLahir = "";
        public String idObsBayiBerat = "";
        public String idObsBayiUsiaHamil = "";
        public String idObsBayiUsiaIbu = "";
        public String idObsBayiKondisiIbu = "";
        public String idObsPrHamil1Thn = "";
        public String idObsPrKondisi = "";
        public String idObsPrKontribusi = "";
        public String idObsPenyebabA = "";
        public String idObsPenyebabB = "";
        public String idObsPenyebabC = "";
        public String idObsPenyebabD = "";
        public String idObsKondisiLain = "";
        public String idObsOperasi4Mgg = "";
        public String idObsTglOperasi = "";
        public String idObsAlasanOperasi = "";
        public String idObsDasarDiagnosis = "";
        public String idObsHasilAutopsi = "";
        public String idComposition = "";
        public String verifIcdA = "";
        public String verifIcdB = "";
        public String verifIcdC = "";
        public String verifIcdD = "";
        public String verifIcdLain = "";
        public String statusKirim = "Belum";
        public String pesanError = "";
    }

    public static class HasilKirimSMPK {
        public boolean sukses = false;
        public String idComposition = "";
        public String pesan = "";
        public int jumlahObservationTerkirim = 0;
    }

    public DataSMPK muatData(String noRawat) {
        DataSMPK d = new DataSMPK();
        d.noRawat = nz(noRawat);
        if (d.noRawat.equals("")) {
            return d;
        }
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select r.no_rawat, r.no_rkm_medis, r.tgl_registrasi, r.jam_reg, r.kd_dokter as kd_dok_reg, "
                + "p.nm_pasien, p.jk, p.tgl_lahir, ifnull(p.no_ktp,'') as no_ktp, "
                + "ifnull(se.id_encounter,'') as id_encounter, "
                + "ifnull(sp.id_pasien,'') as id_pasien_lokal, "
                + "pm.tanggal as pm_tgl, pm.jam as pm_jam, ifnull(pm.keterangan,'') as pm_ket, "
                + "ifnull(pm.temp_meninggal,'Rumah Sakit') as pm_tempat, "
                + "ifnull(pm.icd1,'') as pm_icd1, ifnull(pm.icd2,'') as pm_icd2, "
                + "ifnull(pm.icd3,'') as pm_icd3, ifnull(pm.icd4,'') as pm_icd4, "
                + "ifnull(pm.kd_dokter,'') as pm_dokter, "
                + "ifnull(d.nm_dokter,'') as nm_dokter, ifnull(pg.no_ktp,'') as ktp_dokter, "
                + "ifnull(sm.id_dokter,'') as ihs_dokter_map "
                + "from reg_periksa r "
                + "inner join pasien p on p.no_rkm_medis=r.no_rkm_medis "
                + "left join pasien_mati pm on pm.no_rkm_medis=r.no_rkm_medis "
                + "left join dokter d on d.kd_dokter=coalesce(nullif(pm.kd_dokter,''), r.kd_dokter) "
                + "left join pegawai pg on pg.nik=d.kd_dokter "
                + "left join satu_sehat_mapping_dokter sm on sm.kd_dokter=d.kd_dokter "
                + "left join satu_sehat_encounter se on se.no_rawat=r.no_rawat "
                + "left join satu_sehat_pasien sp on sp.no_rkm_medis=r.no_rkm_medis "
                + "where r.no_rawat=? limit 1")) {
            ps.setString(1, d.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    d.noRm = nz(rs.getString("no_rkm_medis"));
                    d.nmPasien = nz(rs.getString("nm_pasien"));
                    d.jkPasien = nz(rs.getString("jk"));
                    d.tglLahir = nz(rs.getString("tgl_lahir"));
                    d.noKtpPasien = nz(rs.getString("no_ktp"));
                    d.tglRegistrasi = nz(rs.getString("tgl_registrasi"));
                    d.jamReg = nz(rs.getString("jam_reg"));
                    d.idEncounter = nz(rs.getString("id_encounter"));
                    d.ihsPasien = nz(rs.getString("id_pasien_lokal"));
                    d.tglMeninggal = nz(rs.getString("pm_tgl"));
                    d.jamMeninggal = nz(rs.getString("pm_jam"));
                    if (d.jamMeninggal.equals("")) d.jamMeninggal = "00:00:00";
                    d.kdDokter = nz(rs.getString("pm_dokter"));
                    if (d.kdDokter.equals("")) d.kdDokter = nz(rs.getString("kd_dok_reg"));
                    d.nmDokter = nz(rs.getString("nm_dokter"));
                    d.ktpDokter = nz(rs.getString("ktp_dokter"));
                    d.ihsDokter = nz(rs.getString("ihs_dokter_map"));
                    d.tempatMeninggal = nz(rs.getString("pm_tempat"));
                    if (d.tempatMeninggal.equals("") || d.tempatMeninggal.equals("-")) {
                        d.tempatMeninggal = "Rumah Sakit";
                    }
                    if (d.tempatMeninggal.toLowerCase().contains("doa")) {
                        d.isDoa = "Ya";
                    }
                    d.penyebabA = isiDeskripsiICD(nz(rs.getString("pm_icd1")));
                    if (d.penyebabA.equals("")) d.penyebabA = nz(rs.getString("pm_ket"));
                    d.penyebabB = isiDeskripsiICD(nz(rs.getString("pm_icd2")));
                    d.penyebabC = isiDeskripsiICD(nz(rs.getString("pm_icd3")));
                    d.penyebabD = isiDeskripsiICD(nz(rs.getString("pm_icd4")));
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatData dasar SMPK : " + e);
        }

        // Prefill alamat RS dari setting jika belum terisi
        d.alamatMeninggal = ambilAlamatRS();

        // Prefill data bayi baru lahir jika pasien bayi / neonatus (<= 28 hari atau ada di pasien_bayi)
        prefillDataBayi(d);

        // Prefill data operasi 4 minggu terakhir dari tabel operasi
        prefillDataOperasi(d);

        // Timpa dengan data tersimpan di pasien_mati_smpk bila sudah pernah disimpan
        try (PreparedStatement ps = koneksi.prepareStatement("select * from pasien_mati_smpk where no_rawat=? limit 1")) {
            ps.setString(1, d.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    d.tglMeninggal = nz(rs.getString("tgl_meninggal"));
                    d.jamMeninggal = nz(rs.getString("jam_meninggal"));
                    if (!nz(rs.getString("kd_dokter")).equals("")) {
                        d.kdDokter = nz(rs.getString("kd_dokter"));
                    }
                    d.isDoa = nz(rs.getString("is_doa"), "Tidak");
                    d.caraMatiKode = nz(rs.getString("cara_mati_kode"), "39104002");
                    d.caraMatiSystem = nz(rs.getString("cara_mati_system"), "http://snomed.info/sct");
                    d.caraMatiDisplay = nz(rs.getString("cara_mati_display"), "Illness");
                    d.tempatMeninggal = nz(rs.getString("tempat_meninggal"), d.tempatMeninggal);
                    d.alamatMeninggal = nz(rs.getString("alamat_meninggal"), d.alamatMeninggal);

                    d.penyebabA = nz(rs.getString("penyebab_a"));
                    d.intervalANilai = rs.getDouble("interval_a_nilai");
                    d.intervalAUnit = nz(rs.getString("interval_a_unit"), "d");
                    d.penyebabB = nz(rs.getString("penyebab_b"));
                    d.intervalBNilai = rs.getDouble("interval_b_nilai");
                    d.intervalBUnit = nz(rs.getString("interval_b_unit"), "d");
                    d.penyebabC = nz(rs.getString("penyebab_c"));
                    d.intervalCNilai = rs.getDouble("interval_c_nilai");
                    d.intervalCUnit = nz(rs.getString("interval_c_unit"), "d");
                    d.penyebabD = nz(rs.getString("penyebab_d"));
                    d.intervalDNilai = rs.getDouble("interval_d_nilai");
                    d.intervalDUnit = nz(rs.getString("interval_d_unit"), "d");
                    d.kondisiLain = nz(rs.getString("kondisi_lain"));
                    d.intervalLainNilai = rs.getDouble("interval_lain_nilai");
                    d.intervalLainUnit = nz(rs.getString("interval_lain_unit"), "mo");

                    d.eksternalAda = nz(rs.getString("eksternal_ada"), "Tidak");
                    d.eksternalTgl = nz(rs.getString("eksternal_tgl"));
                    d.eksternalDeskripsi = nz(rs.getString("eksternal_deskripsi"));
                    d.eksternalTempatKode = nz(rs.getString("eksternal_tempat_kode"));
                    d.eksternalTempatDisplay = nz(rs.getString("eksternal_tempat_display"));

                    d.perempuanHamil1Thn = nz(rs.getString("perempuan_hamil_1thn"), "-");
                    d.perempuanKondisiKode = nz(rs.getString("perempuan_kondisi_kode"));
                    d.perempuanKondisiDisplay = nz(rs.getString("perempuan_kondisi_display"));
                    d.perempuanHamilBerkontribusi = nz(rs.getString("perempuan_hamil_berkontribusi"), "-");

                    d.janinBayiAktif = nz(rs.getString("janin_bayi_aktif"), "Tidak");
                    d.bayiKembar = nz(rs.getString("bayi_kembar"), "-");
                    d.bayiLahirMati = nz(rs.getString("bayi_lahir_mati"), "-");
                    d.bayiBertahanJam = rs.getDouble("bayi_bertahan_jam");
                    d.bayiJamLahir = nz(rs.getString("bayi_jam_lahir"));
                    d.bayiBeratLahirGram = rs.getDouble("bayi_berat_lahir_gram");
                    d.bayiUsiaKehamilanMinggu = rs.getDouble("bayi_usia_kehamilan_minggu");
                    d.bayiUsiaIbuTahun = rs.getInt("bayi_usia_ibu_tahun");
                    d.bayiKondisiIbuKode = nz(rs.getString("bayi_kondisi_ibu_kode"));
                    d.bayiKondisiIbuDisplay = nz(rs.getString("bayi_kondisi_ibu_display"));

                    d.operasi4Minggu = nz(rs.getString("operasi_4_minggu"), "Tidak");
                    d.tglOperasi = nz(rs.getString("tgl_operasi"));
                    d.alasanOperasi = nz(rs.getString("alasan_operasi"));
                    d.dasarRekamMedis = nz(rs.getString("dasar_rekam_medis"), "Ya");
                    d.dasarPemeriksaanLuar = nz(rs.getString("dasar_pemeriksaan_luar"), "Tidak");
                    d.dasarAutopsiForensik = nz(rs.getString("dasar_autopsi_forensik"), "Tidak");
                    d.dasarAutopsiKlinis = nz(rs.getString("dasar_autopsi_klinis"), "Tidak");
                    d.dasarLainnya = nz(rs.getString("dasar_lainnya"));
                    d.hasilAutopsiSmpk = nz(rs.getString("hasil_autopsi_smpk"), "-");
                }
            }
        } catch (Exception e) {
            // Tabel pasien_mati_smpk mungkin belum dijalankan SQL-nya
            System.out.println("Notifikasi muat pasien_mati_smpk : " + e.getMessage());
        }
        return d;
    }

    public TrackingSMPK muatTracking(String noRawat) {
        TrackingSMPK t = new TrackingSMPK();
        try (PreparedStatement ps = koneksi.prepareStatement("select * from satu_sehat_smpk where no_rawat=? limit 1")) {
            ps.setString(1, nz(noRawat));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    t.idObsUsia = nz(rs.getString("id_obs_usia"));
                    t.idObsTglMeninggal = nz(rs.getString("id_obs_tgl_meninggal"));
                    t.idObsCaraMati = nz(rs.getString("id_obs_cara_mati"));
                    t.idObsDoa = nz(rs.getString("id_obs_doa"));
                    t.idObsEksTgl = nz(rs.getString("id_obs_eks_tgl"));
                    t.idObsEksDesk = nz(rs.getString("id_obs_eks_desk"));
                    t.idObsEksTempat = nz(rs.getString("id_obs_eks_tempat"));
                    t.idObsBayiKembar = nz(rs.getString("id_obs_bayi_kembar"));
                    t.idObsBayiLahirMati = nz(rs.getString("id_obs_bayi_lahir_mati"));
                    t.idObsBayiBertahan = nz(rs.getString("id_obs_bayi_bertahan"));
                    t.idObsBayiWaktuLahir = nz(rs.getString("id_obs_bayi_waktu_lahir"));
                    t.idObsBayiBerat = nz(rs.getString("id_obs_bayi_berat"));
                    t.idObsBayiUsiaHamil = nz(rs.getString("id_obs_bayi_usia_hamil"));
                    t.idObsBayiUsiaIbu = nz(rs.getString("id_obs_bayi_usia_ibu"));
                    t.idObsBayiKondisiIbu = nz(rs.getString("id_obs_bayi_kondisi_ibu"));
                    t.idObsPrHamil1Thn = nz(rs.getString("id_obs_pr_hamil_1thn"));
                    t.idObsPrKondisi = nz(rs.getString("id_obs_pr_kondisi"));
                    t.idObsPrKontribusi = nz(rs.getString("id_obs_pr_kontribusi"));
                    t.idObsPenyebabA = nz(rs.getString("id_obs_penyebab_a"));
                    t.idObsPenyebabB = nz(rs.getString("id_obs_penyebab_b"));
                    t.idObsPenyebabC = nz(rs.getString("id_obs_penyebab_c"));
                    t.idObsPenyebabD = nz(rs.getString("id_obs_penyebab_d"));
                    t.idObsKondisiLain = nz(rs.getString("id_obs_kondisi_lain"));
                    t.idObsOperasi4Mgg = nz(rs.getString("id_obs_operasi_4mgg"));
                    t.idObsTglOperasi = nz(rs.getString("id_obs_tgl_operasi"));
                    t.idObsAlasanOperasi = nz(rs.getString("id_obs_alasan_operasi"));
                    t.idObsDasarDiagnosis = nz(rs.getString("id_obs_dasar_diagnosis"));
                    t.idObsHasilAutopsi = nz(rs.getString("id_obs_hasil_autopsi"));
                    t.idComposition = nz(rs.getString("id_composition"));
                    t.verifIcdA = nz(rs.getString("verif_icd_a"));
                    t.verifIcdB = nz(rs.getString("verif_icd_b"));
                    t.verifIcdC = nz(rs.getString("verif_icd_c"));
                    t.verifIcdD = nz(rs.getString("verif_icd_d"));
                    t.verifIcdLain = nz(rs.getString("verif_icd_lain"));
                    t.statusKirim = nz(rs.getString("status_kirim"), "Belum");
                    t.pesanError = nz(rs.getString("pesan_error"));
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi muatTracking SMPK : " + e.getMessage());
        }
        return t;
    }

    public boolean simpanDataLokal(DataSMPK d) {
        String sql = "insert into pasien_mati_smpk ("
                + "no_rawat, no_rkm_medis, tgl_meninggal, jam_meninggal, kd_dokter, is_doa, "
                + "cara_mati_kode, cara_mati_system, cara_mati_display, tempat_meninggal, alamat_meninggal, "
                + "penyebab_a, interval_a_nilai, interval_a_unit, "
                + "penyebab_b, interval_b_nilai, interval_b_unit, "
                + "penyebab_c, interval_c_nilai, interval_c_unit, "
                + "penyebab_d, interval_d_nilai, interval_d_unit, "
                + "kondisi_lain, interval_lain_nilai, interval_lain_unit, "
                + "eksternal_ada, eksternal_tgl, eksternal_deskripsi, eksternal_tempat_kode, eksternal_tempat_display, "
                + "perempuan_hamil_1thn, perempuan_kondisi_kode, perempuan_kondisi_display, perempuan_hamil_berkontribusi, "
                + "janin_bayi_aktif, bayi_kembar, bayi_lahir_mati, bayi_bertahan_jam, bayi_jam_lahir, "
                + "bayi_berat_lahir_gram, bayi_usia_kehamilan_minggu, bayi_usia_ibu_tahun, "
                + "bayi_kondisi_ibu_kode, bayi_kondisi_ibu_display, "
                + "operasi_4_minggu, tgl_operasi, alasan_operasi, "
                + "dasar_rekam_medis, dasar_pemeriksaan_luar, dasar_autopsi_forensik, dasar_autopsi_klinis, "
                + "dasar_lainnya, hasil_autopsi_smpk, tgl_update"
                + ") values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now()) "
                + "on duplicate key update "
                + "tgl_meninggal=values(tgl_meninggal), jam_meninggal=values(jam_meninggal), kd_dokter=values(kd_dokter), "
                + "is_doa=values(is_doa), cara_mati_kode=values(cara_mati_kode), cara_mati_system=values(cara_mati_system), "
                + "cara_mati_display=values(cara_mati_display), tempat_meninggal=values(tempat_meninggal), "
                + "alamat_meninggal=values(alamat_meninggal), "
                + "penyebab_a=values(penyebab_a), interval_a_nilai=values(interval_a_nilai), interval_a_unit=values(interval_a_unit), "
                + "penyebab_b=values(penyebab_b), interval_b_nilai=values(interval_b_nilai), interval_b_unit=values(interval_b_unit), "
                + "penyebab_c=values(penyebab_c), interval_c_nilai=values(interval_c_nilai), interval_c_unit=values(interval_c_unit), "
                + "penyebab_d=values(penyebab_d), interval_d_nilai=values(interval_d_nilai), interval_d_unit=values(interval_d_unit), "
                + "kondisi_lain=values(kondisi_lain), interval_lain_nilai=values(interval_lain_nilai), interval_lain_unit=values(interval_lain_unit), "
                + "eksternal_ada=values(eksternal_ada), eksternal_tgl=values(eksternal_tgl), eksternal_deskripsi=values(eksternal_deskripsi), "
                + "eksternal_tempat_kode=values(eksternal_tempat_kode), eksternal_tempat_display=values(eksternal_tempat_display), "
                + "perempuan_hamil_1thn=values(perempuan_hamil_1thn), perempuan_kondisi_kode=values(perempuan_kondisi_kode), "
                + "perempuan_kondisi_display=values(perempuan_kondisi_display), perempuan_hamil_berkontribusi=values(perempuan_hamil_berkontribusi), "
                + "janin_bayi_aktif=values(janin_bayi_aktif), bayi_kembar=values(bayi_kembar), bayi_lahir_mati=values(bayi_lahir_mati), "
                + "bayi_bertahan_jam=values(bayi_bertahan_jam), bayi_jam_lahir=values(bayi_jam_lahir), "
                + "bayi_berat_lahir_gram=values(bayi_berat_lahir_gram), bayi_usia_kehamilan_minggu=values(bayi_usia_kehamilan_minggu), "
                + "bayi_usia_ibu_tahun=values(bayi_usia_ibu_tahun), bayi_kondisi_ibu_kode=values(bayi_kondisi_ibu_kode), "
                + "bayi_kondisi_ibu_display=values(bayi_kondisi_ibu_display), "
                + "operasi_4_minggu=values(operasi_4_minggu), tgl_operasi=values(tgl_operasi), alasan_operasi=values(alasan_operasi), "
                + "dasar_rekam_medis=values(dasar_rekam_medis), dasar_pemeriksaan_luar=values(dasar_pemeriksaan_luar), "
                + "dasar_autopsi_forensik=values(dasar_autopsi_forensik), dasar_autopsi_klinis=values(dasar_autopsi_klinis), "
                + "dasar_lainnya=values(dasar_lainnya), hasil_autopsi_smpk=values(hasil_autopsi_smpk), tgl_update=now()";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, d.noRawat);
            ps.setString(i++, d.noRm);
            ps.setString(i++, d.tglMeninggal);
            ps.setString(i++, normalisasiJam(d.jamMeninggal));
            ps.setString(i++, d.kdDokter);
            ps.setString(i++, d.isDoa);
            ps.setString(i++, d.caraMatiKode);
            ps.setString(i++, d.caraMatiSystem);
            ps.setString(i++, d.caraMatiDisplay);
            ps.setString(i++, d.tempatMeninggal);
            ps.setString(i++, d.alamatMeninggal);
            ps.setString(i++, d.penyebabA);
            ps.setDouble(i++, d.intervalANilai);
            ps.setString(i++, d.intervalAUnit);
            ps.setString(i++, d.penyebabB);
            ps.setDouble(i++, d.intervalBNilai);
            ps.setString(i++, d.intervalBUnit);
            ps.setString(i++, d.penyebabC);
            ps.setDouble(i++, d.intervalCNilai);
            ps.setString(i++, d.intervalCUnit);
            ps.setString(i++, d.penyebabD);
            ps.setDouble(i++, d.intervalDNilai);
            ps.setString(i++, d.intervalDUnit);
            ps.setString(i++, d.kondisiLain);
            ps.setDouble(i++, d.intervalLainNilai);
            ps.setString(i++, d.intervalLainUnit);
            ps.setString(i++, d.eksternalAda);
            ps.setString(i++, d.eksternalTgl.trim().equals("") ? null : d.eksternalTgl.trim());
            ps.setString(i++, d.eksternalDeskripsi);
            ps.setString(i++, d.eksternalTempatKode);
            ps.setString(i++, d.eksternalTempatDisplay);
            ps.setString(i++, d.perempuanHamil1Thn);
            ps.setString(i++, d.perempuanKondisiKode);
            ps.setString(i++, d.perempuanKondisiDisplay);
            ps.setString(i++, d.perempuanHamilBerkontribusi);
            ps.setString(i++, d.janinBayiAktif);
            ps.setString(i++, d.bayiKembar);
            ps.setString(i++, d.bayiLahirMati);
            ps.setDouble(i++, d.bayiBertahanJam);
            ps.setString(i++, d.bayiJamLahir.trim().equals("") ? null : normalisasiJam(d.bayiJamLahir));
            ps.setDouble(i++, d.bayiBeratLahirGram);
            ps.setDouble(i++, d.bayiUsiaKehamilanMinggu);
            ps.setInt(i++, d.bayiUsiaIbuTahun);
            ps.setString(i++, d.bayiKondisiIbuKode);
            ps.setString(i++, d.bayiKondisiIbuDisplay);
            ps.setString(i++, d.operasi4Minggu);
            ps.setString(i++, d.tglOperasi.trim().equals("") ? null : d.tglOperasi.trim());
            ps.setString(i++, d.alasanOperasi);
            ps.setString(i++, d.dasarRekamMedis);
            ps.setString(i++, d.dasarPemeriksaanLuar);
            ps.setString(i++, d.dasarAutopsiForensik);
            ps.setString(i++, d.dasarAutopsiKlinis);
            ps.setString(i++, d.dasarLainnya);
            ps.setString(i++, d.hasilAutopsiSmpk);
            ps.executeUpdate();
            return true;
        } catch (Exception e) {
            System.out.println("Notifikasi simpanDataLokal SMPK : " + e);
            return false;
        }
    }

    /**
     * Mengirim seluruh Observation SMPK yang relevan lalu merakit dan mengirim Composition SMPK (LOINC 64297-5).
     */
    public HasilKirimSMPK kirimSMPK(DataSMPK d) {
        HasilKirimSMPK hasil = new HasilKirimSMPK();
        if (d == null || nz(d.noRawat).equals("")) {
            hasil.pesan = "No. Rawat wajib diisi.";
            return hasil;
        }
        if (nz(d.tglMeninggal).equals("")) {
            hasil.pesan = "Tanggal meninggal wajib diisi.";
            return hasil;
        }
        if (nz(d.penyebabA).equals("")) {
            hasil.pesan = "Penyebab langsung kematian (a) wajib diisi.";
            return hasil;
        }
        simpanDataLokal(d);

        TrackingSMPK tr = muatTracking(d.noRawat);
        String idEncounter = nz(d.idEncounter);
        if (idEncounter.equals("")) {
            idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=? limit 1", d.noRawat);
        }
        if (nz(idEncounter).equals("")) {
            hasil.pesan = "Encounter SATUSEHAT untuk No. Rawat " + d.noRawat + " belum dikirim. Kirim Encounter terlebih dahulu.";
            return hasil;
        }

        String ihsPasien = nz(d.ihsPasien);
        if (ihsPasien.equals("")) {
            ihsPasien = cekViaSatuSehat.resolvePatientIHS(d.noRawat, d.noRm, d.noKtpPasien, d.nmPasien);
        }
        if (nz(ihsPasien).equals("")) {
            hasil.pesan = "IHS Patient untuk " + d.nmPasien + " tidak ditemukan di SATUSEHAT.";
            return hasil;
        }

        String ihsDokter = nz(d.ihsDokter);
        if (ihsDokter.equals("") && !nz(d.ktpDokter).equals("")) {
            ihsDokter = cekViaSatuSehat.tampilIDParktisi(d.ktpDokter);
        }
        if (nz(ihsDokter).equals("")) {
            hasil.pesan = "IHS Practitioner dokter penanggung jawab (" + d.nmDokter + ") tidak ditemukan.";
            return hasil;
        }

        String ihsIbu = "";
        if ("Ya".equalsIgnoreCase(d.janinBayiAktif)) {
            if (!nz(d.ihsIbu).equals("")) {
                ihsIbu = d.ihsIbu;
            } else if (!nz(d.ktpIbu).equals("")) {
                ihsIbu = cekViaSatuSehat.tampilIDPasien(d.ktpIbu);
            }
        }

        String link = koneksiDB.URLFHIRSATUSEHAT();
        String orgId = koneksiDB.IDSATUSEHAT();
        String effIso = toIsoWib(d.tglMeninggal, d.jamMeninggal);
        int sentCount = 0;

        try {
            String token = api.TokenSatuSehat();

            // 1. Data Informasi Kematian
            if (tr.idObsUsia.equals("")) {
                AgeValue age = hitungUsiaSaatMeninggal(d.tglLahir, d.tglMeninggal);
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://loinc.org", "39016-1", "Age at death");
                ObjectNode vq = obs.putObject("valueQuantity");
                vq.put("value", age.value);
                vq.put("unit", age.unit);
                vq.put("system", "http://unitsofmeasure.org");
                vq.put("code", age.ucumCode);
                tr.idObsUsia = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-UsiaMeninggal");
                sentCount++;
            }
            if (tr.idObsTglMeninggal.equals("")) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://loinc.org", "81956-5", "Date and time of death [TimeStamp]");
                obs.put("valueDateTime", effIso);
                tr.idObsTglMeninggal = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-TglMeninggal");
                sentCount++;
            }
            if (tr.idObsCaraMati.equals("")) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://loinc.org", "69449-7", "Manner of death");
                addValueCoding(obs, d.caraMatiSystem, d.caraMatiKode, d.caraMatiDisplay);
                tr.idObsCaraMati = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-CaraMati");
                sentCount++;
            }
            if (tr.idObsDoa.equals("")) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://snomed.info/sct", "63238001", "Dead on arrival at hospital");
                obs.put("valueBoolean", "Ya".equalsIgnoreCase(d.isDoa));
                tr.idObsDoa = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-DoA");
                sentCount++;
            }

            // 2. Penyebab Eksternal (opsional)
            if ("Ya".equalsIgnoreCase(d.eksternalAda)) {
                if (tr.idObsEksTgl.equals("") && !nz(d.eksternalTgl).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000253", "Tanggal kejadian penyebab eksternal");
                    obs.put("valueDateTime", toIsoFromDateTime(d.eksternalTgl, effIso));
                    tr.idObsEksTgl = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-EksTgl");
                    sentCount++;
                }
                if (tr.idObsEksDesk.equals("") && !nz(d.eksternalDeskripsi).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000254", "Deskripsi penyebab eksternal/jenis racun");
                    obs.put("valueString", d.eksternalDeskripsi);
                    tr.idObsEksDesk = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-EksDesk");
                    sentCount++;
                }
                if (tr.idObsEksTempat.equals("") && !nz(d.eksternalTempatKode).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000255", "Tempat kejadian penyebab eksternal");
                    addValueCoding(obs, "http://snomed.info/sct", d.eksternalTempatKode, d.eksternalTempatDisplay);
                    tr.idObsEksTempat = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-EksTempat");
                    sentCount++;
                }
            }

            // 3. Kematian Janin/Bayi (opsional, penting untuk RSIA)
            if ("Ya".equalsIgnoreCase(d.janinBayiAktif)) {
                if (tr.idObsBayiKembar.equals("") && ("Ya".equalsIgnoreCase(d.bayiKembar) || "Tidak".equalsIgnoreCase(d.bayiKembar))) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://loinc.org", "45371-2", "Multiple pregnancy");
                    addFocusIbu(obs, ihsIbu, d.nmIbu);
                    addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.bayiKembar));
                    tr.idObsBayiKembar = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiKembar");
                    sentCount++;
                }
                if (tr.idObsBayiLahirMati.equals("") && ("Ya".equalsIgnoreCase(d.bayiLahirMati) || "Tidak".equalsIgnoreCase(d.bayiLahirMati))) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://snomed.info/sct", "237364002", "Stillbirth");
                    addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.bayiLahirMati));
                    tr.idObsBayiLahirMati = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiLahirMati");
                    sentCount++;
                }
                if (tr.idObsBayiBertahan.equals("") && d.bayiBertahanJam > 0) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000256", "Lama bertahan hidup jika <24 jam");
                    ObjectNode vq = obs.putObject("valueQuantity");
                    vq.put("value", d.bayiBertahanJam);
                    vq.put("unit", "hour");
                    vq.put("system", "http://unitsofmeasure.org");
                    vq.put("code", "h");
                    tr.idObsBayiBertahan = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiBertahan");
                    sentCount++;
                }
                if (tr.idObsBayiWaktuLahir.equals("") && !nz(d.bayiJamLahir).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://loinc.org", "57715-5", "Birth time");
                    obs.put("valueTime", normalisasiJam(d.bayiJamLahir));
                    tr.idObsBayiWaktuLahir = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiWaktuLahir");
                    sentCount++;
                }
                if (tr.idObsBayiBerat.equals("") && d.bayiBeratLahirGram > 0) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "vital-signs", "Vital Signs", "http://loinc.org", "8339-4", "Birth weight Measured");
                    ObjectNode vq = obs.putObject("valueQuantity");
                    vq.put("value", d.bayiBeratLahirGram);
                    vq.put("unit", "gram");
                    vq.put("system", "http://unitsofmeasure.org");
                    vq.put("code", "g");
                    tr.idObsBayiBerat = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiBeratLahir");
                    sentCount++;
                }
                if (tr.idObsBayiUsiaHamil.equals("") && d.bayiUsiaKehamilanMinggu > 0) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://loinc.org", "18185-9", "Gestational age");
                    addFocusIbu(obs, ihsIbu, d.nmIbu);
                    ObjectNode vq = obs.putObject("valueQuantity");
                    vq.put("value", d.bayiUsiaKehamilanMinggu);
                    vq.put("unit", "week");
                    vq.put("system", "http://unitsofmeasure.org");
                    vq.put("code", "wk");
                    tr.idObsBayiUsiaHamil = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiUsiaHamil");
                    sentCount++;
                }
                if (tr.idObsBayiUsiaIbu.equals("") && d.bayiUsiaIbuTahun > 0) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://loinc.org", "30525-0", "Age");
                    addFocusIbu(obs, ihsIbu, d.nmIbu);
                    ObjectNode vq = obs.putObject("valueQuantity");
                    vq.put("value", d.bayiUsiaIbuTahun);
                    vq.put("unit", "year");
                    vq.put("system", "http://unitsofmeasure.org");
                    vq.put("code", "a");
                    tr.idObsBayiUsiaIbu = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiUsiaIbu");
                    sentCount++;
                }
                if (tr.idObsBayiKondisiIbu.equals("") && !nz(d.bayiKondisiIbuKode).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000257", "Kondisi ibu mempengaruhi janin/neonatal");
                    addFocusIbu(obs, ihsIbu, d.nmIbu);
                    addValueCoding(obs, "http://terminology.kemkes.go.id/CodeSystem/icd-10-pm", d.bayiKondisiIbuKode, d.bayiKondisiIbuDisplay);
                    tr.idObsBayiKondisiIbu = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-BayiKondisiIbu");
                    sentCount++;
                }
            }

            // 4. Kematian Perempuan
            if ("P".equalsIgnoreCase(d.jkPasien) && ("Ya".equalsIgnoreCase(d.perempuanHamil1Thn) || "Tidak".equalsIgnoreCase(d.perempuanHamil1Thn))) {
                if (tr.idObsPrHamil1Thn.equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000263", "Riwayat hamil 1 tahun terakhir");
                    addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.perempuanHamil1Thn));
                    tr.idObsPrHamil1Thn = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-PrHamil1Thn");
                    sentCount++;
                }
                if ("Ya".equalsIgnoreCase(d.perempuanHamil1Thn)) {
                    if (tr.idObsPrKondisi.equals("") && !nz(d.perempuanKondisiKode).equals("")) {
                        ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                                "survey", "Survey", "http://terminology.kemkes.go.id", "TK000264", "Kondisi saat meninggal (jika pernah hamil)");
                        addValueCoding(obs, "http://snomed.info/sct", d.perempuanKondisiKode, d.perempuanKondisiDisplay);
                        tr.idObsPrKondisi = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-PrKondisi");
                        sentCount++;
                    }
                    if (tr.idObsPrKontribusi.equals("") && ("Ya".equalsIgnoreCase(d.perempuanHamilBerkontribusi) || "Tidak".equalsIgnoreCase(d.perempuanHamilBerkontribusi))) {
                        ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                                "survey", "Survey", "http://terminology.kemkes.go.id", "TK000266", "Kehamilan berkontribusi pada kematian");
                        addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.perempuanHamilBerkontribusi));
                        tr.idObsPrKontribusi = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-PrKontribusi");
                        sentCount++;
                    }
                }
            }

            // 5. Data Medis Penyebab Kematian (a, b, c, d & Kondisi Lain)
            if (tr.idObsPenyebabA.equals("") && !nz(d.penyebabA).equals("")) {
                tr.idObsPenyebabA = kirimObservationPenyebab(link, token, ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        1, d.penyebabA, d.intervalANilai, d.intervalAUnit, d.noRawat, "SMPK-PenyebabA");
                sentCount++;
            }
            if (tr.idObsPenyebabB.equals("") && !nz(d.penyebabB).equals("")) {
                tr.idObsPenyebabB = kirimObservationPenyebab(link, token, ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        2, d.penyebabB, d.intervalBNilai, d.intervalBUnit, d.noRawat, "SMPK-PenyebabB");
                sentCount++;
            }
            if (tr.idObsPenyebabC.equals("") && !nz(d.penyebabC).equals("")) {
                tr.idObsPenyebabC = kirimObservationPenyebab(link, token, ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        3, d.penyebabC, d.intervalCNilai, d.intervalCUnit, d.noRawat, "SMPK-PenyebabC");
                sentCount++;
            }
            if (tr.idObsPenyebabD.equals("") && !nz(d.penyebabD).equals("")) {
                tr.idObsPenyebabD = kirimObservationPenyebab(link, token, ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        4, d.penyebabD, d.intervalDNilai, d.intervalDUnit, d.noRawat, "SMPK-PenyebabD");
                sentCount++;
            }
            if (tr.idObsKondisiLain.equals("") && !nz(d.kondisiLain).equals("")) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "exam", "Exam", "http://loinc.org", "69441-4", "Other significant causes or conditions of death");
                obs.put("valueString", d.kondisiLain);
                if (d.intervalLainNilai > 0) {
                    ArrayNode comps = obs.putArray("component");
                    comps.add(buatComponentInterval("http://loinc.org", "69440-6", "Disease onset to death interval", d.intervalLainNilai, d.intervalLainUnit));
                }
                tr.idObsKondisiLain = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-KondisiLain");
                sentCount++;
            }

            // 6. Data Medis Lainnya
            if (tr.idObsOperasi4Mgg.equals("") && ("Ya".equalsIgnoreCase(d.operasi4Minggu) || "Tidak".equalsIgnoreCase(d.operasi4Minggu))) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://terminology.kemkes.go.id", "TK000267", "Operasi 4 minggu sebelum kematian");
                addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.operasi4Minggu));
                tr.idObsOperasi4Mgg = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-Operasi4Mgg");
                sentCount++;
            }
            if ("Ya".equalsIgnoreCase(d.operasi4Minggu)) {
                if (tr.idObsTglOperasi.equals("") && !nz(d.tglOperasi).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000268", "Tanggal operasi (sebelum kematian)");
                    obs.put("valueDateTime", toIsoFromDateTime(d.tglOperasi, effIso));
                    tr.idObsTglOperasi = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-TglOperasi");
                    sentCount++;
                }
                if (tr.idObsAlasanOperasi.equals("") && !nz(d.alasanOperasi).equals("")) {
                    ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                            "survey", "Survey", "http://terminology.kemkes.go.id", "TK000269", "Alasan operasi (sebelum kematian)");
                    obs.put("valueString", d.alasanOperasi);
                    tr.idObsAlasanOperasi = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-AlasanOperasi");
                    sentCount++;
                }
            }
            if (tr.idObsDasarDiagnosis.equals("")) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://terminology.kemkes.go.id", "TK000635", "Dasar Diagnosis Penyebab Kematian");
                ArrayNode comps = obs.putArray("component");
                comps.add(buatComponentBoolean("http://snomed.info/sct", "129465004", "Medical record", "Rekam Medis", "Ya".equalsIgnoreCase(d.dasarRekamMedis)));
                comps.add(buatComponentBoolean("http://terminology.kemkes.go.id", "TK000636", "Pemeriksaan luar", "Pemeriksaan luar", "Ya".equalsIgnoreCase(d.dasarPemeriksaanLuar)));
                comps.add(buatComponentBoolean("http://snomed.info/sct", "5785009", "Forensic autopsy", "Autopsi forensik", "Ya".equalsIgnoreCase(d.dasarAutopsiForensik)));
                comps.add(buatComponentBoolean("http://terminology.kemkes.go.id", "TK000637", "Autopsi klinis", "Autopsi klinis", "Ya".equalsIgnoreCase(d.dasarAutopsiKlinis)));
                if (!nz(d.dasarLainnya).equals("")) {
                    ObjectNode cLain = comps.addObject();
                    ObjectNode cc = cLain.putObject("code");
                    ObjectNode coding = cc.putArray("coding").addObject();
                    coding.put("system", "http://snomed.info/sct");
                    coding.put("code", "74964007");
                    coding.put("display", "Other");
                    cc.put("text", "Lainnya");
                    cLain.put("valueString", d.dasarLainnya);
                }
                tr.idObsDasarDiagnosis = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-DasarDiagnosis");
                sentCount++;
            }
            if (tr.idObsHasilAutopsi.equals("") && ("Ya".equalsIgnoreCase(d.hasilAutopsiSmpk) || "Tidak".equalsIgnoreCase(d.hasilAutopsiSmpk))) {
                ObjectNode obs = baseObs(ihsPasien, d.nmPasien, ihsDokter, idEncounter, effIso,
                        "survey", "Survey", "http://terminology.kemkes.go.id", "TK000270", "Hasil autopsi digunakan untuk SMPK");
                addYesNoCoding(obs, "Ya".equalsIgnoreCase(d.hasilAutopsiSmpk));
                tr.idObsHasilAutopsi = postResource(link, token, "Observation", mapper.writeValueAsString(obs), d.noRawat, "SMPK-HasilAutopsi");
                sentCount++;
            }

            // 7. Composition SMPK (LOINC 64297-5)
            if (tr.idComposition.equals("")) {
                String compJson = buildCompositionJson(d, tr, orgId, ihsPasien, ihsDokter, idEncounter, effIso);
                tr.idComposition = postResource(link, token, "Composition", compJson, d.noRawat, "SMPK");
                if (!tr.idComposition.equals("")) {
                    simpanCompositionDanTteLokal(d, tr.idComposition, ihsDokter);
                }
            }

            tr.statusKirim = tr.idComposition.equals("") ? "Sebagian" : "Terkirim";
            tr.pesanError = "";
            simpanTracking(d.noRawat, tr);

            hasil.sukses = !tr.idComposition.equals("");
            hasil.idComposition = tr.idComposition;
            hasil.jumlahObservationTerkirim = sentCount;
            hasil.pesan = hasil.sukses
                    ? "SMPK berhasil dikirim ke SATUSEHAT (Composition ID: " + tr.idComposition + ")."
                    : "Sebagian Observation tersimpan, namun Composition belum terbentuk.";
        } catch (Exception e) {
            String err = formatHttpError(e);
            tr.statusKirim = "Gagal";
            tr.pesanError = err;
            simpanTracking(d.noRawat, tr);
            hasil.pesan = "Gagal kirim SMPK: " + err;
        }
        return hasil;
    }

    /**
     * Mengecek hasil verifikasi kode ICD-10 oleh Central Koder Kemenkes via GET /Observation/:id.
     */
    public String cekVerifikasiCentralKoder(String noRawat) {
        TrackingSMPK tr = muatTracking(noRawat);
        String link = koneksiDB.URLFHIRSATUSEHAT();
        StringBuilder ringkasan = new StringBuilder();
        try {
            String token = api.TokenSatuSehat();
            tr.verifIcdA = ambilVerifyCode(link, token, tr.idObsPenyebabA);
            tr.verifIcdB = ambilVerifyCode(link, token, tr.idObsPenyebabB);
            tr.verifIcdC = ambilVerifyCode(link, token, tr.idObsPenyebabC);
            tr.verifIcdD = ambilVerifyCode(link, token, tr.idObsPenyebabD);
            tr.verifIcdLain = ambilVerifyCode(link, token, tr.idObsKondisiLain);
            simpanTracking(noRawat, tr);

            if (!tr.verifIcdA.equals("")) ringkasan.append("Penyebab (a): ").append(tr.verifIcdA).append("\n");
            if (!tr.verifIcdB.equals("")) ringkasan.append("Penyebab (b): ").append(tr.verifIcdB).append("\n");
            if (!tr.verifIcdC.equals("")) ringkasan.append("Penyebab (c): ").append(tr.verifIcdC).append("\n");
            if (!tr.verifIcdD.equals("")) ringkasan.append("Penyebab (d): ").append(tr.verifIcdD).append("\n");
            if (!tr.verifIcdLain.equals("")) ringkasan.append("Kondisi Lain: ").append(tr.verifIcdLain).append("\n");
            if (ringkasan.length() == 0) {
                return "Belum ada komponen verify-code dari Central Koder Kemenkes pada Observation penyebab kematian.";
            }
            return ringkasan.toString();
        } catch (Exception e) {
            return "Gagal mengambil hasil verifikasi: " + formatHttpError(e);
        }
    }

    /**
     * Registrasi Patient khusus jenazah tanpa identitas (nik-sementara) atau WNA (paspor) sesuai Use Case 48.
     */
    public String createPatientJenazahKhusus(String noRawat, String noRm, String jenisIdentifier, String nilaiIdentifier,
            String nama, String jk, String tglLahir, String alamat, boolean deceased) throws Exception {
        String link = koneksiDB.URLFHIRSATUSEHAT();
        String token = api.TokenSatuSehat();

        ObjectNode root = mapper.createObjectNode();
        root.put("resourceType", "Patient");
        root.putObject("meta").putArray("profile").add("https://fhir.kemkes.go.id/r4/StructureDefinition/Patient");

        ObjectNode idObj = root.putArray("identifier").addObject();
        idObj.put("use", "official");
        idObj.put("system", "paspor".equalsIgnoreCase(jenisIdentifier)
                ? "https://fhir.kemkes.go.id/id/paspor"
                : "https://fhir.kemkes.go.id/id/nik-sementara");
        idObj.put("value", nilaiIdentifier);

        root.put("active", true);
        ObjectNode nameObj = root.putArray("name").addObject();
        nameObj.put("use", "official");
        nameObj.put("text", nama);
        root.put("gender", "P".equalsIgnoreCase(jk) ? "female" : "male");
        if (!nz(tglLahir).equals("") && !tglLahir.startsWith("0000")) {
            root.put("birthDate", tglLahir);
        }
        root.put("deceasedBoolean", deceased);

        ObjectNode addr = root.putArray("address").addObject();
        addr.put("use", "home");
        addr.putArray("line").add(nz(alamat).equals("") ? "-" : alamat);
        addr.put("city", nz(koneksiDB.KABUPATENSATUSEHAT(), "-"));
        if (!nz(koneksiDB.KODEPOSSATUSEHAT()).equals("")) {
            addr.put("postalCode", koneksiDB.KODEPOSSATUSEHAT());
        }
        addr.put("country", "ID");
        ObjectNode adminExt = addr.putArray("extension").addObject();
        adminExt.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/administrativeCode");
        ArrayNode adminItems = adminExt.putArray("extension");
        addAdminCode(adminItems, "province", koneksiDB.PROPINSISATUSEHAT());
        addAdminCode(adminItems, "city", koneksiDB.KABUPATENSATUSEHAT());
        addAdminCode(adminItems, "district", koneksiDB.KECAMATANSATUSEHAT());
        addAdminCode(adminItems, "village", koneksiDB.KELURAHANSATUSEHAT());

        ObjectNode cit = root.putArray("extension").addObject();
        cit.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/citizenshipStatus");
        cit.put("valueCode", "paspor".equalsIgnoreCase(jenisIdentifier) ? "WNA" : "WNI");

        String payload = mapper.writeValueAsString(root);
        String idPasien = postResource(link, token, "Patient", payload, noRawat, "SMPK-PatientKhusus");
        if (!idPasien.equals("") && !nz(noRm).equals("")) {
            Sequel.queryu2tf("insert into satu_sehat_pasien (no_rkm_medis, id_pasien) values (?,?) on duplicate key update id_pasien=values(id_pasien)",
                    2, new String[]{noRm, idPasien});
        }
        return idPasien;
    }

    private String buildCompositionJson(DataSMPK d, TrackingSMPK tr, String orgId,
            String ihsPasien, String ihsDokter, String idEncounter, String effIso) throws Exception {
        String nmRs = ambilNamaRS();
        String alamatRs = ambilAlamatRS();
        String kotaRs = ambilKotaRS();

        ObjectNode comp = mapper.createObjectNode();
        comp.put("resourceType", "Composition");
        ObjectNode ident = comp.putObject("identifier");
        ident.put("system", "http://sys-ids.kemkes.go.id/composition/" + orgId);
        ident.put("value", "SMPK-" + d.noRawat.replace("/", ""));
        comp.put("status", "final");

        // Contained Location Tempat Meninggal
        ArrayNode contained = comp.putArray("contained");
        ObjectNode loc = contained.addObject();
        loc.put("resourceType", "Location");
        loc.put("id", "loc-smpk");
        boolean diFaskes = d.tempatMeninggal.toLowerCase().contains("rumah sakit")
                || d.tempatMeninggal.toLowerCase().contains("puskesmas")
                || d.tempatMeninggal.toLowerCase().contains("bersalin");
        loc.put("name", diFaskes ? nmRs : d.tempatMeninggal);
        ArrayNode locTypes = loc.putArray("type");
        addLocType(locTypes, "LT000005", "Alamat Mati");
        if (diFaskes) {
            addLocType(locTypes, "LT000002", "Tempat Meninggal Faskes");
        }
        ObjectNode mo = loc.putObject("managingOrganization");
        mo.put("reference", "Organization/" + orgId);
        mo.put("display", nmRs);

        ObjectNode addr = loc.putObject("address");
        addr.put("use", "work");
        addr.putArray("line").add(nz(d.alamatMeninggal).equals("") ? alamatRs : d.alamatMeninggal);
        if (!kotaRs.equals("")) addr.put("city", kotaRs);
        if (!nz(koneksiDB.KODEPOSSATUSEHAT()).equals("")) addr.put("postalCode", koneksiDB.KODEPOSSATUSEHAT());
        addr.put("country", "ID");
        ObjectNode adminExt = addr.putArray("extension").addObject();
        adminExt.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/administrativeCode");
        ArrayNode adminItems = adminExt.putArray("extension");
        addAdminCode(adminItems, "province", koneksiDB.PROPINSISATUSEHAT());
        addAdminCode(adminItems, "city", koneksiDB.KABUPATENSATUSEHAT());
        addAdminCode(adminItems, "district", koneksiDB.KECAMATANSATUSEHAT());
        addAdminCode(adminItems, "village", koneksiDB.KELURAHANSATUSEHAT());

        ObjectNode typeCoding = comp.putObject("type").putArray("coding").addObject();
        typeCoding.put("system", "http://loinc.org");
        typeCoding.put("code", "64297-5");
        typeCoding.put("display", "Death certificate");

        ObjectNode subj = comp.putObject("subject");
        subj.put("reference", "Patient/" + ihsPasien);
        subj.put("display", d.nmPasien);
        comp.putObject("encounter").put("reference", "Encounter/" + idEncounter);
        comp.put("date", effIso);

        ObjectNode author = comp.putArray("author").addObject();
        author.put("reference", "Practitioner/" + ihsDokter);
        author.put("display", d.nmDokter);

        comp.put("title", "Sertifikat Medis Penyebab Kematian");
        ObjectNode att = comp.putArray("attester").addObject();
        att.put("mode", "official");
        ObjectNode party = att.putObject("party");
        party.put("reference", "Organization/" + orgId);
        party.put("display", nmRs);

        ArrayNode sections = comp.putArray("section");

        // Section 1: Data Informasi Kematian
        ObjectNode sec1 = createSection("Data Informasi Kematian", "http://terminology.kemkes.go.id", "TK000258", "Data informasi kematian");
        ArrayNode ent1 = sec1.putArray("entry");
        addEntry(ent1, diFaskes ? "Tempat Meninggal Faskes" : "Alamat Meninggal", "#loc-smpk");
        addObsEntry(ent1, "Usia Saat Meninggal", tr.idObsUsia);
        addObsEntry(ent1, "Tanggal Meninggal", tr.idObsTglMeninggal);
        addObsEntry(ent1, "Apakah Dead on Arrival (DoA)", tr.idObsDoa);
        addObsEntry(ent1, "Cara Mati", tr.idObsCaraMati);
        sections.add(sec1);

        // Section 2: Penyebab Eksternal
        ObjectNode sec2 = createSection("Penyebab Eksternal", "http://loinc.org", "11374-6", "Injury incident description Narrative");
        ArrayNode ent2 = sec2.putArray("entry");
        addObsEntry(ent2, "Tanggal Kejadian Penyebab Eksternal", tr.idObsEksTgl);
        addObsEntry(ent2, "Deskripsi Penyebab Eksternal", tr.idObsEksDesk);
        addObsEntry(ent2, "Tempat Kejadian Penyebab Eksternal", tr.idObsEksTempat);
        if (ent2.size() > 0) sections.add(sec2);

        // Section 3: Kematian Janin/Bayi
        ObjectNode sec3 = createSection("Kematian Janin/Bayi", "http://snomed.info/sct", "276507005", "Fetal death");
        ArrayNode ent3 = sec3.putArray("entry");
        addObsEntry(ent3, "Kehamilan Kembar", tr.idObsBayiKembar);
        addObsEntry(ent3, "Lahir Mati", tr.idObsBayiLahirMati);
        addObsEntry(ent3, "Lama Bertahan Hidup Kurang dari 24 Jam", tr.idObsBayiBertahan);
        addObsEntry(ent3, "Waktu Kelahiran", tr.idObsBayiWaktuLahir);
        addObsEntry(ent3, "Berat Lahir", tr.idObsBayiBerat);
        addObsEntry(ent3, "Usia Ibu", tr.idObsBayiUsiaIbu);
        addObsEntry(ent3, "Usia Kehamilan yang Dilewati", tr.idObsBayiUsiaHamil);
        addObsEntry(ent3, "Kondisi Ibu Mempengaruhi Janin / Neonatal", tr.idObsBayiKondisiIbu);
        if (ent3.size() > 0) sections.add(sec3);

        // Section 4: Kematian Perempuan
        ObjectNode sec4 = createSection("Kematian Perempuan", "http://terminology.kemkes.go.id", "TK000271", "Kematian perempuan");
        ArrayNode ent4 = sec4.putArray("entry");
        addObsEntry(ent4, "Riwayat Hamil 1 Tahun Terakhir", tr.idObsPrHamil1Thn);
        addObsEntry(ent4, "Kondisi saat Meninggal (Jika Pernah Hamil)", tr.idObsPrKondisi);
        addObsEntry(ent4, "Kehamilan Berkontribusi pada Kematian", tr.idObsPrKontribusi);
        if (ent4.size() > 0) sections.add(sec4);

        // Section 5: Data Medis Penyebab Kematian
        ObjectNode sec5 = createSection("Data Medis Penyebab Kematian", "http://loinc.org", "79378-6", "Cause of death");
        ArrayNode ent5 = sec5.putArray("entry");
        addObsEntry(ent5, "Penyebab Langsung Kematian", tr.idObsPenyebabA);
        addObsEntry(ent5, "Penyebab Terjadinya a (b)", tr.idObsPenyebabB);
        addObsEntry(ent5, "Penyebab Terjadinya b (c)", tr.idObsPenyebabC);
        addObsEntry(ent5, "Penyebab Terjadinya c (d)", tr.idObsPenyebabD);
        addObsEntry(ent5, "Kondisi Lain yang Berkontribusi pada Kematian", tr.idObsKondisiLain);
        if (ent5.size() > 0) sections.add(sec5);

        // Section 6: Data Medis Lainnya
        ObjectNode sec6 = createSection("Data Medis Lainnya", "http://loinc.org", "69441-4", "Other significant causes or conditions of death");
        ArrayNode ent6 = sec6.putArray("entry");
        addObsEntry(ent6, "Operasi 4 Minggu Sebelum Kematian", tr.idObsOperasi4Mgg);
        addObsEntry(ent6, "Tanggal Operasi (Sebelum Kematian)", tr.idObsTglOperasi);
        addObsEntry(ent6, "Alasan Operasi (Sebelum Kematian)", tr.idObsAlasanOperasi);
        addObsEntry(ent6, "Dasar Diagnosis Penyebab Kematian", tr.idObsDasarDiagnosis);
        addObsEntry(ent6, "Hasil Autopsi Digunakan untuk SMPK", tr.idObsHasilAutopsi);
        if (ent6.size() > 0) sections.add(sec6);

        return mapper.writeValueAsString(comp);
    }

    private String kirimObservationPenyebab(String link, String token, String ihsPasien, String nmPasien,
            String ihsDokter, String idEncounter, String effIso, int lineNumber, String deskripsi,
            double intervalNilai, String intervalUnit, String noRawat, String logTag) throws Exception {
        ObjectNode obs = baseObs(ihsPasien, nmPasien, ihsDokter, idEncounter, effIso,
                "exam", "Exam", "http://loinc.org", "79378-6", "Cause of death");
        obs.put("valueString", deskripsi);
        ArrayNode comps = obs.putArray("component");

        ObjectNode lineComp = comps.addObject();
        ObjectNode lineCoding = lineComp.putObject("code").putArray("coding").addObject();
        lineCoding.put("system", "http://terminology.kemkes.go.id");
        lineCoding.put("code", "line-number");
        lineCoding.put("display", "Line Number");
        lineComp.put("valueInteger", lineNumber);

        if (intervalNilai > 0) {
            String intSys = lineNumber == 1 ? "http://loinc.org" : "http://terminology.kemkes.go.id";
            String intCode = lineNumber == 1 ? "69440-6"
                    : (lineNumber == 2 ? "TK000259" : (lineNumber == 3 ? "TK000260" : "TK000261"));
            String intDisp = lineNumber == 1 ? "Disease onset to death interval"
                    : (lineNumber == 2 ? "Interval waktu terjadinya b sampai terjadinya a"
                    : (lineNumber == 3 ? "Interval waktu terjadinya c sampai terjadinya b"
                    : "Interval waktu terjadinya d sampai terjadinya c"));
            comps.add(buatComponentInterval(intSys, intCode, intDisp, intervalNilai, intervalUnit));
        }

        return postResource(link, token, "Observation", mapper.writeValueAsString(obs), noRawat, logTag);
    }

    private String postResource(String link, String token, String resourceType, String payload,
            String noRawat, String logJenis) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("Authorization", "Bearer " + token);
        String url = link + "/" + resourceType;
        try {
            HttpEntity<String> req = new HttpEntity<>(payload, headers);
            String body = api.getRest().exchange(url, HttpMethod.POST, req, String.class).getBody();
            JsonNode root = mapper.readTree(body);
            String id = nz(root.path("id").asText());
            LogSatuSehat.catat(noRawat, logJenis, "POST", payload, id, body, id.isEmpty() ? "Gagal" : "Sukses", "");
            return id;
        } catch (HttpStatusCodeException ex) {
            String respBody = ex.getResponseBodyAsString();
            LogSatuSehat.catat(noRawat, logJenis, "POST", payload, "", respBody, "Gagal", ex.getStatusCode().toString());
            throw ex;
        }
    }

    private String ambilVerifyCode(String link, String token, String obsId) throws Exception {
        if (nz(obsId).equals("")) return "";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("Authorization", "Bearer " + token);
        HttpEntity<String> req = new HttpEntity<>(headers);
        String body = api.getRest().exchange(link + "/Observation/" + obsId, HttpMethod.GET, req, String.class).getBody();
        JsonNode root = mapper.readTree(body);
        JsonNode comps = root.path("component");
        if (comps.isArray()) {
            for (JsonNode c : comps) {
                JsonNode codings = c.path("code").path("coding");
                if (codings.isArray()) {
                    for (JsonNode cd : codings) {
                        if ("verify-code".equals(cd.path("code").asText())) {
                            JsonNode vCoding = c.path("valueCodeableConcept").path("coding");
                            if (vCoding.isArray() && vCoding.size() > 0) {
                                String k = nz(vCoding.get(0).path("code").asText());
                                String disp = nz(vCoding.get(0).path("display").asText());
                                return k + (disp.equals("") ? "" : " - " + disp);
                            }
                        }
                    }
                }
            }
        }
        return "";
    }

    private void simpanCompositionDanTteLokal(DataSMPK d, String idComp, String ihsDokter) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, "
                + "coding_system, coding_display, title, tgl_composition, tgl_kirim) "
                + "values (?,?,'final','64297-5','http://loinc.org','Death certificate',"
                + "'Sertifikat Medis Penyebab Kematian',now(),now()) "
                + "on duplicate key update title=values(title), tgl_kirim=now()")) {
            ps.setString(1, d.noRawat);
            ps.setString(2, idComp);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_composition SMPK : " + e.getMessage());
        }
        try (PreparedStatement ps = koneksi.prepareStatement(
                "insert into satu_sehat_tte_pra (no_rawat, kode_jenis, no_dokumen, resource_type, "
                + "id_resource, id_consent, id_related_person, id_practitioner, nama_penanda, "
                + "signer_type, signer_id, tgl_kirim) values (?,'SMPK',?,'Composition',?,'','',?,?,'Practitioner',?,now()) "
                + "on duplicate key update id_resource=values(id_resource), id_practitioner=values(id_practitioner), "
                + "nama_penanda=values(nama_penanda), signer_id=values(signer_id), tgl_kirim=now()")) {
            ps.setString(1, d.noRawat);
            ps.setString(2, d.noRm);
            ps.setString(3, idComp);
            ps.setString(4, nz(ihsDokter));
            ps.setString(5, nz(d.nmDokter));
            ps.setString(6, nz(ihsDokter));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpan satu_sehat_tte_pra SMPK : " + e.getMessage());
        }
    }

    private void simpanTracking(String noRawat, TrackingSMPK t) {
        String sql = "insert into satu_sehat_smpk ("
                + "no_rawat, id_obs_usia, id_obs_tgl_meninggal, id_obs_cara_mati, id_obs_doa, "
                + "id_obs_eks_tgl, id_obs_eks_desk, id_obs_eks_tempat, "
                + "id_obs_bayi_kembar, id_obs_bayi_lahir_mati, id_obs_bayi_bertahan, id_obs_bayi_waktu_lahir, "
                + "id_obs_bayi_berat, id_obs_bayi_usia_hamil, id_obs_bayi_usia_ibu, id_obs_bayi_kondisi_ibu, "
                + "id_obs_pr_hamil_1thn, id_obs_pr_kondisi, id_obs_pr_kontribusi, "
                + "id_obs_penyebab_a, id_obs_penyebab_b, id_obs_penyebab_c, id_obs_penyebab_d, id_obs_kondisi_lain, "
                + "id_obs_operasi_4mgg, id_obs_tgl_operasi, id_obs_alasan_operasi, id_obs_dasar_diagnosis, id_obs_hasil_autopsi, "
                + "id_composition, verif_icd_a, verif_icd_b, verif_icd_c, verif_icd_d, verif_icd_lain, "
                + "status_kirim, pesan_error, tgl_kirim"
                + ") values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now()) "
                + "on duplicate key update "
                + "id_obs_usia=values(id_obs_usia), id_obs_tgl_meninggal=values(id_obs_tgl_meninggal), "
                + "id_obs_cara_mati=values(id_obs_cara_mati), id_obs_doa=values(id_obs_doa), "
                + "id_obs_eks_tgl=values(id_obs_eks_tgl), id_obs_eks_desk=values(id_obs_eks_desk), "
                + "id_obs_eks_tempat=values(id_obs_eks_tempat), id_obs_bayi_kembar=values(id_obs_bayi_kembar), "
                + "id_obs_bayi_lahir_mati=values(id_obs_bayi_lahir_mati), id_obs_bayi_bertahan=values(id_obs_bayi_bertahan), "
                + "id_obs_bayi_waktu_lahir=values(id_obs_bayi_waktu_lahir), id_obs_bayi_berat=values(id_obs_bayi_berat), "
                + "id_obs_bayi_usia_hamil=values(id_obs_bayi_usia_hamil), id_obs_bayi_usia_ibu=values(id_obs_bayi_usia_ibu), "
                + "id_obs_bayi_kondisi_ibu=values(id_obs_bayi_kondisi_ibu), id_obs_pr_hamil_1thn=values(id_obs_pr_hamil_1thn), "
                + "id_obs_pr_kondisi=values(id_obs_pr_kondisi), id_obs_pr_kontribusi=values(id_obs_pr_kontribusi), "
                + "id_obs_penyebab_a=values(id_obs_penyebab_a), id_obs_penyebab_b=values(id_obs_penyebab_b), "
                + "id_obs_penyebab_c=values(id_obs_penyebab_c), id_obs_penyebab_d=values(id_obs_penyebab_d), "
                + "id_obs_kondisi_lain=values(id_obs_kondisi_lain), id_obs_operasi_4mgg=values(id_obs_operasi_4mgg), "
                + "id_obs_tgl_operasi=values(id_obs_tgl_operasi), id_obs_alasan_operasi=values(id_obs_alasan_operasi), "
                + "id_obs_dasar_diagnosis=values(id_obs_dasar_diagnosis), id_obs_hasil_autopsi=values(id_obs_hasil_autopsi), "
                + "id_composition=values(id_composition), verif_icd_a=values(verif_icd_a), "
                + "verif_icd_b=values(verif_icd_b), verif_icd_c=values(verif_icd_c), "
                + "verif_icd_d=values(verif_icd_d), verif_icd_lain=values(verif_icd_lain), "
                + "status_kirim=values(status_kirim), pesan_error=values(pesan_error), tgl_kirim=now()";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, noRawat);
            ps.setString(i++, t.idObsUsia);
            ps.setString(i++, t.idObsTglMeninggal);
            ps.setString(i++, t.idObsCaraMati);
            ps.setString(i++, t.idObsDoa);
            ps.setString(i++, t.idObsEksTgl);
            ps.setString(i++, t.idObsEksDesk);
            ps.setString(i++, t.idObsEksTempat);
            ps.setString(i++, t.idObsBayiKembar);
            ps.setString(i++, t.idObsBayiLahirMati);
            ps.setString(i++, t.idObsBayiBertahan);
            ps.setString(i++, t.idObsBayiWaktuLahir);
            ps.setString(i++, t.idObsBayiBerat);
            ps.setString(i++, t.idObsBayiUsiaHamil);
            ps.setString(i++, t.idObsBayiUsiaIbu);
            ps.setString(i++, t.idObsBayiKondisiIbu);
            ps.setString(i++, t.idObsPrHamil1Thn);
            ps.setString(i++, t.idObsPrKondisi);
            ps.setString(i++, t.idObsPrKontribusi);
            ps.setString(i++, t.idObsPenyebabA);
            ps.setString(i++, t.idObsPenyebabB);
            ps.setString(i++, t.idObsPenyebabC);
            ps.setString(i++, t.idObsPenyebabD);
            ps.setString(i++, t.idObsKondisiLain);
            ps.setString(i++, t.idObsOperasi4Mgg);
            ps.setString(i++, t.idObsTglOperasi);
            ps.setString(i++, t.idObsAlasanOperasi);
            ps.setString(i++, t.idObsDasarDiagnosis);
            ps.setString(i++, t.idObsHasilAutopsi);
            ps.setString(i++, t.idComposition);
            ps.setString(i++, t.verifIcdA);
            ps.setString(i++, t.verifIcdB);
            ps.setString(i++, t.verifIcdC);
            ps.setString(i++, t.verifIcdD);
            ps.setString(i++, t.verifIcdLain);
            ps.setString(i++, t.statusKirim);
            ps.setString(i++, t.pesanError);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpanTracking SMPK : " + e.getMessage());
        }
    }

    private void prefillDataBayi(DataSMPK d) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select ifnull(pb.berat_badan,'') as bb, ifnull(pb.jam_lahir,'') as jam_lahir, "
                + "ifnull(pb.umur_ibu,'') as umur_ibu, ifnull(pbb.kehamilan,'') as kehamilan, "
                + "ifnull(pbb.umur_kehamilan,'') as umur_kehamilan, ifnull(pbb.no_rkm_medis_ibu,'') as rm_ibu, "
                + "ifnull(ibu.nm_pasien,'') as nm_ibu, ifnull(ibu.no_ktp,'') as ktp_ibu, ifnull(ibu.tgl_lahir,'') as tgl_lahir_ibu "
                + "from pasien p "
                + "left join pasien_bayi pb on pb.no_rkm_medis=p.no_rkm_medis "
                + "left join penilaian_bayi_baru_lahir pbb on pbb.no_rawat=? "
                + "left join pasien ibu on ibu.no_rkm_medis=pbb.no_rkm_medis_ibu "
                + "where p.no_rkm_medis=? limit 1")) {
            ps.setString(1, d.noRawat);
            ps.setString(2, d.noRm);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String bb = nz(rs.getString("bb"));
                    String jamLahir = nz(rs.getString("jam_lahir"));
                    String kehamilan = nz(rs.getString("kehamilan"));
                    String uk = nz(rs.getString("umur_kehamilan"));
                    String umurIbu = nz(rs.getString("umur_ibu"));
                    boolean isBayi = !bb.equals("") || !jamLahir.equals("") || isUmurNeonatus(d.tglLahir, d.tglMeninggal);
                    if (isBayi) {
                        d.janinBayiAktif = "Ya";
                        if (!bb.equals("")) {
                            d.bayiBeratLahirGram = parseAngka(bb);
                        }
                        d.bayiJamLahir = jamLahir;
                        if (kehamilan.equalsIgnoreCase("Kembar")) d.bayiKembar = "Ya";
                        else if (kehamilan.equalsIgnoreCase("Tunggal")) d.bayiKembar = "Tidak";
                        if (!uk.equals("")) {
                            d.bayiUsiaKehamilanMinggu = parseAngka(uk);
                        }
                        if (!umurIbu.equals("")) {
                            d.bayiUsiaIbuTahun = (int) parseAngka(umurIbu);
                        } else if (!nz(rs.getString("tgl_lahir_ibu")).equals("") && !nz(d.tglMeninggal).equals("")) {
                            d.bayiUsiaIbuTahun = hitungTahun(nz(rs.getString("tgl_lahir_ibu")), d.tglMeninggal);
                        }
                        d.noRmIbu = nz(rs.getString("rm_ibu"));
                        d.nmIbu = nz(rs.getString("nm_ibu"));
                        d.ktpIbu = nz(rs.getString("ktp_ibu"));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi prefillDataBayi SMPK : " + e.getMessage());
        }
    }

    private void prefillDataOperasi(DataSMPK d) {
        if (nz(d.tglMeninggal).equals("")) return;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select o.tgl_operasi, ifnull(lo.diagnosa_preop,'') as diag_pre, ifnull(lo.diagnosa_postop,'') as diag_post "
                + "from operasi o "
                + "left join laporan_operasi lo on lo.no_rawat=o.no_rawat "
                + "where o.no_rawat=? and o.tgl_operasi >= date_sub(?, interval 28 day) "
                + "order by o.tgl_operasi desc limit 1")) {
            ps.setString(1, d.noRawat);
            ps.setString(2, d.tglMeninggal);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    d.operasi4Minggu = "Ya";
                    d.tglOperasi = nz(rs.getString("tgl_operasi"));
                    String post = nz(rs.getString("diag_post"));
                    String pre = nz(rs.getString("diag_pre"));
                    d.alasanOperasi = !post.equals("") ? post : pre;
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi prefillDataOperasi SMPK : " + e.getMessage());
        }
    }

    private String isiDeskripsiICD(String kodeIcd) {
        String k = nz(kodeIcd);
        if (k.equals("") || k.equals("-")) return "";
        String nm = Sequel.cariIsi("select nm_penyakit from penyakit where kd_penyakit=? limit 1", k);
        if (!nz(nm).equals("")) {
            return k + " - " + nm;
        }
        return k;
    }

    private ObjectNode baseObs(String ihsPasien, String nmPasien, String ihsDokter, String idEncounter,
            String effIso, String catCode, String catDisplay, String codeSys, String codeVal, String codeDisp) {
        ObjectNode obs = mapper.createObjectNode();
        obs.put("resourceType", "Observation");
        obs.put("status", "final");
        ObjectNode catCoding = obs.putArray("category").addObject().putArray("coding").addObject();
        catCoding.put("system", "http://terminology.hl7.org/CodeSystem/observation-category");
        catCoding.put("code", catCode);
        catCoding.put("display", catDisplay);

        ObjectNode coding = obs.putObject("code").putArray("coding").addObject();
        coding.put("system", codeSys);
        coding.put("code", codeVal);
        coding.put("display", codeDisp);

        ObjectNode subj = obs.putObject("subject");
        subj.put("reference", "Patient/" + ihsPasien);
        subj.put("display", nmPasien);

        obs.putArray("performer").addObject().put("reference", "Practitioner/" + ihsDokter);
        obs.putObject("encounter").put("reference", "Encounter/" + idEncounter);
        obs.put("effectiveDateTime", effIso);
        obs.put("issued", effIso);
        return obs;
    }

    private void addFocusIbu(ObjectNode obs, String ihsIbu, String nmIbu) {
        if (nz(ihsIbu).equals("")) return;
        ObjectNode f = obs.putArray("focus").addObject();
        f.put("reference", "Patient/" + ihsIbu);
        if (!nz(nmIbu).equals("")) f.put("display", nmIbu);
    }

    private void addValueCoding(ObjectNode obs, String sys, String code, String display) {
        ObjectNode c = obs.putObject("valueCodeableConcept").putArray("coding").addObject();
        c.put("system", sys);
        c.put("code", code);
        c.put("display", display);
    }

    private void addYesNoCoding(ObjectNode obs, boolean yes) {
        addValueCoding(obs, "http://snomed.info/sct", yes ? "373066001" : "373067005", yes ? "Yes" : "No");
    }

    private ObjectNode buatComponentInterval(String sys, String code, String display, double val, String ucumCode) {
        ObjectNode comp = mapper.createObjectNode();
        ObjectNode c = comp.putObject("code").putArray("coding").addObject();
        c.put("system", sys);
        c.put("code", code);
        c.put("display", display);
        ObjectNode vq = comp.putObject("valueQuantity");
        vq.put("value", val);
        vq.put("unit", ucumUnitLabel(ucumCode));
        vq.put("system", "http://unitsofmeasure.org");
        vq.put("code", ucumCode);
        return comp;
    }

    private ObjectNode buatComponentBoolean(String sys, String code, String display, String text, boolean val) {
        ObjectNode comp = mapper.createObjectNode();
        ObjectNode codeObj = comp.putObject("code");
        ObjectNode c = codeObj.putArray("coding").addObject();
        c.put("system", sys);
        c.put("code", code);
        c.put("display", display);
        codeObj.put("text", text);
        comp.put("valueBoolean", val);
        return comp;
    }

    private ObjectNode createSection(String title, String sys, String code, String display) {
        ObjectNode sec = mapper.createObjectNode();
        sec.put("title", title);
        ObjectNode c = sec.putObject("code").putArray("coding").addObject();
        c.put("system", sys);
        c.put("code", code);
        c.put("display", display);
        return sec;
    }

    private void addEntry(ArrayNode entries, String display, String ref) {
        ObjectNode e = entries.addObject();
        e.put("display", display);
        e.put("reference", ref);
    }

    private void addObsEntry(ArrayNode entries, String display, String obsId) {
        if (nz(obsId).equals("")) return;
        addEntry(entries, display, "Observation/" + obsId);
    }

    private void addLocType(ArrayNode locTypes, String code, String display) {
        ObjectNode c = locTypes.addObject().putArray("coding").addObject();
        c.put("system", "http://terminology.kemkes.go.id/CodeSystem/location-type");
        c.put("code", code);
        c.put("display", display);
    }

    private void addAdminCode(ArrayNode items, String url, String valueCode) {
        if (nz(valueCode).equals("")) return;
        ObjectNode item = items.addObject();
        item.put("url", url);
        item.put("valueCode", valueCode.trim());
    }

    private static class AgeValue {
        long value;
        String unit;
        String ucumCode;
    }

    private AgeValue hitungUsiaSaatMeninggal(String tglLahir, String tglMeninggal) {
        AgeValue av = new AgeValue();
        try {
            LocalDate lhr = LocalDate.parse(tglLahir.substring(0, 10));
            LocalDate mng = LocalDate.parse(tglMeninggal.substring(0, 10));
            long years = ChronoUnit.YEARS.between(lhr, mng);
            if (years >= 1) {
                av.value = years;
                av.unit = "year";
                av.ucumCode = "a";
                return av;
            }
            long months = ChronoUnit.MONTHS.between(lhr, mng);
            if (months >= 1) {
                av.value = months;
                av.unit = "month";
                av.ucumCode = "mo";
                return av;
            }
            long days = Math.max(0, ChronoUnit.DAYS.between(lhr, mng));
            av.value = days;
            av.unit = "day";
            av.ucumCode = "d";
            return av;
        } catch (Exception e) {
            av.value = 0;
            av.unit = "year";
            av.ucumCode = "a";
            return av;
        }
    }

    private int hitungTahun(String tglLahir, String tglRef) {
        try {
            return Math.max(0, Period.between(LocalDate.parse(tglLahir.substring(0, 10)),
                    LocalDate.parse(tglRef.substring(0, 10))).getYears());
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean isUmurNeonatus(String tglLahir, String tglMeninggal) {
        try {
            LocalDate lhr = LocalDate.parse(tglLahir.substring(0, 10));
            LocalDate mng = LocalDate.parse(tglMeninggal.substring(0, 10));
            return ChronoUnit.DAYS.between(lhr, mng) <= 28;
        } catch (Exception e) {
            return false;
        }
    }

    private double parseAngka(String raw) {
        try {
            String clean = raw.replaceAll("[^0-9.]", "");
            return clean.isEmpty() ? 0 : Double.parseDouble(clean);
        } catch (Exception e) {
            return 0;
        }
    }

    private String ucumUnitLabel(String code) {
        switch (nz(code)) {
            case "min": return "minute";
            case "h": return "hour";
            case "d": return "day";
            case "wk": return "week";
            case "mo": return "month";
            case "a": return "year";
            default: return "day";
        }
    }

    private String normalisasiJam(String jam) {
        String j = nz(jam);
        if (j.matches("\\d{2}:\\d{2}")) return j + ":00";
        if (j.matches("\\d{2}:\\d{2}:\\d{2}")) return j;
        return "00:00:00";
    }

    private String toIsoWib(String tgl, String jam) {
        String t = nz(tgl);
        if (t.length() >= 10) t = t.substring(0, 10);
        else t = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        return t + "T" + normalisasiJam(jam) + "+07:00";
    }

    private String toIsoFromDateTime(String dt, String fallback) {
        String s = nz(dt);
        if (s.length() >= 19) {
            return s.substring(0, 10) + "T" + s.substring(11, 19) + "+07:00";
        }
        if (s.length() >= 10) {
            return s.substring(0, 10) + "T00:00:00+07:00";
        }
        return fallback;
    }

    private String ambilNamaRS() {
        String nm = Sequel.cariIsi("select nama_instansi from setting limit 1");
        return nz(nm).equals("") ? "Rumah Sakit" : nm;
    }

    private String ambilAlamatRS() {
        String al = Sequel.cariIsi("select alamat_instansi from setting limit 1");
        return nz(al).equals("") ? "-" : al;
    }

    private String ambilKotaRS() {
        return nz(Sequel.cariIsi("select kabupaten from setting limit 1"));
    }

    private String formatHttpError(Exception e) {
        if (e instanceof HttpStatusCodeException) {
            HttpStatusCodeException he = (HttpStatusCodeException) e;
            return he.getStatusCode() + " - " + he.getResponseBodyAsString();
        }
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }

    private String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private String nz(String s, String def) {
        String v = nz(s);
        return v.equals("") ? def : v;
    }
}
