package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import fungsi.sekuel;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Helper terpadu untuk pengiriman Use Case 09: Neonatus ke SATUSEHAT FHIR R4.
 * Sumber data nyata dari tabel SIMRS:
 * - penilaian_bayi_baru_lahir (RMPenilaianBayiBaruLahir)
 * - penilaian_medis_ranap_neonatus (RMPenilaianAwalMedisRanapNeonatus)
 * - pasien_bayi, penilaian_awal_keperawatan_ranap_neonatus, catatan_resusitasi_bayi
 * - stunting_pengukuran, kamar_inap, detail_pemberian_obat
 * Seluruh pengiriman idempoten dengan tracking pada tabel satu_sehat_neonatus_resource.
 */
public class SatuSehatNeonatusHelper {

    public static class HasilKirimNeonatus {
        public boolean adaData = false;
        public boolean berhasil = false;
        public int totalTerkirim = 0;
        public int totalSudahAda = 0;
        public int totalGagal = 0;
        public String idPatient = "";
        public String idEncounter = "";
        public String pesan = "";
        public final StringBuilder logDetail = new StringBuilder();
    }

    private static class NeonatusContext {
        String noRawat = "";
        String noRkmMedis = "";
        String nmPasien = "";
        String jk = "";
        String tglLahir = "";
        String golDarah = "";
        String nikPasien = "";
        String kdDokterReg = "";
        String statusLanjut = "";
        String sttsReg = "";

        // pasien_bayi
        boolean adaPasienBayi = false;
        String pbJamLahir = "", pbBerat = "", pbPanjang = "", pbLk = "", pbAnakKe = "";
        String pbF1 = "", pbU1 = "", pbT1 = "", pbR1 = "", pbW1 = "", pbN1 = "";
        String pbF5 = "", pbU5 = "", pbT5 = "", pbR5 = "", pbW5 = "", pbN5 = "";
        String pbF10 = "", pbU10 = "", pbT10 = "", pbR10 = "", pbW10 = "", pbN10 = "";
        String pbResusitasi = "", pbObat = "";

        // penilaian_bayi_baru_lahir
        boolean adaPbb = false;
        String pbbTgl = "", pbbDokter = "", pbbRmIbu = "", pbbUk = "", pbbUrutan = "";
        String pbbF1 = "", pbbU1 = "", pbbT1 = "", pbbR1 = "", pbbW1 = "", pbbN1 = "";
        String pbbF5 = "", pbbU5 = "", pbbT5 = "", pbbR5 = "", pbbW5 = "", pbbN5 = "";
        String pbbF10 = "", pbbU10 = "", pbbT10 = "", pbbR10 = "", pbbW10 = "", pbbN10 = "";
        String pbbBb = "", pbbPb = "", pbbLk = "", pbbResusitasi = "", pbbKetResusitasi = "";
        String pbbObat = "", pbbKetBayi = "", pbbKondisiUmum = "", pbbKetKondisiUmum = "";
        String pbbKulit = "", pbbKetKulit = "", pbbKepala = "", pbbKetKepala = "";
        String pbbMata = "", pbbKetMata = "", pbbPerut = "", pbbKetPerut = "";
        String pbbTaliPusat = "", pbbKetTaliPusat = "", pbbKelamin = "", pbbKetKelamin = "";
        String pbbPunggung = "", pbbKetPunggung = "", pbbAnus = "", pbbKetAnus = "";
        String pbbDiagnosis = "", pbbTatalaksana = "";

        // penilaian_medis_ranap_neonatus
        boolean adaPmrn = false;
        String pmrnTgl = "", pmrnDokter = "", pmrnRmIbu = "", pmrnUk = "", pmrnFaktorRisiko = "", pmrnKetRisiko = "";
        String pmrnTglPersalinan = "", pmrnImd = "";
        String pmrnF1 = "", pmrnU1 = "", pmrnT1 = "", pmrnR1 = "", pmrnW1 = "", pmrnN1 = "";
        String pmrnF5 = "", pmrnU5 = "", pmrnT5 = "", pmrnR5 = "", pmrnW5 = "", pmrnN5 = "";
        String pmrnF10 = "", pmrnU10 = "", pmrnT10 = "", pmrnR10 = "", pmrnW10 = "", pmrnN10 = "";
        String pmrnNadi = "", pmrnRr = "", pmrnSuhu = "", pmrnBb = "", pmrnPb = "", pmrnLk = "";
        String pmrnKulit = "", pmrnKetKulit = "", pmrnKepala = "", pmrnKetKepala = "";
        String pmrnMata = "", pmrnKetMata = "", pmrnMulut = "", pmrnKetMulut = "";
        String pmrnAbdomen = "", pmrnKetAbdomen = "", pmrnGenitalia = "", pmrnKetGenitalia = "";
        String pmrnAnus = "", pmrnKetAnus = "", pmrnMuskulos = "", pmrnKetMuskulos = "";
        String pmrnKelainanLain = "", pmrnDiagnosis = "", pmrnTata = "", pmrnEdukasi = "";

        // penilaian_awal_keperawatan_ranap_neonatus & pendukung
        String kepKeluhanUtama = "", kepNutrisi = "", kepNutrisiKet = "", kepUk = "";
        String kepKondisiPulang = "", kepRencanaPulang = "", kepRencana = "", kepMulut = "";
        String soapKeluhan = "", soapRtl = "";
        String resuTgl = "", resuMulai = "", resuSelesai = "", resuTindakan = "", resuDokter = "";
        String sttsPulangKi = "", tglKeluarKi = "", jamKeluarKi = "";
        String obatKunjungan = "";

        // stunting_pengukuran (Z-Score)
        boolean adaStunting = false;
        Double zBbu = null, zTbu = null, zBbtb = null;
        String stBbu = "", stTbu = "", stBbtb = "", tglUkurStunting = "";
    }

    public static void ensureTable(Connection koneksi) {
        String sql = "CREATE TABLE IF NOT EXISTS satu_sehat_neonatus_resource (" +
            "no_rawat varchar(17) NOT NULL," +
            "jenis_item varchar(60) NOT NULL," +
            "resource_type varchar(40) NOT NULL," +
            "id_resource varchar(80) DEFAULT NULL," +
            "kode varchar(60) DEFAULT NULL," +
            "keterangan varchar(255) DEFAULT NULL," +
            "status_kirim varchar(30) DEFAULT NULL," +
            "pesan_error text DEFAULT NULL," +
            "tgl_kirim datetime DEFAULT NULL," +
            "PRIMARY KEY (no_rawat, jenis_item)," +
            "KEY idx_id_resource (id_resource)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci";
        try (Statement st = koneksi.createStatement()) {
            st.execute(sql);
        } catch (Exception e) {
            System.out.println("Notif ensureTable satu_sehat_neonatus_resource: " + e);
        }
    }

    public static boolean hasNeonatusAssessmentData(Connection koneksi, String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty()) return false;
        String sql = "SELECT " +
            "(SELECT COUNT(1) FROM penilaian_bayi_baru_lahir WHERE no_rawat=?) + " +
            "(SELECT COUNT(1) FROM penilaian_medis_ranap_neonatus WHERE no_rawat=?) AS total";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            ps.setString(2, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt("total") > 0;
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static HasilKirimNeonatus kirimNeonatus(
            Connection koneksi,
            sekuel Sequel,
            ApiSatuSehat api,
            SatuSehatCekNIK cekViaSatuSehat,
            ObjectMapper mapper,
            String link,
            String noRawat) {
        HasilKirimNeonatus hasil = new HasilKirimNeonatus();
        ensureTable(koneksi);

        if (noRawat == null || noRawat.trim().isEmpty()) {
            hasil.pesan = "No. Rawat kosong.";
            return hasil;
        }
        noRawat = noRawat.trim();

        try {
            if (link == null || link.trim().isEmpty()) {
                link = koneksiDB.URLFHIRSATUSEHAT();
            }

            NeonatusContext ctx = loadNeonatusContext(koneksi, noRawat);
            if (!ctx.adaPbb && !ctx.adaPmrn && !ctx.adaPasienBayi) {
                hasil.pesan = "Data Penilaian Bayi Baru Lahir / Awal Medis Neonatus belum diisi untuk " + noRawat;
                return hasil;
            }
            hasil.adaData = true;

            // 1. Encounter ID
            String idEncounter = safe(Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=? limit 1", noRawat));
            if (idEncounter.isEmpty()) {
                hasil.pesan = "Encounter belum dikirim ke SATUSEHAT untuk No.Rawat " + noRawat;
                return hasil;
            }
            hasil.idEncounter = idEncounter;

            // 2. Patient IHS Bayi
            String idPasien = safe(Sequel.cariIsi(
                "select ihs_bayi from satu_sehat_bayi_baru_lahir where (no_rawat=? or no_rawat=?) and ihs_bayi is not null and ihs_bayi<>'' limit 1",
                noRawat, ctx.noRkmMedis.isEmpty() ? noRawat : ctx.noRkmMedis
            ));
            if (idPasien.isEmpty()) {
                idPasien = safe(cekViaSatuSehat.resolvePatientIHS(noRawat, ctx.noRkmMedis, ctx.nikPasien, ctx.nmPasien));
            }
            if (idPasien.isEmpty()) {
                String rmIbu = !ctx.pbbRmIbu.isEmpty() ? ctx.pbbRmIbu : ctx.pmrnRmIbu;
                if (!rmIbu.isEmpty()) {
                    String nikIbu = safe(Sequel.cariIsi("select no_ktp from pasien where no_rkm_medis=? limit 1", rmIbu));
                    if (!nikIbu.isEmpty()) {
                        idPasien = safe(cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu, ctx.tglLahir, ctx.jk));
                    }
                }
            }
            if (idPasien.isEmpty()) {
                String detailErr = safe(cekViaSatuSehat.lastErrorCreatePatient);
                hasil.pesan = !detailErr.isEmpty() ? detailErr : "ID IHS Pasien Bayi tidak ditemukan.";
                return hasil;
            }
            hasil.idPatient = idPasien;

            // 3. Practitioner IHS
            String kdDokter = !ctx.pmrnDokter.isEmpty() ? ctx.pmrnDokter : (!ctx.pbbDokter.isEmpty() ? ctx.pbbDokter : ctx.kdDokterReg);
            String idPraktisi = resolveIdPraktisi(Sequel, cekViaSatuSehat, kdDokter, ctx.kdDokterReg);
            if (idPraktisi.isEmpty()) {
                hasil.pesan = "ID IHS Dokter/Praktisi tidak ditemukan.";
                return hasil;
            }
            String nmDokter = safe(Sequel.cariIsi("select nama from pegawai where nik=? limit 1", kdDokter));
            if (nmDokter.isEmpty()) nmDokter = "Dokter Neonatus";

            // 4. Existing tracked items (idempoten)
            Map<String, String> existing = loadTrackedIds(koneksi, noRawat);
            preloadLegacyBirthIds(koneksi, noRawat, existing);

            String tglUtama = !ctx.pmrnTgl.isEmpty() ? ctx.pmrnTgl : (!ctx.pbbTgl.isEmpty() ? ctx.pbbTgl : ctx.tglLahir + " 08:00:00");
            String tglIso = toIsoWib(tglUtama);
            String tglLahirIso = toIsoWib(!ctx.pbbTgl.isEmpty() ? ctx.pbbTgl : (!ctx.pmrnTglPersalinan.isEmpty() ? ctx.pmrnTglPersalinan : tglUtama));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            String orgId = koneksiDB.IDSATUSEHAT();

            // ── 03. DATA BAYI / BALITA ──────────────────────────────────────────
            // 3a. Jam Lahir (LOINC 57715-5)
            String jamLahir = resolveJamLahir(ctx);
            if (!jamLahir.isEmpty()) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "BAYI_JAM_LAHIR", "Observation", "57715-5",
                    buildObsValueTime(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "survey", "Survey",
                        "http://loinc.org", "57715-5", "Birth time", jamLahir),
                    "Jam Lahir: " + jamLahir, existing, hasil);
            }

            // 3b. Anak Ke (SNOMED 365475008)
            Integer anakKe = parsePositiveInt(firstNonEmpty(ctx.pbAnakKe, ctx.pbbUrutan));
            if (anakKe != null && anakKe > 0) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "BAYI_ANAK_KE", "Observation", "365475008",
                    buildObsInteger(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "survey", "Survey",
                        "http://snomed.info/sct", "365475008", "Place in family order", anakKe),
                    "Anak Ke-" + anakKe, existing, hasil);
            }

            // 3c. Usia Gestasi Saat Lahir (LOINC 76516-4)
            Double ukVal = parseNumeric(firstNonEmpty(ctx.pbbUk, ctx.pmrnUk, ctx.kepUk));
            if (ukVal != null && ukVal > 0 && ukVal <= 46) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "BAYI_USIA_GESTASI", "Observation", "76516-4",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "survey", "Survey",
                        "http://loinc.org", "76516-4", "Gestational age--at birth", ukVal, "wk", "wk", ""),
                    "Usia Gestasi: " + ukVal + " minggu", existing, hasil);
            }

            // ── 04. ANAMNESIS (Condition - Keluhan Utama) ───────────────────────
            String teksKeluhan = buildKeluhanText(ctx);
            if (!teksKeluhan.isEmpty()) {
                String[] snomedKeluhan = mapKeluhanToSnomed(teksKeluhan);
                kirimItem(koneksi, api, mapper, headers, link + "/Condition", noRawat, "ANAMNESIS_KELUHAN_UTAMA", "Condition", snomedKeluhan[0],
                    buildConditionKeluhanUtama(idPasien, ctx.nmPasien, idEncounter, snomedKeluhan[0], snomedKeluhan[1], teksKeluhan),
                    teksKeluhan, existing, hasil);
            }

            // ── 05. PERAWATAN NEONATAL ESENSIAL ─────────────────────────────────
            // 5a. Berat Badan Saat Lahir (LOINC 8339-4)
            Double bbGram = normalizeGram(parseNumeric(firstNonEmpty(ctx.pbbBb, ctx.pmrnBb, ctx.pbBerat)));
            if (bbGram != null && bbGram > 0) {
                String[] interpBb = interpretBirthWeight(bbGram);
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "UKUR_BB_LAHIR", "Observation", "8339-4",
                    buildObsQuantityWithInterpretation(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "survey", "Survey",
                        "http://loinc.org", "8339-4", "Birth weight Measured", bbGram, "g", "g",
                        "http://snomed.info/sct", interpBb[0], interpBb[1], interpBb[2]),
                    "BB Lahir: " + bbGram + " g", existing, hasil);
            }

            // 5b. Panjang Badan Saat Lahir (LOINC 89269-5)
            Double pbCm = parseNumeric(firstNonEmpty(ctx.pbbPb, ctx.pmrnPb, ctx.pbPanjang));
            if (pbCm != null && pbCm > 0) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "UKUR_PB_LAHIR", "Observation", "89269-5",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "vital-signs", "Vital Signs",
                        "http://loinc.org", "89269-5", "Body height Measured --at birth", pbCm, "cm", "cm", ""),
                    "PB Lahir: " + pbCm + " cm", existing, hasil);
            }

            // 5c. Lingkar Kepala Saat Lahir (LOINC 9843-4)
            Double lkCm = parseNumeric(firstNonEmpty(ctx.pbbLk, ctx.pmrnLk, ctx.pbLk));
            if (lkCm != null && lkCm > 0) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "UKUR_LK_LAHIR", "Observation", "9843-4",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "vital-signs", "Vital Signs",
                        "http://loinc.org", "9843-4", "Head Occipital-frontal circumference", lkCm, "cm", "cm", ""),
                    "LK Lahir: " + lkCm + " cm", existing, hasil);
            }

            // 5d. TTV Awal Medis Neonatus (jika belum ada di tabel TTV)
            Double nadiVal = parseNumeric(ctx.pmrnNadi);
            if (nadiVal != null && nadiVal > 0 && !hasAnyTtv(koneksi, "satu_sehat_observationttvnadi", noRawat)) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "TTV_NADI", "Observation", "8867-4",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso, "vital-signs", "Vital Signs",
                        "http://loinc.org", "8867-4", "Heart rate", nadiVal, "beats/minute", "/min", ""),
                    "Nadi: " + nadiVal + "/min", existing, hasil);
            }
            Double suhuVal = parseNumeric(ctx.pmrnSuhu);
            if (suhuVal != null && suhuVal > 0 && !hasAnyTtv(koneksi, "satu_sehat_observationttvsuhu", noRawat)) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "TTV_SUHU", "Observation", "8310-5",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso, "vital-signs", "Vital Signs",
                        "http://loinc.org", "8310-5", "Body temperature", suhuVal, "C", "Cel", ""),
                    "Suhu: " + suhuVal + " C", existing, hasil);
            }
            Double rrVal = parseNumeric(ctx.pmrnRr);
            if (rrVal != null && rrVal > 0 && !hasAnyTtv(koneksi, "satu_sehat_observationttvrespirasi", noRawat)) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "TTV_RR", "Observation", "9279-1",
                    buildObsQuantity(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso, "vital-signs", "Vital Signs",
                        "http://loinc.org", "9279-1", "Respiratory rate", rrVal, "breaths/minute", "/min", ""),
                    "RR: " + rrVal + "/min", existing, hasil);
            }

            // 5e. Golongan Darah (LOINC 883-9)
            if (!ctx.golDarah.isEmpty() && !ctx.golDarah.equals("-")) {
                String[] gd = mapGoldar(ctx.golDarah);
                if (gd != null) {
                    kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "BAYI_GOLDAR", "Observation", "883-9",
                        buildObsCodeableConcept(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "laboratory", "Laboratory",
                            "http://loinc.org", "883-9", "ABO group [Type] in Blood",
                            "http://loinc.org", gd[0], gd[1]),
                        "Golongan Darah: " + ctx.golDarah, existing, hasil);
                }
            }

            // 5f. APGAR Menit ke-1, ke-5, dan ke-10 (5 komponen + total skor masing-masing)
            kirimApgarMenit(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso,
                1,
                firstNonEmpty(ctx.pbbW1, ctx.pmrnW1, ctx.pbW1),
                firstNonEmpty(ctx.pbbF1, ctx.pmrnF1, ctx.pbF1),
                firstNonEmpty(ctx.pbbR1, ctx.pmrnR1, ctx.pbR1),
                firstNonEmpty(ctx.pbbT1, ctx.pmrnT1, ctx.pbT1),
                firstNonEmpty(ctx.pbbU1, ctx.pmrnU1, ctx.pbU1),
                firstNonEmpty(ctx.pbbN1, ctx.pmrnN1, ctx.pbN1),
                "32406-1", "1 minute Apgar Color",
                "32407-9", "1 minute Apgar Heart rate",
                "32409-5", "1 minute Apgar Reflex irritability",
                "32408-7", "1 minute Apgar Muscle tone",
                "32410-3", "1 minute Apgar Respiratory effort",
                "9272-6", "1 minute Apgar Score",
                existing, hasil);

            kirimApgarMenit(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso,
                5,
                firstNonEmpty(ctx.pbbW5, ctx.pmrnW5, ctx.pbW5),
                firstNonEmpty(ctx.pbbF5, ctx.pmrnF5, ctx.pbF5),
                firstNonEmpty(ctx.pbbR5, ctx.pmrnR5, ctx.pbR5),
                firstNonEmpty(ctx.pbbT5, ctx.pmrnT5, ctx.pbT5),
                firstNonEmpty(ctx.pbbU5, ctx.pmrnU5, ctx.pbU5),
                firstNonEmpty(ctx.pbbN5, ctx.pmrnN5, ctx.pbN5),
                "32411-1", "5 minute Apgar Color",
                "32412-9", "5 minute Apgar Heart rate",
                "32414-5", "5 minute Apgar Reflex irritability",
                "32413-7", "5 minute Apgar Muscle tone",
                "32415-2", "5 minute Apgar Respiratory effort",
                "9274-2", "5 minute Apgar Score",
                existing, hasil);

            kirimApgarMenit(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso,
                10,
                firstNonEmpty(ctx.pbbW10, ctx.pmrnW10, ctx.pbW10),
                firstNonEmpty(ctx.pbbF10, ctx.pmrnF10, ctx.pbF10),
                firstNonEmpty(ctx.pbbR10, ctx.pmrnR10, ctx.pbR10),
                firstNonEmpty(ctx.pbbT10, ctx.pmrnT10, ctx.pbT10),
                firstNonEmpty(ctx.pbbU10, ctx.pmrnU10, ctx.pbU10),
                firstNonEmpty(ctx.pbbN10, ctx.pmrnN10, ctx.pbN10),
                "32401-2", "10 minute Apgar Color",
                "32402-0", "10 minute Apgar Heart rate",
                "32404-6", "10 minute Apgar Reflex irritability",
                "32403-8", "10 minute Apgar Muscle tone",
                "32405-3", "10 minute Apgar Respiratory effort",
                "9271-8", "10 minute Apgar Score",
                existing, hasil);

            // 5g. Inisiasi Menyusui Dini (IMD) dari penilaian_medis_ranap_neonatus.inisiasi_menyusui
            if (!ctx.pmrnImd.isEmpty()) {
                boolean imdYa = ctx.pmrnImd.equalsIgnoreCase("Ya");
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_IMD", "Procedure", "431868002",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglLahirIso, tglLahirIso,
                        imdYa ? "completed" : "not-done",
                        "440626008", "Procedure related to breastfeeding",
                        "http://snomed.info/sct", "431868002", "Initiation of breastfeeding", "Inisiasi Menyusui Dini", ""),
                    "IMD: " + ctx.pmrnImd, existing, hasil);
                if (imdYa) {
                    kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "OBS_WAKTU_IMD", "Observation", "OC000016",
                        buildObsCodeableConcept(idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglLahirIso, "survey", "Survey",
                            "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "OC000016", "Waktu Inisiasi Menyusui Dini",
                            "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "OV000014", "Kurang dari 1 jam"),
                        "Waktu IMD: Kurang dari 1 jam", existing, hasil);
                }
            }

            // 5h. Resusitasi Neonatus (SNOMED 386412000)
            String resuRaw = firstNonEmpty(ctx.pbbResusitasi, ctx.pbResusitasi, ctx.resuTindakan);
            if (!resuRaw.isEmpty() || !ctx.resuTgl.isEmpty()) {
                boolean resuDone = !resuRaw.equalsIgnoreCase("Tidak") && !resuRaw.equals("-");
                String idDokterResu = !ctx.resuDokter.isEmpty() ? resolveIdPraktisi(Sequel, cekViaSatuSehat, ctx.resuDokter, kdDokter) : idPraktisi;
                if (idDokterResu.isEmpty()) idDokterResu = idPraktisi;
                String resuStart = (!ctx.resuTgl.isEmpty() && !ctx.resuMulai.isEmpty()) ? toIsoWib(ctx.resuTgl + " " + ctx.resuMulai) : tglLahirIso;
                String resuEnd = (!ctx.resuTgl.isEmpty() && !ctx.resuSelesai.isEmpty()) ? toIsoWib(ctx.resuTgl + " " + ctx.resuSelesai) : resuStart;
                String resuNote = trimJoin(resuRaw, ctx.pbbKetResusitasi, "; ");
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_RESUSITASI", "Procedure", "386412000",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idDokterResu, nmDokter, resuStart, resuEnd,
                        resuDone ? "completed" : "not-done",
                        "373110003", "Emergency procedure",
                        "http://snomed.info/sct", "386412000", "Resuscitation of neonate", "Resusitasi Neonatus", resuNote),
                    "Resusitasi: " + (resuDone ? resuRaw : "Tidak"), existing, hasil);
            }

            // 5i. Vitamin K, Salep Mata, Tali Pusat, MTBM, PMK, Buku KIA (berdasarkan catatan nyata di form & obat)
            String gabungTatalaksana = (ctx.pbbObat + " " + ctx.pbObat + " " + ctx.pbbTatalaksana + " " + ctx.pmrnTata + " " + ctx.pmrnEdukasi + " " + ctx.obatKunjungan + " " + ctx.kepRencana).toLowerCase(Locale.ROOT);
            if (containsAny(gabungTatalaksana, "vit k", "vit.k", "vit. k", "vitamin k", "phytomenadione", "fitomenadion", "neo k", "neo-k")) {
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_VIT_K", "Procedure", "448883004",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglLahirIso, tglLahirIso,
                        "completed", "409063005", "Counseling",
                        "http://snomed.info/sct", "448883004", "Injection of vitamin K1", "Injection of vitamin K1", ""),
                    "Vitamin K1", existing, hasil);
            }
            if (containsAny(gabungTatalaksana, "salep mata", "antibiotik mata", "gentamicin salep", "gentamycin salep", "oxytetracycline", "chloramphenicol salep", "erlamicetin", "erlamycetin", "zalf mata")) {
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_SALEP_MATA", "Procedure", "PC000002",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglLahirIso, tglLahirIso,
                        "completed", "409063005", "Counseling",
                        "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "PC000002", "Pemberian Salep Antibiotik Mata", "Pemberian Salep Antibiotik Mata", ""),
                    "Salep Antibiotik Mata", existing, hasil);
            }
            if (containsAny(gabungTatalaksana, "tali pusat", "perawatan tali pusat") || (!ctx.pbbTaliPusat.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(ctx.pbbTaliPusat))) {
                String tpNote = trimJoin(ctx.pbbTaliPusat, ctx.pbbKetTaliPusat, " - ");
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_TALI_PUSAT", "Procedure", "PC000001",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglLahirIso, tglLahirIso,
                        "completed", "409063005", "Counseling",
                        "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "PC000001", "Perawatan Tali Pusat", "Perawatan Tali Pusat", tpNote),
                    "Perawatan Tali Pusat", existing, hasil);
            }
            if (containsAny(gabungTatalaksana, "mtbm", "manajemen terpadu bayi muda")) {
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_MTBM", "Procedure", "PC000003",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglIso, tglIso,
                        "completed", "409063005", "Counseling",
                        "http://terminology.kemkes.go.id/CodeSystem/clinical-term", "PC000003", "Manajemen Terpadu Bayi Muda (MTBM)", "Manajemen Terpadu Bayi Muda (MTBM)", ""),
                    "MTBM", existing, hasil);
            }
            if (containsAny(gabungTatalaksana, "kanguru", "pmk", "kmc", "kangaroo")) {
                boolean pmkNotDone = containsAny(gabungTatalaksana, "tidak dilakukan pmk", "tanpa pmk", "tidak kanguru");
                kirimItem(koneksi, api, mapper, headers, link + "/Procedure", noRawat, "PROC_PMK_BBLR", "Procedure", "386342003",
                    buildProcedure(idPasien, ctx.nmPasien, idEncounter, idPraktisi, nmDokter, tglIso, tglIso,
                        pmkNotDone ? "not-done" : "completed", "133917009", "Bonding encouragement",
                        "http://snomed.info/sct", "386342003", "Kangaroo care", "Perawatan Metode Kanguru", ""),
                    "PMK BBLR", existing, hasil);
            }
            if (containsAny(gabungTatalaksana, "buku kia", "kia")) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "OBS_BUKU_KIA", "Observation", "TK000369",
                    buildObsBoolean(idPasien, idEncounter, idPraktisi, tglIso, "survey", "Survey",
                        "http://terminology.kemkes.go.id", "TK000369", "Balita menggunakan Buku KIA", true),
                    "Buku KIA: Ya", existing, hasil);
            }

            // ── 06. PEMERIKSAAN FISIK HEAD TO TOE (8 Observation) ──────────────
            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_KULIT", "10206-1", "Physical findings of Skin Narrative", "",
                pickExam(ctx.pmrnKulit, ctx.pmrnKetKulit, ctx.pbbKulit, ctx.pbbKetKulit), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_KEPALA", "10199-8", "Physical findings of Head Narrative", "",
                pickExam(ctx.pmrnKepala, ctx.pmrnKetKepala, ctx.pbbKepala, ctx.pbbKetKepala), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_MATA", "10197-2", "Physical findings of Eye Narrative", "",
                pickExam(ctx.pmrnMata, ctx.pmrnKetMata, ctx.pbbMata, ctx.pbbKetMata), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_MULUT", "32453-3", "Physical findings of Mouth", "",
                pickExam(ctx.pmrnMulut, ctx.pmrnKetMulut, ctx.kepMulut, ""), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_PERUT", "10191-5", "Physical findings of Abdomen Narrative", "",
                pickExam(ctx.pmrnAbdomen, ctx.pmrnKetAbdomen, ctx.pbbPerut, ctx.pbbKetPerut), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_PUNGGUNG", "10192-3", "Physical findings of Back Narrative", "",
                pickExam(ctx.pbbPunggung, ctx.pbbKetPunggung, ctx.pmrnMuskulos, ctx.pmrnKetMuskulos), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_ANUS", "11388-6", "Physical findings of Buttocks Narrative",
                "\"bodySite\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"53505006\",\"display\":\"Anal structure\"}]},",
                pickExam(ctx.pmrnAnus, ctx.pmrnKetAnus, ctx.pbbAnus, ctx.pbbKetAnus), existing, hasil);

            kirimHeadToToe(koneksi, api, mapper, headers, link, noRawat, idPasien, ctx.nmPasien, idEncounter, idPraktisi, tglIso,
                "FISIK_GENITALIA", "11400-9", "Physical findings of Genitalia Narrative", "",
                pickExam(ctx.pmrnGenitalia, ctx.pmrnKetGenitalia, ctx.pbbKelamin, ctx.pbbKetKelamin), existing, hasil);

            // ── 08. PEMBERIAN ASI & Z-SCORE ─────────────────────────────────────
            Boolean asiEksklusif = detectAsiEksklusif(ctx, gabungTatalaksana);
            if (asiEksklusif != null) {
                kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "OBS_ASI_EKSKLUSIF", "Observation", "1145307003",
                    buildObsBoolean(idPasien, idEncounter, idPraktisi, tglIso, "survey", "Survey",
                        "http://snomed.info/sct", "1145307003", "Exclusively breastfed", asiEksklusif),
                    "ASI Eksklusif: " + (asiEksklusif ? "Ya" : "Tidak"), existing, hasil);
            }

            if (ctx.adaStunting) {
                String zIso = !ctx.tglUkurStunting.isEmpty() ? toIsoWib(ctx.tglUkurStunting + " 08:00:00") : tglIso;
                if (ctx.zBbu != null) {
                    String[] interp = interpretZscoreBbu(ctx.zBbu, ctx.stBbu);
                    kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "ZSCORE_BBU", "Observation", "1153593003",
                        buildObsQuantityWithInterpretation(idPasien, ctx.nmPasien, idEncounter, idPraktisi, zIso, "exam", "Exam",
                            "http://snomed.info/sct", "1153593003", "Weight for age z-score", ctx.zBbu, "{Zscore}", "{Zscore}",
                            "http://snomed.info/sct", interp[0], interp[1], interp[2]),
                        "Z-Score BB/U: " + ctx.zBbu, existing, hasil);
                }
                if (ctx.zTbu != null) {
                    String[] interp = interpretZscorePbu(ctx.zTbu, ctx.stTbu);
                    kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "ZSCORE_PBU", "Observation", "1153590000",
                        buildObsQuantityWithInterpretation(idPasien, ctx.nmPasien, idEncounter, idPraktisi, zIso, "exam", "Exam",
                            "http://snomed.info/sct", "1153590000", "Length for age z-score", ctx.zTbu, "{Zscore}", "{Zscore}",
                            "http://snomed.info/sct", interp[0], interp[1], interp[2]),
                        "Z-Score PB/U: " + ctx.zTbu, existing, hasil);
                }
                if (ctx.zBbtb != null) {
                    String[] interp = interpretZscoreBbpb(ctx.zBbtb, ctx.stBbtb);
                    kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, "ZSCORE_BBPB", "Observation", "1153598007",
                        buildObsQuantityWithInterpretation(idPasien, ctx.nmPasien, idEncounter, idPraktisi, zIso, "exam", "Exam",
                            "http://snomed.info/sct", "1153598007", "Weight for length z score", ctx.zBbtb, "{Zscore}", "{Zscore}",
                            "http://snomed.info/sct", interp[0], interp[1], interp[2]),
                        "Z-Score BB/PB: " + ctx.zBbtb, existing, hasil);
                }
            }

            // ── 12. RENCANA TINDAK LANJUT (ServiceRequest Follow-up 185389009) ──
            String tindakLanjut = buildFollowUpInstruction(ctx);
            if (!tindakLanjut.isEmpty()) {
                kirimItem(koneksi, api, mapper, headers, link + "/ServiceRequest", noRawat, "RTL_FOLLOW_UP", "ServiceRequest", "185389009",
                    buildFollowUpServiceRequest(orgId, noRawat, idPasien, idEncounter, idPraktisi, nmDokter, tglIso, tindakLanjut),
                    tindakLanjut, existing, hasil);
            }

            // ── 13. KONDISI MENINGGALKAN RS (Condition problem-list-item) ────────
            String[] kondisiPulang = resolveKondisiPulang(ctx);
            if (kondisiPulang != null) {
                String pulangIso = (!ctx.tglKeluarKi.isEmpty() && !ctx.tglKeluarKi.startsWith("0000"))
                    ? toIsoWib(ctx.tglKeluarKi + " " + (ctx.jamKeluarKi.isEmpty() ? "10:00:00" : ctx.jamKeluarKi))
                    : tglIso;
                kirimItem(koneksi, api, mapper, headers, link + "/Condition", noRawat, "KONDISI_PULANG", "Condition", kondisiPulang[0],
                    buildConditionPulang(idPasien, ctx.nmPasien, idEncounter, kondisiPulang[0], kondisiPulang[1], pulangIso, kondisiPulang[2]),
                    kondisiPulang[2], existing, hasil);
            }

            hasil.berhasil = (hasil.totalTerkirim > 0 || hasil.totalSudahAda > 0) && hasil.totalGagal == 0;
            hasil.pesan = "Use Case Neonatus " + noRawat + ": " + hasil.totalTerkirim + " terkirim baru, " +
                hasil.totalSudahAda + " sudah ada, " + hasil.totalGagal + " gagal.";
        } catch (Exception e) {
            hasil.pesan = "Error kirimNeonatus: " + e.getMessage();
            System.out.println("Error SatuSehatNeonatusHelper.kirimNeonatus: " + e);
        }

        return hasil;
    }

    private static NeonatusContext loadNeonatusContext(Connection koneksi, String noRawat) throws Exception {
        NeonatusContext c = new NeonatusContext();
        c.noRawat = noRawat;

        // 1. Registrasi & Pasien + pasien_bayi
        String sqlBase = "SELECT rp.no_rkm_medis, rp.kd_dokter, rp.status_lanjut, rp.stts, " +
            "p.nm_pasien, p.jk, p.tgl_lahir, p.gol_darah, p.no_ktp, " +
            "pb.no_rkm_medis AS pb_rm, pb.jam_lahir, pb.berat_badan, pb.panjang_badan, pb.lingkar_kepala, pb.anakke, " +
            "pb.f1, pb.u1, pb.t1, pb.r1, pb.w1, pb.n1, pb.f5, pb.u5, pb.t5, pb.r5, pb.w5, pb.n5, " +
            "pb.f10, pb.u10, pb.t10, pb.r10, pb.w10, pb.n10, pb.resusitas, pb.obat_diberikan " +
            "FROM reg_periksa rp " +
            "INNER JOIN pasien p ON p.no_rkm_medis=rp.no_rkm_medis " +
            "LEFT JOIN pasien_bayi pb ON pb.no_rkm_medis=rp.no_rkm_medis " +
            "WHERE rp.no_rawat=? LIMIT 1";
        try (PreparedStatement ps = koneksi.prepareStatement(sqlBase)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.noRkmMedis = safe(rs.getString("no_rkm_medis"));
                    c.kdDokterReg = safe(rs.getString("kd_dokter"));
                    c.statusLanjut = safe(rs.getString("status_lanjut"));
                    c.sttsReg = safe(rs.getString("stts"));
                    c.nmPasien = safe(rs.getString("nm_pasien"));
                    c.jk = safe(rs.getString("jk"));
                    c.tglLahir = safe(rs.getString("tgl_lahir"));
                    c.golDarah = safe(rs.getString("gol_darah"));
                    c.nikPasien = safe(rs.getString("no_ktp"));
                    if (!safe(rs.getString("pb_rm")).isEmpty()) {
                        c.adaPasienBayi = true;
                        c.pbJamLahir = safe(rs.getString("jam_lahir"));
                        c.pbBerat = safe(rs.getString("berat_badan"));
                        c.pbPanjang = safe(rs.getString("panjang_badan"));
                        c.pbLk = safe(rs.getString("lingkar_kepala"));
                        c.pbAnakKe = safe(rs.getString("anakke"));
                        c.pbF1 = safe(rs.getString("f1")); c.pbU1 = safe(rs.getString("u1")); c.pbT1 = safe(rs.getString("t1"));
                        c.pbR1 = safe(rs.getString("r1")); c.pbW1 = safe(rs.getString("w1")); c.pbN1 = safe(rs.getString("n1"));
                        c.pbF5 = safe(rs.getString("f5")); c.pbU5 = safe(rs.getString("u5")); c.pbT5 = safe(rs.getString("t5"));
                        c.pbR5 = safe(rs.getString("r5")); c.pbW5 = safe(rs.getString("w5")); c.pbN5 = safe(rs.getString("n5"));
                        c.pbF10 = safe(rs.getString("f10")); c.pbU10 = safe(rs.getString("u10")); c.pbT10 = safe(rs.getString("t10"));
                        c.pbR10 = safe(rs.getString("r10")); c.pbW10 = safe(rs.getString("w10")); c.pbN10 = safe(rs.getString("n10"));
                        c.pbResusitasi = safe(rs.getString("resusitas"));
                        c.pbObat = safe(rs.getString("obat_diberikan"));
                    }
                }
            }
        }

        // 2. penilaian_bayi_baru_lahir
        String sqlPbb = "SELECT tanggal, kd_dokter, no_rkm_medis_ibu, umur_kehamilan, urutan_kehamilan, " +
            "f1, u1, t1, r1, w1, n1, f5, u5, t5, r5, w5, n5, f10, u10, t10, r10, w10, n10, " +
            "bblahir, panjang_badan, lingkar_kepala, resusitasi_saat_lahir, keterangan_resusitasi_saat_lahir, " +
            "obat_diberikan_saat_lahir, keterangan_lainnya_keadaan_bayi, kondisi_umum, keterangan_kondisi_umum, " +
            "kulit, keterangan_kulit, kepala, keterangan_kepala, mata, keterangan_mata, " +
            "perut, keterangan_perut, tali_pusat, keterangan_tali_pusat, alat_kelamin, keterangan_alat_kelamin, " +
            "ruas_tulang_belakang, keterangan_ruas_tulang_belakang, anus, keterangan_anus, diagnosa, tatalaksana " +
            "FROM penilaian_bayi_baru_lahir WHERE no_rawat=? LIMIT 1";
        try (PreparedStatement ps = koneksi.prepareStatement(sqlPbb)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.adaPbb = true;
                    c.pbbTgl = safe(rs.getString("tanggal"));
                    c.pbbDokter = safe(rs.getString("kd_dokter"));
                    c.pbbRmIbu = safe(rs.getString("no_rkm_medis_ibu"));
                    c.pbbUk = safe(rs.getString("umur_kehamilan"));
                    c.pbbUrutan = safe(rs.getString("urutan_kehamilan"));
                    c.pbbF1 = safe(rs.getString("f1")); c.pbbU1 = safe(rs.getString("u1")); c.pbbT1 = safe(rs.getString("t1"));
                    c.pbbR1 = safe(rs.getString("r1")); c.pbbW1 = safe(rs.getString("w1")); c.pbbN1 = safe(rs.getString("n1"));
                    c.pbbF5 = safe(rs.getString("f5")); c.pbbU5 = safe(rs.getString("u5")); c.pbbT5 = safe(rs.getString("t5"));
                    c.pbbR5 = safe(rs.getString("r5")); c.pbbW5 = safe(rs.getString("w5")); c.pbbN5 = safe(rs.getString("n5"));
                    c.pbbF10 = safe(rs.getString("f10")); c.pbbU10 = safe(rs.getString("u10")); c.pbbT10 = safe(rs.getString("t10"));
                    c.pbbR10 = safe(rs.getString("r10")); c.pbbW10 = safe(rs.getString("w10")); c.pbbN10 = safe(rs.getString("n10"));
                    c.pbbBb = safe(rs.getString("bblahir"));
                    c.pbbPb = safe(rs.getString("panjang_badan"));
                    c.pbbLk = safe(rs.getString("lingkar_kepala"));
                    c.pbbResusitasi = safe(rs.getString("resusitasi_saat_lahir"));
                    c.pbbKetResusitasi = safe(rs.getString("keterangan_resusitasi_saat_lahir"));
                    c.pbbObat = safe(rs.getString("obat_diberikan_saat_lahir"));
                    c.pbbKetBayi = safe(rs.getString("keterangan_lainnya_keadaan_bayi"));
                    c.pbbKondisiUmum = safe(rs.getString("kondisi_umum"));
                    c.pbbKetKondisiUmum = safe(rs.getString("keterangan_kondisi_umum"));
                    c.pbbKulit = safe(rs.getString("kulit")); c.pbbKetKulit = safe(rs.getString("keterangan_kulit"));
                    c.pbbKepala = safe(rs.getString("kepala")); c.pbbKetKepala = safe(rs.getString("keterangan_kepala"));
                    c.pbbMata = safe(rs.getString("mata")); c.pbbKetMata = safe(rs.getString("keterangan_mata"));
                    c.pbbPerut = safe(rs.getString("perut")); c.pbbKetPerut = safe(rs.getString("keterangan_perut"));
                    c.pbbTaliPusat = safe(rs.getString("tali_pusat")); c.pbbKetTaliPusat = safe(rs.getString("keterangan_tali_pusat"));
                    c.pbbKelamin = safe(rs.getString("alat_kelamin")); c.pbbKetKelamin = safe(rs.getString("keterangan_alat_kelamin"));
                    c.pbbPunggung = safe(rs.getString("ruas_tulang_belakang")); c.pbbKetPunggung = safe(rs.getString("keterangan_ruas_tulang_belakang"));
                    c.pbbAnus = safe(rs.getString("anus")); c.pbbKetAnus = safe(rs.getString("keterangan_anus"));
                    c.pbbDiagnosis = safe(rs.getString("diagnosa"));
                    c.pbbTatalaksana = safe(rs.getString("tatalaksana"));
                }
            }
        } catch (Exception ignored) {}

        // 3. penilaian_medis_ranap_neonatus
        String sqlPmrn = "SELECT tanggal, kd_dokter, no_rkm_medis_ibu, usiahamil, faktor_risiko_neonatal, keterangan_faktor_risiko_neonatal, " +
            "tanggal_persalinan, inisiasi_menyusui, " +
            "f1, u1, t1, r1, w1, n1, f5, u5, t5, r5, w5, n5, f10, u10, t10, r10, w10, n10, " +
            "nadi, rr, suhu, bb, pb, lk, kulit, keterangan_kulit, kepala, keterangan_kepala, " +
            "mata, keterangan_mata, mulut, keterangan_mulut, abdomen, keterangan_abdomen, " +
            "genitalia, keterangan_genitalia, anus, keterangan_anus, muskulos, keterangan_muskulos, " +
            "kelainan_lainnya, diagnosis, tata, edukasi " +
            "FROM penilaian_medis_ranap_neonatus WHERE no_rawat=? LIMIT 1";
        try (PreparedStatement ps = koneksi.prepareStatement(sqlPmrn)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.adaPmrn = true;
                    c.pmrnTgl = safe(rs.getString("tanggal"));
                    c.pmrnDokter = safe(rs.getString("kd_dokter"));
                    c.pmrnRmIbu = safe(rs.getString("no_rkm_medis_ibu"));
                    c.pmrnUk = safe(rs.getString("usiahamil"));
                    c.pmrnFaktorRisiko = safe(rs.getString("faktor_risiko_neonatal"));
                    c.pmrnKetRisiko = safe(rs.getString("keterangan_faktor_risiko_neonatal"));
                    c.pmrnTglPersalinan = safe(rs.getString("tanggal_persalinan"));
                    c.pmrnImd = safe(rs.getString("inisiasi_menyusui"));
                    c.pmrnF1 = safe(rs.getString("f1")); c.pmrnU1 = safe(rs.getString("u1")); c.pmrnT1 = safe(rs.getString("t1"));
                    c.pmrnR1 = safe(rs.getString("r1")); c.pmrnW1 = safe(rs.getString("w1")); c.pmrnN1 = safe(rs.getString("n1"));
                    c.pmrnF5 = safe(rs.getString("f5")); c.pmrnU5 = safe(rs.getString("u5")); c.pmrnT5 = safe(rs.getString("t5"));
                    c.pmrnR5 = safe(rs.getString("r5")); c.pmrnW5 = safe(rs.getString("w5")); c.pmrnN5 = safe(rs.getString("n5"));
                    c.pmrnF10 = safe(rs.getString("f10")); c.pmrnU10 = safe(rs.getString("u10")); c.pmrnT10 = safe(rs.getString("t10"));
                    c.pmrnR10 = safe(rs.getString("r10")); c.pmrnW10 = safe(rs.getString("w10")); c.pmrnN10 = safe(rs.getString("n10"));
                    c.pmrnNadi = safe(rs.getString("nadi"));
                    c.pmrnRr = safe(rs.getString("rr"));
                    c.pmrnSuhu = safe(rs.getString("suhu"));
                    c.pmrnBb = safe(rs.getString("bb"));
                    c.pmrnPb = safe(rs.getString("pb"));
                    c.pmrnLk = safe(rs.getString("lk"));
                    c.pmrnKulit = safe(rs.getString("kulit")); c.pmrnKetKulit = safe(rs.getString("keterangan_kulit"));
                    c.pmrnKepala = safe(rs.getString("kepala")); c.pmrnKetKepala = safe(rs.getString("keterangan_kepala"));
                    c.pmrnMata = safe(rs.getString("mata")); c.pmrnKetMata = safe(rs.getString("keterangan_mata"));
                    c.pmrnMulut = safe(rs.getString("mulut")); c.pmrnKetMulut = safe(rs.getString("keterangan_mulut"));
                    c.pmrnAbdomen = safe(rs.getString("abdomen")); c.pmrnKetAbdomen = safe(rs.getString("keterangan_abdomen"));
                    c.pmrnGenitalia = safe(rs.getString("genitalia")); c.pmrnKetGenitalia = safe(rs.getString("keterangan_genitalia"));
                    c.pmrnAnus = safe(rs.getString("anus")); c.pmrnKetAnus = safe(rs.getString("keterangan_anus"));
                    c.pmrnMuskulos = safe(rs.getString("muskulos")); c.pmrnKetMuskulos = safe(rs.getString("keterangan_muskulos"));
                    c.pmrnKelainanLain = safe(rs.getString("kelainan_lainnya"));
                    c.pmrnDiagnosis = safe(rs.getString("diagnosis"));
                    c.pmrnTata = safe(rs.getString("tata"));
                    c.pmrnEdukasi = safe(rs.getString("edukasi"));
                }
            }
        } catch (Exception ignored) {}

        // 4. penilaian_awal_keperawatan_ranap_neonatus (opsional)
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT keluhan_utama, prenatal_uk, kebutuhan_biologis_nutrisi, kebutuhan_biologis_nutrisi_keterangan, " +
                "gastrointestinal_mulut, kondisi_klinis_pulang, perencanaan_pulang, rencana " +
                "FROM penilaian_awal_keperawatan_ranap_neonatus WHERE no_rawat=? LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.kepKeluhanUtama = safe(rs.getString("keluhan_utama"));
                    c.kepUk = safe(rs.getString("prenatal_uk"));
                    c.kepNutrisi = safe(rs.getString("kebutuhan_biologis_nutrisi"));
                    c.kepNutrisiKet = safe(rs.getString("kebutuhan_biologis_nutrisi_keterangan"));
                    c.kepMulut = safe(rs.getString("gastrointestinal_mulut"));
                    c.kepKondisiPulang = safe(rs.getString("kondisi_klinis_pulang"));
                    c.kepRencanaPulang = safe(rs.getString("perencanaan_pulang"));
                    c.kepRencana = safe(rs.getString("rencana"));
                }
            }
        } catch (Exception ignored) {}

        // 5. catatan_resusitasi_bayi (opsional)
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT tgl_resusitasi, jam_mulai, jam_selesai, tindakan_resusitasi, kd_dokter " +
                "FROM catatan_resusitasi_bayi WHERE no_rawat=? ORDER BY tgl_resusitasi DESC LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.resuTgl = safe(rs.getString("tgl_resusitasi"));
                    c.resuMulai = safe(rs.getString("jam_mulai"));
                    c.resuSelesai = safe(rs.getString("jam_selesai"));
                    c.resuTindakan = safe(rs.getString("tindakan_resusitasi"));
                    c.resuDokter = safe(rs.getString("kd_dokter"));
                }
            }
        } catch (Exception ignored) {}

        // 6. pemeriksaan_ranap / ralan (fallback keluhan & rtl)
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT keluhan, rtl FROM pemeriksaan_ranap WHERE no_rawat=? ORDER BY tgl_perawatan DESC, jam_rawat DESC LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.soapKeluhan = safe(rs.getString("keluhan"));
                    c.soapRtl = safe(rs.getString("rtl"));
                }
            }
        } catch (Exception ignored) {}

        // 7. kamar_inap status pulang
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT stts_pulang, tgl_keluar, jam_keluar FROM kamar_inap " +
                "WHERE no_rawat=? AND stts_pulang NOT IN ('-','Pindah Kamar','') " +
                "ORDER BY tgl_keluar DESC, jam_keluar DESC LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.sttsPulangKi = safe(rs.getString("stts_pulang"));
                    c.tglKeluarKi = safe(rs.getString("tgl_keluar"));
                    c.jamKeluarKi = safe(rs.getString("jam_keluar"));
                }
            }
        } catch (Exception ignored) {}

        // 8. Obat yang diberikan selama kunjungan (untuk cek Vit K / Salep Mata)
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT GROUP_CONCAT(DISTINCT d.nama_brng SEPARATOR ' | ') AS daftar " +
                "FROM detail_pemberian_obat p INNER JOIN databarang d ON p.kode_brng=d.kode_brng WHERE p.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) c.obatKunjungan = safe(rs.getString("daftar"));
            }
        } catch (Exception ignored) {}

        // 9. stunting_pengukuran (Z-Score)
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT tgl_ukur, zscore_bbu, status_bbu, zscore_tbu, status_tbu, zscore_bbtb, status_bbtb " +
                "FROM stunting_pengukuran WHERE no_rawat=? OR no_rkm_medis=? ORDER BY tgl_ukur DESC, id DESC LIMIT 1")) {
            ps.setString(1, noRawat);
            ps.setString(2, c.noRkmMedis);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.adaStunting = true;
                    c.tglUkurStunting = safe(rs.getString("tgl_ukur"));
                    double bbu = rs.getDouble("zscore_bbu"); if (!rs.wasNull()) c.zBbu = bbu;
                    double tbu = rs.getDouble("zscore_tbu"); if (!rs.wasNull()) c.zTbu = tbu;
                    double bbtb = rs.getDouble("zscore_bbtb"); if (!rs.wasNull()) c.zBbtb = bbtb;
                    c.stBbu = safe(rs.getString("status_bbu"));
                    c.stTbu = safe(rs.getString("status_tbu"));
                    c.stBbtb = safe(rs.getString("status_bbtb"));
                }
            }
        } catch (Exception ignored) {}

        return c;
    }

    private static Map<String, String> loadTrackedIds(Connection koneksi, String noRawat) {
        Map<String, String> map = new HashMap<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT jenis_item, id_resource FROM satu_sehat_neonatus_resource WHERE no_rawat=? AND id_resource IS NOT NULL AND id_resource<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString("jenis_item"), rs.getString("id_resource"));
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    private static void preloadLegacyBirthIds(Connection koneksi, String noRawat, Map<String, String> existing) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT obs_berat_lahir_id, obs_panjang_lahir_id, obs_goldar_id " +
                "FROM satu_sehat_akta_kelahiran_resource WHERE no_rawat=? LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String bb = safe(rs.getString("obs_berat_lahir_id"));
                    String pb = safe(rs.getString("obs_panjang_lahir_id"));
                    String gd = safe(rs.getString("obs_goldar_id"));
                    if (!bb.isEmpty() && !existing.containsKey("UKUR_BB_LAHIR")) existing.put("UKUR_BB_LAHIR", bb);
                    if (!pb.isEmpty() && !existing.containsKey("UKUR_PB_LAHIR")) existing.put("UKUR_PB_LAHIR", pb);
                    if (!gd.isEmpty() && !existing.containsKey("BAYI_GOLDAR")) existing.put("BAYI_GOLDAR", gd);
                }
            }
        } catch (Exception ignored) {}
    }

    private static boolean hasAnyTtv(Connection koneksi, String table, String noRawat) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT 1 FROM " + table + " WHERE no_rawat=? AND id_observation IS NOT NULL AND id_observation<>'' LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void kirimItem(
            Connection koneksi,
            ApiSatuSehat api,
            ObjectMapper mapper,
            HttpHeaders headers,
            String url,
            String noRawat,
            String jenisItem,
            String resourceType,
            String kode,
            String payload,
            String ket,
            Map<String, String> existing,
            HasilKirimNeonatus hasil) {
        String existId = existing.get(jenisItem);
        if (existId != null && !existId.isEmpty()) {
            hasil.totalSudahAda++;
            return;
        }
        String err = "";
        String idRes = "";
        try {
            HttpEntity<String> entity = new HttpEntity<>(payload, headers);
            String resp = api.getRest().exchange(url, HttpMethod.POST, entity, String.class).getBody();
            JsonNode root = mapper.readTree(resp);
            idRes = safe(root.path("id").asText());
        } catch (HttpStatusCodeException ex) {
            err = "HTTP " + ex.getStatusCode() + ": " + ex.getResponseBodyAsString();
        } catch (Exception ex) {
            err = ex.getMessage();
        }

        if (!idRes.isEmpty()) {
            existing.put(jenisItem, idRes);
            hasil.totalTerkirim++;
            hasil.logDetail.append("[OK] ").append(jenisItem).append(" -> ").append(idRes).append("\n");
            simpanTrackingItem(koneksi, noRawat, jenisItem, resourceType, idRes, kode, ket, "Terkirim", "");
        } else {
            hasil.totalGagal++;
            hasil.logDetail.append("[GAGAL] ").append(jenisItem).append(" -> ").append(err).append("\n");
            simpanTrackingItem(koneksi, noRawat, jenisItem, resourceType, "", kode, ket, "Gagal", err);
        }
    }

    private static void simpanTrackingItem(Connection koneksi, String noRawat, String jenisItem,
            String resourceType, String idResource, String kode, String ket, String status, String err) {
        String sql = "REPLACE INTO satu_sehat_neonatus_resource " +
            "(no_rawat, jenis_item, resource_type, id_resource, kode, keterangan, status_kirim, pesan_error, tgl_kirim) " +
            "VALUES (?,?,?,?,?,?,?,?,NOW())";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            ps.setString(2, jenisItem);
            ps.setString(3, resourceType);
            ps.setString(4, emptyToNull(idResource));
            ps.setString(5, emptyToNull(kode));
            ps.setString(6, ket != null && ket.length() > 250 ? ket.substring(0, 250) : emptyToNull(ket));
            ps.setString(7, status);
            ps.setString(8, err != null && err.length() > 1000 ? err.substring(0, 1000) : emptyToNull(err));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpanTrackingItem neonatus: " + e);
        }
    }

    private static void kirimApgarMenit(
            Connection koneksi, ApiSatuSehat api, ObjectMapper mapper, HttpHeaders headers, String link,
            String noRawat, String idPasien, String nmPasien, String idEncounter, String idPraktisi, String tglIso,
            int menit, String wScore, String fScore, String rScore, String tScore, String uScore, String totalScore,
            String codeW, String dispW, String codeF, String dispF, String codeR, String dispR,
            String codeT, String dispT, String codeU, String dispU, String codeTot, String dispTot,
            Map<String, String> existing, HasilKirimNeonatus hasil) {
        String prefix = "APGAR_M" + menit + "_";
        String[][] wMap = {{"LA6722-8", "Blue, pale"}, {"LA6723-6", "Body pink, extremities blue"}, {"LA6724-4", "Good color all over"}};
        String[][] fMap = {{"LA6716-0", "No heart rate"}, {"LA6717-8", "Fewer than 100 beats per minute"}, {"LA6718-6", "At least 100 beats per minute"}};
        String[][] rMap = {{"LA6719-4", "No response to airways being suctioned"}, {"LA6720-2", "Grimace during suctioning"}, {"LA6721-0", "Grimace and pulling away, cough, or sneeze during suctioning"}};
        String[][] tMap = {{"LA6713-7", "Limp; flaccid"}, {"LA6714-5", "Some flexion of arms and legs"}, {"LA6715-2", "Active motion"}};
        String[][] uMap = {{"LA6725-1", "Not breathing"}, {"LA6726-9", "Weak cry; may sound like whimpering, slow or irregular breathing"}, {"LA6727-7", "Good, strong cry; breathing rate and effort normal"}};

        kirimApgarKomponen(koneksi, api, mapper, headers, link, noRawat, idPasien, nmPasien, idEncounter, idPraktisi, tglIso,
            prefix + "COLOR", codeW, dispW, wScore, wMap, existing, hasil);
        kirimApgarKomponen(koneksi, api, mapper, headers, link, noRawat, idPasien, nmPasien, idEncounter, idPraktisi, tglIso,
            prefix + "HR", codeF, dispF, fScore, fMap, existing, hasil);
        kirimApgarKomponen(koneksi, api, mapper, headers, link, noRawat, idPasien, nmPasien, idEncounter, idPraktisi, tglIso,
            prefix + "GRIMACE", codeR, dispR, rScore, rMap, existing, hasil);
        kirimApgarKomponen(koneksi, api, mapper, headers, link, noRawat, idPasien, nmPasien, idEncounter, idPraktisi, tglIso,
            prefix + "TONE", codeT, dispT, tScore, tMap, existing, hasil);
        kirimApgarKomponen(koneksi, api, mapper, headers, link, noRawat, idPasien, nmPasien, idEncounter, idPraktisi, tglIso,
            prefix + "RESP", codeU, dispU, uScore, uMap, existing, hasil);

        Integer tot = parseApgarTotal(totalScore);
        if (tot != null && tot >= 0 && tot <= 10) {
            String[] interp = interpretApgarTotal(tot);
            kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, prefix + "TOTAL", "Observation", codeTot,
                buildObsQuantityWithInterpretation(idPasien, nmPasien, idEncounter, idPraktisi, tglIso, "survey", "Survey",
                    "http://loinc.org", codeTot, dispTot, tot, "{score}", "{score}",
                    "http://snomed.info/sct", interp[0], interp[1], interp[2]),
                dispTot + ": " + tot, existing, hasil);
        }
    }

    private static void kirimApgarKomponen(
            Connection koneksi, ApiSatuSehat api, ObjectMapper mapper, HttpHeaders headers, String link,
            String noRawat, String idPasien, String nmPasien, String idEncounter, String idPraktisi, String tglIso,
            String jenisItem, String loincCode, String loincDisp, String rawScore, String[][] laMap,
            Map<String, String> existing, HasilKirimNeonatus hasil) {
        Integer idx = parseApgar012(rawScore);
        if (idx == null) return;
        String laCode = laMap[idx][0];
        String laDisp = laMap[idx][1];
        kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, jenisItem, "Observation", loincCode,
            buildObsCodeableConcept(idPasien, nmPasien, idEncounter, idPraktisi, tglIso, "survey", "Survey",
                "http://loinc.org", loincCode, loincDisp, "http://loinc.org", laCode, laDisp),
            loincDisp + "=" + idx + " (" + laDisp + ")", existing, hasil);
    }

    private static void kirimHeadToToe(
            Connection koneksi, ApiSatuSehat api, ObjectMapper mapper, HttpHeaders headers, String link,
            String noRawat, String idPasien, String nmPasien, String idEncounter, String idPraktisi, String tglIso,
            String jenisItem, String loincCode, String loincDisp, String extraFields, String[] exam,
            Map<String, String> existing, HasilKirimNeonatus hasil) {
        if (exam == null) return;
        String status = exam[0];
        String ket = exam[1];
        boolean abnormal = "Abnormal".equalsIgnoreCase(status);
        String interpCode = abnormal ? "A" : "N";
        String interpDisp = abnormal ? "Abnormal" : "Normal";
        String valText = !ket.isEmpty() ? ket : (abnormal ? "Abnormal" : "Dalam Batas Normal (dbn)");

        String json = "{" +
            "\"resourceType\":\"Observation\"," +
            "\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"Exam\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + esc(loincDisp) + "\"}]}," +
            extraFields +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueString\":\"" + esc(valText) + "\"," +
            "\"interpretation\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ObservationInterpretation\",\"code\":\"" + interpCode + "\",\"display\":\"" + interpDisp + "\"}]}]" +
        "}";
        kirimItem(koneksi, api, mapper, headers, link + "/Observation", noRawat, jenisItem, "Observation", loincCode,
            json, status + ": " + valText, existing, hasil);
    }

    // ── JSON Builders ──────────────────────────────────────────────────────────

    private static String buildObsValueTime(String idPasien, String nmPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp, String timeVal) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueTime\":\"" + timeVal + "\"" +
        "}";
    }

    private static String buildObsInteger(String idPasien, String nmPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp, int val) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueInteger\":" + val +
        "}";
    }

    private static String buildObsBoolean(String idPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp, boolean val) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueBoolean\":" + val +
        "}";
    }

    private static String buildObsQuantity(String idPasien, String nmPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp,
            double val, String unit, String ucumCode, String note) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueQuantity\":{\"value\":" + val + ",\"unit\":\"" + unit + "\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"" + ucumCode + "\"}" +
            (!note.isEmpty() ? ",\"note\":[{\"text\":\"" + esc(note) + "\"}]" : "") +
        "}";
    }

    private static String buildObsQuantityWithInterpretation(String idPasien, String nmPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp,
            double val, String unit, String ucumCode, String intSys, String intCode, String intDisp, String intText) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueQuantity\":{\"value\":" + val + ",\"unit\":\"" + unit + "\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"" + ucumCode + "\"}," +
            "\"interpretation\":[{\"coding\":[{\"system\":\"" + intSys + "\",\"code\":\"" + intCode + "\",\"display\":\"" + esc(intDisp) + "\"}],\"text\":\"" + esc(intText) + "\"}]" +
        "}";
    }

    private static String buildObsCodeableConcept(String idPasien, String nmPasien, String idEncounter, String idPraktisi,
            String tglIso, String catCode, String catDisp, String sys, String code, String disp,
            String valSys, String valCode, String valDisp) {
        return "{" +
            "\"resourceType\":\"Observation\",\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\",\"issued\":\"" + tglIso + "\"," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\"}]," +
            "\"valueCodeableConcept\":{\"coding\":[{\"system\":\"" + valSys + "\",\"code\":\"" + valCode + "\",\"display\":\"" + esc(valDisp) + "\"}]}" +
        "}";
    }

    private static String buildProcedure(String idPasien, String nmPasien, String idEncounter, String idPraktisi, String nmDokter,
            String startIso, String endIso, String status, String catCode, String catDisp,
            String codeSys, String code, String codeDisp, String codeText, String note) {
        return "{" +
            "\"resourceType\":\"Procedure\",\"status\":\"" + status + "\"," +
            "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + catCode + "\",\"display\":\"" + esc(catDisp) + "\"}]}," +
            "\"code\":{\"coding\":[{\"system\":\"" + codeSys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(codeDisp) + "\"}],\"text\":\"" + esc(codeText) + "\"}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"performedPeriod\":{\"start\":\"" + startIso + "\",\"end\":\"" + endIso + "\"}," +
            "\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idPraktisi + "\",\"display\":\"" + esc(nmDokter) + "\"}}]" +
            (!note.isEmpty() ? ",\"note\":[{\"text\":\"" + esc(note) + "\"}]" : "") +
        "}";
    }

    private static String buildConditionKeluhanUtama(String idPasien, String nmPasien, String idEncounter,
            String snomedCode, String snomedDisp, String noteText) {
        return "{" +
            "\"resourceType\":\"Condition\"," +
            "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]}," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"chief-complaint\",\"display\":\"Chief Complaint\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + snomedCode + "\",\"display\":\"" + esc(snomedDisp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"note\":[{\"text\":\"" + esc(noteText) + "\"}]" +
        "}";
    }

    private static String buildConditionPulang(String idPasien, String nmPasien, String idEncounter,
            String snomedCode, String snomedDisp, String recordedIso, String noteText) {
        return "{" +
            "\"resourceType\":\"Condition\"," +
            "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]}," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + snomedCode + "\",\"display\":\"" + esc(snomedDisp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"recordedDate\":\"" + recordedIso + "\"," +
            "\"note\":[{\"text\":\"" + esc(noteText) + "\"}]" +
        "}";
    }

    private static String buildFollowUpServiceRequest(String orgId, String noRawat, String idPasien, String idEncounter,
            String idPraktisi, String nmDokter, String occIso, String instruction) {
        return "{" +
            "\"resourceType\":\"ServiceRequest\"," +
            "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\",\"value\":\"FU-" + esc(noRawat) + "\"}]," +
            "\"status\":\"active\",\"intent\":\"original-order\",\"priority\":\"routine\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"3457005\",\"display\":\"Patient referral\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"185389009\",\"display\":\"Follow-up visit\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}," +
            "\"occurrenceDateTime\":\"" + occIso + "\"," +
            "\"authoredOn\":\"" + occIso + "\"," +
            "\"requester\":{\"reference\":\"Practitioner/" + idPraktisi + "\",\"display\":\"" + esc(nmDokter) + "\"}," +
            "\"performer\":[{\"reference\":\"Practitioner/" + idPraktisi + "\",\"display\":\"" + esc(nmDokter) + "\"}]," +
            "\"patientInstruction\":\"" + esc(instruction) + "\"" +
        "}";
    }

    // ── Resolvers & Mappers ────────────────────────────────────────────────────

    private static String resolveJamLahir(NeonatusContext c) {
        String j = c.pbJamLahir;
        if (!j.isEmpty() && !j.equals("00:00:00")) {
            return j.length() == 5 ? j + ":00" : (j.length() >= 8 ? j.substring(0, 8) : j);
        }
        String src = !c.pmrnTglPersalinan.isEmpty() ? c.pmrnTglPersalinan : c.pbbTgl;
        if (src.length() >= 19) {
            String t = src.substring(11, 19);
            if (!t.equals("00:00:00")) return t;
        }
        return "";
    }

    private static String buildKeluhanText(NeonatusContext c) {
        if (!c.kepKeluhanUtama.isEmpty() && !c.kepKeluhanUtama.equals("-")) return c.kepKeluhanUtama;
        if (!c.soapKeluhan.isEmpty() && !c.soapKeluhan.equals("-")) return c.soapKeluhan;
        if (!c.pmrnKelainanLain.isEmpty() && !c.pmrnKelainanLain.equals("-")) return c.pmrnKelainanLain;
        if (!c.pmrnFaktorRisiko.isEmpty() && !c.pmrnFaktorRisiko.equalsIgnoreCase("Tidak Ada")) {
            return trimJoin(c.pmrnFaktorRisiko, c.pmrnKetRisiko, ": ");
        }
        if (!c.pbbKetKondisiUmum.isEmpty() && !c.pbbKetKondisiUmum.equals("-")) return c.pbbKetKondisiUmum;
        if (!c.pbbKetBayi.isEmpty() && !c.pbbKetBayi.equals("-")) return c.pbbKetBayi;
        return "";
    }

    private static String[] mapKeluhanToSnomed(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (containsAny(t, "asfiksia", "asphyxia", "tidak menangis", "merintih")) {
            return new String[]{"77362009", "Mild to moderate birth asphyxia"};
        }
        if (containsAny(t, "sesak", "rds", "distres", "napas cepat", "retraksi", "takipnea")) {
            return new String[]{"267036007", "Dyspnea"};
        }
        if (containsAny(t, "demam", "febris", "panas", "hipertermi")) {
            return new String[]{"386661006", "Fever"};
        }
        if (containsAny(t, "kuning", "ikterik", "ikterus", "jaundice", "hiperbilirubin")) {
            return new String[]{"18165001", "Jaundice"};
        }
        if (containsAny(t, "kejang", "seizure")) {
            return new String[]{"91175000", "Seizure"};
        }
        if (containsAny(t, "muntah", "vomit")) {
            return new String[]{"422400008", "Vomiting"};
        }
        if (containsAny(t, "bblr", "preterm", "premature", "berat lahir rendah")) {
            return new String[]{"276610007", "Low birth weight infant"};
        }
        if (containsAny(t, "malas minum", "tidak mau menyusu", "refleks hisap lemah")) {
            return new String[]{"299708005", "Difficulty feeding"};
        }
        return new String[]{"404684003", "Clinical finding"};
    }

    private static String[] pickExam(String st1, String ket1, String st2, String ket2) {
        String s1 = safe(st1), k1 = safe(ket1), s2 = safe(st2), k2 = safe(ket2);
        boolean v1 = !s1.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(s1);
        boolean v2 = !s2.isEmpty() && !"Tidak Diperiksa".equalsIgnoreCase(s2);
        if (v1 && ("Abnormal".equalsIgnoreCase(s1) || !v2 || !k1.isEmpty())) {
            return new String[]{s1, k1};
        }
        if (v2) {
            return new String[]{s2, k2};
        }
        return null;
    }

    private static Boolean detectAsiEksklusif(NeonatusContext c, String gabung) {
        String nut = (c.kepNutrisi + " " + c.kepNutrisiKet).toLowerCase(Locale.ROOT);
        if (containsAny(nut, "pasi", "formula", "sufor")) return Boolean.FALSE;
        if (containsAny(nut, "asi eksklusif", "asi saja") || (nut.contains("asi") && !nut.contains("pasi") && !nut.contains("formula"))) {
            return Boolean.TRUE;
        }
        if (containsAny(gabung, "asi eksklusif", "asi ekslusif")) return Boolean.TRUE;
        if (containsAny(gabung, "susu formula", "pasi")) return Boolean.FALSE;
        return null;
    }

    private static String buildFollowUpInstruction(NeonatusContext c) {
        String[] cands = {c.pmrnEdukasi, c.kepRencanaPulang, c.soapRtl, c.pmrnTata, c.pbbTatalaksana, c.kepRencana};
        for (String s : cands) {
            if (!s.isEmpty() && containsAny(s.toLowerCase(Locale.ROOT), "kontrol", "poliklinik", "poli anak", "follow up", "kunjungan ulang")) {
                return s;
            }
        }
        return "";
    }

    private static String[] resolveKondisiPulang(NeonatusContext c) {
        String st = !c.sttsPulangKi.isEmpty() ? c.sttsPulangKi : c.kepKondisiPulang;
        if (st.isEmpty()) return null;
        String low = st.toLowerCase(Locale.ROOT);
        if (containsAny(low, "meninggal", "wafat", "mati")) {
            return new String[]{"419099009", "Dead", st};
        }
        if (containsAny(low, "sembuh", "sehat", "membaik", "baik", "stabil", "atas persetujuan dokter", "pulang")) {
            return new String[]{"359746009", "Patient's condition stable", st};
        }
        if (containsAny(low, "rujuk", "aps", "paksa", "belum sembuh", "kritis", "buruk")) {
            return new String[]{"271596009", "Unstable status", st};
        }
        return new String[]{"359746009", "Patient's condition stable", st};
    }

    private static String[] mapGoldar(String gd) {
        String g = gd.trim().toUpperCase(Locale.ROOT);
        if ("A".equals(g)) return new String[]{"LA19710-5", "Group A"};
        if ("B".equals(g)) return new String[]{"LA19709-7", "Group B"};
        if ("AB".equals(g)) return new String[]{"LA19712-1", "Group AB"};
        if ("O".equals(g)) return new String[]{"LA19711-3", "Group O"};
        return null;
    }

    private static String[] interpretBirthWeight(double gram) {
        if (gram < 2500) return new String[]{"276610007", "Low birth weight infant", "BBLR (Berat Bayi Lahir Rendah)"};
        if (gram > 4000) return new String[]{"276613009", "High birth weight", "BBLB (Berat Bayi Lahir Besar)"};
        return new String[]{"276712009", "Normal birth weight", "BBLC (Bayi Berat Lahir Cukup)"};
    }

    private static String[] interpretApgarTotal(int score) {
        if (score <= 3) return new String[]{"206120001", "Severe birth asphyxia", "Asfiksia berat"};
        if (score <= 6) return new String[]{"77362009", "Mild to moderate birth asphyxia", "Asfiksia sedang"};
        return new String[]{"169826009", "Normal Apgar score", "Normal"};
    }

    private static String[] interpretZscoreBbu(double z, String st) {
        if (z < -3.0) return new String[]{"248342006", "Underweight", !st.isEmpty() ? st : "Berat badan sangat kurang"};
        if (z < -2.0) return new String[]{"248342006", "Underweight", !st.isEmpty() ? st : "Berat badan kurang"};
        if (z > 1.0) return new String[]{"162864005", "Body weight above normal", !st.isEmpty() ? st : "Risiko berat badan lebih"};
        return new String[]{"248345008", "Body weight normal", !st.isEmpty() ? st : "Normal"};
    }

    private static String[] interpretZscorePbu(double z, String st) {
        if (z < -3.0) return new String[]{"444252002", "Severe stunting", !st.isEmpty() ? st : "Sangat pendek"};
        if (z < -2.0) return new String[]{"237838001", "Stunting", !st.isEmpty() ? st : "Pendek"};
        if (z > 3.0) return new String[]{"415532004", "Tall stature", !st.isEmpty() ? st : "Tinggi"};
        return new String[]{"17489000", "Body height normal for age", !st.isEmpty() ? st : "Normal"};
    }

    private static String[] interpretZscoreBbpb(double z, String st) {
        if (z < -2.0) return new String[]{"248325000", "Undernourished", !st.isEmpty() ? st : "Gizi Kurang"};
        if (z > 2.0) return new String[]{"238131007", "Overweight", !st.isEmpty() ? st : "Gizi Lebih"};
        return new String[]{"248324001", "Well nourished", !st.isEmpty() ? st : "Gizi Baik"};
    }

    private static String resolveIdPraktisi(sekuel Sequel, SatuSehatCekNIK cekViaSatuSehat, String kdDokter, String fallbackKdDokter) {
        for (String kd : new String[]{kdDokter, fallbackKdDokter}) {
            if (kd == null || kd.trim().isEmpty()) continue;
            String ktp = safe(Sequel.cariIsi("select no_ktp from pegawai where nik=? limit 1", kd.trim()));
            if (!ktp.isEmpty() && !ktp.equals("-")) {
                String id = safe(cekViaSatuSehat.tampilIDParktisi(ktp));
                if (!id.isEmpty()) return id;
            }
            String map = safe(Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=? limit 1", kd.trim()));
            if (!map.isEmpty()) return map;
        }
        return "";
    }

    private static Double normalizeGram(Double val) {
        if (val == null || val <= 0) return null;
        return val < 20.0 ? Math.round(val * 1000.0 * 10.0) / 10.0 : val;
    }

    private static Integer parseApgar012(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            int v = Integer.parseInt(raw.trim());
            return (v >= 0 && v <= 2) ? v : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer parseApgarTotal(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String d = raw.replaceAll("[^0-9]", "");
        if (d.isEmpty()) return null;
        try {
            return Integer.parseInt(d);
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer parsePositiveInt(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        Matcher m = Pattern.compile("(\\d+)").matcher(raw.trim());
        if (m.find()) {
            try {
                int v = Integer.parseInt(m.group(1));
                return v > 0 ? v : null;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static Double parseNumeric(String raw) {
        if (raw == null) return null;
        String clean = raw.trim().replace(",", ".");
        if (clean.isEmpty() || clean.equals("-")) return null;
        Matcher m = Pattern.compile("(-?\\d+(?:\\.\\d+)?)").matcher(clean);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static String toIsoWib(String dtStr) {
        Date now = new Date(System.currentTimeMillis() - 15000);
        Date parsed = null;
        if (dtStr != null && !dtStr.trim().isEmpty() && !dtStr.trim().startsWith("0000")) {
            try {
                parsed = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(dtStr.split("\\.")[0].trim());
            } catch (Exception e1) {
                try {
                    parsed = new SimpleDateFormat("yyyy-MM-dd").parse(dtStr.trim());
                } catch (Exception ignored) {}
            }
        }
        if (parsed == null || parsed.after(now)) {
            parsed = now;
        }
        SimpleDateFormat sdfIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
        sdfIso.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        return sdfIso.format(parsed);
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) {
            if (v != null && !v.trim().isEmpty() && !v.trim().equals("-")) return v.trim();
        }
        return "";
    }

    private static String trimJoin(String a, String b, String sep) {
        String sa = safe(a), sb = safe(b);
        if (sa.isEmpty()) return sb;
        if (sb.isEmpty() || sb.equals("-")) return sa;
        return sa + sep + sb;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }
}
