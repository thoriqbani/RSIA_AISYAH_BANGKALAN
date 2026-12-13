package khanzahmsservicesatusehat;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinkronisasi Use Case 09 (Neonatus) & SHK pada layanan background KhanzaHMSServiceSatuSehat.
 * Sumber data nyata: penilaian_bayi_baru_lahir, penilaian_medis_ranap_neonatus, pasien_bayi,
 * penilaian_awal_keperawatan_ranap_neonatus, catatan_resusitasi_bayi, stunting_pengukuran,
 * kamar_inap, detail_pemberian_obat, dan skrining_hipotiroid_kongenital.
 */
public class ServiceNeonatusSync {
    private final SatuSehatSyncContext ctx;

    public ServiceNeonatusSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        ensureTables();
        syncNeonatusAssessments(tgl1, tgl2);
        syncShk(tgl1, tgl2);
    }

    private void ensureTables() {
        Connection conn = ctx.getConnection();
        try (Statement st = conn.createStatement()) {
            st.execute(
                "CREATE TABLE IF NOT EXISTS satu_sehat_neonatus_resource (" +
                "no_rawat varchar(17) NOT NULL,jenis_item varchar(60) NOT NULL," +
                "resource_type varchar(40) NOT NULL,id_resource varchar(80) DEFAULT NULL," +
                "kode varchar(60) DEFAULT NULL,keterangan varchar(255) DEFAULT NULL," +
                "status_kirim varchar(30) DEFAULT NULL,pesan_error text DEFAULT NULL," +
                "tgl_kirim datetime DEFAULT NULL,PRIMARY KEY (no_rawat, jenis_item)," +
                "KEY idx_id_resource (id_resource)) ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci"
            );
            st.execute(
                "CREATE TABLE IF NOT EXISTS satu_sehat_shk (" +
                "no_rawat varchar(17) NOT NULL,tanggal datetime NOT NULL," +
                "id_procedure varchar(60) DEFAULT NULL,id_servicerequest varchar(60) DEFAULT NULL," +
                "id_specimen varchar(60) DEFAULT NULL,id_observation_tsh varchar(60) DEFAULT NULL," +
                "id_observation_ft4 varchar(60) DEFAULT NULL,id_observation_kesimpulan varchar(60) DEFAULT NULL," +
                "id_diagnosticreport varchar(60) DEFAULT NULL,status_kirim varchar(30) DEFAULT NULL," +
                "pesan_error text DEFAULT NULL,tgl_kirim datetime DEFAULT NULL,PRIMARY KEY (no_rawat, tanggal)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci"
            );
            try {
                st.execute("ALTER TABLE satu_sehat_shk ADD COLUMN id_procedure varchar(60) DEFAULT NULL AFTER tanggal");
            } catch (Exception ignored) {}
        } catch (Exception e) {
            ctx.log("[Neonatus] Error ensureTables: " + e.getMessage());
        }
    }

    private void syncNeonatusAssessments(String tgl1, String tgl2) {
        String sql =
            "SELECT rp.no_rawat, rp.no_rkm_medis, rp.kd_dokter, p.nm_pasien, p.jk, p.tgl_lahir, p.gol_darah, p.no_ktp, " +
            "sse.id_encounter " +
            "FROM reg_periksa rp " +
            "INNER JOIN pasien p ON rp.no_rkm_medis=p.no_rkm_medis " +
            "INNER JOIN satu_sehat_encounter sse ON sse.no_rawat=rp.no_rawat " +
            "LEFT JOIN (SELECT no_rawat, MAX(tgl_keluar) AS tgl_keluar FROM kamar_inap GROUP BY no_rawat) ki ON ki.no_rawat=rp.no_rawat " +
            "WHERE (rp.tgl_registrasi BETWEEN ? AND ? OR ki.tgl_keluar BETWEEN ? AND ?) " +
            "AND (EXISTS (SELECT 1 FROM penilaian_bayi_baru_lahir b WHERE b.no_rawat=rp.no_rawat) " +
            "  OR EXISTS (SELECT 1 FROM penilaian_medis_ranap_neonatus m WHERE m.no_rawat=rp.no_rawat))";

        int processed = 0, sent = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String jk = SatuSehatSyncContext.safe(rs.getString("jk"));
                    String tglLahir = SatuSehatSyncContext.safe(rs.getString("tgl_lahir"));
                    String golDarah = SatuSehatSyncContext.safe(rs.getString("gol_darah"));
                    String nik = SatuSehatSyncContext.safe(rs.getString("no_ktp"));
                    String kdDokReg = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    if (idEnc.isEmpty()) continue;

                    String idPasien = ctx.resolvePatientByNikOrVisit(noRawat, nik);
                    if (idPasien.isEmpty()) idPasien = ctx.resolvePatient(noRawat, noRm, nik, nmPasien);
                    if (idPasien.isEmpty()) continue;

                    processed++;
                    sent += syncSingleNeonatus(noRawat, noRm, nmPasien, jk, tglLahir, golDarah, kdDokReg, idPasien, idEnc);
                }
            }
        } catch (Exception e) {
            ctx.log("[Neonatus] Error syncNeonatusAssessments: " + e.getMessage());
        }
        if (processed > 0 || sent > 0) {
            ctx.log("[Neonatus] Selesai: " + processed + " kunjungan diproses, " + sent + " resource baru terkirim.");
        }
    }

    private int syncSingleNeonatus(String noRawat, String noRm, String nmPasien, String jk, String tglLahir,
            String golDarah, String kdDokReg, String idPasien, String idEnc) {
        int count = 0;
        Connection conn = ctx.getConnection();
        Map<String, String> existing = loadTrackedIds(conn, noRawat);

        String pbJam = "", pbBb = "", pbPb = "", pbLk = "", pbAnak = "", pbRes = "", pbObat = "";
        String pbF1 = "", pbU1 = "", pbT1 = "", pbR1 = "", pbW1 = "", pbN1 = "";
        String pbF5 = "", pbU5 = "", pbT5 = "", pbR5 = "", pbW5 = "", pbN5 = "";
        String pbF10 = "", pbU10 = "", pbT10 = "", pbR10 = "", pbW10 = "", pbN10 = "";
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT jam_lahir, berat_badan, panjang_badan, lingkar_kepala, anakke, resusitas, obat_diberikan, " +
                "f1,u1,t1,r1,w1,n1,f5,u5,t5,r5,w5,n5,f10,u10,t10,r10,w10,n10 FROM pasien_bayi WHERE no_rkm_medis=? LIMIT 1")) {
            ps.setString(1, noRm);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pbJam = SatuSehatSyncContext.safe(rs.getString("jam_lahir"));
                    pbBb = SatuSehatSyncContext.safe(rs.getString("berat_badan"));
                    pbPb = SatuSehatSyncContext.safe(rs.getString("panjang_badan"));
                    pbLk = SatuSehatSyncContext.safe(rs.getString("lingkar_kepala"));
                    pbAnak = SatuSehatSyncContext.safe(rs.getString("anakke"));
                    pbRes = SatuSehatSyncContext.safe(rs.getString("resusitas"));
                    pbObat = SatuSehatSyncContext.safe(rs.getString("obat_diberikan"));
                    pbF1 = SatuSehatSyncContext.safe(rs.getString("f1")); pbU1 = SatuSehatSyncContext.safe(rs.getString("u1"));
                    pbT1 = SatuSehatSyncContext.safe(rs.getString("t1")); pbR1 = SatuSehatSyncContext.safe(rs.getString("r1"));
                    pbW1 = SatuSehatSyncContext.safe(rs.getString("w1")); pbN1 = SatuSehatSyncContext.safe(rs.getString("n1"));
                    pbF5 = SatuSehatSyncContext.safe(rs.getString("f5")); pbU5 = SatuSehatSyncContext.safe(rs.getString("u5"));
                    pbT5 = SatuSehatSyncContext.safe(rs.getString("t5")); pbR5 = SatuSehatSyncContext.safe(rs.getString("r5"));
                    pbW5 = SatuSehatSyncContext.safe(rs.getString("w5")); pbN5 = SatuSehatSyncContext.safe(rs.getString("n5"));
                    pbF10 = SatuSehatSyncContext.safe(rs.getString("f10")); pbU10 = SatuSehatSyncContext.safe(rs.getString("u10"));
                    pbT10 = SatuSehatSyncContext.safe(rs.getString("t10")); pbR10 = SatuSehatSyncContext.safe(rs.getString("r10"));
                    pbW10 = SatuSehatSyncContext.safe(rs.getString("w10")); pbN10 = SatuSehatSyncContext.safe(rs.getString("n10"));
                }
            }
        } catch (Exception ignored) {}

        String pbbTgl = "", pbbDok = "", pbbUk = "", pbbUrutan = "", pbbBb = "", pbbPb = "", pbbLk = "";
        String pbbRes = "", pbbKetRes = "", pbbObat = "", pbbKetUmum = "", pbbKetBayi = "", pbbTata = "";
        String pbbKulit = "", pbbKetKulit = "", pbbKep = "", pbbKetKep = "", pbbMata = "", pbbKetMata = "";
        String pbbPerut = "", pbbKetPerut = "", pbbTp = "", pbbKetTp = "", pbbKel = "", pbbKetKel = "";
        String pbbPung = "", pbbKetPung = "", pbbAnus = "", pbbKetAnus = "";
        String pbbF1 = "", pbbU1 = "", pbbT1 = "", pbbR1 = "", pbbW1 = "", pbbN1 = "";
        String pbbF5 = "", pbbU5 = "", pbbT5 = "", pbbR5 = "", pbbW5 = "", pbbN5 = "";
        String pbbF10 = "", pbbU10 = "", pbbT10 = "", pbbR10 = "", pbbW10 = "", pbbN10 = "";
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT tanggal, kd_dokter, umur_kehamilan, urutan_kehamilan, bblahir, panjang_badan, lingkar_kepala, " +
                "resusitasi_saat_lahir, keterangan_resusitasi_saat_lahir, obat_diberikan_saat_lahir, keterangan_lainnya_keadaan_bayi, keterangan_kondisi_umum, " +
                "kulit, keterangan_kulit, kepala, keterangan_kepala, mata, keterangan_mata, perut, keterangan_perut, " +
                "tali_pusat, keterangan_tali_pusat, alat_kelamin, keterangan_alat_kelamin, ruas_tulang_belakang, keterangan_ruas_tulang_belakang, " +
                "anus, keterangan_anus, tatalaksana, f1,u1,t1,r1,w1,n1,f5,u5,t5,r5,w5,n5,f10,u10,t10,r10,w10,n10 " +
                "FROM penilaian_bayi_baru_lahir WHERE no_rawat=? LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pbbTgl = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                    pbbDok = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                    pbbUk = SatuSehatSyncContext.safe(rs.getString("umur_kehamilan"));
                    pbbUrutan = SatuSehatSyncContext.safe(rs.getString("urutan_kehamilan"));
                    pbbBb = SatuSehatSyncContext.safe(rs.getString("bblahir"));
                    pbbPb = SatuSehatSyncContext.safe(rs.getString("panjang_badan"));
                    pbbLk = SatuSehatSyncContext.safe(rs.getString("lingkar_kepala"));
                    pbbRes = SatuSehatSyncContext.safe(rs.getString("resusitasi_saat_lahir"));
                    pbbKetRes = SatuSehatSyncContext.safe(rs.getString("keterangan_resusitasi_saat_lahir"));
                    pbbObat = SatuSehatSyncContext.safe(rs.getString("obat_diberikan_saat_lahir"));
                    pbbKetBayi = SatuSehatSyncContext.safe(rs.getString("keterangan_lainnya_keadaan_bayi"));
                    pbbKetUmum = SatuSehatSyncContext.safe(rs.getString("keterangan_kondisi_umum"));
                    pbbKulit = SatuSehatSyncContext.safe(rs.getString("kulit")); pbbKetKulit = SatuSehatSyncContext.safe(rs.getString("keterangan_kulit"));
                    pbbKep = SatuSehatSyncContext.safe(rs.getString("kepala")); pbbKetKep = SatuSehatSyncContext.safe(rs.getString("keterangan_kepala"));
                    pbbMata = SatuSehatSyncContext.safe(rs.getString("mata")); pbbKetMata = SatuSehatSyncContext.safe(rs.getString("keterangan_mata"));
                    pbbPerut = SatuSehatSyncContext.safe(rs.getString("perut")); pbbKetPerut = SatuSehatSyncContext.safe(rs.getString("keterangan_perut"));
                    pbbTp = SatuSehatSyncContext.safe(rs.getString("tali_pusat")); pbbKetTp = SatuSehatSyncContext.safe(rs.getString("keterangan_tali_pusat"));
                    pbbKel = SatuSehatSyncContext.safe(rs.getString("alat_kelamin")); pbbKetKel = SatuSehatSyncContext.safe(rs.getString("keterangan_alat_kelamin"));
                    pbbPung = SatuSehatSyncContext.safe(rs.getString("ruas_tulang_belakang")); pbbKetPung = SatuSehatSyncContext.safe(rs.getString("keterangan_ruas_tulang_belakang"));
                    pbbAnus = SatuSehatSyncContext.safe(rs.getString("anus")); pbbKetAnus = SatuSehatSyncContext.safe(rs.getString("keterangan_anus"));
                    pbbTata = SatuSehatSyncContext.safe(rs.getString("tatalaksana"));
                    pbbF1 = SatuSehatSyncContext.safe(rs.getString("f1")); pbbU1 = SatuSehatSyncContext.safe(rs.getString("u1"));
                    pbbT1 = SatuSehatSyncContext.safe(rs.getString("t1")); pbbR1 = SatuSehatSyncContext.safe(rs.getString("r1"));
                    pbbW1 = SatuSehatSyncContext.safe(rs.getString("w1")); pbbN1 = SatuSehatSyncContext.safe(rs.getString("n1"));
                    pbbF5 = SatuSehatSyncContext.safe(rs.getString("f5")); pbbU5 = SatuSehatSyncContext.safe(rs.getString("u5"));
                    pbbT5 = SatuSehatSyncContext.safe(rs.getString("t5")); pbbR5 = SatuSehatSyncContext.safe(rs.getString("r5"));
                    pbbW5 = SatuSehatSyncContext.safe(rs.getString("w5")); pbbN5 = SatuSehatSyncContext.safe(rs.getString("n5"));
                    pbbF10 = SatuSehatSyncContext.safe(rs.getString("f10")); pbbU10 = SatuSehatSyncContext.safe(rs.getString("u10"));
                    pbbT10 = SatuSehatSyncContext.safe(rs.getString("t10")); pbbR10 = SatuSehatSyncContext.safe(rs.getString("r10"));
                    pbbW10 = SatuSehatSyncContext.safe(rs.getString("w10")); pbbN10 = SatuSehatSyncContext.safe(rs.getString("n10"));
                }
            }
        } catch (Exception ignored) {}

        String pmrnTgl = "", pmrnDok = "", pmrnUk = "", pmrnFaktor = "", pmrnKetFaktor = "", pmrnTglPartus = "", pmrnImd = "";
        String pmrnBb = "", pmrnPb = "", pmrnLk = "", pmrnNadi = "", pmrnSuhu = "", pmrnRr = "";
        String pmrnKulit = "", pmrnKetKulit = "", pmrnKep = "", pmrnKetKep = "", pmrnMata = "", pmrnKetMata = "";
        String pmrnMulut = "", pmrnKetMulut = "", pmrnAbd = "", pmrnKetAbd = "", pmrnGen = "", pmrnKetGen = "";
        String pmrnAnus = "", pmrnKetAnus = "", pmrnMusk = "", pmrnKetMusk = "", pmrnKelLain = "", pmrnTata = "", pmrnEdu = "";
        String pmrnF1 = "", pmrnU1 = "", pmrnT1 = "", pmrnR1 = "", pmrnW1 = "", pmrnN1 = "";
        String pmrnF5 = "", pmrnU5 = "", pmrnT5 = "", pmrnR5 = "", pmrnW5 = "", pmrnN5 = "";
        String pmrnF10 = "", pmrnU10 = "", pmrnT10 = "", pmrnR10 = "", pmrnW10 = "", pmrnN10 = "";
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT tanggal, kd_dokter, usiahamil, faktor_risiko_neonatal, keterangan_faktor_risiko_neonatal, " +
                "tanggal_persalinan, inisiasi_menyusui, nadi, rr, suhu, bb, pb, lk, " +
                "kulit, keterangan_kulit, kepala, keterangan_kepala, mata, keterangan_mata, mulut, keterangan_mulut, " +
                "abdomen, keterangan_abdomen, genitalia, keterangan_genitalia, anus, keterangan_anus, muskulos, keterangan_muskulos, " +
                "kelainan_lainnya, tata, edukasi, f1,u1,t1,r1,w1,n1,f5,u5,t5,r5,w5,n5,f10,u10,t10,r10,w10,n10 " +
                "FROM penilaian_medis_ranap_neonatus WHERE no_rawat=? LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pmrnTgl = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                    pmrnDok = SatuSehatSyncContext.safe(rs.getString("kd_dokter"));
                    pmrnUk = SatuSehatSyncContext.safe(rs.getString("usiahamil"));
                    pmrnFaktor = SatuSehatSyncContext.safe(rs.getString("faktor_risiko_neonatal"));
                    pmrnKetFaktor = SatuSehatSyncContext.safe(rs.getString("keterangan_faktor_risiko_neonatal"));
                    pmrnTglPartus = SatuSehatSyncContext.safe(rs.getString("tanggal_persalinan"));
                    pmrnImd = SatuSehatSyncContext.safe(rs.getString("inisiasi_menyusui"));
                    pmrnNadi = SatuSehatSyncContext.safe(rs.getString("nadi"));
                    pmrnRr = SatuSehatSyncContext.safe(rs.getString("rr"));
                    pmrnSuhu = SatuSehatSyncContext.safe(rs.getString("suhu"));
                    pmrnBb = SatuSehatSyncContext.safe(rs.getString("bb"));
                    pmrnPb = SatuSehatSyncContext.safe(rs.getString("pb"));
                    pmrnLk = SatuSehatSyncContext.safe(rs.getString("lk"));
                    pmrnKulit = SatuSehatSyncContext.safe(rs.getString("kulit")); pmrnKetKulit = SatuSehatSyncContext.safe(rs.getString("keterangan_kulit"));
                    pmrnKep = SatuSehatSyncContext.safe(rs.getString("kepala")); pmrnKetKep = SatuSehatSyncContext.safe(rs.getString("keterangan_kepala"));
                    pmrnMata = SatuSehatSyncContext.safe(rs.getString("mata")); pmrnKetMata = SatuSehatSyncContext.safe(rs.getString("keterangan_mata"));
                    pmrnMulut = SatuSehatSyncContext.safe(rs.getString("mulut")); pmrnKetMulut = SatuSehatSyncContext.safe(rs.getString("keterangan_mulut"));
                    pmrnAbd = SatuSehatSyncContext.safe(rs.getString("abdomen")); pmrnKetAbd = SatuSehatSyncContext.safe(rs.getString("keterangan_abdomen"));
                    pmrnGen = SatuSehatSyncContext.safe(rs.getString("genitalia")); pmrnKetGen = SatuSehatSyncContext.safe(rs.getString("keterangan_genitalia"));
                    pmrnAnus = SatuSehatSyncContext.safe(rs.getString("anus")); pmrnKetAnus = SatuSehatSyncContext.safe(rs.getString("keterangan_anus"));
                    pmrnMusk = SatuSehatSyncContext.safe(rs.getString("muskulos")); pmrnKetMusk = SatuSehatSyncContext.safe(rs.getString("keterangan_muskulos"));
                    pmrnKelLain = SatuSehatSyncContext.safe(rs.getString("kelainan_lainnya"));
                    pmrnTata = SatuSehatSyncContext.safe(rs.getString("tata"));
                    pmrnEdu = SatuSehatSyncContext.safe(rs.getString("edukasi"));
                    pmrnF1 = SatuSehatSyncContext.safe(rs.getString("f1")); pmrnU1 = SatuSehatSyncContext.safe(rs.getString("u1"));
                    pmrnT1 = SatuSehatSyncContext.safe(rs.getString("t1")); pmrnR1 = SatuSehatSyncContext.safe(rs.getString("r1"));
                    pmrnW1 = SatuSehatSyncContext.safe(rs.getString("w1")); pmrnN1 = SatuSehatSyncContext.safe(rs.getString("n1"));
                    pmrnF5 = SatuSehatSyncContext.safe(rs.getString("f5")); pmrnU5 = SatuSehatSyncContext.safe(rs.getString("u5"));
                    pmrnT5 = SatuSehatSyncContext.safe(rs.getString("t5")); pmrnR5 = SatuSehatSyncContext.safe(rs.getString("r5"));
                    pmrnW5 = SatuSehatSyncContext.safe(rs.getString("w5")); pmrnN5 = SatuSehatSyncContext.safe(rs.getString("n5"));
                    pmrnF10 = SatuSehatSyncContext.safe(rs.getString("f10")); pmrnU10 = SatuSehatSyncContext.safe(rs.getString("u10"));
                    pmrnT10 = SatuSehatSyncContext.safe(rs.getString("t10")); pmrnR10 = SatuSehatSyncContext.safe(rs.getString("r10"));
                    pmrnW10 = SatuSehatSyncContext.safe(rs.getString("w10")); pmrnN10 = SatuSehatSyncContext.safe(rs.getString("n10"));
                }
            }
        } catch (Exception ignored) {}

        String kdDokter = firstNonEmpty(pmrnDok, pbbDok, kdDokReg);
        String idPraktisi = ctx.resolvePractitioner("", kdDokter, kdDokReg);
        if (idPraktisi.isEmpty()) return 0;
        String nmDokter = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select nama from pegawai where nik=? limit 1", kdDokter));
        if (nmDokter.isEmpty()) nmDokter = "Dokter Neonatus";

        String tglIso = ctx.clampIsoDateTime(firstNonEmpty(pmrnTgl, pbbTgl, tglLahir + " 08:00:00"));
        String tglLahirIso = ctx.clampIsoDateTime(firstNonEmpty(pbbTgl, pmrnTglPartus, tglIso));

        // 03. Jam Lahir (57715-5), Anak Ke (365475008), Usia Gestasi (76516-4)
        String jamLahir = resolveJamLahir(pbJam, pmrnTglPartus, pbbTgl);
        if (!jamLahir.isEmpty()) {
            count += sendItem(noRawat, "BAYI_JAM_LAHIR", "Observation", "57715-5", "/Observation",
                "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"survey\",\"display\":\"Survey\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"57715-5\",\"display\":\"Birth time\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglLahirIso + "\",\"issued\":\"" + tglLahirIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}],\"valueTime\":\"" + jamLahir + "\"}",
                jamLahir, existing);
        }
        Integer anakKe = parseInt(firstNonEmpty(pbAnak, pbbUrutan));
        if (anakKe != null && anakKe > 0) {
            count += sendItem(noRawat, "BAYI_ANAK_KE", "Observation", "365475008", "/Observation",
                "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"survey\",\"display\":\"Survey\"}]}],\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"365475008\",\"display\":\"Place in family order\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglLahirIso + "\",\"issued\":\"" + tglLahirIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}],\"valueInteger\":" + anakKe + "}",
                "Anak ke-" + anakKe, existing);
        }
        Double uk = parseDouble(firstNonEmpty(pbbUk, pmrnUk));
        if (uk != null && uk > 0 && uk <= 46) {
            count += sendItem(noRawat, "BAYI_USIA_GESTASI", "Observation", "76516-4", "/Observation",
                buildObsQty(idPasien, idEnc, idPraktisi, tglLahirIso, "survey", "Survey", "http://loinc.org", "76516-4", "Gestational age--at birth", uk, "wk", "wk"),
                uk + " wk", existing);
        }

        // 04. Keluhan Utama
        String kepKeluhan = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select keluhan_utama from penilaian_awal_keperawatan_ranap_neonatus where no_rawat=? limit 1", noRawat));
        String keluhan = firstNonEmpty(kepKeluhan, pmrnKelLain, (!pmrnFaktor.isEmpty() && !"Tidak Ada".equalsIgnoreCase(pmrnFaktor)) ? (pmrnFaktor + " " + pmrnKetFaktor).trim() : "", pbbKetUmum, pbbKetBayi);
        if (!keluhan.isEmpty()) {
            String[] sc = mapKeluhan(keluhan);
            count += sendItem(noRawat, "ANAMNESIS_KELUHAN_UTAMA", "Condition", sc[0], "/Condition",
                "{\"resourceType\":\"Condition\",\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},\"category\":[{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"chief-complaint\",\"display\":\"Chief Complaint\"}]}],\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + sc[0] + "\",\"display\":\"" + ctx.esc(sc[1]) + "\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"note\":[{\"text\":\"" + ctx.esc(keluhan) + "\"}]}",
                keluhan, existing);
        }

        // 05. BB, PB, LK Lahir
        Double bb = parseDouble(firstNonEmpty(pbbBb, pmrnBb, pbBb));
        if (bb != null && bb > 0) {
            if (bb < 20.0) bb = Math.round(bb * 1000.0 * 10.0) / 10.0;
            count += sendItem(noRawat, "UKUR_BB_LAHIR", "Observation", "8339-4", "/Observation",
                buildObsQty(idPasien, idEnc, idPraktisi, tglLahirIso, "survey", "Survey", "http://loinc.org", "8339-4", "Birth weight Measured", bb, "g", "g"),
                bb + " g", existing);
        }
        Double pb = parseDouble(firstNonEmpty(pbbPb, pmrnPb, pbPb));
        if (pb != null && pb > 0) {
            count += sendItem(noRawat, "UKUR_PB_LAHIR", "Observation", "89269-5", "/Observation",
                buildObsQty(idPasien, idEnc, idPraktisi, tglLahirIso, "vital-signs", "Vital Signs", "http://loinc.org", "89269-5", "Body height Measured --at birth", pb, "cm", "cm"),
                pb + " cm", existing);
        }
        Double lk = parseDouble(firstNonEmpty(pbbLk, pmrnLk, pbLk));
        if (lk != null && lk > 0) {
            count += sendItem(noRawat, "UKUR_LK_LAHIR", "Observation", "9843-4", "/Observation",
                buildObsQty(idPasien, idEnc, idPraktisi, tglLahirIso, "vital-signs", "Vital Signs", "http://loinc.org", "9843-4", "Head Occipital-frontal circumference", lk, "cm", "cm"),
                lk + " cm", existing);
        }

        // APGAR 1, 5, 10
        count += sendApgar(noRawat, idPasien, idEnc, idPraktisi, tglLahirIso, 1,
            firstNonEmpty(pbbW1, pmrnW1, pbW1), firstNonEmpty(pbbF1, pmrnF1, pbF1), firstNonEmpty(pbbR1, pmrnR1, pbR1),
            firstNonEmpty(pbbT1, pmrnT1, pbT1), firstNonEmpty(pbbU1, pmrnU1, pbU1), firstNonEmpty(pbbN1, pmrnN1, pbN1),
            "32406-1", "1 minute Apgar Color", "32407-9", "1 minute Apgar Heart rate", "32409-5", "1 minute Apgar Reflex irritability",
            "32408-7", "1 minute Apgar Muscle tone", "32410-3", "1 minute Apgar Respiratory effort", "9272-6", "1 minute Apgar Score", existing);
        count += sendApgar(noRawat, idPasien, idEnc, idPraktisi, tglLahirIso, 5,
            firstNonEmpty(pbbW5, pmrnW5, pbW5), firstNonEmpty(pbbF5, pmrnF5, pbF5), firstNonEmpty(pbbR5, pmrnR5, pbR5),
            firstNonEmpty(pbbT5, pmrnT5, pbT5), firstNonEmpty(pbbU5, pmrnU5, pbU5), firstNonEmpty(pbbN5, pmrnN5, pbN5),
            "32411-1", "5 minute Apgar Color", "32412-9", "5 minute Apgar Heart rate", "32414-5", "5 minute Apgar Reflex irritability",
            "32413-7", "5 minute Apgar Muscle tone", "32415-2", "5 minute Apgar Respiratory effort", "9274-2", "5 minute Apgar Score", existing);
        count += sendApgar(noRawat, idPasien, idEnc, idPraktisi, tglLahirIso, 10,
            firstNonEmpty(pbbW10, pmrnW10, pbW10), firstNonEmpty(pbbF10, pmrnF10, pbF10), firstNonEmpty(pbbR10, pmrnR10, pbR10),
            firstNonEmpty(pbbT10, pmrnT10, pbT10), firstNonEmpty(pbbU10, pmrnU10, pbU10), firstNonEmpty(pbbN10, pmrnN10, pbN10),
            "32401-2", "10 minute Apgar Color", "32402-0", "10 minute Apgar Heart rate", "32404-6", "10 minute Apgar Reflex irritability",
            "32403-8", "10 minute Apgar Muscle tone", "32405-3", "10 minute Apgar Respiratory effort", "9271-8", "10 minute Apgar Score", existing);

        // IMD, Resusitasi, Vit K, Salep Mata, Tali Pusat, MTBM, PMK, Buku KIA
        if (!pmrnImd.isEmpty()) {
            boolean ya = "Ya".equalsIgnoreCase(pmrnImd);
            count += sendItem(noRawat, "PROC_IMD", "Procedure", "431868002", "/Procedure",
                buildProc(idPasien, idEnc, idPraktisi, nmDokter, tglLahirIso, ya ? "completed" : "not-done",
                    "440626008", "Procedure related to breastfeeding", "http://snomed.info/sct", "431868002", "Initiation of breastfeeding"),
                "IMD: " + pmrnImd, existing);
            if (ya) {
                count += sendItem(noRawat, "OBS_WAKTU_IMD", "Observation", "OC000016", "/Observation",
                    buildObsConcept(idPasien, idEnc, idPraktisi, tglLahirIso, "survey", "Survey",
                        "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "OC000016", "Waktu Inisiasi Menyusui Dini",
                        "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "OV000014", "Kurang dari 1 jam"),
                    "Kurang dari 1 jam", existing);
            }
        }
        String resuRaw = firstNonEmpty(pbbRes, pbRes);
        if (!resuRaw.isEmpty()) {
            boolean done = !"Tidak".equalsIgnoreCase(resuRaw);
            count += sendItem(noRawat, "PROC_RESUSITASI", "Procedure", "386412000", "/Procedure",
                buildProc(idPasien, idEnc, idPraktisi, nmDokter, tglLahirIso, done ? "completed" : "not-done",
                    "373110003", "Emergency procedure", "http://snomed.info/sct", "386412000", "Resuscitation of neonate"),
                resuRaw, existing);
        }

        String obatKunj = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
            "select group_concat(distinct d.nama_brng separator ' | ') from detail_pemberian_obat p inner join databarang d on p.kode_brng=d.kode_brng where p.no_rawat=?", noRawat));
        String gabung = (pbbObat + " " + pbObat + " " + pbbTata + " " + pmrnTata + " " + pmrnEdu + " " + obatKunj).toLowerCase(Locale.ROOT);
        if (containsAny(gabung, "vit k", "vit.k", "vit. k", "vitamin k", "phytomenadione", "fitomenadion", "neo k", "neo-k")) {
            count += sendItem(noRawat, "PROC_VIT_K", "Procedure", "448883004", "/Procedure",
                buildProc(idPasien, idEnc, idPraktisi, nmDokter, tglLahirIso, "completed", "409063005", "Counseling",
                    "http://snomed.info/sct", "448883004", "Injection of vitamin K1"), "Vitamin K1", existing);
        }
        if (containsAny(gabung, "salep mata", "antibiotik mata", "gentamicin salep", "gentamycin salep", "oxytetracycline", "chloramphenicol salep", "erlamicetin", "erlamycetin", "zalf mata")) {
            count += sendItem(noRawat, "PROC_SALEP_MATA", "Procedure", "PC000002", "/Procedure",
                buildProc(idPasien, idEnc, idPraktisi, nmDokter, tglLahirIso, "completed", "409063005", "Counseling",
                    "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "PC000002", "Pemberian Salep Antibiotik Mata"), "Salep Mata", existing);
        }
        if (containsAny(gabung, "tali pusat", "perawatan tali pusat") || (!pbbTp.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(pbbTp))) {
            count += sendItem(noRawat, "PROC_TALI_PUSAT", "Procedure", "PC000001", "/Procedure",
                buildProc(idPasien, idEnc, idPraktisi, nmDokter, tglLahirIso, "completed", "409063005", "Counseling",
                    "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "PC000001", "Perawatan Tali Pusat"), "Tali Pusat", existing);
        }

        // 06. Head to Toe (8 Observation)
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_KULIT", "10206-1", "Physical findings of Skin Narrative", "", pickExam(pmrnKulit, pmrnKetKulit, pbbKulit, pbbKetKulit), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_KEPALA", "10199-8", "Physical findings of Head Narrative", "", pickExam(pmrnKep, pmrnKetKep, pbbKep, pbbKetKep), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_MATA", "10197-2", "Physical findings of Eye Narrative", "", pickExam(pmrnMata, pmrnKetMata, pbbMata, pbbKetMata), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_MULUT", "32453-3", "Physical findings of Mouth", "", pickExam(pmrnMulut, pmrnKetMulut, "", ""), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_PERUT", "10191-5", "Physical findings of Abdomen Narrative", "", pickExam(pmrnAbd, pmrnKetAbd, pbbPerut, pbbKetPerut), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_PUNGGUNG", "10192-3", "Physical findings of Back Narrative", "", pickExam(pbbPung, pbbKetPung, pmrnMusk, pmrnKetMusk), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_ANUS", "11388-6", "Physical findings of Buttocks Narrative",
            "\"bodySite\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"53505006\",\"display\":\"Anal structure\"}]},", pickExam(pmrnAnus, pmrnKetAnus, pbbAnus, pbbKetAnus), existing);
        count += sendExam(noRawat, idPasien, idEnc, idPraktisi, tglIso, "FISIK_GENITALIA", "11400-9", "Physical findings of Genitalia Narrative", "", pickExam(pmrnGen, pmrnKetGen, pbbKel, pbbKetKel), existing);

        // 12. Rencana Tindak Lanjut & 13. Kondisi Pulang
        for (String s : new String[]{pmrnEdu, pmrnTata, pbbTata}) {
            if (!s.isEmpty() && containsAny(s.toLowerCase(Locale.ROOT), "kontrol", "poli anak", "kunjungan ulang")) {
                count += sendItem(noRawat, "RTL_FOLLOW_UP", "ServiceRequest", "185389009", "/ServiceRequest",
                    "{\"resourceType\":\"ServiceRequest\",\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + ctx.getOrgId() + "\",\"value\":\"FU-" + ctx.esc(noRawat) + "\"}],\"status\":\"active\",\"intent\":\"original-order\",\"priority\":\"routine\",\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"3457005\",\"display\":\"Patient referral\"}]}],\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"185389009\",\"display\":\"Follow-up visit\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"occurrenceDateTime\":\"" + tglIso + "\",\"authoredOn\":\"" + tglIso + "\",\"requester\":{\"reference\":\"Practitioner/" + idPraktisi + "\"},\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}],\"patientInstruction\":\"" + ctx.esc(s) + "\"}",
                    s, existing);
                break;
            }
        }
        String sttsPulang = ctx.episodeHelper.getStatusPulangRanap(noRawat);
        if (!sttsPulang.isEmpty()) {
            String low = sttsPulang.toLowerCase(Locale.ROOT);
            String cCode = containsAny(low, "meninggal", "wafat", "mati") ? "419099009" : (containsAny(low, "rujuk", "aps", "paksa") ? "271596009" : "359746009");
            String cDisp = "419099009".equals(cCode) ? "Dead" : ("271596009".equals(cCode) ? "Unstable status" : "Patient's condition stable");
            count += sendItem(noRawat, "KONDISI_PULANG", "Condition", cCode, "/Condition",
                "{\"resourceType\":\"Condition\",\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + cCode + "\",\"display\":\"" + cDisp + "\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"note\":[{\"text\":\"" + ctx.esc(sttsPulang) + "\"}]}",
                sttsPulang, existing);
        }

        return count;
    }

    private void syncShk(String tgl1, String tgl2) {
        String sql =
            "SELECT sh.no_rawat, sh.tanggal, sh.waktu_pengambilan, sh.kadar_tsh, sh.kadar_ft4, sh.kesimpulan, sh.rekomendasi, " +
            "sh.nip, reg.no_rkm_medis, ps.no_ktp AS nik_pasien, ps.nm_pasien, reg.kd_dokter, sse.id_encounter, " +
            "ifnull(ss.id_procedure,'') AS id_procedure, ifnull(ss.id_servicerequest,'') AS id_servicerequest, " +
            "ifnull(ss.id_specimen,'') AS id_specimen, ifnull(ss.id_observation_tsh,'') AS id_observation_tsh, " +
            "ifnull(ss.id_observation_ft4,'') AS id_observation_ft4, ifnull(ss.id_observation_kesimpulan,'') AS id_observation_kesimpulan, " +
            "ifnull(ss.id_diagnosticreport,'') AS id_diagnosticreport " +
            "FROM skrining_hipotiroid_kongenital sh " +
            "INNER JOIN reg_periksa reg ON sh.no_rawat=reg.no_rawat " +
            "INNER JOIN pasien ps ON reg.no_rkm_medis=ps.no_rkm_medis " +
            "INNER JOIN satu_sehat_encounter sse ON sse.no_rawat=reg.no_rawat " +
            "LEFT JOIN satu_sehat_shk ss ON sh.no_rawat=ss.no_rawat AND sh.tanggal=ss.tanggal " +
            "WHERE DATE(sh.tanggal) BETWEEN ? AND ? " +
            "AND (ifnull(ss.id_procedure,'')='' OR ifnull(ss.id_servicerequest,'')='' OR ifnull(ss.id_specimen,'')='' OR ifnull(ss.id_diagnosticreport,'')='')";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String tglShk = SatuSehatSyncContext.safe(rs.getString("tanggal"));
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idPasien = ctx.resolvePatientByNikOrVisit(noRawat, rs.getString("nik_pasien"));
                    if (idPasien.isEmpty()) idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("nik_pasien"), rs.getString("nm_pasien"));
                    String idPraktisi = ctx.resolvePractitioner("", rs.getString("nip"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idPraktisi.isEmpty() || idEnc.isEmpty()) continue;

                    String tglIso = ctx.clampIsoDateTime(tglShk);
                    String orgId = ctx.getOrgId();
                    String idProc = SatuSehatSyncContext.safe(rs.getString("id_procedure"));
                    String idSr = SatuSehatSyncContext.safe(rs.getString("id_servicerequest"));
                    String idSp = SatuSehatSyncContext.safe(rs.getString("id_specimen"));
                    String idTsh = SatuSehatSyncContext.safe(rs.getString("id_observation_tsh"));
                    String idFt4 = SatuSehatSyncContext.safe(rs.getString("id_observation_ft4"));
                    String idKes = SatuSehatSyncContext.safe(rs.getString("id_observation_kesimpulan"));
                    String idDr = SatuSehatSyncContext.safe(rs.getString("id_diagnosticreport"));

                    if (idProc.isEmpty()) {
                        idProc = ctx.postForId("/Procedure", buildProc(idPasien, idEnc, idPraktisi, "Petugas SHK", tglIso,
                            "completed", "103693007", "Diagnostic procedure", "http://snomed.info/sct", "400984005", "Congenital hypothyroidism screening test"));
                    }
                    if (idSr.isEmpty()) {
                        String sr = "{\"resourceType\":\"ServiceRequest\",\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\",\"value\":\"SHK-" + ctx.esc(noRawat) + "-" + tglIso.substring(0, 10) + "\"}],\"status\":\"active\",\"intent\":\"original-order\",\"priority\":\"routine\",\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"108252007\",\"display\":\"Laboratory procedure\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29575-8\",\"display\":\"Thyrotropin [Units/volume] in DBS\"}],\"text\":\"Skrining Hipotiroid Kongenital (SHK)\"},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"occurrenceDateTime\":\"" + tglIso + "\",\"authoredOn\":\"" + tglIso + "\",\"requester\":{\"reference\":\"Practitioner/" + idPraktisi + "\"},\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}],\"reasonCode\":[{\"coding\":[{\"system\":\"http://hl7.org/fhir/sid/icd-10\",\"code\":\"Z13.7\",\"display\":\"Special screening examination for congenital malformations, deformations and chromosomal abnormalities\"}]}]" + (!idProc.isEmpty() ? ",\"supportingInfo\":[{\"reference\":\"Procedure/" + idProc + "\"}]" : "") + "}";
                        idSr = ctx.postForId("/ServiceRequest", sr);
                    }
                    if (idSp.isEmpty() && !idSr.isEmpty()) {
                        String sp = "{\"resourceType\":\"Specimen\",\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/specimen/" + orgId + "\",\"value\":\"DBS-" + ctx.esc(noRawat) + "-" + tglIso.substring(0, 10) + "\",\"assigner\":{\"reference\":\"Organization/" + orgId + "\"}}],\"status\":\"available\",\"type\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"119294007\",\"display\":\"Dried blood specimen\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"request\":[{\"reference\":\"ServiceRequest/" + idSr + "\"}],\"collection\":{\"collector\":{\"reference\":\"Practitioner/" + idPraktisi + "\"},\"collectedDateTime\":\"" + tglIso + "\",\"bodySite\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"76853006\",\"display\":\"Heel structure\"}]},\"method\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"82078001\",\"display\":\"Collection of blood specimen for laboratory\"}]}},\"receivedTime\":\"" + tglIso + "\"}";
                        idSp = ctx.postForId("/Specimen", sp);
                    }
                    Double tshVal = parseDouble(rs.getString("kadar_tsh"));
                    if (idTsh.isEmpty() && tshVal != null) {
                        String obs = "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"laboratory\",\"display\":\"Laboratory\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29575-8\",\"display\":\"Thyrotropin [Units/volume] in DBS\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," + (!idSr.isEmpty() ? "\"basedOn\":[{\"reference\":\"ServiceRequest/" + idSr + "\"}]," : "") + (!idSp.isEmpty() ? "\"specimen\":{\"reference\":\"Specimen/" + idSp + "\"}," : "") + "\"valueQuantity\":{\"value\":" + tshVal + ",\"unit\":\"m[IU]/L\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"m[IU]/L\"}}";
                        idTsh = ctx.postForId("/Observation", obs);
                    }
                    String kes = SatuSehatSyncContext.safe(rs.getString("kesimpulan"));
                    if (idKes.isEmpty() && !kes.isEmpty()) {
                        String obs = "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"laboratory\",\"display\":\"Laboratory\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"57740-3\",\"display\":\"Newborn screening panel - Dried blood spot\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," + (!idSr.isEmpty() ? "\"basedOn\":[{\"reference\":\"ServiceRequest/" + idSr + "\"}]," : "") + (!idSp.isEmpty() ? "\"specimen\":{\"reference\":\"Specimen/" + idSp + "\"}," : "") + "\"valueString\":\"" + ctx.esc(kes) + "\"}";
                        idKes = ctx.postForId("/Observation", obs);
                    }
                    List<String> refs = new ArrayList<>();
                    if (!idTsh.isEmpty()) refs.add("{\"reference\":\"Observation/" + idTsh + "\"}");
                    if (!idFt4.isEmpty()) refs.add("{\"reference\":\"Observation/" + idFt4 + "\"}");
                    if (!idKes.isEmpty()) refs.add("{\"reference\":\"Observation/" + idKes + "\"}");
                    if (idDr.isEmpty() && !refs.isEmpty()) {
                        String dr = "{\"resourceType\":\"DiagnosticReport\",\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/diagnostic/" + orgId + "/lab\",\"use\":\"official\",\"value\":\"DR-SHK-" + ctx.esc(noRawat) + "-" + tglIso.substring(0, 10) + "\"}],\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\":\"CH\",\"display\":\"Chemistry\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29575-8\",\"display\":\"Thyrotropin [Units/volume] in DBS\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," + (!idSr.isEmpty() ? "\"basedOn\":[{\"reference\":\"ServiceRequest/" + idSr + "\"}]," : "") + (!idSp.isEmpty() ? "\"specimen\":[{\"reference\":\"Specimen/" + idSp + "\"}]," : "") + "\"result\":[" + String.join(",", refs) + "]" + (!kes.isEmpty() ? ",\"conclusion\":\"" + ctx.esc(kes) + "\"" : "") + "}";
                        idDr = ctx.postForId("/DiagnosticReport", dr);
                    }
                    String statusSave = (!idProc.isEmpty() && !idSr.isEmpty() && !idSp.isEmpty() && !idDr.isEmpty()) ? "Terkirim Lengkap" : "Terkirim Sebagian";
                    try (PreparedStatement pst = ctx.getConnection().prepareStatement(
                            "REPLACE INTO satu_sehat_shk (no_rawat,tanggal,id_procedure,id_servicerequest,id_specimen,id_observation_tsh,id_observation_ft4,id_observation_kesimpulan,id_diagnosticreport,status_kirim,pesan_error,tgl_kirim) VALUES (?,?,?,?,?,?,?,?,?,?,?,NOW())")) {
                        pst.setString(1, noRawat); pst.setString(2, tglShk);
                        pst.setString(3, idProc.isEmpty() ? null : idProc);
                        pst.setString(4, idSr.isEmpty() ? null : idSr);
                        pst.setString(5, idSp.isEmpty() ? null : idSp);
                        pst.setString(6, idTsh.isEmpty() ? null : idTsh);
                        pst.setString(7, idFt4.isEmpty() ? null : idFt4);
                        pst.setString(8, idKes.isEmpty() ? null : idKes);
                        pst.setString(9, idDr.isEmpty() ? null : idDr);
                        pst.setString(10, statusSave); pst.setString(11, null);
                        pst.executeUpdate();
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            ctx.log("[SHK] Error: " + e.getMessage());
        }
    }

    private int sendApgar(String noRawat, String idPasien, String idEnc, String idPraktisi, String tglIso, int menit,
            String w, String f, String r, String t, String u, String tot,
            String cw, String dw, String cf, String df, String cr, String dr, String ct, String dt, String cu, String du, String cTot, String dTot,
            Map<String, String> existing) {
        int cnt = 0;
        String p = "APGAR_M" + menit + "_";
        String[][] wMap = {{"LA6722-8", "Blue, pale"}, {"LA6723-6", "Body pink, extremities blue"}, {"LA6724-4", "Good color all over"}};
        String[][] fMap = {{"LA6716-0", "No heart rate"}, {"LA6717-8", "Fewer than 100 beats per minute"}, {"LA6718-6", "At least 100 beats per minute"}};
        String[][] rMap = {{"LA6719-4", "No response to airways being suctioned"}, {"LA6720-2", "Grimace during suctioning"}, {"LA6721-0", "Grimace and pulling away, cough, or sneeze during suctioning"}};
        String[][] tMap = {{"LA6713-7", "Limp; flaccid"}, {"LA6714-5", "Some flexion of arms and legs"}, {"LA6715-2", "Active motion"}};
        String[][] uMap = {{"LA6725-1", "Not breathing"}, {"LA6726-9", "Weak cry; may sound like whimpering, slow or irregular breathing"}, {"LA6727-7", "Good, strong cry; breathing rate and effort normal"}};

        cnt += sendApgarComp(noRawat, idPasien, idEnc, idPraktisi, tglIso, p + "COLOR", cw, dw, w, wMap, existing);
        cnt += sendApgarComp(noRawat, idPasien, idEnc, idPraktisi, tglIso, p + "HR", cf, df, f, fMap, existing);
        cnt += sendApgarComp(noRawat, idPasien, idEnc, idPraktisi, tglIso, p + "GRIMACE", cr, dr, r, rMap, existing);
        cnt += sendApgarComp(noRawat, idPasien, idEnc, idPraktisi, tglIso, p + "TONE", ct, dt, t, tMap, existing);
        cnt += sendApgarComp(noRawat, idPasien, idEnc, idPraktisi, tglIso, p + "RESP", cu, du, u, uMap, existing);

        Integer tv = parseInt(tot);
        if (tv != null && tv >= 0 && tv <= 10) {
            cnt += sendItem(noRawat, p + "TOTAL", "Observation", cTot, "/Observation",
                buildObsQty(idPasien, idEnc, idPraktisi, tglIso, "survey", "Survey", "http://loinc.org", cTot, dTot, tv, "{score}", "{score}"),
                dTot + ": " + tv, existing);
        }
        return cnt;
    }

    private int sendApgarComp(String noRawat, String idPasien, String idEnc, String idPraktisi, String tglIso,
            String item, String loinc, String disp, String raw, String[][] map, Map<String, String> existing) {
        Integer v = parseInt(raw);
        if (v == null || v < 0 || v > 2) return 0;
        return sendItem(noRawat, item, "Observation", loinc, "/Observation",
            buildObsConcept(idPasien, idEnc, idPraktisi, tglIso, "survey", "Survey", "http://loinc.org", loinc, disp, "http://loinc.org", map[v][0], map[v][1]),
            disp + "=" + v, existing);
    }

    private int sendExam(String noRawat, String idPasien, String idEnc, String idPraktisi, String tglIso,
            String item, String loinc, String disp, String extra, String[] exam, Map<String, String> existing) {
        if (exam == null) return 0;
        boolean abn = "Abnormal".equalsIgnoreCase(exam[0]);
        String val = !exam[1].isEmpty() ? exam[1] : (abn ? "Abnormal" : "Dalam Batas Normal (dbn)");
        String json = "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"Exam\"}]}],\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loinc + "\",\"display\":\"" + ctx.esc(disp) + "\"}]}," + extra + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}],\"valueString\":\"" + ctx.esc(val) + "\",\"interpretation\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ObservationInterpretation\",\"code\":\"" + (abn ? "A" : "N") + "\",\"display\":\"" + (abn ? "Abnormal" : "Normal") + "\"}]}]}";
        return sendItem(noRawat, item, "Observation", loinc, "/Observation", json, val, existing);
    }

    private int sendItem(String noRawat, String item, String rt, String kode, String path, String payload, String ket, Map<String, String> existing) {
        if (existing.containsKey(item)) return 0;
        JsonNode node = ctx.postFhir(path, payload);
        String id = node == null ? "" : SatuSehatSyncContext.safe(node.path("id").asText());
        if (!id.isEmpty()) {
            existing.put(item, id);
            try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                    "REPLACE INTO satu_sehat_neonatus_resource (no_rawat, jenis_item, resource_type, id_resource, kode, keterangan, status_kirim, pesan_error, tgl_kirim) VALUES (?,?,?,?,?,?,?,?,NOW())")) {
                ps.setString(1, noRawat); ps.setString(2, item); ps.setString(3, rt); ps.setString(4, id);
                ps.setString(5, kode); ps.setString(6, ket.length() > 250 ? ket.substring(0, 250) : ket);
                ps.setString(7, "Terkirim"); ps.setString(8, null);
                ps.executeUpdate();
            } catch (Exception ignored) {}
            return 1;
        }
        return 0;
    }

    private Map<String, String> loadTrackedIds(Connection conn, String noRawat) {
        Map<String, String> m = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT jenis_item, id_resource FROM satu_sehat_neonatus_resource WHERE no_rawat=? AND id_resource IS NOT NULL AND id_resource<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) m.put(rs.getString("jenis_item"), rs.getString("id_resource"));
            }
        } catch (Exception ignored) {}
        return m;
    }

    private String buildObsQty(String idPasien, String idEnc, String idPrak, String iso, String cat, String catD,
            String sys, String code, String disp, double val, String unit, String ucum) {
        return "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + cat + "\",\"display\":\"" + catD + "\"}]}],\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + ctx.esc(disp) + "\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + iso + "\",\"issued\":\"" + iso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPrak + "\"}],\"valueQuantity\":{\"value\":" + val + ",\"unit\":\"" + unit + "\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"" + ucum + "\"}}";
    }

    private String buildObsConcept(String idPasien, String idEnc, String idPrak, String iso, String cat, String catD,
            String sys, String code, String disp, String vSys, String vCode, String vDisp) {
        return "{\"resourceType\":\"Observation\",\"status\":\"final\",\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + cat + "\",\"display\":\"" + catD + "\"}]}],\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + ctx.esc(disp) + "\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"effectiveDateTime\":\"" + iso + "\",\"issued\":\"" + iso + "\",\"performer\":[{\"reference\":\"Practitioner/" + idPrak + "\"}],\"valueCodeableConcept\":{\"coding\":[{\"system\":\"" + vSys + "\",\"code\":\"" + vCode + "\",\"display\":\"" + ctx.esc(vDisp) + "\"}]}}";
    }

    private String buildProc(String idPasien, String idEnc, String idPrak, String nmDok, String iso, String st,
            String catC, String catD, String sys, String code, String disp) {
        return "{\"resourceType\":\"Procedure\",\"status\":\"" + st + "\",\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + catC + "\",\"display\":\"" + ctx.esc(catD) + "\"}]},\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + ctx.esc(disp) + "\"}]},\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},\"performedPeriod\":{\"start\":\"" + iso + "\",\"end\":\"" + iso + "\"},\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idPrak + "\",\"display\":\"" + ctx.esc(nmDok) + "\"}}]}";
    }

    private static String[] pickExam(String st1, String k1, String st2, String k2) {
        boolean v1 = !st1.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(st1);
        boolean v2 = !st2.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(st2);
        if (v1 && ("Abnormal".equalsIgnoreCase(st1) || !v2 || !k1.isEmpty())) return new String[]{st1, k1};
        if (v2) return new String[]{st2, k2};
        return null;
    }

    private static String[] mapKeluhan(String t) {
        String l = t.toLowerCase(Locale.ROOT);
        if (containsAny(l, "asfiksia", "asphyxia", "tidak menangis", "merintih")) return new String[]{"77362009", "Mild to moderate birth asphyxia"};
        if (containsAny(l, "sesak", "rds", "distres", "napas cepat", "retraksi")) return new String[]{"267036007", "Dyspnea"};
        if (containsAny(l, "demam", "febris", "panas")) return new String[]{"386661006", "Fever"};
        if (containsAny(l, "kuning", "ikterik", "ikterus", "jaundice")) return new String[]{"18165001", "Jaundice"};
        if (containsAny(l, "kejang", "seizure")) return new String[]{"91175000", "Seizure"};
        if (containsAny(l, "bblr", "preterm", "premature")) return new String[]{"276610007", "Low birth weight infant"};
        return new String[]{"404684003", "Clinical finding"};
    }

    private static String resolveJamLahir(String pbJam, String pmrnTglPartus, String pbbTgl) {
        if (!pbJam.isEmpty() && !"00:00:00".equals(pbJam)) return pbJam.length() == 5 ? pbJam + ":00" : (pbJam.length() >= 8 ? pbJam.substring(0, 8) : pbJam);
        String src = !pmrnTglPartus.isEmpty() ? pmrnTglPartus : pbbTgl;
        if (src.length() >= 19 && !"00:00:00".equals(src.substring(11, 19))) return src.substring(11, 19);
        return "";
    }

    private static boolean containsAny(String h, String... needles) {
        for (String n : needles) if (h.contains(n)) return true;
        return false;
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) if (v != null && !v.trim().isEmpty() && !"-".equals(v.trim())) return v.trim();
        return "";
    }

    private static Integer parseInt(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        Matcher m = Pattern.compile("(\\d+)").matcher(s.trim());
        if (m.find()) { try { return Integer.parseInt(m.group(1)); } catch (Exception ignored) {} }
        return null;
    }

    private static Double parseDouble(String s) {
        if (s == null || s.trim().isEmpty() || "-".equals(s.trim())) return null;
        Matcher m = Pattern.compile("(-?\\d+(?:\\.\\d+)?)").matcher(s.trim().replace(",", "."));
        if (m.find()) { try { return Double.parseDouble(m.group(1)); } catch (Exception ignored) {} }
        return null;
    }
}
