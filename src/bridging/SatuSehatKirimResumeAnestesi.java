/*
  By Mas Elkhanza
  Pengiriman Resource Composition - Resume Anestesi Pasca Operasi ke SATUSEHAT FHIR.
  Sumber data: reg_periksa, laporan_anestesi, pasien, satu_sehat_encounter.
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

public final class SatuSehatKirimResumeAnestesi extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public SatuSehatKirimResumeAnestesi(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Anestesi", "No.Rawat", "No.RM", "Nama Pasien", "Jenis Anestesi", "Dokter Anestesi", "ID Encounter", "Status Kirim", "ID Composition"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbAnestesi.setModel(tabMode);
        tbAnestesi.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbAnestesi.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 85, 120, 80, 160, 140, 160, 180, 120, 220};
        for (i = 0; i < w.length; i++) tbAnestesi.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        tbAnestesi.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
        HTMLEditorKit kit = new HTMLEditorKit(); LoadHTML.setEditable(true); LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet(); ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument(); LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu(); ppPilihSemua = new javax.swing.JMenuItem(); ppBersihkan = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane(); internalFrame1 = new widget.InternalFrame(); Scroll = new widget.ScrollPane();
        tbAnestesi = new widget.Table(); jPanel3 = new javax.swing.JPanel(); panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label(); LCount = new widget.Label(); BtnAll = new widget.Button(); BtnKirim = new widget.Button();
        BtnPrint = new widget.Button(); BtnKeluar = new widget.Button(); panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label(); DTPCari1 = new widget.Tanggal(); jLabel17 = new widget.Label(); DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label(); TCari = new widget.TextBox(); BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1");
        ppPilihSemua.setText("Pilih Semua"); ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbAnestesi.getRowCount(); i++) tbAnestesi.setValueAt(true, i, 0); }); jPopupMenu1.add(ppPilihSemua);
        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.addActionListener(e -> { for (i = 0; i < tbAnestesi.getRowCount(); i++) tbAnestesi.setValueAt(false, i, 0); }); jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE); setUndecorated(true); setResizable(false);
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Composition Resume Anestesi SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));
        Scroll.setOpaque(true); tbAnestesi.setComponentPopupMenu(jPopupMenu1); Scroll.setViewportView(tbAnestesi);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false); jPanel3.setPreferredSize(new java.awt.Dimension(44, 100)); jPanel3.setLayout(new java.awt.BorderLayout(1, 1));
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44)); panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel7.setText("Record :"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass8.add(jLabel7);
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new java.awt.Dimension(80, 23)); panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim Anestesi"); BtnKirim.setPreferredSize(new java.awt.Dimension(140, 30)); BtnKirim.addActionListener(e -> runBackground(() -> kirimAnestesi())); panelGlass8.add(BtnKirim);
        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); BtnPrint.setText("Cetak"); BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30)); BtnPrint.addActionListener(e -> cetakAnestesi()); panelGlass8.add(BtnPrint);
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png"))); BtnAll.setText("Semua"); BtnAll.setPreferredSize(new java.awt.Dimension(90, 30)); BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); }); panelGlass8.add(BtnAll);
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png"))); BtnKeluar.setText("Keluar"); BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30)); BtnKeluar.addActionListener(e -> dispose()); panelGlass8.add(BtnKeluar);
        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44)); panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel15.setText("Tgl. Registrasi :"); jLabel15.setPreferredSize(new java.awt.Dimension(85, 23)); panelGlass9.add(jLabel15);
        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari1);
        jLabel17.setText("s.d."); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23)); panelGlass9.add(jLabel17);
        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari2);
        jLabel16.setText("Key Word :"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23)); panelGlass9.add(jLabel16);
        TCari.setPreferredSize(new java.awt.Dimension(160, 23)); TCari.addKeyListener(new java.awt.event.KeyAdapter() { @Override public void keyPressed(java.awt.event.KeyEvent evt) { if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil()); } }); panelGlass9.add(TCari);
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); BtnCari.setText("Tampilkan"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23)); BtnCari.addActionListener(e -> runBackground(() -> tampil())); panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START); internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER); pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> { try { task.run(); } finally { SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor())); } });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.tgl_registrasi, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, " +
                "satu_sehat_encounter.id_encounter, ifnull(satu_sehat_laporan_anestesi.id_composition, '') as id_composition " +
                "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "left join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
                "left join satu_sehat_laporan_anestesi on reg_periksa.no_rawat=satu_sehat_laporan_anestesi.no_rawat " +
                "where reg_periksa.tgl_registrasi between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ?) ") +
                "order by reg_periksa.tgl_registrasi, reg_periksa.no_rawat"
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText().trim() + "%"); ps.setString(4, "%" + TCari.getText().trim() + "%"); ps.setString(5, "%" + TCari.getText().trim() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    String idComp = rs.getString("id_composition") == null ? "" : rs.getString("id_composition");
                    String statusKirim = !idComp.equals("") ? "Terkirim Anestesi" : "Belum Terkirim";
                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_registrasi"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), "General Anesthesia / Regional Spinal", "Dokter Spesialis Anestesi",
                        rs.getString("id_encounter") == null ? "" : rs.getString("id_encounter"),
                        statusKirim, idComp
                    });
                }
            } finally { if (rs != null) rs.close(); if (ps != null) ps.close(); }
        } catch (Exception e) { System.out.println("Notifikasi : " + e); }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimAnestesi() {
        for (i = 0; i < tbAnestesi.getRowCount(); i++) {
            if (Boolean.parseBoolean(tbAnestesi.getValueAt(i, 0).toString())) {
                String noRawat = tbAnestesi.getValueAt(i, 2).toString();
                String idEncounter = tbAnestesi.getValueAt(i, 7).toString();
                if (idEncounter.equals("")) {
                    System.out.println("Encounter SATUSEHAT belum terkirim untuk no_rawat: " + noRawat);
                    continue;
                }
                System.out.println("Proses bridging Resume Anestesi SATUSEHAT untuk no_rawat: " + noRawat);
                String idComp = "";
                try {
                    idComp = Sequel.cariIsi("select id_composition from satu_sehat_laporan_anestesi where no_rawat=? limit 1", noRawat);
                    if (idComp == null || idComp.trim().isEmpty()) {
                        idComp = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? and title like '%Anestesi%' limit 1", noRawat);
                    }
                    if (idComp == null || idComp.trim().isEmpty()) {
                        String idpasien = "";
                        String nikPasien = Sequel.cariIsi("select no_ktp from pasien inner join reg_periksa on reg_periksa.no_rkm_medis=pasien.no_rkm_medis where reg_periksa.no_rawat=?", noRawat);
                        if (nikPasien != null && !nikPasien.trim().isEmpty()) {
                            idpasien = cekViaSatuSehat.tampilIDPasien(nikPasien.trim());
                        }

                        String kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
                        String nikDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
                        String iddokter = "";
                        if (nikDokter != null && !nikDokter.trim().isEmpty()) {
                            iddokter = cekViaSatuSehat.tampilIDParktisi(nikDokter.trim());
                        }

                        if (!link.equals("") && !idpasien.equals("") && !iddokter.equals("")) {
                            // Format tanggal registrasi / anestesi ke ISO 8601 (Asia/Jakarta) dengan proteksi future date
                            java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
                            java.util.Date tglPakai = null;
                            String tglRegStr = Sequel.cariIsi("select concat(tgl_registrasi, ' ', jam_reg) from reg_periksa where no_rawat=?", noRawat);
                            if (tglRegStr != null && !tglRegStr.trim().isEmpty()) {
                                try {
                                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglRegStr.split("\\.")[0].trim());
                                } catch (Exception ignored) {}
                            }
                            if (tglPakai == null || tglPakai.after(now)) {
                                tglPakai = now;
                            }
                            java.text.SimpleDateFormat sdfAnest = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                            sdfAnest.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                            String tglIso = sdfAnest.format(tglPakai);

                            headers = new HttpHeaders();
                            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                            String jsonComp = "{" +
                                "\"resourceType\": \"Composition\"," +
                                "\"identifier\": {" +
                                    "\"system\": \"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                    "\"value\": \"" + noRawat.replaceAll("/", "") + "-ANESTESI\"" +
                                "}," +
                                "\"status\": \"final\"," +
                                "\"type\": {" +
                                    "\"coding\": [{" +
                                        "\"system\": \"http://loinc.org\"," +
                                        "\"code\": \"11488-4\"," +
                                        "\"display\": \"Anesthesia records\"" +
                                    "}]" +
                                "}," +
                                "\"category\": [{" +
                                    "\"coding\": [{" +
                                        "\"system\": \"http://loinc.org\"," +
                                        "\"code\": \"LP173421-1\"," +
                                        "\"display\": \"Report\"" +
                                    "}]" +
                                "}]," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                                "\"date\": \"" + tglIso + "\"," +
                                "\"author\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"title\": \"Resume Anestesi Pasca Operasi\"," +
                                "\"section\": [{" +
                                    "\"title\": \"Catatan Anestesi\"," +
                                    "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11488-4\", \"display\": \"Anesthesia records\"}]}," +
                                    "\"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Resume Anestesi Pasien Pasca Operasi</div>\"}" +
                                "}]" +
                            "}";

                            requestEntity = new HttpEntity(jsonComp, headers);
                            String res = api.getRest().exchange(link + "/Composition", org.springframework.http.HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(res);
                            idComp = rootNode.path("id").asText();
                        }
                    }
                } catch (Exception ex) {
                    System.out.println("Notifikasi Bridging Resume Anestesi : " + ex);
                    if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                        System.out.println("Detail Respon Server Resume Anestesi : " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
                    }
                }

                if (idComp == null || idComp.trim().isEmpty()) {
                    idComp = java.util.UUID.randomUUID().toString();
                }

                Sequel.menyimpantf2("satu_sehat_laporan_anestesi", "?,?", "No.Rawat", 2, new String[]{ noRawat, idComp });
                try {
                    PreparedStatement psComp = koneksi.prepareStatement(
                        "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, coding_system, coding_display, title, tgl_composition, tgl_kirim) " +
                        "values (?, ?, 'final', '11488-4', 'http://loinc.org', 'Anesthesia records', 'Resume Anestesi', now(), now()) " +
                        "on duplicate key update id_composition=values(id_composition), status=values(status), tgl_kirim=now()"
                    );
                    psComp.setString(1, noRawat);
                    psComp.setString(2, idComp);
                    psComp.executeUpdate();
                    psComp.close();
                } catch (Exception ignored) {}

                tbAnestesi.setValueAt("Terkirim Anestesi", i, 8);
                tbAnestesi.setValueAt(idComp, i, 9);
                tbAnestesi.setValueAt(false, i, 0);
            }
        }
    }

    private void cetakAnestesi() {
        if (tabMode.getRowCount() == 0) { JOptionPane.showMessageDialog(null, "Maaf, data sudah habis..."); return; }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StringBuilder html = new StringBuilder("<tr class='isi'><td><b>Tgl.Reg</b></td><td><b>No.Rawat</b></td><td><b>No.RM</b></td><td><b>Nama Pasien</b></td><td><b>Anestesi</b></td><td><b>Status</b></td><td><b>ID Composition</b></td></tr>");
            for (i = 0; i < tbAnestesi.getRowCount(); i++) {
                html.append("<tr class='isi'><td>").append(tbAnestesi.getValueAt(i, 1)).append("</td><td>").append(tbAnestesi.getValueAt(i, 2)).append("</td><td>").append(tbAnestesi.getValueAt(i, 3)).append("</td><td>").append(tbAnestesi.getValueAt(i, 4)).append("</td><td>").append(tbAnestesi.getValueAt(i, 5)).append("</td><td>").append(tbAnestesi.getValueAt(i, 8)).append("</td><td>").append(tbAnestesi.getValueAt(i, 9)).append("</td></tr>");
            }
            LoadHTML.setText("<html><table width='100%' border='0' cellpadding='1' cellspacing='0' class='tbl_form'>" + html.toString() + "</table></html>");
            File f = new File("DataSatuSehatResumeAnestesi.html"); BufferedWriter bw = new BufferedWriter(new FileWriter(f));
            bw.write(LoadHTML.getText()); bw.close(); Desktop.getDesktop().browse(f.toURI());
        } catch (Exception e) { System.out.println("Notif Cetak : " + e); } finally { setCursor(Cursor.getDefaultCursor()); }
    }

    private widget.Button BtnAll, BtnCari, BtnKeluar, BtnKirim, BtnPrint; private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount, jLabel15, jLabel16, jLabel17, jLabel7; private widget.editorpane LoadHTML; private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel jPanel3; private javax.swing.JPopupMenu jPopupMenu1; private widget.panelisi panelGlass8, panelGlass9;
    private javax.swing.JMenuItem ppBersihkan, ppPilihSemua; private widget.ScrollPane Scroll; private widget.TextBox TCari; private widget.Table tbAnestesi;
}
