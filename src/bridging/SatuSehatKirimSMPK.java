package bridging;

import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import kepegawaian.DlgCariDokter;

/**
 * Dialog Input & Pengiriman Sertifikat Medis Penyebab Kematian (SMPK) ke SATUSEHAT
 * (Use Case 48: Observation + Composition LOINC 64297-5 + Verifikasi Central Koder).
 */
public final class SatuSehatKirimSMPK extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final SatuSehatSMPKHelper helper = new SatuSehatSMPKHelper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DlgCariDokter dokter = new DlgCariDokter(null, false);
    private String noRawatFilter = "";

    private widget.InternalFrame internalFrame1;
    private widget.ScrollPane Scroll;
    private widget.Table tbObat;
    private JPanel jPanel3, PanelInput;
    private widget.panelisi panelGlass8, panelGlass9;
    private widget.CekBox ChkInput;
    private JTabbedPane tabDetail;

    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.TextBox TCari;
    private widget.ComboBox cmbStatusFilter;
    private widget.Label LCount;
    private widget.Button BtnCari, BtnAll, BtnSimpan, BtnKirim, BtnVerif, BtnPatientKhusus, BtnKeluar;

    // Tab 1: Informasi Kematian & Penyebab a-d
    private widget.TextBox TNoRawat, TNoRM, TNamaPasien, TJK, TTglMeninggal, TJamMeninggal, TKdDokter, TNmDokter;
    private widget.Button BtnDokter;
    private widget.ComboBox cmbDoA, cmbCaraMati, cmbTempatMeninggal;
    private widget.TextBox TAlamatMeninggal;
    private widget.TextBox TPenyebabA, TIntA, TPenyebabB, TIntB, TPenyebabC, TIntC, TPenyebabD, TIntD, TKondisiLain, TIntLain;
    private widget.ComboBox cmbUnitA, cmbUnitB, cmbUnitC, cmbUnitD, cmbUnitLain;

    // Tab 2: Eksternal & Medis Lainnya
    private widget.ComboBox cmbEksternalAda, cmbEksternalTempat, cmbOperasi4Mgg, cmbHasilAutopsi;
    private widget.TextBox TEksternalTgl, TEksternalDesk, TTglOperasi, TAlasanOperasi, TDasarLainnya;
    private JCheckBox chkRekamMedis, chkPeriksaLuar, chkAutopsiForensik, chkAutopsiKlinis;

    // Tab 3: Kematian Perempuan & Janin/Bayi
    private widget.ComboBox cmbPrHamil1Thn, cmbPrKondisi, cmbPrKontribusi;
    private widget.ComboBox cmbJaninBayiAktif, cmbBayiKembar, cmbBayiLahirMati, cmbBayiKondisiIbu;
    private widget.TextBox TBayiBertahanJam, TBayiJamLahir, TBayiBeratGram, TBayiUsiaHamil, TBayiUsiaIbu;

    // Tab 4: Status & Verifikasi
    private widget.TextBox TIdEncounter, TIdComposition, TStatusKirim;
    private JTextArea txtRingkasanVerif;

    public SatuSehatKirimSMPK(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl. Meninggal", "Jam", "No.Rawat", "No.RM", "Nama Pasien", "J.K.",
            "Dokter", "ID Encounter", "ID Composition", "Status SMPK", "Verifikasi Koder (a)"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? java.lang.Boolean.class : java.lang.String.class;
            }
        };

        initComponents();
        setSize(980, 720);
        setLocationRelativeTo(parent);

        int[] widths = {24, 90, 60, 115, 75, 160, 35, 145, 175, 175, 85, 170};
        for (int i = 0; i < widths.length; i++) {
            TableColumn col = tbObat.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
        }

        try {
            DTPCari1.setDate(new SimpleDateFormat("dd-MM-yyyy").parse("01-01-2024"));
        } catch (Exception e) {
        }
        DTPCari2.setDate(new Date());

        dokter.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (dokter.getTable().getSelectedRow() != -1) {
                    TKdDokter.setText(dokter.getTable().getValueAt(dokter.getTable().getSelectedRow(), 0).toString());
                    TNmDokter.setText(dokter.getTable().getValueAt(dokter.getTable().getSelectedRow(), 1).toString());
                }
            }
        });
    }

    private void initComponents() {
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new JPanel(new BorderLayout(1, 1));
        panelGlass8 = new widget.panelisi();
        panelGlass9 = new widget.panelisi();
        PanelInput = new JPanel(new BorderLayout(1, 1));
        ChkInput = new widget.CekBox();
        tabDetail = new JTabbedPane();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                runBackground(() -> tampil());
            }
        });

        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(240, 245, 235)),
                "::[ Pengiriman SMPK (Sertifikat Medis Penyebab Kematian) SATUSEHAT ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new java.awt.Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // TOP: PanelInput (Form SMPK bertab, bisa di-collapse)
        ChkInput.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setMnemonic('I');
        ChkInput.setSelected(true);
        ChkInput.setText(".: Form Detail Variabel SMPK (SATUSEHAT Use Case 48)");
        ChkInput.setBorderPainted(true);
        ChkInput.setBorderPaintedFlat(true);
        ChkInput.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ChkInput.setPreferredSize(new Dimension(250, 22));
        ChkInput.setRolloverIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setRolloverSelectedIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/145.png")));
        ChkInput.setSelectedIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/145.png")));
        ChkInput.addActionListener(e -> isForm());

        buildTabs();
        PanelInput.setOpaque(false);
        PanelInput.add(tabDetail, BorderLayout.CENTER);
        PanelInput.add(ChkInput, BorderLayout.PAGE_END);
        PanelInput.setPreferredSize(new Dimension(960, 315));
        internalFrame1.add(PanelInput, BorderLayout.PAGE_START);

        // CENTER: Tabel Pasien Meninggal / SMPK
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 300));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());
        tbObat.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                getData();
            }
        });
        Scroll.setViewportView(tbObat);
        internalFrame1.add(Scroll, BorderLayout.CENTER);

        // BOTTOM: Toolbar Tombol & Filter
        panelGlass8.setPreferredSize(new Dimension(44, 44));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        LCount = new widget.Label();
        LCount.setText("0");
        LCount.setPreferredSize(new Dimension(45, 23));
        widget.Label lblRec = new widget.Label();
        lblRec.setText("Record :");
        lblRec.setPreferredSize(new Dimension(50, 23));

        BtnSimpan = new widget.Button();
        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setMnemonic('S');
        BtnSimpan.setText("Simpan");
        BtnSimpan.setPreferredSize(new Dimension(95, 30));
        BtnSimpan.addActionListener(e -> simpanForm());

        BtnKirim = new widget.Button();
        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim SMPK");
        BtnKirim.setPreferredSize(new Dimension(115, 30));
        BtnKirim.addActionListener(e -> kirimTerpilihAtauForm());

        BtnVerif = new widget.Button();
        BtnVerif.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnVerif.setMnemonic('V');
        BtnVerif.setText("Cek Verifikasi");
        BtnVerif.setPreferredSize(new Dimension(125, 30));
        BtnVerif.addActionListener(e -> cekVerifikasiTerpilih());

        BtnPatientKhusus = new widget.Button();
        BtnPatientKhusus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/add-file-16x16.png")));
        BtnPatientKhusus.setText("Patient Khusus");
        BtnPatientKhusus.setToolTipText("Registrasi Patient Jenazah Tanpa Identitas (NIK Sementara) / WNA (Paspor)");
        BtnPatientKhusus.setPreferredSize(new Dimension(130, 30));
        BtnPatientKhusus.addActionListener(e -> dialogPatientKhusus());

        BtnAll = new widget.Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setPreferredSize(new Dimension(90, 30));
        BtnAll.addActionListener(e -> {
            noRawatFilter = "";
            TCari.setText("");
            cmbStatusFilter.setSelectedIndex(0);
            runBackground(() -> tampil());
        });

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('X');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setPreferredSize(new Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose());

        panelGlass8.add(lblRec);
        panelGlass8.add(LCount);
        panelGlass8.add(BtnSimpan);
        panelGlass8.add(BtnKirim);
        panelGlass8.add(BtnVerif);
        panelGlass8.add(BtnPatientKhusus);
        panelGlass8.add(BtnAll);
        panelGlass8.add(BtnKeluar);

        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        widget.Label lTgl = new widget.Label();
        lTgl.setText("Tgl. Meninggal :");
        lTgl.setPreferredSize(new Dimension(88, 23));
        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(90, 23));
        widget.Label lSd = new widget.Label();
        lSd.setText("s.d.");
        lSd.setPreferredSize(new Dimension(25, 23));
        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(90, 23));
        widget.Label lSt = new widget.Label();
        lSt.setText("Status :");
        lSt.setPreferredSize(new Dimension(48, 23));
        cmbStatusFilter = new widget.ComboBox();
        cmbStatusFilter.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"Semua", "Belum", "Terkirim", "Sebagian", "Gagal"}));
        cmbStatusFilter.setPreferredSize(new Dimension(95, 23));
        cmbStatusFilter.addActionListener(e -> runBackground(() -> tampil()));
        widget.Label lKey = new widget.Label();
        lKey.setText("Key Word :");
        lKey.setPreferredSize(new Dimension(65, 23));
        TCari = new widget.TextBox();
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.setPreferredSize(new Dimension(190, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    runBackground(() -> tampil());
                }
            }
        });
        if (koneksiDB.CARICEPAT().equals("aktif")) {
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { if (TCari.getText().length() > 2) runBackground(() -> tampil()); }
                @Override public void removeUpdate(DocumentEvent e) { if (TCari.getText().length() > 2) runBackground(() -> tampil()); }
                @Override public void changedUpdate(DocumentEvent e) { if (TCari.getText().length() > 2) runBackground(() -> tampil()); }
            });
        }
        BtnCari = new widget.Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));

        panelGlass9.add(lTgl);
        panelGlass9.add(DTPCari1);
        panelGlass9.add(lSd);
        panelGlass9.add(DTPCari2);
        panelGlass9.add(lSt);
        panelGlass9.add(cmbStatusFilter);
        panelGlass9.add(lKey);
        panelGlass9.add(TCari);
        panelGlass9.add(BtnCari);

        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new Dimension(44, 92));
        jPanel3.add(panelGlass8, BorderLayout.CENTER);
        jPanel3.add(panelGlass9, BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private void buildTabs() {
        // Tab 1: Informasi Kematian & Penyebab a-d
        JPanel p1 = new JPanel(new GridBagLayout());
        p1.setBackground(Color.WHITE);
        TNoRawat = mkBox(false, 130); TNoRM = mkBox(false, 90); TNamaPasien = mkBox(false, 200); TJK = mkBox(false, 40);
        TTglMeninggal = mkBox(true, 95); TJamMeninggal = mkBox(true, 75);
        TKdDokter = mkBox(false, 80); TNmDokter = mkBox(false, 180);
        BtnDokter = new widget.Button();
        BtnDokter.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnDokter.setPreferredSize(new Dimension(26, 23));
        BtnDokter.addActionListener(e -> {
            dokter.isCek();
            dokter.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dokter.setLocationRelativeTo(internalFrame1);
            dokter.setVisible(true);
        });
        cmbDoA = mkCombo(new String[]{"Tidak", "Ya"}, 75);
        cmbCaraMati = mkCombo(new String[]{
            "39104002|Illness (Sakit)",
            "LA18034-1|Accident (Kecelakaan)",
            "LA18035-8|Suicide (Bunuh Diri)",
            "LA18036-6|Homicide (Pembunuhan)",
            "LA18037-4|Pending investigation",
            "LA18038-2|Could not be determined"
        }, 190);
        cmbTempatMeninggal = mkCombo(new String[]{
            "Rumah Sakit", "Puskesmas", "Rumah Bersalin", "Rumah Tempat Tinggal", "Lain-lain (Termasuk Doa)", "Tidak tahu"
        }, 165);
        TAlamatMeninggal = mkBox(true, 260);

        TPenyebabA = mkBox(true, 260); TIntA = mkBox(true, 50); cmbUnitA = mkCombo(new String[]{"min", "h", "d", "wk", "mo", "a"}, 60);
        TPenyebabB = mkBox(true, 260); TIntB = mkBox(true, 50); cmbUnitB = mkCombo(new String[]{"min", "h", "d", "wk", "mo", "a"}, 60);
        TPenyebabC = mkBox(true, 260); TIntC = mkBox(true, 50); cmbUnitC = mkCombo(new String[]{"min", "h", "d", "wk", "mo", "a"}, 60);
        TPenyebabD = mkBox(true, 260); TIntD = mkBox(true, 50); cmbUnitD = mkCombo(new String[]{"min", "h", "d", "wk", "mo", "a"}, 60);
        TKondisiLain = mkBox(true, 260); TIntLain = mkBox(true, 50); cmbUnitLain = mkCombo(new String[]{"min", "h", "d", "wk", "mo", "a"}, 60);

        addRow(p1, 0, "No. Rawat / RM :", rowPanel(TNoRawat, TNoRM, TNamaPasien, TJK),
                "Tgl & Jam Mati :", rowPanel(TTglMeninggal, TJamMeninggal, label("DoA :"), cmbDoA));
        addRow(p1, 1, "Dokter DPJP :", rowPanel(TKdDokter, TNmDokter, BtnDokter),
                "Cara Mati :", rowPanel(cmbCaraMati, label("Tempat :"), cmbTempatMeninggal));
        addRow(p1, 2, "Alamat Meninggal :", TAlamatMeninggal,
                "Penyebab (a) Langsung :", rowPanel(TPenyebabA, label("Intv:"), TIntA, cmbUnitA));
        addRow(p1, 3, "Penyebab (b) Antara :", rowPanel(TPenyebabB, label("Intv:"), TIntB, cmbUnitB),
                "Penyebab (c) Antara :", rowPanel(TPenyebabC, label("Intv:"), TIntC, cmbUnitC));
        addRow(p1, 4, "Penyebab (d) Dasar :", rowPanel(TPenyebabD, label("Intv:"), TIntD, cmbUnitD),
                "Kondisi Lain (II) :", rowPanel(TKondisiLain, label("Intv:"), TIntLain, cmbUnitLain));

        // Tab 2: Penyebab Eksternal & Data Medis Lainnya
        JPanel p2 = new JPanel(new GridBagLayout());
        p2.setBackground(Color.WHITE);
        cmbEksternalAda = mkCombo(new String[]{"Tidak", "Ya"}, 80);
        TEksternalTgl = mkBox(true, 150);
        TEksternalDesk = mkBox(true, 260);
        cmbEksternalTempat = mkCombo(new String[]{
            "-|Tidak Dipilih",
            "264362003|Home (Rumah)",
            "272509006|Freeway (Jalan Tol)",
            "257704009|Street (Jalan Umum)",
            "257698009|School (Sekolah)",
            "285141008|Work environment (Tempat Kerja)",
            "257628001|Industrial area (Area Industri)",
            "257656006|Farm (Pertanian/Perkebunan)",
            "224810002|Public place (Tempat Umum)",
            "261665006|Unknown (Tidak Diketahui)"
        }, 220);

        cmbOperasi4Mgg = mkCombo(new String[]{"Tidak", "Ya"}, 80);
        TTglOperasi = mkBox(true, 150);
        TAlasanOperasi = mkBox(true, 280);
        chkRekamMedis = new JCheckBox("Rekam Medis", true); chkRekamMedis.setBackground(Color.WHITE);
        chkPeriksaLuar = new JCheckBox("Pemeriksaan Luar", false); chkPeriksaLuar.setBackground(Color.WHITE);
        chkAutopsiForensik = new JCheckBox("Autopsi Forensik", false); chkAutopsiForensik.setBackground(Color.WHITE);
        chkAutopsiKlinis = new JCheckBox("Autopsi Klinis", false); chkAutopsiKlinis.setBackground(Color.WHITE);
        TDasarLainnya = mkBox(true, 220);
        cmbHasilAutopsi = mkCombo(new String[]{"-", "Ya", "Tidak"}, 90);

        addRow(p2, 0, "Penyebab Eksternal? :", rowPanel(cmbEksternalAda, label("Tgl Kejadian (yyyy-MM-dd HH:mm:ss):"), TEksternalTgl),
                "Tempat Kejadian :", cmbEksternalTempat);
        addRow(p2, 1, "Deskripsi / Racun :", TEksternalDesk,
                "Operasi <=4 Mgg? :", rowPanel(cmbOperasi4Mgg, label("Tgl Operasi:"), TTglOperasi));
        addRow(p2, 2, "Alasan Operasi :", TAlasanOperasi,
                "Autopsi u/ SMPK :", cmbHasilAutopsi);
        addRow(p2, 3, "Dasar Diagnosis :", rowPanel(chkRekamMedis, chkPeriksaLuar, chkAutopsiForensik, chkAutopsiKlinis),
                "Dasar Lainnya :", TDasarLainnya);

        // Tab 3: Kematian Perempuan & Janin/Bayi
        JPanel p3 = new JPanel(new GridBagLayout());
        p3.setBackground(Color.WHITE);
        cmbPrHamil1Thn = mkCombo(new String[]{"-", "Ya", "Tidak"}, 80);
        cmbPrKondisi = mkCombo(new String[]{
            "-|Tidak Diisi",
            "77386006|Pregnant (Sedang Hamil)",
            "255410009|Maternal postpartum (Nifas <=42 hari)",
            "424525001|Miscarriage/Abortion (Keguguran)"
        }, 235);
        cmbPrKontribusi = mkCombo(new String[]{"-", "Ya", "Tidak"}, 80);

        cmbJaninBayiAktif = mkCombo(new String[]{"Tidak", "Ya"}, 80);
        cmbBayiKembar = mkCombo(new String[]{"-", "Ya", "Tidak"}, 80);
        cmbBayiLahirMati = mkCombo(new String[]{"-", "Ya", "Tidak"}, 80);
        TBayiBertahanJam = mkBox(true, 60);
        TBayiJamLahir = mkBox(true, 75);
        TBayiBeratGram = mkBox(true, 70);
        TBayiUsiaHamil = mkBox(true, 60);
        TBayiUsiaIbu = mkBox(true, 55);
        cmbBayiKondisiIbu = mkCombo(new String[]{
            "-|Tidak Diisi",
            "M1|Complications of placenta, cord and membranes",
            "M2|Maternal complications of pregnancy",
            "M3|Other complications of labour and delivery",
            "M4|Maternal medical and surgical conditions",
            "M5|No maternal condition"
        }, 270);

        addRow(p3, 0, "[Perempuan] Hamil 1 Thn:", cmbPrHamil1Thn,
                "Kondisi saat Mati :", rowPanel(cmbPrKondisi, label("Kontribusi:"), cmbPrKontribusi));
        addRow(p3, 1, "[Bayi/Janin] Aktifkan? :", rowPanel(cmbJaninBayiAktif, label("Kembar:"), cmbBayiKembar, label("Lahir Mati:"), cmbBayiLahirMati),
                "Bertahan <24j (Jam) :", rowPanel(TBayiBertahanJam, label("Jam Lahir:"), TBayiJamLahir));
        addRow(p3, 2, "Berat Lahir (gram) :", rowPanel(TBayiBeratGram, label("Usia Hamil (mgg):"), TBayiUsiaHamil, label("Usia Ibu (th):"), TBayiUsiaIbu),
                "Kondisi Ibu (ICD-10-PM):", cmbBayiKondisiIbu);

        // Tab 4: Status & Verifikasi
        JPanel p4 = new JPanel(new BorderLayout(4, 4));
        p4.setBackground(Color.WHITE);
        TIdEncounter = mkBox(false, 240); TIdComposition = mkBox(false, 240); TStatusKirim = mkBox(false, 100);
        JPanel p4Top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        p4Top.setBackground(Color.WHITE);
        p4Top.add(label("ID Encounter:")); p4Top.add(TIdEncounter);
        p4Top.add(label("ID Composition SMPK:")); p4Top.add(TIdComposition);
        p4Top.add(label("Status:")); p4Top.add(TStatusKirim);
        txtRingkasanVerif = new JTextArea(6, 80);
        txtRingkasanVerif.setEditable(false);
        p4.add(p4Top, BorderLayout.NORTH);
        p4.add(new JScrollPane(txtRingkasanVerif), BorderLayout.CENTER);

        tabDetail.addTab("1. Informasi Kematian & Penyebab (a-d)", new JScrollPane(p1));
        tabDetail.addTab("2. Penyebab Eksternal & Medis Lainnya", new JScrollPane(p2));
        tabDetail.addTab("3. Kematian Perempuan & Janin/Bayi", new JScrollPane(p3));
        tabDetail.addTab("4. Status Kirim & Verifikasi Koder", p4);
    }

    public void isCek() {
        boolean boleh = akses.getpasien_meninggal() || akses.getsatu_sehat_kirim_encounter() || akses.getadmin();
        BtnSimpan.setEnabled(boleh);
        BtnKirim.setEnabled(boleh);
        BtnPatientKhusus.setEnabled(boleh);
        BtnVerif.setEnabled(boleh);
    }

    public void setNoRawat(String noRawat) {
        this.noRawatFilter = noRawat == null ? "" : noRawat.trim();
        TCari.setText(this.noRawatFilter);
        runBackground(() -> {
            tampil();
            SwingUtilities.invokeLater(() -> {
                if (tabMode.getRowCount() > 0) {
                    tbObat.setRowSelectionInterval(0, 0);
                    getData();
                } else if (!noRawatFilter.equals("")) {
                    isiFormDariData(helper.muatData(noRawatFilter), helper.muatTracking(noRawatFilter));
                }
            });
        });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String key = TCari.getText().trim();
        String statusFilter = cmbStatusFilter.getSelectedItem() + "";

        String sql = "select pm.tanggal, pm.jam, r.no_rawat, pm.no_rkm_medis, p.nm_pasien, p.jk, "
                + "ifnull(d.nm_dokter,'') as nm_dokter, ifnull(se.id_encounter,'') as id_encounter, "
                + "ifnull(ss.id_composition,'') as id_composition, ifnull(ss.status_kirim,'Belum') as status_kirim, "
                + "ifnull(ss.verif_icd_a,'') as verif_icd_a "
                + "from pasien_mati pm "
                + "inner join pasien p on p.no_rkm_medis=pm.no_rkm_medis "
                + "inner join reg_periksa r on r.no_rkm_medis=pm.no_rkm_medis "
                + "left join dokter d on d.kd_dokter=pm.kd_dokter "
                + "left join satu_sehat_encounter se on se.no_rawat=r.no_rawat "
                + "left join satu_sehat_smpk ss on ss.no_rawat=r.no_rawat "
                + "where (pm.tanggal between ? and ? or r.no_rawat=?) "
                + (key.equals("") ? "" : "and (r.no_rawat like ? or pm.no_rkm_medis like ? or p.nm_pasien like ?) ")
                + ("Semua".equals(statusFilter) ? "" : "and ifnull(ss.status_kirim,'Belum')=? ")
                + "order by pm.tanggal desc, r.tgl_registrasi desc, r.jam_reg desc";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            ps.setString(idx++, tgl1);
            ps.setString(idx++, tgl2);
            ps.setString(idx++, noRawatFilter);
            if (!key.equals("")) {
                String like = "%" + key + "%";
                ps.setString(idx++, like);
                ps.setString(idx++, like);
                ps.setString(idx++, like);
            }
            if (!"Semua".equals(statusFilter)) {
                ps.setString(idx++, statusFilter);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("tanggal"),
                        rs.getString("jam"),
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("jk"),
                        rs.getString("nm_dokter"),
                        rs.getString("id_encounter"),
                        rs.getString("id_composition"),
                        rs.getString("status_kirim"),
                        rs.getString("verif_icd_a")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampil SatuSehatKirimSMPK : " + e);
        }
        SwingUtilities.invokeLater(() -> LCount.setText("" + tabMode.getRowCount()));
    }

    private void getData() {
        int row = tbObat.getSelectedRow();
        if (row < 0) return;
        String noRawat = tabMode.getValueAt(row, 3) + "";
        isiFormDariData(helper.muatData(noRawat), helper.muatTracking(noRawat));
    }

    private void isiFormDariData(SatuSehatSMPKHelper.DataSMPK d, SatuSehatSMPKHelper.TrackingSMPK tr) {
        TNoRawat.setText(d.noRawat);
        TNoRM.setText(d.noRm);
        TNamaPasien.setText(d.nmPasien);
        TJK.setText(d.jkPasien);
        TTglMeninggal.setText(d.tglMeninggal);
        TJamMeninggal.setText(d.jamMeninggal);
        TKdDokter.setText(d.kdDokter);
        TNmDokter.setText(d.nmDokter);
        cmbDoA.setSelectedItem(d.isDoa);
        pilihByPrefix(cmbCaraMati, d.caraMatiKode);
        cmbTempatMeninggal.setSelectedItem(d.tempatMeninggal);
        TAlamatMeninggal.setText(d.alamatMeninggal);

        TPenyebabA.setText(d.penyebabA); TIntA.setText(fmtAngka(d.intervalANilai)); cmbUnitA.setSelectedItem(d.intervalAUnit);
        TPenyebabB.setText(d.penyebabB); TIntB.setText(fmtAngka(d.intervalBNilai)); cmbUnitB.setSelectedItem(d.intervalBUnit);
        TPenyebabC.setText(d.penyebabC); TIntC.setText(fmtAngka(d.intervalCNilai)); cmbUnitC.setSelectedItem(d.intervalCUnit);
        TPenyebabD.setText(d.penyebabD); TIntD.setText(fmtAngka(d.intervalDNilai)); cmbUnitD.setSelectedItem(d.intervalDUnit);
        TKondisiLain.setText(d.kondisiLain); TIntLain.setText(fmtAngka(d.intervalLainNilai)); cmbUnitLain.setSelectedItem(d.intervalLainUnit);

        cmbEksternalAda.setSelectedItem(d.eksternalAda);
        TEksternalTgl.setText(d.eksternalTgl);
        TEksternalDesk.setText(d.eksternalDeskripsi);
        pilihByPrefix(cmbEksternalTempat, d.eksternalTempatKode);

        cmbPrHamil1Thn.setSelectedItem(d.perempuanHamil1Thn);
        pilihByPrefix(cmbPrKondisi, d.perempuanKondisiKode);
        cmbPrKontribusi.setSelectedItem(d.perempuanHamilBerkontribusi);

        cmbJaninBayiAktif.setSelectedItem(d.janinBayiAktif);
        cmbBayiKembar.setSelectedItem(d.bayiKembar);
        cmbBayiLahirMati.setSelectedItem(d.bayiLahirMati);
        TBayiBertahanJam.setText(fmtAngka(d.bayiBertahanJam));
        TBayiJamLahir.setText(d.bayiJamLahir);
        TBayiBeratGram.setText(fmtAngka(d.bayiBeratLahirGram));
        TBayiUsiaHamil.setText(fmtAngka(d.bayiUsiaKehamilanMinggu));
        TBayiUsiaIbu.setText(d.bayiUsiaIbuTahun <= 0 ? "" : String.valueOf(d.bayiUsiaIbuTahun));
        pilihByPrefix(cmbBayiKondisiIbu, d.bayiKondisiIbuKode);

        cmbOperasi4Mgg.setSelectedItem(d.operasi4Minggu);
        TTglOperasi.setText(d.tglOperasi);
        TAlasanOperasi.setText(d.alasanOperasi);
        chkRekamMedis.setSelected("Ya".equalsIgnoreCase(d.dasarRekamMedis));
        chkPeriksaLuar.setSelected("Ya".equalsIgnoreCase(d.dasarPemeriksaanLuar));
        chkAutopsiForensik.setSelected("Ya".equalsIgnoreCase(d.dasarAutopsiForensik));
        chkAutopsiKlinis.setSelected("Ya".equalsIgnoreCase(d.dasarAutopsiKlinis));
        TDasarLainnya.setText(d.dasarLainnya);
        cmbHasilAutopsi.setSelectedItem(d.hasilAutopsiSmpk);

        TIdEncounter.setText(d.idEncounter);
        TIdComposition.setText(tr.idComposition);
        TStatusKirim.setText(tr.statusKirim);
        StringBuilder sb = new StringBuilder();
        sb.append("Obs Usia: ").append(tr.idObsUsia).append(" | Obs Tgl Mati: ").append(tr.idObsTglMeninggal)
          .append(" | Obs Cara Mati: ").append(tr.idObsCaraMati).append(" | Obs DoA: ").append(tr.idObsDoa).append("\n");
        sb.append("Obs Penyebab a: ").append(tr.idObsPenyebabA).append(" -> Verif Koder: ").append(tr.verifIcdA).append("\n");
        sb.append("Obs Penyebab b: ").append(tr.idObsPenyebabB).append(" -> Verif Koder: ").append(tr.verifIcdB).append("\n");
        sb.append("Obs Penyebab c: ").append(tr.idObsPenyebabC).append(" -> Verif Koder: ").append(tr.verifIcdC).append("\n");
        sb.append("Obs Penyebab d: ").append(tr.idObsPenyebabD).append(" -> Verif Koder: ").append(tr.verifIcdD).append("\n");
        sb.append("Obs Kondisi Lain: ").append(tr.idObsKondisiLain).append(" -> Verif Koder: ").append(tr.verifIcdLain).append("\n");
        if (!tr.pesanError.equals("")) {
            sb.append("Error Terakhir: ").append(tr.pesanError);
        }
        txtRingkasanVerif.setText(sb.toString());
    }

    private SatuSehatSMPKHelper.DataSMPK bacaFormKeData() {
        String noRawat = TNoRawat.getText().trim();
        SatuSehatSMPKHelper.DataSMPK d = helper.muatData(noRawat);
        d.noRawat = noRawat;
        d.noRm = TNoRM.getText().trim();
        d.nmPasien = TNamaPasien.getText().trim();
        d.jkPasien = TJK.getText().trim();
        d.tglMeninggal = TTglMeninggal.getText().trim();
        d.jamMeninggal = TJamMeninggal.getText().trim();
        d.kdDokter = TKdDokter.getText().trim();
        d.nmDokter = TNmDokter.getText().trim();
        d.isDoa = cmbDoA.getSelectedItem() + "";

        String[] cm = splitPipe(cmbCaraMati.getSelectedItem() + "");
        d.caraMatiKode = cm[0];
        d.caraMatiSystem = "39104002".equals(cm[0]) ? "http://snomed.info/sct" : "http://loinc.org";
        d.caraMatiDisplay = cm[1].replaceAll("\\s*\\(.*?\\)$", "");
        d.tempatMeninggal = cmbTempatMeninggal.getSelectedItem() + "";
        d.alamatMeninggal = TAlamatMeninggal.getText().trim();

        d.penyebabA = TPenyebabA.getText().trim();
        d.intervalANilai = parseDbl(TIntA.getText());
        d.intervalAUnit = cmbUnitA.getSelectedItem() + "";
        d.penyebabB = TPenyebabB.getText().trim();
        d.intervalBNilai = parseDbl(TIntB.getText());
        d.intervalBUnit = cmbUnitB.getSelectedItem() + "";
        d.penyebabC = TPenyebabC.getText().trim();
        d.intervalCNilai = parseDbl(TIntC.getText());
        d.intervalCUnit = cmbUnitC.getSelectedItem() + "";
        d.penyebabD = TPenyebabD.getText().trim();
        d.intervalDNilai = parseDbl(TIntD.getText());
        d.intervalDUnit = cmbUnitD.getSelectedItem() + "";
        d.kondisiLain = TKondisiLain.getText().trim();
        d.intervalLainNilai = parseDbl(TIntLain.getText());
        d.intervalLainUnit = cmbUnitLain.getSelectedItem() + "";

        d.eksternalAda = cmbEksternalAda.getSelectedItem() + "";
        d.eksternalTgl = TEksternalTgl.getText().trim();
        d.eksternalDeskripsi = TEksternalDesk.getText().trim();
        String[] et = splitPipe(cmbEksternalTempat.getSelectedItem() + "");
        d.eksternalTempatKode = "-".equals(et[0]) ? "" : et[0];
        d.eksternalTempatDisplay = "-".equals(et[0]) ? "" : et[1].replaceAll("\\s*\\(.*?\\)$", "");

        d.perempuanHamil1Thn = cmbPrHamil1Thn.getSelectedItem() + "";
        String[] pk = splitPipe(cmbPrKondisi.getSelectedItem() + "");
        d.perempuanKondisiKode = "-".equals(pk[0]) ? "" : pk[0];
        d.perempuanKondisiDisplay = "-".equals(pk[0]) ? "" : pk[1].replaceAll("\\s*\\(.*?\\)$", "");
        d.perempuanHamilBerkontribusi = cmbPrKontribusi.getSelectedItem() + "";

        d.janinBayiAktif = cmbJaninBayiAktif.getSelectedItem() + "";
        d.bayiKembar = cmbBayiKembar.getSelectedItem() + "";
        d.bayiLahirMati = cmbBayiLahirMati.getSelectedItem() + "";
        d.bayiBertahanJam = parseDbl(TBayiBertahanJam.getText());
        d.bayiJamLahir = TBayiJamLahir.getText().trim();
        d.bayiBeratLahirGram = parseDbl(TBayiBeratGram.getText());
        d.bayiUsiaKehamilanMinggu = parseDbl(TBayiUsiaHamil.getText());
        d.bayiUsiaIbuTahun = (int) parseDbl(TBayiUsiaIbu.getText());
        String[] bi = splitPipe(cmbBayiKondisiIbu.getSelectedItem() + "");
        d.bayiKondisiIbuKode = "-".equals(bi[0]) ? "" : bi[0];
        d.bayiKondisiIbuDisplay = "-".equals(bi[0]) ? "" : bi[1];

        d.operasi4Minggu = cmbOperasi4Mgg.getSelectedItem() + "";
        d.tglOperasi = TTglOperasi.getText().trim();
        d.alasanOperasi = TAlasanOperasi.getText().trim();
        d.dasarRekamMedis = chkRekamMedis.isSelected() ? "Ya" : "Tidak";
        d.dasarPemeriksaanLuar = chkPeriksaLuar.isSelected() ? "Ya" : "Tidak";
        d.dasarAutopsiForensik = chkAutopsiForensik.isSelected() ? "Ya" : "Tidak";
        d.dasarAutopsiKlinis = chkAutopsiKlinis.isSelected() ? "Ya" : "Tidak";
        d.dasarLainnya = TDasarLainnya.getText().trim();
        d.hasilAutopsiSmpk = cmbHasilAutopsi.getSelectedItem() + "";
        return d;
    }

    private void simpanForm() {
        if (TNoRawat.getText().trim().equals("")) {
            JOptionPane.showMessageDialog(this, "Pilih pasien meninggal dari tabel terlebih dahulu.");
            return;
        }
        SatuSehatSMPKHelper.DataSMPK d = bacaFormKeData();
        if (helper.simpanDataLokal(d)) {
            JOptionPane.showMessageDialog(this, "Data detail SMPK berhasil disimpan.");
            runBackground(() -> tampil());
        } else {
            JOptionPane.showMessageDialog(this, "Gagal menyimpan data SMPK. Pastikan tabel pasien_mati_smpk sudah tersedia.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void kirimTerpilihAtauForm() {
        runBackground(() -> {
            int sent = 0;
            StringBuilder msg = new StringBuilder();
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                if (Boolean.TRUE.equals(tabMode.getValueAt(r, 0))) {
                    String nr = tabMode.getValueAt(r, 3) + "";
                    SatuSehatSMPKHelper.DataSMPK d = nr.equals(TNoRawat.getText().trim())
                            ? bacaFormKeData() : helper.muatData(nr);
                    SatuSehatSMPKHelper.HasilKirimSMPK res = helper.kirimSMPK(d);
                    msg.append("- ").append(nr).append(": ").append(res.pesan).append("\n");
                    if (res.sukses) sent++;
                }
            }
            if (msg.length() == 0 && !TNoRawat.getText().trim().equals("")) {
                SatuSehatSMPKHelper.HasilKirimSMPK res = helper.kirimSMPK(bacaFormKeData());
                msg.append(res.pesan);
                if (res.sukses) sent++;
            }
            final String finalMsg = msg.length() == 0 ? "Tidak ada data yang dipilih." : msg.toString();
            final String nrCurrent = TNoRawat.getText().trim();
            final int finalSent = sent;
            tampil();
            SwingUtilities.invokeLater(() -> {
                if (!nrCurrent.equals("")) {
                    isiFormDariData(helper.muatData(nrCurrent), helper.muatTracking(nrCurrent));
                }
                JOptionPane.showMessageDialog(this, finalMsg, "Hasil Kirim SMPK (" + finalSent + " sukses)", JOptionPane.INFORMATION_MESSAGE);
            });
        });
    }

    private void cekVerifikasiTerpilih() {
        final String nr = TNoRawat.getText().trim();
        if (nr.equals("")) {
            JOptionPane.showMessageDialog(this, "Pilih pasien terlebih dahulu.");
            return;
        }
        runBackground(() -> {
            String ringkasan = helper.cekVerifikasiCentralKoder(nr);
            tampil();
            SwingUtilities.invokeLater(() -> {
                isiFormDariData(helper.muatData(nr), helper.muatTracking(nr));
                JOptionPane.showMessageDialog(this, ringkasan, "Verifikasi Kode Central Koder Kemenkes", JOptionPane.INFORMATION_MESSAGE);
            });
        });
    }

    private void dialogPatientKhusus() {
        String nr = TNoRawat.getText().trim();
        String rm = TNoRM.getText().trim();
        if (nr.equals("") || rm.equals("")) {
            JOptionPane.showMessageDialog(this, "Pilih pasien di tabel terlebih dahulu.");
            return;
        }
        String[] opsi = {"NIK Sementara (Jenazah Tanpa Identitas)", "Paspor (WNA)"};
        int pilih = JOptionPane.showOptionDialog(this,
                "Pilih jenis pendaftaran Patient khusus SATUSEHAT untuk " + TNamaPasien.getText() + ":",
                "Registrasi Patient Khusus SMPK", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, opsi, opsi[0]);
        if (pilih < 0) return;
        String jenis = pilih == 1 ? "paspor" : "nik-sementara";
        String valId = JOptionPane.showInputDialog(this, "Masukkan " + (pilih == 1 ? "Nomor Paspor WNA" : "NIK Sementara (mis. 0-1000000309-26-001)") + ":");
        if (valId == null || valId.trim().isEmpty()) return;

        runBackground(() -> {
            try {
                SatuSehatSMPKHelper.DataSMPK d = helper.muatData(nr);
                String ihs = helper.createPatientJenazahKhusus(nr, rm, jenis, valId.trim(),
                        d.nmPasien, d.jkPasien, d.tglLahir, d.alamatMeninggal, true);
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        ihs.isEmpty() ? "Gagal mendaftarkan Patient." : "Berhasil terdaftar dengan IHS Patient: " + ihs));
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Gagal: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
            }
        });
    }

    private void isForm() {
        PanelInput.setPreferredSize(new Dimension(960, ChkInput.isSelected() ? 315 : 24));
        tabDetail.setVisible(ChkInput.isSelected());
        PanelInput.revalidate();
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

    private widget.TextBox mkBox(boolean editable, int width) {
        widget.TextBox t = new widget.TextBox();
        t.setEditable(editable);
        t.setPreferredSize(new Dimension(width, 23));
        return t;
    }

    private widget.ComboBox mkCombo(String[] items, int width) {
        widget.ComboBox c = new widget.ComboBox();
        c.setModel(new javax.swing.DefaultComboBoxModel<>(items));
        c.setPreferredSize(new Dimension(width, 23));
        return c;
    }

    private widget.Label label(String txt) {
        widget.Label l = new widget.Label();
        l.setText(txt);
        return l;
    }

    private JPanel rowPanel(java.awt.Component... comps) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        p.setOpaque(false);
        for (java.awt.Component c : comps) p.add(c);
        return p;
    }

    private void addRow(JPanel parent, int y, String lbl1, java.awt.Component c1, String lbl2, java.awt.Component c2) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 5, 3, 5);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridy = y;
        gbc.gridx = 0; parent.add(label(lbl1), gbc);
        gbc.gridx = 1; parent.add(c1, gbc);
        gbc.gridx = 2; parent.add(label(lbl2), gbc);
        gbc.gridx = 3; parent.add(c2, gbc);
    }

    private void pilihByPrefix(widget.ComboBox cmb, String kode) {
        if (kode == null || kode.trim().isEmpty()) {
            cmb.setSelectedIndex(0);
            return;
        }
        for (int i = 0; i < cmb.getItemCount(); i++) {
            String it = cmb.getItemAt(i) + "";
            if (it.startsWith(kode + "|") || it.equals(kode)) {
                cmb.setSelectedIndex(i);
                return;
            }
        }
    }

    private String[] splitPipe(String val) {
        int idx = val.indexOf('|');
        if (idx < 0) return new String[]{val, val};
        return new String[]{val.substring(0, idx), val.substring(idx + 1)};
    }

    private double parseDbl(String s) {
        try {
            return s == null || s.trim().isEmpty() ? 0 : Double.parseDouble(s.trim().replace(",", "."));
        } catch (Exception e) {
            return 0;
        }
    }

    private String fmtAngka(double d) {
        if (d <= 0) return "";
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.valueOf(d);
    }
}
