package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.LogSatuSehat;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Helper class untuk membuat, menghubungkan, dan mengelola resource FHIR EpisodeOfCare
 * secara berkesinambungan (continuous longitudinal care / Kunjungan 1, 2, dst.)
 * RSIA ESTO EBHU
 */
public class SatuSehatEpisodeOfCareHelper {
    private sekuel Sequel = new sekuel();
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();

    /**
     * Memeriksa durasi aktifitas episode apakah masih berada dalam rentang wajar.
     * ANC: maks 300 hari (~42-43 minggu kehamilan)
     * NEO / Neonate: maks 28 hari (masa neonatal bayi baru lahir)
     * PNC: maks 42 hari (masa nifas / puerperium)
     * TB-SO: maks 210 hari (~7 bulan pengobatan standar)
     * TB-RO: maks 730 hari (~2 tahun pengobatan)
     * Default / Kronis (Diabetes, Kanker, dll): maks 365 hari
     */
    public boolean isStillActiveDuration(String tipe, String tglMulai, String tglRegistrasi) {
        if (tglMulai == null || tglMulai.trim().isEmpty()) {
            return false;
        }
        if (tglRegistrasi == null || tglRegistrasi.trim().isEmpty()) {
            tglRegistrasi = LocalDate.now().toString();
        }
        try {
            LocalDate start = LocalDate.parse(tglMulai.substring(0, 10));
            LocalDate reg = LocalDate.parse(tglRegistrasi.substring(0, 10));
            long diff = ChronoUnit.DAYS.between(start, reg);

            if (diff < 0) {
                // Kunjungan backfill dalam episode yang sama
                return Math.abs(diff) <= 300;
            }

            long maxDays = 365;
            if (tipe.equalsIgnoreCase("ANC")) {
                maxDays = 300;
            } else if (tipe.equalsIgnoreCase("NEO") || tipe.equalsIgnoreCase("Neonate")) {
                maxDays = 28;
            } else if (tipe.equalsIgnoreCase("PNC")) {
                maxDays = 42;
            } else if (tipe.equalsIgnoreCase("TB-SO")) {
                maxDays = 210;
            } else if (tipe.equalsIgnoreCase("TB-RO")) {
                maxDays = 730;
            }

            return diff <= maxDays;
        } catch (Exception e) {
            System.out.println("Error isStillActiveDuration: " + e);
            return false;
        }
    }

    private static String sqlDiagPersalinan(String col, boolean includeNifas) {
        String intrapartum =
            col + " like 'O80%' or " + col + " like 'O81%' or " + col + " like 'O82%' or " +
            col + " like 'O83%' or " + col + " like 'O84%' or " + col + " like 'Z37%' or " +
            col + " like 'O70%' or " + col + " like 'O71%' or " + col + " like 'O72%' or " +
            col + " like 'O73%' or " + col + " = 'O75.7'";
        if (!includeNifas) {
            return "(" + intrapartum + ")";
        }
        String nifas =
            col + " like 'Z39%' or " + col + " like 'O85%' or " + col + " like 'O86%' or " +
            col + " like 'O87%' or " + col + " like 'O88%' or " + col + " like 'O89%' or " +
            col + " like 'O90%' or " + col + " like 'O91%' or " + col + " like 'O92%'";
        return "(" + intrapartum + " or " + nifas + ")";
    }

    private static String sqlProsedurPersalinan(String col) {
        return "(" + col + " like '72%' or " + col + " like '73%' or " + col + " like '74%' or " +
               col + " = '75.4' or " + col + " = '75.69')";
    }

    /**
     * Memeriksa apakah ibu sudah melahirkan sebelum tanggal kunjungan ini.
     * Jika sudah melahirkan, maka episode kehamilan lama dianggap telah selesai.
     */
    public boolean isSudahMelahirkan(String noRkmMedis, String tglMulai, String tglRegistrasi) {
        try {
            // Cek apakah ada diagnosa persalinan atau nifas sebelum kunjungan ini
            String cekDiagnosa = Sequel.cariIsi(
                "select count(1) from diagnosa_pasien dp " +
                "inner join reg_periksa rp on dp.no_rawat=rp.no_rawat " +
                "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                "and rp.tgl_registrasi >= '" + tglMulai + "' and rp.tgl_registrasi < '" + tglRegistrasi + "' " +
                "and " + sqlDiagPersalinan("dp.kd_penyakit", true)
            );
            if (cekDiagnosa != null && !cekDiagnosa.equals("0") && !cekDiagnosa.equals("")) {
                return true;
            }

            // Cek prosedur ICD-9-CM persalinan (72-74, 75.4, 75.69)
            try {
                String cekProsedur = Sequel.cariIsi(
                    "select count(1) from prosedur_pasien pp " +
                    "inner join reg_periksa rp on pp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                    "and rp.tgl_registrasi >= '" + tglMulai + "' and rp.tgl_registrasi < '" + tglRegistrasi + "' " +
                    "and " + sqlProsedurPersalinan("pp.kode")
                );
                if (cekProsedur != null && !cekProsedur.equals("0") && !cekProsedur.equals("")) {
                    return true;
                }
            } catch (Exception ignored) {}

            // Cek apakah ada catatan persalinan
            String cekPersalinan = Sequel.cariIsi(
                "select count(1) from catatan_persalinan cp " +
                "inner join reg_periksa rp on cp.no_rawat=rp.no_rawat " +
                "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                "and rp.tgl_registrasi >= '" + tglMulai + "' and rp.tgl_registrasi < '" + tglRegistrasi + "'"
            );
            if (cekPersalinan != null && !cekPersalinan.equals("0") && !cekPersalinan.equals("")) {
                return true;
            }

            // Cek apakah ada rawat gabung ibu dan bayi
            try {
                String cekGabung = Sequel.cariIsi(
                    "select count(1) from ranap_gabung rg " +
                    "inner join reg_periksa rp on rg.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                    "and rp.tgl_registrasi >= '" + tglMulai + "' and rp.tgl_registrasi < '" + tglRegistrasi + "'"
                );
                if (cekGabung != null && !cekGabung.equals("0") && !cekGabung.equals("")) {
                    return true;
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            System.out.println("Error isSudahMelahirkan: " + e);
        }
        return false;
    }

    /**
     * Mencari apakah pada kunjungan ini (noRawat) pasien menjalani persalinan.
     */
    public boolean isMelahirkanPadaKunjunganIni(String noRawat) {
        try {
            String cekDiagnosa = Sequel.cariIsi(
                "select count(1) from diagnosa_pasien " +
                "where no_rawat='" + noRawat + "' " +
                "and " + sqlDiagPersalinan("kd_penyakit", false)
            );
            if (cekDiagnosa != null && !cekDiagnosa.equals("0") && !cekDiagnosa.equals("")) {
                return true;
            }
            try {
                String cekProsedur = Sequel.cariIsi(
                    "select count(1) from prosedur_pasien " +
                    "where no_rawat='" + noRawat + "' " +
                    "and " + sqlProsedurPersalinan("kode")
                );
                if (cekProsedur != null && !cekProsedur.equals("0") && !cekProsedur.equals("")) {
                    return true;
                }
            } catch (Exception ignored) {}
            String cekPersalinan = Sequel.cariIsi("select count(1) from catatan_persalinan where no_rawat='" + noRawat + "'");
            if (cekPersalinan != null && !cekPersalinan.equals("0") && !cekPersalinan.equals("")) {
                return true;
            }
            try {
                String cekGabung = Sequel.cariIsi("select count(1) from ranap_gabung where no_rawat='" + noRawat + "'");
                if (cekGabung != null && !cekGabung.equals("0") && !cekGabung.equals("")) {
                    return true;
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            System.out.println("Error isMelahirkanPadaKunjunganIni: " + e);
        }
        return false;
    }

    /**
     * Memeriksa apakah suatu EpisodeOfCare sudah pernah ditutup (PATCH_CLOSE / FINISH) di SATUSEHAT
     * berdasarkan riwayat pencatatan log_satusehat lokal.
     */
    public boolean isEpisodeAlreadyClosed(String episodeId, String noRawat) {
        if ((episodeId == null || episodeId.trim().isEmpty()) && (noRawat == null || noRawat.trim().isEmpty())) {
            return false;
        }
        try {
            String whereEp = (episodeId != null && !episodeId.trim().isEmpty()) ? "response_id='" + episodeId + "'" : "1=0";
            String whereNr = (noRawat != null && !noRawat.trim().isEmpty()) ? "no_rawat='" + noRawat + "'" : "1=0";
            String count = Sequel.cariIsi(
                "select count(1) from log_satusehat " +
                "where jenis_resource='EpisodeOfCare' and (aksi='PATCH_CLOSE' or aksi='FINISH' or aksi like 'PATCH%') and status='SUKSES' " +
                "and (" + whereEp + " or " + whereNr + ")"
            );
            if (count != null && !count.equals("0") && !count.equals("")) {
                return true;
            }
        } catch (Exception e) {
            System.out.println("Error isEpisodeAlreadyClosed: " + e);
        }
        return false;
    }

    /**
     * Memeriksa apakah ibu telah melahirkan sampai dengan kunjungan ini (pada kunjungan ini atau sebelumnya).
     */
    public boolean isSudahMelahirkanSampaiKunjunganIni(String noRawat, String noRkmMedis, String tglMulai, String tglRegistrasi) {
        try {
            if (noRawat != null && isMelahirkanPadaKunjunganIni(noRawat)) {
                return true;
            }
            if (noRkmMedis != null && !noRkmMedis.isEmpty()) {
                if (tglMulai == null || tglMulai.isEmpty()) {
                    tglMulai = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
                    if (tglMulai == null) tglMulai = LocalDate.now().toString();
                }
                String tglMulaiSub = tglMulai.length() >= 10 ? tglMulai.substring(0, 10) : tglMulai;

                // 1. Cek diagnosa persalinan atau nifas pada atau setelah tglMulai
                String cekDiag = Sequel.cariIsi(
                    "select count(1) from diagnosa_pasien dp " +
                    "inner join reg_periksa rp on dp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                    "and " + sqlDiagPersalinan("dp.kd_penyakit", true)
                );
                if (cekDiag != null && !cekDiag.equals("0") && !cekDiag.equals("")) {
                    return true;
                }

                // 1b. Cek prosedur ICD-9-CM persalinan pada atau setelah tglMulai
                try {
                    String cekProc = Sequel.cariIsi(
                        "select count(1) from prosedur_pasien pp " +
                        "inner join reg_periksa rp on pp.no_rawat=rp.no_rawat " +
                        "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                        "and " + sqlProsedurPersalinan("pp.kode")
                    );
                    if (cekProc != null && !cekProc.equals("0") && !cekProc.equals("")) {
                        return true;
                    }
                } catch (Exception ignored) {}

                // 2. Cek catatan_persalinan
                try {
                    String cekPersalinan = Sequel.cariIsi(
                        "select count(1) from catatan_persalinan cp " +
                        "inner join reg_periksa rp on cp.no_rawat=rp.no_rawat " +
                        "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "'"
                    );
                    if (cekPersalinan != null && !cekPersalinan.equals("0") && !cekPersalinan.equals("")) {
                        return true;
                    }
                } catch (Exception ignored) {}

                // 2b. Cek ranap_gabung (rawat gabung ibu dan bayi)
                try {
                    String cekGabung = Sequel.cariIsi(
                        "select count(1) from ranap_gabung rg " +
                        "inner join reg_periksa rp on rg.no_rawat=rp.no_rawat " +
                        "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "'"
                    );
                    if (cekGabung != null && !cekGabung.equals("0") && !cekGabung.equals("")) {
                        return true;
                    }
                } catch (Exception ignored) {}

                // 3. Cek apakah ada data kelahiran bayi baru lahir terkait nomor RM ibu ini
                try {
                    String cekPbb = Sequel.cariIsi(
                        "select count(1) from penilaian_bayi_baru_lahir pbb " +
                        "inner join reg_periksa rp on pbb.no_rawat=rp.no_rawat " +
                        "where pbb.no_rkm_medis_ibu='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "'"
                    );
                    if (cekPbb != null && !cekPbb.equals("0") && !cekPbb.equals("")) {
                        return true;
                    }
                } catch (Exception ignored) {}

                try {
                    String cekBim = Sequel.cariIsi(
                        "select count(1) from bayi_ibu_mapping bim " +
                        "inner join reg_periksa rp on bim.no_rkm_medis_bayi=rp.no_rkm_medis " +
                        "where bim.no_rkm_medis_ibu='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "'"
                    );
                    if (cekBim != null && !cekBim.equals("0") && !cekBim.equals("")) {
                        return true;
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            System.out.println("Error isSudahMelahirkanSampaiKunjunganIni: " + e);
        }
        return false;
    }

    /**
     * Memeriksa apakah terjadi terminasi kehamilan / abortus (O00 - O08) pada masa episode.
     */
    public boolean isTerminasiKehamilan(String noRawat, String noRkmMedis, String tglMulai) {
        try {
            if (noRawat != null && !noRawat.isEmpty()) {
                String cekThis = Sequel.cariIsi(
                    "select count(1) from diagnosa_pasien where no_rawat='" + noRawat + "' " +
                    "and (kd_penyakit like 'O00%' or kd_penyakit like 'O01%' or kd_penyakit like 'O02%' " +
                    "or kd_penyakit like 'O03%' or kd_penyakit like 'O04%' or kd_penyakit like 'O05%' " +
                    "or kd_penyakit like 'O06%' or kd_penyakit like 'O07%' or kd_penyakit like 'O08%')"
                );
                if (cekThis != null && !cekThis.equals("0") && !cekThis.equals("")) {
                    return true;
                }
            }
            if (noRkmMedis != null && !noRkmMedis.isEmpty() && tglMulai != null && !tglMulai.isEmpty()) {
                String tglMulaiSub = tglMulai.length() >= 10 ? tglMulai.substring(0, 10) : tglMulai;
                String cekPast = Sequel.cariIsi(
                    "select count(1) from diagnosa_pasien dp " +
                    "inner join reg_periksa rp on dp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                    "and (dp.kd_penyakit like 'O00%' or dp.kd_penyakit like 'O01%' or dp.kd_penyakit like 'O02%' " +
                    "or dp.kd_penyakit like 'O03%' or dp.kd_penyakit like 'O04%' or dp.kd_penyakit like 'O05%' " +
                    "or dp.kd_penyakit like 'O06%' or dp.kd_penyakit like 'O07%' or dp.kd_penyakit like 'O08%')"
                );
                if (cekPast != null && !cekPast.equals("0") && !cekPast.equals("")) {
                    return true;
                }
            }
        } catch (Exception e) {
            System.out.println("Error isTerminasiKehamilan: " + e);
        }
        return false;
    }

    private static String sqlDiagNifas(String col) {
        return "(" + col + " like 'Z39%' or " + col + " like 'O85%' or " + col + " like 'O86%' or " +
               col + " like 'O87%' or " + col + " like 'O88%' or " + col + " like 'O89%' or " +
               col + " like 'O90%' or " + col + " like 'O91%' or " + col + " like 'O92%')";
    }

    /**
     * Mengambil status pulang terakhir pasien rawat inap pada no_rawat (mengabaikan '-' dan 'Pindah Kamar').
     */
    public String getStatusPulangRanap(String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty()) {
            return "";
        }
        try {
            String stts = Sequel.cariIsi(
                "select stts_pulang from kamar_inap where no_rawat=? " +
                "and stts_pulang not in ('-','Pindah Kamar','') " +
                "order by tgl_keluar desc, jam_keluar desc limit 1",
                noRawat
            );
            return stts != null ? stts.trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isStatusPulangSembuh(String stts) {
        if (stts == null) return false;
        String s = stts.trim();
        return s.equalsIgnoreCase("Sembuh") || s.equalsIgnoreCase("Sehat") ||
               s.equalsIgnoreCase("Membaik") || s.equalsIgnoreCase("Atas Persetujuan Dokter");
    }

    public static boolean isStatusPulangBatal(String stts) {
        if (stts == null) return false;
        String s = stts.trim();
        return s.equalsIgnoreCase("Batal") || s.equalsIgnoreCase("Pulang Paksa") ||
               s.equalsIgnoreCase("APS") || s.equalsIgnoreCase("Atas Permintaan Sendiri");
    }

    public static boolean isStatusPulangMeninggal(String stts) {
        if (stts == null) return false;
        String s = stts.trim();
        return s.equalsIgnoreCase("Meninggal") || s.equals("+");
    }

    /**
     * Memeriksa apakah pasien meninggal pada kunjungan ini atau dalam periode episode (reg_periksa, kamar_inap, pasien_mati).
     */
    public boolean isPasienMeninggal(String noRawat, String noRkmMedis, String tglMulai) {
        try {
            if (noRawat != null && !noRawat.trim().isEmpty()) {
                String sttsReg = Sequel.cariIsi("select stts from reg_periksa where no_rawat=?", noRawat);
                if (isStatusPulangMeninggal(sttsReg)) {
                    return true;
                }
                if (isStatusPulangMeninggal(getStatusPulangRanap(noRawat))) {
                    return true;
                }
                if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
                    noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
                }
            }
            if (noRkmMedis != null && !noRkmMedis.trim().isEmpty()) {
                String tglMulaiSub = (tglMulai != null && tglMulai.length() >= 10) ? tglMulai.substring(0, 10) : "";
                String sqlMati = "select count(1) from pasien_mati where no_rkm_medis='" + noRkmMedis + "'" +
                    (!tglMulaiSub.isEmpty() ? " and tanggal >= '" + tglMulaiSub + "'" : "");
                String cekMati = Sequel.cariIsi(sqlMati);
                if (cekMati != null && !cekMati.equals("0") && !cekMati.equals("")) {
                    return true;
                }
                if (!tglMulaiSub.isEmpty()) {
                    String cekKiMati = Sequel.cariIsi(
                        "select count(1) from kamar_inap ki " +
                        "inner join reg_periksa rp on ki.no_rawat=rp.no_rawat " +
                        "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                        "and ki.stts_pulang in ('Meninggal','+')"
                    );
                    if (cekKiMati != null && !cekKiMati.equals("0") && !cekKiMati.equals("")) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Error isPasienMeninggal: " + e);
        }
        return false;
    }

    /**
     * Memeriksa apakah kunjungan PNC rawat inap (bukan hari persalinan) telah pulang sembuh/sehat/membaik.
     */
    public boolean isPncSelesaiSembuh(String noRawat, String noRkmMedis, String tglMulai) {
        try {
            if (noRawat != null && !noRawat.trim().isEmpty()) {
                String sttsPulang = getStatusPulangRanap(noRawat);
                if (isStatusPulangSembuh(sttsPulang) && !isMelahirkanPadaKunjunganIni(noRawat)) {
                    return true;
                }
            }
            if (noRkmMedis != null && !noRkmMedis.trim().isEmpty() && tglMulai != null && tglMulai.length() >= 10) {
                String tglMulaiSub = tglMulai.substring(0, 10);
                String nrSembuh = Sequel.cariIsi(
                    "select ki.no_rawat from kamar_inap ki " +
                    "inner join reg_periksa rp on ki.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                    "and ki.stts_pulang in ('Sembuh','Sehat','Membaik','Atas Persetujuan Dokter') " +
                    "order by ki.tgl_keluar desc, ki.jam_keluar desc limit 1"
                );
                if (nrSembuh != null && !nrSembuh.trim().isEmpty() && !isMelahirkanPadaKunjunganIni(nrSembuh)) {
                    return true;
                }
            }
        } catch (Exception e) {
            System.out.println("Error isPncSelesaiSembuh: " + e);
        }
        return false;
    }

    /**
     * Menentukan status penutupan EpisodeOfCare ("finished" atau "cancelled") berdasarkan status registrasi/pulang.
     */
    public String getEpisodeCloseStatus(String noRawat, String noRkmMedis, String tglMulai, String sttsReg) {
        if (isPasienMeninggal(noRawat, noRkmMedis, tglMulai)) {
            return "finished";
        }
        if (isStatusPulangBatal(sttsReg) || isStatusPulangBatal(getStatusPulangRanap(noRawat))) {
            return "cancelled";
        }
        return "finished";
    }

    /**
     * Mengambil timestamp akhir (ISO 8601 +07:00) untuk period.end saat menutup EpisodeOfCare.
     */
    public String getPeriodEndIso(String noRawat, String noRkmMedis, String tglMulai) {
        try {
            if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
                if (noRawat != null && !noRawat.trim().isEmpty()) {
                    noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
                }
            }
            if (noRkmMedis != null && !noRkmMedis.trim().isEmpty()) {
                String tglMati = Sequel.cariIsi("select concat(tanggal,'T',ifnull(jam,'00:00:00'),'+07:00') from pasien_mati where no_rkm_medis=? order by tanggal desc limit 1", noRkmMedis);
                if (tglMati != null && tglMati.length() >= 19 && !tglMati.startsWith("0000")) {
                    return tglMati;
                }
            }
            if (noRawat != null && !noRawat.trim().isEmpty()) {
                String tglKeluar = Sequel.cariIsi(
                    "select concat(tgl_keluar,'T',ifnull(jam_keluar,'00:00:00'),'+07:00') from kamar_inap " +
                    "where no_rawat=? and tgl_keluar<>'0000-00-00' and stts_pulang<>'-' " +
                    "order by tgl_keluar desc, jam_keluar desc limit 1",
                    noRawat
                );
                if (tglKeluar != null && tglKeluar.length() >= 19 && !tglKeluar.startsWith("0000")) {
                    return tglKeluar;
                }
                String tglReg = Sequel.cariIsi(
                    "select concat(tgl_registrasi,'T',ifnull(jam_reg,'00:00:00'),'+07:00') from reg_periksa where no_rawat=?",
                    noRawat
                );
                if (tglReg != null && tglReg.length() >= 19 && !tglReg.startsWith("0000")) {
                    return tglReg;
                }
            }
        } catch (Exception ignored) {}
        return java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")) + "+07:00";
    }

    /**
     * Mendeteksi apakah kunjungan obstetri/kebidanan ini merupakan kunjungan masa nifas (PNC).
     */
    public boolean isKunjunganPNC(String noRawat, String noRkmMedis, String tglRegistrasi, String nmPoli) {
        try {
            if (noRawat != null && !noRawat.trim().isEmpty()) {
                String cekPncEp = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and tipe='PNC' limit 1", noRawat);
                if (cekPncEp != null && !cekPncEp.trim().isEmpty()) {
                    return true;
                }
                if (isMelahirkanPadaKunjunganIni(noRawat)) {
                    return false;
                }
                if (nmPoli != null && (nmPoli.toLowerCase().contains("nifas") || nmPoli.toLowerCase().contains("pnc"))) {
                    return true;
                }
                String cekDiagNifas = Sequel.cariIsi("select count(1) from diagnosa_pasien where no_rawat='" + noRawat + "' and " + sqlDiagNifas("kd_penyakit"));
                if (cekDiagNifas != null && !cekDiagNifas.equals("0") && !cekDiagNifas.equals("")) {
                    return true;
                }
                if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
                    noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
                }
            }
            if (noRkmMedis != null && !noRkmMedis.trim().isEmpty()) {
                String tglSub = (tglRegistrasi != null && tglRegistrasi.length() >= 10) ? tglRegistrasi.substring(0, 10) : LocalDate.now().toString();
                if (findActiveEpisodeOfCareDetailLocal(noRkmMedis, "PNC", tglSub) != null) {
                    return true;
                }
                String batas42 = LocalDate.parse(tglSub).minusDays(42).toString();
                if (isSudahMelahirkan(noRkmMedis, batas42, tglSub)) {
                    String cekHamilBaru = Sequel.cariIsi(
                        "select count(1) from diagnosa_pasien where no_rawat='" + noRawat + "' " +
                        "and (kd_penyakit like 'Z34%' or kd_penyakit like 'Z35%' or kd_penyakit like 'O09%' " +
                        "or kd_penyakit like 'O1%' or kd_penyakit like 'O2%' or kd_penyakit like 'O3%' or kd_penyakit like 'O4%')"
                    );
                    if (cekHamilBaru == null || cekHamilBaru.equals("0") || cekHamilBaru.equals("")) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Error isKunjunganPNC: " + e);
        }
        return false;
    }

    /**
     * Memeriksa kesiapan dan status klinis episode perawatan secara spesifik:
     * Apakah perawatannya sudah selesai (Siap Ditutup), masih aktif berjalan, atau sudah ditutup sebelumnya.
     * Versi overload dengan dukungan precomputed value, Set pre-fetched log, dan cache untuk performa maksimal.
     */
    public String cekKesiapanTutupEpisode(
            String noRawat, String kodeEpisode, String noRkmMedis, String tglRegistrasi, 
            String idEpisodeOfCare, String tglMulai, int precomputedUrutan,
            java.util.Set<String> closedEpisodes, java.util.Set<String> closedNoRawat,
            java.util.Map<String, Boolean> deliveryCache) {
        
        boolean isClosed = false;
        if (closedEpisodes != null || closedNoRawat != null) {
            if (idEpisodeOfCare != null && !idEpisodeOfCare.trim().isEmpty() && closedEpisodes != null && closedEpisodes.contains(idEpisodeOfCare.trim())) {
                isClosed = true;
            } else if (noRawat != null && !noRawat.trim().isEmpty() && closedNoRawat != null && closedNoRawat.contains(noRawat.trim())) {
                isClosed = true;
            }
        } else {
            isClosed = isEpisodeAlreadyClosed(idEpisodeOfCare, noRawat);
        }

        if (isClosed) {
            return "SUDAH DITUTUP (Finished)";
        }

        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) {
            kodeEpisode = "ANC";
        }

        if (tglMulai == null || tglMulai.trim().isEmpty()) {
            tglMulai = tglRegistrasi;
        }

        if (isPasienMeninggal(noRawat, noRkmMedis, tglMulai)) {
            return "SIAP TUTUP: Pasien Meninggal";
        }
        String sttsPulang = getStatusPulangRanap(noRawat);
        String sttsReg = Sequel.cariIsi("select stts from reg_periksa where no_rawat=?", noRawat);
        if (isStatusPulangBatal(sttsPulang) || isStatusPulangBatal(sttsReg)) {
            return "SIAP TUTUP: Batal / Pulang Paksa";
        }

        if (kodeEpisode.equalsIgnoreCase("ANC")) {
            if (isMelahirkanPadaKunjunganIni(noRawat)) {
                return "SIAP TUTUP: Melahirkan Kunjungan Ini";
            }
            
            boolean sudahLahir = false;
            if (deliveryCache != null && noRkmMedis != null && deliveryCache.containsKey(noRkmMedis)) {
                sudahLahir = deliveryCache.get(noRkmMedis);
            } else {
                sudahLahir = isSudahMelahirkanSampaiKunjunganIni(noRawat, noRkmMedis, tglMulai, tglRegistrasi);
                if (deliveryCache != null && noRkmMedis != null) {
                    deliveryCache.put(noRkmMedis, sudahLahir);
                }
            }

            if (sudahLahir) {
                return "SIAP TUTUP: Sudah Melahirkan";
            }
            if (isTerminasiKehamilan(noRawat, noRkmMedis, tglMulai)) {
                return "SIAP TUTUP: Terminasi / Abortus";
            }
            if (!isStillActiveDuration("ANC", tglMulai, tglRegistrasi)) {
                return "SIAP TUTUP: Usia Hamil Lewat Waktu (>42 Mgg)";
            }
            int ke = (precomputedUrutan > 0) ? precomputedUrutan : hitungUrutanKunjunganAngka(noRawat, "ANC", noRkmMedis, tglMulai);
            return "MASIH AKTIF: Kontrol Hamil (K" + ke + ")";
        } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
            if (isPncSelesaiSembuh(noRawat, noRkmMedis, tglMulai)) {
                return "SIAP TUTUP: Sembuh" + (!sttsPulang.isEmpty() ? " (" + sttsPulang + ")" : "");
            }
            int kePnc = (precomputedUrutan > 0) ? precomputedUrutan : hitungUrutanKunjunganAngka(noRawat, "PNC", noRkmMedis, tglMulai);
            if (kePnc >= 4) {
                return "SIAP TUTUP: Kunjungan Nifas Tuntas (KF4)";
            }
            if (!isStillActiveDuration("PNC", tglMulai, tglRegistrasi)) {
                return "SIAP TUTUP: Masa Nifas Selesai (>42 Hari)";
            }
            return "MASIH AKTIF: Masa Nifas (KF" + kePnc + ")";
        } else if (kodeEpisode.equalsIgnoreCase("NEO") || kodeEpisode.equalsIgnoreCase("Neonate")) {
            int keNeo = (precomputedUrutan > 0) ? precomputedUrutan : hitungUrutanKunjunganAngka(noRawat, "NEO", noRkmMedis, tglMulai);
            if (keNeo >= 3) {
                return "SIAP TUTUP: Kunjungan Neonatal Tuntas (KN3)";
            }
            if (!isStillActiveDuration("NEO", tglMulai, tglRegistrasi)) {
                return "SIAP TUTUP: Usia >28 Hari (Neonatal Selesai)";
            }
            return "MASIH AKTIF: Masa Neonatal (KN" + keNeo + ")";
        } else {
            if (sttsPulang != null && !sttsPulang.trim().isEmpty() && !"-".equals(sttsPulang)) {
                return "SIAP TUTUP: Pulang (" + sttsPulang + ")";
            }
            return "MASIH AKTIF: Perawatan Berjalan";
        }
    }

    /**
     * Memeriksa kesiapan dan status klinis episode perawatan secara spesifik:
     * Apakah perawatannya sudah selesai (Siap Ditutup), masih aktif berjalan, atau sudah ditutup sebelumnya.
     * Return: String keterangan status kesiapan (contoh: "SIAP TUTUP: Sudah Melahirkan", "MASIH AKTIF: Kontrol ANC (K2)", dll.)
     */
    public String cekKesiapanTutupEpisode(String noRawat, String kodeEpisode, String noRkmMedis, String tglRegistrasi, String idEpisodeOfCare, String tglMulai) {
        return cekKesiapanTutupEpisode(noRawat, kodeEpisode, noRkmMedis, tglRegistrasi, idEpisodeOfCare, tglMulai, 0, null, null, null);
    }

    /**
     * Mencari episode aktif pasien di database lokal (satu_sehat_episodeofcare).
     * Mengembalikan [id_episodeofcare, tgl_mulai] jika ditemukan, atau null jika tidak ada.
     */
    public String[] findActiveEpisodeOfCareDetailLocal(String noRkmMedis, String tipe, String tglRegistrasi) {
        if (noRkmMedis == null || noRkmMedis.trim().isEmpty() || tipe == null || tipe.trim().isEmpty()) {
            return null;
        }
        try {
            if (tglRegistrasi == null || tglRegistrasi.trim().isEmpty()) {
                tglRegistrasi = LocalDate.now().toString();
            }
            String tglRegStr = tglRegistrasi.length() >= 10 ? tglRegistrasi.substring(0, 10) : tglRegistrasi;

            String sql =
                "select se.id_episodeofcare, se.tanggal, rp.tgl_registrasi " +
                "from satu_sehat_episodeofcare se " +
                "inner join reg_periksa rp on se.no_rawat=rp.no_rawat " +
                "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                "and (se.tipe='" + tipe + "' or (se.tipe in ('NEO','Neonate') and '" + tipe + "' in ('NEO','Neonate'))) " +
                "order by se.tanggal desc, rp.tgl_registrasi desc limit 1";

            String existingId = "";
            String tglMulai = "";
            java.sql.Connection conn = koneksiDB.condb();
            java.sql.PreparedStatement ps = conn.prepareStatement(sql);
            java.sql.ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                existingId = rs.getString("id_episodeofcare");
                tglMulai = rs.getString("tanggal");
                if (tglMulai != null && tglMulai.length() >= 10) {
                    tglMulai = tglMulai.substring(0, 10);
                }
            }
            rs.close();
            ps.close();

            if (existingId == null || existingId.trim().isEmpty() || tglMulai == null || tglMulai.trim().isEmpty()) {
                return null;
            }
            if (isEpisodeAlreadyClosed(existingId, "")) {
                return null;
            }

            if (isStillActiveDuration(tipe, tglMulai, tglRegStr)) {
                if (tipe.equalsIgnoreCase("ANC") && isSudahMelahirkan(noRkmMedis, tglMulai, tglRegStr)) {
                    return null;
                }
                return new String[]{ existingId, tglMulai };
            }
        } catch (Exception e) {
            System.out.println("Error findActiveEpisodeOfCareDetailLocal: " + e);
        }
        return null;
    }

    /**
     * Mencari apakah pasien memiliki EpisodeOfCare aktif langsung di platform SATUSEHAT
     * via GET /EpisodeOfCare?patient={idPasien}&status=active
     */
    public String[] findActiveEpisodeOfCareSatuSehat(String idPasien, String tipe, String tglRegistrasi) {
        if (idPasien == null || idPasien.trim().isEmpty()) {
            return null;
        }
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);

            String url = link + "/EpisodeOfCare?patient=" + idPasien + "&status=active";
            String responseJson = api.getRest().exchange(url, HttpMethod.GET, requestEntity, String.class).getBody();
            if (responseJson == null || responseJson.isEmpty()) {
                return null;
            }

            JsonNode rootNode = mapper.readTree(responseJson);
            JsonNode entryNode = rootNode.path("entry");
            if (entryNode.isArray()) {
                for (JsonNode item : entryNode) {
                    JsonNode res = item.path("resource");
                    if (res.path("resourceType").asText().equals("EpisodeOfCare") && res.path("status").asText().equals("active")) {
                        boolean matchType = false;
                        JsonNode typeArr = res.path("type");
                        if (typeArr.isArray()) {
                            for (JsonNode t : typeArr) {
                                JsonNode codingArr = t.path("coding");
                                if (codingArr.isArray()) {
                                    for (JsonNode c : codingArr) {
                                        String code = c.path("code").asText();
                                        if (code.equalsIgnoreCase(tipe) ||
                                            (tipe.equalsIgnoreCase("NEO") && code.equalsIgnoreCase("Neonate")) ||
                                            (tipe.equalsIgnoreCase("Neonate") && code.equalsIgnoreCase("NEO"))) {
                                            matchType = true;
                                            break;
                                        }
                                    }
                                }
                                if (matchType) break;
                            }
                        }

                        if (matchType) {
                            String epId = res.path("id").asText();
                            String epStart = res.path("period").path("start").asText();
                            if (epStart != null && epStart.length() >= 10) {
                                String epStartDate = epStart.substring(0, 10);
                                if (isStillActiveDuration(tipe, epStartDate, tglRegistrasi)) {
                                    return new String[]{ epId, epStartDate };
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi cek EpisodeOfCare SatuSehat : " + e);
        }
        return null;
    }

    /**
     * Mencari atau membuat ID EpisodeOfCare ANC untuk pemeriksaan kehamilan.
     * Menggunakan konsep berkesinambungan (Kunjungan 1 membuat baru, Kunjungan 2+ melanjutkan).
     */
    public String getOrCreateEpisodeOfCareANC(String noRawat, String idPasienIbu, String namaIbu, String tglStartIso) {
        String existingId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat='" + noRawat + "' and tipe='ANC'"
        );
        if (existingId != null && !existingId.trim().equals("")) {
            return existingId;
        }

        String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat='" + noRawat + "'");
        String tglRegistrasi = tglStartIso.length() >= 10 ? tglStartIso.substring(0, 10) : tglStartIso;

        // 1. Cek episode aktif di database lokal (Melanjutkan)
        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "ANC", tglRegistrasi);
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "ANC", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode ANC: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        // 2. Cek episode aktif di platform SATUSEHAT (Melanjutkan dari SatuSehat)
        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasienIbu, "ANC", tglRegistrasi);
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "ANC", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode ANC dari SatuSehat: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        // 3. Jika belum pernah ada episode aktif, buat baru (Memulai Episode Baru)
        if (idPasienIbu == null || idPasienIbu.trim().isEmpty() || tglStartIso == null || tglStartIso.trim().isEmpty()) {
            return "";
        }
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String orgId = koneksiDB.IDSATUSEHAT();
            if (orgId == null || orgId.trim().isEmpty()) {
                return "";
            }
            String identifierVal = (noRkmMedis != null && !noRkmMedis.isEmpty()) ?
                ("EOC-" + noRkmMedis + "-ANC-" + tglRegistrasi.replace("-", "")) :
                (noRawat + "-ANC");

            String jsonPayload =
                "{" +
                    "\"resourceType\":\"EpisodeOfCare\"," +
                    "\"identifier\":[{" +
                        "\"system\":\"http://sys-ids.kemkes.go.id/episode-of-care/" + orgId + "\"," +
                        "\"value\":\"" + identifierVal + "\"" +
                    "}]," +
                    "\"status\":\"active\"," +
                    "\"statusHistory\":[{" +
                        "\"status\":\"active\"," +
                        "\"period\":{\"start\":\"" + tglStartIso + "\"}" +
                    "}]," +
                    "\"type\":[{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://terminology.kemkes.go.id/CodeSystem/episodeofcare-type\"," +
                            "\"code\":\"ANC\"," +
                            "\"display\":\"Antenatal Care\"" +
                        "}]" +
                    "}]," +
                    "\"patient\":{" +
                        "\"reference\":\"Patient/" + idPasienIbu + "\"," +
                        "\"display\":\"" + (namaIbu != null ? namaIbu.replace("\"", "\\\"") : "") + "\"" +
                    "}," +
                    "\"managingOrganization\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"period\":{\"start\":\"" + tglStartIso + "\"}" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseJson = api.getRest().exchange(link + "/EpisodeOfCare", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseJson);
            String episodeId = rootNode.path("id").asText();

            if (!episodeId.equals("")) {
                Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                    noRawat, "ANC", tglRegistrasi, episodeId
                });
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", jsonPayload, episodeId, "", "SUKSES", "");
                return episodeId;
            }
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            String respBody = e.getResponseBodyAsString();
            System.out.println("Notifikasi Error EpisodeOfCare ANC Helper : " + e + " | Body: " + respBody);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", respBody, "GAGAL", e.toString());
        } catch (Exception e) {
            System.out.println("Notifikasi Error EpisodeOfCare ANC Helper : " + e);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.toString(), "GAGAL", e.toString());
        }
        return "";
    }

    /**
     * Mencari atau membuat ID EpisodeOfCare Neonate untuk bayi baru lahir.
     * Menggunakan konsep berkesinambungan selama masa neonatal (0 - 28 hari).
     */
    public String getOrCreateEpisodeOfCareNeonate(String noRawat, String idPasienBayi, String namaBayi, String tglStartIso) {
        String existingId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat='" + noRawat + "' and (tipe='Neonate' or tipe='NEO')"
        );
        if (existingId != null && !existingId.trim().equals("")) {
            return existingId;
        }

        String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat='" + noRawat + "'");
        String tglRegistrasi = tglStartIso.length() >= 10 ? tglStartIso.substring(0, 10) : tglStartIso;

        // 1. Cek episode aktif di lokal (Melanjutkan)
        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "NEO", tglRegistrasi);
        if (activeLocal == null) {
            activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "Neonate", tglRegistrasi);
        }
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "NEO", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode Neonate: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        // 2. Cek episode aktif di SatuSehat
        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasienBayi, "NEO", tglRegistrasi);
        if (activeSS == null) {
            activeSS = findActiveEpisodeOfCareSatuSehat(idPasienBayi, "Neonate", tglRegistrasi);
        }
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "NEO", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode Neonate dari SatuSehat: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        // 3. Jika belum pernah ada, buat baru (Memulai Episode Baru)
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String orgId = koneksiDB.IDSATUSEHAT();
            String identifierVal = (noRkmMedis != null && !noRkmMedis.isEmpty()) ?
                ("EOC-" + noRkmMedis + "-NEO-" + tglRegistrasi.replace("-", "")) :
                (noRawat + "-NEO");

            String jsonPayload =
                "{" +
                    "\"resourceType\":\"EpisodeOfCare\"," +
                    "\"identifier\":[{" +
                        "\"system\":\"http://sys-ids.kemkes.go.id/episode-of-care/" + orgId + "\"," +
                        "\"value\":\"" + identifierVal + "\"" +
                    "}]," +
                    "\"status\":\"active\"," +
                    "\"statusHistory\":[{" +
                        "\"status\":\"active\"," +
                        "\"period\":{\"start\":\"" + tglStartIso + "\"}" +
                    "}]," +
                    "\"type\":[{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://terminology.kemkes.go.id/CodeSystem/episodeofcare-type\"," +
                            "\"code\":\"Neonate\"," +
                            "\"display\":\"Neonate\"" +
                        "}]" +
                    "}]," +
                    "\"patient\":{" +
                        "\"reference\":\"Patient/" + idPasienBayi + "\"," +
                        "\"display\":\"" + namaBayi.replace("\"", "\\\"") + "\"" +
                    "}," +
                    "\"managingOrganization\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"period\":{\"start\":\"" + tglStartIso + "\"}" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseJson = api.getRest().exchange(link + "/EpisodeOfCare", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseJson);
            String episodeId = rootNode.path("id").asText();

            if (!episodeId.equals("")) {
                Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                    noRawat, "NEO", tglRegistrasi, episodeId
                });
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", jsonPayload, episodeId, "", "SUKSES", "");
                return episodeId;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Error EpisodeOfCare Neonate Helper : " + e);
            if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Body : " + ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString());
            }
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.toString(), "GAGAL", e.toString());
        }
        return "";
    }

    /**
     * Mencari atau membuat ID EpisodeOfCare PNC (Postnatal Care / Masa Nifas) untuk ibu.
     */
    public String getOrCreateEpisodeOfCarePNC(String noRawat, String idPasienIbu, String namaIbu, String tglStartIso) {
        String sttsReg = Sequel.cariIsi("select stts from reg_periksa where no_rawat=?", noRawat);
        return getOrCreateEpisodeOfCare(
            noRawat, "PNC", "http://terminology.kemkes.go.id/CodeSystem/episodeofcare-type", "Postnatal Care",
            idPasienIbu, namaIbu, "", "", "", tglStartIso, sttsReg
        );
    }

    /**
     * Menentukan apakah episode harus langsung ditutup pada kunjungan ini ("finished" / "cancelled") atau tetap aktif (null).
     */
    public String resolveAutoCloseStatus(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai, String sttsReg) {
        if (isPasienMeninggal(noRawat, noRkmMedis, tglMulai)) {
            return "finished";
        }
        String sttsPulang = getStatusPulangRanap(noRawat);
        if (isStatusPulangBatal(sttsReg) || isStatusPulangBatal(sttsPulang)) {
            return "cancelled";
        }
        if ("ANC".equalsIgnoreCase(kodeEpisode) && isMelahirkanPadaKunjunganIni(noRawat)) {
            return "finished";
        }
        if ("PNC".equalsIgnoreCase(kodeEpisode)) {
            if (isPncSelesaiSembuh(noRawat, noRkmMedis, tglMulai)) {
                return "finished";
            }
            if (hitungUrutanKunjunganAngka(noRawat, "PNC", noRkmMedis, tglMulai) >= 4) {
                return "finished";
            }
        }
        return null;
    }

    /**
     * Method umum untuk mencari atau membuat EpisodeOfCare untuk tipe apapun (ANC, PNC, NEO, TB-SO, TB-RO, diab, dll).
     * Jika pasien sudah memiliki episode aktif untuk tipe tersebut, otomatis disambungkan (Melanjutkan).
     */
    public String getOrCreateEpisodeOfCare(
        String noRawat, String kodeEpisode, String systemUrl, String displayEpisode,
        String idPasien, String namaPasien, String idDokter, String namaDokter,
        String idCondition, String tglStartIso, String sttsReg
    ) {
        String existingId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat='" + noRawat + "' and tipe='" + kodeEpisode + "'"
        );
        if (existingId != null && !existingId.trim().equals("")) {
            return existingId;
        }

        String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat='" + noRawat + "'");
        String tglRegistrasi = tglStartIso.length() >= 10 ? tglStartIso.substring(0, 10) : tglStartIso;

        // 1. Cek episode aktif lokal (Melanjutkan)
        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, kodeEpisode, tglRegistrasi);
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, kodeEpisode, tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode " + kodeEpisode + ": " + epId, epId, "", "SUKSES", "");

            String closeStatus = resolveAutoCloseStatus(noRawat, kodeEpisode, noRkmMedis, tglMulai, sttsReg);
            if (closeStatus != null) {
                patchCloseEpisodeOfCare(epId, noRawat, closeStatus);
            }
            return epId;
        }

        // 2. Cek episode aktif di SatuSehat
        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasien, kodeEpisode, tglRegistrasi);
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, kodeEpisode, tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode " + kodeEpisode + " dari SatuSehat: " + epId, epId, "", "SUKSES", "");

            String closeStatus = resolveAutoCloseStatus(noRawat, kodeEpisode, noRkmMedis, tglMulai, sttsReg);
            if (closeStatus != null) {
                patchCloseEpisodeOfCare(epId, noRawat, closeStatus);
            }
            return epId;
        }

        // 3. Jika belum pernah ada, buat baru (Memulai Episode Baru)
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String orgId = koneksiDB.IDSATUSEHAT();
            String identifierVal = (noRkmMedis != null && !noRkmMedis.isEmpty()) ?
                ("EOC-" + noRkmMedis + "-" + kodeEpisode + "-" + tglRegistrasi.replace("-", "")) :
                (noRawat + "-" + kodeEpisode);

            String autoClose = resolveAutoCloseStatus(noRawat, kodeEpisode, noRkmMedis, tglRegistrasi, sttsReg);
            String statusEpisode = (autoClose != null) ? autoClose : "active";
            String periodEndJson = "";
            if (!"active".equals(statusEpisode)) {
                periodEndJson = ",\"end\": \"" + getPeriodEndIso(noRawat, noRkmMedis, tglRegistrasi) + "\"";
            }

            String diagnosisSection = "";
            if (idCondition != null && !idCondition.isEmpty()) {
                diagnosisSection =
                    "\"diagnosis\": [{" +
                        "\"condition\": {" +
                            "\"reference\": \"Condition/" + idCondition + "\"" +
                        "}," +
                        "\"role\": {" +
                            "\"coding\": [{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\"," +
                                "\"code\": \"AD\"," +
                                "\"display\": \"Admission diagnosis\"" +
                            "}]" +
                        "}," +
                        "\"rank\": 1" +
                    "}],";
            }

            String jsonPayload = "{" +
                "\"resourceType\": \"EpisodeOfCare\"," +
                "\"identifier\": [{" +
                    "\"system\": \"http://sys-ids.kemkes.go.id/episode-of-care/" + orgId + "\"," +
                    "\"value\": \"" + identifierVal + "\"" +
                "}]," +
                "\"status\": \"" + statusEpisode + "\"," +
                "\"statusHistory\": [{" +
                    "\"status\": \"" + statusEpisode + "\"," +
                    "\"period\": {" +
                        "\"start\": \"" + tglStartIso + "\"" + periodEndJson +
                    "}" +
                "}]," +
                "\"type\": [{" +
                    "\"coding\": [{" +
                        "\"system\": \"" + systemUrl + "\"," +
                        "\"code\": \"" + kodeEpisode + "\"," +
                        "\"display\": \"" + displayEpisode + "\"" +
                    "}]" +
                "}]," +
                diagnosisSection +
                "\"patient\": {" +
                    "\"reference\": \"Patient/" + idPasien + "\"," +
                    "\"display\": \"" + namaPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                "\"managingOrganization\": {" +
                    "\"reference\": \"Organization/" + orgId + "\"" +
                "}," +
                "\"period\": {" +
                    "\"start\": \"" + tglStartIso + "\"" + periodEndJson +
                "}" +
                (idDokter != null && !idDokter.isEmpty() ?
                    ",\"careManager\": {" +
                        "\"reference\": \"Practitioner/" + idDokter + "\"," +
                        "\"display\": \"" + namaDokter.replace("\"", "\\\"") + "\"" +
                    "}" : "") +
            "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseJson = api.getRest().exchange(link + "/EpisodeOfCare", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseJson);
            String episodeId = rootNode.path("id").asText();

            if (!episodeId.equals("")) {
                Sequel.menyimpan("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                    noRawat, kodeEpisode, tglRegistrasi, episodeId
                });
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", jsonPayload, episodeId, "", "SUKSES", "");
                return episodeId;
            }
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            System.out.println("ERROR JSON EpisodeOfCare : " + e.getResponseBodyAsString());
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.getResponseBodyAsString(), "GAGAL", e.getResponseBodyAsString());
        } catch (Exception e) {
            System.out.println("Notifikasi Error EpisodeOfCare Helper : " + e);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.toString(), "GAGAL", e.toString());
        }
        return "";
    }

    /**
     * Menutup EpisodeOfCare menggunakan metode PATCH (RFC 6902)
     * Sesuai standar SATUSEHAT Kemenkes RI:
     * PATCH /EpisodeOfCare/{id}
     * Content-Type: application/json-patch+json
     * Body: [{"op":"replace","path":"/status","value":"finished"},{"op":"add","path":"/period/end","value":"..."}]
     */
    public boolean patchCloseEpisodeOfCare(String episodeId, String noRawat, String status) {
        if (episodeId == null || episodeId.trim().isEmpty()) {
            return false;
        }
        if (status == null || status.trim().isEmpty()) {
            status = "finished";
        }
        if (noRawat == null || noRawat.trim().isEmpty()) {
            String nr = Sequel.cariIsi("select no_rawat from satu_sehat_episodeofcare where id_episodeofcare=? limit 1", episodeId);
            if (nr != null && !nr.trim().isEmpty()) {
                noRawat = nr;
            }
        }
        String link = koneksiDB.URLFHIRSATUSEHAT();
        String endIso = getPeriodEndIso(noRawat, null, null);
        String jsonPatchWithEnd = "[{\"op\":\"replace\",\"path\":\"/status\",\"value\":\"" + status + "\"}," +
                                  "{\"op\":\"add\",\"path\":\"/period/end\",\"value\":\"" + endIso + "\"}]";
        try {
            api.patch(link + "/EpisodeOfCare/" + episodeId, jsonPatchWithEnd, "application/json-patch+json");
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "PATCH_CLOSE", jsonPatchWithEnd, episodeId, "", "SUKSES", "");
            System.out.println("Berhasil menutup EpisodeOfCare " + episodeId + " dengan status: " + status + " (metode PATCH + period.end)");
            return true;
        } catch (Exception firstEx) {
            String jsonPatchStatusOnly = "[{\"op\":\"replace\",\"path\":\"/status\",\"value\":\"" + status + "\"}]";
            try {
                api.patch(link + "/EpisodeOfCare/" + episodeId, jsonPatchStatusOnly, "application/json-patch+json");
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "PATCH_CLOSE", jsonPatchStatusOnly, episodeId, "", "SUKSES", "");
                System.out.println("Berhasil menutup EpisodeOfCare " + episodeId + " dengan status: " + status + " (metode PATCH)");
                return true;
            } catch (Exception e) {
                System.out.println("Error patchCloseEpisodeOfCare : " + e);
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "PATCH_CLOSE", jsonPatchWithEnd, episodeId, e.getMessage(), "GAGAL", e.getMessage());
                return false;
            }
        }
    }

    public boolean patchCloseEpisodeOfCare(String episodeId, String noRawat) {
        return patchCloseEpisodeOfCare(episodeId, noRawat, "finished");
    }

    /**
     * Menutup episode berdasarkan tipe (ANC, PNC, NEO, dll.):
     * Otomatis mencari ID EpisodeOfCare aktif milik pasien lalu mengirimkan PATCH /EpisodeOfCare/{id}.
     */
    public String tutupEpisodeByTipe(String noRawat, String kodeEpisode, String noRkmMedis, String idPasien, String tglRegistrasi, String statusTutup) {
        if (noRawat == null || noRawat.trim().isEmpty()) {
            return "No. Rawat kosong";
        }
        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) {
            kodeEpisode = "ANC";
        }
        if (tglRegistrasi == null || tglRegistrasi.trim().isEmpty()) {
            tglRegistrasi = LocalDate.now().toString();
        }
        if (statusTutup == null || statusTutup.trim().isEmpty()) {
            statusTutup = getEpisodeCloseStatus(noRawat, noRkmMedis, tglRegistrasi, "");
        }

        // 1. Cari ID EpisodeOfCare untuk kunjungan no_rawat ini
        String episodeId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and tipe=? limit 1",
            noRawat, kodeEpisode
        );

        // 2. Jika tidak ada di no_rawat ini, cari episode aktif lokal berdasarkan No. RM
        if (episodeId == null || episodeId.trim().isEmpty()) {
            if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
                noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
            }
            String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, kodeEpisode, tglRegistrasi);
            if (activeLocal != null) {
                episodeId = activeLocal[0];
            }
        }

        // 3. Jika belum ditemukan di lokal, cari di SATUSEHAT online
        if ((episodeId == null || episodeId.trim().isEmpty()) && idPasien != null && !idPasien.trim().isEmpty()) {
            String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasien, kodeEpisode, tglRegistrasi);
            if (activeSS != null) {
                episodeId = activeSS[0];
            }
        }

        if (episodeId == null || episodeId.trim().isEmpty()) {
            return "Tidak ditemukan EpisodeOfCare " + kodeEpisode + " aktif untuk pasien ini";
        }

        boolean sukses = patchCloseEpisodeOfCare(episodeId, noRawat, statusTutup);
        if (sukses) {
            return "OK:" + episodeId;
        } else {
            return "Gagal mengirim PATCH penutupan EpisodeOfCare " + episodeId;
        }
    }

    /**
     * Menutup episode kehamilan (ANC) untuk ibu.
     */
    public String tutupEpisodeKehamilanIbu(String noRawat, String noRkmMedis, String idPasienIbu, String tglRegistrasi) {
        return tutupEpisodeByTipe(noRawat, "ANC", noRkmMedis, idPasienIbu, tglRegistrasi, "finished");
    }

    /**
     * Memperbarui status EpisodeOfCare menjadi finished atau cancelled pada platform SATUSEHAT
     * Menggunakan metode PATCH (RFC 6902) sebagai standar utama Kemenkes, dengan fallback ke PUT.
     */
    public boolean finishEpisodeOfCare(
        String episodeId, String noRawat, String kodeEpisode, String systemUrl, String displayEpisode,
        String idPasien, String namaPasien, String idDokter, String namaDokter,
        String tglMulaiIso, String tglEndIso, String finalStatus
    ) {
        if (episodeId == null || episodeId.trim().isEmpty()) {
            return false;
        }
        String statusVal = (finalStatus == null || finalStatus.trim().isEmpty()) ? "finished" : finalStatus;

        // 1. Coba menutup dengan metode PATCH sesuai anjuran terbaru SATUSEHAT
        boolean patchSuccess = patchCloseEpisodeOfCare(episodeId, noRawat, statusVal);
        if (patchSuccess) {
            return true;
        }

        // 2. Fallback ke metode PUT jika PATCH mengalami kendala
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            String orgId = koneksiDB.IDSATUSEHAT();

            String jsonPayload =
                "{" +
                    "\"resourceType\":\"EpisodeOfCare\"," +
                    "\"id\":\"" + episodeId + "\"," +
                    "\"identifier\":[{" +
                        "\"system\":\"http://sys-ids.kemkes.go.id/episode-of-care/" + orgId + "\"," +
                        "\"value\":\"" + noRawat + "-" + kodeEpisode + "\"" +
                    "}]," +
                    "\"status\":\"" + statusVal + "\"," +
                    "\"statusHistory\":[" +
                        "{" +
                            "\"status\":\"active\"," +
                            "\"period\":{\"start\":\"" + tglMulaiIso + "\",\"end\":\"" + tglEndIso + "\"}" +
                        "}," +
                        "{" +
                            "\"status\":\"" + statusVal + "\"," +
                            "\"period\":{\"start\":\"" + tglEndIso + "\",\"end\":\"" + tglEndIso + "\"}" +
                        "}" +
                    "]," +
                    "\"type\":[{" +
                        "\"coding\":[{" +
                            "\"system\":\"" + systemUrl + "\"," +
                            "\"code\":\"" + kodeEpisode + "\"," +
                            "\"display\":\"" + displayEpisode + "\"" +
                        "}]" +
                    "}]," +
                    "\"patient\":{" +
                        "\"reference\":\"Patient/" + idPasien + "\"," +
                        "\"display\":\"" + namaPasien.replace("\"", "\\\"") + "\"" +
                    "}," +
                    "\"managingOrganization\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"period\":{\"start\":\"" + tglMulaiIso + "\",\"end\":\"" + tglEndIso + "\"}" +
                    (idDokter != null && !idDokter.isEmpty() ?
                        ",\"careManager\":{\"reference\":\"Practitioner/" + idDokter + "\",\"display\":\"" + namaDokter.replace("\"", "\\\"") + "\"}" : "") +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            api.getRest().exchange(link + "/EpisodeOfCare/" + episodeId, HttpMethod.PUT, requestEntity, String.class);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "FINISH", jsonPayload, episodeId, "", "SUKSES", "");
            return true;
        } catch (Exception e) {
            System.out.println("Error finishEpisodeOfCare fallback PUT : " + e);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "FINISH", "", episodeId, e.toString(), "GAGAL", e.toString());
            return false;
        }
    }

    /**
     * Menghitung urutan kunjungan ke berapa (angka 1, 2, 3, dst.) untuk suatu episode perawatan
     * secara kronologis berdasarkan waktu registrasi pasien.
     */
    public int hitungUrutanKunjunganAngka(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai) {
        return hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai, null, null);
    }

    /**
     * Menghitung urutan kunjungan ke berapa (angka 1, 2, 3, dst.) dengan tanggal dan jam registrasi
     * yang sudah diketahui dari query pemanggil (menghilangkan N+1 query).
     */
    public int hitungUrutanKunjunganAngka(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai, String tglRegThis, String jamRegThis) {
        if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
            noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
        }
        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) {
            kodeEpisode = "ANC";
        }

        if (tglRegThis == null || tglRegThis.isEmpty()) {
            tglRegThis = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
            if (tglRegThis == null || tglRegThis.isEmpty()) tglRegThis = LocalDate.now().toString();
        }
        if (jamRegThis == null || jamRegThis.isEmpty()) {
            jamRegThis = Sequel.cariIsi("select jam_reg from reg_periksa where no_rawat=?", noRawat);
            if (jamRegThis == null || jamRegThis.isEmpty()) jamRegThis = "23:59:59";
        }

        if (tglMulai == null || tglMulai.trim().isEmpty()) {
            tglMulai = Sequel.cariIsi("select substring(tanggal,1,10) from satu_sehat_episodeofcare where no_rawat=? and tipe=?", noRawat, kodeEpisode);
            if (tglMulai == null || tglMulai.trim().isEmpty()) {
                String[] activeEp = findActiveEpisodeOfCareDetailLocal(noRkmMedis, kodeEpisode, tglRegThis);
                if (activeEp != null) {
                    tglMulai = activeEp[1];
                }
            }
            if (tglMulai == null || tglMulai.trim().isEmpty()) {
                if (kodeEpisode.equalsIgnoreCase("ANC")) {
                    String tglAwalPoli = Sequel.cariIsi(
                        "select min(rp.tgl_registrasi) from reg_periksa rp " +
                        "inner join poliklinik pol on rp.kd_poli=pol.kd_poli " +
                        "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                        "and rp.tgl_registrasi >= date_sub('" + tglRegThis + "', interval 300 day) " +
                        "and rp.tgl_registrasi <= '" + tglRegThis + "' " +
                        "and (pol.nm_poli like '%kandungan%' or pol.nm_poli like '%obs%' or pol.nm_poli like '%obg%' or pol.nm_poli like '%kebidanan%' or pol.nm_poli like '%kia%')"
                    );
                    if (tglAwalPoli != null && !tglAwalPoli.trim().isEmpty()) {
                        tglMulai = tglAwalPoli;
                    }
                }
            }
            if (tglMulai == null || tglMulai.trim().isEmpty()) {
                tglMulai = tglRegThis;
            }
        }
        if (tglMulai == null || tglMulai.trim().isEmpty()) {
            return 1;
        }

        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            String sqlPoli = "";
            if (kodeEpisode.equalsIgnoreCase("ANC")) {
                sqlPoli = " or rp.kd_poli in (select kd_poli from poliklinik where nm_poli like '%kandungan%' or nm_poli like '%obs%' or nm_poli like '%obg%' or nm_poli like '%kebidanan%' or nm_poli like '%kia%') ";
            } else if (kodeEpisode.equalsIgnoreCase("NEO")) {
                sqlPoli = " or rp.kd_poli in (select kd_poli from poliklinik where nm_poli like '%anak%' or nm_poli like '%bayi%' or nm_poli like '%perinat%' or nm_poli like '%neonat%') ";
            } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
                sqlPoli = " or rp.kd_poli in (select kd_poli from poliklinik where nm_poli like '%kandungan%' or nm_poli like '%obs%' or nm_poli like '%obg%' or nm_poli like '%kebidanan%' or nm_poli like '%nifas%' or nm_poli like '%kia%') ";
            }

            String sql =
                "select count(distinct rp.no_rawat) as jml from reg_periksa rp " +
                "left join diagnosa_pasien dp on dp.no_rawat=rp.no_rawat " +
                "left join satu_sehat_mapping_diagnosa_episode map on map.kd_penyakit=dp.kd_penyakit " +
                "left join satu_sehat_episodeofcare se on se.no_rawat=rp.no_rawat and se.tipe=? " +
                "where rp.no_rkm_medis=? " +
                "and rp.tgl_registrasi >= ? " +
                "and (rp.tgl_registrasi < ? or (rp.tgl_registrasi = ? and (rp.jam_reg < ? or (rp.jam_reg = ? and rp.no_rawat <= ?)))) " +
                "and (se.id_episodeofcare is not null or map.kode_episode=?" + sqlPoli + ")";

            ps = koneksiDB.condb().prepareStatement(sql);
            ps.setString(1, kodeEpisode);
            ps.setString(2, noRkmMedis);
            ps.setString(3, tglMulai);
            ps.setString(4, tglRegThis);
            ps.setString(5, tglRegThis);
            ps.setString(6, jamRegThis);
            ps.setString(7, jamRegThis);
            ps.setString(8, noRawat);
            ps.setString(9, kodeEpisode);

            rs = ps.executeQuery();
            if (rs.next()) {
                int count = rs.getInt("jml");
                return (count <= 0) ? 1 : count;
            }
        } catch (Exception e) {
            System.out.println("Error hitungUrutanKunjunganAngka: " + e);
        } finally {
            try { if (rs != null) rs.close(); } catch (Exception ignored) {}
            try { if (ps != null) ps.close(); } catch (Exception ignored) {}
        }
        return 1;
    }

    /**
     * Memformat angka kunjungan menjadi label yang ramah pengguna tanpa query DB
     */
    public String formatUrutanKunjunganTeks(String kodeEpisode, int ke) {
        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) kodeEpisode = "ANC";

        if (kodeEpisode.equalsIgnoreCase("ANC")) {
            if (ke == 1) return "Ke-1 (K1A)";
            if (ke == 2) return "Ke-2 (K2)";
            if (ke == 3) return "Ke-3 (K3)";
            if (ke == 4) return "Ke-4 (K4)";
            if (ke == 5) return "Ke-5 (K5)";
            if (ke == 6) return "Ke-6 (K6)";
            return "Ke-" + ke + " (K" + ke + ")";
        } else if (kodeEpisode.equalsIgnoreCase("NEO")) {
            if (ke == 1) return "Ke-1 (KN1)";
            if (ke == 2) return "Ke-2 (KN2)";
            if (ke == 3) return "Ke-3 (KN3)";
            return "Ke-" + ke + " (KN" + ke + ")";
        } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
            if (ke == 1) return "Ke-1 (KF1)";
            if (ke == 2) return "Ke-2 (KF2)";
            if (ke == 3) return "Ke-3 (KF3)";
            if (ke == 4) return "Ke-4 (KF4)";
            return "Ke-" + ke + " (KF" + ke + ")";
        }
        return "Ke-" + ke;
    }

    /**
     * Menghasilkan teks label urutan kunjungan yang ramah pengguna untuk UI/tabel/laporan
     * Contoh: "Ke-1 (K1A)", "Ke-2 (K2)", "Ke-1 (KN1)", "Ke-2 (KN2)", "Ke-1 (KF1)", "Ke-3", dll.
     */
    public String hitungUrutanKunjunganTeks(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai) {
        int ke = hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai);
        return formatUrutanKunjunganTeks(kodeEpisode, ke);
    }

    /**
     * Menghasilkan kode sekuensial kunjungan sesuai terminologi/standar FHIR SatuSehat
     * Contoh ANC: K1A, K2, K3, K4, K5, K6
     * Contoh NEO: KN1, KN2, KN3
     * Contoh PNC: KF1, KF2, KF3, KF4
     */
    public String getKodeKunjunganFhir(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai) {
        int ke = hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai);
        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) kodeEpisode = "ANC";

        if (kodeEpisode.equalsIgnoreCase("ANC")) {
            if (ke == 1) return "K1A";
            return "K" + ke;
        } else if (kodeEpisode.equalsIgnoreCase("NEO")) {
            return "KN" + ke;
        } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
            return "KF" + ke;
        }
        return "K" + ke;
    }

    /**
     * Menghitung urutan kunjungan ANC (K1A, K2, K3, K4, K5, K6) untuk pasien ibu hamil
     * berdasarkan episode kehamilan yang sedang berlangsung.
     */
    public String hitungUrutanKunjunganANC(String noRawat, String idEpisodeOfCare, String noRkmMedis, String tglMulai) {
        return getKodeKunjunganFhir(noRawat, "ANC", noRkmMedis, tglMulai);
    }

    /**
     * Menentukan tipe episode kebidanan ("PNC" atau "ANC") berdasarkan status klinis/riwayat kunjungan.
     */
    public String getTipeEpisodeObgyn(String noRawat, String noRkmMedis, String tglRegistrasi, String nmPoli) {
        return isKunjunganPNC(noRawat, noRkmMedis, tglRegistrasi, nmPoli) ? "PNC" : "ANC";
    }

    /**
     * Mencari atau membuat EpisodeOfCare untuk kunjungan kebidanan (otomatis memilih PNC atau ANC).
     */
    public String getOrCreateEpisodeOfCareObgyn(String noRawat, String noRkmMedis, String idPasienIbu, String namaIbu, String tglStartIso, String nmPoli) {
        String tglSub = (tglStartIso != null && tglStartIso.length() >= 10) ? tglStartIso.substring(0, 10) : "";
        String tipe = getTipeEpisodeObgyn(noRawat, noRkmMedis, tglSub, nmPoli);
        if ("PNC".equalsIgnoreCase(tipe)) {
            return getOrCreateEpisodeOfCarePNC(noRawat, idPasienIbu, namaIbu, tglStartIso);
        }
        return getOrCreateEpisodeOfCareANC(noRawat, idPasienIbu, namaIbu, tglStartIso);
    }

    /**
     * Mendeteksi kode episode dan teks kunjungan untuk Encounter tertentu
     * Return: String teks kunjungan (misal "Ke-2 (K2)") atau "-" jika bukan kunjungan episode
     */
    public String getInformasiKunjunganEncounter(String noRawat, String noRkmMedis, String kdPoli, String nmPoli) {
        try {
            // 1. Cek apakah no_rawat ini sudah ada di tabel satu_sehat_episodeofcare
            String tipe = Sequel.cariIsi("select tipe from satu_sehat_episodeofcare where no_rawat=? limit 1", noRawat);
            if (tipe != null && !tipe.trim().isEmpty()) {
                return hitungUrutanKunjunganTeks(noRawat, tipe, noRkmMedis, "");
            }

            // Jika nmPoli belum terisi, coba ambil dari tabel poliklinik
            if ((nmPoli == null || nmPoli.trim().isEmpty()) && kdPoli != null && !kdPoli.trim().isEmpty()) {
                nmPoli = Sequel.cariIsi("select nm_poli from poliklinik where kd_poli=? limit 1", kdPoli);
            }

            // 2. Cek apakah poli kebidanan / obsgyn / kandungan / kia / nifas
            String poliLower = (nmPoli != null) ? nmPoli.toLowerCase() : "";
            if (poliLower.contains("obs") || poliLower.contains("obg") || poliLower.contains("kandungan") || poliLower.contains("kebidanan") || poliLower.contains("kia") || poliLower.contains("nifas")) {
                return hitungUrutanKunjunganTeks(noRawat, getTipeEpisodeObgyn(noRawat, noRkmMedis, "", nmPoli), noRkmMedis, "");
            }

            // 3. Cek apakah poli anak / neonatus
            if (poliLower.contains("anak") || poliLower.contains("neonat") || poliLower.contains("perinat") || poliLower.contains("bayi")) {
                String umur = Sequel.cariIsi("select umurdaftar from reg_periksa where no_rawat=?", noRawat);
                String sttsUmur = Sequel.cariIsi("select sttsumur from reg_periksa where no_rawat=?", noRawat);
                if ("Hr".equalsIgnoreCase(sttsUmur) && umur != null && !umur.isEmpty()) {
                    try {
                        if (Integer.parseInt(umur) <= 28) {
                            return hitungUrutanKunjunganTeks(noRawat, "NEO", noRkmMedis, "");
                        }
                    } catch (Exception ignored) {}
                }
            }

            // 4. Cek diagnosa pasien yang dimapping ke episode
            String mappedTipe = Sequel.cariIsi(
                "select map.kode_episode from diagnosa_pasien dp " +
                "inner join satu_sehat_mapping_diagnosa_episode map on map.kd_penyakit=dp.kd_penyakit " +
                "where dp.no_rawat=? limit 1", noRawat
            );
            if (mappedTipe != null && !mappedTipe.trim().isEmpty()) {
                return hitungUrutanKunjunganTeks(noRawat, mappedTipe, noRkmMedis, "");
            }
        } catch (Exception e) {
            System.out.println("Error getInformasiKunjunganEncounter: " + e);
        }
        return "-";
    }

    /**
     * Membuat dan memuat BatchContext untuk pemrosesan massal tabel EpisodeOfCare
     * (menghilangkan ribuan N+1 query per baris saat menampilkan data rentang tanggal).
     */
    public BatchContext createBatchContext(Connection conn) {
        return new BatchContext(this, conn);
    }

    /**
     * Konteks pre-fetch berbasis batch SQL untuk mengevaluasi status aktif lokal,
     * urutan kunjungan, dan kesiapan penutupan episode secara in-memory (O(1)/O(log N) per baris).
     */
    public static class BatchContext {
        private static final int CHUNK_SIZE = 500;

        private final SatuSehatEpisodeOfCareHelper helper;
        private final Connection conn;

        final Map<String, Boolean> closedEpisodeCancelled = new HashMap<>();
        final Map<String, Boolean> closedNoRawatCancelled = new HashMap<>();
        final Map<String, String> latestPulangByNoRawat = new HashMap<>();
        final Map<String, TreeSet<String>> kiMeninggalDatesByRm = new HashMap<>();
        final Map<String, List<String[]>> kiSembuhByRm = new HashMap<>();
        final Map<String, TreeSet<String>> pasienMatiDatesByRm = new HashMap<>();
        final Map<String, String[]> latestLocalEpByRmTipe = new HashMap<>();
        final Set<String> intrapartumNoRawat = new HashSet<>();
        final Map<String, TreeSet<String>> deliveryDatesByRm = new HashMap<>();
        final Set<String> terminasiNoRawat = new HashSet<>();
        final Map<String, TreeSet<String>> terminasiDatesByRm = new HashMap<>();
        final Set<String> ancPolis = new HashSet<>();
        final Set<String> neoPolis = new HashSet<>();
        final Set<String> pncPolis = new HashSet<>();
        final Map<String, List<VisitRecord>> visitsByRm = new HashMap<>();
        final Map<String, VisitRecord> visitByNoRawat = new HashMap<>();

        private static class VisitRecord {
            final String noRawat;
            final String tglRegistrasi;
            final String jamReg;
            final String kdPoli;
            final Set<String> seTypes = new HashSet<>();
            final Set<String> diagTypes = new HashSet<>();

            VisitRecord(String noRawat, String tglRegistrasi, String jamReg, String kdPoli) {
                this.noRawat = noRawat;
                this.tglRegistrasi = tglRegistrasi;
                this.jamReg = jamReg;
                this.kdPoli = kdPoli;
            }
        }

        BatchContext(SatuSehatEpisodeOfCareHelper helper, Connection conn) {
            this.helper = helper;
            this.conn = conn;
        }

        private static String normTipe(String tipe) {
            if (tipe == null) return "";
            String t = tipe.trim().toUpperCase();
            if ("NEONATE".equals(t) || "NEO".equals(t)) return "NEO";
            return t;
        }

        private static String date10(String s) {
            if (s == null) return "";
            String t = s.trim();
            return t.length() >= 10 ? t.substring(0, 10) : t;
        }

        private static boolean isIsoDate(String s) {
            return s != null && s.length() == 10 && s.charAt(4) == '-' && s.charAt(7) == '-';
        }

        private static void addDate(Map<String, TreeSet<String>> map, String key, String date) {
            if (key == null || key.isEmpty() || !isIsoDate(date)) return;
            map.computeIfAbsent(key, k -> new TreeSet<>()).add(date);
        }

        private static boolean hasDateInRange(Map<String, TreeSet<String>> map, String key, String fromInclusive, String toExclusive) {
            TreeSet<String> set = map.get(key);
            if (set == null || set.isEmpty() || !isIsoDate(fromInclusive)) return false;
            if (toExclusive == null) {
                return !set.tailSet(fromInclusive, true).isEmpty();
            }
            if (!isIsoDate(toExclusive) || fromInclusive.compareTo(toExclusive) >= 0) return false;
            return !set.subSet(fromInclusive, true, toExclusive, false).isEmpty();
        }

        private static String buildPlaceholders(int count) {
            StringBuilder sb = new StringBuilder(count * 2);
            for (int i = 0; i < count; i++) {
                if (i > 0) sb.append(',');
                sb.append('?');
            }
            return sb.toString();
        }

        private static List<List<String>> chunkKeys(Collection<String> keys) {
            if (keys == null || keys.isEmpty()) return Collections.emptyList();
            List<String> list = new ArrayList<>(keys);
            List<List<String>> chunks = new ArrayList<>((list.size() + CHUNK_SIZE - 1) / CHUNK_SIZE);
            for (int i = 0; i < list.size(); i += CHUNK_SIZE) {
                chunks.add(list.subList(i, Math.min(i + CHUNK_SIZE, list.size())));
            }
            return chunks;
        }

        public void loadClosedLogs() {
            String sql =
                "select response_id, no_rawat, " +
                "max(case when lower(ifnull(request_json,'')) like '%\"cancelled\"%' then 1 else 0 end) as is_cancelled " +
                "from log_satusehat " +
                "where jenis_resource='EpisodeOfCare' " +
                "and (aksi='PATCH_CLOSE' or aksi='FINISH' or aksi like 'PATCH%') " +
                "and status='SUKSES' " +
                "group by response_id, no_rawat";
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String rId = rs.getString("response_id");
                    String nR = rs.getString("no_rawat");
                    boolean isCancelled = rs.getInt("is_cancelled") == 1;
                    if (rId != null && !rId.trim().isEmpty()) {
                        closedEpisodeCancelled.merge(rId.trim(), isCancelled, Boolean::logicalOr);
                    }
                    if (nR != null && !nR.trim().isEmpty()) {
                        closedNoRawatCancelled.merge(nR.trim(), isCancelled, Boolean::logicalOr);
                    }
                }
            } catch (Exception e) {
                System.out.println("Error pre-fetch closed episodes: " + e);
            }
        }

        public String loadLatestLocalEpisodesAndExpandMinDate(Set<String> rmWithEmptyEp, String currentMinDate) {
            String minDate = currentMinDate;
            if (rmWithEmptyEp == null || rmWithEmptyEp.isEmpty()) return minDate;
            for (List<String> chunk : chunkKeys(rmWithEmptyEp)) {
                String sql =
                    "select rp.no_rkm_medis, se.tipe, se.id_episodeofcare, substring(se.tanggal,1,10) as tgl_mulai " +
                    "from satu_sehat_episodeofcare se " +
                    "inner join reg_periksa rp on se.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + buildPlaceholders(chunk.size()) + ") " +
                    "order by se.tanggal desc, rp.tgl_registrasi desc";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < chunk.size(); i++) {
                        ps.setString(i + 1, chunk.get(i));
                    }
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            String rm = rs.getString("no_rkm_medis");
                            String tipe = normTipe(rs.getString("tipe"));
                            String epId = rs.getString("id_episodeofcare");
                            String tglMulai = date10(rs.getString("tgl_mulai"));
                            if (rm == null || tipe.isEmpty() || epId == null || epId.trim().isEmpty() || !isIsoDate(tglMulai)) {
                                continue;
                            }
                            String key = rm + "#" + tipe;
                            if (!latestLocalEpByRmTipe.containsKey(key)) {
                                latestLocalEpByRmTipe.put(key, new String[]{ epId.trim(), tglMulai });
                                if (!closedEpisodeCancelled.containsKey(epId.trim())) {
                                    if (!isIsoDate(minDate) || tglMulai.compareTo(minDate) < 0) {
                                        minDate = tglMulai;
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Error loadLatestLocalEpisodes: " + e);
                }
            }
            return minDate;
        }

        public void loadClinicalData(Set<String> allNoRm, String minBoundDate, String maxBoundDate) {
            if (allNoRm == null || allNoRm.isEmpty()) return;
            loadPasienMati(allNoRm);
            loadKamarInap(allNoRm, minBoundDate);
            loadDeliveryAndTerminasi(allNoRm, minBoundDate);
            loadPoliklinikMap();
            loadVisitHistory(allNoRm, minBoundDate, maxBoundDate);
        }

        private void loadPasienMati(Set<String> allNoRm) {
            for (List<String> chunk : chunkKeys(allNoRm)) {
                String sql = "select no_rkm_medis, tanggal from pasien_mati where no_rkm_medis in (" + buildPlaceholders(chunk.size()) + ")";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < chunk.size(); i++) ps.setString(i + 1, chunk.get(i));
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            addDate(pasienMatiDatesByRm, rs.getString("no_rkm_medis"), date10(rs.getString("tanggal")));
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Error loadPasienMati batch: " + e);
                }
            }
        }

        private void loadKamarInap(Set<String> allNoRm, String minBoundDate) {
            for (List<String> chunk : chunkKeys(allNoRm)) {
                String sql =
                    "select rp.no_rkm_medis, rp.tgl_registrasi, ki.no_rawat, ki.stts_pulang " +
                    "from kamar_inap ki " +
                    "inner join reg_periksa rp on ki.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + buildPlaceholders(chunk.size()) + ") " +
                    "and rp.tgl_registrasi >= ? " +
                    "and ki.stts_pulang not in ('-','Pindah Kamar','') " +
                    "order by ki.tgl_keluar desc, ki.jam_keluar desc";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < chunk.size(); i++) ps.setString(i + 1, chunk.get(i));
                    ps.setString(chunk.size() + 1, minBoundDate);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            String rm = rs.getString("no_rkm_medis");
                            String tglReg = date10(rs.getString("tgl_registrasi"));
                            String nr = rs.getString("no_rawat");
                            String stts = rs.getString("stts_pulang");
                            if (stts == null) continue;
                            stts = stts.trim();
                            if (nr != null && !latestPulangByNoRawat.containsKey(nr)) {
                                latestPulangByNoRawat.put(nr, stts);
                            }
                            if (isStatusPulangMeninggal(stts)) {
                                addDate(kiMeninggalDatesByRm, rm, tglReg);
                            } else if (isStatusPulangSembuh(stts) && rm != null && nr != null && isIsoDate(tglReg)) {
                                kiSembuhByRm.computeIfAbsent(rm, k -> new ArrayList<>()).add(new String[]{ tglReg, nr });
                            }
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Error loadKamarInap batch: " + e);
                }
            }
        }

        private void loadDeliveryAndTerminasi(Set<String> allNoRm, String minBoundDate) {
            String diagIntra = sqlDiagPersalinan("dp.kd_penyakit", false);
            String diagAllDeliv = sqlDiagPersalinan("dp.kd_penyakit", true);
            String diagTerm = "(dp.kd_penyakit like 'O00%' or dp.kd_penyakit like 'O01%' or dp.kd_penyakit like 'O02%' " +
                              "or dp.kd_penyakit like 'O03%' or dp.kd_penyakit like 'O04%' or dp.kd_penyakit like 'O05%' " +
                              "or dp.kd_penyakit like 'O06%' or dp.kd_penyakit like 'O07%' or dp.kd_penyakit like 'O08%')";
            String procDeliv = sqlProsedurPersalinan("pp.kode");

            for (List<String> chunk : chunkKeys(allNoRm)) {
                String inPlaceholders = buildPlaceholders(chunk.size());

                String sqlDiag =
                    "select dp.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi, " +
                    "max(case when " + diagIntra + " then 1 else 0 end) as is_intra, " +
                    "max(case when " + diagAllDeliv + " then 1 else 0 end) as is_deliv, " +
                    "max(case when " + diagTerm + " then 1 else 0 end) as is_term " +
                    "from diagnosa_pasien dp " +
                    "inner join reg_periksa rp on dp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + inPlaceholders + ") and rp.tgl_registrasi >= ? " +
                    "and (" + diagAllDeliv + " or " + diagTerm + ") " +
                    "group by dp.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi";
                try (PreparedStatement ps = conn.prepareStatement(sqlDiag)) {
                    for (int i = 0; i < chunk.size(); i++) ps.setString(i + 1, chunk.get(i));
                    ps.setString(chunk.size() + 1, minBoundDate);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            String nr = rs.getString("no_rawat");
                            String rm = rs.getString("no_rkm_medis");
                            String tgl = date10(rs.getString("tgl_registrasi"));
                            if (rs.getInt("is_intra") == 1 && nr != null) intrapartumNoRawat.add(nr);
                            if (rs.getInt("is_deliv") == 1) addDate(deliveryDatesByRm, rm, tgl);
                            if (rs.getInt("is_term") == 1) {
                                if (nr != null) terminasiNoRawat.add(nr);
                                addDate(terminasiDatesByRm, rm, tgl);
                            }
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Error loadDelivery diagnosa batch: " + e);
                }

                // Tabel opsional (masing-masing dalam try/catch terpisah agar aman jika tabel tidak ada)
                loadOptionalDeliveryTable(
                    "select pp.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi from prosedur_pasien pp " +
                    "inner join reg_periksa rp on pp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + inPlaceholders + ") and rp.tgl_registrasi >= ? and " + procDeliv,
                    chunk, minBoundDate, true
                );
                loadOptionalDeliveryTable(
                    "select cp.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi from catatan_persalinan cp " +
                    "inner join reg_periksa rp on cp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + inPlaceholders + ") and rp.tgl_registrasi >= ?",
                    chunk, minBoundDate, true
                );
                loadOptionalDeliveryTable(
                    "select rg.no_rawat, rp.no_rkm_medis, rp.tgl_registrasi from ranap_gabung rg " +
                    "inner join reg_periksa rp on rg.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis in (" + inPlaceholders + ") and rp.tgl_registrasi >= ?",
                    chunk, minBoundDate, true
                );
                loadOptionalDeliveryTable(
                    "select '' as no_rawat, pbb.no_rkm_medis_ibu as no_rkm_medis, rp.tgl_registrasi from penilaian_bayi_baru_lahir pbb " +
                    "inner join reg_periksa rp on pbb.no_rawat=rp.no_rawat " +
                    "where pbb.no_rkm_medis_ibu in (" + inPlaceholders + ") and rp.tgl_registrasi >= ?",
                    chunk, minBoundDate, false
                );
                loadOptionalDeliveryTable(
                    "select '' as no_rawat, bim.no_rkm_medis_ibu as no_rkm_medis, rp.tgl_registrasi from bayi_ibu_mapping bim " +
                    "inner join reg_periksa rp on bim.no_rkm_medis_bayi=rp.no_rkm_medis " +
                    "where bim.no_rkm_medis_ibu in (" + inPlaceholders + ") and rp.tgl_registrasi >= ?",
                    chunk, minBoundDate, false
                );
            }
        }

        private void loadOptionalDeliveryTable(String sql, List<String> chunk, String minBoundDate, boolean trackNoRawat) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 0; i < chunk.size(); i++) ps.setString(i + 1, chunk.get(i));
                ps.setString(chunk.size() + 1, minBoundDate);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (trackNoRawat) {
                            String nr = rs.getString("no_rawat");
                            if (nr != null && !nr.isEmpty()) intrapartumNoRawat.add(nr);
                        }
                        addDate(deliveryDatesByRm, rs.getString("no_rkm_medis"), date10(rs.getString("tgl_registrasi")));
                    }
                }
            } catch (Exception ignored) {}
        }

        private void loadPoliklinikMap() {
            try (PreparedStatement ps = conn.prepareStatement("select kd_poli, nm_poli from poliklinik");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kd = rs.getString("kd_poli");
                    String nm = rs.getString("nm_poli");
                    if (kd == null || nm == null) continue;
                    String lower = nm.toLowerCase();
                    boolean obgyn = lower.contains("kandungan") || lower.contains("obs") || lower.contains("obg")
                                 || lower.contains("kebidanan") || lower.contains("kia");
                    if (obgyn) {
                        ancPolis.add(kd);
                        pncPolis.add(kd);
                    }
                    if (lower.contains("nifas")) {
                        pncPolis.add(kd);
                    }
                    if (lower.contains("anak") || lower.contains("bayi") || lower.contains("perinat") || lower.contains("neonat")) {
                        neoPolis.add(kd);
                    }
                }
            } catch (Exception e) {
                System.out.println("Error loadPoliklinikMap: " + e);
            }
        }

        private void loadVisitHistory(Set<String> allNoRm, String minBoundDate, String maxBoundDate) {
            for (List<String> chunk : chunkKeys(allNoRm)) {
                String sql =
                    "select rp.no_rkm_medis, rp.no_rawat, rp.tgl_registrasi, rp.jam_reg, rp.kd_poli, " +
                    "se.tipe as se_tipe, se.id_episodeofcare, map.kode_episode as diag_kode " +
                    "from reg_periksa rp " +
                    "left join satu_sehat_episodeofcare se on se.no_rawat=rp.no_rawat " +
                    "left join diagnosa_pasien dp on dp.no_rawat=rp.no_rawat " +
                    "left join satu_sehat_mapping_diagnosa_episode map on map.kd_penyakit=dp.kd_penyakit " +
                    "where rp.no_rkm_medis in (" + buildPlaceholders(chunk.size()) + ") " +
                    "and rp.tgl_registrasi >= ? and rp.tgl_registrasi <= ?";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < chunk.size(); i++) ps.setString(i + 1, chunk.get(i));
                    ps.setString(chunk.size() + 1, minBoundDate);
                    ps.setString(chunk.size() + 2, maxBoundDate);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            String rm = rs.getString("no_rkm_medis");
                            String nr = rs.getString("no_rawat");
                            String tgl = date10(rs.getString("tgl_registrasi"));
                            String jam = rs.getString("jam_reg");
                            if (jam == null) jam = "00:00:00";
                            String kdPoli = rs.getString("kd_poli");
                            if (kdPoli == null) kdPoli = "";

                            VisitRecord vr = visitByNoRawat.get(nr);
                            if (vr == null) {
                                vr = new VisitRecord(nr, tgl, jam, kdPoli);
                                visitByNoRawat.put(nr, vr);
                                visitsByRm.computeIfAbsent(rm, k -> new ArrayList<>()).add(vr);
                            }
                            String seId = rs.getString("id_episodeofcare");
                            String seTipe = rs.getString("se_tipe");
                            if (seId != null && seTipe != null && !seTipe.trim().isEmpty()) {
                                vr.seTypes.add(seTipe.trim().toUpperCase());
                            }
                            String diagKode = rs.getString("diag_kode");
                            if (diagKode != null && !diagKode.trim().isEmpty()) {
                                vr.diagTypes.add(diagKode.trim().toUpperCase());
                            }
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Error loadVisitHistory batch: " + e);
                }
            }
        }

        public void markLinkedVisit(String noRawat, String kodeEpisode) {
            VisitRecord vr = visitByNoRawat.get(noRawat);
            if (vr != null && kodeEpisode != null && !kodeEpisode.trim().isEmpty()) {
                vr.seTypes.add(kodeEpisode.trim().toUpperCase());
            }
        }

        public String[] findActiveLocal(String noRkmMedis, String tipe, String tglRegistrasi) {
            if (noRkmMedis == null || noRkmMedis.trim().isEmpty() || tipe == null || tipe.trim().isEmpty()) {
                return null;
            }
            String[] found = latestLocalEpByRmTipe.get(noRkmMedis + "#" + normTipe(tipe));
            if (found == null) return null;

            String existingId = found[0];
            String tglMulai = found[1];
            if (closedEpisodeCancelled.containsKey(existingId)) {
                return null;
            }
            String tglRegStr = date10(tglRegistrasi);
            if (tglRegStr.isEmpty()) tglRegStr = LocalDate.now().toString();

            if (helper.isStillActiveDuration(tipe, tglMulai, tglRegStr)) {
                if ("ANC".equalsIgnoreCase(tipe) && hasDateInRange(deliveryDatesByRm, noRkmMedis, tglMulai, tglRegStr)) {
                    return null;
                }
                return new String[]{ existingId, tglMulai };
            }
            return null;
        }

        public String resolveStatusReg(String noRawat, String noRkmMedis, String tglRegistrasi, String sttsReg) {
            if (hasDateInRange(pasienMatiDatesByRm, noRkmMedis, date10(tglRegistrasi), null)) {
                return "Meninggal";
            }
            String pulang = latestPulangByNoRawat.get(noRawat);
            if (pulang != null && !pulang.isEmpty()) {
                return pulang;
            }
            return sttsReg != null ? sttsReg : "";
        }

        public int hitungUrutanKunjunganAngka(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai, String tglRegThis, String jamRegThis) {
            String tipe = (kodeEpisode == null || kodeEpisode.trim().isEmpty()) ? "ANC" : kodeEpisode.trim().toUpperCase();
            String tglStart = date10(tglMulai);
            String tglThis = date10(tglRegThis);
            String jamThis = (jamRegThis == null || jamRegThis.isEmpty()) ? "23:59:59" : jamRegThis;
            if (!isIsoDate(tglStart)) return 1;

            List<VisitRecord> visits = visitsByRm.get(noRkmMedis);
            if (visits == null || visits.isEmpty()) return 1;

            int count = 0;
            for (VisitRecord v : visits) {
                if (v.tglRegistrasi.compareTo(tglStart) < 0) continue;
                int cmpDate = v.tglRegistrasi.compareTo(tglThis);
                if (cmpDate > 0) continue;
                if (cmpDate == 0) {
                    int cmpJam = v.jamReg.compareTo(jamThis);
                    if (cmpJam > 0) continue;
                    if (cmpJam == 0 && v.noRawat.compareTo(noRawat) > 0) continue;
                }

                boolean match = v.seTypes.contains(tipe) || v.diagTypes.contains(tipe);
                if (!match) {
                    if ("ANC".equals(tipe)) match = ancPolis.contains(v.kdPoli);
                    else if ("NEO".equals(tipe)) match = neoPolis.contains(v.kdPoli);
                    else if ("PNC".equals(tipe)) match = pncPolis.contains(v.kdPoli);
                }
                if (match) count++;
            }
            return (count <= 0) ? 1 : count;
        }

        private boolean isPasienMeninggalMem(String noRawat, String noRkmMedis, String tglMulai, String sttsReg, String sttsPulang) {
            if (isStatusPulangMeninggal(sttsReg) || isStatusPulangMeninggal(sttsPulang)) {
                return true;
            }
            String tglMulaiSub = date10(tglMulai);
            if (isIsoDate(tglMulaiSub)) {
                if (hasDateInRange(pasienMatiDatesByRm, noRkmMedis, tglMulaiSub, null)) {
                    return true;
                }
                if (hasDateInRange(kiMeninggalDatesByRm, noRkmMedis, tglMulaiSub, null)) {
                    return true;
                }
            } else {
                TreeSet<String> matiSet = pasienMatiDatesByRm.get(noRkmMedis);
                if (matiSet != null && !matiSet.isEmpty()) return true;
            }
            return false;
        }

        private boolean isPncSelesaiSembuhMem(String noRawat, String noRkmMedis, String tglMulai, String sttsPulang) {
            if (isStatusPulangSembuh(sttsPulang) && !intrapartumNoRawat.contains(noRawat)) {
                return true;
            }
            String tglMulaiSub = date10(tglMulai);
            List<String[]> list = kiSembuhByRm.get(noRkmMedis);
            if (list != null && isIsoDate(tglMulaiSub)) {
                for (String[] entry : list) {
                    if (entry[0].compareTo(tglMulaiSub) >= 0) {
                        return !intrapartumNoRawat.contains(entry[1]);
                    }
                }
            }
            return false;
        }

        public String cekKesiapanTutupEpisode(
                String noRawat, String kodeEpisode, String noRkmMedis, String tglRegistrasi,
                String idEpisodeOfCare, String tglMulai, String sttsReg, int precomputedUrutan) {

            if (idEpisodeOfCare != null && !idEpisodeOfCare.trim().isEmpty()) {
                Boolean isCancelled = closedEpisodeCancelled.get(idEpisodeOfCare.trim());
                if (isCancelled != null) {
                    return isCancelled ? "SUDAH DITUTUP (Cancelled)" : "SUDAH DITUTUP (Finished)";
                }
            }
            if (noRawat != null && !noRawat.trim().isEmpty()) {
                Boolean isCancelled = closedNoRawatCancelled.get(noRawat.trim());
                if (isCancelled != null) {
                    return isCancelled ? "SUDAH DITUTUP (Cancelled)" : "SUDAH DITUTUP (Finished)";
                }
            }

            if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) kodeEpisode = "ANC";
            if (tglMulai == null || tglMulai.trim().isEmpty()) tglMulai = tglRegistrasi;

            String sttsPulang = latestPulangByNoRawat.getOrDefault(noRawat, "");
            if (isPasienMeninggalMem(noRawat, noRkmMedis, tglMulai, sttsReg, sttsPulang)) {
                return "SIAP TUTUP: Pasien Meninggal";
            }
            if (isStatusPulangBatal(sttsPulang) || isStatusPulangBatal(sttsReg)) {
                return "SIAP TUTUP: Batal / Pulang Paksa";
            }

            if (kodeEpisode.equalsIgnoreCase("ANC")) {
                if (intrapartumNoRawat.contains(noRawat)) {
                    return "SIAP TUTUP: Melahirkan Kunjungan Ini";
                }
                if (hasDateInRange(deliveryDatesByRm, noRkmMedis, date10(tglMulai), null)) {
                    return "SIAP TUTUP: Sudah Melahirkan";
                }
                if (terminasiNoRawat.contains(noRawat) || hasDateInRange(terminasiDatesByRm, noRkmMedis, date10(tglMulai), null)) {
                    return "SIAP TUTUP: Terminasi / Abortus";
                }
                if (!helper.isStillActiveDuration("ANC", tglMulai, tglRegistrasi)) {
                    return "SIAP TUTUP: Usia Hamil Lewat Waktu (>42 Mgg)";
                }
                return "MASIH AKTIF: Kontrol Hamil (K" + precomputedUrutan + ")";
            } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
                if (isPncSelesaiSembuhMem(noRawat, noRkmMedis, tglMulai, sttsPulang)) {
                    return "SIAP TUTUP: Sembuh" + (!sttsPulang.isEmpty() ? " (" + sttsPulang + ")" : "");
                }
                if (precomputedUrutan >= 4) {
                    return "SIAP TUTUP: Kunjungan Nifas Tuntas (KF4)";
                }
                if (!helper.isStillActiveDuration("PNC", tglMulai, tglRegistrasi)) {
                    return "SIAP TUTUP: Masa Nifas Selesai (>42 Hari)";
                }
                return "MASIH AKTIF: Masa Nifas (KF" + precomputedUrutan + ")";
            } else if (kodeEpisode.equalsIgnoreCase("NEO") || kodeEpisode.equalsIgnoreCase("Neonate")) {
                if (precomputedUrutan >= 3) {
                    return "SIAP TUTUP: Kunjungan Neonatal Tuntas (KN3)";
                }
                if (!helper.isStillActiveDuration("NEO", tglMulai, tglRegistrasi)) {
                    return "SIAP TUTUP: Usia >28 Hari (Neonatal Selesai)";
                }
                return "MASIH AKTIF: Masa Neonatal (KN" + precomputedUrutan + ")";
            } else {
                if (!sttsPulang.isEmpty() && !"-".equals(sttsPulang)) {
                    return "SIAP TUTUP: Pulang (" + sttsPulang + ")";
                }
                return "MASIH AKTIF: Perawatan Berjalan";
            }
        }
    }
}
