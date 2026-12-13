/*
  By Mas Elkhanza
  Pengiriman Status Obstetri & Antenatal Care (ANC) ke SATUSEHAT FHIR R4.
  Mendukung pengiriman data lengkap sesuai spesifikasi SATUSEHAT Use Case ANC (WHO SMART ANC):
  - Folder A. Pemeriksaan Ibu:
    * Status Obstetri & Anamnesis: Gravida, Paritas, Abortus, Anak Hidup, HPHT, HTP/Taksiran Persalinan, Usia Kehamilan, Trimester, Status Kehamilan
    * Antropometri & Tanda Vital Ibu: Berat Badan (BB), Tinggi Badan (TB), Tekanan Darah (Sistolik & Diastolik), Nadi, Suhu, Respirasi (RR), LiLA, IMT/BMI, Status Gizi KEK
    * Laboratorium Rutin Ibu Hamil: Golongan Darah, Hemoglobin (Hb), Protein Urin, Glukosa Urin, Glukosa Darah, HBsAg, Anti HIV, Sifilis/VDRL
  - Folder C. Pemeriksaan Janin:
    * Tinggi Fundus Uteri (TFU) [LOINC 11881-0]
    * Taksiran Berat Janin (TBJ) [LOINC 11727-5]
    * Denyut Jantung Janin (DJJ) [LOINC 55283-6]
    * Irama Denyut Jantung Janin [LOINC 44967-8] -> SNOMED CT Regular/Irregular
    * Presentasi Janin [LOINC 11876-0] -> SNOMED CT Vertex, Breech, Transverse, Face, Brow, Compound
    * Letak / Posisi Janin [LOINC 11878-6] -> SNOMED CT Longitudinal, Transverse, Oblique, Puki, Puka
    * Penurunan Kepala Janin / Station [LOINC 56834-5] -> SNOMED CT Engaged / Not engaged (Hodge/PAP)
    * Jumlah Janin (Fetus Count) [LOINC 55281-0] -> Integer (Tunggal / Gemelli / Kembar)
    * Gerakan Janin (Fetal Movement) [LOINC 55282-8] -> SNOMED CT Active / Absent
  - Folder E. Riwayat Penyakit & Resiko:
    * Riwayat Penyakit Dahulu (RPD), Sekarang (RPS), Keluarga (RPK), Alergi, Komplikasi Obstetri & Ginekologi, Diagnosa ICD-10
    * Status Faktor Risiko Kehamilan: KRT (Kehamilan Risiko Tinggi) vs KRR (Kehamilan Risiko Rendah)
  Sumber data: 
  - Penilaian Awal Keperawatan Kebidanan (Ralan/IGD) & Ranap
  - Penilaian Medis Ralan & Ranap Kandungan
  - Pemeriksaan Rawat Jalan & Ranap (TTV, BB, TB)
  - Hasil Pemeriksaan USG Kebidanan
  - Detail Pemeriksaan Laboratorium & Riwayat Pasien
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
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

public final class SatuSehatKirimANC extends javax.swing.JDialog {
    // Definisi Konstanta Indeks Kolom Tabel
    public static final int COL_PILIH = 0;
    public static final int COL_TGL_REG = 1;
    public static final int COL_NO_RAWAT = 2;
    public static final int COL_NO_RM = 3;
    public static final int COL_NM_PASIEN = 4;
    public static final int COL_NIK_PASIEN = 5;
    public static final int COL_JNS_RAWAT = 6;
    public static final int COL_G = 7;
    public static final int COL_P = 8;
    public static final int COL_A = 9;
    public static final int COL_HIDUP = 10;
    public static final int COL_HPHT = 11;
    public static final int COL_USIA_HAMIL = 12;
    public static final int COL_TP = 13;
    public static final int COL_BB = 14;
    public static final int COL_TB = 15;
    public static final int COL_TD = 16;
    public static final int COL_NADI = 17;
    public static final int COL_SUHU = 18;
    public static final int COL_RR = 19;
    public static final int COL_LILA = 20;
    public static final int COL_IMT = 21;
    public static final int COL_STATUS_GIZI = 22;
    public static final int COL_TRIMESTER = 23;
    public static final int COL_GOL_DARAH = 24;
    public static final int COL_HB = 25;
    public static final int COL_TFU = 26;
    public static final int COL_TBJ = 27;
    public static final int COL_DJJ = 28;
    public static final int COL_KET_DJJ = 29;
    public static final int COL_LETAK = 30;
    public static final int COL_PRESENTASI = 31;
    public static final int COL_PENURUNAN = 32;
    public static final int COL_JML_JANIN = 33;
    public static final int COL_RIWAYAT_RISIKO = 34;
    public static final int COL_ID_ENCOUNTER = 35;
    public static final int COL_STATUS_KIRIM = 36;
    public static final int COL_TGL_ASUHAN = 37;
    public static final int COL_NIP_PETUGAS = 38;
    public static final int COL_KD_DOKTER = 39;
    public static final int COL_RAW_RPD = 40;
    public static final int COL_RAW_RPS = 41;
    public static final int COL_RAW_RPK = 42;
    public static final int COL_RAW_KOMP = 43;
    public static final int COL_RAW_ALERGI = 44;
    public static final int COL_RAW_DIAG = 45;
    public static final int COL_RAW_GINEK = 46;
    public static final int COL_RAW_LAB = 47;
    public static final int COL_RAW_FISIK = 48;
    public static final int COL_POLI = 49;
    public static final int COL_ID_COMPOSITION = 50;
    public static final int COL_ADA_KEP = 51;
    public static final int COL_ADA_MEDIS = 52;
    public static final int COL_RAW_TATA = 53;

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

    public SatuSehatKirimANC(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(1200, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Jns.Rawat", "G", "P", "A", "Hidup", "HPHT", "Usia Hamil", "HTP / TP",
            "BB (kg)", "TB (cm)", "TD (mmHg)", "Nadi (/m)", "Suhu (°C)", "RR (/m)", "LiLA (cm)", "IMT", "Status Gizi", "Trimester", "Gol.Darah", "Hb (g/dL)",
            "TFU (cm)", "TBJ (g)", "DJJ (/m)", "Irama DJJ", "Letak Janin", "Presentasi",
            "Penurunan", "Jml Janin", "Riwayat & Risiko ANC", "ID Encounter", "Status Kirim",
            "Tgl Asuhan", "NIP Petugas", "KD Dokter",
            "RPD", "RPS", "RPK", "Komp", "Alergi", "Diag", "Ginek", "RawLab", "RawFisik",
            "Poliklinik / Unit", "ID Composition", "AdaKep", "AdaMedis", "RawTata"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == COL_PILIH; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbANC.setModel(tabMode);
        tbANC.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbANC.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {
            25, 95, 120, 75, 160, 125, 65, 35, 35, 35, 45, 80, 75, 80,
            55, 55, 75, 55, 55, 50, 60, 50, 110, 75, 60, 65,
            60, 60, 60, 75, 80, 85, 75, 65, 175, 180, 185,
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            135, 210, 0, 0, 0
        };
        for (i = 0; i < w.length; i++) {
            tbANC.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
            if (w[i] == 0) {
                tbANC.getColumnModel().getColumn(i).setMinWidth(0);
                tbANC.getColumnModel().getColumn(i).setMaxWidth(0);
            }
        }
        tbANC.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));
        cmbStatusLanjut.addActionListener(e -> runBackground(() -> tampil()));
        cmbSumber.addActionListener(e -> runBackground(() -> tampil()));

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notifikasi URL FHIR SatuSehat : " + e);
        }

        autoCreateDatabaseTable();

        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet();
        ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);
    }

    private void autoCreateDatabaseTable() {
        try (java.sql.Statement st = koneksi.createStatement()) {
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS `satu_sehat_composition_anc` (" +
                "  `no_rawat` varchar(17) NOT NULL," +
                "  `jenis_dokumen` varchar(40) NOT NULL," +
                "  `id_composition` varchar(80) DEFAULT NULL," +
                "  `title` varchar(150) DEFAULT NULL," +
                "  `coding_code` varchar(30) DEFAULT NULL," +
                "  `tgl_kirim` datetime DEFAULT NULL," +
                "  PRIMARY KEY (`no_rawat`, `jenis_dokumen`)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
            );
        } catch (Exception e) {
            System.out.println("Notifikasi autoCreateDatabaseTable SatuSehatKirimANC: " + e.getMessage());
        }
    }

    public void isCek() {
        BtnPrint.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin());
        BtnKirim.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin() || akses.getsatu_sehat_kirim_observationttv() || akses.getsatu_sehat_kirim_encounter());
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
            try {
                task.run();
            } finally {
                SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
            }
        });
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
        tbANC = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnBelumKirim = new widget.Button();
        BtnKirim = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel19 = new widget.Label();
        cmbStatusLanjut = new widget.ComboBox();
        jLabel20 = new widget.Label();
        cmbSumber = new widget.ComboBox();
        jLabel18 = new widget.Label();
        cmbStatus = new widget.ComboBox();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1"); // NOI18N

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihSemua.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihSemua.setName("ppPilihSemua"); // NOI18N
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihSemua.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihSemuaActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppBersihkan.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppBersihkan.setName("ppBersihkan"); // NOI18N
        ppBersihkan.setPreferredSize(new java.awt.Dimension(150, 26));
        ppBersihkan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppBersihkanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppPilihBelumDikirim.setText("Pilih Belum Terkirim");
        ppPilihBelumDikirim.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihBelumDikirim.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihBelumDikirim.setName("ppPilihBelumDikirim"); // NOI18N
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihBelumDikirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihBelumDikirimActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihBelumDikirim);

        LoadHTML.setName("LoadHTML");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Pengiriman Status Obstetri & Antenatal Care (ANC) SATUSEHAT ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll"); // NOI18N
        Scroll.setOpaque(true);

        tbANC.setToolTipText("Silahkan klik kanan untuk memilih semua baris data");
        tbANC.setComponentPopupMenu(jPopupMenu1);
        tbANC.setName("tbANC"); // NOI18N
        Scroll.setViewportView(tbANC);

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
        jLabel7.setPreferredSize(new java.awt.Dimension(53, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(68, 23));
        panelGlass8.add(LCount);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnAllActionPerformed(evt);
            }
        });
        BtnAll.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnAllKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnAll);

        BtnBelumKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        BtnBelumKirim.setMnemonic('B');
        BtnBelumKirim.setText("Belum Terkirim");
        BtnBelumKirim.setToolTipText("Alt+B");
        BtnBelumKirim.setName("BtnBelumKirim"); // NOI18N
        BtnBelumKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnBelumKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnBelumKirimActionPerformed(evt);
            }
        });
        BtnBelumKirim.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnBelumKirimKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnBelumKirim);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnPrint.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPrintActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Periode :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "08-11-2026" }));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setPreferredSize(new java.awt.Dimension(90, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17");
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "08-11-2026" }));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setPreferredSize(new java.awt.Dimension(90, 23));
        panelGlass9.add(DTPCari2);

        jLabel19.setText("Jenis :");
        jLabel19.setName("jLabel19");
        jLabel19.setPreferredSize(new java.awt.Dimension(40, 23));
        panelGlass9.add(jLabel19);

        cmbStatusLanjut.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua", "Ralan", "Ranap" }));
        cmbStatusLanjut.setName("cmbStatusLanjut");
        cmbStatusLanjut.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass9.add(cmbStatusLanjut);

        jLabel20.setText("Sumber :");
        jLabel20.setName("jLabel20");
        jLabel20.setPreferredSize(new java.awt.Dimension(52, 23));
        panelGlass9.add(jLabel20);

        cmbSumber.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Khusus Kandungan", "Semua", "Ada Medis Kandungan", "Ada Asuhan Kebidanan" }));
        cmbSumber.setName("cmbSumber");
        cmbSumber.setPreferredSize(new java.awt.Dimension(150, 23));
        panelGlass9.add(cmbSumber);

        jLabel18.setText("Status :");
        jLabel18.setName("jLabel18");
        jLabel18.setPreferredSize(new java.awt.Dimension(45, 23));
        panelGlass9.add(jLabel18);

        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua", "Belum Terkirim", "Sudah Terkirim" }));
        cmbStatus.setName("cmbStatus");
        cmbStatus.setPreferredSize(new java.awt.Dimension(110, 23));
        panelGlass9.add(cmbStatus);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(180, 23));
        TCari.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6');
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }

    private void tampil() {
        List<Object[]> rows = new ArrayList<>();
        try {
            autoCreateDatabaseTable();
            String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00";
            String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59";
            String cari = "%" + TCari.getText().trim() + "%";
            String jenis = cmbStatusLanjut.getSelectedItem().toString();
            String sumber = cmbSumber.getSelectedItem().toString();

            // 1. Data Rawat Jalan (Asuhan Kebidanan Ralan, Medis Ralan Kandungan, & USG)
            if (jenis.equals("Semua") || jenis.equals("Ralan")) {
                String filterSumberRalan = buildFilterSumberSql(sumber);
                ps = koneksi.prepareStatement(
                    "select src.no_rawat, concat(reg.tgl_registrasi,' ',reg.jam_reg) as tgl_reg, reg.no_rkm_medis, " +
                    "pas.nm_pasien, pas.no_ktp, ifnull(pas.gol_darah,'') as gol_darah, 'Ralan' as status_lanjut, " +
                    "ifnull(pol.nm_poli,'') as nm_poli, " +
                    "if(p.no_rawat is not null, '1', '0') as ada_kep, " +
                    "if(m.no_rawat is not null, '1', '0') as ada_medis, " +
                    "ifnull(p.g,'') as g, ifnull(p.p,'') as p, ifnull(p.a,'') as a, ifnull(p.hidup,'') as hidup, " +
                    "ifnull(p.hpht,'') as hpht, ifnull(p.usia_kehamilan,'') as usia_kehamilan, ifnull(p.tp,'') as tp, " +
                    "coalesce(nullif(p.bb,''), nullif(m.bb,''), (select berat from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(berat,'')!='' limit 1), '') as bb, " +
                    "coalesce(nullif(p.tb,''), nullif(m.tb,''), (select tinggi from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(tinggi,'')!='' limit 1), '') as tb, " +
                    "coalesce(nullif(p.td,''), nullif(m.td,''), (select tensi from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(tensi,'')!='' limit 1), '') as td, " +
                    "coalesce(nullif(p.nadi,''), nullif(m.nadi,''), (select nadi from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(nadi,'')!='' limit 1), '') as nadi, " +
                    "coalesce(nullif(p.suhu,''), nullif(m.suhu,''), (select suhu_tubuh from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(suhu_tubuh,'')!='' limit 1), '') as suhu, " +
                    "coalesce(nullif(p.rr,''), nullif(m.rr,''), (select respirasi from pemeriksaan_ralan where no_rawat=src.no_rawat and ifnull(respirasi,'')!='' limit 1), '') as rr, " +
                    "coalesce(nullif(p.lila,''), '') as lila, " +
                    "coalesce(nullif(p.bmi,''), '') as bmi, " +
                    "coalesce(nullif(p.tfu,''), nullif(m.tfu,''), '') as tfu, " +
                    "coalesce(nullif(p.tbj,''), nullif(m.tbj,''), nullif(usg.tafsiran_berat_janin,''), '') as tbj, " +
                    "coalesce(nullif(p.bjj,''), nullif(m.djj,''), nullif(usg.frekuensi_hr,''), '') as djj, " +
                    "coalesce(nullif(p.ket_bjj,''), '') as ket_djj, " +
                    "coalesce(nullif(p.letak,''), nullif(usg.letakjanin,''), '') as letak, " +
                    "coalesce(nullif(p.presentasi,''), nullif(usg.presentasi,''), '') as presentasi, " +
                    "coalesce(nullif(p.penurunan,''), '') as penurunan, " +
                    "coalesce(nullif(usg.jumlahjanin,''), 'Tunggal') as jumlah_janin, " +
                    "enc.id_encounter, coalesce(m.tanggal, p.tanggal) as tgl_asuhan, ifnull(p.nip,'') as nip, coalesce(m.kd_dokter, reg.kd_dokter) as kd_dokter, " +
                    "coalesce(nullif(p.riwayat_penyakit_dahulu,''), nullif(m.rpd,''), '') as rpd, " +
                    "coalesce(nullif(p.riwayat_penyakit_saat_ini,''), nullif(m.rps,''), nullif(m.keluhan_utama,''), '') as rps, " +
                    "coalesce(nullif(p.riwayat_penyakit_keluarga,''), nullif(m.rpk,''), '') as rpk, " +
                    "coalesce(nullif(p.alergi_ralan,''), nullif(m.alergi,''), '') as alergi, " +
                    "concat(ifnull(p.komplikasi,''), ' ', ifnull(p.ket_komplikasi,'')) as komplikasi, " +
                    "ifnull(m.diagnosis,'') as diagnosis, " +
                    "ifnull(p.ginekologi,'') as ginekologi, " +
                    "concat_ws(' ', ifnull(p.lab,''), ifnull(p.ket_lab,''), ifnull(m.lab,'')) as raw_lab, " +
                    "concat_ws(' | ', nullif(m.tata,''), nullif(m.konsul,'')) as raw_tata, " +
                    "ifnull(m.keadaan,'') as fisik_keadaan, ifnull(m.kesadaran,'') as fisik_kesadaran, ifnull(m.gcs,'') as fisik_gcs, ifnull(m.spo,'') as fisik_spo, " +
                    "ifnull(m.kepala,'') as fisik_kepala, ifnull(m.mata,'') as fisik_mata, ifnull(m.gigi,'') as fisik_gigi, ifnull(m.tht,'') as fisik_tht, " +
                    "ifnull(m.thoraks,'') as fisik_thoraks, '' as fisik_jantung, '' as fisik_paru, " +
                    "ifnull(m.abdomen,'') as fisik_abdomen, ifnull(m.genital,'') as fisik_genital, ifnull(m.ekstremitas,'') as fisik_ekstremitas, " +
                    "ifnull(m.kulit,'') as fisik_kulit, ifnull(m.ket_fisik,'') as fisik_ket, " +
                    "ifnull(m.inspeksi,'') as obstetri_inspeksi, ifnull(m.inspekulo,'') as obstetri_inspekulo, ifnull(m.vt,'') as obstetri_vt, ifnull(m.rt,'') as obstetri_rt " +
                    "from (" +
                    "  select no_rawat from penilaian_awal_keperawatan_kebidanan where tanggal between ? and ? " +
                    "  union " +
                    "  select no_rawat from penilaian_medis_ralan_kandungan where tanggal between ? and ?" +
                    ") src " +
                    "inner join reg_periksa reg on src.no_rawat = reg.no_rawat " +
                    "inner join pasien pas on reg.no_rkm_medis = pas.no_rkm_medis " +
                    "left join poliklinik pol on reg.kd_poli = pol.kd_poli " +
                    "left join dokter dok on reg.kd_dokter = dok.kd_dokter " +
                    "left join spesialis sps on dok.kd_sps = sps.kd_sps " +
                    "left join penilaian_awal_keperawatan_kebidanan p on src.no_rawat = p.no_rawat " +
                    "left join penilaian_medis_ralan_kandungan m on src.no_rawat = m.no_rawat " +
                    "left join hasil_pemeriksaan_usg usg on src.no_rawat = usg.no_rawat " +
                    "left join satu_sehat_encounter enc on src.no_rawat = enc.no_rawat " +
                    "where (src.no_rawat like ? or reg.no_rkm_medis like ? or pas.nm_pasien like ? or pas.no_ktp like ? or ifnull(pol.nm_poli,'') like ?) " +
                    filterSumberRalan +
                    "order by tgl_asuhan desc, src.no_rawat desc"
                );
                try {
                    ps.setString(1, tgl1);
                    ps.setString(2, tgl2);
                    ps.setString(3, tgl1);
                    ps.setString(4, tgl2);
                    ps.setString(5, cari);
                    ps.setString(6, cari);
                    ps.setString(7, cari);
                    ps.setString(8, cari);
                    ps.setString(9, cari);
                    rs = ps.executeQuery();
                    while (rs.next()) {
                        tambahBarisTabel(rs, "Ralan", rows);
                    }
                } finally {
                    if (rs != null) rs.close();
                    if (ps != null) ps.close();
                }
            }

            // 2. Data Rawat Inap (Asuhan Kebidanan Ranap, Medis Ranap Kandungan, & USG)
            if (jenis.equals("Semua") || jenis.equals("Ranap")) {
                String filterSumberRanap = buildFilterSumberSql(sumber);
                ps = koneksi.prepareStatement(
                    "select src.no_rawat, concat(reg.tgl_registrasi,' ',reg.jam_reg) as tgl_reg, reg.no_rkm_medis, " +
                    "pas.nm_pasien, pas.no_ktp, ifnull(pas.gol_darah,'') as gol_darah, 'Ranap' as status_lanjut, " +
                    "concat('Ranap', if(ifnull(pol.nm_poli,'')='', '', concat(' (', pol.nm_poli, ')'))) as nm_poli, " +
                    "if(p.no_rawat is not null, '1', '0') as ada_kep, " +
                    "if(m.no_rawat is not null, '1', '0') as ada_medis, " +
                    "ifnull(p.riwayat_persalinan_g,'') as g, ifnull(p.riwayat_persalinan_p,'') as p, ifnull(p.riwayat_persalinan_a,'') as a, " +
                    "ifnull(p.riwayat_persalinan_hidup,'') as hidup, ifnull(p.riwayat_hamil_hpht,'') as hpht, " +
                    "ifnull(p.riwayat_hamil_usiahamil,'') as usia_kehamilan, ifnull(p.riwayat_hamil_tp,'') as tp, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_bb,''), nullif(m.bb,''), (select berat from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(berat,'')!='' limit 1), '') as bb, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_tb,''), nullif(m.tb,''), (select tinggi from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(tinggi,'')!='' limit 1), '') as tb, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_td,''), nullif(m.td,''), (select tensi from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(tensi,'')!='' limit 1), '') as td, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_nadi,''), nullif(m.nadi,''), (select nadi from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(nadi,'')!='' limit 1), '') as nadi, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_suhu,''), nullif(m.suhu,''), (select suhu_tubuh from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(suhu_tubuh,'')!='' limit 1), '') as suhu, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_rr,''), nullif(m.rr,''), (select respirasi from pemeriksaan_ranap where no_rawat=src.no_rawat and ifnull(respirasi,'')!='' limit 1), '') as rr, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_lila,''), '') as lila, " +
                    "'' as bmi, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_tfu,''), nullif(m.tfu,''), '') as tfu, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_tbj,''), nullif(m.tbj,''), nullif(usg.tafsiran_berat_janin,''), '') as tbj, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_djj,''), nullif(m.djj,''), nullif(usg.frekuensi_hr,''), '') as djj, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_ket_djj,''), '') as ket_djj, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_letak,''), nullif(usg.letakjanin,''), '') as letak, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_presentasi,''), nullif(usg.presentasi,''), '') as presentasi, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_penurunan,''), '') as penurunan, " +
                    "coalesce(nullif(usg.jumlahjanin,''), 'Tunggal') as jumlah_janin, " +
                    "enc.id_encounter, coalesce(m.tanggal, p.tanggal) as tgl_asuhan, coalesce(nullif(p.nip1,''), nullif(p.nip2,''), '') as nip, coalesce(nullif(p.kd_dokter,''), m.kd_dokter, reg.kd_dokter) as kd_dokter, " +
                    "coalesce(nullif(p.rp,''), nullif(m.rpd,''), '') as rpd, " +
                    "coalesce(nullif(p.psk,''), nullif(p.keluhan,''), nullif(m.rps,''), nullif(m.keluhan_utama,''), '') as rps, " +
                    "coalesce(nullif(p.rpk,''), nullif(m.rpk,''), '') as rpk, " +
                    "coalesce(nullif(p.alergi,''), nullif(m.alergi,''), '') as alergi, " +
                    "concat(ifnull(p.komplikasi_sebelumnya,''), ' ', ifnull(p.keterangan_komplikasi_sebelumnya,'')) as komplikasi, " +
                    "ifnull(m.diagnosis,'') as diagnosis, " +
                    "ifnull(p.riwayat_genekologi,'') as ginekologi, " +
                    "ifnull(m.lab,'') as raw_lab, " +
                    "concat_ws(' | ', nullif(m.tata,''), nullif(m.edukasi,'')) as raw_tata, " +
                    "ifnull(m.keadaan,'') as fisik_keadaan, ifnull(m.kesadaran,'') as fisik_kesadaran, ifnull(m.gcs,'') as fisik_gcs, ifnull(m.spo,'') as fisik_spo, " +
                    "ifnull(m.kepala,'') as fisik_kepala, ifnull(m.mata,'') as fisik_mata, ifnull(m.gigi,'') as fisik_gigi, ifnull(m.tht,'') as fisik_tht, " +
                    "ifnull(m.thoraks,'') as fisik_thoraks, ifnull(m.jantung,'') as fisik_jantung, ifnull(m.paru,'') as fisik_paru, " +
                    "ifnull(m.abdomen,'') as fisik_abdomen, ifnull(m.genital,'') as fisik_genital, ifnull(m.ekstremitas,'') as fisik_ekstremitas, " +
                    "ifnull(m.kulit,'') as fisik_kulit, ifnull(m.ket_fisik,'') as fisik_ket, " +
                    "ifnull(m.inspeksi,'') as obstetri_inspeksi, ifnull(m.inspekulo,'') as obstetri_inspekulo, ifnull(m.vt,'') as obstetri_vt, ifnull(m.rt,'') as obstetri_rt " +
                    "from (" +
                    "  select no_rawat from penilaian_awal_keperawatan_kebidanan_ranap where tanggal between ? and ? " +
                    "  union " +
                    "  select no_rawat from penilaian_medis_ranap_kandungan where tanggal between ? and ?" +
                    ") src " +
                    "inner join reg_periksa reg on src.no_rawat = reg.no_rawat " +
                    "inner join pasien pas on reg.no_rkm_medis = pas.no_rkm_medis " +
                    "left join poliklinik pol on reg.kd_poli = pol.kd_poli " +
                    "left join dokter dok on coalesce(nullif(reg.kd_dokter,''), '') = dok.kd_dokter " +
                    "left join spesialis sps on dok.kd_sps = sps.kd_sps " +
                    "left join penilaian_awal_keperawatan_kebidanan_ranap p on src.no_rawat = p.no_rawat " +
                    "left join penilaian_medis_ranap_kandungan m on src.no_rawat = m.no_rawat " +
                    "left join hasil_pemeriksaan_usg usg on src.no_rawat = usg.no_rawat " +
                    "left join satu_sehat_encounter enc on src.no_rawat = enc.no_rawat " +
                    "where (src.no_rawat like ? or reg.no_rkm_medis like ? or pas.nm_pasien like ? or pas.no_ktp like ? or ifnull(pol.nm_poli,'') like ?) " +
                    filterSumberRanap +
                    "order by tgl_asuhan desc, src.no_rawat desc"
                );
                try {
                    ps.setString(1, tgl1);
                    ps.setString(2, tgl2);
                    ps.setString(3, tgl1);
                    ps.setString(4, tgl2);
                    ps.setString(5, cari);
                    ps.setString(6, cari);
                    ps.setString(7, cari);
                    ps.setString(8, cari);
                    ps.setString(9, cari);
                    rs = ps.executeQuery();
                    while (rs.next()) {
                        tambahBarisTabel(rs, "Ranap", rows);
                    }
                } finally {
                    if (rs != null) rs.close();
                    if (ps != null) ps.close();
                }
            }

            Collections.sort(rows, (a, b) -> {
                String tA = a[COL_TGL_ASUHAN] != null ? a[COL_TGL_ASUHAN].toString() : "";
                String tB = b[COL_TGL_ASUHAN] != null ? b[COL_TGL_ASUHAN].toString() : "";
                int cmp = tB.compareTo(tA);
                if (cmp != 0) return cmp;
                String nA = a[COL_NO_RAWAT] != null ? a[COL_NO_RAWAT].toString() : "";
                String nB = b[COL_NO_RAWAT] != null ? b[COL_NO_RAWAT].toString() : "";
                return nB.compareTo(nA);
            });
        } catch (Exception e) {
            System.out.println("Notifikasi tampil SatuSehatKirimANC: " + e);
        }
        final List<Object[]> finalRows = rows;
        SwingUtilities.invokeLater(() -> {
            Valid.tabelKosong(tabMode);
            for (Object[] row : finalRows) {
                tabMode.addRow(row);
            }
            LCount.setText("" + tabMode.getRowCount());
        });
    }

    private String buildFilterSumberSql(String sumber) {
        if ("Khusus Kandungan".equals(sumber)) {
            return "and (m.no_rawat is not null or " +
                   "lower(ifnull(pol.nm_poli,'')) like '%kandungan%' or lower(ifnull(pol.nm_poli,'')) like '%obg%' or " +
                   "lower(ifnull(pol.nm_poli,'')) like '%obs%' or lower(ifnull(pol.nm_poli,'')) like '%kebidanan%' or " +
                   "lower(ifnull(pol.nm_poli,'')) like '%kia%' or lower(ifnull(pol.nm_poli,'')) like '%bersalin%' or " +
                   "lower(ifnull(pol.nm_poli,'')) like '%vk%' or " +
                   "lower(ifnull(sps.nm_sps,'')) like '%kandungan%' or lower(ifnull(sps.nm_sps,'')) like '%obg%' or " +
                   "lower(ifnull(sps.nm_sps,'')) like '%obstetri%') ";
        } else if ("Ada Medis Kandungan".equals(sumber)) {
            return "and m.no_rawat is not null ";
        } else if ("Ada Asuhan Kebidanan".equals(sumber)) {
            return "and p.no_rawat is not null ";
        }
        return "";
    }

    private void tambahBarisTabel(ResultSet r, String defaultStatusLanjut, List<Object[]> rows) throws Exception {
        String noRawat = r.getString("no_rawat");
        int jmlObsTerkirim = Sequel.cariInteger(
            "select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')!=''", noRawat
        );
        int jmlCondTerkirim = Sequel.cariInteger(
            "select count(distinct kode_snomed) from satu_sehat_condition_anc where no_rawat=? and ifnull(id_condition,'')!=''", noRawat
        );
        String adaKep = r.getString("ada_kep");
        String adaMedis = r.getString("ada_medis");
        String[] compInfo = ambilRingkasanComposition(noRawat);
        int jmlCompTerkirim = Integer.parseInt(compInfo[0]);
        String idCompGabung = compInfo[1];

        String statusKirim = formatStatusKirimANC(jmlObsTerkirim, jmlCondTerkirim, jmlCompTerkirim);

        String filterStatus = cmbStatus.getSelectedItem().toString();
        boolean adaDokBelumComp = ("1".equals(adaKep) || "1".equals(adaMedis)) && jmlCompTerkirim == 0;
        if (filterStatus.equals("Belum Terkirim") && !statusKirim.equals("Belum Terkirim") && !adaDokBelumComp) return;
        if (filterStatus.equals("Sudah Terkirim") && (statusKirim.equals("Belum Terkirim") || adaDokBelumComp)) return;

        String idEnc = r.getString("id_encounter");
        if (idEnc == null) idEnc = "";

        String hpht = r.getString("hpht");
        if (hpht == null || hpht.equals("0000-00-00")) hpht = "-";

        String tp = r.getString("tp");
        if (tp == null || tp.equals("0000-00-00")) tp = "-";

        String bb = r.getString("bb");
        if (bb == null) bb = "";
        String tb = r.getString("tb");
        if (tb == null) tb = "";
        String td = r.getString("td");
        if (td == null) td = "";
        String nadi = r.getString("nadi");
        if (nadi == null) nadi = "";
        String suhu = r.getString("suhu");
        if (suhu == null) suhu = "";
        String rr = r.getString("rr");
        if (rr == null) rr = "";
        String lila = r.getString("lila");
        if (lila == null) lila = "";
        String bmi = r.getString("bmi");
        if (bmi == null) bmi = "";
        String golDarah = r.getString("gol_darah");
        if (golDarah == null || golDarah.equals("-")) golDarah = "";
        String rawLab = r.getString("raw_lab");
        if (rawLab == null) rawLab = "";

        Double bbVal = parseNumeric(bb);
        Double tbVal = parseNumeric(tb);
        Double bmiVal = parseNumeric(bmi);
        if ((bmiVal == null || bmiVal <= 0) && bbVal != null && bbVal > 0 && tbVal != null && tbVal > 0) {
            double tbM = tbVal / 100.0;
            bmiVal = Math.round((bbVal / (tbM * tbM)) * 10.0) / 10.0;
            bmi = String.valueOf(bmiVal);
        }

        Double lilaVal = parseNumeric(lila);
        String statusGizi = "";
        if (lilaVal != null && lilaVal > 0) {
            if (lilaVal < 23.5) {
                statusGizi = "Risiko KEK (<23.5)";
            } else {
                statusGizi = "Gizi Normal (>=23.5)";
            }
        } else if (bmiVal != null && bmiVal > 0) {
            if (bmiVal < 18.5) {
                statusGizi = "Underweight";
            } else if (bmiVal < 25.0) {
                statusGizi = "Gizi Normal";
            } else if (bmiVal < 30.0) {
                statusGizi = "Overweight";
            } else {
                statusGizi = "Obesitas";
            }
        }

        String usiaHamil = r.getString("usia_kehamilan");
        Double usiaVal = parseNumeric(usiaHamil);
        String trimester = "";
        if (usiaVal != null && usiaVal > 0) {
            if (usiaVal <= 13) {
                trimester = "Trimester 1";
            } else if (usiaVal <= 27) {
                trimester = "Trimester 2";
            } else {
                trimester = "Trimester 3";
            }
        }

        ANCLabResult labResult = ekstrakLabANC(koneksi, noRawat, rawLab);
        String hbStr = labResult.hb != null ? String.valueOf(labResult.hb) : "";

        String rawRpd = r.getString("rpd");
        String rawRps = r.getString("rps");
        String rawRpk = r.getString("rpk");
        String rawKomp = r.getString("komplikasi");
        String rawAlergi = r.getString("alergi");
        String rawDiag = r.getString("diagnosis");
        String rawGinek = r.getString("ginekologi");

        List<ANCConditionItem> conditionItems = ekstrakRiwayatPenyakitANC(
            koneksi, noRawat, rawRpd, rawRps, rawRpk, rawAlergi, rawKomp, rawDiag, rawGinek
        );
        String ringkasanRisiko = ringkasRiwayatRisiko(conditionItems);

        com.fasterxml.jackson.databind.node.ObjectNode fisikObj = mapper.createObjectNode();
        fisikObj.put("keadaan", r.getString("fisik_keadaan"));
        fisikObj.put("kesadaran", r.getString("fisik_kesadaran"));
        fisikObj.put("gcs", r.getString("fisik_gcs"));
        fisikObj.put("spo", r.getString("fisik_spo"));
        fisikObj.put("kepala", r.getString("fisik_kepala"));
        fisikObj.put("mata", r.getString("fisik_mata"));
        fisikObj.put("gigi", r.getString("fisik_gigi"));
        fisikObj.put("tht", r.getString("fisik_tht"));
        fisikObj.put("thoraks", r.getString("fisik_thoraks"));
        fisikObj.put("jantung", r.getString("fisik_jantung"));
        fisikObj.put("paru", r.getString("fisik_paru"));
        fisikObj.put("abdomen", r.getString("fisik_abdomen"));
        fisikObj.put("genital", r.getString("fisik_genital"));
        fisikObj.put("ekstremitas", r.getString("fisik_ekstremitas"));
        fisikObj.put("kulit", r.getString("fisik_kulit"));
        fisikObj.put("ket_fisik", r.getString("fisik_ket"));
        fisikObj.put("inspeksi", r.getString("obstetri_inspeksi"));
        fisikObj.put("inspekulo", r.getString("obstetri_inspekulo"));
        fisikObj.put("vt", r.getString("obstetri_vt"));
        fisikObj.put("rt", r.getString("obstetri_rt"));
        String rawFisik = fisikObj.toString();

        String rawTata = r.getString("raw_tata");
        String nmPoli = r.getString("nm_poli");
        rows.add(new Object[]{
            false,
            r.getString("tgl_reg"),
            noRawat,
            r.getString("no_rkm_medis"),
            r.getString("nm_pasien"),
            r.getString("no_ktp"),
            defaultStatusLanjut,
            r.getString("g"),
            r.getString("p"),
            r.getString("a"),
            r.getString("hidup"),
            hpht,
            usiaHamil,
            tp,
            bb,
            tb,
            td,
            nadi,
            suhu,
            rr,
            lila,
            bmi,
            statusGizi,
            trimester,
            golDarah,
            hbStr,
            r.getString("tfu"),
            r.getString("tbj"),
            r.getString("djj"),
            r.getString("ket_djj"),
            r.getString("letak"),
            r.getString("presentasi"),
            r.getString("penurunan"),
            r.getString("jumlah_janin"),
            ringkasanRisiko,
            idEnc,
            statusKirim,
            r.getString("tgl_asuhan"),
            r.getString("nip"),
            r.getString("kd_dokter"),
            rawRpd != null ? rawRpd : "",
            rawRps != null ? rawRps : "",
            rawRpk != null ? rawRpk : "",
            rawKomp != null ? rawKomp : "",
            rawAlergi != null ? rawAlergi : "",
            rawDiag != null ? rawDiag : "",
            rawGinek != null ? rawGinek : "",
            rawLab,
            rawFisik,
            nmPoli != null ? nmPoli : "",
            idCompGabung,
            adaKep != null ? adaKep : "0",
            adaMedis != null ? adaMedis : "0",
            rawTata != null ? rawTata : ""
        });
    }

    private String getVal(int r, int c) {
        try {
            Object o = tabMode.getValueAt(r, c);
            return o != null ? o.toString().trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void kirimANC() {
        int rowCount = tabMode.getRowCount();
        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if ("true".equalsIgnoreCase(getVal(r, COL_PILIH))) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien ANC yang akan dikirim terlebih dahulu!");
            return;
        }

        int suksesPasien = 0;
        int totalObsKirim = 0;
        int totalCondKirim = 0;
        int totalCompKirim = 0;

        for (int r = 0; r < rowCount; r++) {
            if (!"true".equalsIgnoreCase(getVal(r, COL_PILIH))) {
                continue;
            }

            try {
                String noRawat = getVal(r, COL_NO_RAWAT);
                String nmPasien = getVal(r, COL_NM_PASIEN);
                String nikPasien = getVal(r, COL_NIK_PASIEN);
                String statusLanjut = getVal(r, COL_JNS_RAWAT);
                String idEncounter = getVal(r, COL_ID_ENCOUNTER);
                String tglAsuhan = getVal(r, COL_TGL_ASUHAN);
                String nipPetugas = getVal(r, COL_NIP_PETUGAS);
                String kdDokter = getVal(r, COL_KD_DOKTER);

                if (idEncounter.isEmpty()) {
                    idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                }

                if (idEncounter == null || idEncounter.trim().isEmpty()) {
                    JOptionPane.showMessageDialog(internalFrame1, "Pasien " + nmPasien + " (" + noRawat + ") belum memiliki ID Encounter SATUSEHAT!\nSilahkan kirim Encounter terlebih dahulu.");
                    continue;
                }

                String idpasien = "";
                if (!nikPasien.isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasien(nikPasien);
                }
                if (idpasien == null || idpasien.trim().isEmpty()) {
                    JOptionPane.showMessageDialog(internalFrame1, "Gagal mendapatkan IHS ID Pasien untuk NIK: " + nikPasien + " (" + nmPasien + ")");
                    continue;
                }

                // Cari NIK Praktisi (Bidan atau Dokter DPJP)
                String nikPraktisi = "";
                if (!kdDokter.isEmpty()) {
                    nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
                }
                if ((nikPraktisi == null || nikPraktisi.trim().isEmpty()) && !nipPetugas.isEmpty()) {
                    nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", nipPetugas);
                    if (nikPraktisi == null || nikPraktisi.trim().isEmpty()) {
                        nikPraktisi = Sequel.cariIsi("select no_ktp from petugas where nip=?", nipPetugas);
                    }
                }
                if (nikPraktisi == null || nikPraktisi.trim().isEmpty()) {
                    String defDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
                    nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", defDokter);
                }

                String idPraktisi = "";
                if (nikPraktisi != null && !nikPraktisi.trim().isEmpty()) {
                    idPraktisi = cekViaSatuSehat.tampilIDParktisi(nikPraktisi.trim());
                }

                if (idPraktisi == null || idPraktisi.trim().isEmpty()) {
                    JOptionPane.showMessageDialog(internalFrame1, "Gagal mendapatkan IHS ID Praktisi/Dokter untuk kunjungan " + noRawat);
                    continue;
                }

                // Waktu Asuhan aman dari future date
                java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
                java.util.Date tglPakai = null;
                if (!tglAsuhan.isEmpty()) {
                    try {
                        tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglAsuhan.split("\\.")[0].trim());
                    } catch (Exception e1) {
                        try {
                            tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tglAsuhan);
                        } catch (Exception ignored) {}
                    }
                }
                if (tglPakai == null || tglPakai.after(now)) {
                    tglPakai = now;
                }
                java.text.SimpleDateFormat sdfIso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                sdfIso.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                String tglIso = sdfIso.format(tglPakai);

                String tglPerawatan = new java.text.SimpleDateFormat("yyyy-MM-dd").format(tglPakai);
                String jamRawat = new java.text.SimpleDateFormat("HH:mm:ss").format(tglPakai);

                int sentObsPasien = 0;
                int sentCondPasien = 0;

                // ==================== A. PEMERIKSAAN IBU (Folder A. Pemeriksaan Ibu SATUSEHAT) ====================

                // 1. Gravida (LOINC: 11996-6, [#] Pregnancies)
                Integer gVal = parseInteger(getVal(r, COL_G));
                if (gVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11996-6", "[#] Pregnancies", "Gravida", tglIso, "integer", gVal, "")) {
                        sentObsPasien++;
                    }
                }

                // 2. Paritas (LOINC: 11977-6, [#] Parity)
                Integer pVal = parseInteger(getVal(r, COL_P));
                if (pVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11977-6", "[#] Parity", "Paritas", tglIso, "integer", pVal, "")) {
                        sentObsPasien++;
                    }
                }

                // 3. Abortus (LOINC: 11612-9, [#] Abortions)
                Integer aVal = parseInteger(getVal(r, COL_A));
                if (aVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11612-9", "[#] Abortions", "Abortus", tglIso, "integer", aVal, "")) {
                        sentObsPasien++;
                    }
                }

                // 4. Anak Hidup (LOINC: 11638-4, [#] Living children)
                Integer hVal = parseInteger(getVal(r, COL_HIDUP));
                if (hVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11638-4", "[#] Living children", "Anak Hidup", tglIso, "integer", hVal, "")) {
                        sentObsPasien++;
                    }
                }

                // 5. HPHT (LOINC: 8665-2, Last menstrual period start date)
                String hpht = getVal(r, COL_HPHT);
                if (hpht.matches("\\d{4}-\\d{2}-\\d{2}") && !hpht.startsWith("0000")) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "8665-2", "Last menstrual period start date", "HPHT", tglIso, "dateTime", hpht, "")) {
                        sentObsPasien++;
                    }
                }

                // 6. Usia Kehamilan (LOINC: 11884-4, Gestational age Estimated)
                Double usiaVal = parseNumeric(getVal(r, COL_USIA_HAMIL));
                if (usiaVal != null && usiaVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11884-4", "Gestational age Estimated", "Usia Kehamilan", tglIso, "quantity", usiaVal, "wk")) {
                        sentObsPasien++;
                    }
                }

                // 7. HTP / TP (LOINC: 11778-8, Delivery date Estimated)
                String tp = getVal(r, COL_TP);
                if (tp.matches("\\d{4}-\\d{2}-\\d{2}") && !tp.startsWith("0000")) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11778-8", "Delivery date Estimated", "Taksiran Persalinan", tglIso, "dateTime", tp, "")) {
                        sentObsPasien++;
                    }
                }

                // 8. Status Kehamilan (LOINC: 82810-3, Pregnancy status -> SNOMED 77386006 Pregnant)
                if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "exam", "82810-3", "Pregnancy status", "Status Kehamilan", tglIso, "concept", "77386006:Pregnant", "")) {
                    sentObsPasien++;
                }

                // 9. Trimester Kehamilan (LOINC: 32419-4, First, second or third trimester)
                String trimConcept = mapTrimester(usiaVal);
                if (trimConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "32419-4", "First, second or third trimester", "Trimester Kehamilan", tglIso, "concept", trimConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 10. Golongan Darah Ibu (LOINC: 883-9, ABO group [Type] in Blood)
                String golConcept = mapGolonganDarah(getVal(r, COL_GOL_DARAH));
                if (golConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "883-9", "ABO group [Type] in Blood", "Golongan Darah Ibu", tglIso, "concept", golConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 11. Skrining Laboratorium ANC (Hb, Protein Urin, Glukosa Urin, Glukosa Darah, PPIA)
                String rawLab = getVal(r, COL_RAW_LAB);
                ANCLabResult labResult = ekstrakLabANC(koneksi, noRawat, rawLab);

                // Hemoglobin (LOINC: 718-7, Hemoglobin [Mass/volume] in Blood)
                if (labResult.hb != null && labResult.hb > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "718-7", "Hemoglobin [Mass/volume] in Blood", "Kadar Hemoglobin (Hb)", tglIso, "quantity", labResult.hb, "g/dL")) {
                        sentObsPasien++;
                    }
                }

                // Protein Urin (LOINC: 2888-6, Protein [Presence] in Urine by Test strip)
                if (labResult.proteinUrin != null && !labResult.proteinUrin.isEmpty()) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "2888-6", "Protein [Presence] in Urine by Test strip", "Protein Urin", tglIso, "string", labResult.proteinUrin, "")) {
                        sentObsPasien++;
                    }
                }

                // Glukosa Urin (LOINC: 5792-7, Glucose [Mass/volume] in Urine by Test strip)
                if (labResult.glukosaUrin != null && !labResult.glukosaUrin.isEmpty()) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "5792-7", "Glucose [Mass/volume] in Urine by Test strip", "Glukosa Urin", tglIso, "string", labResult.glukosaUrin, "")) {
                        sentObsPasien++;
                    }
                }

                // Glukosa Darah (LOINC: 2345-7, Glucose [Mass/volume] in Serum or Plasma)
                if (labResult.glukosaDarah != null && labResult.glukosaDarah > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "2345-7", "Glucose [Mass/volume] in Serum or Plasma", "Glukosa Darah", tglIso, "quantity", labResult.glukosaDarah, "mg/dL")) {
                        sentObsPasien++;
                    }
                }

                // HBsAg (LOINC: 5196-1, Hepatitis B surface Ag [Presence] in Serum or Plasma)
                if (labResult.hbsag != null && !labResult.hbsag.isEmpty()) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "5196-1", "Hepatitis B surface Ag [Presence] in Serum or Plasma", "HBsAg (Hepatitis B)", tglIso, "string", labResult.hbsag, "")) {
                        sentObsPasien++;
                    }
                }

                // Anti HIV (LOINC: 56888-1, HIV 1 and 2 antibody screen [Interpretation] in Serum or Plasma)
                if (labResult.hiv != null && !labResult.hiv.isEmpty()) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "56888-1", "HIV 1 and 2 antibody screen [Interpretation] in Serum or Plasma", "Skrining HIV", tglIso, "string", labResult.hiv, "")) {
                        sentObsPasien++;
                    }
                }

                // Sifilis / VDRL (LOINC: 31148-6, Treponema pallidum Ab [Presence] in Serum or Plasma by Rapid test)
                if (labResult.sifilis != null && !labResult.sifilis.isEmpty()) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "laboratory", "31148-6", "Treponema pallidum Ab [Presence] in Serum or Plasma by Rapid test", "Skrining Sifilis", tglIso, "string", labResult.sifilis, "")) {
                        sentObsPasien++;
                    }
                }

                // ==================== B. PEMERIKSAAN FISIK (Folder B. Pemeriksaan Fisik SATUSEHAT) ====================
                String rawFisik = getVal(r, COL_RAW_FISIK);
                JsonNode fisikNode = null;
                if (!rawFisik.isEmpty() && !rawFisik.equals("{}")) {
                    try {
                        fisikNode = mapper.readTree(rawFisik);
                    } catch (Exception ignored) {}
                }

                // 1. Keadaan Umum (LOINC: 10210-3, Physical findings of General status Narrative)
                String keadaanUmum = "";
                if (fisikNode != null) {
                    keadaanUmum = rangkumTemuanFisikDokter(fisikNode);
                }
                if (keadaanUmum.isEmpty()) {
                    keadaanUmum = "Baik";
                }
                if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "exam", "10210-3", "Physical findings of General status Narrative", "Keadaan Umum", tglIso, "string", keadaanUmum, "")) {
                    sentObsPasien++;
                }

                // 2. Tingkat Kesadaran (SNOMED: 1104441000000107, ACVPU scale score)
                String kesadaranStr = (fisikNode != null && fisikNode.hasNonNull("kesadaran")) ? fisikNode.path("kesadaran").asText().trim() : "Compos Mentis";
                if (kesadaranStr.isEmpty()) kesadaranStr = "Compos Mentis";
                String acvpuVal = mapKesadaranACVPU(kesadaranStr);
                if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "vital-signs", "http://snomed.info/sct", "1104441000000107", "ACVPU (Alert Confusion Voice Pain Unresponsive) scale score",
                    "Tingkat Kesadaran (ACVPU)", tglIso, "concept-text", acvpuVal, "")) {
                    sentObsPasien++;
                }

                // 3. Glasgow Coma Scale / GCS Total (LOINC: 9269-2, Glasgow coma score total)
                Integer gcsVal = null;
                if (fisikNode != null && fisikNode.hasNonNull("gcs")) {
                    gcsVal = parseGcsTotal(fisikNode.path("gcs").asText().trim());
                }
                if (gcsVal == null && "Alert".equalsIgnoreCase(acvpuVal)) {
                    gcsVal = 15;
                }
                if (gcsVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "9269-2", "Glasgow coma score total", "Glasgow Coma Scale (GCS)", tglIso, "quantity", gcsVal, "{score}")) {
                        sentObsPasien++;
                    }
                }

                // 4. Saturasi Oksigen / SpO2 (LOINC: 59408-5, Oxygen saturation in Arterial blood by Pulse oximetry)
                Double spoVal = null;
                if (fisikNode != null && fisikNode.hasNonNull("spo")) {
                    spoVal = parseNumeric(fisikNode.path("spo").asText().replace("%", "").trim());
                }
                if (spoVal != null && spoVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "59408-5", "Oxygen saturation in Arterial blood by Pulse oximetry", "Saturasi Oksigen (SpO2)", tglIso, "quantity", spoVal, "%")) {
                        sentObsPasien++;
                    }
                }

                // 5 & 6. Tekanan Darah Ibu: Sistolik & Diastolik (LOINC: 8480-6 & 8462-4)
                Double[] tensiVal = parseTensi(getVal(r, COL_TD));
                if (tensiVal != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "8480-6", "Systolic blood pressure", "Tekanan Darah Sistolik", tglIso, "quantity", tensiVal[0], "mm[Hg]")) {
                        sentObsPasien++;
                    }
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "8462-4", "Diastolic blood pressure", "Tekanan Darah Diastolik", tglIso, "quantity", tensiVal[1], "mm[Hg]")) {
                        sentObsPasien++;
                    }
                }

                // 7. Denyut Nadi Ibu (LOINC: 8867-4, Heart rate)
                Double nadiVal = parseNumeric(getVal(r, COL_NADI));
                if (nadiVal != null && nadiVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "8867-4", "Heart rate", "Denyut Nadi Ibu", tglIso, "quantity", nadiVal, "/min")) {
                        sentObsPasien++;
                    }
                }

                // 8. Suhu Tubuh Ibu (LOINC: 8310-5, Body temperature)
                Double suhuVal = parseNumeric(getVal(r, COL_SUHU));
                if (suhuVal != null && suhuVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "8310-5", "Body temperature", "Suhu Tubuh Ibu", tglIso, "quantity", suhuVal, "Cel")) {
                        sentObsPasien++;
                    }
                }

                // 9. Laju Pernapasan / Respirasi Ibu (LOINC: 9279-1, Respiratory rate)
                Double rrVal = parseNumeric(getVal(r, COL_RR));
                if (rrVal != null && rrVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "9279-1", "Respiratory rate", "Laju Pernapasan Ibu", tglIso, "quantity", rrVal, "/min")) {
                        sentObsPasien++;
                    }
                }

                // 10. Berat Badan Ibu (LOINC: 29463-7, Body weight)
                Double bbVal = parseNumeric(getVal(r, COL_BB));
                if (bbVal != null && bbVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "29463-7", "Body weight", "Berat Badan Ibu", tglIso, "quantity", bbVal, "kg")) {
                        sentObsPasien++;
                    }
                }

                // 11. Tinggi Badan Ibu (LOINC: 8302-2, Body height)
                Double tbVal = parseNumeric(getVal(r, COL_TB));
                if (tbVal != null && tbVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "8302-2", "Body height", "Tinggi Badan Ibu", tglIso, "quantity", tbVal, "cm")) {
                        sentObsPasien++;
                    }
                }

                // 12. Lingkar Lengan Atas (LiLA) (LOINC: 56072-2, Circumference Mid upper arm)
                Double lilaVal = parseNumeric(getVal(r, COL_LILA));
                if (lilaVal != null && lilaVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "56072-2", "Circumference Mid upper arm", "Lingkar Lengan Atas (LiLA)", tglIso, "quantity", lilaVal, "cm")) {
                        sentObsPasien++;
                    }
                }

                // 13. Indeks Massa Tubuh (IMT / BMI) (LOINC: 39156-5, Body mass index [Ratio])
                Double bmiVal = parseNumeric(getVal(r, COL_IMT));
                if (bmiVal != null && bmiVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "vital-signs", "39156-5", "Body mass index [Ratio]", "Indeks Massa Tubuh (IMT)", tglIso, "quantity", bmiVal, "kg/m2")) {
                        sentObsPasien++;
                    }
                }

                // 14. Status Gizi Ibu Hamil / Skrining KEK (LOINC: 89279-4 / SNOMED CT)
                String statusGiziConcept = mapStatusGizi(lilaVal, bmiVal);
                if (statusGiziConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "89279-4", "Nutritional status", "Status Gizi Ibu", tglIso, "concept", statusGiziConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // ==================== C. PEMERIKSAAN JANIN (Folder C. Pemeriksaan Janin SATUSEHAT) ====================

                // 15. Tinggi Fundus Uteri (TFU) (LOINC: 11881-0, Uterus Fundal height Tape measure)
                Double tfuVal = parseNumeric(getVal(r, COL_TFU));
                if (tfuVal != null && tfuVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11881-0", "Uterus Fundal height Tape measure", "Tinggi Fundus Uteri", tglIso, "quantity", tfuVal, "cm")) {
                        sentObsPasien++;
                    }
                }

                // 16. TBJ (LOINC: 11727-5, Estimated weight of fetus)
                Double tbjVal = parseNumeric(getVal(r, COL_TBJ));
                if (tbjVal != null && tbjVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11727-5", "Estimated weight of fetus", "Taksiran Berat Janin", tglIso, "quantity", tbjVal, "g")) {
                        sentObsPasien++;
                    }
                }

                // 17. Denyut Jantung Janin (DJJ) (LOINC: 55283-6, Fetal Heart rate)
                Double djjVal = parseNumeric(getVal(r, COL_DJJ));
                if (djjVal != null && djjVal > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "55283-6", "Fetal Heart rate", "Denyut Jantung Janin", tglIso, "quantity", djjVal, "/min")) {
                        sentObsPasien++;
                    }
                }

                // 18. Irama Denyut Jantung Janin (LOINC: 44967-8, Fetal Heart rate rhythm)
                String ketDjjRaw = getVal(r, COL_KET_DJJ);
                String iramaConcept = mapIramaDJJ(ketDjjRaw, djjVal);
                if (iramaConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "44967-8", "Fetal Heart rate rhythm", "Irama Denyut Jantung Janin", tglIso, "concept", iramaConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 19. Presentasi Janin (LOINC: 11876-0, Fetal presentation by palpation)
                String presRaw = getVal(r, COL_PRESENTASI);
                String letakRaw = getVal(r, COL_LETAK);
                String presConcept = mapPresentasiJanin(presRaw, letakRaw);
                if (presConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11876-0", "Fetal presentation by palpation", "Presentasi Janin", tglIso, "concept", presConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 20. Letak / Posisi Janin (LOINC: 11878-6, Fetal position)
                String letakConcept = mapLetakJanin(letakRaw);
                if (letakConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "11878-6", "Fetal position", "Letak Janin", tglIso, "concept", letakConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 21. Penurunan Bagian Terbawah / Hodge / Station (LOINC: 56834-5, Fetal station by palpation)
                String penRaw = getVal(r, COL_PENURUNAN);
                String penConcept = mapPenurunanKepala(penRaw);
                if (penConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "56834-5", "Fetal station by palpation", "Penurunan Kepala Janin", tglIso, "concept", penConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // 22. Jumlah Janin (LOINC: 55281-0, Number of fetuses)
                Integer jmlJanin = mapJumlahJanin(getVal(r, COL_JML_JANIN));
                if (jmlJanin != null && jmlJanin > 0) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "55281-0", "Number of fetuses", "Jumlah Janin", tglIso, "integer", jmlJanin, "")) {
                        sentObsPasien++;
                    }
                }

                // 23. Gerakan Janin (LOINC: 55282-8, Fetal body movement)
                String gerakConcept = mapGerakJanin(djjVal, ketDjjRaw);
                if (gerakConcept != null) {
                    if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                        "exam", "55282-8", "Fetal body movement", "Gerakan Janin", tglIso, "concept", gerakConcept, "")) {
                        sentObsPasien++;
                    }
                }

                // ==================== E. RIWAYAT PENYAKIT & RISIKO ANC (Folder E. Riwayat Penyakit & Resiko) ====================
                String rawRpd = getVal(r, COL_RAW_RPD);
                String rawRps = getVal(r, COL_RAW_RPS);
                String rawRPK = getVal(r, COL_RAW_RPK);
                String rawKomp = getVal(r, COL_RAW_KOMP);
                String rawAlergi = getVal(r, COL_RAW_ALERGI);
                String rawDiag = getVal(r, COL_RAW_DIAG);
                String rawGinek = getVal(r, COL_RAW_GINEK);

                List<ANCConditionItem> conditionList = ekstrakRiwayatPenyakitANC(
                    koneksi, noRawat, rawRpd, rawRps, rawRPK, rawAlergi, rawKomp, rawDiag, rawGinek
                );

                for (ANCConditionItem condItem : conditionList) {
                    if (kirimConditionANCItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, nmPasien, idPraktisi, condItem, tglIso)) {
                        sentCondPasien++;
                    }
                }

                // ==================== F. PLAYBOOK ANC 2026 (Buku KIA & Risiko Bayi Prematur) ====================
                sentObsPasien += kirimPlaybookANC2026(
                    noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, tglIso,
                    rawRps + " " + rawKomp + " " + rawDiag + " " + rawGinek
                );

                // ==================== G. COMPOSITION RME KANDUNGAN & KEBIDANAN ====================
                String adaKep = getVal(r, COL_ADA_KEP);
                String adaMedis = getVal(r, COL_ADA_MEDIS);
                String rawTata = getVal(r, COL_RAW_TATA);
                int sentCompPasien = kirimCompositionANC(
                    noRawat, statusLanjut, idEncounter, idpasien, nmPasien, idPraktisi,
                    nipPetugas, kdDokter, tglIso, "1".equals(adaKep), "1".equals(adaMedis),
                    keadaanUmum, rawRps, rawDiag, rawTata
                );

                int jmlObsTotal = Sequel.cariInteger("select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')!=''", noRawat);
                int jmlCondTotal = Sequel.cariInteger("select count(distinct kode_snomed) from satu_sehat_condition_anc where no_rawat=? and ifnull(id_condition,'')!=''", noRawat);
                String[] compInfoBaru = ambilRingkasanComposition(noRawat);
                int jmlCompTotal = Integer.parseInt(compInfoBaru[0]);

                int totalSentPasien = sentObsPasien + sentCondPasien + sentCompPasien;
                if (totalSentPasien > 0 || jmlCompTotal > 0) {
                    if (totalSentPasien > 0) {
                        suksesPasien++;
                    }
                    totalObsKirim += sentObsPasien;
                    totalCondKirim += sentCondPasien;
                    totalCompKirim += sentCompPasien;
                    final int rowIdx = r;
                    final String statusBaru = formatStatusKirimANC(jmlObsTotal, jmlCondTotal, jmlCompTotal);
                    final String idCompBaru = compInfoBaru[1];
                    SwingUtilities.invokeLater(() -> {
                        if (rowIdx < tabMode.getRowCount()) {
                            tabMode.setValueAt(statusBaru, rowIdx, COL_STATUS_KIRIM);
                            tabMode.setValueAt(idCompBaru, rowIdx, COL_ID_COMPOSITION);
                            tabMode.setValueAt(false, rowIdx, COL_PILIH);
                        }
                    });
                }
            } catch (Exception ePerPasien) {
                System.out.println("Error memproses pengiriman ANC baris " + r + ": " + ePerPasien);
                ePerPasien.printStackTrace();
            }
        }

        final int finalSukses = suksesPasien;
        final int finalObs = totalObsKirim;
        final int finalCond = totalCondKirim;
        final int finalComp = totalCompKirim;
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(internalFrame1,
                "Pengiriman Antenatal Care (ANC) & Composition RME Kandungan SATUSEHAT Selesai:\n" +
                "• Kunjungan berhasil diproses : " + finalSukses + " pasien\n" +
                "• Observasi Klinis, Fisik & Janin: " + finalObs + " parameter\n" +
                "• Riwayat Penyakit & Risiko   : " + finalCond + " kondisi\n" +
                "• Dokumen Composition RME     : " + finalComp + " dokumen\n\n" +
                "Mencakup Standar SATUSEHAT ANC & Composition RME Kandungan/Kebidanan:\n" +
                "- Folder A-E: Obstetri, Lab ANC, Fisik/TTV, Pemeriksaan Janin, Riwayat & Risiko\n" +
                "- Composition RME: Awal Keperawatan Kebidanan & Awal Medis Kandungan (Ralan/Ranap)\n\n" +
                "Data tersimpan pada: satu_sehat_observation_anc, satu_sehat_condition_anc & satu_sehat_composition_anc.",
                "Status Pengiriman ANC & Composition SATUSEHAT", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private boolean kirimObservationItem(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                         String idEncounter, String idpasien, String idPraktisi,
                                         String kodeLoinc, String displayLoinc, String namaPemeriksaan,
                                         String tglIso, String tipeValue, Object val, String unit) {
        return kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
            "exam", "http://loinc.org", kodeLoinc, displayLoinc, namaPemeriksaan, tglIso, tipeValue, val, unit);
    }

    private boolean kirimObservationItem(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                         String idEncounter, String idpasien, String idPraktisi,
                                         String categoryCode, String kodeLoinc, String displayLoinc, String namaPemeriksaan,
                                         String tglIso, String tipeValue, Object val, String unit) {
        return kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
            categoryCode, "http://loinc.org", kodeLoinc, displayLoinc, namaPemeriksaan, tglIso, tipeValue, val, unit);
    }

    private boolean kirimObservationItem(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                         String idEncounter, String idpasien, String idPraktisi,
                                         String categoryCode, String codeSystem, String kodeLoinc, String displayLoinc, String namaPemeriksaan,
                                         String tglIso, String tipeValue, Object val, String unit) {
        if (val == null) return false;

        // Cek apakah sudah terkirim sebelumnya
        String existingId = Sequel.cariIsi(
            "select id_observation from satu_sehat_observation_anc where no_rawat=? and kode_loinc=? and ifnull(id_observation,'')!='' limit 1",
            noRawat, kodeLoinc
        );
        if (existingId != null && !existingId.trim().isEmpty()) {
            return true;
        }

        try {
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String valueJson = "";
            if ("integer".equalsIgnoreCase(tipeValue)) {
                valueJson = "\"valueInteger\": " + val;
            } else if ("quantity".equalsIgnoreCase(tipeValue)) {
                valueJson = "\"valueQuantity\": {\"value\": " + val + ", \"unit\": \"" + unit + "\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"" + unit + "\"}";
            } else if ("dateTime".equalsIgnoreCase(tipeValue)) {
                String valDt = val.toString().trim();
                if (valDt.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                    valDt = valDt + "T00:00:00+07:00";
                } else if (valDt.matches("^\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}$")) {
                    valDt = valDt.replace(" ", "T") + "+07:00";
                } else if (valDt.matches("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")) {
                    valDt = valDt + "+07:00";
                }
                valueJson = "\"valueDateTime\": \"" + valDt + "\"";
            } else if ("boolean".equalsIgnoreCase(tipeValue)) {
                valueJson = "\"valueBoolean\": " + val;
            } else if ("concept".equalsIgnoreCase(tipeValue)) {
                String[] parts = val.toString().split(":");
                String cCode = parts[0];
                String cDisp = parts.length > 1 ? parts[1] : parts[0];
                valueJson = "\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"" + cCode + "\", \"display\": \"" + cDisp + "\"}]}";
            } else if ("concept-kemkes".equalsIgnoreCase(tipeValue)) {
                String[] parts = val.toString().split(":", 2);
                String cCode = parts[0];
                String cDisp = parts.length > 1 ? parts[1] : parts[0];
                valueJson = "\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"" + cCode + "\", \"display\": \"" + escapeJson(cDisp) + "\"}]}";
            } else if ("concept-text".equalsIgnoreCase(tipeValue)) {
                valueJson = "\"valueCodeableConcept\": {\"text\": \"" + escapeJson(String.valueOf(val)) + "\"}";
            } else {
                valueJson = "\"valueString\": \"" + escapeJson(String.valueOf(val)) + "\"";
            }

            String catCode = (categoryCode != null && !categoryCode.trim().isEmpty()) ? categoryCode.trim() : "exam";
            String catDisplay = "Exam";
            if ("vital-signs".equalsIgnoreCase(catCode)) {
                catDisplay = "Vital Signs";
            } else if ("laboratory".equalsIgnoreCase(catCode)) {
                catDisplay = "Laboratory";
            } else if ("survey".equalsIgnoreCase(catCode)) {
                catDisplay = "Survey";
            }

            String jsonPayload = "{" +
                "\"resourceType\": \"Observation\"," +
                "\"status\": \"final\"," +
                "\"category\": [{" +
                    "\"coding\": [{" +
                        "\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\": \"" + catCode + "\"," +
                        "\"display\": \"" + catDisplay + "\"" +
                    "}]" +
                "}]," +
                "\"code\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"" + codeSystem + "\"," +
                        "\"code\": \"" + kodeLoinc + "\"," +
                        "\"display\": \"" + displayLoinc + "\"" +
                    "}]" +
                "}," +
                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"}," +
                "\"effectiveDateTime\": \"" + tglIso + "\"," +
                "\"issued\": \"" + tglIso + "\"," +
                "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
                valueJson +
            "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseBody);
            String idObs = rootNode.path("id").asText();
            if (idObs != null && !idObs.trim().isEmpty()) {
                simpanObservationANCLokal(noRawat, tglPerawatan, jamRawat, statusLanjut, kodeLoinc, namaPemeriksaan, String.valueOf(val), idObs);
                return true;
            }
        } catch (Exception ex) {
            System.out.println("Error kirim Observation ANC (" + kodeLoinc + " - " + displayLoinc + ") no_rawat " + noRawat + ": " + ex);
            if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Response Error Body: " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
            }
        }
        return false;
    }

    private int kirimPlaybookANC2026(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
            String idEncounter, String idpasien, String idPraktisi, String tglIso, String catatanAwal) {
        int sent = 0;
        StringBuilder sb = new StringBuilder(catatanAwal == null ? "" : catatanAwal);
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select concat_ws(' ', ifnull(penilaian,''), ifnull(rtl,''), ifnull(instruksi,''), ifnull(evaluasi,'')) as ket "
                + "from pemeriksaan_ralan where no_rawat=?")) {
            pst.setString(1, noRawat);
            try (ResultSet rsKet = pst.executeQuery()) {
                while (rsKet.next()) {
                    sb.append(' ').append(rsKet.getString("ket"));
                }
            }
        } catch (Exception ignored) {}
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select concat_ws(' ', ifnull(penilaian,''), ifnull(rtl,''), ifnull(instruksi,''), ifnull(evaluasi,'')) as ket "
                + "from pemeriksaan_ranap where no_rawat=?")) {
            pst.setString(1, noRawat);
            try (ResultSet rsKet = pst.executeQuery()) {
                while (rsKet.next()) {
                    sb.append(' ').append(rsKet.getString("ket"));
                }
            }
        } catch (Exception ignored) {}
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select concat_ws(' ', ifnull(masalah,''), ifnull(rencana,'')) as ket "
                + "from penilaian_awal_keperawatan_kebidanan where no_rawat=?")) {
            pst.setString(1, noRawat);
            try (ResultSet rsKet = pst.executeQuery()) {
                while (rsKet.next()) {
                    sb.append(' ').append(rsKet.getString("ket"));
                }
            }
        } catch (Exception ignored) {}

        String gab = sb.toString().toLowerCase();

        // 11. Pemberian Buku KIA (TK000262, Observation.valueBoolean)
        Boolean bukuKia = null;
        if (gab.contains("tidak diberi buku kia") || gab.contains("tidak diberikan buku kia") || gab.contains("belum punya buku kia") || gab.contains("tanpa buku kia")) {
            bukuKia = Boolean.FALSE;
        } else if (gab.contains("buku kia") || gab.contains("diberi kia") || gab.contains("punya kia") || gab.contains("bawa kia")) {
            bukuKia = Boolean.TRUE;
        }
        if (bukuKia != null) {
            if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "survey", "http://terminology.kemkes.go.id", "TK000262", "Pemberian Buku KIA",
                    "Pemberian Buku KIA", tglIso, "boolean", bukuKia, "")) {
                sent++;
            }
        }

        // 12. Ibu Hamil Berisiko Mempunyai Bayi Prematur (TK000366 -> TK000367 / TK000368)
        boolean adaKortikosteroid = gab.contains("dexamethasone") || gab.contains("deksametason")
                || gab.contains("betamethasone") || gab.contains("betametason") || gab.contains("kortikosteroid");
        if (!adaKortikosteroid) {
            try (PreparedStatement pst = koneksi.prepareStatement(
                    "select 1 from detail_pemberian_obat d inner join databarang b on b.kode_brng=d.kode_brng "
                    + "where d.no_rawat=? and (lower(b.nama_brng) like '%dexamethason%' or lower(b.nama_brng) like '%deksametason%' "
                    + "or lower(b.nama_brng) like '%betamethason%' or lower(b.nama_brng) like '%betametason%') limit 1")) {
                pst.setString(1, noRawat);
                try (ResultSet rsOb = pst.executeQuery()) {
                    if (rsOb.next()) adaKortikosteroid = true;
                }
            } catch (Exception ignored) {}
        }
        boolean risikoPrematur = adaKortikosteroid || gab.contains("prematur") || gab.contains("partus prematurus")
                || gab.contains("ppi") || gab.contains("o60") || gab.contains("kpd") || gab.contains("ketuban pecah dini");
        if (risikoPrematur) {
            boolean tidakDiberikan = !adaKortikosteroid || gab.contains("tidak diberikan antenatal kortikosteroid") || gab.contains("tanpa kortikosteroid");
            String valCode = tidakDiberikan
                    ? "TK000368:Tidak diberikan antenatal kortikosteroid"
                    : "TK000367:Diberikan antenatal kortikosteroid";
            if (kirimObservationItem(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "survey", "http://terminology.kemkes.go.id", "TK000366", "Ibu Hamil berisiko mempunyai bayi prematur",
                    "Ibu Hamil Berisiko Bayi Prematur", tglIso, "concept-kemkes", valCode, "")) {
                sent++;
            }
        }
        return sent;
    }

    // ==================== HELPER COMPOSITION RME KANDUNGAN & KEBIDANAN ====================

    private String formatStatusKirimANC(int jmlObs, int jmlCond, int jmlComp) {
        if (jmlObs == 0 && jmlCond == 0 && jmlComp == 0) {
            return "Belum Terkirim";
        }
        return "Terkirim (" + jmlObs + " Obs, " + jmlCond + " Cond, " + jmlComp + " Comp)";
    }

    private String[] ambilRingkasanComposition(String noRawat) {
        int count = 0;
        StringBuilder ids = new StringBuilder();
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select jenis_dokumen, id_composition from satu_sehat_composition_anc where no_rawat=? and ifnull(id_composition,'')!='' order by jenis_dokumen")) {
            pst.setString(1, noRawat);
            try (ResultSet rsc = pst.executeQuery()) {
                while (rsc.next()) {
                    count++;
                    if (ids.length() > 0) ids.append(" | ");
                    String jns = rsc.getString("jenis_dokumen");
                    String tag = jns != null && jns.startsWith("MEDIS") ? "Medis:" : "Kep:";
                    ids.append(tag).append(rsc.getString("id_composition"));
                }
            }
        } catch (Exception ignored) {}
        return new String[]{String.valueOf(count), ids.toString()};
    }

    private int kirimCompositionANC(
            String noRawat, String statusLanjut, String idEncounter, String idpasien, String nmPasien,
            String idPraktisiDokter, String nipPetugas, String kdDokter, String tglIso,
            boolean adaKep, boolean adaMedis, String keadaanUmum, String rawRps, String rawDiag, String rawTata) {
        int sent = 0;
        boolean isRanap = "Ranap".equalsIgnoreCase(statusLanjut);
        Map<String, String> obsByLoinc = muatObservationANCMap(noRawat);
        List<String> condIds = muatConditionANCList(noRawat);
        String sectionsJson = buildCompositionSectionsJson(obsByLoinc, condIds, keadaanUmum, rawRps, rawDiag, rawTata);
        if (sectionsJson.isEmpty()) {
            return 0;
        }

        if (adaKep) {
            String idAuthorKep = resolvePraktisiIhs(nipPetugas, idPraktisiDokter);
            String jenisKep = isRanap ? "KEP_KANDUNGAN_RANAP" : "KEP_KANDUNGAN_RALAN";
            String titleKep = isRanap ? "Penilaian Awal Keperawatan Rawat Inap Kandungan" : "Penilaian Awal Keperawatan Rawat Jalan Kandungan";
            if (kirimSatuCompositionDokumen(noRawat, isRanap, "KEPERAWATAN", jenisKep, "34746-8", "Nursing Note", titleKep,
                    idEncounter, idpasien, nmPasien, idAuthorKep, tglIso, sectionsJson)) {
                sent++;
            }
        }

        if (adaMedis) {
            String idAuthorMedis = resolvePraktisiIhs(kdDokter, idPraktisiDokter);
            String jenisMedis = isRanap ? "MEDIS_KANDUNGAN_RANAP" : "MEDIS_KANDUNGAN_RALAN";
            String loincCode = isRanap ? "47039-3" : "34108-1";
            String loincDisp = isRanap ? "Inpatient Admission history and physical note" : "Outpatient Note";
            String titleMedis = isRanap ? "Penilaian Awal Medis Rawat Inap Kandungan" : "Penilaian Awal Medis Rawat Jalan Kandungan";
            if (kirimSatuCompositionDokumen(noRawat, isRanap, "MEDIS", jenisMedis, loincCode, loincDisp, titleMedis,
                    idEncounter, idpasien, nmPasien, idAuthorMedis, tglIso, sectionsJson)) {
                sent++;
            }
        }
        return sent;
    }

    private String resolvePraktisiIhs(String nikPegawai, String fallbackId) {
        if (nikPegawai != null && !nikPegawai.trim().isEmpty()) {
            String ktp = Sequel.cariIsi("select no_ktp from pegawai where nik=?", nikPegawai.trim());
            if (ktp == null || ktp.trim().isEmpty()) {
                ktp = Sequel.cariIsi("select no_ktp from petugas where nip=?", nikPegawai.trim());
            }
            if (ktp != null && !ktp.trim().isEmpty()) {
                String id = cekViaSatuSehat.tampilIDParktisi(ktp.trim());
                if (id != null && !id.trim().isEmpty()) {
                    return id.trim();
                }
            }
        }
        return fallbackId;
    }

    private Map<String, String> muatObservationANCMap(String noRawat) {
        Map<String, String> map = new LinkedHashMap<>();
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select kode_loinc, id_observation from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')!=''")) {
            pst.setString(1, noRawat);
            try (ResultSet rso = pst.executeQuery()) {
                while (rso.next()) {
                    map.put(rso.getString("kode_loinc"), rso.getString("id_observation"));
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    private List<String> muatConditionANCList(String noRawat) {
        List<String> list = new ArrayList<>();
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select distinct id_condition from satu_sehat_condition_anc where no_rawat=? and ifnull(id_condition,'')!=''")) {
            pst.setString(1, noRawat);
            try (ResultSet rsc = pst.executeQuery()) {
                while (rsc.next()) {
                    list.add(rsc.getString("id_condition"));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    private String buildSectionEntries(Map<String, String> obsMap, String[] loincs) {
        StringBuilder sb = new StringBuilder();
        for (String code : loincs) {
            String id = obsMap.get(code);
            if (id != null && !id.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(",");
                sb.append("{\"reference\":\"Observation/").append(escapeJson(id.trim())).append("\"}");
            }
        }
        return sb.toString();
    }

    private String buildCompositionSectionsJson(
            Map<String, String> obsMap, List<String> condIds,
            String keadaanUmum, String rawRps, String rawDiag, String rawTata) {
        StringBuilder sec = new StringBuilder();

        String ttvEntries = buildSectionEntries(obsMap, new String[]{
            "8480-6", "8462-4", "8867-4", "8310-5", "9279-1", "29463-7", "8302-2", "39156-5", "59408-5", "9269-2", "1104441000000107"
        });
        if (!ttvEntries.isEmpty()) {
            sec.append("{\"title\":\"Tanda Vital\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"8716-3\",\"display\":\"Vital signs\"}]},\"entry\":[").append(ttvEntries).append("]}");
        }

        String obsEntries = buildSectionEntries(obsMap, new String[]{
            "11996-6", "11977-6", "11612-9", "11638-4", "8665-2", "11884-4", "11778-8", "82810-3", "32419-4", "56072-2", "89279-4", "TK000262", "TK000366"
        });
        if (!obsEntries.isEmpty()) {
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Status Obstetri & Antenatal\",\"entry\":[").append(obsEntries).append("]}");
        }

        String fisikEntries = buildSectionEntries(obsMap, new String[]{"10210-3"});
        if (!fisikEntries.isEmpty()) {
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Pemeriksaan Fisik\",\"entry\":[").append(fisikEntries).append("]}");
        }

        String janinEntries = buildSectionEntries(obsMap, new String[]{
            "11881-0", "11727-5", "55283-6", "44967-8", "11876-0", "11878-6", "56834-5", "55281-0", "55282-8"
        });
        if (!janinEntries.isEmpty()) {
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Pemeriksaan Janin\",\"entry\":[").append(janinEntries).append("]}");
        }

        String labEntries = buildSectionEntries(obsMap, new String[]{
            "883-9", "718-7", "2888-6", "5792-7", "2345-7", "5196-1", "56888-1", "31148-6"
        });
        if (!labEntries.isEmpty()) {
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Pemeriksaan Laboratorium ANC\",\"entry\":[").append(labEntries).append("]}");
        }

        if (!condIds.isEmpty()) {
            StringBuilder condEntries = new StringBuilder();
            for (String cid : condIds) {
                if (condEntries.length() > 0) condEntries.append(",");
                condEntries.append("{\"reference\":\"Condition/").append(escapeJson(cid.trim())).append("\"}");
            }
            if (sec.length() > 0) sec.append(",");
            sec.append("{\"title\":\"Diagnosa & Riwayat Penyakit\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11450-4\",\"display\":\"Problem list - Reported\"}]},\"entry\":[").append(condEntries).append("]}");
        }

        String tataText = (rawTata != null ? rawTata.trim() : "");
        if (!tataText.isEmpty() && !"-".equals(tataText)) {
            if (sec.length() > 0) sec.append(",");
            String cleanDiv = escapeJson(tataText.replace("<", "&lt;").replace(">", "&gt;"));
            sec.append("{\"title\":\"Rencana & Tata Laksana\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]},\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(cleanDiv).append("</div>\"}}");
        }

        if (sec.length() == 0) {
            String narasi = "Keluhan/RPS: " + (rawRps != null ? rawRps : "-") + " | Keadaan: " + (keadaanUmum != null ? keadaanUmum : "-") + " | Diagnosis: " + (rawDiag != null ? rawDiag : "-");
            String cleanDiv = escapeJson(narasi.replace("<", "&lt;").replace(">", "&gt;"));
            sec.append("{\"title\":\"Ringkasan Klinis Kandungan\",\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(cleanDiv).append("</div>\"}}");
        }
        return sec.toString();
    }

    private boolean kirimSatuCompositionDokumen(
            String noRawat, boolean isRanap, String jenisRanap, String jenisDokumen,
            String loincCode, String loincDisp, String title,
            String idEncounter, String idpasien, String nmPasien, String idAuthor,
            String tglIso, String sectionsJson) {
        String existingId = Sequel.cariIsi(
            "select id_composition from satu_sehat_composition_anc where no_rawat=? and jenis_dokumen=? and ifnull(id_composition,'')!='' limit 1",
            noRawat, jenisDokumen
        );
        if (existingId != null && !existingId.trim().isEmpty()) {
            return false;
        }
        if (isRanap) {
            try {
                String existingRanap = Sequel.cariIsi(
                    "select id_composition from satu_sehat_composition_awal_ranap where no_rawat=? and jenis_pengkajian=? and ifnull(id_composition,'')!='' limit 1",
                    noRawat, jenisRanap
                );
                if (existingRanap != null && !existingRanap.trim().isEmpty()) {
                    simpanCompositionANCLokal(noRawat, jenisDokumen, existingRanap.trim(), title, loincCode);
                    return false;
                }
            } catch (Exception ignored) {}
        }

        try {
            String orgId = "";
            try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception ignored) {}

            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            StringBuilder payload = new StringBuilder();
            payload.append("{\"resourceType\":\"Composition\",");
            if (orgId != null && !orgId.trim().isEmpty()) {
                payload.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(escapeJson(orgId.trim()))
                       .append("\",\"value\":\"").append(escapeJson(noRawat + "-" + jenisDokumen)).append("\"},");
            }
            payload.append("\"status\":\"final\",")
                   .append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"").append(loincCode).append("\",\"display\":\"").append(escapeJson(loincDisp)).append("\"}]},")
                   .append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],")
                   .append("\"subject\":{\"reference\":\"Patient/").append(escapeJson(idpasien)).append("\",\"display\":\"").append(escapeJson(nmPasien)).append("\"},")
                   .append("\"encounter\":{\"reference\":\"Encounter/").append(escapeJson(idEncounter)).append("\"},")
                   .append("\"date\":\"").append(tglIso).append("\",")
                   .append("\"author\":[{\"reference\":\"Practitioner/").append(escapeJson(idAuthor)).append("\"}],")
                   .append("\"title\":\"").append(escapeJson(title)).append("\",");
            if (orgId != null && !orgId.trim().isEmpty()) {
                payload.append("\"custodian\":{\"reference\":\"Organization/").append(escapeJson(orgId.trim())).append("\"},");
            }
            payload.append("\"section\":[").append(sectionsJson).append("]}");

            requestEntity = new HttpEntity(payload.toString(), headers);
            String responseBody = api.getRest().exchange(link + "/Composition", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(responseBody);
            String idComp = rootNode.path("id").asText();
            if (idComp != null && !idComp.trim().isEmpty()) {
                simpanCompositionANCLokal(noRawat, jenisDokumen, idComp.trim(), title, loincCode);
                if (isRanap) {
                    try (PreparedStatement psR = koneksi.prepareStatement(
                            "replace into satu_sehat_composition_awal_ranap (no_rawat,jenis_pengkajian,id_composition,tgl_kirim) values (?,?,?,now())")) {
                        psR.setString(1, noRawat);
                        psR.setString(2, jenisRanap);
                        psR.setString(3, idComp.trim());
                        psR.executeUpdate();
                    } catch (Exception ignored) {}
                }
                if ("MEDIS".equals(jenisRanap)) {
                    try (PreparedStatement psC = koneksi.prepareStatement(
                            "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, coding_system, coding_display, title, tgl_composition, tgl_kirim) " +
                            "values (?,?,'final',?,'http://loinc.org',?,?,now(),now()) on duplicate key update tgl_kirim=now()")) {
                        psC.setString(1, noRawat);
                        psC.setString(2, idComp.trim());
                        psC.setString(3, loincCode);
                        psC.setString(4, loincDisp);
                        psC.setString(5, title);
                        psC.executeUpdate();
                    } catch (Exception ignored) {}
                }
                return true;
            }
        } catch (Exception ex) {
            System.out.println("Error kirim Composition ANC (" + jenisDokumen + ") no_rawat " + noRawat + ": " + ex);
            if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Response Error Body: " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
            }
        }
        return false;
    }

    private void simpanCompositionANCLokal(String noRawat, String jenisDokumen, String idComp, String title, String loincCode) {
        try (PreparedStatement psSimpan = koneksi.prepareStatement(
                "replace into satu_sehat_composition_anc (no_rawat, jenis_dokumen, id_composition, title, coding_code, tgl_kirim) values (?,?,?,?,?,now())")) {
            psSimpan.setString(1, noRawat);
            psSimpan.setString(2, jenisDokumen);
            psSimpan.setString(3, idComp);
            psSimpan.setString(4, title);
            psSimpan.setString(5, loincCode);
            psSimpan.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi simpanCompositionANCLokal: " + e);
        }
    }

    private void simpanObservationANCLokal(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                          String kodeLoinc, String namaPemeriksaan, String nilai, String idObs) {
        try {
            String namaSimpan = namaPemeriksaan != null ? (namaPemeriksaan.length() > 95 ? namaPemeriksaan.substring(0, 95) : namaPemeriksaan) : "";
            String nilaiSimpan = nilai != null ? (nilai.length() > 250 ? nilai.substring(0, 250) : nilai) : "";
            PreparedStatement psSimpan = koneksi.prepareStatement(
                "replace into satu_sehat_observation_anc (no_rawat, tgl_perawatan, jam_rawat, status, kode_loinc, nama_pemeriksaan, nilai, id_observation) values (?,?,?,?,?,?,?,?)"
            );
            try {
                psSimpan.setString(1, noRawat);
                psSimpan.setString(2, tglPerawatan);
                psSimpan.setString(3, jamRawat);
                psSimpan.setString(4, statusLanjut);
                psSimpan.setString(5, kodeLoinc);
                psSimpan.setString(6, namaSimpan);
                psSimpan.setString(7, nilaiSimpan);
                psSimpan.setString(8, idObs);
                psSimpan.executeUpdate();
            } finally {
                psSimpan.close();
            }

            // Opsional sinkronisasi ke tabel monitoring TTV SIMKES jika tabel tersedia
            try {
                if ("8310-5".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvsuhu values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                } else if ("8867-4".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvnadi values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                } else if ("9279-1".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvrespirasi values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                } else if ("8480-6".equals(kodeLoinc) || "35094-2".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvtensi values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                } else if ("8302-2".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvtb values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                } else if ("29463-7".equals(kodeLoinc)) {
                    Sequel.queryu("replace into satu_sehat_observationttvbb values ('" + noRawat + "','" + tglPerawatan + "','" + jamRawat + "','" + statusLanjut + "','" + idObs + "')");
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            System.out.println("Notifikasi simpanObservationANCLokal: " + e);
        }
    }

    // ==================== HELPER PEMERIKSAAN IBU & LABORATORIUM ANC ====================

    public static class ANCLabResult {
        public Double hb = null;            // LOINC 718-7 (g/dL)
        public String proteinUrin = null;   // LOINC 2888-6 / 20454-5
        public String glukosaUrin = null;   // LOINC 5792-7
        public Double glukosaDarah = null;  // LOINC 2345-7 (mg/dL)
        public String hbsag = null;         // LOINC 5196-1
        public String hiv = null;           // LOINC 56888-1
        public String sifilis = null;       // LOINC 31148-6
    }

    private ANCLabResult ekstrakLabANC(Connection conn, String noRawat, String rawLab) {
        ANCLabResult res = new ANCLabResult();
        if (conn != null && noRawat != null && !noRawat.isEmpty()) {
            try {
                PreparedStatement psLab = conn.prepareStatement(
                    "select t.Pemeriksaan, dp.nilai, t.satuan " +
                    "from detail_periksa_lab dp " +
                    "inner join template_laboratorium t on dp.id_template = t.id_template " +
                    "where dp.no_rawat = ?"
                );
                try {
                    psLab.setString(1, noRawat);
                    ResultSet rsLab = psLab.executeQuery();
                    try {
                        while (rsLab.next()) {
                            String namaPem = rsLab.getString("Pemeriksaan").toLowerCase();
                            String nilai = rsLab.getString("nilai");
                            if (nilai == null || nilai.trim().isEmpty()) continue;
                            nilai = nilai.trim();

                            if ((namaPem.contains("hemoglobin") || namaPem.equals("hb")) && res.hb == null) {
                                res.hb = parseNumeric(nilai);
                            } else if ((namaPem.contains("protein") || namaPem.contains("albumin")) && (namaPem.contains("urin") || namaPem.contains("urine")) && res.proteinUrin == null) {
                                res.proteinUrin = nilai;
                            } else if ((namaPem.contains("glukosa") || namaPem.contains("reduksi")) && (namaPem.contains("urin") || namaPem.contains("urine")) && res.glukosaUrin == null) {
                                res.glukosaUrin = nilai;
                            } else if ((namaPem.contains("gds") || namaPem.contains("gula darah sewaktu") || namaPem.contains("glukosa puasa") || namaPem.contains("gdp")) && res.glukosaDarah == null) {
                                res.glukosaDarah = parseNumeric(nilai);
                            } else if (namaPem.contains("hbsag") && res.hbsag == null) {
                                res.hbsag = nilai;
                            } else if (namaPem.contains("hiv") && res.hiv == null) {
                                res.hiv = nilai;
                            } else if ((namaPem.contains("sifilis") || namaPem.contains("syphilis") || namaPem.contains("vdrl") || namaPem.contains("tpha")) && res.sifilis == null) {
                                res.sifilis = nilai;
                            }
                        }
                    } finally {
                        rsLab.close();
                    }
                } finally {
                    psLab.close();
                }
            } catch (Exception ignored) {}
        }

        if (rawLab != null && !rawLab.trim().isEmpty()) {
            String text = rawLab.toLowerCase();
            if (res.hb == null) {
                Matcher mHb = Pattern.compile("(?:hb|hemoglobin)\\s*[:=]?\\s*(\\d+(?:[.,]\\d+)?)").matcher(text);
                if (mHb.find()) {
                    res.hb = parseNumeric(mHb.group(1));
                }
            }
            if (res.proteinUrin == null) {
                if (text.contains("protein urin (+)") || text.contains("protein urine (+)") || text.contains("protein +1") || text.contains("protein (+1)")) {
                    res.proteinUrin = "+1";
                } else if (text.contains("protein +2") || text.contains("protein (+2)")) {
                    res.proteinUrin = "+2";
                } else if (text.contains("protein +3") || text.contains("protein (+3)")) {
                    res.proteinUrin = "+3";
                } else if (text.contains("protein +4") || text.contains("protein (+4)")) {
                    res.proteinUrin = "+4";
                } else if (text.contains("protein urin (-)") || text.contains("protein urine (-)") || text.contains("protein urin negatif") || text.contains("protein urine negatif")) {
                    res.proteinUrin = "Negatif";
                }
            }
            if (res.glukosaUrin == null) {
                if (text.contains("reduksi (+)") || text.contains("glukosa urin (+)") || text.contains("glukosa urine (+)")) {
                    res.glukosaUrin = "Positif";
                } else if (text.contains("reduksi (-)") || text.contains("glukosa urin (-)") || text.contains("glukosa urine (-)") || text.contains("glukosa urin negatif")) {
                    res.glukosaUrin = "Negatif";
                }
            }
            if (res.hbsag == null) {
                if (text.contains("hbsag non") || text.contains("hbsag (-)") || text.contains("hbsag negatif")) {
                    res.hbsag = "Non Reaktif";
                } else if (text.contains("hbsag reaktif") || text.contains("hbsag (+)") || text.contains("hbsag positif")) {
                    res.hbsag = "Reaktif";
                }
            }
            if (res.hiv == null) {
                if (text.contains("hiv non") || text.contains("hiv (-)") || text.contains("hiv negatif")) {
                    res.hiv = "Non Reaktif";
                } else if (text.contains("hiv reaktif") || text.contains("hiv (+)") || text.contains("hiv positif")) {
                    res.hiv = "Reaktif";
                }
            }
            if (res.sifilis == null) {
                if (text.contains("sifilis non") || text.contains("syphilis non") || text.contains("vdrl non") || text.contains("sifilis (-)") || text.contains("vdrl (-)")) {
                    res.sifilis = "Non Reaktif";
                } else if (text.contains("sifilis reaktif") || text.contains("syphilis reaktif") || text.contains("vdrl reaktif") || text.contains("sifilis (+)") || text.contains("vdrl (+)")) {
                    res.sifilis = "Reaktif";
                }
            }
        }
        return res;
    }

    private String mapGolonganDarah(String gol) {
        if (gol == null) return null;
        String g = gol.trim().toUpperCase();
        if (g.startsWith("AB")) {
            return "165743006:Blood group AB";
        } else if (g.startsWith("A")) {
            return "112144000:Blood group A";
        } else if (g.startsWith("B")) {
            return "112149005:Blood group B";
        } else if (g.startsWith("O")) {
            return "58460004:Blood group O";
        }
        return null;
    }

    private String mapTrimester(Double usiaVal) {
        if (usiaVal == null || usiaVal <= 0) return null;
        if (usiaVal <= 13) {
            return "258156002:First trimester";
        } else if (usiaVal <= 27) {
            return "258157006:Second trimester";
        } else {
            return "258158001:Third trimester";
        }
    }

    private String mapStatusGizi(Double lilaVal, Double bmiVal) {
        if (lilaVal != null && lilaVal > 0) {
            if (lilaVal < 23.5) {
                return "248325000:Malnourished";
            } else {
                return "248324001:Normal nutritional state";
            }
        }
        if (bmiVal != null && bmiVal > 0) {
            if (bmiVal < 18.5) {
                return "248325000:Malnourished";
            } else if (bmiVal < 25.0) {
                return "248324001:Normal nutritional state";
            } else if (bmiVal < 30.0) {
                return "238131007:Overweight";
            } else {
                return "414916001:Obesity";
            }
        }
        return null;
    }

    private Double[] parseTensi(String tensi) {
        if (tensi == null) return null;
        Matcher m = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)").matcher(tensi);
        if (m.find()) {
            try {
                double sistole = Double.parseDouble(m.group(1));
                double diastole = Double.parseDouble(m.group(2));
                return new Double[]{sistole, diastole};
            } catch (Exception ignored) {}
        }
        return null;
    }

    private String mapKesadaran(String kesadaran) {
        if (kesadaran == null) return null;
        String s = kesadaran.toLowerCase().trim();
        if (s.isEmpty() || s.equals("-") || s.equalsIgnoreCase("tidak diperiksa")) return null;
        if (s.contains("compos") || s.contains("alert") || s.contains("sadar") || s.contains("cm")) {
            return "248234008:Mentally alert";
        } else if (s.contains("apati")) {
            return "20602000:Indifference";
        } else if (s.contains("somnolen") || s.contains("drowsy") || s.contains("lemah")) {
            return "271782001:Drowsy";
        } else if (s.contains("sopor") || s.contains("stupor")) {
            return "89458003:Stupor";
        } else if (s.contains("koma") || s.contains("coma")) {
            return "371163003:Coma";
        }
        return "248234008:Mentally alert";
    }

    private String mapKesadaranACVPU(String kesadaran) {
        if (kesadaran == null) return "Alert";
        String s = kesadaran.toLowerCase().trim();
        if (s.contains("somnolen") || s.contains("drowsy") || s.contains("apatis") || s.contains("voice")) {
            return "Voice";
        } else if (s.contains("sopor") || s.contains("stupor") || s.contains("pain")) {
            return "Pain";
        } else if (s.contains("koma") || s.contains("coma") || s.contains("unresponsive")) {
            return "Unresponsive";
        }
        return "Alert";
    }

    private String rangkumTemuanFisikDokter(JsonNode fisikNode) {
        if (fisikNode == null) return "";
        StringBuilder sb = new StringBuilder();
        String keadaan = fisikNode.path("keadaan").asText().trim();
        if (!keadaan.isEmpty() && !keadaan.equals("-") && !keadaan.equalsIgnoreCase("Tidak Diperiksa")) {
            sb.append(keadaan);
        }

        String[] organs = {"mata", "tht", "thoraks", "jantung", "paru", "abdomen", "ekstremitas", "genital", "kulit"};
        for (String organ : organs) {
            String val = fisikNode.path(organ).asText().trim();
            if (!val.isEmpty() && !val.equals("-") && !val.equalsIgnoreCase("normal") && 
                !val.equalsIgnoreCase("dbn") && !val.equalsIgnoreCase("tidak ada") && 
                !val.equalsIgnoreCase("tidak diperiksa")) {
                if (sb.length() > 0) sb.append("; ");
                sb.append(organ.toUpperCase()).append(": ").append(val);
            }
        }
        String ket = fisikNode.path("ket_fisik").asText().trim();
        if (!ket.isEmpty() && !ket.equals("-") && !ket.equalsIgnoreCase("tidak ada")) {
            if (sb.length() > 0) sb.append("; Ket: ");
            sb.append(ket);
        }
        return sb.toString().trim();
    }

    private Integer parseGcsTotal(String gcsStr) {
        if (gcsStr == null) return null;
        String s = gcsStr.trim();
        if (s.isEmpty() || s.equals("-") || s.equalsIgnoreCase("tidak diperiksa")) return null;

        Matcher m = Pattern.compile("(?i)E\\s*(\\d+)\\s*V\\s*(\\d+)\\s*M\\s*(\\d+)").matcher(s);
        if (m.find()) {
            try {
                int e = Integer.parseInt(m.group(1));
                int v = Integer.parseInt(m.group(2));
                int gcm = Integer.parseInt(m.group(3));
                int total = e + v + gcm;
                if (total >= 3 && total <= 15) return total;
            } catch (Exception ignored) {}
        }

        Integer direct = parseInteger(s);
        if (direct != null && direct >= 3 && direct <= 15) {
            return direct;
        }

        Matcher numMatcher = Pattern.compile("\\b(\\d{1,2})\\b").matcher(s);
        if (numMatcher.find()) {
            try {
                int val = Integer.parseInt(numMatcher.group(1));
                if (val >= 3 && val <= 15) return val;
            } catch (Exception ignored) {}
        }
        return null;
    }

    // ==================== PENGIRIMAN & PEMETAAN CONDITION ANC (Folder E. Riwayat Penyakit & Resiko) ====================

    public static class ANCConditionItem {
        public String kategori;       // "riwayat_penyakit_dahulu", "riwayat_penyakit_sekarang", "riwayat_penyakit_keluarga", "komplikasi_obstetri", "alergi", "diagnosa_medis", "faktor_risiko"
        public String kodeSnomed;
        public String displaySnomed;
        public String kodeIcd10;
        public String displayIcd10;
        public String namaKondisi;
        public String categoryCode;   // "problem-list-item" or "encounter-diagnosis"

        public ANCConditionItem(String kategori, String kodeSnomed, String displaySnomed, String kodeIcd10, String displayIcd10, String namaKondisi, String categoryCode) {
            this.kategori = (kategori != null ? kategori : "riwayat_penyakit");
            this.kodeSnomed = (kodeSnomed != null ? kodeSnomed : "");
            this.displaySnomed = (displaySnomed != null ? displaySnomed : "");
            this.kodeIcd10 = (kodeIcd10 != null ? kodeIcd10 : "");
            this.displayIcd10 = (displayIcd10 != null ? displayIcd10 : "");
            this.namaKondisi = (namaKondisi != null ? namaKondisi : "");
            this.categoryCode = (categoryCode != null ? categoryCode : "problem-list-item");
        }

        @Override
        public String toString() {
            return "[" + kategori + "] " + namaKondisi + " (SNOMED: " + kodeSnomed + ", ICD-10: " + kodeIcd10 + ")";
        }
    }

    private boolean kirimConditionANCItem(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                          String idEncounter, String idpasien, String nmPasien, String idPraktisi,
                                          ANCConditionItem item, String tglIso) {
        if (item == null) return false;

        // Cek apakah kondisi ini sudah tersimpan dan terkirim sebelumnya (idempoten)
        String existingId = "";
        try {
            PreparedStatement psCek = koneksi.prepareStatement(
                "select id_condition from satu_sehat_condition_anc where no_rawat=? and kategori=? and (kode_snomed=? or (kode_snomed='' and kode_icd10=?)) and ifnull(id_condition,'')!='' limit 1"
            );
            try {
                psCek.setString(1, noRawat);
                psCek.setString(2, item.kategori != null ? item.kategori : "");
                psCek.setString(3, item.kodeSnomed != null ? item.kodeSnomed : "");
                psCek.setString(4, item.kodeIcd10 != null ? item.kodeIcd10 : "");
                ResultSet rsCek = psCek.executeQuery();
                try {
                    if (rsCek.next()) {
                        existingId = rsCek.getString("id_condition");
                    }
                } finally {
                    rsCek.close();
                }
            } finally {
                psCek.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi cek existingId condition ANC: " + e);
        }

        if (existingId != null && !existingId.trim().isEmpty()) {
            return true;
        }

        try {
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String catCode = item.categoryCode != null ? item.categoryCode : "problem-list-item";
            String catDisplay = catCode.equals("encounter-diagnosis") ? "Encounter Diagnosis" : "Problem List Item";

            // Bentuk array coding untuk SNOMED CT dan/atau ICD-10
            StringBuilder codingBuilder = new StringBuilder();
            boolean hasCoding = false;

            if (item.kodeSnomed != null && !item.kodeSnomed.trim().isEmpty()) {
                codingBuilder.append("{" +
                    "\"system\": \"http://snomed.info/sct\"," +
                    "\"code\": \"" + escapeJson(item.kodeSnomed.trim()) + "\"," +
                    "\"display\": \"" + escapeJson(item.displaySnomed != null ? item.displaySnomed.trim() : item.namaKondisi) + "\"" +
                "}");
                hasCoding = true;
            }

            if (item.kodeIcd10 != null && !item.kodeIcd10.trim().isEmpty()) {
                if (hasCoding) codingBuilder.append(",");
                codingBuilder.append("{" +
                    "\"system\": \"http://hl7.org/fhir/sid/icd-10\"," +
                    "\"code\": \"" + escapeJson(item.kodeIcd10.trim()) + "\"," +
                    "\"display\": \"" + escapeJson(item.displayIcd10 != null ? item.displayIcd10.trim() : item.namaKondisi) + "\"" +
                "}");
                hasCoding = true;
            }

            if (!hasCoding) {
                return false;
            }

            String textCondition = item.namaKondisi;
            if (item.kodeIcd10 != null && !item.kodeIcd10.trim().isEmpty()) {
                textCondition += " (" + item.kodeIcd10.trim() + ")";
            }

            StringBuilder jsonBuilder = new StringBuilder();
            jsonBuilder.append("{")
                .append("\"resourceType\": \"Condition\",")
                .append("\"clinicalStatus\": {")
                    .append("\"coding\": [{")
                        .append("\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\",")
                        .append("\"code\": \"active\",")
                        .append("\"display\": \"Active\"")
                    .append("}]")
                .append("},")
                .append("\"verificationStatus\": {")
                    .append("\"coding\": [{")
                        .append("\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\",")
                        .append("\"code\": \"confirmed\",")
                        .append("\"display\": \"Confirmed\"")
                    .append("}]")
                .append("},")
                .append("\"category\": [{")
                    .append("\"coding\": [{")
                        .append("\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\",")
                        .append("\"code\": \"").append(catCode).append("\",")
                        .append("\"display\": \"").append(catDisplay).append("\"")
                    .append("}]")
                .append("}],")
                .append("\"code\": {")
                    .append("\"coding\": [").append(codingBuilder.toString()).append("],")
                    .append("\"text\": \"").append(escapeJson(textCondition)).append("\"")
                .append("},")
                .append("\"subject\": {")
                    .append("\"reference\": \"Patient/").append(idpasien).append("\",")
                    .append("\"display\": \"").append(escapeJson(nmPasien)).append("\"")
                .append("},")
                .append("\"encounter\": {")
                    .append("\"reference\": \"Encounter/").append(idEncounter).append("\"")
                .append("},")
                .append("\"onsetDateTime\": \"").append(tglIso).append("\",")
                .append("\"recordedDate\": \"").append(tglIso).append("\"");

            if (idPraktisi != null && !idPraktisi.trim().isEmpty()) {
                jsonBuilder.append(",\"recorder\": {")
                    .append("\"reference\": \"Practitioner/").append(idPraktisi.trim()).append("\"")
                .append("}");
            }

            jsonBuilder.append("}");

            requestEntity = new HttpEntity(jsonBuilder.toString(), headers);
            JsonNode root = mapper.readTree(api.getRest().exchange(link + "/Condition", HttpMethod.POST, requestEntity, String.class).getBody());
            JsonNode idNode = root.path("id");
            if (!idNode.isMissingNode() && !idNode.asText().isEmpty()) {
                String idCondition = idNode.asText();
                simpanConditionANCLokal(noRawat, tglPerawatan, jamRawat, statusLanjut, item, idCondition);
                return true;
            }
        } catch (Exception ex) {
            System.out.println("Error kirim Condition ANC (" + item.namaKondisi + ") no_rawat " + noRawat + ": " + ex);
            if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Response Error Body: " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
            }
        }
        return false;
    }

    private void simpanConditionANCLokal(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                         ANCConditionItem item, String idCondition) {
        try {
            PreparedStatement psSimpan = koneksi.prepareStatement(
                "replace into satu_sehat_condition_anc (no_rawat, kategori, kode_snomed, kode_icd10, nama_kondisi, id_condition) values (?,?,?,?,?,?)"
            );
            try {
                psSimpan.setString(1, noRawat);
                psSimpan.setString(2, item.kategori != null ? item.kategori : "riwayat_penyakit");
                psSimpan.setString(3, item.kodeSnomed != null ? item.kodeSnomed : "");
                psSimpan.setString(4, item.kodeIcd10 != null ? item.kodeIcd10 : "");
                psSimpan.setString(5, item.namaKondisi != null ? item.namaKondisi : "");
                psSimpan.setString(6, idCondition);
                psSimpan.executeUpdate();
            } finally {
                psSimpan.close();
            }

            // Sinkronisasi ke tabel satu_sehat_condition jika ada kode ICD-10
            if (item.kodeIcd10 != null && !item.kodeIcd10.trim().isEmpty()) {
                try {
                    PreparedStatement psSync = koneksi.prepareStatement(
                        "replace into satu_sehat_condition (no_rawat, kd_penyakit, status, id_condition) values (?,?,?,?)"
                    );
                    try {
                        psSync.setString(1, noRawat);
                        psSync.setString(2, item.kodeIcd10.trim());
                        psSync.setString(3, statusLanjut != null ? statusLanjut : "Ralan");
                        psSync.setString(4, idCondition);
                        psSync.executeUpdate();
                    } finally {
                        psSync.close();
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            System.out.println("Notifikasi simpanConditionANCLokal: " + e);
        }
    }

    private List<ANCConditionItem> ekstrakRiwayatPenyakitANC(
            Connection conn, String noRawat,
            String rpd, String rps, String rpk, String alergi, String komplikasi, String diagMedis, String ginekologi) {

        List<ANCConditionItem> items = new ArrayList<>();
        Set<String> set = new HashSet<>();

        // 1. Ekstraksi dari Riwayat Pribadi Dahulu
        cekPribadiCondition(rpd, "riwayat_penyakit_dahulu", "problem-list-item", items, set);

        // 2. Ekstraksi dari Riwayat Penyakit Sekarang / Keluhan
        cekPribadiCondition(rps, "riwayat_penyakit_sekarang", "problem-list-item", items, set);

        // 3. Ekstraksi dari Riwayat Penyakit Keluarga
        cekKeluargaCondition(rpk, items, set);

        // 4. Ekstraksi dari Komplikasi Obstetri & Ginekologi
        cekKomplikasiCondition(komplikasi, items, set);
        cekGinekologiCondition(ginekologi, items, set);

        // 5. Ekstraksi Alergi
        cekAlergiCondition(alergi, items, set);

        // 6. Ekstraksi Diagnosis Dokter Medis Kandungan
        cekPribadiCondition(diagMedis, "diagnosa_medis", "encounter-diagnosis", items, set);

        // 7. Ekstraksi Diagnosis ICD-10 dari Rekam Medis (tabel diagnosa_pasien)
        if (conn != null && noRawat != null && !noRawat.isEmpty()) {
            try {
                PreparedStatement psDiag = conn.prepareStatement(
                    "select d.kd_penyakit, p.nm_penyakit from diagnosa_pasien d " +
                    "inner join penyakit p on d.kd_penyakit=p.kd_penyakit where d.no_rawat=?"
                );
                try {
                    psDiag.setString(1, noRawat);
                    ResultSet rsDiag = psDiag.executeQuery();
                    try {
                        while (rsDiag.next()) {
                            String kdPenyakit = rsDiag.getString("kd_penyakit").trim();
                            String nmPenyakit = rsDiag.getString("nm_penyakit").trim();
                            petakanDiagnosaPasienCondition(kdPenyakit, nmPenyakit, items, set);
                        }
                    } finally {
                        rsDiag.close();
                    }
                } finally {
                    psDiag.close();
                }
            } catch (Exception ex) {
                System.out.println("Error cek diagnosa_pasien ANC: " + ex);
            }
        }

        // 8. Evaluasi Status Risiko Kehamilan (High Risk vs Normal)
        boolean hasRisk = false;
        for (ANCConditionItem it : items) {
            if (!"faktor_risiko".equals(it.kategori)) {
                hasRisk = true;
                break;
            }
        }
        if (hasRisk) {
            addUniqueCondition(new ANCConditionItem("faktor_risiko", "237239003", "High risk pregnancy (finding)", "Z35.9", "Supervision of high-risk pregnancy, unspecified", "Kehamilan Risiko Tinggi (KRT)", "encounter-diagnosis"), items, set);
        } else {
            addUniqueCondition(new ANCConditionItem("faktor_risiko", "72892002", "Normal pregnancy (finding)", "Z34.9", "Supervision of normal pregnancy, unspecified", "Kehamilan Normal / Risiko Rendah", "encounter-diagnosis"), items, set);
        }

        return items;
    }

    private void addUniqueCondition(ANCConditionItem item, List<ANCConditionItem> list, Set<String> set) {
        String key = item.kodeSnomed != null && !item.kodeSnomed.isEmpty() ? item.kodeSnomed : item.kodeIcd10;
        if (!set.contains(key)) {
            set.add(key);
            list.add(item);
        }
    }

    private boolean isNegativeConditionText(String s) {
        if (s == null) return true;
        String t = s.trim().toLowerCase();
        return t.isEmpty() || t.equals("-") || t.equals("--") || t.equals("---") || t.equals("tidak") ||
               t.equals("tidak ada") || t.equals("tdk ada") || t.equals("tdk") || t.equals("none") ||
               t.equals("negatif") || t.equals("sehat") || t.equals("normal") || t.equals("tidak ()") ||
               t.equals("tidak (-)") || t.equals("tidak ada ()");
    }

    private void cekPribadiCondition(String raw, String kat, String catCode, List<ANCConditionItem> list, Set<String> set) {
        if (raw == null || isNegativeConditionText(raw)) return;
        String text = " " + raw.toLowerCase().replaceAll("[^a-z0-9+]", " ") + " ";

        if (text.contains(" ht ") || text.contains(" hipertensi ") || text.contains(" darah tinggi ") || text.contains(" tensi tinggi ")) {
            addUniqueCondition(new ANCConditionItem(kat, "160303001", "History of hypertension", "I10", "Essential (primary) hypertension", "Riwayat Hipertensi", catCode), list, set);
        }
        if (text.contains(" peb ") || text.contains(" per ") || text.contains(" preeklampsia ") || text.contains(" pre eklampsia ") || text.contains(" eklamsia ") || text.contains(" eklampsia ")) {
            addUniqueCondition(new ANCConditionItem(kat, "398254007", "Pre-eclampsia", "O14.9", "Pre-eclampsia, unspecified", "Preeklampsia / Eklampsia", catCode), list, set);
        }
        if (text.contains(" dm ") || text.contains(" diabetes ") || text.contains(" kencing manis ") || text.contains(" gula tinggi ")) {
            addUniqueCondition(new ANCConditionItem(kat, "73211009", "Diabetes mellitus", "E14.9", "Diabetes mellitus, unspecified", "Riwayat Diabetes Melitus", catCode), list, set);
        }
        if (text.contains(" asma ") || text.contains(" asthma ") || text.contains(" asma+ ") || text.contains(" sesak ")) {
            addUniqueCondition(new ANCConditionItem(kat, "161527007", "History of asthma", "J45.9", "Asthma, unspecified", "Riwayat Asma", catCode), list, set);
        }
        if (text.contains(" jantung ") || text.contains(" heart ") || text.contains(" pjk ")) {
            addUniqueCondition(new ANCConditionItem(kat, "275529008", "History of heart disease", "I51.9", "Heart disease, unspecified", "Riwayat Penyakit Jantung", catCode), list, set);
        }
        if (text.contains(" tbc ") || text.contains(" tb ") || text.contains(" tuberkulosis ") || text.contains(" tuberculosis ")) {
            addUniqueCondition(new ANCConditionItem(kat, "56717001", "Tuberculosis", "A16.9", "Respiratory tuberculosis unspecified", "Riwayat Tuberkulosis (TBC)", catCode), list, set);
        }
        if (text.contains(" ginjal ") || text.contains(" ginjal bocor ") || text.contains(" nefritis ") || text.contains(" isk ")) {
            addUniqueCondition(new ANCConditionItem(kat, "90708001", "Kidney disease", "N18.9", "Chronic kidney disease, unspecified", "Riwayat Gangguan Ginjal / ISK", catCode), list, set);
        }
        if (text.contains(" hbsag ") || text.contains(" hepatitis ")) {
            addUniqueCondition(new ANCConditionItem(kat, "66071002", "Type B viral hepatitis", "B18.1", "Chronic viral hepatitis B without delta-agent", "Hepatitis B / HBsAg Reaktif", catCode), list, set);
        }
        if (text.contains(" anemia ") || text.contains(" hb rendah ") || text.contains(" kurang darah ")) {
            addUniqueCondition(new ANCConditionItem(kat, "271737000", "Anemia", "O99.0", "Anemia complicating pregnancy, childbirth and the puerperium", "Anemia dalam Kehamilan", catCode), list, set);
        }
        if (text.contains(" sc ") || text.contains(" sesar ") || text.contains(" caesar ") || text.contains(" prev cs ") || text.contains(" bekas sc ")) {
            addUniqueCondition(new ANCConditionItem(kat, "200144004", "History of cesarean section", "O34.2", "Maternal care due to uterine scar from previous surgery", "Riwayat Sesar (Previous Cesarean Section)", catCode), list, set);
        }
        if (text.contains(" abortus ") || text.contains(" keguguran ") || text.contains(" kuret ") || text.contains(" blighted ovum ") || text.contains(" blighted ova ") || text.contains(" abortion ")) {
            addUniqueCondition(new ANCConditionItem(kat, "276531000", "History of recurrent abortion", "O03.9", "Spontaneous abortion", "Riwayat Abortus / Keguguran", catCode), list, set);
        }
        if (text.contains(" kista ") || text.contains(" mioma ") || text.contains(" ovari ") || text.contains(" tumor ") || text.contains(" laparatomi ")) {
            addUniqueCondition(new ANCConditionItem(kat, "399066005", "Ovarian cyst", "N83.2", "Other and unspecified ovarian cysts", "Riwayat Kista / Mioma / Tumor Ginekologi", catCode), list, set);
        }
        if (text.contains(" tiroid ") || text.contains(" thyroid ") || text.contains(" hypertiroid ") || text.contains(" hipertiroid ")) {
            addUniqueCondition(new ANCConditionItem(kat, "34486009", "Hyperthyroidism", "E05.9", "Thyrotoxicosis, unspecified", "Riwayat Gangguan Tiroid", catCode), list, set);
        }
        if (text.contains(" epilepsi ") || text.contains(" kejang ") || text.contains(" ayan ")) {
            addUniqueCondition(new ANCConditionItem(kat, "84757009", "Epilepsy", "G40.9", "Epilepsy, unspecified", "Riwayat Epilepsi / Kejang", catCode), list, set);
        }
        if (text.contains(" hiv ") || text.contains(" aids ")) {
            addUniqueCondition(new ANCConditionItem(kat, "86406008", "Human immunodeficiency virus infection", "B24", "Unspecified human immunodeficiency virus [HIV] disease", "Infeksi HIV", catCode), list, set);
        }
        if (text.contains(" sifilis ") || text.contains(" syphilis ") || text.contains(" ims ")) {
            addUniqueCondition(new ANCConditionItem(kat, "8098009", "Syphilis", "A53.9", "Syphilis, unspecified", "Infeksi Sifilis", catCode), list, set);
        }
        if (text.contains(" plasenta previa ") || text.contains(" placenta previa ")) {
            addUniqueCondition(new ANCConditionItem(kat, "398909004", "Placenta previa", "O44.0", "Placenta previa without haemorrhage", "Plasenta Previa", catCode), list, set);
        }
    }

    private void cekKeluargaCondition(String raw, List<ANCConditionItem> list, Set<String> set) {
        if (raw == null || isNegativeConditionText(raw)) return;
        String text = " " + raw.toLowerCase().replaceAll("[^a-z0-9+]", " ") + " ";
        if (text.contains(" mertua ")) return; // Bukan riwayat biologis keluarga pasien

        if (text.contains(" ht ") || text.contains(" hipertensi ") || text.contains(" darah tinggi ")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_keluarga", "160357008", "Family history of hypertension", "Z82.49", "Family history of ischemic heart disease and other diseases of the circulatory system", "Riwayat Hipertensi dalam Keluarga", "problem-list-item"), list, set);
        }
        if (text.contains(" dm ") || text.contains(" diabetes ") || text.contains(" diabet ") || text.contains(" kencing manis ")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_keluarga", "160303001", "Family history of diabetes mellitus", "Z83.3", "Family history of diabetes mellitus", "Riwayat Diabetes Melitus dalam Keluarga", "problem-list-item"), list, set);
        }
        if (text.contains(" asma ") || text.contains(" asthma ")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_keluarga", "160377001", "Family history of asthma", "Z82.5", "Family history of asthma and other chronic lower respiratory diseases", "Riwayat Asma dalam Keluarga", "problem-list-item"), list, set);
        }
        if (text.contains(" jantung ") || text.contains(" heart ")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_keluarga", "275120007", "Family history of heart disease", "Z82.49", "Family history of ischemic heart disease", "Riwayat Jantung dalam Keluarga", "problem-list-item"), list, set);
        }
        if (text.contains(" kembar ") || text.contains(" gemelli ") || text.contains(" twin ")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_keluarga", "160395000", "Family history of twin pregnancy", "Z84.81", "Family history of other specified conditions", "Riwayat Kehamilan Kembar dalam Keluarga", "problem-list-item"), list, set);
        }
    }

    private void cekKomplikasiCondition(String raw, List<ANCConditionItem> list, Set<String> set) {
        if (raw == null || isNegativeConditionText(raw)) return;
        String text = " " + raw.toLowerCase().replaceAll("[^a-z0-9+]", " ") + " ";
        if (text.contains(" perdarahan ") || text.contains(" flek ") || text.contains(" darah ")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "248062006", "Antepartum hemorrhage", "O46.9", "Antepartum haemorrhage, unspecified", "Komplikasi Perdarahan Kehamilan", "problem-list-item"), list, set);
        }
        if (text.contains(" peb ") || text.contains(" preeklampsia ")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "398254007", "Pre-eclampsia", "O14.9", "Pre-eclampsia, unspecified", "Komplikasi Preeklampsia", "problem-list-item"), list, set);
        }
    }

    private void cekGinekologiCondition(String raw, List<ANCConditionItem> list, Set<String> set) {
        if (raw == null || isNegativeConditionText(raw)) return;
        String text = " " + raw.toLowerCase().replaceAll("[^a-z0-9+]", " ") + " ";
        if (text.contains(" kista ")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "399066005", "Ovarian cyst", "N83.2", "Other and unspecified ovarian cysts", "Riwayat Kista Ovarium", "problem-list-item"), list, set);
        }
        if (text.contains(" mioma ")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "301011002", "Benign neoplasm of uterus", "D25.9", "Leiomyoma of uterus, unspecified", "Riwayat Mioma Uteri", "problem-list-item"), list, set);
        }
    }

    private void cekAlergiCondition(String raw, List<ANCConditionItem> list, Set<String> set) {
        if (raw == null || isNegativeConditionText(raw)) return;
        addUniqueCondition(new ANCConditionItem("alergi", "419199007", "Allergy to substance", "T78.4", "Allergy, unspecified", "Riwayat Alergi: " + raw.trim(), "problem-list-item"), list, set);
    }

    private void petakanDiagnosaPasienCondition(String kdPenyakit, String nmPenyakit, List<ANCConditionItem> list, Set<String> set) {
        if (kdPenyakit == null || kdPenyakit.trim().isEmpty()) return;
        String codeUpper = kdPenyakit.trim().toUpperCase();
        if (codeUpper.startsWith("I10")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_sekarang", "38341003", "Hypertension", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("O14")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "398254007", "Pre-eclampsia", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("O34.2")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "200144004", "History of cesarean section", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("O44")) {
            addUniqueCondition(new ANCConditionItem("komplikasi_obstetri", "398909004", "Placenta previa", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("O03") || codeUpper.startsWith("O02")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_sekarang", "199727008", "Spontaneous abortion", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("D64") || codeUpper.startsWith("O99.0")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_sekarang", "271737000", "Anemia", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("E14") || codeUpper.startsWith("O24")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_sekarang", "73211009", "Diabetes mellitus", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("J45")) {
            addUniqueCondition(new ANCConditionItem("riwayat_penyakit_sekarang", "195967001", "Asthma", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (codeUpper.startsWith("Z35")) {
            addUniqueCondition(new ANCConditionItem("faktor_risiko", "237239003", "High risk pregnancy (finding)", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        } else if (!codeUpper.startsWith("O09") && !codeUpper.startsWith("Z34")) {
            addUniqueCondition(new ANCConditionItem("diagnosa_medis", "", "", kdPenyakit, nmPenyakit, nmPenyakit, "encounter-diagnosis"), list, set);
        }
    }

    private String ringkasRiwayatRisiko(List<ANCConditionItem> items) {
        if (items == null || items.isEmpty()) return "KRR (Risiko Rendah)";
        boolean isHighRisk = false;
        List<String> listTemuan = new ArrayList<String>();
        for (ANCConditionItem it : items) {
            if ("faktor_risiko".equalsIgnoreCase(it.kategori)) {
                if ("237239003".equals(it.kodeSnomed)) {
                    isHighRisk = true;
                }
            } else {
                listTemuan.add(it.namaKondisi);
            }
        }
        if (listTemuan.isEmpty()) {
            return isHighRisk ? "KRT (Risiko Tinggi)" : "KRR (Normal)";
        }
        String prefix = isHighRisk ? "[KRT] " : "[KRR] ";
        StringBuilder sb = new StringBuilder(prefix);
        for (int idx = 0; idx < listTemuan.size(); idx++) {
            if (idx > 0) sb.append("; ");
            sb.append(listTemuan.get(idx));
            if (sb.length() > 60 && idx < listTemuan.size() - 1) {
                sb.append(" (+").append(listTemuan.size() - 1 - idx).append(" lainnya)");
                break;
            }
        }
        return sb.toString();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\b", "\\b")
                .replace("\f", "\\f")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    // ==================== MAPPING PEMERIKSAAN JANIN KE TERMINOLOGI SATUSEHAT ====================

    private String mapPresentasiJanin(String presentasiRaw, String letakRaw) {
        String p = (presentasiRaw != null ? presentasiRaw.trim().toLowerCase() : "");
        String l = (letakRaw != null ? letakRaw.trim().toLowerCase() : "");

        if (p.contains("kepala") || p.contains("vertex") || p.contains("uuk") || p.contains("uub") || p.contains("oksiput") || p.contains("occiput")) {
            return "70028003:Vertex presentation";
        } else if (p.contains("bokong") || p.contains("sungsang") || p.contains("breech") || p.contains("kaki") || p.contains("footling") || p.contains("frank")) {
            return "6096002:Breech presentation";
        } else if (p.contains("lintang") || p.contains("transverse") || p.contains("bahu") || p.contains("shoulder")) {
            return "73161006:Transverse lie";
        } else if (p.contains("dahi") || p.contains("brow")) {
            return "8014007:Brow presentation";
        } else if (p.contains("muka") || p.contains("wajah") || p.contains("face")) {
            return "21882006:Face presentation";
        } else if (p.contains("majemuk") || p.contains("compound") || p.contains("campuran")) {
            return "124736009:Compound presentation";
        }

        // Fallback ke kolom letak jika presentasi belum terisi spesifik
        if (l.contains("kepala") || l.contains("vertex")) {
            return "70028003:Vertex presentation";
        } else if (l.contains("bokong") || l.contains("sungsang") || l.contains("breech")) {
            return "6096002:Breech presentation";
        } else if (l.contains("lintang") || l.contains("transverse")) {
            return "73161006:Transverse lie";
        }
        return null;
    }

    private String mapLetakJanin(String letakRaw) {
        if (letakRaw == null) return null;
        String l = letakRaw.trim().toLowerCase();
        if (l.isEmpty() || l.equals("-") || l.equals("--")) return null;

        if (l.contains("membujur") || l.contains("memanjang") || l.contains("longitudinal") || l.contains("kepala") || l.contains("bokong") || l.contains("sungsang")) {
            return "12738006:Longitudinal lie";
        } else if (l.contains("lintang") || l.contains("melintang") || l.contains("transverse")) {
            return "73161006:Transverse lie";
        } else if (l.contains("miring") || l.contains("oblik") || l.contains("oblique")) {
            return "63750008:Oblique lie";
        } else if (l.contains("puki") || l.contains("punggung kiri")) {
            return "249065002:Left occiput anterior position";
        } else if (l.contains("puka") || l.contains("punggung kanan")) {
            return "249064003:Right occiput anterior position";
        }
        return null;
    }

    private String mapPenurunanKepala(String penurunanRaw) {
        if (penurunanRaw == null) return null;
        String pen = penurunanRaw.trim().toLowerCase();
        if (pen.isEmpty() || pen.equals("-") || pen.equals("--")) return null;

        // Hodge I-IV, Masuk PAP, perlimaan <= 3/5 dikategorikan Fetal head engaged
        if (pen.contains("masuk") || pen.contains("h1") || pen.contains("h2") || pen.contains("h3") || pen.contains("h4") ||
            pen.contains("hodge") || pen.equals("3/5") || pen.equals("2/5") || pen.equals("1/5") || pen.equals("0/5")) {
            return "249051006:Fetal head engaged";
        } else if (pen.contains("belum") || pen.contains("bap") || pen.equals("5/5") || pen.equals("4/5") || pen.contains("floating")) {
            return "249052004:Fetal head not engaged";
        }
        return null;
    }

    private String mapIramaDJJ(String ketDjjRaw, Double djjVal) {
        String ket = (ketDjjRaw != null ? ketDjjRaw.trim().toLowerCase() : "");
        if (ket.contains("tidak") || ket.contains("irregular") || ket.contains("ireguler")) {
            return "361137007:Irregular heart rate";
        } else if (ket.contains("teratur") || ket.contains("regular") || ket.contains("reguler")) {
            return "271636001:Regular heart rate";
        }
        if (djjVal != null && djjVal >= 100 && djjVal <= 180) {
            return "271636001:Regular heart rate";
        }
        return null;
    }

    private Integer mapJumlahJanin(String jmlRaw) {
        if (jmlRaw == null) return 1;
        String j = jmlRaw.trim().toLowerCase();
        if (j.contains("gemelli") || j.contains("kembar") || j.contains("ganda") || j.contains("2") || j.contains("dua")) {
            return 2;
        } else if (j.contains("triplet") || j.contains("3") || j.contains("tiga")) {
            return 3;
        }
        return 1;
    }

    private String mapGerakJanin(Double djjVal, String ketDjjRaw) {
        if (djjVal != null && djjVal > 0) {
            return "255225004:Active";
        }
        return null;
    }

    private Integer parseInteger(String raw) {
        if (raw == null) return null;
        raw = raw.trim();
        if (raw.isEmpty() || raw.equals("-")) return null;
        Matcher m = Pattern.compile("(\\d+)").matcher(raw);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private Double parseNumeric(String raw) {
        if (raw == null) return null;
        raw = raw.trim();
        if (raw.isEmpty() || raw.equals("-")) return null;
        Matcher m = Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(raw.replace(",", "."));
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private void cetakANC() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl.Reg</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jns</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>G</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>P</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>A</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Hidup</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>HPHT</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Usia Hamil</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>HTP / TP</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>BB</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TB</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TD</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nadi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Suhu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>RR</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>LiLA</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>IMT</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status Gizi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Trimester</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Gol</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Hb</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TFU</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TBJ</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>DJJ</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Irama</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Letak</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Presentasi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Penurunan</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jml Janin</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Riwayat & Risiko ANC</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Poliklinik / Unit</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Composition</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>" +
                    "</tr>"
                );
                for (int r = 0; r < tabMode.getRowCount(); r++) {
                    htmlContent.append(
                        "<tr class='isi'>" +
                            "<td valign='top'>" + getVal(r, COL_TGL_REG) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_NO_RAWAT) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_NO_RM) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_NM_PASIEN) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_NIK_PASIEN) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_JNS_RAWAT) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_G) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_P) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_A) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_HIDUP) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_HPHT) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_USIA_HAMIL) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_TP) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_BB) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_TB) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_TD) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_NADI) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_SUHU) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_RR) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_LILA) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_IMT) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_STATUS_GIZI) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_TRIMESTER) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_GOL_DARAH) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_HB) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_TFU) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_TBJ) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_DJJ) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_KET_DJJ) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_LETAK) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_PRESENTASI) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_PENURUNAN) + "</td>" +
                            "<td valign='top' align='center'>" + getVal(r, COL_JML_JANIN) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_RIWAYAT_RISIKO) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_ID_ENCOUNTER) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_POLI) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_ID_COMPOSITION) + "</td>" +
                            "<td valign='top'>" + getVal(r, COL_STATUS_KIRIM) + "</td>" +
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

                File f = new File("DataSatuSehatStatusObstetriANC.html");
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                            "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                                "<tr class='isi2'>" +
                                    "<td valign='top' align='center'>" +
                                        "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                        akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                        akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                        "<font size='2' face='Tahoma'>DATA PENGIRIMAN STATUS OBSTETRI & ANC SATUSEHAT<br><br></font>" +
                                    "</td>" +
                                "</tr>" +
                            "</table>"));
                bw.close();
                Desktop.getDesktop().browse(f.toURI());
            } catch (Exception e) {
                System.out.println("Notifikasi Cetak ANC: " + e);
            } finally {
                setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbANC.getRowCount(); i++) {
            tbANC.setValueAt(true, i, COL_PILIH);
        }
    }

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbANC.getRowCount(); i++) {
            tbANC.setValueAt(false, i, COL_PILIH);
        }
    }

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {
        BtnBelumKirimActionPerformed(evt);
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        runBackground(() -> tampil());
    }

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_SPACE) {
            BtnAllActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnPrint, BtnBelumKirim);
        }
    }

    private void BtnBelumKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbANC.getRowCount(); i++) {
            String stts = tbANC.getValueAt(i, COL_STATUS_KIRIM) == null ? "" : tbANC.getValueAt(i, COL_STATUS_KIRIM).toString();
            boolean adaDok = "1".equals(getVal(i, COL_ADA_KEP)) || "1".equals(getVal(i, COL_ADA_MEDIS));
            if (!stts.startsWith("Terkirim") || (adaDok && stts.contains("0 Comp"))) {
                tbANC.setValueAt(true, i, COL_PILIH);
            } else {
                tbANC.setValueAt(false, i, COL_PILIH);
            }
        }
    }

    private void BtnBelumKirimKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_SPACE) {
            BtnBelumKirimActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnAll, BtnKirim);
        }
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        runBackground(() -> kirimANC());
    }

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {
        cetakANC();
    }

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    // UI Variables
    private widget.Button BtnAll;
    private widget.Button BtnBelumKirim;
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
    private widget.ComboBox cmbStatusLanjut;
    private widget.ComboBox cmbSumber;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel15;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel18;
    private widget.Label jLabel19;
    private widget.Label jLabel20;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbANC;
}

