package simrskhanza;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Mengambil nomor lot, tanggal kedaluwarsa & produsen vaksin dari pemberian obat (farmasi)
 * pada no. rawat yang sama, supaya petugas tab Imunisasi tidak mengetik dua kali.
 *
 * Hanya MEMBACA detail_pemberian_obat / satu_sehat_mapping_vaksin / data_batch / databarang /
 * industrifarmasi. Tidak menulis apa pun dan tidak dipakai oleh pengirim SatuSehat.
 *
 * Aman-salah: bila nama vaksin tidak cocok persis satu batch, hasilnya null (isian dibiarkan kosong).
 */
public class ImunisasiLotFarmasi {

    public static class Hasil {
        public final String noBatch, tglKadaluarsa, produsen, namaBarang;

        Hasil(String noBatch, String tglKadaluarsa, String produsen, String namaBarang) {
            this.noBatch = noBatch;
            this.tglKadaluarsa = tglKadaluarsa;
            this.produsen = produsen;
            this.namaBarang = namaBarang;
        }
    }

    private ImunisasiLotFarmasi() {
    }

    /**
     * Menghasilkan daftar kata kunci/alias pencarian untuk nama imunisasi
     * (dipakai bersama oleh auto-fill Tab Imunisasi dan SatuSehatKirimVaksin).
     */
    public static java.util.List<String> getAliasKeywords(String namaImunisasi) {
        java.util.List<String> keywords = new java.util.ArrayList<>();
        if (namaImunisasi == null || namaImunisasi.trim().isEmpty()) {
            return keywords;
        }
        String norm = namaImunisasi.trim().toLowerCase(Locale.ROOT);
        keywords.add(norm);

        if (norm.contains("hb0") || norm.contains("hb 0") || norm.contains("hb-0") || norm.contains("hepatitis b")) {
            java.util.Collections.addAll(keywords, "hb0", "hb-0", "hb 0", "hepatitis b", "engerix", "euvax", "uniject");
        } else if (norm.contains("hepatitis a") || norm.contains("hep a")) {
            java.util.Collections.addAll(keywords, "hepatitis a", "havrix", "avaxim");
        } else if (norm.contains("bcg")) {
            java.util.Collections.addAll(keywords, "bcg", "mycobacterium bovis");
        } else if (norm.contains("polio") && (norm.contains("oral") || norm.contains("opv") || norm.contains("tetes"))) {
            java.util.Collections.addAll(keywords, "polio oral", "bopv", "opv", "polio", "poliomielitis");
        } else if (norm.contains("ipv") || (norm.contains("polio") && (norm.contains("injeksi") || norm.contains("suntik")))) {
            java.util.Collections.addAll(keywords, "ipv", "inactivated polio", "polio");
        } else if (norm.contains("polio")) {
            java.util.Collections.addAll(keywords, "polio", "opv", "bopv", "ipv", "poliomielitis");
        } else if (norm.contains("dpt") || norm.contains("dtp") || norm.contains("pentabio")) {
            java.util.Collections.addAll(keywords, "dpt", "dtp", "dtap", "pentabio", "hexaxim", "infanrix", "diphtheria");
        } else if (norm.contains("pcv") || norm.contains("pneumo")) {
            java.util.Collections.addAll(keywords, "pcv", "pneumokok", "pneumococcal", "prevenar", "synflorix");
        } else if (norm.contains("hib")) {
            java.util.Collections.addAll(keywords, "hib", "haemophilus");
        } else if (norm.contains("campak") || norm.equals("mr") || norm.contains("rubella")) {
            java.util.Collections.addAll(keywords, "campak", "measles", "rubella", "mr");
        } else if (norm.contains("mmr")) {
            java.util.Collections.addAll(keywords, "mmr", "mumps");
        } else if (norm.contains("rotavirus") || norm.contains("rota")) {
            java.util.Collections.addAll(keywords, "rotavirus", "rotarix", "rotateq");
        } else if (norm.contains("influenza") || norm.contains("flu")) {
            java.util.Collections.addAll(keywords, "influenza", "vaxigrip", "fluarix");
        } else if (norm.contains("hpv")) {
            java.util.Collections.addAll(keywords, "hpv", "gardasil", "cervarix", "papillomavirus");
        } else if (norm.contains("varicella") || norm.contains("cacar")) {
            java.util.Collections.addAll(keywords, "varicella", "varivax", "varilrix");
        } else if (norm.contains("typhoid") || norm.contains("thypoid") || norm.contains("tifoid")) {
            java.util.Collections.addAll(keywords, "typhoid", "typhim", "tifoid");
        } else if (norm.contains("je") || norm.contains("japanese")) {
            java.util.Collections.addAll(keywords, "japanese encephalitis", "imojev");
        }

        for (String token : norm.split("[\\s\\-/]+")) {
            if (token.length() >= 3 && !keywords.contains(token)) {
                keywords.add(token);
            }
        }
        return keywords;
    }

    /**
     * @param noRawat       no. rawat pasien yang sedang dibuka
     * @param namaImunisasi nama pada master_imunisasi (mis. "DPT", "BCG")
     * @return batch vaksin yang cocok, atau null bila tidak ada / lebih dari satu batch berbeda cocok
     */
    public static Hasil cari(Connection koneksi, String noRawat, String namaImunisasi) {
        if (koneksi == null || noRawat == null || noRawat.trim().isEmpty()
                || namaImunisasi == null || namaImunisasi.trim().isEmpty()) {
            return null;
        }
        java.util.List<String> keywords = getAliasKeywords(namaImunisasi);
        Map<String, Hasil> cocok = new LinkedHashMap<>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = koneksi.prepareStatement(
                "select d.no_batch,d.kode_brng,d.no_faktur,db.nama_brng,ifnull(m.vaksin_display,'') as vaksin_display,"
                + "ifnull(date_format(b.tgl_kadaluarsa,'%Y-%m-%d'),'') as tgl_kadaluarsa,ifnull(i.nama_industri,'') as nama_industri "
                + "from detail_pemberian_obat d "
                + "inner join satu_sehat_mapping_vaksin m on m.kode_brng=d.kode_brng "
                + "inner join databarang db on db.kode_brng=d.kode_brng "
                + "left join data_batch b on b.no_batch=d.no_batch and b.kode_brng=d.kode_brng and b.no_faktur=d.no_faktur "
                + "left join industrifarmasi i on i.kode_industri=db.kode_industri "
                + "where d.no_rawat=? and d.no_batch<>'' "
                + "order by d.tgl_perawatan desc,d.jam desc");
            ps.setString(1, noRawat.trim());
            rs = ps.executeQuery();
            while (rs.next()) {
                String nama = rs.getString("nama_brng") == null ? "" : rs.getString("nama_brng");
                String disp = rs.getString("vaksin_display");
                String namaLower = nama.toLowerCase(Locale.ROOT);
                String dispLower = disp.toLowerCase(Locale.ROOT);
                boolean matched = false;
                for (String kw : keywords) {
                    if (namaLower.contains(kw) || dispLower.contains(kw)) {
                        matched = true;
                        break;
                    }
                }
                if (matched) {
                    String id = rs.getString("no_batch") + "|" + rs.getString("kode_brng") + "|" + rs.getString("no_faktur");
                    if (!cocok.containsKey(id)) {
                        cocok.put(id, new Hasil(rs.getString("no_batch"), rs.getString("tgl_kadaluarsa"),
                                "-".equals(rs.getString("nama_industri").trim()) ? "" : rs.getString("nama_industri"), nama));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("ImunisasiLotFarmasi error: " + e);
            return null;
        } finally {
            try {
                if (rs != null) rs.close();
            } catch (Exception e) {
            }
            try {
                if (ps != null) ps.close();
            } catch (Exception e) {
            }
        }
        return cocok.size() == 1 ? cocok.values().iterator().next() : null;
    }
}
