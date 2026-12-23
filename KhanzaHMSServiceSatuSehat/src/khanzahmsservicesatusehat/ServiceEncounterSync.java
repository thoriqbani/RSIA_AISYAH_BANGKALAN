package khanzahmsservicesatusehat;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

/**
 * Sinkronisasi Encounter + EpisodeOfCare mengikuti logika SatuSehatKirimEncounter:
 * - Ralan (AMB), IGD (EMER), Ranap (IMP via kamar_inap + dpjp_ranap)
 * - serviceType lengkap (Anak, Obgyn, Bedah, Jantung, default Penyakit Dalam)
 * - location.extension ServiceClass (Inpatient kelas kamar / Outpatient reguler)
 * - Auto-kirim Condition (O09->Z35) + Encounter.diagnosis reference + guard Rule 10457
 * - hospitalization.dischargeDisposition untuk Ranap
 * - EpisodeOfCare ANC/PNC/NEO + guard identifier PNC (Rule 10117) + auto-close lengkap
 */
public class ServiceEncounterSync {
    private final SatuSehatSyncContext ctx;

    public ServiceEncounterSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        ctx.log("[Encounter] Memproses Ralan & Ranap (" + tgl1 + " s.d. " + tgl2 + ")...");
        int[] ralan = syncRalan(tgl1, tgl2);
        int[] ranap = syncRanap(tgl1, tgl2);
        finishPendingRalan(tgl1, tgl2);
        finishCompletedRanap(tgl1, tgl2);
        ctx.log("[Encounter] Selesai — Ralan: " + ralan[0] + " kandidat, " + ralan[1] + " terkirim, " + ralan[2] + " dilewati | Ranap: " + ranap[0] + " kandidat, " + ranap[1] + " terkirim, " + ranap[2] + " dilewati.");
    }

    private int[] syncRalan(String tgl1, String tgl2) {
        int total = 0, sent = 0, skipped = 0;
        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp, reg_periksa.kd_dokter, pegawai.nama, pegawai.no_ktp as ktpdokter, " +
            "reg_periksa.kd_poli, poliklinik.nm_poli, satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat, reg_periksa.stts, " +
            "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli " +
            "inner join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=poliklinik.kd_poli " +
            "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.status_lanjut='Ralan' and not exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat)) " +
            "and reg_periksa.tgl_registrasi between ? and ? and reg_periksa.stts <> 'Belum' " +
            "and ifnull(satu_sehat_encounter.id_encounter,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;
                    String startIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String endIso = plusOneHourIso(rs.getString("tgl_registrasi"), rs.getString("jam_reg"), startIso);
                    boolean ok = processSingleEncounter(
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),
                        rs.getString("kd_dokter"),
                        rs.getString("nama"),
                        rs.getString("ktpdokter"),
                        rs.getString("kd_poli"),
                        rs.getString("nm_poli"),
                        rs.getString("id_lokasi_satusehat"),
                        rs.getString("stts"),
                        "Ralan",
                        startIso,
                        endIso,
                        true
                    );
                    if (ok) sent++; else skipped++;
                }
            }
        } catch (Exception e) {
            ctx.log("[Encounter Ralan] Error: " + e.getMessage());
        }
        return new int[]{total, sent, skipped};
    }

    private int[] syncRanap(String tgl1, String tgl2) {
        int total = 0, sent = 0, skipped = 0;
        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.stts, " +
            "ifnull(kamar_inap.tgl_masuk, reg_periksa.tgl_registrasi) as tgl_masuk, " +
            "ifnull(kamar_inap.jam_masuk, reg_periksa.jam_reg) as jam_masuk, " +
            "reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "ifnull(dpjp_ranap.kd_dokter, reg_periksa.kd_dokter) as kd_dokter, " +
            "ifnull(dpjp.nama, pegawai.nama) as nama, " +
            "ifnull(dpjp.no_ktp, pegawai.no_ktp) as ktpdokter, " +
            "ifnull(kamar_inap.kd_kamar, reg_periksa.kd_poli) as kd_poli, " +
            "ifnull(concat(bangsal.nm_bangsal,' / ',kamar_inap.kd_kamar), poliklinik.nm_poli) as nm_poli, " +
            "ifnull(satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat, ifnull(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,'')) as id_lokasi_satusehat, " +
            "kamar_inap.tgl_keluar, kamar_inap.jam_keluar, kamar_inap.stts_pulang, " +
            "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter " +
            "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "left join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli " +
            "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=poliklinik.kd_poli " +
            "left join (select ki1.no_rawat,ki1.kd_kamar,ki1.tgl_masuk,ki1.jam_masuk,ki1.tgl_keluar,ki1.jam_keluar,ki1.stts_pulang " +
            "  from kamar_inap ki1 inner join (select no_rawat,max(concat(tgl_masuk,' ',jam_masuk)) as max_masuk from kamar_inap group by no_rawat) ki2 " +
            "  on ki1.no_rawat=ki2.no_rawat and concat(ki1.tgl_masuk,' ',ki1.jam_masuk)=ki2.max_masuk) as kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat " +
            "left join kamar on kamar.kd_kamar=kamar_inap.kd_kamar left join bangsal on bangsal.kd_bangsal=kamar.kd_bangsal " +
            "left join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_inap.kd_kamar " +
            "left join (select no_rawat,max(kd_dokter) as kd_dokter from dpjp_ranap group by no_rawat) as dpjp_ranap on dpjp_ranap.no_rawat=reg_periksa.no_rawat " +
            "left join pegawai dpjp on dpjp.nik=dpjp_ranap.kd_dokter " +
            "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.status_lanjut='Ranap' or exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat)) " +
            "and (reg_periksa.tgl_registrasi between ? and ? or kamar_inap.tgl_keluar between ? and ?) " +
            "and reg_periksa.stts <> 'Belum' and ifnull(satu_sehat_encounter.id_encounter,'')=''";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;
                    String noRawat = rs.getString("no_rawat");
                    String idLokasi = resolveLokasi(rs.getString("id_lokasi_satusehat"), noRawat, rs.getString("kd_poli"));
                    if (idLokasi.isEmpty()) {
                        ctx.log("[Encounter] Lewati Ranap " + noRawat + ": mapping lokasi kamar/poli (" + rs.getString("kd_poli") + ") kosong.");
                        skipped++;
                        continue;
                    }

                    String startIso = ctx.clampIsoDateTime(rs.getString("tgl_masuk"), rs.getString("jam_masuk"));
                    String tglKeluar = SatuSehatSyncContext.safe(rs.getString("tgl_keluar"));
                    String jamKeluar = SatuSehatSyncContext.safe(rs.getString("jam_keluar"));
                    String sttsPulang = SatuSehatSyncContext.safe(rs.getString("stts_pulang"));
                    boolean discharged = !tglKeluar.isEmpty() && !tglKeluar.equals("0000-00-00")
                        && !sttsPulang.isEmpty() && !"-".equals(sttsPulang) && !"Pindah Kamar".equalsIgnoreCase(sttsPulang);
                    String endIso = discharged ? ctx.clampIsoDateTime(tglKeluar, jamKeluar) : startIso;
                    String sttsRawat = discharged ? sttsPulang : SatuSehatSyncContext.safe(rs.getString("stts"));

                    boolean ok = processSingleEncounter(
                        noRawat,
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),
                        rs.getString("kd_dokter"),
                        rs.getString("nama"),
                        rs.getString("ktpdokter"),
                        rs.getString("kd_poli"),
                        rs.getString("nm_poli"),
                        idLokasi,
                        sttsRawat,
                        "Ranap",
                        startIso,
                        endIso,
                        discharged
                    );
                    if (ok) sent++; else skipped++;
                }
            }
        } catch (Exception e) {
            ctx.log("[Encounter Ranap] Error: " + e.getMessage());
        }
        return new int[]{total, sent, skipped};
    }

    /**
     * Menyelesaikan Encounter Ralan yang sudah punya id_encounter tetapi sebelumnya tertunda finished
     * (misalnya karena belum ada diagnosa Condition saat kunjungan baru dibuat).
     */
    private void finishPendingRalan(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp, reg_periksa.kd_dokter, pegawai.nama, pegawai.no_ktp as ktpdokter, " +
            "reg_periksa.kd_poli, poliklinik.nm_poli, satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat, reg_periksa.stts, " +
            "satu_sehat_encounter.id_encounter " +
            "from satu_sehat_encounter " +
            "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli " +
            "inner join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=poliklinik.kd_poli " +
            "where (reg_periksa.status_lanjut='Ralan' and not exists (select 1 from kamar_inap where kamar_inap.no_rawat=reg_periksa.no_rawat)) " +
            "and reg_periksa.tgl_registrasi between ? and ? and reg_periksa.stts <> 'Belum' " +
            "and ifnull(satu_sehat_encounter.id_encounter,'')<>'' " +
            "and exists (select 1 from diagnosa_pasien dp where dp.no_rawat=reg_periksa.no_rawat) " +
            "and not exists (select 1 from log_satusehat ls where ls.no_rawat=reg_periksa.no_rawat and ls.jenis_resource='Encounter' and ls.aksi='FINISH' and ls.status='SUKSES')";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idLokasi = resolveLokasi(rs.getString("id_lokasi_satusehat"), noRawat, rs.getString("kd_poli"));
                    if (idEncounter.isEmpty() || idLokasi.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String startIso = ctx.clampIsoDateTime(rs.getString("tgl_registrasi"), rs.getString("jam_reg"));
                    String endIso = plusOneHourIso(rs.getString("tgl_registrasi"), rs.getString("jam_reg"), startIso);
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                    String kdPoli = SatuSehatSyncContext.safe(rs.getString("kd_poli"));
                    String nmPoli = SatuSehatSyncContext.safe(rs.getString("nm_poli"));
                    String sttsReg = SatuSehatSyncContext.safe(rs.getString("stts"));

                    boolean isBayi = isBayiVisit(nmPasien, noRm);
                    boolean isObsgyn = isObsgynVisit(noRawat, noRm, startIso, kdPoli, nmPoli, isBayi);
                    String idepisode = resolveEpisodeId(noRawat, noRm, idPasien, nmPasien, startIso, nmPoli, isBayi, isObsgyn);
                    String serviceTypeJson = buildServiceTypeJson(isBayi, isObsgyn, kdPoli, nmPoli);

                    boolean ok = sendEncounterFinished(
                        idEncounter, noRawat, noRm, "Ralan", kdPoli,
                        idPasien, nmPasien, idDokter, SatuSehatSyncContext.safe(rs.getString("nama")),
                        idLokasi, nmPoli, startIso, endIso, isBayi, isObsgyn, idepisode, serviceTypeJson
                    );
                    if (ok) {
                        fungsi.LogSatuSehat.catat(noRawat, "Encounter", "FINISH", "Ralan finished", idEncounter, "", "SUKSES", "");
                        autoCloseEpisodeIfNeeded(noRawat, noRm, nmPoli, sttsReg, isBayi, isObsgyn, idepisode);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Encounter Ralan Finish] Error: " + e.getMessage());
        }
    }

    /**
     * Memastikan Encounter Ranap yang sebelumnya masih in-progress diperbarui menjadi finished setelah pasien pulang.
     */
    private void finishCompletedRanap(String tgl1, String tgl2) {
        String sql =
            "select reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
            "ifnull(dpjp_ranap.kd_dokter, reg_periksa.kd_dokter) as kd_dokter, " +
            "ifnull(dpjp.nama, pegawai.nama) as nama, ifnull(dpjp.no_ktp, pegawai.no_ktp) as ktpdokter, " +
            "ifnull(kamar_inap.kd_kamar, reg_periksa.kd_poli) as kd_poli, " +
            "ifnull(concat(bangsal.nm_bangsal,' / ',kamar_inap.kd_kamar), 'Rawat Inap') as nm_poli, " +
            "ifnull(satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat, ifnull(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,'')) as id_lokasi_satusehat, " +
            "kamar_inap.tgl_masuk, kamar_inap.jam_masuk, kamar_inap.tgl_keluar, kamar_inap.jam_keluar, kamar_inap.stts_pulang, " +
            "satu_sehat_encounter.id_encounter " +
            "from satu_sehat_encounter " +
            "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join (select ki1.no_rawat,ki1.kd_kamar,ki1.tgl_masuk,ki1.jam_masuk,ki1.tgl_keluar,ki1.jam_keluar,ki1.stts_pulang " +
            "  from kamar_inap ki1 inner join (select no_rawat,max(concat(tgl_keluar,' ',jam_keluar)) as max_keluar from kamar_inap " +
            "  where tgl_keluar between ? and ? and stts_pulang not in ('-','Pindah Kamar','') group by no_rawat) ki2 " +
            "  on ki1.no_rawat=ki2.no_rawat and concat(ki1.tgl_keluar,' ',ki1.jam_keluar)=ki2.max_keluar) as kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat " +
            "left join kamar on kamar.kd_kamar=kamar_inap.kd_kamar left join bangsal on bangsal.kd_bangsal=kamar.kd_bangsal " +
            "left join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_inap.kd_kamar " +
            "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli " +
            "left join (select no_rawat,max(kd_dokter) as kd_dokter from dpjp_ranap group by no_rawat) as dpjp_ranap on dpjp_ranap.no_rawat=reg_periksa.no_rawat " +
            "left join pegawai dpjp on dpjp.nik=dpjp_ranap.kd_dokter " +
            "where ifnull(satu_sehat_encounter.id_encounter,'')<>'' " +
            "and not exists (select 1 from log_satusehat ls where ls.no_rawat=reg_periksa.no_rawat and ls.jenis_resource='Encounter' and ls.aksi='FINISH' and ls.status='SUKSES')";

        try (PreparedStatement ps = ctx.getConnection().prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = rs.getString("no_rawat");
                    String idEncounter = SatuSehatSyncContext.safe(rs.getString("id_encounter"));
                    String idLokasi = resolveLokasi(rs.getString("id_lokasi_satusehat"), noRawat, rs.getString("kd_poli"));
                    if (idEncounter.isEmpty() || idLokasi.isEmpty()) continue;

                    String idPasien = ctx.resolvePatient(noRawat, rs.getString("no_rkm_medis"), rs.getString("no_ktp"), rs.getString("nm_pasien"));
                    String idDokter = ctx.resolvePractitioner(rs.getString("ktpdokter"), rs.getString("kd_dokter"), "");
                    if (idPasien.isEmpty() || idDokter.isEmpty()) continue;

                    String startIso = ctx.clampIsoDateTime(rs.getString("tgl_masuk"), rs.getString("jam_masuk"));
                    String endIso = ctx.clampIsoDateTime(rs.getString("tgl_keluar"), rs.getString("jam_keluar"));
                    String nmPasien = SatuSehatSyncContext.safe(rs.getString("nm_pasien"));
                    String noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                    String kdPoli = SatuSehatSyncContext.safe(rs.getString("kd_poli"));
                    String nmPoli = SatuSehatSyncContext.safe(rs.getString("nm_poli"));
                    String sttsPulang = SatuSehatSyncContext.safe(rs.getString("stts_pulang"));

                    boolean isBayi = isBayiVisit(nmPasien, noRm);
                    boolean isObsgyn = isObsgynVisit(noRawat, noRm, startIso, kdPoli, nmPoli, isBayi);
                    String idepisode = resolveEpisodeId(noRawat, noRm, idPasien, nmPasien, startIso, nmPoli, isBayi, isObsgyn);
                    String serviceTypeJson = buildServiceTypeJson(isBayi, isObsgyn, kdPoli, nmPoli);

                    boolean ok = sendEncounterFinished(
                        idEncounter, noRawat, noRm, "Ranap", kdPoli,
                        idPasien, nmPasien, idDokter, SatuSehatSyncContext.safe(rs.getString("nama")),
                        idLokasi, nmPoli, startIso, endIso, isBayi, isObsgyn, idepisode, serviceTypeJson
                    );
                    if (ok) {
                        fungsi.LogSatuSehat.catat(noRawat, "Encounter", "FINISH", "Ranap discharged -> finished", idEncounter, "", "SUKSES", "");
                        autoCloseEpisodeIfNeeded(noRawat, noRm, nmPoli, sttsPulang, isBayi, isObsgyn, idepisode);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Encounter Ranap Finish] Error: " + e.getMessage());
        }
    }

    private boolean processSingleEncounter(
            String noRawat, String noRkmMedis, String nmPasien, String nikPasien,
            String kdDokter, String nmDokter, String ktpDokter,
            String kdPoli, String nmPoli, String idLokasi, String sttsReg,
            String statusLanjut, String startIso, String endIso, boolean bolehFinished
    ) {
        if (SatuSehatSyncContext.safe(idLokasi).isEmpty()) {
            ctx.log("[Encounter] Lewati " + noRawat + ": idLokasi SATUSEHAT kosong.");
            return false;
        }

        String idDokter = ctx.resolvePractitioner(ktpDokter, kdDokter, "");
        if (idDokter.isEmpty()) {
            ctx.log("[Encounter] Lewati " + noRawat + ": IHS dokter (" + kdDokter + ") tidak ditemukan.");
            return false;
        }

        String idPasien = ctx.resolvePatient(noRawat, noRkmMedis, nikPasien, nmPasien);
        if (idPasien.isEmpty()) {
            String err = SatuSehatSyncContext.safe(ctx.cekNik.lastErrorCreatePatient);
            ctx.log("[Encounter] Lewati " + noRawat + ": IHS pasien (" + noRkmMedis + ") tidak ditemukan" + (err.isEmpty() ? "." : " (" + err + ")"));
            return false;
        }

        boolean isRalan = "Ralan".equalsIgnoreCase(statusLanjut);
        boolean isBayi = isBayiVisit(nmPasien, noRkmMedis);
        boolean isObsgyn = isObsgynVisit(noRawat, noRkmMedis, startIso, kdPoli, nmPoli, isBayi);
        String idepisode = resolveEpisodeId(noRawat, noRkmMedis, idPasien, nmPasien, startIso, nmPoli, isBayi, isObsgyn);
        String serviceTypeJson = buildServiceTypeJson(isBayi, isObsgyn, kdPoli, nmPoli);

        String[] actClass = resolveClass(kdPoli, isRalan);

        String jsonArrived = "{" +
            "\"resourceType\": \"Encounter\"," +
            "\"status\": \"arrived\"," +
            "\"class\": {\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\": \"" + actClass[0] + "\",\"display\": \"" + actClass[1] + "\"}," +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
            "\"participant\": [{\"type\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\"code\": \"ATND\",\"display\": \"attender\"}]}],\"individual\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(nmDokter) + "\"}}]," +
            "\"period\": {\"start\": \"" + startIso + "\"}," +
            "\"location\": [{\"location\": {\"reference\": \"Location/" + idLokasi + "\",\"display\": \"" + ctx.esc(nmPoli) + "\"}}]," +
            "\"statusHistory\": [{\"status\": \"arrived\",\"period\": {\"start\": \"" + startIso + "\"" + (bolehFinished ? ",\"end\": \"" + endIso + "\"" : "") + "}}]," +
            "\"serviceProvider\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}," +
            (!idepisode.isEmpty() ? "\"episodeOfCare\": [{\"reference\": \"EpisodeOfCare/" + idepisode + "\"}]," : "") +
            "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat + "\"}]" +
        "}";

        String encounterId = ctx.postForId("/Encounter", jsonArrived);
        if (encounterId.isEmpty()) return false;

        if (!ctx.Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{noRawat, encounterId})) {
            ctx.Sequel.mengedittf2("satu_sehat_encounter", "no_rawat=?", "id_encounter=?", 2, new String[]{encounterId, noRawat});
        }
        ctx.log("[Encounter] Terkirim " + statusLanjut + " " + noRawat + " -> " + encounterId);

        String inProgressStart = plusSecondsIso(startIso, 5);
        sendEncounterInProgress(encounterId, noRawat, noRkmMedis, statusLanjut, kdPoli, idPasien, nmPasien, idDokter, nmDokter, idLokasi, nmPoli, startIso, inProgressStart, isBayi, isObsgyn, idepisode, serviceTypeJson);

        if (bolehFinished) {
            boolean finOk = sendEncounterFinished(encounterId, noRawat, noRkmMedis, statusLanjut, kdPoli, idPasien, nmPasien, idDokter, nmDokter, idLokasi, nmPoli, startIso, endIso, isBayi, isObsgyn, idepisode, serviceTypeJson);
            if (finOk) {
                fungsi.LogSatuSehat.catat(noRawat, "Encounter", "FINISH", statusLanjut + " finished", encounterId, "", "SUKSES", "");
                autoCloseEpisodeIfNeeded(noRawat, noRkmMedis, nmPoli, sttsReg, isBayi, isObsgyn, idepisode);
            }
        }
        return true;
    }

    private void sendEncounterInProgress(
            String encounterId, String noRawat, String noRkmMedis, String statusLanjut, String kdPoli,
            String idPasien, String nmPasien, String idDokter, String nmDokter,
            String idLokasi, String nmPoli, String startIso, String inProgressStart,
            boolean isBayi, boolean isObsgyn, String idepisode, String serviceTypeJson
    ) {
        boolean isRalan = "Ralan".equalsIgnoreCase(statusLanjut);
        String[] actClass = resolveClass(kdPoli, isRalan);
        String episodeIdentifier = (isObsgyn || isBayi) ? buildEpisodeIdentifierJson(noRawat, noRkmMedis, nmPoli, startIso, isRalan, idepisode, isBayi) : "";
        String serviceClassExt = getLocationServiceClassExtension(actClass[0], noRawat, kdPoli);

        String jsonInProgress = "{" +
            "\"resourceType\": \"Encounter\"," +
            "\"id\": \"" + encounterId + "\"," +
            "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat + "\"}" + episodeIdentifier + "]," +
            "\"status\": \"in-progress\"," +
            "\"class\": {\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\": \"" + actClass[0] + "\",\"display\": \"" + actClass[1] + "\"}," +
            serviceTypeJson +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
            "\"participant\": [{\"type\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\"code\": \"ATND\",\"display\": \"attender\"}]}],\"individual\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(nmDokter) + "\"}}]," +
            "\"period\": {\"start\": \"" + startIso + "\"}," +
            "\"location\": [{\"location\": {\"reference\": \"Location/" + idLokasi + "\",\"display\": \"" + ctx.esc(nmPoli) + "\"},\"period\": {\"start\": \"" + inProgressStart + "\"}," + serviceClassExt + "}]," +
            "\"statusHistory\": [{\"status\": \"arrived\",\"period\": {\"start\": \"" + startIso + "\",\"end\": \"" + inProgressStart + "\"}},{\"status\": \"in-progress\",\"period\": {\"start\": \"" + inProgressStart + "\"}}]," +
            "\"serviceProvider\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}" +
            (!idepisode.isEmpty() ? ",\"episodeOfCare\": [{\"reference\": \"EpisodeOfCare/" + idepisode + "\"}]" : "") +
        "}";

        ctx.putFhir("/Encounter/" + encounterId, jsonInProgress);
    }

    private boolean sendEncounterFinished(
            String encounterId, String noRawat, String noRkmMedis, String statusLanjut, String kdPoli,
            String idPasien, String nmPasien, String idDokter, String nmDokter,
            String idLokasi, String nmPoli, String startIso, String endIso,
            boolean isBayi, boolean isObsgyn, String idepisode, String serviceTypeJson
    ) {
        boolean isRalan = "Ralan".equalsIgnoreCase(statusLanjut);
        String[] actClass = resolveClass(kdPoli, isRalan);
        String episodeIdentifier = (isObsgyn || isBayi) ? buildEpisodeIdentifierJson(noRawat, noRkmMedis, nmPoli, startIso, isRalan, idepisode, isBayi) : "";
        String inProgressStart = plusSecondsIso(startIso, 5);

        ensureConditionsSent(encounterId, noRawat, idPasien, nmPasien);

        StringBuilder diagnosisJson = new StringBuilder();
        int diagRank = 1;
        String sqlCond =
            "select sc.id_condition, sc.kd_penyakit, ifnull(p.nm_penyakit, sc.kd_penyakit) as nm_penyakit, ifnull(dp.prioritas, 99) as prioritas " +
            "from satu_sehat_condition sc " +
            "left join diagnosa_pasien dp on sc.no_rawat=dp.no_rawat and sc.kd_penyakit=dp.kd_penyakit and sc.status=dp.status " +
            "left join penyakit p on sc.kd_penyakit=p.kd_penyakit " +
            "where sc.no_rawat=? and ifnull(sc.id_condition,'')<>'' " +
            "group by sc.id_condition " +
            "order by ifnull(dp.prioritas, 99) asc";
        try (PreparedStatement psC = ctx.getConnection().prepareStatement(sqlCond)) {
            psC.setString(1, noRawat);
            try (ResultSet rsC = psC.executeQuery()) {
                while (rsC.next()) {
                    String idCond = SatuSehatSyncContext.safe(rsC.getString("id_condition"));
                    String nmP = SatuSehatSyncContext.safe(rsC.getString("nm_penyakit"));
                    if (idCond.isEmpty()) continue;
                    if (diagnosisJson.length() > 0) diagnosisJson.append(",");
                    diagnosisJson.append("{\"condition\": {\"reference\": \"Condition/").append(idCond).append("\",")
                                 .append("\"display\": \"").append(ctx.esc(nmP)).append("\"},")
                                 .append("\"use\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\",")
                                 .append("\"code\": \"DD\",\"display\": \"Discharge diagnosis\"}]},")
                                 .append("\"rank\": ").append(diagRank).append("}");
                    diagRank++;
                }
            }
        } catch (Exception e) {
            ctx.log("[Encounter Diagnosis] Error " + noRawat + ": " + e.getMessage());
        }

        // SATUSEHAT menolak status=finished tanpa Encounter.diagnosis dengan error 400 (Rule 10457).
        if (diagnosisJson.length() == 0) {
            ctx.log("[Encounter] Finished ditunda untuk " + noRawat + " karena belum ada diagnosa Condition (tetap in-progress).");
            return false;
        }

        String ccDiag = ensureChiefComplaintDiagnosisJson(encounterId, noRawat, idPasien, nmPasien);
        if (!ccDiag.isEmpty()) {
            diagnosisJson.append(",").append(ccDiag);
        }

        String serviceClassExt = getLocationServiceClassExtension(actClass[0], noRawat, kdPoli);
        String hospitalizationJson = buildHospitalizationJson(noRawat, noRkmMedis, statusLanjut);
        String lengthJson = fungsi.SatuSehatEpisodeOfCareHelper.buildEncounterLengthJson(startIso, endIso);
        String extJson = fungsi.SatuSehatEpisodeOfCareHelper.buildEncounterExtensionsJson(
                ctx.getConnection(), noRawat, kdPoli, idepisode, "");

        String jsonFinished = "{" +
            "\"resourceType\": \"Encounter\"," +
            "\"id\": \"" + encounterId + "\"," +
            "\"identifier\": [{\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + ctx.getOrgId() + "\",\"value\": \"" + noRawat + "\"}" + episodeIdentifier + "]," +
            "\"status\": \"finished\"," +
            "\"class\": {\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\": \"" + actClass[0] + "\",\"display\": \"" + actClass[1] + "\"}," +
            serviceTypeJson +
            "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
            "\"participant\": [{\"type\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\"code\": \"ATND\",\"display\": \"attender\"}]}],\"individual\": {\"reference\": \"Practitioner/" + idDokter + "\",\"display\": \"" + ctx.esc(nmDokter) + "\"}}]," +
            "\"diagnosis\": [" + diagnosisJson + "]," +
            "\"period\": {\"start\": \"" + startIso + "\",\"end\": \"" + endIso + "\"}," +
            (lengthJson.isEmpty() ? "" : lengthJson.substring(1) + ",") +
            "\"location\": [{\"location\": {\"reference\": \"Location/" + idLokasi + "\",\"display\": \"" + ctx.esc(nmPoli) + "\"},\"period\": {\"start\": \"" + inProgressStart + "\",\"end\": \"" + endIso + "\"}," + serviceClassExt + "}]," +
            "\"statusHistory\": [" +
                "{\"status\": \"arrived\",\"period\": {\"start\": \"" + startIso + "\",\"end\": \"" + inProgressStart + "\"}}," +
                "{\"status\": \"in-progress\",\"period\": {\"start\": \"" + inProgressStart + "\",\"end\": \"" + endIso + "\"}}," +
                "{\"status\": \"finished\",\"period\": {\"start\": \"" + endIso + "\",\"end\": \"" + endIso + "\"}}" +
            "]," +
            "\"serviceProvider\": {\"reference\": \"Organization/" + ctx.getOrgId() + "\"}" +
            hospitalizationJson +
            extJson +
            (!idepisode.isEmpty() ? ",\"episodeOfCare\": [{\"reference\": \"EpisodeOfCare/" + idepisode + "\"}]" : "") +
        "}";

        JsonNode res = ctx.putFhir("/Encounter/" + encounterId, jsonFinished);
        return res != null && !SatuSehatSyncContext.safe(res.path("id").asText()).isEmpty();
    }

    private String ensureChiefComplaintDiagnosisJson(String encounterId, String noRawat, String idPasien, String nmPasien) {
        String idCond = "";
        String keluhan = "";
        try (PreparedStatement ps = ctx.getConnection().prepareStatement(
                "select ifnull(id_condition,'') id_cond, ifnull(keluhan,'') keluhan from satu_sehat_condition_keluhan where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    idCond = SatuSehatSyncContext.safe(rs.getString("id_cond"));
                    keluhan = SatuSehatSyncContext.safe(rs.getString("keluhan"));
                }
            }
        } catch (Exception ignored) {}

        if (idCond.isEmpty()) {
            keluhan = fungsi.SatuSehatEpisodeOfCareHelper.resolveChiefComplaintText(ctx.getConnection(), noRawat);
            if (keluhan.isEmpty()) return "";
            String jsonCond = "{" +
                "\"resourceType\": \"Condition\"," +
                "\"clinicalStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\": \"active\",\"display\": \"Active\"}]}," +
                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\": \"problem-list-item\",\"display\": \"Problem List Item\"}]}]," +
                "\"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"404684003\",\"display\": \"Clinical finding\"}],\"text\": \"" + ctx.esc(keluhan) + "\"}," +
                "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + encounterId + "\"}" +
            "}";
            idCond = ctx.postForId("/Condition", jsonCond);
            if (!idCond.isEmpty()) {
                try (PreparedStatement w = ctx.getConnection().prepareStatement(
                        "replace into satu_sehat_condition_keluhan (no_rawat,keluhan,id_condition,tgl_kirim) values (?,?,?,now())")) {
                    w.setString(1, noRawat);
                    w.setString(2, keluhan);
                    w.setString(3, idCond);
                    w.executeUpdate();
                } catch (Exception ignored) {}
            }
        }
        if (idCond.isEmpty()) return "";
        return "{\"condition\": {\"reference\": \"Condition/" + idCond + "\",\"display\": \"" + ctx.esc(keluhan) + "\"},"
                + "\"use\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\",\"code\": \"CC\",\"display\": \"Chief Complaint\"}]}}";
    }

    /**
     * Auto-kirim Condition dari diagnosa_pasien yang belum tersimpan di satu_sehat_condition
     * sebelum mengirim Encounter status finished (sama seperti SatuSehatKirimEncounter).
     */
    private void ensureConditionsSent(String encounterId, String noRawat, String idPasien, String nmPasien) {
        String sqlDiag =
            "select diagnosa_pasien.kd_penyakit, ifnull(penyakit.nm_penyakit,'') as nm_penyakit, diagnosa_pasien.status, " +
            "reg_periksa.tgl_registrasi, reg_periksa.jam_reg " +
            "from diagnosa_pasien " +
            "inner join reg_periksa on diagnosa_pasien.no_rawat=reg_periksa.no_rawat " +
            "inner join penyakit on diagnosa_pasien.kd_penyakit=penyakit.kd_penyakit " +
            "left join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat " +
            "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit and satu_sehat_condition.status=diagnosa_pasien.status " +
            "where diagnosa_pasien.no_rawat=? and ifnull(satu_sehat_condition.id_condition, '') = ''";
        try (PreparedStatement psDiag = ctx.getConnection().prepareStatement(sqlDiag)) {
            psDiag.setString(1, noRawat);
            try (ResultSet rsDiag = psDiag.executeQuery()) {
                while (rsDiag.next()) {
                    String kdPenyakit = rsDiag.getString("kd_penyakit");
                    String nmPenyakit = SatuSehatSyncContext.safe(rsDiag.getString("nm_penyakit"));
                    String stts = rsDiag.getString("status");

                    String kdSs = SatuSehatSyncContext.safe(kdPenyakit).replace(" ", "").toUpperCase();
                    if (kdSs.startsWith("O09")) kdSs = kdSs.replaceFirst("O09", "Z35");
                    if (kdSs.isEmpty()) continue;

                    String tglReg = SatuSehatSyncContext.safe(rsDiag.getString("tgl_registrasi"));
                    String jamReg = SatuSehatSyncContext.safe(rsDiag.getString("jam_reg"));
                    String tglIso = tglReg.length() >= 10 ? tglReg.substring(0, 10) + "T" + (jamReg.length() >= 8 ? jamReg.substring(0, 8) : "00:00:00") + "+07:00" : "";
                    String tglJson = tglIso.isEmpty() ? "" : ",\"onsetDateTime\": \"" + tglIso + "\",\"recordedDate\": \"" + tglIso + "\"";

                    String jsonCond = "{" +
                        "\"resourceType\": \"Condition\"," +
                        "\"clinicalStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\": \"active\",\"display\": \"Active\"}]}," +
                        "\"verificationStatus\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\",\"code\": \"confirmed\",\"display\": \"Confirmed\"}]}," +
                        "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\": \"encounter-diagnosis\",\"display\": \"Encounter Diagnosis\"}]}]," +
                        "\"code\": {\"coding\": [{\"system\": \"http://hl7.org/fhir/sid/icd-10\",\"code\": \"" + ctx.esc(kdSs) + "\",\"display\": \"" + ctx.esc(nmPenyakit) + "\"}]}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\",\"display\": \"" + ctx.esc(nmPasien) + "\"}," +
                        "\"encounter\": {\"reference\": \"Encounter/" + encounterId + "\",\"display\": \"Diagnosa " + ctx.esc(nmPasien) + " selama kunjungan\"}" +
                        tglJson +
                    "}";

                    String idCond = ctx.postForId("/Condition", jsonCond);
                    if (!idCond.isEmpty()) {
                        ctx.Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{noRawat, kdPenyakit, stts, idCond});
                        ctx.log("[Condition] Auto-kirim " + noRawat + " (" + kdPenyakit + ") -> " + idCond);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[Condition Auto-Kirim] Error " + noRawat + ": " + e.getMessage());
        }
    }

    private String resolveLokasi(String idLokasiAwal, String noRawat, String kdKamarOrPoli) {
        String idLokasi = SatuSehatSyncContext.safe(idLokasiAwal);
        if (idLokasi.isEmpty() && !SatuSehatSyncContext.safe(kdKamarOrPoli).isEmpty()) {
            idLokasi = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", kdKamarOrPoli));
        }
        if (idLokasi.isEmpty()) {
            idLokasi = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                "select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar " +
                "where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", noRawat));
        }
        if (idLokasi.isEmpty() && !SatuSehatSyncContext.safe(kdKamarOrPoli).isEmpty()) {
            idLokasi = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", kdKamarOrPoli));
        }
        return idLokasi;
    }

    private String getLocationServiceClassExtension(String classCode, String noRawat, String kdKamarOrPoli) {
        if ("IMP".equalsIgnoreCase(classCode)) {
            String kelasKamar = "";
            if (kdKamarOrPoli != null && !kdKamarOrPoli.trim().isEmpty()) {
                kelasKamar = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select kelas from kamar where kd_kamar=?", kdKamarOrPoli));
            }
            if (kelasKamar.isEmpty()) {
                kelasKamar = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                    "select kamar.kelas from kamar_inap inner join kamar on kamar.kd_kamar=kamar_inap.kd_kamar " +
                    "where kamar_inap.no_rawat=? order by kamar_inap.tgl_masuk desc limit 1", noRawat));
            }
            String code = "3";
            String display = "Kelas 3";
            String kLower = kelasKamar.toLowerCase();
            if (kLower.contains("vvip")) {
                code = "vvip";
                display = "Kelas VVIP";
            } else if (kLower.contains("vip")) {
                code = "vip";
                display = "Kelas VIP";
            } else if (kLower.contains("1")) {
                code = "1";
                display = "Kelas 1";
            } else if (kLower.contains("2")) {
                code = "2";
                display = "Kelas 2";
            } else if (kLower.contains("3")) {
                code = "3";
                display = "Kelas 3";
            } else if (kLower.contains("icu")) {
                code = "icu";
                display = "ICU";
            } else if (kLower.contains("nicu")) {
                code = "nicu";
                display = "NICU";
            } else if (kLower.contains("picu")) {
                code = "picu";
                display = "PICU";
            }

            return "\"extension\": [{" +
                "\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/ServiceClass\"," +
                "\"extension\": [" +
                    "{\"url\": \"value\",\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationServiceClass-Inpatient\",\"code\": \"" + code + "\",\"display\": \"" + display + "\"}]}}," +
                    "{\"url\": \"upgradeClassIndicator\",\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationUpgradeClass\",\"code\": \"kelas-tetap\",\"display\": \"Kelas Tetap Perawatan\"}]}}" +
                "]" +
            "}]";
        }
        return "\"extension\": [{" +
            "\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/ServiceClass\"," +
            "\"extension\": [" +
                "{\"url\": \"value\",\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationServiceClass-Outpatient\",\"code\": \"reguler\",\"display\": \"Kelas Reguler\"}]}}," +
                "{\"url\": \"upgradeClassIndicator\",\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationUpgradeClass\",\"code\": \"kelas-tetap\",\"display\": \"Kelas Tetap Perawatan\"}]}}" +
            "]" +
        "}]";
    }

    private String buildHospitalizationJson(String noRawat, String noRkmMedis, String statusLanjut) {
        boolean isRanap = "Ranap".equalsIgnoreCase(statusLanjut);
        String code = "";
        String display = "";
        String sttsPulang = isRanap ? ctx.episodeHelper.getStatusPulangRanap(noRawat) : "";
        boolean meninggal = ctx.episodeHelper.isPasienMeninggal(noRawat, noRkmMedis, "");
        if (isRanap) {
            if (meninggal) {
                code = "exp";
                display = "Expired";
            } else if (fungsi.SatuSehatEpisodeOfCareHelper.isStatusPulangSembuh(sttsPulang)) {
                code = "home";
                display = "Home";
            } else if ("Rujuk".equalsIgnoreCase(sttsPulang)) {
                code = "other-hcf";
                display = "Other healthcare facility";
            } else if (fungsi.SatuSehatEpisodeOfCareHelper.isStatusPulangBatal(sttsPulang)) {
                code = "aadvice";
                display = "Left against advice";
            }
        }

        String rencanaKontrolText = "";
        if (!meninggal && (code.isEmpty() || "home".equals(code))) {
            boolean bolehCekKontrol = !isRanap
                    || "home".equals(code)
                    || (!"Rujuk".equalsIgnoreCase(sttsPulang) && !fungsi.SatuSehatEpisodeOfCareHelper.isStatusPulangBatal(sttsPulang));
            if (bolehCekKontrol) {
                rencanaKontrolText = fungsi.SatuSehatEpisodeOfCareHelper.resolveRencanaKontrolText(
                        ctx.getConnection(), noRawat, noRkmMedis, isRanap);
                if (code.isEmpty() && !rencanaKontrolText.isEmpty()) {
                    code = "home";
                    display = "Home";
                }
            }
        }
        if (code.isEmpty()) {
            return "";
        }
        String textField = ("home".equals(code) && !rencanaKontrolText.isEmpty())
                ? ",\"text\": \"" + ctx.esc(rencanaKontrolText.replace('\r', ' ').replace('\n', ' ').trim()) + "\""
                : "";
        return ",\"hospitalization\": {\"dischargeDisposition\": {\"coding\": [{" +
            "\"system\": \"http://terminology.hl7.org/CodeSystem/discharge-disposition\"," +
            "\"code\": \"" + code + "\"," +
            "\"display\": \"" + display + "\"" +
        "}]" + textField + "}}";
    }

    private boolean isBayiVisit(String nmPasien, String noRkmMedis) {
        String nmLower = SatuSehatSyncContext.safe(nmPasien).toLowerCase();
        if (nmLower.startsWith("by ") || nmLower.startsWith("by.") || nmLower.startsWith("bayi ")) {
            return true;
        }
        return ctx.Sequel.cariInteger("select count(1) from pasien_bayi where no_rkm_medis=?", noRkmMedis) > 0;
    }

    private boolean isObsgynVisit(String noRawat, String noRkmMedis, String startIso, String kdPoli, String nmPoli, boolean isBayi) {
        if (isBayi) return false;
        String kdLower = SatuSehatSyncContext.safe(kdPoli).toLowerCase();
        String nmLower = SatuSehatSyncContext.safe(nmPoli).toLowerCase();
        if (kdLower.contains("obs") || kdLower.contains("obg") || kdLower.equals("u0028")
                || nmLower.contains("obs") || nmLower.contains("obg") || nmLower.contains("kandungan")
                || nmLower.contains("kebidanan") || nmLower.contains("kia") || nmLower.contains("hamil")
                || nmLower.contains("bersalin") || nmLower.contains("vk") || nmLower.contains("nifas")) {
            return true;
        }
        return ctx.episodeHelper.isMelahirkanPadaKunjunganIni(noRawat)
            || ctx.episodeHelper.isKunjunganPNC(noRawat, noRkmMedis, startIso, nmPoli)
            || ctx.Sequel.cariInteger("select count(1) from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC')", noRawat) > 0;
    }

    private String resolveEpisodeId(String noRawat, String noRkmMedis, String idPasien, String nmPasien, String startIso, String nmPoli, boolean isBayi, boolean isObsgyn) {
        if (isBayi) {
            String ep = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='NEO' or tipe='Neonate') limit 1", noRawat));
            if (ep.isEmpty()) {
                ep = SatuSehatSyncContext.safe(ctx.episodeHelper.getOrCreateEpisodeOfCareNeonate(noRawat, idPasien, nmPasien, startIso));
            }
            return ep;
        }
        if (isObsgyn) {
            String ep = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawat));
            if (ep.isEmpty()) {
                ep = SatuSehatSyncContext.safe(ctx.episodeHelper.getOrCreateEpisodeOfCareObgyn(noRawat, noRkmMedis, idPasien, nmPasien, startIso, nmPoli));
            }
            return ep;
        }
        return "";
    }

    private void autoCloseEpisodeIfNeeded(String noRawat, String noRm, String nmPoli, String sttsReg, boolean isBayi, boolean isOBG, String idepisode) {
        try {
            if (isBayi) {
                if (idepisode == null || idepisode.trim().isEmpty()) {
                    idepisode = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='NEO' or tipe='Neonate') limit 1", noRawat));
                }
                if (!idepisode.isEmpty()) {
                    String tglMulai = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select substring(tanggal,1,10) from satu_sehat_episodeofcare where id_episodeofcare=? limit 1", idepisode));
                    String tglReg = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=? limit 1", noRawat));
                    String kesiapan = ctx.episodeHelper.cekKesiapanTutupEpisode(noRawat, "NEO", noRm, tglReg, idepisode, tglMulai);
                    if ((kesiapan != null && kesiapan.startsWith("SIAP TUTUP")) || ctx.episodeHelper.isPasienMeninggal(noRawat, noRm, "")) {
                        if (!ctx.episodeHelper.isEpisodeAlreadyClosed(idepisode, noRawat)) {
                            ctx.episodeHelper.patchCloseEpisodeOfCare(idepisode, noRawat, "finished");
                            ctx.log("[EpisodeOfCare] Auto-close NEO " + noRawat + " -> " + idepisode);
                        }
                    }
                }
            } else if (isOBG) {
                if (idepisode == null || idepisode.trim().isEmpty()) {
                    idepisode = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawat));
                }
                if (!idepisode.isEmpty()) {
                    String tipeEp = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select tipe from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat=? limit 1", idepisode, noRawat));
                    if (tipeEp.isEmpty()) {
                        tipeEp = ctx.episodeHelper.getTipeEpisodeObgyn(noRawat, noRm, "", nmPoli);
                    }
                    String closeStatus = ctx.episodeHelper.resolveAutoCloseStatus(noRawat, tipeEp, noRm, "", sttsReg);
                    if (closeStatus != null && !ctx.episodeHelper.isEpisodeAlreadyClosed(idepisode, noRawat)) {
                        ctx.episodeHelper.patchCloseEpisodeOfCare(idepisode, noRawat, closeStatus);
                        ctx.log("[EpisodeOfCare] Auto-close " + tipeEp + " (" + closeStatus + ") " + noRawat + " -> " + idepisode);
                    }
                }
            } else if (ctx.episodeHelper.isPasienMeninggal(noRawat, noRm, "")) {
                for (String tipe : new String[]{"PNC", "ANC"}) {
                    String[] activeLocal = ctx.episodeHelper.findActiveEpisodeOfCareDetailLocal(noRm, tipe, "");
                    if (activeLocal != null && !ctx.episodeHelper.isEpisodeAlreadyClosed(activeLocal[0], noRawat)) {
                        ctx.episodeHelper.patchCloseEpisodeOfCare(activeLocal[0], noRawat, "finished");
                        ctx.log("[EpisodeOfCare] Auto-close " + tipe + " (Pasien Meninggal) " + noRawat + " -> " + activeLocal[0]);
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[EpisodeOfCare] Error auto-close: " + e.getMessage());
        }
    }

    private static String[] resolveClass(String kdPoli, boolean isRalan) {
        if (SatuSehatSyncContext.safe(kdPoli).toUpperCase().startsWith("IGDK")) {
            return new String[]{"EMER", "emergency"};
        }
        return isRalan ? new String[]{"AMB", "ambulatory"} : new String[]{"IMP", "inpatient encounter"};
    }

    private static String buildServiceTypeJson(boolean isBayi, boolean isObsgyn, String kdPoli, String nmPoli) {
        String kd = SatuSehatSyncContext.safe(kdPoli).toLowerCase();
        String nm = SatuSehatSyncContext.safe(nmPoli).toLowerCase();
        if (isBayi) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"840586005\",\"display\": \"Neonatal service\"}]},";
        }
        if (nm.contains("anak") || kd.equals("u0029")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394537008\",\"display\": \"Pediatric medicine\"}]},";
        }
        if (isObsgyn || nm.contains("obs") || nm.contains("obg") || nm.contains("kandungan")
                || nm.contains("kebidanan") || nm.contains("kia") || nm.contains("hamil") || kd.equals("u0028")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394585009\",\"display\": \"Obstetrics and gynecology\"}]},";
        }
        if (nm.contains("bedah") || kd.equals("u0032")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394609007\",\"display\": \"General surgery\"}]},";
        }
        if (nm.contains("jantung")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394579002\",\"display\": \"Cardiology\"}]},";
        }
        return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"419192003\",\"display\": \"Internal medicine\"}]},";
    }

    private String buildEpisodeIdentifierJson(String noRawat, String noRkmMedis, String nmPoli, String tglReg, boolean isRalan, String idepisode, boolean isBayi) {
        if (idepisode == null || idepisode.trim().isEmpty()) {
            return "";
        }
        if (isBayi) {
            return ",{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/neonate\",\"value\": \"" +
                ctx.episodeHelper.getKodeKunjunganFhir(noRawat, "NEO", noRkmMedis, "") + "\"}";
        }
        if (!isRalan) {
            return "";
        }
        String tipeEp = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi("select tipe from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat=? limit 1", idepisode, noRawat));
        if (tipeEp.isEmpty()) {
            tipeEp = ctx.episodeHelper.getTipeEpisodeObgyn(noRawat, noRkmMedis, tglReg, nmPoli);
        }
        if ("PNC".equalsIgnoreCase(tipeEp)) {
            // SATUSEHAT menolak identifier system episodeofcare/PNC dengan value 'KF1' (RuleNumber: 10117)
            return "";
        }
        return ",{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/ANC\",\"value\": \"" +
            ctx.episodeHelper.hitungUrutanKunjunganANC(noRawat, idepisode, noRkmMedis, "") + "\"}";
    }

    private String plusOneHourIso(String tgl, String jam, String fallbackIso) {
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            SimpleDateFormat out = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            Date d = in.parse(tgl + " " + jam);
            Calendar cal = Calendar.getInstance();
            cal.setTime(d);
            cal.add(Calendar.HOUR, 1);
            Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
            Date target = cal.getTime().after(nowSafe) ? nowSafe : cal.getTime();
            return out.format(target);
        } catch (Exception e) {
            return fallbackIso;
        }
    }

    private static String plusSecondsIso(String iso, int sec) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            Date d = fmt.parse(iso);
            Calendar cal = Calendar.getInstance();
            cal.setTime(d);
            cal.add(Calendar.SECOND, sec);
            return fmt.format(cal.getTime());
        } catch (Exception e) {
            return iso;
        }
    }
}
