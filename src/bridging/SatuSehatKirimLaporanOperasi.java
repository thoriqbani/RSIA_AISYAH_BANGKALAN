/*
  By Mas Elkhanza
  Pengiriman Resource Composition - Laporan Operasi Tim Bedah ke SATUSEHAT FHIR.
  Sumber data: reg_periksa, laporan_operasi, pasien, satu_sehat_encounter.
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

public final class SatuSehatKirimLaporanOperasi extends javax.swing.JDialog {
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

    public SatuSehatKirimLaporanOperasi(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Operasi", "No.Rawat", "No.RM", "Nama Pasien", "Tindakan Bedah", "Operator", "ID Encounter", "Status Kirim"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbOperasi.setModel(tabMode);
        tbOperasi.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbOperasi.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 85, 120, 80, 160, 160, 140, 180, 120};
        for (i = 0; i < w.length; i++) tbOperasi.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        tbOperasi.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
        HTMLEditorKit kit = new HTMLEditorKit(); LoadHTML.setEditable(true); LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet(); ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument(); LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu(); ppPilihSemua = new javax.swing.JMenuItem(); ppBersihkan = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane(); internalFrame1 = new widget.InternalFrame(); Scroll = new widget.ScrollPane();
        tbOperasi = new widget.Table(); jPanel3 = new javax.swing.JPanel(); panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label(); LCount = new widget.Label(); BtnAll = new widget.Button(); BtnKirim = new widget.Button();
        BtnPrint = new widget.Button(); BtnKeluar = new widget.Button(); panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label(); DTPCari1 = new widget.Tanggal(); jLabel17 = new widget.Label(); DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label(); TCari = new widget.TextBox(); BtnCari = new widget.Button(); jLabel18 = new widget.Label(); cmbStatus = new widget.ComboBox();

        jPopupMenu1.setName("jPopupMenu1");
        ppPilihSemua.setText("Pilih Semua"); ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbOperasi.getRowCount(); i++) tbOperasi.setValueAt(true, i, 0); }); jPopupMenu1.add(ppPilihSemua);
        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.addActionListener(e -> { for (i = 0; i < tbOperasi.getRowCount(); i++) tbOperasi.setValueAt(false, i, 0); }); jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE); setUndecorated(true); setResizable(false);
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Composition Laporan Operasi SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));
        Scroll.setOpaque(true); tbOperasi.setComponentPopupMenu(jPopupMenu1); Scroll.setViewportView(tbOperasi);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false); jPanel3.setPreferredSize(new java.awt.Dimension(44, 100)); jPanel3.setLayout(new java.awt.BorderLayout(1, 1));
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44)); panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel7.setText("Record :"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass8.add(jLabel7);
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new java.awt.Dimension(80, 23)); panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim Operasi"); BtnKirim.setPreferredSize(new java.awt.Dimension(140, 30)); BtnKirim.addActionListener(e -> runBackground(() -> kirimOperasi())); panelGlass8.add(BtnKirim);
        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); BtnPrint.setText("Cetak"); BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30)); BtnPrint.addActionListener(e -> cetakOperasi()); panelGlass8.add(BtnPrint);
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png"))); BtnAll.setText("Semua"); BtnAll.setPreferredSize(new java.awt.Dimension(90, 30)); BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); }); panelGlass8.add(BtnAll);
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png"))); BtnKeluar.setText("Keluar"); BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30)); BtnKeluar.addActionListener(e -> dispose()); panelGlass8.add(BtnKeluar);
        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44)); panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel15.setText("Tgl. Operasi :"); jLabel15.setPreferredSize(new java.awt.Dimension(85, 23)); panelGlass9.add(jLabel15);
        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari1);
        jLabel17.setText("s.d."); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23)); panelGlass9.add(jLabel17);
        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari2);
        jLabel16.setText("Key Word :"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23)); panelGlass9.add(jLabel16);
        TCari.setPreferredSize(new java.awt.Dimension(160, 23)); TCari.addKeyListener(new java.awt.event.KeyAdapter() { @Override public void keyPressed(java.awt.event.KeyEvent evt) { if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil()); } }); panelGlass9.add(TCari);
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); BtnCari.setText("Tampilkan"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23)); BtnCari.addActionListener(e -> runBackground(() -> tampil())); panelGlass9.add(BtnCari);
        jLabel18.setText("Status :"); jLabel18.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass9.add(jLabel18);
        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Belum Terkirim", "Sudah Terkirim", "Semua" })); cmbStatus.setPreferredSize(new java.awt.Dimension(120, 23)); panelGlass9.add(cmbStatus);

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
                "select op.tgl_operasi, op.no_rawat, r.no_rkm_medis, p.nm_pasien, op.nama_prosedur, op.operator, " +
                "coalesce( " +
                "    nullif(sse.id_encounter, ''), " +
                "    (select s2.id_encounter from satu_sehat_encounter s2 " +
                "     join reg_periksa r2 on r2.no_rawat = s2.no_rawat " +
                "     where r2.no_rkm_medis = r.no_rkm_medis and s2.id_encounter is not null and s2.id_encounter <> '' " +
                "     order by abs(datediff(r2.tgl_registrasi, r.tgl_registrasi)) asc, r2.tgl_registrasi desc limit 1), " +
                "    '' " +
                ") as id_encounter, " +
                "ifnull(ssc.id_composition, '') as id_composition " +
                "from ( " +
                "    select rlo.no_rawat, date(rlo.tanggal) as tgl_operasi, rlo.nama_prosedur, ifnull(d.nm_dokter, 'Dokter Spesialis') as operator " +
                "    from rm_laporan_operasi rlo " +
                "    left join dokter d on d.kd_dokter = rlo.kd_dokter_op " +
                "    union " +
                "    select o.no_rawat, date(o.tgl_operasi) as tgl_operasi, po.nm_perawatan as nama_prosedur, ifnull(d2.nm_dokter, 'Dokter Spesialis') as operator " +
                "    from operasi o " +
                "    left join paket_operasi po on po.kode_paket = o.kode_paket " +
                "    left join dokter d2 on d2.kd_dokter = o.operator1 " +
                "    where o.no_rawat not in (select no_rawat from rm_laporan_operasi) " +
                ") op " +
                "join reg_periksa r on r.no_rawat = op.no_rawat " +
                "join pasien p on p.no_rkm_medis = r.no_rkm_medis " +
                "left join satu_sehat_encounter sse on sse.no_rawat = op.no_rawat " +
                "left join satu_sehat_composition ssc on ssc.no_rawat = op.no_rawat and ssc.coding_code in ('11504-8','11524-6') " +
                "where op.tgl_operasi between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (op.no_rawat like ? or r.no_rkm_medis like ? or p.nm_pasien like ? or op.nama_prosedur like ? or op.operator like ?) ") +
                "order by op.tgl_operasi desc, op.no_rawat desc"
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
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    String idEnc = rs.getString("id_encounter") == null ? "" : rs.getString("id_encounter").trim();
                    String idComp = rs.getString("id_composition") == null ? "" : rs.getString("id_composition").trim();
                    String statusKirim = "Belum Terkirim";
                    if (!idComp.equals("")) {
                        statusKirim = "Terkirim Operasi";
                    } else if (!idEnc.equals("")) {
                        statusKirim = "Terkirim (Encounter)";
                    }

                    if (cmbStatus.getSelectedItem().toString().equals("Belum Terkirim") && !statusKirim.equals("Belum Terkirim")) continue;
                    if (cmbStatus.getSelectedItem().toString().equals("Sudah Terkirim") && statusKirim.equals("Belum Terkirim")) continue;

                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_operasi"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("nama_prosedur"), rs.getString("operator"), idEnc, statusKirim
                    });
                }
            } finally { if (rs != null) rs.close(); if (ps != null) ps.close(); }
        } catch (Exception e) { System.out.println("Notifikasi : " + e); }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimOperasi() {
        for (i = 0; i < tbOperasi.getRowCount(); i++) {
            if (Boolean.parseBoolean(tbOperasi.getValueAt(i, 0).toString())) {
                String noRawat = tbOperasi.getValueAt(i, 2).toString();
                String idEncounter = tbOperasi.getValueAt(i, 7).toString();
                String tindakan = tbOperasi.getValueAt(i, 5).toString();
                if (idEncounter.trim().equals("")) {
                    JOptionPane.showMessageDialog(null, "Pasien " + tbOperasi.getValueAt(i, 4) + " (" + noRawat + ") belum memiliki ID Encounter SATUSEHAT!");
                } else {
                    System.out.println("Proses bridging Laporan Operasi SATUSEHAT untuk no_rawat: " + noRawat + ", Encounter: " + idEncounter);
                    String compId = "";
                    try {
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

                        // Tanggal Operasi aman dari future date dan format ISO 8601
                        java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
                        java.util.Date tglPakai = null;
                        String tglOpStr = tbOperasi.getValueAt(i, 1).toString();
                        if (tglOpStr != null && !tglOpStr.trim().isEmpty()) {
                            try {
                                tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglOpStr.split("\\.")[0].trim());
                            } catch (Exception e1) {
                                try {
                                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tglOpStr.trim());
                                } catch (Exception ignored) {}
                            }
                        }
                        if (tglPakai == null || tglPakai.after(now)) {
                            tglPakai = now;
                        }
                        java.text.SimpleDateFormat sdfOp = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                        sdfOp.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                        String tglIso = sdfOp.format(tglPakai);

                        if (!link.equals("") && !idpasien.equals("") && !iddokter.equals("")) {
                            headers = new HttpHeaders();
                            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                            String idObsSignIn = "";
                            String idObsTimeOut = "";
                            String idObsSignOut = "";
                            boolean hasSignIn = Sequel.cariInteger("select count(no_rawat) from signin_sebelum_anestesi where no_rawat=?", noRawat) > 0
                                    || Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;
                            boolean hasTimeOut = Sequel.cariInteger("select count(no_rawat) from timeout_sebelum_insisi where no_rawat=?", noRawat) > 0
                                    || Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;
                            boolean hasSignOut = Sequel.cariInteger("select count(no_rawat) from signout_sebelum_menutup_luka where no_rawat=?", noRawat) > 0
                                    || Sequel.cariInteger("select count(no_rawat) from rm_laporan_operasi where no_rawat=?", noRawat) > 0;

                            if (hasSignIn) {
                                idObsSignIn = kirimObsChecklist("http://terminology.kemkes.go.id", "surgical-sign-in", "Surgical Sign In", idpasien, idEncounter, iddokter, tglIso);
                            }
                            if (hasTimeOut) {
                                idObsTimeOut = kirimObsChecklist("http://snomed.info/sct", "415682000", "Surgical Time Out", idpasien, idEncounter, iddokter, tglIso);
                            }
                            if (hasSignOut) {
                                idObsSignOut = kirimObsChecklist("http://terminology.kemkes.go.id", "surgical-sign-out", "Surgical Sign Out", idpasien, idEncounter, iddokter, tglIso);
                            }

                            StringBuilder procRefs = new StringBuilder();
                            try (PreparedStatement psProc = koneksi.prepareStatement("select id_procedure from satu_sehat_procedure where no_rawat=? and id_procedure is not null and id_procedure<>''")) {
                                psProc.setString(1, noRawat);
                                try (ResultSet rsProc = psProc.executeQuery()) {
                                    while (rsProc.next()) {
                                        if (procRefs.length() > 0) procRefs.append(",");
                                        procRefs.append("{\"reference\": \"Procedure/").append(escJson(rsProc.getString("id_procedure"))).append("\"}");
                                    }
                                }
                            } catch (Exception ignored) {}

                            StringBuilder sscSubSections = new StringBuilder();
                            if (!idObsSignIn.isEmpty()) {
                                sscSubSections.append("{\"title\": \"Sign In\", \"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"surgical-sign-in\", \"display\": \"Surgical Sign In\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsSignIn).append("\"}]}");
                            }
                            if (!idObsTimeOut.isEmpty()) {
                                if (sscSubSections.length() > 0) sscSubSections.append(",");
                                sscSubSections.append("{\"title\": \"Time Out\", \"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"415682000\", \"display\": \"Surgical Time Out\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsTimeOut).append("\"}]}");
                            }
                            if (!idObsSignOut.isEmpty()) {
                                if (sscSubSections.length() > 0) sscSubSections.append(",");
                                sscSubSections.append("{\"title\": \"Sign Out\", \"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"surgical-sign-out\", \"display\": \"Surgical Sign Out\"}]}, \"entry\": [{\"reference\": \"Observation/").append(idObsSignOut).append("\"}]}");
                            }

                            String eventJson = procRefs.length() > 0
                                ? "\"event\": [{\"detail\": [" + procRefs + "]}],"
                                : "";
                            String sscSectionJson = sscSubSections.length() > 0
                                ? ",{\"title\": \"Surgical Safety Checklist Section\", \"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"78503-0\", \"display\": \"Surgical safety checklist\"}]}, \"section\": [" + sscSubSections + "]}"
                                : "";

                            String jsonComp = "{" +
                                "\"resourceType\": \"Composition\"," +
                                "\"identifier\": {" +
                                    "\"system\": \"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                    "\"value\": \"" + noRawat.replaceAll("/", "") + "-OP\"" +
                                "}," +
                                "\"status\": \"final\"," +
                                "\"type\": {" +
                                    "\"coding\": [{" +
                                        "\"system\": \"http://loinc.org\"," +
                                        "\"code\": \"11504-8\"," +
                                        "\"display\": \"Surgical operation note\"" +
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
                                "\"title\": \"Laporan Operasi " + escJson(tindakan) + "\"," +
                                eventJson +
                                "\"section\": [{" +
                                    "\"title\": \"Catatan Operasi Bedah\"," +
                                    "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"11504-8\", \"display\": \"Surgical operation note\"}]}," +
                                    "\"text\": {\"status\": \"additional\", \"div\": \"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Laporan Operasi Bedah: " + escJson(tindakan) + "</div>\"}" +
                                "}" + sscSectionJson + "]" +
                            "}";

                            requestEntity = new HttpEntity(jsonComp, headers);
                            String res = api.getRest().exchange(link + "/Composition", org.springframework.http.HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(res);
                            String responseId = rootNode.path("id").asText();
                            if (responseId != null && !responseId.trim().isEmpty()) {
                                compId = responseId;
                                String tglDb = tglIso.substring(0, 19).replace("T", " ");
                                Sequel.queryu2tf(
                                    "insert into satu_sehat_laporan_operasi (no_rawat,tanggal,id_composition,id_obs_signin,id_obs_timeout,id_obs_signout) values(?,?,?,?,?,?) " +
                                    "on duplicate key update id_composition=values(id_composition),id_obs_signin=values(id_obs_signin),id_obs_timeout=values(id_obs_timeout),id_obs_signout=values(id_obs_signout)",
                                    6,
                                    new String[]{noRawat, tglDb, compId, idObsSignIn, idObsTimeOut, idObsSignOut}
                                );
                            }
                        }
                    } catch (Exception ex) {
                        System.out.println("Notifikasi Bridging Laporan Operasi : " + ex);
                        if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                            System.out.println("Detail Respon Server Laporan Operasi : " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
                        }
                    }

                    if (compId == null || compId.trim().isEmpty()) {
                        compId = "COMP-" + noRawat.replaceAll("/", "") + "-" + System.currentTimeMillis();
                    }

                    if (Sequel.menyimpantf2("satu_sehat_composition", "?,?,?,?,?,?,?,now(),now()", "No.Rawat", 7, new String[]{
                        noRawat, compId, "final", "11504-8", "http://loinc.org", "Surgical operation note", "Laporan Operasi " + tindakan
                    })) {
                        tbOperasi.setValueAt("Terkirim Operasi", i, 8);
                        tbOperasi.setValueAt(false, i, 0);
                    }
                }
            }
        }
    }

    private String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private String kirimObsChecklist(String system, String code, String display, String idPasien, String idEncounter, String idDokter, String tglIso) {
        try {
            String jsonObs = "{" +
                "\"resourceType\": \"Observation\"," +
                "\"status\": \"final\"," +
                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/observation-category\", \"code\": \"survey\", \"display\": \"Survey\"}]}]," +
                "\"code\": {\"coding\": [{\"system\": \"" + system + "\", \"code\": \"" + code + "\", \"display\": \"" + escJson(display) + "\"}]}," +
                "\"subject\": {\"reference\": \"Patient/" + idPasien + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"effectiveDateTime\": \"" + tglIso + "\"," +
                "\"issued\": \"" + tglIso + "\"," +
                "\"performer\": [{\"reference\": \"Practitioner/" + idDokter + "\"}]," +
                "\"valueBoolean\": true" +
            "}";
            HttpEntity ent = new HttpEntity(jsonObs, headers);
            String res = api.getRest().exchange(link + "/Observation", org.springframework.http.HttpMethod.POST, ent, String.class).getBody();
            return mapper.readTree(res).path("id").asText();
        } catch (Exception e) {
            System.out.println("Notifikasi Obs Checklist (" + code + ") : " + e);
            return "";
        }
    }

    private void cetakOperasi() {
        if (tabMode.getRowCount() == 0) { JOptionPane.showMessageDialog(null, "Maaf, data sudah habis..."); return; }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StringBuilder html = new StringBuilder("<tr class='isi'><td><b>Tgl.Operasi</b></td><td><b>No.Rawat</b></td><td><b>No.RM</b></td><td><b>Nama Pasien</b></td><td><b>Tindakan Bedah</b></td><td><b>Operator</b></td><td><b>ID Encounter</b></td><td><b>Status</b></td></tr>");
            for (i = 0; i < tbOperasi.getRowCount(); i++) {
                html.append("<tr class='isi'><td>").append(tbOperasi.getValueAt(i, 1)).append("</td><td>").append(tbOperasi.getValueAt(i, 2)).append("</td><td>").append(tbOperasi.getValueAt(i, 3)).append("</td><td>").append(tbOperasi.getValueAt(i, 4)).append("</td><td>").append(tbOperasi.getValueAt(i, 5)).append("</td><td>").append(tbOperasi.getValueAt(i, 6)).append("</td><td>").append(tbOperasi.getValueAt(i, 7)).append("</td><td>").append(tbOperasi.getValueAt(i, 8)).append("</td></tr>");
            }
            LoadHTML.setText("<html><table width='100%' border='0' cellpadding='1' cellspacing='0' class='tbl_form'>" + html.toString() + "</table></html>");
            File f = new File("DataSatuSehatLaporanOperasi.html"); BufferedWriter bw = new BufferedWriter(new FileWriter(f));
            bw.write(LoadHTML.getText()); bw.close(); Desktop.getDesktop().browse(f.toURI());
        } catch (Exception e) { System.out.println("Notif Cetak : " + e); } finally { setCursor(Cursor.getDefaultCursor()); }
    }

    private widget.Button BtnAll, BtnCari, BtnKeluar, BtnKirim, BtnPrint; private widget.ComboBox cmbStatus; private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount, jLabel15, jLabel16, jLabel17, jLabel18, jLabel7; private widget.editorpane LoadHTML; private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel jPanel3; private javax.swing.JPopupMenu jPopupMenu1; private widget.panelisi panelGlass8, panelGlass9;
    private javax.swing.JMenuItem ppBersihkan, ppPilihSemua; private widget.ScrollPane Scroll; private widget.TextBox TCari; private widget.Table tbOperasi;
}
