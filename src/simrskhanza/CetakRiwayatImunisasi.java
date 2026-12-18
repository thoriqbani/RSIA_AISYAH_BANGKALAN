package simrskhanza;

import fungsi.akses;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Component;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JOptionPane;

/**
 * Cetak riwayat imunisasi (report/rptRiwayatImunisasi.jasper) untuk tab Imunisasi
 * Rawat Jalan dan Rawat Inap: per pasien atau seluruh pasien pada rentang tanggal.
 * Hanya MEMBACA riwayat_imunisasi.
 */
public class CetakRiwayatImunisasi {

    private CetakRiwayatImunisasi() {
    }

    /**
     * @param noRM   no. rekam medis pasien yang dibuka ("" bila belum ada)
     * @param nmPas  nama pasien (untuk keterangan)
     * @param tgl1   awal rentang (yyyy-MM-dd) dari filter TglRawat
     * @param tgl2   akhir rentang (yyyy-MM-dd)
     */
    public static void cetak(Component parent, sekuel Sequel, validasi Valid, String noRM, String nmPas, String tgl1, String tgl2) {
        noRM = noRM == null ? "" : noRM.trim();
        boolean perPasien = false;
        if (!noRM.isEmpty()) {
            Object[] pilihan = {"Pasien ini", "Semua pasien", "Batal"};
            int p = JOptionPane.showOptionDialog(parent,
                    "Cetak riwayat imunisasi:\n- Pasien ini (" + nmPas + ", seluruh riwayat)\n- Semua pasien (tanggal imunisasi " + tgl1 + " s.d. " + tgl2 + ")",
                    "Cetak Imunisasi", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, pilihan, pilihan[0]);
            if (p != 0 && p != 1) {
                return;
            }
            perPasien = (p == 0);
        }
        String where;
        String judul = "RIWAYAT IMUNISASI";
        String ket;
        if (perPasien) {
            where = "ri.no_rkm_medis='" + noRM.replace("'", "''") + "' and ifnull(ri.sumber,'TINDAKAN')='TINDAKAN'";
            ket = "Pasien : " + nmPas + " (No.RM " + noRM + ")";
        } else {
            where = "ri.tgl_imunisasi between '" + tgl1 + "' and '" + tgl2 + "' and ifnull(ri.sumber,'TINDAKAN')='TINDAKAN'";
            ket = "Seluruh pasien, tanggal imunisasi " + tgl1 + " s.d. " + tgl2;
        }
        String qry = "select ri.no_rawat,ri.no_rkm_medis,p.nm_pasien,"
                + "date_format(ri.tgl_imunisasi,'%d-%m-%Y') as tgl_imunisasi,"
                + "ifnull(mi.nama_imunisasi,ri.kode_imunisasi) as nama_imunisasi,"
                + "if(ri.no_imunisasi=9,'Booster',ri.no_imunisasi) as no_imunisasi,"
                + "if(ri.dosis_volume is null,'',concat(trim(trailing '.' from trim(trailing '0' from ri.dosis_volume)),' ',ifnull(ri.dosis_satuan,''))) as dosis,"
                + "ifnull(ri.rute,'') as rute,ifnull(ri.lokasi_suntik,'') as lokasi_suntik,"
                + "ifnull(ri.no_lot,'') as no_lot,ifnull(date_format(ri.tgl_expired,'%d-%m-%Y'),'') as tgl_expired,"
                + "ifnull(ri.produsen,'') as produsen,"
                + "concat(ifnull(ri.berat_badan,'-'),' / ',ifnull(ri.tb,'-'),' / ',ifnull(ri.panjang_badan,'-')) as bb_tb_pb,"
                + "ifnull(ri.nm_dokter,'') as nm_dokter,ifnull(ri.nm_perawat,'') as nm_perawat "
                + "from riwayat_imunisasi ri inner join pasien p on p.no_rkm_medis=ri.no_rkm_medis "
                + "left join master_imunisasi mi on mi.kode_imunisasi=ri.kode_imunisasi "
                + "where " + where + " order by p.nm_pasien,ri.tgl_imunisasi,ri.jam_imunisasi";
        if (Sequel.cariInteger("select count(*) from riwayat_imunisasi ri where " + where) == 0) {
            JOptionPane.showMessageDialog(parent, "Maaf, tidak ada data imunisasi yang bisa dicetak...!!!!");
            return;
        }
        Map<String, Object> param = new HashMap<>();
        param.put("namars", akses.getnamars());
        param.put("alamatrs", akses.getalamatrs());
        param.put("kotars", akses.getkabupatenrs());
        param.put("propinsirs", akses.getpropinsirs());
        param.put("kontakrs", akses.getkontakrs());
        param.put("emailrs", akses.getemailrs());
        param.put("logo", Sequel.cariGambar("select setting.logo from setting"));
        param.put("judul", judul);
        param.put("keterangan", ket);
        Valid.MyReportqry("rptRiwayatImunisasi.jasper", "report", "::[ Riwayat Imunisasi ]::", qry, param);
    }
}
