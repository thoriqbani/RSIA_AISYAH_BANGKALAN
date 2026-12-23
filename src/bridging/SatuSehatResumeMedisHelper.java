package bridging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fungsi.koneksiDB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/**
 * Helper bersama untuk menyusun payload FHIR Composition (Resume Medis SATUSEHAT)
 * mengikuti struktur nested section Postman SATUSEHAT (type 88645-7 Rajal / 18842-5 Ranap / 75500-9 IGD)
 * dengan kata-kata label dan narasi sesuai template laporan JRXML:
 * - report/rptLaporanResume.jrxml (Rawat Jalan)
 * - report/rptLaporanResumeRanap.jrxml (Rawat Inap)
 */
public final class SatuSehatResumeMedisHelper {

    private static final String SYS_LOINC = "http://loinc.org";
    private static final String SYS_KEMKES = "http://terminology.kemkes.go.id";
    private static final String XHTML_NS = "http://www.w3.org/1999/xhtml";

    private SatuSehatResumeMedisHelper() {
    }

    public static final class ResumeData {
        public String noRawat = "";
        public String noRm = "";
        public String nmPasien = "";
        public String jk = "";
        public String umur = "";
        public String ruang = "";
        public String tglMasuk = "";
        public String tglKeluar = "";
        public String tglRegIso = "";
        public String nmDokter = "";
        public String idPasien = "";
        public String idDokter = "";
        public String idEncounter = "";
        public String existingId = "";
        public boolean ranap = false;
        public boolean igd = false;

        // Kolom umum (resume_pasien & resume_pasien_ranap)
        public String keluhanUtama = "";
        public String jalannyaPenyakit = "";
        public String pemeriksaanPenunjang = "";
        public String hasilLaborat = "";
        public String diagnosaUtama = "";
        public String kdDiagnosaUtama = "";
        public String diagnosaSekunder = "";
        public String kdDiagnosaSekunder = "";
        public String diagnosaSekunder2 = "";
        public String kdDiagnosaSekunder2 = "";
        public String diagnosaSekunder3 = "";
        public String kdDiagnosaSekunder3 = "";
        public String diagnosaSekunder4 = "";
        public String kdDiagnosaSekunder4 = "";
        public String prosedurUtama = "";
        public String kdProsedurUtama = "";
        public String prosedurSekunder = "";
        public String kdProsedurSekunder = "";
        public String prosedurSekunder2 = "";
        public String kdProsedurSekunder2 = "";
        public String prosedurSekunder3 = "";
        public String kdProsedurSekunder3 = "";
        public String kondisiPulang = "";
        public String obatPulang = "";

        // Kolom khusus Ranap (resume_pasien_ranap)
        public String diagnosaAwal = "";
        public String alasan = "";
        public String pemeriksaanFisik = "";
        public String tindakanDanOperasi = "";
        public String obatDiRs = "";
        public String alergi = "";
        public String diet = "";
        public String labBelum = "";
        public String edukasi = "";
        public String caraKeluar = "";
        public String ketKeluar = "";
        public String keadaan = "";
        public String ketKeadaan = "";
        public String dilanjutkan = "";
        public String ketDilanjutkan = "";
        public String kontrol = "";
    }

    public static ResumeData loadResumeData(Connection koneksi, String noRawat, boolean ranap, boolean igd) {
        ResumeData d = new ResumeData();
        d.noRawat = nz(noRawat);
        d.ranap = ranap;
        d.igd = igd;

        loadHeaderKunjungan(koneksi, d);
        if (ranap) {
            loadResumeRanap(koneksi, d);
        } else {
            loadResumeRalan(koneksi, d);
        }
        enrichFallbackIfEmpty(koneksi, d);
        return d;
    }

    public static void enrichMetadataFromDb(Connection koneksi, ResumeData d) {
        if (d == null || koneksi == null || nz(d.noRawat).isEmpty()) {
            return;
        }
        ResumeData dbHeader = new ResumeData();
        dbHeader.noRawat = d.noRawat;
        dbHeader.ranap = d.ranap;
        dbHeader.igd = d.igd;
        loadHeaderKunjungan(koneksi, dbHeader);

        if (nz(d.noRm).isEmpty()) d.noRm = dbHeader.noRm;
        if (nz(d.nmPasien).isEmpty()) d.nmPasien = dbHeader.nmPasien;
        if (nz(d.jk).isEmpty()) d.jk = dbHeader.jk;
        if (nz(d.umur).isEmpty()) d.umur = dbHeader.umur;
        if (nz(d.ruang).isEmpty()) d.ruang = dbHeader.ruang;
        if (nz(d.tglMasuk).isEmpty()) d.tglMasuk = dbHeader.tglMasuk;
        if (nz(d.tglKeluar).isEmpty()) d.tglKeluar = dbHeader.tglKeluar;
        if (nz(d.tglRegIso).isEmpty()) d.tglRegIso = dbHeader.tglRegIso;
        if (nz(d.nmDokter).isEmpty()) d.nmDokter = dbHeader.nmDokter;

        if (d.ranap) {
            ResumeData dbRanap = new ResumeData();
            dbRanap.noRawat = d.noRawat;
            loadResumeRanap(koneksi, dbRanap);
            if (nz(d.ketKeadaan).isEmpty()) d.ketKeadaan = dbRanap.ketKeadaan;
            if (nz(d.ketKeluar).isEmpty()) d.ketKeluar = dbRanap.ketKeluar;
            if (nz(d.ketDilanjutkan).isEmpty()) d.ketDilanjutkan = dbRanap.ketDilanjutkan;
            if (nz(d.labBelum).isEmpty()) d.labBelum = dbRanap.labBelum;
        }
    }

    private static void loadHeaderKunjungan(Connection koneksi, ResumeData d) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rkm_medis, "
                + "reg_periksa.umurdaftar, reg_periksa.sttsumur, pasien.nm_pasien, pasien.jk, "
                + "poliklinik.nm_poli, dokter.nm_dokter "
                + "from reg_periksa "
                + "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "
                + "left join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli "
                + "left join dokter on reg_periksa.kd_dokter=dokter.kd_dokter "
                + "where reg_periksa.no_rawat=? limit 1")) {
            ps.setString(1, d.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String tgl = nz(rs.getString("tgl_registrasi"));
                    String jam = nz(rs.getString("jam_reg"));
                    d.tglMasuk = tgl;
                    d.tglRegIso = formatIsoDateTime(tgl, jam);
                    d.noRm = nz(rs.getString("no_rkm_medis"));
                    d.nmPasien = nz(rs.getString("nm_pasien"));
                    d.jk = rs.getString("jk") != null && rs.getString("jk").equalsIgnoreCase("P") ? "Perempuan" : "Laki-Laki";
                    d.umur = nz(rs.getString("umurdaftar")) + " " + nz(rs.getString("sttsumur"));
                    d.ruang = nz(rs.getString("nm_poli"));
                    d.nmDokter = nz(rs.getString("nm_dokter"));
                }
            }
        } catch (Exception ignored) {
        }

        if (d.ranap) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select bangsal.nm_bangsal, kamar_inap.tgl_keluar, kamar_inap.jam_keluar "
                    + "from kamar_inap "
                    + "inner join kamar on kamar_inap.kd_kamar=kamar.kd_kamar "
                    + "inner join bangsal on kamar.kd_bangsal=bangsal.kd_bangsal "
                    + "where kamar_inap.no_rawat=? order by kamar_inap.tgl_masuk desc, kamar_inap.jam_masuk desc limit 1")) {
                ps.setString(1, d.noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String bangsal = nz(rs.getString("nm_bangsal"));
                        if (!bangsal.isEmpty()) {
                            d.ruang = bangsal;
                        }
                        String tk = nz(rs.getString("tgl_keluar"));
                        if (!tk.isEmpty() && !tk.startsWith("0000-00-00")) {
                            d.tglKeluar = tk;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void loadResumeRalan(Connection koneksi, ResumeData d) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select rp.*, dokter.nm_dokter from resume_pasien rp "
                + "left join dokter on rp.kd_dokter=dokter.kd_dokter "
                + "where rp.no_rawat=? limit 1")) {
            ps.setString(1, d.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (!nz(rs.getString("nm_dokter")).isEmpty()) {
                        d.nmDokter = nz(rs.getString("nm_dokter"));
                    }
                    d.keluhanUtama = nz(rs.getString("keluhan_utama"));
                    d.jalannyaPenyakit = nz(rs.getString("jalannya_penyakit"));
                    d.pemeriksaanPenunjang = nz(rs.getString("pemeriksaan_penunjang"));
                    d.hasilLaborat = nz(rs.getString("hasil_laborat"));
                    d.diagnosaUtama = nz(rs.getString("diagnosa_utama"));
                    d.kdDiagnosaUtama = nz(rs.getString("kd_diagnosa_utama"));
                    d.diagnosaSekunder = nz(rs.getString("diagnosa_sekunder"));
                    d.kdDiagnosaSekunder = nz(rs.getString("kd_diagnosa_sekunder"));
                    d.diagnosaSekunder2 = nz(rs.getString("diagnosa_sekunder2"));
                    d.kdDiagnosaSekunder2 = nz(rs.getString("kd_diagnosa_sekunder2"));
                    d.diagnosaSekunder3 = nz(rs.getString("diagnosa_sekunder3"));
                    d.kdDiagnosaSekunder3 = nz(rs.getString("kd_diagnosa_sekunder3"));
                    d.diagnosaSekunder4 = nz(rs.getString("diagnosa_sekunder4"));
                    d.kdDiagnosaSekunder4 = nz(rs.getString("kd_diagnosa_sekunder4"));
                    d.prosedurUtama = nz(rs.getString("prosedur_utama"));
                    d.kdProsedurUtama = nz(rs.getString("kd_prosedur_utama"));
                    d.prosedurSekunder = nz(rs.getString("prosedur_sekunder"));
                    d.kdProsedurSekunder = nz(rs.getString("kd_prosedur_sekunder"));
                    d.prosedurSekunder2 = nz(rs.getString("prosedur_sekunder2"));
                    d.kdProsedurSekunder2 = nz(rs.getString("kd_prosedur_sekunder2"));
                    d.prosedurSekunder3 = nz(rs.getString("prosedur_sekunder3"));
                    d.kdProsedurSekunder3 = nz(rs.getString("kd_prosedur_sekunder3"));
                    d.kondisiPulang = nz(rs.getString("kondisi_pulang"));
                    d.obatPulang = nz(rs.getString("obat_pulang"));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void loadResumeRanap(Connection koneksi, ResumeData d) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select rp.*, dokter.nm_dokter from resume_pasien_ranap rp "
                + "left join dokter on rp.kd_dokter=dokter.kd_dokter "
                + "where rp.no_rawat=? limit 1")) {
            ps.setString(1, d.noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (!nz(rs.getString("nm_dokter")).isEmpty()) {
                        d.nmDokter = nz(rs.getString("nm_dokter"));
                    }
                    d.diagnosaAwal = nz(rs.getString("diagnosa_awal"));
                    d.alasan = nz(rs.getString("alasan"));
                    d.keluhanUtama = nz(rs.getString("keluhan_utama"));
                    d.pemeriksaanFisik = nz(rs.getString("pemeriksaan_fisik"));
                    d.jalannyaPenyakit = nz(rs.getString("jalannya_penyakit"));
                    d.pemeriksaanPenunjang = nz(rs.getString("pemeriksaan_penunjang"));
                    d.hasilLaborat = nz(rs.getString("hasil_laborat"));
                    d.tindakanDanOperasi = nz(rs.getString("tindakan_dan_operasi"));
                    d.obatDiRs = nz(rs.getString("obat_di_rs"));
                    d.obatPulang = nz(rs.getString("obat_pulang"));
                    d.diagnosaUtama = nz(rs.getString("diagnosa_utama"));
                    d.kdDiagnosaUtama = nz(rs.getString("kd_diagnosa_utama"));
                    d.diagnosaSekunder = nz(rs.getString("diagnosa_sekunder"));
                    d.kdDiagnosaSekunder = nz(rs.getString("kd_diagnosa_sekunder"));
                    d.diagnosaSekunder2 = nz(rs.getString("diagnosa_sekunder2"));
                    d.kdDiagnosaSekunder2 = nz(rs.getString("kd_diagnosa_sekunder2"));
                    d.diagnosaSekunder3 = nz(rs.getString("diagnosa_sekunder3"));
                    d.kdDiagnosaSekunder3 = nz(rs.getString("kd_diagnosa_sekunder3"));
                    d.diagnosaSekunder4 = nz(rs.getString("diagnosa_sekunder4"));
                    d.kdDiagnosaSekunder4 = nz(rs.getString("kd_diagnosa_sekunder4"));
                    d.prosedurUtama = nz(rs.getString("prosedur_utama"));
                    d.kdProsedurUtama = nz(rs.getString("kd_prosedur_utama"));
                    d.prosedurSekunder = nz(rs.getString("prosedur_sekunder"));
                    d.kdProsedurSekunder = nz(rs.getString("kd_prosedur_sekunder"));
                    d.prosedurSekunder2 = nz(rs.getString("prosedur_sekunder2"));
                    d.kdProsedurSekunder2 = nz(rs.getString("kd_prosedur_sekunder2"));
                    d.prosedurSekunder3 = nz(rs.getString("prosedur_sekunder3"));
                    d.kdProsedurSekunder3 = nz(rs.getString("kd_prosedur_sekunder3"));
                    d.alergi = nz(rs.getString("alergi"));
                    d.diet = nz(rs.getString("diet"));
                    d.labBelum = nz(rs.getString("lab_belum"));
                    d.edukasi = nz(rs.getString("edukasi"));
                    d.caraKeluar = nz(rs.getString("cara_keluar"));
                    d.ketKeluar = nz(rs.getString("ket_keluar"));
                    d.keadaan = nz(rs.getString("keadaan"));
                    d.ketKeadaan = nz(rs.getString("ket_keadaan"));
                    d.dilanjutkan = nz(rs.getString("dilanjutkan"));
                    d.ketDilanjutkan = nz(rs.getString("ket_dilanjutkan"));
                    d.kontrol = nz(rs.getString("kontrol"));
                    d.kondisiPulang = combineKet(d.keadaan, d.ketKeadaan);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void enrichFallbackIfEmpty(Connection koneksi, ResumeData d) {
        if (nz(d.keluhanUtama).isEmpty()) {
            String tbl = d.ranap ? "pemeriksaan_ranap" : "pemeriksaan_ralan";
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select keluhan from " + tbl + " where no_rawat=? and ifnull(keluhan,'')<>'' limit 1")) {
                ps.setString(1, d.noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        d.keluhanUtama = nz(rs.getString("keluhan"));
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (nz(d.diagnosaUtama).isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select dp.kd_penyakit, ifnull(p.nm_penyakit,'') as nm_penyakit, dp.prioritas "
                    + "from diagnosa_pasien dp left join penyakit p on dp.kd_penyakit=p.kd_penyakit "
                    + "where dp.no_rawat=? order by dp.prioritas asc")) {
                ps.setString(1, d.noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    int sek = 0;
                    while (rs.next()) {
                        String kd = nz(rs.getString("kd_penyakit"));
                        String nm = nz(rs.getString("nm_penyakit"));
                        if (d.diagnosaUtama.isEmpty()) {
                            d.kdDiagnosaUtama = kd;
                            d.diagnosaUtama = nm;
                        } else if (sek == 0) {
                            d.kdDiagnosaSekunder = kd;
                            d.diagnosaSekunder = nm;
                            sek++;
                        } else if (sek == 1) {
                            d.kdDiagnosaSekunder2 = kd;
                            d.diagnosaSekunder2 = nm;
                            sek++;
                        } else if (sek == 2) {
                            d.kdDiagnosaSekunder3 = kd;
                            d.diagnosaSekunder3 = nm;
                            sek++;
                        } else if (sek == 3) {
                            d.kdDiagnosaSekunder4 = kd;
                            d.diagnosaSekunder4 = nm;
                            sek++;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (nz(d.prosedurUtama).isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select pp.kode, ifnull(i.deskripsi_panjang,'') as nm_proc, pp.prioritas "
                    + "from prosedur_pasien pp left join icd9 i on pp.kode=i.kode "
                    + "where pp.no_rawat=? order by pp.prioritas asc")) {
                ps.setString(1, d.noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    int sek = 0;
                    while (rs.next()) {
                        String kd = nz(rs.getString("kode"));
                        String nm = nz(rs.getString("nm_proc"));
                        if (d.prosedurUtama.isEmpty()) {
                            d.kdProsedurUtama = kd;
                            d.prosedurUtama = nm;
                        } else if (sek == 0) {
                            d.kdProsedurSekunder = kd;
                            d.prosedurSekunder = nm;
                            sek++;
                        } else if (sek == 1) {
                            d.kdProsedurSekunder2 = kd;
                            d.prosedurSekunder2 = nm;
                            sek++;
                        } else if (sek == 2) {
                            d.kdProsedurSekunder3 = kd;
                            d.prosedurSekunder3 = nm;
                            sek++;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static String buildCompositionJson(Connection koneksi, ObjectMapper mapper, ResumeData d) {
        ObjectNode root = mapper.createObjectNode();
        root.put("resourceType", "Composition");
        if (!nz(d.existingId).isEmpty()) {
            root.put("id", nz(d.existingId));
        }

        ObjectNode identifier = root.putObject("identifier");
        identifier.put("system", "http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT());
        identifier.put("value", nz(d.noRawat).replace("/", ""));

        root.put("status", "final");

        ArrayNode category = root.putArray("category");
        category.addObject().putArray("coding").addObject()
                .put("system", SYS_LOINC)
                .put("code", "LP173421-1")
                .put("display", "Report");

        ObjectNode type = root.putObject("type");
        ArrayNode typeCoding = type.putArray("coding");
        if (d.ranap) {
            typeCoding.addObject()
                    .put("system", SYS_LOINC)
                    .put("code", "18842-5")
                    .put("display", "Discharge summary");
        } else if (d.igd) {
            typeCoding.addObject()
                    .put("system", SYS_LOINC)
                    .put("code", "75500-9")
                    .put("display", "Emergency department triage assessment note");
        } else {
            typeCoding.addObject()
                    .put("system", SYS_LOINC)
                    .put("code", "88645-7")
                    .put("display", "Outpatient hospital Discharge summary");
        }

        root.putObject("subject").put("reference", "Patient/" + nz(d.idPasien));
        root.put("date", resolveDateIso(d.tglRegIso, d.tglMasuk));

        String jenisLayanan = d.ranap ? "Rawat Inap" : (d.igd ? "IGD" : "Rawat Jalan");
        String tglJudul = formatTanggalIndo(d.tglMasuk);
        String title = "Resume Medis Pasien " + jenisLayanan + " " + nz(d.nmPasien)
                + (tglJudul.isEmpty() ? "" : " pada tanggal " + tglJudul);
        root.put("title", title.trim());

        root.putArray("author").addObject().put("reference", "Practitioner/" + nz(d.idDokter));
        if (!nz(d.idDokter).isEmpty()) {
            ObjectNode attester = root.putArray("attester").addObject();
            attester.put("mode", "legal");
            attester.put("time", resolveDateIso(d.tglRegIso, d.tglMasuk));
            attester.putObject("party").put("reference", "Practitioner/" + nz(d.idDokter));
        }
        root.putObject("custodian").put("reference", "Organization/" + koneksiDB.IDSATUSEHAT());
        root.putObject("encounter").put("reference", "Encounter/" + nz(d.idEncounter));

        ArrayNode sections = root.putArray("section");
        buildAnamnesisSection(koneksi, mapper, d, sections);
        buildPemeriksaanFisikSection(koneksi, mapper, d, sections);
        buildPerencanaanSection(koneksi, mapper, d, sections);
        buildPenunjangSection(koneksi, mapper, d, sections);
        buildDiagnosisSection(koneksi, mapper, d, sections);
        buildProsedurSection(koneksi, mapper, d, sections);
        buildFarmasiSection(koneksi, mapper, d, sections);
        buildDietSection(koneksi, mapper, d, sections);
        buildEdukasiSection(mapper, d, sections);
        buildKondisiPulangSection(mapper, d, sections);
        buildRencanaTindakLanjutSection(koneksi, mapper, d, sections);
        buildPerjalananKunjunganSection(mapper, d, sections);

        try {
            return mapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("Gagal menyusun JSON Composition Resume Medis: " + e.getMessage(), e);
        }
    }

    private static void buildAnamnesisSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        ArrayNode children = mapper.createArrayNode();

        // 1. Keluhan Utama (10154-3)
        String keluhanText;
        if (d.ranap) {
            StringBuilder sb = new StringBuilder();
            if (!nz(d.diagnosaAwal).isEmpty()) {
                sb.append("Diagnosa Awal Masuk : ").append(nz(d.diagnosaAwal)).append("\n");
            }
            if (!nz(d.alasan).isEmpty()) {
                sb.append("Alasan Masuk Dirawat : ").append(nz(d.alasan)).append("\n");
            }
            sb.append("Keluhan Utama Riwayat Penyakit : ").append(valOrDash(d.keluhanUtama));
            keluhanText = sb.toString();
        } else {
            keluhanText = "Keluhan utama dari riwayat penyakit yang positif : " + valOrDash(d.keluhanUtama);
        }
        children.add(makeLeafSection(mapper, "Keluhan Utama", SYS_LOINC, "10154-3",
                "Chief complaint Narrative - Reported", keluhanText, null));

        // 2. Riwayat Penyakit Keluarga (10157-6)
        Set<String> fmh = queryRefs(koneksi,
                "select id_familymemberhistory from satu_sehat_familymemberhistory where no_rawat=? and ifnull(id_familymemberhistory,'')<>''",
                "FamilyMemberHistory/", d.noRawat);
        if (!fmh.isEmpty()) {
            children.add(makeLeafSection(mapper, "Riwayat Penyakit Keluarga", SYS_LOINC, "10157-6",
                    "History of family member diseases Narrative", null, fmh));
        }

        // 3. Riwayat Alergi (48765-2)
        Set<String> alergiRefs = new LinkedHashSet<>();
        alergiRefs.addAll(queryRefs(koneksi,
                "select id_allergy from satu_sehat_allergyintolerance where no_rawat=? and ifnull(id_allergy,'')<>''",
                "AllergyIntolerance/", d.noRawat));
        alergiRefs.addAll(queryRefs(koneksi,
                "select id_allergy from satu_sehat_allergy where no_rawat=? and ifnull(id_allergy,'')<>''",
                "AllergyIntolerance/", d.noRawat));
        String alergiText = !nz(d.alergi).isEmpty() ? "Alergi / Reaksi Obat : " + nz(d.alergi) : null;
        if (!alergiRefs.isEmpty() || alergiText != null) {
            children.add(makeLeafSection(mapper, "Riwayat Alergi", SYS_LOINC, "48765-2",
                    "Allergies", alergiText, alergiRefs));
        }

        // 4. Riwayat Pengobatan (10160-0)
        Set<String> medStmtRefs = new LinkedHashSet<>();
        medStmtRefs.addAll(queryRefs(koneksi,
                "select ms.id_medicationstatement from satu_sehat_medicationstatement ms "
                + "inner join resep_obat ro on ms.no_resep=ro.no_resep "
                + "where ro.no_rawat=? and ifnull(ms.id_medicationstatement,'')<>''",
                "MedicationStatement/", d.noRawat));
        medStmtRefs.addAll(queryRefs(koneksi,
                "select ms.id_medicationstatement from satu_sehat_medicationstatement_racikan ms "
                + "inner join resep_obat ro on ms.no_resep=ro.no_resep "
                + "where ro.no_rawat=? and ifnull(ms.id_medicationstatement,'')<>''",
                "MedicationStatement/", d.noRawat));
        if (!medStmtRefs.isEmpty()) {
            children.add(makeLeafSection(mapper, "Riwayat Pengobatan", SYS_LOINC, "10160-0",
                    "History of Medication use Narrative", null, medStmtRefs));
        }

        if (children.size() > 0) {
            rootSections.add(makeParentSection(mapper, "Anamnesis", SYS_KEMKES, "TK000003", "Anamnesis", children));
        }
    }

    private static void buildPemeriksaanFisikSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        ArrayNode children = mapper.createArrayNode();

        Set<String> ttvRefs = new LinkedHashSet<>();
        String[] ttvTables = {
            "satu_sehat_observationttvtensi", "satu_sehat_observationttvsuhu", "satu_sehat_observationttvnadi",
            "satu_sehat_observationttvrespirasi", "satu_sehat_observationttvkesadaran", "satu_sehat_observationttvbb",
            "satu_sehat_observationttvtb", "satu_sehat_observationttvspo2", "satu_sehat_observationttvgcs",
            "satu_sehat_observationttvlp"
        };
        for (String tbl : ttvTables) {
            ttvRefs.addAll(queryRefs(koneksi,
                    "select id_observation from " + tbl + " where no_rawat=? and ifnull(id_observation,'')<>''",
                    "Observation/", d.noRawat));
        }
        ttvRefs.addAll(queryRefs(koneksi,
                "select distinct id_observation from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')<>''",
                "Observation/", d.noRawat));
        if (!ttvRefs.isEmpty()) {
            children.add(makeLeafSection(mapper, "Tanda Vital", SYS_LOINC, "8716-3",
                    "Vital signs", null, ttvRefs));
        }

        if (!nz(d.pemeriksaanFisik).isEmpty()) {
            children.add(makeLeafSection(mapper, "Pemeriksaan Fisik Head to Toe", SYS_LOINC, "10187-3",
                    "Review of systems Narrative - Reported",
                    "Pemeriksaan Fisik : " + nz(d.pemeriksaanFisik), null));
        }

        if (children.size() > 0) {
            rootSections.add(makeParentSection(mapper, "Pemeriksaan Fisik", SYS_KEMKES, "TK000007", "Pemeriksaan Fisik", children));
        }
    }

    private static void buildPerencanaanSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        Set<String> refs = new LinkedHashSet<>();
        refs.addAll(queryRefs(koneksi,
                "select id_clinicalimpression from satu_sehat_clinicalimpression where no_rawat=? and ifnull(id_clinicalimpression,'')<>''",
                "ClinicalImpression/", d.noRawat));
        refs.addAll(queryRefs(koneksi,
                "select id_goal from satu_sehat_goal where no_rawat=? and ifnull(id_goal,'')<>''",
                "Goal/", d.noRawat));
        refs.addAll(queryRefs(koneksi,
                "select id_careplan from satu_sehat_careplan where no_rawat=? and ifnull(id_careplan,'')<>''",
                "CarePlan/", d.noRawat));
        if (!refs.isEmpty()) {
            rootSections.add(makeLeafSection(mapper, "Perencanaan Perawatan", SYS_LOINC, "18776-5",
                    "Plan of care note", null, refs));
        }
    }

    private static void buildPenunjangSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        ArrayNode children = mapper.createArrayNode();

        // Laboratorium (11502-2)
        Set<String> labRefs = new LinkedHashSet<>();
        labRefs.addAll(queryRefs(koneksi,
                "select distinct sr.id_servicerequest from satu_sehat_servicerequest_lab sr "
                + "inner join permintaan_lab pl on sr.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(sr.id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct sr.id_servicerequest from satu_sehat_servicerequest_lab_mb sr "
                + "inner join permintaan_labmb pl on sr.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(sr.id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct sp.id_specimen from satu_sehat_specimen_lab sp "
                + "inner join permintaan_lab pl on sp.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(sp.id_specimen,'')<>''",
                "Specimen/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct sp.id_specimen from satu_sehat_specimen_lab_mb sp "
                + "inner join permintaan_labmb pl on sp.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(sp.id_specimen,'')<>''",
                "Specimen/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct o.id_observation from satu_sehat_observation_lab o "
                + "inner join permintaan_lab pl on o.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(o.id_observation,'')<>''",
                "Observation/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct o.id_observation from satu_sehat_observation_lab_mb o "
                + "inner join permintaan_labmb pl on o.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(o.id_observation,'')<>''",
                "Observation/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct dr.id_diagnosticreport from satu_sehat_diagnosticreport_lab dr "
                + "inner join permintaan_lab pl on dr.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(dr.id_diagnosticreport,'')<>''",
                "DiagnosticReport/", d.noRawat));
        labRefs.addAll(queryRefs(koneksi,
                "select distinct dr.id_diagnosticreport from satu_sehat_diagnosticreport_lab_mb dr "
                + "inner join permintaan_labmb pl on dr.noorder=pl.noorder "
                + "where pl.no_rawat=? and ifnull(dr.id_diagnosticreport,'')<>''",
                "DiagnosticReport/", d.noRawat));

        StringBuilder labText = new StringBuilder();
        if (d.ranap) {
            if (!nz(d.hasilLaborat).isEmpty()) {
                labText.append("Pemeriksaan Penunjang Laboratorium Terpenting : ").append(nz(d.hasilLaborat));
            }
            if (!nz(d.labBelum).isEmpty()) {
                if (labText.length() > 0) labText.append("\n");
                labText.append("Hasil Lab Yang Belum Selesai (Pending) : ").append(nz(d.labBelum));
            }
        } else if (!nz(d.hasilLaborat).isEmpty()) {
            labText.append("Hasil laboratorium yang positif : ").append(nz(d.hasilLaborat));
        }

        if (labText.length() > 0 || !labRefs.isEmpty()) {
            children.add(makeLeafSection(mapper, "Hasil Pemeriksaan Laboratorium", SYS_LOINC, "11502-2",
                    "Laboratory report", labText.length() > 0 ? labText.toString() : null, labRefs));
        }

        // Radiologi & Penunjang Lain (18782-3)
        Set<String> radRefs = new LinkedHashSet<>();
        radRefs.addAll(queryRefs(koneksi,
                "select distinct sr.id_servicerequest from satu_sehat_servicerequest_radiologi sr "
                + "inner join permintaan_radiologi pr on sr.noorder=pr.noorder "
                + "where pr.no_rawat=? and ifnull(sr.id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));
        radRefs.addAll(queryRefs(koneksi,
                "select distinct sp.id_specimen from satu_sehat_specimen_radiologi sp "
                + "inner join permintaan_radiologi pr on sp.noorder=pr.noorder "
                + "where pr.no_rawat=? and ifnull(sp.id_specimen,'')<>''",
                "Specimen/", d.noRawat));
        radRefs.addAll(queryRefs(koneksi,
                "select distinct o.id_observation from satu_sehat_observation_radiologi o "
                + "inner join permintaan_radiologi pr on o.noorder=pr.noorder "
                + "where pr.no_rawat=? and ifnull(o.id_observation,'')<>''",
                "Observation/", d.noRawat));
        radRefs.addAll(queryRefs(koneksi,
                "select distinct id_imagingstudy from satu_sehat_imagingstudy where no_rawat=? and ifnull(id_imagingstudy,'')<>''",
                "ImagingStudy/", d.noRawat));
        radRefs.addAll(queryRefs(koneksi,
                "select distinct dr.id_diagnosticreport from satu_sehat_diagnosticreport_radiologi dr "
                + "inner join permintaan_radiologi pr on dr.noorder=pr.noorder "
                + "where pr.no_rawat=? and ifnull(dr.id_diagnosticreport,'')<>''",
                "DiagnosticReport/", d.noRawat));

        String radText = null;
        if (!nz(d.pemeriksaanPenunjang).isEmpty()) {
            radText = (d.ranap ? "Pemeriksaan Penunjang Radiologi Terpenting : " : "Pemeriksaan penunjang yang positif : ")
                    + nz(d.pemeriksaanPenunjang);
        }

        if (radText != null || !radRefs.isEmpty()) {
            children.add(makeLeafSection(mapper, "Hasil Pemeriksaan Radiologi", SYS_LOINC, "18782-3",
                    "Radiology Study observation (narrative)", radText, radRefs));
        }

        if (children.size() > 0) {
            rootSections.add(makeParentSection(mapper, "Pemeriksaan Penunjang", SYS_KEMKES, "TK000009",
                    "Hasil Pemeriksaan Penunjang", children));
        }
    }

    private static void buildDiagnosisSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        String diagText = buildDiagnosaText(d);

        Set<String> refs = new LinkedHashSet<>();
        refs.addAll(queryRefs(koneksi,
                "select id_clinicalimpression from satu_sehat_clinicalimpression where no_rawat=? and ifnull(id_clinicalimpression,'')<>''",
                "ClinicalImpression/", d.noRawat));
        refs.addAll(queryRefs(koneksi,
                "select id_condition from satu_sehat_condition where no_rawat=? and ifnull(id_condition,'')<>''",
                "Condition/", d.noRawat));
        refs.addAll(queryRefs(koneksi,
                "select id_riskassessment from satu_sehat_riskassessment where no_rawat=? and ifnull(id_riskassessment,'')<>''",
                "RiskAssessment/", d.noRawat));

        if (!diagText.isEmpty() || !refs.isEmpty()) {
            ArrayNode children = mapper.createArrayNode();
            children.add(makeLeafSection(mapper, "Diagnosis Akhir", SYS_LOINC, "78375-3",
                    "Discharge diagnosis Narrative", diagText.isEmpty() ? null : diagText, refs));
            rootSections.add(makeParentSection(mapper, "Diagnosis", SYS_KEMKES, "TK000004", "Diagnosis", children));
        }
    }

    private static void buildProsedurSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        String procText = buildProsedurText(d);
        Set<String> refs = queryRefs(koneksi,
                "select id_procedure from satu_sehat_procedure where no_rawat=? and ifnull(id_procedure,'')<>''",
                "Procedure/", d.noRawat);

        if (!procText.isEmpty() || !refs.isEmpty()) {
            rootSections.add(makeLeafSection(mapper, "Tindakan/Prosedur Medis", SYS_KEMKES, "TK000005",
                    "Tindakan/Prosedur Medis", procText.isEmpty() ? null : procText, refs));
        }
    }

    private static void buildFarmasiSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        ArrayNode children = mapper.createArrayNode();

        // Obat Saat Kunjungan (42346-7)
        Set<String> obatKunjunganRefs = new LinkedHashSet<>();
        obatKunjunganRefs.addAll(queryRefs(koneksi,
                "select mr.id_medicationrequest from satu_sehat_medicationrequest mr "
                + "inner join resep_obat ro on mr.no_resep=ro.no_resep "
                + "where ro.no_rawat=? and ifnull(mr.id_medicationrequest,'')<>''",
                "MedicationRequest/", d.noRawat));
        obatKunjunganRefs.addAll(queryRefs(koneksi,
                "select mr.id_medicationrequest from satu_sehat_medicationrequest_racikan mr "
                + "inner join resep_obat ro on mr.no_resep=ro.no_resep "
                + "where ro.no_rawat=? and ifnull(mr.id_medicationrequest,'')<>''",
                "MedicationRequest/", d.noRawat));
        obatKunjunganRefs.addAll(queryRefs(koneksi,
                "select id_medicationdispense from satu_sehat_medicationdispense where no_rawat=? and ifnull(id_medicationdispense,'')<>''",
                "MedicationDispense/", d.noRawat));
        obatKunjunganRefs.addAll(queryRefs(koneksi,
                "select id_medicationadministration from satu_sehat_medicationadministration where no_rawat=? and ifnull(id_medicationadministration,'')<>''",
                "MedicationAdministration/", d.noRawat));

        String obatRsText = (d.ranap && !nz(d.obatDiRs).isEmpty())
                ? "Obat-obatan Selama Perawatan : " + nz(d.obatDiRs)
                : null;
        if (obatRsText != null || !obatKunjunganRefs.isEmpty()) {
            children.add(makeLeafSection(mapper, "Obat Saat Kunjungan", SYS_LOINC, "42346-7",
                    "Medications on admission (narrative)", obatRsText, obatKunjunganRefs));
        }

        // Obat Pulang (75311-1)
        if (!nz(d.obatPulang).isEmpty()) {
            String labelObatPulang = d.ranap ? "Obat-obatan waktu pulang : " : "Obat-obatan waktu pulang/nasihat : ";
            children.add(makeLeafSection(mapper, "Obat Pulang", SYS_LOINC, "75311-1",
                    "Discharge medications Narrative", labelObatPulang + nz(d.obatPulang), null));
        }

        if (children.size() > 0) {
            rootSections.add(makeParentSection(mapper, "Farmasi", SYS_KEMKES, "TK000013", "Obat", children));
        }
    }

    private static void buildDietSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        Set<String> dietRefs = queryRefs(koneksi,
                "select id_nutrition_order from satu_sehat_nutrition_order where no_rawat=? and ifnull(id_nutrition_order,'')<>''",
                "NutritionOrder/", d.noRawat);
        String dietText = (d.ranap && !nz(d.diet).isEmpty()) ? "Diet Selama Perawatan : " + nz(d.diet) : null;
        if (dietText != null || !dietRefs.isEmpty()) {
            ArrayNode children = mapper.createArrayNode();
            children.add(makeLeafSection(mapper, "Rekomendasi Diet", SYS_LOINC, "42344-2",
                    "Discharge diet (narrative)", dietText, dietRefs));
            ObjectNode dietParent = mapper.createObjectNode();
            dietParent.put("title", "Diet");
            dietParent.set("section", children);
            rootSections.add(dietParent);
        }
    }

    private static void buildEdukasiSection(ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        if (d.ranap && !nz(d.edukasi).isEmpty()) {
            rootSections.add(makeLeafSection(mapper, "Edukasi", SYS_LOINC, "34895-3",
                    "Education note", "Instruksi/Anjuran Dan Edukasi (Follow Up) : " + nz(d.edukasi), null));
        }
    }

    private static void buildKondisiPulangSection(ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        StringBuilder sb = new StringBuilder();
        if (d.ranap) {
            String keadaanFull = combineKet(d.keadaan, d.ketKeadaan);
            String caraFull = combineKet(d.caraKeluar, d.ketKeluar);
            if (!keadaanFull.isEmpty()) {
                sb.append("Keadaan Pulang : ").append(keadaanFull);
            }
            if (!caraFull.isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("Cara Keluar : ").append(caraFull);
            }
        } else if (!nz(d.kondisiPulang).isEmpty()) {
            sb.append("Kondisi pasien pulang : ").append(nz(d.kondisiPulang));
        }
        if (sb.length() > 0) {
            rootSections.add(makeLeafSection(mapper, "Kondisi Saat Meninggalkan Rumah Sakit", SYS_LOINC, "10184-0",
                    "Hospital discharge physical findings Narrative", sb.toString(), null));
        }
    }

    private static void buildRencanaTindakLanjutSection(Connection koneksi, ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        StringBuilder sb = new StringBuilder();
        if (d.ranap) {
            String lanjutFull = combineKet(d.dilanjutkan, d.ketDilanjutkan);
            if (!lanjutFull.isEmpty()) {
                sb.append("Dilanjutkan : ").append(lanjutFull);
            }
            if (!nz(d.kontrol).isEmpty() && !nz(d.kontrol).startsWith("0000-00-00")) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("Tanggal Kontrol : ").append(nz(d.kontrol));
            }
        }

        Set<String> srRefs = new LinkedHashSet<>();
        srRefs.addAll(queryRefs(koneksi,
                "select sp.id_servicerequest from satu_sehat_spri sp "
                + "inner join bridging_surat_pri_bpjs b on sp.no_surat=b.no_surat "
                + "where b.no_rawat=? and ifnull(sp.id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));
        srRefs.addAll(queryRefs(koneksi,
                "select id_servicerequest from satu_sehat_servicerequest_spri where no_rawat=? and ifnull(id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));
        srRefs.addAll(queryRefs(koneksi,
                "select id_servicerequest from satu_sehat_servicerequest_kontrol where no_rawat=? and ifnull(id_servicerequest,'')<>''",
                "ServiceRequest/", d.noRawat));

        if (sb.length() > 0 || !srRefs.isEmpty()) {
            rootSections.add(makeLeafSection(mapper, "Rencana Tindak Lanjut", SYS_LOINC, "8653-8",
                    "Hospital Discharge instructions", sb.length() > 0 ? sb.toString() : null, srRefs));
        }
    }

    private static void buildPerjalananKunjunganSection(ObjectMapper mapper, ResumeData d, ArrayNode rootSections) {
        String narrative = d.ranap ? buildNarasiLengkapRanap(d) : buildNarasiLengkapRalan(d);
        rootSections.add(makeLeafSection(mapper, "Perjalanan Kunjungan Pasien", SYS_LOINC, "8648-8",
                "Hospital course Narrative", narrative, null));
    }

    private static String buildNarasiLengkapRalan(ResumeData d) {
        StringBuilder sb = new StringBuilder();
        sb.append("RESUME MEDIS PASIEN\n");
        appendIdentitasNarasi(sb, d);
        sb.append("\nKeluhan utama dari riwayat penyakit yang positif :\n").append(valOrDash(d.keluhanUtama)).append("\n");
        sb.append("\nJalannya penyakit selama perawatan :\n").append(valOrDash(d.jalannyaPenyakit)).append("\n");
        sb.append("\nPemeriksaan penunjang yang positif :\n").append(valOrDash(d.pemeriksaanPenunjang)).append("\n");
        sb.append("\nHasil laboratorium yang positif :\n").append(valOrDash(d.hasilLaborat)).append("\n");

        String diagText = buildDiagnosaText(d);
        if (!diagText.isEmpty()) {
            sb.append("\n").append(diagText).append("\n");
        }
        String procText = buildProsedurText(d);
        if (!procText.isEmpty()) {
            sb.append(procText).append("\n");
        }

        sb.append("\nKondisi pasien pulang : ").append(valOrDash(d.kondisiPulang)).append("\n");
        sb.append("Obat-obatan waktu pulang/nasihat :\n").append(valOrDash(d.obatPulang)).append("\n");
        if (!nz(d.nmDokter).isEmpty()) {
            sb.append("\nDokter Penanggung Jawab : ").append(nz(d.nmDokter));
        }
        return sb.toString();
    }

    private static String buildNarasiLengkapRanap(ResumeData d) {
        StringBuilder sb = new StringBuilder();
        sb.append("RESUME MEDIS PASIEN\n");
        appendIdentitasNarasi(sb, d);
        sb.append("\nDiagnosa Awal Masuk : ").append(valOrDash(d.diagnosaAwal)).append("\n");
        sb.append("Alasan Masuk Dirawat : ").append(valOrDash(d.alasan)).append("\n");
        sb.append("\nKeluhan Utama Riwayat Penyakit :\n").append(valOrDash(d.keluhanUtama)).append("\n");
        sb.append("\nPemeriksaan Fisik :\n").append(valOrDash(d.pemeriksaanFisik)).append("\n");
        sb.append("\nJalannya Penyakit Selama Perawatan :\n").append(valOrDash(d.jalannyaPenyakit)).append("\n");
        sb.append("\nPemeriksaan Penunjang Radiologi Terpenting :\n").append(valOrDash(d.pemeriksaanPenunjang)).append("\n");
        sb.append("\nPemeriksaan Penunjang Laboratorium Terpenting :\n").append(valOrDash(d.hasilLaborat)).append("\n");
        if (!nz(d.tindakanDanOperasi).isEmpty()) {
            sb.append("\nTindakan/Operasi Selama Perawatan :\n").append(nz(d.tindakanDanOperasi)).append("\n");
        }
        if (!nz(d.obatDiRs).isEmpty()) {
            sb.append("\nObat-obatan Selama Perawatan :\n").append(nz(d.obatDiRs)).append("\n");
        }

        String diagText = buildDiagnosaText(d);
        if (!diagText.isEmpty()) {
            sb.append("\n").append(diagText).append("\n");
        }
        String procText = buildProsedurText(d);
        if (!procText.isEmpty()) {
            sb.append(procText).append("\n");
        }

        if (!nz(d.alergi).isEmpty()) {
            sb.append("\nAlergi / Reaksi Obat : ").append(nz(d.alergi)).append("\n");
        }
        if (!nz(d.diet).isEmpty()) {
            sb.append("Diet Selama Perawatan :\n").append(nz(d.diet)).append("\n");
        }
        if (!nz(d.labBelum).isEmpty()) {
            sb.append("Hasil Lab Yang Belum Selesai (Pending) :\n").append(nz(d.labBelum)).append("\n");
        }
        if (!nz(d.edukasi).isEmpty()) {
            sb.append("Instruksi/Anjuran Dan Edukasi (Follow Up) :\n").append(nz(d.edukasi)).append("\n");
        }

        sb.append("\nKeadaan Pulang : ").append(valOrDash(combineKet(d.keadaan, d.ketKeadaan))).append("\n");
        sb.append("Cara Keluar : ").append(valOrDash(combineKet(d.caraKeluar, d.ketKeluar))).append("\n");
        sb.append("Dilanjutkan : ").append(valOrDash(combineKet(d.dilanjutkan, d.ketDilanjutkan))).append("\n");
        if (!nz(d.kontrol).isEmpty() && !nz(d.kontrol).startsWith("0000-00-00")) {
            sb.append("Tanggal Kontrol : ").append(nz(d.kontrol)).append("\n");
        }
        sb.append("\nObat-obatan waktu pulang :\n").append(valOrDash(d.obatPulang)).append("\n");
        if (!nz(d.nmDokter).isEmpty()) {
            sb.append("\nDokter Penanggung Jawab : ").append(nz(d.nmDokter));
        }
        return sb.toString();
    }

    private static void appendIdentitasNarasi(StringBuilder sb, ResumeData d) {
        if (!nz(d.nmPasien).isEmpty()) sb.append("Nama Pasien : ").append(nz(d.nmPasien)).append("\n");
        if (!nz(d.noRm).isEmpty()) sb.append("No. Rekam Medis : ").append(nz(d.noRm)).append("\n");
        if (!nz(d.umur).trim().isEmpty()) sb.append("Umur : ").append(nz(d.umur).trim()).append("\n");
        if (!nz(d.jk).isEmpty()) sb.append("Jenis Kelamin : ").append(nz(d.jk)).append("\n");
        if (!nz(d.ruang).isEmpty()) sb.append("Ruang : ").append(nz(d.ruang)).append("\n");
        if (!nz(d.tglMasuk).isEmpty()) sb.append("Tanggal Masuk : ").append(formatTanggalIndo(d.tglMasuk)).append("\n");
        if (!nz(d.tglKeluar).isEmpty()) sb.append("Tanggal Keluar : ").append(formatTanggalIndo(d.tglKeluar)).append("\n");
    }

    private static String buildDiagnosaText(ResumeData d) {
        StringBuilder sb = new StringBuilder();
        if (!nz(d.diagnosaUtama).isEmpty() || !nz(d.kdDiagnosaUtama).isEmpty()) {
            sb.append("Diagnosa Akhir :\n");
            sb.append("- Diagnosa Utama : ").append(formatKodeItem(d.diagnosaUtama, d.kdDiagnosaUtama));
        }
        String[][] sek = {
            {d.diagnosaSekunder, d.kdDiagnosaSekunder},
            {d.diagnosaSekunder2, d.kdDiagnosaSekunder2},
            {d.diagnosaSekunder3, d.kdDiagnosaSekunder3},
            {d.diagnosaSekunder4, d.kdDiagnosaSekunder4}
        };
        boolean headerSek = false;
        for (int idx = 0; idx < sek.length; idx++) {
            if (!nz(sek[idx][0]).isEmpty() || !nz(sek[idx][1]).isEmpty()) {
                if (sb.length() == 0) {
                    sb.append("Diagnosa Akhir :");
                }
                if (!headerSek) {
                    sb.append("\n- Diagnosa Sekunder :");
                    headerSek = true;
                }
                sb.append("\n").append(idx + 1).append(". ").append(formatKodeItem(sek[idx][0], sek[idx][1]));
            }
        }
        return sb.toString();
    }

    private static String buildProsedurText(ResumeData d) {
        StringBuilder sb = new StringBuilder();
        if (!nz(d.prosedurUtama).isEmpty() || !nz(d.kdProsedurUtama).isEmpty()) {
            sb.append("- Prosedur/Tindakan Utama : ").append(formatKodeItem(d.prosedurUtama, d.kdProsedurUtama));
        }
        String[][] sek = {
            {d.prosedurSekunder, d.kdProsedurSekunder},
            {d.prosedurSekunder2, d.kdProsedurSekunder2},
            {d.prosedurSekunder3, d.kdProsedurSekunder3}
        };
        boolean headerSek = false;
        for (int idx = 0; idx < sek.length; idx++) {
            if (!nz(sek[idx][0]).isEmpty() || !nz(sek[idx][1]).isEmpty()) {
                if (!headerSek) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append("- Prosedur/Tindakan Sekunder :");
                    headerSek = true;
                }
                sb.append("\n").append(idx + 1).append(". ").append(formatKodeItem(sek[idx][0], sek[idx][1]));
            }
        }
        if (d.ranap && !nz(d.tindakanDanOperasi).isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("Tindakan/Operasi Selama Perawatan : ").append(nz(d.tindakanDanOperasi));
        }
        return sb.toString();
    }

    private static ObjectNode makeParentSection(ObjectMapper mapper, String title, String system, String code,
            String display, ArrayNode children) {
        ObjectNode sec = mapper.createObjectNode();
        sec.put("title", title);
        sec.putObject("code").putArray("coding").addObject()
                .put("system", system)
                .put("code", code)
                .put("display", display);
        sec.set("section", children);
        return sec;
    }

    private static ObjectNode makeLeafSection(ObjectMapper mapper, String title, String system, String code,
            String display, String plainText, Set<String> entries) {
        ObjectNode sec = mapper.createObjectNode();
        sec.put("title", title);
        sec.putObject("code").putArray("coding").addObject()
                .put("system", system)
                .put("code", code)
                .put("display", display);
        if (plainText != null && !plainText.trim().isEmpty()) {
            ObjectNode text = sec.putObject("text");
            text.put("status", "additional");
            text.put("div", toXhtmlDiv(plainText));
        }
        if (entries != null && !entries.isEmpty()) {
            ArrayNode entryArr = sec.putArray("entry");
            for (String ref : entries) {
                entryArr.addObject().put("reference", ref);
            }
        }
        return sec;
    }

    private static String toXhtmlDiv(String plainText) {
        String esc = nz(plainText)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("\r\n", "<br/>")
                .replace("\r", "<br/>")
                .replace("\n", "<br/>");
        return "<div xmlns=\"" + XHTML_NS + "\">" + esc + "</div>";
    }

    private static Set<String> queryRefs(Connection koneksi, String sql, String prefix, String noRawat) {
        Set<String> refs = new LinkedHashSet<>();
        if (koneksi == null || nz(noRawat).isEmpty()) {
            return refs;
        }
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = nz(rs.getString(1));
                    if (!id.isEmpty()) {
                        refs.add(prefix + id);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return refs;
    }

    private static String resolveDateIso(String tglRegIso, String tglMasuk) {
        String iso = nz(tglRegIso);
        if (!iso.isEmpty() && iso.contains("T")) {
            return iso;
        }
        return formatIsoDateTime(tglMasuk, "");
    }

    public static String formatIsoDateTime(String tgl, String jam) {
        String t = nz(tgl);
        if (t.isEmpty() || t.startsWith("0000-00-00")) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            return sdf.format(new Date(System.currentTimeMillis() - 15000));
        }
        if (t.contains(" ")) {
            String[] parts = t.split("\\s+");
            t = parts[0];
            if (nz(jam).isEmpty() && parts.length > 1) {
                jam = parts[1];
            }
        }
        String j = nz(jam);
        if (j.isEmpty()) {
            j = "08:00:00";
        } else if (j.length() == 5) {
            j = j + ":00";
        } else if (j.length() > 8) {
            j = j.substring(0, 8);
        }
        return t + "T" + j + "+07:00";
    }

    public static String formatTanggalIndo(String tgl) {
        String t = nz(tgl);
        if (t.isEmpty() || t.startsWith("0000-00-00")) {
            return "";
        }
        if (t.contains(" ")) {
            t = t.split("\\s+")[0];
        }
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd").parse(t);
            SimpleDateFormat out = new SimpleDateFormat("dd MMMM yyyy", new Locale("id", "ID"));
            return out.format(d);
        } catch (Exception e) {
            return t;
        }
    }

    private static String combineKet(String utama, String ket) {
        String u = nz(utama);
        String k = nz(ket);
        if (u.isEmpty()) return k;
        if (k.isEmpty()) return u;
        return u + ", " + k;
    }

    private static String formatKodeItem(String nama, String kode) {
        String n = nz(nama);
        String k = nz(kode);
        if (n.isEmpty() && k.isEmpty()) return "-";
        if (k.isEmpty()) return n;
        if (n.isEmpty()) return "(" + k + ")";
        return n + " (" + k + ")";
    }

    private static String valOrDash(String s) {
        String v = nz(s);
        return v.isEmpty() ? "-" : v;
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }
}
