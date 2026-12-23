package bridging;

import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Cursor;
import java.awt.Dimension;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Pengiriman Resource DeviceDispense (Penyerahan Alkes) ke SATUSEHAT FHIR.
 */
public final class SatuSehatKirimDeviceDispense extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String link = "";

    public SatuSehatKirimDeviceDispense(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 620);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Reg", "No.Rawat", "No.RM", "Nama Pasien", "ID Encounter", "ID Device", "ID DeviceRequest", "ID DeviceDispense"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbData.setModel(tabMode);
        tbData.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {24, 85, 120, 80, 160, 140, 140, 140, 140};
        for (int i = 0; i < w.length; i++) tbData.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        tbData.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbData = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnKirim = new widget.Button();
        BtnAll = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.addActionListener(e -> { for (int i = 0; i < tbData.getRowCount(); i++) tbData.setValueAt(true, i, 0); });
        jPopupMenu1.add(ppPilihSemua);
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.addActionListener(e -> { for (int i = 0; i < tbData.getRowCount(); i++) tbData.setValueAt(false, i, 0); });
        jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Pengiriman DeviceDispense Alkes SATUSEHAT ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));
        Scroll.setOpaque(true);
        tbData.setComponentPopupMenu(jPopupMenu1);
        Scroll.setViewportView(tbData);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel7.setText("Record :"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass8.add(jLabel7);
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new java.awt.Dimension(80, 23)); panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim DeviceDispense"); BtnKirim.setPreferredSize(new java.awt.Dimension(155, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimData())); panelGlass8.add(BtnKirim);
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua"); BtnAll.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); }); panelGlass8.add(BtnAll);
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar"); BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose()); panelGlass8.add(BtnKeluar);
        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel15.setText("Tgl. Reg :"); jLabel15.setPreferredSize(new java.awt.Dimension(70, 23)); panelGlass9.add(jLabel15);
        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari1);
        jLabel17.setText("s.d."); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23)); panelGlass9.add(jLabel17);
        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari2);
        jLabel16.setText("Key Word :"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23)); panelGlass9.add(jLabel16);
        TCari.setPreferredSize(new java.awt.Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        panelGlass9.add(TCari);
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setText("Tampilkan"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil())); panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> { try { task.run(); } finally { SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor())); } });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String sql = "select rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, " +
                "ifnull(sse.id_encounter,'') as id_encounter, ifnull(sa.id_device,'') as id_device, " +
                "ifnull(sa.id_device_request,'') as id_device_request, ifnull(sa.id_device_dispense,'') as id_device_dispense " +
                "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
                "left join satu_sehat_encounter sse on rp.no_rawat=sse.no_rawat " +
                "left join satu_sehat_alkes sa on rp.no_rawat=sa.no_rawat " +
                "where rp.tgl_registrasi between ? and ? " +
                (TCari.getText().trim().isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ?) ") +
                "order by rp.tgl_registrasi desc, rp.no_rawat desc";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            if (!TCari.getText().trim().isEmpty()) {
                String key = "%" + TCari.getText().trim() + "%";
                ps.setString(3, key); ps.setString(4, key); ps.setString(5, key);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_registrasi"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("id_encounter"), rs.getString("id_device"),
                        rs.getString("id_device_request"), rs.getString("id_device_dispense")
                    });
                }
            }
        } catch (Exception e) { System.out.println("Notifikasi : " + e); }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimData() {
        if (link.isEmpty()) return;
        for (int i = 0; i < tbData.getRowCount(); i++) {
            if (!Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) continue;
            String tglReg = String.valueOf(tbData.getValueAt(i, 1));
            String noRawat = String.valueOf(tbData.getValueAt(i, 2));
            String idEncounter = String.valueOf(tbData.getValueAt(i, 5)).trim();
            String idDevice = String.valueOf(tbData.getValueAt(i, 6)).trim();
            String idReq = String.valueOf(tbData.getValueAt(i, 7)).trim();
            if (idEncounter.isEmpty() || idDevice.isEmpty()) {
                fungsi.validasi.showMessage( "Pastikan ID Encounter dan ID Device sudah tersedia untuk " + noRawat);
                continue;
            }
            String idPatient = SatuSehatAlkesHelper.getPatientId(koneksi, cekViaSatuSehat, noRawat);
            if (idPatient.isEmpty()) continue;

            String basedOnJson = idReq.isEmpty() ? "" : "\"basedOn\": [{\"reference\": \"DeviceRequest/" + idReq + "\"}],";
            String jsonBody = "{" +
                "\"resourceType\": \"DeviceDispense\"," +
                basedOnJson +
                "\"status\": \"completed\"," +
                "\"subject\": {\"reference\": \"Patient/" + idPatient + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"device\": {\"reference\": \"Device/" + idDevice + "\"}," +
                "\"preparedDate\": \"" + tglReg.trim() + "T08:00:00+07:00\"," +
                "\"whenPrepared\": \"" + tglReg.trim() + "T08:00:00+07:00\"," +
                "\"whenHandedOver\": \"" + tglReg.trim() + "T08:30:00+07:00\"," +
                "\"receiver\": {\"reference\": \"Patient/" + idPatient + "\"}" +
            "}";
            String idDisp = SatuSehatAlkesHelper.postResource(api, link, "DeviceDispense", jsonBody);
            if (!idDisp.isEmpty()) {
                SatuSehatAlkesHelper.saveId(Sequel, noRawat, "id_device_dispense", idDisp);
                tbData.setValueAt(idDisp, i, 8);
                tbData.setValueAt(false, i, 0);
            }
        }
    }

    private widget.Button BtnAll, BtnCari, BtnKeluar, BtnKirim;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount, jLabel15, jLabel16, jLabel17, jLabel7;
    private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8, panelGlass9;
    private javax.swing.JMenuItem ppBersihkan, ppPilihSemua;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.Table tbData;
}
