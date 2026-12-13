package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Penyusun payload & pembaca respons untuk TTE SatuSehat (Provenance + Task,
 * ditandatangani lewat aplikasi SatuSehat Mobile via scan QR).
 *
 * Kelas ini sengaja tidak menyentuh Swing atau koneksi DB supaya bisa diuji
 * berdiri sendiri. Bentuk payload mengikuti Postman collection resmi Kemenkes
 * (versi 24072026, berisi request DAN response asli yang sudah pernah sukses —
 * bukan cuma template) plus koreksi yang sudah dikonfirmasi lewat $validate:
 * - Task.encounter WAJIB untuk kode "electronic-sign-doc" (satu Task = satu Encounter,
 *   sesuai desain modul ini). Ada varian resmi "electronic-sign-doc-out" (Bulk) yang
 *   membolehkan multi-encounter TAPI harus meniadakan Task.encounter sama sekali —
 *   TIDAK dipakai di sini karena desain SatuSehatKirimTTE.java selalu group-by-no_rawat.
 * - Task.input[] mengulang "type" di tiap elemen array.
 * - Provenance placeholder WAJIB punya activity (CREATE), agent[].type (author +
 *   custodian), dan entity[] — dikonfirmasi ulang 2026-08-02 dari 2 contoh resmi
 *   (request+response asli, bukan template) di Postman collection: "Provenance -
 *   Placeholder TTE SPRI" dan "Bundle Provenance & Task". Versi sebelumnya di file ini
 *   cuma punya target/recorded/agent(1, tanpa type)/signature — kurang lengkap.
 * - Jalur Bundle transaction (Provenance+Task dalam satu POST ke root) dipakai
 *   karena lebih sederhana dari urutan POST-Provenance-lalu-POST-Task.
 * BELUM PERNAH diuji ke endpoint SatuSehat asli oleh kode ini — ikuti bentuk
 * yang didokumentasikan, tapi verifikasi ulang lewat $validate sebelum dipakai produksi.
 */
public class SatuSehatTTEPayload {

    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Bundle transaction berisi N Provenance (satu per resource yang ditandatangani)
     * dan satu Task yang membungkus semuanya (bulk-by-Encounter).
     *
     * @param uuidTask UUID v4 buat urn:uuid entry Task (juga dipakai membentuk isi QR nanti)
     * @param uuidProv UUID v4 per Provenance, urutan harus sejajar dengan tipeResource/idResource
     * @param tipeResource tipe resource FHIR per dokumen, mis. "DiagnosticReport"
     * @param idResource ID resource FHIR yang sudah terkirim ke SatuSehat, per dokumen
     * @param encounterId ID Encounter SatuSehat (dari satu_sehat_encounter.id_encounter)
     * @param requesterPractitionerId ID Practitioner SatuSehat yang meminta TTE (dokter/petugas pengirim)
     * @param ownerPractitionerId ID Practitioner SatuSehat yang menandatangani (DPJP)
     * @param authoredOnIso timestamp ISO-8601 saat Task dibuat, mis. dari Valid.SetTglJam2 atau sejenis
     * @param custodianOrgId ID Organization SatuSehat RS ini (koneksiDB.IDSATUSEHAT()) — dipakai sebagai
     *                        agent kedua (custodian) di tiap Provenance, sesuai contoh resmi Kemenkes
     */
    public String buildBundleTransaction(String uuidTask, String[] uuidProv, String[] tipeResource, String[] idResource,
            String encounterId, String requesterPractitionerId, String ownerPractitionerId, String authoredOnIso,
            String custodianOrgId) {
        return buildBundleTransaction(uuidTask, uuidProv, tipeResource, idResource,
                encounterId, requesterPractitionerId, ownerPractitionerId, authoredOnIso,
                custodianOrgId, "Penandatanganan Dokumen Elektronik");
    }

    public String buildBundleTransaction(String uuidTask, String[] uuidProv, String[] tipeResource, String[] idResource,
            String encounterId, String requesterPractitionerId, String ownerPractitionerId, String authoredOnIso,
            String custodianOrgId, String documentName) {
        if (uuidProv.length != tipeResource.length || uuidProv.length != idResource.length) {
            throw new IllegalArgumentException("uuidProv, tipeResource, idResource harus sejumlah sama");
        }
        StringBuilder entries = new StringBuilder();
        StringBuilder inputs = new StringBuilder();
        for (int i = 0; i < uuidProv.length; i++) {
            if (i > 0) {
                entries.append(",");
                inputs.append(",");
            }
            String targetRef = tipeResource[i] + "/" + idResource[i];
            entries.append(
                "{" +
                    "\"fullUrl\":\"urn:uuid:" + uuidProv[i] + "\"," +
                    "\"resource\":{" +
                        "\"resourceType\":\"Provenance\"," +
                        "\"target\":[{\"reference\":\"" + targetRef + "\"}]," +
                        "\"recorded\":\"" + authoredOnIso + "\"," +
                        "\"activity\":{\"coding\":[{" +
                            "\"system\":\"http://terminology.hl7.org/CodeSystem/v3-DataOperation\"," +
                            "\"code\":\"CREATE\"," +
                            "\"display\":\"Create Signature Request\"" +
                        "}]}," +
                        "\"agent\":[{" +
                            "\"type\":{\"coding\":[{" +
                                "\"system\":\"http://terminology.hl7.org/CodeSystem/provenance-participant-type\"," +
                                "\"code\":\"author\"," +
                                "\"display\":\"Author\"" +
                            "}]}," +
                            "\"who\":{\"reference\":\"Practitioner/" + ownerPractitionerId + "\"}" +
                        "},{" +
                            "\"type\":{\"coding\":[{" +
                                "\"system\":\"http://terminology.hl7.org/CodeSystem/provenance-participant-type\"," +
                                "\"code\":\"custodian\"," +
                                "\"display\":\"Custodian\"" +
                            "}]}," +
                            "\"who\":{\"reference\":\"Organization/" + custodianOrgId + "\"}" +
                        "}]," +
                        "\"entity\":[{\"role\":\"source\",\"what\":{\"reference\":\"" + targetRef + "\"}}]" +
                    "}," +
                    "\"request\":{\"method\":\"POST\",\"url\":\"Provenance\"}" +
                "}"
            );
            inputs.append(
                "{" +
                    "\"type\":{\"coding\":[{" +
                        "\"system\":\"http://terminology.kemkes.go.id\"," +
                        "\"code\":\"document-provenance\"," +
                        "\"display\":\"Document Provenance\"" +
                    "}]," +
                    "\"text\":\"Dokumen yang akan ditandatangani\"}," +
                    "\"valueReference\":{\"reference\":\"urn:uuid:" + uuidProv[i] + "\"}" +
                "}"
            );
        }
        String docLabel = (documentName == null || documentName.trim().isEmpty())
                ? "Penandatanganan Dokumen Elektronik" : documentName.trim();
        String taskEntry =
            "{" +
                "\"fullUrl\":\"urn:uuid:" + uuidTask + "\"," +
                "\"resource\":{" +
                    "\"resourceType\":\"Task\"," +
                    "\"extension\":[{" +
                        "\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/documentName\"," +
                        "\"valueString\":\"" + escapeJson(docLabel) + "\"" +
                    "}]," +
                    "\"status\":\"requested\"," +
                    "\"intent\":\"order\"," +
                    "\"code\":{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://terminology.kemkes.go.id\"," +
                            "\"code\":\"electronic-sign-doc\"," +
                            "\"display\":\"Penandatanganan dokumen elektronik\"" +
                        "}]," +
                        "\"text\":\"Penandatanganan elektronik dokumen\"" +
                    "}," +
                    "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," +
                    "\"requester\":{\"reference\":\"Practitioner/" + requesterPractitionerId + "\"}," +
                    "\"owner\":{\"reference\":\"Organization/" + custodianOrgId + "\"}," +
                    "\"authoredOn\":\"" + authoredOnIso + "\"," +
                    "\"lastModified\":\"" + authoredOnIso + "\"," +
                    "\"input\":[" + inputs + "]" +
                "}," +
                "\"request\":{\"method\":\"POST\",\"url\":\"Task\"}" +
            "}";
        return "{" +
                "\"resourceType\":\"Bundle\"," +
                "\"type\":\"transaction\"," +
                "\"entry\":[" + entries + "," + taskEntry + "]" +
            "}";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** Wrapper 1-dokumen, dipakai kalau cuma 1 resource yang mau ditandatangani. */
    public String buildBundle(String uuidTask, String uuidProv, String tipeResource, String idResource,
            String encounterId, String requesterPractitionerId, String ownerPractitionerId, String authoredOnIso,
            String custodianOrgId) {
        return buildBundleTransaction(uuidTask, new String[]{uuidProv}, new String[]{tipeResource}, new String[]{idResource},
                encounterId, requesterPractitionerId, ownerPractitionerId, authoredOnIso, custodianOrgId);
    }

    public String buildBundle(String uuidTask, String uuidProv, String tipeResource, String idResource,
            String encounterId, String requesterPractitionerId, String ownerPractitionerId, String authoredOnIso,
            String custodianOrgId, String documentName) {
        return buildBundleTransaction(uuidTask, new String[]{uuidProv}, new String[]{tipeResource}, new String[]{idResource},
                encounterId, requesterPractitionerId, ownerPractitionerId, authoredOnIso, custodianOrgId, documentName);
    }

    /**
     * response.location di Bundle response berbentuk URL absolut, mis.
     * ".../fhir-r4/v1/Provenance/{id}/_history/{versi}" — ambil ID-nya lewat
     * penggal "/{resourceType}/" karena bentuknya bukan relatif "ResourceType/{id}".
     */
    public String idFromLocation(String location, String resourceType) {
        if (location == null) {
            return "";
        }
        String marker = "/" + resourceType + "/";
        int idx = location.indexOf(marker);
        if (idx == -1) {
            return "";
        }
        String rest = location.substring(idx + marker.length());
        int slash = rest.indexOf('/');
        return slash == -1 ? rest : rest.substring(0, slash);
    }

    /** Isi QR: "Task/{TaskUUID}/{epochDetikUTC}" — string polos, bukan JWT/URL applink. */
    public String qrContent(String taskId, long epochSeconds) {
        return "Task/" + taskId + "/" + epochSeconds;
    }

    /** Status dari resource Task: requested, in-progress, completed, rejected, cancelled, dll. */
    public String statusTask(String taskJson) {
        try {
            JsonNode root = mapper.readTree(taskJson);
            return root.path("status").asText();
        } catch (Exception e) {
            return "";
        }
    }

    /** Provenance dianggap sudah ditandatangani kalau signature[] terisi (platform tidak mengirim array kosong). */
    public boolean sudahDitandatangani(String provenanceJson) {
        try {
            JsonNode root = mapper.readTree(provenanceJson);
            JsonNode signature = root.path("signature");
            return signature.isArray() && signature.size() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** ID dari entry pertama Bundle response yang location-nya mengandung resourceType tertentu, berurutan sesuai request. */
    public String[] idBerurutan(String bundleResponseJson, String resourceType) {
        try {
            JsonNode root = mapper.readTree(bundleResponseJson);
            JsonNode entry = root.path("entry");
            java.util.List<String> ids = new java.util.ArrayList<>();
            for (JsonNode e : entry) {
                String location = e.path("response").path("location").asText();
                if (location.contains("/" + resourceType + "/")) {
                    ids.add(idFromLocation(location, resourceType));
                }
            }
            return ids.toArray(new String[0]);
        } catch (Exception e) {
            return new String[0];
        }
    }
}
