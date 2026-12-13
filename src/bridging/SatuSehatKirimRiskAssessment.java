package bridging;

/**
 * Pengiriman RiskAssessment (Penilaian Risiko Jatuh & Dekubitus) ke SATUSEHAT FHIR R4.
 */
public final class SatuSehatKirimRiskAssessment extends SatuSehatKirimKeperawatanBase {

    public SatuSehatKirimRiskAssessment(java.awt.Frame parent, boolean modal) {
        super(
            parent,
            modal,
            "::[ Pengiriman Data RiskAssessment (Penilaian Risiko) Satu Sehat ]::",
            "Hasil Penilaian Risiko",
            "ID RiskAssessment"
        );
    }

    @Override
    protected String[][] getSourceQueries() {
        return new String[][]{
            {"jatuh_ralan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.hasil AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_ralan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"jatuh_igd", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.hasil AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_igd p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"jatuh_kebidanan", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, p.hasil AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_awal_keperawatan_kebidanan p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"},
            {"dekubitus", "SELECT p.tanggal, p.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, CONCAT('Skor ',IFNULL(p.totalnilai,''),': ',IFNULL(p.kategorinilai,'')) AS detail, IFNULL(se.id_encounter,'') AS id_encounter FROM penilaian_risiko_dekubitus p INNER JOIN reg_periksa reg ON reg.no_rawat=p.no_rawat INNER JOIN pasien ps ON ps.no_rkm_medis=reg.no_rkm_medis LEFT JOIN satu_sehat_encounter se ON se.no_rawat=p.no_rawat"}
        };
    }

    @Override
    protected String getTrackingTable() {
        return "satu_sehat_riskassessment";
    }

    @Override
    protected String getTrackingIdColumn() {
        return "id_riskassessment";
    }

    @Override
    protected SatuSehatKeperawatanHelper.HasilKirim kirimSatuItem(String noRawat, String tanggal) {
        return SatuSehatKeperawatanHelper.kirimRiskAssessment(
            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, tanggal
        );
    }
}
