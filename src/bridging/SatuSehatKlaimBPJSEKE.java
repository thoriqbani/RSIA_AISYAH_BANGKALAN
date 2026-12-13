/*
 * Form Terpadu Klaim BPJS Kesehatan SATUSEHAT (EKE)
 * Menggabungkan pemantauan Coverage, Eligibility, Account, ChargeItem, Invoice,
 * serta Review Dokumen Klaim (EKE) dan Permintaan Dokumen Tambahan (Webhook BPJS).
 */
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

public final class SatuSehatKlaimBPJSEKE extends javax.swing.JDialog {
    private static final String ORG_BPJS = "100071505";

    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Frame parentFrame;
    private String link = "";

    private final DefaultTableModel tabCoverage;
    private final DefaultTableModel tabEligibility;
    private final DefaultTableModel tabAccount;
    private final DefaultTableModel tabChargeItem;
    private final DefaultTableModel tabInvoice;
    private final DefaultTableModel tabEke;
    private final DefaultTableModel tabWebhook;

    private widget.InternalFrame internalFrame1;
    private widget.TabPane tabPane;
    private widget.Table tbCoverage, tbEligibility, tbAccount, tbChargeItem, tbInvoice, tbEke, tbWebhook;
    private widget.panelisi panelGlass8, panelGlass9, panelAksiEke;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.TextBox TCari;
    private widget.ComboBox cmbStatus;
    private widget.Label LCount, lblTgl, lblSd, lblKeyword, lblStatus;
    private widget.Button BtnCari, BtnAll, BtnKeluar;
    private widget.Button BtnBukaCoverage, BtnBukaChargeItem, BtnBukaInvoice;
    private widget.Button BtnKirimEke, BtnCekStatusEke, BtnPatchLengkap, BtnTidakDilengkapi, BtnOnHold, BtnRekonstruksi, BtnEncounterIGD;

    public SatuSehatKlaimBPJSEKE(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        this.parentFrame = parent;

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif URLFHIRSATUSEHAT: " + e);
        }

        tabCoverage = createReadOnlyModel(new String[]{
            "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP",
            "No.Kartu BPJS", "No.SEP", "ID Encounter", "ID Coverage/Account", "Status"
        });
        tabEligibility = createReadOnlyModel(new String[]{
            "No.SEP", "Tgl.SEP", "No.Rawat", "No.RM", "Nama Pasien",
            "No.Kartu BPJS", "Kelas", "Diag Awal", "Nama Diagnosa", "ID CoverageEligibilityResponse"
        });
        tabAccount = createReadOnlyModel(new String[]{
            "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "Penjamin",
            "No.SEP", "ID Encounter", "ID Account"
        });
        tabChargeItem = createReadOnlyModel(new String[]{
            "Sumber", "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien",
            "Kd.Tindakan", "Nama Tindakan", "Kode KPTL", "Biaya", "ID ChargeItem"
        });
        tabInvoice = createReadOnlyModel(new String[]{
            "Tgl.Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP",
            "Total Biaya", "ID Encounter", "ID Invoice"
        });
        tabEke = createReadOnlyModel(new String[]{
            "No.SEP", "Tgl.SEP", "No.Rawat", "No.RM", "No.KTP", "Nama Pasien",
            "ID EKE (Task)", "ID Encounter", "ID CER", "Status", "Tgl.Kirim"
        });
        tabWebhook = createReadOnlyModel(new String[]{
            "ID", "No.SEP", "No.Rawat", "Task Code", "Layanan/Doc (Task Service)",
            "Code", "Status", "Catatan", "Waktu"
        });

        initComponents();
        initDatabase();
        setLocation(10, 2);
        setSize(1024, 680);
    }

    private DefaultTableModel createReadOnlyModel(String[] cols) {
        return new DefaultTableModel(null, cols) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
    }

    private void initDatabase() {
        try {
            if (koneksi == null) {
                return;
            }
            try (Statement stmt = koneksi.createStatement()) {
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `satu_sehat_jkn_sep` (" +
                    "  `no_rawat` varchar(17) NOT NULL," +
                    "  `no_sep` varchar(40) DEFAULT NULL," +
                    "  `id_account` varchar(50) DEFAULT NULL," +
                    "  `id_coverage_eligibility_response` varchar(50) DEFAULT NULL," +
                    "  `tgl_kirim` datetime DEFAULT CURRENT_TIMESTAMP," +
                    "  PRIMARY KEY (`no_rawat`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
                );
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `satu_sehat_dke_task` (" +
                    "  `no_rawat` varchar(17) NOT NULL," +
                    "  `id_task` varchar(64) DEFAULT NULL," +
                    "  `status` varchar(40) DEFAULT NULL," +
                    "  `tgl_kirim` datetime DEFAULT CURRENT_TIMESTAMP," +
                    "  PRIMARY KEY (`no_rawat`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
                );
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `satu_sehat_eke_webhook` (" +
                    "  `id` bigint NOT NULL AUTO_INCREMENT," +
                    "  `no_sep` varchar(40) DEFAULT ''," +
                    "  `no_rawat` varchar(17) DEFAULT ''," +
                    "  `task_code` varchar(64) DEFAULT ''," +
                    "  `task_service` varchar(150) DEFAULT ''," +
                    "  `code` varchar(64) DEFAULT ''," +
                    "  `status` varchar(40) DEFAULT 'requested'," +
                    "  `catatan` text," +
                    "  `waktu` datetime DEFAULT CURRENT_TIMESTAMP," +
                    "  PRIMARY KEY (`id`)," +
                    "  KEY `idx_eke_sep` (`no_sep`)," +
                    "  KEY `idx_eke_rawat` (`no_rawat`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
                );
            }
        } catch (Exception e) {
            System.out.println("Notifikasi initDatabase SatuSehatKlaimBPJSEKE: " + e);
        }
    }

    private widget.Table createStyledTable(DefaultTableModel model, int[] widths) {
        widget.Table tbl = new widget.Table();
        tbl.setModel(model);
        tbl.setPreferredScrollableViewportSize(new Dimension(500, 400));
        tbl.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbl.setDefaultRenderer(Object.class, new WarnaTable());
        for (int i = 0; i < widths.length && i < tbl.getColumnCount(); i++) {
            TableColumn col = tbl.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
        }
        return tbl;
    }

    private void initComponents() {
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Klaim BPJS Kesehatan SATUSEHAT (EKE) ]::",
            TitledBorder.DEFAULT_JUSTIFICATION,
            TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // Filter Panel Atas
        panelGlass9 = new widget.panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        lblTgl = new widget.Label();
        lblTgl.setText("Tgl. Registrasi :");
        lblTgl.setPreferredSize(new Dimension(88, 23));
        panelGlass9.add(lblTgl);

        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(92, 23));
        panelGlass9.add(DTPCari1);

        lblSd = new widget.Label();
        lblSd.setText("s.d.");
        lblSd.setPreferredSize(new Dimension(24, 23));
        panelGlass9.add(lblSd);

        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(92, 23));
        panelGlass9.add(DTPCari2);

        lblKeyword = new widget.Label();
        lblKeyword.setText("Key Word :");
        lblKeyword.setPreferredSize(new Dimension(65, 23));
        panelGlass9.add(lblKeyword);

        TCari = new widget.TextBox();
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.setPreferredSize(new Dimension(170, 23));
        TCari.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    runBackground(() -> tampilSesuaiTab());
                }
            }
        });
        panelGlass9.add(TCari);

        lblStatus = new widget.Label();
        lblStatus.setText("Status :");
        lblStatus.setPreferredSize(new Dimension(48, 23));
        panelGlass9.add(lblStatus);

        cmbStatus = new widget.ComboBox();
        cmbStatus.setModel(new DefaultComboBoxModel(new String[]{"Semua", "Belum Terkirim", "Sudah Terkirim"}));
        cmbStatus.setPreferredSize(new Dimension(120, 23));
        panelGlass9.add(cmbStatus);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('C');
        BtnCari.setText("Cari");
        BtnCari.setToolTipText("Alt+C");
        BtnCari.setPreferredSize(new Dimension(85, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampilSesuaiTab()));
        panelGlass9.add(BtnCari);

        internalFrame1.add(panelGlass9, BorderLayout.PAGE_START);

        // TabPane Tengah
        tabPane = new widget.TabPane();
        tabPane.setFont(new Font("Tahoma", 0, 11));

        // Tab 1: Coverage
        tbCoverage = createStyledTable(tabCoverage, new int[]{90, 115, 70, 160, 115, 105, 130, 180, 180, 110});
        tabPane.addTab("Coverage", wrapTableWithToolbar(tbCoverage, createCoverageToolbar()));

        // Tab 2: Eligibility
        tbEligibility = createStyledTable(tabEligibility, new int[]{130, 85, 115, 70, 160, 105, 50, 75, 180, 200});
        tabPane.addTab("Eligibility", wrapTableOnly(tbEligibility));

        // Tab 3: Account
        tbAccount = createStyledTable(tabAccount, new int[]{90, 115, 70, 160, 130, 130, 180, 180});
        tabPane.addTab("Account", wrapTableOnly(tbAccount));

        // Tab 4: ChargeItem
        tbChargeItem = createStyledTable(tabChargeItem, new int[]{90, 90, 115, 70, 150, 85, 180, 85, 90, 180});
        tabPane.addTab("ChargeItem", wrapTableWithToolbar(tbChargeItem, createChargeItemToolbar()));

        // Tab 5: Invoice
        tbInvoice = createStyledTable(tabInvoice, new int[]{90, 115, 70, 160, 115, 100, 180, 180});
        tabPane.addTab("Invoice", wrapTableWithToolbar(tbInvoice, createInvoiceToolbar()));

        // Tab 6: Review Dokumen Klaim (EKE)
        tabPane.addTab("Review Dokumen Klaim (EKE)", createEkePanel());

        tabPane.addChangeListener(e -> runBackground(() -> tampilSesuaiTab()));
        internalFrame1.add(tabPane, BorderLayout.CENTER);

        // Panel Navigasi Bawah
        panelGlass8 = new widget.panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 44));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        JLabel lblRec = new widget.Label();
        lblRec.setText("Record :");
        lblRec.setPreferredSize(new Dimension(55, 23));
        panelGlass8.add(lblRec);

        LCount = new widget.Label();
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setPreferredSize(new Dimension(70, 23));
        panelGlass8.add(LCount);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setPreferredSize(new Dimension(100, 30));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            cmbStatus.setSelectedIndex(0);
            runBackground(() -> tampilSesuaiTab());
        });
        panelGlass8.add(BtnAll);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setPreferredSize(new Dimension(100, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        internalFrame1.add(panelGlass8, BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private JPanel wrapTableOnly(widget.Table table) {
        JPanel p = new JPanel(new BorderLayout(1, 1));
        p.setOpaque(false);
        widget.ScrollPane sp = new widget.ScrollPane();
        sp.setOpaque(true);
        sp.setViewportView(table);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private JPanel wrapTableWithToolbar(widget.Table table, widget.panelisi toolbar) {
        JPanel p = new JPanel(new BorderLayout(1, 1));
        p.setOpaque(false);
        widget.ScrollPane sp = new widget.ScrollPane();
        sp.setOpaque(true);
        sp.setViewportView(table);
        p.add(sp, BorderLayout.CENTER);
        p.add(toolbar, BorderLayout.PAGE_END);
        return p;
    }

    private widget.panelisi createCoverageToolbar() {
        widget.panelisi bar = new widget.panelisi();
        bar.setPreferredSize(new Dimension(44, 42));
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        BtnBukaCoverage = new widget.Button();
        BtnBukaCoverage.setIcon(new ImageIcon(getClass().getResource("/picture/34.png")));
        BtnBukaCoverage.setText("Kirim Coverage / Account / Eligibility");
        BtnBukaCoverage.setPreferredSize(new Dimension(250, 28));
        BtnBukaCoverage.addActionListener(e -> {
            SatuSehatKirimCoverage dlg = new SatuSehatKirimCoverage(parentFrame, true);
            dlg.setSize(this.getWidth() - 40, this.getHeight() - 40);
            dlg.setLocationRelativeTo(this);
            dlg.tampil();
            dlg.setVisible(true);
            runBackground(() -> tampilSesuaiTab());
        });
        bar.add(BtnBukaCoverage);
        return bar;
    }

    private widget.panelisi createChargeItemToolbar() {
        widget.panelisi bar = new widget.panelisi();
        bar.setPreferredSize(new Dimension(44, 42));
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        BtnBukaChargeItem = new widget.Button();
        BtnBukaChargeItem.setIcon(new ImageIcon(getClass().getResource("/picture/34.png")));
        BtnBukaChargeItem.setText("Buka Form Kirim ChargeItem");
        BtnBukaChargeItem.setPreferredSize(new Dimension(210, 28));
        BtnBukaChargeItem.addActionListener(e -> {
            SatuSehatKirimChargeItem dlg = new SatuSehatKirimChargeItem(parentFrame, true);
            dlg.setSize(this.getWidth() - 40, this.getHeight() - 40);
            dlg.setLocationRelativeTo(this);
            dlg.tampil();
            dlg.setVisible(true);
            runBackground(() -> tampilSesuaiTab());
        });
        bar.add(BtnBukaChargeItem);
        return bar;
    }

    private widget.panelisi createInvoiceToolbar() {
        widget.panelisi bar = new widget.panelisi();
        bar.setPreferredSize(new Dimension(44, 42));
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        BtnBukaInvoice = new widget.Button();
        BtnBukaInvoice.setIcon(new ImageIcon(getClass().getResource("/picture/34.png")));
        BtnBukaInvoice.setText("Buka Form Kirim Invoice");
        BtnBukaInvoice.setPreferredSize(new Dimension(200, 28));
        BtnBukaInvoice.addActionListener(e -> {
            SatuSehatKirimInvoice dlg = new SatuSehatKirimInvoice(parentFrame, true);
            dlg.setSize(this.getWidth() - 40, this.getHeight() - 40);
            dlg.setLocationRelativeTo(this);
            dlg.tampil();
            dlg.setVisible(true);
            runBackground(() -> tampilSesuaiTab());
        });
        bar.add(BtnBukaInvoice);
        return bar;
    }

    private JPanel createEkePanel() {
        JPanel root = new JPanel(new BorderLayout(1, 1));
        root.setOpaque(false);

        tbEke = createStyledTable(tabEke, new int[]{130, 85, 115, 70, 115, 160, 180, 180, 180, 105, 125});
        tbEke.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                int row = tbEke.getSelectedRow();
                if (row >= 0) {
                    String noSep = nz(String.valueOf(tbEke.getValueAt(row, 0)));
                    String noRawat = nz(String.valueOf(tbEke.getValueAt(row, 2)));
                    runBackground(() -> tampilWebhook(noSep, noRawat));
                }
            }
        });
        widget.ScrollPane spTop = new widget.ScrollPane();
        spTop.setOpaque(true);
        spTop.setViewportView(tbEke);

        tbWebhook = createStyledTable(tabWebhook, new int[]{50, 130, 115, 130, 210, 100, 100, 220, 125});
        widget.ScrollPane spBot = new widget.ScrollPane();
        spBot.setOpaque(true);
        spBot.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new java.awt.Color(230, 235, 225)),
            "Permintaan Dokumen Tambahan (Webhook BPJS)",
            TitledBorder.DEFAULT_JUSTIFICATION,
            TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        spBot.setViewportView(tbWebhook);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, spTop, spBot);
        split.setResizeWeight(0.62);
        split.setDividerSize(5);
        root.add(split, BorderLayout.CENTER);

        panelAksiEke = new widget.panelisi();
        panelAksiEke.setPreferredSize(new Dimension(44, 42));
        panelAksiEke.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 6));

        BtnKirimEke = createEkeActionBtn("Kirim Rencana EKE", "/picture/34.png", 140);
        BtnKirimEke.addActionListener(e -> runBackground(() -> kirimRencanaEke()));

        BtnCekStatusEke = createEkeActionBtn("Cek Status EKE", "/picture/accept.png", 125);
        BtnCekStatusEke.addActionListener(e -> runBackground(() -> cekStatusEke()));

        BtnPatchLengkap = createEkeActionBtn("Patch Lengkap", "/picture/save-16x16.png", 120);
        BtnPatchLengkap.addActionListener(e -> runBackground(() -> patchStatusEke("completed")));

        BtnTidakDilengkapi = createEkeActionBtn("Tidak Dilengkapi", "/picture/stop_f2.png", 130);
        BtnTidakDilengkapi.addActionListener(e -> runBackground(() -> patchStatusEke("failed")));

        BtnOnHold = createEkeActionBtn("Tanda (On Hold)", "/picture/inventaris.png", 130);
        BtnOnHold.addActionListener(e -> runBackground(() -> patchStatusEke("on-hold")));

        BtnRekonstruksi = createEkeActionBtn("Rekonstruksi Data", "/picture/Search-16x16.png", 135);
        BtnRekonstruksi.addActionListener(e -> runBackground(() -> tampilEke()));

        BtnEncounterIGD = createEkeActionBtn("Kirim Encounter IGD", "/picture/34.png", 145);
        BtnEncounterIGD.addActionListener(e -> {
            SatuSehatKirimEncounter dlg = new SatuSehatKirimEncounter(parentFrame, true);
            dlg.setSize(this.getWidth() - 40, this.getHeight() - 40);
            dlg.setLocationRelativeTo(this);
            dlg.isCek();
            dlg.setVisible(true);
            runBackground(() -> tampilEke());
        });

        panelAksiEke.add(BtnKirimEke);
        panelAksiEke.add(BtnCekStatusEke);
        panelAksiEke.add(BtnPatchLengkap);
        panelAksiEke.add(BtnTidakDilengkapi);
        panelAksiEke.add(BtnOnHold);
        panelAksiEke.add(BtnRekonstruksi);
        panelAksiEke.add(BtnEncounterIGD);

        root.add(panelAksiEke, BorderLayout.PAGE_END);
        return root;
    }

    private widget.Button createEkeActionBtn(String text, String iconPath, int width) {
        widget.Button btn = new widget.Button();
        btn.setIcon(new ImageIcon(getClass().getResource(iconPath)));
        btn.setText(text);
        btn.setPreferredSize(new Dimension(width, 28));
        return btn;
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

    private String nz(String s) {
        return s == null ? "" : s;
    }

    private static String nodeText(JsonNode node, String defaultValue) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return defaultValue;
        }
        String text = node.asText();
        return text == null ? defaultValue : text;
    }

    private String escJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ");
    }

    public void tampilSesuaiTab() {
        int idx = tabPane.getSelectedIndex();
        if (idx == 0) {
            tampilCoverage();
        } else if (idx == 1) {
            tampilEligibility();
        } else if (idx == 2) {
            tampilAccount();
        } else if (idx == 3) {
            tampilChargeItem();
        } else if (idx == 4) {
            tampilInvoice();
        } else if (idx == 5) {
            tampilEke();
        }
    }

    private void tampilCoverage() {
        Valid.tabelKosong(tabCoverage);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.no_ktp, " +
            "coalesce(nullif(bs.no_kartu,''), rp.no_peserta, '') as no_peserta, " +
            "coalesce(bs.no_sep,'') as no_sep, coalesce(sse.id_encounter,'') as id_encounter, " +
            "coalesce(ssj.id_account,'') as id_account, coalesce(ssj.id_coverage_eligibility_response,'') as id_cer " +
            "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "left join bridging_sep bs on rp.no_rawat=bs.no_rawat " +
            "left join satu_sehat_encounter sse on rp.no_rawat=sse.no_rawat " +
            "left join satu_sehat_jkn_sep ssj on rp.no_rawat=ssj.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or bs.no_sep like ?) ") +
            "order by rp.tgl_registrasi desc, rp.no_rawat desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
                ps.setString(6, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idAcct = nz(rs.getString("id_account"));
                    String idCer = nz(rs.getString("id_cer"));
                    boolean terkirim = !idAcct.isEmpty() && !idCer.isEmpty();
                    if ("Belum Terkirim".equals(statusFilter) && terkirim) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && !terkirim) {
                        continue;
                    }
                    String status = terkirim ? "Terkirim" : (!idAcct.isEmpty() ? "Account Terkirim" : "Belum Terkirim");
                    tabCoverage.addRow(new Object[]{
                        nz(rs.getString("tgl_registrasi")), nz(rs.getString("no_rawat")), nz(rs.getString("no_rkm_medis")),
                        nz(rs.getString("nm_pasien")), nz(rs.getString("no_ktp")), nz(rs.getString("no_peserta")),
                        nz(rs.getString("no_sep")), nz(rs.getString("id_encounter")), idAcct, status
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilCoverage: " + e);
        }
        LCount.setText("" + tabCoverage.getRowCount());
    }

    private void tampilEligibility() {
        Valid.tabelKosong(tabEligibility);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select coalesce(bs.no_sep,'') as no_sep, coalesce(bs.tglsep, rp.tgl_registrasi) as tglsep, " +
            "rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, " +
            "coalesce(nullif(bs.no_kartu,''), rp.no_peserta, '') as no_peserta, " +
            "coalesce(bs.klsrawat,'3') as klsrawat, coalesce(bs.diagawal,'') as diagawal, " +
            "coalesce(bs.nmdiagnosaawal,'') as nmdiag, coalesce(ssj.id_coverage_eligibility_response,'') as id_cer " +
            "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "left join bridging_sep bs on rp.no_rawat=bs.no_rawat " +
            "left join satu_sehat_jkn_sep ssj on rp.no_rawat=ssj.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or bs.no_sep like ?) ") +
            "order by rp.tgl_registrasi desc, rp.no_rawat desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
                ps.setString(6, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idCer = nz(rs.getString("id_cer"));
                    if ("Belum Terkirim".equals(statusFilter) && !idCer.isEmpty()) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && idCer.isEmpty()) {
                        continue;
                    }
                    tabEligibility.addRow(new Object[]{
                        nz(rs.getString("no_sep")), nz(rs.getString("tglsep")), nz(rs.getString("no_rawat")),
                        nz(rs.getString("no_rkm_medis")), nz(rs.getString("nm_pasien")), nz(rs.getString("no_peserta")),
                        nz(rs.getString("klsrawat")), nz(rs.getString("diagawal")), nz(rs.getString("nmdiag")), idCer
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilEligibility: " + e);
        }
        LCount.setText("" + tabEligibility.getRowCount());
    }

    private void tampilAccount() {
        Valid.tabelKosong(tabAccount);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, pj.png_jawab, " +
            "coalesce(bs.no_sep,'') as no_sep, coalesce(sse.id_encounter,'') as id_encounter, " +
            "coalesce(ssj.id_account,'') as id_account " +
            "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "inner join penjab pj on rp.kd_pj=pj.kd_pj " +
            "left join bridging_sep bs on rp.no_rawat=bs.no_rawat " +
            "left join satu_sehat_encounter sse on rp.no_rawat=sse.no_rawat " +
            "left join satu_sehat_jkn_sep ssj on rp.no_rawat=ssj.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or bs.no_sep like ?) ") +
            "order by rp.tgl_registrasi desc, rp.no_rawat desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
                ps.setString(6, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idAcct = nz(rs.getString("id_account"));
                    if ("Belum Terkirim".equals(statusFilter) && !idAcct.isEmpty()) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && idAcct.isEmpty()) {
                        continue;
                    }
                    tabAccount.addRow(new Object[]{
                        nz(rs.getString("tgl_registrasi")), nz(rs.getString("no_rawat")), nz(rs.getString("no_rkm_medis")),
                        nz(rs.getString("nm_pasien")), nz(rs.getString("png_jawab")), nz(rs.getString("no_sep")),
                        nz(rs.getString("id_encounter")), idAcct
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilAccount: " + e);
        }
        LCount.setText("" + tabAccount.getRowCount());
    }

    private void tampilChargeItem() {
        Valid.tabelKosong(tabChargeItem);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select 'rawat_jl_dr' as src, rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, " +
            "t.kd_jenis_prw, jp.nm_perawatan, ssmt.kode_kptl, t.biaya_rawat, " +
            "ifnull(ssc.id_chargeitem,'') as id_chargeitem " +
            "from rawat_jl_dr t " +
            "inner join reg_periksa rp on rp.no_rawat=t.no_rawat " +
            "inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "inner join jns_perawatan jp on jp.kd_jenis_prw=t.kd_jenis_prw " +
            "inner join satu_sehat_mapping_tindakan ssmt on ssmt.kd_jenis_prw=t.kd_jenis_prw and ssmt.sumber='Ralan' " +
            "left join satu_sehat_chargeitem ssc on ssc.no_rawat=t.no_rawat and ssc.kd_jenis_prw=t.kd_jenis_prw " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or jp.nm_perawatan like ?) ") +
            "order by rp.tgl_registrasi desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
                ps.setString(6, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idCi = nz(rs.getString("id_chargeitem"));
                    if ("Belum Terkirim".equals(statusFilter) && !idCi.isEmpty()) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && idCi.isEmpty()) {
                        continue;
                    }
                    tabChargeItem.addRow(new Object[]{
                        nz(rs.getString("src")), nz(rs.getString("tgl_registrasi")), nz(rs.getString("no_rawat")),
                        nz(rs.getString("no_rkm_medis")), nz(rs.getString("nm_pasien")), nz(rs.getString("kd_jenis_prw")),
                        nz(rs.getString("nm_perawatan")), nz(rs.getString("kode_kptl")), nz(rs.getString("biaya_rawat")), idCi
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilChargeItem: " + e);
        }
        LCount.setText("" + tabChargeItem.getRowCount());
    }

    private void tampilInvoice() {
        Valid.tabelKosong(tabInvoice);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.no_ktp, " +
            "sum(rawat_jl_dr.biaya_rawat) as total, " +
            "ifnull(sse.id_encounter,'') as id_encounter, " +
            "ifnull(ssi.id_invoice,'') as id_invoice " +
            "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "inner join rawat_jl_dr on rawat_jl_dr.no_rawat=rp.no_rawat " +
            "left join satu_sehat_encounter sse on sse.no_rawat=rp.no_rawat " +
            "left join satu_sehat_invoice ssi on ssi.no_rawat=rp.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ?) ") +
            "group by rp.no_rawat order by rp.tgl_registrasi desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idInv = nz(rs.getString("id_invoice"));
                    if ("Belum Terkirim".equals(statusFilter) && !idInv.isEmpty()) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && idInv.isEmpty()) {
                        continue;
                    }
                    tabInvoice.addRow(new Object[]{
                        nz(rs.getString("tgl_registrasi")), nz(rs.getString("no_rawat")), nz(rs.getString("no_rkm_medis")),
                        nz(rs.getString("nm_pasien")), nz(rs.getString("no_ktp")), nz(rs.getString("total")),
                        nz(rs.getString("id_encounter")), idInv
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilInvoice: " + e);
        }
        LCount.setText("" + tabInvoice.getRowCount());
    }

    private void tampilEke() {
        Valid.tabelKosong(tabEke);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String q = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem().toString();
        String sql =
            "select coalesce(bs.no_sep,'') as no_sep, coalesce(bs.tglsep, rp.tgl_registrasi) as tglsep, " +
            "rp.no_rawat, rp.no_rkm_medis, p.no_ktp, p.nm_pasien, " +
            "coalesce(ssd.id_task,'') as id_task, coalesce(sse.id_encounter,'') as id_encounter, " +
            "coalesce(ssj.id_coverage_eligibility_response,'') as id_cer, " +
            "coalesce(ssd.status,'Belum Terkirim') as status_dke, coalesce(ssd.tgl_kirim,'') as tgl_kirim " +
            "from reg_periksa rp inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
            "left join bridging_sep bs on rp.no_rawat=bs.no_rawat " +
            "left join satu_sehat_encounter sse on rp.no_rawat=sse.no_rawat " +
            "left join satu_sehat_jkn_sep ssj on rp.no_rawat=ssj.no_rawat " +
            "left join satu_sehat_dke_task ssd on rp.no_rawat=ssd.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            (q.isEmpty() ? "" : "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or bs.no_sep like ?) ") +
            "order by rp.tgl_registrasi desc, rp.no_rawat desc limit 200";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            if (!q.isEmpty()) {
                String like = "%" + q + "%";
                ps.setString(3, like);
                ps.setString(4, like);
                ps.setString(5, like);
                ps.setString(6, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String idTask = nz(rs.getString("id_task"));
                    if ("Belum Terkirim".equals(statusFilter) && !idTask.isEmpty()) {
                        continue;
                    }
                    if ("Sudah Terkirim".equals(statusFilter) && idTask.isEmpty()) {
                        continue;
                    }
                    String statusDke = idTask.isEmpty() ? "Belum Terkirim" : nz(rs.getString("status_dke"));
                    tabEke.addRow(new Object[]{
                        nz(rs.getString("no_sep")), nz(rs.getString("tglsep")), nz(rs.getString("no_rawat")),
                        nz(rs.getString("no_rkm_medis")), nz(rs.getString("no_ktp")), nz(rs.getString("nm_pasien")),
                        idTask, nz(rs.getString("id_encounter")), nz(rs.getString("id_cer")),
                        statusDke, nz(rs.getString("tgl_kirim"))
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilEke: " + e);
        }
        LCount.setText("" + tabEke.getRowCount());
        tampilWebhook("", "");
    }

    private void tampilWebhook(String noSep, String noRawat) {
        Valid.tabelKosong(tabWebhook);
        String sql =
            "select id, no_sep, no_rawat, task_code, task_service, code, status, catatan, waktu " +
            "from satu_sehat_eke_webhook " +
            (noSep.isEmpty() && noRawat.isEmpty() ? "" : "where no_sep=? or no_rawat=? ") +
            "order by id desc limit 100";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            if (!noSep.isEmpty() || !noRawat.isEmpty()) {
                ps.setString(1, noSep);
                ps.setString(2, noRawat);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabWebhook.addRow(new Object[]{
                        rs.getString("id"), nz(rs.getString("no_sep")), nz(rs.getString("no_rawat")),
                        nz(rs.getString("task_code")), nz(rs.getString("task_service")),
                        nz(rs.getString("code")), nz(rs.getString("status")),
                        nz(rs.getString("catatan")), nz(rs.getString("waktu"))
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampilWebhook: " + e);
        }
    }

    private void kirimRencanaEke() {
        int row = tbEke.getSelectedRow();
        if (row < 0) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Pilih satu baris data pasien pada tabel EKE terlebih dahulu."));
            return;
        }
        String noRawat = nz(String.valueOf(tbEke.getValueAt(row, 2)));
        String ktpPasien = nz(String.valueOf(tbEke.getValueAt(row, 4)));
        String idTaskExisting = nz(String.valueOf(tbEke.getValueAt(row, 6)));
        String idEncounter = nz(String.valueOf(tbEke.getValueAt(row, 7)));
        String idCer = nz(String.valueOf(tbEke.getValueAt(row, 8)));

        if (!idTaskExisting.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Task EKE sudah terkirim dengan ID: " + idTaskExisting));
            return;
        }
        if (ktpPasien.isEmpty() || idEncounter.isEmpty() || idCer.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "No.KTP, ID Encounter, dan ID CoverageEligibilityResponse wajib tersedia."));
            return;
        }
        try {
            String idPasien = cekViaSatuSehat.tampilIDPasien(ktpPasien);
            if (idPasien == null || idPasien.isEmpty()) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "ID Pasien SATUSEHAT tidak ditemukan untuk NIK: " + ktpPasien));
                return;
            }
            String nowIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").format(new Date());
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String taskBody = "{" +
                "\"resourceType\":\"Task\"," +
                "\"status\":\"requested\"," +
                "\"intent\":\"order\"," +
                "\"priority\":\"routine\"," +
                "\"code\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"electronic-claim-document-review\",\"display\":\"Electronic Claim Document Review\"}],\"text\":\"Permintaan Review Dokumen Klaim\"}," +
                "\"focus\":{\"reference\":\"CoverageEligibilityResponse/" + escJson(idCer) + "\"}," +
                "\"for\":{\"reference\":\"Patient/" + escJson(idPasien) + "\"}," +
                "\"encounter\":{\"reference\":\"Encounter/" + escJson(idEncounter) + "\"}," +
                "\"authoredOn\":\"" + nowIso + "\"," +
                "\"lastModified\":\"" + nowIso + "\"," +
                "\"requester\":{\"reference\":\"Organization/" + koneksiDB.IDSATUSEHAT() + "\"}," +
                "\"owner\":{\"reference\":\"Organization/" + ORG_BPJS + "\"}," +
                "\"input\":[" +
                    "{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"eligibility-document\",\"display\":\"Eligibility Document\"}]},\"valueReference\":{\"reference\":\"CoverageEligibilityResponse/" + escJson(idCer) + "\"}}," +
                    "{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id\",\"code\":\"electronic-claim-document\",\"display\":\"Electronic Claim Document\"}]},\"valueReference\":{\"reference\":\"Encounter/" + escJson(idEncounter) + "\"}}" +
                "]" +
            "}";
            HttpEntity<String> requestEntity = new HttpEntity<String>(taskBody, headers);
            String resp = api.getRest().exchange(link + "/Task", HttpMethod.POST, requestEntity, String.class).getBody();
            String idTask = nodeText(mapper.readTree(resp).path("id"), "");
            if (!idTask.isEmpty()) {
                Sequel.queryu2tf(
                    "insert into satu_sehat_dke_task values(?,?,?,now()) on duplicate key update id_task=values(id_task),status=values(status),tgl_kirim=now()",
                    3, new String[]{noRawat, idTask, "requested"}
                );
                SwingUtilities.invokeLater(() -> {
                    tbEke.setValueAt(idTask, row, 6);
                    tbEke.setValueAt("requested", row, 9);
                    JOptionPane.showMessageDialog(this, "Rencana EKE berhasil dikirim. ID Task: " + idTask);
                });
            }
        } catch (Exception e) {
            System.out.println("Notifikasi kirimRencanaEke: " + e);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Gagal mengirim Rencana EKE: " + e.getMessage()));
        }
    }

    private void cekStatusEke() {
        int row = tbEke.getSelectedRow();
        if (row < 0) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Pilih baris pada tabel EKE terlebih dahulu."));
            return;
        }
        String noRawat = nz(String.valueOf(tbEke.getValueAt(row, 2)));
        String idTask = nz(String.valueOf(tbEke.getValueAt(row, 6)));
        if (idTask.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "ID Task EKE masih kosong."));
            return;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> requestEntity = new HttpEntity<String>(headers);
            String resp = api.getRest().exchange(link + "/Task/" + idTask, HttpMethod.GET, requestEntity, String.class).getBody();
            JsonNode root = mapper.readTree(resp);
            String st = nodeText(root.path("status"), "");
            if (!st.isEmpty()) {
                Sequel.queryu2tf("update satu_sehat_dke_task set status=? where no_rawat=?", 2, new String[]{st, noRawat});
                SwingUtilities.invokeLater(() -> {
                    tbEke.setValueAt(st, row, 9);
                    JOptionPane.showMessageDialog(this, "Status Task EKE terbaru: " + st);
                });
            }
        } catch (Exception e) {
            System.out.println("Notifikasi cekStatusEke: " + e);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Gagal cek status EKE: " + e.getMessage()));
        }
    }

    private void patchStatusEke(String targetStatus) {
        int row = tbEke.getSelectedRow();
        if (row < 0) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Pilih baris pada tabel EKE terlebih dahulu."));
            return;
        }
        String noRawat = nz(String.valueOf(tbEke.getValueAt(row, 2)));
        String idTask = nz(String.valueOf(tbEke.getValueAt(row, 6)));
        if (idTask.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "ID Task EKE masih kosong. Kirim Rencana EKE terlebih dahulu."));
            return;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Content-Type", "application/json-patch+json");
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            String patchBody = "[{\"op\":\"replace\",\"path\":\"/status\",\"value\":\"" + escJson(targetStatus) + "\"}]";
            HttpEntity<String> requestEntity = new HttpEntity<String>(patchBody, headers);
            String resp = api.getRest().exchange(link + "/Task/" + idTask, HttpMethod.valueOf("PATCH"), requestEntity, String.class).getBody();
            String st = nodeText(mapper.readTree(resp).path("status"), targetStatus);
            Sequel.queryu2tf("update satu_sehat_dke_task set status=? where no_rawat=?", 2, new String[]{st, noRawat});
            SwingUtilities.invokeLater(() -> {
                tbEke.setValueAt(st, row, 9);
                JOptionPane.showMessageDialog(this, "Status Task EKE diperbarui menjadi: " + st);
            });
        } catch (Exception e) {
            System.out.println("Notifikasi patchStatusEke: " + e);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Gagal PATCH status EKE: " + e.getMessage()));
        }
    }
}
