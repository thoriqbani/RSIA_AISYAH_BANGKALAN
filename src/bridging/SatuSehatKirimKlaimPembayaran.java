package bridging;

import static bridging.SatuSehatFhirClient.nz;

import bridging.SatuSehatFhirClient.FhirResponse;
import bridging.SatuSehatKlaimPembayaranHelper.VisitContext;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Form Terpadu SATUSEHAT: Coverage, CoverageEligibilityRequest, ChargeItemResponse,
 * BillingStatus, Claim, ClaimResponse, PaymentReconciliation, PaymentNotice,
 * serta CommunicationRequest & Communication.
 */
public final class SatuSehatKirimKlaimPembayaran extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private widget.InternalFrame internalFrame1;
    private widget.ScrollPane Scroll;
    private widget.Table tbData;
    private JTabbedPane tabMain;
    private JTextArea txtLog;
    private widget.panelisi panelGlass8, panelGlass9;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.ComboBox CmbFilterPayor;
    private widget.TextBox TCari;
    private widget.Label LCount;
    private widget.Button BtnCari, BtnAll, BtnKeluar;
    private widget.Button BtnCoverage, BtnElig, BtnChargeResp, BtnClaim, BtnClaimResp, BtnPayment, BtnComm;
    private JPopupMenu jPopupMenu1;

    public SatuSehatKirimKlaimPembayaran(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        SatuSehatKlaimPembayaranHelper.ensureTables(koneksi);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Reg", "No.Rawat", "No.RM", "Nama Pasien", "Cara Bayar",
            "No.Peserta/SEP", "Tagihan", "ID Encounter", "ID Account", "ID Invoice",
            "ID Coverage", "ID CER Req", "ID Claim", "ID ClaimResp",
            "ID PayRecon", "ID PayNotice", "ID BillingSts"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? java.lang.Boolean.class : java.lang.String.class;
            }
        };

        initComponents();
        setLocation(10, 2);
        setSize(1080, 680);
    }

    private void initComponents() {
        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
                "::[ SATUSEHAT Klaim, Eligibilitas, BillingStatus, Payment & Komunikasi ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new Font("Tahoma", Font.PLAIN, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new BorderLayout(2, 2));

        tbData = new widget.Table();
        tbData.setModel(tabMode);
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {24, 80, 115, 70, 150, 120, 130, 90, 130, 130, 130, 130, 130, 130, 130, 130, 130, 130};
        for (int i = 0; i < widths.length; i++) {
            tbData.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        tbData.setDefaultRenderer(Object.class, new WarnaTable());

        jPopupMenu1 = new JPopupMenu();
        addPopup("Pilih Semua", () -> setAllChecked(true));
        addPopup("Hilangkan Pilihan", () -> setAllChecked(false));
        jPopupMenu1.addSeparator();
        addPopup("GET / Coverage ($search)", () -> runSelectedOrFirst(this::doGetCoverage));
        addPopup("GET / CER $everything", () -> runSelectedOrFirst(this::doGetCerEverything));
        addPopup("GET / Claim $everything", () -> runSelectedOrFirst(this::doGetClaimEverything));
        addPopup("GET / ClaimResponse", () -> runSelectedOrFirst(this::doGetClaimResponse));
        addPopup("GET / PaymentReconciliation & PaymentNotice", () -> runSelectedOrFirst(this::doGetPayment));
        tbData.setComponentPopupMenu(jPopupMenu1);

        Scroll = new widget.ScrollPane();
        Scroll.setOpaque(true);
        Scroll.setViewportView(tbData);

        txtLog = new JTextArea();
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Monospaced", Font.PLAIN, 12));

        tabMain = new JTabbedPane();
        tabMain.addTab("Daftar Kunjungan & Status Resource", Scroll);
        tabMain.addTab("Detail JSON & Log Respons", new JScrollPane(txtLog));
        internalFrame1.add(tabMain, BorderLayout.CENTER);

        // Bottom container: search bar + action buttons
        JPanel bottomPanel = new JPanel(new BorderLayout(1, 1));
        bottomPanel.setOpaque(false);

        panelGlass9 = new widget.panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 42));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        DTPCari1 = new widget.Tanggal(); DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new Dimension(92, 23));
        DTPCari2 = new widget.Tanggal(); DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new Dimension(92, 23));
        CmbFilterPayor = new widget.ComboBox();
        CmbFilterPayor.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"Semua", "BPJS", "Asuransi/Perusahaan", "Umum/OOP"}));
        CmbFilterPayor.setPreferredSize(new Dimension(145, 23));
        TCari = new widget.TextBox(); TCari.setPreferredSize(new Dimension(180, 23));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        BtnCari = makeBtn("/picture/accept.png", "Tampilkan", 95, 23, () -> runBackground(this::tampil));
        BtnAll = makeBtn("/picture/Search-16x16.png", "Semua", 85, 23, () -> { TCari.setText(""); runBackground(this::tampil); });

        panelGlass9.add(makeLbl("Tgl.Reg:", 52));
        panelGlass9.add(DTPCari1);
        panelGlass9.add(makeLbl("s.d.", 24));
        panelGlass9.add(DTPCari2);
        panelGlass9.add(makeLbl("Payor:", 42));
        panelGlass9.add(CmbFilterPayor);
        panelGlass9.add(makeLbl("Cari:", 36));
        panelGlass9.add(TCari);
        panelGlass9.add(BtnCari);
        panelGlass9.add(BtnAll);

        panelGlass8 = new widget.panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 46));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 8));

        LCount = new widget.Label(); LCount.setText("0"); LCount.setPreferredSize(new Dimension(45, 23));
        BtnCoverage = makeBtn("/picture/save-16x16.png", "Coverage", 102, 28, () -> runSelectedOrFirst(this::doCoverageDialog));
        BtnElig = makeBtn("/picture/save-16x16.png", "Eligibilitas", 108, 28, () -> runSelectedOrFirst(this::doEligibilitasDialog));
        BtnChargeResp = makeBtn("/picture/category.png", "ChargeItemResp/BillSts", 160, 28, () -> runSelectedOrFirst(this::doChargeRespDialog));
        BtnClaim = makeBtn("/picture/34.png", "Claim", 90, 28, () -> runSelectedOrFirst(this::doClaimDialog));
        BtnClaimResp = makeBtn("/picture/34.png", "ClaimResp", 105, 28, () -> runSelectedOrFirst(this::doClaimResponseDialog));
        BtnPayment = makeBtn("/picture/34.png", "Payment Rec/Notice", 150, 28, () -> runSelectedOrFirst(this::doPaymentDialog));
        BtnComm = makeBtn("/picture/category.png", "Komunikasi", 108, 28, () -> runSelectedOrFirst(this::doCommunicationDialog));
        BtnKeluar = makeBtn("/picture/exit.png", "Keluar", 82, 28, this::dispose);

        panelGlass8.add(makeLbl("Rec:", 30));
        panelGlass8.add(LCount);
        panelGlass8.add(BtnCoverage);
        panelGlass8.add(BtnElig);
        panelGlass8.add(BtnChargeResp);
        panelGlass8.add(BtnClaim);
        panelGlass8.add(BtnClaimResp);
        panelGlass8.add(BtnPayment);
        panelGlass8.add(BtnComm);
        panelGlass8.add(BtnKeluar);

        bottomPanel.add(panelGlass9, BorderLayout.NORTH);
        bottomPanel.add(panelGlass8, BorderLayout.SOUTH);
        internalFrame1.add(bottomPanel, BorderLayout.PAGE_END);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private widget.Label makeLbl(String text, int w) {
        widget.Label l = new widget.Label();
        l.setText(text);
        l.setPreferredSize(new Dimension(w, 23));
        return l;
    }

    private widget.Button makeBtn(String icon, String text, int w, int h, Runnable action) {
        widget.Button b = new widget.Button();
        b.setIcon(new javax.swing.ImageIcon(getClass().getResource(icon)));
        b.setText(text);
        b.setPreferredSize(new Dimension(w, h));
        b.addActionListener(e -> action.run());
        return b;
    }

    private void addPopup(String text, Runnable action) {
        JMenuItem mi = new JMenuItem(text);
        mi.addActionListener(e -> action.run());
        jPopupMenu1.add(mi);
    }

    private void setAllChecked(boolean checked) {
        for (int i = 0; i < tabMode.getRowCount(); i++) tabMode.setValueAt(checked, i, 0);
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try { task.run(); }
            finally { SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor())); }
        });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String filterPayor = CmbFilterPayor.getSelectedItem() == null ? "Semua" : CmbFilterPayor.getSelectedItem().toString();
        String wherePayor = "";
        if ("BPJS".equals(filterPayor)) {
            wherePayor = " AND (pj.png_jawab LIKE '%BPJS%' OR pj.png_jawab LIKE '%JKN%' OR bs.no_sep IS NOT NULL) ";
        } else if ("Asuransi/Perusahaan".equals(filterPayor)) {
            wherePayor = " AND pj.png_jawab NOT LIKE '%UMUM%' AND pj.png_jawab NOT LIKE '%BPJS%' AND pj.png_jawab NOT LIKE '%JKN%' ";
        } else if ("Umum/OOP".equals(filterPayor)) {
            wherePayor = " AND pj.png_jawab LIKE '%UMUM%' ";
        }

        String kw = nz(TCari.getText());
        String whereKw = kw.isEmpty() ? ""
                : " AND (rp.no_rawat LIKE ? OR rp.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR IFNULL(bs.no_sep,'') LIKE ? OR IFNULL(pj.png_jawab,'') LIKE ?) ";

        String sql = "SELECT rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, "
                + "IFNULL(pj.png_jawab,'') png_jawab, "
                + "IF(IFNULL(bs.no_sep,'')<>'', bs.no_sep, IFNULL(p.no_peserta,'')) no_kartu_sep, "
                + "IFNULL((SELECT SUM(b.totalbiaya) FROM billing b WHERE b.no_rawat=rp.no_rawat),0) total_tagihan, "
                + "IFNULL(sse.id_encounter,'') id_encounter, "
                + "COALESCE(NULLIF(ssa.id_account,''), NULLIF(jkn.id_account,''), '') id_account, "
                + "IFNULL(ssi.id_invoice,'') id_invoice, "
                + "IFNULL((SELECT c.id_coverage FROM satu_sehat_coverage c WHERE c.no_rawat=rp.no_rawat ORDER BY c.tgl_kirim DESC LIMIT 1),'') id_coverage, "
                + "IFNULL((SELECT ce.id_cer_request FROM satu_sehat_coverage_eligibility ce WHERE ce.no_rawat=rp.no_rawat ORDER BY ce.tgl_kirim DESC LIMIT 1),'') id_cer_req, "
                + "IFNULL((SELECT cl.id_claim FROM satu_sehat_claim_fhir cl WHERE cl.no_rawat=rp.no_rawat ORDER BY cl.tgl_kirim DESC LIMIT 1),'') id_claim, "
                + "IFNULL((SELECT cl.id_claim_response FROM satu_sehat_claim_fhir cl WHERE cl.no_rawat=rp.no_rawat ORDER BY cl.tgl_kirim DESC LIMIT 1),'') id_claim_resp, "
                + "IFNULL((SELECT py.id_payment_reconciliation FROM satu_sehat_payment py WHERE py.no_rawat=rp.no_rawat ORDER BY py.tgl_kirim DESC LIMIT 1),'') id_pay_rec, "
                + "IFNULL((SELECT py.id_payment_notice FROM satu_sehat_payment py WHERE py.no_rawat=rp.no_rawat ORDER BY py.tgl_kirim DESC LIMIT 1),'') id_pay_not, "
                + "IFNULL((SELECT cl.id_billing_status FROM satu_sehat_claim_fhir cl WHERE cl.no_rawat=rp.no_rawat ORDER BY cl.tgl_kirim DESC LIMIT 1),'') id_bill_sts "
                + "FROM reg_periksa rp "
                + "INNER JOIN pasien p ON p.no_rkm_medis=rp.no_rkm_medis "
                + "LEFT JOIN penjab pj ON pj.kd_pj=rp.kd_pj "
                + "LEFT JOIN bridging_sep bs ON bs.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_encounter sse ON sse.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_account ssa ON ssa.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_jkn_sep jkn ON jkn.no_rawat=rp.no_rawat "
                + "LEFT JOIN satu_sehat_invoice ssi ON ssi.no_rawat=rp.no_rawat "
                + "WHERE rp.tgl_registrasi BETWEEN ? AND ? " + wherePayor + whereKw
                + "ORDER BY rp.tgl_registrasi DESC, rp.jam_reg DESC LIMIT 300";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            if (!kw.isEmpty()) {
                String p = "%" + kw + "%";
                for (int k = 3; k <= 7; k++) ps.setString(k, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long tagihan = Math.round(rs.getDouble("total_tagihan"));
                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("tgl_registrasi"),
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("png_jawab"),
                        rs.getString("no_kartu_sep"),
                        String.valueOf(tagihan),
                        rs.getString("id_encounter"),
                        rs.getString("id_account"),
                        rs.getString("id_invoice"),
                        rs.getString("id_coverage"),
                        rs.getString("id_cer_req"),
                        rs.getString("id_claim"),
                        rs.getString("id_claim_resp"),
                        rs.getString("id_pay_rec"),
                        rs.getString("id_pay_not"),
                        rs.getString("id_bill_sts")
                    });
                }
            }
        } catch (Exception e) {
            appendLog("Error tampil: " + e);
        }
        SwingUtilities.invokeLater(() -> LCount.setText(String.valueOf(tabMode.getRowCount())));
    }

    private interface RowHandler {
        void handle(String noRawat);
    }

    private void runSelectedOrFirst(RowHandler handler) {
        int row = tbData.getSelectedRow();
        if (row < 0) {
            for (int i = 0; i < tbData.getRowCount(); i++) {
                if (Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) {
                    row = i;
                    break;
                }
            }
        }
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Pilih atau centang minimal satu kunjungan pada tabel terlebih dahulu.");
            return;
        }
        String noRawat = String.valueOf(tbData.getValueAt(row, 2));
        handler.handle(noRawat);
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            txtLog.append(msg + "\n");
            txtLog.setCaretPosition(txtLog.getDocument().getLength());
        });
    }

    private void showResult(String title, FhirResponse res) {
        String pretty = SatuSehatKlaimPembayaranHelper.prettyJson(res.json, res.body);
        appendLog("=== " + title + " [HTTP " + res.statusCode + "] ===\n"
                + (res.ok ? ("ID: " + res.firstResourceId() + "\n") : ("ERROR: " + res.error + "\n"))
                + pretty + "\n");
        SwingUtilities.invokeLater(() -> {
            if (res.ok) {
                JOptionPane.showMessageDialog(this, title + " berhasil.\nID: " + (res.firstResourceId().isEmpty() ? "(lihat tab Detail JSON)" : res.firstResourceId()));
                runBackground(this::tampil);
            } else {
                tabMain.setSelectedIndex(1);
                JOptionPane.showMessageDialog(this, title + " gagal:\n" + res.error, "Gagal", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private VisitContext loadCtxOrWarn(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, true);
        if (ctx.ihsPasien.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                    "IHS Pasien tidak ditemukan untuk " + ctx.nmPasien + " (NIK: " + ctx.nikPasien + ")"));
            return null;
        }
        return ctx;
    }

    // -------------------------------------------------------------------------
    // 1. COVERAGE DIALOG & GET
    // -------------------------------------------------------------------------
    private void doCoverageDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        boolean isBpjs = ctx.pngJawab.toUpperCase().contains("BPJS") || ctx.pngJawab.toUpperCase().contains("JKN") || !ctx.noSep.isEmpty();

        JComboBox<String> cmbJenis = new JComboBox<>(new String[]{"ASURANSI_SWASTA", "BPJS-K", "TPA"});
        cmbJenis.setSelectedItem(isBpjs ? "BPJS-K" : "ASURANSI_SWASTA");
        JTextField txtOrg = new JTextField(isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId());
        JTextField txtNoPeserta = new JTextField(ctx.noPeserta);
        JTextField txtPlanCode = new JTextField(isBpjs ? "ppu-pegawai-swasta" : "COV000004");
        JTextField txtPlanName = new JTextField(isBpjs ? "Peserta JKN" : ctx.pngJawab);
        JTextField txtExistingId = new JTextField(ctx.idCoverage);

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Jenis Payor:")); p.add(cmbJenis);
        p.add(new JLabel("Org ID Asuransi/Payor:")); p.add(txtOrg);
        p.add(new JLabel("No. Kartu / Peserta:")); p.add(txtNoPeserta);
        p.add(new JLabel("Kode Plan/Group:")); p.add(txtPlanCode);
        p.add(new JLabel("Nama Plan/Group:")); p.add(txtPlanName);
        p.add(new JLabel("ID Coverage (isi untuk PUT):")); p.add(txtExistingId);

        Object[] opts = {"POST / PUT Coverage", "GET Coverage", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "Coverage SATUSEHAT - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                FhirResponse res = SatuSehatKlaimPembayaranHelper.kirimCoverage(
                        koneksi, api, full, String.valueOf(cmbJenis.getSelectedItem()),
                        txtOrg.getText(), txtNoPeserta.getText(),
                        txtPlanCode.getText(), txtPlanName.getText(), "1", "Kelas 1", txtExistingId.getText());
                showResult("Coverage", res);
            });
        } else if (pick == 1) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                FhirResponse res = SatuSehatKlaimPembayaranHelper.cariCoverage(api, noRawat, full.ihsPasien, txtOrg.getText(), txtNoPeserta.getText());
                showResult("GET Coverage", res);
            });
        }
    }

    private void doGetCoverage(String noRawat) {
        runBackground(() -> {
            VisitContext full = loadCtxOrWarn(noRawat);
            if (full == null) return;
            boolean isBpjs = full.pngJawab.toUpperCase().contains("BPJS") || !full.noSep.isEmpty();
            String org = isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId();
            showResult("GET Coverage", SatuSehatKlaimPembayaranHelper.cariCoverage(api, noRawat, full.ihsPasien, org, full.noPeserta));
        });
    }

    // -------------------------------------------------------------------------
    // 2. COVERAGE ELIGIBILITY REQUEST DIALOG & GET
    // -------------------------------------------------------------------------
    private void doEligibilitasDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        boolean isBpjs = ctx.pngJawab.toUpperCase().contains("BPJS") || !ctx.noSep.isEmpty();
        JTextField txtOrg = new JTextField(isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId());
        JTextField txtNoElig = new JTextField(!ctx.noSep.isEmpty() ? ctx.noSep : ("ELIG-" + noRawat.replace("/", "")));
        JTextField txtIdCov = new JTextField(ctx.idCoverage);
        JTextField txtIdCer = new JTextField(ctx.idCoverageEligReq);
        JTextField txtInfo = new JTextField("Permintaan eligibilitas peserta " + ctx.nmPoli);

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Org ID Asuransi:")); p.add(txtOrg);
        p.add(new JLabel("No. Eligibilitas / SEP:")); p.add(txtNoElig);
        p.add(new JLabel("ID Coverage:")); p.add(txtIdCov);
        p.add(new JLabel("ID CER Request (untuk $everything):")); p.add(txtIdCer);
        p.add(new JLabel("Catatan:")); p.add(txtInfo);

        Object[] opts = {"POST CER", "GET CER by Identifier", "GET $everything", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "CoverageEligibilityRequest - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("POST CoverageEligibilityRequest",
                        SatuSehatKlaimPembayaranHelper.kirimCoverageEligibilityRequest(
                                koneksi, api, full, txtOrg.getText(), txtNoElig.getText(), txtIdCov.getText(), txtInfo.getText()));
            });
        } else if (pick == 1) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("GET CoverageEligibilityRequest",
                        SatuSehatKlaimPembayaranHelper.cariCoverageEligibilityRequest(
                                api, noRawat, txtOrg.getText(), txtNoElig.getText(), full.ihsPasien));
            });
        } else if (pick == 2) {
            String cerId = nz(txtIdCer.getText());
            if (cerId.isEmpty()) { JOptionPane.showMessageDialog(this, "ID CER Request masih kosong."); return; }
            runBackground(() -> showResult("GET CER $everything",
                    SatuSehatKlaimPembayaranHelper.getCoverageEligibilityEverything(api, noRawat, cerId)));
        }
    }

    private void doGetCerEverything(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        if (ctx.idCoverageEligReq.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Belum ada ID CoverageEligibilityRequest untuk " + noRawat);
            return;
        }
        runBackground(() -> showResult("GET CER $everything",
                SatuSehatKlaimPembayaranHelper.getCoverageEligibilityEverything(api, noRawat, ctx.idCoverageEligReq)));
    }

    // -------------------------------------------------------------------------
    // 3. CHARGE ITEM RESPONSE & BILLING STATUS
    // -------------------------------------------------------------------------
    private void doChargeRespDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        String defaultChargeItem = "";
        try (PreparedStatement ps = koneksi.prepareStatement("SELECT id_chargeitem FROM satu_sehat_chargeitem WHERE no_rawat=? AND IFNULL(id_chargeitem,'')<>'' LIMIT 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) defaultChargeItem = nz(rs.getString(1)); }
        } catch (Exception ignored) {}

        JTextField txtOrg = new JTextField(SatuSehatFhirClient.orgId());
        JTextField txtIdCi = new JTextField(defaultChargeItem);
        JTextField txtIdCov = new JTextField(ctx.idCoverage);
        JComboBox<String> cmbStatus = new JComboBox<>(new String[]{"CIR000001 - Dijamin", "CIR000002 - Tidak Dijamin", "CIR000003 - Dijamin Sebagian"});
        JTextField txtUnitPrice = new JTextField(String.valueOf(ctx.totalBiaya));
        JTextField txtFactor = new JTextField("1.0");
        JTextField txtTotal = new JTextField(String.valueOf(ctx.totalBiaya));
        JTextField txtExcess = new JTextField("0");
        JTextField txtReason = new JTextField("Sesuai manfaat peserta");
        JTextField txtNoBill = new JTextField(!ctx.noSep.isEmpty() ? ctx.noSep : noRawat.replace("/", ""));

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Org ID Asuransi:")); p.add(txtOrg);
        p.add(new JLabel("ID ChargeItem:")); p.add(txtIdCi);
        p.add(new JLabel("ID Coverage:")); p.add(txtIdCov);
        p.add(new JLabel("Status ChargeItemResponse:")); p.add(cmbStatus);
        p.add(new JLabel("Unit Price Override (IDR):")); p.add(txtUnitPrice);
        p.add(new JLabel("Factor Override:")); p.add(txtFactor);
        p.add(new JLabel("Total Dijamin (IDR):")); p.add(txtTotal);
        p.add(new JLabel("Excess / Selisih Pasien (IDR):")); p.add(txtExcess);
        p.add(new JLabel("Alasan Override:")); p.add(txtReason);
        p.add(new JLabel("No. BillingStatus:")); p.add(txtNoBill);

        Object[] opts = {"POST ChargeItemResponse", "POST BillingStatus (final)", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "ChargeItemResponse & BillingStatus - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0) {
            if (nz(txtIdCi.getText()).isEmpty()) {
                JOptionPane.showMessageDialog(this, "ID ChargeItem harus diisi (kirim ChargeItem terlebih dahulu).");
                return;
            }
            String sel = String.valueOf(cmbStatus.getSelectedItem());
            String[] parts = sel.split(" - ", 2);
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("POST ChargeItemResponse",
                        SatuSehatKlaimPembayaranHelper.kirimChargeItemResponse(
                                koneksi, api, full, txtOrg.getText(), txtNoBill.getText(),
                                txtIdCi.getText(), txtIdCov.getText(), parts[0], parts.length > 1 ? parts[1] : parts[0],
                                parseLongSafe(txtUnitPrice.getText()), parseDoubleSafe(txtFactor.getText(), 1.0),
                                parseLongSafe(txtTotal.getText()), parseLongSafe(txtExcess.getText()), txtReason.getText()));
            });
        } else if (pick == 1) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("POST BillingStatus",
                        SatuSehatKlaimPembayaranHelper.kirimBillingStatus(
                                koneksi, api, full, txtOrg.getText(), txtNoBill.getText(), full.idCoverageEligReq));
            });
        }
    }

    // -------------------------------------------------------------------------
    // 4. CLAIM DIALOG & GET
    // -------------------------------------------------------------------------
    private void doClaimDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        boolean isBpjs = ctx.pngJawab.toUpperCase().contains("BPJS") || !ctx.noSep.isEmpty();
        JComboBox<String> cmbJenis = new JComboBox<>(new String[]{"SWASTA", "BPJS-K"});
        cmbJenis.setSelectedItem(isBpjs ? "BPJS-K" : "SWASTA");
        JTextField txtOrg = new JTextField(isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId());
        JTextField txtNoKlaim = new JTextField(!ctx.noSep.isEmpty() ? ctx.noSep : ("CLM-" + noRawat.replace("/", "")));
        JTextField txtBatch = new JTextField("BATCH-" + ctx.tglRegistrasi.replace("-", ""));
        JTextField txtCov = new JTextField(ctx.idCoverage);
        JTextField txtInv = new JTextField(ctx.idInvoice);
        JTextField txtTotal = new JTextField(String.valueOf(ctx.totalBiaya));

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Jenis Klaim:")); p.add(cmbJenis);
        p.add(new JLabel("Org ID Asuransi/BPJS:")); p.add(txtOrg);
        p.add(new JLabel("No. SEP / No. Klaim:")); p.add(txtNoKlaim);
        p.add(new JLabel("No. Batch (BPJS-K):")); p.add(txtBatch);
        p.add(new JLabel("ID Coverage:")); p.add(txtCov);
        p.add(new JLabel("ID Invoice:")); p.add(txtInv);
        p.add(new JLabel("Total Klaim (IDR):")); p.add(txtTotal);

        Object[] opts = {"POST /Claim", "GET /Claim by No", "GET /Claim $everything", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "Claim FHIR SATUSEHAT - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0) {
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("POST Claim",
                        SatuSehatKlaimPembayaranHelper.kirimClaim(
                                koneksi, api, full, String.valueOf(cmbJenis.getSelectedItem()),
                                txtOrg.getText(), txtNoKlaim.getText(), txtBatch.getText(),
                                txtCov.getText(), txtInv.getText(), parseLongSafe(txtTotal.getText())));
            });
        } else if (pick == 1) {
            runBackground(() -> showResult("GET Claim",
                    SatuSehatKlaimPembayaranHelper.cariClaim(api, noRawat, txtOrg.getText(), txtNoKlaim.getText())));
        } else if (pick == 2) {
            if (ctx.idClaim.isEmpty()) { JOptionPane.showMessageDialog(this, "ID Claim belum tersedia."); return; }
            runBackground(() -> showResult("GET Claim $everything",
                    SatuSehatKlaimPembayaranHelper.getClaimEverything(api, noRawat, ctx.idClaim)));
        }
    }

    private void doGetClaimEverything(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        if (ctx.idClaim.isEmpty()) { JOptionPane.showMessageDialog(this, "Belum ada ID Claim untuk " + noRawat); return; }
        runBackground(() -> showResult("GET Claim $everything",
                SatuSehatKlaimPembayaranHelper.getClaimEverything(api, noRawat, ctx.idClaim)));
    }

    // -------------------------------------------------------------------------
    // 5. CLAIM RESPONSE DIALOG & GET
    // -------------------------------------------------------------------------
    private void doClaimResponseDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        boolean isBpjs = ctx.pngJawab.toUpperCase().contains("BPJS") || !ctx.noSep.isEmpty();
        JComboBox<String> cmbMode = new JComboBox<>(new String[]{"SWASTA", "BPJS_PURIFIKASI", "BPJS_VERIFIKASI"});
        cmbMode.setSelectedItem(isBpjs ? "BPJS_VERIFIKASI" : "SWASTA");
        JTextField txtOrg = new JTextField(isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId());
        JTextField txtNoKlaim = new JTextField(!ctx.noSep.isEmpty() ? ctx.noSep : ("CLM-" + noRawat.replace("/", "")));
        JTextField txtBatch = new JTextField("BATCH-" + ctx.tglRegistrasi.replace("-", ""));
        JTextField txtIdClaim = new JTextField(ctx.idClaim);
        JTextField txtSub = new JTextField(String.valueOf(ctx.totalBiaya));
        JTextField txtBen = new JTextField(String.valueOf(ctx.totalBiaya));
        JTextField txtCopay = new JTextField("0");
        JTextField txtCatatan = new JTextField("Pengajuan klaim layak");

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Mode Respon:")); p.add(cmbMode);
        p.add(new JLabel("Org ID Asuransi/BPJS:")); p.add(txtOrg);
        p.add(new JLabel("No. SEP / No. Klaim:")); p.add(txtNoKlaim);
        p.add(new JLabel("No. Batch:")); p.add(txtBatch);
        p.add(new JLabel("ID Claim:")); p.add(txtIdClaim);
        p.add(new JLabel("Submitted Amount (IDR):")); p.add(txtSub);
        p.add(new JLabel("Benefit Amount (IDR):")); p.add(txtBen);
        p.add(new JLabel("CoPay Amount (IDR):")); p.add(txtCopay);
        p.add(new JLabel("Disposition / Catatan:")); p.add(txtCatatan);

        Object[] opts = {"POST /ClaimResponse", "GET by ID Claim", "GET by No Klaim", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "ClaimResponse FHIR - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0) {
            if (nz(txtIdClaim.getText()).isEmpty()) { JOptionPane.showMessageDialog(this, "ID Claim harus diisi."); return; }
            runBackground(() -> {
                VisitContext full = loadCtxOrWarn(noRawat);
                if (full == null) return;
                showResult("POST ClaimResponse",
                        SatuSehatKlaimPembayaranHelper.kirimClaimResponse(
                                koneksi, api, full, String.valueOf(cmbMode.getSelectedItem()),
                                txtOrg.getText(), txtNoKlaim.getText(), txtBatch.getText(),
                                txtIdClaim.getText(), parseLongSafe(txtSub.getText()),
                                parseLongSafe(txtBen.getText()), parseLongSafe(txtCopay.getText()), txtCatatan.getText()));
            });
        } else if (pick == 1) {
            if (nz(txtIdClaim.getText()).isEmpty()) { JOptionPane.showMessageDialog(this, "ID Claim harus diisi."); return; }
            runBackground(() -> showResult("GET ClaimResponse",
                    SatuSehatKlaimPembayaranHelper.cariClaimResponseByRequest(api, noRawat, txtIdClaim.getText())));
        } else if (pick == 2) {
            runBackground(() -> showResult("GET ClaimResponse",
                    SatuSehatKlaimPembayaranHelper.cariClaimResponseByIdentifier(api, noRawat, txtOrg.getText(), txtNoKlaim.getText())));
        }
    }

    private void doGetClaimResponse(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        if (ctx.idClaim.isEmpty()) { JOptionPane.showMessageDialog(this, "Belum ada ID Claim untuk " + noRawat); return; }
        runBackground(() -> showResult("GET ClaimResponse",
                SatuSehatKlaimPembayaranHelper.cariClaimResponseByRequest(api, noRawat, ctx.idClaim)));
    }

    // -------------------------------------------------------------------------
    // 6. PAYMENT RECONCILIATION & PAYMENT NOTICE
    // -------------------------------------------------------------------------
    private void doPaymentDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        boolean isOopDefault = ctx.pngJawab.toUpperCase().contains("UMUM") && ctx.idClaim.isEmpty();
        boolean isBpjs = ctx.pngJawab.toUpperCase().contains("BPJS") || !ctx.noSep.isEmpty();

        JComboBox<String> cmbSkema = new JComboBox<>(new String[]{"ASURANSI (Claim)", "OUT_OF_POCKET (Invoice)"});
        cmbSkema.setSelectedIndex(isOopDefault ? 1 : 0);
        JTextField txtOrg = new JTextField(isBpjs ? SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT : SatuSehatFhirClient.orgId());
        JTextField txtIdClaim = new JTextField(ctx.idClaim);
        JTextField txtIdClaimResp = new JTextField(ctx.idClaimResponse);
        JTextField txtIdInvoice = new JTextField(ctx.idInvoice);
        JTextField txtIdPayRec = new JTextField(ctx.idPaymentReconciliation);
        JTextField txtNominal = new JTextField(String.valueOf(ctx.totalBiaya));
        JTextField txtTgl = new JTextField(SatuSehatFhirClient.todayDate());
        JTextField txtCatatan = new JTextField("Pembayaran telah berhasil diproses");

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        p.add(new JLabel("Skema Pembayaran:")); p.add(cmbSkema);
        p.add(new JLabel("Org ID Asuransi:")); p.add(txtOrg);
        p.add(new JLabel("ID Claim (Asuransi):")); p.add(txtIdClaim);
        p.add(new JLabel("ID ClaimResponse (Asuransi):")); p.add(txtIdClaimResp);
        p.add(new JLabel("ID Invoice (OOP):")); p.add(txtIdInvoice);
        p.add(new JLabel("ID PaymentReconciliation:")); p.add(txtIdPayRec);
        p.add(new JLabel("Nominal Pembayaran (IDR):")); p.add(txtNominal);
        p.add(new JLabel("Tgl Pembayaran (yyyy-MM-dd):")); p.add(txtTgl);
        p.add(new JLabel("Catatan:")); p.add(txtCatatan);

        Object[] opts = {"POST Reconciliation + Notice", "POST Reconciliation", "POST Notice", "GET Both", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, p, "PaymentReconciliation & PaymentNotice - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 4 || pick == JOptionPane.CLOSED_OPTION) return;

        boolean isOop = cmbSkema.getSelectedIndex() == 1;
        long nominal = parseLongSafe(txtNominal.getText());
        if (pick == 3) {
            doGetPayment(noRawat);
            return;
        }
        if (isOop && nz(txtIdInvoice.getText()).isEmpty()) {
            JOptionPane.showMessageDialog(this, "Skema Out-of-Pocket membutuhkan ID Invoice (kirim Invoice dahulu).");
            return;
        }
        if (!isOop && nz(txtIdClaim.getText()).isEmpty()) {
            JOptionPane.showMessageDialog(this, "Skema Asuransi membutuhkan ID Claim.");
            return;
        }

        runBackground(() -> {
            VisitContext full = loadCtxOrWarn(noRawat);
            if (full == null) return;
            String payRecId = nz(txtIdPayRec.getText());
            if (pick == 0 || pick == 1) {
                FhirResponse r1 = SatuSehatKlaimPembayaranHelper.kirimPaymentReconciliation(
                        koneksi, api, full, isOop, txtOrg.getText(),
                        txtIdClaim.getText(), txtIdClaimResp.getText(), txtIdInvoice.getText(),
                        nominal, txtTgl.getText(), txtCatatan.getText());
                if (r1.ok && !r1.id.isEmpty()) payRecId = r1.id;
                if (pick == 1 || !r1.ok) {
                    showResult("POST PaymentReconciliation", r1);
                    return;
                }
            }
            if (payRecId.isEmpty()) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "ID PaymentReconciliation belum tersedia."));
                return;
            }
            FhirResponse r2 = SatuSehatKlaimPembayaranHelper.kirimPaymentNotice(
                    koneksi, api, full, isOop,
                    txtIdClaim.getText(), txtIdClaimResp.getText(), txtIdInvoice.getText(),
                    payRecId, nominal, txtTgl.getText());
            showResult("POST PaymentNotice", r2);
        });
    }

    private void doGetPayment(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        if (ctx.idClaim.isEmpty()) {
            JOptionPane.showMessageDialog(this, "GET PaymentReconciliation/PaymentNotice membutuhkan ID Claim.");
            return;
        }
        runBackground(() -> {
            FhirResponse r1 = SatuSehatKlaimPembayaranHelper.cariPaymentReconciliation(api, noRawat, ctx.idClaim);
            FhirResponse r2 = SatuSehatKlaimPembayaranHelper.cariPaymentNotice(api, noRawat, ctx.idClaim);
            appendLog("=== GET PaymentReconciliation ===\n" + SatuSehatKlaimPembayaranHelper.prettyJson(r1.json, r1.body));
            showResult("GET PaymentNotice", r2);
        });
    }

    // -------------------------------------------------------------------------
    // 7. COMMUNICATION REQUEST & COMMUNICATION
    // -------------------------------------------------------------------------
    private void doCommunicationDialog(String noRawat) {
        VisitContext ctx = SatuSehatKlaimPembayaranHelper.loadContext(koneksi, cekViaSatuSehat, noRawat, false);
        StringBuilder hist = new StringBuilder();
        String lastCommReq = "";
        String lastCommId = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT arah, IFNULL(id_comm_request,''), IFNULL(id_communication,''), pesan, tgl_kirim "
                + "FROM satu_sehat_claim_communication WHERE no_rawat=? ORDER BY id DESC LIMIT 10")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (lastCommReq.isEmpty()) lastCommReq = nz(rs.getString(2));
                    if (lastCommId.isEmpty()) lastCommId = nz(rs.getString(3));
                    hist.append("[").append(rs.getString(5)).append("] ").append(rs.getString(1))
                        .append(" | Req=").append(rs.getString(2)).append(" | Comm=").append(rs.getString(3))
                        .append(" : ").append(rs.getString(4)).append("\n");
                }
            }
        } catch (Exception ignored) {}

        JTextField txtClaim = new JTextField(ctx.idClaim);
        JTextField txtReqId = new JTextField(lastCommReq);
        JTextField txtReplyTo = new JTextField(lastCommId);
        JTextField txtSender = new JTextField(SatuSehatFhirClient.orgId());
        JTextField txtRecip = new JTextField(SatuSehatKlaimPembayaranHelper.ORG_BPJS_DEFAULT);
        JTextField txtPesan = new JTextField("Diagnosa telah diverifikasi ulang oleh DPJP.");

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 4));
        form.add(new JLabel("ID Claim:")); form.add(txtClaim);
        form.add(new JLabel("ID CommunicationRequest:")); form.add(txtReqId);
        form.add(new JLabel("InResponseTo ID Comm:")); form.add(txtReplyTo);
        form.add(new JLabel("Sender Org ID:")); form.add(txtSender);
        form.add(new JLabel("Recipient Org ID:")); form.add(txtRecip);
        form.add(new JLabel("Pesan:")); form.add(txtPesan);

        JPanel wrap = new JPanel(new BorderLayout(6, 6));
        wrap.add(form, BorderLayout.NORTH);
        JTextArea areaHist = new JTextArea(hist.length() == 0 ? "(Belum ada riwayat komunikasi)" : hist.toString(), 6, 48);
        areaHist.setEditable(false);
        wrap.add(new JScrollPane(areaHist), BorderLayout.CENTER);

        Object[] opts = {"POST Communication", "POST CommunicationRequest", "Batal"};
        int pick = JOptionPane.showOptionDialog(this, wrap, "Komunikasi Klaim SATUSEHAT - " + noRawat,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (pick == 0 || pick == 1) {
            if (nz(txtClaim.getText()).isEmpty()) { JOptionPane.showMessageDialog(this, "ID Claim harus diisi."); return; }
            runBackground(() -> {
                FhirResponse res = (pick == 1)
                        ? SatuSehatKlaimPembayaranHelper.kirimCommunicationRequest(
                                koneksi, api, noRawat, txtClaim.getText(), txtSender.getText(), txtRecip.getText(), txtPesan.getText())
                        : SatuSehatKlaimPembayaranHelper.kirimCommunication(
                                koneksi, api, noRawat, txtClaim.getText(), txtReqId.getText(), txtReplyTo.getText(),
                                txtSender.getText(), txtRecip.getText(), txtPesan.getText());
                showResult(pick == 1 ? "POST CommunicationRequest" : "POST Communication", res);
            });
        }
    }

    private static long parseLongSafe(String s) {
        try { return Math.round(Double.parseDouble(nz(s).replace(",", ""))); }
        catch (Exception e) { return 0L; }
    }

    private static double parseDoubleSafe(String s, double defVal) {
        try { return Double.parseDouble(nz(s).replace(",", "")); }
        catch (Exception e) { return defVal; }
    }
}
