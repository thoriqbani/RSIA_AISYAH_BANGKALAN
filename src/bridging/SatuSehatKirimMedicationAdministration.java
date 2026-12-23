/*
  By Mas Elkhanza
  Pengiriman MedicationAdministration ke SATUSEHAT FHIR R4.
  Sumber data: pemberian_obat (slot cek_jam1..8 = 'ya') + pelaksana_pemberian_obat (nip_petugas_jam1..8).
 */

package bridging;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Dialog pengiriman FHIR MedicationAdministration ke SATUSEHAT
 * dari catatan jadwal pemberian obat pasien (pemberian_obat + pelaksana_pemberian_obat).
 */
public final class SatuSehatKirimMedicationAdministration extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final ObjectMapper mapper = new ObjectMapper();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String link = "";

    private widget.Button BtnAll;
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Button BtnUpdate;
    private widget.ComboBox CmbStatus;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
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

    public SatuSehatKirimMedicationAdministration(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(950, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Pemberian", "Jam", "Slot", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien",
            "ID Encounter", "Kode Barang", "Nama Obat", "KFA Code", "KFA System", "ID Medication",
            "Dosis", "Cara Pemberian", "Keterangan", "Petugas Pelaksana", "No.KTP Praktisi",
            "Status Rawat", "Unit/Ruangan", "Route Code", "Route System", "Route Display",
            "Denom Code", "Denom System", "Waktu Simpan", "ID Medication Administration"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            final Class<?>[] types = new Class<?>[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {
            20, 90, 65, 40, 110, 70, 150, 115,
            210, 85, 180, 85, 175, 210,
            100, 120, 150, 150, 115,
            75, 130, 80, 180, 130,
            80, 160, 135, 220
        };
        for (int col = 0; col < widths.length; col++) {
            TableColumn column = tbObat.getColumnModel().getColumn(col);
            column.setPreferredWidth(widths[col]);
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        if (koneksiDB.CARICEPAT().equals("aktif")) {
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }
            });
        }

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif URL FHIR SatuSehat : " + e);
        }

        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet styleSheet = kit.getStyleSheet();
        styleSheet.addRule(
            ".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"
        );
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);

        ensureTrackingTable();
    }

    private void ensureTrackingTable() {
        String ddl =
            "CREATE TABLE IF NOT EXISTS `satu_sehat_medicationadministration` (" +
            "  `no_rawat` varchar(17) NOT NULL," +
            "  `waktu_simpan` varchar(30) NOT NULL," +
            "  `tgl_pemberian` date NOT NULL," +
            "  `slot_ke` tinyint(2) NOT NULL," +
            "  `kode_brng` varchar(15) NOT NULL," +
            "  `jam_pemberian` time NOT NULL," +
            "  `id_medicationadministration` varchar(50) NOT NULL," +
            "  `tgl_kirim` datetime DEFAULT NULL," +
            "  PRIMARY KEY (`no_rawat`, `waktu_simpan`, `slot_ke`)," +
            "  KEY `idx_tgl_pemberian` (`tgl_pemberian`)," +
            "  KEY `idx_kode_brng` (`kode_brng`)," +
            "  KEY `idx_id_medadmin` (`id_medicationadministration`)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=latin1 COLLATE=latin1_swedish_ci";
        try (Statement st = koneksi.createStatement()) {
            st.execute(ddl);
        } catch (Exception e) {
            System.out.println("Info create table satu_sehat_medicationadministration: " + e.getMessage());
        }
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
        BtnBelumKirim = new widget.Button();
        BtnKirim = new widget.Button();
        BtnUpdate = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel18 = new widget.Label();
        CmbStatus = new widget.ComboBox();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1");

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(170, 26));
        ppPilihSemua.addActionListener(e -> pilihSemua(true));
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setPreferredSize(new java.awt.Dimension(170, 26));
        ppBersihkan.addActionListener(e -> pilihSemua(false));
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihBelumDikirim.setText("Pilih Belum Dikirim");
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(170, 26));
        ppPilihBelumDikirim.addActionListener(e -> pilihBelumDikirim());
        jPopupMenu1.add(ppPilihBelumDikirim);

        LoadHTML.setName("LoadHTML");

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Pengiriman Data Medication Administration Satu Sehat (Jadwal Pemberian Obat) ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbObat.setComponentPopupMenu(jPopupMenu1);
        tbObat.setToolTipText("Klik kanan untuk memilih semua / belum dikirim");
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

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass8.add(LCount);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            CmbStatus.setSelectedIndex(0);
            tampil();
        });
        panelGlass8.add(BtnAll);

        BtnBelumKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/130.png")));
        BtnBelumKirim.setMnemonic('B');
        BtnBelumKirim.setText("Belum Kirim");
        BtnBelumKirim.setToolTipText("Alt+B");
        BtnBelumKirim.setName("BtnBelumKirim");
        BtnBelumKirim.setPreferredSize(new java.awt.Dimension(115, 30));
        BtnBelumKirim.addActionListener(e -> pilihBelumDikirim());
        panelGlass8.add(BtnBelumKirim);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimAtauUpdate(false)));
        panelGlass8.add(BtnKirim);

        BtnUpdate.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/edit_f2.png")));
        BtnUpdate.setMnemonic('U');
        BtnUpdate.setText("Update");
        BtnUpdate.setToolTipText("Alt+U");
        BtnUpdate.setName("BtnUpdate");
        BtnUpdate.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnUpdate.addActionListener(e -> runBackground(() -> kirimAtauUpdate(true)));
        panelGlass8.add(BtnUpdate);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnPrint.addActionListener(e -> cetakLaporan());
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('E');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+E");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Beri :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"02-12-2026"}));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setOpaque(false);
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17");
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"02-12-2026"}));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel18.setText("Status :");
        jLabel18.setName("jLabel18");
        jLabel18.setPreferredSize(new java.awt.Dimension(48, 23));
        panelGlass9.add(jLabel18);

        CmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"Semua", "Belum Terkirim", "Sudah Terkirim"}));
        CmbStatus.setName("CmbStatus");
        CmbStatus.setPreferredSize(new java.awt.Dimension(115, 23));
        CmbStatus.addActionListener(e -> tampil());
        panelGlass9.add(CmbStatus);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(180, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER || evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
                    tampil();
                } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_UP) {
                    BtnKeluar.requestFocus();
                } else if (evt.getKeyCode() == KeyEvent.VK_UP) {
                    tbObat.requestFocus();
                }
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6');
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(e -> tampil());
        panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try {
                task.run();
            } finally {
                SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
            }
        });
    }

    private void pilihSemua(boolean selected) {
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            tabMode.setValueAt(selected, r, 0);
        }
    }

    private void pilihBelumDikirim() {
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            String id = safe(tabMode.getValueAt(r, 27));
            tabMode.setValueAt(id.isEmpty(), r, 0);
        }
    }

    public void setNoRawat(String noRawat) {
        if (noRawat != null && !noRawat.trim().isEmpty()) {
            TCari.setText(noRawat.trim());
        }
        tampil();
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String cari = TCari.getText() == null ? "" : TCari.getText().trim();
        String filterStatus = CmbStatus.getSelectedItem() == null ? "Semua" : CmbStatus.getSelectedItem().toString();

        // Preload ID MedicationAdministration yang sudah tersimpan pada rentang tanggal
        Map<String, String> sentMap = new HashMap<>();
        try (PreparedStatement psSent = koneksi.prepareStatement(
                "select no_rawat, waktu_simpan, slot_ke, id_medicationadministration " +
                "from satu_sehat_medicationadministration where tgl_pemberian between ? and ?")) {
            psSent.setString(1, tgl1);
            psSent.setString(2, tgl2);
            try (ResultSet rsSent = psSent.executeQuery()) {
                while (rsSent.next()) {
                    String key = safe(rsSent.getString("no_rawat")) + "|" +
                                 safe(rsSent.getString("waktu_simpan")) + "|" +
                                 rsSent.getInt("slot_ke");
                    sentMap.put(key, safe(rsSent.getString("id_medicationadministration")));
                }
            }
        } catch (Exception e) {
            System.out.println("Info load satu_sehat_medicationadministration: " + e.getMessage());
        }

        // Preload data pelaksana_pemberian_obat pada rentang tanggal
        Map<String, String[]> pelaksanaMap = new HashMap<>();
        try (PreparedStatement psPel = koneksi.prepareStatement(
                "select no_rawat, tgl_pemberian, nip_petugas_jam1, nip_petugas_jam2, nip_petugas_jam3, nip_petugas_jam4, " +
                "nip_petugas_jam5, nip_petugas_jam6, nip_petugas_jam7, nip_petugas_jam8 " +
                "from pelaksana_pemberian_obat where tgl_pemberian between ? and ? order by waktu_simpan desc")) {
            psPel.setString(1, tgl1);
            psPel.setString(2, tgl2);
            try (ResultSet rsPel = psPel.executeQuery()) {
                while (rsPel.next()) {
                    String key = safe(rsPel.getString("no_rawat")) + "|" + safe(rsPel.getString("tgl_pemberian"));
                    if (!pelaksanaMap.containsKey(key)) {
                        pelaksanaMap.put(key, new String[]{
                            safe(rsPel.getString("nip_petugas_jam1")),
                            safe(rsPel.getString("nip_petugas_jam2")),
                            safe(rsPel.getString("nip_petugas_jam3")),
                            safe(rsPel.getString("nip_petugas_jam4")),
                            safe(rsPel.getString("nip_petugas_jam5")),
                            safe(rsPel.getString("nip_petugas_jam6")),
                            safe(rsPel.getString("nip_petugas_jam7")),
                            safe(rsPel.getString("nip_petugas_jam8"))
                        });
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Info load pelaksana_pemberian_obat: " + e.getMessage());
        }

        // Cache pegawai (nik -> [nama, no_ktp])
        Map<String, String[]> pegawaiMap = new HashMap<>();

        String sql =
            "select po.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.no_ktp, " +
            "ifnull(sse.id_encounter,'') as id_encounter, " +
            "po.kode_brng, po.nama_obat, po.dosis, po.cara_pemberian, po.tgl_pemberian, po.nm_unit, po.status, po.waktu_simpan, " +
            "ifnull(po.nip_petugas1,'') as nip_petugas1, " +
            "po.cek_jam1, po.cek_jam2, po.cek_jam3, po.cek_jam4, po.cek_jam5, po.cek_jam6, po.cek_jam7, po.cek_jam8, " +
            "po.jadwal_pemberian, po.jadwal_pemberian2, po.jadwal_pemberian3, po.jadwal_pemberian4, " +
            "po.jadwal_pemberian5, po.jadwal_pemberian6, po.jadwal_pemberian7, po.jadwal_pemberian8, " +
            "ifnull(po.ket1,'') as ket1, ifnull(po.ket2,'') as ket2, ifnull(po.ket3,'') as ket3, ifnull(po.ket4,'') as ket4, " +
            "ifnull(po.ket5,'') as ket5, ifnull(po.ket6,'') as ket6, ifnull(po.ket7,'') as ket7, ifnull(po.ket8,'') as ket8, " +
            "ifnull(ssmo.obat_code,'') as obat_code, ifnull(ssmo.obat_system,'') as obat_system, ifnull(ssmo.obat_display,'') as obat_display, " +
            "ifnull(ssmo.route_code,'') as route_code, ifnull(ssmo.route_system,'') as route_system, ifnull(ssmo.route_display,'') as route_display, " +
            "ifnull(ssmo.denominator_code,'') as denominator_code, ifnull(ssmo.denominator_system,'') as denominator_system, " +
            "ifnull(ssm.id_medication,'') as id_medication " +
            "from pemberian_obat po " +
            "inner join reg_periksa rp on rp.no_rawat=po.no_rawat " +
            "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
            "left join satu_sehat_encounter sse on sse.no_rawat=po.no_rawat " +
            "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=po.kode_brng " +
            "left join satu_sehat_medication ssm on ssm.kode_brng=po.kode_brng " +
            "where po.tgl_pemberian between ? and ? " +
            (cari.isEmpty() ? "" :
                "and (po.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or p.no_ktp like ? " +
                "or po.kode_brng like ? or po.nama_obat like ? or ifnull(ssmo.obat_display,'') like ? or po.nm_unit like ?) ") +
            "order by po.tgl_pemberian desc, po.no_rawat desc, po.waktu_simpan asc";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            ps.setString(idx++, tgl1);
            ps.setString(idx++, tgl2);
            if (!cari.isEmpty()) {
                String kw = "%" + cari + "%";
                for (int k = 0; k < 8; k++) {
                    ps.setString(idx++, kw);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noRawat = safe(rs.getString("no_rawat"));
                    String tglPemberian = safe(rs.getString("tgl_pemberian"));
                    String waktuSimpan = safe(rs.getString("waktu_simpan"));
                    String kodeBrng = safe(rs.getString("kode_brng"));
                    String namaObat = safe(rs.getString("obat_display"));
                    if (namaObat.isEmpty()) {
                        namaObat = safe(rs.getString("nama_obat"));
                    }
                    String nipFallback = safe(rs.getString("nip_petugas1"));
                    String[] nipSlots = pelaksanaMap.get(noRawat + "|" + tglPemberian);

                    for (int slot = 1; slot <= 8; slot++) {
                        String cek = safe(rs.getString("cek_jam" + slot));
                        if (!"ya".equalsIgnoreCase(cek)) {
                            continue;
                        }
                        String jamCol = (slot == 1) ? "jadwal_pemberian" : ("jadwal_pemberian" + slot);
                        String jam = safe(rs.getString(jamCol));
                        if (jam.isEmpty()) {
                            continue;
                        }

                        String sentKey = noRawat + "|" + waktuSimpan + "|" + slot;
                        String idMedAdmin = sentMap.getOrDefault(sentKey, "");

                        if ("Belum Terkirim".equals(filterStatus) && !idMedAdmin.isEmpty()) {
                            continue;
                        }
                        if ("Sudah Terkirim".equals(filterStatus) && idMedAdmin.isEmpty()) {
                            continue;
                        }

                        String nip = (nipSlots != null) ? nipSlots[slot - 1] : "";
                        if (nip.isEmpty() || "-".equals(nip)) {
                            nip = nipFallback;
                        }
                        String[] peg = resolvePegawaiInfo(nip, pegawaiMap);

                        tabMode.addRow(new Object[]{
                            false,
                            tglPemberian,
                            jam,
                            String.valueOf(slot),
                            noRawat,
                            safe(rs.getString("no_rkm_medis")),
                            safe(rs.getString("nm_pasien")),
                            safe(rs.getString("no_ktp")),
                            safe(rs.getString("id_encounter")),
                            kodeBrng,
                            namaObat,
                            safe(rs.getString("obat_code")),
                            safe(rs.getString("obat_system")),
                            safe(rs.getString("id_medication")),
                            safe(rs.getString("dosis")),
                            safe(rs.getString("cara_pemberian")),
                            safe(rs.getString("ket" + slot)),
                            peg[0],
                            peg[1],
                            safe(rs.getString("status")),
                            safe(rs.getString("nm_unit")),
                            safe(rs.getString("route_code")),
                            safe(rs.getString("route_system")),
                            safe(rs.getString("route_display")),
                            safe(rs.getString("denominator_code")),
                            safe(rs.getString("denominator_system")),
                            waktuSimpan,
                            idMedAdmin
                        });
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampil MedicationAdministration: " + e);
        }
        LCount.setText(String.valueOf(tabMode.getRowCount()));
    }

    private String[] resolvePegawaiInfo(String nip, Map<String, String[]> cache) {
        if (nip == null || nip.trim().isEmpty() || "-".equals(nip.trim())) {
            return new String[]{"", ""};
        }
        String key = nip.trim();
        if (cache.containsKey(key)) {
            return cache.get(key);
        }
        String[] res = new String[]{"", ""};
        try (PreparedStatement ps = koneksi.prepareStatement("select nama, no_ktp from pegawai where nik=? limit 1")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    res[0] = safe(rs.getString("nama"));
                    res[1] = safe(rs.getString("no_ktp"));
                }
            }
        } catch (Exception ignored) {}
        cache.put(key, res);
        return res;
    }

    private void kirimAtauUpdate(boolean isUpdate) {
        if (link == null || link.trim().isEmpty()) {
            fungsi.validasi.showMessage( "URL FHIR SATUSEHAT belum dikonfigurasi.");
            return;
        }
        int sukses = 0;
        int gagal = 0;
        for (int row = 0; row < tbObat.getRowCount(); row++) {
            if (!"true".equals(String.valueOf(tbObat.getValueAt(row, 0)))) {
                continue;
            }
            String existingId = safe(tbObat.getValueAt(row, 27));
            if (!isUpdate && !existingId.isEmpty()) {
                continue;
            }
            if (isUpdate && existingId.isEmpty()) {
                continue;
            }

            String tglPemberian = safe(tbObat.getValueAt(row, 1));
            String jamPemberian = safe(tbObat.getValueAt(row, 2));
            String slotStr = safe(tbObat.getValueAt(row, 3));
            String noRawat = safe(tbObat.getValueAt(row, 4));
            String noRm = safe(tbObat.getValueAt(row, 5));
            String nmPasien = safe(tbObat.getValueAt(row, 6));
            String noKtpPasien = safe(tbObat.getValueAt(row, 7));
            String idEncounter = safe(tbObat.getValueAt(row, 8));
            String kodeBrng = safe(tbObat.getValueAt(row, 9));
            String namaObat = safe(tbObat.getValueAt(row, 10));
            String kfaCode = safe(tbObat.getValueAt(row, 11));
            String kfaSystem = safe(tbObat.getValueAt(row, 12));
            String idMedication = safe(tbObat.getValueAt(row, 13));
            String dosis = safe(tbObat.getValueAt(row, 14));
            String caraPemberian = safe(tbObat.getValueAt(row, 15));
            String keterangan = safe(tbObat.getValueAt(row, 16));
            String nmPraktisi = safe(tbObat.getValueAt(row, 17));
            String ktpPraktisi = safe(tbObat.getValueAt(row, 18));
            String statusRawat = safe(tbObat.getValueAt(row, 19));
            String routeCode = safe(tbObat.getValueAt(row, 21));
            String routeSystem = safe(tbObat.getValueAt(row, 22));
            String routeDisplay = safe(tbObat.getValueAt(row, 23));
            String denomCode = safe(tbObat.getValueAt(row, 24));
            String denomSystem = safe(tbObat.getValueAt(row, 25));
            String waktuSimpan = safe(tbObat.getValueAt(row, 26));

            if (idEncounter.isEmpty()) {
                System.out.println("[MedicationAdministration] Skip " + noRawat + " slot " + slotStr + ": ID Encounter kosong.");
                gagal++;
                continue;
            }
            if (idMedication.isEmpty() && (kfaCode.isEmpty() || kfaSystem.isEmpty())) {
                System.out.println("[MedicationAdministration] Skip " + noRawat + " (" + namaObat + "): Obat belum dimapping KFA / ID Medication kosong.");
                gagal++;
                continue;
            }

            try {
                String idPasien = safe(cekViaSatuSehat.resolvePatientIHS(noRawat, noRm, noKtpPasien, nmPasien));
                if (idPasien.isEmpty()) {
                    System.out.println("[MedicationAdministration] Skip " + noRawat + ": IHS Pasien tidak ditemukan.");
                    gagal++;
                    continue;
                }

                String idPraktisi = "";
                if (!ktpPraktisi.isEmpty() && !"-".equals(ktpPraktisi)) {
                    idPraktisi = safe(cekViaSatuSehat.tampilIDParktisi(ktpPraktisi));
                }

                String idRequest = lookupMedicationRequestId(noRawat, kodeBrng);
                String payload = buildMedicationAdministrationPayload(
                    isUpdate ? existingId : "",
                    noRawat, waktuSimpan, slotStr, tglPemberian, jamPemberian,
                    statusRawat, idMedication, kfaCode, kfaSystem, namaObat,
                    idPasien, nmPasien, idEncounter, idPraktisi, nmPraktisi,
                    idRequest, dosis, caraPemberian, keterangan,
                    routeCode, routeSystem, routeDisplay, denomCode, denomSystem
                );

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                HttpEntity<String> req = new HttpEntity<>(payload, headers);

                String endpoint = isUpdate ? (link + "/MedicationAdministration/" + existingId) : (link + "/MedicationAdministration");
                HttpMethod method = isUpdate ? HttpMethod.PUT : HttpMethod.POST;
                System.out.println("URL : " + endpoint);
                System.out.println("Request JSON : " + payload);

                String respBody = api.getRest().exchange(endpoint, method, req, String.class).getBody();
                System.out.println("Result JSON : " + respBody);

                JsonNode root = mapper.readTree(respBody);
                String resId = safe(root.path("id").asText());
                if (!resId.isEmpty()) {
                    simpanHasil(noRawat, waktuSimpan, tglPemberian, Integer.parseInt(slotStr), kodeBrng, jamPemberian, resId);
                    final int targetRow = row;
                    SwingUtilities.invokeLater(() -> {
                        tbObat.setValueAt(resId, targetRow, 27);
                        tbObat.setValueAt(false, targetRow, 0);
                    });
                    sukses++;
                } else {
                    gagal++;
                }
            } catch (HttpStatusCodeException ex) {
                System.out.println("HTTP Error " + ex.getStatusCode().value() + " [MedicationAdministration]: " + ex.getResponseBodyAsString());
                gagal++;
            } catch (Exception e) {
                System.out.println("Notifikasi Bridging MedicationAdministration: " + e);
                gagal++;
            }
        }

        final int totalSukses = sukses;
        final int totalGagal = gagal;
        SwingUtilities.invokeLater(() -> fungsi.validasi.showMessage(
            (isUpdate ? "Update" : "Pengiriman") + " MedicationAdministration selesai.\nBerhasil: " + totalSukses + "\nDilewati/Gagal: " + totalGagal
        ));
    }

    private void simpanHasil(String noRawat, String waktuSimpan, String tglPemberian, int slotKe, String kodeBrng, String jamPemberian, String idMedAdmin) {
        String sql =
            "insert into satu_sehat_medicationadministration " +
            "(no_rawat, waktu_simpan, tgl_pemberian, slot_ke, kode_brng, jam_pemberian, id_medicationadministration, tgl_kirim) " +
            "values (?,?,?,?,?,?,?,now()) " +
            "on duplicate key update kode_brng=values(kode_brng), jam_pemberian=values(jam_pemberian), " +
            "id_medicationadministration=values(id_medicationadministration), tgl_kirim=now()";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            ps.setString(2, waktuSimpan);
            ps.setString(3, tglPemberian);
            ps.setInt(4, slotKe);
            ps.setString(5, kodeBrng);
            ps.setString(6, jamPemberian);
            ps.setString(7, idMedAdmin);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Gagal simpan satu_sehat_medicationadministration: " + e.getMessage());
        }
    }

    private String lookupMedicationRequestId(String noRawat, String kodeBrng) {
        if (noRawat.isEmpty() || kodeBrng.isEmpty() || "-".equals(kodeBrng)) {
            return "";
        }
        String id = safe(Sequel.cariIsi(
            "select mr.id_medicationrequest from satu_sehat_medicationrequest mr " +
            "inner join resep_obat ro on ro.no_resep=mr.no_resep " +
            "where ro.no_rawat=? and mr.kode_brng=? limit 1",
            noRawat, kodeBrng
        ));
        if (!id.isEmpty()) {
            return id;
        }
        return safe(Sequel.cariIsi(
            "select mr.id_medicationrequest from satu_sehat_medicationrequest_racikan mr " +
            "inner join resep_obat ro on ro.no_resep=mr.no_resep " +
            "where ro.no_rawat=? and mr.kode_brng=? limit 1",
            noRawat, kodeBrng
        ));
    }

    public static String buildMedicationAdministrationPayload(
            String idResource, String noRawat, String waktuSimpan, String slotKe,
            String tglPemberian, String jamPemberian, String statusRawat,
            String idMedication, String kfaCode, String kfaSystem, String namaObat,
            String idPasien, String nmPasien, String idEncounter,
            String idPraktisi, String nmPraktisi, String idRequest,
            String dosis, String caraPemberian, String keterangan,
            String routeCode, String routeSystem, String routeDisplay,
            String denomCode, String denomSystem) {
        String orgId = safeStatic(koneksiDB.IDSATUSEHAT());
        boolean isRanap = statusRawat != null && statusRawat.toLowerCase(Locale.ROOT).contains("ranap");
        String catCode = isRanap ? "inpatient" : "outpatient";
        String catDisplay = isRanap ? "Inpatient" : "Outpatient";

        String compactWaktu = safeStatic(waktuSimpan).replaceAll("[^0-9]", "");
        if (compactWaktu.isEmpty()) {
            compactWaktu = safeStatic(tglPemberian).replaceAll("[^0-9]", "") + safeStatic(jamPemberian).replaceAll("[^0-9]", "");
        }
        String identifierVal = noRawat + "-" + compactWaktu + "-S" + slotKe;

        String obatDisp = truncate(namaObat, 250);
        String medField = !safeStatic(idMedication).isEmpty()
            ? "\"medicationReference\": {\"reference\": \"Medication/" + esc(idMedication) + "\", \"display\": \"" + esc(obatDisp) + "\"},"
            : "\"medicationCodeableConcept\": {\"coding\": [{\"system\": \"" + esc(kfaSystem) + "\", \"code\": \"" + esc(kfaCode) + "\", \"display\": \"" + esc(obatDisp) + "\"}]},";

        String performerPart = safeStatic(idPraktisi).isEmpty() ? ""
            : "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + esc(idPraktisi) + "\"" +
              (safeStatic(nmPraktisi).isEmpty() ? "" : ", \"display\": \"" + esc(nmPraktisi) + "\"") + "}}],";

        String requestPart = safeStatic(idRequest).isEmpty() ? ""
            : "\"request\": {\"reference\": \"MedicationRequest/" + esc(idRequest) + "\"},";

        String[] route = resolveRoute(caraPemberian, routeCode, routeSystem, routeDisplay);
        String dosageText = buildDosageText(dosis, caraPemberian, keterangan);
        String doseVal = parsePositiveNumber(dosis, "1");

        StringBuilder dosageSb = new StringBuilder();
        dosageSb.append("\"dosage\": {");
        dosageSb.append("\"text\": \"").append(esc(dosageText.isEmpty() ? "Diberikan sesuai instruksi" : dosageText)).append("\"");
        if (!route[0].isEmpty() && !route[1].isEmpty()) {
            dosageSb.append(",\"route\": {\"coding\": [{\"system\": \"").append(esc(route[1]))
                    .append("\", \"code\": \"").append(esc(route[0]))
                    .append("\", \"display\": \"").append(esc(route[2])).append("\"}]}");
        }
        if (!safeStatic(denomCode).isEmpty() && !safeStatic(denomSystem).isEmpty()) {
            dosageSb.append(",\"dose\": {\"value\": ").append(doseVal)
                    .append(", \"unit\": \"").append(esc(denomCode))
                    .append("\", \"system\": \"").append(esc(denomSystem))
                    .append("\", \"code\": \"").append(esc(denomCode)).append("\"}");
        }
        dosageSb.append("}");

        String notePart = safeStatic(keterangan).isEmpty() ? ""
            : ",\"note\": [{\"text\": \"" + esc(keterangan) + "\"}]";

        String effectiveIso = clampIsoDateTime(tglPemberian, jamPemberian);
        String idPart = safeStatic(idResource).isEmpty() ? "" : "\"id\": \"" + esc(idResource) + "\",";

        return "{" +
            "\"resourceType\": \"MedicationAdministration\"," +
            idPart +
            "\"identifier\": [{" +
                "\"system\": \"http://sys-ids.kemkes.go.id/medicationadministration/" + esc(orgId) + "\"," +
                "\"use\": \"official\"," +
                "\"value\": \"" + esc(identifierVal) + "\"" +
            "}]," +
            "\"status\": \"completed\"," +
            "\"category\": {\"coding\": [{" +
                "\"system\": \"http://terminology.hl7.org/CodeSystem/medication-admin-category\"," +
                "\"code\": \"" + catCode + "\"," +
                "\"display\": \"" + catDisplay + "\"" +
            "}]}," +
            medField +
            "\"subject\": {\"reference\": \"Patient/" + esc(idPasien) + "\", \"display\": \"" + esc(nmPasien) + "\"}," +
            "\"context\": {\"reference\": \"Encounter/" + esc(idEncounter) + "\"}," +
            "\"effectiveDateTime\": \"" + effectiveIso + "\"," +
            "\"reasonCode\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/reason-medication-given\", \"code\": \"b\", \"display\": \"Given as Ordered\"}]}]," +
            performerPart +
            requestPart +
            dosageSb.toString() +
            notePart +
        "}";
    }

    private static String[] resolveRoute(String caraPemberian, String defCode, String defSystem, String defDisplay) {
        // Prioritaskan mapping route dari satu_sehat_mapping_obat jika valid (bukan v3-RouteOfAdministration yang ditolak SATUSEHAT)
        String cleanDefCode = safeStatic(defCode);
        String cleanDefSys = safeStatic(defSystem);
        if (!cleanDefCode.isEmpty() && !cleanDefSys.isEmpty()
                && !cleanDefSys.contains("v3-RouteOfAdministration")) {
            return new String[]{cleanDefCode, cleanDefSys, safeStatic(defDisplay).isEmpty() ? cleanDefCode : safeStatic(defDisplay)};
        }

        String c = safeStatic(caraPemberian).toLowerCase(Locale.ROOT);
        String snomed = "http://snomed.info/sct";
        if (c.contains("iv") || c.contains("intravena")) {
            return new String[]{"47625008", snomed, "Intravenous use"};
        }
        if (c.contains("im") || c.contains("intramuskular")) {
            return new String[]{"78421000", snomed, "Intramuscular use"};
        }
        if (c.contains("sc") || c.contains("subkutan") || c.contains("subcutan")) {
            return new String[]{"34206005", snomed, "Subcutaneous use"};
        }
        if (c.contains("ic") || c.contains("intradermal") || c.contains("intrakutan")) {
            return new String[]{"372464004", snomed, "Intradermal use"};
        }
        if (c.contains("oral") || c.equals("po") || c.contains("minum")) {
            return new String[]{"26643006", snomed, "Oral use"};
        }
        if (c.contains("topikal") || c.contains("oles") || c.contains("salep")) {
            return new String[]{"6064005", snomed, "Topical route"};
        }
        if (c.contains("inhalasi") || c.contains("nebu")) {
            return new String[]{"447694001", snomed, "Respiratory tract route"};
        }
        if (c.contains("rektal") || c.contains("supp")) {
            return new String[]{"37161004", snomed, "Rectal route"};
        }
        return new String[]{"", "", ""};
    }

    private static String buildDosageText(String dosis, String caraPemberian, String keterangan) {
        StringBuilder sb = new StringBuilder();
        if (!safeStatic(dosis).isEmpty()) {
            sb.append(dosis.trim());
        }
        if (!safeStatic(caraPemberian).isEmpty()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append("(").append(caraPemberian.trim()).append(")");
        }
        if (!safeStatic(keterangan).isEmpty()) {
            if (sb.length() > 0) sb.append(" - ");
            sb.append(keterangan.trim());
        }
        return sb.toString();
    }

    private static String parsePositiveNumber(String raw, String fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        Matcher m = Pattern.compile("(\\d+(?:[.,]\\d+)?)").matcher(raw.trim());
        if (m.find()) {
            String num = m.group(1).replace(',', '.');
            try {
                double val = Double.parseDouble(num);
                if (val > 0) {
                    if (val == Math.rint(val)) {
                        return String.valueOf((long) val);
                    }
                    return String.valueOf(val);
                }
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private static String clampIsoDateTime(String tgl, String jam) {
        String jamFmt = safeStatic(jam);
        if (jamFmt.isEmpty()) jamFmt = "00:00:00";
        if (jamFmt.length() == 5) jamFmt = jamFmt + ":00";
        if (jamFmt.length() > 8) jamFmt = jamFmt.substring(0, 8);
        String tglFmt = safeStatic(tgl);
        if (tglFmt.isEmpty() || tglFmt.startsWith("0000")) {
            SimpleDateFormat d = new SimpleDateFormat("yyyy-MM-dd");
            d.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            tglFmt = d.format(new Date());
        }
        String defaultIso = tglFmt + "T" + jamFmt + "+07:00";
        try {
            SimpleDateFormat sdfParse = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            sdfParse.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            Date parsed = sdfParse.parse(tglFmt + " " + jamFmt);
            Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
            if (parsed != null && parsed.after(nowSafe)) {
                SimpleDateFormat sdfOut = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                sdfOut.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
                return sdfOut.format(nowSafe);
            }
        } catch (Exception ignored) {}
        return defaultIso;
    }

    private void cetakLaporan() {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        if (tabMode.getRowCount() == 0) {
            fungsi.validasi.showMessage( "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl. Pemberian</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jam</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Slot</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Obat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA Code</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dosis</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Cara Pemberian</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Petugas Pelaksana</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Unit/Ruangan</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Medication Administration</b></td>" +
                    "</tr>"
                );
                for (int r = 0; r < tabMode.getRowCount(); r++) {
                    htmlContent.append("<tr class='isi'>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 1)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 2)))).append("</td>")
                        .append("<td valign='top' align='center'>").append(escHtml(safe(tbObat.getValueAt(r, 3)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 4)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 5)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 6)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 10)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 11)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 14)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 15)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 17)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 20)))).append("</td>")
                        .append("<td valign='top'>").append(escHtml(safe(tbObat.getValueAt(r, 27)))).append("</td>")
                        .append("</tr>");
                }

                LoadHTML.setText(
                    "<html><table width='1800px' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>" +
                    htmlContent.toString() + "</table></html>"
                );

                String basePath = System.getProperty("user.home") + File.separator;
                File g = new File(basePath + "file2.css");
                try (BufferedWriter bg = new BufferedWriter(new FileWriter(g))) {
                    bg.write(
                        ".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}" +
                        ".isi2 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#323232;}"
                    );
                }

                File f = new File(basePath + "DataSatuSehatMedicationAdministration.html");
                try (BufferedWriter bw = new BufferedWriter(new FileWriter(f))) {
                    bw.write(LoadHTML.getText().replaceAll("<head>",
                        "<head><link href=\"" + basePath.replace("\\", "\\\\") + "file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                        "<table width='1800px' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                            "<tr class='isi2'><td valign='top' align='center'>" +
                                "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT MEDICATION ADMINISTRATION<br><br></font>" +
                            "</td></tr>" +
                        "</table>"));
                }
                Desktop.getDesktop().browse(f.toURI());
            } catch (Exception e) {
                System.out.println("Notifikasi cetak MedicationAdministration: " + e);
                fungsi.validasi.showMessage( "Gagal membuat file print.\n" + e.getMessage(), "Notifikasi", JOptionPane.WARNING_MESSAGE);
            }
        }
        this.setCursor(Cursor.getDefaultCursor());
    }

    public void isCek() {
        boolean boleh = akses.getsatu_sehat_kirim_medicationstatement()
                     || akses.getsatu_sehat_kirim_medicationdispense()
                     || akses.getadmin();
        BtnKirim.setEnabled(boleh);
        BtnUpdate.setEnabled(boleh);
        BtnPrint.setEnabled(boleh);
    }

    public JTable getTable() {
        return tbObat;
    }

    private String safe(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static String safeStatic(String s) {
        return s == null ? "" : s.trim();
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > maxLen ? t.substring(0, maxLen) : t;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private static String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "'");
    }
}
