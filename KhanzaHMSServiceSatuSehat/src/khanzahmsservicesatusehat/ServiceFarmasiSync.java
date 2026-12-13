package khanzahmsservicesatusehat;

import com.fasterxml.jackson.databind.JsonNode;
import fungsi.ImunisasiLotFarmasi;
import fungsi.koneksiDB;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinkronisasi modul Farmasi & Imunisasi SATUSEHAT:
 * - Master Medication (PUT update & POST baru)
 * - Immunization / Vaksin (riwayat_imunisasi + detail_pemberian_obat Ralan/Ranap + Lot & Exp Rule 10307)
 * - MedicationRequest (Non-Racikan & Racikan Ralan/Ranap, perbaikan id_medication)
 * - MedicationDispense (Ralan & Ranap, depo coalesce & lookup authorizingPrescription)
 * - MedicationAdministration (Jadwal Pemberian Obat pemberian_obat + pelaksana_pemberian_obat)
 * - MedicationStatement (Non-Racikan & Racikan Ralan/Ranap, perbaikan id_medication)
 * - Obat Kronis / PRB & DocumentReference Resep Pulang
 */
public class ServiceFarmasiSync {
    private final SatuSehatSyncContext ctx;

    public ServiceFarmasiSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        syncMasterMedication(true);
        syncVaksin(tgl1, tgl2);
        syncMedicationRequest(tgl1, tgl2);
        syncMedicationStatement(tgl1, tgl2);
        syncMedicationDispense(tgl1, tgl2);
        syncMedicationAdministration(tgl1, tgl2);
        syncObatKronis(tgl1, tgl2);
        syncResepPulang(tgl1, tgl2);
    }

    public void syncMasterMedication() {
        syncMasterMedication(true);
    }

    public void syncMasterMedication(boolean onlyMissing) {
        String sql =
            "select satu_sehat_mapping_obat.obat_code, satu_sehat_mapping_obat.obat_system, databarang.status, " +
            "satu_sehat_mapping_obat.kode_brng, satu_sehat_mapping_obat.obat_display, satu_sehat_mapping_obat.form_code, " +
            "satu_sehat_mapping_obat.form_system, satu_sehat_mapping_obat.form_display, ifnull(satu_sehat_medication.id_medication,'') as id_medication " +
            "from satu_sehat_mapping_obat inner join databarang on satu_sehat_mapping_obat.kode_brng=databarang.kode_brng " +
            "left join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
            (onlyMissing ? "where ifnull(satu_sehat_medication.id_medication,'')='' " : "") +
            "order by satu_sehat_mapping_obat.obat_display";

        int created = 0;
        int updated = 0;
        int skipped = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                String kodeBrng = SatuSehatSyncContext.safe(rs.getString("kode_brng"));
                String obatCode = SatuSehatSyncContext.safe(rs.getString("obat_code"));
                String obatSystem = SatuSehatSyncContext.safe(rs.getString("obat_system"));
                String obatDisplay = SatuSehatSyncContext.safe(rs.getString("obat_display"));
                String formCode = SatuSehatSyncContext.safe(rs.getString("form_code"));
                String formSystem = SatuSehatSyncContext.safe(rs.getString("form_system"));
                String formDisplay = SatuSehatSyncContext.safe(rs.getString("form_display"));
                String status = "1".equals(SatuSehatSyncContext.safe(rs.getString("status"))) ? "active" : "inactive";

                if (obatCode.isEmpty() || obatSystem.isEmpty() || formCode.isEmpty()) {
                    skipped++;
                    continue;
                }

                String json = buildMedicationPayload(
                    idMed, kodeBrng, obatCode, obatSystem, obatDisplay,
                    formCode, formSystem, formDisplay, status, "", ""
                );

                if (idMed.isEmpty()) {
                    String newId = ctx.postForId("/Medication", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medication", "?,?", "Obat/Alkes", 2, new String[]{ kodeBrng, newId });
                        created++;
                    } else {
                        skipped++;
                    }
                    sleepQuietly(200L);
                } else if (!onlyMissing) {
                    String updId = ctx.putForId("/Medication/" + idMed, json);
                    if (!updId.isEmpty()) updated++; else skipped++;
                    sleepQuietly(200L);
                }
            }
            if (created > 0 || updated > 0 || skipped > 0 || !onlyMissing) {
                ctx.log("[MasterMedication] Selesai: " + created + " baru, " + updated + " diperbarui, " + skipped + " dilewati.");
            }
        } catch (Exception e) {
            ctx.log("[MasterMedication] Error: " + e.getMessage());
        }

        syncMedicationBatch(onlyMissing);
    }

    public void syncMedicationBatch(boolean onlyMissing) {
        if (!hasTable("satu_sehat_medication_batch")) {
            ctx.log("[MedicationBatch] Tabel satu_sehat_medication_batch belum ada. Jalankan patch_satu_sehat_medication_batch.sql.");
            return;
        }
        String sql =
            "select m.obat_code, m.obat_system, d.status, m.kode_brng, m.obat_display, " +
            "m.form_code, m.form_system, m.form_display, db.no_batch, db.no_faktur, " +
            "ifnull(date_format(db.tgl_kadaluarsa,'%Y-%m-%d'),'') as tgl_kadaluarsa, " +
            "ifnull(smb.id_medication,'') as id_medication " +
            "from data_batch db " +
            "inner join satu_sehat_mapping_obat m on m.kode_brng=db.kode_brng " +
            "inner join databarang d on d.kode_brng=db.kode_brng " +
            "left join satu_sehat_medication_batch smb on smb.kode_brng=db.kode_brng " +
            "and smb.no_batch=db.no_batch and smb.no_faktur=db.no_faktur " +
            "where trim(db.no_batch)<>'' " +
            (onlyMissing ? "and ifnull(smb.id_medication,'')='' " : "") +
            "order by db.tgl_beli desc, m.kode_brng";

        int created = 0;
        int updated = 0;
        int skipped = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                String kodeBrng = SatuSehatSyncContext.safe(rs.getString("kode_brng"));
                String obatCode = SatuSehatSyncContext.safe(rs.getString("obat_code"));
                String obatSystem = SatuSehatSyncContext.safe(rs.getString("obat_system"));
                String obatDisplay = SatuSehatSyncContext.safe(rs.getString("obat_display"));
                String formCode = SatuSehatSyncContext.safe(rs.getString("form_code"));
                String formSystem = SatuSehatSyncContext.safe(rs.getString("form_system"));
                String formDisplay = SatuSehatSyncContext.safe(rs.getString("form_display"));
                String status = "1".equals(SatuSehatSyncContext.safe(rs.getString("status"))) ? "active" : "inactive";
                String noBatch = SatuSehatSyncContext.safe(rs.getString("no_batch"));
                String noFaktur = SatuSehatSyncContext.safe(rs.getString("no_faktur"));
                String tglKadaluarsa = SatuSehatSyncContext.safe(rs.getString("tgl_kadaluarsa"));

                if (obatCode.isEmpty() || obatSystem.isEmpty() || formCode.isEmpty() || noBatch.isEmpty()) {
                    skipped++;
                    continue;
                }

                String identifierVal = kodeBrng + "-" + noBatch + (noFaktur.isEmpty() ? "" : "-" + noFaktur);
                String json = buildMedicationPayload(
                    idMed, identifierVal, obatCode, obatSystem, obatDisplay,
                    formCode, formSystem, formDisplay, status, noBatch, tglKadaluarsa
                );

                if (idMed.isEmpty()) {
                    String newId = ctx.postForId("/Medication", json);
                    if (!newId.isEmpty()) {
                        simpanMedicationBatch(kodeBrng, noBatch, noFaktur, tglKadaluarsa, newId);
                        created++;
                    } else {
                        skipped++;
                    }
                    sleepQuietly(200L);
                } else if (!onlyMissing) {
                    String updId = ctx.putForId("/Medication/" + idMed, json);
                    if (!updId.isEmpty()) {
                        simpanMedicationBatch(kodeBrng, noBatch, noFaktur, tglKadaluarsa, updId);
                        updated++;
                    } else {
                        skipped++;
                    }
                    sleepQuietly(200L);
                }
            }
            if (created > 0 || updated > 0 || skipped > 0 || !onlyMissing) {
                ctx.log("[MedicationBatch] Selesai: " + created + " baru, " + updated + " diperbarui, " + skipped + " dilewati.");
            }
        } catch (Exception e) {
            ctx.log("[MedicationBatch] Error: " + e.getMessage());
        }
    }

    private String buildMedicationPayload(String idMed, String identifierVal, String obatCode, String obatSystem,
            String obatDisplay, String formCode, String formSystem, String formDisplay,
            String status, String noBatch, String tglKadaluarsa) {
        String idPart = idMed.isEmpty() ? "" : "\"id\": \"" + ctx.esc(idMed) + "\",";
        String batchPart = "";
        if (!noBatch.isEmpty()) {
            String expPart = (!tglKadaluarsa.isEmpty() && !tglKadaluarsa.startsWith("0000") && tglKadaluarsa.compareTo("1900-01-01") > 0)
                    ? ", \"expirationDate\": \"" + ctx.esc(tglKadaluarsa) + "\""
                    : "";
            batchPart = "\"batch\": {\"lotNumber\": \"" + ctx.esc(noBatch) + "\"" + expPart + "},";
        }
        return "{" +
            "\"resourceType\": \"Medication\"," +
            idPart +
            "\"meta\": {\"profile\": [\"https://fhir.kemkes.go.id/r4/StructureDefinition/Medication\"]}," +
            "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/medication/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(identifierVal) + "\"}]," +
            "\"code\": {\"coding\": [{\"system\": \"" + ctx.esc(obatSystem) + "\", \"code\": \"" + ctx.esc(obatCode) + "\", \"display\": \"" + ctx.esc(obatDisplay) + "\"}]}," +
            "\"status\": \"" + ctx.esc(status) + "\"," +
            "\"form\": {\"coding\": [{\"system\": \"" + ctx.esc(formSystem) + "\", \"code\": \"" + ctx.esc(formCode) + "\", \"display\": \"" + ctx.esc(formDisplay) + "\"}]}," +
            batchPart +
            "\"extension\": [{\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/MedicationType\", \"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/medication-type\", \"code\": \"NC\", \"display\": \"Non-compound\"}]}}]" +
        "}";
    }

    private void simpanMedicationBatch(String kodeBrng, String noBatch, String noFaktur, String tglKadaluarsa, String idMedication) {
        String sql =
            "insert into satu_sehat_medication_batch (kode_brng, no_batch, no_faktur, tgl_kadaluarsa, id_medication, tgl_kirim) " +
            "values (?,?,?,?,?,now()) " +
            "on duplicate key update tgl_kadaluarsa=values(tgl_kadaluarsa), id_medication=values(id_medication), tgl_kirim=now()";
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(sql)) {
            pst.setString(1, kodeBrng);
            pst.setString(2, noBatch);
            pst.setString(3, noFaktur);
            if (!tglKadaluarsa.isEmpty() && !tglKadaluarsa.startsWith("0000") && tglKadaluarsa.compareTo("1900-01-01") > 0) {
                pst.setString(4, tglKadaluarsa);
            } else {
                pst.setNull(4, java.sql.Types.DATE);
            }
            pst.setString(5, idMedication);
            pst.executeUpdate();
        } catch (Exception e) {
            ctx.log("[MedicationBatch] Gagal simpan DB lokal (" + kodeBrng + "/" + noBatch + "): " + e.getMessage());
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    // =========================================================================
    // 1. IMMUNIZATION / VAKSIN
    // =========================================================================

    private void syncVaksin(String tgl1, String tgl2) {
        boolean hasIdImmunizationCol = hasTableColumn("riwayat_imunisasi", "id_immunization");
        boolean hasSumberCol = hasTableColumn("riwayat_imunisasi", "sumber");
        boolean hasMasterVaksinCols = hasTableColumn("master_imunisasi", "vaksin_code")
                && hasTableColumn("master_imunisasi", "vaksin_system")
                && hasTableColumn("master_imunisasi", "vaksin_display");

        Map<String, String> cacheKadaluarsa = new HashMap<>();
        Set<String> seenKeys = new HashSet<>();

        syncVaksinDariPemberianObat(tgl1, tgl2, false, cacheKadaluarsa, seenKeys);
        syncVaksinDariPemberianObat(tgl1, tgl2, true, cacheKadaluarsa, seenKeys);
        syncVaksinDariRiwayat(tgl1, tgl2, hasIdImmunizationCol, hasSumberCol, hasMasterVaksinCols, cacheKadaluarsa, seenKeys);
    }

    private void syncVaksinDariPemberianObat(String tgl1, String tgl2, boolean isRanap,
            Map<String, String> cacheKadaluarsa, Set<String> seenKeys) {
        String joinUnit = isRanap
                ? "inner join kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat "
                : "left join mutasi_berkas on mutasi_berkas.no_rawat=reg_periksa.no_rawat ";
        String whereTgl = isRanap
                ? "where detail_pemberian_obat.no_batch<>'' and (kamar_inap.tgl_keluar between ? and ? or detail_pemberian_obat.tgl_perawatan between ? and ?) "
                : "where reg_periksa.status_lanjut='Ralan' and detail_pemberian_obat.no_batch<>'' and (date_format(mutasi_berkas.kembali,'%Y-%m-%d') between ? and ? or detail_pemberian_obat.tgl_perawatan between ? and ?) ";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
            "satu_sehat_mapping_vaksin.vaksin_code, satu_sehat_mapping_vaksin.vaksin_system, " +
            "satu_sehat_mapping_vaksin.kode_brng, satu_sehat_mapping_vaksin.vaksin_display, " +
            "satu_sehat_mapping_vaksin.route_code, satu_sehat_mapping_vaksin.route_system, satu_sehat_mapping_vaksin.route_display, " +
            "satu_sehat_mapping_vaksin.dose_quantity_code, satu_sehat_mapping_vaksin.dose_quantity_system, satu_sehat_mapping_vaksin.dose_quantity_unit, " +
            "detail_pemberian_obat.no_batch, detail_pemberian_obat.no_faktur, detail_pemberian_obat.tgl_perawatan, detail_pemberian_obat.jam, " +
            "detail_pemberian_obat.jml, ifnull(aturan_pakai.aturan,'') as aturan, " +
            "ifnull(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,'') as id_lokasi_ralan, " +
            "ifnull(poliklinik.nm_poli,'Poliklinik') as nm_poli, " +
            "reg_periksa.kd_dokter, ifnull(pegawai.nama,'') as nm_dokter, ifnull(pegawai.no_ktp,'') as ktppraktisi, " +
            "ifnull(satu_sehat_immunization.id_immunization,'') as id_immunization, " +
            "ifnull(ibupasien.no_ktp,'') as no_ktp_ibu " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=reg_periksa.no_rawat " +
            "inner join satu_sehat_mapping_vaksin on satu_sehat_mapping_vaksin.kode_brng=detail_pemberian_obat.kode_brng " +
            "left join aturan_pakai on aturan_pakai.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and aturan_pakai.jam=detail_pemberian_obat.jam " +
            "and aturan_pakai.no_rawat=detail_pemberian_obat.no_rawat and aturan_pakai.kode_brng=detail_pemberian_obat.kode_brng " +
            "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli " +
            "left join poliklinik on poliklinik.kd_poli=reg_periksa.kd_poli " +
            "left join pegawai on reg_periksa.kd_dokter=pegawai.nik " +
            joinUnit +
            "left join satu_sehat_immunization on satu_sehat_immunization.no_rawat=detail_pemberian_obat.no_rawat " +
            "and satu_sehat_immunization.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and satu_sehat_immunization.jam=detail_pemberian_obat.jam " +
            "and satu_sehat_immunization.kode_brng=detail_pemberian_obat.kode_brng and satu_sehat_immunization.no_batch=detail_pemberian_obat.no_batch " +
            "and satu_sehat_immunization.no_faktur=detail_pemberian_obat.no_faktur " +
            "left join (select no_rawat, no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=reg_periksa.no_rawat " +
            "left join pasien as ibupasien on ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu " +
            whereTgl +
            "and ifnull(satu_sehat_immunization.id_immunization,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String noBatch = SatuSehatSyncContext.safe(rs.getString("no_batch"));
                    String kodeBrng = SatuSehatSyncContext.safe(rs.getString("kode_brng"));
                    String noFaktur = SatuSehatSyncContext.safe(rs.getString("no_faktur"));
                    String vaksinCode = SatuSehatSyncContext.safe(rs.getString("vaksin_code"));
                    String vaksinSystem = SatuSehatSyncContext.safe(rs.getString("vaksin_system"));

                    if (!noBatch.isEmpty()) {
                        seenKeys.add(noRawat + "|LOT|" + noBatch.toLowerCase(Locale.ROOT));
                    }
                    if (!vaksinCode.isEmpty()) {
                        seenKeys.add(noRawat + "|VAK|" + vaksinCode);
                    }

                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idLokasi = SatuSehatSyncContext.safe(rs.getString("id_lokasi_ralan"));
                    if (idEnc.isEmpty() || vaksinCode.isEmpty() || vaksinSystem.isEmpty() || noBatch.isEmpty() || idLokasi.isEmpty()) {
                        continue;
                    }

                    String keyExp = noBatch + "|" + kodeBrng + "|" + noFaktur + "|" + noRawat;
                    String tglKadaluarsa = cacheKadaluarsa.get(keyExp);
                    if (tglKadaluarsa == null) {
                        tglKadaluarsa = cariTanggalKadaluarsa(noBatch, kodeBrng, noFaktur, noRawat);
                        cacheKadaluarsa.put(keyExp, tglKadaluarsa);
                    }
                    String tglPerawatan = SatuSehatSyncContext.safe(rs.getString("tgl_perawatan"));
                    String jam = SatuSehatSyncContext.safe(rs.getString("jam"));
                    LocalDate expDate = parseTanggal(tglKadaluarsa);
                    LocalDate occDate = parseTanggal(tglPerawatan);
                    if (expDate == null || occDate == null || !expDate.isAfter(occDate)) {
                        continue;
                    }

                    String idPasien = resolveVaksinPatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"), rs.getString("no_ktp_ibu"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String isoOcc = ctx.clampIsoDateTime(tglPerawatan, jam);
                    String jmlVal = formatPositiveNumber(rs.getString("jml"), "1");
                    int doseNo = getDoseNumberPositiveInt(rs.getString("aturan"));

                    String json = buildImmunizationJson(
                        vaksinSystem, vaksinCode, rs.getString("vaksin_display"),
                        idPasien, idEnc, isoOcc, expDate.toString(),
                        idLokasi, rs.getString("nm_poli"), noBatch,
                        rs.getString("route_system"), rs.getString("route_code"), rs.getString("route_display"),
                        jmlVal, rs.getString("dose_quantity_unit"), rs.getString("dose_quantity_system"), rs.getString("dose_quantity_code"),
                        idDokter, doseNo
                    );

                    String newId = ctx.postForId("/Immunization", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_immunization", "?,?,?,?,?,?,?", "Imunisasi/Vaksin", 7, new String[]{
                            noRawat, tglPerawatan, jam, kodeBrng, noBatch, noFaktur, newId
                        });
                        ctx.log("[Immunization-Obat] Terkirim " + noRawat + " (" + kodeBrng + ") -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Immunization-Obat] Error: " + e.getMessage());
        }
    }

    private void syncVaksinDariRiwayat(String tgl1, String tgl2, boolean hasIdImmunizationCol, boolean hasSumberCol, boolean hasMasterVaksinCols,
            Map<String, String> cacheKadaluarsa, Set<String> seenKeys) {
        List<String[]> daftarMappingVaksin = loadDaftarMappingVaksin();
        Map<String, String[]> cacheMappingVaksin = new HashMap<>();

        String selectIdImm = hasIdImmunizationCol ? "ifnull(ri.id_immunization,'') as id_immunization," : "'' as id_immunization,";
        String selectMaster = hasMasterVaksinCols
                ? "ifnull(mi.vaksin_code,'') as mi_vaksin_code, ifnull(mi.vaksin_system,'') as mi_vaksin_system, ifnull(mi.vaksin_display,'') as mi_vaksin_display,"
                : "'' as mi_vaksin_code, '' as mi_vaksin_system, '' as mi_vaksin_display,";

        String sql =
            "select ri.no_rawat, ri.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
            "ri.kode_imunisasi, ifnull(mi.nama_imunisasi,'') as nama_imunisasi, " +
            "ifnull(mi.rute_default,'') as rute_default, ifnull(mi.dosis_volume_default,'') as dosis_volume_default, " +
            "ifnull(mi.dosis_satuan_default,'') as dosis_satuan_default, " +
            selectMaster +
            "ifnull(ri.no_imunisasi,1) as no_imunisasi, ri.tgl_imunisasi, ri.jam_imunisasi, " +
            "ifnull(ri.dosis_volume,'') as dosis_volume, ifnull(ri.dosis_satuan,'') as dosis_satuan, ifnull(ri.rute,'') as rute, " +
            "ifnull(ri.no_lot,'') as no_lot, ifnull(date_format(ri.tgl_expired,'%Y-%m-%d'),'') as tgl_expired, " +
            "ifnull(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,'') as id_lokasi_satusehat, ifnull(poliklinik.nm_poli,'Poliklinik') as nm_poli, " +
            "coalesce(nullif(ri.kd_dokter,''), reg_periksa.kd_dokter, '') as kd_dokter, " +
            "coalesce(nullif(p_ri.no_ktp,''), nullif(p_reg.no_ktp,''), '') as ktppraktisi, " +
            selectIdImm +
            "ifnull(ri.status_kirim,0) as status_kirim, ifnull(ibupasien.no_ktp,'') as no_ktp_ibu " +
            "from riwayat_imunisasi ri " +
            "inner join pasien on ri.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join reg_periksa on reg_periksa.no_rawat=ri.no_rawat " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=ri.no_rawat " +
            "left join master_imunisasi mi on mi.kode_imunisasi=ri.kode_imunisasi " +
            "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli " +
            "left join poliklinik on poliklinik.kd_poli=reg_periksa.kd_poli " +
            "left join pegawai as p_ri on p_ri.nik=ri.kd_dokter " +
            "left join pegawai as p_reg on p_reg.nik=reg_periksa.kd_dokter " +
            "left join (select no_rawat, no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=ri.no_rawat " +
            "left join pasien as ibupasien on ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu " +
            "where ri.tgl_imunisasi between ? and ? and ifnull(ri.status_kirim,0)=0 " +
            (hasSumberCol ? "and ifnull(ri.sumber,'TINDAKAN')='TINDAKAN' " : "") +
            (hasIdImmunizationCol ? "and ifnull(ri.id_immunization,'')='' " : "");

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = SatuSehatSyncContext.safe(rs.getString("no_rawat"));
                    String noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                    String kodeImunisasi = SatuSehatSyncContext.safe(rs.getString("kode_imunisasi"));
                    String namaImunisasi = SatuSehatSyncContext.safe(rs.getString("nama_imunisasi"));
                    String idEnc = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idLokasi = SatuSehatSyncContext.safe(rs.getString("id_lokasi_satusehat"));
                    if (idEnc.isEmpty() || idLokasi.isEmpty()) continue;

                    String noLot = SatuSehatSyncContext.safe(rs.getString("no_lot"));
                    String tglExpFarmasi = "";
                    if (noLot.isEmpty()) {
                        ImunisasiLotFarmasi.Hasil lotFarmasi = ImunisasiLotFarmasi.cari(ctx.getConnection(), noRawat, namaImunisasi);
                        if (lotFarmasi != null && lotFarmasi.noBatch != null && !lotFarmasi.noBatch.trim().isEmpty()) {
                            noLot = lotFarmasi.noBatch.trim();
                            tglExpFarmasi = SatuSehatSyncContext.safe(lotFarmasi.tglKadaluarsa);
                        }
                    }
                    if (noLot.isEmpty()) continue;

                    String[] mapVaksin = cacheMappingVaksin.get(kodeImunisasi);
                    if (mapVaksin == null) {
                        mapVaksin = cariMappingVaksinDariImunisasi(namaImunisasi, daftarMappingVaksin);
                        cacheMappingVaksin.put(kodeImunisasi, mapVaksin);
                    }
                    String vaksinCode = !SatuSehatSyncContext.safe(rs.getString("mi_vaksin_code")).isEmpty() ? SatuSehatSyncContext.safe(rs.getString("mi_vaksin_code")) : mapVaksin[0];
                    String vaksinSystem = !SatuSehatSyncContext.safe(rs.getString("mi_vaksin_system")).isEmpty() ? SatuSehatSyncContext.safe(rs.getString("mi_vaksin_system")) : mapVaksin[1];
                    String vaksinDisplay = !SatuSehatSyncContext.safe(rs.getString("mi_vaksin_display")).isEmpty()
                            ? SatuSehatSyncContext.safe(rs.getString("mi_vaksin_display"))
                            : (!mapVaksin[2].isEmpty() ? mapVaksin[2] : namaImunisasi);

                    if (vaksinCode.isEmpty() || vaksinSystem.isEmpty()) continue;
                    if (seenKeys.contains(noRawat + "|LOT|" + noLot.toLowerCase(Locale.ROOT)) || seenKeys.contains(noRawat + "|VAK|" + vaksinCode)) {
                        continue;
                    }

                    String tglImun = SatuSehatSyncContext.safe(rs.getString("tgl_imunisasi"));
                    String jamImun = SatuSehatSyncContext.safe(rs.getString("jam_imunisasi"));
                    String tglKadaluarsa = "";
                    LocalDate parsedExp = parseTanggal(rs.getString("tgl_expired"));
                    if (parsedExp != null) {
                        tglKadaluarsa = parsedExp.toString();
                    } else if (parseTanggal(tglExpFarmasi) != null) {
                        tglKadaluarsa = parseTanggal(tglExpFarmasi).toString();
                    } else {
                        String keyKad = noLot + "|" + kodeImunisasi + "||" + noRawat;
                        tglKadaluarsa = cacheKadaluarsa.get(keyKad);
                        if (tglKadaluarsa == null) {
                            tglKadaluarsa = cariTanggalKadaluarsa(noLot, "", "", noRawat);
                            cacheKadaluarsa.put(keyKad, tglKadaluarsa);
                        }
                    }
                    LocalDate expDate = parseTanggal(tglKadaluarsa);
                    LocalDate occDate = parseTanggal(tglImun);
                    if (expDate == null || occDate == null || !expDate.isAfter(occDate)) {
                        continue;
                    }

                    String idPasien = resolveVaksinPatient(noRawat, noRm, rs.getString("no_ktp"), rs.getString("nm_pasien"), rs.getString("no_ktp_ibu"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String ruteRaw = SatuSehatSyncContext.safe(rs.getString("rute"));
                    if (ruteRaw.isEmpty()) ruteRaw = SatuSehatSyncContext.safe(rs.getString("rute_default"));
                    String satuanRaw = SatuSehatSyncContext.safe(rs.getString("dosis_satuan"));
                    if (satuanRaw.isEmpty()) satuanRaw = SatuSehatSyncContext.safe(rs.getString("dosis_satuan_default"));
                    String dosisVol = SatuSehatSyncContext.safe(rs.getString("dosis_volume"));
                    if (dosisVol.isEmpty()) dosisVol = SatuSehatSyncContext.safe(rs.getString("dosis_volume_default"));
                    dosisVol = formatPositiveNumber(dosisVol, "1");

                    String[] routeInfo = mapRouteImunisasi(ruteRaw, mapVaksin[3], mapVaksin[4], mapVaksin[5]);
                    String[] doseInfo = mapDoseImunisasi(satuanRaw, mapVaksin[6], mapVaksin[7], mapVaksin[8]);
                    int noImunisasi = rs.getInt("no_imunisasi");
                    if (noImunisasi <= 0) noImunisasi = 1;

                    String isoOcc = ctx.clampIsoDateTime(tglImun, jamImun);
                    String json = buildImmunizationJson(
                        vaksinSystem, vaksinCode, vaksinDisplay,
                        idPasien, idEnc, isoOcc, expDate.toString(),
                        idLokasi, rs.getString("nm_poli"), noLot,
                        routeInfo[1], routeInfo[0], routeInfo[2],
                        dosisVol, doseInfo[2], doseInfo[1], doseInfo[0],
                        idDokter, noImunisasi
                    );

                    String newId = ctx.postForId("/Immunization", json);
                    if (!newId.isEmpty()) {
                        simpanStatusKirimImunisasi(noRm, kodeImunisasi, noImunisasi, newId, hasIdImmunizationCol);
                        ctx.log("[Immunization-Riwayat] Terkirim " + noRawat + " (" + kodeImunisasi + ") -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Immunization-Riwayat] Error: " + e.getMessage());
        }
    }

    private String resolveVaksinPatient(String noRawat, String noRm, String nikPasien, String nmPasien, String nikIbu) {
        String id = ctx.resolvePatient(noRawat, noRm, nikPasien, nmPasien);
        if (id.isEmpty() && nikIbu != null && !nikIbu.trim().isEmpty()) {
            id = SatuSehatSyncContext.safe(ctx.cekNik.tampilIDPasienByNikIbu(nikIbu.trim()));
        }
        return id;
    }

    private String buildImmunizationJson(String vaksinSystem, String vaksinCode, String vaksinDisplay,
            String idPasien, String idEncounter, String occurrenceIso, String expirationDate,
            String idLokasi, String nmLokasi, String noLot,
            String routeSystem, String routeCode, String routeDisplay,
            String doseValue, String doseUnit, String doseSystem, String doseCode,
            String idDokter, int doseNumber) {
        return "{" +
            "\"resourceType\": \"Immunization\"," +
            "\"status\": \"completed\"," +
            "\"vaccineCode\": {\"coding\": [{\"system\": \"" + ctx.esc(vaksinSystem) + "\", \"code\": \"" + ctx.esc(vaksinCode) + "\", \"display\": \"" + ctx.esc(vaksinDisplay) + "\"}]}," +
            "\"patient\": {\"reference\": \"Patient/" + idPasien + "\"}," +
            "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
            "\"occurrenceDateTime\": \"" + occurrenceIso + "\"," +
            "\"expirationDate\": \"" + expirationDate + "\"," +
            "\"recorded\": \"" + occurrenceIso + "\"," +
            "\"primarySource\": true," +
            "\"location\": {\"reference\": \"Location/" + ctx.esc(idLokasi) + "\", \"display\": \"" + ctx.esc(nmLokasi) + "\"}," +
            "\"lotNumber\": \"" + ctx.esc(noLot) + "\"," +
            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(routeSystem) + "\", \"code\": \"" + ctx.esc(routeCode) + "\", \"display\": \"" + ctx.esc(routeDisplay) + "\"}]}," +
            "\"doseQuantity\": {\"value\": " + doseValue + ", \"unit\": \"" + ctx.esc(doseUnit) + "\", \"system\": \"" + ctx.esc(doseSystem) + "\", \"code\": \"" + ctx.esc(doseCode) + "\"}," +
            "\"performer\": [{\"function\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0443\", \"code\": \"AP\", \"display\": \"Administering Provider\"}]}, \"actor\": {\"reference\": \"Practitioner/" + idDokter + "\"}}]," +
            "\"reasonCode\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/immunization-reason\", \"code\": \"IM-Program\", \"display\": \"Imunisasi Program\"}]}]," +
            "\"protocolApplied\": [{\"doseNumberPositiveInt\": " + doseNumber + "}]" +
        "}";
    }

    private void simpanStatusKirimImunisasi(String noRm, String kodeImunisasi, int noImunisasi, String idImmunization, boolean hasIdImmunizationCol) {
        String sumberFilter = hasTableColumn("riwayat_imunisasi", "sumber") ? " and ifnull(sumber,'TINDAKAN')='TINDAKAN'" : "";
        String sql = hasIdImmunizationCol
                ? "update riwayat_imunisasi set status_kirim=1, id_immunization=? where no_rkm_medis=? and kode_imunisasi=? and no_imunisasi=?" + sumberFilter
                : "update riwayat_imunisasi set status_kirim=1 where no_rkm_medis=? and kode_imunisasi=? and no_imunisasi=?" + sumberFilter;
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(sql)) {
            int idx = 1;
            if (hasIdImmunizationCol) {
                pst.setString(idx++, idImmunization);
            }
            pst.setString(idx++, noRm);
            pst.setString(idx++, kodeImunisasi);
            pst.setInt(idx, noImunisasi);
            pst.executeUpdate();
        } catch (Exception e) {
            ctx.log("[Immunization] Gagal update riwayat_imunisasi: " + e.getMessage());
        }
    }

    // =========================================================================
    // 2. MEDICATION REQUEST (Non-Racikan & Racikan, Ralan/Ranap)
    // =========================================================================

    private void syncMedicationRequest(String tgl1, String tgl2) {
        syncMedicationRequestNonRacikan(tgl1, tgl2);
        syncMedicationRequestRacikan(tgl1, tgl2);
    }

    private void syncMedicationRequestNonRacikan(String tgl1, String tgl2) {
        String sql =
            "select distinct reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "resep_obat.kd_dokter, pegawai.nama, pegawai.no_ktp as ktppraktisi, satu_sehat_encounter.id_encounter, " +
            "resep_dokter.kode_brng, satu_sehat_mapping_obat.obat_display, " +
            "satu_sehat_mapping_obat.route_code, satu_sehat_mapping_obat.route_system, satu_sehat_mapping_obat.route_display, " +
            "satu_sehat_mapping_obat.denominator_code, satu_sehat_mapping_obat.denominator_system, " +
            "resep_obat.tgl_peresepan, resep_obat.jam_peresepan, resep_dokter.jml, satu_sehat_medication.id_medication, " +
            "ifnull(resep_dokter.aturan_pakai,'') as aturan_pakai, resep_dokter.no_resep, " +
            "case when exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat) then 'Ranap' else 'Ralan' end as jenis_rawat " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_obat on reg_periksa.no_rawat=resep_obat.no_rawat " +
            "inner join pegawai on resep_obat.kd_dokter=pegawai.nik " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join resep_dokter on resep_dokter.no_resep=resep_obat.no_resep " +
            "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=resep_dokter.kode_brng " +
            "inner join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_medicationrequest on satu_sehat_medicationrequest.no_resep=resep_dokter.no_resep " +
            "and satu_sehat_medicationrequest.kode_brng=resep_dokter.kode_brng " +
            "where (reg_periksa.tgl_registrasi between ? and ? or resep_obat.tgl_peresepan between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_medicationrequest.id_medicationrequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            ps.setString(5, tgl1); ps.setString(6, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    if (idMed.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    boolean isRanap = "Ranap".equals(rs.getString("jenis_rawat"));
                    String[] signa = parseSigna(rs.getString("aturan_pakai")); // [0]=freq(signa2), [1]=dose(signa1)
                    String authoredOn = ctx.clampIsoDateTime(rs.getString("tgl_peresepan"), rs.getString("jam_peresepan"));
                    String qtyVal = formatPositiveNumber(rs.getString("jml"), "1");
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));

                    String json = "{" +
                        "\"resourceType\": \"MedicationRequest\"," +
                        "\"identifier\": [" +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep) + "\"}," +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription-item/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(kodeBrng) + "\"}" +
                        "]," +
                        "\"status\": \"completed\"," +
                        "\"intent\": \"order\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/medicationrequest-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}]," +
                        "\"medicationReference\": {\"reference\": \"Medication/" + idMed + "\", \"display\": \"" + ctx.esc(truncate(rs.getString("obat_display"), 250)) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"authoredOn\": \"" + authoredOn + "\"," +
                        "\"requester\": {\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}," +
                        "\"dosageInstruction\": [{" +
                            "\"sequence\": 1," +
                            "\"patientInstruction\": \"" + ctx.esc(rs.getString("aturan_pakai")) + "\"," +
                            "\"timing\": {\"repeat\": {\"frequency\": " + signa[0] + ", \"period\": 1, \"periodUnit\": \"d\"}}," +
                            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("route_system")) + "\", \"code\": \"" + ctx.esc(rs.getString("route_code")) + "\", \"display\": \"" + ctx.esc(rs.getString("route_display")) + "\"}]}," +
                            "\"doseAndRate\": [{\"doseQuantity\": {\"value\": " + signa[1] + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}}]" +
                        "}]," +
                        "\"dispenseRequest\": {" +
                            "\"quantity\": {\"value\": " + qtyVal + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}," +
                            "\"performer\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}" +
                        "}" +
                    "}";

                    String newId = ctx.postForId("/MedicationRequest", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medicationrequest", "?,?,?", "Obat/Alkes", 3, new String[]{ noResep, kodeBrng, newId });
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationRequest] Error: " + e.getMessage());
        }
    }

    private void syncMedicationRequestRacikan(String tgl1, String tgl2) {
        String sql =
            "select distinct reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "resep_obat.kd_dokter, pegawai.nama, pegawai.no_ktp as ktppraktisi, satu_sehat_encounter.id_encounter, " +
            "resep_dokter_racikan_detail.kode_brng, satu_sehat_mapping_obat.obat_display, " +
            "satu_sehat_mapping_obat.route_code, satu_sehat_mapping_obat.route_system, satu_sehat_mapping_obat.route_display, " +
            "satu_sehat_mapping_obat.denominator_code, satu_sehat_mapping_obat.denominator_system, " +
            "resep_obat.tgl_peresepan, resep_obat.jam_peresepan, resep_dokter_racikan_detail.jml, satu_sehat_medication.id_medication, " +
            "ifnull(resep_dokter_racikan.aturan_pakai,'') as aturan_pakai, resep_dokter_racikan.no_resep, resep_dokter_racikan_detail.no_racik, " +
            "case when exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat) then 'Ranap' else 'Ralan' end as jenis_rawat " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_obat on reg_periksa.no_rawat=resep_obat.no_rawat " +
            "inner join pegawai on resep_obat.kd_dokter=pegawai.nik " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join resep_dokter_racikan on resep_dokter_racikan.no_resep=resep_obat.no_resep " +
            "inner join resep_dokter_racikan_detail on resep_dokter_racikan_detail.no_resep=resep_dokter_racikan.no_resep and resep_dokter_racikan_detail.no_racik=resep_dokter_racikan.no_racik " +
            "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=resep_dokter_racikan_detail.kode_brng " +
            "inner join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_medicationrequest_racikan on satu_sehat_medicationrequest_racikan.no_resep=resep_dokter_racikan_detail.no_resep " +
            "and satu_sehat_medicationrequest_racikan.kode_brng=resep_dokter_racikan_detail.kode_brng " +
            "and satu_sehat_medicationrequest_racikan.no_racik=resep_dokter_racikan_detail.no_racik " +
            "where (reg_periksa.tgl_registrasi between ? and ? or resep_obat.tgl_peresepan between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_medicationrequest_racikan.id_medicationrequest,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            ps.setString(5, tgl1); ps.setString(6, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    if (idMed.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    String noRacik = rs.getString("no_racik");
                    boolean isRanap = "Ranap".equals(rs.getString("jenis_rawat"));
                    String[] signa = parseSigna(rs.getString("aturan_pakai"));
                    String authoredOn = ctx.clampIsoDateTime(rs.getString("tgl_peresepan"), rs.getString("jam_peresepan"));
                    String qtyVal = formatPositiveNumber(rs.getString("jml"), "1");
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));

                    String json = "{" +
                        "\"resourceType\": \"MedicationRequest\"," +
                        "\"identifier\": [" +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep) + "\"}," +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription-item/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(kodeBrng + "-" + noRacik) + "\"}" +
                        "]," +
                        "\"status\": \"completed\"," +
                        "\"intent\": \"order\"," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/medicationrequest-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}]," +
                        "\"medicationReference\": {\"reference\": \"Medication/" + idMed + "\", \"display\": \"" + ctx.esc(truncate(rs.getString("obat_display"), 250)) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"authoredOn\": \"" + authoredOn + "\"," +
                        "\"requester\": {\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}," +
                        "\"dosageInstruction\": [{" +
                            "\"sequence\": 1," +
                            "\"patientInstruction\": \"" + ctx.esc(rs.getString("aturan_pakai")) + "\"," +
                            "\"timing\": {\"repeat\": {\"frequency\": " + signa[0] + ", \"period\": 1, \"periodUnit\": \"d\"}}," +
                            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("route_system")) + "\", \"code\": \"" + ctx.esc(rs.getString("route_code")) + "\", \"display\": \"" + ctx.esc(rs.getString("route_display")) + "\"}]}," +
                            "\"doseAndRate\": [{\"doseQuantity\": {\"value\": " + signa[1] + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}}]" +
                        "}]," +
                        "\"dispenseRequest\": {" +
                            "\"quantity\": {\"value\": " + qtyVal + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}," +
                            "\"performer\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}" +
                        "}" +
                    "}";

                    String newId = ctx.postForId("/MedicationRequest", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medicationrequest_racikan", "?,?,?,?", "Obat/Alkes", 4, new String[]{
                            noResep, kodeBrng, noRacik, newId
                        });
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationRequest-Racikan] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 3. MEDICATION DISPENSE (Ralan & Ranap dari detail_pemberian_obat)
    // =========================================================================

    private void syncMedicationDispense(String tgl1, String tgl2) {
        syncMedicationDispenseByUnit(tgl1, tgl2, false);
        syncMedicationDispenseByUnit(tgl1, tgl2, true);
    }

    private void syncMedicationDispenseByUnit(String tgl1, String tgl2, boolean isRanap) {
        String locSelect = isRanap
                ? "coalesce(nullif(satu_sehat_mapping_lokasi_depo_farmasi.id_lokasi_satusehat,''), nullif(satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat,''), '') as id_lokasi_satusehat,"
                : "coalesce(nullif(satu_sehat_mapping_lokasi_depo_farmasi.id_lokasi_satusehat,''), nullif(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,''), '') as id_lokasi_satusehat,";
        String locJoin = isRanap
                ? "left join (select no_rawat, max(kd_kamar) as kd_kamar from kamar_inap group by no_rawat) as kamar_terakhir on kamar_terakhir.no_rawat=reg_periksa.no_rawat " +
                  "left join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_terakhir.kd_kamar "
                : "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli ";
        String statusWhere = isRanap
                ? "where (detail_pemberian_obat.status='Ranap' or (detail_pemberian_obat.status is null and reg_periksa.status_lanjut='Ranap')) "
                : "where (detail_pemberian_obat.status='Ralan' or (detail_pemberian_obat.status is null and reg_periksa.status_lanjut='Ralan')) ";
        boolean hasBatchTable = hasTable("satu_sehat_medication_batch");
        String medSelect = hasBatchTable
                ? "coalesce(nullif(satu_sehat_medication_batch.id_medication,''), nullif(satu_sehat_medication.id_medication,''), '') as id_medication, "
                : "ifnull(satu_sehat_medication.id_medication,'') as id_medication, ";
        String medBatchJoin = hasBatchTable
                ? "left join satu_sehat_medication_batch on satu_sehat_medication_batch.kode_brng=detail_pemberian_obat.kode_brng " +
                  "and satu_sehat_medication_batch.no_batch=detail_pemberian_obat.no_batch " +
                  "and satu_sehat_medication_batch.no_faktur=detail_pemberian_obat.no_faktur "
                : "";

        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "resep_obat.kd_dokter, pegawai.nama, pegawai.no_ktp as ktppraktisi, satu_sehat_encounter.id_encounter, " +
            "detail_pemberian_obat.kode_brng, ifnull(satu_sehat_mapping_obat.obat_display,'') as obat_display, " +
            "ifnull(satu_sehat_mapping_obat.route_code,'') as route_code, ifnull(satu_sehat_mapping_obat.route_system,'') as route_system, " +
            "ifnull(satu_sehat_mapping_obat.route_display,'') as route_display, " +
            "ifnull(satu_sehat_mapping_obat.denominator_code,'') as denominator_code, ifnull(satu_sehat_mapping_obat.denominator_system,'') as denominator_system, " +
            "resep_obat.tgl_peresepan, resep_obat.jam_peresepan, detail_pemberian_obat.jml, " +
            medSelect +
            "ifnull(aturan_pakai.aturan,'') as aturan, resep_obat.no_resep, " +
            "detail_pemberian_obat.no_batch, detail_pemberian_obat.no_faktur, detail_pemberian_obat.tgl_perawatan, detail_pemberian_obat.jam, " +
            locSelect +
            "ifnull(bangsal.nm_bangsal,'Depo Farmasi') as nm_bangsal " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_obat on reg_periksa.no_rawat=resep_obat.no_rawat " +
            "inner join pegawai on resep_obat.kd_dokter=pegawai.nik " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=resep_obat.no_rawat " +
            "left join aturan_pakai on detail_pemberian_obat.no_rawat=aturan_pakai.no_rawat and detail_pemberian_obat.kode_brng=aturan_pakai.kode_brng " +
            "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=detail_pemberian_obat.kode_brng " +
            medBatchJoin +
            "left join satu_sehat_medication on satu_sehat_medication.kode_brng=detail_pemberian_obat.kode_brng " +
            "left join bangsal on bangsal.kd_bangsal=detail_pemberian_obat.kd_bangsal " +
            "left join satu_sehat_mapping_lokasi_depo_farmasi on satu_sehat_mapping_lokasi_depo_farmasi.kd_bangsal=bangsal.kd_bangsal " +
            locJoin +
            "left join satu_sehat_medicationdispense on satu_sehat_medicationdispense.no_rawat=detail_pemberian_obat.no_rawat " +
            "and satu_sehat_medicationdispense.tgl_perawatan=detail_pemberian_obat.tgl_perawatan " +
            "and satu_sehat_medicationdispense.jam=detail_pemberian_obat.jam " +
            "and satu_sehat_medicationdispense.kode_brng=detail_pemberian_obat.kode_brng " +
            "and satu_sehat_medicationdispense.no_batch=detail_pemberian_obat.no_batch " +
            "and satu_sehat_medicationdispense.no_faktur=detail_pemberian_obat.no_faktur " +
            statusWhere +
            "and detail_pemberian_obat.tgl_perawatan between ? and ? " +
            "and ifnull(satu_sehat_medicationdispense.id_medicationdispanse,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    if (idMed.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktppraktisi"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String noRawat = rs.getString("no_rawat");
                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    String tglPerawatan = rs.getString("tgl_perawatan");
                    String jam = rs.getString("jam");
                    String noBatch = SatuSehatSyncContext.safe(rs.getString("no_batch"));
                    String noFaktur = SatuSehatSyncContext.safe(rs.getString("no_faktur"));

                    String idRequest = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                        "select id_medicationrequest from satu_sehat_medicationrequest where no_resep=? and kode_brng=? limit 1", noResep, kodeBrng
                    ));
                    if (idRequest.isEmpty()) {
                        idRequest = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                            "select id_medicationrequest from satu_sehat_medicationrequest_racikan where no_resep=? and kode_brng=? limit 1", noResep, kodeBrng
                        ));
                    }
                    if (idRequest.isEmpty()) {
                        idRequest = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                            "select mr.id_medicationrequest from satu_sehat_medicationrequest mr inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? limit 1", noRawat, kodeBrng
                        ));
                    }
                    if (idRequest.isEmpty()) {
                        idRequest = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                            "select mr.id_medicationrequest from satu_sehat_medicationrequest_racikan mr inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? limit 1", noRawat, kodeBrng
                        ));
                    }
                    if (idRequest.isEmpty()) {
                        continue;
                    }

                    String tsBeri = ctx.clampIsoDateTime(tglPerawatan, jam);
                    String tglResep = SatuSehatSyncContext.safe(rs.getString("tgl_peresepan"));
                    String tsResep = (tglResep.isEmpty() || tglResep.startsWith("0000"))
                            ? tsBeri
                            : ctx.clampIsoDateTime(tglResep, rs.getString("jam_peresepan"));

                    String idLokasi = SatuSehatSyncContext.safe(rs.getString("id_lokasi_satusehat"));
                    String nmBangsal = SatuSehatSyncContext.safe(rs.getString("nm_bangsal"));
                    if (nmBangsal.isEmpty()) nmBangsal = "Depo Farmasi";

                    String[] signa = parseSigna(rs.getString("aturan"));
                    String qtyVal = formatPositiveNumber(rs.getString("jml"), "1");
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));
                    String obatDisplay = truncate(SatuSehatSyncContext.safe(rs.getString("obat_display")), 250);

                    String json = "{" +
                        "\"resourceType\": \"MedicationDispense\"," +
                        "\"identifier\": [" +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep) + "\"}," +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription-item/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(kodeBrng) + "\"}" +
                        "]," +
                        "\"status\": \"completed\"," +
                        "\"category\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/fhir/CodeSystem/medicationdispense-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}," +
                        "\"medicationReference\": {\"reference\": \"Medication/" + idMed + "\", \"display\": \"" + ctx.esc(obatDisplay) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"context\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(rs.getString("nama")) + "\"}}]," +
                        (idLokasi.isEmpty() ? "" : "\"location\": {\"reference\": \"Location/" + ctx.esc(idLokasi) + "\", \"display\": \"" + ctx.esc(nmBangsal) + "\"},") +
                        (idRequest.isEmpty() ? "" : "\"authorizingPrescription\": [{\"reference\": \"MedicationRequest/" + idRequest + "\"}],") +
                        "\"quantity\": {\"value\": " + qtyVal + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}," +
                        "\"whenPrepared\": \"" + tsResep + "\"," +
                        "\"whenHandedOver\": \"" + tsBeri + "\"," +
                        "\"dosageInstruction\": [{" +
                            "\"sequence\": 1," +
                            "\"text\": \"" + ctx.esc(rs.getString("aturan")) + "\"," +
                            "\"timing\": {\"repeat\": {\"frequency\": " + signa[0] + ", \"period\": 1, \"periodUnit\": \"d\"}}," +
                            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("route_system")) + "\", \"code\": \"" + ctx.esc(rs.getString("route_code")) + "\", \"display\": \"" + ctx.esc(rs.getString("route_display")) + "\"}]}," +
                            "\"doseAndRate\": [{\"doseQuantity\": {\"value\": " + signa[1] + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}}]" +
                        "}]" +
                    "}";

                    String newId = ctx.postForId("/MedicationDispense", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medicationdispense", "?,?,?,?,?,?,?", "Obat/Alkes", 7, new String[]{
                            noRawat, tglPerawatan, jam, kodeBrng, noBatch, noFaktur, newId
                        });
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationDispense-" + (isRanap ? "Ranap" : "Ralan") + "] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 3B. MEDICATION ADMINISTRATION (Jadwal Pemberian Obat pasien)
    // =========================================================================

    private void syncMedicationAdministration(String tgl1, String tgl2) {
        if (!hasTable("pemberian_obat")) {
            return;
        }
        ensureMedicationAdministrationTable();
        if (!hasTable("satu_sehat_medicationadministration")) {
            return;
        }

        Map<String, String> sentMap = new HashMap<>();
        try (PreparedStatement psSent = ctx.getConnection().prepareStatement(
                "select no_rawat, waktu_simpan, slot_ke, id_medicationadministration " +
                "from satu_sehat_medicationadministration where tgl_pemberian between ? and ?")) {
            psSent.setString(1, tgl1);
            psSent.setString(2, tgl2);
            try (ResultSet rsSent = psSent.executeQuery()) {
                while (rsSent.next()) {
                    sentMap.put(
                        SatuSehatSyncContext.safe(rsSent.getString("no_rawat")) + "|" +
                        SatuSehatSyncContext.safe(rsSent.getString("waktu_simpan")) + "|" +
                        rsSent.getInt("slot_ke"),
                        SatuSehatSyncContext.safe(rsSent.getString("id_medicationadministration"))
                    );
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationAdministration] Error load tracking: " + e.getMessage());
            return;
        }

        Map<String, String[]> pelaksanaMap = new HashMap<>();
        if (hasTable("pelaksana_pemberian_obat")) {
            try (PreparedStatement psPel = ctx.getConnection().prepareStatement(
                    "select no_rawat, tgl_pemberian, nip_petugas_jam1, nip_petugas_jam2, nip_petugas_jam3, nip_petugas_jam4, " +
                    "nip_petugas_jam5, nip_petugas_jam6, nip_petugas_jam7, nip_petugas_jam8 " +
                    "from pelaksana_pemberian_obat where tgl_pemberian between ? and ? order by waktu_simpan desc")) {
                psPel.setString(1, tgl1);
                psPel.setString(2, tgl2);
                try (ResultSet rsPel = psPel.executeQuery()) {
                    while (rsPel.next()) {
                        String key = SatuSehatSyncContext.safe(rsPel.getString("no_rawat")) + "|" +
                                     SatuSehatSyncContext.safe(rsPel.getString("tgl_pemberian"));
                        if (!pelaksanaMap.containsKey(key)) {
                            pelaksanaMap.put(key, new String[]{
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam1")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam2")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam3")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam4")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam5")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam6")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam7")),
                                SatuSehatSyncContext.safe(rsPel.getString("nip_petugas_jam8"))
                            });
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        String sql =
            "select po.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.no_ktp, sse.id_encounter, " +
            "po.kode_brng, po.nama_obat, po.dosis, po.cara_pemberian, po.tgl_pemberian, po.status, po.waktu_simpan, " +
            "ifnull(po.nip_petugas1,'') as nip_petugas1, " +
            "po.cek_jam1, po.cek_jam2, po.cek_jam3, po.cek_jam4, po.cek_jam5, po.cek_jam6, po.cek_jam7, po.cek_jam8, " +
            "po.jadwal_pemberian, po.jadwal_pemberian2, po.jadwal_pemberian3, po.jadwal_pemberian4, " +
            "po.jadwal_pemberian5, po.jadwal_pemberian6, po.jadwal_pemberian7, po.jadwal_pemberian8, " +
            "ifnull(po.ket1,'') as ket1, ifnull(po.ket2,'') as ket2, ifnull(po.ket3,'') as ket3, ifnull(po.ket4,'') as ket4, " +
            "ifnull(po.ket5,'') as ket5, ifnull(po.ket6,'') as ket6, ifnull(po.ket7,'') as ket7, ifnull(po.ket8,'') as ket8, " +
            "ifnull(ssmo.obat_code,'') as obat_code, ifnull(ssmo.obat_system,'') as obat_system, ifnull(ssmo.obat_display,'') as obat_display, " +
            "ifnull(ssmo.route_code,'') as route_code, ifnull(ssmo.route_system,'') as route_system, ifnull(ssmo.route_display,'') as route_display, " +
            "ifnull(ssmo.denominator_code,'') as denominator_code, ifnull(ssmo.denominator_system,'') as denominator_system, " +
            "ifnull(ssm.id_medication,'') as id_medication " +
            "from pemberian_obat po " +
            "inner join reg_periksa rp on rp.no_rawat=po.no_rawat " +
            "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
            "inner join satu_sehat_encounter sse on sse.no_rawat=po.no_rawat " +
            "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=po.kode_brng " +
            "left join satu_sehat_medication ssm on ssm.kode_brng=po.kode_brng " +
            "where po.tgl_pemberian between ? and ? and ifnull(sse.id_encounter,'')<>''";

        int created = 0;
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    String kfaCode = SatuSehatSyncContext.safe(rs.getString("obat_code"));
                    String kfaSys = SatuSehatSyncContext.safe(rs.getString("obat_system"));
                    if (idMed.isEmpty() && (kfaCode.isEmpty() || kfaSys.isEmpty())) {
                        continue;
                    }

                    String noRawat = SatuSehatSyncContext.safe(rs.getString("no_rawat"));
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) {
                        continue;
                    }

                    String tglPemberian = SatuSehatSyncContext.safe(rs.getString("tgl_pemberian"));
                    String waktuSimpan = SatuSehatSyncContext.safe(rs.getString("waktu_simpan"));
                    String kodeBrng = SatuSehatSyncContext.safe(rs.getString("kode_brng"));
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String obatDisplay = SatuSehatSyncContext.safe(rs.getString("obat_display"));
                    if (obatDisplay.isEmpty()) {
                        obatDisplay = SatuSehatSyncContext.safe(rs.getString("nama_obat"));
                    }
                    obatDisplay = truncate(obatDisplay, 250);

                    String statusRawat = SatuSehatSyncContext.safe(rs.getString("status"));
                    boolean isRanap = statusRawat.toLowerCase(Locale.ROOT).contains("ranap");
                    String dosis = SatuSehatSyncContext.safe(rs.getString("dosis"));
                    String cara = SatuSehatSyncContext.safe(rs.getString("cara_pemberian"));
                    String[] nipSlots = pelaksanaMap.get(noRawat + "|" + tglPemberian);
                    String nipFallback = SatuSehatSyncContext.safe(rs.getString("nip_petugas1"));

                    String idRequest = lookupMedicationRequestIdForAdmin(noRawat, kodeBrng);
                    String[] route = mapRouteAdministration(cara, rs.getString("route_code"), rs.getString("route_system"), rs.getString("route_display"));
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));
                    String doseVal = extractDoseNumber(dosis, "1");

                    for (int slot = 1; slot <= 8; slot++) {
                        if (!"ya".equalsIgnoreCase(SatuSehatSyncContext.safe(rs.getString("cek_jam" + slot)))) {
                            continue;
                        }
                        String jamCol = (slot == 1) ? "jadwal_pemberian" : ("jadwal_pemberian" + slot);
                        String jam = SatuSehatSyncContext.safe(rs.getString(jamCol));
                        if (jam.isEmpty()) {
                            continue;
                        }
                        String sentKey = noRawat + "|" + waktuSimpan + "|" + slot;
                        if (!SatuSehatSyncContext.safe(sentMap.get(sentKey)).isEmpty()) {
                            continue;
                        }

                        String nip = (nipSlots != null) ? nipSlots[slot - 1] : "";
                        if (nip.isEmpty() || "-".equals(nip)) {
                            nip = nipFallback;
                        }
                        String idPraktisi = "";
                        String nmPraktisi = "";
                        if (!nip.isEmpty() && !"-".equals(nip)) {
                            idPraktisi = ctx.resolvePractitioner("", nip, "");
                            nmPraktisi = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select nama from pegawai where nik=? limit 1", nip));
                        }

                        String ket = SatuSehatSyncContext.safe(rs.getString("ket" + slot));
                        String compactWaktu = waktuSimpan.replaceAll("[^0-9]", "");
                        if (compactWaktu.isEmpty()) {
                            compactWaktu = tglPemberian.replaceAll("[^0-9]", "") + jam.replaceAll("[^0-9]", "");
                        }
                        String identifierVal = noRawat + "-" + compactWaktu + "-S" + slot;

                        String medField = !idMed.isEmpty()
                            ? "\"medicationReference\": {\"reference\": \"Medication/" + ctx.esc(idMed) + "\", \"display\": \"" + ctx.esc(obatDisplay) + "\"},"
                            : "\"medicationCodeableConcept\": {\"coding\": [{\"system\": \"" + ctx.esc(kfaSys) + "\", \"code\": \"" + ctx.esc(kfaCode) + "\", \"display\": \"" + ctx.esc(obatDisplay) + "\"}]},";

                        String performerPart = idPraktisi.isEmpty() ? ""
                            : "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + ctx.esc(idPraktisi) + "\"" +
                              (nmPraktisi.isEmpty() ? "" : ", \"display\": \"" + ctx.esc(nmPraktisi) + "\"") + "}}],";

                        String requestPart = idRequest.isEmpty() ? ""
                            : "\"request\": {\"reference\": \"MedicationRequest/" + ctx.esc(idRequest) + "\"},";

                        StringBuilder dosageText = new StringBuilder();
                        if (!dosis.isEmpty()) dosageText.append(dosis);
                        if (!cara.isEmpty()) {
                            if (dosageText.length() > 0) dosageText.append(" ");
                            dosageText.append("(").append(cara).append(")");
                        }
                        if (!ket.isEmpty()) {
                            if (dosageText.length() > 0) dosageText.append(" - ");
                            dosageText.append(ket);
                        }
                        if (dosageText.length() == 0) dosageText.append("Diberikan sesuai instruksi");

                        StringBuilder dosageSb = new StringBuilder();
                        dosageSb.append("\"dosage\": {\"text\": \"").append(ctx.esc(dosageText.toString())).append("\"");
                        if (!route[0].isEmpty() && !route[1].isEmpty()) {
                            dosageSb.append(",\"route\": {\"coding\": [{\"system\": \"").append(ctx.esc(route[1]))
                                    .append("\", \"code\": \"").append(ctx.esc(route[0]))
                                    .append("\", \"display\": \"").append(ctx.esc(route[2])).append("\"}]}");
                        }
                        if (!denomCode.isEmpty() && !denomSys.isEmpty()) {
                            dosageSb.append(",\"dose\": {\"value\": ").append(doseVal)
                                    .append(", \"unit\": \"").append(ctx.esc(denomCode))
                                    .append("\", \"system\": \"").append(ctx.esc(denomSys))
                                    .append("\", \"code\": \"").append(ctx.esc(denomCode)).append("\"}");
                        }
                        dosageSb.append("}");

                        String notePart = ket.isEmpty() ? "" : ",\"note\": [{\"text\": \"" + ctx.esc(ket) + "\"}]";

                        String json = "{" +
                            "\"resourceType\": \"MedicationAdministration\"," +
                            "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/medicationadministration/" + ctx.esc(ctx.getOrgId()) + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(identifierVal) + "\"}]," +
                            "\"status\": \"completed\"," +
                            "\"category\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/medication-admin-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}," +
                            medField +
                            "\"subject\": {\"reference\": \"Patient/" + ctx.esc(idPasien) + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                            "\"context\": {\"reference\": \"Encounter/" + ctx.esc(idEncounter) + "\"}," +
                            "\"effectiveDateTime\": \"" + ctx.clampIsoDateTime(tglPemberian, jam) + "\"," +
                            performerPart +
                            requestPart +
                            dosageSb.toString() +
                            notePart +
                        "}";

                        String newId = ctx.postForId("/MedicationAdministration", json);
                        if (!newId.isEmpty()) {
                            simpanMedicationAdministration(noRawat, waktuSimpan, tglPemberian, slot, kodeBrng, jam, newId);
                            sentMap.put(sentKey, newId);
                            created++;
                        }
                    }
                }
            }
            if (created > 0) {
                ctx.log("[MedicationAdministration] Selesai: " + created + " pemberian obat terkirim.");
            }
        } catch (Exception e) {
            ctx.log("[MedicationAdministration] Error: " + e.getMessage());
        }
    }

    private void ensureMedicationAdministrationTable() {
        String ddl =
            "CREATE TABLE IF NOT EXISTS `satu_sehat_medicationadministration` (" +
            "  `no_rawat` varchar(17) NOT NULL," +
            "  `waktu_simpan` varchar(30) NOT NULL," +
            "  `tgl_pemberian` date NOT NULL," +
            "  `slot_ke` tinyint(2) NOT NULL," +
            "  `kode_brng` varchar(15) NOT NULL," +
            "  `jam_pemberian` time NOT NULL," +
            "  `id_medicationadministration` varchar(50) NOT NULL," +
            "  `tgl_kirim` datetime DEFAULT NULL," +
            "  PRIMARY KEY (`no_rawat`, `waktu_simpan`, `slot_ke`)," +
            "  KEY `idx_tgl_pemberian` (`tgl_pemberian`)," +
            "  KEY `idx_kode_brng` (`kode_brng`)," +
            "  KEY `idx_id_medadmin` (`id_medicationadministration`)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci";
        try (java.sql.Statement st = ctx.getConnection().createStatement()) {
            st.execute(ddl);
        } catch (Exception ignored) {}
    }

    private void simpanMedicationAdministration(String noRawat, String waktuSimpan, String tglPemberian,
            int slotKe, String kodeBrng, String jamPemberian, String idMedAdmin) {
        String sql =
            "insert into satu_sehat_medicationadministration " +
            "(no_rawat, waktu_simpan, tgl_pemberian, slot_ke, kode_brng, jam_pemberian, id_medicationadministration, tgl_kirim) " +
            "values (?,?,?,?,?,?,?,now()) " +
            "on duplicate key update kode_brng=values(kode_brng), jam_pemberian=values(jam_pemberian), " +
            "id_medicationadministration=values(id_medicationadministration), tgl_kirim=now()";
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(sql)) {
            pst.setString(1, noRawat);
            pst.setString(2, waktuSimpan);
            pst.setString(3, tglPemberian);
            pst.setInt(4, slotKe);
            pst.setString(5, kodeBrng);
            pst.setString(6, jamPemberian);
            pst.setString(7, idMedAdmin);
            pst.executeUpdate();
        } catch (Exception e) {
            ctx.log("[MedicationAdministration] Gagal simpan DB lokal: " + e.getMessage());
        }
    }

    private String lookupMedicationRequestIdForAdmin(String noRawat, String kodeBrng) {
        if (noRawat.isEmpty() || kodeBrng.isEmpty() || "-".equals(kodeBrng)) {
            return "";
        }
        String id = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
            "select mr.id_medicationrequest from satu_sehat_medicationrequest mr " +
            "inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? limit 1",
            noRawat, kodeBrng
        ));
        if (!id.isEmpty()) return id;
        return SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
            "select mr.id_medicationrequest from satu_sehat_medicationrequest_racikan mr " +
            "inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? limit 1",
            noRawat, kodeBrng
        ));
    }

    private String[] mapRouteAdministration(String cara, String defCode, String defSystem, String defDisplay) {
        String c = SatuSehatSyncContext.safe(cara).toLowerCase(Locale.ROOT);
        String hl7 = "http://terminology.hl7.org/CodeSystem/v3-RouteOfAdministration";
        if (c.contains("iv") || c.contains("intravena")) return new String[]{"IV", hl7, "Injection, intravenous"};
        if (c.contains("im") || c.contains("intramuskular")) return new String[]{"IM", hl7, "Injection, intramuscular"};
        if (c.contains("sc") || c.contains("subkutan") || c.contains("subcutan")) return new String[]{"SQ", hl7, "Injection, subcutaneous"};
        if (c.contains("ic") || c.contains("intradermal") || c.contains("intrakutan")) return new String[]{"IDINJ", hl7, "Injection, intradermal"};
        if (c.contains("oral") || "po".equals(c) || c.contains("minum")) return new String[]{"PO", hl7, "Swallow, oral"};
        if (c.contains("topikal") || c.contains("oles") || c.contains("salep")) return new String[]{"TOP", hl7, "Topical application"};
        if (c.contains("inhalasi") || c.contains("nebu")) return new String[]{"INH", hl7, "Inhalation, respiratory"};
        if (c.contains("rektal") || c.contains("supp")) return new String[]{"PR", hl7, "Insertion, rectal"};
        String code = SatuSehatSyncContext.safe(defCode);
        String sys = SatuSehatSyncContext.safe(defSystem);
        String disp = SatuSehatSyncContext.safe(defDisplay);
        if (!code.isEmpty() && !sys.isEmpty()) {
            return new String[]{code, sys, disp.isEmpty() ? code : disp};
        }
        return new String[]{"", "", ""};
    }

    private String extractDoseNumber(String raw, String def) {
        if (raw == null || raw.trim().isEmpty()) return def;
        Matcher m = Pattern.compile("(\\d+(?:[.,]\\d+)?)").matcher(raw.trim());
        if (m.find()) {
            return normalizeNumber(m.group(1).replace(',', '.'), def);
        }
        return def;
    }

    // =========================================================================
    // 4. MEDICATION STATEMENT (Non-Racikan & Racikan, Ralan/Ranap)
    // =========================================================================

    private void syncMedicationStatement(String tgl1, String tgl2) {
        syncMedicationStatementNonRacikan(tgl1, tgl2);
        syncMedicationStatementRacikan(tgl1, tgl2);
    }

    private void syncMedicationStatementNonRacikan(String tgl1, String tgl2) {
        String sql =
            "select distinct reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "satu_sehat_encounter.id_encounter, resep_dokter.kode_brng, satu_sehat_mapping_obat.obat_display, " +
            "satu_sehat_mapping_obat.route_code, satu_sehat_mapping_obat.route_system, satu_sehat_mapping_obat.route_display, " +
            "satu_sehat_mapping_obat.denominator_code, satu_sehat_mapping_obat.denominator_system, " +
            "resep_obat.tgl_penyerahan, resep_obat.jam_penyerahan, satu_sehat_medication.id_medication, " +
            "ifnull(resep_dokter.aturan_pakai,'') as aturan_pakai, resep_dokter.no_resep, " +
            "case when exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat) then 'Ranap' else 'Ralan' end as jenis_rawat " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_obat on reg_periksa.no_rawat=resep_obat.no_rawat " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join resep_dokter on resep_dokter.no_resep=resep_obat.no_resep " +
            "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=resep_dokter.kode_brng " +
            "inner join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_medicationstatement on satu_sehat_medicationstatement.no_resep=resep_dokter.no_resep " +
            "and satu_sehat_medicationstatement.kode_brng=resep_dokter.kode_brng " +
            "where resep_obat.tgl_penyerahan<>'0000-00-00' " +
            "and (reg_periksa.tgl_registrasi between ? and ? or resep_obat.tgl_penyerahan between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_medicationstatement.id_medicationstatement,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            ps.setString(5, tgl1); ps.setString(6, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    if (idMed.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;

                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    boolean isRanap = "Ranap".equals(rs.getString("jenis_rawat"));
                    String[] signa = parseSigna(rs.getString("aturan_pakai"));
                    String dateAsserted = ctx.clampIsoDateTime(rs.getString("tgl_penyerahan"), rs.getString("jam_penyerahan"));
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));

                    String json = "{" +
                        "\"resourceType\": \"MedicationStatement\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/medicationstatement/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep + "-" + kodeBrng) + "\"}]," +
                        "\"status\": \"completed\"," +
                        "\"category\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/medication-statement-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}," +
                        "\"medicationReference\": {\"reference\": \"Medication/" + idMed + "\", \"display\": \"" + ctx.esc(truncate(rs.getString("obat_display"), 250)) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"dosage\": [{" +
                            "\"text\": \"" + ctx.esc(rs.getString("aturan_pakai")) + "\"," +
                            "\"timing\": {\"repeat\": {\"frequency\": " + signa[0] + ", \"period\": 1, \"periodUnit\": \"d\"}}," +
                            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("route_system")) + "\", \"code\": \"" + ctx.esc(rs.getString("route_code")) + "\", \"display\": \"" + ctx.esc(rs.getString("route_display")) + "\"}]}," +
                            "\"doseAndRate\": [{\"doseQuantity\": {\"value\": " + signa[1] + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}}]" +
                        "}]," +
                        "\"dateAsserted\": \"" + dateAsserted + "\"," +
                        "\"informationSource\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"context\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"note\": [{\"text\": \"Sudah dilakukan proses telaah obat oleh petugas dan obat sudah diserahkan ke pasien\"}]" +
                    "}";

                    String newId = ctx.postForId("/MedicationStatement", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medicationstatement", "?,?,?", "Obat/Alkes", 3, new String[]{ noResep, kodeBrng, newId });
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationStatement] Error: " + e.getMessage());
        }
    }

    private void syncMedicationStatementRacikan(String tgl1, String tgl2) {
        String sql =
            "select distinct reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "satu_sehat_encounter.id_encounter, resep_dokter_racikan_detail.kode_brng, satu_sehat_mapping_obat.obat_display, " +
            "satu_sehat_mapping_obat.route_code, satu_sehat_mapping_obat.route_system, satu_sehat_mapping_obat.route_display, " +
            "satu_sehat_mapping_obat.denominator_code, satu_sehat_mapping_obat.denominator_system, " +
            "resep_obat.tgl_penyerahan, resep_obat.jam_penyerahan, satu_sehat_medication.id_medication, " +
            "ifnull(resep_dokter_racikan.aturan_pakai,'') as aturan_pakai, resep_dokter_racikan.no_resep, resep_dokter_racikan_detail.no_racik, " +
            "case when exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat) then 'Ranap' else 'Ralan' end as jenis_rawat " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_obat on reg_periksa.no_rawat=resep_obat.no_rawat " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "inner join resep_dokter_racikan on resep_dokter_racikan.no_resep=resep_obat.no_resep " +
            "inner join resep_dokter_racikan_detail on resep_dokter_racikan_detail.no_resep=resep_dokter_racikan.no_resep and resep_dokter_racikan_detail.no_racik=resep_dokter_racikan.no_racik " +
            "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=resep_dokter_racikan_detail.kode_brng " +
            "inner join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_medicationstatement_racikan on satu_sehat_medicationstatement_racikan.no_resep=resep_dokter_racikan_detail.no_resep " +
            "and satu_sehat_medicationstatement_racikan.kode_brng=resep_dokter_racikan_detail.kode_brng " +
            "and satu_sehat_medicationstatement_racikan.no_racik=resep_dokter_racikan_detail.no_racik " +
            "where resep_obat.tgl_penyerahan<>'0000-00-00' " +
            "and (reg_periksa.tgl_registrasi between ? and ? or resep_obat.tgl_penyerahan between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_medicationstatement_racikan.id_medicationstatement,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1); ps.setString(2, tgl2);
            ps.setString(3, tgl1); ps.setString(4, tgl2);
            ps.setString(5, tgl1); ps.setString(6, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idMed = SatuSehatSyncContext.safe(rs.getString("id_medication"));
                    if (idMed.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;

                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    String noRacik = rs.getString("no_racik");
                    boolean isRanap = "Ranap".equals(rs.getString("jenis_rawat"));
                    String[] signa = parseSigna(rs.getString("aturan_pakai"));
                    String dateAsserted = ctx.clampIsoDateTime(rs.getString("tgl_penyerahan"), rs.getString("jam_penyerahan"));
                    String denomCode = SatuSehatSyncContext.safe(rs.getString("denominator_code"));
                    String denomSys = SatuSehatSyncContext.safe(rs.getString("denominator_system"));

                    String json = "{" +
                        "\"resourceType\": \"MedicationStatement\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/medicationstatement/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep + "-" + kodeBrng + "-" + noRacik) + "\"}]," +
                        "\"status\": \"completed\"," +
                        "\"category\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/medication-statement-category\", \"code\": \"" + (isRanap ? "inpatient" : "outpatient") + "\", \"display\": \"" + (isRanap ? "Inpatient" : "Outpatient") + "\"}]}," +
                        "\"medicationReference\": {\"reference\": \"Medication/" + idMed + "\", \"display\": \"" + ctx.esc(truncate(rs.getString("obat_display"), 250)) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"dosage\": [{" +
                            "\"text\": \"" + ctx.esc(rs.getString("aturan_pakai")) + "\"," +
                            "\"timing\": {\"repeat\": {\"frequency\": " + signa[0] + ", \"period\": 1, \"periodUnit\": \"d\"}}," +
                            "\"route\": {\"coding\": [{\"system\": \"" + ctx.esc(rs.getString("route_system")) + "\", \"code\": \"" + ctx.esc(rs.getString("route_code")) + "\", \"display\": \"" + ctx.esc(rs.getString("route_display")) + "\"}]}," +
                            "\"doseAndRate\": [{\"doseQuantity\": {\"value\": " + signa[1] + ", \"unit\": \"" + ctx.esc(denomCode) + "\", \"system\": \"" + ctx.esc(denomSys) + "\", \"code\": \"" + ctx.esc(denomCode) + "\"}}]" +
                        "}]," +
                        "\"dateAsserted\": \"" + dateAsserted + "\"," +
                        "\"informationSource\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(rs.getString("nm_pasien")) + "\"}," +
                        "\"context\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        "\"note\": [{\"text\": \"Sudah dilakukan proses telaah obat oleh petugas dan obat sudah diserahkan ke pasien\"}]" +
                    "}";

                    String newId = ctx.postForId("/MedicationStatement", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_medicationstatement_racikan", "?,?,?,?", "Obat/Alkes", 4, new String[]{
                            noResep, kodeBrng, noRacik, newId
                        });
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[MedicationStatement-Racikan] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // 5. OBAT KRONIS / PRB & RESEP PULANG
    // =========================================================================

    private void syncObatKronis(String tgl1, String tgl2) {
        if (!hasTable("satu_sehat_obat_kronis")) return;
        boolean hasApotekBpjs = hasTable("bridging_apotek_bpjs");

        String filterKronis = hasApotekBpjs
                ? "and (resep_dokter.jml >= 23 or exists (select 1 from bridging_apotek_bpjs bab where bab.no_rawat=reg_periksa.no_rawat)) "
                : "and resep_dokter.jml >= 23 ";

        String sql =
            "select resep_obat.no_resep, resep_obat.tgl_perawatan, resep_obat.jam, resep_obat.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp, databarang.kode_brng, databarang.nama_brng, resep_dokter.jml, " +
            "ifnull(resep_dokter.aturan_pakai,'') as aturan_pakai, satu_sehat_encounter.id_encounter, " +
            "ifnull(satu_sehat_mapping_obat.obat_code,'') as kfa_code " +
            "from resep_obat " +
            "inner join reg_periksa on resep_obat.no_rawat=reg_periksa.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join resep_dokter on resep_obat.no_resep=resep_dokter.no_resep " +
            "inner join databarang on resep_dokter.kode_brng=databarang.kode_brng " +
            "inner join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
            "left join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=databarang.kode_brng " +
            "left join satu_sehat_obat_kronis ssok on ssok.no_resep=resep_obat.no_resep and ssok.kode_brng=databarang.kode_brng " +
            "where resep_obat.tgl_perawatan between ? and ? " +
            filterKronis +
            "and ifnull(ssok.id_medication_dispense,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idPasien = ctx.resolvePatient(rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    if (idPasien.isEmpty()) continue;

                    String noResep = rs.getString("no_resep");
                    String kodeBrng = rs.getString("kode_brng");
                    String namaBrng = rs.getString("nama_brng");
                    String kfaCode = SatuSehatSyncContext.safe(rs.getString("kfa_code"));
                    if (kfaCode.isEmpty()) kfaCode = kodeBrng;

                    double jmlVal = 1.0;
                    try { jmlVal = Double.parseDouble(SatuSehatSyncContext.safe(rs.getString("jml"))); } catch (Exception ignored) {}
                    if (jmlVal <= 0) jmlVal = 1.0;
                    String claimDispenseType = jmlVal > 7 ? "23-hari-apotek-online" : "7-hari-inacbg";
                    String tglIso = ctx.clampIsoDateTime(rs.getString("tgl_perawatan"), rs.getString("jam"));

                    String idRequestKronis = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                        "select id_medicationrequest from satu_sehat_medicationrequest where no_resep=? and kode_brng=? limit 1", noResep, kodeBrng
                    ));
                    String json = "{" +
                        "\"resourceType\": \"MedicationDispense\"," +
                        "\"contained\": [{\"resourceType\": \"Medication\", \"id\": \"med-1\", \"code\": {\"coding\": [{\"system\": \"http://sys-ids.kemkes.go.id/kfa\", \"code\": \"" + ctx.esc(kfaCode) + "\", \"display\": \"" + ctx.esc(namaBrng) + "\"}]}, \"extension\": [{\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/MedicationType\", \"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/medication-type\", \"code\": \"NC\", \"display\": \"Non-compound\"}]}}]}]," +
                        "\"identifier\": [" +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + ctx.getOrgId() + "\", \"use\": \"official\", \"value\": \"" + ctx.esc(noResep) + "\"}," +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/claim-dispense-type\", \"use\": \"official\", \"value\": \"" + claimDispenseType + "\"}" +
                        "]," +
                        "\"status\": \"completed\"," +
                        "\"medicationReference\": {\"reference\": \"#med-1\", \"display\": \"" + ctx.esc(namaBrng) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"context\": {\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}," +
                        (idRequestKronis.isEmpty() ? "" : "\"authorizingPrescription\": [{\"reference\": \"MedicationRequest/" + idRequestKronis + "\"}],") +
                        "\"quantity\": {\"value\": " + jmlVal + ", \"unit\": \"TAB\"}," +
                        "\"whenHandedOver\": \"" + tglIso + "\"," +
                        "\"dosageInstruction\": [{\"text\": \"" + ctx.esc(rs.getString("aturan_pakai")) + "\"}]" +
                    "}";

                    String newId = ctx.postForId("/MedicationDispense", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.queryu2tf(
                            "insert into satu_sehat_obat_kronis (no_resep,kode_brng,claim_dispense_type,id_medication_dispense) values(?,?,?,?) " +
                            "on duplicate key update claim_dispense_type=values(claim_dispense_type), id_medication_dispense=values(id_medication_dispense)",
                            4, new String[]{ noResep, kodeBrng, claimDispenseType, newId }
                        );
                        ctx.log("[ObatKronis] Terkirim " + noResep + " (" + kodeBrng + ") -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ObatKronis] Error: " + e.getMessage());
        }
    }

    private void syncResepPulang(String tgl1, String tgl2) {
        if (!hasTable("satu_sehat_resep_pulang")) return;

        String sql =
            "select min(reg_periksa.no_rawat) as no_rawat, min(pasien.no_rkm_medis) as no_rkm_medis, " +
            "min(pasien.nm_pasien) as nm_pasien, min(pasien.no_ktp) as no_ktp, " +
            "ifnull(min((select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=resep_pulang.no_rawat limit 1)), min(reg_periksa.kd_dokter)) as kd_dokter, " +
            "ifnull(min(dokter.nm_dokter), min(p_reg.nama)) as nm_dokter, " +
            "coalesce(nullif(min(p_dpjp.no_ktp),''), nullif(min(p_reg.no_ktp),''), '') as ktpdokter, " +
            "min(satu_sehat_encounter.id_encounter) as id_encounter, min(resep_pulang.tanggal) as tanggal " +
            "from resep_pulang " +
            "inner join reg_periksa on reg_periksa.no_rawat=resep_pulang.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "left join dpjp_ranap on dpjp_ranap.no_rawat=resep_pulang.no_rawat " +
            "left join dokter on dokter.kd_dokter=dpjp_ranap.kd_dokter " +
            "left join pegawai p_dpjp on p_dpjp.nik=dpjp_ranap.kd_dokter " +
            "left join pegawai p_reg on p_reg.nik=reg_periksa.kd_dokter " +
            "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_resep_pulang on satu_sehat_resep_pulang.no_rawat=resep_pulang.no_rawat " +
            "where resep_pulang.dosis<>'' and resep_pulang.tanggal between ? and ? " +
            "and ifnull(satu_sehat_resep_pulang.id_documentreference,'')='' " +
            "group by resep_pulang.no_rawat";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), rs.getString("kd_dokter"));
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String nmPasien = rs.getString("nm_pasien");
                    String nmDokter = rs.getString("nm_dokter");
                    String dateIso = ctx.clampIsoDateTime(rs.getString("tanggal"), "08:00:00");
                    String fileName = "resepulang_" + noRawat.replaceAll("/", "_") + ".pdf";
                    String fileUrl = "http://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() + "/berkastte/resepulang/" + fileName;

                    String json = "{" +
                        "\"resourceType\": \"DocumentReference\"," +
                        "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/documentreference/" + ctx.getOrgId() + "\", \"value\": \"" + noRawat.replaceAll("/", "") + "\"}]," +
                        "\"status\": \"current\"," +
                        "\"docStatus\": \"final\"," +
                        "\"type\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"57833-6\", \"display\": \"Prescription for medication\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"18776-5\", \"display\": \"Plan of care note\"}]}]," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\", \"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                        "\"date\": \"" + dateIso + "\"," +
                        "\"author\": [{\"reference\": \"Practitioner/" + idDokter + "\", \"display\": \"" + ctx.esc(nmDokter) + "\"}]," +
                        "\"custodian\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
                        "\"content\": [{\"attachment\": {\"contentType\": \"application/pdf\", \"url\": \"" + ctx.esc(fileUrl) + "\", \"title\": \"Resep Pulang no.rawat " + ctx.esc(noRawat) + "\"}}]," +
                        "\"context\": {\"encounter\": [{\"reference\": \"Encounter/" + rs.getString("id_encounter") + "\"}]}" +
                    "}";

                    String newId = ctx.postForId("/DocumentReference", json);
                    if (!newId.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_resep_pulang", "?,?", "No.Rawat", 2, new String[]{ noRawat, newId });
                        ctx.log("[ResepPulang] Terkirim " + noRawat + " -> " + newId);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[ResepPulang] Error: " + e.getMessage());
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private String[] parseSigna(String aturan) {
        String freq = "1";
        String dose = "1";
        if (aturan != null && !aturan.trim().isEmpty()) {
            String[] arrSplit = aturan.toLowerCase().split("x");
            if (arrSplit.length >= 1) {
                String f = arrSplit[0].replaceAll("[^0-9.]+", "");
                if (!f.isEmpty() && !f.equals(".")) freq = normalizeNumber(f, "1");
            }
            if (arrSplit.length >= 2) {
                String d = arrSplit[1].replaceAll("[^0-9.]+", "");
                if (!d.isEmpty() && !d.equals(".")) dose = normalizeNumber(d, "1");
            }
        }
        return new String[]{ freq, dose };
    }

    private String normalizeNumber(String num, String def) {
        try {
            double v = Double.parseDouble(num);
            if (v <= 0) return def;
            if (v == (long) v) return String.valueOf((long) v);
            return String.valueOf(v);
        } catch (Exception e) {
            return def;
        }
    }

    private String formatPositiveNumber(String raw, String def) {
        if (raw == null || raw.trim().isEmpty()) return def;
        return normalizeNumber(raw.trim().replace(",", "."), def);
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private boolean hasTable(String tableName) {
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(
                "select 1 from information_schema.tables where table_schema=database() and table_name=? limit 1")) {
            pst.setString(1, tableName);
            try (ResultSet rst = pst.executeQuery()) {
                return rst.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private boolean hasTableColumn(String tableName, String columnName) {
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(
                "select 1 from information_schema.columns where table_schema=database() and table_name=? and column_name=? limit 1")) {
            pst.setString(1, tableName);
            pst.setString(2, columnName);
            try (ResultSet rst = pst.executeQuery()) {
                return rst.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private List<String[]> loadDaftarMappingVaksin() {
        List<String[]> list = new ArrayList<>();
        String sql =
            "select ifnull(m.vaksin_code,''), ifnull(m.vaksin_system,''), ifnull(m.vaksin_display,''), " +
            "ifnull(m.route_code,''), ifnull(m.route_system,''), ifnull(m.route_display,''), " +
            "ifnull(m.dose_quantity_code,''), ifnull(m.dose_quantity_system,''), ifnull(m.dose_quantity_unit,''), " +
            "ifnull(db.nama_brng,'') " +
            "from satu_sehat_mapping_vaksin m " +
            "left join databarang db on db.kode_brng=m.kode_brng";
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(sql);
             ResultSet rst = pst.executeQuery()) {
            while (rst.next()) {
                list.add(new String[]{
                    rst.getString(1), rst.getString(2), rst.getString(3),
                    rst.getString(4), rst.getString(5), rst.getString(6),
                    rst.getString(7), rst.getString(8), rst.getString(9),
                    rst.getString(10)
                });
            }
        } catch (Exception ignored) {}
        return list;
    }

    private String[] cariMappingVaksinDariImunisasi(String namaImunisasi, List<String[]> daftarMapping) {
        String[] empty = new String[]{"", "", "", "", "", "", "", "", ""};
        if (namaImunisasi == null || namaImunisasi.trim().isEmpty() || daftarMapping == null || daftarMapping.isEmpty()) {
            return empty;
        }
        List<String> keywords = ImunisasiLotFarmasi.getAliasKeywords(namaImunisasi);
        for (String kw : keywords) {
            for (String[] row : daftarMapping) {
                if (row[2].toLowerCase(Locale.ROOT).contains(kw) || row[9].toLowerCase(Locale.ROOT).contains(kw)) {
                    return new String[]{row[0], row[1], row[2], row[3], row[4], row[5], row[6], row[7], row[8]};
                }
            }
        }
        return empty;
    }

    private String[] mapRouteImunisasi(String rute, String defCode, String defSystem, String defDisplay) {
        String r = rute == null ? "" : rute.trim().toUpperCase();
        String hl7System = "http://terminology.hl7.org/CodeSystem/v3-RouteOfAdministration";
        switch (r) {
            case "IM": return new String[]{"IM", hl7System, "Injection, intramuscular"};
            case "SC": return new String[]{"SQ", hl7System, "Injection, subcutaneous"};
            case "ID": return new String[]{"IDINJ", hl7System, "Injection, intradermal"};
            case "PO": return new String[]{"PO", hl7System, "Swallow, oral"};
            default:
                return new String[]{
                    defCode == null || defCode.isEmpty() ? "IM" : defCode,
                    (defSystem == null || defSystem.isEmpty()) ? hl7System : defSystem,
                    defDisplay == null || defDisplay.isEmpty() ? "Injection, intramuscular" : defDisplay
                };
        }
    }

    private String[] mapDoseImunisasi(String satuan, String defCode, String defSystem, String defUnit) {
        String s = satuan == null ? "" : satuan.trim();
        String ucumSystem = "http://unitsofmeasure.org";
        if (s.equalsIgnoreCase("mL")) return new String[]{"mL", ucumSystem, "mL"};
        if (s.equalsIgnoreCase("tetes")) return new String[]{"[drp]", ucumSystem, "tetes"};
        return new String[]{
            (defCode == null || defCode.isEmpty()) ? "mL" : defCode,
            (defSystem == null || defSystem.isEmpty()) ? ucumSystem : defSystem,
            (defUnit == null || defUnit.isEmpty()) ? "mL" : defUnit
        };
    }

    private int getDoseNumberPositiveInt(String aturan) {
        int doseNumber = 1;
        try {
            if (aturan != null && !aturan.trim().isEmpty()) {
                String trimAturan = aturan.trim();
                String kataPertama = trimAturan.split("\\s+")[0];
                if (kataPertama.toLowerCase().contains("x")) kataPertama = kataPertama.toLowerCase().split("x")[0];
                if (kataPertama.contains(".")) kataPertama = kataPertama.split("\\.")[0];
                if (kataPertama.contains(",")) kataPertama = kataPertama.split(",")[0];
                kataPertama = kataPertama.replaceAll("[^0-9]", "");
                if (!kataPertama.isEmpty()) {
                    int val = Integer.parseInt(kataPertama);
                    if (val > 0) doseNumber = val;
                } else {
                    Matcher matcher = Pattern.compile("\\d+").matcher(trimAturan);
                    if (matcher.find()) {
                        int val = Integer.parseInt(matcher.group());
                        if (val > 0) doseNumber = val;
                    }
                }
            }
        } catch (Exception ignored) {}
        return doseNumber;
    }

    private LocalDate parseTanggal(String tgl) {
        if (tgl == null) return null;
        String s = tgl.trim();
        if (s.isEmpty() || s.startsWith("0000-00-00")) return null;
        try {
            if (s.length() >= 10 && s.charAt(4) == '-' && s.charAt(7) == '-') {
                return LocalDate.parse(s.substring(0, 10));
            }
            if (s.length() >= 10 && s.charAt(2) == '-' && s.charAt(5) == '-') {
                return LocalDate.parse(s.substring(0, 10), DateTimeFormatter.ofPattern("dd-MM-yyyy"));
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String queryTanggal(String sql, String... params) {
        try (PreparedStatement pst = ctx.getConnection().prepareStatement(sql)) {
            for (int idx = 0; idx < params.length; idx++) {
                pst.setString(idx + 1, params[idx]);
            }
            try (ResultSet rst = pst.executeQuery()) {
                if (rst.next()) {
                    LocalDate parsed = parseTanggal(rst.getString(1));
                    if (parsed != null) return parsed.toString();
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private String cariTanggalKadaluarsa(String noBatch, String kodeBrng, String noFaktur, String noRawat) {
        noBatch = SatuSehatSyncContext.safe(noBatch);
        kodeBrng = SatuSehatSyncContext.safe(kodeBrng);
        noFaktur = SatuSehatSyncContext.safe(noFaktur);
        noRawat = SatuSehatSyncContext.safe(noRawat);

        if (!noRawat.isEmpty()) {
            if (!noBatch.isEmpty()) {
                String tgl = queryTanggal(
                    "select date_format(ri.tgl_expired,'%Y-%m-%d') from riwayat_imunisasi ri where ri.no_rawat=? and trim(ri.no_lot)=? and ri.tgl_expired is not null and ri.tgl_expired > '1900-01-01' order by ri.tgl_imunisasi desc, ri.jam_imunisasi desc limit 1",
                    noRawat, noBatch
                );
                if (!tgl.isEmpty()) return tgl;
            }
            if (!kodeBrng.isEmpty()) {
                String tgl = queryTanggal(
                    "select date_format(ri.tgl_expired,'%Y-%m-%d') from riwayat_imunisasi ri " +
                    "inner join master_imunisasi mi on mi.kode_imunisasi=ri.kode_imunisasi " +
                    "left join databarang db on db.kode_brng=? left join satu_sehat_mapping_vaksin m on m.kode_brng=? " +
                    "where ri.no_rawat=? and ri.tgl_expired is not null and ri.tgl_expired > '1900-01-01' and mi.nama_imunisasi is not null and trim(mi.nama_imunisasi)<>'' " +
                    "and (lower(ifnull(db.nama_brng,'')) like concat('%', lower(trim(mi.nama_imunisasi)), '%') or lower(ifnull(m.vaksin_display,'')) like concat('%', lower(trim(mi.nama_imunisasi)), '%')) " +
                    "order by ri.tgl_imunisasi desc, ri.jam_imunisasi desc limit 1",
                    kodeBrng, kodeBrng, noRawat
                );
                if (!tgl.isEmpty()) return tgl;
            }
            String tgl = queryTanggal(
                "select case when count(distinct ri.tgl_expired)=1 then date_format(max(ri.tgl_expired),'%Y-%m-%d') else '' end from riwayat_imunisasi ri where ri.no_rawat=? and ri.tgl_expired is not null and ri.tgl_expired > '1900-01-01'",
                noRawat
            );
            if (!tgl.isEmpty()) return tgl;
        }

        if (!noFaktur.isEmpty() && !noBatch.isEmpty() && !kodeBrng.isEmpty()) {
            String tgl = queryTanggal("select date_format(tgl_kadaluarsa,'%Y-%m-%d') from data_batch where no_batch=? and kode_brng=? and no_faktur=? and tgl_kadaluarsa is not null and tgl_kadaluarsa > '1900-01-01'", noBatch, kodeBrng, noFaktur);
            if (!tgl.isEmpty()) return tgl;
        }
        if (!noBatch.isEmpty() && !kodeBrng.isEmpty()) {
            String tgl = queryTanggal("select date_format(tgl_kadaluarsa,'%Y-%m-%d') from data_batch where no_batch=? and kode_brng=? and tgl_kadaluarsa is not null and tgl_kadaluarsa > '1900-01-01' order by tgl_kadaluarsa desc limit 1", noBatch, kodeBrng);
            if (!tgl.isEmpty()) return tgl;
        }
        if (!noBatch.isEmpty()) {
            String tgl = queryTanggal("select date_format(tgl_kadaluarsa,'%Y-%m-%d') from data_batch where no_batch=? and tgl_kadaluarsa is not null and tgl_kadaluarsa > '1900-01-01' order by tgl_kadaluarsa desc limit 1", noBatch);
            if (!tgl.isEmpty()) return tgl;
            tgl = queryTanggal("select date_format(tgl_expired,'%Y-%m-%d') from riwayat_imunisasi where trim(no_lot)=? and tgl_expired is not null and tgl_expired > '1900-01-01' order by tgl_imunisasi desc, jam_imunisasi desc limit 1", noBatch);
            if (!tgl.isEmpty()) return tgl;
            if (!noFaktur.isEmpty() && !kodeBrng.isEmpty()) {
                tgl = queryTanggal("select date_format(kadaluarsa,'%Y-%m-%d') from detailbeli where no_batch=? and kode_brng=? and no_faktur=? and kadaluarsa is not null and kadaluarsa > '1900-01-01' limit 1", noBatch, kodeBrng, noFaktur);
                if (!tgl.isEmpty()) return tgl;
            }
            if (!kodeBrng.isEmpty()) {
                tgl = queryTanggal("select date_format(kadaluarsa,'%Y-%m-%d') from detailbeli where no_batch=? and kode_brng=? and kadaluarsa is not null and kadaluarsa > '1900-01-01' order by kadaluarsa desc limit 1", noBatch, kodeBrng);
                if (!tgl.isEmpty()) return tgl;
            }
            tgl = queryTanggal("select date_format(kadaluarsa,'%Y-%m-%d') from detailbeli where no_batch=? and kadaluarsa is not null and kadaluarsa > '1900-01-01' order by kadaluarsa desc limit 1", noBatch);
            if (!tgl.isEmpty()) return tgl;
            if (!kodeBrng.isEmpty()) {
                tgl = queryTanggal("select date_format(kadaluarsa,'%Y-%m-%d') from detailpesan where no_batch=? and kode_brng=? and kadaluarsa is not null and kadaluarsa > '1900-01-01' order by kadaluarsa desc limit 1", noBatch, kodeBrng);
                if (!tgl.isEmpty()) return tgl;
            }
            tgl = queryTanggal("select date_format(kadaluarsa,'%Y-%m-%d') from detailpesan where no_batch=? and kadaluarsa is not null and kadaluarsa > '1900-01-01' order by kadaluarsa desc limit 1", noBatch);
            if (!tgl.isEmpty()) return tgl;
        }
        return "";
    }
}
