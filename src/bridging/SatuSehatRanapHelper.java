package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Helper terpadu untuk seluruh modul Rawat Inap SATUSEHAT (Playbook 02. Pelayanan - Rawat Inap).
 * Mendukung pengemasan FHIR Transaction Bundle (1x POST ke {{base_url}}) agar pengiriman jauh lebih cepat,
 * dengan fallback otomatis ke pengiriman per-resource apabila ada entri dalam batch yang ditolak server.
 * Seluruh pengiriman idempoten melalui tabel satu_sehat_ranap_resource dan pengecekan tabel resmi satu_sehat_*.
 */
public final class SatuSehatRanapHelper {

    private static final ObjectMapper mapper = new ObjectMapper();
    private static volatile boolean tableEnsured = false;
    private static final int BUNDLE_CHUNK_SIZE = 40;

    private SatuSehatRanapHelper() {}

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").trim();
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean isMeaningful(String s) {
        String t = nz(s).toLowerCase();
        if (t.isEmpty()) return false;
        return !t.equals("-") && !t.equals("--") && !t.equals("0")
                && !t.equals("tidak ada") && !t.equals("tidak")
                && !t.equals("disangkal") && !t.equals("tidak diperiksa")
                && !t.equals("belum diperiksa") && !t.equals("nihil")
                && !t.equals("none") && !t.equals("normal tidak diperiksa");
    }

    private static void ensureTable(Connection kon) {
        if (tableEnsured) return;
        String sql = "CREATE TABLE IF NOT EXISTS satu_sehat_ranap_resource ("
                + "no_rawat varchar(20) NOT NULL,"
                + "jenis_item varchar(80) NOT NULL,"
                + "kunci_unik varchar(80) NOT NULL,"
                + "resource_type varchar(40) NOT NULL,"
                + "id_resource varchar(80) NOT NULL,"
                + "tgl_kirim datetime DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (no_rawat, jenis_item, kunci_unik)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=latin1";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.executeUpdate();
            tableEnsured = true;
        } catch (Exception e) {
            System.out.println("Notif ensureTable satu_sehat_ranap_resource: " + e);
        }
    }

    private static Map<String, String> loadTracked(Connection kon, String noRawat) {
        ensureTable(kon);
        Map<String, String> map = new HashMap<>();
        try (PreparedStatement ps = kon.prepareStatement(
                "select jenis_item, kunci_unik, id_resource from satu_sehat_ranap_resource where no_rawat=? and id_resource<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString("jenis_item") + "::" + rs.getString("kunci_unik"), rs.getString("id_resource"));
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    private static void saveTrackedBatch(Connection kon, String noRawat, List<BundleEntry> entries, List<String> ids) {
        ensureTable(kon);
        try (PreparedStatement ps = kon.prepareStatement(
                "replace into satu_sehat_ranap_resource (no_rawat, jenis_item, kunci_unik, resource_type, id_resource) values (?,?,?,?,?)")) {
            int count = 0;
            for (int i = 0; i < entries.size(); i++) {
                String id = ids.get(i);
                if (id == null || id.isEmpty()) continue;
                BundleEntry e = entries.get(i);
                ps.setString(1, noRawat);
                ps.setString(2, e.jenisItem);
                ps.setString(3, e.kunciUnik);
                ps.setString(4, e.resourceType);
                ps.setString(5, id);
                ps.addBatch();
                count++;
            }
            if (count > 0) ps.executeBatch();
        } catch (Exception ignored) {}
    }

    private static void saveTracked(Connection kon, String noRawat, String jenisItem, String kunciUnik, String resourceType, String idResource) {
        if (idResource == null || idResource.trim().isEmpty()) return;
        ensureTable(kon);
        try (PreparedStatement ps = kon.prepareStatement(
                "replace into satu_sehat_ranap_resource (no_rawat, jenis_item, kunci_unik, resource_type, id_resource) values (?,?,?,?,?)")) {
            ps.setString(1, noRawat);
            ps.setString(2, jenisItem);
            ps.setString(3, kunciUnik);
            ps.setString(4, resourceType);
            ps.setString(5, idResource);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private static String toIso(String tglJam) {
        String s = nz(tglJam);
        if (s.isEmpty() || s.startsWith("0000")) return "";
        if (s.length() == 10) return s + "T00:00:00+07:00";
        if (s.length() >= 19) return s.substring(0, 10) + "T" + s.substring(11, 19) + "+07:00";
        return s.replace(" ", "T") + "+07:00";
    }

    // =========================================================================
    // TRANSACTION BUNDLE PACKAGER (1x POST {{base_url}} + Fallback Individual)
    // =========================================================================

    public static final class BundleEntry {
        public final String jenisItem;
        public final String kunciUnik;
        public final String resourceType;
        public final String fullUrl;
        public final String resourceJson;

        public BundleEntry(String jenisItem, String kunciUnik, String resourceType, String fullUrl, String resourceJson) {
            this.jenisItem = jenisItem;
            this.kunciUnik = kunciUnik;
            this.resourceType = resourceType;
            this.fullUrl = (fullUrl == null || fullUrl.isEmpty()) ? ("urn:uuid:" + UUID.randomUUID().toString()) : fullUrl;
            this.resourceJson = resourceJson;
        }
    }

    public static final class TransactionBundleBuilder {
        private final List<BundleEntry> entries = new ArrayList<>();
        private final Set<String> keys = new java.util.HashSet<>();

        public String add(String jenisItem, String kunciUnik, String resourceType, String resourceJson) {
            String uuid = "urn:uuid:" + UUID.randomUUID().toString();
            entries.add(new BundleEntry(jenisItem, kunciUnik, resourceType, uuid, resourceJson));
            keys.add(jenisItem + "::" + kunciUnik);
            return uuid;
        }

        public boolean has(String jenisItem, String kunciUnik) {
            return keys.contains(jenisItem + "::" + kunciUnik);
        }

        public int size() {
            return entries.size();
        }

        public List<BundleEntry> getEntries() {
            return entries;
        }
    }

    /**
     * Eksekusi seluruh antrean BundleEntry sebagai FHIR Transaction Bundle (chunk per 40 entry agar cepat & aman),
     * lalu simpan semua ID hasil ke satu_sehat_ranap_resource. Jika satu chunk gagal, fallback ke pengiriman satuan.
     */
    public static int executeTransactionBundles(Connection kon, ApiSatuSehat api, String link, String noRawat,
            TransactionBundleBuilder builder, Map<String, String> tracked, StringBuilder log) {
        List<BundleEntry> all = builder.getEntries();
        if (all.isEmpty()) return 0;

        int totalSent = 0;
        for (int start = 0; start < all.size(); start += BUNDLE_CHUNK_SIZE) {
            int end = Math.min(start + BUNDLE_CHUNK_SIZE, all.size());
            List<BundleEntry> chunk = all.subList(start, end);
            totalSent += sendBundleChunk(kon, api, link, noRawat, chunk, tracked, log);
        }
        return totalSent;
    }

    private static int sendBundleChunk(Connection kon, ApiSatuSehat api, String link, String noRawat,
            List<BundleEntry> chunk, Map<String, String> tracked, StringBuilder log) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"resourceType\":\"Bundle\",\"type\":\"transaction\",\"entry\":[");
        for (int i = 0; i < chunk.size(); i++) {
            BundleEntry e = chunk.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"fullUrl\":\"").append(e.fullUrl).append("\",")
              .append("\"resource\":").append(e.resourceJson).append(",")
              .append("\"request\":{\"method\":\"POST\",\"url\":\"").append(e.resourceType).append("\"}}");
        }
        sb.append("]}");

        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            h.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity req = new HttpEntity(sb.toString(), h);
            String resp = api.getRest().exchange(link, HttpMethod.POST, req, String.class).getBody();
            JsonNode root = mapper.readTree(resp);
            JsonNode respEntries = root.path("entry");
            if (respEntries.isArray() && respEntries.size() == chunk.size()) {
                List<String> ids = new ArrayList<>(chunk.size());
                Map<String, String> uuidToId = new HashMap<>();
                int sent = 0;
                for (int i = 0; i < chunk.size(); i++) {
                    BundleEntry e = chunk.get(i);
                    JsonNode re = respEntries.get(i);
                    String id = extractIdFromBundleResponseEntry(re, e.resourceType);
                    ids.add(id);
                    if (!id.isEmpty()) {
                        uuidToId.put(e.fullUrl, id);
                        tracked.put(e.jenisItem + "::" + e.kunciUnik, id);
                        sent++;
                    }
                }
                saveTrackedBatch(kon, noRawat, chunk, ids);
                if (log != null && sent > 0) {
                    log.append("&nbsp;&nbsp;<font color='green'>&#10003; Transaction Bundle (" + sent + "/" + chunk.size() + " resource Ranap)</font><br>");
                }
                return sent;
            }
        } catch (Exception ex) {
            System.out.println("Transaction Bundle chunk fallback (" + chunk.size() + " items): " + ex.getMessage());
        }

        // Fallback satuan bila batch ditolak (agar 1 entri bermasalah tidak menggagalkan entri lainnya)
        Map<String, String> resolvedUuid = new HashMap<>();
        int sentFallback = 0;
        for (BundleEntry e : chunk) {
            String json = e.resourceJson;
            for (Map.Entry<String, String> m : resolvedUuid.entrySet()) {
                if (json.contains(m.getKey())) {
                    json = json.replace(m.getKey(), m.getValue());
                }
            }
            if (json.contains("urn:uuid:")) continue; // referensi dependen gagal dibuat
            String id = postSingle(api, link, e.resourceType, json, log);
            if (!id.isEmpty()) {
                resolvedUuid.put(e.fullUrl, e.resourceType + "/" + id);
                saveTracked(kon, noRawat, e.jenisItem, e.kunciUnik, e.resourceType, id);
                tracked.put(e.jenisItem + "::" + e.kunciUnik, id);
                sentFallback++;
            }
        }
        return sentFallback;
    }

    private static String extractIdFromBundleResponseEntry(JsonNode re, String expectedType) {
        String id = nz(re.path("resource").path("id").asText());
        if (!id.isEmpty()) return id;
        String loc = nz(re.path("response").path("location").asText());
        if (loc.isEmpty()) return "";
        // Format umum: "Observation/12345/_history/1" atau "https://.../Observation/12345"
        String clean = loc.replaceAll("/_history/.*$", "");
        int idx = clean.lastIndexOf(expectedType + "/");
        if (idx >= 0) {
            return clean.substring(idx + expectedType.length() + 1).replaceAll("/.*$", "");
        }
        String[] parts = clean.split("/");
        return parts.length > 0 ? parts[parts.length - 1] : "";
    }

    private static String postSingle(ApiSatuSehat api, String link, String resourceType, String json, StringBuilder log) {
        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            h.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity req = new HttpEntity(json, h);
            String resp = api.getRest().exchange(link + "/" + resourceType, HttpMethod.POST, req, String.class).getBody();
            JsonNode id = mapper.readTree(resp).path("id");
            return id == null ? "" : id.asText();
        } catch (Exception e) {
            System.out.println("RANAP HELPER ERR " + resourceType + " : " + e);
            if (log != null) log.append("&nbsp;&nbsp;<font color='red'>&#10007; " + resourceType + ": " + esc(e.getMessage()) + "</font><br>");
        }
        return "";
    }

    // =========================================================================
    // 00 & 21. PATCH Location operationalStatus & Multi-Lokasi / Multi-DPJP
    // =========================================================================

    /**
     * Update status bed Location via JSON Patch RFC 6902 (O = Occupied, U = Unoccupied).
     */
    public static boolean patchLocationOperationalStatus(ApiSatuSehat api, String link, String idLokasi, boolean occupied) {
        if (idLokasi == null || idLokasi.trim().isEmpty()) return false;
        String code = occupied ? "O" : "U";
        String disp = occupied ? "Occupied" : "Unoccupied";
        String val = "{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0116\",\"code\":\"" + code + "\",\"display\":\"" + disp + "\"}";
        try {
            String patchReplace = "[{\"op\":\"replace\",\"path\":\"/operationalStatus\",\"value\":" + val + "}]";
            api.patch(link + "/Location/" + idLokasi.trim(), patchReplace, "application/json-patch+json");
            return true;
        } catch (Exception e1) {
            try {
                String patchAdd = "[{\"op\":\"add\",\"path\":\"/operationalStatus\",\"value\":" + val + "}]";
                api.patch(link + "/Location/" + idLokasi.trim(), patchAdd, "application/json-patch+json");
                return true;
            } catch (Exception e2) {
                System.out.println("Error PATCH Location operationalStatus (" + idLokasi + "): " + e2.getMessage());
                return false;
            }
        }
    }

    /**
     * Cek apakah pasien Ranap masih menunggu ruangan (sudah ada permintaan_ranap tapi belum masuk kamar_inap).
     */
    public static boolean isMenungguKetersediaanRuang(Connection kon, String noRawat) {
        int jmlKamar = 0;
        int jmlPermintaan = 0;
        try (PreparedStatement ps = kon.prepareStatement("select count(1) from kamar_inap where no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) jmlKamar = rs.getInt(1); }
        } catch (Exception ignored) {}
        if (jmlKamar > 0) return false;
        try (PreparedStatement ps = kon.prepareStatement("select count(1) from permintaan_ranap where no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) jmlPermintaan = rs.getInt(1); }
        } catch (Exception ignored) {}
        return jmlPermintaan > 0;
    }

    /**
     * Bangun array JSON "location": [...] dari seluruh riwayat kamar_inap (mendukung pindah kamar / titip rawat / pindah kelas).
     */
    public static String buildRanapLocationsJson(Connection kon, String noRawat, String fallbackIdLokasi,
            String fallbackNmLokasi, String fallbackStart, String fallbackEnd, boolean isFinished) {
        return buildRanapLocationsJson(kon, noRawat, fallbackIdLokasi, fallbackNmLokasi, fallbackStart, fallbackEnd, isFinished, "");
    }

    /**
     * Bangun array JSON "location": [...] dari seluruh riwayat kamar_inap dengan opsional extension (mis. ServiceClass).
     */
    public static String buildRanapLocationsJson(Connection kon, String noRawat, String fallbackIdLokasi,
            String fallbackNmLokasi, String fallbackStart, String fallbackEnd, boolean isFinished, String locationExtJson) {
        StringBuilder sb = new StringBuilder();
        Set<String> seen = new LinkedHashSet<>();
        String extPart = (locationExtJson != null && !locationExtJson.trim().isEmpty()) ? ("," + locationExtJson.trim()) : "";
        String sql = "select ml.id_lokasi_satusehat, b.nm_bangsal, ki.tgl_masuk, ki.jam_masuk, ki.tgl_keluar, ki.jam_keluar, ki.stts_pulang "
                + "from kamar_inap ki "
                + "inner join kamar k on k.kd_kamar=ki.kd_kamar "
                + "inner join bangsal b on b.kd_bangsal=k.kd_bangsal "
                + "inner join satu_sehat_mapping_lokasi_ranap ml on ml.kd_kamar=ki.kd_kamar "
                + "where ki.no_rawat=? order by ki.tgl_masuk asc, ki.jam_masuk asc";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idLok = nz(rs.getString("id_lokasi_satusehat"));
                    if (idLok.isEmpty()) continue;
                    String nmLok = esc(rs.getString("nm_bangsal"));
                    String st = toIso(rs.getString("tgl_masuk") + " " + rs.getString("jam_masuk"));
                    if (st.isEmpty()) st = fallbackStart;
                    String tk = nz(rs.getString("tgl_keluar"));
                    String jk = nz(rs.getString("jam_keluar"));
                    String en = (!tk.isEmpty() && !tk.startsWith("0000")) ? toIso(tk + " " + (jk.isEmpty() ? "00:00:00" : jk)) : (isFinished ? fallbackEnd : "");
                    String key = idLok + "|" + st;
                    if (!seen.add(key)) continue;
                    if (sb.length() > 0) sb.append(",");
                    sb.append("{\"location\":{\"reference\":\"Location/").append(idLok).append("\",\"display\":\"").append(nmLok).append("\"},")
                      .append("\"period\":{\"start\":\"").append(st).append("\"");
                    if (!en.isEmpty()) sb.append(",\"end\":\"").append(en).append("\"");
                    sb.append("}").append(extPart).append("}");
                }
            }
        } catch (Exception ignored) {}

        if (sb.length() == 0 && fallbackIdLokasi != null && !fallbackIdLokasi.trim().isEmpty()) {
            sb.append("{\"location\":{\"reference\":\"Location/").append(fallbackIdLokasi.trim())
              .append("\",\"display\":\"").append(esc(fallbackNmLokasi)).append("\"},")
              .append("\"period\":{\"start\":\"").append(fallbackStart).append("\"");
            if (isFinished && fallbackEnd != null && !fallbackEnd.isEmpty()) {
                sb.append(",\"end\":\"").append(fallbackEnd).append("\"");
            }
            sb.append("}").append(extPart).append("}");
        }
        return "[" + sb.toString() + "]";
    }

    /**
     * Cek apakah pasien Ranap sudah boleh berstatus finished (punya tgl_keluar & stts_pulang bukan '-' atau 'Pindah Kamar').
     */
    public static boolean isRanapBolehFinished(Connection kon, String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty() || "-".equals(noRawat.trim())) return true;
        try (PreparedStatement ps = kon.prepareStatement(
                "select tgl_keluar, stts_pulang from kamar_inap where no_rawat=? and stts_pulang not in ('-','Pindah Kamar') "
                + "order by tgl_keluar desc, jam_keluar desc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String tk = nz(rs.getString("tgl_keluar"));
                    return !tk.isEmpty() && !tk.startsWith("0000");
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Hitung fingerprint state Encounter Ranap saat ini (status target, riwayat kamar, DPJP, kepulangan, jumlah diagnosa).
     */
    public static String computeEncounterSyncState(Connection kon, String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty() || "-".equals(noRawat.trim())) return "";
        StringBuilder loks = new StringBuilder();
        String lastKeluar = "", lastPulang = "";
        int jmlKamar = 0;
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_kamar, tgl_masuk, jam_masuk, tgl_keluar, stts_pulang from kamar_inap where no_rawat=? order by tgl_masuk asc, jam_masuk asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    jmlKamar++;
                    if (loks.length() > 0) loks.append(",");
                    String st = nz(rs.getString("stts_pulang"));
                    String tk = nz(rs.getString("tgl_keluar"));
                    loks.append(nz(rs.getString("kd_kamar"))).append("@").append(nz(rs.getString("tgl_masuk"))).append(":").append(st);
                    if (!"-".equals(st) && !"Pindah Kamar".equalsIgnoreCase(st) && !tk.isEmpty() && !tk.startsWith("0000")) {
                        lastKeluar = tk;
                        lastPulang = st;
                    }
                }
            }
        } catch (Exception ignored) {}

        StringBuilder dpjps = new StringBuilder();
        try (PreparedStatement ps = kon.prepareStatement("select kd_dokter from dpjp_ranap where no_rawat=? order by kd_dokter asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (dpjps.length() > 0) dpjps.append(",");
                    dpjps.append(nz(rs.getString(1)));
                }
            }
        } catch (Exception ignored) {}

        int jmlDiag = 0;
        try (PreparedStatement ps = kon.prepareStatement("select count(1) from diagnosa_pasien where no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) jmlDiag = rs.getInt(1); }
        } catch (Exception ignored) {}

        String statusTarget = (jmlKamar == 0 && isMenungguKetersediaanRuang(kon, noRawat))
                ? "planned"
                : ((!lastKeluar.isEmpty() && jmlDiag > 0) ? "finished" : "in-progress");
        return statusTarget + "|" + loks.toString() + "|" + dpjps.toString() + "|" + lastKeluar + "|" + lastPulang + "|" + jmlDiag;
    }

    /**
     * Cek apakah Encounter Ranap perlu di-PUT ulang karena ada perubahan ruang, DPJP, status pulang, atau diagnosa.
     */
    public static boolean isEncounterSyncNeeded(Connection kon, String noRawat) {
        String current = computeEncounterSyncState(kon, noRawat);
        if (current.isEmpty()) return false;
        ensureTable(kon);
        String saved = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select id_resource from satu_sehat_ranap_resource where no_rawat=? and jenis_item='ENC_SYNC' and kunci_unik='STATE' limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) saved = nz(rs.getString(1)); }
        } catch (Exception ignored) {}
        return !current.equals(saved);
    }

    /**
     * Simpan fingerprint state Encounter Ranap setelah berhasil POST/PUT ke SATUSEHAT.
     */
    public static void markEncounterSynced(Connection kon, String noRawat) {
        String current = computeEncounterSyncState(kon, noRawat);
        if (!current.isEmpty()) {
            saveTracked(kon, noRawat, "ENC_SYNC", "STATE", "Encounter", current);
        }
    }

    /**
     * Sinkronkan status operationalStatus seluruh bed kamar_inap secara publik & idempoten (untuk Form Encounter & Bundel).
     */
    public static int syncLocationBedStatusRanap(Connection kon, ApiSatuSehat api, String link, String noRawat) {
        Map<String, String> tracked = loadTracked(kon, noRawat);
        return syncLocationBedStatusRanap(kon, api, link, noRawat, tracked);
    }

    /**
     * Bangun array JSON "participant": [...] gabungan dokter utama + seluruh DPJP di dpjp_ranap.
     */
    public static String buildRanapParticipantsJson(Connection kon, SatuSehatCekNIK cek, String noRawat,
            String primaryIdDokter, String primaryNmDokter) {
        StringBuilder sb = new StringBuilder();
        Set<String> seenIds = new LinkedHashSet<>();
        if (primaryIdDokter != null && !primaryIdDokter.trim().isEmpty()) {
            seenIds.add(primaryIdDokter.trim());
            sb.append(participantItemJson(primaryIdDokter.trim(), primaryNmDokter, "ATND", "attender"));
        }
        String sql = "select pg.no_ktp, pg.nama, ifnull(smd.id_dokter,'') id_dok "
                + "from dpjp_ranap dr "
                + "inner join pegawai pg on pg.nik=dr.kd_dokter "
                + "left join satu_sehat_mapping_dokter smd on smd.kd_dokter=dr.kd_dokter "
                + "where dr.no_rawat=?";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String ktp = nz(rs.getString("no_ktp"));
                    String idDok = nz(rs.getString("id_dok"));
                    if (idDok.isEmpty() && !ktp.isEmpty()) {
                        idDok = nz(cek.tampilIDParktisi(ktp));
                    }
                    if (idDok.isEmpty() || !seenIds.add(idDok)) continue;
                    if (sb.length() > 0) sb.append(",");
                    sb.append(participantItemJson(idDok, rs.getString("nama"), "PPRF", "primary performer"));
                }
            }
        } catch (Exception ignored) {}
        return "[" + sb.toString() + "]";
    }

    private static String participantItemJson(String idDokter, String nmDokter, String roleCode, String roleDisplay) {
        return "{\"type\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\","
                + "\"code\":\"" + roleCode + "\",\"display\":\"" + roleDisplay + "\"}]}],"
                + "\"individual\":{\"reference\":\"Practitioner/" + idDokter + "\",\"display\":\"" + esc(nmDokter) + "\"}}";
    }

    // =========================================================================
    // ORCHESTRATOR UTAMA RAWAT INAP (DIKEMAS KE TRANSACTION BUNDLE)
    // =========================================================================

    /**
     * Kemas & kirim seluruh resource Rawat Inap sesuai Playbook 02 menggunakan FHIR Transaction Bundle agar cepat.
     */
    public static int kirimSemuaRanap(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }

        String idEnc = "", nik = "", nama = "", status = "", tglReg = "", jamReg = "", kdDok = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select ifnull(se.id_encounter,'') id_enc, ifnull(p.no_ktp,'') no_ktp, p.nm_pasien, rp.status_lanjut, "
                + "rp.tgl_registrasi, rp.jam_reg, rp.kd_dokter, rp.umurdaftar, rp.sttsumur "
                + "from reg_periksa rp inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
                + "left join satu_sehat_encounter se on se.no_rawat=rp.no_rawat where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idEnc = nz(rs.getString("id_enc"));
                    nik = nz(rs.getString("no_ktp"));
                    nama = nz(rs.getString("nm_pasien"));
                    status = nz(rs.getString("status_lanjut"));
                    tglReg = nz(rs.getString("tgl_registrasi"));
                    jamReg = nz(rs.getString("jam_reg"));
                    kdDok = nz(rs.getString("kd_dokter"));
                }
            }
        } catch (Exception e) {
            return 0;
        }
        if (idEnc.isEmpty() || !"Ranap".equalsIgnoreCase(status)) return 0;

        String idP = nik.isEmpty() ? "" : nz(cek.tampilIDPasien(nik));
        if (idP.isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement("select ifnull(ihs_bayi,'') from satu_sehat_bayi_baru_lahir where no_rawat=?")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) idP = nz(rs.getString(1)); }
            } catch (Exception ignored) {}
        }
        if (idP.isEmpty()) return 0;

        String idDokUtama = resolvePractitionerId(kon, cek, kdDok);
        String defaultIso = toIso(tglReg + " " + jamReg);
        if (defaultIso.isEmpty()) defaultIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(new java.util.Date());

        Map<String, String> tracked = loadTracked(kon, noRawat);
        TransactionBundleBuilder bundle = new TransactionBundleBuilder();

        // 00 & 21. PATCH multi-bed status (bed pindah kamar -> Unoccupied, bed aktif/pulang -> O/U)
        int sent = syncLocationBedStatusRanap(kon, api, link, noRawat, tracked);

        // Kemas seluruh resource klinis ke TransactionBundleBuilder
        kumpulAnamnesisMedisRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulAlergiRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulRiwayatPengobatanRanap(kon, noRawat, idEnc, idP, nama, defaultIso, tracked, bundle);
        kumpulAntropometriBSARanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulHeadToToeRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulFungsionalRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulClinicalImpressionRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulCarePlanRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulPenunjangLengkapRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulTindakanDiagnostikDanLaporanRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulFarmasiLengkapRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulEdukasiRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulAlkesLengkapRanap(kon, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulPerencanaanPemulanganRanap(kon, cek, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulSPRIRanap(kon, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked, bundle);
        kumpulKondisiPulangRanap(kon, noRawat, idEnc, idP, nama, defaultIso, tracked, bundle);

        // Eksekusi dalam 1-2 Transaction Bundle (super cepat) + fallback otomatis jika ada error entri
        sent += executeTransactionBundles(kon, api, link, noRawat, bundle, tracked, log);

        // Variasi Kasus E: Asesmen Harian Ranap (POST Condition awal + PUT Condition/:id untuk perkembangan harian)
        sent += syncKondisiHarianRanap(kon, api, cek, link, noRawat, idEnc, idP, nama, idDokUtama, defaultIso, tracked);

        // 12 & 13. PATCH ClinicalImpression Rasional Klinis menautkan Condition diagnosis
        sent += patchClinicalImpressionFindings(kon, api, link, noRawat, tracked);

        return sent;
    }

    private static String resolvePractitionerId(Connection kon, SatuSehatCekNIK cek, String nik) {
        String id = "";
        if (nik == null || nik.trim().isEmpty()) return "";
        try (PreparedStatement ps = kon.prepareStatement("select ifnull(no_ktp,'') ktp from pegawai where nik=? limit 1")) {
            ps.setString(1, nik.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String ktp = nz(rs.getString("ktp"));
                    if (!ktp.isEmpty()) id = nz(cek.tampilIDParktisi(ktp));
                }
            }
        } catch (Exception ignored) {}
        if (id.isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement("select ifnull(id_dokter,'') from satu_sehat_mapping_dokter where kd_dokter=? limit 1")) {
                ps.setString(1, nik.trim());
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) id = nz(rs.getString(1)); }
            } catch (Exception ignored) {}
        }
        return id;
    }

    // 00 & 21. Sinkronisasi status seluruh bed di kamar_inap (termasuk bed lama saat pindah kamar)
    private static int syncLocationBedStatusRanap(Connection kon, ApiSatuSehat api, String link, String noRawat, Map<String, String> tracked) {
        int patched = 0;
        String sql = "select ml.id_lokasi_satusehat, ki.tgl_masuk, ki.jam_masuk, ki.stts_pulang "
                + "from kamar_inap ki "
                + "inner join satu_sehat_mapping_lokasi_ranap ml on ml.kd_kamar=ki.kd_kamar "
                + "where ki.no_rawat=? order by ki.tgl_masuk asc, ki.jam_masuk asc";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idLok = nz(rs.getString("id_lokasi_satusehat"));
                    if (idLok.isEmpty()) continue;
                    String stts = nz(rs.getString("stts_pulang"));
                    boolean occupied = "-".equals(stts) || stts.isEmpty();
                    String targetFlag = occupied ? "O" : "U";
                    String key = idLok + "|" + nz(rs.getString("tgl_masuk")) + "|" + targetFlag;
                    if (tracked.containsKey("LOC_PATCH::" + key)) continue;
                    if (patchLocationOperationalStatus(api, link, idLok, occupied)) {
                        saveTracked(kon, noRawat, "LOC_PATCH", key, "Location", idLok + ":" + targetFlag);
                        tracked.put("LOC_PATCH::" + key, idLok);
                        patched++;
                    }
                }
            }
        } catch (Exception ignored) {}
        return patched;
    }

    private static final String[] MEDIS_RANAP_ANAM_TABLES = {
        "penilaian_medis_ranap",
        "penilaian_medis_ranap_kandungan",
        "penilaian_medis_ranap_anak",
        "penilaian_medis_ranap_icu",
        "penilaian_medis_ranap_jantung",
        "penilaian_medis_ranap_psikiatrik"
    };

    private static String buildAnamConditionJson(String clinicalCode, String clinicalDisp, String catCode, String catDisp,
            String textVal, String idP, String nama, String idEnc, String eff, String idDok) {
        return "{\"resourceType\":\"Condition\","
                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"" + clinicalCode + "\",\"display\":\"" + clinicalDisp + "\"}]},"
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + esc(textVal) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"recordedDate\":\"" + eff + "\","
                + (idDok.isEmpty() ? "" : "\"recorder\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                + "\"note\":[{\"text\":\"" + esc(textVal) + "\"}]}";
    }

    // 03. Anamnesis Awal Medis Ranap (Keluhan Utama, RPS, RPD, RPK sesuai form yang diisi pasien)
    private static void kumpulAnamnesisMedisRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        boolean keluhanSudahAda = tracked.containsKey("ANAM_KU::UTAMA") || bundle.has("ANAM_KU", "UTAMA");
        if (!keluhanSudahAda) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select id_condition from satu_sehat_condition_keluhan where no_rawat=? and ifnull(id_condition,'')<>'' limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) keluhanSudahAda = true; }
            } catch (Exception ignored) {}
        }

        boolean rpkSudahAda = tracked.containsKey("ANAM_RPK::UTAMA") || bundle.has("ANAM_RPK", "UTAMA");
        if (!rpkSudahAda) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select id_familymemberhistory from satu_sehat_familymemberhistory where no_rawat=? and ifnull(id_familymemberhistory,'')<>'' limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) rpkSudahAda = true; }
            } catch (Exception ignored) {}
        }

        for (String tbl : MEDIS_RANAP_ANAM_TABLES) {
            String sql = "select kd_dokter, tanggal, keluhan_utama, rps, rpd, rpk from " + tbl + " where no_rawat=? limit 1";
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                        if (idDok.isEmpty()) idDok = idDokDef;
                        String eff = toIso(rs.getString("tanggal"));
                        if (eff.isEmpty()) eff = defaultIso;

                        String ku = nz(rs.getString("keluhan_utama"));
                        if (!keluhanSudahAda && isMeaningful(ku)) {
                            bundle.add("ANAM_KU", "UTAMA", "Condition",
                                    buildAnamConditionJson("active", "Active", "chief-complaint", "Chief Complaint", ku, idP, nama, idEnc, eff, idDok));
                            keluhanSudahAda = true;
                        }
                        // Keluhan Penyerta (bila keluhan di pemeriksaan_ranap berbeda dari keluhan_utama)
                        if (!tracked.containsKey("ANAM_KP::UTAMA") && !bundle.has("ANAM_KP", "UTAMA")) {
                            try (PreparedStatement pkp = kon.prepareStatement(
                                    "select tgl_perawatan, jam_rawat, keluhan, nip from pemeriksaan_ranap where no_rawat=? and keluhan<>'' order by tgl_perawatan asc, jam_rawat asc limit 1")) {
                                pkp.setString(1, noRawat);
                                try (ResultSet rkp = pkp.executeQuery()) {
                                    if (rkp.next()) {
                                        String kp = nz(rkp.getString("keluhan"));
                                        if (isMeaningful(kp) && !kp.equalsIgnoreCase(ku)) {
                                            String effKp = toIso(rkp.getString("tgl_perawatan") + " " + rkp.getString("jam_rawat"));
                                            if (effKp.isEmpty()) effKp = eff;
                                            String idPerfKp = resolvePractitionerId(kon, cek, rkp.getString("nip"));
                                            if (idPerfKp.isEmpty()) idPerfKp = idDok;
                                            String kpJson = "{\"resourceType\":\"Condition\","
                                                    + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                                                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],"
                                                    + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + esc(kp) + "\"},"
                                                    + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                                    + "\"recordedDate\":\"" + effKp + "\""
                                                    + (idPerfKp.isEmpty() ? "" : ",\"recorder\":{\"reference\":\"Practitioner/" + idPerfKp + "\"}")
                                                    + ",\"note\":[{\"text\":\"" + esc(kp) + "\"}]}";
                                            bundle.add("ANAM_KP", "UTAMA", "Condition", kpJson);
                                        }
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                        String rps = nz(rs.getString("rps"));
                        if (!tracked.containsKey("ANAM_RPS::UTAMA") && !bundle.has("ANAM_RPS", "UTAMA") && isMeaningful(rps)) {
                            bundle.add("ANAM_RPS", "UTAMA", "Condition",
                                    buildAnamConditionJson("active", "Active", "previous-condition", "Previous Condition", rps, idP, nama, idEnc, eff, idDok));
                        }
                        String rpd = nz(rs.getString("rpd"));
                        if (!tracked.containsKey("ANAM_RPD::UTAMA") && !bundle.has("ANAM_RPD", "UTAMA") && isMeaningful(rpd)) {
                            bundle.add("ANAM_RPD", "UTAMA", "Condition",
                                    buildAnamConditionJson("inactive", "Inactive", "previous-condition", "Previous Condition", rpd, idP, nama, idEnc, eff, idDok));
                        }
                        String rpk = nz(rs.getString("rpk"));
                        if (!rpkSudahAda && isMeaningful(rpk)) {
                            String fmhJson = "{\"resourceType\":\"FamilyMemberHistory\",\"status\":\"completed\","
                                    + "\"relationship\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-RoleCode\",\"code\":\"FAMMEMB\",\"display\":\"family member\"}]},"
                                    + "\"deceasedBoolean\":false,"
                                    + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                    + "\"date\":\"" + eff + "\","
                                    + "\"condition\":[{\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"416471007\",\"display\":\"Family history of clinical finding\"}],\"text\":\"" + esc(rpk) + "\"},\"contributedToDeath\":false,\"onsetString\":\"" + esc(rpk) + "\"}]}";
                            bundle.add("ANAM_RPK", "UTAMA", "FamilyMemberHistory", fmhJson);
                            rpkSudahAda = true;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // Neonatus: faktor risiko neonatal & riwayat obstetri ibu bila diisi
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_dokter, tanggal, faktor_risiko_neonatal, keterangan_faktor_risiko_neonatal, riwayat_obstetri_ibu, keterangan_riwayat_obstetri_ibu "
                + "from penilaian_medis_ranap_neonatus where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;

                    String fr = nz(rs.getString("faktor_risiko_neonatal"));
                    String kfr = nz(rs.getString("keterangan_faktor_risiko_neonatal"));
                    String frText = isMeaningful(kfr) ? (isMeaningful(fr) ? fr + " (" + kfr + ")" : kfr) : fr;
                    if (!tracked.containsKey("ANAM_NEO_RISIKO::UTAMA") && !bundle.has("ANAM_NEO_RISIKO", "UTAMA") && isMeaningful(frText)) {
                        bundle.add("ANAM_NEO_RISIKO", "UTAMA", "Condition",
                                buildAnamConditionJson("active", "Active", "chief-complaint", "Chief Complaint", frText, idP, nama, idEnc, eff, idDok));
                    }

                    String ro = nz(rs.getString("riwayat_obstetri_ibu"));
                    String kro = nz(rs.getString("keterangan_riwayat_obstetri_ibu"));
                    String roText = isMeaningful(kro) ? (isMeaningful(ro) ? ro + " (" + kro + ")" : kro) : ro;
                    if (!tracked.containsKey("ANAM_NEO_OBST::UTAMA") && !bundle.has("ANAM_NEO_OBST", "UTAMA") && isMeaningful(roText)) {
                        bundle.add("ANAM_NEO_OBST", "UTAMA", "Condition",
                                buildAnamConditionJson("inactive", "Inactive", "previous-condition", "Previous Condition", roText, idP, nama, idEnc, eff, idDok));
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    // 03. Alergi Ranap (alergi_pasien + fallback kolom alergi di Awal Medis Ranap)
    private static void kumpulAlergiRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        boolean adaAlergi = false;
        String sql = "select ap.allergy_code, ifnull(ra.display, ap.note) disp, ap.note, ap.tgl_perawatan, "
                + "ifnull(ap.nippetugas,'') nip, ifnull(ap.category,'medication') cat, ifnull(ssa.id_allergy,'') id_old "
                + "from alergi_pasien ap "
                + "left join satu_sehat_ref_allergy ra on ra.kode=ap.allergy_code "
                + "left join satu_sehat_allergy ssa on ssa.no_rawat=ap.no_rawat and ssa.allergy_code=ap.allergy_code "
                + "where ap.no_rawat=?";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    adaAlergi = true;
                    String code = nz(rs.getString("allergy_code"));
                    if (code.isEmpty() || !nz(rs.getString("id_old")).isEmpty()) continue;
                    if (tracked.containsKey("ALERGI::" + code)) continue;
                    String cat = nz(rs.getString("cat"));
                    if (cat.isEmpty()) cat = "medication";
                    String tgl = toIso(rs.getString("tgl_perawatan"));
                    if (tgl.isEmpty()) tgl = defaultIso;
                    String idRec = resolvePractitionerId(kon, cek, rs.getString("nip"));
                    String json = "{\"resourceType\":\"AllergyIntolerance\","
                            + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                            + "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-verification\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]},"
                            + "\"category\":[\"" + esc(cat) + "\"],"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + esc(code) + "\",\"display\":\"" + esc(rs.getString("disp")) + "\"}],\"text\":\"" + esc(rs.getString("note")) + "\"},"
                            + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"recordedDate\":\"" + tgl + "\""
                            + (idRec.isEmpty() ? "" : ",\"recorder\":{\"reference\":\"Practitioner/" + idRec + "\"}")
                            + "}";
                    bundle.add("ALERGI", code, "AllergyIntolerance", json);
                }
            }
        } catch (Exception ignored) {}

        if (!adaAlergi && !tracked.containsKey("ALERGI::AWAL_MEDIS") && !bundle.has("ALERGI", "AWAL_MEDIS")) {
            for (String tbl : MEDIS_RANAP_ANAM_TABLES) {
                try (PreparedStatement ps = kon.prepareStatement(
                        "select kd_dokter, tanggal, alergi from " + tbl + " where no_rawat=? limit 1")) {
                    ps.setString(1, noRawat);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String al = nz(rs.getString("alergi"));
                            if (!isMeaningful(al)) continue;
                            String eff = toIso(rs.getString("tanggal"));
                            if (eff.isEmpty()) eff = defaultIso;
                            String idRec = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                            if (idRec.isEmpty()) idRec = idDokDef;
                            String json = "{\"resourceType\":\"AllergyIntolerance\","
                                    + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                                    + "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-verification\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]},"
                                    + "\"category\":[\"medication\"],"
                                    + "\"code\":{\"text\":\"" + esc(al) + "\"},"
                                    + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                    + "\"recordedDate\":\"" + eff + "\""
                                    + (idRec.isEmpty() ? "" : ",\"recorder\":{\"reference\":\"Practitioner/" + idRec + "\"}")
                                    + "}";
                            bundle.add("ALERGI", "AWAL_MEDIS", "AllergyIntolerance", json);
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    // 03. Riwayat Pengobatan Ranap (MedicationStatement dari semua form Awal Medis Ranap)
    private static void kumpulRiwayatPengobatanRanap(Connection kon, String noRawat, String idEnc,
            String idP, String nama, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        if (tracked.containsKey("MED_STATEMENT::RPO")) return;
        String rpo = "";
        for (String tbl : MEDIS_RANAP_ANAM_TABLES) {
            try (PreparedStatement ps = kon.prepareStatement("select rpo from " + tbl + " where no_rawat=? and rpo<>'' limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) rpo = nz(rs.getString(1)); }
            } catch (Exception ignored) {}
            if (isMeaningful(rpo)) break;
            rpo = "";
        }
        if (!isMeaningful(rpo)) return;
        String json = "{\"resourceType\":\"MedicationStatement\",\"status\":\"completed\","
                + "\"medicationCodeableConcept\":{\"text\":\"" + esc(rpo) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"effectiveDateTime\":\"" + defaultIso + "\"}";
        bundle.add("MED_STATEMENT", "RPO", "MedicationStatement", json);
    }

    // 04. Antropometri BSA + BB/TB/Kesadaran dari Awal Medis Ranap yang belum tercakup di BundelKelengkapan
    private static void kumpulAntropometriBSARanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc, String idP,
            String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        boolean isAnak = false;
        try (PreparedStatement ps = kon.prepareStatement("select umurdaftar, sttsumur from reg_periksa where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String sttsUmur = nz(rs.getString("sttsumur"));
                    int umur = rs.getInt("umurdaftar");
                    isAnak = !"Th".equalsIgnoreCase(sttsUmur) || umur < 18;
                }
            }
        } catch (Exception ignored) {}

        double bbKg = 0, tbCm = 0;
        String effBsa = defaultIso, idDokBsa = idDokDef;

        try (PreparedStatement ps = kon.prepareStatement(
                "select pr.tgl_perawatan, pr.jam_rawat, pr.berat, pr.tinggi "
                + "from pemeriksaan_ranap pr where pr.no_rawat=? and pr.berat<>'' and pr.tinggi<>'' order by pr.tgl_perawatan asc, pr.jam_rawat asc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    bbKg = Double.parseDouble(nz(rs.getString("berat")).replace(",", "."));
                    tbCm = Double.parseDouble(nz(rs.getString("tinggi")).replace(",", "."));
                    String eff = toIso(rs.getString("tgl_perawatan") + " " + rs.getString("jam_rawat"));
                    if (!eff.isEmpty()) effBsa = eff;
                }
            }
        } catch (Exception ignored) {}

        // Fallback & pelengkap dari tabel Awal Medis Ranap (anak, icu, jantung, psikiatrik, neonatus, dewasa, kandungan)
        String[] anthroTables = {
            "penilaian_medis_ranap", "penilaian_medis_ranap_kandungan", "penilaian_medis_ranap_anak",
            "penilaian_medis_ranap_icu", "penilaian_medis_ranap_jantung", "penilaian_medis_ranap_psikiatrik",
            "penilaian_medis_ranap_neonatus"
        };
        for (String tbl : anthroTables) {
            boolean isNeo = "penilaian_medis_ranap_neonatus".equals(tbl);
            boolean hasKesadaran = !"penilaian_medis_ranap_jantung".equals(tbl) && !isNeo;
            boolean inBundelKelengkapan = "penilaian_medis_ranap".equals(tbl) || "penilaian_medis_ranap_kandungan".equals(tbl);
            String sql = "select kd_dokter, tanggal, bb, " + (isNeo ? "pb" : "tb") + " as tb"
                    + (hasKesadaran ? ", kesadaran" : "") + " from " + tbl + " where no_rawat=? limit 1";
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                        if (idDok.isEmpty()) idDok = idDokDef;
                        String eff = toIso(rs.getString("tanggal"));
                        if (eff.isEmpty()) eff = defaultIso;

                        double bbVal = 0, tbVal = 0;
                        try { bbVal = Double.parseDouble(nz(rs.getString("bb")).replace(",", ".")); } catch (Exception ignored) {}
                        try { tbVal = Double.parseDouble(nz(rs.getString("tb")).replace(",", ".")); } catch (Exception ignored) {}
                        if (isNeo && bbVal > 50) bbVal = bbVal / 1000.0; // gram -> kg

                        if ((bbKg <= 0 || tbCm <= 0) && bbVal > 0 && tbVal > 0) {
                            bbKg = bbVal;
                            tbCm = tbVal;
                            effBsa = eff;
                            idDokBsa = idDok;
                        }

                        if (!inBundelKelengkapan) {
                            if (bbVal > 0 && !tracked.containsKey("ANTRO::BB_" + tbl) && !bundle.has("ANTRO", "BB_" + tbl)) {
                                String json = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                        + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"vital-signs\",\"display\":\"Vital Signs\"}]}],"
                                        + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"29463-7\",\"display\":\"Body weight\"}]},"
                                        + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                        + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                        + "\"effectiveDateTime\":\"" + eff + "\","
                                        + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                                        + "\"valueQuantity\":{\"value\":" + String.format(Locale.US, "%.2f", bbVal) + ",\"unit\":\"kg\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"kg\"}}";
                                bundle.add("ANTRO", "BB_" + tbl, "Observation", json);
                            }
                            if (tbVal > 0 && !tracked.containsKey("ANTRO::TB_" + tbl) && !bundle.has("ANTRO", "TB_" + tbl)) {
                                String json = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                        + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"vital-signs\",\"display\":\"Vital Signs\"}]}],"
                                        + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8302-2\",\"display\":\"Body height\"}]},"
                                        + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                        + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                        + "\"effectiveDateTime\":\"" + eff + "\","
                                        + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                                        + "\"valueQuantity\":{\"value\":" + String.format(Locale.US, "%.1f", tbVal) + ",\"unit\":\"cm\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"cm\"}}";
                                bundle.add("ANTRO", "TB_" + tbl, "Observation", json);
                            }
                            if (hasKesadaran) {
                                String kes = nz(rs.getString("kesadaran"));
                                if (isMeaningful(kes) && !tracked.containsKey("FISIK::KESADARAN_" + tbl) && !bundle.has("FISIK", "KESADARAN_" + tbl)) {
                                    bundle.add("FISIK", "KESADARAN_" + tbl, "Observation",
                                            buildExamObsJson("67775-7", "Level of responsiveness", idP, nama, idEnc, eff, idDok, kes));
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        if (isAnak && bbKg > 0 && tbCm > 0 && !tracked.containsKey("ANTRO::BSA") && !bundle.has("ANTRO", "BSA")) {
            double bsa = Math.sqrt((tbCm * bbKg) / 3600.0);
            String json = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"vital-signs\",\"display\":\"Vital Signs\"}]}],"
                    + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8277-6\",\"display\":\"Body surface area\"}]},"
                    + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                    + "\"effectiveDateTime\":\"" + effBsa + "\","
                    + (idDokBsa.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDokBsa + "\"}],")
                    + "\"valueQuantity\":{\"value\":" + String.format(Locale.US, "%.2f", bsa) + ",\"unit\":\"m2\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"m2\"}}";
            bundle.add("ANTRO", "BSA", "Observation", json);
        }
    }

    // 04. Pemeriksaan Fisik Head-to-Toe (menyesuaikan semua form Awal Medis Ranap & kolom yang diisi pasien)
    private static void kumpulHeadToToeRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        String[][] organs11 = {
            {"kepala", "KEPALA", "10199-8", "Physical findings of Head Narrative"},
            {"mata", "MATA", "10197-2", "Physical findings of Eye Narrative"},
            {"gigi", "GIGI", "85910-8", "Physical findings of Teeth and gum Narrative"},
            {"tht", "THT", "10195-6", "Physical findings of Ear Narrative"},
            {"thoraks", "THORAKS", "11391-0", "Physical findings of Chest Narrative"},
            {"jantung", "JANTUNG", "10200-4", "Physical findings of Heart Narrative"},
            {"paru", "PARU", "10206-1", "Physical findings of Lung Narrative"},
            {"abdomen", "ABDOMEN", "10191-5", "Physical findings of Abdomen Narrative"},
            {"genital", "GENITAL", "11400-9", "Physical findings of Genitalia Narrative"},
            {"ekstremitas", "EKSTREMITAS", "10196-4", "Physical findings of Extremities Narrative"},
            {"kulit", "KULIT", "10203-8", "Physical findings of Skin Narrative"}
        };
        String[] tables11 = {
            "penilaian_medis_ranap", "penilaian_medis_ranap_kandungan", "penilaian_medis_ranap_anak", "penilaian_medis_ranap_icu"
        };
        for (String tbl : tables11) {
            String sql = "select kd_dokter, tanggal, kepala, mata, gigi, tht, thoraks, jantung, paru, abdomen, genital, ekstremitas, kulit, ket_fisik "
                    + "from " + tbl + " where no_rawat=? limit 1";
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String kdDok = nz(rs.getString("kd_dokter"));
                        String idDok = kdDok.isEmpty() ? idDokDef : resolvePractitionerId(kon, cek, kdDok);
                        String eff = toIso(rs.getString("tanggal"));
                        if (eff.isEmpty()) eff = defaultIso;
                        for (String[] org : organs11) {
                            String val = nz(rs.getString(org[0]));
                            if (!isMeaningful(val)) continue;
                            if (tracked.containsKey("HTT::" + org[1]) || bundle.has("HTT", org[1])) continue;
                            bundle.add("HTT", org[1], "Observation", buildExamObsJson(org[2], org[3], idP, nama, idEnc, eff, idDok, val));
                        }
                        String ketFisik = nz(rs.getString("ket_fisik"));
                        if (isMeaningful(ketFisik) && !tracked.containsKey("HTT::KET_FISIK") && !bundle.has("HTT", "KET_FISIK")) {
                            bundle.add("HTT", "KET_FISIK", "Observation",
                                    buildExamObsJson("29545-1", "Physical findings Narrative", idP, nama, idEnc, eff, idDok, ketFisik));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // Psikiatrik
        String[][] organsPsik = {
            {"kepala", "KEPALA", "10199-8", "Physical findings of Head Narrative"},
            {"gigi", "GIGI", "85910-8", "Physical findings of Teeth and gum Narrative"},
            {"tht", "THT", "10195-6", "Physical findings of Ear Narrative"},
            {"thoraks", "THORAKS", "11391-0", "Physical findings of Chest Narrative"},
            {"abdomen", "ABDOMEN", "10191-5", "Physical findings of Abdomen Narrative"},
            {"genital", "GENITAL", "11400-9", "Physical findings of Genitalia Narrative"},
            {"ekstremitas", "EKSTREMITAS", "10196-4", "Physical findings of Extremities Narrative"},
            {"kulit", "KULIT", "10203-8", "Physical findings of Skin Narrative"}
        };
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_dokter, tanggal, kepala, gigi, tht, thoraks, abdomen, genital, ekstremitas, kulit, ket_fisik "
                + "from penilaian_medis_ranap_psikiatrik where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    for (String[] org : organsPsik) {
                        String val = nz(rs.getString(org[0]));
                        if (!isMeaningful(val) || tracked.containsKey("HTT::" + org[1]) || bundle.has("HTT", org[1])) continue;
                        bundle.add("HTT", org[1], "Observation", buildExamObsJson(org[2], org[3], idP, nama, idEnc, eff, idDok, val));
                    }
                    String ketFisik = nz(rs.getString("ket_fisik"));
                    if (isMeaningful(ketFisik) && !tracked.containsKey("HTT::KET_FISIK") && !bundle.has("HTT", "KET_FISIK")) {
                        bundle.add("HTT", "KET_FISIK", "Observation",
                                buildExamObsJson("29545-1", "Physical findings Narrative", idP, nama, idEnc, eff, idDok, ketFisik));
                    }
                }
            }
        } catch (Exception ignored) {}

        // Jantung
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_dokter, tanggal, jantung, keterangan_jantung, paru, keterangan_paru, ekstrimitas, keterangan_ekstrimitas "
                + "from penilaian_medis_ranap_jantung where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String[][] jtgOrgans = {
                        {"jantung", "keterangan_jantung", "JANTUNG", "10200-4", "Physical findings of Heart Narrative"},
                        {"paru", "keterangan_paru", "PARU", "10206-1", "Physical findings of Lung Narrative"},
                        {"ekstrimitas", "keterangan_ekstrimitas", "EKSTREMITAS", "10196-4", "Physical findings of Extremities Narrative"}
                    };
                    for (String[] jo : jtgOrgans) {
                        String v = nz(rs.getString(jo[0]));
                        String k = nz(rs.getString(jo[1]));
                        String combined = isMeaningful(k) ? (isMeaningful(v) ? v + " (" + k + ")" : k) : v;
                        if (!isMeaningful(combined) || tracked.containsKey("HTT::" + jo[2]) || bundle.has("HTT", jo[2])) continue;
                        bundle.add("HTT", jo[2], "Observation", buildExamObsJson(jo[3], jo[4], idP, nama, idEnc, eff, idDok, combined));
                    }
                }
            }
        } catch (Exception ignored) {}

        // Neonatus (memiliki kolom organ Head-to-Toe paling rinci sesuai Playbook 02 Bab 4)
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_dokter, tanggal, "
                + "kepala, keterangan_kepala, mata, keterangan_mata, telinga, keterangan_telinga, "
                + "hidung, keterangan_hidung, mulut, keterangan_mulut, leher, keterangan_leher, "
                + "tenggorokan, keterangan_tenggorokan, thorax, keterangan_thorax, paru, keterangan_paru, "
                + "abdomen, keterangan_abdomen, genitalia, keterangan_genitalia, anus, keterangan_anus, "
                + "ekstrimitas, keterangan_ekstrimitas, kulit, keterangan_kulit, muskulos, keterangan_muskulos "
                + "from penilaian_medis_ranap_neonatus where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String[][] neoOrgans = {
                        {"kepala", "keterangan_kepala", "KEPALA", "10199-8", "Physical findings of Head Narrative"},
                        {"mata", "keterangan_mata", "MATA", "10197-2", "Physical findings of Eye Narrative"},
                        {"telinga", "keterangan_telinga", "TELINGA", "10195-6", "Physical findings of Ear Narrative"},
                        {"hidung", "keterangan_hidung", "HIDUNG", "10203-8", "Physical findings of Nose Narrative"},
                        {"mulut", "keterangan_mulut", "MULUT", "10201-2", "Physical findings of Mouth and Throat and Teeth Narrative"},
                        {"leher", "keterangan_leher", "LEHER", "11411-6", "Physical findings of Neck Narrative"},
                        {"tenggorokan", "keterangan_tenggorokan", "TENGGOROKAN", "56867-5", "Physical findings of Throat Narrative"},
                        {"thorax", "keterangan_thorax", "THORAKS", "11391-0", "Physical findings of Chest Narrative"},
                        {"paru", "keterangan_paru", "PARU", "10206-1", "Physical findings of Lung Narrative"},
                        {"abdomen", "keterangan_abdomen", "ABDOMEN", "10191-5", "Physical findings of Abdomen Narrative"},
                        {"genitalia", "keterangan_genitalia", "GENITAL", "11400-9", "Physical findings of Genitalia Narrative"},
                        {"anus", "keterangan_anus", "ANUS", "11388-6", "Physical findings of Buttocks Narrative"},
                        {"ekstrimitas", "keterangan_ekstrimitas", "EKSTREMITAS", "10196-4", "Physical findings of Extremities Narrative"},
                        {"kulit", "keterangan_kulit", "KULIT", "10203-8", "Physical findings of Skin Narrative"},
                        {"muskulos", "keterangan_muskulos", "MUSKULOS", "11410-8", "Physical findings of Musculoskeletal system"}
                    };
                    for (String[] no : neoOrgans) {
                        String v = nz(rs.getString(no[0]));
                        String k = nz(rs.getString(no[1]));
                        String combined = isMeaningful(k) ? (isMeaningful(v) ? v + " (" + k + ")" : k) : v;
                        if (!isMeaningful(combined) || tracked.containsKey("HTT::" + no[2]) || bundle.has("HTT", no[2])) continue;
                        bundle.add("HTT", no[2], "Observation", buildExamObsJson(no[3], no[4], idP, nama, idEnc, eff, idDok, combined));
                    }
                }
            }
        } catch (Exception ignored) {}

        // Tambahan organ rinci (Leher, Mulut, Lidah, Tenggorokan) dari penilaian_awal_keperawatan_ranap
        String[][] kepOrgans = {
            {"pemeriksaan_susunan_leher", "LEHER", "11411-6", "Physical findings of Neck Narrative"},
            {"pemeriksaan_gastrointestinal_mulut", "MULUT", "10201-2", "Physical findings of Mouth and Throat and Teeth Narrative"},
            {"pemeriksaan_gastrointestinal_lidah", "LIDAH", "32483-0", "Physical findings of Tongue"},
            {"pemeriksaan_gastrointestinal_tenggorokan", "TENGGOROKAN", "56867-5", "Physical findings of Throat Narrative"}
        };
        try (PreparedStatement ps = kon.prepareStatement(
                "select tanggal, nip1, pemeriksaan_susunan_leher, pemeriksaan_gastrointestinal_mulut, pemeriksaan_gastrointestinal_lidah, pemeriksaan_gastrointestinal_tenggorokan "
                + "from penilaian_awal_keperawatan_ranap where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idPerf = resolvePractitionerId(kon, cek, rs.getString("nip1"));
                    if (idPerf.isEmpty()) idPerf = idDokDef;
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    for (String[] ko : kepOrgans) {
                        String val = nz(rs.getString(ko[0]));
                        if (!isMeaningful(val) || tracked.containsKey("HTT::" + ko[1]) || bundle.has("HTT", ko[1])) continue;
                        bundle.add("HTT", ko[1], "Observation", buildExamObsJson(ko[2], ko[3], idP, nama, idEnc, eff, idPerf, val));
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static String buildExamObsJson(String code, String disp, String idP, String nama, String idEnc,
            String eff, String idDok, String val) {
        return "{\"resourceType\":\"Observation\",\"status\":\"final\","
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"Exam\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + code + "\",\"display\":\"" + disp + "\"}]},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"effectiveDateTime\":\"" + eff + "\","
                + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                + "\"valueString\":\"" + esc(val) + "\"}";
    }

    // 05. Pemeriksaan Fungsional (Status Psikologis & Skor ADL)
    private static void kumpulFungsionalRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        String psiko = "", adl = "", tgl = defaultIso, nip = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select tanggal, nip1, concat_ws(', ', riwayat_psiko_kondisi_psiko, riwayat_psiko_perilaku, riwayat_psiko_gangguan_jiwa) val, "
                + "ifnull(pengkajian_fungsi_kemampuan_sehari,'') adl from penilaian_awal_keperawatan_ranap where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    psiko = nz(rs.getString("val"));
                    adl = nz(rs.getString("adl"));
                    String t = toIso(rs.getString("tanggal"));
                    if (!t.isEmpty()) tgl = t;
                    nip = nz(rs.getString("nip1"));
                }
            }
        } catch (Exception ignored) {}

        if (psiko.isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select tanggal, nip1, concat_ws(', ', masalah_keperawatan, psikologis) val from penilaian_awal_keperawatan_kebidanan_ranap where no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        psiko = nz(rs.getString("val"));
                        String t = toIso(rs.getString("tanggal"));
                        if (!t.isEmpty()) tgl = t;
                        nip = nz(rs.getString("nip1"));
                    }
                }
            } catch (Exception ignored) {}
        }

        String idPerf = nip.isEmpty() ? idDokDef : resolvePractitionerId(kon, cek, nip);
        if (!psiko.isEmpty() && !tracked.containsKey("FUNG::PSIKOLOGIS")) {
            bundle.add("FUNG", "PSIKOLOGIS", "Observation",
                    buildExamObsJson("8693-4", "Mental status Narrative", idP, nama, idEnc, tgl, idPerf, psiko));
        }
        if (!adl.isEmpty() && !tracked.containsKey("FUNG::ADL")) {
            bundle.add("FUNG", "ADL", "Observation",
                    buildExamObsJson("96761-2", "Total score Barthel Index", idP, nama, idEnc, tgl, idPerf, adl));
        }
    }

    // 06, 11, 18. ClinicalImpression (Perjalanan Penyakit, Rasional Klinis, Prognosis)
    private static void kumpulClinicalImpressionRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        try (PreparedStatement ps = kon.prepareStatement(
                "select kd_dokter, jalannya_penyakit, keadaan, kondisi_pulang from resume_pasien_ranap where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String perjalanan = nz(rs.getString("jalannya_penyakit"));
                    if (!perjalanan.isEmpty() && !tracked.containsKey("CI::PERJALANAN")) {
                        bundle.add("CI", "PERJALANAN", "ClinicalImpression",
                                buildClinicalImpressionJson(idP, nama, idEnc, idDok, defaultIso, "Riwayat Perjalanan Penyakit Rawat Inap", perjalanan, ""));
                    }
                    String kondisi = nz(rs.getString("keadaan"));
                    if (kondisi.isEmpty()) kondisi = nz(rs.getString("kondisi_pulang"));
                    if (!kondisi.isEmpty() && !tracked.containsKey("CI::PROGNOSIS")) {
                        bundle.add("CI", "PROGNOSIS", "ClinicalImpression",
                                buildClinicalImpressionJson(idP, nama, idEnc, idDok, defaultIso, "Prognosis Pasien Rawat Inap", "Keadaan/Prognosis: " + kondisi, kondisi));
                    }
                }
            }
        } catch (Exception ignored) {}

        try (PreparedStatement ps = kon.prepareStatement(
                "select pr.tgl_perawatan, pr.jam_rawat, pr.penilaian, pr.nip "
                + "from pemeriksaan_ranap pr "
                + "left join satu_sehat_clinicalimpression sci on sci.no_rawat=pr.no_rawat and sci.tgl_perawatan=pr.tgl_perawatan and sci.jam_rawat=pr.jam_rawat and sci.status='Ranap' "
                + "where pr.no_rawat=? and pr.penilaian<>'' and ifnull(sci.id_clinicalimpression,'')='' "
                + "order by pr.tgl_perawatan asc, pr.jam_rawat asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = nz(rs.getString("tgl_perawatan")) + " " + nz(rs.getString("jam_rawat"));
                    if (tracked.containsKey("CI_SOAP::" + key)) continue;
                    String idPerf = resolvePractitionerId(kon, cek, rs.getString("nip"));
                    if (idPerf.isEmpty()) idPerf = idDokDef;
                    String eff = toIso(key);
                    if (eff.isEmpty()) eff = defaultIso;
                    bundle.add("CI_SOAP", key, "ClinicalImpression",
                            buildClinicalImpressionJson(idP, nama, idEnc, idPerf, eff, "Rasional Klinis / Asesmen Harian Ranap", rs.getString("penilaian"), ""));
                }
            }
        } catch (Exception ignored) {}
    }

    private static String buildClinicalImpressionJson(String idP, String nama, String idEnc, String idDok,
            String eff, String desc, String summary, String prognosisText) {
        return "{\"resourceType\":\"ClinicalImpression\",\"status\":\"completed\","
                + "\"description\":\"" + esc(desc) + "\","
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"effectiveDateTime\":\"" + eff + "\","
                + "\"date\":\"" + eff + "\","
                + (idDok.isEmpty() ? "" : "\"assessor\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                + (prognosisText.isEmpty() ? "" : "\"prognosisCodeableConcept\":[{\"text\":\"" + esc(prognosisText) + "\"}],")
                + "\"summary\":\"" + esc(summary) + "\"}";
    }

    // 12 & 13. PATCH ClinicalImpression Rasional Klinis menautkan Condition diagnosis
    private static int patchClinicalImpressionFindings(Connection kon, ApiSatuSehat api, String link, String noRawat, Map<String, String> tracked) {
        if (tracked.containsKey("CI_PATCH::FINDING")) return 0;
        String ciId = "";
        for (Map.Entry<String, String> e : tracked.entrySet()) {
            if (e.getKey().startsWith("CI_SOAP::") && !nz(e.getValue()).isEmpty()) {
                ciId = e.getValue();
                break;
            }
        }
        if (ciId.isEmpty()) return 0;
        List<String> condRefs = new ArrayList<>();
        try (PreparedStatement ps = kon.prepareStatement(
                "select id_condition from satu_sehat_condition where no_rawat=? and id_condition<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idc = nz(rs.getString(1));
                    if (!idc.isEmpty()) condRefs.add(idc);
                }
            }
        } catch (Exception ignored) {}
        if (condRefs.isEmpty()) return 0;

        StringBuilder findingArr = new StringBuilder("[");
        for (int i = 0; i < condRefs.size(); i++) {
            if (i > 0) findingArr.append(",");
            findingArr.append("{\"itemReference\":{\"reference\":\"Condition/").append(condRefs.get(i)).append("\"}}");
        }
        findingArr.append("]");
        try {
            String patch = "[{\"op\":\"add\",\"path\":\"/finding\",\"value\":" + findingArr.toString() + "}]";
            api.patch(link + "/ClinicalImpression/" + ciId, patch, "application/json-patch+json");
            saveTracked(kon, noRawat, "CI_PATCH", "FINDING", "ClinicalImpression", ciId);
            tracked.put("CI_PATCH::FINDING", ciId);
            return 1;
        } catch (Exception ignored) {
            return 0;
        }
    }

    // 08 & 09. CarePlan (Rencana Rawat & Instruksi Medik/Keperawatan)
    private static void kumpulCarePlanRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        if (!tracked.containsKey("CP::RENCANA_RAWAT")) {
            String tata = "", kdDok = "", tgl = defaultIso;
            String[] sqls = {
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap_kandungan where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap_anak where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap_icu where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap_psikiatrik where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, tata from penilaian_medis_ranap_neonatus where no_rawat=? and tata<>'' limit 1",
                "select kd_dokter, tanggal, terapi as tata from penilaian_medis_ranap_jantung where no_rawat=? and terapi<>'' limit 1"
            };
            for (String sql : sqls) {
                try (PreparedStatement ps = kon.prepareStatement(sql)) {
                    ps.setString(1, noRawat);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            tata = nz(rs.getString("tata"));
                            kdDok = nz(rs.getString("kd_dokter"));
                            String t = toIso(rs.getString("tanggal"));
                            if (!t.isEmpty()) tgl = t;
                        }
                    }
                } catch (Exception ignored) {}
                if (!tata.isEmpty()) break;
            }
            if (!tata.isEmpty()) {
                String idDok = kdDok.isEmpty() ? idDokDef : resolvePractitionerId(kon, cek, kdDok);
                String json = "{\"resourceType\":\"CarePlan\",\"status\":\"active\",\"intent\":\"plan\","
                        + "\"title\":\"Rencana Rawat Pasien\","
                        + "\"description\":\"" + esc(tata) + "\","
                        + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                        + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                        + "\"created\":\"" + tgl + "\""
                        + (idDok.isEmpty() ? "" : ",\"author\":{\"reference\":\"Practitioner/" + idDok + "\"}")
                        + "}";
                bundle.add("CP", "RENCANA_RAWAT", "CarePlan", json);
            }
        }

        try (PreparedStatement ps = kon.prepareStatement(
                "select pr.tgl_perawatan, pr.jam_rawat, pr.rtl, pr.instruksi, pr.nip "
                + "from pemeriksaan_ranap pr "
                + "left join satu_sehat_careplan scp on scp.no_rawat=pr.no_rawat and scp.tgl_perawatan=pr.tgl_perawatan and scp.jam_rawat=pr.jam_rawat "
                + "where pr.no_rawat=? and (pr.rtl<>'' or pr.instruksi<>'') and ifnull(scp.id_careplan,'')='' "
                + "order by pr.tgl_perawatan asc, pr.jam_rawat asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = nz(rs.getString("tgl_perawatan")) + " " + nz(rs.getString("jam_rawat"));
                    if (tracked.containsKey("CP_INST::" + key)) continue;
                    String desc = nz(rs.getString("rtl"));
                    String inst = nz(rs.getString("instruksi"));
                    if (!inst.isEmpty()) desc = desc.isEmpty() ? inst : desc + " | Instruksi: " + inst;
                    String idPerf = resolvePractitionerId(kon, cek, rs.getString("nip"));
                    if (idPerf.isEmpty()) idPerf = idDokDef;
                    String eff = toIso(key);
                    if (eff.isEmpty()) eff = defaultIso;
                    String json = "{\"resourceType\":\"CarePlan\",\"status\":\"active\",\"intent\":\"plan\","
                            + "\"title\":\"Instruksi Medik dan Keperawatan Pasien\","
                            + "\"description\":\"" + esc(desc) + "\","
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"created\":\"" + eff + "\""
                            + (idPerf.isEmpty() ? "" : ",\"author\":{\"reference\":\"Practitioner/" + idPerf + "\"}")
                            + "}";
                    bundle.add("CP_INST", key, "CarePlan", json);
                }
            }
        } catch (Exception ignored) {}
    }

    // 10. Penunjang Lab PK/MB & Radiologi Lengkap (Pra-Pemeriksaan, ServiceRequest, Specimen, Observation, DiagnosticReport)
    private static void kumpulPenunjangLengkapRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        String orgId;
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { orgId = ""; }

        // A. Lab PK
        Map<String, String> labSrRefs = new HashMap<>();
        try (PreparedStatement ps = kon.prepareStatement(
                "select pl.noorder, pl.tgl_permintaan, pl.jam_permintaan, pl.dokter_perujuk, pl.informasi_tambahan, pl.diagnosa_klinis, "
                + "ifnull(ss.id_servicerequest,'') id_old "
                + "from permintaan_lab pl "
                + "left join satu_sehat_servicerequest_lab ss on ss.noorder=pl.noorder "
                + "where pl.no_rawat=? and pl.status='ranap'")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noOrder = nz(rs.getString("noorder"));
                    if (noOrder.isEmpty()) continue;
                    String eff = toIso(rs.getString("tgl_permintaan") + " " + rs.getString("jam_permintaan"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String info = nz(rs.getString("informasi_tambahan"));
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("dokter_perujuk"));
                    if (idDok.isEmpty()) idDok = idDokDef;

                    if (info.toLowerCase().contains("puasa") && !tracked.containsKey("PRA_PUASA_LAB::" + noOrder)) {
                        String pJson = "{\"resourceType\":\"Procedure\",\"status\":\"completed\","
                                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"792805006\",\"display\":\"Fasting\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"performedDateTime\":\"" + eff + "\"}";
                        bundle.add("PRA_PUASA_LAB", noOrder, "Procedure", pJson);
                    }
                    String idOld = nz(rs.getString("id_old"));
                    if (!idOld.isEmpty()) {
                        labSrRefs.put(noOrder, "ServiceRequest/" + idOld);
                    } else if (tracked.containsKey("SR_LAB::" + noOrder)) {
                        labSrRefs.put(noOrder, "ServiceRequest/" + tracked.get("SR_LAB::" + noOrder));
                    } else {
                        String srJson = "{\"resourceType\":\"ServiceRequest\",\"status\":\"active\",\"intent\":\"order\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"108252007\",\"display\":\"Laboratory procedure\"}]}],"
                                + "\"code\":{\"text\":\"" + esc("Pemeriksaan Lab " + noOrder + " " + nz(rs.getString("diagnosa_klinis"))) + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"occurrenceDateTime\":\"" + eff + "\","
                                + (idDok.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                                + "\"authoredOn\":\"" + eff + "\"}";
                        labSrRefs.put(noOrder, bundle.add("SR_LAB", noOrder, "ServiceRequest", srJson));
                    }
                }
            }
        } catch (Exception ignored) {}

        // Detail hasil Lab PK (Specimen + Observation + DiagnosticReport)
        try (PreparedStatement ps = kon.prepareStatement(
                "select pl.noorder, pl.tgl_hasil, pl.jam_hasil, tl.id_template, tl.Pemeriksaan, tl.satuan, "
                + "dpl.nilai, dpl.nilai_rujukan, dpl.kd_jenis_prw, "
                + "sml.code, sml.system, sml.display, ifnull(sml.sampel_code,'119297000') samp_code, ifnull(sml.sampel_display,'Blood specimen') samp_disp, "
                + "prl.kd_dokter, ifnull(sss.id_specimen,'') id_spec, ifnull(sso.id_observation,'') id_obs, ifnull(sdr.id_diagnosticreport,'') id_dr "
                + "from permintaan_lab pl "
                + "inner join permintaan_detail_permintaan_lab pdl on pdl.noorder=pl.noorder "
                + "inner join template_laboratorium tl on tl.id_template=pdl.id_template "
                + "inner join satu_sehat_mapping_lab sml on sml.id_template=tl.id_template "
                + "inner join periksa_lab prl on prl.no_rawat=pl.no_rawat and prl.tgl_periksa=pl.tgl_hasil and prl.jam=pl.jam_hasil "
                + "inner join detail_periksa_lab dpl on dpl.no_rawat=prl.no_rawat and dpl.tgl_periksa=prl.tgl_periksa and dpl.jam=prl.jam and dpl.id_template=tl.id_template "
                + "left join satu_sehat_specimen_lab sss on sss.noorder=pl.noorder and sss.id_template=tl.id_template and sss.kd_jenis_prw=dpl.kd_jenis_prw "
                + "left join satu_sehat_observation_lab sso on sso.noorder=pl.noorder and sso.id_template=tl.id_template and sso.kd_jenis_prw=dpl.kd_jenis_prw "
                + "left join satu_sehat_diagnosticreport_lab sdr on sdr.noorder=pl.noorder and sdr.id_template=tl.id_template and sdr.kd_jenis_prw=dpl.kd_jenis_prw "
                + "where pl.no_rawat=? and pl.status='ranap'")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noOrder = nz(rs.getString("noorder"));
                    String idTpl = nz(rs.getString("id_template"));
                    String kdPrw = nz(rs.getString("kd_jenis_prw"));
                    String key = noOrder + "|" + idTpl + "|" + kdPrw;
                    String eff = toIso(rs.getString("tgl_hasil") + " " + rs.getString("jam_hasil"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String srRef = labSrRefs.getOrDefault(noOrder, "");

                    String specRef = !nz(rs.getString("id_spec")).isEmpty() ? ("Specimen/" + nz(rs.getString("id_spec"))) : "";
                    if (specRef.isEmpty() && tracked.containsKey("SPEC_LAB::" + key)) {
                        specRef = "Specimen/" + tracked.get("SPEC_LAB::" + key);
                    } else if (specRef.isEmpty()) {
                        String spJson = "{\"resourceType\":\"Specimen\",\"status\":\"available\","
                                + "\"type\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + esc(rs.getString("samp_code")) + "\",\"display\":\"" + esc(rs.getString("samp_disp")) + "\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + (srRef.isEmpty() ? "" : "\"request\":[{\"reference\":\"" + srRef + "\"}],")
                                + "\"collection\":{\"collectedDateTime\":\"" + eff + "\"}}";
                        specRef = bundle.add("SPEC_LAB", key, "Specimen", spJson);
                    }

                    String obsRef = !nz(rs.getString("id_obs")).isEmpty() ? ("Observation/" + nz(rs.getString("id_obs"))) : "";
                    if (obsRef.isEmpty() && tracked.containsKey("OBS_LAB::" + key)) {
                        obsRef = "Observation/" + tracked.get("OBS_LAB::" + key);
                    } else if (obsRef.isEmpty()) {
                        String nilaiStr = nz(rs.getString("nilai"));
                        String valPart = "\"valueString\":\"" + esc(nilaiStr + (nz(rs.getString("satuan")).isEmpty() ? "" : " " + nz(rs.getString("satuan")))) + "\"";
                        try {
                            double num = Double.parseDouble(nilaiStr.replace(",", "."));
                            String unit = nz(rs.getString("satuan"));
                            if (unit.isEmpty()) unit = "-";
                            valPart = "\"valueQuantity\":{\"value\":" + num + ",\"unit\":\"" + esc(unit) + "\"}";
                        } catch (Exception ignored) {}
                        String obsJson = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"laboratory\",\"display\":\"Laboratory\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"" + esc(rs.getString("system")) + "\",\"code\":\"" + esc(rs.getString("code")) + "\",\"display\":\"" + esc(rs.getString("display")) + "\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                                + (specRef.isEmpty() ? "" : "\"specimen\":{\"reference\":\"" + specRef + "\"},")
                                + (srRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + srRef + "\"}],")
                                + valPart + "}";
                        obsRef = bundle.add("OBS_LAB", key, "Observation", obsJson);
                    }

                    if (nz(rs.getString("id_dr")).isEmpty() && !tracked.containsKey("DR_LAB::" + key)) {
                        String drJson = "{\"resourceType\":\"DiagnosticReport\",\"status\":\"final\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\":\"LAB\",\"display\":\"Laboratory\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"" + esc(rs.getString("system")) + "\",\"code\":\"" + esc(rs.getString("code")) + "\",\"display\":\"" + esc(rs.getString("display")) + "\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + (obsRef.isEmpty() ? "" : "\"result\":[{\"reference\":\"" + obsRef + "\"}],")
                                + (srRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + srRef + "\"}],")
                                + "\"issued\":\"" + eff + "\"}";
                        bundle.add("DR_LAB", key, "DiagnosticReport", drJson);
                    }
                }
            }
        } catch (Exception ignored) {}

        // A2. Lab Mikrobiologi (permintaan_labmb)
        try (PreparedStatement ps = kon.prepareStatement(
                "select pl.noorder, pl.tgl_permintaan, pl.jam_permintaan, pl.dokter_perujuk, pl.diagnosa_klinis, "
                + "ifnull(ss.id_servicerequest,'') id_old "
                + "from permintaan_labmb pl "
                + "left join satu_sehat_servicerequest_lab_mb ss on ss.noorder=pl.noorder "
                + "where pl.no_rawat=? and pl.status='ranap' and ifnull(ss.id_servicerequest,'')=''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noOrder = nz(rs.getString("noorder"));
                    if (noOrder.isEmpty() || tracked.containsKey("SR_LAB_MB::" + noOrder)) continue;
                    String eff = toIso(rs.getString("tgl_permintaan") + " " + rs.getString("jam_permintaan"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("dokter_perujuk"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String srJson = "{\"resourceType\":\"ServiceRequest\",\"status\":\"active\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"108252007\",\"display\":\"Laboratory procedure\"}]}],"
                            + "\"code\":{\"text\":\"" + esc("Pemeriksaan Lab MB " + noOrder + " " + nz(rs.getString("diagnosa_klinis"))) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"occurrenceDateTime\":\"" + eff + "\","
                            + (idDok.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                            + "\"authoredOn\":\"" + eff + "\"}";
                    bundle.add("SR_LAB_MB", noOrder, "ServiceRequest", srJson);
                }
            }
        } catch (Exception ignored) {}

        // B. Radiologi (+ Pra-pemeriksaan Kehamilan/Kontras + ServiceRequest + Observation + DiagnosticReport)
        Map<String, String> radSrRefs = new HashMap<>();
        try (PreparedStatement ps = kon.prepareStatement(
                "select pr.noorder, pr.tgl_permintaan, pr.jam_permintaan, pr.dokter_perujuk, pr.informasi_tambahan, pr.diagnosa_klinis, "
                + "ifnull(ss.id_servicerequest,'') id_old "
                + "from permintaan_radiologi pr "
                + "left join satu_sehat_servicerequest_radiologi ss on ss.noorder=pr.noorder "
                + "where pr.no_rawat=? and pr.status='ranap'")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noOrder = nz(rs.getString("noorder"));
                    if (noOrder.isEmpty()) continue;
                    String eff = toIso(rs.getString("tgl_permintaan") + " " + rs.getString("jam_permintaan"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String info = nz(rs.getString("informasi_tambahan")).toLowerCase();
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("dokter_perujuk"));
                    if (idDok.isEmpty()) idDok = idDokDef;

                    if (info.contains("hamil") && !tracked.containsKey("PRA_HAMIL_RAD::" + noOrder)) {
                        String hJson = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"82810-3\",\"display\":\"Pregnancy status\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + "\"valueCodeableConcept\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"77386006\",\"display\":\"Pregnant\"}]}}";
                        bundle.add("PRA_HAMIL_RAD", noOrder, "Observation", hJson);
                    }
                    if (info.contains("kontras") && info.contains("alergi") && !tracked.containsKey("PRA_KONTRAS_RAD::" + noOrder)) {
                        String aJson = "{\"resourceType\":\"AllergyIntolerance\","
                                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                                + "\"category\":[\"medication\"],"
                                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"293637006\",\"display\":\"Allergy to contrast media\"}]},"
                                + "\"patient\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"recordedDate\":\"" + eff + "\"}";
                        bundle.add("PRA_KONTRAS_RAD", noOrder, "AllergyIntolerance", aJson);
                    }
                    String idOld = nz(rs.getString("id_old"));
                    if (!idOld.isEmpty()) {
                        radSrRefs.put(noOrder, "ServiceRequest/" + idOld);
                    } else if (tracked.containsKey("SR_RAD::" + noOrder)) {
                        radSrRefs.put(noOrder, "ServiceRequest/" + tracked.get("SR_RAD::" + noOrder));
                    } else {
                        String srJson = "{\"resourceType\":\"ServiceRequest\",\"status\":\"active\",\"intent\":\"order\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"363679005\",\"display\":\"Imaging\"}]}],"
                                + "\"code\":{\"text\":\"" + esc("Pemeriksaan Radiologi " + noOrder + " " + nz(rs.getString("diagnosa_klinis"))) + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"occurrenceDateTime\":\"" + eff + "\","
                                + (idDok.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                                + "\"authoredOn\":\"" + eff + "\"}";
                        radSrRefs.put(noOrder, bundle.add("SR_RAD", noOrder, "ServiceRequest", srJson));
                    }
                }
            }
        } catch (Exception ignored) {}

        // Detail hasil Radiologi (Observation + DiagnosticReport + tautan ImagingStudy bila ada)
        try (PreparedStatement ps = kon.prepareStatement(
                "select pr.noorder, pr.tgl_hasil, pr.jam_hasil, ppr.kd_jenis_prw, jpr.nm_perawatan, "
                + "smr.code, smr.system, smr.display, hr.hasil, prad.kd_dokter, "
                + "ifnull(sor.id_observation,'') id_obs, ifnull(sdr.id_diagnosticreport,'') id_dr, ifnull(sis.id_imagingstudy,'') id_img "
                + "from permintaan_radiologi pr "
                + "inner join permintaan_pemeriksaan_radiologi ppr on ppr.noorder=pr.noorder "
                + "inner join jns_perawatan_radiologi jpr on jpr.kd_jenis_prw=ppr.kd_jenis_prw "
                + "inner join satu_sehat_mapping_radiologi smr on smr.kd_jenis_prw=jpr.kd_jenis_prw "
                + "inner join periksa_radiologi prad on prad.no_rawat=pr.no_rawat and prad.tgl_periksa=pr.tgl_hasil and prad.jam=pr.jam_hasil "
                + "inner join hasil_radiologi hr on hr.no_rawat=prad.no_rawat and hr.tgl_periksa=prad.tgl_periksa and hr.jam=prad.jam "
                + "left join satu_sehat_observation_radiologi sor on sor.noorder=pr.noorder and sor.kd_jenis_prw=ppr.kd_jenis_prw "
                + "left join satu_sehat_diagnosticreport_radiologi sdr on sdr.noorder=pr.noorder and sdr.kd_jenis_prw=ppr.kd_jenis_prw "
                + "left join satu_sehat_imagingstudy sis on sis.noorder=pr.noorder "
                + "where pr.no_rawat=? and pr.status='ranap'")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noOrder = nz(rs.getString("noorder"));
                    String kdPrw = nz(rs.getString("kd_jenis_prw"));
                    String key = noOrder + "|" + kdPrw;
                    String eff = toIso(rs.getString("tgl_hasil") + " " + rs.getString("jam_hasil"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String srRef = radSrRefs.getOrDefault(noOrder, "");
                    String imgId = nz(rs.getString("id_img"));

                    String obsRef = !nz(rs.getString("id_obs")).isEmpty() ? ("Observation/" + nz(rs.getString("id_obs"))) : "";
                    if (obsRef.isEmpty() && tracked.containsKey("OBS_RAD::" + key)) {
                        obsRef = "Observation/" + tracked.get("OBS_RAD::" + key);
                    } else if (obsRef.isEmpty()) {
                        String obsJson = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"imaging\",\"display\":\"Imaging\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"" + esc(rs.getString("system")) + "\",\"code\":\"" + esc(rs.getString("code")) + "\",\"display\":\"" + esc(rs.getString("display")) + "\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + (idDok.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idDok + "\"}],")
                                + (srRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + srRef + "\"}],")
                                + "\"valueString\":\"" + esc(rs.getString("hasil")) + "\"}";
                        obsRef = bundle.add("OBS_RAD", key, "Observation", obsJson);
                    }

                    if (nz(rs.getString("id_dr")).isEmpty() && !tracked.containsKey("DR_RAD::" + key)) {
                        String drJson = "{\"resourceType\":\"DiagnosticReport\",\"status\":\"final\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v2-0074\",\"code\":\"RAD\",\"display\":\"Radiology\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"" + esc(rs.getString("system")) + "\",\"code\":\"" + esc(rs.getString("code")) + "\",\"display\":\"" + esc(rs.getString("display")) + "\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + (imgId.isEmpty() ? "" : "\"imagingStudy\":[{\"reference\":\"ImagingStudy/" + imgId + "\"}],")
                                + (obsRef.isEmpty() ? "" : "\"result\":[{\"reference\":\"" + obsRef + "\"}],")
                                + (srRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + srRef + "\"}],")
                                + "\"conclusion\":\"" + esc(rs.getString("hasil")) + "\","
                                + "\"issued\":\"" + eff + "\"}";
                        bundle.add("DR_RAD", key, "DiagnosticReport", drJson);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    // 14. Laporan Operasi (Procedure + Condition + Composition), Laporan Tindakan, Anestesi, Persalinan & EKG/Eko
    private static void kumpulTindakanDiagnostikDanLaporanRanap(Connection kon, SatuSehatCekNIK cek, String noRawat,
            String idEnc, String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        String orgId;
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { orgId = ""; }

        // A. Laporan Operasi + Procedure Operasi + Condition Post-Op
        try (PreparedStatement ps = kon.prepareStatement(
                "select lo.tanggal, lo.diagnosa_preop, lo.diagnosa_postop, lo.laporan_operasi, o.operator1, "
                + "ifnull(slo.id_composition,'') id_old "
                + "from laporan_operasi lo "
                + "inner join operasi o on o.no_rawat=lo.no_rawat and o.tgl_operasi=lo.tanggal "
                + "left join satu_sehat_laporan_operasi slo on slo.no_rawat=lo.no_rawat "
                + "where lo.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idOp = resolvePractitionerId(kon, cek, rs.getString("operator1"));
                    if (idOp.isEmpty()) idOp = idDokDef;
                    String preOp = nz(rs.getString("diagnosa_preop"));
                    String postOp = nz(rs.getString("diagnosa_postop"));
                    if (!postOp.isEmpty() && !tracked.containsKey("OP_COND::POSTOP")) {
                        String cJson = "{\"resourceType\":\"Condition\","
                                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                                + "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-ver-status\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]},"
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"encounter-diagnosis\",\"display\":\"Encounter Diagnosis\"}]}],"
                                + "\"code\":{\"text\":\"" + esc(postOp) + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"recordedDate\":\"" + eff + "\"}";
                        bundle.add("OP_COND", "POSTOP", "Condition", cJson);
                    }
                    if (!tracked.containsKey("OP_PROC::UTAMA")) {
                        String pJson = "{\"resourceType\":\"Procedure\",\"status\":\"completed\","
                                + "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"387713003\",\"display\":\"Surgical procedure\"}]},"
                                + "\"code\":{\"text\":\"" + esc("Operasi (" + preOp + " -> " + postOp + ")") + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"performedDateTime\":\"" + eff + "\""
                                + (idOp.isEmpty() ? "" : ",\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idOp + "\"}}]")
                                + "}";
                        bundle.add("OP_PROC", "UTAMA", "Procedure", pJson);
                    }
                    if (nz(rs.getString("id_old")).isEmpty() && !tracked.containsKey("LAP_OP::UTAMA")) {
                        String narasi = "Pre-Op: " + preOp + " | Post-Op: " + postOp + " | Laporan: " + nz(rs.getString("laporan_operasi"));
                        String json = buildCompositionJson("11504-8", "Surgical operation note", "Laporan Operasi Rawat Inap",
                                idP, nama, idEnc, eff, idOp, orgId, "Laporan Operasi", narasi);
                        bundle.add("LAP_OP", "UTAMA", "Composition", json);
                    }
                }
            }
        } catch (Exception ignored) {}

        // B. Laporan Tindakan
        try (PreparedStatement ps = kon.prepareStatement(
                "select lt.tanggal, lt.kd_dokter, lt.diagnosa_pra_tindakan, lt.diagnosa_pasca_tindakan, lt.tindakan_medik, lt.uraian, lt.kesimpulan, "
                + "ifnull(slt.id_composition,'') id_old "
                + "from laporan_tindakan lt "
                + "left join satu_sehat_laporan_tindakan slt on slt.no_rawat=lt.no_rawat and slt.tanggal=lt.tanggal "
                + "where lt.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && nz(rs.getString("id_old")).isEmpty() && !tracked.containsKey("LAP_TIND::UTAMA")) {
                    String eff = toIso(rs.getString("tanggal"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String narasi = "Tindakan: " + nz(rs.getString("tindakan_medik")) + " | Pra: " + nz(rs.getString("diagnosa_pra_tindakan"))
                            + " | Pasca: " + nz(rs.getString("diagnosa_pasca_tindakan")) + " | Uraian: " + nz(rs.getString("uraian"))
                            + " | Kesimpulan: " + nz(rs.getString("kesimpulan"));
                    bundle.add("LAP_TIND", "UTAMA", "Composition",
                            buildCompositionJson("28570-0", "Procedure note", "Laporan Tindakan Rawat Inap",
                                    idP, nama, idEnc, eff, idDok, orgId, "Laporan Tindakan", narasi));
                }
            }
        } catch (Exception ignored) {}

        // C. Laporan Persalinan (jika kasus persalinan)
        try (PreparedStatement ps = kon.prepareStatement(
                "select cp.tanggal, cp.jam_keluar, cp.catatan, ifnull(slp.id_composition,'') id_old "
                + "from catatan_persalinan cp "
                + "left join satu_sehat_laporan_persalinan slp on slp.no_rawat=cp.no_rawat "
                + "where cp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && nz(rs.getString("id_old")).isEmpty() && !tracked.containsKey("LAP_PARTUS::UTAMA")) {
                    String eff = toIso(rs.getString("tanggal") + " " + nz(rs.getString("jam_keluar")));
                    if (eff.isEmpty()) eff = defaultIso;
                    bundle.add("LAP_PARTUS", "UTAMA", "Composition",
                            buildCompositionJson("57059-8", "Delivery note", "Laporan Persalinan Rawat Inap",
                                    idP, nama, idEnc, eff, idDokDef, orgId, "Laporan Persalinan", nz(rs.getString("catatan"))));
                }
            }
        } catch (Exception ignored) {}

        // D. Resume Anestesi (bila ada tindakan operasi & belum masuk satu_sehat_laporan_anestesi)
        try (PreparedStatement ps = kon.prepareStatement(
                "select o.tgl_operasi, o.dokter_anestesi, o.jenis_anasthesi, ifnull(sla.id_composition,'') id_old "
                + "from operasi o "
                + "left join satu_sehat_laporan_anestesi sla on sla.no_rawat=o.no_rawat "
                + "where o.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && nz(rs.getString("id_old")).isEmpty() && !tracked.containsKey("LAP_ANEST::UTAMA")) {
                    String eff = toIso(rs.getString("tgl_operasi"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idAnest = resolvePractitionerId(kon, cek, rs.getString("dokter_anestesi"));
                    if (idAnest.isEmpty()) idAnest = idDokDef;
                    String jenis = nz(rs.getString("jenis_anasthesi"));
                    if (jenis.isEmpty()) jenis = "General Anesthesia / Regional";
                    bundle.add("LAP_ANEST", "UTAMA", "Composition",
                            buildCompositionJson("11488-4", "Anesthesia records", "Resume Anestesi Rawat Inap",
                                    idP, nama, idEnc, eff, idAnest, orgId, "Resume Anestesi", "Jenis Anestesi: " + jenis));
                }
            }
        } catch (Exception ignored) {}

        // E. Tindakan Diagnostik Khusus (EKG / Ekokardiografi dari rawat_inap_dr)
        try (PreparedStatement ps = kon.prepareStatement(
                "select rid.kd_jenis_prw, jp.nm_perawatan, rid.tgl_perawatan, rid.jam_rawat, rid.kd_dokter "
                + "from rawat_inap_dr rid inner join jns_perawatan_inap jp on jp.kd_jenis_prw=rid.kd_jenis_prw "
                + "where rid.no_rawat=? and (lower(jp.nm_perawatan) like '%ekg%' or lower(jp.nm_perawatan) like '%ekokardiografi%' or lower(jp.nm_perawatan) like '%echo%')")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = nz(rs.getString("kd_jenis_prw")) + "|" + nz(rs.getString("tgl_perawatan")) + "|" + nz(rs.getString("jam_rawat"));
                    if (tracked.containsKey("DIAG_PROC::" + key)) continue;
                    String nm = nz(rs.getString("nm_perawatan"));
                    String eff = toIso(rs.getString("tgl_perawatan") + " " + rs.getString("jam_rawat"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    boolean isEcho = nm.toLowerCase().contains("eko") || nm.toLowerCase().contains("echo");
                    String sctCode = isEcho ? "40701008" : "29303009";
                    String sctDisp = isEcho ? "Echocardiography" : "Electrocardiographic procedure";
                    String pJson = "{\"resourceType\":\"Procedure\",\"status\":\"completed\","
                            + "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"103693007\",\"display\":\"Diagnostic procedure\"}]},"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + sctCode + "\",\"display\":\"" + sctDisp + "\"}],\"text\":\"" + esc(nm) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"performedDateTime\":\"" + eff + "\""
                            + (idDok.isEmpty() ? "" : ",\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idDok + "\"}}]")
                            + "}";
                    bundle.add("DIAG_PROC", key, "Procedure", pJson);
                }
            }
        } catch (Exception ignored) {}
    }

    private static String buildCompositionJson(String loincCode, String loincDisp, String title,
            String idP, String nama, String idEnc, String eff, String idAuthor, String orgId, String secTitle, String narasi) {
        return "{\"resourceType\":\"Composition\",\"status\":\"final\","
                + "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + loincDisp + "\"}]},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"date\":\"" + eff + "\","
                + "\"author\":[{\"reference\":\"" + (idAuthor.isEmpty() ? "Organization/" + orgId : "Practitioner/" + idAuthor) + "\"}],"
                + "\"title\":\"" + esc(title) + "\","
                + "\"custodian\":{\"reference\":\"Organization/" + orgId + "\"},"
                + "\"section\":[{\"title\":\"" + esc(secTitle) + "\",\"text\":{\"status\":\"generated\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + esc(narasi) + "</div>\"}}]}";
    }

    // 15. Farmasi Lengkap (MedicationRequest, Telaah QR, MedicationDispense Ranap, Resep Pulang, Obat Kronis)
    private static void kumpulFarmasiLengkapRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        // MedicationRequest per item resep_dokter Ranap
        try (PreparedStatement ps = kon.prepareStatement(
                "select ro.no_resep, ro.tgl_peresepan, ro.jam_peresepan, ro.kd_dokter, rd.kode_brng, rd.jml, rd.aturan_pakai, "
                + "ifnull(ssm.id_medication,'') id_med, ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_display,'') obat_disp, "
                + "ifnull(ssmr.id_medicationrequest,'') id_old "
                + "from resep_obat ro "
                + "inner join resep_dokter rd on rd.no_resep=ro.no_resep "
                + "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=rd.kode_brng "
                + "left join satu_sehat_medication ssm on ssm.kode_brng=rd.kode_brng "
                + "left join satu_sehat_medicationrequest ssmr on ssmr.no_resep=ro.no_resep and ssmr.kode_brng=rd.kode_brng "
                + "where ro.no_rawat=? and ro.status='ranap' and ifnull(ssmr.id_medicationrequest,'')=''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = nz(rs.getString("no_resep")) + "|" + nz(rs.getString("kode_brng"));
                    if (tracked.containsKey("MED_REQ::" + key)) continue;
                    String idMed = nz(rs.getString("id_med"));
                    String obatCode = nz(rs.getString("obat_code"));
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;
                    String eff = toIso(rs.getString("tgl_peresepan") + " " + rs.getString("jam_peresepan"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idDok = resolvePractitionerId(kon, cek, rs.getString("kd_dokter"));
                    if (idDok.isEmpty()) idDok = idDokDef;
                    String medRef = !idMed.isEmpty()
                            ? "\"medicationReference\":{\"reference\":\"Medication/" + idMed + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}"
                            : "\"medicationCodeableConcept\":{\"coding\":[{\"system\":\"http://sys-ids.kemkes.go.id/kfa\",\"code\":\"" + esc(obatCode) + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}]}";
                    String json = "{\"resourceType\":\"MedicationRequest\",\"status\":\"completed\",\"intent\":\"order\","
                            + medRef + ","
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"authoredOn\":\"" + eff + "\","
                            + (idDok.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                            + "\"dosageInstruction\":[{\"text\":\"" + esc(rs.getString("aturan_pakai")) + "\"}]}";
                    bundle.add("MED_REQ", key, "MedicationRequest", json);
                }
            }
        } catch (Exception ignored) {}

        // QuestionnaireResponse Telaah Farmasi Ranap
        try (PreparedStatement ps = kon.prepareStatement(
                "select ro.no_resep, ro.tgl_perawatan, ro.jam, tf.nip, tf.resep_tepat_obat, tf.resep_tepat_dosis "
                + "from resep_obat ro "
                + "inner join telaah_farmasi tf on tf.no_resep=ro.no_resep "
                + "left join satu_sehat_qr_telaah_farmasi sqr on sqr.no_resep=ro.no_resep "
                + "where ro.no_rawat=? and ro.status='ranap' and ifnull(sqr.id_questionnaireresponse,'')=''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noResep = nz(rs.getString("no_resep"));
                    if (tracked.containsKey("QR_TELAAH::" + noResep)) continue;
                    String eff = toIso(rs.getString("tgl_perawatan") + " " + rs.getString("jam"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String idPerf = resolvePractitionerId(kon, cek, rs.getString("nip"));
                    String json = "{\"resourceType\":\"QuestionnaireResponse\",\"status\":\"completed\","
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"authored\":\"" + eff + "\","
                            + (idPerf.isEmpty() ? "" : "\"author\":{\"reference\":\"Practitioner/" + idPerf + "\"},")
                            + "\"item\":[{\"linkId\":\"1\",\"text\":\"Tepat Obat\",\"answer\":[{\"valueString\":\"" + esc(rs.getString("resep_tepat_obat")) + "\"}]},"
                            + "{\"linkId\":\"2\",\"text\":\"Tepat Dosis\",\"answer\":[{\"valueString\":\"" + esc(rs.getString("resep_tepat_dosis")) + "\"}]}]}";
                    bundle.add("QR_TELAAH", noResep, "QuestionnaireResponse", json);
                }
            }
        } catch (Exception ignored) {}

        // MedicationDispense dari detail_pemberian_obat Ranap (yang belum masuk satu_sehat_medicationdispense)
        try (PreparedStatement ps = kon.prepareStatement(
                "select dpo.kode_brng, dpo.tgl_perawatan, dpo.jam, dpo.jml, "
                + "ifnull(ssm.id_medication,'') id_med, ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_display,'') obat_disp, "
                + "ifnull(ssmo.denominator_code,'TAB') denom_code, "
                + "ifnull(ssmd.id_medicationdispense,'') id_old "
                + "from detail_pemberian_obat dpo "
                + "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=dpo.kode_brng "
                + "left join satu_sehat_medication ssm on ssm.kode_brng=dpo.kode_brng "
                + "left join satu_sehat_medicationdispense ssmd on ssmd.no_rawat=dpo.no_rawat and ssmd.kode_brng=dpo.kode_brng and ssmd.tgl_perawatan=dpo.tgl_perawatan and ssmd.jam=dpo.jam "
                + "where dpo.no_rawat=? and dpo.status='Ranap' and ifnull(ssmd.id_medicationdispense,'')=''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kd = nz(rs.getString("kode_brng"));
                    String key = kd + "|" + nz(rs.getString("tgl_perawatan")) + "|" + nz(rs.getString("jam"));
                    if (tracked.containsKey("MED_DISP::" + key)) continue;
                    String idMed = nz(rs.getString("id_med"));
                    String obatCode = nz(rs.getString("obat_code"));
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;
                    String eff = toIso(rs.getString("tgl_perawatan") + " " + rs.getString("jam"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String medRef = !idMed.isEmpty()
                            ? "\"medicationReference\":{\"reference\":\"Medication/" + idMed + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}"
                            : "\"medicationCodeableConcept\":{\"coding\":[{\"system\":\"http://sys-ids.kemkes.go.id/kfa\",\"code\":\"" + esc(obatCode) + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}]}";
                    String json = "{\"resourceType\":\"MedicationDispense\",\"status\":\"completed\","
                            + medRef + ","
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"quantity\":{\"value\":" + rs.getDouble("jml") + ",\"unit\":\"" + esc(rs.getString("denom_code")) + "\"},"
                            + "\"whenHandedOver\":\"" + eff + "\"}";
                    bundle.add("MED_DISP", key, "MedicationDispense", json);
                }
            }
        } catch (Exception ignored) {}

        // Resep Pulang (DocumentReference + MedicationRequest & MedicationDispense per item obat pulang)
        try (PreparedStatement ps = kon.prepareStatement(
                "select rp.tanggal, rp.jam, ifnull(ssrp.id_documentreference,'') id_old "
                + "from resep_pulang rp "
                + "left join satu_sehat_resep_pulang ssrp on ssrp.no_rawat=rp.no_rawat "
                + "where rp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && nz(rs.getString("id_old")).isEmpty() && !tracked.containsKey("RESEP_PULANG::UTAMA")) {
                    String orgId = "";
                    try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception ignored) {}
                    String eff = toIso(rs.getString("tanggal") + " " + nz(rs.getString("jam")));
                    if (eff.isEmpty()) eff = defaultIso;
                    String fileUrl = "http://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/"
                            + koneksiDB.HYBRIDWEB() + "/berkastte/resepulang/resepulang_" + noRawat.replace("/", "_") + ".pdf";
                    String json = "{\"resourceType\":\"DocumentReference\",\"status\":\"current\",\"docStatus\":\"final\","
                            + "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"57833-6\",\"display\":\"Prescription for medication\"}]},"
                            + "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]}],"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"date\":\"" + eff + "\","
                            + (idDokDef.isEmpty() ? "" : "\"author\":[{\"reference\":\"Practitioner/" + idDokDef + "\"}],")
                            + (orgId.isEmpty() ? "" : "\"custodian\":{\"reference\":\"Organization/" + orgId + "\"},")
                            + "\"content\":[{\"attachment\":{\"contentType\":\"application/pdf\",\"url\":\"" + esc(fileUrl) + "\",\"title\":\"Resep Pulang " + esc(noRawat) + "\"}}],"
                            + "\"context\":{\"encounter\":[{\"reference\":\"Encounter/" + idEnc + "\"}]}}";
                    bundle.add("RESEP_PULANG", "UTAMA", "DocumentReference", json);
                }
            }
        } catch (Exception ignored) {}

        // Obat Dibawa Pulang (MedicationRequest + MedicationDispense per item resep_pulang sesuai Playbook 02 Bab 15)
        try (PreparedStatement ps = kon.prepareStatement(
                "select rp.kode_brng, rp.tanggal, rp.jam, rp.jml_barang, rp.dosis, "
                + "ifnull(ssm.id_medication,'') id_med, ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_display,'') obat_disp, "
                + "ifnull(ssmo.denominator_code,'TAB') denom_code "
                + "from resep_pulang rp "
                + "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=rp.kode_brng "
                + "left join satu_sehat_medication ssm on ssm.kode_brng=rp.kode_brng "
                + "where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kd = nz(rs.getString("kode_brng"));
                    String key = kd + "|" + nz(rs.getString("tanggal")) + "|" + nz(rs.getString("jam"));
                    String idMed = nz(rs.getString("id_med"));
                    String obatCode = nz(rs.getString("obat_code"));
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;
                    String eff = toIso(rs.getString("tanggal") + " " + rs.getString("jam"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String medRef = !idMed.isEmpty()
                            ? "\"medicationReference\":{\"reference\":\"Medication/" + idMed + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}"
                            : "\"medicationCodeableConcept\":{\"coding\":[{\"system\":\"http://sys-ids.kemkes.go.id/kfa\",\"code\":\"" + esc(obatCode) + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}]}";
                    String mrRef = "";
                    if (!tracked.containsKey("MED_REQ_PULANG::" + key) && !bundle.has("MED_REQ_PULANG", key)) {
                        String mrJson = "{\"resourceType\":\"MedicationRequest\",\"status\":\"completed\",\"intent\":\"order\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/medicationrequest-category\",\"code\":\"discharge\",\"display\":\"Discharge\"}]}],"
                                + medRef + ","
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"authoredOn\":\"" + eff + "\","
                                + (idDokDef.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokDef + "\"},")
                                + "\"dosageInstruction\":[{\"text\":\"" + esc(rs.getString("dosis")) + "\"}]}";
                        mrRef = bundle.add("MED_REQ_PULANG", key, "MedicationRequest", mrJson);
                    } else if (tracked.containsKey("MED_REQ_PULANG::" + key)) {
                        mrRef = "MedicationRequest/" + tracked.get("MED_REQ_PULANG::" + key);
                    }
                    if (!tracked.containsKey("MED_DISP_PULANG::" + key) && !bundle.has("MED_DISP_PULANG", key)) {
                        String mdJson = "{\"resourceType\":\"MedicationDispense\",\"status\":\"completed\","
                                + "\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/medicationdispense-category\",\"code\":\"discharge\",\"display\":\"Discharge\"}]},"
                                + medRef + ","
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + (mrRef.isEmpty() ? "" : "\"authorizingPrescription\":[{\"reference\":\"" + mrRef + "\"}],")
                                + "\"quantity\":{\"value\":" + rs.getDouble("jml_barang") + ",\"unit\":\"" + esc(rs.getString("denom_code")) + "\"},"
                                + "\"whenHandedOver\":\"" + eff + "\"}";
                        bundle.add("MED_DISP_PULANG", key, "MedicationDispense", mdJson);
                    }
                }
            }
        } catch (Exception ignored) {}

        // Obat Kronis Ranap (resep_dokter jml >= 28 yang belum masuk satu_sehat_obat_kronis)
        try (PreparedStatement ps = kon.prepareStatement(
                "select ro.no_resep, ro.tgl_peresepan, ro.jam_peresepan, rd.kode_brng, rd.jml, "
                + "ifnull(ssm.id_medication,'') id_med, ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_display,'') obat_disp, "
                + "ifnull(ssmo.denominator_code,'TAB') denom_code, ifnull(ssok.id_medication_dispense,'') id_old "
                + "from resep_obat ro inner join resep_dokter rd on rd.no_resep=ro.no_resep "
                + "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=rd.kode_brng "
                + "left join satu_sehat_medication ssm on ssm.kode_brng=rd.kode_brng "
                + "left join satu_sehat_obat_kronis ssok on ssok.no_resep=ro.no_resep and ssok.kode_brng=rd.kode_brng "
                + "where ro.no_rawat=? and ro.status='ranap' and rd.jml>=28 and ifnull(ssok.id_medication_dispense,'')=''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = nz(rs.getString("no_resep")) + "|" + nz(rs.getString("kode_brng"));
                    if (tracked.containsKey("MED_KRONIS::" + key) || bundle.has("MED_KRONIS", key)) continue;
                    String idMed = nz(rs.getString("id_med"));
                    String obatCode = nz(rs.getString("obat_code"));
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;
                    String eff = toIso(rs.getString("tgl_peresepan") + " " + rs.getString("jam_peresepan"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String medRef = !idMed.isEmpty()
                            ? "\"medicationReference\":{\"reference\":\"Medication/" + idMed + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}"
                            : "\"medicationCodeableConcept\":{\"coding\":[{\"system\":\"http://sys-ids.kemkes.go.id/kfa\",\"code\":\"" + esc(obatCode) + "\",\"display\":\"" + esc(rs.getString("obat_disp")) + "\"}]}";
                    String json = "{\"resourceType\":\"MedicationDispense\",\"status\":\"completed\","
                            + "\"category\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/medicationdispense-category\",\"code\":\"community\",\"display\":\"Community\"}]},"
                            + medRef + ","
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"context\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"quantity\":{\"value\":" + rs.getDouble("jml") + ",\"unit\":\"" + esc(rs.getString("denom_code")) + "\"},"
                            + "\"whenHandedOver\":\"" + eff + "\"}";
                    bundle.add("MED_KRONIS", key, "MedicationDispense", json);
                }
            }
        } catch (Exception ignored) {}
    }

    // 15. Edukasi Ranap (Procedure)
    private static void kumpulEdukasiRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        if (tracked.containsKey("EDU::UTAMA")) return;
        String edu = "", kdDok = "", tgl = defaultIso;
        String[] sqls = {
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap_kandungan where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap_anak where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap_icu where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap_jantung where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, tanggal, edukasi from penilaian_medis_ranap_neonatus where no_rawat=? and edukasi<>'' limit 1",
            "select kd_dokter, '' tanggal, edukasi from resume_pasien_ranap where no_rawat=? and edukasi<>'' limit 1"
        };
        for (String sql : sqls) {
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        edu = nz(rs.getString("edukasi"));
                        kdDok = nz(rs.getString("kd_dokter"));
                        String t = toIso(rs.getString("tanggal"));
                        if (!t.isEmpty()) tgl = t;
                    }
                }
            } catch (Exception ignored) {}
            if (!edu.isEmpty()) break;
        }
        if (edu.isEmpty()) return;
        String idDok = kdDok.isEmpty() ? idDokDef : resolvePractitionerId(kon, cek, kdDok);
        String json = "{\"resourceType\":\"Procedure\",\"status\":\"completed\","
                + "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"409073007\",\"display\":\"Education\"}]},"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"11816003\",\"display\":\"Diet education\"}],\"text\":\"" + esc(edu) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"performedDateTime\":\"" + tgl + "\""
                + (idDok.isEmpty() ? "" : ",\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idDok + "\"}}]")
                + "}";
        bundle.add("EDU", "UTAMA", "Procedure", json);
    }

    // 16. Alat Kesehatan Lengkap (DeviceRequest, DeviceDispense, DeviceUseStatement, SupplyRequest, SupplyDelivery, Location Alamat Pasien)
    private static void kumpulAlkesLengkapRanap(Connection kon, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        String locPasienRef = "";
        if (!tracked.containsKey("LOC_PASIEN::UTAMA")) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select p.alamat from reg_periksa r inner join pasien p on p.no_rkm_medis=r.no_rkm_medis where r.no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String alamat = nz(rs.getString("alamat"));
                        if (isMeaningful(alamat)) {
                            String locJson = "{\"resourceType\":\"Location\",\"status\":\"active\",\"mode\":\"instance\","
                                    + "\"name\":\"Alamat " + esc(nama) + "\","
                                    + "\"physicalType\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/location-physical-type\",\"code\":\"ho\",\"display\":\"House\"}]},"
                                    + "\"address\":{\"use\":\"home\",\"text\":\"" + esc(alamat) + "\"}}";
                            locPasienRef = bundle.add("LOC_PASIEN", "UTAMA", "Location", locJson);
                        }
                    }
                }
            } catch (Exception ignored) {}
        } else {
            locPasienRef = "Location/" + tracked.get("LOC_PASIEN::UTAMA");
        }

        try (PreparedStatement ps = kon.prepareStatement(
                "select dpo.kode_brng, dpo.tgl_perawatan, dpo.jam, dpo.jml, ssa.id_device, ifnull(ssa.id_device_request,'') id_dr, ifnull(ssa.id_device_dispense,'') id_dd "
                + "from detail_pemberian_obat dpo "
                + "inner join satu_sehat_alkes ssa on ssa.kode_brng=dpo.kode_brng "
                + "where dpo.no_rawat=? and ifnull(ssa.id_device,'')<>''")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kd = nz(rs.getString("kode_brng"));
                    String key = kd + "|" + nz(rs.getString("tgl_perawatan")) + "|" + nz(rs.getString("jam"));
                    String idDev = nz(rs.getString("id_device"));
                    String eff = toIso(rs.getString("tgl_perawatan") + " " + rs.getString("jam"));
                    if (eff.isEmpty()) eff = defaultIso;
                    double jml = rs.getDouble("jml");
                    if (jml <= 0) jml = 1;

                    String drRef = !nz(rs.getString("id_dr")).isEmpty() ? ("DeviceRequest/" + nz(rs.getString("id_dr"))) : "";
                    if (drRef.isEmpty() && !tracked.containsKey("DEV_REQ::" + key)) {
                        String drJson = "{\"resourceType\":\"DeviceRequest\",\"status\":\"completed\",\"intent\":\"order\","
                                + "\"codeReference\":{\"reference\":\"Device/" + idDev + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + (idDokDef.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokDef + "\"},")
                                + "\"authoredOn\":\"" + eff + "\"}";
                        drRef = bundle.add("DEV_REQ", key, "DeviceRequest", drJson);
                    }
                    if (nz(rs.getString("id_dd")).isEmpty() && !tracked.containsKey("DEV_DISP::" + key)) {
                        String ddJson = "{\"resourceType\":\"DeviceDispense\",\"status\":\"completed\","
                                + "\"device\":{\"reference\":\"Device/" + idDev + "\"},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + (drRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + drRef + "\"}],")
                                + "\"whenHandedOver\":\"" + eff + "\"}";
                        bundle.add("DEV_DISP", key, "DeviceDispense", ddJson);
                    }
                    if (!tracked.containsKey("ALKES::" + key)) {
                        String dusJson = "{\"resourceType\":\"DeviceUseStatement\",\"status\":\"completed\","
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"recordedOn\":\"" + eff + "\","
                                + "\"device\":{\"reference\":\"Device/" + idDev + "\"}}";
                        bundle.add("ALKES", key, "DeviceUseStatement", dusJson);
                    }
                    String srRef = tracked.containsKey("SUP_REQ::" + key) ? ("SupplyRequest/" + tracked.get("SUP_REQ::" + key)) : "";
                    if (srRef.isEmpty() && !bundle.has("SUP_REQ", key)) {
                        String srJson = "{\"resourceType\":\"SupplyRequest\",\"status\":\"completed\","
                                + "\"itemReference\":{\"reference\":\"Device/" + idDev + "\"},"
                                + "\"quantity\":{\"value\":" + jml + "},"
                                + "\"authoredOn\":\"" + eff + "\","
                                + (idDokDef.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokDef + "\"},")
                                + "\"deliverTo\":{\"reference\":\"Patient/" + idP + "\"}}";
                        srRef = bundle.add("SUP_REQ", key, "SupplyRequest", srJson);
                    }
                    if (!tracked.containsKey("SUP_DEL::" + key) && !bundle.has("SUP_DEL", key)) {
                        String sdJson = "{\"resourceType\":\"SupplyDelivery\",\"status\":\"completed\","
                                + (srRef.isEmpty() ? "" : "\"basedOn\":[{\"reference\":\"" + srRef + "\"}],")
                                + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"suppliedItem\":{\"quantity\":{\"value\":" + jml + "},\"itemReference\":{\"reference\":\"Device/" + idDev + "\"}},"
                                + (locPasienRef.isEmpty() ? "" : "\"destination\":{\"reference\":\"" + locPasienRef + "\"},")
                                + "\"occurrenceDateTime\":\"" + eff + "\"}";
                        bundle.add("SUP_DEL", key, "SupplyDelivery", sdJson);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    // 17. Perencanaan Pemulangan Pasien (Observation Kriteria + CarePlan)
    private static void kumpulPerencanaanPemulanganRanap(Connection kon, SatuSehatCekNIK cek, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        try (PreparedStatement ps = kon.prepareStatement(
                "select rencana_pulang, alasan_masuk, diagnosa_medis, antisipasi_masalah_saat_pulang, bantuan_diperlukan_dalam, nip "
                + "from perencanaan_pemulangan where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idPerf = resolvePractitionerId(kon, cek, rs.getString("nip"));
                    if (idPerf.isEmpty()) idPerf = idDokDef;
                    String eff = toIso(rs.getString("rencana_pulang"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String kriteria = "Alasan: " + nz(rs.getString("alasan_masuk"))
                            + " | Antisipasi: " + nz(rs.getString("antisipasi_masalah_saat_pulang"))
                            + " | Bantuan: " + nz(rs.getString("bantuan_diperlukan_dalam"));
                    if (!tracked.containsKey("DISCH_OBS::UTAMA")) {
                        String obsJson = "{\"resourceType\":\"Observation\",\"status\":\"final\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"survey\",\"display\":\"Survey\"}]}],"
                                + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"75311-1\",\"display\":\"Discharge planning note\"}]},"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"effectiveDateTime\":\"" + eff + "\","
                                + "\"valueString\":\"" + esc(kriteria) + "\"}";
                        bundle.add("DISCH_OBS", "UTAMA", "Observation", obsJson);
                    }
                    if (!tracked.containsKey("DISCH_CP::UTAMA")) {
                        String cpJson = "{\"resourceType\":\"CarePlan\",\"status\":\"active\",\"intent\":\"plan\","
                                + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"736378000\",\"display\":\"Discharge planning\"}]}],"
                                + "\"title\":\"Perencanaan Pemulangan Pasien\","
                                + "\"description\":\"" + esc(kriteria + " | Diagnosa: " + nz(rs.getString("diagnosa_medis"))) + "\","
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"created\":\"" + eff + "\""
                                + (idPerf.isEmpty() ? "" : ",\"author\":{\"reference\":\"Practitioner/" + idPerf + "\"}")
                                + "}";
                        bundle.add("DISCH_CP", "UTAMA", "CarePlan", cpJson);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    // 19. SPRI (ServiceRequest Surat Perintah Rawat Inap)
    private static void kumpulSPRIRanap(Connection kon, String noRawat, String idEnc,
            String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        if (tracked.containsKey("SPRI::UTAMA")) return;
        try (PreparedStatement ps = kon.prepareStatement(
                "select b.no_surat, b.tgl_surat, b.diagnosa, ifnull(ss.id_servicerequest,'') id_old "
                + "from bridging_surat_pri_bpjs b "
                + "left join satu_sehat_servicerequest_spri ss on ss.no_surat=b.no_surat "
                + "where b.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && nz(rs.getString("id_old")).isEmpty()) {
                    String eff = toIso(rs.getString("tgl_surat"));
                    if (eff.isEmpty()) eff = defaultIso;
                    String json = "{\"resourceType\":\"ServiceRequest\",\"status\":\"active\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"3457005\",\"display\":\"Patient referral\"}]}],"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"737481003\",\"display\":\"Inpatient care management\"}],\"text\":\"SPRI " + esc(rs.getString("no_surat")) + " - " + esc(rs.getString("diagnosa")) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + (idDokDef.isEmpty() ? "" : "\"requester\":{\"reference\":\"Practitioner/" + idDokDef + "\"},")
                            + "\"authoredOn\":\"" + eff + "\"}";
                    bundle.add("SPRI", "UTAMA", "ServiceRequest", json);
                }
            }
        } catch (Exception ignored) {}
    }

    // 20. Kondisi saat Meninggalkan RS (Condition)
    private static void kumpulKondisiPulangRanap(Connection kon, String noRawat, String idEnc,
            String idP, String nama, String defaultIso, Map<String, String> tracked, TransactionBundleBuilder bundle) {
        if (tracked.containsKey("KONDISI_PULANG::UTAMA")) return;
        String sttsPulang = "", tglKeluar = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select stts_pulang, tgl_keluar, jam_keluar from kamar_inap where no_rawat=? and stts_pulang not in ('-','Pindah Kamar') order by tgl_keluar desc, jam_keluar desc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    sttsPulang = nz(rs.getString("stts_pulang"));
                    tglKeluar = toIso(rs.getString("tgl_keluar") + " " + nz(rs.getString("jam_keluar")));
                }
            }
        } catch (Exception ignored) {}
        if (sttsPulang.isEmpty()) return;
        if (tglKeluar.isEmpty()) tglKeluar = defaultIso;

        String sctCode = "359746009";
        String sctDisp = "Patient's condition stable";
        String low = sttsPulang.toLowerCase();
        if (low.contains("meninggal")) {
            sctCode = "419099009";
            sctDisp = "Dead";
        } else if (low.contains("membaik") || low.contains("sembuh")) {
            sctCode = "268910001";
            sctDisp = "Patient's condition improved";
        } else if (low.contains("belum") || low.contains("paksa") || low.contains("rujuk")) {
            sctCode = "271299001";
            sctDisp = "Patient's condition same";
        }

        String json = "{\"resourceType\":\"Condition\","
                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + sctCode + "\",\"display\":\"" + sctDisp + "\"}],\"text\":\"" + esc(sttsPulang) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"recordedDate\":\"" + tglKeluar + "\"}";
        bundle.add("KONDISI_PULANG", "UTAMA", "Condition", json);
    }

    // Variasi Kasus E: Pencatatan Kondisi Pasien pada Asesmen Harian Rawat Inap (POST Condition + PUT Condition/:id)
    private static int syncKondisiHarianRanap(Connection kon, ApiSatuSehat api, SatuSehatCekNIK cek, String link,
            String noRawat, String idEnc, String idP, String nama, String idDokDef, String defaultIso, Map<String, String> tracked) {
        String lastText = "", lastKey = "", lastEff = defaultIso, lastNip = "";
        int rowCount = 0;
        try (PreparedStatement ps = kon.prepareStatement(
                "select tgl_perawatan, jam_rawat, keluhan, penilaian, nip from pemeriksaan_ranap "
                + "where no_rawat=? and (keluhan<>'' or penilaian<>'') order by tgl_perawatan asc, jam_rawat asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String k = nz(rs.getString("keluhan"));
                    String p = nz(rs.getString("penilaian"));
                    String txt = isMeaningful(k) && isMeaningful(p) ? (k + " | " + p) : (isMeaningful(p) ? p : k);
                    if (!isMeaningful(txt)) continue;
                    rowCount++;
                    lastKey = nz(rs.getString("tgl_perawatan")) + " " + nz(rs.getString("jam_rawat"));
                    lastText = txt;
                    String eff = toIso(lastKey);
                    if (!eff.isEmpty()) lastEff = eff;
                    lastNip = nz(rs.getString("nip"));
                }
            }
        } catch (Exception ignored) {}
        if (rowCount == 0 || lastText.isEmpty()) return 0;

        String prevKey = nz(tracked.get("COND_HARIAN_LAST::KEY"));
        if (lastKey.equals(prevKey)) return 0;

        String idDok = lastNip.isEmpty() ? idDokDef : resolvePractitionerId(kon, cek, lastNip);
        String existingCondId = nz(tracked.get("COND_HARIAN::UTAMA"));
        String commonBody = "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + esc(lastText) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + "\"recordedDate\":\"" + lastEff + "\","
                + (idDok.isEmpty() ? "" : "\"recorder\":{\"reference\":\"Practitioner/" + idDok + "\"},")
                + "\"note\":[{\"text\":\"" + esc(lastText) + "\"}]";

        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            h.add("Authorization", "Bearer " + api.TokenSatuSehat());
            if (existingCondId.isEmpty()) {
                String json = "{\"resourceType\":\"Condition\"," + commonBody + "}";
                String resp = api.getRest().exchange(link + "/Condition", HttpMethod.POST, new HttpEntity(json, h), String.class).getBody();
                String newId = mapper.readTree(resp).path("id").asText();
                if (!newId.isEmpty()) {
                    saveTracked(kon, noRawat, "COND_HARIAN", "UTAMA", "Condition", newId);
                    saveTracked(kon, noRawat, "COND_HARIAN_LAST", "KEY", "Condition", lastKey);
                    tracked.put("COND_HARIAN::UTAMA", newId);
                    tracked.put("COND_HARIAN_LAST::KEY", lastKey);
                    return 1;
                }
            } else {
                String json = "{\"resourceType\":\"Condition\",\"id\":\"" + existingCondId + "\"," + commonBody + "}";
                api.getRest().exchange(link + "/Condition/" + existingCondId, HttpMethod.PUT, new HttpEntity(json, h), String.class);
                saveTracked(kon, noRawat, "COND_HARIAN_LAST", "KEY", "Condition", lastKey);
                tracked.put("COND_HARIAN_LAST::KEY", lastKey);
                return 1;
            }
        } catch (Exception ignored) {}
        return 0;
    }
}
