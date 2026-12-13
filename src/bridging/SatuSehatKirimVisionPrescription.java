package bridging;

import static bridging.SatuSehatFhirClient.esc;
import static bridging.SatuSehatFhirClient.nz;
import static bridging.SatuSehatFhirClient.toUtcIso;

import bridging.SatuSehatFhirClient.FhirResponse;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.springframework.http.HttpMethod;

/**
 * Pengiriman & Pencarian Resource FHIR VisionPrescription (Use Case 31 - Registrasi Mata).
 * Sumber data: reg_periksa, pasien, dokter, penilaian_medis_ralan_mata, satu_sehat_encounter.
 * Tracking: satu_sehat_vision_prescription.
 */
public final class SatuSehatKirimVisionPrescription extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final validasi Valid = new validasi();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private widget.InternalFrame internalFrame1;
    private widget.ScrollPane Scroll;
    private widget.Table tbData;
    private JTabbedPane tabMain;
    private JTextArea txtLog;
    private widget.panelisi panelGlass8, panelGlass9;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.TextBox TCari;
    private widget.Label LCount;
    private widget.Button BtnCari, BtnAll, BtnKirim, BtnCekGet, BtnKeluar;

    public SatuSehatKirimVisionPrescription(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        ensureTable();

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tanggal", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Dokter", "NIK Dokter", "Visus OD", "Visus OS", "Diagnosis/Terapi",
            "ID Encounter", "ID VisionPrescription"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? java.lang.Boolean.class : java.lang.String.class;
            }
        };

        initComponents();
        setLocation(10, 2);
        setSize(1040, 640);
    }

    public static void ensureTable() {
        SatuSehatFhirClient.ensureTables(koneksiDB.condb(),
            "CREATE TABLE IF NOT EXISTS `satu_sehat_vision_prescription` ("
            + "`no_rawat` varchar(17) NOT NULL,"
            + "`tanggal` datetime NOT NULL,"
            + "`product_code` varchar(20) DEFAULT 'lens',"
            + "`sphere_od` double DEFAULT 0,"
            + "`cylinder_od` double DEFAULT 0,"
            + "`axis_od` int DEFAULT 0,"
            + "`add_od` double DEFAULT 0,"
            + "`sphere_os` double DEFAULT 0,"
            + "`cylinder_os` double DEFAULT 0,"
            + "`axis_os` int DEFAULT 0,"
            + "`add_os` double DEFAULT 0,"
            + "`pd` double DEFAULT 0,"
            + "`catatan` varchar(255) DEFAULT NULL,"
            + "`id_vision_prescription` varchar(60) DEFAULT NULL,"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_rawat`,`tanggal`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
        );
    }

    private void initComponents() {
        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
                "::[ SATUSEHAT Registrasi Mata: VisionPrescription (Resep Kacamata) ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new Font("Tahoma", Font.PLAIN, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new BorderLayout(2, 2));

        tbData = new widget.Table();
        tbData.setModel(tabMode);
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {24, 120, 115, 70, 150, 115, 150, 115, 90, 90, 200, 150, 180};
        for (int i = 0; i < widths.length; i++) tbData.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        tbData.setDefaultRenderer(Object.class, new WarnaTable());

        Scroll = new widget.ScrollPane();
        Scroll.setOpaque(true);
        Scroll.setViewportView(tbData);

        txtLog = new JTextArea();
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Monospaced", Font.PLAIN, 12));

        tabMain = new JTabbedPane();
        tabMain.addTab("Data Asesmen Mata & Resep Kacamata", Scroll);
        tabMain.addTab("Detail JSON & Log Respons", new JScrollPane(txtLog));
        internalFrame1.add(tabMain, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(1, 1));
        bottomPanel.setOpaque(false);

        panelGlass9 = new widget.panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 42));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        DTPCari1 = new widget.Tanggal(); DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new Dimension(92, 23));
        DTPCari2 = new widget.Tanggal(); DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new Dimension(92, 23));
        TCari = new widget.TextBox(); TCari.setPreferredSize(new Dimension(210, 23));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        BtnCari = makeBtn("/picture/accept.png", "Tampilkan", 95, 23, () -> runBackground(this::tampil));
        BtnAll = makeBtn("/picture/Search-16x16.png", "Semua", 85, 23, () -> { TCari.setText(""); runBackground(this::tampil); });

        panelGlass9.add(makeLbl("Tanggal:", 55));
        panelGlass9.add(DTPCari1);
        panelGlass9.add(makeLbl("s.d.", 24));
        panelGlass9.add(DTPCari2);
        panelGlass9.add(makeLbl("Cari:", 36));
        panelGlass9.add(TCari);
        panelGlass9.add(BtnCari);
        panelGlass9.add(BtnAll);

        panelGlass8 = new widget.panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 46));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        LCount = new widget.Label(); LCount.setText("0"); LCount.setPreferredSize(new Dimension(50, 23));
        BtnKirim = makeBtn("/picture/34.png", "Input & POST VisionPrescription", 205, 28, this::inputDanKirim);
        BtnCekGet = makeBtn("/picture/Search-16x16.png", "GET by Patient", 130, 28, () -> runBackground(this::cekByPatient));
        BtnKeluar = makeBtn("/picture/exit.png", "Keluar", 85, 28, this::dispose);

        panelGlass8.add(makeLbl("Rec:", 30));
        panelGlass8.add(LCount);
        panelGlass8.add(BtnKirim);
        panelGlass8.add(BtnCekGet);
        panelGlass8.add(BtnKeluar);

        bottomPanel.add(panelGlass9, BorderLayout.NORTH);
        bottomPanel.add(panelGlass8, BorderLayout.SOUTH);
        internalFrame1.add(bottomPanel, BorderLayout.PAGE_END);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private widget.Label makeLbl(String text, int w) {
        widget.Label l = new widget.Label(); l.setText(text); l.setPreferredSize(new Dimension(w, 23)); return l;
    }

    private widget.Button makeBtn(String icon, String text, int w, int h, Runnable action) {
        widget.Button b = new widget.Button();
        b.setIcon(new javax.swing.ImageIcon(getClass().getResource(icon)));
        b.setText(text);
        b.setPreferredSize(new Dimension(w, h));
        b.addActionListener(e -> action.run());
        return b;
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try { task.run(); }
            finally { SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor())); }
        });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String kw = nz(TCari.getText());
        String whereKw = kw.isEmpty() ? ""
                : " AND (rp.no_rawat LIKE ? OR rp.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR IFNULL(pm.diagnosis,'') LIKE ?) ";

        String sql = "SELECT CONCAT(rp.tgl_registrasi,' ',rp.jam_reg) tgl_kunjungan, rp.no_rawat, rp.no_rkm_medis, "
                + "p.nm_pasien, IFNULL(p.no_ktp,'') nik_pasien, IFNULL(d.nm_dokter,'') nm_dokter, "
                + "IFNULL(pg.no_ktp,'') nik_dokter, "
                + "IFNULL(pm.visuskanan,'') visuskanan, IFNULL(pm.visuskiri,'') visuskiri, "
                + "CONCAT(IFNULL(pm.diagnosis,''), IF(IFNULL(pm.terapi,'')='','', CONCAT(' | Terapi: ', pm.terapi))) ket_klinis, "
                + "IFNULL(sse.id_encounter,'') id_encounter, "
                + "IFNULL((SELECT vp.id_vision_prescription FROM satu_sehat_vision_prescription vp WHERE vp.no_rawat=rp.no_rawat ORDER BY vp.tgl_kirim DESC LIMIT 1),'') id_vp "
                + "FROM reg_periksa rp "
                + "INNER JOIN pasien p ON p.no_rkm_medis=rp.no_rkm_medis "
                + "LEFT JOIN dokter d ON d.kd_dokter=rp.kd_dokter "
                + "LEFT JOIN pegawai pg ON pg.nik=rp.kd_dokter "
                + "LEFT JOIN penilaian_medis_ralan_mata pm ON pm.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_encounter sse ON sse.no_rawat=rp.no_rawat "
                + "LEFT JOIN poliklinik pl ON pl.kd_poli=rp.kd_poli "
                + "WHERE rp.tgl_registrasi BETWEEN ? AND ? "
                + "AND (pm.no_rawat IS NOT NULL OR UPPER(IFNULL(pl.nm_poli,'')) LIKE '%MATA%' "
                + "     OR EXISTS (SELECT 1 FROM satu_sehat_vision_prescription vp2 WHERE vp2.no_rawat=rp.no_rawat)) "
                + whereKw
                + "ORDER BY rp.tgl_registrasi DESC, rp.jam_reg DESC LIMIT 200";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            ps.setString(idx++, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(idx++, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            if (!kw.isEmpty()) {
                String k = "%" + kw + "%";
                ps.setString(idx++, k); ps.setString(idx++, k); ps.setString(idx++, k); ps.setString(idx++, k);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("tgl_kunjungan"),
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("nik_pasien"),
                        rs.getString("nm_dokter"),
                        rs.getString("nik_dokter"),
                        rs.getString("visuskanan"),
                        rs.getString("visuskiri"),
                        rs.getString("ket_klinis"),
                        rs.getString("id_encounter"),
                        rs.getString("id_vp")
                    });
                }
            }
        } catch (Exception e) {
            appendLog("Error tampil VisionPrescription: " + e);
        }
        SwingUtilities.invokeLater(() -> LCount.setText(String.valueOf(tabMode.getRowCount())));
    }

    private void inputDanKirim() {
        int row = tbData.getSelectedRow();
        if (row < 0) {
            for (int i = 0; i < tbData.getRowCount(); i++) {
                if (Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) { row = i; break; }
            }
        }
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Pilih pasien kunjungan mata pada tabel terlebih dahulu.");
            return;
        }

        String tgl = String.valueOf(tbData.getValueAt(row, 1));
        String noRawat = String.valueOf(tbData.getValueAt(row, 2));
        String nmPasien = String.valueOf(tbData.getValueAt(row, 4));
        String nikPasien = nz(String.valueOf(tbData.getValueAt(row, 5)));
        String nmDokter = String.valueOf(tbData.getValueAt(row, 6));
        String nikDokter = nz(String.valueOf(tbData.getValueAt(row, 7)));
        String idEncounter = nz(String.valueOf(tbData.getValueAt(row, 11)));

        if (idEncounter.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Pasien " + nmPasien + " belum memiliki ID Encounter SATUSEHAT.");
            return;
        }

        JComboBox<String> cmbProduct = new JComboBox<>(new String[]{"lens", "contact"});
        JTextField txtSphOD = new JTextField("-1.00");
        JTextField txtCylOD = new JTextField("0");
        JTextField txtAxisOD = new JTextField("0");
        JTextField txtAddOD = new JTextField("0");
        JTextField txtSphOS = new JTextField("-1.00");
        JTextField txtCylOS = new JTextField("0");
        JTextField txtAxisOS = new JTextField("0");
        JTextField txtAddOS = new JTextField("0");
        JTextField txtPd = new JTextField("62");
        JTextField txtCatatan = new JTextField(nz(String.valueOf(tbData.getValueAt(row, 10))));

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Produk:")); p.add(cmbProduct);
        p.add(new JLabel("OD (Kanan) Sphere:")); p.add(txtSphOD);
        p.add(new JLabel("OD (Kanan) Cylinder:")); p.add(txtCylOD);
        p.add(new JLabel("OD (Kanan) Axis (1-180 / 0):")); p.add(txtAxisOD);
        p.add(new JLabel("OD (Kanan) Add:")); p.add(txtAddOD);
        p.add(new JLabel("OS (Kiri) Sphere:")); p.add(txtSphOS);
        p.add(new JLabel("OS (Kiri) Cylinder:")); p.add(txtCylOS);
        p.add(new JLabel("OS (Kiri) Axis (1-180 / 0):")); p.add(txtAxisOS);
        p.add(new JLabel("OS (Kiri) Add:")); p.add(txtAddOS);
        p.add(new JLabel("Pupillary Distance / PD (mm):")); p.add(txtPd);
        p.add(new JLabel("Catatan Resep:")); p.add(txtCatatan);

        if (JOptionPane.showConfirmDialog(this, p, "VisionPrescription - " + nmPasien + " (" + noRawat + ")",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        String prod = String.valueOf(cmbProduct.getSelectedItem());
        double sphOd = parseD(txtSphOD.getText()), cylOd = parseD(txtCylOD.getText()), addOd = parseD(txtAddOD.getText());
        int axisOd = parseI(txtAxisOD.getText());
        double sphOs = parseD(txtSphOS.getText()), cylOs = parseD(txtCylOS.getText()), addOs = parseD(txtAddOS.getText());
        int axisOs = parseI(txtAxisOS.getText());
        double pd = parseD(txtPd.getText());
        String catatan = nz(txtCatatan.getText());

        runBackground(() -> {
            String ihsPasien = nikPasien.isEmpty() ? "" : nz(cekViaSatuSehat.tampilIDPasien(nikPasien));
            String ihsDokter = nikDokter.isEmpty() ? "" : nz(cekViaSatuSehat.tampilIDParktisi(nikDokter));
            if (ihsPasien.isEmpty() || ihsDokter.isEmpty()) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        "IHS Pasien atau IHS Dokter tidak ditemukan (NIK Pasien=" + nikPasien + ", NIK Dokter=" + nikDokter + ")"));
                return;
            }
            String prodDisp = "contact".equals(prod) ? "Contact Lens" : "Lens";
            String createdUtc = toUtcIso(tgl);

            StringBuilder sb = new StringBuilder("{");
            sb.append("\"resourceType\":\"VisionPrescription\",");
            sb.append("\"status\":\"active\",");
            sb.append("\"created\":\"").append(createdUtc).append("\",");
            sb.append("\"patient\":{\"reference\":\"Patient/").append(esc(ihsPasien)).append("\",\"display\":\"").append(esc(nmPasien)).append("\"},");
            sb.append("\"encounter\":{\"reference\":\"Encounter/").append(esc(idEncounter)).append("\"},");
            sb.append("\"dateWritten\":\"").append(createdUtc).append("\",");
            sb.append("\"prescriber\":{\"reference\":\"Practitioner/").append(esc(ihsDokter)).append("\",\"display\":\"").append(esc(nmDokter)).append("\"},");
            sb.append("\"lensSpecification\":[");
            sb.append(buildEyeJson("right", prod, prodDisp, sphOd, cylOd, axisOd, addOd, pd, catatan));
            sb.append(",");
            sb.append(buildEyeJson("left", prod, prodDisp, sphOs, cylOs, axisOs, addOs, pd, catatan));
            sb.append("]}");

            FhirResponse res = SatuSehatFhirClient.send(api, noRawat, "VisionPrescription",
                    "POST VisionPrescription", HttpMethod.POST, "/VisionPrescription", sb.toString());
            appendLog("=== POST VisionPrescription (" + noRawat + ") ===\n"
                    + (res.ok ? ("ID: " + res.id) : ("ERR: " + res.error)) + "\n" + res.body + "\n");
            if (res.ok && !res.id.isEmpty()) {
                simpanTracking(noRawat, tgl, prod, sphOd, cylOd, axisOd, addOd, sphOs, cylOs, axisOs, addOs, pd, catatan, res.id);
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "VisionPrescription berhasil dikirim.\nID: " + res.id);
                    runBackground(this::tampil);
                });
            } else {
                SwingUtilities.invokeLater(() -> {
                    tabMain.setSelectedIndex(1);
                    JOptionPane.showMessageDialog(this, "Gagal kirim VisionPrescription:\n" + res.error, "Gagal", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }

    private String buildEyeJson(String eye, String prodCode, String prodDisp,
            double sphere, double cylinder, int axis, double addVal, double pd, String note) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"product\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/ex-visionprescriptionproduct\",\"code\":\"")
          .append(esc(prodCode)).append("\",\"display\":\"").append(esc(prodDisp)).append("\"}]},");
        sb.append("\"eye\":\"").append(eye).append("\",");
        sb.append("\"sphere\":").append(sphere).append(",");
        sb.append("\"cylinder\":").append(cylinder).append(",");
        sb.append("\"axis\":").append(axis);
        if (addVal != 0.0) sb.append(",\"add\":").append(addVal);
        if ("right".equals(eye) && pd > 0.0) {
            sb.append(",\"note\":[{\"text\":\"PD: ").append(pd).append(" mm").append(note.isEmpty() ? "" : ("; " + esc(note))).append("\"}]");
        } else if (!note.isEmpty()) {
            sb.append(",\"note\":[{\"text\":\"").append(esc(note)).append("\"}]");
        }
        sb.append("}");
        return sb.toString();
    }

    private void cekByPatient() {
        int row = tbData.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Pilih baris pasien terlebih dahulu."); return; }
        String noRawat = String.valueOf(tbData.getValueAt(row, 2));
        String nikPasien = nz(String.valueOf(tbData.getValueAt(row, 5)));
        if (nikPasien.isEmpty()) { JOptionPane.showMessageDialog(this, "NIK pasien kosong."); return; }
        String ihsPasien = nz(cekViaSatuSehat.tampilIDPasien(nikPasien));
        if (ihsPasien.isEmpty()) { JOptionPane.showMessageDialog(this, "IHS Pasien tidak ditemukan."); return; }
        FhirResponse res = SatuSehatFhirClient.send(api, noRawat, "VisionPrescription",
                "GET by Patient", HttpMethod.GET, "/VisionPrescription?patient=" + ihsPasien, null);
        appendLog("=== GET VisionPrescription (Patient/" + ihsPasien + ") ===\n"
                + SatuSehatKlaimPembayaranHelper.prettyJson(res.json, res.body) + "\n");
        SwingUtilities.invokeLater(() -> tabMain.setSelectedIndex(1));
    }

    private void simpanTracking(String noRawat, String tgl, String prod,
            double sphOd, double cylOd, int axisOd, double addOd,
            double sphOs, double cylOs, int axisOs, double addOs,
            double pd, String catatan, String idVp) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "INSERT INTO satu_sehat_vision_prescription "
                + "(no_rawat,tanggal,product_code,sphere_od,cylinder_od,axis_od,add_od,"
                + "sphere_os,cylinder_os,axis_os,add_os,pd,catatan,id_vision_prescription,tgl_kirim) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW()) ON DUPLICATE KEY UPDATE "
                + "product_code=VALUES(product_code),sphere_od=VALUES(sphere_od),cylinder_od=VALUES(cylinder_od),"
                + "axis_od=VALUES(axis_od),add_od=VALUES(add_od),sphere_os=VALUES(sphere_os),cylinder_os=VALUES(cylinder_os),"
                + "axis_os=VALUES(axis_os),add_os=VALUES(add_os),pd=VALUES(pd),catatan=VALUES(catatan),"
                + "id_vision_prescription=VALUES(id_vision_prescription),tgl_kirim=NOW()")) {
            ps.setString(1, noRawat);
            ps.setString(2, tgl.length() == 10 ? (tgl + " 08:00:00") : tgl);
            ps.setString(3, prod);
            ps.setDouble(4, sphOd); ps.setDouble(5, cylOd); ps.setInt(6, axisOd); ps.setDouble(7, addOd);
            ps.setDouble(8, sphOs); ps.setDouble(9, cylOs); ps.setInt(10, axisOs); ps.setDouble(11, addOs);
            ps.setDouble(12, pd);
            ps.setString(13, catatan);
            ps.setString(14, idVp);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpanTracking VisionPrescription : " + e);
        }
    }

    private static double parseD(String s) {
        try { return Double.parseDouble(nz(s).replace(",", ".")); } catch (Exception e) { return 0.0; }
    }

    private static int parseI(String s) {
        try { return Integer.parseInt(nz(s)); } catch (Exception e) { return 0; }
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            txtLog.append(msg + "\n");
            txtLog.setCaretPosition(txtLog.getDocument().getLength());
        });
    }
}
