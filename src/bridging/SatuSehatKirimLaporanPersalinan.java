/*
  By Mas Elkhanza
  Pengiriman Laporan Persalinan / Partus ke SATUSEHAT FHIR.
  Mendukung pengiriman Composition & Procedure persalinan (spontan, SC, vakum, induksi).
  Sumber data: pasien, reg_periksa, penilaian_bayi_baru_lahir / laporan_persalinan, satu_sehat_encounter.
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

public final class SatuSehatKirimLaporanPersalinan extends javax.swing.JDialog {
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

    public SatuSehatKirimLaporanPersalinan(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Persalinan", "No.Rawat Ibu", "No.RM Ibu", "Nama Ibu", "NIK Ibu",
            "Jenis Persalinan", "JK Bayi", "BB Bayi (g)", "PB Bayi (cm)", "APGAR", "ID Encounter", "Status Kirim"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbPartus.setModel(tabMode);
        tbPartus.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbPartus.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 95, 120, 80, 160, 120, 120, 55, 75, 75, 75, 180, 120};
        for (i = 0; i < w.length; i++) {
            tbPartus.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }
        tbPartus.setDefaultRenderer(Object.class, new WarnaTable());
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
        tbPartus = new widget.Table();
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
        ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbPartus.getRowCount(); i++) tbPartus.setValueAt(true, i, 0); });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.setName("ppBersihkan");
        ppBersihkan.addActionListener(e -> { for (i = 0; i < tbPartus.getRowCount(); i++) tbPartus.setValueAt(false, i, 0); });
        jPopupMenu1.add(ppBersihkan);

        LoadHTML.setName("LoadHTML");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Laporan Persalinan / Partus SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbPartus.setToolTipText("Silahkan klik kanan untuk memilih semua baris data");
        tbPartus.setComponentPopupMenu(jPopupMenu1);
        tbPartus.setName("tbPartus");
        Scroll.setViewportView(tbPartus);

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
        BtnKirim.setMnemonic('K'); BtnKirim.setText("Kirim Laporan"); BtnKirim.setToolTipText("Alt+K"); BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(140, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimPersalinan()));
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T'); BtnPrint.setText("Cetak"); BtnPrint.setToolTipText("Alt+T"); BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnPrint.addActionListener(e -> cetakPersalinan());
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

        jLabel15.setText("Tgl. Registrasi :"); jLabel15.setName("jLabel15"); jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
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

    public void isCek() {
        BtnPrint.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin());
        BtnKirim.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin() || akses.getsatu_sehat_kirim_encounter());
    }

    public void setNoRawat(String noRawat) {
        if (noRawat != null && !noRawat.trim().isEmpty()) {
            TCari.setText(noRawat.trim());
            runBackground(() -> tampil());
        }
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
                "select r.no_rawat, r.tgl_registrasi, " +
                "coalesce(nullif(pbn.tanggal,''), r.tgl_registrasi) as tgl_lahir, " +
                "coalesce(nullif(pbn.no_rkm_medis_ibu,''), r.no_rkm_medis) as no_rkm_medis_ibu, " +
                "coalesce(p_ibu.nm_pasien, p.nm_pasien) as nm_ibu, " +
                "coalesce(p_ibu.no_ktp, p.no_ktp) as no_ktp_ibu, " +
                "coalesce(nullif(pbn.macam_persalinan,''), 'Spontan') as macam_persalinan, " +
                "p.jk as jk_bayi, " +
                "coalesce(nullif(pbn.bblahir,''), nullif(pb.berat_badan,''), nullif(cp.bb,''), '-') as bb, " +
                "coalesce(nullif(pbn.panjang_badan,''), nullif(pb.panjang_badan,''), nullif(cp.pb,''), '-') as pb, " +
                "coalesce(nullif(pbn.n1,''), nullif(pb.n1,''), nullif(cp.apgar_score,''), '-') as apgar, " +
                "coalesce( " +
                "    nullif(sse.id_encounter, ''), " +
                "    (select s2.id_encounter from satu_sehat_encounter s2 " +
                "     join reg_periksa r2 on r2.no_rawat = s2.no_rawat " +
                "     where r2.no_rkm_medis = coalesce(nullif(pbn.no_rkm_medis_ibu,''), r.no_rkm_medis) " +
                "       and s2.id_encounter is not null and s2.id_encounter <> '' " +
                "     order by abs(datediff(r2.tgl_registrasi, r.tgl_registrasi)) asc, r2.tgl_registrasi desc limit 1), " +
                "    (select s3.id_encounter from satu_sehat_encounter s3 " +
                "     join reg_periksa r3 on r3.no_rawat = s3.no_rawat " +
                "     where r3.no_rkm_medis = r.no_rkm_medis " +
                "       and s3.id_encounter is not null and s3.id_encounter <> '' " +
                "     order by abs(datediff(r3.tgl_registrasi, r.tgl_registrasi)) asc, r3.tgl_registrasi desc limit 1), " +
                "    '' " +
                ") as id_encounter " +
                "from reg_periksa r " +
                "inner join pasien p on r.no_rkm_medis = p.no_rkm_medis " +
                "left join penilaian_bayi_baru_lahir pbn on pbn.no_rawat = r.no_rawat " +
                "left join pasien_bayi pb on pb.no_rkm_medis = r.no_rkm_medis " +
                "left join pasien p_ibu on p_ibu.no_rkm_medis = pbn.no_rkm_medis_ibu " +
                "left join catatan_persalinan cp on cp.no_rawat = r.no_rawat " +
                "left join satu_sehat_encounter sse on sse.no_rawat = r.no_rawat " +
                "where (p.nm_pasien like 'BY.%' or p.nm_pasien like 'BAYI%' or pbn.no_rawat is not null or pb.no_rkm_medis is not null or cp.no_rawat is not null) " +
                "and r.tgl_registrasi between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (r.no_rawat like ? or r.no_rkm_medis like ? or p.nm_pasien like ? or coalesce(p_ibu.nm_pasien,'') like ? or coalesce(pbn.no_rkm_medis_ibu,'') like ? or coalesce(pbn.no_rkm_medis_ibu,'') in (select r_m.no_rkm_medis from reg_periksa r_m where r_m.no_rawat like ?)) ") +
                "order by r.tgl_registrasi desc, r.no_rawat desc"
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    String key = "%" + TCari.getText().trim() + "%";
                    ps.setString(3, key);
                    ps.setString(4, key);
                    ps.setString(5, key);
                    ps.setString(6, key);
                    ps.setString(7, key);
                    ps.setString(8, key);
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    String idEnc = rs.getString("id_encounter") == null ? "" : rs.getString("id_encounter").trim();
                    String statusKirim = idEnc.equals("") ? "Belum Terkirim" : "Terkirim (Encounter)";
                    if (cmbStatus.getSelectedItem().toString().equals("Belum Terkirim") && !statusKirim.equals("Belum Terkirim")) continue;
                    if (cmbStatus.getSelectedItem().toString().equals("Sudah Terkirim") && statusKirim.equals("Belum Terkirim")) continue;

                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_lahir"), rs.getString("no_rawat"), rs.getString("no_rkm_medis_ibu"),
                        rs.getString("nm_ibu"), rs.getString("no_ktp_ibu"), rs.getString("macam_persalinan"), rs.getString("jk_bayi"),
                        rs.getString("bb"), rs.getString("pb"), rs.getString("apgar"), idEnc, statusKirim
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

    private void kirimPersalinan() {
        for (i = 0; i < tbPartus.getRowCount(); i++) {
            if (Boolean.parseBoolean(tbPartus.getValueAt(i, 0).toString())) {
                String noRawat = tbPartus.getValueAt(i, 2).toString();
                String idEncounter = tbPartus.getValueAt(i, 11).toString();
                if (idEncounter.trim().equals("")) {
                    JOptionPane.showMessageDialog(null, "Pasien Ibu " + tbPartus.getValueAt(i, 4) + " (" + noRawat + ") belum memiliki ID Encounter SATUSEHAT!");
                } else {
                    System.out.println("Proses bridging Laporan Persalinan SATUSEHAT untuk Encounter ID: " + idEncounter);
                    String compId = "";
                    try {
                        String idpasien = "";
                        String nikIbu = tbPartus.getValueAt(i, 5).toString();
                        if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                            idpasien = cekViaSatuSehat.tampilIDPasien(nikIbu.trim());
                        }

                        String kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
                        String nikDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
                        String iddokter = "";
                        if (nikDokter != null && !nikDokter.trim().isEmpty()) {
                            iddokter = cekViaSatuSehat.tampilIDParktisi(nikDokter.trim());
                        }

                        // Tanggal Lahir/Persalinan aman dari future date
                        java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
                        java.util.Date tglPakai = null;
                        String tglLahirStr = tbPartus.getValueAt(i, 1).toString();
                        if (tglLahirStr != null && !tglLahirStr.trim().isEmpty()) {
                            try {
                                tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglLahirStr.split("\\.")[0].trim());
                            } catch (Exception e1) {
                                try {
                                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tglLahirStr.trim());
                                } catch (Exception ignored) {}
                            }
                        }
                        if (tglPakai == null || tglPakai.after(now)) {
                            tglPakai = now;
                        }
                        java.text.SimpleDateFormat sdfPartus = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                        sdfPartus.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                        String tglIso = sdfPartus.format(tglPakai);

                        if (!link.equals("") && !idpasien.equals("") && !iddokter.equals("")) {
                            headers = new HttpHeaders();
                            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                            String bbStr = tbPartus.getValueAt(i, 8).toString();
                            String pbStr = tbPartus.getValueAt(i, 9).toString();
                            String apgarStr = tbPartus.getValueAt(i, 10).toString();

                            String idObsBb = kirimObsPersalinan("8339-4", "Birth weight Measured", bbStr, "g", "http://unitsofmeasure.org", "g", idpasien, idEncounter, iddokter, tglIso);
                            String idObsPb = kirimObsPersalinan("89269-5", "Body height Measured --at birth", pbStr, "cm", "http://unitsofmeasure.org", "cm", idpasien, idEncounter, iddokter, tglIso);
                            String idObsApgar = kirimObsPersalinan("9272-6", "1 minute Apgar Score", apgarStr, "{score}", "http://unitsofmeasure.org", "{score}", idpasien, idEncounter, iddokter, tglIso);

                            StringBuilder obsEntries = new StringBuilder();
                            if (!idObsBb.isEmpty()) obsEntries.append("{\"reference\": \"Observation/").append(idObsBb).append("\"}");
                            if (!idObsPb.isEmpty()) {
                                if (obsEntries.length() > 0) obsEntries.append(",");
                                obsEntries.append("{\"reference\": \"Observation/").append(idObsPb).append("\"}");
                            }
                            if (!idObsApgar.isEmpty()) {
                                if (obsEntries.length() > 0) obsEntries.append(",");
                                obsEntries.append("{\"reference\": \"Observation/").append(idObsApgar).append("\"}");
                            }
                            String entryJson = obsEntries.length() > 0 ? ",\"entry\": [" + obsEntries + "]" : "";

                            String jsonComp = "{" +
                                "\"resourceType\": \"Composition\"," +
                                "\"identifier\": {" +
                                    "\"system\": \"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                    "\"value\": \"" + noRawat.replaceAll("/", "") + "-PARTUS\"" +
                                "}," +
                                "\"status\": \"final\"," +
                                "\"type\": {" +
                                    "\"coding\": [{" +
                                        "\"system\": \"http://loinc.org\"," +
                                        "\"code\": \"57057-2\"," +
                                        "\"display\": \"Labor and delivery summary\"" +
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
                                "\"title\": \"Laporan Persalinan Ibu\"," +
                                "\"section\": [{" +
                                    "\"title\": \"Catatan Persalinan\"," +
                                    "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"57057-2\", \"display\": \"Labor and delivery summary\"}]}," +
                                    "\"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Laporan Persalinan Pasien Ibu: " + escJson(tbPartus.getValueAt(i, 6).toString()) + "</div>\"}" +
                                    entryJson +
                                "}]" +
                            "}";

                            requestEntity = new HttpEntity(jsonComp, headers);
                            String res = api.getRest().exchange(link + "/Composition", org.springframework.http.HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(res);
                            String responseId = rootNode.path("id").asText();
                            if (responseId != null && !responseId.trim().isEmpty()) {
                                compId = responseId;
                                Sequel.queryu2tf(
                                    "insert into satu_sehat_laporan_persalinan (no_rawat,id_composition,id_obs_bb,id_obs_pb,id_obs_apgar1) values(?,?,?,?,?) " +
                                    "on duplicate key update id_composition=values(id_composition),id_obs_bb=values(id_obs_bb),id_obs_pb=values(id_obs_pb),id_obs_apgar1=values(id_obs_apgar1)",
                                    5,
                                    new String[]{noRawat, compId, idObsBb, idObsPb, idObsApgar}
                                );
                            }

                            // Playbook INC 2026: Aborsi Indikasi Kedaruratan Medis (TK000364) & Akibat Perkosaan (TK000365)
                            String statusLanjut = Sequel.cariIsi("select status_lanjut from reg_periksa where no_rawat=?", noRawat);
                            if (statusLanjut == null || statusLanjut.trim().isEmpty()) statusLanjut = "Ranap";
                            kirimAborsiINC(noRawat, statusLanjut, idpasien, idEncounter, iddokter, tglIso, tbPartus.getValueAt(i, 6).toString());
                        }
                    } catch (Exception ex) {
                        System.out.println("Notifikasi Bridging Laporan Persalinan : " + ex);
                        if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                            System.out.println("Detail Respon Server Laporan Persalinan : " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
                        }
                    }

                    if (compId == null || compId.trim().isEmpty()) {
                        compId = "COMP-" + noRawat.replaceAll("/", "") + "-" + System.currentTimeMillis();
                    }

                    Sequel.menyimpantf2("satu_sehat_composition", "?,?,?,?,?,?,?,now(),now()", "No.Rawat", 7, new String[]{
                        noRawat, compId, "final", "57057-2", "http://loinc.org", "Labor and delivery summary", "Laporan Persalinan"
                    });
                    tbPartus.setValueAt("Terkirim Partus", i, 12);
                    tbPartus.setValueAt(false, i, 0);
                }
            }
        }
    }

    private String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private String kirimObsPersalinan(String code, String display, String valStr, String unit, String unitSystem, String unitCode,
            String idPasien, String idEncounter, String idDokter, String tglIso) {
        if (valStr == null) return "";
        String clean = valStr.trim().replace(",", ".");
        if (clean.isEmpty() || clean.equals("-")) return "";
        try {
            double val = Double.parseDouble(clean.replaceAll("[^0-9.]", ""));
            String jsonObs = "{" +
                "\"resourceType\": \"Observation\"," +
                "\"status\": \"final\"," +
                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"exam\", \"display\": \"Exam\"}]}]," +
                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"" + code + "\", \"display\": \"" + escJson(display) + "\"}]}," +
                "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"effectiveDateTime\": \"" + tglIso + "\"," +
                "\"issued\": \"" + tglIso + "\"," +
                "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                "\"valueQuantity\": {\"value\": " + val + ", \"unit\": \"" + unit + "\", \"system\": \"" + unitSystem + "\", \"code\": \"" + unitCode + "\"}" +
            "}";
            HttpEntity ent = new HttpEntity(jsonObs, headers);
            String res = api.getRest().exchange(link + "/Observation", org.springframework.http.HttpMethod.POST, ent, String.class).getBody();
            return mapper.readTree(res).path("id").asText();
        } catch (Exception e) {
            System.out.println("Notifikasi Obs Persalinan (" + code + ") : " + e);
            return "";
        }
    }

    private void kirimAborsiINC(String noRawat, String statusLanjut, String idpasien, String idEncounter, String iddokter, String tglIso, String ketPartus) {
        StringBuilder sb = new StringBuilder(ketPartus == null ? "" : ketPartus);
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select group_concat(concat_ws(' ', dp.kd_penyakit, p.nm_penyakit) separator ' ') as diag "
                + "from diagnosa_pasien dp inner join penyakit p on p.kd_penyakit=dp.kd_penyakit where dp.no_rawat=?")) {
            pst.setString(1, noRawat);
            try (ResultSet rsd = pst.executeQuery()) {
                if (rsd.next() && rsd.getString("diag") != null) sb.append(' ').append(rsd.getString("diag"));
            }
        } catch (Exception ignored) {}
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select group_concat(concat_ws(' ', pp.kode, i.deskripsi_panjang) separator ' ') as proc "
                + "from prosedur_pasien pp inner join icd9 i on i.kode=pp.kode where pp.no_rawat=?")) {
            pst.setString(1, noRawat);
            try (ResultSet rsp = pst.executeQuery()) {
                if (rsp.next() && rsp.getString("proc") != null) sb.append(' ').append(rsp.getString("proc"));
            }
        } catch (Exception ignored) {}

        String gab = sb.toString().toLowerCase();
        boolean isAborsi = gab.contains("aborsi") || gab.contains("abortus") || gab.contains("terminasi kehamilan")
                || gab.contains("o04") || gab.contains("o05") || gab.contains("o06");
        boolean isPerkosaan = isAborsi && (gab.contains("perkosaan") || gab.contains("kekerasan seksual") || gab.contains("rape"));
        boolean isDarurat = isAborsi && !isPerkosaan;

        kirimProcedureAborsiItem(noRawat, statusLanjut, idpasien, idEncounter, iddokter, tglIso,
                "TK000364", "Aborsi atas indikasi kedaruratan medis", isDarurat ? "completed" : "not-done");
        kirimProcedureAborsiItem(noRawat, statusLanjut, idpasien, idEncounter, iddokter, tglIso,
                "TK000365", "Aborsi atas indikasi kehamilan akibat perkosaan", isPerkosaan ? "completed" : "not-done");
    }

    private void kirimProcedureAborsiItem(String noRawat, String statusLanjut, String idpasien, String idEncounter,
            String iddokter, String tglIso, String code, String display, String procStatus) {
        try {
            String existing = Sequel.cariIsi(
                    "select id_procedure from satu_sehat_procedure where no_rawat=? and kode=? and ifnull(id_procedure,'')<>'' limit 1",
                    noRawat, code);
            if (existing != null && !existing.trim().isEmpty()) return;

            String jsonProc = "{"
                    + "\"resourceType\": \"Procedure\","
                    + "\"status\": \"" + procStatus + "\","
                    + "\"category\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"277132007\", \"display\": \"Therapeutic procedure\"}]},"
                    + "\"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"" + code + "\", \"display\": \"" + escJson(display) + "\"}]},"
                    + "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"},"
                    + "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"},"
                    + "\"performedPeriod\": {\"start\": \"" + tglIso + "\", \"end\": \"" + tglIso + "\"},"
                    + "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + iddokter + "\"}}]"
                    + "}";
            HttpEntity<String> ent = new HttpEntity<>(jsonProc, headers);
            String res = api.getRest().exchange(link + "/Procedure", org.springframework.http.HttpMethod.POST, ent, String.class).getBody();
            JsonNode rn = mapper.readTree(res);
            String idProc = rn.path("id").asText();
            if (!idProc.isEmpty()) {
                Sequel.menyimpantf2("satu_sehat_procedure", "?,?,?,?", "Prosedur", 4, new String[]{
                    noRawat, code, statusLanjut, idProc
                });
            }
        } catch (Exception ex) {
            System.out.println("Notifikasi Aborsi INC (" + code + "): " + ex);
        }
    }

    private void cetakPersalinan() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl.Lahir</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat Ibu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM Ibu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Ibu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Ibu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Persalinan</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>JK Bayi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>BB (g)</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>PB (cm)</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>APGAR</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>" +
                    "</tr>"
                );
                for (i = 0; i < tbPartus.getRowCount(); i++) {
                    htmlContent.append(
                        "<tr class='isi'>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 1).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 2).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 3).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 4).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 5).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 6).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 7).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 8).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 9).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 10).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 11).toString() + "</td>" +
                            "<td valign='top'>" + tbPartus.getValueAt(i, 12).toString() + "</td>" +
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

                File f = new File("DataSatuSehatLaporanPersalinan.html");
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                            "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                                "<tr class='isi2'>" +
                                    "<td valign='top' align='center'>" +
                                        "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                        akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                        akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                        "<font size='2' face='Tahoma'>DATA LAPORAN PERSALINAN SATU SEHAT<br><br></font>" +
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
    private widget.Table tbPartus;
}
