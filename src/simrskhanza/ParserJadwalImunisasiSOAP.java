package simrskhanza;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Frame;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/**
 * Parser Cerdas Deteksi Rencana/Jadwal Imunisasi dari Kolom P (Plan/RTL) SOAP DPJP
 * RSIA ESTO EBHU
 */
public class ParserJadwalImunisasiSOAP {

    public static class HasilDeteksi {
        public String noRawat = "";
        public String tglPerawatan = "";
        public String jamRawat = "";
        public String asalSOAP = "Rawat Jalan";
        public String teksAsliPlan = "";
        public String kdDokter = "";
        public String nmDokter = "";
        public String nipDokter = "";
        // Penulis SOAP (bisa dokter, bisa perawat/bidan)
        public String nmPenulis = "";
        public boolean penulisDokter = false;

        // Hasil Deteksi
        public String kodeVaksin = "";
        public String namaVaksin = "";
        public String dosis = "1";
        public String estimasiTanggalJadwal = "";
        public String keteranganDosis = "";
        // Teks SOAP mencatat vaksin ini SUDAH diberikan (ada rute/lokasi/volume/no. lot), bukan rencana
        public boolean sudahDiberikan = false;

        // Posisi kata kunci vaksin di teks (dipakai internal parser)
        int posMulai = -1;
        int posAkhir = -1;
        boolean dosisTertulis = false;
        String segmen = "";

        public String getRingkasanHtml() {
            StringBuilder sb = new StringBuilder();
            sb.append("<html><body style='font-family:sans-serif;'>");
            sb.append("<table cellpadding='2' cellspacing='0'>");
            sb.append("<tr><td><b>Asal SOAP</b></td><td>: ").append(asalSOAP).append(" (Tgl: ").append(tglPerawatan).append(")</td></tr>");
            sb.append("<tr><td><b>Dokter DPJP</b></td><td>: ").append(nmDokter.isEmpty() ? "-" : nmDokter).append("</td></tr>");
            sb.append("<tr><td valign='top'><b>Teks Plan (P)</b></td><td>: <i>\"").append(teksAsliPlan).append("\"</i></td></tr>");
            sb.append("<tr><td colspan='2'><hr></td></tr>");
            sb.append("<tr><td><b>Vaksin Terdeteksi</b></td><td>: <span style='color:blue;font-weight:bold;'>").append(namaVaksin).append(" (Kode: ").append(kodeVaksin).append(")</span></td></tr>");
            sb.append("<tr><td><b>Dosis / Seri</b></td><td>: <b>").append(dosis).append("</b> ").append(keteranganDosis.isEmpty() ? "" : "(" + keteranganDosis + ")").append("</td></tr>");
            sb.append("<tr><td><b>Estimasi Jadwal</b></td><td>: <span style='color:green;font-weight:bold;'>").append(estimasiTanggalJadwal.isEmpty() ? "Tidak tertera tanggal pasti" : estimasiTanggalJadwal).append("</span></td></tr>");
            sb.append("</table></body></html>");
            return sb.toString();
        }
    }

    // Pemetaan nama/singkatan bulan Indonesia ke angka 1-12
    private static final Map<String, Integer> MAP_BULAN = new HashMap<String, Integer>() {{
        put("jan", 1); put("januari", 1); put("january", 1);
        put("feb", 2); put("februari", 2); put("february", 2); put("peb", 2); put("pebruari", 2);
        put("mar", 3); put("maret", 3); put("march", 3);
        put("apr", 4); put("april", 4);
        put("mei", 5); put("may", 5);
        put("jun", 6); put("juni", 6); put("june", 6);
        put("jul", 7); put("juli", 7); put("july", 7);
        put("agu", 8); put("ags", 8); put("agus", 8); put("agust", 8); put("agustus", 8); put("aug", 8); put("august", 8);
        put("sep", 9); put("sept", 9); put("september", 9);
        put("ok", 10); put("okt", 10); put("oktober", 10); put("oct", 10); put("october", 10);
        put("nov", 11); put("nop", 11); put("november", 11); put("nopember", 11);
        put("des", 12); put("dec", 12); put("desember", 12); put("december", 12);
    }};

    // Alias vaksin umum -> nama master_imunisasi yang dicari (urut prioritas, dicocokkan persis dulu)
    private static final Map<String, String[]> ALIAS_VAKSIN = new LinkedHashMap<String, String[]>() {{
        String[] hepB = {"hepatitis b", "hepatitis", "hb0", "hb 0"};
        put("hepatitis b", hepB);
        put("hep b", hepB);
        put("hep.b", hepB);
        put("hb0", hepB);
        put("hb 0", hepB);
        put("hb-0", hepB);
        put("hbo", hepB);
        put("engerix", hepB);
        String[] dpt = {"dpt-hb-hib", "dpt hb hib", "dpt"};
        put("pentabio", dpt);
        put("hexaxim", dpt);
        put("infanrix", dpt);
        put("dpt-hb-hib", dpt);
        put("dpt hb hib", dpt);
        put("penta", dpt);
        put("hexa", dpt);
        put("hexacim", dpt);
        put("hexyon", dpt);
        String[] polio = {"polio", "opv", "ipv"};
        put("opv", polio);
        put("ipv", polio);
        put("bopv", polio);
        String[] campak = {"campak", "mr", "campak rubella", "campak-rubella"};
        put("campak-rubella", campak);
        put("campak rubella", campak);
        put("mr", campak);
        put("measles", campak);
        String[] ipd = {"ipd", "pcv", "pneumokokus"};
        put("pneumokokus", ipd);
        put("pcv", ipd);
        put("pneumococcal", ipd);
        put("prevenar", ipd);
        put("synflorix", ipd);
        put("vaxneuvance", ipd);
        String[] rota = {"rotavirus", "rota"};
        put("rotarix", rota);
        put("rotateq", rota);
        put("rota", rota);
        String[] cacar = {"cacar air", "varisela", "varicella"};
        put("varisela", cacar);
        put("varicella", cacar);
        put("cacar", cacar);
        String[] tifoid = {"thypoid", "tifoid", "typhoid"};
        put("tifoid", tifoid);
        put("typhoid", tifoid);
        String[] hepA = {"hepatitis a"};
        put("havrix", hepA);
        put("avaxim", hepA);
        String[] flu = {"influenza"};
        put("fluarix", flu);
        put("vaxigrip", flu);
        put("influvac", flu);
        put("hep a", new String[]{"hepatitis a"});
        put("hep.a", new String[]{"hepatitis a"});
    }};

    // Kata kunci yang PASTI vaksin. Kata kunci lain (hepatitis, campak, polio, influenza, tifoid, mr, dll)
    // juga lazim ditulis sebagai diagnosis/penyakit, jadi baru dianggap rencana imunisasi bila teks
    // memuat kata isyarat imunisasi (imunisasi/vaksin/booster/dosis).
    private static final Set<String> KATA_PASTI_VAKSIN = new HashSet<>(Arrays.asList(
        "bcg", "dpt", "dpt-hb-hib", "dpt hb hib", "pentabio", "penta", "hexaxim", "hexa", "infanrix",
        "pcv", "opv", "ipv", "bopv", "mmr", "rotarix", "rotateq", "hib", "hpv",
        "hexacim", "hexyon", "havrix", "avaxim", "fluarix", "vaxigrip", "influvac", "prevenar", "synflorix", "vaxneuvance", "engerix"
    ));

    private static final Pattern PATTERN_ISYARAT_IMUNISASI = Pattern.compile("imunis|vaksin|vaccin|booster|dosis");

    // Kata kunci penyaring SQL (hanya menyaring baris SOAP kandidat, keputusan akhir tetap oleh parser)
    private static final String[] KATA_SARING_SQL = {
        "imunis", "vaksin", "vaccin", "booster", "dosis", "bcg", "dpt", "penta", "hexa", "infanrix",
        "pcv", "opv", "ipv", "mmr", "rotarix", "rotateq", "hib", "hpv",
        "hexyon", "havrix", "avaxim", "fluarix", "vaxigrip", "influvac", "prevenar", "synflorix", "vaxneuvance", "engerix"
    };

    /** Klausa WHERE penyaring baris SOAP kandidat untuk kolom rtl/instruksi (konstanta, aman disambung ke SQL). */
    public static String klausaSaringSql(String kolomRtl, String kolomInstruksi) {
        StringBuilder sb = new StringBuilder("(");
        for (String k : KATA_SARING_SQL) {
            sb.append(kolomRtl).append(" LIKE '%").append(k).append("%' OR ");
        }
        sb.append(kolomInstruksi).append(" LIKE '%imunis%' OR ").append(kolomInstruksi).append(" LIKE '%vaksin%')");
        return sb.toString();
    }

    // Ciri catatan PEMBERIAN (bukan rencana): rute, lokasi suntik, volume, nomor lot
    private static final Pattern PATTERN_CIRI_PEMBERIAN = Pattern.compile(
        "(?<![a-z0-9])(?:im|sc|ic|id|iv)(?![a-z0-9])"
        + "|paha|lengan|deltoid|gluteus|bokong|anterolateral"
        + "|\\d+(?:[.,]\\d+)?\\s*(?:cc|ml|tetes|tts)(?![a-z])"
        + "|(?<![a-z])(?:lot|batch|exp)(?![a-z])"
        + "|(?<![a-z0-9])(?=[a-z0-9]*[0-9])(?=[a-z0-9]*[a-z])[a-z0-9]{6,}(?![a-z0-9])");
    private static final Pattern PATTERN_RUTE_SEBELUM = Pattern.compile("(?<![a-z0-9])(?:im|sc|ic|id)\\s*$");
    private static final Pattern PATTERN_KATA_RENCANA = Pattern.compile(
        "lagi|selanjutnya|berikutnya|jadwal|kontrol|rencana|tgl|tanggal|bulan depan|minggu depan");

    // Tanggal teks: "2 ok 2026", "2 oktober", "15 nov 26", "3-nopember-2026"
    private static final Pattern PATTERN_TGL_TEKS = Pattern.compile(
        "(?i)(?<![0-9])(\\d{1,2})\\s*[\\s\\-/.]\\s*(jan(?:uari)?|feb(?:ruari)?|peb(?:ruari)?|mar(?:et)?|apr(?:il)?|mei|may|jun(?:i)?|jul(?:i)?|agu(?:st(?:us)?|s)?|ags|sep(?:t(?:ember)?)?|ok(?:t(?:ober)?)?|oct(?:ober)?|nov(?:ember)?|nop(?:ember)?|des(?:ember)?|dec(?:ember)?)(?![a-z])"
        + "(?:\\s*[\\-/.,]?\\s*((?:19|20)\\d{2}(?![0-9])|\\d{2}(?![0-9]|[.:]\\d)))?"
    );

    // Tanggal angka: "15-11-2026", "02/10/2026", "2.10.26"
    private static final Pattern PATTERN_TGL_ANGKA = Pattern.compile(
        "(?<![0-9])(\\d{1,2})[\\-/.](\\d{1,2})[\\-/.]((?:19|20)\\d{2}|\\d{2})(?![0-9])"
    );

    // Tanggal ISO: "2026-10-02"
    private static final Pattern PATTERN_TGL_ISO = Pattern.compile(
        "(?<![0-9])((?:19|20)\\d{2})-(\\d{1,2})-(\\d{1,2})(?![0-9])"
    );

    // Relatif: "1 bulan lagi", "2 minggu ke depan"
    private static final Pattern PATTERN_TGL_RELATIF = Pattern.compile(
        "(?i)(?<![0-9])(\\d{1,3})\\s*(hari|minggu|mgg|bulan|bln|tahun|thn)\\s*(?:lagi|ke\\s*depan|kedepan)"
    );

    private static final Pattern PATTERN_DOSIS_KATA = Pattern.compile(
        "(?<![a-z0-9])(?:dosis|seri|ke)\\s*-?\\s*([1-5])(?![0-9]|[.,][0-9])"
    );

    private static final Pattern PATTERN_DOSIS_SETELAH_VAKSIN = Pattern.compile(
        "^\\s*-?\\s*(?:oral\\s*)?([1-5])(?![0-9]|[.,][0-9])"
    );

    private static final Pattern PATTERN_PEMISAH = Pattern.compile("[,;|\\n]|\\.\\s");

    private static final Pattern PATTERN_PENYAMBUNG = Pattern.compile(
        "\\s*(?:(?:dosis|ke)?\\s*-?\\s*[1-5])?\\s*(?:\\+|&|/|dan|serta)\\s*"
    );

    private static final Map<String, Pattern> CACHE_POLA = new ConcurrentHashMap<>();

    private static Pattern polaKata(String kataLower) {
        Pattern p = CACHE_POLA.get(kataLower);
        if (p == null) {
            p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(kataLower) + "(?![a-z0-9])");
            CACHE_POLA.put(kataLower, p);
        }
        return p;
    }

    /**
     * Ambil master imunisasi (kode -> nama). Kolom "aktif" hanya ada bila patch DEV2 sudah dijalankan,
     * jadi bila query dengan filter aktif gagal, ulangi tanpa filter.
     */
    public static Map<String, String> ambilMasterImunisasi(Connection koneksi) {
        Map<String, String> masterImun = new LinkedHashMap<>();
        if (koneksi == null) return masterImun;
        String[] daftarSql = {
            "SELECT kode_imunisasi, nama_imunisasi FROM master_imunisasi WHERE aktif=1",
            "SELECT kode_imunisasi, nama_imunisasi FROM master_imunisasi"
        };
        for (String sql : daftarSql) {
            try (PreparedStatement psM = koneksi.prepareStatement(sql);
                 ResultSet rsM = psM.executeQuery()) {
                while (rsM.next()) {
                    if (rsM.getString("nama_imunisasi") != null && !rsM.getString("nama_imunisasi").trim().isEmpty()) {
                        masterImun.put(rsM.getString("kode_imunisasi"), rsM.getString("nama_imunisasi").trim());
                    }
                }
                return masterImun;
            } catch (Exception e) {
                masterImun.clear();
            }
        }
        System.out.println("Error ambil master_imunisasi");
        return masterImun;
    }

    /**
     * Cari dan deteksi rencana imunisasi dari SOAP pasien berdasarkan no_rkm_medis.
     * Hasil diurutkan dari SOAP terbaru (ralan & ranap digabung). Rencana yang vaksinnya
     * sudah diberikan pada/setelah tanggal SOAP tersebut tidak ikut dikembalikan.
     */
    public static List<HasilDeteksi> cariRencanaImunisasi(String noRkmMedis, Connection koneksi) {
        List<HasilDeteksi> hasilList = new ArrayList<>();
        if (noRkmMedis == null || noRkmMedis.trim().isEmpty() || koneksi == null) {
            return hasilList;
        }

        // 1. Ambil daftar master imunisasi dari database
        Map<String, String> masterImun = ambilMasterImunisasi(koneksi);
        if (masterImun.isEmpty()) return hasilList;

        // 2. Kata saring SQL = kata kunci tetap + nama master
        Set<String> kataSaring = new LinkedHashSet<>(Arrays.asList(KATA_SARING_SQL));
        for (String nm : masterImun.values()) kataSaring.add(nm.toLowerCase());
        StringBuilder saring = new StringBuilder();
        for (int i = 0; i < kataSaring.size(); i++) {
            saring.append(i == 0 ? "" : " OR ").append("pr.rtl LIKE ? OR pr.instruksi LIKE ?");
        }

        String kolom =
            "SELECT pr.no_rawat, pr.tgl_perawatan, pr.jam_rawat, pr.rtl, pr.instruksi, pr.nip, " +
            "d.kd_dokter AS kd_penulis_dokter, coalesce(d.nm_dokter, p.nama, pr.nip) AS nm_penulis, " +
            "coalesce(p.no_ktp, '') AS ktp_penulis, rp.kd_dokter AS kd_dpjp, " +
            "coalesce(d2.nm_dokter, '') AS nm_dpjp, coalesce(p2.no_ktp, '') AS ktp_dpjp, ";
        String join =
            "INNER JOIN reg_periksa rp ON rp.no_rawat=pr.no_rawat " +
            "LEFT JOIN dokter d ON d.kd_dokter=pr.nip " +
            "LEFT JOIN pegawai p ON p.nik=pr.nip " +
            "LEFT JOIN dokter d2 ON d2.kd_dokter=rp.kd_dokter " +
            "LEFT JOIN pegawai p2 ON p2.nik=rp.kd_dokter " +
            "WHERE rp.no_rkm_medis=? AND (" + saring + ") ";
        String sql =
            "(" + kolom + "'Rawat Jalan' AS asal FROM pemeriksaan_ralan pr " + join +
            "ORDER BY pr.tgl_perawatan DESC, pr.jam_rawat DESC LIMIT 15) " +
            "UNION ALL " +
            "(" + kolom + "'Rawat Inap' AS asal FROM pemeriksaan_ranap pr " + join +
            "ORDER BY pr.tgl_perawatan DESC, pr.jam_rawat DESC LIMIT 15) " +
            "ORDER BY tgl_perawatan DESC, jam_rawat DESC";

        Set<String> vaksinSudahDiambil = new HashSet<>();
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            for (int ulang = 0; ulang < 2; ulang++) {
                ps.setString(idx++, noRkmMedis);
                for (String k : kataSaring) {
                    ps.setString(idx++, "%" + k + "%");
                    ps.setString(idx++, "%" + k + "%");
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String rtl = rs.getString("rtl") != null ? rs.getString("rtl").trim() : "";
                    String inst = rs.getString("instruksi") != null ? rs.getString("instruksi").trim() : "";
                    String teks = rtl;
                    if (teks.isEmpty()) teks = inst;
                    else if (!inst.isEmpty()) teks = teks + " | " + inst;
                    if (teks.isEmpty()) continue;

                    String tglSoap = rs.getString("tgl_perawatan");
                    for (HasilDeteksi hd : parseSemuaVaksin(teks, tglSoap, noRkmMedis, masterImun, koneksi)) {
                        // Hanya rencana terbaru per vaksin yang dipakai
                        if (vaksinSudahDiambil.contains(hd.kodeVaksin)) continue;
                        vaksinSudahDiambil.add(hd.kodeVaksin);
                        // Rencana yang sudah dilaksanakan (imunisasi dicatat pada/setelah tgl SOAP) dilewati
                        if (cekSudahDiimunisasi(hd, noRkmMedis, tglSoap, rs.getString("jam_rawat"), koneksi)) continue;

                        hd.noRawat = rs.getString("no_rawat");
                        hd.tglPerawatan = tglSoap;
                        hd.jamRawat = rs.getString("jam_rawat");
                        hd.asalSOAP = rs.getString("asal");
                        hd.teksAsliPlan = teks;
                        hd.nmPenulis = rs.getString("nm_penulis") == null ? "" : rs.getString("nm_penulis");
                        String kdPenulisDokter = rs.getString("kd_penulis_dokter");
                        if (kdPenulisDokter != null && !kdPenulisDokter.isEmpty()) {
                            // SOAP ditulis dokter -> dokter itulah DPJP rencana
                            hd.penulisDokter = true;
                            hd.kdDokter = kdPenulisDokter;
                            hd.nmDokter = hd.nmPenulis;
                            hd.nipDokter = rs.getString("ktp_penulis");
                        } else if (rs.getString("nm_dpjp") != null && !rs.getString("nm_dpjp").isEmpty()) {
                            // SOAP ditulis perawat/bidan -> pakai dokter pada registrasi kunjungan tsb
                            hd.kdDokter = rs.getString("kd_dpjp");
                            hd.nmDokter = rs.getString("nm_dpjp");
                            hd.nipDokter = rs.getString("ktp_dpjp");
                        }
                        // Booster yang sudah tercatat tidak bisa disimpan ulang (PK riwayat_imunisasi)
                        if (hd.dosis.equals("Booster") && sudahAdaDosis(noRkmMedis, hd.kodeVaksin, "9", koneksi)) continue;
                        // Dosis tertulis yang ternyata sudah tercatat -> pakai dosis berikutnya dari riwayat
                        if (hd.dosisTertulis && !hd.dosis.equals("Booster")
                                && sudahAdaDosis(noRkmMedis, hd.kodeVaksin, hd.dosis, koneksi)) {
                            String tertulis = hd.dosis;
                            hd.dosis = hitungDosisBerikutnya(noRkmMedis, hd.kodeVaksin, koneksi);
                            hd.keteranganDosis = "Dosis " + tertulis + " sudah tercatat, lanjut dosis " + hd.dosis;
                        }
                        hasilList.add(hd);
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("cariRencanaImunisasi error: " + e);
        }
        // Rencana bertanggal paling awal di depan (form mengisi dari urutan pertama), tanpa tanggal di belakang
        hasilList.sort((a, b) -> kunciUrut(a).compareTo(kunciUrut(b)));
        return hasilList;
    }

    private static String kunciUrut(HasilDeteksi h) {
        String e = h.estimasiTanggalJadwal;
        if (e.length() >= 10 && e.charAt(2) == '-' && e.charAt(5) == '-') {
            return e.substring(6, 10) + "-" + e.substring(3, 5) + "-" + e.substring(0, 2);
        }
        return "9999-99-99";
    }

    /**
     * Parsing teks Plan SOAP untuk mendeteksi vaksin PERTAMA yang disebut, beserta dosis dan
     * estimasi tanggal jadwal (baik vaksin duluan maupun tanggal duluan).
     */
    public static HasilDeteksi parseTeksSoap(String teks, String tglSoap, String noRkmMedis, Map<String, String> masterImun, Connection koneksi) {
        List<HasilDeteksi> semua = parseSemuaVaksin(teks, tglSoap, noRkmMedis, masterImun, koneksi);
        return semua.isEmpty() ? null : semua.get(0);
    }

    /**
     * Parsing semua vaksin berbeda yang disebut dalam satu teks Plan, urut posisi di teks.
     * Contoh: "imunisasi BCG hari ini, polio 1 bulan lagi" -> [BCG, Polio (1 bulan lagi)].
     */
    public static List<HasilDeteksi> parseSemuaVaksin(String teks, String tglSoap, String noRkmMedis, Map<String, String> masterImun, Connection koneksi) {
        List<HasilDeteksi> hasil = new ArrayList<>();
        if (teks == null || teks.trim().isEmpty() || masterImun == null || masterImun.isEmpty()) return hasil;

        String teksLower = teks.toLowerCase();
        boolean adaIsyarat = PATTERN_ISYARAT_IMUNISASI.matcher(teksLower).find();

        // 1. Kumpulkan semua kemunculan nama master & alias beserta posisinya
        List<HasilDeteksi> kandidat = new ArrayList<>();
        for (Map.Entry<String, String> entry : masterImun.entrySet()) {
            tambahKandidat(kandidat, teksLower, entry.getValue().toLowerCase(), entry.getKey(), entry.getValue(), adaIsyarat);
        }
        for (Map.Entry<String, String[]> aliasEntry : ALIAS_VAKSIN.entrySet()) {
            String[] target = cariMasterAlias(aliasEntry.getValue(), masterImun);
            if (target != null) {
                tambahKandidat(kandidat, teksLower, aliasEntry.getKey(), target[0], target[1], adaIsyarat);
            }
        }
        if (kandidat.isEmpty()) return hasil;

        // Urut posisi; bila posisi sama, kata kunci terpanjang menang ("hepatitis b" > "hepatitis", "dpt-hb-hib" > "dpt")
        kandidat.sort((a, b) -> a.posMulai != b.posMulai ? a.posMulai - b.posMulai : (b.posAkhir - b.posMulai) - (a.posAkhir - a.posMulai));
        List<HasilDeteksi> terpilih = new ArrayList<>();
        int batas = -1;
        for (HasilDeteksi k : kandidat) {
            if (k.posMulai < batas) continue; // tumpang tindih dengan kata kunci sebelumnya
            batas = k.posAkhir;
            terpilih.add(k);
        }

        // 2. Kumpulkan semua tanggal di teks
        List<long[]> rentangTgl = new ArrayList<>();   // {mulai, akhir}
        List<String> nilaiTgl = new ArrayList<>();
        List<Boolean> relatifTgl = new ArrayList<>();
        Calendar calSoap = parseTanggalDb(tglSoap);
        kumpulkanTanggal(teksLower, calSoap, rentangTgl, nilaiTgl, relatifTgl);

        // Teks tanpa tanggal, untuk deteksi dosis (supaya "tgl 2 ok" tidak terbaca dosis 2)
        char[] tanpaTgl = teksLower.toCharArray();
        for (long[] r : rentangTgl) {
            for (int i = (int) r[0]; i < r[1]; i++) tanpaTgl[i] = ' ';
        }
        String teksTanpaTgl = new String(tanpaTgl);

        for (int i = 0; i < terpilih.size(); i++) {
            HasilDeteksi h = terpilih.get(i);
            int segMulai = i == 0 ? 0 : terpilih.get(i - 1).posAkhir;
            int segAkhir = i == terpilih.size() - 1 ? teksLower.length() : terpilih.get(i + 1).posMulai;

            // 3. Tanggal terdekat dengan nama vaksin di segmennya (tanggal pasti diutamakan)
            int terbaik = -1;
            long jarakTerbaik = Long.MAX_VALUE;
            for (int t = 0; t < rentangTgl.size(); t++) {
                long[] r = rentangTgl.get(t);
                if (r[0] < segMulai || r[1] > segAkhir) continue;
                long jarak;
                String antara;
                if (r[1] <= h.posMulai) {
                    jarak = h.posMulai - r[1];
                    antara = teksTanpaTgl.substring((int) r[1], h.posMulai);
                } else {
                    jarak = Math.max(0, r[0] - h.posAkhir);
                    antara = teksTanpaTgl.substring(Math.min(h.posAkhir, (int) r[0]), (int) r[0]);
                }
                // Tanggal yang dipisah koma/titik koma/"|" dari nama vaksin kemungkinan milik kalimat lain
                if (PATTERN_PEMISAH.matcher(antara).find()) jarak += 10000;
                if (relatifTgl.get(t)) jarak += 100000; // relatif hanya dipakai bila tidak ada tanggal pasti
                if (jarak < jarakTerbaik) {
                    jarakTerbaik = jarak;
                    terbaik = t;
                }
            }
            if (terbaik != -1) h.estimasiTanggalJadwal = nilaiTgl.get(terbaik);

            // 4. Dosis / Status Seri
            String seg = teksTanpaTgl.substring(segMulai, segAkhir);
            h.segmen = teksLower.substring(segMulai, segAkhir);
            if (seg.contains("booster")) {
                h.dosis = "Booster";
                h.keteranganDosis = "Booster";
            } else {
                String dosisTertulis = "";
                String setelah = teksTanpaTgl.substring(h.posAkhir, segAkhir);
                Matcher mSetelah = PATTERN_DOSIS_SETELAH_VAKSIN.matcher(setelah);
                if (mSetelah.find()) {
                    dosisTertulis = mSetelah.group(1);
                } else {
                    // Kata dosis/ke-N hanya dibaca bila menempel pada vaksin ini (sesudahnya, atau sebelumnya
                    // dalam kalimat yang sama); "Hexacim ke 3 ..., PCV" tidak boleh menjadikan PCV dosis 3
                    String sebelum = teksTanpaTgl.substring(segMulai, h.posMulai);
                    Matcher mPisah = PATTERN_PEMISAH.matcher(sebelum);
                    int mulaiKalimat = 0;
                    while (mPisah.find()) mulaiKalimat = mPisah.end();
                    Matcher mKata = PATTERN_DOSIS_KATA.matcher(setelah);
                    if (mKata.find()) dosisTertulis = mKata.group(1);
                    else {
                        mKata = PATTERN_DOSIS_KATA.matcher(sebelum.substring(mulaiKalimat));
                        if (mKata.find()) dosisTertulis = mKata.group(1);
                    }
                }
                if (!dosisTertulis.isEmpty()) {
                    h.dosis = dosisTertulis;
                    h.dosisTertulis = true;
                    h.keteranganDosis = "Dosis tertulis di SOAP";
                }
            }
            // Catatan pemberian: "Infanrix ke 1 im paha kanan A21LE695c", "Ic BCG lengan kanan 0.05 cc 0375MA062"
            String sesudahKalimat = teksLower.substring(h.posAkhir, Math.min(segAkhir, h.posAkhir + 150)).split("[;|\\n]")[0];
            String sebelumNama = teksLower.substring(Math.max(segMulai, h.posMulai - 6), h.posMulai);
            if ((PATTERN_CIRI_PEMBERIAN.matcher(sesudahKalimat).find() || PATTERN_RUTE_SEBELUM.matcher(sebelumNama).find())
                    && !PATTERN_KATA_RENCANA.matcher(sesudahKalimat).find()) {
                h.sudahDiberikan = true;
                h.keteranganDosis = "Tercatat diberikan di SOAP";
                // Dosis yang tidak tertulis pada catatan pemberian tidak boleh dikarang dari riwayat
                if (!h.dosisTertulis && !h.dosis.equals("Booster")) h.dosis = "-";
                // Tanggal pemberian = tanggal SOAP (tanggal lain di dekatnya biasanya kedaluwarsa vaksin)
                h.estimasiTanggalJadwal = calSoap != null ? formatTgl(calSoap) : "";
            } else if (!h.dosisTertulis && !h.dosis.equals("Booster")) {
                // Tidak tertulis -> hitung dari riwayat imunisasi pasien (skip bila koneksi null / batch mode)
                h.dosis = koneksi != null ? hitungDosisBerikutnya(noRkmMedis, h.kodeVaksin, koneksi) : "1";
                h.keteranganDosis = "Dosis lanjutan dari riwayat imunisasi";
            }
            hasil.add(h);
        }

        // 5. "Pentabio 1 + Polio 2 tgl 5-1-2027": vaksin tanpa tanggal yang disambung "+"/"dan"/"&"
        //    ke vaksin berikutnya ikut memakai tanggal vaksin berikutnya
        for (int i = hasil.size() - 2; i >= 0; i--) {
            HasilDeteksi h = hasil.get(i);
            HasilDeteksi berikut = hasil.get(i + 1);
            if (h.estimasiTanggalJadwal.isEmpty() && !berikut.estimasiTanggalJadwal.isEmpty()
                    && PATTERN_PENYAMBUNG.matcher(teksTanpaTgl.substring(h.posAkhir, berikut.posMulai)).matches()) {
                h.estimasiTanggalJadwal = berikut.estimasiTanggalJadwal;
            }
        }

        // 6. Vaksin yang sama disebut berulang ("DPT 1 hari ini, DPT 2 1 bulan lagi"):
        //    sebutan TERAKHIR yang menjadi rencana
        Map<String, HasilDeteksi> terakhir = new LinkedHashMap<>();
        for (HasilDeteksi h : hasil) {
            terakhir.remove(h.kodeVaksin);
            terakhir.put(h.kodeVaksin, h);
        }
        return new ArrayList<>(terakhir.values());
    }

    private static void tambahKandidat(List<HasilDeteksi> kandidat, String teksLower, String kata, String kode, String nama, boolean adaIsyarat) {
        if (kata.isEmpty()) return;
        if (!adaIsyarat && !KATA_PASTI_VAKSIN.contains(kata)) return;
        Matcher m = polaKata(kata).matcher(teksLower);
        while (m.find()) {
            HasilDeteksi h = new HasilDeteksi();
            h.kodeVaksin = kode;
            h.namaVaksin = nama;
            h.posMulai = m.start();
            h.posAkhir = m.end();
            kandidat.add(h);
        }
    }

    /** Cari {kode, nama} master untuk alias: cocok persis dulu, lalu nama yang memuat kata target (terpendek). */
    private static String[] cariMasterAlias(String[] daftarTarget, Map<String, String> masterImun) {
        for (String target : daftarTarget) {
            for (Map.Entry<String, String> m : masterImun.entrySet()) {
                if (m.getValue().equalsIgnoreCase(target)) return new String[]{m.getKey(), m.getValue()};
            }
        }
        for (String target : daftarTarget) {
            String[] terbaik = null;
            for (Map.Entry<String, String> m : masterImun.entrySet()) {
                if (polaKata(target).matcher(m.getValue().toLowerCase()).find()
                        && (terbaik == null || m.getValue().length() < terbaik[1].length())) {
                    terbaik = new String[]{m.getKey(), m.getValue()};
                }
            }
            if (terbaik != null) return terbaik;
        }
        return null;
    }

    private static Calendar parseTanggalDb(String tgl) {
        if (tgl == null || tgl.length() < 10) return null;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
            sdf.setLenient(false);
            Calendar c = Calendar.getInstance();
            c.setTime(sdf.parse(tgl.substring(0, 10)));
            return c;
        } catch (Exception e) {
            return null;
        }
    }

    /** Validasi tanggal kalender (31 Februari ditolak). Mengembalikan null bila tidak valid. */
    private static Calendar buatTanggal(int hari, int bulan, int tahun) {
        if (tahun < 2000 || tahun > 2100 || bulan < 1 || bulan > 12 || hari < 1 || hari > 31) return null;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.setLenient(false);
        c.set(tahun, bulan - 1, hari);
        try {
            c.getTimeInMillis();
            return c;
        } catch (Exception e) {
            return null;
        }
    }

    private static String formatTgl(Calendar c) {
        return new SimpleDateFormat("dd-MM-yyyy").format(c.getTime());
    }

    private static void kumpulkanTanggal(String teks, Calendar calSoap, List<long[]> rentang, List<String> nilai, List<Boolean> relatif) {
        Calendar acuan = calSoap != null ? calSoap : Calendar.getInstance();
        int tahunAcuan = acuan.get(Calendar.YEAR);

        // Pola 1: tanggal teks
        Matcher mTeks = PATTERN_TGL_TEKS.matcher(teks);
        while (mTeks.find()) {
            Integer bln = MAP_BULAN.get(mTeks.group(2).toLowerCase());
            if (bln == null) continue;
            int hari = Integer.parseInt(mTeks.group(1));
            int akhir = mTeks.end();
            int thn = mTeks.group(3) == null ? 0 : Integer.parseInt(mTeks.group(3));
            if (thn > 0 && thn < 100) {
                // Tahun 2 digit yang tidak masuk akal ("2 okt 12 bulan") bukan tahun
                thn += 2000;
                if (thn < tahunAcuan - 1 || thn > tahunAcuan + 5) {
                    thn = 0;
                    akhir = mTeks.end(2);
                }
            }
            Calendar c;
            if (thn > 0) {
                c = buatTanggal(hari, bln, thn);
            } else {
                // Tahun tidak ditulis -> tahun SOAP; bila jatuh sebelum tanggal SOAP berarti tahun berikutnya
                c = buatTanggal(hari, bln, tahunAcuan);
                if (c != null && calSoap != null && c.before(calSoap)) c = buatTanggal(hari, bln, tahunAcuan + 1);
            }
            if (c == null) continue;
            rentang.add(new long[]{mTeks.start(), akhir});
            nilai.add(formatTgl(c));
            relatif.add(false);
        }

        // Pola 2: tanggal angka dd-MM-yyyy
        Matcher mAngka = PATTERN_TGL_ANGKA.matcher(teks);
        while (mAngka.find()) {
            int thn = Integer.parseInt(mAngka.group(3));
            if (thn < 100) thn += 2000;
            Calendar c = buatTanggal(Integer.parseInt(mAngka.group(1)), Integer.parseInt(mAngka.group(2)), thn);
            if (c == null || tumpangTindih(rentang, mAngka.start(), mAngka.end())) continue;
            rentang.add(new long[]{mAngka.start(), mAngka.end()});
            nilai.add(formatTgl(c));
            relatif.add(false);
        }

        // Pola 3: tanggal ISO yyyy-MM-dd
        Matcher mIso = PATTERN_TGL_ISO.matcher(teks);
        while (mIso.find()) {
            Calendar c = buatTanggal(Integer.parseInt(mIso.group(3)), Integer.parseInt(mIso.group(2)), Integer.parseInt(mIso.group(1)));
            if (c == null || tumpangTindih(rentang, mIso.start(), mIso.end())) continue;
            rentang.add(new long[]{mIso.start(), mIso.end()});
            nilai.add(formatTgl(c));
            relatif.add(false);
        }

        // Pola 4: relatif terhadap tanggal SOAP (misal: "1 bulan lagi", "2 minggu lagi")
        if (calSoap != null) {
            Matcher mRel = PATTERN_TGL_RELATIF.matcher(teks.toLowerCase());
            while (mRel.find()) {
                if (tumpangTindih(rentang, mRel.start(), mRel.end())) continue;
                int jumlah = Integer.parseInt(mRel.group(1));
                String satuan = mRel.group(2);
                Calendar cal = (Calendar) calSoap.clone();
                if (satuan.equals("hari")) cal.add(Calendar.DAY_OF_YEAR, jumlah);
                else if (satuan.equals("minggu") || satuan.equals("mgg")) cal.add(Calendar.WEEK_OF_YEAR, jumlah);
                else if (satuan.equals("bulan") || satuan.equals("bln")) cal.add(Calendar.MONTH, jumlah);
                else cal.add(Calendar.YEAR, jumlah);
                rentang.add(new long[]{mRel.start(), mRel.end()});
                nilai.add(formatTgl(cal) + " (" + jumlah + " " + satuan + " lagi)");
                relatif.add(true);
            }
        }
    }

    private static boolean tumpangTindih(List<long[]> rentang, int mulai, int akhir) {
        for (long[] r : rentang) {
            if (mulai < r[1] && akhir > r[0]) return true;
        }
        return false;
    }

    /**
     * Hitung dosis berikutnya berdasarkan data terakhir di riwayat_imunisasi.
     * Dosis 1-5 disimpan apa adanya, Booster disimpan sebagai 9 (lihat simpanImunisasi).
     */
    public static String hitungDosisBerikutnya(String noRkmMedis, String kodeImunisasi, Connection koneksi) {
        if (noRkmMedis == null || noRkmMedis.isEmpty() || kodeImunisasi == null || kodeImunisasi.isEmpty() || koneksi == null) {
            return "1";
        }
        int maxDosis = 0;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT ifnull(MAX(no_imunisasi),0) FROM riwayat_imunisasi WHERE no_rkm_medis=? AND kode_imunisasi=? AND no_imunisasi BETWEEN 1 AND 5")) {
            ps.setString(1, noRkmMedis);
            ps.setString(2, kodeImunisasi);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) maxDosis = rs.getInt(1);
            }
        } catch (Exception e) {
            System.out.println("hitungDosisBerikutnya error: " + e);
        }
        return maxDosis >= 5 ? "Booster" : String.valueOf(maxDosis + 1);
    }

    private static boolean sudahAdaDosis(String noRkmMedis, String kodeImunisasi, String dosis, Connection koneksi) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT COUNT(*) FROM riwayat_imunisasi WHERE no_rkm_medis=? AND kode_imunisasi=? AND no_imunisasi=?")) {
            ps.setString(1, noRkmMedis);
            ps.setString(2, kodeImunisasi);
            ps.setInt(3, Integer.parseInt(dosis));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (Exception e) {
            System.out.println("sudahAdaDosis error: " + e);
            return false;
        }
    }

    /**
     * Vaksin dianggap sudah diberikan bila tercatat SETELAH tanggal SOAP, atau pada hari yang sama
     * dengan jam >= jam SOAP. Catatan di hari yang sama tapi SEBELUM jam SOAP hanya dihitung bila
     * rencananya memang untuk hari itu (bukan "selanjutnya"/"1 bulan lagi"/tanggal mendatang), supaya
     * "DPT 1 diberikan 09:30, SOAP 10:00: DPT 2 1 bulan lagi" tidak ikut tersembunyi.
     */
    public static boolean cekSudahDiimunisasi(HasilDeteksi hd, String noRkmMedis, String tglSoap, String jamSoap, Connection koneksi) {
        if (hd.sudahDiberikan) return true;
        if (tglSoap == null || tglSoap.length() < 10) return false;
        String tgl = tglSoap.substring(0, 10);
        // Dosis rencana yang tertulis ("DPT 2") hanya terpenuhi oleh dosis yang sama atau lebih tinggi;
        // DPT 1 yang diberikan sesudah SOAP tidak boleh menutup rencana DPT 2. Booster disimpan sebagai 9.
        int dosisMin = 0;
        if (hd.dosis.equals("Booster")) dosisMin = 9;
        else if (hd.dosisTertulis) {
            try { dosisMin = Integer.parseInt(hd.dosis); } catch (Exception e) { dosisMin = 0; }
        }
        boolean rencanaHariItu;
        if (hd.estimasiTanggalJadwal.length() >= 10) {
            String e = hd.estimasiTanggalJadwal;
            rencanaHariItu = (e.substring(6, 10) + "-" + e.substring(3, 5) + "-" + e.substring(0, 2)).compareTo(tgl) <= 0;
        } else {
            String seg = hd.segmen;
            rencanaHariItu = !(seg.contains("selanjutnya") || seg.contains("berikutnya")
                || seg.contains("lanjutan") || seg.contains("kontrol") || seg.contains("lagi"));
        }
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT no_imunisasi FROM riwayat_imunisasi WHERE no_rkm_medis=? AND kode_imunisasi=? AND " +
                "(tgl_imunisasi > ? OR (tgl_imunisasi = ? AND (? = 1 OR ifnull(jam_imunisasi,'23:59:59') >= ?))) " +
                "AND no_imunisasi >= ? ORDER BY tgl_imunisasi, jam_imunisasi LIMIT 1")) {
            ps.setString(1, noRkmMedis);
            ps.setString(2, hd.kodeVaksin);
            ps.setString(3, tgl);
            ps.setString(4, tgl);
            ps.setInt(5, rencanaHariItu ? 1 : 0);
            ps.setString(6, jamSoap == null || jamSoap.isEmpty() ? "00:00:00" : jamSoap);
            ps.setInt(7, dosisMin);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                // Sudah dilaksanakan: tampilkan dosis yang benar-benar tercatat (Booster disimpan 9)
                hd.dosis = rs.getInt(1) == 9 ? "Booster" : String.valueOf(rs.getInt(1));
                hd.keteranganDosis = "Sudah tercatat di riwayat imunisasi";
                return true;
            }
        } catch (Exception e) {
            System.out.println("cekSudahDiimunisasi error: " + e);
            return false;
        }
    }

    /** Record ringkas riwayat_imunisasi untuk preload batch (menghindari N+1 query). */
    public static class RiwayatImun {
        public String noRkmMedis = "";
        public String kodeImunisasi = "";
        public String namaImunisasi = "";
        public int noImunisasi = 0;
        public java.sql.Date tglImunisasi;
        public String tglImunisasiStr = "";
        public String jamImunisasi = "23:59:59";
        public String noLot = "";
        public String nmDokter = "-";
        public String noRawat = "";
    }

    /** Muat riwayat_imunisasi untuk sekumpulan no_rkm_medis dalam batch query (maks 500 per query). */
    public static Map<String, List<RiwayatImun>> muatRiwayatBatch(Collection<String> daftarRm, Connection koneksi) {
        Map<String, List<RiwayatImun>> hasil = new HashMap<>();
        if (daftarRm == null || daftarRm.isEmpty() || koneksi == null) return hasil;

        List<String> listRm = new ArrayList<>(new LinkedHashSet<>(daftarRm));
        final int BATCH = 500;
        for (int start = 0; start < listRm.size(); start += BATCH) {
            int end = Math.min(start + BATCH, listRm.size());
            StringBuilder placeholders = new StringBuilder();
            for (int i = start; i < end; i++) {
                if (i > start) placeholders.append(",");
                placeholders.append("?");
            }
            String sql =
                "SELECT ri.no_rkm_medis, ri.kode_imunisasi, coalesce(mi.nama_imunisasi, ri.kode_imunisasi) AS nama, " +
                "ri.no_imunisasi, ri.tgl_imunisasi, ifnull(ri.jam_imunisasi,'23:59:59') AS jam_imunisasi, " +
                "ri.no_lot, coalesce(ri.nm_dokter, '-') AS nm_dokter, ri.no_rawat " +
                "FROM riwayat_imunisasi ri " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=ri.kode_imunisasi " +
                "WHERE ri.no_rkm_medis IN (" + placeholders + ") " +
                "ORDER BY ri.tgl_imunisasi, ri.jam_imunisasi";
            try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
                for (int i = start; i < end; i++) {
                    ps.setString(i - start + 1, listRm.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        RiwayatImun r = new RiwayatImun();
                        r.noRkmMedis = rs.getString("no_rkm_medis");
                        r.kodeImunisasi = rs.getString("kode_imunisasi");
                        r.namaImunisasi = rs.getString("nama");
                        r.noImunisasi = rs.getInt("no_imunisasi");
                        r.tglImunisasi = rs.getDate("tgl_imunisasi");
                        r.tglImunisasiStr = r.tglImunisasi != null ? r.tglImunisasi.toString() : "";
                        String jam = rs.getString("jam_imunisasi");
                        r.jamImunisasi = (jam == null || jam.isEmpty()) ? "23:59:59" : jam;
                        r.noLot = rs.getString("no_lot");
                        r.nmDokter = rs.getString("nm_dokter");
                        r.noRawat = rs.getString("no_rawat");
                        hasil.computeIfAbsent(r.noRkmMedis, k -> new ArrayList<>()).add(r);
                    }
                }
            } catch (Exception e) {
                System.out.println("muatRiwayatBatch error: " + e);
            }
        }
        return hasil;
    }

    /** Hitung dosis berikutnya dari list riwayat pasien yang sudah dimuat di memori. */
    public static String hitungDosisBerikutnyaDariRiwayat(List<RiwayatImun> riwayatPasien, String kodeImunisasi) {
        if (riwayatPasien == null || riwayatPasien.isEmpty() || kodeImunisasi == null || kodeImunisasi.isEmpty()) {
            return "1";
        }
        int maxDosis = 0;
        for (RiwayatImun r : riwayatPasien) {
            if (kodeImunisasi.equals(r.kodeImunisasi) && r.noImunisasi >= 1 && r.noImunisasi <= 5) {
                if (r.noImunisasi > maxDosis) maxDosis = r.noImunisasi;
            }
        }
        return maxDosis >= 5 ? "Booster" : String.valueOf(maxDosis + 1);
    }

    /** Cek apakah vaksin sudah diberikan dari list riwayat pasien yang sudah dimuat di memori. */
    public static boolean cekSudahDiimunisasi(HasilDeteksi hd, String tglSoap, String jamSoap, List<RiwayatImun> riwayatPasien) {
        if (hd.sudahDiberikan) return true;
        if (riwayatPasien == null || riwayatPasien.isEmpty()) return false;
        if (tglSoap == null || tglSoap.length() < 10) return false;
        String tgl = tglSoap.substring(0, 10);
        int dosisMin = 0;
        if (hd.dosis.equals("Booster")) dosisMin = 9;
        else if (hd.dosisTertulis) {
            try { dosisMin = Integer.parseInt(hd.dosis); } catch (Exception e) { dosisMin = 0; }
        }
        boolean rencanaHariItu;
        if (hd.estimasiTanggalJadwal.length() >= 10) {
            String e = hd.estimasiTanggalJadwal;
            rencanaHariItu = (e.substring(6, 10) + "-" + e.substring(3, 5) + "-" + e.substring(0, 2)).compareTo(tgl) <= 0;
        } else {
            String seg = hd.segmen;
            rencanaHariItu = !(seg.contains("selanjutnya") || seg.contains("berikutnya")
                || seg.contains("lanjutan") || seg.contains("kontrol") || seg.contains("lagi"));
        }
        String jamPembanding = (jamSoap == null || jamSoap.isEmpty()) ? "00:00:00" : jamSoap;
        for (RiwayatImun r : riwayatPasien) {
            if (!hd.kodeVaksin.equals(r.kodeImunisasi)) continue;
            if (r.noImunisasi < dosisMin) continue;
            int cmpTgl = r.tglImunisasiStr.compareTo(tgl);
            if (cmpTgl > 0 || (cmpTgl == 0 && (rencanaHariItu || r.jamImunisasi.compareTo(jamPembanding) >= 0))) {
                hd.dosis = r.noImunisasi == 9 ? "Booster" : String.valueOf(r.noImunisasi);
                hd.keteranganDosis = "Sudah tercatat di riwayat imunisasi";
                return true;
            }
        }
        return false;
    }

    /**
     * Tampilkan dialog pemilihan atau konfirmasi hasil tarik plan SOAP
     * Mengembalikan HasilDeteksi yang dipilih, atau null jika dibatalkan
     */
    public static HasilDeteksi tampilkanDialogPilihan(Frame parent, List<HasilDeteksi> daftar) {
        if (daftar == null || daftar.isEmpty()) {
            JOptionPane.showMessageDialog(parent,
                "Tidak ditemukan catatan rencana/jadwal imunisasi pada kolom Plan (P) SOAP pasien ini.",
                "Informasi Plan SOAP", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }

        // Jika hanya 1 temuan, langsung konfirmasi
        if (daftar.size() == 1) {
            HasilDeteksi h = daftar.get(0);
            int opsi = JOptionPane.showConfirmDialog(parent,
                h.getRingkasanHtml() + "<br><b>Terapkan rencana imunisasi ini ke form input?</b>",
                "Konfirmasi Rencana Imunisasi DPJP",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            return (opsi == JOptionPane.YES_OPTION) ? h : null;
        }

        // Jika lebih dari 1 temuan, buka dialog tabel pilihan
        final JDialog dlg = new JDialog(parent, "Pilih Rencana Imunisasi dari SOAP DPJP", true);
        dlg.setLayout(new BorderLayout(5, 5));
        dlg.setSize(750, 350);
        dlg.setLocationRelativeTo(parent);

        String[] cols = {"Tgl SOAP", "DPJP", "Vaksin", "Dosis", "Estimasi Jadwal", "Teks Plan (P)"};
        DefaultTableModel model = new DefaultTableModel(null, cols) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (HasilDeteksi hd : daftar) {
            model.addRow(new Object[]{
                hd.tglPerawatan,
                hd.nmDokter,
                hd.namaVaksin + " (" + hd.kodeVaksin + ")",
                hd.dosis + (hd.keteranganDosis.isEmpty() ? "" : " [" + hd.keteranganDosis + "]"),
                hd.estimasiTanggalJadwal,
                hd.teksAsliPlan
            });
        }

        JTable table = new JTable(model);
        table.setRowHeight(22);
        table.getColumnModel().getColumn(0).setPreferredWidth(85);
        table.getColumnModel().getColumn(1).setPreferredWidth(130);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(100);
        table.getColumnModel().getColumn(4).setPreferredWidth(110);
        table.getColumnModel().getColumn(5).setPreferredWidth(215);

        if (table.getRowCount() > 0) table.setRowSelectionInterval(0, 0);

        JPanel pBtn = new JPanel();
        JButton btnPilih = new JButton("Terapkan ke Form");
        JButton btnBatal = new JButton("Batal");

        final HasilDeteksi[] result = new HasilDeteksi[1];

        btnPilih.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row != -1) {
                result[0] = daftar.get(row);
                dlg.dispose();
            }
        });
        btnBatal.addActionListener(e -> dlg.dispose());

        pBtn.add(btnPilih);
        pBtn.add(btnBatal);

        JLabel lblTop = new JLabel("  Ditemukan " + daftar.size() + " catatan rencana imunisasi pada SOAP pasien ini. Pilih salah satu:");
        lblTop.setFont(lblTop.getFont().deriveFont(Font.BOLD, 12f));

        dlg.add(lblTop, BorderLayout.NORTH);
        dlg.add(new JScrollPane(table), BorderLayout.CENTER);
        dlg.add(pBtn, BorderLayout.SOUTH);
        dlg.setVisible(true);

        return result[0];
    }
}
