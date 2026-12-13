package bridging;

/**
 * Pengiriman Goal (Tujuan / Rencana Keperawatan) ke SATUSEHAT FHIR R4
 * dari tabel Pengkajian Awal Keperawatan (Ralan, IGD, Ranap, Bayi/Anak, Kebidanan).
 */
public final class SatuSehatKirimGoal extends SatuSehatKirimKeperawatanBase {

    public SatuSehatKirimGoal(java.awt.Frame parent, boolean modal) {
        super(
            parent,
            modal,
            "::[ Pengiriman Data Goal (Tujuan Perawatan) Satu Sehat ]::",
            "Tujuan / Rencana Keperawatan",
            "ID Goal"
        );
    }

    @Override
    protected String[][] getSourceQueries() {
        return new String[][]{
            {"ralan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rencana AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"igd", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rencana AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"ranap", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rencana AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"ralan_bayi", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rencana AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"kebidanan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.tindakan AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"}
        };
    }

    @Override
    protected String getTrackingTable() {
        return "satu_sehat_goal";
    }

    @Override
    protected String getTrackingIdColumn() {
        return "id_goal";
    }

    @Override
    protected SatuSehatKeperawatanHelper.HasilKirim kirimSatuItem(String noRawat, String tanggal) {
        return SatuSehatKeperawatanHelper.kirimGoal(
            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, tanggal
        );
    }
}
