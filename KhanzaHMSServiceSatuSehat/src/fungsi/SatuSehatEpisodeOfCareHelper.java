package fungsi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
 * secara berkesinambungan (ANC, PNC, Neonate, dsb.) dalam KhanzaHMSServiceSatuSehat.
 */
public class SatuSehatEpisodeOfCareHelper {
    private final sekuel Sequel = new sekuel();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private final ObjectMapper mapper = new ObjectMapper();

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

    public boolean isSudahMelahirkan(String noRkmMedis, String tglMulai, String tglRegistrasi) {
        try {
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

            String cekPersalinan = Sequel.cariIsi(
                "select count(1) from catatan_persalinan cp " +
                "inner join reg_periksa rp on cp.no_rawat=rp.no_rawat " +
                "where rp.no_rkm_medis='" + noRkmMedis + "' " +
                "and rp.tgl_registrasi >= '" + tglMulai + "' and rp.tgl_registrasi < '" + tglRegistrasi + "'"
            );
            if (cekPersalinan != null && !cekPersalinan.equals("0") && !cekPersalinan.equals("")) {
                return true;
            }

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

                String cekDiag = Sequel.cariIsi(
                    "select count(1) from diagnosa_pasien dp " +
                    "inner join reg_periksa rp on dp.no_rawat=rp.no_rawat " +
                    "where rp.no_rkm_medis='" + noRkmMedis + "' and rp.tgl_registrasi >= '" + tglMulaiSub + "' " +
                    "and " + sqlDiagPersalinan("dp.kd_penyakit", true)
                );
                if (cekDiag != null && !cekDiag.equals("0") && !cekDiag.equals("")) {
                    return true;
                }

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

    public String getEpisodeCloseStatus(String noRawat, String noRkmMedis, String tglMulai, String sttsReg) {
        if (isPasienMeninggal(noRawat, noRkmMedis, tglMulai)) {
            return "finished";
        }
        if (isStatusPulangBatal(sttsReg) || isStatusPulangBatal(getStatusPulangRanap(noRawat))) {
            return "cancelled";
        }
        return "finished";
    }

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

    public String cekKesiapanTutupEpisode(
            String noRawat, String kodeEpisode, String noRkmMedis, String tglRegistrasi,
            String idEpisodeOfCare, String tglMulai, int precomputedUrutan,
            Set<String> closedEpisodes, Set<String> closedNoRawat,
            Map<String, Boolean> deliveryCache) {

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

            boolean sudahLahir;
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

    public String cekKesiapanTutupEpisode(String noRawat, String kodeEpisode, String noRkmMedis, String tglRegistrasi, String idEpisodeOfCare, String tglMulai) {
        return cekKesiapanTutupEpisode(noRawat, kodeEpisode, noRkmMedis, tglRegistrasi, idEpisodeOfCare, tglMulai, 0, null, null, null);
    }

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
            Connection conn = koneksiDB.condb();
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();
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

    public String getOrCreateEpisodeOfCareANC(String noRawat, String idPasienIbu, String namaIbu, String tglStartIso) {
        String existingId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat='" + noRawat + "' and tipe='ANC'"
        );
        if (existingId != null && !existingId.trim().equals("")) {
            return existingId;
        }

        String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat='" + noRawat + "'");
        String tglRegistrasi = tglStartIso.length() >= 10 ? tglStartIso.substring(0, 10) : tglStartIso;

        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "ANC", tglRegistrasi);
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "ANC", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode ANC: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasienIbu, "ANC", tglRegistrasi);
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "ANC", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode ANC dari SatuSehat: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String orgId = koneksiDB.IDSATUSEHAT();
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
                        "\"display\":\"" + namaIbu.replace("\"", "\\\"") + "\"" +
                    "}," +
                    "\"managingOrganization\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"period\":{\"start\":\"" + tglStartIso + "\"}" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseJson = api.getRest().exchange(link + "/EpisodeOfCare", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseJson);
            String episodeId = rootNode.path("id").asText();

            if (!episodeId.equals("")) {
                Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                    noRawat, "ANC", tglRegistrasi, episodeId
                });
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", jsonPayload, episodeId, "", "SUKSES", "");
                return episodeId;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Error EpisodeOfCare ANC Helper : " + e);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.toString(), "GAGAL", e.toString());
        }
        return "";
    }

    public String getOrCreateEpisodeOfCareNeonate(String noRawat, String idPasienBayi, String namaBayi, String tglStartIso) {
        String existingId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat='" + noRawat + "' and (tipe='Neonate' or tipe='NEO')"
        );
        if (existingId != null && !existingId.trim().equals("")) {
            return existingId;
        }

        String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat='" + noRawat + "'");
        String tglRegistrasi = tglStartIso.length() >= 10 ? tglStartIso.substring(0, 10) : tglStartIso;

        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "NEO", tglRegistrasi);
        if (activeLocal == null) {
            activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, "Neonate", tglRegistrasi);
        }
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "NEO", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode Neonate: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasienBayi, "NEO", tglRegistrasi);
        if (activeSS == null) {
            activeSS = findActiveEpisodeOfCareSatuSehat(idPasienBayi, "Neonate", tglRegistrasi);
        }
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, "NEO", tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode Neonate dari SatuSehat: " + epId, epId, "", "SUKSES", "");
            return epId;
        }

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
                Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                    noRawat, "NEO", tglRegistrasi, episodeId
                });
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", jsonPayload, episodeId, "", "SUKSES", "");
                return episodeId;
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Error EpisodeOfCare Neonate Helper : " + e);
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MEMULAI", "", "", e.toString(), "GAGAL", e.toString());
        }
        return "";
    }

    public String getOrCreateEpisodeOfCarePNC(String noRawat, String idPasienIbu, String namaIbu, String tglStartIso) {
        String sttsReg = Sequel.cariIsi("select stts from reg_periksa where no_rawat=?", noRawat);
        return getOrCreateEpisodeOfCare(
            noRawat, "PNC", "http://terminology.kemkes.go.id/CodeSystem/episodeofcare-type", "Postnatal Care",
            idPasienIbu, namaIbu, "", "", "", tglStartIso, sttsReg
        );
    }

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

        String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, kodeEpisode, tglRegistrasi);
        if (activeLocal != null) {
            String epId = activeLocal[0];
            String tglMulai = activeLocal[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, kodeEpisode, tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode " + kodeEpisode + ": " + epId, epId, "", "SUKSES", "");

            String closeStatus = resolveAutoCloseStatus(noRawat, kodeEpisode, noRkmMedis, tglMulai, sttsReg);
            if (closeStatus != null) {
                patchCloseEpisodeOfCare(epId, noRawat, closeStatus);
            }
            return epId;
        }

        String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasien, kodeEpisode, tglRegistrasi);
        if (activeSS != null) {
            String epId = activeSS[0];
            String tglMulai = activeSS[1];
            Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
                noRawat, kodeEpisode, tglMulai, epId
            });
            LogSatuSehat.catat(noRawat, "EpisodeOfCare", "MELANJUTKAN", "Melanjutkan Episode " + kodeEpisode + " dari SatuSehat: " + epId, epId, "", "SUKSES", "");

            String closeStatus = resolveAutoCloseStatus(noRawat, kodeEpisode, noRkmMedis, tglMulai, sttsReg);
            if (closeStatus != null) {
                patchCloseEpisodeOfCare(epId, noRawat, closeStatus);
            }
            return epId;
        }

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
                        "\"condition\": {\"reference\": \"Condition/" + idCondition + "\"}," +
                        "\"role\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\",\"code\": \"AD\",\"display\": \"Admission diagnosis\"}]}," +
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
                    "\"period\": {\"start\": \"" + tglStartIso + "\"" + periodEndJson + "}" +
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
                "\"managingOrganization\": {\"reference\": \"Organization/" + orgId + "\"}," +
                "\"period\": {\"start\": \"" + tglStartIso + "\"" + periodEndJson + "}" +
                (idDokter != null && !idDokter.isEmpty() ?
                    ",\"careManager\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + namaDokter.replace("\"", "\\\"") + "\"}" : "") +
            "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseJson = api.getRest().exchange(link + "/EpisodeOfCare", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseJson);
            String episodeId = rootNode.path("id").asText();

            if (!episodeId.equals("")) {
                Sequel.menyimpantf2("satu_sehat_episodeofcare", "?,?,?,?", "EpisodeOfCare", 4, new String[]{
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
            return true;
        } catch (Exception firstEx) {
            String jsonPatchStatusOnly = "[{\"op\":\"replace\",\"path\":\"/status\",\"value\":\"" + status + "\"}]";
            try {
                api.patch(link + "/EpisodeOfCare/" + episodeId, jsonPatchStatusOnly, "application/json-patch+json");
                LogSatuSehat.catat(noRawat, "EpisodeOfCare", "PATCH_CLOSE", jsonPatchStatusOnly, episodeId, "", "SUKSES", "");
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

        String episodeId = Sequel.cariIsi(
            "select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and tipe=? limit 1",
            noRawat, kodeEpisode
        );

        if (episodeId == null || episodeId.trim().isEmpty()) {
            if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
                noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
            }
            String[] activeLocal = findActiveEpisodeOfCareDetailLocal(noRkmMedis, kodeEpisode, tglRegistrasi);
            if (activeLocal != null) {
                episodeId = activeLocal[0];
            }
        }

        if ((episodeId == null || episodeId.trim().isEmpty()) && idPasien != null && !idPasien.trim().isEmpty()) {
            String[] activeSS = findActiveEpisodeOfCareSatuSehat(idPasien, kodeEpisode, tglRegistrasi);
            if (activeSS != null) {
                episodeId = activeSS[0];
            }
        }

        if (episodeId == null || episodeId.trim().isEmpty()) {
            return "Tidak ditemukan EpisodeOfCare " + kodeEpisode + " aktif untuk pasien ini";
        }

        if (isEpisodeAlreadyClosed(episodeId, noRawat)) {
            return "ALREADY_CLOSED:" + episodeId;
        }

        boolean sukses = patchCloseEpisodeOfCare(episodeId, noRawat, statusTutup);
        if (sukses) {
            return "OK:" + episodeId;
        } else {
            return "Gagal mengirim PATCH penutupan EpisodeOfCare " + episodeId;
        }
    }

    public String tutupEpisodeKehamilanIbu(String noRawat, String noRkmMedis, String idPasienIbu, String tglRegistrasi) {
        return tutupEpisodeByTipe(noRawat, "ANC", noRkmMedis, idPasienIbu, tglRegistrasi, "finished");
    }

    public int hitungUrutanKunjunganAngka(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai) {
        return hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai, null, null);
    }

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

    public String hitungUrutanKunjunganANC(String noRawat, String idEpisodeOfCare, String noRkmMedis, String tglMulai) {
        return getKodeKunjunganFhir(noRawat, "ANC", noRkmMedis, tglMulai);
    }

    public String getTipeEpisodeObgyn(String noRawat, String noRkmMedis, String tglRegistrasi, String nmPoli) {
        return isKunjunganPNC(noRawat, noRkmMedis, tglRegistrasi, nmPoli) ? "PNC" : "ANC";
    }

    public String getOrCreateEpisodeOfCareObgyn(String noRawat, String noRkmMedis, String idPasienIbu, String namaIbu, String tglStartIso, String nmPoli) {
        String tglSub = (tglStartIso != null && tglStartIso.length() >= 10) ? tglStartIso.substring(0, 10) : "";
        String tipe = getTipeEpisodeObgyn(noRawat, noRkmMedis, tglSub, nmPoli);
        if ("PNC".equalsIgnoreCase(tipe)) {
            return getOrCreateEpisodeOfCarePNC(noRawat, idPasienIbu, namaIbu, tglStartIso);
        }
        return getOrCreateEpisodeOfCareANC(noRawat, idPasienIbu, namaIbu, tglStartIso);
    }

    public String formatUrutanKunjunganTeks(String kodeEpisode, int ke) {
        if (kodeEpisode == null || kodeEpisode.trim().isEmpty()) kodeEpisode = "ANC";
        if (kodeEpisode.equalsIgnoreCase("ANC")) {
            if (ke == 1) return "Ke-1 (K1A)";
            return "Ke-" + ke + " (K" + ke + ")";
        } else if (kodeEpisode.equalsIgnoreCase("NEO") || kodeEpisode.equalsIgnoreCase("Neonate")) {
            return "Ke-" + ke + " (KN" + ke + ")";
        } else if (kodeEpisode.equalsIgnoreCase("PNC")) {
            return "Ke-" + ke + " (KF" + ke + ")";
        }
        return "Ke-" + ke;
    }

    public String hitungUrutanKunjunganTeks(String noRawat, String kodeEpisode, String noRkmMedis, String tglMulai) {
        int ke = hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai);
        return formatUrutanKunjunganTeks(kodeEpisode, ke);
    }

    public BatchContext createBatchContext(Connection conn) {
        return new BatchContext(this, conn);
    }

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

    private static String formatTanggalKontrolIndo(String rawDate) {
        if (rawDate == null) return "";
        String d = rawDate.trim();
        if (d.length() < 10 || d.startsWith("0000-00-00")) return "";
        String ymd = d.substring(0, 10);
        try {
            return LocalDate.parse(ymd).format(DateTimeFormatter.ofPattern("dd MMMM yyyy", new Locale("id", "ID")));
        } catch (Exception e) {
            return ymd;
        }
    }

    private static String buildKontrolText(String tglYmd, String poliAtauKet, String labelSurat, String noSurat) {
        String tglIndo = formatTanggalKontrolIndo(tglYmd);
        if (tglIndo.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("Anjuran dokter untuk pulang dan kontrol kembali tanggal ").append(tglIndo);
        String tujuan = poliAtauKet == null ? "" : poliAtauKet.trim();
        if (!tujuan.isEmpty() && !"-".equals(tujuan)) {
            sb.append(" ke ").append(tujuan);
        }
        String nomor = noSurat == null ? "" : noSurat.trim();
        if (!nomor.isEmpty() && !"-".equals(nomor)) {
            sb.append(" (").append(labelSurat).append(": ").append(nomor).append(")");
        }
        return sb.toString();
    }

    private static String queryKontrolSurat(Connection kon, String sql, String param1, String tglAwal, String tglAkhir, String labelSurat) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, param1);
            if (tglAwal != null) {
                ps.setString(2, tglAwal);
                ps.setString(3, tglAkhir);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return buildKontrolText(rs.getString(1), rs.getString(2), labelSurat, rs.getString(3));
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static final class KontrolDetail {
        public final String tglKontrol;
        public final String poliAtauKet;
        public final String noSurat;
        public final String sumber;
        public final String text;

        KontrolDetail(String tglKontrol, String poliAtauKet, String noSurat, String sumber, String text) {
            this.tglKontrol = tglKontrol;
            this.poliAtauKet = poliAtauKet;
            this.noSurat = noSurat;
            this.sumber = sumber;
            this.text = text;
        }
    }

    private static KontrolDetail queryKontrolDetail(
            Connection kon, String sql, String param1, String tglAwal, String tglAkhir, String labelSurat, String sumber) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, param1);
            if (tglAwal != null) {
                ps.setString(2, tglAwal);
                ps.setString(3, tglAkhir);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String tgl = rs.getString(1) == null ? "" : rs.getString(1).trim();
                    String poli = rs.getString(2) == null ? "" : rs.getString(2).trim();
                    String nomor = rs.getString(3) == null ? "" : rs.getString(3).trim();
                    String txt = buildKontrolText(tgl, poli, labelSurat, nomor);
                    if (!txt.isEmpty()) {
                        String ymd = tgl.length() >= 10 ? tgl.substring(0, 10) : tgl;
                        return new KontrolDetail(ymd, poli, nomor, sumber, txt);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Resolusi detail rencana kontrol kembali dari Surat Kontrol BPJS, Resume Ranap, SKDP, Surat Kontrol Umum, atau Booking. */
    public static KontrolDetail resolveRencanaKontrolDetail(Connection kon, String noRawat, String noRm, boolean isRanap) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return null;
        String nr = noRawat.trim();
        String rm = noRm == null ? "" : noRm.trim();
        String tglReg = "";
        String sttsReg = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select no_rkm_medis, ifnull(tgl_registrasi,'') tgl, ifnull(stts,'') stts from reg_periksa where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (rm.isEmpty()) rm = rs.getString("no_rkm_medis") == null ? "" : rs.getString("no_rkm_medis").trim();
                    tglReg = rs.getString("tgl").trim();
                    sttsReg = rs.getString("stts").trim();
                }
            }
        } catch (Exception ignored) {}
        if ("Dirujuk".equalsIgnoreCase(sttsReg) || "Batal".equalsIgnoreCase(sttsReg)
                || "Pulang Paksa".equalsIgnoreCase(sttsReg) || "Meninggal".equalsIgnoreCase(sttsReg)) {
            return null;
        }

        String tglAwal = (tglReg.length() >= 10 && !tglReg.startsWith("0000")) ? tglReg.substring(0, 10) : LocalDate.now().toString();
        String tglAkhir = tglAwal;
        if (isRanap) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select min(tgl_masuk) awal, max(case when tgl_keluar is not null and tgl_keluar<>'0000-00-00' then tgl_keluar else null end) akhir "
                    + "from kamar_inap where no_rawat=?")) {
                ps.setString(1, nr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String awal = rs.getString("awal");
                        String akhir = rs.getString("akhir");
                        if (awal != null && awal.length() >= 10 && !awal.startsWith("0000") && awal.substring(0, 10).compareTo(tglAwal) < 0) {
                            tglAwal = awal.substring(0, 10);
                        }
                        if (akhir != null && akhir.length() >= 10 && !akhir.startsWith("0000")) {
                            tglAkhir = akhir.substring(0, 10);
                        } else {
                            tglAkhir = LocalDate.now().toString();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        if (tglAkhir.compareTo(tglAwal) < 0) tglAkhir = tglAwal;

        KontrolDetail kd = queryKontrolDetail(kon,
                "select bsk.tgl_rencana, ifnull(bsk.nm_poli_bpjs,''), bsk.no_surat "
                + "from bridging_surat_kontrol_bpjs bsk inner join bridging_sep bs on bs.no_sep=bsk.no_sep "
                + "where bs.no_rawat=? and bsk.tgl_rencana is not null and bsk.tgl_rencana<>'0000-00-00' "
                + "order by bsk.tgl_surat desc, bsk.tgl_rencana desc limit 1",
                nr, null, null, "No. Surat Kontrol", "bridging_surat_kontrol_bpjs");
        if (kd != null) return kd;

        if (isRanap) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select date(kontrol), ifnull(ket_dilanjutkan,'') from resume_pasien_ranap "
                    + "where no_rawat=? and dilanjutkan='Kembali Ke RS' and kontrol is not null "
                    + "and date(kontrol)<>'0000-00-00' and date(kontrol)>=? limit 1")) {
                ps.setString(1, nr);
                ps.setString(2, tglAwal);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String tgl = rs.getString(1) == null ? "" : rs.getString(1).trim();
                        String ket = rs.getString(2) == null ? "" : rs.getString(2).trim();
                        String txt = buildKontrolText(tgl, ket, "", "");
                        if (!txt.isEmpty()) {
                            String ymd = tgl.length() >= 10 ? tgl.substring(0, 10) : tgl;
                            return new KontrolDetail(ymd, ket, "", "resume_pasien_ranap", txt);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        if (rm.isEmpty()) return null;

        kd = queryKontrolDetail(kon,
                "select date(tanggal_datang), '', no_antrian from skdp_bpjs "
                + "where no_rkm_medis=? and status<>'Batal Periksa' "
                + "and date(tanggal_rujukan) between ? and ? and date(tanggal_datang)>date(tanggal_rujukan) "
                + "order by tanggal_rujukan desc, no_antrian desc limit 1",
                rm, tglAwal, tglAkhir, "No. SKDP", "skdp_bpjs");
        if (kd != null) return kd;

        kd = queryKontrolDetail(kon,
                "select date(tanggal_datang), '', no_surat from surat_kontrol_umum "
                + "where no_rkm_medis=? and status<>'Batal Periksa' "
                + "and date(tanggal_rujukan) between ? and ? and date(tanggal_datang)>date(tanggal_rujukan) "
                + "order by tanggal_rujukan desc, no_antrian desc limit 1",
                rm, tglAwal, tglAkhir, "No. Surat Kontrol", "surat_kontrol_umum");
        if (kd != null) return kd;

        return queryKontrolDetail(kon,
                "select br.tanggal_periksa, ifnull(pl.nm_poli,''), '' from booking_registrasi br "
                + "left join poliklinik pl on pl.kd_poli=br.kd_poli "
                + "where br.no_rkm_medis=? and br.status<>'Batal' "
                + "and br.tanggal_booking between ? and ? and br.tanggal_periksa>br.tanggal_booking "
                + "order by br.tanggal_periksa asc limit 1",
                rm, tglAwal, tglAkhir, "", "booking_registrasi");
    }

    /** Resolusi teks anjuran pulang + rencana kontrol kembali dari Surat Kontrol BPJS, Resume Ranap, SKDP, Surat Kontrol Umum, atau Booking. */
    public static String resolveRencanaKontrolText(Connection kon, String noRawat, String noRm, boolean isRanap) {
        KontrolDetail kd = resolveRencanaKontrolDetail(kon, noRawat, noRm, isRanap);
        return kd != null ? kd.text : "";
    }

    public static String buildEncounterLengthJson(String startIso, String endIso) {
        if (startIso == null || endIso == null || startIso.trim().isEmpty() || endIso.trim().isEmpty()) {
            return "";
        }
        try {
            OffsetDateTime s = OffsetDateTime.parse(startIso.trim());
            OffsetDateTime e = OffsetDateTime.parse(endIso.trim());
            long mins = ChronoUnit.MINUTES.between(s, e);
            if (mins < 1) mins = 1;
            return ",\"length\":{\"value\":" + mins + ",\"unit\":\"min\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"min\"}";
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String escJson(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static String buildEncounterExtensionsJson(
            Connection kon, String noRawat, String kdPoli, String episodeId, String hint) {
        String sttsDaftar = "", statusPoli = "", noRm = "", tglReg = "";
        if (kon != null && noRawat != null && !noRawat.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select ifnull(stts_daftar,'') stts_daftar, ifnull(status_poli,'') status_poli, "
                    + "ifnull(no_rkm_medis,'') no_rkm_medis, ifnull(tgl_registrasi,'') tgl_registrasi "
                    + "from reg_periksa where no_rawat=? limit 1")) {
                ps.setString(1, noRawat.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        sttsDaftar = rs.getString("stts_daftar").trim();
                        statusPoli = rs.getString("status_poli").trim();
                        noRm = rs.getString("no_rkm_medis").trim();
                        tglReg = rs.getString("tgl_registrasi").trim();
                    }
                }
            } catch (Exception ignored) {}
        }

        String toFacility = "Lama".equalsIgnoreCase(sttsDaftar) ? "returning" : "new";
        String toSpecialty = "Lama".equalsIgnoreCase(statusPoli) ? "returning" : "new";
        String toEpisode = resolveEncounterToEpisode(kon, noRawat, noRm, tglReg, episodeId, hint);

        String idHs = "";
        if (kon != null && kdPoli != null && !kdPoli.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select ifnull(id_healthcareservice,'') from satu_sehat_mapping_healthcareservice where kd_poli=? limit 1")) {
                ps.setString(1, kdPoli.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idHs = rs.getString(1) == null ? "" : rs.getString(1).trim();
                }
            } catch (Exception ignored) {}
        }

        return ",\"extension\":["
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToFacility\",\"valueCode\":\"" + toFacility + "\"},"
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToSpecialty\",\"valueCode\":\"" + toSpecialty + "\"},"
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToEpisode\",\"valueCode\":\"" + toEpisode + "\"}"
                + (idHs.isEmpty() ? "" : ",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/HealthcareService\",\"valueReference\":{\"reference\":\"HealthcareService/" + escJson(idHs) + "\"}}")
                + "]";
    }

    private static String resolveEncounterToEpisode(
            Connection kon, String noRawat, String noRm, String tglReg, String episodeId, String hint) {
        if (hint != null && ("new".equalsIgnoreCase(hint.trim()) || "returning".equalsIgnoreCase(hint.trim()))) {
            return hint.trim().toLowerCase();
        }
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "new";
        String nr = noRawat.trim();

        try (PreparedStatement ps = kon.prepareStatement(
                "select status_penyakit from diagnosa_pasien where no_rawat=? and status_penyakit is not null order by prioritas asc limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String sp = rs.getString(1);
                    if ("Lama".equalsIgnoreCase(sp)) return "returning";
                    if ("Baru".equalsIgnoreCase(sp)) return "new";
                }
            }
        } catch (Exception ignored) {}

        try (PreparedStatement ps = kon.prepareStatement(
                "select tujuankunjungan, ifnull(noskdp,'') noskdp from bridging_sep where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if ("2".equals(rs.getString("tujuankunjungan")) || !rs.getString("noskdp").trim().isEmpty()) {
                        return "returning";
                    }
                }
            }
        } catch (Exception ignored) {}

        try (PreparedStatement ps = kon.prepareStatement(
                "select jeniskunjungan from referensi_mobilejkn_bpjs where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString(1) != null && rs.getString(1).startsWith("3")) {
                    return "returning";
                }
            }
        } catch (Exception ignored) {}

        if (noRm != null && !noRm.isEmpty() && tglReg != null && tglReg.length() >= 10) {
            String ymd = tglReg.substring(0, 10);
            try (PreparedStatement ps = kon.prepareStatement(
                    "select 1 from skdp_bpjs where no_rkm_medis=? and date(tanggal_datang)=? and status<>'Batal Periksa' limit 1")) {
                ps.setString(1, noRm);
                ps.setString(2, ymd);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return "returning";
                }
            } catch (Exception ignored) {}
            try (PreparedStatement ps = kon.prepareStatement(
                    "select 1 from surat_kontrol_umum where no_rkm_medis=? and date(tanggal_datang)=? and status<>'Batal Periksa' limit 1")) {
                ps.setString(1, noRm);
                ps.setString(2, ymd);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return "returning";
                }
            } catch (Exception ignored) {}
        }

        if (episodeId != null && !episodeId.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select count(distinct no_rawat) from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat<>?")) {
                ps.setString(1, episodeId.trim());
                ps.setString(2, nr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) return "returning";
                }
            } catch (Exception ignored) {}
        }
        return "new";
    }

    public static String resolveChiefComplaintText(Connection kon, String noRawat) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "";
        String nr = noRawat.trim();
        String[] queries = {
            "select keluhan from pemeriksaan_ralan where no_rawat=? and ifnull(keluhan,'')<>'' order by tgl_perawatan desc, jam_rawat desc limit 1",
            "select keluhan from pemeriksaan_ranap where no_rawat=? and ifnull(keluhan,'')<>'' order by tgl_perawatan desc, jam_rawat desc limit 1",
            "select keluhan_utama from resume_pasien where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1",
            "select keluhan_utama from resume_pasien_ranap where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1",
            "select keluhan_utama from data_triase_igd where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1"
        };
        for (String sql : queries) {
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, nr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String val = rs.getString(1);
                        if (val != null && !val.trim().isEmpty() && !"-".equals(val.trim())) {
                            return val.replace('\r', ' ').replace('\n', ' ').trim();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return "";
    }
}
