package bridging;

import static bridging.SatuSehatFhirClient.esc;
import static bridging.SatuSehatFhirClient.nowIsoUtc;
import static bridging.SatuSehatFhirClient.nz;
import static bridging.SatuSehatFhirClient.orgId;
import static bridging.SatuSehatFhirClient.toUtcIso;

import bridging.SatuSehatFhirClient.FhirResponse;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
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
 * Pengiriman & Pembaruan Resource FHIR BiologicallyDerivedProduct (Use Case 52 - UPD).
 * Sumber data: utd_stok_darah, utd_komponen_darah, utd_detail_pemisahan_komponen, utd_donor, utd_pendonor.
 * Tracking: satu_sehat_biologically_derived_product.
 */
public final class SatuSehatKirimDarahUPD extends javax.swing.JDialog {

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
    private widget.ComboBox CmbStatusStok;
    private widget.TextBox TCari;
    private widget.Label LCount;
    private widget.Button BtnCari, BtnAll, BtnKirim, BtnDistribusi, BtnMusnah, BtnCekGet, BtnKeluar;

    public SatuSehatKirimDarahUPD(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        ensureTable();

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Kantong", "Komponen Darah", "Gol/Rh", "Tgl.Aftap", "Tgl.Kadaluarsa",
            "Status Stok", "No.Donor", "NIK Pendonor", "Nama Pendonor",
            "ID BiologicallyDerivedProduct", "Status FHIR", "Kode Komponen"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? java.lang.Boolean.class : java.lang.String.class;
            }
        };

        initComponents();
        setLocation(10, 2);
        setSize(1040, 660);
    }

    public static void ensureTable() {
        SatuSehatFhirClient.ensureTables(koneksiDB.condb(),
            "CREATE TABLE IF NOT EXISTS `satu_sehat_biologically_derived_product` ("
            + "`no_kantong` varchar(30) NOT NULL,"
            + "`no_donor` varchar(30) DEFAULT NULL,"
            + "`kode_komponen` varchar(15) DEFAULT NULL,"
            + "`id_biologically_derived_product` varchar(60) DEFAULT NULL,"
            + "`status_produk` varchar(20) DEFAULT 'available',"
            + "`status_detail` varchar(30) DEFAULT 'TERSEDIA',"
            + "`tgl_kirim` datetime DEFAULT NULL,"
            + "`tgl_update` datetime DEFAULT NULL,"
            + "PRIMARY KEY (`no_kantong`)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
        );
    }

    private void initComponents() {
        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
                "::[ SATUSEHAT UPD: BiologicallyDerivedProduct (Darah & Komponen Darah) ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new Font("Tahoma", Font.PLAIN, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new BorderLayout(2, 2));

        tbData = new widget.Table();
        tbData.setModel(tabMode);
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {24, 120, 175, 65, 85, 95, 85, 110, 115, 150, 210, 130, 80};
        for (int i = 0; i < widths.length; i++) tbData.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        tbData.setDefaultRenderer(Object.class, new WarnaTable());

        Scroll = new widget.ScrollPane();
        Scroll.setOpaque(true);
        Scroll.setViewportView(tbData);

        txtLog = new JTextArea();
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Monospaced", Font.PLAIN, 12));

        tabMain = new JTabbedPane();
        tabMain.addTab("Stok & Kantong Darah UTD", Scroll);
        tabMain.addTab("Detail JSON & Log Respons", new JScrollPane(txtLog));
        internalFrame1.add(tabMain, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(1, 1));
        bottomPanel.setOpaque(false);

        panelGlass9 = new widget.panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 42));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        DTPCari1 = new widget.Tanggal(); DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new Dimension(92, 23));
        DTPCari2 = new widget.Tanggal(); DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new Dimension(92, 23));
        CmbStatusStok = new widget.ComboBox();
        CmbStatusStok.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"Semua", "Ada", "Diambil", "Dimusnahkan"}));
        CmbStatusStok.setPreferredSize(new Dimension(115, 23));
        TCari = new widget.TextBox(); TCari.setPreferredSize(new Dimension(180, 23));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        BtnCari = makeBtn("/picture/accept.png", "Tampilkan", 95, 23, () -> runBackground(this::tampil));
        BtnAll = makeBtn("/picture/Search-16x16.png", "Semua", 85, 23, () -> { TCari.setText(""); runBackground(this::tampil); });

        panelGlass9.add(makeLbl("Tgl.Aftap:", 58));
        panelGlass9.add(DTPCari1);
        panelGlass9.add(makeLbl("s.d.", 24));
        panelGlass9.add(DTPCari2);
        panelGlass9.add(makeLbl("Status:", 44));
        panelGlass9.add(CmbStatusStok);
        panelGlass9.add(makeLbl("Cari:", 34));
        panelGlass9.add(TCari);
        panelGlass9.add(BtnCari);
        panelGlass9.add(BtnAll);

        panelGlass8 = new widget.panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 46));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        LCount = new widget.Label(); LCount.setText("0"); LCount.setPreferredSize(new Dimension(50, 23));
        BtnKirim = makeBtn("/picture/34.png", "POST Tersedia", 130, 28, () -> runBackground(this::kirimTersedia));
        BtnDistribusi = makeBtn("/picture/save-16x16.png", "PUT Distribusi", 130, 28, () -> updateStatus("DISTRIBUSI"));
        BtnMusnah = makeBtn("/picture/stop_f2.png", "PUT Pemusnahan", 140, 28, () -> updateStatus("PEMUSNAHAN"));
        BtnCekGet = makeBtn("/picture/Search-16x16.png", "GET by No.Kantong", 145, 28, () -> runBackground(this::cekByNoKantong));
        BtnKeluar = makeBtn("/picture/exit.png", "Keluar", 85, 28, this::dispose);

        panelGlass8.add(makeLbl("Rec:", 30));
        panelGlass8.add(LCount);
        panelGlass8.add(BtnKirim);
        panelGlass8.add(BtnDistribusi);
        panelGlass8.add(BtnMusnah);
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
        String st = CmbStatusStok.getSelectedItem() == null ? "Semua" : CmbStatusStok.getSelectedItem().toString();
        String whereSt = "Semua".equals(st) ? "" : " AND usd.status=? ";
        String kw = nz(TCari.getText());
        String whereKw = kw.isEmpty() ? "" : " AND (usd.no_kantong LIKE ? OR ukd.nama LIKE ? OR IFNULL(up.nama,'') LIKE ?) ";

        String sql = "SELECT usd.no_kantong, ukd.nama nm_komponen, usd.golongan_darah, usd.resus, "
                + "usd.tanggal_aftap, usd.tanggal_kadaluarsa, usd.status status_stok, usd.kode_komponen, "
                + "IFNULL(udpk.no_donor,'') no_donor, IFNULL(up.no_ktp,'') nik_pendonor, IFNULL(up.nama,'') nm_pendonor, "
                + "IFNULL(ssb.id_biologically_derived_product,'') id_bdp, "
                + "IF(IFNULL(ssb.id_biologically_derived_product,'')='', 'Belum Terkirim', CONCAT(ssb.status_produk,' (',ssb.status_detail,')')) status_fhir "
                + "FROM utd_stok_darah usd "
                + "INNER JOIN utd_komponen_darah ukd ON ukd.kode=usd.kode_komponen "
                + "LEFT JOIN utd_detail_pemisahan_komponen udpk ON udpk.no_kantong=usd.no_kantong "
                + "LEFT JOIN utd_donor ud ON ud.no_donor=udpk.no_donor "
                + "LEFT JOIN utd_pendonor up ON up.no_pendonor=ud.no_pendonor "
                + "LEFT JOIN satu_sehat_biologically_derived_product ssb ON ssb.no_kantong=usd.no_kantong "
                + "WHERE usd.tanggal_aftap BETWEEN ? AND ? " + whereSt + whereKw
                + "ORDER BY usd.tanggal_aftap DESC, usd.no_kantong DESC LIMIT 300";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            ps.setString(idx++, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(idx++, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            if (!"Semua".equals(st)) ps.setString(idx++, st);
            if (!kw.isEmpty()) {
                String p = "%" + kw + "%";
                ps.setString(idx++, p); ps.setString(idx++, p); ps.setString(idx++, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("no_kantong"),
                        rs.getString("nm_komponen"),
                        rs.getString("golongan_darah") + " " + rs.getString("resus"),
                        rs.getString("tanggal_aftap"),
                        rs.getString("tanggal_kadaluarsa"),
                        rs.getString("status_stok"),
                        rs.getString("no_donor"),
                        rs.getString("nik_pendonor"),
                        rs.getString("nm_pendonor"),
                        rs.getString("id_bdp"),
                        rs.getString("status_fhir"),
                        rs.getString("kode_komponen")
                    });
                }
            }
        } catch (Exception e) {
            appendLog("Error tampil UPD: " + e);
        }
        SwingUtilities.invokeLater(() -> LCount.setText(String.valueOf(tabMode.getRowCount())));
    }

    private String[] mapSnomedBloodProduct(String namaKomponen) {
        String n = nz(namaKomponen).toLowerCase();
        if (n.contains("prc") || n.contains("packed") || n.contains("eritrosit")) {
            return new String[]{"116861002", "Packed red blood cells"};
        } else if (n.contains("ffp") || n.contains("plasma")) {
            return new String[]{"116865006", "Fresh frozen plasma"};
        } else if (n.contains("tc") || n.contains("trombosit") || n.contains("platelet")) {
            return new String[]{"116863004", "Platelets"};
        } else if (n.contains("cryo") || n.contains("krio")) {
            return new String[]{"116787006", "Cryoprecipitate"};
        }
        return new String[]{"12289007", "Whole blood product"};
    }

    private String buildPayload(String idExisting, String noKantong, String namaKomponen,
            String tglAftap, String tglKadaluarsa, String ihsPendonor,
            String modeStatus, int volumeMl, String alasanMusnahCode, String alasanMusnahDisp) {
        String[] snomed = mapSnomedBloodProduct(namaKomponen);
        boolean isUpdate = !nz(idExisting).isEmpty() && !"TERSEDIA".equals(modeStatus);
        String status = isUpdate ? "unavailable" : "available";
        String collectedUtc = toUtcIso(tglAftap + " 08:00:00");
        String procUtc = toUtcIso(tglAftap + " 09:00:00");
        String expIso = nz(tglKadaluarsa).isEmpty() ? (SatuSehatFhirClient.todayDate() + "T23:59:00+07:00") : (tglKadaluarsa + "T23:59:00+07:00");

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"resourceType\":\"BiologicallyDerivedProduct\",");
        if (isUpdate) {
            sb.append("\"id\":\"").append(esc(idExisting)).append("\",");
        }
        sb.append("\"identifier\":[{\"use\":\"official\",\"system\":\"http://sys-ids.kemkes.go.id/biologicallyderivedproduct/blood-bag-number\",\"value\":\"")
          .append(esc(noKantong)).append("\",\"assigner\":{\"reference\":\"Organization/").append(esc(orgId())).append("\"}}],");
        sb.append("\"status\":\"").append(status).append("\",");
        sb.append("\"productCategory\":\"fluid\",");
        sb.append("\"productCode\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"")
          .append(snomed[0]).append("\",\"display\":\"").append(esc(snomed[1])).append("\"}]},");
        sb.append("\"collection\":{");
        if (!nz(ihsPendonor).isEmpty()) {
            sb.append("\"source\":{\"reference\":\"Patient/").append(esc(ihsPendonor)).append("\"},");
        }
        sb.append("\"collectedDateTime\":\"").append(collectedUtc).append("\"},");
        sb.append("\"processing\":[{\"timeDateTime\":\"").append(procUtc).append("\"}],");
        sb.append("\"quantity\":1,");
        sb.append("\"_quantity\":{\"extension\":[{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/valueQuantity\",\"valueQuantity\":{\"value\":")
          .append(volumeMl).append(",\"unit\":\"mL\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"mL\"}}]},");
        sb.append("\"extension\":[{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/expirationDate\",\"valueDateTime\":\"")
          .append(expIso).append("\"}");

        if ("DISTRIBUSI".equals(modeStatus)) {
            sb.append(",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/statusDetail\",\"valueCodeableConcept\":{\"coding\":[{\"code\":\"117074003\",\"display\":\"Blood product unit transferred to another facility\",\"system\":\"http://snomed.info/sct\"}]}}");
        } else if ("PEMUSNAHAN".equals(modeStatus)) {
            sb.append(",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/statusDetail\",\"valueCodeableConcept\":{\"coding\":[{\"code\":\"117070007\",\"display\":\"Blood product unit destroyed\",\"system\":\"http://snomed.info/sct\"}]}}");
            sb.append(",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/destructionDate\",\"valueDateTime\":\"").append(nowIsoUtc()).append("\"}");
            sb.append(",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/BiologicallyDerivedProduct/destructionReason\",\"valueCodeableConcept\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"")
              .append(esc(alasanMusnahCode)).append("\",\"display\":\"").append(esc(alasanMusnahDisp)).append("\"}]}}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private void kirimTersedia() {
        String volStr = JOptionPane.showInputDialog(this, "Volume standar per kantong (mL):", "250");
        if (volStr == null) return;
        int vol = 250;
        try { vol = Integer.parseInt(volStr.trim()); } catch (Exception ignored) {}

        int okCount = 0;
        for (int i = 0; i < tbData.getRowCount(); i++) {
            if (!Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) continue;
            String noKantong = String.valueOf(tbData.getValueAt(i, 1));
            String existingId = nz(String.valueOf(tbData.getValueAt(i, 10)));
            if (!existingId.isEmpty()) continue;

            String nmKomp = String.valueOf(tbData.getValueAt(i, 2));
            String tglAftap = String.valueOf(tbData.getValueAt(i, 4));
            String tglExp = String.valueOf(tbData.getValueAt(i, 5));
            String noDonor = String.valueOf(tbData.getValueAt(i, 7));
            String nikPendonor = nz(String.valueOf(tbData.getValueAt(i, 8)));
            String kdKomp = String.valueOf(tbData.getValueAt(i, 12));

            String ihsPendonor = nikPendonor.isEmpty() ? "" : nz(cekViaSatuSehat.tampilIDPasien(nikPendonor));
            String payload = buildPayload("", noKantong, nmKomp, tglAftap, tglExp, ihsPendonor, "TERSEDIA", vol, "", "");
            FhirResponse res = SatuSehatFhirClient.send(api, noKantong, "BiologicallyDerivedProduct",
                    "POST Darah UPD", HttpMethod.POST, "/BiologicallyDerivedProduct", payload);
            appendLog("=== POST BiologicallyDerivedProduct (" + noKantong + ") ===\n"
                    + (res.ok ? ("ID: " + res.id) : ("ERR: " + res.error)) + "\n" + res.body + "\n");
            if (res.ok && !res.id.isEmpty()) {
                okCount++;
                simpanTracking(noKantong, noDonor, kdKomp, res.id, "available", "TERSEDIA");
            }
        }
        int finalOk = okCount;
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, "Selesai mengirim " + finalOk + " kantong darah ke SATUSEHAT.");
            runBackground(this::tampil);
        });
    }

    private void updateStatus(String mode) {
        String alasanCode = "117073009";
        String alasanDisp = "Blood product unit expired";
        if ("PEMUSNAHAN".equals(mode)) {
            JComboBox<String> cmb = new JComboBox<>(new String[]{
                "117073009 - Blood product unit expired",
                "260389003 - No longer required / reaktif"
            });
            JPanel p = new JPanel(new GridLayout(0, 1, 4, 4));
            p.add(new JLabel("Alasan Pemusnahan Darah:"));
            p.add(cmb);
            if (JOptionPane.showConfirmDialog(this, p, "Konfirmasi Pemusnahan", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
            String[] pts = String.valueOf(cmb.getSelectedItem()).split(" - ", 2);
            alasanCode = pts[0];
            alasanDisp = pts.length > 1 ? pts[1] : pts[0];
        }

        final String fCode = alasanCode;
        final String fDisp = alasanDisp;
        runBackground(() -> {
            int okCount = 0;
            for (int i = 0; i < tbData.getRowCount(); i++) {
                if (!Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) continue;
                String noKantong = String.valueOf(tbData.getValueAt(i, 1));
                String idBdp = nz(String.valueOf(tbData.getValueAt(i, 10)));
                if (idBdp.isEmpty()) {
                    appendLog("Skip " + noKantong + ": belum memiliki ID BiologicallyDerivedProduct.\n");
                    continue;
                }
                String nmKomp = String.valueOf(tbData.getValueAt(i, 2));
                String tglAftap = String.valueOf(tbData.getValueAt(i, 4));
                String tglExp = String.valueOf(tbData.getValueAt(i, 5));
                String noDonor = String.valueOf(tbData.getValueAt(i, 7));
                String nikPendonor = nz(String.valueOf(tbData.getValueAt(i, 8)));
                String kdKomp = String.valueOf(tbData.getValueAt(i, 12));
                String ihsPendonor = nikPendonor.isEmpty() ? "" : nz(cekViaSatuSehat.tampilIDPasien(nikPendonor));

                String payload = buildPayload(idBdp, noKantong, nmKomp, tglAftap, tglExp, ihsPendonor, mode, 250, fCode, fDisp);
                FhirResponse res = SatuSehatFhirClient.send(api, noKantong, "BiologicallyDerivedProduct",
                        "PUT " + mode, HttpMethod.PUT, "/BiologicallyDerivedProduct/" + idBdp, payload);
                appendLog("=== PUT BiologicallyDerivedProduct (" + noKantong + " / " + mode + ") ===\n" + res.body + "\n");
                if (res.ok) {
                    okCount++;
                    simpanTracking(noKantong, noDonor, kdKomp, idBdp, "unavailable", mode);
                }
            }
            int finalOk = okCount;
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(this, "Selesai update status " + mode + " untuk " + finalOk + " kantong darah.");
                runBackground(this::tampil);
            });
        });
    }

    private void cekByNoKantong() {
        int row = tbData.getSelectedRow();
        String noKantong = row >= 0 ? String.valueOf(tbData.getValueAt(row, 1))
                : JOptionPane.showInputDialog(this, "Masukkan Nomor Kantong Darah:");
        if (nz(noKantong).isEmpty()) return;

        FhirResponse res = SatuSehatFhirClient.send(api, noKantong, "BiologicallyDerivedProduct",
                "GET by BloodBag", HttpMethod.GET,
                "/BiologicallyDerivedProduct?identifier=http://sys-ids.kemkes.go.id/biologicallyderivedproduct/blood-bag-number|" + nz(noKantong),
                null);
        appendLog("=== GET BiologicallyDerivedProduct (" + noKantong + ") ===\n"
                + SatuSehatKlaimPembayaranHelper.prettyJson(res.json, res.body) + "\n");
        String foundId = res.firstResourceId();
        if (res.ok && !foundId.isEmpty() && row >= 0) {
            simpanTracking(noKantong, String.valueOf(tbData.getValueAt(row, 7)),
                    String.valueOf(tbData.getValueAt(row, 12)), foundId, "available", "SYNCED");
            runBackground(this::tampil);
        }
        SwingUtilities.invokeLater(() -> tabMain.setSelectedIndex(1));
    }

    private void simpanTracking(String noKantong, String noDonor, String kodeKomponen,
            String idBdp, String statusProduk, String statusDetail) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "INSERT INTO satu_sehat_biologically_derived_product "
                + "(no_kantong,no_donor,kode_komponen,id_biologically_derived_product,status_produk,status_detail,tgl_kirim,tgl_update) "
                + "VALUES (?,?,?,?,?,?,NOW(),NOW()) ON DUPLICATE KEY UPDATE "
                + "id_biologically_derived_product=VALUES(id_biologically_derived_product),"
                + "status_produk=VALUES(status_produk),status_detail=VALUES(status_detail),tgl_update=NOW()")) {
            ps.setString(1, noKantong);
            ps.setString(2, nz(noDonor));
            ps.setString(3, nz(kodeKomponen));
            ps.setString(4, idBdp);
            ps.setString(5, statusProduk);
            ps.setString(6, statusDetail);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpanTracking UPD : " + e);
        }
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            txtLog.append(msg + "\n");
            txtLog.setCaretPosition(txtLog.getDocument().getLength());
        });
    }
}
