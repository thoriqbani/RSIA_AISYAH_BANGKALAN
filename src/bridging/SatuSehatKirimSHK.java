package bridging;

import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/**
 * Pengiriman Data Skrining Hipotiroid Kongenital (SHK) ke SATUSEHAT FHIR R4.
 * Mengirim ServiceRequest, Specimen (DBS), Observation (TSH, FT4, Kesimpulan),
 * dan DiagnosticReport secara terintegrasi.
 */
public final class SatuSehatKirimSHK extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private ObjectMapper mapper = new ObjectMapper();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean ceksukses = false;

    public SatuSehatKirimSHK(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(628, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl. Skrining", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Waktu Pengambilan", "Kadar TSH", "Kadar FT4", "Kesimpulan",
            "ID Encounter", "ID ServiceRequest", "ID Specimen", "ID Obs TSH",
            "ID Obs FT4", "ID Obs Kesimpulan", "ID DiagnosticReport", "Status Kirim"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {25, 130, 110, 80, 160, 120, 120, 75, 75, 160, 180, 180, 180, 180, 180, 180, 180, 120};
        for (i = 0; i < w.length; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            column.setPreferredWidth(w[i]);
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : " + e);
        }

        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet styleSheet = kit.getStyleSheet();
        styleSheet.addRule(".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}");
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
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

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihSemua.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(170, 26));
        ppPilihSemua.addActionListener(evt -> {
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                tabMode.setValueAt(true, r, 0);
            }
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppBersihkan.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppBersihkan.setPreferredSize(new java.awt.Dimension(170, 26));
        ppBersihkan.addActionListener(evt -> {
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                tabMode.setValueAt(false, r, 0);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihBelumDikirim.setText("Pilih Belum Terkirim");
        ppPilihBelumDikirim.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihBelumDikirim.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(170, 26));
        ppPilihBelumDikirim.addActionListener(evt -> {
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                String idDr = tabMode.getValueAt(r, 16) + "";
                tabMode.setValueAt(idDr.trim().isEmpty(), r, 0);
            }
        });
        jPopupMenu1.add(ppPilihBelumDikirim);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent evt) {
                if (koneksiDB.CARICEPAT().equals("aktif")) {
                    TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                        @Override
                        public void insertUpdate(DocumentEvent e) {
                            if (TCari.getText().length() > 2) runBackground(() -> tampil());
                        }
                        @Override
                        public void removeUpdate(DocumentEvent e) {
                            if (TCari.getText().length() > 2) runBackground(() -> tampil());
                        }
                        @Override
                        public void changedUpdate(DocumentEvent e) {
                            if (TCari.getText().length() > 2) runBackground(() -> tampil());
                        }
                    });
                }
                runBackground(() -> tampil());
            }
        });

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Pengiriman Data Skrining Hipotiroid Kongenital (SHK) Satu Sehat ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setOpaque(true);

        tbObat.setComponentPopupMenu(jPopupMenu1);
        Scroll.setViewportView(tbObat);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :");
        jLabel7.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass8.add(LCount);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnAll.addActionListener(evt -> {
            TCari.setText("");
            runBackground(() -> tampil());
        });
        panelGlass8.add(BtnAll);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(evt -> runBackground(() -> kirimData()));
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnPrint.addActionListener(evt -> cetak());
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('E');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+E");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKeluar.addActionListener(evt -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Skrining :");
        jLabel15.setPreferredSize(new java.awt.Dimension(78, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setPreferredSize(new java.awt.Dimension(25, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :");
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setPreferredSize(new java.awt.Dimension(180, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    runBackground(() -> tampil());
                }
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6');
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(evt -> runBackground(() -> tampil()));
        panelGlass9.add(BtnCari);

        jLabel18.setText("Status :");
        jLabel18.setPreferredSize(new java.awt.Dimension(48, 23));
        panelGlass9.add(jLabel18);

        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"Semua", "Belum Terkirim", "Sudah Terkirim"}));
        cmbStatus.setPreferredSize(new java.awt.Dimension(130, 23));
        panelGlass9.add(cmbStatus);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    public void setNoRawat(String noRawat) {
        TCari.setText(noRawat);
        runBackground(() -> tampil());
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_observationttv() || akses.getadmin());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_observationttv() || akses.getadmin());
    }

    private void tampil() {
        Valid.tabelKosong(tabMode);
        SatuSehatSHKHelper.ensureTable(koneksi);
        try {
            String statusFilter = cmbStatus.getSelectedItem() == null ? "Semua" : cmbStatus.getSelectedItem().toString();
            String sqlStatus = "";
            if ("Belum Terkirim".equals(statusFilter)) {
                sqlStatus = " AND (ss.id_diagnosticreport IS NULL OR ss.id_diagnosticreport='') ";
            } else if ("Sudah Terkirim".equals(statusFilter)) {
                sqlStatus = " AND IFNULL(ss.id_diagnosticreport,'')!='' ";
            }

            String cari = TCari.getText().trim();
            String sqlCari = cari.isEmpty() ? "" :
                " AND (sh.no_rawat LIKE ? OR reg.no_rkm_medis LIKE ? OR ps.nm_pasien LIKE ? OR ps.no_ktp LIKE ?) ";

            String sql =
                "SELECT sh.tanggal, sh.no_rawat, reg.no_rkm_medis, ps.nm_pasien, ps.no_ktp, " +
                "sh.waktu_pengambilan, sh.kadar_tsh, sh.kadar_ft4, sh.kesimpulan, " +
                "COALESCE(NULLIF(enc.id_encounter,''), NULLIF(enc_rm.id_encounter,''), '') AS id_encounter, " +
                "IFNULL(ss.id_servicerequest,'') AS id_servicerequest, " +
                "IFNULL(ss.id_specimen,'') AS id_specimen, " +
                "IFNULL(ss.id_observation_tsh,'') AS id_observation_tsh, " +
                "IFNULL(ss.id_observation_ft4,'') AS id_observation_ft4, " +
                "IFNULL(ss.id_observation_kesimpulan,'') AS id_observation_kesimpulan, " +
                "IFNULL(ss.id_diagnosticreport,'') AS id_diagnosticreport, " +
                "IFNULL(ss.status_kirim,'Belum Terkirim') AS status_kirim " +
                "FROM skrining_hipotiroid_kongenital sh " +
                "INNER JOIN reg_periksa reg ON sh.no_rawat=reg.no_rawat " +
                "INNER JOIN pasien ps ON reg.no_rkm_medis=ps.no_rkm_medis " +
                "LEFT JOIN satu_sehat_encounter enc ON sh.no_rawat=enc.no_rawat " +
                "LEFT JOIN satu_sehat_encounter enc_rm ON reg.no_rkm_medis=enc_rm.no_rawat " +
                "LEFT JOIN satu_sehat_shk ss ON sh.no_rawat=ss.no_rawat AND sh.tanggal=ss.tanggal " +
                "WHERE sh.tanggal BETWEEN ? AND ? " +
                sqlStatus + sqlCari +
                "ORDER BY sh.tanggal DESC";

            ps = koneksi.prepareStatement(sql);
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00");
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59");
                if (!cari.isEmpty()) {
                    ps.setString(3, "%" + cari + "%");
                    ps.setString(4, "%" + cari + "%");
                    ps.setString(5, "%" + cari + "%");
                    ps.setString(6, "%" + cari + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("tanggal"),
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),
                        rs.getString("waktu_pengambilan"),
                        rs.getString("kadar_tsh"),
                        rs.getString("kadar_ft4"),
                        rs.getString("kesimpulan"),
                        rs.getString("id_encounter"),
                        rs.getString("id_servicerequest"),
                        rs.getString("id_specimen"),
                        rs.getString("id_observation_tsh"),
                        rs.getString("id_observation_ft4"),
                        rs.getString("id_observation_kesimpulan"),
                        rs.getString("id_diagnosticreport"),
                        rs.getString("status_kirim")
                    });
                }
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi SatuSehatKirimSHK.tampil: " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimData() {
        int totalPilih = 0;
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            if (Boolean.parseBoolean(tabMode.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }
        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data SHK yang akan dikirim terlebih dahulu!");
            return;
        }

        int sukses = 0;
        int gagal = 0;
        int totalRes = 0;
        StringBuilder catatanGagal = new StringBuilder();

        for (int r = 0; r < tabMode.getRowCount(); r++) {
            if (Boolean.parseBoolean(tabMode.getValueAt(r, 0).toString())) {
                String tglShk = tabMode.getValueAt(r, 1).toString();
                String noRawat = tabMode.getValueAt(r, 2).toString();

                SatuSehatSHKHelper.HasilKirimSHK hasil = SatuSehatSHKHelper.kirimSHK(
                    koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, tglShk
                );
                if (hasil.berhasil) {
                    sukses++;
                    totalRes += hasil.totalResourceTerkirim;
                } else {
                    gagal++;
                    if (catatanGagal.length() < 400) {
                        catatanGagal.append("• ").append(noRawat).append(": ").append(hasil.pesan).append("\n");
                    }
                }
            }
        }

        final int fSukses = sukses;
        final int fGagal = gagal;
        final int fRes = totalRes;
        final String fErr = catatanGagal.toString();

        SwingUtilities.invokeLater(() -> {
            tampil();
            JOptionPane.showMessageDialog(internalFrame1,
                "Pengiriman SHK SATUSEHAT Selesai:\n" +
                "• Berhasil diproses : " + fSukses + " pasien\n" +
                "• Total Resource terkirim : " + fRes + " (ServiceRequest/Specimen/Observation/DiagnosticReport)\n" +
                "• Gagal : " + fGagal + "\n" +
                (fErr.isEmpty() ? "" : "\nDetail Gagal:\n" + fErr),
                "Status Kirim SHK SATUSEHAT",
                fGagal > 0 && fSukses == 0 ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void cetak() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StringBuilder htmlContent = new StringBuilder();
            htmlContent.append(
                "<tr class='isi'>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl. Skrining</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Waktu Ambil</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TSH</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>FT4</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kesimpulan</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID DiagnosticReport</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>" +
                "</tr>"
            );
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 1) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 2) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 3) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 4) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 6) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 7) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 8) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 9) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 16) + "</td>" +
                        "<td valign='top'>" + tabMode.getValueAt(r, 17) + "</td>" +
                    "</tr>"
                );
            }
            LoadHTML.setText("<html><table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>" + htmlContent + "</table></html>");

            File g = new File("file2.css");
            try (BufferedWriter bg = new BufferedWriter(new FileWriter(g))) {
                bg.write(".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}");
            }
            File f = new File("DataSatuSehatSHK.html");
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(f))) {
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                    "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                    "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                        "<tr class='isi2'><td valign='top' align='center'>" +
                            "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                            akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                            akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                            "<font size='2' face='Tahoma'>DATA PENGIRIMAN SHK SATUSEHAT<br><br></font>" +
                        "</td></tr>" +
                    "</table>"));
            }
            Desktop.getDesktop().browse(f.toURI());
        } catch (Exception e) {
            System.out.println("Notifikasi Cetak SHK : " + e);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void runBackground(Runnable task) {
        if (ceksukses) return;
        if (executor.isShutdown() || executor.isTerminated()) return;
        try {
            executor.submit(() -> {
                try {
                    ceksukses = true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                    task.run();
                } catch (Exception ex) {
                    System.out.println("Notif background SatuSehatKirimSHK: " + ex);
                } finally {
                    ceksukses = false;
                    SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
                }
            });
        } catch (RejectedExecutionException ignored) {}
    }

    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.ComboBox cmbStatus;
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
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbObat;
}
