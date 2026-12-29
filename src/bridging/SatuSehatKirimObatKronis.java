/*
  By Mas Elkhanza
  Pengiriman Bundel Obat Kronis / PRB (Program Rujuk Balik) ke SATUSEHAT FHIR.
  Mendukung pengiriman sekaligus Bundle (Medication + MedicationRequest + MedicationDispense).
  Sumber data: pasien, reg_periksa, resep_obat, resep_dokter, databarang, satu_sehat_encounter.
 */
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import java.awt.Dimension;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import java.awt.Cursor;
import java.awt.Desktop;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;

public final class SatuSehatKirimObatKronis extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "", json = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public SatuSehatKirimObatKronis(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Resep", "Tgl.Resep", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Obat Kronis/PRB", "Jumlah", "Aturan Pakai", "ID Encounter", "Status Kirim"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 100, 85, 120, 80, 160, 120, 180, 55, 120, 180, 120};
        for (i = 0; i < w.length; i++) {
            tbObat.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true); LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet(); ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument(); LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnKirim = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        jLabel18 = new widget.Label();
        cmbStatus = new widget.ComboBox();

        jPopupMenu1.setName("jPopupMenu1");
        ppPilihSemua.setText("Pilih Semua"); ppPilihSemua.setName("ppPilihSemua");
        ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbObat.getRowCount(); i++) tbObat.setValueAt(true, i, 0); });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.setName("ppBersihkan");
        ppBersihkan.addActionListener(e -> { for (i = 0; i < tbObat.getRowCount(); i++) tbObat.setValueAt(false, i, 0); });
        jPopupMenu1.add(ppBersihkan);

        LoadHTML.setName("LoadHTML");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Bundel Obat Kronis/PRB SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbObat.setToolTipText("Silahkan klik kanan untuk memilih semua baris data");
        tbObat.setComponentPopupMenu(jPopupMenu1);
        tbObat.setName("tbObat");
        Scroll.setViewportView(tbObat);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :"); jLabel7.setName("jLabel7"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setName("LCount"); LCount.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setMnemonic('K'); BtnKirim.setText("Kirim Kronis"); BtnKirim.setToolTipText("Alt+K"); BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(130, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimKronis()));
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T'); BtnPrint.setText("Cetak"); BtnPrint.setToolTipText("Alt+T"); BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnPrint.addActionListener(e -> cetakKronis());
        panelGlass8.add(BtnPrint);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M'); BtnAll.setText("Semua"); BtnAll.setToolTipText("Alt+M"); BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); });
        panelGlass8.add(BtnAll);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K'); BtnKeluar.setText("Keluar"); BtnKeluar.setToolTipText("Alt+K"); BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9"); panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Resep :"); jLabel15.setName("jLabel15"); jLabel15.setPreferredSize(new java.awt.Dimension(75, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setName("DTPCari1"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setText("s.d."); jLabel17.setName("jLabel17"); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setName("DTPCari2"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :"); jLabel16.setName("jLabel16"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); TCari.setPreferredSize(new java.awt.Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6'); BtnCari.setText("Tampilkan"); BtnCari.setName("BtnCari"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(BtnCari);

        jLabel18.setText("Status :"); jLabel18.setName("jLabel18"); jLabel18.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass9.add(jLabel18);

        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Belum Terkirim", "Sudah Terkirim", "Semua" }));
        cmbStatus.setName("cmbStatus"); cmbStatus.setPreferredSize(new java.awt.Dimension(120, 23));
        panelGlass9.add(cmbStatus);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try { task.run(); } finally {
                SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
            }
        });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            ps = koneksi.prepareStatement(
                "select resep_obat.no_resep, resep_obat.tgl_perawatan, resep_obat.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
                "databarang.kode_brng, databarang.nama_brng, resep_dokter.jml, resep_dokter.aturan_pakai, satu_sehat_encounter.id_encounter, " +
                "ifnull(ssok.id_medication_dispense,'') as id_medication_dispense " +
                "from resep_obat inner join reg_periksa on resep_obat.no_rawat=reg_periksa.no_rawat " +
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "inner join resep_dokter on resep_obat.no_resep=resep_dokter.no_resep " +
                "inner join databarang on resep_dokter.kode_brng=databarang.kode_brng " +
                "left join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
                "left join satu_sehat_obat_kronis ssok on ssok.no_resep=resep_obat.no_resep and ssok.kode_brng=databarang.kode_brng " +
                "where resep_obat.tgl_perawatan between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (resep_obat.no_resep like ? or reg_periksa.no_rawat like ? or pasien.nm_pasien like ?) ") +
                "order by resep_obat.tgl_perawatan, resep_obat.no_resep"
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText().trim() + "%");
                    ps.setString(4, "%" + TCari.getText().trim() + "%");
                    ps.setString(5, "%" + TCari.getText().trim() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    String idDisp = rs.getString("id_medication_dispense") == null ? "" : rs.getString("id_medication_dispense").trim();
                    String statusKirim = !idDisp.isEmpty() ? "Terkirim Kronis" : (rs.getString("id_encounter") == null || rs.getString("id_encounter").equals("") ? "Belum Terkirim" : "Siap Kirim");
                    if (cmbStatus.getSelectedItem().toString().equals("Belum Terkirim") && !idDisp.isEmpty()) continue;
                    if (cmbStatus.getSelectedItem().toString().equals("Sudah Terkirim") && idDisp.isEmpty()) continue;

                    tabMode.addRow(new Object[]{
                        false, rs.getString("no_resep"), rs.getString("tgl_perawatan"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("no_ktp"), rs.getString("nama_brng"), rs.getString("jml"),
                        rs.getString("aturan_pakai"), rs.getString("id_encounter") == null ? "" : rs.getString("id_encounter"), statusKirim
                    });
                }
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private void kirimKronis() {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (Boolean.parseBoolean(tbObat.getValueAt(i, 0).toString())) {
                String noResep = tbObat.getValueAt(i, 1).toString();
                String tglResep = tbObat.getValueAt(i, 2).toString();
                String noRawat = tbObat.getValueAt(i, 3).toString();
                String nikPasien = tbObat.getValueAt(i, 6).toString();
                String namaBrng = tbObat.getValueAt(i, 7).toString();
                String jmlStr = tbObat.getValueAt(i, 8).toString();
                String aturanPakai = tbObat.getValueAt(i, 9).toString();
                String idEncounter = tbObat.getValueAt(i, 10).toString();
                if (idEncounter.equals("")) {
                    System.out.println("Encounter SATUSEHAT belum terkirim untuk no_rawat: " + noRawat);
                    continue;
                }
                try {
                    String idPasien = cekViaSatuSehat.resolvePatientIHS(noRawat, tbObat.getValueAt(i, 4).toString(), nikPasien.trim(), tbObat.getValueAt(i, 5).toString());
                    if (idPasien == null || idPasien.trim().isEmpty() || link.equals("")) continue;

                    String kodeBrng = Sequel.cariIsi("select kode_brng from databarang where nama_brng=? limit 1", namaBrng);
                    String kfaCode = Sequel.cariIsi("select obat_code from satu_sehat_mapping_obat where kode_brng=? limit 1", kodeBrng);
                    if (kfaCode == null || kfaCode.trim().isEmpty()) kfaCode = kodeBrng;

                    double jmlVal = 1;
                    try { jmlVal = Double.parseDouble(jmlStr.trim()); } catch (Exception ignored) {}
                    String claimDispenseType = jmlVal > 7 ? "23-hari-apotek-online" : "7-hari-inacbg";

                    String tglIso = tglResep.trim() + "T08:00:00+07:00";
                    if (tglResep.trim().length() > 10) tglIso = tglResep.trim().replace(" ", "T") + "+07:00";

                    String jsonBody = "{" +
                        "\"resourceType\": \"MedicationDispense\"," +
                        "\"contained\": [{" +
                            "\"resourceType\": \"Medication\"," +
                            "\"id\": \"med-1\"," +
                            "\"code\": {\"coding\": [{\"system\": \"http://sys-ids.kemkes.go.id/kfa\", \"code\": \"" + escJson(kfaCode) + "\", \"display\": \"" + escJson(namaBrng) + "\"}]}" +
                        "}]," +
                        "\"identifier\": [" +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + koneksiDB.IDSATUSEHAT() + "\", \"use\": \"official\", \"value\": \"" + escJson(noResep) + "\"}," +
                            "{\"system\": \"http://sys-ids.kemkes.go.id/claim-dispense-type\", \"use\": \"official\", \"value\": \"" + claimDispenseType + "\"}" +
                        "]," +
                        "\"status\": \"completed\"," +
                        "\"medicationReference\": {\"reference\": \"#med-1\", \"display\": \"" + escJson(namaBrng) + "\"}," +
                        "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                        "\"context\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                        "\"quantity\": {\"value\": " + jmlVal + ", \"unit\": \"TAB\"}," +
                        "\"whenHandedOver\": \"" + tglIso + "\"," +
                        "\"dosageInstruction\": [{\"text\": \"" + escJson(aturanPakai) + "\"}]" +
                    "}";

                    headers = new HttpHeaders();
                    headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    requestEntity = new HttpEntity(jsonBody, headers);
                    String res = api.getRest().exchange(link + "/MedicationDispense", org.springframework.http.HttpMethod.POST, requestEntity, String.class).getBody();
                    String idDisp = mapper.readTree(res).path("id").asText();
                    if (!idDisp.isEmpty()) {
                        Sequel.queryu2tf(
                            "insert into satu_sehat_obat_kronis (no_resep,kode_brng,claim_dispense_type,id_medication_dispense) values(?,?,?,?) " +
                            "on duplicate key update claim_dispense_type=values(claim_dispense_type),id_medication_dispense=values(id_medication_dispense)",
                            4,
                            new String[]{noResep, kodeBrng, claimDispenseType, idDisp}
                        );
                        tbObat.setValueAt("Terkirim (" + claimDispenseType + ")", i, 11);
                        tbObat.setValueAt(false, i, 0);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi Bridging Obat Kronis : " + e);
                }
            }
        }
    }

    private void cetakKronis() {
        if (tabMode.getRowCount() == 0) {
            fungsi.validasi.showMessage( "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Resep</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl.Resep</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Obat Kronis/PRB</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jumlah</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Aturan Pakai</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>" +
                    "</tr>"
                );
                for (i = 0; i < tbObat.getRowCount(); i++) {
                    htmlContent.append(
                        "<tr class='isi'>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 1).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 2).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 3).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 4).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 5).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 6).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 7).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 8).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 9).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 10).toString() + "</td>" +
                            "<td valign='top'>" + tbObat.getValueAt(i, 11).toString() + "</td>" +
                        "</tr>"
                    );
                }
                LoadHTML.setText(
                    "<html>" +
                      "<table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>" +
                        htmlContent.toString() +
                      "</table>" +
                    "</html>"
                );
                File g = new File("file2.css");
                BufferedWriter bg = new BufferedWriter(new FileWriter(g));
                bg.write(".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}");
                bg.close();

                File f = new File("DataSatuSehatObatKronis.html");
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                            "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                                "<tr class='isi2'>" +
                                    "<td valign='top' align='center'>" +
                                        "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                        akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                        akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                        "<font size='2' face='Tahoma'>DATA OBAT KRONIS / PRB SATU SEHAT<br><br></font>" +
                                    "</td>" +
                               "</tr>" +
                            "</table>"));
                bw.close();
                Desktop.getDesktop().browse(f.toURI());
            } catch (Exception e) {
                System.out.println("Notif Cetak : " + e);
            } finally {
                this.setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.ComboBox cmbStatus;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel15;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel18;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.Table tbObat;
}
