/*
  By Mas Elkhanza
  Orchestrator Pengiriman Batch & FHIR Document Bundle SATUSEHAT (Multi-Resource Kirim Sekaligus).
  Mendukung 3 Tab (Rawat Jalan, IGD, Rawat Inap), 19 Tombol Aksi Vertikal, dan Panel Detail Status Kunjungan.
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
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import surat.SuratPersetujuanPenolakanTindakan;

public final class SatuSehatKirimBundel extends javax.swing.JDialog {
    private DefaultTableModel tabModeRalan, tabModeIGD, tabModeRanap;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private String link = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private SatuSehatEpisodeOfCareHelper episodeHelper = new SatuSehatEpisodeOfCareHelper();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // UI Components
    private widget.InternalFrame internalFrame1;
    private JTabbedPane tabPane;
    private widget.Table tbRalan, tbIGD, tbRanap;
    private widget.TextBox TCari;
    private widget.Button BtnCari, BtnKirim, BtnPrint, BtnAll, BtnKeluar;
    private widget.ComboBox cmbStatus;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount;
    private JPopupMenu jPopupMenu1;
    private JMenuItem ppPilihSemua, ppBersihkan, ppKirimObservation, ppKirimANC, ppKirimINC, ppKirimSHK, ppKirimNeonatus, ppKirimKeperawatan, ppTutupEpisodeKehamilan, ppKirimSMPK, ppOutcomeIGD;
    private widget.editorpane LoadHTML;

    // Detail Panel Right Labels
    private JLabel lblNoSEP, lblNoRawat, lblPasien, lblNIK, lblPoli, lblTglReg, lblEncounter, lblDiagnosa, lblProsedur, lblObservation, lblComposition, lblANC, lblINC, lblEpisode;
    private JTextArea txtStatusSatuSehat;

    public SatuSehatKirimBundel(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(1100, 680);
        
        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notifikasi URL FHIR SatuSehat : " + e);
        }
        autoCreateDatabaseTable();
    }

    private void autoCreateDatabaseTable() {
        // Pembuatan tabel dipindahkan ke create_tables_from_src.sql
    }

    public void isCek() {
        BtnPrint.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin());
        BtnKirim.setEnabled(akses.getsatu_sehat_bundle_klaim() || akses.getadmin() || akses.getsatu_sehat_kirim_encounter());
    }

    private void initComponents() {
        jPopupMenu1 = new JPopupMenu();
        ppPilihSemua = new JMenuItem("Pilih Semua");
        ppPilihSemua.addActionListener(e -> pilihSemua(true));
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan = new JMenuItem("Hilangkan Pilihan");
        ppBersihkan.addActionListener(e -> pilihSemua(false));
        jPopupMenu1.add(ppBersihkan);

        ppKirimObservation = new JMenuItem("Kirim Observation TTV (Tanda Vital)");
        ppKirimObservation.addActionListener(e -> kirimHanyaObservation());
        jPopupMenu1.add(ppKirimObservation);

        ppKirimANC = new JMenuItem("Kirim Status Obstetri / ANC");
        ppKirimANC.addActionListener(e -> kirimHanyaANC());
        jPopupMenu1.add(ppKirimANC);

        ppKirimINC = new JMenuItem("Kirim Pelayanan Persalinan / INC");
        ppKirimINC.addActionListener(e -> kirimHanyaINC());
        jPopupMenu1.add(ppKirimINC);

        ppKirimSHK = new JMenuItem("Kirim Skrining SHK (Hipotiroid Kongenital)");
        ppKirimSHK.addActionListener(e -> kirimHanyaSHK());
        jPopupMenu1.add(ppKirimSHK);

        ppKirimNeonatus = new JMenuItem("Kirim Use Case Neonatus (BBL / Awal Medis)");
        ppKirimNeonatus.addActionListener(e -> kirimHanyaNeonatus());
        jPopupMenu1.add(ppKirimNeonatus);

        ppKirimKeperawatan = new JMenuItem("Kirim Keperawatan (FamilyHistory / Goal / RiskAssessment)");
        ppKirimKeperawatan.addActionListener(e -> kirimHanyaKeperawatan());
        jPopupMenu1.add(ppKirimKeperawatan);

        ppTutupEpisodeKehamilan = new JMenuItem("Tutup Episode Kehamilan Ibu (PATCH)");
        ppTutupEpisodeKehamilan.addActionListener(e -> tutupEpisodeKehamilanTerpilih());
        jPopupMenu1.add(ppTutupEpisodeKehamilan);

        ppKirimSMPK = new JMenuItem("Kirim SMPK (Sertifikat Medis Penyebab Kematian)");
        ppKirimSMPK.addActionListener(e -> bukaSMPKTerpilih());
        jPopupMenu1.add(ppKirimSMPK);

        ppOutcomeIGD = new JMenuItem("Set Outcome IGD & Update Encounter (Luka / False Emergency / DOA)");
        ppOutcomeIGD.addActionListener(e -> updateOutcomeIgdTerpilih());
        jPopupMenu1.add(ppOutcomeIGD);

        LoadHTML = new widget.editorpane();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(240, 245, 235)),
            "::[ Kirim Bundel SatuSehat (Rawat Jalan / IGD / Rawat Inap) ]::",
            TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // 1. Tabbed Pane (Top Left Area)
        tabPane = new JTabbedPane();
        
        tbRalan = createTable();
        tbIGD = createTable();
        tbRanap = createTable();

        tabModeRalan = (DefaultTableModel) tbRalan.getModel();
        tabModeIGD = (DefaultTableModel) tbIGD.getModel();
        tabModeRanap = (DefaultTableModel) tbRanap.getModel();

        widget.ScrollPane spRalan = new widget.ScrollPane(); spRalan.setViewportView(tbRalan);
        widget.ScrollPane spIGD = new widget.ScrollPane(); spIGD.setViewportView(tbIGD);
        widget.ScrollPane spRanap = new widget.ScrollPane(); spRanap.setViewportView(tbRanap);

        tabPane.addTab("Rawat Jalan", spRalan);
        tabPane.addTab("IGD", spIGD);
        tabPane.addTab("Rawat Inap", spRanap);

        tabPane.addChangeListener(e -> runBackground(() -> tampil()));

        // 2. Middle Panel: 24 Vertical Buttons Panel ("Detail Kunjungan")
        JPanel panelMiddle = new JPanel();
        panelMiddle.setLayout(new BorderLayout());
        panelMiddle.setBorder(javax.swing.BorderFactory.createTitledBorder("Detail Kunjungan"));
        panelMiddle.setPreferredSize(new Dimension(170, 500));

        JPanel panelBtnList = new JPanel();
        panelBtnList.setLayout(new GridLayout(27, 1, 2, 2));

        String[] btnNames = {
            "SEP", "Encounter", "Condition", "Procedure", "SPRI",
            "Resume Medis", "Laporan Operasi", "Laporan Tindakan", "Laporan Anestesi", "Persalinan / INC",
            "Skrining SHK", "Persetujuan / Consent",
            "Alkes", "Obat", "Obat Kronis",
            "Obs TTV", "Obs Lab PK", "Obs Lab MB", "Obs Radiologi",
            "USG", "SOAPIE", "Endoskopi", "Dokumen DICOM", "Status Obstetri / ANC",
            "RPK (FamilyHistory)", "Goal Keperawatan", "Risk Assessment"
        };

        Color[] softColors = {
            new Color(180, 205, 255), // 1. SEP: Rich Lavender Blue
            new Color(125, 210, 252), // 2. Encounter: Rich Sky Blue
            new Color(253, 164, 175), // 3. Condition: Rich Rose Coral
            new Color(252, 211, 77),  // 4. Procedure: Rich Warm Gold
            new Color(110, 231, 183), // 5. SPRI: Rich Emerald Mint
            new Color(196, 181, 253), // 6. Resume Medis: Rich Soft Violet
            new Color(253, 186, 116), // 7. Laporan Operasi: Rich Peach Orange
            new Color(216, 180, 254), // 8. Laporan Tindakan: Rich Purple Lilac
            new Color(94, 234, 212),  // 9. Laporan Anestesi: Rich Aqua Teal
            new Color(249, 168, 212), // 10. Laporan Persalinan: Rich Pastel Pink
            new Color(165, 180, 252), // 11. Skrining SHK: Rich Baby Periwinkle
            new Color(103, 232, 249), // 12. Persetujuan / Consent: Rich Bright Turquoise
            new Color(203, 213, 225), // 13. Alkes: Rich Slate Gray
            new Color(190, 242, 100), // 14. Obat: Rich Lime Green
            new Color(253, 224, 71),  // 15. Obat Kronis: Rich Warm Yellow
            new Color(251, 191, 36),  // 16. Obs TTV: Rich Warm Amber
            new Color(147, 197, 253), // 17. Obs Lab PK: Rich Cerulean Blue
            new Color(167, 243, 208), // 18. Obs Lab MB: Rich Mint Green
            new Color(216, 180, 254), // 19. Obs Radiologi: Rich Lilac Violet
            new Color(165, 180, 252), // 20. USG: Rich Periwinkle
            new Color(254, 215, 170), // 21. SOAPIE: Rich Sunset Orange
            new Color(94, 234, 212),  // 22. Endoskopi: Rich Seafoam Green
            new Color(148, 163, 184), // 23. Dokumen DICOM: Rich Steel Gray
            new Color(244, 114, 182), // 24. Status Obstetri / ANC: Rich Rose Pink
            new Color(134, 239, 172), // 25. RPK (FamilyHistory): Soft Mint
            new Color(125, 211, 252), // 26. Goal Keperawatan: Soft Cyan
            new Color(253, 186, 116)  // 27. Risk Assessment: Soft Amber
        };

        for (int bIdx = 0; bIdx < btnNames.length; bIdx++) {
            final int btnId = bIdx + 1;
            final String bName = btnNames[bIdx];
            widget.Button btnAct = new widget.Button();
            btnAct.setText(bName);
            btnAct.setFont(new Font("Tahoma", Font.BOLD, 10));
            btnAct.setGlassColor(softColors[bIdx]);
            btnAct.setBackground(softColors[bIdx]);
            btnAct.setForeground(new Color(30, 41, 59)); // Slate dark readable text
            btnAct.setPreferredSize(new Dimension(150, 24));
            btnAct.addActionListener(e -> triggerVerticalAction(btnId, bName));
            panelBtnList.add(btnAct);
        }

        JScrollPane scrollBtn = new JScrollPane(panelBtnList);
        scrollBtn.setBorder(null);
        panelMiddle.add(scrollBtn, BorderLayout.CENTER);

        // 3. Right Panel: Patient Detail & Status Display
        JPanel panelRight = new JPanel();
        panelRight.setLayout(new BorderLayout(5, 5));
        panelRight.setBorder(javax.swing.BorderFactory.createTitledBorder("Informasi Status Kunjungan"));
        panelRight.setPreferredSize(new Dimension(300, 500));

        JPanel panelInfoText = new JPanel(new GridLayout(13, 2, 2, 2));
        lblNoSEP = new JLabel("-");
        lblNoRawat = new JLabel("-");
        lblPasien = new JLabel("-");
        lblNIK = new JLabel("-");
        lblPoli = new JLabel("-");
        lblTglReg = new JLabel("-");
        lblEncounter = new JLabel("-");
        lblDiagnosa = new JLabel("-");
        lblProsedur = new JLabel("-");
        lblObservation = new JLabel("-");
        lblComposition = new JLabel("-");
        lblANC = new JLabel("-");
        lblINC = new JLabel("-");
        lblEpisode = new JLabel("-");

        panelInfoText.add(new JLabel("No. SEP :")); panelInfoText.add(lblNoSEP);
        panelInfoText.add(new JLabel("No. Rawat :")); panelInfoText.add(lblNoRawat);
        panelInfoText.add(new JLabel("Pasien :")); panelInfoText.add(lblPasien);
        panelInfoText.add(new JLabel("NIK :")); panelInfoText.add(lblNIK);
        panelInfoText.add(new JLabel("Poli / Ruang :")); panelInfoText.add(lblPoli);
        panelInfoText.add(new JLabel("Tgl. Registrasi :")); panelInfoText.add(lblTglReg);
        panelInfoText.add(new JLabel("Encounter :")); panelInfoText.add(lblEncounter);
        panelInfoText.add(new JLabel("Diagnosa :")); panelInfoText.add(lblDiagnosa);
        panelInfoText.add(new JLabel("Prosedur :")); panelInfoText.add(lblProsedur);
        panelInfoText.add(new JLabel("Observation :")); panelInfoText.add(lblObservation);
        panelInfoText.add(new JLabel("Composition :")); panelInfoText.add(lblComposition);
        panelInfoText.add(new JLabel("Obstetri / ANC :")); panelInfoText.add(lblANC);
        panelInfoText.add(new JLabel("Persalinan / INC :")); panelInfoText.add(lblINC);
        panelInfoText.add(new JLabel("EpisodeOfCare :")); panelInfoText.add(lblEpisode);

        panelRight.add(panelInfoText, BorderLayout.NORTH);

        txtStatusSatuSehat = new JTextArea();
        txtStatusSatuSehat.setEditable(false);
        txtStatusSatuSehat.setFont(new Font("Tahoma", 0, 10));
        txtStatusSatuSehat.setText("Status Kirim SatuSehat:\nPilih kunjungan di tabel untuk melihat status detail.");

        panelRight.add(new JScrollPane(txtStatusSatuSehat), BorderLayout.CENTER);

        // Split Main Panel (Tab Panel + Middle Panel + Right Panel)
        JPanel panelCenter = new JPanel(new BorderLayout(5, 5));
        panelCenter.add(tabPane, BorderLayout.CENTER);
        panelCenter.add(panelMiddle, BorderLayout.EAST);

        JPanel panelMainCenter = new JPanel(new BorderLayout(5, 5));
        panelMainCenter.add(panelCenter, BorderLayout.CENTER);
        panelMainCenter.add(panelRight, BorderLayout.EAST);

        internalFrame1.add(panelMainCenter, BorderLayout.CENTER);

        // 4. Bottom Control Panel
        JPanel jPanel3 = new JPanel(new BorderLayout(1, 1));
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new Dimension(44, 100));

        widget.panelisi panelGlass8 = new widget.panelisi();
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        JLabel jLabel7 = new widget.Label(); jLabel7.setText("Record :"); jLabel7.setPreferredSize(new Dimension(50, 23));
        panelGlass8.add(jLabel7);

        LCount = new widget.Label(); LCount.setText("0"); LCount.setPreferredSize(new Dimension(60, 23));
        panelGlass8.add(LCount);

        BtnKirim = new widget.Button();
        BtnKirim.setIcon(new ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim Bundel");
        BtnKirim.setPreferredSize(new Dimension(130, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimBundel()));
        panelGlass8.add(BtnKirim);

        BtnPrint = new widget.Button();
        BtnPrint.setIcon(new ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setText("Cetak");
        BtnPrint.setPreferredSize(new Dimension(90, 30));
        BtnPrint.addActionListener(e -> cetakBundel());
        panelGlass8.add(BtnPrint);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua");
        BtnAll.setPreferredSize(new Dimension(90, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); });
        panelGlass8.add(BtnAll);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setPreferredSize(new Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        widget.panelisi panelGlass9 = new widget.panelisi();
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        widget.Label jLabel15 = new widget.Label(); jLabel15.setText("Tgl. Registrasi :"); jLabel15.setPreferredSize(new Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1 = new widget.Tanggal(); DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        widget.Label jLabel17 = new widget.Label(); jLabel17.setText("s.d."); jLabel17.setPreferredSize(new Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2 = new widget.Tanggal(); DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        widget.Label jLabel16 = new widget.Label(); jLabel16.setText("Key Word :"); jLabel16.setPreferredSize(new Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari = new widget.TextBox(); TCari.setPreferredSize(new Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        panelGlass9.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setText("Tampilkan");
        BtnCari.setPreferredSize(new Dimension(100, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(BtnCari);

        widget.Label jLabel18 = new widget.Label(); jLabel18.setText("Status :"); jLabel18.setPreferredSize(new Dimension(50, 23));
        panelGlass9.add(jLabel18);

        cmbStatus = new widget.ComboBox();
        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Belum Terkirim", "Sudah Terkirim", "Semua" }));
        cmbStatus.setPreferredSize(new Dimension(120, 23));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(cmbStatus);

        jPanel3.add(panelGlass9, BorderLayout.PAGE_START);
        jPanel3.add(panelGlass8, BorderLayout.CENTER);

        internalFrame1.add(jPanel3, BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, BorderLayout.CENTER);

        pack();
    }

    private widget.Table createTable() {
        DefaultTableModel model = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Poliklinik / Ruang", "Encounter", "Condition", "Procedure", "Observation", "Composition", "Status Bundel"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };

        widget.Table table = new widget.Table();
        table.setModel(model);
        table.setPreferredScrollableViewportSize(new Dimension(500, 500));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setComponentPopupMenu(jPopupMenu1);

        int[] w = {20, 85, 120, 80, 160, 120, 140, 105, 105, 105, 120, 105, 120};
        for (int idx = 0; idx < w.length; idx++) {
            table.getColumnModel().getColumn(idx).setPreferredWidth(w[idx]);
        }
        table.setDefaultRenderer(Object.class, new WarnaTable());
        table.getSelectionModel().addListSelectionListener(e -> updateSelectedRowDetail(table));
        return table;
    }

    private void updateSelectedRowDetail(widget.Table table) {
        int row = table.getSelectedRow();
        if (row >= 0) {
            String noRawat = table.getValueAt(row, 2).toString();
            String nmPasien = table.getValueAt(row, 4).toString();
            String nik = table.getValueAt(row, 5).toString();
            String poli = table.getValueAt(row, 6).toString();
            String tglReg = table.getValueAt(row, 1).toString();
            String enc = table.getValueAt(row, 7).toString();
            String obs = table.getValueAt(row, 10).toString();

            lblNoRawat.setText(noRawat);
            lblPasien.setText(nmPasien);
            lblNIK.setText(nik);
            lblPoli.setText(poli);
            lblTglReg.setText(tglReg);
            lblEncounter.setText(enc);
            lblObservation.setText(obs != null && !obs.trim().isEmpty() ? obs : "-");
            lblObservation.setToolTipText(obs);

            // No. SEP dari bridging_sep atau bridging_sep_internal
            String noSep = Sequel.cariIsi("select no_sep from bridging_sep where no_rawat=? limit 1", noRawat);
            if (noSep == null || noSep.trim().isEmpty()) {
                noSep = Sequel.cariIsi("select no_sep from bridging_sep_internal where no_rawat=? limit 1", noRawat);
            }
            lblNoSEP.setText(noSep != null && !noSep.trim().isEmpty() ? noSep : "-");

            // Diagnosa ICD-10
            String diag = Sequel.cariIsi(
                "select group_concat(concat(diagnosa_pasien.kd_penyakit, ' (', ifnull(penyakit.nm_penyakit,''), ')') separator ', ') " +
                "from diagnosa_pasien left join penyakit on diagnosa_pasien.kd_penyakit=penyakit.kd_penyakit " +
                "where diagnosa_pasien.no_rawat=?", noRawat
            );
            lblDiagnosa.setText(diag != null && !diag.trim().isEmpty() ? diag : "-");
            lblDiagnosa.setToolTipText(diag);

            // Prosedur ICD-9
            String proc = Sequel.cariIsi(
                "select group_concat(concat(prosedur_pasien.kode, ' (', ifnull(icd9.deskripsi_panjang,''), ')') separator ', ') " +
                "from prosedur_pasien left join icd9 on prosedur_pasien.kode=icd9.kode " +
                "where prosedur_pasien.no_rawat=?", noRawat
            );
            lblProsedur.setText(proc != null && !proc.trim().isEmpty() ? proc : "-");
            lblProsedur.setToolTipText(proc);

            // Composition Resource
            String comp = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? limit 1", noRawat);
            if (comp == null || comp.trim().isEmpty()) {
                comp = Sequel.cariIsi("select id_composition from satu_sehat_rme_rawat_jalan where no_rawat=? limit 1", noRawat);
            }
            if (comp == null || comp.trim().isEmpty()) {
                comp = Sequel.cariIsi("select id_composition from satu_sehat_rme_rawat_inap where no_rawat=? limit 1", noRawat);
            }
            if (comp == null || comp.trim().isEmpty()) {
                comp = Sequel.cariIsi("select id_composition from satu_sehat_triase_igd where no_rawat=? limit 1", noRawat);
            }
            if (comp == null || comp.trim().isEmpty()) {
                comp = Sequel.cariIsi("select id_composition from satu_sehat_laporan_tindakan where no_rawat=? limit 1", noRawat);
            }
            if (comp == null || comp.trim().isEmpty()) {
                comp = Sequel.cariIsi("select id_composition from satu_sehat_persetujuan_penolakan_tindakan where no_rawat=? and ifnull(id_composition,'')!='' limit 1", noRawat);
            }
            lblComposition.setText(comp != null && !comp.trim().isEmpty() ? comp : "-");
            lblComposition.setToolTipText(comp);

            // Status Obstetri & ANC
            int sentANC = Sequel.cariInteger("select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and ifnull(id_observation,'')!=''", noRawat);
            if (sentANC > 0) {
                lblANC.setText(sentANC + " Obs Terkirim");
            } else {
                boolean adaDataANC = (Sequel.cariInteger("select count(no_rawat) from penilaian_awal_keperawatan_kebidanan where no_rawat=?", noRawat) > 0)
                    || (Sequel.cariInteger("select count(no_rawat) from penilaian_awal_keperawatan_kebidanan_ranap where no_rawat=?", noRawat) > 0)
                    || (Sequel.cariInteger("select count(no_rawat) from penilaian_medis_ralan_kandungan where no_rawat=?", noRawat) > 0)
                    || (Sequel.cariInteger("select count(no_rawat) from penilaian_medis_ranap_kandungan where no_rawat=?", noRawat) > 0);
                lblANC.setText(adaDataANC ? "Ada Data (Belum Terkirim)" : "-");
            }
            lblANC.setToolTipText(lblANC.getText());

            // Status Persalinan & INC
            String compINC = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? and coding_code='57074-7' limit 1", noRawat);
            if (compINC == null || compINC.trim().isEmpty()) {
                compINC = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? and title like '%Persalinan%' limit 1", noRawat);
            }
            int obsINC = Sequel.cariInteger("select count(distinct kode_loinc) from satu_sehat_observation_anc where no_rawat=? and kode_loinc in ('57071-3','9272-6','9274-2','9271-8') and ifnull(id_observation,'')!=''", noRawat);
            if (compINC != null && !compINC.trim().isEmpty()) {
                lblINC.setText("Terkirim (" + (obsINC > 0 ? obsINC + " Obs + " : "") + "Comp)");
            } else if (obsINC > 0) {
                lblINC.setText(obsINC + " Obs Terkirim");
            } else {
                boolean adaDataINC = (Sequel.cariInteger("select count(no_rawat) from catatan_persalinan where no_rawat=?", noRawat) > 0)
                    || (Sequel.cariInteger("select count(no_rawat) from penilaian_bayi_baru_lahir where no_rawat=?", noRawat) > 0)
                    || (Sequel.cariInteger("select count(bbl.no_rawat) from penilaian_bayi_baru_lahir bbl inner join reg_periksa r on r.no_rkm_medis=bbl.no_rkm_medis_ibu where r.no_rawat=?", noRawat) > 0);
                lblINC.setText(adaDataINC ? "Ada Data (Belum Terkirim)" : "-");
            }
            lblINC.setToolTipText(lblINC.getText());

            // EpisodeOfCare
            String epInfo = Sequel.cariIsi("select concat(tipe, ' (', id_episodeofcare, ')') from satu_sehat_episodeofcare where no_rawat=? limit 1", noRawat);
            if (epInfo == null || epInfo.trim().isEmpty()) {
                String noRm = table.getValueAt(row, 3).toString();
                epInfo = Sequel.cariIsi(
                    "select concat(sse.tipe, ' (', sse.id_episodeofcare, ')') from satu_sehat_episodeofcare sse " +
                    "inner join reg_periksa rp on sse.no_rawat=rp.no_rawat where rp.no_rkm_medis=? order by rp.tgl_registrasi desc limit 1", noRm
                );
            }
            lblEpisode.setText(epInfo != null && !epInfo.trim().isEmpty() ? epInfo : "-");
            lblEpisode.setToolTipText(lblEpisode.getText());

            tampilKelengkapan(noRawat);
        }
    }

    private void tampilKelengkapan(final String noRawat) {
        final boolean ranap = tabPane.getSelectedIndex() == 2;
        txtStatusSatuSehat.setText("Memeriksa kelengkapan bundel " + noRawat + " ...");
        new Thread(() -> {
            final String hasil = SatuSehatBundelKelengkapan.ringkas(noRawat, ranap);
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (noRawat.equals(lblNoRawat.getText())) {
                    txtStatusSatuSehat.setText("Kelengkapan Bundel " + noRawat + ":\n" + hasil);
                    txtStatusSatuSehat.setCaretPosition(0);
                }
            });
        }).start();
    }

    private void triggerVerticalAction(int btnId, String btnName) {
        widget.Table activeTable = getActiveTable();
        int row = activeTable.getSelectedRow();
        if (row < 0) {
            fungsi.validasi.showMessage( "Silahkan pilih baris pasien di tabel terlebih dahulu!");
            return;
        }
        String noRawat = activeTable.getValueAt(row, 2).toString();
        int selTab = tabPane.getSelectedIndex();

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            switch (btnId) {
                case 1: // SEP
                    BPJSDataSEP sep = new BPJSDataSEP(null, false);
                    sep.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    sep.setLocationRelativeTo(internalFrame1);
                    sep.setVisible(true);
                    break;
                case 2: // Encounter
                    SatuSehatKirimEncounter enc = new SatuSehatKirimEncounter(null, false);
                    enc.isCek();
                    enc.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    enc.setLocationRelativeTo(internalFrame1);
                    enc.setVisible(true);
                    break;
                case 3: // Condition
                    SatuSehatKirimCondition cond = new SatuSehatKirimCondition(null, false);
                    cond.isCek();
                    cond.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    cond.setLocationRelativeTo(internalFrame1);
                    cond.setVisible(true);
                    break;
                case 4: // Procedure
                    SatuSehatKirimProcedure proc = new SatuSehatKirimProcedure(null, false);
                    proc.isCek();
                    proc.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    proc.setLocationRelativeTo(internalFrame1);
                    proc.setVisible(true);
                    break;
                case 5: // SPRI
                    SatuSehatKirimSPRI spri = new SatuSehatKirimSPRI(null, false);
                    spri.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    spri.setLocationRelativeTo(internalFrame1);
                    spri.setVisible(true);
                    break;
                case 6: // Resume Medis
                    if (selTab == 2) {
                        SatuSehatKirimResumeMedisRanap resRanap = new SatuSehatKirimResumeMedisRanap(null, false);
                        resRanap.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        resRanap.setLocationRelativeTo(internalFrame1);
                        resRanap.setVisible(true);
                    } else {
                        SatuSehatKirimResumeMedisRajal resRajal = new SatuSehatKirimResumeMedisRajal(null, false);
                        resRajal.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        resRajal.setLocationRelativeTo(internalFrame1);
                        resRajal.setVisible(true);
                    }
                    break;
                case 7: // Laporan Operasi
                    SatuSehatKirimLaporanOperasi op = new SatuSehatKirimLaporanOperasi(null, false);
                    op.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    op.setLocationRelativeTo(internalFrame1);
                    op.setVisible(true);
                    break;
                case 8: // Laporan Tindakan
                    SatuSehatKirimLaporanTindakan tind = new SatuSehatKirimLaporanTindakan(null, false);
                    tind.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    tind.setLocationRelativeTo(internalFrame1);
                    tind.setVisible(true);
                    break;
                case 9: // Laporan Anestesi
                    SatuSehatKirimResumeAnestesi anest = new SatuSehatKirimResumeAnestesi(null, false);
                    anest.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    anest.setLocationRelativeTo(internalFrame1);
                    anest.setVisible(true);
                    break;
                case 10: // Persalinan / INC
                    SatuSehatKirimLaporanPersalinan partus = new SatuSehatKirimLaporanPersalinan(null, false);
                    partus.isCek();
                    partus.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    partus.setLocationRelativeTo(internalFrame1);
                    partus.setNoRawat(noRawat);
                    partus.setVisible(true);
                    break;
                case 11: // Skrining SHK
                    SatuSehatSHKHelper.ensureTable(koneksi);
                    int countSHK = Sequel.cariInteger("select count(no_rawat) from skrining_hipotiroid_kongenital where no_rawat=?", noRawat);
                    String tglSHK = Sequel.cariIsi("select tanggal from skrining_hipotiroid_kongenital where no_rawat=? order by tanggal desc limit 1", noRawat);
                    String waktuSHK = Sequel.cariIsi("select waktu_pengambilan from skrining_hipotiroid_kongenital where no_rawat=? order by tanggal desc limit 1", noRawat);
                    String tsh = Sequel.cariIsi("select kadar_tsh from skrining_hipotiroid_kongenital where no_rawat=? order by tanggal desc limit 1", noRawat);
                    String statusKirimSHK = Sequel.cariIsi("select status_kirim from satu_sehat_shk where no_rawat=? order by tanggal desc limit 1", noRawat);
                    String idDrSHK = Sequel.cariIsi("select id_diagnosticreport from satu_sehat_shk where no_rawat=? order by tanggal desc limit 1", noRawat);
                    Object[] opsiSHK = {"Buka Form Kirim SHK", "Tutup"};
                    int pilihSHK = JOptionPane.showOptionDialog(
                        null,
                        "Status Skrining Hipotiroid Kongenital (SHK) Pasien " + noRawat + ":\n" +
                        "• Data Form SHK Digital : " + (countSHK > 0 ? "Tersedia (" + countSHK + " record)" : "Belum Diisi / Belum Ada") + "\n" +
                        "• Tgl Skrining & Waktu Ambil : " + (tglSHK == null || tglSHK.trim().isEmpty() ? "-" : tglSHK) +
                        (waktuSHK == null || waktuSHK.trim().isEmpty() ? "" : " (" + waktuSHK + ")") + "\n" +
                        "• Kadar TSH : " + (tsh == null || tsh.trim().isEmpty() ? "-" : tsh) + "\n" +
                        "• Status SATUSEHAT : " + (statusKirimSHK == null || statusKirimSHK.trim().isEmpty() ? "Belum Terkirim" : statusKirimSHK) + "\n" +
                        "• ID DiagnosticReport : " + (idDrSHK == null || idDrSHK.trim().isEmpty() ? "-" : idDrSHK) + "\n\n" +
                        "Data SHK otomatis dikirim (ServiceRequest, Specimen, Observation, DiagnosticReport) saat menekan 'Kirim Bundel'.",
                        "Status Skrining SHK",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.INFORMATION_MESSAGE,
                        null,
                        opsiSHK,
                        opsiSHK[1]
                    );
                    if (pilihSHK == JOptionPane.YES_OPTION) {
                        SatuSehatKirimSHK shkForm = new SatuSehatKirimSHK(null, false);
                        shkForm.isCek();
                        shkForm.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        shkForm.setLocationRelativeTo(internalFrame1);
                        shkForm.setNoRawat(noRawat);
                        shkForm.setVisible(true);
                    }
                    break;
                case 12: // Persetujuan / Consent
                    SuratPersetujuanPenolakanTindakan consent = new SuratPersetujuanPenolakanTindakan(null, false);
                    consent.isCek();
                    consent.emptTeks();
                    consent.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
                    consent.setLocationRelativeTo(internalFrame1);
                    consent.setNoRm(noRawat, DTPCari2.getDate());
                    consent.tampil();
                    consent.setVisible(true);
                    break;
                case 13: // Alkes
                    SatuSehatKirimDevice dev = new SatuSehatKirimDevice(null, false);
                    dev.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    dev.setLocationRelativeTo(internalFrame1);
                    dev.setVisible(true);
                    break;
                case 14: // Obat
                    if (selTab == 2) {
                        SatuSehatKirimResepPulang resepP = new SatuSehatKirimResepPulang(null, false);
                        resepP.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        resepP.setLocationRelativeTo(internalFrame1);
                        resepP.setVisible(true);
                    } else {
                        SatuSehatKirimResepJalan resepJ = new SatuSehatKirimResepJalan(null, false);
                        resepJ.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        resepJ.setLocationRelativeTo(internalFrame1);
                        resepJ.setVisible(true);
                    }
                    break;
                case 15: // Obat Kronis
                    SatuSehatKirimObatKronis kronis = new SatuSehatKirimObatKronis(null, false);
                    kronis.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    kronis.setLocationRelativeTo(internalFrame1);
                    kronis.setVisible(true);
                    break;
                case 16: // Obs TTV
                    SatuSehatKirimObservationTTV ttv = new SatuSehatKirimObservationTTV(null, false);
                    ttv.isCek();
                    ttv.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    ttv.setLocationRelativeTo(internalFrame1);
                    ttv.setNoRawat(noRawat);
                    ttv.setVisible(true);
                    break;
                case 17: // Obs Lab PK
                    SatuSehatKirimObservationLabPK labpk = new SatuSehatKirimObservationLabPK(null, false);
                    labpk.isCek();
                    labpk.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    labpk.setLocationRelativeTo(internalFrame1);
                    labpk.setVisible(true);
                    break;
                case 18: // Obs Lab MB
                    SatuSehatKirimObservationLabMB labmb = new SatuSehatKirimObservationLabMB(null, false);
                    labmb.isCek();
                    labmb.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    labmb.setLocationRelativeTo(internalFrame1);
                    labmb.setVisible(true);
                    break;
                case 19: // Obs Radiologi
                    SatuSehatKirimObservationRadiologi rad = new SatuSehatKirimObservationRadiologi(null, false);
                    rad.isCek();
                    rad.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    rad.setLocationRelativeTo(internalFrame1);
                    rad.setVisible(true);
                    break;
                case 20: // USG
                    SatuSehatKirimDiagnosticReportRadiologi usg = new SatuSehatKirimDiagnosticReportRadiologi(null, false);
                    usg.isCek();
                    usg.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    usg.setLocationRelativeTo(internalFrame1);
                    usg.setVisible(true);
                    break;
                case 21: // SOAPIE
                    if (selTab == 1) {
                        SatuSehatKirimTriaseIGD triase = new SatuSehatKirimTriaseIGD(null, false);
                        triase.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        triase.setLocationRelativeTo(internalFrame1);
                        triase.setVisible(true);
                    } else {
                        SatuSehatKirimClinicalImpression soapie = new SatuSehatKirimClinicalImpression(null, false);
                        soapie.isCek();
                        soapie.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                        soapie.setLocationRelativeTo(internalFrame1);
                        soapie.setVisible(true);
                    }
                    break;
                case 22: // Endoskopi
                    SatuSehatKirimDiagnosticReportRadiologi endo = new SatuSehatKirimDiagnosticReportRadiologi(null, false);
                    endo.isCek();
                    endo.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    endo.setLocationRelativeTo(internalFrame1);
                    endo.setVisible(true);
                    break;
                case 23: // Dokumen DICOM
                    SatuSehatKirimImagingStudy study = new SatuSehatKirimImagingStudy(null, false);
                    study.isCek();
                    study.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    study.setLocationRelativeTo(internalFrame1);
                    study.setVisible(true);
                    break;
                case 24: // Status Obstetri / ANC
                    SatuSehatKirimANC anc = new SatuSehatKirimANC(null, false);
                    anc.isCek();
                    anc.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
                    anc.setLocationRelativeTo(internalFrame1);
                    anc.setNoRawat(noRawat);
                    anc.setVisible(true);
                    break;
                case 25: // RPK (FamilyMemberHistory)
                    bukaDialogKeperawatan(new SatuSehatKirimFamilyMemberHistory(null, false), noRawat);
                    break;
                case 26: // Goal Keperawatan
                    bukaDialogKeperawatan(new SatuSehatKirimGoal(null, false), noRawat);
                    break;
                case 27: // Risk Assessment
                    bukaDialogKeperawatan(new SatuSehatKirimRiskAssessment(null, false), noRawat);
                    break;
                default:
                    fungsi.validasi.showMessage( "Menu Aksi [" + btnName + "] dipilih untuk No. Rawat: " + noRawat);
                    break;
            }
        } catch (Exception ex) {
            fungsi.validasi.showMessage( "Notifikasi Buka Modul [" + btnName + "]: " + ex.getMessage());
        } finally {
            this.setCursor(Cursor.getDefaultCursor());
        }
    }

    private widget.Table getActiveTable() {
        int selTab = tabPane.getSelectedIndex();
        if (selTab == 1) return tbIGD;
        if (selTab == 2) return tbRanap;
        return tbRalan;
    }

    private DefaultTableModel getActiveModel() {
        return (DefaultTableModel) getActiveTable().getModel();
    }

    private void pilihSemua(boolean state) {
        DefaultTableModel model = getActiveModel();
        for (int r = 0; r < model.getRowCount(); r++) {
            model.setValueAt(state, r, 0);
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
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        Valid.tabelKosong(activeModel);

        int selTab = tabPane.getSelectedIndex();
        String sttsLayanan = "and reg_periksa.status_lanjut='Ralan' ";
        if (selTab == 1) sttsLayanan = "and poliklinik.kd_poli='IGDK' ";
        if (selTab == 2) sttsLayanan = "and reg_periksa.status_lanjut='Ranap' ";

        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.tgl_registrasi, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
                "poliklinik.nm_poli, satu_sehat_encounter.id_encounter " +
                "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "inner join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli " +
                "left join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
                "where reg_periksa.tgl_registrasi between ? and ? " + sttsLayanan +
                (TCari.getText().trim().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ?) ") +
                "order by reg_periksa.tgl_registrasi, reg_periksa.no_rawat"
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
                    String noRawat = rs.getString("no_rawat");
                    String idEnc = rs.getString("id_encounter");
                    boolean encTerkirim = (idEnc != null && !idEnc.trim().isEmpty());

                    // Status Kelengkapan Bundel (1 single query optimal)
                    SatuSehatBundelKelengkapan.StatusBundel sbData = SatuSehatBundelKelengkapan.getStatus(noRawat, selTab == 2);
                    String colEncounter = (encTerkirim || sbData.encounterTerkirim ? "Terkirim" : "Belum");
                    String colCondition = sbData.getColCondition();
                    String colProcedure = sbData.getColProcedure();
                    String colObservation = sbData.getColObservation();
                    String colComposition = sbData.getColComposition();
                    String statusBundel = sbData.getStatusBundel();

                    String filter = cmbStatus.getSelectedItem().toString();
                    if (filter.equals("Belum Terkirim") && statusBundel.equals("Sudah Terkirim")) continue;
                    if (filter.equals("Sudah Terkirim") && !statusBundel.equals("Sudah Terkirim")) continue;

                    String poliRuang = rs.getString("nm_poli");
                    if (selTab == 2) {
                        String kamar = Sequel.cariIsi(
                            "select bangsal.nm_bangsal from kamar_inap inner join bangsal on kamar_inap.kd_kamar=bangsal.kd_bangsal " +
                            "where kamar_inap.no_rawat=? order by kamar_inap.tgl_masuk desc limit 1", noRawat
                        );
                        if (kamar != null && !kamar.trim().isEmpty()) {
                            poliRuang = kamar;
                        }
                    }

                    activeModel.addRow(new Object[]{
                        false, rs.getString("tgl_registrasi"), noRawat, rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("no_ktp"), poliRuang,
                        colEncounter, colCondition, colProcedure, colObservation, colComposition, statusBundel
                    });
                }
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + activeModel.getRowCount());
    }

    private String validasiKlinisPraBundel(String noRawat) {
        StringBuilder pesan = new StringBuilder();
        try {
            // 1. Cek Kasus SC dilarang Diagnosa Utama O80
            boolean adaSC = Sequel.cariInteger("select count(kode) from prosedur_pasien where no_rawat='" + noRawat + "' and (kode like '74.0%' or kode like '74.1%' or kode like '74.2%' or kode like '74.4%' or kode like '74.9%')") > 0;
            if (adaSC) {
                boolean adaO80 = Sequel.cariInteger("select count(kd_penyakit) from diagnosa_pasien where no_rawat='" + noRawat + "' and prioritas='1' and (kd_penyakit like 'O80%')") > 0;
                if (adaO80) {
                    pesan.append("- Pasien Sectio Caesarea (SC) terdeteksi menggunakan Diagnosa Utama 'O80' (Persalinan Normal). Kaidah ICS/IDRG mewajibkan indikasi medis (PEB, KPD, CPD, dsb).\n");
                }
            }

            // 2. Cek Kasus Neonatus Sakit dilarang DU Z38
            boolean adaMorbiditasBayi = Sequel.cariInteger("select count(kd_penyakit) from diagnosa_pasien where no_rawat='" + noRawat + "' and (kd_penyakit like 'P07%' or kd_penyakit like 'P21%' or kd_penyakit like 'P22%' or kd_penyakit like 'P36%' or kd_penyakit like 'P59%')") > 0;
            if (adaMorbiditasBayi) {
                boolean duZ38 = Sequel.cariInteger("select count(kd_penyakit) from diagnosa_pasien where no_rawat='" + noRawat + "' and prioritas='1' and kd_penyakit like 'Z38%'") > 0;
                if (duZ38) {
                    pesan.append("- Pasien bayi sakit perina terdeteksi menggunakan Diagnosa Utama 'Z38' (Bayi Sehat). Kaidah ICS/IDRG mewajibkan DU adalah penyakit perinatalnya (Asfiksia/RDS/BBLR/Kuning) agar klaim tidak nombok.\n");
                }
            }
        } catch (Exception e) {
            System.out.println("Error validasiKlinisPraBundel: " + e);
        }
        return pesan.toString();
    }

    private String kirimEncounterSatuSehat(String noRawat, String statusLanjut, String nik, String nmPasien) {
        return kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien, null);
    }

    private String kirimEncounterSatuSehat(String noRawat, String statusLanjut, String nik, String nmPasien, String outcomeIgdOverride) {
        return kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien, outcomeIgdOverride, "");
    }

    private String kirimEncounterSatuSehat(String noRawat, String statusLanjut, String nik, String nmPasien, String outcomeIgdOverride, String existingEncounterId) {
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            boolean isSyncMode = existingEncounterId != null && !existingEncounterId.trim().isEmpty();
            String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
            String idpasien = cekViaSatuSehat.resolvePatientIHS(noRawat, noRkmMedis, nik, nmPasien);
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String alasan = (cekViaSatuSehat.lastErrorCreatePatient != null && !cekViaSatuSehat.lastErrorCreatePatient.trim().isEmpty())
                        ? cekViaSatuSehat.lastErrorCreatePatient.trim()
                        : "IHS Pasien tidak ditemukan";
                System.out.println("Gagal Kirim Encounter (" + noRawat + "): " + alasan);
                return "";
            }

            String kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
            String ktpDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
            String nmDokter = Sequel.cariIsi("select nama from pegawai where nik=?", kdDokter);
            String iddokter = "";
            if (ktpDokter != null && !ktpDokter.trim().isEmpty()) {
                iddokter = cekViaSatuSehat.tampilIDParktisi(ktpDokter.trim());
            }
            if (iddokter == null || iddokter.trim().isEmpty()) {
                iddokter = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter);
            }
            if (iddokter == null || iddokter.trim().isEmpty()) {
                System.out.println("Gagal Kirim Encounter: IHS Dokter/Praktisi tidak ditemukan untuk No. Rawat " + noRawat);
                return "";
            }

            String idlokasi = "";
            String nmlokasi = "";
            boolean isPlannedRanap = false;
            if (statusLanjut.equalsIgnoreCase("Ranap")) {
                idlokasi = Sequel.cariIsi(
                    "select satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat from kamar_inap " +
                    "inner join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_inap.kd_kamar " +
                    "where kamar_inap.no_rawat=? and kamar_inap.stts_pulang='-' limit 1", noRawat);
                if (idlokasi == null || idlokasi.trim().isEmpty()) {
                    idlokasi = Sequel.cariIsi(
                        "select satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat from kamar_inap " +
                        "inner join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_inap.kd_kamar " +
                        "where kamar_inap.no_rawat=? order by kamar_inap.tgl_masuk desc limit 1", noRawat);
                }
                if (idlokasi == null || idlokasi.trim().isEmpty()) {
                    idlokasi = Sequel.cariIsi(
                        "select satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat from permintaan_ranap " +
                        "inner join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=permintaan_ranap.kd_kamar " +
                        "where permintaan_ranap.no_rawat=? limit 1", noRawat);
                }
                nmlokasi = Sequel.cariIsi("select bangsal.nm_bangsal from kamar_inap inner join kamar on kamar_inap.kd_kamar=kamar.kd_kamar inner join bangsal on kamar.kd_bangsal=bangsal.kd_bangsal where kamar_inap.no_rawat=? limit 1", noRawat);
                if (nmlokasi == null || nmlokasi.trim().isEmpty()) {
                    nmlokasi = Sequel.cariIsi("select bangsal.nm_bangsal from permintaan_ranap inner join kamar on permintaan_ranap.kd_kamar=kamar.kd_kamar inner join bangsal on kamar.kd_bangsal=bangsal.kd_bangsal where permintaan_ranap.no_rawat=? limit 1", noRawat);
                }
                isPlannedRanap = SatuSehatRanapHelper.isMenungguKetersediaanRuang(koneksi, noRawat);
            } else {
                String kdPoli = Sequel.cariIsi("select kd_poli from reg_periksa where no_rawat=?", noRawat);
                idlokasi = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", kdPoli);
                nmlokasi = Sequel.cariIsi("select nm_poli from poliklinik where kd_poli=?", kdPoli);
            }

            if (idlokasi == null || idlokasi.trim().isEmpty()) {
                System.out.println("Gagal Kirim Encounter: ID Lokasi SatuSehat belum dipetakan untuk No. Rawat " + noRawat);
                return "";
            }

            String tglReg = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
            String jamReg = Sequel.cariIsi("select jam_reg from reg_periksa where no_rawat=?", noRawat);
            String start = tglReg + "T" + jamReg + "+07:00";
            String end = start;
            try {
                java.text.SimpleDateFormat formatInput = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                java.text.SimpleDateFormat formatOutput = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                java.util.Date dateStart = formatInput.parse(tglReg + " " + jamReg);
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.setTime(dateStart);
                cal.add(java.util.Calendar.HOUR, 1);
                end = formatOutput.format(cal.getTime());
            } catch (Exception ex) {
                end = start;
            }

            boolean isRalan = statusLanjut.equalsIgnoreCase("Ralan");

            // Deteksi Kasus Bayi dan Kasus Obstetri/Kebidanan (ANC/PNC/Persalinan)
            String kdPoliVal = Sequel.cariIsi("select kd_poli from reg_periksa where no_rawat=?", noRawat);
            if (kdPoliVal == null) kdPoliVal = "";
            String nmPoliCheck = (nmlokasi != null ? nmlokasi.toLowerCase() : "");
            String nmPasienCheck = (nmPasien != null ? nmPasien.toLowerCase() : "");

            boolean isBayi = nmPasienCheck.startsWith("by ") || nmPasienCheck.startsWith("bayi ") || 
                             Sequel.cariInteger("select count(1) from pasien_bayi where no_rkm_medis=?", noRkmMedis) > 0;

            boolean isObsgyn = !isBayi && (kdPoliVal.toLowerCase().contains("obs") || kdPoliVal.toLowerCase().contains("obg") || kdPoliVal.equalsIgnoreCase("u0028") ||
                               nmPoliCheck.contains("obs") || nmPoliCheck.contains("obg") || nmPoliCheck.contains("kandungan") || 
                               nmPoliCheck.contains("kebidanan") || nmPoliCheck.contains("kia") || nmPoliCheck.contains("hamil") ||
                               nmPoliCheck.contains("bersalin") || nmPoliCheck.contains("vk") || nmPoliCheck.contains("nifas") ||
                               episodeHelper.isMelahirkanPadaKunjunganIni(noRawat) ||
                               Sequel.cariInteger("select count(1) from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC')", noRawat) > 0);

            String idepisode = "";
            if (isBayi) {
                idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='NEO' or tipe='Neonate') limit 1", noRawat);
                if (idepisode == null) idepisode = "";
                if (idepisode.equals("")) {
                    try {
                        idepisode = episodeHelper.getOrCreateEpisodeOfCareNeonate(noRawat, idpasien, nmPasien, tglReg);
                    } catch (Exception epEx) {
                        System.out.println("Error getOrCreateEpisodeOfCareNeonate: " + epEx);
                    }
                    if (idepisode == null) idepisode = "";
                }
            } else if (isObsgyn) {
                idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawat);
                if (idepisode == null) idepisode = "";
                if (idepisode.equals("")) {
                    try {
                        idepisode = episodeHelper.getOrCreateEpisodeOfCareANC(noRawat, idpasien, nmPasien, tglReg);
                    } catch (Exception epEx) {
                        System.out.println("Error getOrCreateEpisodeOfCareANC: " + epEx);
                    }
                    if (idepisode == null) idepisode = "";
                }
            }

            boolean isIGD = "IGDK".equalsIgnoreCase(kdPoliVal);
            String igdOutcome = (outcomeIgdOverride != null && !outcomeIgdOverride.trim().isEmpty())
                    ? outcomeIgdOverride.trim()
                    : (isIGD ? SatuSehatBundelHelper.resolveIgdOutcomeAuto(koneksi, noRawat) : "-");
            boolean isDoaIgd = isIGD && ("DOA".equalsIgnoreCase(igdOutcome) || SatuSehatBundelHelper.isIgdDoA(koneksi, noRawat));

            String serviceTypeJson = "";
            if (isDoaIgd) {
                serviceTypeJson = SatuSehatBundelHelper.buildIgdDoAExtraJson();
            } else if (isBayi || nmPoliCheck.contains("anak") || kdPoliVal.equalsIgnoreCase("u0029")) {
                serviceTypeJson = "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394537008\",\"display\": \"Pediatric medicine\"}]},\n";
            } else if (isObsgyn) {
                serviceTypeJson = "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394585009\",\"display\": \"Obstetrics and gynecology\"}]},\n";
            }

            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String classCodeEnc = isIGD ? "EMER" : (isRalan ? "AMB" : "IMP");
            String classDispEnc = isIGD ? "emergency" : (isRalan ? "ambulatory" : "inpatient encounter");

            String participantArr = isRalan
                ? "[" +
                    "{" +
                        "\"type\": [" +
                            "{" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                        "\"code\": \"ATND\"," +
                                        "\"display\": \"attender\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "]," +
                        "\"individual\": {" +
                            "\"reference\": \"Practitioner/" + iddokter + "\"," +
                            "\"display\": \"" + (nmDokter == null ? "" : nmDokter.replace("\"", "\\\"")) + "\"" +
                        "}" +
                    "}" +
                  "]"
                : SatuSehatRanapHelper.buildRanapParticipantsJson(koneksi, cekViaSatuSehat, noRawat, iddokter, nmDokter);

            String locationArr = isRalan
                ? "[" +
                    "{" +
                        "\"location\": {" +
                            "\"reference\": \"Location/" + idlokasi + "\"," +
                            "\"display\": \"" + (nmlokasi == null ? "" : nmlokasi.replace("\"", "\\\"")) + "\"" +
                        "}" +
                    "}" +
                  "]"
                : SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawat, idlokasi, nmlokasi, start, end, false);

            String initStatus = isPlannedRanap ? "planned" : "arrived";
            String jsonPayload = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"status\": \"" + initStatus + "\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"" + classCodeEnc + "\"," +
                    "\"display\": \"" + classDispEnc + "\"" +
                "}," +
                serviceTypeJson +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + idpasien + "\"," +
                    "\"display\": \"" + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + "\"" +
                "}," +
                "\"participant\": " + participantArr + "," +
                "\"period\": {" +
                    "\"start\": \"" + start + "\"" +
                "}," +
                "\"location\": " + locationArr + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"" + initStatus + "\"," +
                        "\"period\": {" +
                            "\"start\": \"" + start + "\"," +
                            "\"end\": \"" + end + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}," +
                (!idepisode.isEmpty() ?
                "\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                    "}" +
                "]," : "") +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + noRawat + "\"" +
                    "}" +
                    (!idepisode.isEmpty() && isObsgyn && isRalan ? ",{" +
                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/ANC\"," +
                        "\"value\": \"" + episodeHelper.hitungUrutanKunjunganANC(noRawat, idepisode, noRkmMedis, "") + "\"" +
                    "}" : "") +
                "]" +
            "}";

            String idEncounter = isSyncMode ? existingEncounterId.trim() : "";
            if (!isSyncMode) {
                requestEntity = new HttpEntity(jsonPayload, headers);
                String responseBody = api.getRest().exchange(link + "/Encounter", HttpMethod.POST, requestEntity, String.class).getBody();
                JsonNode rootNode = mapper.readTree(responseBody);
                idEncounter = rootNode.path("id").asText();
                if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                    Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{ noRawat, idEncounter });
                }
            }
            if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                // Lanjut transisi status Encounter ke in-progress dan finished jika tidak lagi menunggu ruangan (planned)
                if (!isPlannedRanap) {
                    updateEncounterStatusSelesai(idEncounter, noRawat, statusLanjut, idpasien, nmPasien, iddokter, nmDokter, idlokasi, nmlokasi, start, end, isObsgyn, idepisode, noRkmMedis, serviceTypeJson, isIGD, igdOutcome);
                }
                if (!isRalan) {
                    SatuSehatRanapHelper.syncLocationBedStatusRanap(koneksi, api, link, noRawat);
                    SatuSehatRanapHelper.markEncounterSynced(koneksi, noRawat);
                }

                // Jika pasien ibu melahirkan pada kunjungan ini, otomatis tutup EpisodeOfCare ANC via PATCH
                if (isObsgyn && episodeHelper.isMelahirkanPadaKunjunganIni(noRawat)) {
                    cekDanTutupEpisodePersalinan(noRawat);
                }

                return idEncounter;
            }
        } catch (Exception e) {
            System.out.println("Error kirimEncounterSatuSehat: " + e);
        }
        return "";
    }

    private void updateEncounterStatusSelesai(String encounterId, String noRawat, String statusLanjut, 
            String idpasien, String nmPasien, String iddokter, String nmDokter, 
            String idlokasi, String nmlokasi, String start, String end, 
            boolean isOBG, String idepisode, String noRkmMedis, String serviceTypeJson) {
        String kdPoli = Sequel.cariIsi("select kd_poli from reg_periksa where no_rawat=?", noRawat);
        boolean isIGD = "IGDK".equalsIgnoreCase(kdPoli);
        String outcomeIgd = isIGD ? SatuSehatBundelHelper.resolveIgdOutcomeAuto(koneksi, noRawat) : "-";
        updateEncounterStatusSelesai(encounterId, noRawat, statusLanjut, idpasien, nmPasien, iddokter, nmDokter,
                idlokasi, nmlokasi, start, end, isOBG, idepisode, noRkmMedis, serviceTypeJson, isIGD, outcomeIgd);
    }

    private void updateEncounterStatusSelesai(String encounterId, String noRawat, String statusLanjut, 
            String idpasien, String nmPasien, String iddokter, String nmDokter, 
            String idlokasi, String nmlokasi, String start, String end, 
            boolean isOBG, String idepisode, String noRkmMedis, String serviceTypeJson,
            boolean isIGD, String outcomeIgd) {
        try {
            java.text.SimpleDateFormat formatInput = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            java.util.Date dateStart = formatInput.parse(start);
            java.util.Calendar calProg = java.util.Calendar.getInstance();
            calProg.setTime(dateStart);
            calProg.add(java.util.Calendar.SECOND, 5);
            String inProgressStart = formatInput.format(calProg.getTime());

            boolean isRalan = statusLanjut.equalsIgnoreCase("Ralan");
            String classCode = isIGD ? "EMER" : (isRalan ? "AMB" : "IMP");
            String classDisplay = isIGD ? "emergency" : (isRalan ? "ambulatory" : "inpatient encounter");

            HttpHeaders headersVal = new HttpHeaders();
            headersVal.setContentType(MediaType.APPLICATION_JSON);
            headersVal.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String participantProgArr = isRalan
                ? "[" +
                    "{" +
                        "\"type\": [" +
                            "{" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                        "\"code\": \"ATND\"," +
                                        "\"display\": \"attender\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "]," +
                        "\"individual\": {" +
                            "\"reference\": \"Practitioner/" + iddokter + "\"," +
                            "\"display\": \"" + (nmDokter == null ? "" : nmDokter.replace("\"", "\\\"")) + "\"" +
                        "}" +
                    "}" +
                  "]"
                : SatuSehatRanapHelper.buildRanapParticipantsJson(koneksi, cekViaSatuSehat, noRawat, iddokter, nmDokter);

            String locationProgArr = isRalan
                ? "[" +
                    "{" +
                        "\"location\": {" +
                            "\"reference\": \"Location/" + idlokasi + "\"," +
                            "\"display\": \"" + (nmlokasi == null ? "" : nmlokasi.replace("\"", "\\\"")) + "\"" +
                        "}," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}" +
                  "]"
                : SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawat, idlokasi, nmlokasi, inProgressStart, end, false);

            // 1. Update in-progress via PUT
            String jsonInProgress = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"id\": \"" + encounterId + "\"," +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + noRawat + "\"" +
                    "}" +
                    (isOBG && idepisode != null && !idepisode.isEmpty() && isRalan ? ",{" +
                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/ANC\"," +
                        "\"value\": \"" + episodeHelper.hitungUrutanKunjunganANC(noRawat, idepisode, noRkmMedis, "") + "\"" +
                    "}" : "") +
                "]," +
                "\"status\": \"in-progress\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"" + classCode + "\"," +
                    "\"display\": \"" + classDisplay + "\"" +
                "}," +
                serviceTypeJson +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + idpasien + "\"," +
                    "\"display\": \"" + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + "\"" +
                "}," +
                "\"participant\": " + participantProgArr + "," +
                "\"period\": {" +
                    "\"start\": \"" + start + "\"" +
                "}," +
                "\"location\": " + locationProgArr + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"arrived\"," +
                        "\"period\": {" +
                            "\"start\": \"" + start + "\"," +
                            "\"end\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"in-progress\"," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
                (isOBG && idepisode != null && !idepisode.isEmpty() ? ",\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                    "}" +
                "]" : "") +
            "}";

            try {
                HttpEntity reqProg = new HttpEntity(jsonInProgress, headersVal);
                api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, reqProg, String.class);
            } catch (Exception exProg) {
                System.out.println("Error PUT Encounter in-progress di Bundel: " + exProg);
            }

            // 2. Cek apakah boleh status finished
            boolean bolehFinished = true;
            String endUtc = end;
            if (!isRalan) {
                String tglPulangRanap = Sequel.cariIsi(
                    "select concat(tgl_keluar,' ',jam_keluar) from kamar_inap " +
                    "where no_rawat=? and stts_pulang not in ('-','Pindah Kamar') " +
                    "order by tgl_keluar desc, jam_keluar desc limit 1", noRawat
                );
                if (tglPulangRanap == null || tglPulangRanap.trim().isEmpty() || tglPulangRanap.contains("null") || tglPulangRanap.startsWith("0000")) {
                    bolehFinished = false;
                } else {
                    try {
                        java.text.SimpleDateFormat formatInap = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        endUtc = formatInput.format(formatInap.parse(tglPulangRanap));
                    } catch (Exception ePulang) {
                        endUtc = end;
                    }
                }
            }

            if (bolehFinished) {
                StringBuilder diagnosisJson = new StringBuilder();
                int diagRank = 1;
                try (PreparedStatement psDiag = koneksi.prepareStatement(
                    "select kd_penyakit from diagnosa_pasien where no_rawat=? order by prioritas asc"
                )) {
                    psDiag.setString(1, noRawat);
                    try (ResultSet rsDiag = psDiag.executeQuery()) {
                        while (rsDiag.next()) {
                            String kd = rsDiag.getString("kd_penyakit").trim().replace(" ", "").toUpperCase();
                            if (kd.startsWith("O09")) kd = kd.replaceFirst("O09", "Z35");
                            if (diagnosisJson.length() > 0) diagnosisJson.append(",");
                            diagnosisJson.append("{\"condition\": {\"display\": \"").append(kd).append("\"},")
                                         .append("\"use\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\",")
                                         .append("\"code\": \"").append(diagRank == 1 ? "AD" : "DD").append("\",")
                                         .append("\"display\": \"").append(diagRank == 1 ? "Admission diagnosis" : "Discharge diagnosis").append("\"}]},")
                                         .append("\"rank\": ").append(diagRank).append("}");
                            diagRank++;
                        }
                    }
                } catch (Exception exDiag) {
                    System.out.println("Error diagnosa encounter di Bundel: " + exDiag);
                }

                SatuSehatBundelHelper.ensureChiefComplaintCondition(koneksi, api, link, noRawat, encounterId, idpasien, nmPasien);
                String ccDiag = SatuSehatBundelHelper.buildChiefComplaintDiagnosisJson(koneksi, noRawat);
                if (!ccDiag.isEmpty()) {
                    if (diagnosisJson.length() > 0) diagnosisJson.append(",");
                    diagnosisJson.append(ccDiag);
                }
                String kdPoliEnc = Sequel.cariIsi("select kd_poli from reg_periksa where no_rawat=?", noRawat);
                String lengthJson = SatuSehatBundelHelper.buildEncounterLengthJson(start, endUtc);
                String extJson = SatuSehatBundelHelper.buildEncounterExtensionsJson(koneksi, noRawat, kdPoliEnc, idepisode, "");

                String locationFinArr = isRalan
                    ? "[" +
                        "{" +
                            "\"location\": {" +
                                "\"reference\": \"Location/" + idlokasi + "\"," +
                                "\"display\": \"" + (nmlokasi == null ? "" : nmlokasi.replace("\"", "\\\"")) + "\"" +
                            "}," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"," +
                                "\"end\": \"" + endUtc + "\"" +
                            "}" +
                        "}" +
                      "]"
                    : SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawat, idlokasi, nmlokasi, inProgressStart, endUtc, true);

                String jsonFinished = "{" +
                    "\"resourceType\": \"Encounter\"," +
                    "\"id\": \"" + encounterId + "\"," +
                    "\"identifier\": [" +
                        "{" +
                            "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                            "\"value\": \"" + noRawat + "\"" +
                        "}" +
                        (isOBG && idepisode != null && !idepisode.isEmpty() && isRalan ? ",{" +
                            "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/ANC\"," +
                            "\"value\": \"" + episodeHelper.hitungUrutanKunjunganANC(noRawat, idepisode, noRkmMedis, "") + "\"" +
                        "}" : "") +
                    "]," +
                    "\"status\": \"finished\"," +
                    "\"class\": {" +
                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                        "\"code\": \"" + classCode + "\"," +
                        "\"display\": \"" + classDisplay + "\"" +
                    "}," +
                    serviceTypeJson +
                    "\"subject\": {" +
                        "\"reference\": \"Patient/" + idpasien + "\"," +
                        "\"display\": \"" + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + "\"" +
                    "}," +
                    "\"participant\": " + participantProgArr + "," +
                    (diagnosisJson.length() > 0 ? "\"diagnosis\": [" + diagnosisJson.toString() + "]," : "") +
                    "\"period\": {" +
                        "\"start\": \"" + start + "\"," +
                        "\"end\": \"" + endUtc + "\"" +
                    "}," +
                    (lengthJson.isEmpty() ? "" : lengthJson.substring(1) + ",") +
                    "\"location\": " + locationFinArr + "," +
                    "\"statusHistory\": [" +
                        "{" +
                            "\"status\": \"arrived\"," +
                            "\"period\": {" +
                                "\"start\": \"" + start + "\"," +
                                "\"end\": \"" + inProgressStart + "\"" +
                            "}" +
                        "}," +
                        "{" +
                            "\"status\": \"in-progress\"," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"," +
                                "\"end\": \"" + endUtc + "\"" +
                            "}" +
                        "}," +
                        "{" +
                            "\"status\": \"finished\"," +
                            "\"period\": {" +
                                "\"start\": \"" + endUtc + "\"," +
                                "\"end\": \"" + endUtc + "\"" +
                            "}" +
                        "}" +
                    "]," +
                    "\"serviceProvider\": {" +
                        "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                    "}" +
                    buildBundelHospitalizationJson(noRawat, isIGD, !isRalan, outcomeIgd) +
                    extJson +
                    (isOBG && idepisode != null && !idepisode.isEmpty() ? ",\"episodeOfCare\": [" +
                        "{" +
                            "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                        "}" +
                    "]" : "") +
                "}";

                try {
                    HttpEntity reqFin = new HttpEntity(jsonFinished, headersVal);
                    api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, reqFin, String.class);
                } catch (Exception exFin) {
                    System.out.println("Error PUT Encounter finished di Bundel: " + exFin);
                }
            }
        } catch (Exception e) {
            System.out.println("Error updateEncounterStatusSelesai: " + e);
        }
    }

    private String buildBundelHospitalizationJson(String noRawat, boolean isIGD, boolean isRanap, String outcomeIgd) {
        String noRm = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
        boolean meninggal = episodeHelper.isPasienMeninggal(noRawat, noRm, "");
        String sttsPulang = isRanap ? episodeHelper.getStatusPulangRanap(noRawat) : "";
        return SatuSehatBundelHelper.buildDischargeDispositionJson(
                koneksi, noRawat, noRm, outcomeIgd, isIGD, isRanap, meninggal, true, sttsPulang);
    }

    private void updateOutcomeIgdTerpilih() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) totalPilih++;
        }
        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien IGD terlebih dahulu!");
            return;
        }

        Object dipilih = JOptionPane.showInputDialog(
            internalFrame1,
            "Pilih Outcome IGD (Playbook SATUSEHAT - SIRS 2026) untuk " + totalPilih + " pasien terpilih:",
            "Set Outcome IGD",
            JOptionPane.QUESTION_MESSAGE,
            null,
            SatuSehatBundelHelper.IGD_OUTCOME_OPTIONS,
            "Luka-luka"
        );
        if (dipilih == null) return;
        final String outcomeDipilih = dipilih.toString();
        final int finalTotalPilih = totalPilih;

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            for (int r = 0; r < rowCount; r++) {
                if (!Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) continue;
                String noRawat = activeModel.getValueAt(r, 2).toString();
                String nmPasien = activeModel.getValueAt(r, 4).toString();
                String nik = activeModel.getValueAt(r, 5).toString();
                String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                if (idEncounter == null || idEncounter.trim().isEmpty()) {
                    idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien, outcomeDipilih);
                    if (idEncounter != null && !idEncounter.trim().isEmpty()) sukses++;
                } else {
                    try {
                        if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
                        String idpasien = (nik != null && !nik.trim().isEmpty()) ? cekViaSatuSehat.tampilIDPasien(nik.trim()) : "";
                        if (idpasien == null || idpasien.trim().isEmpty()) {
                            idpasien = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=?", noRawat);
                        }
                        String kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
                        String ktpDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
                        String nmDokter = Sequel.cariIsi("select nama from pegawai where nik=?", kdDokter);
                        String iddokter = (ktpDokter != null && !ktpDokter.trim().isEmpty()) ? cekViaSatuSehat.tampilIDParktisi(ktpDokter.trim()) : "";
                        if (iddokter == null || iddokter.trim().isEmpty()) {
                            iddokter = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter);
                        }
                        String kdPoli = Sequel.cariIsi("select kd_poli from reg_periksa where no_rawat=?", noRawat);
                        String idlokasi = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", kdPoli);
                        String nmlokasi = Sequel.cariIsi("select nm_poli from poliklinik where kd_poli=?", kdPoli);
                        String tglReg = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
                        String jamReg = Sequel.cariIsi("select jam_reg from reg_periksa where no_rawat=?", noRawat);
                        String start = tglReg + "T" + jamReg + "+07:00";
                        String end = start;
                        try {
                            java.text.SimpleDateFormat fi = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                            java.text.SimpleDateFormat fo = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                            java.util.Calendar cal = java.util.Calendar.getInstance();
                            cal.setTime(fi.parse(tglReg + " " + jamReg));
                            cal.add(java.util.Calendar.HOUR, 1);
                            end = fo.format(cal.getTime());
                        } catch (Exception ignored) {}
                        String noRm = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
                        String serviceTypeJson = "DOA".equalsIgnoreCase(outcomeDipilih) ? SatuSehatBundelHelper.buildIgdDoAExtraJson() : "";
                        if (idpasien != null && !idpasien.isEmpty() && iddokter != null && !iddokter.isEmpty() && idlokasi != null && !idlokasi.isEmpty()) {
                            updateEncounterStatusSelesai(idEncounter, noRawat, statusLanjut, idpasien, nmPasien,
                                    iddokter, nmDokter, idlokasi, nmlokasi, start, end, false, "", noRm,
                                    serviceTypeJson, "IGDK".equalsIgnoreCase(kdPoli), outcomeDipilih);
                            sukses++;
                        }
                    } catch (Exception ex) {
                        System.out.println("Error updateOutcomeIgdTerpilih: " + ex);
                    }
                }
            }
            final int finalSukses = sukses;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Update Outcome IGD (" + outcomeDipilih + ") selesai: " + finalSukses + " dari " + finalTotalPilih + " kunjungan diproses.",
                    "Status Outcome IGD", JOptionPane.INFORMATION_MESSAGE);
                tampil();
            });
        }).start();
    }

    public void cekDanTutupEpisodePersalinan(String noRawat) {
        try {
            if (noRawat == null || noRawat.trim().isEmpty()) return;
            if (episodeHelper.isMelahirkanPadaKunjunganIni(noRawat)) {
                String noRkmMedis = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);
                String tglReg = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
                if (tglReg == null || tglReg.trim().isEmpty()) {
                    tglReg = java.time.LocalDate.now().toString();
                }

                String idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawat);
                if (idepisode == null || idepisode.trim().isEmpty()) {
                    idepisode = Sequel.cariIsi(
                        "select id_episodeofcare from satu_sehat_episodeofcare sse " +
                        "inner join reg_periksa rp on sse.no_rawat=rp.no_rawat " +
                        "where rp.no_rkm_medis=? and (sse.tipe='ANC' or sse.tipe='PNC') " +
                        "order by rp.tgl_registrasi desc limit 1", noRkmMedis
                    );
                }

                String nik = Sequel.cariIsi("select no_ktp from pasien where no_rkm_medis=?", noRkmMedis);
                String idPasienIbu = "";
                if (nik != null && !nik.trim().isEmpty()) {
                    idPasienIbu = cekViaSatuSehat.tampilIDPasien(nik.trim());
                }

                if (idepisode != null && !idepisode.trim().isEmpty()) {
                    if (!episodeHelper.isEpisodeAlreadyClosed(idepisode, noRawat)) {
                        System.out.println("Kirim Bundel: Pasien ibu melahirkan pada no_rawat " + noRawat + ", otomatis menutup Episode ANC via PATCH: " + idepisode);
                        episodeHelper.patchCloseEpisodeOfCare(idepisode, noRawat, "finished");
                    }
                } else {
                    String resTutup = episodeHelper.tutupEpisodeKehamilanIbu(noRawat, noRkmMedis, idPasienIbu, tglReg);
                    System.out.println("Kirim Bundel auto-close episode kehamilan ibu: " + resTutup);
                }
            }
        } catch (Exception ex) {
            System.out.println("Error cekDanTutupEpisodePersalinan: " + ex);
        }
    }

    private void tutupEpisodeKehamilanTerpilih() {
        DefaultTableModel activeModel = getActiveModel();
        if (activeModel == null) return;
        int jml = 0;
        for (int i = 0; i < activeModel.getRowCount(); i++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(i, 0).toString())) {
                jml++;
            }
        }
        if (jml == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih centang (P) pada baris pasien yang akan ditutup episode kehamilannya!");
            return;
        }

        int masihAktifCount = 0;
        StringBuilder daftarAktif = new StringBuilder();
        for (int i = 0; i < activeModel.getRowCount(); i++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(i, 0).toString())) {
                String noRawatVal = activeModel.getValueAt(i, 2).toString();
                String noRkmMedisVal = activeModel.getValueAt(i, 3).toString();
                String tglRegVal = (activeModel.getValueAt(i, 1) != null && activeModel.getValueAt(i, 1).toString().length() >= 10) ? activeModel.getValueAt(i, 1).toString().substring(0, 10) : "";
                String kesiapan = episodeHelper.cekKesiapanTutupEpisode(noRawatVal, "ANC", noRkmMedisVal, tglRegVal, "", "");
                if (kesiapan.startsWith("MASIH AKTIF")) {
                    masihAktifCount++;
                    if (masihAktifCount <= 3) {
                        daftarAktif.append("- ").append(activeModel.getValueAt(i, 4).toString()).append(" (").append(kesiapan).append(")\n");
                    }
                }
            }
        }

        if (masihAktifCount > 0) {
            String msg = "PERINGATAN:\nTerdapat " + masihAktifCount + " pasien yang terdeteksi MASIH DALAM MASA KEHAMILAN (belum melahirkan):\n" +
                         daftarAktif.toString() +
                         (masihAktifCount > 3 ? "... dan " + (masihAktifCount - 3) + " lainnya.\n" : "") +
                         "\nPasien tersebut belum memiliki diagnosa / catatan persalinan.\n" +
                         "Apakah Anda yakin ingin tetap MENUTUP episode kehamilan pasien-pasien ini?";
            if (JOptionPane.showConfirmDialog(internalFrame1, msg, "Konfirmasi Penutupan Episode Kehamilan", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
                return;
            }
        } else {
            if (JOptionPane.showConfirmDialog(internalFrame1, "Apakah Anda yakin ingin menutup episode kehamilan (ANC) untuk " + jml + " pasien yang dipilih menggunakan metode PATCH (status: finished)?", "Konfirmasi Penutupan Episode Kehamilan", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        runBackground(() -> {
            try {
                int sukses = 0;
                int gagal = 0;
                for (int idx = 0; idx < activeModel.getRowCount(); idx++) {
                    if (Boolean.parseBoolean(activeModel.getValueAt(idx, 0).toString())) {
                        String noRawatVal = activeModel.getValueAt(idx, 2).toString();
                        String noRkmMedisVal = activeModel.getValueAt(idx, 3).toString();
                        String ktpPasienVal = activeModel.getValueAt(idx, 5) != null ? activeModel.getValueAt(idx, 5).toString() : "";
                        String tglRegVal = activeModel.getValueAt(idx, 1) != null && activeModel.getValueAt(idx, 1).toString().length() >= 10 ? activeModel.getValueAt(idx, 1).toString().substring(0, 10) : "";

                        String idPasienIbu = "";
                        if (!ktpPasienVal.trim().isEmpty()) {
                            idPasienIbu = cekViaSatuSehat.tampilIDPasien(ktpPasienVal.trim());
                        }
                        String resTutup = episodeHelper.tutupEpisodeKehamilanIbu(noRawatVal, noRkmMedisVal, idPasienIbu, tglRegVal);
                        if (resTutup.startsWith("OK:")) {
                            sukses++;
                        } else {
                            gagal++;
                        }
                        final int fIdx = idx;
                        SwingUtilities.invokeLater(() -> activeModel.setValueAt(false, fIdx, 0));
                    }
                }
                final int finalSukses = sukses;
                final int finalGagal = gagal;
                SwingUtilities.invokeLater(() -> {
                    this.setCursor(Cursor.getDefaultCursor());
                    JOptionPane.showMessageDialog(internalFrame1,
                        "Selesai Penutupan Episode Kehamilan (ANC):\n" +
                        "• Berhasil : " + finalSukses + "\n" +
                        "• Gagal / Lewat : " + finalGagal,
                        "Penutupan Episode Kehamilan", JOptionPane.INFORMATION_MESSAGE);
                    widget.Table activeTable = getActiveTable();
                    if (activeTable != null && activeTable.getSelectedRow() >= 0) {
                        updateSelectedRowDetail(activeTable);
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    this.setCursor(Cursor.getDefaultCursor());
                    JOptionPane.showMessageDialog(internalFrame1, "Error penutupan episode kehamilan: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }

    private int kirimConditionSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut) {
        int count = 0;
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                idpasien = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=?", noRawat);
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String nikIbu = Sequel.cariIsi("select ibu.no_ktp from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=?", noRawat);
                if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu.trim());
                }
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return 0;

            PreparedStatement psDiag = koneksi.prepareStatement(
                "select diagnosa_pasien.kd_penyakit, ifnull(penyakit.nm_penyakit,'') as nm_penyakit, diagnosa_pasien.status, " +
                "reg_periksa.tgl_registrasi, reg_periksa.jam_reg " +
                "from diagnosa_pasien " +
                "inner join reg_periksa on diagnosa_pasien.no_rawat=reg_periksa.no_rawat " +
                "inner join penyakit on diagnosa_pasien.kd_penyakit=penyakit.kd_penyakit " +
                "left join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat " +
                "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit and satu_sehat_condition.status=diagnosa_pasien.status " +
                "where diagnosa_pasien.no_rawat=? and ifnull(satu_sehat_condition.id_condition, '') = ''"
            );
            psDiag.setString(1, noRawat);
            ResultSet rsDiag = psDiag.executeQuery();
            while (rsDiag.next()) {
                String kdPenyakit = rsDiag.getString("kd_penyakit");
                String nmPenyakit = rsDiag.getString("nm_penyakit");
                String stts = rsDiag.getString("status");

                String kd_penyakit_satusehat = kdPenyakit.trim().replace(" ", "").toUpperCase();
                if (kd_penyakit_satusehat.startsWith("O09")) {
                    kd_penyakit_satusehat = kd_penyakit_satusehat.replaceFirst("O09", "Z35");
                }

                String tglReg = rsDiag.getString("tgl_registrasi") == null ? "" : rsDiag.getString("tgl_registrasi").trim();
                String jamReg = rsDiag.getString("jam_reg") == null ? "" : rsDiag.getString("jam_reg").trim();
                String tglIso = tglReg.length() >= 10 ? tglReg.substring(0, 10) + "T" + (jamReg.length() >= 8 ? jamReg.substring(0, 8) : "00:00:00") + "+07:00" : "";
                String tglJson = tglIso.isEmpty() ? "" : ",\"onsetDateTime\": \"" + tglIso + "\",\"recordedDate\": \"" + tglIso + "\"";

                headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                String jsonPayload = "{" +
                    "\"resourceType\": \"Condition\"," +
                    "\"clinicalStatus\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\"," +
                                "\"code\": \"active\"," +
                                "\"display\": \"Active\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"verificationStatus\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\"," +
                                "\"code\": \"confirmed\"," +
                                "\"display\": \"Confirmed\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"category\": [" +
                        "{" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\"," +
                                    "\"code\": \"encounter-diagnosis\"," +
                                    "\"display\": \"Encounter Diagnosis\"" +
                                "}" +
                            "]" +
                        "}" +
                    "]," +
                    "\"code\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://hl7.org/fhir/sid/icd-10\"," +
                                "\"code\": \"" + kd_penyakit_satusehat + "\"," +
                                "\"display\": \"" + (nmPenyakit == null ? "" : nmPenyakit.replace("\"", "\\\"")) + "\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"subject\": {" +
                        "\"reference\": \"Patient/" + idpasien + "\"," +
                        "\"display\": \"" + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + "\"" +
                    "}," +
                    "\"encounter\": {" +
                        "\"reference\": \"Encounter/" + idEncounter + "\"," +
                        "\"display\": \"Diagnosa " + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + " selama kunjungan\"" +
                    "}" +
                    tglJson +
                "}";

                try {
                    requestEntity = new HttpEntity(jsonPayload, headers);
                    String responseBody = api.getRest().exchange(link + "/Condition", HttpMethod.POST, requestEntity, String.class).getBody();
                    JsonNode rootNode = mapper.readTree(responseBody);
                    String idCondition = rootNode.path("id").asText();
                    if (idCondition != null && !idCondition.trim().isEmpty()) {
                        if (Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{
                            noRawat, kdPenyakit, stts, idCondition
                        })) {
                            count++;
                        }
                    }
                } catch (Exception ex) {
                    System.out.println("Error kirim Condition " + kdPenyakit + ": " + ex);
                }
            }
            rsDiag.close();
            psDiag.close();
        } catch (Exception e) {
            System.out.println("Error kirimConditionSatuSehat: " + e);
        }
        return count;
    }

    private int kirimProcedureSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut) {
        int count = 0;
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                idpasien = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=?", noRawat);
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String nikIbu = Sequel.cariIsi("select ibu.no_ktp from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=?", noRawat);
                if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu.trim());
                }
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return 0;

            PreparedStatement psProc = koneksi.prepareStatement(
                "select prosedur_pasien.kode, ifnull(icd9.deskripsi_panjang,'') as deskripsi, prosedur_pasien.status, " +
                "reg_periksa.tgl_registrasi, reg_periksa.jam_reg " +
                "from prosedur_pasien " +
                "inner join reg_periksa on prosedur_pasien.no_rawat=reg_periksa.no_rawat " +
                "inner join icd9 on prosedur_pasien.kode=icd9.kode " +
                "left join satu_sehat_procedure on satu_sehat_procedure.no_rawat=prosedur_pasien.no_rawat " +
                "and satu_sehat_procedure.kode=prosedur_pasien.kode and satu_sehat_procedure.status=prosedur_pasien.status " +
                "where prosedur_pasien.no_rawat=? and ifnull(satu_sehat_procedure.id_procedure, '') = ''"
            );
            psProc.setString(1, noRawat);
            ResultSet rsProc = psProc.executeQuery();
            while (rsProc.next()) {
                String kode = rsProc.getString("kode");
                String deskripsi = rsProc.getString("deskripsi");
                String stts = rsProc.getString("status");
                String tglReg = rsProc.getString("tgl_registrasi");
                String jamReg = rsProc.getString("jam_reg");
                String start = tglReg + "T" + jamReg + "+07:00";

                headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                String jsonPayload = "{" +
                    "\"resourceType\": \"Procedure\"," +
                    "\"status\": \"completed\"," +
                    "\"category\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://snomed.info/sct\"," +
                                "\"code\": \"103693007\"," +
                                "\"display\": \"Diagnostic procedure\"" +
                            "}" +
                        "]," +
                        "\"text\": \"Diagnostic procedure\"" +
                    "}," +
                    "\"code\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://hl7.org/fhir/sid/icd-9-cm\"," +
                                "\"code\": \"" + kode + "\"," +
                                "\"display\": \"" + (deskripsi == null ? "" : deskripsi.replace("\"", "\\\"")) + "\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"subject\": {" +
                        "\"reference\": \"Patient/" + idpasien + "\"," +
                        "\"display\": \"" + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + "\"" +
                    "}," +
                    "\"encounter\": {" +
                        "\"reference\": \"Encounter/" + idEncounter + "\"," +
                        "\"display\": \"Prosedur " + (nmPasien == null ? "" : nmPasien.replace("\"", "\\\"")) + " selama kunjungan\"" +
                    "}," +
                    "\"performedPeriod\": {" +
                        "\"start\": \"" + start + "\"," +
                        "\"end\": \"" + start + "\"" +
                    "}" +
                "}";

                try {
                    requestEntity = new HttpEntity(jsonPayload, headers);
                    String responseBody = api.getRest().exchange(link + "/Procedure", HttpMethod.POST, requestEntity, String.class).getBody();
                    JsonNode rootNode = mapper.readTree(responseBody);
                    String idProcedure = rootNode.path("id").asText();
                    if (idProcedure != null && !idProcedure.trim().isEmpty()) {
                        if (Sequel.menyimpantf2("satu_sehat_procedure", "?,?,?,?", "Prosedur", 4, new String[]{
                            noRawat, kode, stts, idProcedure
                        })) {
                            count++;
                        }
                    }
                } catch (Exception ex) {
                    System.out.println("Error kirim Procedure " + kode + ": " + ex);
                }
            }
            rsProc.close();
            psProc.close();
        } catch (Exception e) {
            System.out.println("Error kirimProcedureSatuSehat: " + e);
        }
        return count;
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Double cleanDouble(String val) {
        if (val == null) return null;
        val = val.trim().replace(",", ".");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]+)?)").matcher(val);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private double[] cleanTensi(String val) {
        if (val == null || !val.contains("/")) return null;
        String[] parts = val.split("/");
        if (parts.length < 2) return null;
        Double s = cleanDouble(parts[0]);
        Double d = cleanDouble(parts[1]);
        if (s != null && d != null && s > 0 && d > 0) {
            return new double[]{s, d};
        }
        return null;
    }

    private Double cleanGCS(String val) {
        if (val == null || val.trim().isEmpty() || val.trim().equals("-")) return null;
        val = val.trim();
        int eVal = 0, mVal = 0, vVal = 0;
        java.util.regex.Matcher me = java.util.regex.Pattern.compile("[eE]\\s*([1-4])").matcher(val);
        if (me.find()) eVal = Integer.parseInt(me.group(1));
        java.util.regex.Matcher mm = java.util.regex.Pattern.compile("[mM]\\s*([1-6])").matcher(val);
        if (mm.find()) mVal = Integer.parseInt(mm.group(1));
        java.util.regex.Matcher mv = java.util.regex.Pattern.compile("[vV]\\s*([1-5])").matcher(val);
        if (mv.find()) vVal = Integer.parseInt(mv.group(1));
        int total = eVal + mVal + vVal;
        if (total >= 3 && total <= 15 && (eVal > 0 || mVal > 0 || vVal > 0)) {
            return (double) total;
        }
        if (val.matches("^[1-6]\\s*[,/\\s-]\\s*[1-6]\\s*[,/\\s-]\\s*[1-6]$")) {
            String[] parts = val.split("[,/\\s-]+");
            if (parts.length == 3) {
                int sum = Integer.parseInt(parts[0]) + Integer.parseInt(parts[1]) + Integer.parseInt(parts[2]);
                if (sum >= 3 && sum <= 15) {
                    return (double) sum;
                }
            }
        }
        Double d = cleanDouble(val);
        if (d != null && d >= 3 && d <= 15) {
            return (double) Math.round(d);
        }
        return null;
    }

    private String clampEffectiveDateTime(String tgl, String jam) {
        String jamFmt = (jam != null ? jam.trim() : "00:00:00");
        if (jamFmt.length() == 5) jamFmt = jamFmt + ":00";
        String defaultIso = tgl + "T" + jamFmt + "+07:00";
        try {
            java.text.SimpleDateFormat sdfParse = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            sdfParse.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
            java.util.Date parsed = sdfParse.parse(tgl + " " + jamFmt);
            java.util.Date nowSafe = new java.util.Date(System.currentTimeMillis() - 15000);
            if (parsed != null && parsed.after(nowSafe)) {
                java.text.SimpleDateFormat sdfOut = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                sdfOut.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                return sdfOut.format(nowSafe);
            }
        } catch (Exception ignored) {}
        return defaultIso;
    }

    private String cleanKesadaran(String val) {
        if (val == null || val.trim().isEmpty() || val.trim().equals("-")) return null;
        String lower = val.trim().toLowerCase();
        if (lower.contains("compos") || lower.contains("sadar") || lower.contains("alert")) {
            return "Alert";
        } else if (lower.contains("somno") || lower.contains("apatis") || lower.contains("voice") || lower.contains("mengantuk")) {
            return "Voice";
        } else if (lower.contains("sopor") || lower.contains("stupor") || lower.contains("pain") || lower.contains("nyeri")) {
            return "Pain";
        } else if (lower.contains("koma") || lower.contains("coma") || lower.contains("unresponsive")) {
            return "Unresponsive";
        }
        return "Alert";
    }

    private String[] cleanBB(double nilaiBB, boolean isBayi) {
        String unitBB = "kilogram";
        String codeBB = "kg";
        String valueBB = "";
        if (isBayi) {
            unitBB = "g";
            codeBB = "g";
            if (nilaiBB > 0 && nilaiBB <= 25) {
                valueBB = String.format(java.util.Locale.US, "%.0f", nilaiBB * 1000.0);
            } else {
                valueBB = String.format(java.util.Locale.US, "%.0f", nilaiBB);
            }
        } else {
            unitBB = "kilogram";
            codeBB = "kg";
            if (nilaiBB > 250) {
                valueBB = String.format(java.util.Locale.US, "%.2f", nilaiBB / 1000.0);
            } else {
                valueBB = String.format(java.util.Locale.US, "%.2f", nilaiBB);
            }
        }
        return new String[]{valueBB, unitBB, codeBB};
    }

    private String cariPractitionerId(String nip, String defaultKdDokter) {
        String id = "";
        if (nip != null && !nip.trim().isEmpty()) {
            String ktp = Sequel.cariIsi("select no_ktp from pegawai where nik=?", nip);
            if (ktp != null && !ktp.trim().isEmpty()) {
                id = cekViaSatuSehat.tampilIDParktisi(ktp.trim());
            }
            if (id == null || id.trim().isEmpty()) {
                id = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", nip);
            }
        }
        if ((id == null || id.trim().isEmpty()) && defaultKdDokter != null && !defaultKdDokter.trim().isEmpty()) {
            String ktpDef = Sequel.cariIsi("select no_ktp from pegawai where nik=?", defaultKdDokter);
            if (ktpDef != null && !ktpDef.trim().isEmpty()) {
                id = cekViaSatuSehat.tampilIDParktisi(ktpDef.trim());
            }
            if (id == null || id.trim().isEmpty()) {
                id = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", defaultKdDokter);
            }
        }
        return (id != null ? id.trim() : "");
    }

    private String cariIdObservation(String tabel, String noRawat, String tglPerawatan, String jamRawat, String status) {
        String id = "";
        try {
            PreparedStatement psCari = koneksi.prepareStatement("select id_observation from " + tabel + " where no_rawat=? and tgl_perawatan=? and jam_rawat=? and status=? limit 1");
            psCari.setString(1, noRawat);
            psCari.setString(2, tglPerawatan);
            psCari.setString(3, jamRawat);
            psCari.setString(4, status);
            ResultSet rsCari = psCari.executeQuery();
            if (rsCari.next()) {
                id = rsCari.getString("id_observation");
            }
            rsCari.close();
            psCari.close();
        } catch (Exception ignored) {}
        return (id != null ? id.trim() : "");
    }

    private void simpanObservationLokal(String tabel, String noRawat, String tglPerawatan, String jamRawat, String status, String idObservation) {
        if (!Sequel.menyimpantf2(tabel, "?,?,?,?,?", "Observation " + tabel, 5, new String[]{
            noRawat, tglPerawatan, jamRawat, status, idObservation
        })) {
            Sequel.mengedittf2(tabel, "no_rawat=? and tgl_perawatan=? and jam_rawat=? and status=?", "id_observation=?", 5, new String[]{
                idObservation, noRawat, tglPerawatan, jamRawat, status
            });
        }
    }

    private int prosesDaftarTTV(String noRawat, String idEncounter, String idpasien, String nmPasien, String noRm, String defaultKdDokter, java.util.List<SatuSehatBundelKelengkapan.TtvRow> daftarTTV) {
        int sentCount = 0;
        try {
            for (SatuSehatBundelKelengkapan.TtvRow row : daftarTTV) {
                String status = row.status;
                String tglPerawatan = row.tglPerawatan;
                String jamRawat = row.jamRawat;
                String effectiveDT = clampEffectiveDateTime(tglPerawatan, jamRawat);

                String nip = row.nip;
                String iddokter = cariPractitionerId(nip, defaultKdDokter);
                if (iddokter == null || iddokter.trim().isEmpty()) {
                    continue;
                }

                boolean isBayi = false;
                try {
                    String umurHariStr = Sequel.cariIsi("select TIMESTAMPDIFF(DAY, tgl_lahir, ?) from pasien where no_rkm_medis=?", tglPerawatan, noRm);
                    if (!umurHariStr.isEmpty() && Integer.parseInt(umurHariStr) <= 365) {
                        isBayi = true;
                    }
                } catch (Exception ignored) {}
                if (!isBayi && nmPasien != null && nmPasien.toUpperCase().startsWith("BY")) {
                    isBayi = true;
                }

                // 1. Suhu (8310-5)
                String rawSuhu = row.suhu;
                Double valSuhu = cleanDouble(rawSuhu);
                if (valSuhu != null && valSuhu > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvsuhu", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8310-5\", \"display\": \"Body temperature\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Suhu Badan di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valSuhu + ", \"unit\": \"degree Celsius\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"Cel\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvsuhu", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim Suhu " + noRawat + ": " + ex);
                        }
                    }
                }

                // 2. Respirasi (9279-1)
                String rawResp = row.respirasi;
                Double valResp = cleanDouble(rawResp);
                if (valResp != null && valResp > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvrespirasi", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"9279-1\", \"display\": \"Respiratory rate\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Respirasi di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valResp + ", \"unit\": \"breaths/minute\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"/min\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvrespirasi", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim Respirasi " + noRawat + ": " + ex);
                        }
                    }
                }

                // 3. Nadi (8867-4)
                String rawNadi = row.nadi;
                Double valNadi = cleanDouble(rawNadi);
                if (valNadi != null && valNadi > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvnadi", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8867-4\", \"display\": \"Heart rate\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Nadi di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valNadi + ", \"unit\": \"beats/minute\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"/min\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvnadi", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim Nadi " + noRawat + ": " + ex);
                        }
                    }
                }

                // 4. SpO2 (59408-5)
                String rawSpO2 = row.spo2;
                Double valSpO2 = cleanDouble(rawSpO2);
                if (valSpO2 != null && valSpO2 > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvspo2", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"59408-5\", \"display\": \"Oxygen saturation\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik SpO2 di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valSpO2 + ", \"unit\": \"percent saturation\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"%\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvspo2", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim SpO2 " + noRawat + ": " + ex);
                        }
                    }
                }

                // 5. GCS (9269-2)
                String rawGcs = row.gcs;
                Double valGcs = cleanGCS(rawGcs);
                if (valGcs != null && valGcs >= 3 && valGcs <= 15) {
                    String existingId = cariIdObservation("satu_sehat_observationttvgcs", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"9269-2\", \"display\": \"Glasgow coma score total\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik GCS di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valGcs.intValue() + ", \"system\": \"http://unitsofmeasure.org\", \"code\": \"{score}\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvgcs", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim GCS " + noRawat + ": " + ex);
                        }
                    }
                }

                // 6. Kesadaran (SNOMED 1104441000000107)
                String rawKesadaran = row.kesadaran;
                String valKesadaran = cleanKesadaran(rawKesadaran);
                if (valKesadaran != null && !valKesadaran.isEmpty()) {
                    String existingId = cariIdObservation("satu_sehat_observationttvkesadaran", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"exam\", \"display\": \"Exam\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"1104441000000107\", \"display\": \"ACVPU (Alert Confusion Voice Pain Unresponsive) scale score\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Kesadaran di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueCodeableConcept\": {\"text\": \"" + valKesadaran + "\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvkesadaran", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim Kesadaran " + noRawat + ": " + ex);
                        }
                    }
                }

                // 7. Tensi (35094-2)
                String rawTensi = row.tensi;
                double[] valTensi = cleanTensi(rawTensi);
                if (valTensi != null) {
                    double sistole = valTensi[0];
                    double diastole = valTensi[1];
                    String existingId = cariIdObservation("satu_sehat_observationttvtensi", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"35094-2\", \"display\": \"Blood pressure panel\"}], \"text\": \"Blood pressure systolic & diastolic\"}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Tensi di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"component\": [" +
                                    "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8480-6\", \"display\": \"Systolic blood pressure\"}]}, \"valueQuantity\": {\"value\": " + sistole + ", \"unit\": \"mmHg\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"mm[Hg]\"}}," +
                                    "{\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8462-4\", \"display\": \"Diastolic blood pressure\"}]}, \"valueQuantity\": {\"value\": " + diastole + ", \"unit\": \"mmHg\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"mm[Hg]\"}}" +
                                "]" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvtensi", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim Tensi " + noRawat + ": " + ex);
                        }
                    }
                }

                // 8. Tinggi Badan (8302-2)
                String rawTB = row.tinggi;
                Double valTB = cleanDouble(rawTB);
                if (valTB != null && valTB > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvtb", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8302-2\", \"display\": \"Body height\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Tinggi Badan di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valTB + ", \"unit\": \"centimeter\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"cm\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvtb", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim TB " + noRawat + ": " + ex);
                        }
                    }
                }

                // 9. Berat Badan (29463-7)
                String rawBB = row.berat;
                Double valBB = cleanDouble(rawBB);
                if (valBB != null && valBB > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvbb", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String[] bbData = cleanBB(valBB, isBayi);
                            String valStr = bbData[0];
                            String unitBB = bbData[1];
                            String codeBB = bbData[2];
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"29463-7\", \"display\": \"Body Weight\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Berat Badan di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valStr + ", \"unit\": \"" + unitBB + "\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"" + codeBB + "\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvbb", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim BB " + noRawat + ": " + ex);
                        }
                    }
                }

                // 10. Lingkar Perut (8280-0)
                String rawLP = row.lp;
                Double valLP = cleanDouble(rawLP);
                if (valLP != null && valLP > 0) {
                    String existingId = cariIdObservation("satu_sehat_observationttvlp", noRawat, tglPerawatan, jamRawat, status);
                    if (existingId == null || existingId.trim().isEmpty()) {
                        try {
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                            String jsonPayload = "{" +
                                "\"resourceType\": \"Observation\"," +
                                "\"status\": \"final\"," +
                                "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"vital-signs\", \"display\": \"Vital Signs\"}]}]," +
                                "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"8280-0\", \"display\": \"Waist Circumference at umbilicus by Tape measure\"}]}," +
                                "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"}," +
                                "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}]," +
                                "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\", \"display\": \"Pemeriksaan Fisik Lingkar Perut di " + (status.equals("Ranap") ? "Rawat Inap" : "Rawat Jalan/IGD") + ", Pasien " + escapeJson(nmPasien) + " Pada Tanggal " + tglPerawatan + " Jam " + jamRawat + "\"}," +
                                "\"effectiveDateTime\": \"" + effectiveDT + "\"," +
                                "\"issued\": \"" + effectiveDT + "\"," +
                                "\"valueQuantity\": {\"value\": " + valLP + ", \"unit\": \"centimeter\", \"system\": \"http://unitsofmeasure.org\", \"code\": \"cm\"}" +
                            "}";
                            requestEntity = new HttpEntity(jsonPayload, headers);
                            String responseBody = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                            JsonNode rootNode = mapper.readTree(responseBody);
                            String idObs = rootNode.path("id").asText();
                            if (idObs != null && !idObs.trim().isEmpty()) {
                                simpanObservationLokal("satu_sehat_observationttvlp", noRawat, tglPerawatan, jamRawat, status, idObs);
                                sentCount++;
                            }
                        } catch (Exception ex) {
                            System.out.println("Error kirim LP " + noRawat + ": " + ex);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Error prosesDaftarTTV (" + noRawat + "): " + e);
        }
        return sentCount;
    }

    private int kirimObservationTTVSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut) {
        int count = 0;
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            if (idEncounter == null || idEncounter.trim().isEmpty()) return 0;

            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                idpasien = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=?", noRawat);
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String nikIbu = Sequel.cariIsi("select ibu.no_ktp from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=?", noRawat);
                if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu.trim());
                }
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return 0;

            String noRm = Sequel.cariIsi("select no_rkm_medis from reg_periksa where no_rawat=?", noRawat);

            String defaultKdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
            if (statusLanjut.equals("Ranap")) {
                String dpjp = Sequel.cariIsi("select kd_dokter from dpjp_ranap where no_rawat=? limit 1", noRawat);
                if (dpjp != null && !dpjp.trim().isEmpty()) defaultKdDokter = dpjp;
            }

            // Ambil seluruh daftar pemeriksaan TTV lintas tabel (CPPT Ralan/Ranap, Triase IGD, Asesmen Keperawatan & Medis)
            java.util.List<SatuSehatBundelKelengkapan.TtvRow> daftarTTV = SatuSehatBundelKelengkapan.getDaftarTTV(koneksi, noRawat);
            count += prosesDaftarTTV(noRawat, idEncounter, idpasien, nmPasien, noRm, defaultKdDokter, daftarTTV);
        } catch (Exception e) {
            System.out.println("Error kirimObservationTTVSatuSehat: " + e);
        }
        return count;
    }

    private void kirimHanyaObservation() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien yang akan dikirim observation terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalObsBaru = 0;
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }

                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        int sentObs = kirimObservationTTVSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);
                        totalObsBaru += sentObs;
                        if (sentObs > 0) {
                            String existingComp = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? limit 1", noRawat);
                            if (existingComp != null && !existingComp.trim().isEmpty()) {
                                kirimCompositionSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut, selTab);
                            }
                        }
                        final int finalR = r;
                        final String finalObs = SatuSehatBundelKelengkapan.cekStatusObservation(noRawat, selTab == 2);
                        SwingUtilities.invokeLater(() -> {
                            activeModel.setValueAt(finalObs, finalR, 10);
                        });
                        if (sentObs > 0 || finalObs.startsWith("Terkirim")) sukses++;
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalTotalObs = totalObsBaru;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Observation TTV Selesai:\n" +
                    "• Kunjungan terproses : " + finalSukses + " kunjungan\n" +
                    "• Parameter TTV baru terkirim : " + finalTotalObs + " Observation",
                    "Status Kirim Observation TTV", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private void kirimHanyaANC() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien yang akan dikirim Status Obstetri / ANC terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalObs = 0;
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }

                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        int sentObs = kirimObservationANCSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);
                        if (sentObs > 0) {
                            sukses++;
                            totalObs += sentObs;
                        }
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalObs = totalObs;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Status Obstetri & ANC Selesai:\n" +
                    "• Pasien berhasil diproses : " + finalSukses + " kunjungan\n" +
                    "• Total Observasi terkirim  : " + finalObs + " parameter\n\n" +
                    "Data tersimpan pada database tabel: satu_sehat_observation_anc.",
                    "Status Kirim Status Obstetri / ANC", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private void kirimHanyaINC() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien yang akan dikirim Pelayanan Persalinan / INC terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalResource = 0;
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }

                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        int sentRes = kirimINCSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);
                        if (sentRes > 0) {
                            sukses++;
                            totalResource += sentRes;
                        }
                        cekDanTutupEpisodePersalinan(noRawat);
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalRes = totalResource;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Pelayanan Persalinan / INC Selesai:\n" +
                    "• Pasien berhasil diproses : " + finalSukses + " kunjungan\n" +
                    "• Total Resource INC terkirim : " + finalRes + " resource (Observation & Composition)\n\n" +
                    "Data tersimpan pada database tabel: satu_sehat_observation_anc dan satu_sehat_composition.",
                    "Status Kirim Pelayanan Persalinan / INC", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private void kirimHanyaSHK() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien yang akan dikirim Skrining SHK terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalResource = 0;
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }

                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        int sentRes = kirimSHKSatuSehat(noRawat);
                        if (sentRes > 0) {
                            sukses++;
                            totalResource += sentRes;
                        }
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalRes = totalResource;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Skrining Hipotiroid Kongenital (SHK) Selesai:\n" +
                    "• Pasien berhasil diproses : " + finalSukses + " kunjungan\n" +
                    "• Total Resource SHK terkirim : " + finalRes + " resource (ServiceRequest/Specimen/Observation/DiagnosticReport)\n\n" +
                    "Data tersimpan pada database tabel: satu_sehat_shk.",
                    "Status Kirim Skrining SHK", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private int kirimSHKSatuSehat(String noRawat) {
        SatuSehatSHKHelper.HasilKirimSHK hasil = SatuSehatSHKHelper.kirimSHK(
            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat, ""
        );
        return hasil.totalResourceTerkirim;
    }

    private void kirimHanyaNeonatus() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien bayi/neonatus terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalResource = 0;
            StringBuilder info = new StringBuilder();
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }

                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        SatuSehatNeonatusHelper.HasilKirimNeonatus res = SatuSehatNeonatusHelper.kirimNeonatus(
                            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat
                        );
                        if (res.adaData) {
                            sukses++;
                            totalResource += res.totalTerkirim;
                            info.append("• ").append(noRawat).append(": ").append(res.pesan).append("\n");
                        }
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalRes = totalResource;
            final String finalInfo = info.toString();
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Use Case Neonatus Selesai:\n" +
                    "• Pasien neonatus diproses : " + finalSukses + " kunjungan\n" +
                    "• Total resource baru terkirim : " + finalRes + " resource\n\n" +
                    (finalInfo.isEmpty() ? "Tidak ada data Penilaian BBL / Awal Medis Neonatus pada baris terpilih." : finalInfo),
                    "Status Kirim Use Case Neonatus", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private void bukaDialogKeperawatan(SatuSehatKirimKeperawatanBase dlg, String noRawat) {
        dlg.isCek();
        dlg.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
        dlg.setLocationRelativeTo(internalFrame1);
        dlg.setNoRawat(noRawat);
        dlg.setVisible(true);
    }

    private void kirimHanyaKeperawatan() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }
        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien terlebih dahulu!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new Thread(() -> {
            int sukses = 0;
            int totalResource = 0;
            for (int r = 0; r < rowCount; r++) {
                if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                    String noRawat = activeModel.getValueAt(r, 2).toString();
                    String nmPasien = activeModel.getValueAt(r, 4).toString();
                    String nik = activeModel.getValueAt(r, 5).toString();

                    String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                    if (idEncounter == null || idEncounter.trim().isEmpty()) {
                        idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                    }
                    if (idEncounter != null && !idEncounter.trim().isEmpty()) {
                        int res = SatuSehatKeperawatanHelper.kirimSemuaKeperawatan(
                            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat
                        );
                        if (res > 0) {
                            sukses++;
                            totalResource += res;
                        }
                    }
                }
            }
            final int finalSukses = sukses;
            final int finalRes = totalResource;
            SwingUtilities.invokeLater(() -> {
                this.setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(internalFrame1,
                    "Kirim Keperawatan (FamilyMemberHistory, Goal, RiskAssessment) Selesai:\n" +
                    "• Kunjungan berhasil diproses : " + finalSukses + " pasien\n" +
                    "• Total resource baru terkirim : " + finalRes + " resource",
                    "Status Kirim Keperawatan SATUSEHAT", JOptionPane.INFORMATION_MESSAGE);
                int selRow = activeTable.getSelectedRow();
                if (selRow >= 0) {
                    updateSelectedRowDetail(activeTable);
                }
            });
        }).start();
    }

    private int kirimNeonatusSatuSehat(String noRawat) {
        if (!SatuSehatNeonatusHelper.hasNeonatusAssessmentData(koneksi, noRawat)) {
            return 0;
        }
        SatuSehatNeonatusHelper.HasilKirimNeonatus hasil = SatuSehatNeonatusHelper.kirimNeonatus(
            koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat
        );
        return hasil.totalTerkirim;
    }

    private void kirimMTBSBukuKIASatuSehat(String noRawat, String idEncounter, String nik, String nmPasien) {
        try {
            if (idEncounter == null || idEncounter.trim().isEmpty()) return;
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();

            // Cek usia balita (< 5 tahun)
            int umurTahun = -1;
            String kdDokter = "", tglReg = "", jamReg = "";
            try (PreparedStatement pst = koneksi.prepareStatement(
                    "select timestampdiff(YEAR, p.tgl_lahir, r.tgl_registrasi) as umur_th, r.kd_dokter, r.tgl_registrasi, r.jam_reg "
                    + "from reg_periksa r inner join pasien p on p.no_rkm_medis=r.no_rkm_medis where r.no_rawat=? limit 1")) {
                pst.setString(1, noRawat);
                try (ResultSet rs = pst.executeQuery()) {
                    if (rs.next()) {
                        umurTahun = rs.getInt("umur_th");
                        kdDokter = rs.getString("kd_dokter");
                        tglReg = rs.getString("tgl_registrasi");
                        jamReg = rs.getString("jam_reg");
                    }
                }
            }
            if (umurTahun < 0 || umurTahun >= 5) return;

            // Cek apakah sudah pernah dikirim (Neonatus / MTBS)
            try {
                String existing = Sequel.cariIsi(
                        "select id_resource from satu_sehat_neonatus_resource where no_rawat=? and jenis_item='OBS_BUKU_KIA' and ifnull(id_resource,'')<>'' limit 1",
                        noRawat);
                if (existing != null && !existing.trim().isEmpty()) return;
            } catch (Exception ignored) {}

            // Kumpulkan catatan klinis balita
            StringBuilder sb = new StringBuilder();
            String[] queries = {
                "select concat_ws(' ', ifnull(keluhan,''), ifnull(pemeriksaan,''), ifnull(penilaian,''), ifnull(rtl,''), ifnull(instruksi,''), ifnull(evaluasi,'')) from pemeriksaan_ralan where no_rawat=?",
                "select concat_ws(' ', ifnull(keluhan,''), ifnull(pemeriksaan,''), ifnull(penilaian,''), ifnull(rtl,''), ifnull(instruksi,''), ifnull(evaluasi,'')) from pemeriksaan_ranap where no_rawat=?",
                "select concat_ws(' ', ifnull(masalah,''), ifnull(rencana,'')) from penilaian_awal_keperawatan_bayi_anak where no_rawat=?",
                "select concat_ws(' ', ifnull(tata,''), ifnull(edukasi,'')) from penilaian_medis_ralan_anak where no_rawat=?",
                "select concat_ws(' ', ifnull(tata,''), ifnull(edukasi,'')) from penilaian_medis_ranap_anak where no_rawat=?"
            };
            for (String q : queries) {
                try (PreparedStatement pst = koneksi.prepareStatement(q)) {
                    pst.setString(1, noRawat);
                    try (ResultSet rs = pst.executeQuery()) {
                        while (rs.next()) {
                            String v = rs.getString(1);
                            if (v != null) sb.append(' ').append(v);
                        }
                    }
                } catch (Exception ignored) {}
            }
            String gab = sb.toString().toLowerCase();
            Boolean pakaiKia = null;
            if (gab.contains("tidak bawa buku kia") || gab.contains("tidak punya buku kia") || gab.contains("belum punya buku kia") || gab.contains("tanpa buku kia")) {
                pakaiKia = Boolean.FALSE;
            } else if (gab.contains("buku kia") || gab.contains("bawa kia") || gab.contains("punya kia")) {
                pakaiKia = Boolean.TRUE;
            }
            if (pakaiKia == null) return;

            String idpasien = (nik != null && !nik.trim().isEmpty()) ? cekViaSatuSehat.tampilIDPasien(nik.trim()) : "";
            if (idpasien == null || idpasien.trim().isEmpty()) return;

            String nikDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=? limit 1", kdDokter);
            String idPraktisi = (nikDokter != null && !nikDokter.trim().isEmpty()) ? cekViaSatuSehat.tampilIDParktisi(nikDokter.trim()) : "";
            if (idPraktisi == null || idPraktisi.trim().isEmpty()) return;

            String tglIso = (tglReg != null && !tglReg.isEmpty() ? tglReg : java.time.LocalDate.now().toString())
                    + "T" + (jamReg != null && !jamReg.isEmpty() ? jamReg : "08:00:00") + "+07:00";

            String payload = "{"
                    + "\"resourceType\": \"Observation\","
                    + "\"status\": \"final\","
                    + "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\", \"code\": \"survey\", \"display\": \"Survey\"}]}],"
                    + "\"code\": {\"coding\": [{\"system\": \"http://terminology.kemkes.go.id\", \"code\": \"TK000369\", \"display\": \"Balita menggunakan Buku KIA\"}]},"
                    + "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"},"
                    + "\"performer\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}],"
                    + "\"encounter\": {\"reference\": \"Encounter/" + idEncounter + "\"},"
                    + "\"effectiveDateTime\": \"" + tglIso + "\","
                    + "\"issued\": \"" + tglIso + "\","
                    + "\"valueBoolean\": " + pakaiKia
                    + "}";

            HttpHeaders hdr = new HttpHeaders();
            hdr.setContentType(MediaType.APPLICATION_JSON);
            hdr.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> ent = new HttpEntity<>(payload, hdr);
            String res = api.getRest().exchange(link + "/Observation", HttpMethod.POST, ent, String.class).getBody();
            String obsId = mapper.readTree(res).path("id").asText();
            if (!obsId.isEmpty()) {
                try (PreparedStatement psSave = koneksi.prepareStatement(
                        "REPLACE INTO satu_sehat_neonatus_resource (no_rawat, jenis_item, resource_type, id_resource, kode, keterangan, status_kirim, pesan_error, tgl_kirim) "
                        + "VALUES (?,'OBS_BUKU_KIA','Observation',?,'TK000369',?,'Terkirim',NULL,NOW())")) {
                    psSave.setString(1, noRawat);
                    psSave.setString(2, obsId);
                    psSave.setString(3, "MTBS Buku KIA: " + (pakaiKia ? "Ya" : "Tidak"));
                    psSave.executeUpdate();
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            System.out.println("Notifikasi MTBS Buku KIA (" + noRawat + "): " + e);
        }
    }

    private int kirimObservationANCSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut) {
        int count = 0;
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            if (idEncounter == null || idEncounter.trim().isEmpty()) return 0;

            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return 0;

            String g = "", p = "", a = "", hidup = "", hpht = "", usiaHamil = "", tp = "", tfu = "", tbj = "", djj = "";
            String tglAsuhan = "", nipPetugas = "", kdDokter = "";

            if (statusLanjut.equals("Ranap")) {
                try (PreparedStatement psR = koneksi.prepareStatement(
                    "select p.riwayat_persalinan_g, p.riwayat_persalinan_p, p.riwayat_persalinan_a, p.riwayat_persalinan_hidup, " +
                    "p.riwayat_hamil_hpht, p.riwayat_hamil_usiahamil, p.riwayat_hamil_tp, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_tfu,''), m.tfu, '') as tfu, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_tbj,''), m.tbj, '') as tbj, " +
                    "coalesce(nullif(p.pemeriksaan_kebidanan_djj,''), m.djj, '') as djj, " +
                    "p.tanggal, coalesce(nullif(p.nip1,''), p.nip2, '') as nip, coalesce(nullif(p.kd_dokter,''), m.kd_dokter, reg.kd_dokter) as kd_dokter " +
                    "from penilaian_awal_keperawatan_kebidanan_ranap p " +
                    "inner join reg_periksa reg on p.no_rawat=reg.no_rawat " +
                    "left join penilaian_medis_ranap_kandungan m on p.no_rawat=m.no_rawat " +
                    "where p.no_rawat=? limit 1"
                )) {
                    psR.setString(1, noRawat);
                    try (ResultSet rsR = psR.executeQuery()) {
                        if (rsR.next()) {
                            g = rsR.getString("riwayat_persalinan_g");
                            p = rsR.getString("riwayat_persalinan_p");
                            a = rsR.getString("riwayat_persalinan_a");
                            hidup = rsR.getString("riwayat_persalinan_hidup");
                            hpht = rsR.getString("riwayat_hamil_hpht");
                            usiaHamil = rsR.getString("riwayat_hamil_usiahamil");
                            tp = rsR.getString("riwayat_hamil_tp");
                            tfu = rsR.getString("tfu");
                            tbj = rsR.getString("tbj");
                            djj = rsR.getString("djj");
                            tglAsuhan = rsR.getString("tanggal");
                            nipPetugas = rsR.getString("nip");
                            kdDokter = rsR.getString("kd_dokter");
                        }
                    }
                }
            } else {
                try (PreparedStatement psJ = koneksi.prepareStatement(
                    "select p.g, p.p, p.a, p.hidup, p.hpht, p.usia_kehamilan, p.tp, " +
                    "coalesce(nullif(p.tfu,''), m.tfu, '') as tfu, " +
                    "coalesce(nullif(p.tbj,''), m.tbj, '') as tbj, " +
                    "coalesce(nullif(p.bjj,''), m.djj, '') as djj, " +
                    "p.tanggal, p.nip, coalesce(m.kd_dokter, reg.kd_dokter) as kd_dokter " +
                    "from penilaian_awal_keperawatan_kebidanan p " +
                    "inner join reg_periksa reg on p.no_rawat=reg.no_rawat " +
                    "left join penilaian_medis_ralan_kandungan m on p.no_rawat=m.no_rawat " +
                    "where p.no_rawat=? limit 1"
                )) {
                    psJ.setString(1, noRawat);
                    try (ResultSet rsJ = psJ.executeQuery()) {
                        if (rsJ.next()) {
                            g = rsJ.getString("g");
                            p = rsJ.getString("p");
                            a = rsJ.getString("a");
                            hidup = rsJ.getString("hidup");
                            hpht = rsJ.getString("hpht");
                            usiaHamil = rsJ.getString("usia_kehamilan");
                            tp = rsJ.getString("tp");
                            tfu = rsJ.getString("tfu");
                            tbj = rsJ.getString("tbj");
                            djj = rsJ.getString("djj");
                            tglAsuhan = rsJ.getString("tanggal");
                            nipPetugas = rsJ.getString("nip");
                            kdDokter = rsJ.getString("kd_dokter");
                        }
                    }
                }
            }

            if (tglAsuhan == null || tglAsuhan.isEmpty()) {
                String tblM = statusLanjut.equals("Ranap") ? "penilaian_medis_ranap_kandungan" : "penilaian_medis_ralan_kandungan";
                try (PreparedStatement psM = koneksi.prepareStatement(
                    "select m.tfu, m.tbj, m.djj, m.tanggal, m.kd_dokter from " + tblM + " m where m.no_rawat=? limit 1"
                )) {
                    psM.setString(1, noRawat);
                    try (ResultSet rsM = psM.executeQuery()) {
                        if (rsM.next()) {
                            tfu = rsM.getString("tfu");
                            tbj = rsM.getString("tbj");
                            djj = rsM.getString("djj");
                            tglAsuhan = rsM.getString("tanggal");
                            kdDokter = rsM.getString("kd_dokter");
                        }
                    }
                }
            }

            if ((tglAsuhan == null || tglAsuhan.isEmpty()) && (g == null || g.isEmpty()) && (tfu == null || tfu.isEmpty()) && (hpht == null || hpht.isEmpty())) {
                return 0;
            }

            String nikPraktisi = "";
            if (kdDokter != null && !kdDokter.trim().isEmpty()) {
                nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
            }
            if ((nikPraktisi == null || !nikPraktisi.trim().matches("\\d{16}")) && nipPetugas != null && !nipPetugas.trim().isEmpty()) {
                nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", nipPetugas);
                if (nikPraktisi == null || !nikPraktisi.trim().matches("\\d{16}")) {
                    nikPraktisi = Sequel.cariIsi("select no_ktp from petugas where nip=?", nipPetugas);
                }
            }
            if (nikPraktisi == null || !nikPraktisi.trim().matches("\\d{16}")) {
                String defDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
                nikPraktisi = Sequel.cariIsi("select no_ktp from pegawai where nik=?", defDokter);
            }

            String idPraktisi = "";
            if (nikPraktisi != null && nikPraktisi.trim().matches("\\d{16}")) {
                idPraktisi = cekViaSatuSehat.tampilIDParktisi(nikPraktisi.trim());
            }
            if ((idPraktisi == null || idPraktisi.trim().isEmpty()) && kdDokter != null && !kdDokter.trim().isEmpty()) {
                idPraktisi = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter);
            }
            if (idPraktisi == null || idPraktisi.trim().isEmpty()) return 0;

            java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
            java.util.Date tglPakai = null;
            if (tglAsuhan != null && !tglAsuhan.trim().isEmpty()) {
                try {
                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglAsuhan.split("\\.")[0].trim());
                } catch (Exception e1) {
                    try {
                        tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tglAsuhan.trim());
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

            Integer gVal = parseIntegerANC(g);
            if (gVal != null && kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11996-6", "[#] Pregnancies", "Gravida", tglIso, "integer", gVal, "")) count++;

            Integer pVal = parseIntegerANC(p);
            if (pVal != null && kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11977-6", "[#] Parity", "Paritas", tglIso, "integer", pVal, "")) count++;

            Integer aVal = parseIntegerANC(a);
            if (aVal != null && kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11612-9", "[#] Abortions", "Abortus", tglIso, "integer", aVal, "")) count++;

            Integer hVal = parseIntegerANC(hidup);
            if (hVal != null && kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11638-4", "[#] Living children", "Anak Hidup", tglIso, "integer", hVal, "")) count++;

            if (hpht != null && hpht.matches("\\d{4}-\\d{2}-\\d{2}") && !hpht.startsWith("0000")) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "8665-2", "Last menstrual period start date", "HPHT", tglIso, "dateTime", hpht, "")) count++;
            }

            Double usiaVal = parseNumericANC(usiaHamil);
            if (usiaVal != null && usiaVal > 0) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11884-4", "Gestational age Estimated", "Usia Kehamilan", tglIso, "quantity", usiaVal, "wk")) count++;
            }

            if (tp != null && tp.matches("\\d{4}-\\d{2}-\\d{2}") && !tp.startsWith("0000")) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11778-8", "Delivery date Estimated", "Taksiran Persalinan", tglIso, "dateTime", tp, "")) count++;
            }

            Double tfuVal = parseNumericANC(tfu);
            if (tfuVal != null && tfuVal > 0) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11881-0", "Uterus Fundal height Tape measure", "Tinggi Fundus Uteri", tglIso, "quantity", tfuVal, "cm")) count++;
            }

            Double tbjVal = parseNumericANC(tbj);
            if (tbjVal != null && tbjVal > 0) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "11727-5", "Estimated weight of fetus", "Taksiran Berat Janin", tglIso, "quantity", tbjVal, "g")) count++;
            }

            Double djjVal = parseNumericANC(djj);
            if (djjVal != null && djjVal > 0) {
                if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "55283-6", "Fetal Heart rate", "Denyut Jantung Janin", tglIso, "quantity", djjVal, "/min")) count++;
            }

            if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi, "82810-3", "Pregnancy status", "Status Kehamilan", tglIso, "concept", "77386006:Pregnant", "")) count++;

        } catch (Exception e) {
            System.out.println("Error kirimObservationANCSatuSehat: " + e);
        }
        return count;
    }

    private boolean kirimObservationItemANC(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                            String idEncounter, String idpasien, String idPraktisi,
                                            String kodeLoinc, String displayLoinc, String namaPemeriksaan,
                                            String tglIso, String tipeValue, Object val, String unit) {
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
            } else if ("concept".equalsIgnoreCase(tipeValue)) {
                String[] parts = val.toString().split(":");
                String cCode = parts[0];
                String cDisp = parts.length > 1 ? parts[1] : parts[0];
                valueJson = "\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://snomed.info/sct\", \"code\": \"" + cCode + "\", \"display\": \"" + cDisp + "\"}]}";
            } else {
                valueJson = "\"valueString\": \"" + val + "\"";
            }

            String jsonPayload = "{" +
                "\"resourceType\": \"Observation\"," +
                "\"status\": \"final\"," +
                "\"category\": [{" +
                    "\"coding\": [{" +
                        "\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\"," +
                        "\"code\": \"exam\"," +
                        "\"display\": \"Exam\"" +
                    "}]" +
                "}]," +
                "\"code\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"http://loinc.org\"," +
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

    private void simpanObservationANCLokal(String noRawat, String tglPerawatan, String jamRawat, String statusLanjut,
                                          String kodeLoinc, String namaPemeriksaan, String nilai, String idObs) {
        try {
            PreparedStatement psSimpan = koneksi.prepareStatement(
                "replace into satu_sehat_observation_anc (no_rawat, tgl_perawatan, jam_rawat, status, kode_loinc, nama_pemeriksaan, nilai, id_observation) values (?,?,?,?,?,?,?,?)"
            );
            try {
                psSimpan.setString(1, noRawat);
                psSimpan.setString(2, tglPerawatan);
                psSimpan.setString(3, jamRawat);
                psSimpan.setString(4, statusLanjut);
                psSimpan.setString(5, kodeLoinc);
                psSimpan.setString(6, namaPemeriksaan);
                psSimpan.setString(7, nilai);
                psSimpan.setString(8, idObs);
                psSimpan.executeUpdate();
            } finally {
                psSimpan.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi simpanObservationANCLokal: " + e);
        }
    }

    private Integer parseIntegerANC(String raw) {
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

    private Double parseNumericANC(String raw) {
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

    private int kirimINCSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut) {
        int count = 0;
        try {
            if (link.isEmpty()) link = koneksiDB.URLFHIRSATUSEHAT();
            if (idEncounter == null || idEncounter.trim().isEmpty()) return 0;

            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String nikIbu = Sequel.cariIsi(
                    "select coalesce(p_ibu.no_ktp, '') from reg_periksa r " +
                    "inner join penilaian_bayi_baru_lahir pbn on pbn.no_rawat = r.no_rawat " +
                    "inner join pasien p_ibu on p_ibu.no_rkm_medis = pbn.no_rkm_medis_ibu " +
                    "where r.no_rawat=?", noRawat
                );
                if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasien(nikIbu.trim());
                }
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return 0;

            String waktuMulai = "", waktuSelesai = "", kdDokter = "", nipPetugas = "";
            String macamPersalinan = "", apgar = "", bb = "", pb = "", ketuban = "", kontraksi = "", statusLahir = "", catatan = "";

            try (PreparedStatement psInc = koneksi.prepareStatement(
                "select cp.mulai, cp.selesai, cp.kd_dokter, cp.nip, cp.apgar_score, cp.bb, cp.pb, " +
                "cp.status_lahir, cp.ketuban, cp.kontraksi_uterus, cp.catatan, " +
                "coalesce(nullif(pbn.macam_persalinan,''), 'Spontan') as macam_persalinan " +
                "from catatan_persalinan cp " +
                "left join reg_periksa r on r.no_rawat = cp.no_rawat " +
                "left join penilaian_bayi_baru_lahir pbn on pbn.no_rkm_medis_ibu = r.no_rkm_medis " +
                "where cp.no_rawat=? limit 1"
            )) {
                psInc.setString(1, noRawat);
                try (ResultSet rsInc = psInc.executeQuery()) {
                    if (rsInc.next()) {
                        waktuMulai = rsInc.getString("mulai") != null ? rsInc.getString("mulai") : "";
                        waktuSelesai = rsInc.getString("selesai") != null ? rsInc.getString("selesai") : "";
                        kdDokter = rsInc.getString("kd_dokter") != null ? rsInc.getString("kd_dokter") : "";
                        nipPetugas = rsInc.getString("nip") != null ? rsInc.getString("nip") : "";
                        apgar = rsInc.getString("apgar_score") != null ? rsInc.getString("apgar_score") : "";
                        bb = rsInc.getString("bb") != null ? rsInc.getString("bb") : "";
                        pb = rsInc.getString("pb") != null ? rsInc.getString("pb") : "";
                        statusLahir = rsInc.getString("status_lahir") != null ? rsInc.getString("status_lahir") : "";
                        ketuban = rsInc.getString("ketuban") != null ? rsInc.getString("ketuban") : "";
                        kontraksi = rsInc.getString("kontraksi_uterus") != null ? rsInc.getString("kontraksi_uterus") : "";
                        catatan = rsInc.getString("catatan") != null ? rsInc.getString("catatan") : "";
                        macamPersalinan = rsInc.getString("macam_persalinan") != null ? rsInc.getString("macam_persalinan") : "Spontan";
                    }
                }
            }

            if (macamPersalinan.isEmpty() || (waktuMulai.isEmpty() && waktuSelesai.isEmpty())) {
                try (PreparedStatement psBbl = koneksi.prepareStatement(
                    "select pbn.tanggal, pbn.jam, pbn.macam_persalinan, pbn.bblahir as bb, pbn.panjang_badan as pb, " +
                    "pbn.n1 as apgar, r.kd_dokter " +
                    "from penilaian_bayi_baru_lahir pbn " +
                    "inner join reg_periksa r on r.no_rawat = pbn.no_rawat " +
                    "where pbn.no_rawat=? or pbn.no_rkm_medis_ibu = (select no_rkm_medis from reg_periksa where no_rawat=?) limit 1"
                )) {
                    psBbl.setString(1, noRawat);
                    psBbl.setString(2, noRawat);
                    try (ResultSet rsBbl = psBbl.executeQuery()) {
                        if (rsBbl.next()) {
                            waktuMulai = rsBbl.getString("tanggal") + " " + rsBbl.getString("jam");
                            macamPersalinan = rsBbl.getString("macam_persalinan") != null ? rsBbl.getString("macam_persalinan") : "Spontan";
                            if (bb.isEmpty()) bb = rsBbl.getString("bb") != null ? rsBbl.getString("bb") : "";
                            if (pb.isEmpty()) pb = rsBbl.getString("pb") != null ? rsBbl.getString("pb") : "";
                            if (apgar.isEmpty()) apgar = rsBbl.getString("apgar") != null ? rsBbl.getString("apgar") : "";
                            if (kdDokter.isEmpty()) kdDokter = rsBbl.getString("kd_dokter") != null ? rsBbl.getString("kd_dokter") : "";
                        }
                    }
                }
            }

            if (macamPersalinan.trim().isEmpty() && apgar.trim().isEmpty()) {
                return 0;
            }

            if (kdDokter.isEmpty()) {
                kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
            }
            String ktpDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
            String idPraktisi = "";
            if (ktpDokter != null && !ktpDokter.trim().isEmpty()) {
                idPraktisi = cekViaSatuSehat.tampilIDParktisi(ktpDokter.trim());
            }
            if (idPraktisi == null || idPraktisi.trim().isEmpty()) {
                String ktpBidan = Sequel.cariIsi("select no_ktp from pegawai where nik=?", nipPetugas);
                if (ktpBidan != null && !ktpBidan.trim().isEmpty()) {
                    idPraktisi = cekViaSatuSehat.tampilIDParktisi(ktpBidan.trim());
                }
            }
            if (idPraktisi == null || idPraktisi.trim().isEmpty()) {
                idPraktisi = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter);
            }
            if (idPraktisi == null || idPraktisi.trim().isEmpty()) return 0;

            String tglPerawatan = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
            String jamRawat = "12:00:00";
            java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
            java.util.Date tglPakai = now;
            String wPakai = !waktuSelesai.isEmpty() ? waktuSelesai : (!waktuMulai.isEmpty() ? waktuMulai : "");
            if (!wPakai.isEmpty()) {
                try {
                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(wPakai.split("\\.")[0].trim());
                } catch (Exception e1) {
                    try {
                        tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(wPakai.trim());
                    } catch (Exception ignored) {}
                }
            }
            if (tglPakai.after(now)) tglPakai = now;
            java.text.SimpleDateFormat sdfIso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
            sdfIso.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
            String tglIso = sdfIso.format(tglPakai);

            // 1. Observasi Cara Persalinan (LOINC 57071-3 / Obstetric delivery method)
            String snomedPersalinan = "5174000:Spontaneous vaginal delivery";
            String mpLower = macamPersalinan.toLowerCase();
            if (mpLower.contains("sc") || mpLower.contains("sectio") || mpLower.contains("caesar")) {
                snomedPersalinan = "11466000:Cesarean section";
            } else if (mpLower.contains("vakum") || mpLower.contains("vacuum")) {
                snomedPersalinan = "39499002:Vacuum extraction delivery";
            } else if (mpLower.contains("forceps") || mpLower.contains("tang") || mpLower.contains("cunam")) {
                snomedPersalinan = "24545003:Forceps delivery";
            }

            if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                    "57071-3", "Obstetric delivery method", "Cara Persalinan (" + macamPersalinan + ")",
                    tglIso, "concept", snomedPersalinan, "")) {
                count++;
            }

            // 2. Observasi APGAR Score 1 Menit (LOINC 9272-6)
            if (!apgar.trim().isEmpty() && apgar.replaceAll("[^0-9]", "").length() > 0) {
                try {
                    int valApgar = Integer.parseInt(apgar.replaceAll("[^0-9]", ""));
                    if (valApgar >= 0 && valApgar <= 10) {
                        if (kirimObservationItemANC(noRawat, tglPerawatan, jamRawat, statusLanjut, idEncounter, idpasien, idPraktisi,
                                "9272-6", "1 minute Apgar Measure", "APGAR Score Menit 1",
                                tglIso, "integer", valApgar, "{score}")) {
                            count++;
                        }
                    }
                } catch (Exception ignored) {}
            }

            // 3. Composition Laporan Persalinan (LOINC 57074-7 / Labor and delivery note)
            String compId = Sequel.cariIsi(
                "select id_composition from satu_sehat_composition where no_rawat=? and coding_code='57074-7' limit 1",
                noRawat
            );
            if (compId == null || compId.trim().isEmpty()) {
                compId = Sequel.cariIsi(
                    "select id_composition from satu_sehat_composition where no_rawat=? and title like '%Persalinan%' limit 1",
                    noRawat
                );
            }

            if (compId == null || compId.trim().isEmpty()) {
                try {
                    headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                    StringBuilder sbNarrative = new StringBuilder();
                    sbNarrative.append("<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">");
                    sbNarrative.append("<p><b>Laporan Persalinan (Intranatal Care / INC)</b></p>");
                    sbNarrative.append("<p>Ibu: ").append(nmPasien.replace("\"", "'")).append("</p>");
                    sbNarrative.append("<p>Cara Persalinan: ").append(macamPersalinan).append("</p>");
                    if (!statusLahir.isEmpty()) sbNarrative.append("<p>Status Lahir: ").append(statusLahir).append("</p>");
                    if (!bb.isEmpty()) sbNarrative.append("<p>Berat Badan Bayi: ").append(bb).append(" g</p>");
                    if (!pb.isEmpty()) sbNarrative.append("<p>Panjang Badan Bayi: ").append(pb).append(" cm</p>");
                    if (!apgar.isEmpty()) sbNarrative.append("<p>APGAR Score: ").append(apgar).append("</p>");
                    if (!ketuban.isEmpty()) sbNarrative.append("<p>Kondisi Ketuban: ").append(ketuban).append("</p>");
                    if (!kontraksi.isEmpty()) sbNarrative.append("<p>Kontraksi Uterus: ").append(kontraksi).append("</p>");
                    if (!catatan.isEmpty()) sbNarrative.append("<p>Catatan: ").append(catatan.replace("\"", "'")).append("</p>");
                    sbNarrative.append("</div>");

                    String jsonComp = "{" +
                        "\"resourceType\": \"Composition\"," +
                        "\"identifier\": {" +
                            "\"system\": \"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\"," +
                            "\"value\": \"" + noRawat.replaceAll("/", "") + "-INC\"" +
                        "}," +
                        "\"status\": \"final\"," +
                        "\"type\": {" +
                            "\"coding\": [{" +
                                "\"system\": \"http://loinc.org\"," +
                                "\"code\": \"57074-7\"," +
                                "\"display\": \"Labor and delivery note\"" +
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
                        "\"author\": [{\"reference\": \"Practitioner/" + idPraktisi + "\"}]," +
                        "\"title\": \"Laporan Persalinan (Intranatal Care / INC)\"," +
                        "\"section\": [{" +
                            "\"title\": \"Catatan Persalinan\"," +
                            "\"code\": {\"coding\": [{\"system\": \"http://loinc.org\", \"code\": \"57074-7\", \"display\": \"Labor and delivery note\"}]}," +
                            "\"text\": {\"status\": \"additional\", \"div\": \"" + sbNarrative.toString() + "\"}" +
                        "}]" +
                    "}";

                    requestEntity = new HttpEntity(jsonComp, headers);
                    String res = api.getRest().exchange(link + "/Composition", HttpMethod.POST, requestEntity, String.class).getBody();
                    JsonNode rootNode = mapper.readTree(res);
                    String responseId = rootNode.path("id").asText();
                    if (responseId != null && !responseId.trim().isEmpty()) {
                        compId = responseId;
                    }
                } catch (Exception ex) {
                    System.out.println("Notifikasi Bridging Composition INC (" + noRawat + "): " + ex);
                    if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                        System.out.println("Detail Response Server Composition INC: " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
                    }
                }

                if (compId != null && !compId.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, compId, "57074-7", "Labor and delivery note", "Laporan Persalinan (INC)");
                    count++;
                }
            } else {
                count++;
            }

        } catch (Exception e) {
            System.out.println("Error kirimINCSatuSehat: " + e.getMessage());
        }
        return count;
    }

    private String kirimCompositionSatuSehat(String noRawat, String idEncounter, String nik, String nmPasien, String statusLanjut, int selTab) {
        String idComp = "";
        try {
            // 1. Cek apakah sudah tersimpan di satu_sehat_composition atau tabel rme spesifik
            idComp = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? limit 1", noRawat);
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_rme_rawat_jalan where no_rawat=? limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, idComp, "88645-7", "Outpatient hospital Discharge summary", "Resume Medis Rawat Jalan");
                }
            }
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_rme_rawat_inap where no_rawat=? limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, idComp, "18842-5", "Discharge summary", "Resume Medis Rawat Inap");
                }
            }
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_triase_igd where no_rawat=? limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, idComp, "75500-9", "Emergency department triage assessment note", "Resume Triase IGD");
                }
            }
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_laporan_tindakan where no_rawat=? limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, idComp, "28570-0", "Procedure note", "Laporan Tindakan");
                    return idComp;
                }
            }
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_persetujuan_penolakan_tindakan where no_rawat=? and ifnull(id_composition,'')!='' limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    simpanCompositionLokal(noRawat, idComp, "64293-4", "Procedure consent Document", "Informed Consent Tindakan");
                    return idComp;
                }
            }
            if (idComp == null || idComp.trim().isEmpty()) {
                idComp = Sequel.cariIsi("select id_composition from satu_sehat_composition where no_rawat=? and (coding_code='57074-7' or title like '%Persalinan%') limit 1", noRawat);
                if (idComp != null && !idComp.trim().isEmpty()) {
                    return idComp;
                }
            }
            boolean isUpdateComp = (idComp != null && !idComp.trim().isEmpty());

            // 3. Bangun / perbarui Composition berdasarkan tipe kunjungan (termasuk seluruh referensi Observation TTV)
            if (idEncounter == null || idEncounter.trim().isEmpty()) return isUpdateComp ? idComp : "";

            String idpasien = "";
            if (nik != null && !nik.trim().isEmpty()) {
                idpasien = cekViaSatuSehat.tampilIDPasien(nik.trim());
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                idpasien = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=?", noRawat);
            }
            if (idpasien == null || idpasien.trim().isEmpty()) {
                String nikIbu = Sequel.cariIsi("select ibu.no_ktp from penilaian_bayi_baru_lahir bbl inner join pasien ibu on ibu.no_rkm_medis=bbl.no_rkm_medis_ibu where bbl.no_rawat=?", noRawat);
                if (nikIbu != null && !nikIbu.trim().isEmpty()) {
                    idpasien = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu.trim());
                }
            }
            if (idpasien == null || idpasien.trim().isEmpty()) return "";

            String kdDokter = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
            if (selTab == 2) {
                String dpjp = Sequel.cariIsi("select kd_dokter from dpjp_ranap where no_rawat=? limit 1", noRawat);
                if (dpjp != null && !dpjp.trim().isEmpty()) kdDokter = dpjp;
            }
            String ktpDokter = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDokter);
            String nmDokter = Sequel.cariIsi("select nama from pegawai where nik=?", kdDokter);
            String iddokter = "";
            if (ktpDokter != null && !ktpDokter.trim().isEmpty()) {
                iddokter = cekViaSatuSehat.tampilIDParktisi(ktpDokter.trim());
            }
            if (iddokter == null || iddokter.trim().isEmpty()) {
                iddokter = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", kdDokter);
            }
            if (iddokter == null || iddokter.trim().isEmpty()) return "";

            String loincCode = "88645-7";
            String loincDisplay = "Outpatient hospital Discharge summary";
            String docTitle = "Resume Medis Rawat Jalan";
            if (selTab == 2) {
                loincCode = "18842-5";
                loincDisplay = "Discharge summary";
                docTitle = "Resume Medis Rawat Inap";
            } else if (selTab == 1) {
                loincCode = "75500-9";
                loincDisplay = "Emergency department triage assessment note";
                docTitle = "Triase Gawat Darurat";
            }

            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            SatuSehatResumeMedisHelper.ResumeData resumeData =
                SatuSehatResumeMedisHelper.loadResumeData(koneksi, noRawat, selTab == 2, selTab == 1);
            resumeData.idPasien = idpasien;
            resumeData.idDokter = iddokter;
            resumeData.idEncounter = idEncounter;
            resumeData.existingId = isUpdateComp ? idComp.trim() : "";
            if (nmPasien != null && !nmPasien.trim().isEmpty()) {
                resumeData.nmPasien = nmPasien.trim();
            }
            if (nmDokter != null && !nmDokter.trim().isEmpty()) {
                resumeData.nmDokter = nmDokter.trim();
            }

            // Pastikan timestamp tidak melebihi waktu sekarang (-15s) untuk validasi SATUSEHAT
            java.util.Date nowComp = new java.util.Date(System.currentTimeMillis() - 15000);
            String tglRegStr = (resumeData.tglMasuk != null && !resumeData.tglMasuk.trim().isEmpty())
                ? resumeData.tglMasuk.trim()
                : Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=?", noRawat);
            if (tglRegStr != null && !tglRegStr.trim().isEmpty()) {
                try {
                    java.util.Date tglPakaiComp = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tglRegStr.trim());
                    if (tglPakaiComp.after(nowComp)) {
                        java.text.SimpleDateFormat sdfComp = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                        sdfComp.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
                        resumeData.tglRegIso = sdfComp.format(nowComp);
                    }
                } catch (Exception ignored) {}
            }

            String jsonPayload = SatuSehatResumeMedisHelper.buildCompositionJson(koneksi, mapper, resumeData);

            requestEntity = new HttpEntity(jsonPayload, headers);
            String responseBody;
            if (isUpdateComp) {
                try {
                    responseBody = api.getRest().exchange(link + "/Composition/" + idComp.trim(), HttpMethod.PUT, requestEntity, String.class).getBody();
                } catch (Exception putEx) {
                    return idComp.trim();
                }
            } else {
                responseBody = api.getRest().exchange(link + "/Composition", HttpMethod.POST, requestEntity, String.class).getBody();
            }
            JsonNode rootNode = mapper.readTree(responseBody);
            String responseId = rootNode.path("id").asText();
            if (responseId != null && !responseId.trim().isEmpty()) {
                simpanCompositionLokal(noRawat, responseId, loincCode, loincDisplay, docTitle);
                if (selTab == 2) {
                    Sequel.menyimpantf2("satu_sehat_rme_rawat_inap", "?,?", "No.Rawat", 2, new String[]{ noRawat, responseId });
                } else {
                    Sequel.menyimpantf2("satu_sehat_rme_rawat_jalan", "?,?", "No.Rawat", 2, new String[]{ noRawat, responseId });
                }
                return responseId;
            }
            if (isUpdateComp) return idComp.trim();
        } catch (Exception e) {
            System.out.println("Error kirimCompositionSatuSehat: " + e);
            if (idComp != null && !idComp.trim().isEmpty()) return idComp.trim();
        }
        return "";
    }

    private void simpanCompositionLokal(String noRawat, String idComp, String code, String display, String title) {
        try {
            PreparedStatement psComp = koneksi.prepareStatement(
                "insert into satu_sehat_composition (no_rawat, id_composition, status, coding_code, coding_system, coding_display, title, tgl_composition, tgl_kirim) " +
                "values (?, ?, 'final', ?, 'http://loinc.org', ?, ?, now(), now()) " +
                "on duplicate key update id_composition=values(id_composition), status=values(status), coding_code=values(coding_code), " +
                "coding_display=values(coding_display), title=values(title), tgl_kirim=now()"
            );
            psComp.setString(1, noRawat);
            psComp.setString(2, idComp);
            psComp.setString(3, code);
            psComp.setString(4, display);
            psComp.setString(5, title);
            psComp.executeUpdate();
            psComp.close();
        } catch (Exception ex) {
            System.out.println("Error simpan satu_sehat_composition: " + ex);
        }
    }

    private void kirimBundel() {
        widget.Table activeTable = getActiveTable();
        DefaultTableModel activeModel = (DefaultTableModel) activeTable.getModel();
        int rowCount = activeModel.getRowCount();
        int selTab = tabPane.getSelectedIndex();
        String statusLanjut = (selTab == 2 ? "Ranap" : "Ralan");

        int totalPilih = 0;
        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                totalPilih++;
            }
        }

        if (totalPilih == 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih / centang data pasien yang akan dikirim terlebih dahulu!");
            return;
        }

        int sukses = 0;
        int gagal = 0;

        for (int r = 0; r < rowCount; r++) {
            if (Boolean.parseBoolean(activeModel.getValueAt(r, 0).toString())) {
                String noRawat = activeModel.getValueAt(r, 2).toString();
                String nmPasien = activeModel.getValueAt(r, 4).toString();
                String nik = activeModel.getValueAt(r, 5).toString();

                // LAPIS 1: Audit Klinis Pra-TTE & Pra-Bundel
                String warningKlinis = validasiKlinisPraBundel(noRawat);
                if (!warningKlinis.isEmpty()) {
                    int konfirm = JOptionPane.showConfirmDialog(internalFrame1,
                        "Peringatan Pra-TTE & IDRG (No. Rawat: " + noRawat + "):\n" +
                        warningKlinis + "\n" +
                        "Disarankan memperbaiki data RME di atas sebelum berkas dikemas & dikirim ke SatuSehat.\n" +
                        "Apakah Anda tetap ingin melanjutkan pengiriman sekarang?",
                        "Audit Klinis Pra-TTE SatuSehat", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (konfirm != JOptionPane.YES_OPTION) {
                        continue;
                    }
                }

                // 1. Cek & Sync Encounter (jika sudah ada dan Ranap berubah, otomatis PUT update status/lokasi/DPJP)
                String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
                if (idEncounter == null || idEncounter.trim().isEmpty()) {
                    idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien);
                } else if ("Ranap".equalsIgnoreCase(statusLanjut) && SatuSehatRanapHelper.isEncounterSyncNeeded(koneksi, noRawat)) {
                    idEncounter = kirimEncounterSatuSehat(noRawat, statusLanjut, nik, nmPasien, null, idEncounter);
                }

                if (idEncounter == null || idEncounter.trim().isEmpty()) {
                    activeModel.setValueAt("Gagal (Encounter)", r, 12);
                    gagal++;
                    continue;
                }

                // 2. Kirim Condition (Diagnosa)
                kirimConditionSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);

                // 3. Kirim Procedure (Prosedur)
                kirimProcedureSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);

                // 4. Kirim Observation (TTV - Tanda-tanda Vital)
                kirimObservationTTVSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);

                // 4b. Kirim Observation (Status Obstetri / ANC)
                kirimObservationANCSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);

                // 4c. Kirim Pelayanan Persalinan & Intranatal Care (INC)
                kirimINCSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut);

                // 4d. Kirim Skrining Hipotiroid Kongenital (SHK) jika ada datanya
                kirimSHKSatuSehat(noRawat);

                // 4e. Kirim Use Case Neonatus (Penilaian BBL & Awal Medis Neonatus) jika ada datanya
                kirimNeonatusSatuSehat(noRawat);

                // 4f. Kirim Playbook MTBS 2026: Balita Menggunakan Buku KIA (TK000369)
                kirimMTBSBukuKIASatuSehat(noRawat, idEncounter, nik, nmPasien);

                // 4g. Kirim FamilyMemberHistory, Goal, dan RiskAssessment dari Pengkajian Keperawatan
                SatuSehatKeperawatanHelper.kirimSemuaKeperawatan(koneksi, Sequel, api, cekViaSatuSehat, mapper, link, noRawat);

                // 4h. Kirim ServiceRequest Rencana Kontrol Kembali & Konsultasi Internal jika ada
                SatuSehatBundelHelper.kirimServiceRequestKontrol(noRawat, null);
                SatuSehatBundelHelper.kirimServiceRequestKonsultasi(noRawat, null);

                // 4i. Khusus Ranap: Pengkajian Awal, Diet, MedAdmin, & seluruh resource Ranap Playbook 02
                if (selTab == 2 || !"Ralan".equalsIgnoreCase(statusLanjut)) {
                    SatuSehatBundelHelper.kirimPengkajianAwalRanap(noRawat, null);
                    SatuSehatBundelHelper.kirimNutritionOrderRanap(noRawat, null);
                    SatuSehatBundelHelper.kirimMedicationAdministrationRanap(noRawat, null);
                    SatuSehatRanapHelper.kirimSemuaRanap(noRawat, null);
                }

                // 5. Kirim / Sync Composition (Dokumen RME / Bundel)
                String idComp = kirimCompositionSatuSehat(noRawat, idEncounter, nik, nmPasien, statusLanjut, selTab);

                // 5b. Jika pasien ibu melahirkan, otomatis deteksi dan tutup Episode Kehamilan (ANC) via PATCH
                cekDanTutupEpisodePersalinan(noRawat);

                // 6. Update status di tabel (1 single query optimal)
                SatuSehatBundelKelengkapan.StatusBundel sbData = SatuSehatBundelKelengkapan.getStatus(noRawat, selTab == 2);
                activeModel.setValueAt(sbData.getColEncounter(), r, 7);
                activeModel.setValueAt(sbData.getColCondition(), r, 8);
                activeModel.setValueAt(sbData.getColProcedure(), r, 9);
                activeModel.setValueAt(sbData.getColObservation(), r, 10);
                activeModel.setValueAt(sbData.getColComposition(), r, 11);
                activeModel.setValueAt(sbData.getStatusBundel(), r, 12);
                activeModel.setValueAt(false, r, 0);

                sukses++;
            }
        }

        final int finalSukses = sukses;
        final int finalGagal = gagal;
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(internalFrame1,
                "Proses Pengiriman SatuSehat Selesai:\n" +
                "• Berhasil dikirim : " + finalSukses + " kunjungan\n" +
                "• Gagal dikirim    : " + finalGagal + " kunjungan\n\n" +
                "Data tersimpan langsung pada tabel resmi: satu_sehat_encounter, satu_sehat_condition, satu_sehat_procedure, satu_sehat_observationttv (TTV), satu_sehat_observation_anc (ANC/INC), satu_sehat_shk (SHK), satu_sehat_neonatus_resource (Neonatus), dan satu_sehat_composition.",
                "Status Pengiriman SatuSehat", JOptionPane.INFORMATION_MESSAGE);
            
            int selRow = activeTable.getSelectedRow();
            if (selRow >= 0) {
                updateSelectedRowDetail(activeTable);
            }
        });
    }

    private void cetakBundel() {
        DefaultTableModel activeModel = getActiveModel();
        if (activeModel.getRowCount() == 0) {
            fungsi.validasi.showMessage( "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl.Registrasi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Poli/Ruang</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Encounter</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Condition</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Procedure</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Observation</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Composition</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status Bundel</b></td>" +
                    "</tr>"
                );
                for (int r = 0; r < activeModel.getRowCount(); r++) {
                    htmlContent.append(
                        "<tr class='isi'>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 1).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 2).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 3).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 4).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 5).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 6).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 7).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 8).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 9).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 10).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 11).toString() + "</td>" +
                            "<td valign='top'>" + activeModel.getValueAt(r, 12).toString() + "</td>" +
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

                File f = new File("DataSatuSehatBundel.html");
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                            "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                                "<tr class='isi2'>" +
                                    "<td valign='top' align='center'>" +
                                        "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                        akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                        akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                        "<font size='2' face='Tahoma'>DATA PENGIRIMAN BUNDEL SATUSEHAT<br><br></font>" +
                                    "</td>" +
                                "</tr>" +
                            "</table>"));
                bw.close();
                Desktop.getDesktop().browse(f.toURI());
            } catch (Exception e) {
                System.out.println("Notifikasi Cetak : " + e);
            } finally {
                setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    private void bukaSMPKTerpilih() {
        widget.Table activeTable = getActiveTable();
        int row = activeTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(internalFrame1, "Silahkan pilih baris pasien di tabel terlebih dahulu!");
            return;
        }
        String noRawat = activeTable.getValueAt(row, 2).toString();
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        SatuSehatKirimSMPK smpk = new SatuSehatKirimSMPK(null, false);
        smpk.isCek();
        smpk.setSize(internalFrame1.getWidth(), internalFrame1.getHeight());
        smpk.setLocationRelativeTo(internalFrame1);
        smpk.setNoRawat(noRawat);
        smpk.setVisible(true);
        this.setCursor(Cursor.getDefaultCursor());
    }
}
