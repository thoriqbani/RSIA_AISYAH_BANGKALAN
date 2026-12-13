package khanzahmsservicesatusehat;

import fungsi.koneksiDB;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JButton;
import javax.swing.Timer;

/**
 * Layanan Background Sinkronisasi SATUSEHAT RSIA Esto Ebhu.
 * Mengorkestrasi modul Encounter, Klinis, Penunjang, Farmasi & Vaksin, serta Dokumen RME & Consent
 * sesuai logika pengiriman manual terbaru RSIA Esto Ebhu.
 */
public class frmUtama extends javax.swing.JFrame {
    private final SimpleDateFormat tanggalFormat = new SimpleDateFormat("yyyy-MM-dd");
    private final SimpleDateFormat timestampFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SatuSehat-Background-Sync");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isSyncing = new AtomicBoolean(false);
    private volatile String lastAutoDate = "";
    private volatile String lastMasterMedDate = "";
    private volatile String lastMedBatchSlot = "";
    private volatile String lastFullSyncSlot = "";

    private SatuSehatSyncContext ctx;
    private ServiceEncounterSync encounterSync;
    private ServiceKlinisSync klinisSync;
    private ServiceEpisodeOfCareSync episodeSync;
    private ServicePenunjangSync penunjangSync;
    private ServiceFarmasiSync farmasiSync;
    private ServiceDokumenRMESync dokumenSync;

    public frmUtama() {
        initComponents();
        setSize(680, 380);

        Date now = new Date();
        String today = tanggalFormat.format(now);
        Tanggal1.setText(today);
        Tanggal2.setText(today);
        lastAutoDate = today;

        initServices();
        jam();
    }

    private void initServices() {
        ctx = new SatuSehatSyncContext(TeksArea);
        encounterSync = new ServiceEncounterSync(ctx);
        klinisSync = new ServiceKlinisSync(ctx);
        episodeSync = new ServiceEpisodeOfCareSync(ctx);
        penunjangSync = new ServicePenunjangSync(ctx);
        farmasiSync = new ServiceFarmasiSync(ctx);
        dokumenSync = new ServiceDokumenRMESync(ctx);
        if (!koneksiDB.ensureAlive()) {
            ctx.log("[PERINGATAN] Koneksi database gagal! Periksa setting/database.xml di folder kerja saat ini.");
        } else {
            ctx.log("Database terhubung. Target SATUSEHAT: " + ctx.getLink() + " (OrgID: " + ctx.getOrgId() + ")");
        }
        ctx.log("Service SATUSEHAT siap. Jadwal otomatis tiap 4 jam (menit 01), cek Medication/Batch baru tiap 15 menit, & reset harian.");
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        TeksArea = new javax.swing.JTextArea();
        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        Tanggal1 = new javax.swing.JTextField();
        jLabel3 = new javax.swing.JLabel();
        Tanggal2 = new javax.swing.JTextField();
        jLabel2 = new javax.swing.JLabel();
        btnKirimSekarang = new javax.swing.JButton();
        btnKirimMedication = new javax.swing.JButton();
        jButton1 = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("SIMKES Khanza Service Satu Sehat");

        TeksArea.setColumns(20);
        TeksArea.setRows(5);
        TeksArea.setEditable(false);
        jScrollPane1.setViewportView(TeksArea);

        getContentPane().add(jScrollPane1, java.awt.BorderLayout.CENTER);

        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        jLabel1.setText("Tanggal :");
        jLabel1.setPreferredSize(new Dimension(65, 23));
        jPanel1.add(jLabel1);

        Tanggal1.setPreferredSize(new Dimension(95, 23));
        jPanel1.add(Tanggal1);

        jLabel3.setText("s.d.");
        jLabel3.setPreferredSize(new Dimension(26, 23));
        jPanel1.add(jLabel3);

        Tanggal2.setPreferredSize(new Dimension(95, 23));
        jPanel1.add(Tanggal2);

        jLabel2.setPreferredSize(new Dimension(10, 23));
        jPanel1.add(jLabel2);

        btnKirimSekarang.setText("Kirim Sekarang");
        btnKirimSekarang.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                btnKirimSekarangActionPerformed(evt);
            }
        });
        jPanel1.add(btnKirimSekarang);

        btnKirimMedication.setText("Kirim Medication");
        btnKirimMedication.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                btnKirimMedicationActionPerformed(evt);
            }
        });
        jPanel1.add(btnKirimMedication);

        jButton1.setText("Keluar");
        jButton1.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });
        jPanel1.add(jButton1);

        getContentPane().add(jPanel1, java.awt.BorderLayout.PAGE_END);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnKirimSekarangActionPerformed(ActionEvent evt) {
        triggerBackgroundSync(false);
    }

    private void btnKirimMedicationActionPerformed(ActionEvent evt) {
        triggerMasterMedicationSync();
    }

    private void jButton1ActionPerformed(ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        syncExecutor.shutdownNow();
        System.exit(0);
    }//GEN-LAST:event_jButton1ActionPerformed

    public static void main(String args[]) {
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(frmUtama.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }

        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new frmUtama().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTextField Tanggal1;
    private javax.swing.JTextField Tanggal2;
    private javax.swing.JTextArea TeksArea;
    private JButton btnKirimMedication;
    private JButton btnKirimSekarang;
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    // End of variables declaration//GEN-END:variables

    private void jam() {
        ActionListener taskPerformer = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Calendar cal = Calendar.getInstance();
                Date now = cal.getTime();
                String todayStr = tanggalFormat.format(now);
                int nilaiJam = cal.get(Calendar.HOUR_OF_DAY);
                int nilaiMenit = cal.get(Calendar.MINUTE);

                // Reset tanggal otomatis setiap berganti hari (anti-miss tanpa bergantung detik tepat)
                if (!todayStr.equals(lastAutoDate)) {
                    String curTgl1 = Tanggal1.getText() == null ? "" : Tanggal1.getText().trim();
                    String curTgl2 = Tanggal2.getText() == null ? "" : Tanggal2.getText().trim();
                    if (curTgl1.equals(lastAutoDate) && curTgl2.equals(lastAutoDate)) {
                        TeksArea.setText("");
                        Tanggal1.setText(todayStr);
                        Tanggal2.setText(todayStr);
                        ctx.log("Pergantian hari terdeteksi. Tanggal sinkronisasi otomatis diperbarui ke " + todayStr);
                    }
                    lastAutoDate = todayStr;
                }

                // Sinkronisasi penuh tiap 4 jam (00, 04, 08, 12, 16, 20) mulai menit ke-01 (diprioritaskan di atas MasterMedication)
                if ((nilaiJam % 4 == 0) && nilaiMenit >= 1) {
                    String slotKey = todayStr + "#" + String.format("%02d", nilaiJam);
                    if (!slotKey.equals(lastFullSyncSlot) && !isSyncing.get()) {
                        if (triggerAutoSync(cal, todayStr)) {
                            lastFullSyncSlot = slotKey;
                        }
                    }
                }

                // Cek terus-menerus tiap 15 menit untuk Master Medication & Batch Obat baru yang belum terkirim
                String medSlot = todayStr + "#" + String.format("%02d", nilaiJam) + "#" + (nilaiMenit / 15);
                if (!medSlot.equals(lastMedBatchSlot) && !isSyncing.get()) {
                    if (triggerMasterMedicationSync()) {
                        lastMedBatchSlot = medSlot;
                        lastMasterMedDate = todayStr;
                    }
                }
            }
        };
        new Timer(1000, taskPerformer).start();
    }

    private boolean triggerAutoSync(Calendar calNow, String todayStr) {
        String curTgl1 = Tanggal1.getText() == null ? "" : Tanggal1.getText().trim();
        String curTgl2 = Tanggal2.getText() == null ? "" : Tanggal2.getText().trim();

        // Jika masih mode harian otomatis (Tanggal1 & Tanggal2 = hari ini),
        // ikutkan H-1 agar pasien malam kemarin (20:01-23:59) & diagnosa susulan tetap tersapu.
        String syncTgl1 = curTgl1;
        String syncTgl2 = curTgl2;
        if (curTgl1.equals(todayStr) && curTgl2.equals(todayStr)) {
            Calendar calPrev = (Calendar) calNow.clone();
            calPrev.add(Calendar.DAY_OF_MONTH, -1);
            syncTgl1 = tanggalFormat.format(calPrev.getTime());
            syncTgl2 = todayStr;
        }

        if (syncTgl1.isEmpty() || syncTgl2.isEmpty()) {
            ctx.log("Tanggal1 / Tanggal2 kosong.");
            return false;
        }
        if (!isSyncing.compareAndSet(false, true)) {
            ctx.log("Sinkronisasi sebelumnya masih berjalan, pemicuan dilewati.");
            return false;
        }
        final String finalTgl1 = syncTgl1;
        final String finalTgl2 = syncTgl2;
        syncExecutor.submit(() -> runFullSync(finalTgl1, finalTgl2, false));
        return true;
    }

    private boolean triggerMasterMedicationSync() {
        if (!isSyncing.compareAndSet(false, true)) {
            ctx.log("Sinkronisasi sedang berjalan, master medication harian dilewati.");
            return false;
        }
        syncExecutor.submit(() -> {
            try {
                ctx.refreshConfig();
                if (!koneksiDB.ensureAlive()) {
                    ctx.log("[MasterMedication] Batal: koneksi database gagal.");
                    return;
                }
                ctx.getConnection();
                ctx.log("=== [" + timestampFormat.format(new Date()) + "] Sinkronisasi Master Medication & Batch Baru ===");
                farmasiSync.syncMasterMedication(true);
                ctx.log("=== Selesai Master Medication & Batch ===");
            } catch (Exception ex) {
                ctx.log("[MasterMedication] Error: " + ex.getMessage());
            } finally {
                isSyncing.set(false);
            }
        });
        return true;
    }

    private void triggerBackgroundSync(boolean includeMasterMed) {
        final String tgl1 = Tanggal1.getText() == null ? "" : Tanggal1.getText().trim();
        final String tgl2 = Tanggal2.getText() == null ? "" : Tanggal2.getText().trim();
        if (tgl1.isEmpty() || tgl2.isEmpty()) {
            ctx.log("Tanggal1 / Tanggal2 kosong.");
            return;
        }
        if (!isSyncing.compareAndSet(false, true)) {
            ctx.log("Sinkronisasi sebelumnya masih berjalan, pemicuan dilewati.");
            return;
        }
        syncExecutor.submit(() -> runFullSync(tgl1, tgl2, includeMasterMed));
    }

    private void runFullSync(String tgl1, String tgl2, boolean includeMasterMed) {
        try {
            ctx.refreshConfig();
            if (!koneksiDB.ensureAlive()) {
                ctx.log("[Siklus] Batal: koneksi database gagal. Periksa setting/database.xml.");
                return;
            }
            ctx.getConnection();
            ctx.log("=== [" + timestampFormat.format(new Date()) + "] Mulai Siklus SATUSEHAT (" + tgl1 + " s.d. " + tgl2 + ") ===");

            if (includeMasterMed) {
                runStep("MasterMedication", () -> farmasiSync.syncMasterMedication(true));
            }
            runStep("Encounter", () -> encounterSync.sync(tgl1, tgl2));
            runStep("Klinis", () -> klinisSync.sync(tgl1, tgl2));
            runStep("EpisodeOfCare", () -> episodeSync.sync(tgl1, tgl2));
            runStep("Penunjang", () -> penunjangSync.sync(tgl1, tgl2));
            runStep("Farmasi", () -> farmasiSync.sync(tgl1, tgl2));
            runStep("DokumenRME", () -> dokumenSync.sync(tgl1, tgl2));

            ctx.log("=== [" + timestampFormat.format(new Date()) + "] Siklus SATUSEHAT Selesai ===");
        } catch (Exception ex) {
            ctx.log("[Siklus] Error fatal: " + ex.getMessage());
        } finally {
            isSyncing.set(false);
        }
    }

    private void runStep(String label, Runnable step) {
        long t0 = System.currentTimeMillis();
        ctx.log("[" + label + "] Memulai...");
        try {
            step.run();
        } catch (Exception ex) {
            ctx.log("[" + label + "] Error: " + ex.getMessage());
        } finally {
            ctx.log("[" + label + "] Selesai (" + (System.currentTimeMillis() - t0) + " ms).");
        }
    }
}
