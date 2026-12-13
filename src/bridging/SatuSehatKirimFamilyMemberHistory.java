package bridging;

/**
 * Pengiriman FamilyMemberHistory (Riwayat Penyakit Keluarga) ke SATUSEHAT FHIR R4
 * dari tabel Pengkajian Awal Keperawatan (kolom rpk).
 */
public final class SatuSehatKirimFamilyMemberHistory extends SatuSehatKirimKeperawatanBase {

    public SatuSehatKirimFamilyMemberHistory(java.awt.Frame parent, boolean modal) {
        super(
            parent,
            modal,
            "::[ Pengiriman Data FamilyMemberHistory (Riwayat Penyakit Keluarga) Satu Sehat ]::",
            "Riwayat Penyakit Keluarga (RPK)",
            "ID FamilyMemberHistory"
        );
    }

    @Override
    protected String[][] getSourceQueries() {
        return new String[][]{
            {"ralan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rpk AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"ralan_bayi", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rpk AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan_bayi p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"ranap", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rpk AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"kebidanan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rpk AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"kebidanan_ranap", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.rpk AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan_ranap p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"}
        };
    }

    @Override
    protected String getTrackingTable() {
        return "satu_sehat_familymemberhistory";
    }

    @Override
    protected String getTrackingIdColumn() {
        return "id_familymemberhistory";
    }

    @Override
    protected SatuSehatKeperawatanHelper.HasilKirim kirimSatuItem(String noRawat, String tanggal) {
        return SatuSehatKeperawatanHelper.kirimFamilyMemberHistory(
            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, tanggal
        );
    }
}
