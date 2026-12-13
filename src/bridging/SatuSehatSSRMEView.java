package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.image.BufferedImage;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import satusehattte.QrRendererZxing;
import simrskhanza.DlgCariReg;

/**
 * Antarmuka GUI Bridging SATUSEHAT Rekam Medis Elektronik (SSRME) Versi 2.0
 * Kepatuhan Juknis Kemenkes RI Versi 2.0 & 21 Adendum Revisi Audit Forensik
 * 
 * @author RSIA ESTO EBHU SUMENEP
 */
public final class SatuSehatSSRMEView extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final validasi Valid = new validasi();
    private final sekuel Sequel = new sekuel();
    private final SatuSehatSSRME ssrmeService = new SatuSehatSSRME();
    private final SatuSehatCekNIK cekNikService = new SatuSehatCekNIK();
    private final DlgCariReg dlgReg = new DlgCariReg(null, false);

    // State verifikasi Adendum 11 & Adendum 18
    private String loadedNoRw = "";
    private String currentShlinkId = "";
    private String currentVerificationUrl = "";
    private String currentExpiredAt = "";

    // Komponen GUI Khas Khanza
    private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel PanelInput;
    private widget.CekBox ChkInput;
    private widget.PanelBiasa FormInput;
    private widget.ScrollPane scrollPaneTable;
    private widget.Table tbLog;
    private javax.swing.JPanel jPanel3;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;

    // Field Form Pasien & Dokter
    private widget.TextBox TNoRw;
    private widget.TextBox TNoRM;
    private widget.TextBox TPasien;
    private widget.TextBox TNoKTPPasien;
    private widget.TextBox TIHSPasien;

    private widget.TextBox TKdDokter;
    private widget.TextBox TNmDokter;
    private widget.TextBox TNoKTPDokter;
    private widget.TextBox TIHSDokter;

    private widget.TextBox TIdOrganisasi;
    private widget.TextBox TNmOrganisasi;

    // Field Akses Kontrol & Emergency
    private widget.ComboBox CmbTipeAkses;
    private widget.TextBox TAlasanEmergency;
    private widget.TextBox TNamaPengantar;
    private widget.TextBox TKontakPengantar;

    // Tombol Aksi Utama
    private widget.Button BtnCariNoRw;
    private widget.Button BtnCHLink;
    private widget.Button BtnSHLink;
    private widget.Button BtnLihatQR;
    private widget.Button BtnKYC;
    private widget.Button BtnBatal;

    // Filter Bawah & Cetak
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.TextBox TCari;
    private widget.Button BtnCari;
    private widget.Button BtnAll;
    private widget.Button BtnHapus;
    private widget.Button BtnPrint;
    private widget.Button BtnKeluar;
    private widget.Label LCount;

    // Context Menu Klik Kanan Tabel
    private JPopupMenu jPopupMenuLog;
    private JMenuItem mnBukaSSRME;
    private JMenuItem mnSalinSSRME;
    private JMenuItem mnSalinCHL;
    private JMenuItem mnTampilQR;

    public SatuSehatSSRMEView(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        setSize(1080, 680);

        // Model Tabel Audit Log (17 Kolom)
        tabMode = new DefaultTableModel(null, new Object[]{
            "ID Akses", "Waktu Akses", "No. Rawat", "No. RM", "Nama Pasien", "NIK Pasien",
            "Dokter", "NIK Dokter", "Tipe Akses", "Status Akses", "SHLink ID", "Expired At",
            "Request ID", "Petugas", "Alasan / Keterangan", "Verification URL", "SHLink URL"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };

        tbLog.setModel(tabMode);
        tbLog.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbLog.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbLog.setDefaultRenderer(Object.class, new WarnaTable());

        // Lebar kolom
        int[] columnWidths = {
            70, 130, 110, 75, 160, 120,
            160, 120, 85, 115, 130, 130,
            130, 85, 230, 0, 0
        };
        for (int i = 0; i < columnWidths.length; i++) {
            TableColumn col = tbLog.getColumnModel().getColumn(i);
            col.setPreferredWidth(columnWidths[i]);
            if (columnWidths[i] == 0) {
                col.setMinWidth(0);
                col.setMaxWidth(0);
                col.setWidth(0);
            }
        }

        // Batasi panjang input (Adendum 13)
        TAlasanEmergency.setDocument(new batasInput(255).getKata(TAlasanEmergency));
        TNamaPengantar.setDocument(new batasInput(100).getKata(TNamaPengantar));
        TKontakPengantar.setDocument(new batasInput(50).getKata(TKontakPengantar));

        ChkInput.setSelected(true);
        isForm();

        // Listener dialog pencarian registrasi pasien (DlgCariReg)
        dlgReg.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1) {
                    if (e.getClickCount() == 2) {
                        dlgReg.dispose();
                    }
                }
            }
        });

        dlgReg.getTable().addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    dlgReg.dispose();
                }
            }
        });

        dlgReg.addWindowListener(new WindowListener() {
            @Override public void windowOpened(WindowEvent e) {}
            @Override public void windowClosing(WindowEvent e) {}
            @Override public void windowClosed(WindowEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1) {
                    String noRawat = dlgReg.getTable().getValueAt(dlgReg.getTable().getSelectedRow(), 1).toString();
                    isCek(noRawat);
                }
                TNoRw.requestFocus();
            }
            @Override public void windowIconified(WindowEvent e) {}
            @Override public void windowDeiconified(WindowEvent e) {}
            @Override public void windowActivated(WindowEvent e) {}
            @Override public void windowDeactivated(WindowEvent e) {}
        });

        // Buat tabel di DB jika belum ada (Adendum 21)
        SatuSehatSSRME.checkOrCreateTable();
    }

    private void isForm() {
        if (ChkInput.isSelected()) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1005, 122));
            FormInput.setVisible(true);
            ChkInput.setVisible(true);
        } else {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1005, 20));
            FormInput.setVisible(false);
            ChkInput.setVisible(true);
        }
    }

    private widget.Label createLabel(String text) {
        widget.Label lbl = new widget.Label();
        lbl.setText(text);
        lbl.setHorizontalAlignment(SwingConstants.RIGHT);
        return lbl;
    }

    private ImageIcon getIcon(String path) {
        try {
            java.net.URL url = getClass().getResource(path);
            if (url != null) {
                return new ImageIcon(url);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void initComponents() {
        internalFrame1 = new widget.InternalFrame();
        PanelInput = new javax.swing.JPanel();
        ChkInput = new widget.CekBox();
        FormInput = new widget.PanelBiasa();
        scrollPaneTable = new widget.ScrollPane();
        tbLog = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass9 = new widget.panelisi();
        panelGlass8 = new widget.panelisi();

        // Field inisialisasi
        TNoRw = new widget.TextBox();
        BtnCariNoRw = new widget.Button();
        TNoRM = new widget.TextBox();
        TPasien = new widget.TextBox();
        TNoKTPPasien = new widget.TextBox();
        TIHSPasien = new widget.TextBox();

        TKdDokter = new widget.TextBox();
        TNmDokter = new widget.TextBox();
        TNoKTPDokter = new widget.TextBox();
        TIHSDokter = new widget.TextBox();

        TIdOrganisasi = new widget.TextBox();
        TNmOrganisasi = new widget.TextBox();

        CmbTipeAkses = new widget.ComboBox();
        TAlasanEmergency = new widget.TextBox();
        TNamaPengantar = new widget.TextBox();
        TKontakPengantar = new widget.TextBox();

        BtnCHLink = new widget.Button();
        BtnSHLink = new widget.Button();
        BtnLihatQR = new widget.Button();
        BtnKYC = new widget.Button();
        BtnBatal = new widget.Button();

        // Filter Bawah & Cetak
        DTPCari1 = new widget.Tanggal();
        DTPCari2 = new widget.Tanggal();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        BtnAll = new widget.Button();
        BtnHapus = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        LCount = new widget.Label();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setIconImage(null);
        setIconImages(null);
        setUndecorated(true);
        setResizable(false);

        // Frame Border Khas Khanza
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Bridging SATUSEHAT Rekam Medis Elektronik (SSRME) Versi 2.0 ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // Properti Field Read-Only (Adendum 12)
        TNoRM.setEditable(false);
        TPasien.setEditable(false);
        TNoKTPPasien.setEditable(false);
        TIHSPasien.setEditable(false);
        TKdDokter.setEditable(false);
        TNmDokter.setEditable(false);
        TNoKTPDokter.setEditable(false);
        TIHSDokter.setEditable(false);
        TIdOrganisasi.setEditable(false);
        TNmOrganisasi.setEditable(false);

        TIHSPasien.setBackground(new java.awt.Color(245, 245, 245));
        TIHSDokter.setBackground(new java.awt.Color(245, 245, 245));
        TIdOrganisasi.setBackground(new java.awt.Color(245, 245, 245));
        TNmOrganisasi.setBackground(new java.awt.Color(245, 245, 245));

        // Format Tipe Akses ComboBox
        CmbTipeAkses.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{
            "NORMAL (Consent Pasien)", "EMERGENCY (Bypass Gawat Darurat)"
        }));
        CmbTipeAkses.addActionListener(e -> updateStatusEmergencyFields());

        // Awalnya field emergency nonaktif
        TAlasanEmergency.setEnabled(false);
        TNamaPengantar.setEnabled(false);
        TKontakPengantar.setEnabled(false);

        // Tombol Cari Pasien (Icon 190.png khas Khanza)
        BtnCariNoRw.setIcon(getIcon("/picture/190.png"));
        BtnCariNoRw.setMnemonic('1');
        BtnCariNoRw.setToolTipText("Cari No. Rawat / Pasien (Alt+1)");
        BtnCariNoRw.setPreferredSize(new Dimension(28, 23));
        BtnCariNoRw.addActionListener(e -> {
            dlgReg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            dlgReg.setLocationRelativeTo(internalFrame1);
            dlgReg.setVisible(true);
        });
        BtnCariNoRw.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    BtnCariNoRw.doClick();
                }
            }
        });

        TNoRw.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    if (!TNoRw.getText().trim().isEmpty()) {
                        isCek(TNoRw.getText().trim());
                    } else {
                        dlgReg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
                        dlgReg.setLocationRelativeTo(internalFrame1);
                        dlgReg.setVisible(true);
                    }
                } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
                    BtnCariNoRw.requestFocus();
                }
            }
        });

        TNoRw.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    dlgReg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
                    dlgReg.setLocationRelativeTo(internalFrame1);
                    dlgReg.setVisible(true);
                }
            }
        });

        // Susun PanelInput & FormInput (Collapsible)
        PanelInput.setName("PanelInput");
        PanelInput.setOpaque(false);
        PanelInput.setPreferredSize(new Dimension(1005, 122));
        PanelInput.setLayout(new BorderLayout(1, 1));

        ChkInput.setIcon(getIcon("/picture/143.png"));
        ChkInput.setMnemonic('I');
        ChkInput.setText(".: Parameter Akses SatuSehat Rekam Medis Elektronik (SSRME)");
        ChkInput.setBorderPainted(true);
        ChkInput.setBorderPaintedFlat(true);
        ChkInput.setFocusable(false);
        ChkInput.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ChkInput.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ChkInput.setName("ChkInput");
        ChkInput.setPreferredSize(new Dimension(192, 20));
        ChkInput.setRolloverIcon(getIcon("/picture/143.png"));
        ChkInput.setRolloverSelectedIcon(getIcon("/picture/145.png"));
        ChkInput.setSelectedIcon(getIcon("/picture/145.png"));
        ChkInput.setSelected(true);
        ChkInput.addActionListener(e -> isForm());
        PanelInput.add(ChkInput, BorderLayout.PAGE_END);

        FormInput.setName("FormInput");
        FormInput.setPreferredSize(new Dimension(1005, 100));
        FormInput.setLayout(null);

        // Row 1 (y = 10)
        widget.Label lblNoRw = createLabel("No. Rawat :");
        FormInput.add(lblNoRw);
        lblNoRw.setBounds(0, 10, 75, 23);

        FormInput.add(TNoRw);
        TNoRw.setBounds(79, 10, 130, 23);

        FormInput.add(BtnCariNoRw);
        BtnCariNoRw.setBounds(212, 10, 28, 23);

        widget.Label lblPasien = createLabel("Pasien :");
        FormInput.add(lblPasien);
        lblPasien.setBounds(244, 10, 55, 23);

        FormInput.add(TNoRM);
        TNoRM.setBounds(303, 10, 65, 23);

        FormInput.add(TPasien);
        TPasien.setBounds(371, 10, 200, 23);

        widget.Label lblNikP = createLabel("NIK Pasien :");
        FormInput.add(lblNikP);
        lblNikP.setBounds(575, 10, 75, 23);

        FormInput.add(TNoKTPPasien);
        TNoKTPPasien.setBounds(654, 10, 125, 23);

        widget.Label lblIhsP = createLabel("IHS Pasien :");
        FormInput.add(lblIhsP);
        lblIhsP.setBounds(783, 10, 75, 23);

        FormInput.add(TIHSPasien);
        TIHSPasien.setBounds(862, 10, 150, 23);

        // Row 2 (y = 38)
        widget.Label lblDokter = createLabel("Dokter :");
        FormInput.add(lblDokter);
        lblDokter.setBounds(0, 38, 75, 23);

        FormInput.add(TKdDokter);
        TKdDokter.setBounds(79, 38, 60, 23);

        FormInput.add(TNmDokter);
        TNmDokter.setBounds(142, 38, 160, 23);

        widget.Label lblNikD = createLabel("NIK Dokter :");
        FormInput.add(lblNikD);
        lblNikD.setBounds(305, 38, 75, 23);

        FormInput.add(TNoKTPDokter);
        TNoKTPDokter.setBounds(384, 38, 125, 23);

        widget.Label lblIhsD = createLabel("IHS Dokter :");
        FormInput.add(lblIhsD);
        lblIhsD.setBounds(512, 38, 75, 23);

        FormInput.add(TIHSDokter);
        TIHSDokter.setBounds(591, 38, 135, 23);

        widget.Label lblFaskes = createLabel("Faskes ID :");
        FormInput.add(lblFaskes);
        lblFaskes.setBounds(730, 38, 65, 23);

        FormInput.add(TIdOrganisasi);
        TIdOrganisasi.setBounds(799, 38, 90, 23);

        FormInput.add(TNmOrganisasi);
        TNmOrganisasi.setBounds(892, 38, 120, 23);

        // Row 3 (y = 66)
        widget.Label lblTipe = createLabel("Tipe Akses :");
        FormInput.add(lblTipe);
        lblTipe.setBounds(0, 66, 75, 23);

        FormInput.add(CmbTipeAkses);
        CmbTipeAkses.setBounds(79, 66, 185, 23);

        widget.Label lblAlasan = createLabel("Alasan Darurat :");
        FormInput.add(lblAlasan);
        lblAlasan.setBounds(268, 66, 95, 23);

        FormInput.add(TAlasanEmergency);
        TAlasanEmergency.setBounds(367, 66, 240, 23);

        widget.Label lblWali = createLabel("Wali / Kontak :");
        FormInput.add(lblWali);
        lblWali.setBounds(612, 66, 80, 23);

        FormInput.add(TNamaPengantar);
        TNamaPengantar.setBounds(696, 66, 150, 23);

        FormInput.add(TKontakPengantar);
        TKontakPengantar.setBounds(850, 66, 162, 23);

        PanelInput.add(FormInput, BorderLayout.CENTER);

        // Tabel Log Center
        scrollPaneTable.setName("Scroll");
        scrollPaneTable.setOpaque(true);
        scrollPaneTable.setViewportView(tbLog);

        tbLog.setName("tbLog");
        tbLog.setToolTipText("Silahkan klik baris log audit untuk melihat detail / klik kanan untuk menu");
        tbLog.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 1) {
                    pilihTable();
                }
            }
        });
        tbLog.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE || evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    pilihTable();
                }
            }
            @Override
            public void keyReleased(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_UP || evt.getKeyCode() == KeyEvent.VK_DOWN) {
                    pilihTable();
                }
            }
        });

        // Panel Bawah (jPanel3)
        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new Dimension(44, 95));
        jPanel3.setLayout(new BorderLayout(1, 1));

        // Row 1 Filter (panelGlass9)
        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        widget.Label lblPeriode = createLabel("Periode :");
        lblPeriode.setPreferredSize(new Dimension(55, 23));
        panelGlass9.add(lblPeriode);

        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        widget.Label lblSd = createLabel("s.d.");
        lblSd.setHorizontalAlignment(SwingConstants.CENTER);
        lblSd.setPreferredSize(new Dimension(25, 23));
        panelGlass9.add(lblSd);

        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        widget.Label lblKey = createLabel("Key Word :");
        lblKey.setPreferredSize(new Dimension(70, 23));
        panelGlass9.add(lblKey);

        TCari.setPreferredSize(new Dimension(240, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    tampil();
                } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
                    BtnCari.requestFocus();
                } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_UP) {
                    BtnKeluar.requestFocus();
                }
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(getIcon("/picture/accept.png"));
        BtnCari.setMnemonic('2');
        BtnCari.setToolTipText("Alt+2");
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(e -> tampil());
        BtnCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    tampil();
                } else {
                    Valid.pindah(evt, TCari, BtnAll);
                }
            }
        });
        panelGlass9.add(BtnCari);

        widget.Label lblRec = createLabel("Record :");
        lblRec.setPreferredSize(new Dimension(55, 23));
        panelGlass9.add(lblRec);

        LCount.setText("0");
        LCount.setHorizontalAlignment(SwingConstants.LEFT);
        LCount.setPreferredSize(new Dimension(70, 23));
        panelGlass9.add(LCount);

        jPanel3.add(panelGlass9, BorderLayout.PAGE_START);

        // Row 2 Buttons (panelGlass8)
        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new Dimension(44, 44));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        BtnCHLink.setIcon(getIcon("/picture/34.png"));
        BtnCHLink.setMnemonic('C');
        BtnCHLink.setText("Request Consent");
        BtnCHLink.setToolTipText("Alt+C");
        BtnCHLink.setPreferredSize(new Dimension(145, 30));
        BtnCHLink.addActionListener(this::btnCHLinkActionPerformed);
        BtnCHLink.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    btnCHLinkActionPerformed(null);
                } else {
                    Valid.pindah(evt, TCari, BtnSHLink);
                }
            }
        });
        panelGlass8.add(BtnCHLink);

        BtnSHLink.setIcon(getIcon("/picture/category.png"));
        BtnSHLink.setMnemonic('S');
        BtnSHLink.setText("Buka SSRME");
        BtnSHLink.setToolTipText("Alt+S");
        BtnSHLink.setPreferredSize(new Dimension(125, 30));
        BtnSHLink.addActionListener(this::btnSHLinkActionPerformed);
        BtnSHLink.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    btnSHLinkActionPerformed(null);
                } else {
                    Valid.pindah(evt, BtnCHLink, BtnLihatQR);
                }
            }
        });
        panelGlass8.add(BtnSHLink);

        BtnLihatQR.setIcon(getIcon("/picture/011.png"));
        BtnLihatQR.setMnemonic('Q');
        BtnLihatQR.setText("QR Consent");
        BtnLihatQR.setToolTipText("Alt+Q");
        BtnLihatQR.setPreferredSize(new Dimension(115, 30));
        BtnLihatQR.setEnabled(false);
        BtnLihatQR.addActionListener(e -> tampilkanQRDialog());
        BtnLihatQR.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    tampilkanQRDialog();
                } else {
                    Valid.pindah(evt, BtnSHLink, BtnBatal);
                }
            }
        });
        panelGlass8.add(BtnLihatQR);

        BtnKYC.setIcon(getIcon("/picture/accept.png"));
        BtnKYC.setMnemonic('K');
        BtnKYC.setText("KYC Pasien");
        BtnKYC.setToolTipText("Alt+K: Buka Modul Verifikasi Profil Pasien (KYC) SATUSEHAT");
        BtnKYC.setPreferredSize(new Dimension(115, 30));
        BtnKYC.addActionListener(e -> bukaFormKYC());
        panelGlass8.add(BtnKYC);

        BtnBatal.setIcon(getIcon("/picture/Cancel-2-16x16.png"));
        BtnBatal.setMnemonic('B');
        BtnBatal.setText("Baru");
        BtnBatal.setToolTipText("Alt+B");
        BtnBatal.setPreferredSize(new Dimension(85, 30));
        BtnBatal.addActionListener(e -> emptTeks());
        BtnBatal.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    emptTeks();
                } else {
                    Valid.pindah(evt, BtnLihatQR, BtnHapus);
                }
            }
        });
        panelGlass8.add(BtnBatal);

        BtnHapus.setIcon(getIcon("/picture/stop_f2.png"));
        BtnHapus.setMnemonic('H');
        BtnHapus.setText("Hapus");
        BtnHapus.setToolTipText("Alt+H");
        BtnHapus.setPreferredSize(new Dimension(85, 30));
        BtnHapus.addActionListener(this::btnHapusActionPerformed);
        BtnHapus.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    btnHapusActionPerformed(null);
                } else {
                    Valid.pindah(evt, BtnBatal, BtnPrint);
                }
            }
        });
        panelGlass8.add(BtnHapus);

        BtnPrint.setIcon(getIcon("/picture/b_print.png"));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setPreferredSize(new Dimension(85, 30));
        BtnPrint.addActionListener(this::btnPrintActionPerformed);
        BtnPrint.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    btnPrintActionPerformed(null);
                } else {
                    Valid.pindah(evt, BtnHapus, BtnAll);
                }
            }
        });
        panelGlass8.add(BtnPrint);

        BtnAll.setIcon(getIcon("/picture/Search-16x16.png"));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setPreferredSize(new Dimension(85, 30));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            tampil();
        });
        BtnAll.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    TCari.setText("");
                    tampil();
                } else {
                    Valid.pindah(evt, BtnPrint, BtnKeluar);
                }
            }
        });
        panelGlass8.add(BtnAll);

        BtnKeluar.setIcon(getIcon("/picture/exit.png"));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setPreferredSize(new Dimension(85, 30));
        BtnKeluar.addActionListener(e -> dispose());
        BtnKeluar.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
                    dispose();
                } else {
                    Valid.pindah(evt, BtnAll, TCari);
                }
            }
        });
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, BorderLayout.CENTER);

        // Context Menu Klik Kanan Tabel (Adendum 16)
        jPopupMenuLog = new JPopupMenu();
        mnBukaSSRME = new JMenuItem("Buka Tautan SSRME (SHLink)");
        mnBukaSSRME.setFont(new Font("Tahoma", Font.PLAIN, 11));
        mnBukaSSRME.setIcon(getIcon("/picture/category.png"));
        mnBukaSSRME.addActionListener(e -> bukaTautanDariTabel());

        mnSalinSSRME = new JMenuItem("Salin Tautan SSRME (SHLink)");
        mnSalinSSRME.setFont(new Font("Tahoma", Font.PLAIN, 11));
        mnSalinSSRME.setIcon(getIcon("/picture/file-manager.png"));
        mnSalinSSRME.addActionListener(e -> salinTautanSSRME());

        mnSalinCHL = new JMenuItem("Salin Tautan Consent (Verification URL)");
        mnSalinCHL.setFont(new Font("Tahoma", Font.PLAIN, 11));
        mnSalinCHL.setIcon(getIcon("/picture/editcopy.png"));
        mnSalinCHL.addActionListener(e -> salinTautanConsent());

        mnTampilQR = new JMenuItem("Tampilkan QR Code Consent");
        mnTampilQR.setFont(new Font("Tahoma", Font.PLAIN, 11));
        mnTampilQR.setIcon(getIcon("/picture/011.png"));
        mnTampilQR.addActionListener(e -> tampilkanQRDariTabel());

        jPopupMenuLog.add(mnBukaSSRME);
        jPopupMenuLog.add(mnSalinSSRME);
        jPopupMenuLog.add(mnSalinCHL);
        jPopupMenuLog.add(mnTampilQR);

        tbLog.setComponentPopupMenu(jPopupMenuLog);

        // Susun Root Frame
        internalFrame1.add(PanelInput, BorderLayout.PAGE_START);
        internalFrame1.add(scrollPaneTable, BorderLayout.CENTER);
        internalFrame1.add(jPanel3, BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    /**
     * Memperbarui status komponen field alasan emergency & wali saat tipe akses diubah.
     * Sesuai Adendum 19: Kosongkan field emergency jika tipe NORMAL.
     */
    private void updateStatusEmergencyFields() {
        boolean isEmergency = CmbTipeAkses.getSelectedIndex() == 1;
        TAlasanEmergency.setEnabled(isEmergency);
        TNamaPengantar.setEnabled(isEmergency);
        TKontakPengantar.setEnabled(isEmergency);

        if (!isEmergency) {
            TAlasanEmergency.setText("");
            TNamaPengantar.setText("");
            TKontakPengantar.setText("");
        } else {
            TAlasanEmergency.requestFocus();
        }
    }

    /**
     * Mengosongkan form input.
     * Sesuai Adendum 1: Data/link/QR pasien sebelumnya tidak terbawa.
     */
    public void emptTeks() {
        loadedNoRw = "";
        currentShlinkId = "";
        currentVerificationUrl = "";
        currentExpiredAt = "";

        TNoRw.setText("");
        TNoRM.setText("");
        TPasien.setText("");
        TNoKTPPasien.setText("");
        TIHSPasien.setText("");

        TKdDokter.setText("");
        TNmDokter.setText("");
        TNoKTPDokter.setText("");
        TIHSDokter.setText("");

        TIdOrganisasi.setText("");
        TNmOrganisasi.setText("");

        CmbTipeAkses.setSelectedIndex(0);
        TAlasanEmergency.setText("");
        TNamaPengantar.setText("");
        TKontakPengantar.setText("");
        updateStatusEmergencyFields();

        BtnLihatQR.setEnabled(false);
        TNoRw.requestFocus();
    }

    /**
     * Memilih No. Rawat dari luar atau form pemanggil.
     */
    public void setNoRw(String noRawat) {
        TNoRw.setText(noRawat);
        isCek(noRawat);
    }

    /**
     * Memuat data pasien dan dokter berdasarkan no_rawat.
     * Mengimplementasikan Adendum 1, 10, 11, 12, 18.
     */
    public void isCek(String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty()) {
            return;
        }

        // Adendum 1: Kosongkan form dulu
        emptTeks();

        TNoRw.setText(noRawat.trim());
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = koneksiDB.condb();
            ps = conn.prepareStatement(
                "SELECT reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, " +
                "       IFNULL(pasien.no_ktp,'') as no_ktp_pasien, reg_periksa.kd_dokter, " +
                "       IFNULL(dokter.nm_dokter, pegawai.nama) as nm_dokter, " +
                "       IFNULL(pegawai.no_ktp,'') as no_ktp_dokter " +
                "FROM reg_periksa " +
                "INNER JOIN pasien ON reg_periksa.no_rkm_medis = pasien.no_rkm_medis " +
                "LEFT JOIN dokter ON reg_periksa.kd_dokter = dokter.kd_dokter " +
                "LEFT JOIN pegawai ON (reg_periksa.kd_dokter = pegawai.nik OR dokter.kd_dokter = pegawai.nik) " +
                "WHERE reg_periksa.no_rawat = ?"
            );
            ps.setString(1, noRawat.trim());
            rs = ps.executeQuery();
            if (rs.next()) {
                // Adendum 11: Tandai No. Rawat yang sah termuat
                loadedNoRw = rs.getString("no_rawat");
                TNoRw.setText(loadedNoRw);
                TNoRM.setText(rs.getString("no_rkm_medis"));
                TPasien.setText(rs.getString("nm_pasien"));
                TNoKTPPasien.setText(rs.getString("no_ktp_pasien"));
                TKdDokter.setText(rs.getString("kd_dokter"));
                TNmDokter.setText(rs.getString("nm_dokter"));
                TNoKTPDokter.setText(rs.getString("no_ktp_dokter"));

                // Faskes ID & Nama
                TIdOrganisasi.setText(koneksiDB.IDSATUSEHAT());
                TNmOrganisasi.setText(akses.getnamars());

                // Lookup IHS Pasien
                if (!TNoKTPPasien.getText().isEmpty()) {
                    String ihsPasien = cekNikService.tampilIDPasien(TNoKTPPasien.getText().trim());
                    TIHSPasien.setText(ihsPasien == null ? "" : ihsPasien);
                }

                // Lookup IHS Dokter
                if (!TNoKTPDokter.getText().isEmpty()) {
                    String ihsDokter = cekNikService.tampilIDParktisi(TNoKTPDokter.getText().trim());
                    TIHSDokter.setText(ihsDokter == null ? "" : ihsDokter);
                }

                // Adendum 18: Pra-muat riwayat hanya mengambil CHLink NORMAL terakhir yang belum kedaluwarsa
                rs.close();
                ps.close();
                ps = conn.prepareStatement(
                    "SELECT shlink_id, verification_url, expired_at " +
                    "FROM satu_sehat_ssrme_akses " +
                    "WHERE no_rawat = ? AND tipe_akses = 'NORMAL' AND status_akses = 'REQUEST_CHLINK' " +
                    "  AND shlink_id != '' AND verification_url != '' " +
                    "  AND (expired_at = '' OR expired_at > NOW() OR expired_at > DATE_FORMAT(NOW(), '%Y-%m-%dT%H:%i:%s')) " +
                    "ORDER BY id_akses DESC LIMIT 1"
                );
                ps.setString(1, loadedNoRw);
                rs = ps.executeQuery();
                if (rs.next()) {
                    currentShlinkId = rs.getString("shlink_id");
                    currentVerificationUrl = rs.getString("verification_url");
                    currentExpiredAt = rs.getString("expired_at");
                    BtnLihatQR.setEnabled(true);
                }
            } else {
                JOptionPane.showMessageDialog(null, "No. Rawat " + noRawat + " tidak ditemukan dalam database registrasi!");
            }
        } catch (Exception e) {
            System.out.println("Error isCek SSRME: " + e.getMessage());
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
            this.setCursor(Cursor.getDefaultCursor());
        }

        tampil();
    }

    /**
     * Memuat riwayat log audit ke dalam tabel.
     */
    public void tampil() {
        Valid.tabelKosong(tabMode);
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = koneksiDB.condb();
            String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00";
            String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59";
            String cari = "%" + TCari.getText().trim() + "%";

            boolean withReqId = SatuSehatSSRME.hasRequestIdColumn();
            String sql = "SELECT id_akses, waktu_akses, no_rawat, no_rkm_medis, nm_pasien, no_ktp_pasien, " +
                         "       nm_dokter, no_ktp_dokter, tipe_akses, status_akses, shlink_id, expired_at, " +
                         (withReqId ? "request_id, " : "'' as request_id, ") +
                         "       nip_user, keterangan, verification_url, shlink_url, kd_dokter, patient_id, practitioner_id " +
                         "FROM satu_sehat_ssrme_akses " +
                         "WHERE waktu_akses BETWEEN ? AND ? " +
                         "  AND (no_rawat LIKE ? OR no_rkm_medis LIKE ? OR nm_pasien LIKE ? OR nm_dokter LIKE ? " +
                         "       OR status_akses LIKE ? OR tipe_akses LIKE ? " +
                         (withReqId ? "OR request_id LIKE ?" : "OR keterangan LIKE ?") + ") " +
                         "ORDER BY waktu_akses DESC LIMIT 500";

            ps = conn.prepareStatement(sql);
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, cari);
            ps.setString(4, cari);
            ps.setString(5, cari);
            ps.setString(6, cari);
            ps.setString(7, cari);
            ps.setString(8, cari);
            ps.setString(9, cari);
            rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("id_akses"),
                    rs.getString("waktu_akses"),
                    rs.getString("no_rawat"),
                    rs.getString("no_rkm_medis"),
                    rs.getString("nm_pasien"),
                    rs.getString("no_ktp_pasien"),
                    rs.getString("nm_dokter"),
                    rs.getString("no_ktp_dokter"),
                    rs.getString("tipe_akses"),
                    rs.getString("status_akses"),
                    rs.getString("shlink_id"),
                    rs.getString("expired_at"),
                    rs.getString("request_id"),
                    rs.getString("nip_user"),
                    rs.getString("keterangan"),
                    rs.getString("verification_url"),
                    rs.getString("shlink_url")
                });
            }
            LCount.setText("Record : " + tabMode.getRowCount());
        } catch (Exception e) {
            System.out.println("Error tampil log SSRME: " + e.getMessage());
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
        }
    }

    /**
     * Memilih baris pada tabel log audit dan memuatnya ke form input.
     * Mengimplementasikan Adendum 10: Lengkapi dokter/NIK dari DB jika belum lengkap.
     */
    private void pilihTable() {
        int row = tbLog.getSelectedRow();
        if (row != -1) {
            String noRawat = tbLog.getValueAt(row, 2).toString();
            String noRM = tbLog.getValueAt(row, 3).toString();
            String nmPasien = tbLog.getValueAt(row, 4).toString();
            String noKtpPasien = tbLog.getValueAt(row, 5).toString();
            String nmDokter = tbLog.getValueAt(row, 6).toString();
            String noKtpDokter = tbLog.getValueAt(row, 7).toString();
            String tipeAkses = tbLog.getValueAt(row, 8).toString();
            String shlinkId = tbLog.getValueAt(row, 10).toString();
            String expiredAt = tbLog.getValueAt(row, 11).toString();
            String verificationUrl = tbLog.getValueAt(row, 15) != null ? tbLog.getValueAt(row, 15).toString() : "";

            loadedNoRw = noRawat;
            TNoRw.setText(noRawat);
            TNoRM.setText(noRM);
            TPasien.setText(nmPasien);
            TNoKTPPasien.setText(noKtpPasien);
            TNmDokter.setText(nmDokter);
            TNoKTPDokter.setText(noKtpDokter);
            TIdOrganisasi.setText(koneksiDB.IDSATUSEHAT());
            TNmOrganisasi.setText(akses.getnamars());

            // Adendum 10: Lengkapi dokter / NIK dari DB jika kosong
            if (noKtpDokter.isEmpty() || TKdDokter.getText().isEmpty()) {
                Connection conn = null;
                PreparedStatement ps = null;
                ResultSet rs = null;
                try {
                    conn = koneksiDB.condb();
                    ps = conn.prepareStatement(
                        "SELECT reg_periksa.kd_dokter, IFNULL(pegawai.no_ktp,'') as no_ktp_dokter " +
                        "FROM reg_periksa " +
                        "LEFT JOIN dokter ON reg_periksa.kd_dokter = dokter.kd_dokter " +
                        "LEFT JOIN pegawai ON (reg_periksa.kd_dokter = pegawai.nik OR dokter.kd_dokter = pegawai.nik) " +
                        "WHERE reg_periksa.no_rawat = ?"
                    );
                    ps.setString(1, noRawat);
                    rs = ps.executeQuery();
                    if (rs.next()) {
                        TKdDokter.setText(rs.getString("kd_dokter"));
                        if (TNoKTPDokter.getText().isEmpty()) {
                            TNoKTPDokter.setText(rs.getString("no_ktp_dokter"));
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try {
                        if (rs != null) rs.close();
                        if (ps != null) ps.close();
                    } catch (Exception ignored) {}
                }
            }

            // Lookup IHS jika belum terisi
            if (!TNoKTPPasien.getText().isEmpty()) {
                TIHSPasien.setText(cekNikService.tampilIDPasien(TNoKTPPasien.getText().trim()));
            }
            if (!TNoKTPDokter.getText().isEmpty()) {
                TIHSDokter.setText(cekNikService.tampilIDParktisi(TNoKTPDokter.getText().trim()));
            }

            if ("EMERGENCY".equalsIgnoreCase(tipeAkses)) {
                CmbTipeAkses.setSelectedIndex(1);
            } else {
                CmbTipeAkses.setSelectedIndex(0);
            }
            updateStatusEmergencyFields();

            currentShlinkId = shlinkId;
            currentVerificationUrl = verificationUrl;
            currentExpiredAt = expiredAt;
            BtnLihatQR.setEnabled(!currentVerificationUrl.isEmpty());
        }
    }

    /**
     * Handler Tombol 1: Request Consent (CHLink).
     * Mengimplementasikan Adendum 2, 3, 5, 8, 11, 13, 21.
     */
    private void btnCHLinkActionPerformed(ActionEvent evt) {
        // Adendum 2: Cek hak akses
        if (!akses.getadmin() && !akses.getsatu_sehat_monitoring() && !akses.getsatu_sehat_kirim_encounter()) {
            JOptionPane.showMessageDialog(null, "Akses ditolak: Anda tidak memiliki hak akses modul SatuSehat!");
            return;
        }

        // Adendum 11: Validasi No. Rawat telah di-ENTER dan dimuat
        if (loadedNoRw.isEmpty() || !loadedNoRw.equalsIgnoreCase(TNoRw.getText().trim())) {
            JOptionPane.showMessageDialog(null, "No. Rawat belum dimuat secara valid. Silakan ketik No. Rawat lalu tekan ENTER!");
            TNoRw.requestFocus();
            return;
        }

        if (TIHSPasien.getText().trim().isEmpty()) {
            if (!TNoKTPPasien.getText().trim().isEmpty()) {
                String ihsP = cekNikService.tampilIDPasien(TNoKTPPasien.getText().trim());
                if (ihsP != null && !ihsP.trim().isEmpty()) {
                    TIHSPasien.setText(ihsP);
                }
            }
        }

        if (TIHSPasien.getText().trim().isEmpty()) {
            String detailErr = (cekNikService.lastErrorCreatePatient != null && !cekNikService.lastErrorCreatePatient.isEmpty())
                ? "\nRespon SatuSehat: " + cekNikService.lastErrorCreatePatient : "";
            JOptionPane.showMessageDialog(null, "IHS Pasien belum ditemukan untuk NIK: " + TNoKTPPasien.getText().trim() +
                ".\nPastikan NIK Pasien terdaftar dan valid di Dukcapil / Kemenkes SatuSehat!" + detailErr, "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TIHSDokter.getText().trim().isEmpty()) {
            if (!TNoKTPDokter.getText().trim().isEmpty()) {
                String ihsD = cekNikService.tampilIDParktisi(TNoKTPDokter.getText().trim());
                if (ihsD != null && !ihsD.trim().isEmpty()) {
                    TIHSDokter.setText(ihsD);
                }
            }
        }

        if (TIHSDokter.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "IHS Dokter belum ditemukan untuk NIK Dokter: " + TNoKTPDokter.getText().trim() +
                ".\nPastikan NIK Dokter terdaftar sebagai Praktisi SatuSehat!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TPasien.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama Pasien tidak boleh kosong!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TNmDokter.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama Dokter tidak boleh kosong!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean isEmergency = CmbTipeAkses.getSelectedIndex() == 1;
        String tipeAkses = isEmergency ? "EMERGENCY" : "NORMAL";

        // Adendum 3: EMERGENCY wajib Alasan + Nama Pengantar
        if (isEmergency) {
            if (TAlasanEmergency.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(null, "Alasan gawat darurat wajib diisi!");
                TAlasanEmergency.requestFocus();
                return;
            }
            if (TNamaPengantar.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(null, "Nama wali / pengantar pasien wajib diisi!");
                TNamaPengantar.requestFocus();
                return;
            }
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Map<String, Object> resp = ssrmeService.requestCHLink(
            loadedNoRw, TNoRM.getText().trim(), TPasien.getText().trim(), TNoKTPPasien.getText().trim(), TIHSPasien.getText().trim(),
            TKdDokter.getText().trim(), TNmDokter.getText().trim(), TNoKTPDokter.getText().trim(), TIHSDokter.getText().trim(),
            tipeAkses, TAlasanEmergency.getText().trim(), TNamaPengantar.getText().trim(), TKontakPengantar.getText().trim(),
            akses.getkode()
        );
        this.setCursor(Cursor.getDefaultCursor());

        if (Boolean.TRUE.equals(resp.get("success"))) {
            currentVerificationUrl = resp.get("verificationUrl").toString();
            currentShlinkId = resp.get("shlinkId").toString();
            currentExpiredAt = resp.get("expiredAt").toString();
            BtnLihatQR.setEnabled(true);

            tampil();
            tampilkanQRDialog();
        } else {
            String msg = resp.get("message").toString();
            String reqId = resp.get("requestId") != null ? resp.get("requestId").toString() : "";
            if (msg.contains("Centang Biru / KYC") || msg.toLowerCase().contains("kyc")) {
                int tanyaKyc = JOptionPane.showConfirmDialog(null, 
                    "Gagal Request Consent (CHLink):\n" + msg + 
                    (reqId.isEmpty() ? "" : "\nRequest ID: " + reqId) + 
                    "\n\nApakah Anda ingin membuka form Verifikasi Profil Pasien (KYC SATUSEHAT) sekarang?", 
                    "Verifikasi KYC Pasien Diperlukan", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (tanyaKyc == JOptionPane.YES_OPTION) {
                    bukaFormKYC();
                }
            } else {
                JOptionPane.showMessageDialog(null, "Gagal Request Consent (CHLink):\n" + msg +
                    (reqId.isEmpty() ? "" : "\nRequest ID: " + reqId), "Peringatan", JOptionPane.WARNING_MESSAGE);
            }
            tampil();
        }
    }

    private void bukaFormKYC() {
        DlgSatuSehatKYC formKyc = new DlgSatuSehatKYC(null, false);
        if (!TNoRw.getText().trim().isEmpty()) {
            formKyc.isCek(TNoRw.getText().trim());
        } else if (!TNoRM.getText().trim().isEmpty()) {
            formKyc.isPasien(TNoRM.getText().trim());
        }
        formKyc.setSize(this.getWidth() - 20, this.getHeight() - 20);
        formKyc.setLocationRelativeTo(this);
        formKyc.setVisible(true);
    }

    /**
     * Handler Tombol 2: Buka SSRME (SHLink).
     * Mengimplementasikan Adendum 2, 3, 4, 6, 7, 8, 9, 11, 14, 17, 21.
     */
    private void btnSHLinkActionPerformed(ActionEvent evt) {
        // Adendum 2: Cek hak akses
        if (!akses.getadmin() && !akses.getsatu_sehat_monitoring() && !akses.getsatu_sehat_kirim_encounter()) {
            JOptionPane.showMessageDialog(null, "Akses ditolak: Anda tidak memiliki hak akses modul SatuSehat!");
            return;
        }

        // Adendum 11: Validasi No. Rawat
        if (loadedNoRw.isEmpty() || !loadedNoRw.equalsIgnoreCase(TNoRw.getText().trim())) {
            JOptionPane.showMessageDialog(null, "No. Rawat belum dimuat secara valid. Silakan ketik No. Rawat lalu tekan ENTER!");
            TNoRw.requestFocus();
            return;
        }

        if (TIHSPasien.getText().trim().isEmpty()) {
            if (!TNoKTPPasien.getText().trim().isEmpty()) {
                String ihsP = cekNikService.tampilIDPasien(TNoKTPPasien.getText().trim());
                if (ihsP != null && !ihsP.trim().isEmpty()) {
                    TIHSPasien.setText(ihsP);
                }
            }
        }

        if (TIHSPasien.getText().trim().isEmpty()) {
            String detailErr = (cekNikService.lastErrorCreatePatient != null && !cekNikService.lastErrorCreatePatient.isEmpty())
                ? "\nRespon SatuSehat: " + cekNikService.lastErrorCreatePatient : "";
            JOptionPane.showMessageDialog(null, "IHS Pasien belum ditemukan untuk NIK: " + TNoKTPPasien.getText().trim() +
                ".\nPastikan NIK Pasien terdaftar dan valid di Dukcapil / Kemenkes SatuSehat!" + detailErr, "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TIHSDokter.getText().trim().isEmpty()) {
            if (!TNoKTPDokter.getText().trim().isEmpty()) {
                String ihsD = cekNikService.tampilIDParktisi(TNoKTPDokter.getText().trim());
                if (ihsD != null && !ihsD.trim().isEmpty()) {
                    TIHSDokter.setText(ihsD);
                }
            }
        }

        if (TIHSDokter.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "IHS Dokter belum ditemukan untuk NIK Dokter: " + TNoKTPDokter.getText().trim() +
                ".\nPastikan NIK Dokter terdaftar sebagai Praktisi SatuSehat!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TPasien.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama Pasien tidak boleh kosong!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (TNmDokter.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama Dokter tidak boleh kosong!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean isEmergency = CmbTipeAkses.getSelectedIndex() == 1;
        String tipeAkses = isEmergency ? "EMERGENCY" : "NORMAL";

        // Adendum 3: EMERGENCY wajib Alasan + Nama Pengantar
        if (isEmergency) {
            if (TAlasanEmergency.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(null, "Alasan gawat darurat wajib diisi!");
                TAlasanEmergency.requestFocus();
                return;
            }
            if (TNamaPengantar.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(null, "Nama wali / pengantar pasien wajib diisi!");
                TNamaPengantar.requestFocus();
                return;
            }
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Map<String, Object> resp = ssrmeService.requestSHLink(
            loadedNoRw, TNoRM.getText().trim(), TPasien.getText().trim(), TNoKTPPasien.getText().trim(), TIHSPasien.getText().trim(),
            TKdDokter.getText().trim(), TNmDokter.getText().trim(), TNoKTPDokter.getText().trim(), TIHSDokter.getText().trim(),
            tipeAkses, TAlasanEmergency.getText().trim(), TNamaPengantar.getText().trim(), TKontakPengantar.getText().trim(),
            currentShlinkId, akses.getkode()
        );
        this.setCursor(Cursor.getDefaultCursor());

        tampil();

        if (Boolean.TRUE.equals(resp.get("success"))) {
            if (Boolean.TRUE.equals(resp.get("hasWarning"))) {
                // Adendum 4: Tampilkan peringatan data partial
                JOptionPane.showMessageDialog(null, "Rekam medis SatuSehat berhasil dibuka!\nCatatan Kemenkes: " +
                    resp.get("warningMessage"), "Pemberitahuan Partial Data", JOptionPane.INFORMATION_MESSAGE);
            }
        } else {
            String msg = resp.get("message").toString();
            String reqId = resp.get("requestId") != null ? resp.get("requestId").toString() : "";

            if (Boolean.TRUE.equals(resp.get("consentRequired"))) {
                if (isEmergency) {
                    // Adendum 17
                    JOptionPane.showMessageDialog(null, msg, "Akses Emergency Ditolak", JOptionPane.ERROR_MESSAGE);
                } else {
                    int opt = JOptionPane.showConfirmDialog(null,
                        "Persetujuan Pasien Diperlukan (CONSENT_REQUIRED).\n" +
                        "Pasien belum memberikan persetujuan melalui SATUSEHAT Mobile.\n\n" +
                        "Apakah Anda ingin menampilkan QR Code Persetujuan sekarang?",
                        "Persetujuan Diperlukan", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (opt == JOptionPane.YES_OPTION) {
                        if (!currentVerificationUrl.isEmpty()) {
                            tampilkanQRDialog();
                        } else {
                            btnCHLinkActionPerformed(null);
                        }
                    }
                }
            } else {
                JOptionPane.showMessageDialog(null, "Gagal Membuka SSRME:\n" + msg +
                    (reqId.isEmpty() ? "" : "\nRequest ID: " + reqId), "Peringatan", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    /**
     * Handler Tombol Hapus Log.
     * Mengimplementasikan Adendum 3 & 20: Hapus hanya admin; log EMERGENCY dan BUKA_SSRME tidak bisa dihapus.
     */
    private void btnHapusActionPerformed(ActionEvent evt) {
        if (!akses.getadmin()) {
            JOptionPane.showMessageDialog(null, "Maaf, hanya Administrator yang berhak menghapus log audit!");
            return;
        }

        int row = tbLog.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Silakan pilih baris log audit yang ingin dihapus pada tabel!");
            return;
        }

        String idAkses = tbLog.getValueAt(row, 0).toString();
        String tipeAkses = tbLog.getValueAt(row, 8).toString();
        String statusAkses = tbLog.getValueAt(row, 9).toString();

        // Adendum 20: Log BUKA_SSRME dan EMERGENCY tidak bisa dihapus oleh admin sekalipun
        if ("EMERGENCY".equalsIgnoreCase(tipeAkses) || "BUKA_SSRME".equalsIgnoreCase(statusAkses)) {
            JOptionPane.showMessageDialog(null,
                "Demi kepatuhan audit regulasi Kemenkes RI, log audit bertipe EMERGENCY atau status BUKA_SSRME TIDAK DAPAT DIHAPUS oleh siapapun!",
                "Penolakan Kebijakan Keamanan", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(null,
            "Apakah Anda yakin ingin menghapus log audit ID " + idAkses + " (" + statusAkses + ")?",
            "Konfirmasi Hapus", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            boolean hapus = Sequel.queryu2tf("DELETE FROM satu_sehat_ssrme_akses WHERE id_akses = ?", 1, new String[]{idAkses});
            if (hapus) {
                JOptionPane.showMessageDialog(null, "Log audit berhasil dihapus!");
                tampil();
            } else {
                JOptionPane.showMessageDialog(null, "Gagal menghapus log audit!");
            }
        }
    }

    /**
     * Handler Cetak Laporan Audit.
     * Mengimplementasikan Adendum 10: Query cetak meng-escape kata kunci.
     */
    private void btnPrintActionPerformed(ActionEvent evt) {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Tidak ada data log yang dapat dicetak!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Map<String, Object> param = new HashMap<>();
        param.put("namars", akses.getnamars());
        param.put("alamatrs", akses.getalamatrs());
        param.put("kotars", akses.getkabupatenrs());
        param.put("propinsirs", akses.getpropinsirs());
        param.put("kontakrs", akses.getkontakrs());
        param.put("emailrs", akses.getemailrs());
        param.put("logo", Sequel.cariGambar("SELECT logo FROM setting"));
        param.put("tanggal1", Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00");
        param.put("tanggal2", Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59");

        // Adendum 10: Escape kata kunci pencarian
        String safeKeyword = TCari.getText().trim().replaceAll("[%_'\"]", "\\\\$0");
        param.put("parameter", "%" + safeKeyword + "%");

        Valid.MyReport("rptSatuSehatSSRME.jasper", "report", "[ Log Audit Akses SatuSehat SSRME ]", param);
        this.setCursor(Cursor.getDefaultCursor());
    }

    /**
     * Membuka tautan SSRME (SHLink) dari menu klik kanan tabel log.
     * Mengimplementasikan Adendum 9 & 16.
     */
    private void bukaTautanDariTabel() {
        if (!akses.getadmin() && !akses.getsatu_sehat_monitoring() && !akses.getsatu_sehat_kirim_encounter()) {
            JOptionPane.showMessageDialog(null, "Akses ditolak: Anda tidak memiliki wewenang membuka tautan SSRME!");
            return;
        }

        int row = tbLog.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Silakan pilih baris log terlebih dahulu!");
            return;
        }

        Object shlinkUrlObj = tbLog.getValueAt(row, 16);
        if (shlinkUrlObj == null || shlinkUrlObj.toString().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Baris ini tidak memiliki tautan SHLink yang valid!");
            return;
        }

        String shlinkUrl = shlinkUrlObj.toString().trim();
        String expiredAt = tbLog.getValueAt(row, 11) != null ? tbLog.getValueAt(row, 11).toString() : "";

        // Adendum 16: Tautan kedaluwarsa tidak dibuka
        if (isTautanKedaluwarsa(expiredAt)) {
            JOptionPane.showMessageDialog(null, "Tautan ini telah kedaluwarsa (" + expiredAt + ") dan tidak dapat dibuka kembali!",
                "Tautan Kedaluwarsa", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean ok = SatuSehatSSRME.bukaBrowser(shlinkUrl);
        if (!ok) {
            JOptionPane.showMessageDialog(null, "Gagal membuka browser otomatis. Pastikan peramban default terpasang.");
        }
    }

    private void salinTautanSSRME() {
        int row = tbLog.getSelectedRow();
        if (row != -1) {
            Object shlinkUrlObj = tbLog.getValueAt(row, 16);
            if (shlinkUrlObj != null && !shlinkUrlObj.toString().trim().isEmpty()) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(shlinkUrlObj.toString().trim()), null);
                JOptionPane.showMessageDialog(null, "Tautan SHLink berhasil disalin ke clipboard!");
            } else {
                JOptionPane.showMessageDialog(null, "Tautan SHLink kosong!");
            }
        }
    }

    private void salinTautanConsent() {
        int row = tbLog.getSelectedRow();
        if (row != -1) {
            Object chlObj = tbLog.getValueAt(row, 15);
            if (chlObj != null && !chlObj.toString().trim().isEmpty()) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(chlObj.toString().trim()), null);
                JOptionPane.showMessageDialog(null, "Tautan Consent (Verification URL) berhasil disalin ke clipboard!");
            } else {
                JOptionPane.showMessageDialog(null, "Tautan Consent kosong!");
            }
        }
    }

    private void tampilkanQRDariTabel() {
        int row = tbLog.getSelectedRow();
        if (row != -1) {
            Object chlObj = tbLog.getValueAt(row, 15);
            if (chlObj != null && !chlObj.toString().trim().isEmpty()) {
                String exp = tbLog.getValueAt(row, 11) != null ? tbLog.getValueAt(row, 11).toString() : "";
                String pas = tbLog.getValueAt(row, 4).toString();
                String nrw = tbLog.getValueAt(row, 2).toString();
                tampilkanQRModal(chlObj.toString().trim(), exp, pas, nrw);
            } else {
                JOptionPane.showMessageDialog(null, "Baris ini tidak memiliki Verification URL Consent!");
            }
        }
    }

    private boolean isTautanKedaluwarsa(String expiredAt) {
        if (expiredAt == null || expiredAt.trim().isEmpty()) {
            return false;
        }
        try {
            SimpleDateFormat sdf1 = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            SimpleDateFormat sdf2 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Date expDate = null;
            if (expiredAt.contains("T")) {
                expDate = sdf1.parse(expiredAt);
            } else {
                expDate = sdf2.parse(expiredAt);
            }
            return new Date().after(expDate);
        } catch (Exception e) {
            return false;
        }
    }

    private void tampilkanQRDialog() {
        if (currentVerificationUrl.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Belum ada Verification URL Consent untuk pasien ini!");
            return;
        }
        tampilkanQRModal(currentVerificationUrl, currentExpiredAt, TPasien.getText().trim(), loadedNoRw);
    }

    /**
     * Dialog Pop-Up Modal untuk QR Code Persetujuan Pasien (Zxing).
     * Didesain dengan gaya dialog Khanza (InternalFrame ber-border judul & tombol standar).
     */
    private void tampilkanQRModal(String url, String expiredAt, String namaPasien, String noRawat) {
        JDialog dlg = new JDialog(this, true);
        dlg.setUndecorated(true);
        dlg.setSize(440, 520);
        dlg.setLocationRelativeTo(this);

        widget.InternalFrame internalFrameQR = new widget.InternalFrame();
        internalFrameQR.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ QR Code Persetujuan Pasien (SATUSEHAT Mobile) ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrameQR.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrameQR.setLayout(new BorderLayout(5, 5));

        widget.panelisi pnlHeader = new widget.panelisi();
        pnlHeader.setPreferredSize(new Dimension(420, 48));
        pnlHeader.setLayout(new BorderLayout(2, 2));

        widget.Label lblTitle = new widget.Label();
        lblTitle.setText("Scan QR Code di Aplikasi SATUSEHAT Mobile Pasien");
        lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
        lblTitle.setFont(new Font("Tahoma", Font.BOLD, 11));

        widget.Label lblSub = new widget.Label();
        lblSub.setText("Pasien: " + namaPasien + " (" + noRawat + ")" + (expiredAt.isEmpty() ? "" : " | Exp: " + expiredAt));
        lblSub.setHorizontalAlignment(SwingConstants.CENTER);
        lblSub.setFont(new Font("Tahoma", Font.PLAIN, 10));

        pnlHeader.add(lblTitle, BorderLayout.NORTH);
        pnlHeader.add(lblSub, BorderLayout.SOUTH);

        // Generate QR Image
        JLabel lblQR = new JLabel("", SwingConstants.CENTER);
        try {
            QrRendererZxing renderer = new QrRendererZxing();
            BufferedImage qrImg = renderer.render(url, 260);
            lblQR.setIcon(new ImageIcon(qrImg));
        } catch (Exception e) {
            lblQR.setText("Gagal membuat QR Code: " + e.getMessage());
        }

        widget.panelisi pnlBottom = new widget.panelisi();
        pnlBottom.setPreferredSize(new Dimension(420, 110));
        pnlBottom.setLayout(new BorderLayout(4, 4));

        JTextArea txtUrl = new JTextArea(url);
        txtUrl.setLineWrap(true);
        txtUrl.setWrapStyleWord(true);
        txtUrl.setEditable(false);
        txtUrl.setFont(new Font("Tahoma", Font.PLAIN, 9));
        txtUrl.setBackground(new java.awt.Color(245, 245, 245));
        widget.ScrollPane scrollUrl = new widget.ScrollPane();
        scrollUrl.setViewportView(txtUrl);
        scrollUrl.setPreferredSize(new Dimension(380, 50));

        widget.panelisi pnlBtn = new widget.panelisi();
        pnlBtn.setPreferredSize(new Dimension(420, 44));
        pnlBtn.setLayout(new FlowLayout(FlowLayout.CENTER, 8, 7));

        widget.Button btnSalin = new widget.Button();
        btnSalin.setIcon(getIcon("/picture/editcopy.png"));
        btnSalin.setText("Salin URL");
        btnSalin.setPreferredSize(new Dimension(110, 30));
        btnSalin.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            JOptionPane.showMessageDialog(dlg, "Tautan berhasil disalin ke clipboard!");
        });

        widget.Button btnTutup = new widget.Button();
        btnTutup.setIcon(getIcon("/picture/exit.png"));
        btnTutup.setText("Tutup");
        btnTutup.setPreferredSize(new Dimension(90, 30));
        btnTutup.addActionListener(e -> dlg.dispose());

        pnlBtn.add(btnSalin);
        pnlBtn.add(btnTutup);

        pnlBottom.add(scrollUrl, BorderLayout.NORTH);
        pnlBottom.add(pnlBtn, BorderLayout.SOUTH);

        internalFrameQR.add(pnlHeader, BorderLayout.NORTH);
        internalFrameQR.add(lblQR, BorderLayout.CENTER);
        internalFrameQR.add(pnlBottom, BorderLayout.SOUTH);

        dlg.getContentPane().add(internalFrameQR, BorderLayout.CENTER);
        dlg.pack();
        dlg.setSize(440, 530);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }
}
