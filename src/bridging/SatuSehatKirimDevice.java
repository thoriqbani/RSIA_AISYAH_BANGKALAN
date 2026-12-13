/*
  By Mas Elkhanza
  Pengiriman Resource Device & UDI Alkes / Implan ke SATUSEHAT FHIR.
  Sumber data: reg_periksa, databarang, pasien, satu_sehat_encounter.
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

public final class SatuSehatKirimDevice extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public SatuSehatKirimDevice(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Pemakaian", "No.Rawat", "No.RM", "Nama Pasien", "Nama Alat / Alkes", "Kode UDI / Serial", "ID Encounter", "ID Device", "ID DeviceRequest", "ID DeviceUseStatement", "Status Kirim"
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
        tbDevice.setModel(tabMode);
        tbDevice.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbDevice.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 85, 120, 80, 160, 180, 140, 180, 180, 180, 180, 130};
        for (i = 0; i < w.length; i++) tbDevice.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        tbDevice.setDefaultRenderer(Object.class, new WarnaTable());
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
        tbDevice = new widget.Table(); jPanel3 = new javax.swing.JPanel(); panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label(); LCount = new widget.Label(); BtnAll = new widget.Button(); BtnKirim = new widget.Button();
        BtnPrint = new widget.Button(); BtnKeluar = new widget.Button(); panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label(); DTPCari1 = new widget.Tanggal(); jLabel17 = new widget.Label(); DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label(); TCari = new widget.TextBox(); BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1");
        ppPilihSemua.setText("Pilih Semua"); ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbDevice.getRowCount(); i++) tbDevice.setValueAt(true, i, 0); }); jPopupMenu1.add(ppPilihSemua);
        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.addActionListener(e -> { for (i = 0; i < tbDevice.getRowCount(); i++) tbDevice.setValueAt(false, i, 0); }); jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE); setUndecorated(true); setResizable(false);
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Device / Alkes UDI SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));
        Scroll.setOpaque(true); tbDevice.setComponentPopupMenu(jPopupMenu1); Scroll.setViewportView(tbDevice);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false); jPanel3.setPreferredSize(new java.awt.Dimension(44, 100)); jPanel3.setLayout(new java.awt.BorderLayout(1, 1));
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44)); panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel7.setText("Record :"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass8.add(jLabel7);
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new java.awt.Dimension(80, 23)); panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim Device"); BtnKirim.setPreferredSize(new java.awt.Dimension(130, 30)); BtnKirim.addActionListener(e -> runBackground(() -> kirimDevice())); panelGlass8.add(BtnKirim);
        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); BtnPrint.setText("Cetak"); BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30)); BtnPrint.addActionListener(e -> cetakDevice()); panelGlass8.add(BtnPrint);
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
                "satu_sehat_encounter.id_encounter, ifnull(satu_sehat_alkes.id_device,'') as id_device, " +
                "ifnull(satu_sehat_alkes.id_device_request,'') as id_device_request, " +
                "ifnull(satu_sehat_alkes.id_device_use_statement,'') as id_device_use_statement, " +
                "(select jpr.nm_perawatan from periksa_radiologi pr inner join jns_perawatan_radiologi jpr on pr.kd_jenis_prw=jpr.kd_jenis_prw where pr.no_rawat=reg_periksa.no_rawat limit 1) as nm_rad " +
                "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "left join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
                "left join satu_sehat_alkes on reg_periksa.no_rawat=satu_sehat_alkes.no_rawat " +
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
                    String idDev = SatuSehatAlkesHelper.nz(rs.getString("id_device"));
                    String idReq = SatuSehatAlkesHelper.nz(rs.getString("id_device_request"));
                    String idUse = SatuSehatAlkesHelper.nz(rs.getString("id_device_use_statement"));
                    String nmRad = SatuSehatAlkesHelper.nz(rs.getString("nm_rad")).toUpperCase();
                    String namaAlat = (nmRad.contains("USG") || nmRad.contains("SONO"))
                        ? "GE Healthcare Voluson USG (USG_OBGYN)"
                        : "LG Electronics ASHK100G (RADIOLOGI)";
                    String udi = (nmRad.contains("USG") || nmRad.contains("SONO"))
                        ? "UDI-USG-001"
                        : "UDI-DR-ASHK100G";
                    String status = idDev.isEmpty() ? "Belum Terkirim" : (!idReq.isEmpty() && !idUse.isEmpty() ? "Terkirim Lengkap" : "Terkirim Device");
                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_registrasi"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), namaAlat, udi,
                        SatuSehatAlkesHelper.nz(rs.getString("id_encounter")),
                        idDev, idReq, idUse, status
                    });
                }
            } finally { if (rs != null) rs.close(); if (ps != null) ps.close(); }
        } catch (Exception e) { System.out.println("Notifikasi : " + e); }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimDevice() {
        if (link.isEmpty()) return;
        for (i = 0; i < tbDevice.getRowCount(); i++) {
            if (Boolean.parseBoolean(tbDevice.getValueAt(i, 0).toString())) {
                String tglPemakaian = tbDevice.getValueAt(i, 1).toString();
                String noRawat = tbDevice.getValueAt(i, 2).toString();
                String nmAlkes = tbDevice.getValueAt(i, 5).toString();
                String udi = tbDevice.getValueAt(i, 6).toString();
                String idEncounter = SatuSehatAlkesHelper.nz(String.valueOf(tbDevice.getValueAt(i, 7))).trim();
                String idPatient = SatuSehatAlkesHelper.getPatientId(koneksi, cekViaSatuSehat, noRawat);
                String idPractitioner = SatuSehatAlkesHelper.getPractitionerId(koneksi, cekViaSatuSehat, noRawat);
                if (idPatient.isEmpty()) continue;

                boolean isUsg = nmAlkes.toUpperCase().contains("USG");
                String manufacturer = isUsg ? "GE Healthcare" : "LG Electronics";
                String modelName = isUsg ? "Voluson USG" : "ASHK100G";
                String authoredIso = tglPemakaian.trim() + "T08:00:00+07:00";

                String[] devIds = SatuSehatAlkesHelper.ensureDeviceChain(
                    koneksi, Sequel, api, link, noRawat, idPatient, idPractitioner, idEncounter,
                    authoredIso, manufacturer, modelName, nmAlkes, udi
                );
                if (!devIds[0].isEmpty()) tbDevice.setValueAt(devIds[0], i, 8);
                if (!devIds[1].isEmpty()) tbDevice.setValueAt(devIds[1], i, 9);
                if (!devIds[2].isEmpty()) tbDevice.setValueAt(devIds[2], i, 10);
                if (!devIds[0].isEmpty()) {
                    tbDevice.setValueAt((!devIds[1].isEmpty() && !devIds[2].isEmpty()) ? "Terkirim Lengkap" : "Terkirim Device", i, 11);
                    tbDevice.setValueAt(false, i, 0);
                }
            }
        }
    }

    private void cetakDevice() {
        if (tabMode.getRowCount() == 0) { JOptionPane.showMessageDialog(null, "Maaf, data sudah habis..."); return; }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StringBuilder html = new StringBuilder("<tr class='isi'><td><b>Tgl.Reg</b></td><td><b>No.Rawat</b></td><td><b>No.RM</b></td><td><b>Nama Pasien</b></td><td><b>Alkes/Implan</b></td><td><b>ID Device</b></td><td><b>ID DeviceRequest</b></td><td><b>ID DeviceUseStatement</b></td><td><b>Status</b></td></tr>");
            for (i = 0; i < tbDevice.getRowCount(); i++) {
                html.append("<tr class='isi'><td>").append(tbDevice.getValueAt(i, 1)).append("</td><td>").append(tbDevice.getValueAt(i, 2)).append("</td><td>").append(tbDevice.getValueAt(i, 3)).append("</td><td>").append(tbDevice.getValueAt(i, 4)).append("</td><td>").append(tbDevice.getValueAt(i, 5)).append("</td><td>").append(tbDevice.getValueAt(i, 8)).append("</td><td>").append(tbDevice.getValueAt(i, 9)).append("</td><td>").append(tbDevice.getValueAt(i, 10)).append("</td><td>").append(tbDevice.getValueAt(i, 11)).append("</td></tr>");
            }
            LoadHTML.setText("<html><table width='100%' border='0' cellpadding='1' cellspacing='0' class='tbl_form'>" + html.toString() + "</table></html>");
            File f = new File("DataSatuSehatDevice.html"); BufferedWriter bw = new BufferedWriter(new FileWriter(f));
            bw.write(LoadHTML.getText()); bw.close(); Desktop.getDesktop().browse(f.toURI());
        } catch (Exception e) { System.out.println("Notif Cetak : " + e); } finally { setCursor(Cursor.getDefaultCursor()); }
    }

    private widget.Button BtnAll, BtnCari, BtnKeluar, BtnKirim, BtnPrint; private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount, jLabel15, jLabel16, jLabel17, jLabel7; private widget.editorpane LoadHTML; private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel jPanel3; private javax.swing.JPopupMenu jPopupMenu1; private widget.panelisi panelGlass8, panelGlass9;
    private javax.swing.JMenuItem ppBersihkan, ppPilihSemua; private widget.ScrollPane Scroll; private widget.TextBox TCari; private widget.Table tbDevice;
}
