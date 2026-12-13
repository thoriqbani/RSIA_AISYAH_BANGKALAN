package khanzahmsservicesatusehat;

import fungsi.SatuSehatEpisodeOfCareHelper;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sinkronisasi EpisodeOfCare berbasis mapping diagnosa (satu_sehat_mapping_diagnosa_episode),
 * menyamakan logika modul manual SatuSehatKirimEpisodeOfCare:
 * - Membuat/melanjutkan EpisodeOfCare untuk diagnosa yang sudah ter-mapping dan punya Condition
 * - Menutup otomatis EpisodeOfCare yang sudah berstatus SIAP TUTUP via PATCH (finished/cancelled)
 */
public class ServiceEpisodeOfCareSync {
    private final SatuSehatSyncContext ctx;

    public ServiceEpisodeOfCareSync(SatuSehatSyncContext ctx) {
        this.ctx = ctx;
    }

    public void sync(String tgl1, String tgl2) {
        ctx.log("[EpisodeOfCare] Memproses sinkronisasi & penutupan otomatis (" + tgl1 + " s.d. " + tgl2 + ")...");
        Connection conn = ctx.getConnection();

        String sql =
            "select reg_periksa.tgl_registrasi, reg_periksa.jam_reg, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp as ktp_pasien, reg_periksa.kd_dokter, " +
            "pegawai.no_ktp as ktp_dokter, pegawai.nama as nm_dokter, " +
            "ref.kode as kode_episode, ref.system_url, ref.display as display_episode, " +
            "ifnull(substring(satu_sehat_episodeofcare.tanggal,1,10), DATE_FORMAT(reg_periksa.tgl_registrasi,'%Y-%m-%d')) as tgl_mulai, " +
            "ifnull(satu_sehat_condition.id_condition,'') as id_condition, " +
            "ifnull(satu_sehat_episodeofcare.id_episodeofcare,'') as id_episodeofcare, " +
            "reg_periksa.stts as stts_reg " +
            "from reg_periksa " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter " +
            "inner join diagnosa_pasien on diagnosa_pasien.no_rawat=reg_periksa.no_rawat " +
            "inner join satu_sehat_mapping_diagnosa_episode map on map.kd_penyakit=diagnosa_pasien.kd_penyakit " +
            "inner join satu_sehat_ref_episodeofcare_type ref on map.kode_episode=ref.kode " +
            "inner join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat " +
            "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit " +
            "left join satu_sehat_episodeofcare on satu_sehat_episodeofcare.no_rawat=reg_periksa.no_rawat " +
            "and satu_sehat_episodeofcare.tipe=ref.kode " +
            "left join (select no_rawat, max(tgl_keluar) as tgl_keluar from kamar_inap group by no_rawat) ki on ki.no_rawat=reg_periksa.no_rawat " +
            "where (reg_periksa.tgl_registrasi between ? and ? or ki.tgl_keluar between ? and ?) " +
            "and ifnull(satu_sehat_condition.id_condition,'')<>'' " +
            "group by reg_periksa.no_rawat, ref.kode " +
            "order by reg_periksa.tgl_registrasi, ref.kode";

        List<String[]> rows = new ArrayList<>();
        Set<String> allNoRm = new HashSet<>();
        Set<String> rmWithEmptyEp = new HashSet<>();
        String minBoundDate = tgl1;
        String maxBoundDate = tgl2;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, tgl1);
            ps.setString(4, tgl2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String tglReg = SatuSehatSyncContext.safe(rs.getString("tgl_registrasi"));
                    String jamReg = SatuSehatSyncContext.safe(rs.getString("jam_reg"));
                    String noRawat = SatuSehatSyncContext.safe(rs.getString("no_rawat"));
                    String noRm = SatuSehatSyncContext.safe(rs.getString("no_rkm_medis"));
                    String tglMulai = SatuSehatSyncContext.safe(rs.getString("tgl_mulai"));
                    String idEp = SatuSehatSyncContext.safe(rs.getString("id_episodeofcare"));

                    rows.add(new String[]{
                        tglReg,
                        jamReg,
                        noRawat,
                        noRm,
                        SatuSehatSyncContext.safe(rs.getString("nm_pasien")),
                        SatuSehatSyncContext.safe(rs.getString("ktp_pasien")),
                        SatuSehatSyncContext.safe(rs.getString("kd_dokter")),
                        SatuSehatSyncContext.safe(rs.getString("ktp_dokter")),
                        SatuSehatSyncContext.safe(rs.getString("nm_dokter")),
                        SatuSehatSyncContext.safe(rs.getString("kode_episode")),
                        SatuSehatSyncContext.safe(rs.getString("system_url")),
                        SatuSehatSyncContext.safe(rs.getString("display_episode")),
                        tglMulai,
                        SatuSehatSyncContext.safe(rs.getString("id_condition")),
                        idEp,
                        SatuSehatSyncContext.safe(rs.getString("stts_reg"))
                    });

                    if (!noRm.isEmpty()) {
                        allNoRm.add(noRm);
                        if (idEp.isEmpty()) {
                            rmWithEmptyEp.add(noRm);
                        }
                    }
                    if (tglMulai.length() >= 10 && tglMulai.substring(0, 10).compareTo(minBoundDate) < 0) {
                        minBoundDate = tglMulai.substring(0, 10);
                    }
                    if (tglReg.length() >= 10) {
                        String r10 = tglReg.substring(0, 10);
                        if (r10.compareTo(minBoundDate) < 0) minBoundDate = r10;
                        if (r10.compareTo(maxBoundDate) > 0) maxBoundDate = r10;
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[EpisodeOfCare] Error query data: " + e.getMessage());
            return;
        }

        if (rows.isEmpty()) {
            return;
        }

        int createdOrLinked = 0;
        Map<String, String> resolvedPatientCache = new HashMap<>();

        // 1. Kirim / lanjutkan EpisodeOfCare yang belum memiliki id_episodeofcare
        for (String[] r : rows) {
            if (!r[14].isEmpty()) {
                continue;
            }
            try {
                String noRawat = r[2];
                String noRm = r[3];
                String nmPasien = r[4];
                String ktpPasien = r[5];
                String kdDokter = r[6];
                String ktpDokter = r[7];
                String nmDokter = r[8];
                String kodeEpisode = r[9];
                String systemUrl = r[10];
                String displayEpisode = r[11];
                String tglMulai = r[12];
                String idCondition = r[13];
                String sttsReg = r[15];

                String idPasien = resolvedPatientCache.computeIfAbsent(
                    noRawat + "#" + noRm,
                    k -> ctx.resolvePatient(noRawat, noRm, ktpPasien, nmPasien)
                );
                String idDokter = ctx.resolvePractitioner(ktpDokter, kdDokter, "");
                if (idPasien.isEmpty()) {
                    continue;
                }

                String tglStartIso = (tglMulai.isEmpty() ? r[0] : tglMulai) + "T00:00:00+07:00";
                String epId = ctx.episodeHelper.getOrCreateEpisodeOfCare(
                    noRawat, kodeEpisode, systemUrl, displayEpisode,
                    idPasien, nmPasien, idDokter, nmDokter,
                    idCondition, tglStartIso, sttsReg
                );
                if (epId != null && !epId.trim().isEmpty()) {
                    r[14] = epId.trim();
                    String tglMulaiDb = SatuSehatSyncContext.safe(ctx.Sequel.cariIsi(
                        "select substring(tanggal,1,10) from satu_sehat_episodeofcare where no_rawat=? and tipe=? limit 1",
                        noRawat, kodeEpisode
                    ));
                    if (!tglMulaiDb.isEmpty()) {
                        r[12] = tglMulaiDb;
                        if (tglMulaiDb.compareTo(minBoundDate) < 0) {
                            minBoundDate = tglMulaiDb;
                        }
                    }
                    createdOrLinked++;
                    ctx.log("[EpisodeOfCare] Terkirim " + noRawat + " (" + kodeEpisode + ") -> " + r[14]);
                }
            } catch (Exception e) {
                ctx.log("[EpisodeOfCare] Error kirim " + r[2] + " (" + r[9] + "): " + e.getMessage());
            }
        }

        // 2. Evaluasi kesiapan tutup & auto-close episode yang SIAP TUTUP menggunakan BatchContext
        int closedCount = 0;
        try {
            SatuSehatEpisodeOfCareHelper.BatchContext batchCtx = ctx.episodeHelper.createBatchContext(conn);
            batchCtx.loadClosedLogs();
            minBoundDate = batchCtx.loadLatestLocalEpisodesAndExpandMinDate(rmWithEmptyEp, minBoundDate);
            batchCtx.loadClinicalData(allNoRm, minBoundDate, maxBoundDate);

            for (String[] r : rows) {
                String tglReg = r[0];
                String jamReg = r[1];
                String noRawat = r[2];
                String noRm = r[3];
                String nmPasien = r[4];
                String ktpPasien = r[5];
                String kodeEpisode = r[9];
                String tglMulai = r[12];
                String idEpisode = r[14];
                String sttsReg = r[15];

                if (idEpisode.isEmpty()) {
                    continue;
                }

                int urutan = batchCtx.hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRm, tglMulai, tglReg, jamReg);
                String kesiapan = batchCtx.cekKesiapanTutupEpisode(
                    noRawat, kodeEpisode, noRm, tglReg, idEpisode, tglMulai, sttsReg, urutan
                );
                if (!kesiapan.startsWith("SIAP TUTUP")) {
                    continue;
                }

                String statusTutup = ctx.episodeHelper.getEpisodeCloseStatus(noRawat, noRm, tglMulai, sttsReg);
                if (!ctx.episodeHelper.isEpisodeAlreadyClosed(idEpisode, noRawat)) {
                    boolean ok = ctx.episodeHelper.patchCloseEpisodeOfCare(idEpisode, noRawat, statusTutup);
                    if (ok) {
                        closedCount++;
                        ctx.log("[EpisodeOfCare] Auto-close " + noRawat + " (" + kodeEpisode + ", " + statusTutup + ") -> " + idEpisode + " [" + kesiapan + "]");
                    } else {
                        String idPasien = resolvedPatientCache.computeIfAbsent(
                            noRawat + "#" + noRm,
                            k -> ctx.resolvePatient(noRawat, noRm, ktpPasien, nmPasien)
                        );
                        String res = ctx.episodeHelper.tutupEpisodeByTipe(noRawat, kodeEpisode, noRm, idPasien, tglReg, statusTutup);
                        if (res.startsWith("OK:")) {
                            closedCount++;
                            ctx.log("[EpisodeOfCare] Auto-close fallback " + noRawat + " (" + kodeEpisode + ") -> " + res.substring(3));
                        }
                    }
                }
            }
        } catch (Exception e) {
            ctx.log("[EpisodeOfCare] Error evaluasi auto-close: " + e.getMessage());
        }

        if (createdOrLinked > 0 || closedCount > 0) {
            ctx.log("[EpisodeOfCare] Selesai: " + createdOrLinked + " terkirim/terhubung, " + closedCount + " ditutup.");
        }
    }
}
