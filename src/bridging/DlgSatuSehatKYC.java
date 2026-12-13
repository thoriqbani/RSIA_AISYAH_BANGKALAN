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
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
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
import java.net.URI;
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
import simrskhanza.DlgPasien;

/**
 * Antarmuka GUI Bridging SATUSEHAT Verifikasi Profil / Know Your Customer (KYC) Pasien
 * Sesuai Standar DTO Kementerian Kesehatan Republik Indonesia
 * 
 * @author RSIA ESTO EBHU SUMENEP
 */
public final class DlgSatuSehatKYC extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final validasi Valid = new validasi();
    private final sekuel Sequel = new sekuel();
    private final SatuSehatKYC kycService = new SatuSehatKYC();
    private final QrRendererZxing qrRenderer = new QrRendererZxing();

    private final DlgCariReg dlgReg = new DlgCariReg(null, false);
    private final DlgPasien dlgPasien = new DlgPasien(null, false);

    private String currentUrl = "";
    private String currentToken = "";
    private long currentIdKyc = 0L;

    // GUI Components
    private widget.InternalFrame internalFrame1;
    private widget.PanelBiasa PanelInput;
    private widget.PanelBiasa FormInput;
    private javax.swing.JCheckBox ChkInput;
    private widget.PanelBiasa PanelAction;
    private widget.PanelBiasa PanelTengah;
    private widget.PanelBiasa PanelQR;
    private widget.PanelBiasa PanelInfo;
    private widget.PanelBiasa PanelBawah;

    private widget.TextBox TNoRw;
    private widget.TextBox TNoRM;
    private widget.TextBox TPasien;
    private widget.TextBox TNoKTPPasien;
    private widget.TextBox TJK;
    private widget.TextBox TTglLahir;
    private widget.TextBox TNoTlp;
    private widget.TextBox TAgentNIK;
    private widget.TextBox TAgentName;

    private widget.TextBox TValidationUrl;
    private widget.TextBox TTokenKyc;
    private widget.TextBox TChallengeCode;
    private JTextArea TPetunjuk;

    private JLabel lblQrCode;
    private JLabel lblStatusBadge;

    private widget.Button BtnCariReg;
    private widget.Button BtnCariPasien;
    private widget.Button BtnGenerate;
    private widget.Button BtnBukaBrowser;
    private widget.Button BtnSalin;
    private widget.Button BtnChallenge;
    private widget.Button BtnVerifikasiSelesai;
    private widget.Button BtnHapus;
    private widget.Button BtnRefresh;
    private widget.Button BtnKeluar;

    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.TextBox TCari;
    private widget.Button BtnCari;
    private widget.Button BtnAll;
    private widget.Label LCount;
    private widget.Table tbKYC;
    private widget.ScrollPane scrollPaneTable;

    public DlgSatuSehatKYC(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        tabMode = new DefaultTableModel(null, new Object[]{
            "ID", "Waktu / Tanggal", "No. Rawat", "No. RM", "Nama Pasien", "NIK Pasien",
            "JK", "Tgl. Lahir", "No. Telp", "NIK Petugas", "Nama Petugas", "Status",
            "Token", "Challenge Code", "URL Validasi", "Keterangan"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };

        tbKYC.setModel(tabMode);
        tbKYC.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbKYC.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 16; i++) {
            TableColumn column = tbKYC.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(45);
            } else if (i == 1) {
                column.setPreferredWidth(125);
            } else if (i == 2) {
                column.setPreferredWidth(110);
            } else if (i == 3) {
                column.setPreferredWidth(75);
            } else if (i == 4) {
                column.setPreferredWidth(160);
            } else if (i == 5) {
                column.setPreferredWidth(130);
            } else if (i == 6) {
                column.setPreferredWidth(35);
            } else if (i == 7) {
                column.setPreferredWidth(80);
            } else if (i == 8) {
                column.setPreferredWidth(95);
            } else if (i == 9) {
                column.setPreferredWidth(130);
            } else if (i == 10) {
                column.setPreferredWidth(140);
            } else if (i == 11) {
                column.setPreferredWidth(120);
            } else if (i == 12) {
                column.setPreferredWidth(160);
            } else if (i == 13) {
                column.setPreferredWidth(100);
            } else if (i == 14) {
                column.setPreferredWidth(260);
            } else if (i == 15) {
                column.setPreferredWidth(200);
            }
        }
        tbKYC.setDefaultRenderer(Object.class, new WarnaTable());

        // Listener dialog pencarian registrasi pasien (DlgCariReg)
        dlgReg.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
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
            }
            @Override public void windowIconified(WindowEvent e) {}
            @Override public void windowDeiconified(WindowEvent e) {}
            @Override public void windowActivated(WindowEvent e) {}
            @Override public void windowDeactivated(WindowEvent e) {}
        });

        // Listener dialog pencarian pasien (DlgPasien)
        dlgPasien.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (dlgPasien.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
                    dlgPasien.dispose();
                }
            }
        });
        dlgPasien.addWindowListener(new WindowListener() {
            @Override public void windowOpened(WindowEvent e) {}
            @Override public void windowClosing(WindowEvent e) {}
            @Override public void windowClosed(WindowEvent e) {
                if (dlgPasien.getTable().getSelectedRow() != -1) {
                    String noRM = dlgPasien.getTable().getValueAt(dlgPasien.getTable().getSelectedRow(), 1).toString();
                    isPasien(noRM);
                }
            }
            @Override public void windowIconified(WindowEvent e) {}
            @Override public void windowDeiconified(WindowEvent e) {}
            @Override public void windowActivated(WindowEvent e) {}
            @Override public void windowDeactivated(WindowEvent e) {}
        });

        // Muat identitas Petugas login
        initAgentFromLogin();

        // Tampilkan riwayat
        tampil();
    }

    private void initAgentFromLogin() {
        try {
            String userKode = akses.getkode();
            if (userKode != null && !userKode.trim().isEmpty()) {
                Connection conn = koneksiDB.condb();
                PreparedStatement ps = conn.prepareStatement(
                    "SELECT IFNULL(no_ktp,'') as no_ktp, IFNULL(nama,'') as nama FROM pegawai WHERE nik = ?"
                );
                ps.setString(1, userKode);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    TAgentNIK.setText(rs.getString("no_ktp"));
                    TAgentName.setText(rs.getString("nama"));
                }
                rs.close();
                ps.close();

                if (TAgentNIK.getText().trim().isEmpty()) {
                    ps = conn.prepareStatement(
                        "SELECT IFNULL(no_ktp,'') as no_ktp, IFNULL(nama,'') as nama FROM petugas WHERE nip = ?"
                    );
                    ps.setString(1, userKode);
                    rs = ps.executeQuery();
                    if (rs.next()) {
                        TAgentNIK.setText(rs.getString("no_ktp"));
                        TAgentName.setText(rs.getString("nama"));
                    }
                    rs.close();
                    ps.close();
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi initAgentFromLogin: " + e.getMessage());
        }
    }

    private ImageIcon getIcon(String path) {
        try {
            java.net.URL url = getClass().getResource(path);
            if (url != null) {
                return new ImageIcon(url);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private widget.Label createLabel(String text) {
        widget.Label lbl = new widget.Label();
        lbl.setText(text);
        lbl.setHorizontalAlignment(SwingConstants.RIGHT);
        return lbl;
    }

    private void initComponents() {
        setTitle("SATUSEHAT Verifikasi Profil Pasien (KYC / Know Your Customer)");
        setSize(1040, 680);
        setLocationRelativeTo(null);

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // ==================== PANEL ATAS (INPUT FORM) ====================
        PanelInput = new widget.PanelBiasa();
        PanelInput.setLayout(new BorderLayout());
        PanelInput.setPreferredSize(new Dimension(1020, 150));

        ChkInput = new javax.swing.JCheckBox(".: Form Data Pasien & Petugas Validator KYC SATUSEHAT");
        ChkInput.setSelected(true);
        ChkInput.setFont(new Font("Tahoma", Font.BOLD, 11));
        ChkInput.addActionListener(e -> isForm());
        PanelInput.add(ChkInput, BorderLayout.PAGE_START);

        FormInput = new widget.PanelBiasa();
        FormInput.setLayout(new GridBagLayout());
        FormInput.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 4, 3, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Baris 0: No. Rawat, No. RM, Nama Pasien
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0;
        FormInput.add(createLabel("No. Rawat :"), gbc);

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0.15;
        TNoRw = new widget.TextBox();
        TNoRw.setPreferredSize(new Dimension(140, 23));
        TNoRw.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    isCek(TNoRw.getText().trim());
                }
            }
        });
        FormInput.add(TNoRw, gbc);

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.0;
        BtnCariReg = new widget.Button();
        BtnCariReg.setIcon(getIcon("/picture/190.png"));
        BtnCariReg.setToolTipText("Cari Registrasi Periksa Pasien");
        BtnCariReg.setPreferredSize(new Dimension(28, 23));
        BtnCariReg.addActionListener(e -> {
            dlgReg.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgReg.setLocationRelativeTo(internalFrame1);
            dlgReg.setVisible(true);
        });
        FormInput.add(BtnCariReg, gbc);

        gbc.gridx = 3; gbc.gridy = 0; gbc.weightx = 0.0;
        FormInput.add(createLabel("No. RM :"), gbc);

        gbc.gridx = 4; gbc.gridy = 0; gbc.weightx = 0.12;
        TNoRM = new widget.TextBox();
        TNoRM.setPreferredSize(new Dimension(90, 23));
        TNoRM.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    isPasien(TNoRM.getText().trim());
                }
            }
        });
        FormInput.add(TNoRM, gbc);

        gbc.gridx = 5; gbc.gridy = 0; gbc.weightx = 0.0;
        BtnCariPasien = new widget.Button();
        BtnCariPasien.setIcon(getIcon("/picture/190.png"));
        BtnCariPasien.setToolTipText("Cari Master Data Pasien");
        BtnCariPasien.setPreferredSize(new Dimension(28, 23));
        BtnCariPasien.addActionListener(e -> {
            dlgPasien.isCek();
            dlgPasien.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgPasien.setLocationRelativeTo(internalFrame1);
            dlgPasien.setVisible(true);
        });
        FormInput.add(BtnCariPasien, gbc);

        gbc.gridx = 6; gbc.gridy = 0; gbc.weightx = 0.0;
        FormInput.add(createLabel("Nama Pasien :"), gbc);

        gbc.gridx = 7; gbc.gridy = 0; gbc.gridwidth = 3; gbc.weightx = 0.45;
        TPasien = new widget.TextBox();
        TPasien.setPreferredSize(new Dimension(220, 23));
        FormInput.add(TPasien, gbc);
        gbc.gridwidth = 1;

        // Baris 1: NIK Pasien, JK, Tgl. Lahir, No. Telp
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.0;
        FormInput.add(createLabel("NIK Pasien :"), gbc);

        gbc.gridx = 1; gbc.gridy = 1; gbc.gridwidth = 2; gbc.weightx = 0.2;
        TNoKTPPasien = new widget.TextBox();
        TNoKTPPasien.setDocument(new batasInput((byte) 20).getKata(TNoKTPPasien));
        TNoKTPPasien.setPreferredSize(new Dimension(170, 23));
        FormInput.add(TNoKTPPasien, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 3; gbc.gridy = 1; gbc.weightx = 0.0;
        FormInput.add(createLabel("JK :"), gbc);

        gbc.gridx = 4; gbc.gridy = 1; gbc.weightx = 0.08;
        TJK = new widget.TextBox();
        TJK.setEditable(false);
        TJK.setPreferredSize(new Dimension(40, 23));
        FormInput.add(TJK, gbc);

        gbc.gridx = 5; gbc.gridy = 1; gbc.weightx = 0.0;
        FormInput.add(createLabel("Tgl. Lahir :"), gbc);

        gbc.gridx = 6; gbc.gridy = 1; gbc.weightx = 0.12;
        TTglLahir = new widget.TextBox();
        TTglLahir.setEditable(false);
        TTglLahir.setPreferredSize(new Dimension(85, 23));
        FormInput.add(TTglLahir, gbc);

        gbc.gridx = 7; gbc.gridy = 1; gbc.weightx = 0.0;
        FormInput.add(createLabel("No. Telp / HP :"), gbc);

        gbc.gridx = 8; gbc.gridy = 1; gbc.gridwidth = 2; gbc.weightx = 0.25;
        TNoTlp = new widget.TextBox();
        TNoTlp.setPreferredSize(new Dimension(140, 23));
        FormInput.add(TNoTlp, gbc);
        gbc.gridwidth = 1;

        // Baris 2: NIK Petugas Validator & Nama Petugas Validator
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.0;
        FormInput.add(createLabel("NIK Petugas (Agent) :"), gbc);

        gbc.gridx = 1; gbc.gridy = 2; gbc.gridwidth = 2; gbc.weightx = 0.2;
        TAgentNIK = new widget.TextBox();
        TAgentNIK.setDocument(new batasInput((byte) 20).getKata(TAgentNIK));
        TAgentNIK.setPreferredSize(new Dimension(170, 23));
        FormInput.add(TAgentNIK, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 3; gbc.gridy = 2; gbc.gridwidth = 2; gbc.weightx = 0.0;
        FormInput.add(createLabel("Nama Petugas Validator :"), gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 5; gbc.gridy = 2; gbc.gridwidth = 5; gbc.weightx = 0.5;
        TAgentName = new widget.TextBox();
        TAgentName.setPreferredSize(new Dimension(300, 23));
        FormInput.add(TAgentName, gbc);
        gbc.gridwidth = 1;

        PanelInput.add(FormInput, BorderLayout.CENTER);
        internalFrame1.add(PanelInput, BorderLayout.NORTH);

        // ==================== PANEL TENGAH (QR & DETAIL) ====================
        PanelTengah = new widget.PanelBiasa();
        PanelTengah.setLayout(new BorderLayout(6, 6));
        PanelTengah.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        // Bagian Kiri: Visual QR Code
        PanelQR = new widget.PanelBiasa();
        PanelQR.setLayout(new BorderLayout(4, 4));
        PanelQR.setPreferredSize(new Dimension(280, 280));
        PanelQR.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(200, 215, 230), 1),
            " QR Code Validasi SATUSEHAT ",
            0, 0, new Font("Tahoma", Font.BOLD, 11), new Color(40, 70, 110)
        ));

        lblQrCode = new JLabel("Silakan klik 'Generate URL KYC'", SwingConstants.CENTER);
        lblQrCode.setPreferredSize(new Dimension(260, 220));
        lblQrCode.setFont(new Font("Tahoma", Font.ITALIC, 11));
        lblQrCode.setForeground(Color.GRAY);
        PanelQR.add(lblQrCode, BorderLayout.CENTER);

        lblStatusBadge = new JLabel("STATUS: MENUNGGU GENERATE", SwingConstants.CENTER);
        lblStatusBadge.setFont(new Font("Tahoma", Font.BOLD, 11));
        lblStatusBadge.setForeground(new Color(180, 100, 0));
        lblStatusBadge.setPreferredSize(new Dimension(260, 24));
        PanelQR.add(lblStatusBadge, BorderLayout.SOUTH);

        PanelTengah.add(PanelQR, BorderLayout.WEST);

        // Bagian Kanan: Detail Token, URL, Petunjuk KYC
        PanelInfo = new widget.PanelBiasa();
        PanelInfo.setLayout(new GridBagLayout());
        PanelInfo.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(200, 215, 230), 1),
            " Tautan & Petunjuk Operasional KYC Pasien ",
            0, 0, new Font("Tahoma", Font.BOLD, 11), new Color(40, 70, 110)
        ));

        GridBagConstraints gbcInfo = new GridBagConstraints();
        gbcInfo.insets = new Insets(3, 4, 3, 4);
        gbcInfo.fill = GridBagConstraints.HORIZONTAL;

        // URL Validasi
        gbcInfo.gridx = 0; gbcInfo.gridy = 0; gbcInfo.weightx = 0.0;
        PanelInfo.add(createLabel("URL Validasi :"), gbcInfo);

        gbcInfo.gridx = 1; gbcInfo.gridy = 0; gbcInfo.weightx = 1.0;
        TValidationUrl = new widget.TextBox();
        TValidationUrl.setEditable(false);
        TValidationUrl.setFont(new Font("Tahoma", Font.PLAIN, 11));
        PanelInfo.add(TValidationUrl, gbcInfo);

        // Token
        gbcInfo.gridx = 0; gbcInfo.gridy = 1; gbcInfo.weightx = 0.0;
        PanelInfo.add(createLabel("Token Transaksi :"), gbcInfo);

        gbcInfo.gridx = 1; gbcInfo.gridy = 1; gbcInfo.weightx = 1.0;
        TTokenKyc = new widget.TextBox();
        TTokenKyc.setEditable(false);
        PanelInfo.add(TTokenKyc, gbcInfo);

        // Challenge Code
        gbcInfo.gridx = 0; gbcInfo.gridy = 2; gbcInfo.weightx = 0.0;
        PanelInfo.add(createLabel("Challenge Code :"), gbcInfo);

        gbcInfo.gridx = 1; gbcInfo.gridy = 2; gbcInfo.weightx = 1.0;
        TChallengeCode = new widget.TextBox();
        TChallengeCode.setEditable(false);
        PanelInfo.add(TChallengeCode, gbcInfo);

        // Petunjuk Operasional
        gbcInfo.gridx = 0; gbcInfo.gridy = 3; gbcInfo.weightx = 0.0;
        gbcInfo.anchor = GridBagConstraints.NORTH;
        PanelInfo.add(createLabel("Panduan Petugas :"), gbcInfo);

        gbcInfo.gridx = 1; gbcInfo.gridy = 3; gbcInfo.weightx = 1.0; gbcInfo.weighty = 1.0;
        gbcInfo.fill = GridBagConstraints.BOTH;
        TPetunjuk = new JTextArea();
        TPetunjuk.setEditable(false);
        TPetunjuk.setFont(new Font("Tahoma", Font.PLAIN, 11));
        TPetunjuk.setBackground(new Color(250, 252, 255));
        TPetunjuk.setText(
            "LANGKAH VERIFIKASI IDENTITAS PROFIL PASIEN (KYC SATUSEHAT):\n" +
            "1. Pastikan NIK Pasien & NIK Petugas Validator sudah sesuai dengan e-KTP fisik.\n" +
            "2. Klik tombol 'Generate URL KYC' di bawah untuk meminta link verifikasi resmi dari SATUSEHAT Kemenkes.\n" +
            "3. Pasien membuka aplikasi SATUSEHAT Mobile di smartphone pasien, lalu scan QR Code di samping.\n" +
            "   (Atau petugas klik 'Buka di Browser' untuk membuka halaman verifikasi Kemenkes bersama pasien).\n" +
            "4. Petugas mencocokkan wajah & data fisik pasien dengan data yang muncul di layar verifikasi.\n" +
            "5. Setelah berhasil, akun SATUSEHAT Mobile pasien akan langsung berstatus Terverifikasi (Centang Biru / KYC),\n" +
            "   sehingga pasien dapat memberikan izin pembagian Resume Medis SSRME ke Fasyankes."
        );
        JScrollPane spPetunjuk = new JScrollPane(TPetunjuk);
        PanelInfo.add(spPetunjuk, gbcInfo);

        PanelTengah.add(PanelInfo, BorderLayout.CENTER);
        internalFrame1.add(PanelTengah, BorderLayout.CENTER);

        // ==================== PANEL BAWAH (TABEL & TOMBOL) ====================
        PanelBawah = new widget.PanelBiasa();
        PanelBawah.setLayout(new BorderLayout());
        PanelBawah.setPreferredSize(new Dimension(1020, 230));

        // Tabel Riwayat KYC
        scrollPaneTable = new widget.ScrollPane();
        tbKYC = new widget.Table();
        tbKYC.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                pilihTabel();
            }
        });
        scrollPaneTable.setViewportView(tbKYC);
        PanelBawah.add(scrollPaneTable, BorderLayout.CENTER);

        // Toolbar Tombol Aksi
        PanelAction = new widget.PanelBiasa();
        PanelAction.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 4));

        BtnGenerate = new widget.Button();
        BtnGenerate.setIcon(getIcon("/picture/accept.png"));
        BtnGenerate.setText("Generate URL KYC");
        BtnGenerate.setToolTipText("Minta URL Verifikasi KYC Pasien ke Server SATUSEHAT Kemenkes");
        BtnGenerate.setPreferredSize(new Dimension(150, 28));
        BtnGenerate.addActionListener(e -> btnGenerateActionPerformed());
        PanelAction.add(BtnGenerate);

        BtnBukaBrowser = new widget.Button();
        BtnBukaBrowser.setIcon(getIcon("/picture/item.png"));
        BtnBukaBrowser.setText("Buka di Browser");
        BtnBukaBrowser.setToolTipText("Buka URL Validasi KYC pada Browser Desktop");
        BtnBukaBrowser.setPreferredSize(new Dimension(130, 28));
        BtnBukaBrowser.setEnabled(false);
        BtnBukaBrowser.addActionListener(e -> btnBukaBrowserActionPerformed());
        PanelAction.add(BtnBukaBrowser);

        BtnSalin = new widget.Button();
        BtnSalin.setIcon(getIcon("/picture/copy.png"));
        BtnSalin.setText("Salin URL");
        BtnSalin.setPreferredSize(new Dimension(95, 28));
        BtnSalin.setEnabled(false);
        BtnSalin.addActionListener(e -> btnSalinActionPerformed());
        PanelAction.add(BtnSalin);

        BtnChallenge = new widget.Button();
        BtnChallenge.setIcon(getIcon("/picture/refresh.png"));
        BtnChallenge.setText("Request Challenge Code");
        BtnChallenge.setToolTipText("Kirim Challenge Code langsung ke aplikasi SATUSEHAT Mobile pasien");
        BtnChallenge.setPreferredSize(new Dimension(175, 28));
        BtnChallenge.addActionListener(e -> btnChallengeActionPerformed());
        PanelAction.add(BtnChallenge);

        BtnVerifikasiSelesai = new widget.Button();
        BtnVerifikasiSelesai.setIcon(getIcon("/picture/save-16x16.png"));
        BtnVerifikasiSelesai.setText("Tandai Terverifikasi");
        BtnVerifikasiSelesai.setPreferredSize(new Dimension(150, 28));
        BtnVerifikasiSelesai.setEnabled(false);
        BtnVerifikasiSelesai.addActionListener(e -> btnVerifikasiSelesaiActionPerformed());
        PanelAction.add(BtnVerifikasiSelesai);

        BtnRefresh = new widget.Button();
        BtnRefresh.setIcon(getIcon("/picture/192.png"));
        BtnRefresh.setText("Tampil");
        BtnRefresh.setPreferredSize(new Dimension(80, 28));
        BtnRefresh.addActionListener(e -> tampil());
        PanelAction.add(BtnRefresh);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(getIcon("/picture/exit.png"));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setPreferredSize(new Dimension(80, 28));
        BtnKeluar.addActionListener(e -> dispose());
        PanelAction.add(BtnKeluar);

        // Panel Filter Tanggal & Cari
        widget.PanelBiasa panelFilter = new widget.PanelBiasa();
        panelFilter.setLayout(new FlowLayout(FlowLayout.RIGHT, 4, 4));

        panelFilter.add(createLabel("Tanggal :"));
        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(90, 23));
        panelFilter.add(DTPCari1);

        panelFilter.add(createLabel("s.d."));
        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(90, 23));
        panelFilter.add(DTPCari2);

        panelFilter.add(createLabel("Keyword :"));
        TCari = new widget.TextBox();
        TCari.setPreferredSize(new Dimension(120, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    tampil();
                }
            }
        });
        panelFilter.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(getIcon("/picture/accept.png"));
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(e -> tampil());
        panelFilter.add(BtnCari);

        BtnAll = new widget.Button();
        BtnAll.setIcon(getIcon("/picture/Search-16x16.png"));
        BtnAll.setText("Semua");
        BtnAll.setPreferredSize(new Dimension(75, 23));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            tampil();
        });
        panelFilter.add(BtnAll);

        LCount = new widget.Label();
        LCount.setText("Record : 0");
        LCount.setPreferredSize(new Dimension(90, 23));
        panelFilter.add(LCount);

        widget.PanelBiasa bottomControls = new widget.PanelBiasa();
        bottomControls.setLayout(new BorderLayout());
        bottomControls.add(PanelAction, BorderLayout.WEST);
        bottomControls.add(panelFilter, BorderLayout.EAST);

        PanelBawah.add(bottomControls, BorderLayout.SOUTH);
        internalFrame1.add(PanelBawah, BorderLayout.SOUTH);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private void isForm() {
        if (ChkInput.isSelected()) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1020, 150));
            FormInput.setVisible(true);
            ChkInput.setVisible(true);
        } else {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1020, 24));
            FormInput.setVisible(false);
            ChkInput.setVisible(true);
        }
    }

    /**
     * Memuat data pasien berdasarkan No. Rawat
     */
    public void isCek(String noRawat) {
        if (noRawat == null || noRawat.trim().isEmpty()) {
            return;
        }
        TNoRw.setText(noRawat.trim());
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Connection conn = koneksiDB.condb();
            PreparedStatement ps = conn.prepareStatement(
                "SELECT reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, " +
                "       IFNULL(pasien.no_ktp,'') as no_ktp_pasien, pasien.jk, pasien.tgl_lahir, " +
                "       IFNULL(pasien.no_tlp,'') as no_tlp " +
                "FROM reg_periksa " +
                "INNER JOIN pasien ON reg_periksa.no_rkm_medis = pasien.no_rkm_medis " +
                "WHERE reg_periksa.no_rawat = ?"
            );
            ps.setString(1, noRawat.trim());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                TNoRM.setText(rs.getString("no_rkm_medis"));
                TPasien.setText(rs.getString("nm_pasien"));
                TNoKTPPasien.setText(rs.getString("no_ktp_pasien"));
                TJK.setText(rs.getString("jk"));
                TTglLahir.setText(rs.getString("tgl_lahir"));
                TNoTlp.setText(rs.getString("no_tlp"));
            }
            rs.close();
            ps.close();
        } catch (Exception e) {
            System.out.println("Notifikasi isCek DlgSatuSehatKYC: " + e.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Memuat data pasien berdasarkan No. Rekam Medis
     */
    public void isPasien(String noRkmMedis) {
        if (noRkmMedis == null || noRkmMedis.trim().isEmpty()) {
            return;
        }
        TNoRM.setText(noRkmMedis.trim());
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Connection conn = koneksiDB.condb();
            PreparedStatement ps = conn.prepareStatement(
                "SELECT no_rkm_medis, nm_pasien, IFNULL(no_ktp,'') as no_ktp_pasien, " +
                "       jk, tgl_lahir, IFNULL(no_tlp,'') as no_tlp " +
                "FROM pasien WHERE no_rkm_medis = ?"
            );
            ps.setString(1, noRkmMedis.trim());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                TPasien.setText(rs.getString("nm_pasien"));
                TNoKTPPasien.setText(rs.getString("no_ktp_pasien"));
                TJK.setText(rs.getString("jk"));
                TTglLahir.setText(rs.getString("tgl_lahir"));
                TNoTlp.setText(rs.getString("no_tlp"));
            }
            rs.close();
            ps.close();
        } catch (Exception e) {
            System.out.println("Notifikasi isPasien DlgSatuSehatKYC: " + e.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Set data pasien langsung dari pemanggil (misal dari SatuSehatSSRMEView)
     */
    public void setPasien(String noRawat, String noRkmMedis, String nmPasien, String noKtp, String jk, String tglLahir, String noTlp) {
        if (noRawat != null) TNoRw.setText(noRawat);
        if (noRkmMedis != null) TNoRM.setText(noRkmMedis);
        if (nmPasien != null) TPasien.setText(nmPasien);
        if (noKtp != null) TNoKTPPasien.setText(noKtp);
        if (jk != null) TJK.setText(jk);
        if (tglLahir != null) TTglLahir.setText(tglLahir);
        if (noTlp != null) TNoTlp.setText(noTlp);
    }

    /**
     * Handler Tombol: Generate URL KYC
     */
    private void btnGenerateActionPerformed() {
        if (TNoKTPPasien.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "NIK Pasien belum diisi. Pastikan data pasien sudah dipilih!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TNoKTPPasien.requestFocus();
            return;
        }
        if (TAgentNIK.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "NIK Petugas Validator (Agent) belum diisi. Masukkan NIK petugas yang berwenang!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TAgentNIK.requestFocus();
            return;
        }
        if (TAgentName.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama Petugas Validator (Agent) belum diisi!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TAgentName.requestFocus();
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        BtnGenerate.setEnabled(false);
        try {
            Map<String, Object> res = kycService.generateUrl(
                TAgentName.getText().trim(),
                TAgentNIK.getText().trim(),
                TNoRw.getText().trim(),
                TNoRM.getText().trim(),
                TPasien.getText().trim(),
                TNoKTPPasien.getText().trim(),
                TJK.getText().trim(),
                TTglLahir.getText().trim(),
                TNoTlp.getText().trim(),
                akses.getkode()
            );

            boolean success = (boolean) res.getOrDefault("success", false);
            String message = (String) res.getOrDefault("message", "");
            currentUrl = (String) res.getOrDefault("url", "");
            currentToken = (String) res.getOrDefault("token", "");
            currentIdKyc = (long) res.getOrDefault("id_kyc", 0L);

            TValidationUrl.setText(currentUrl);
            TTokenKyc.setText(currentToken);

            if (success && !currentUrl.isEmpty()) {
                lblStatusBadge.setText("STATUS: URL BERHASIL DIBUAT");
                lblStatusBadge.setForeground(new Color(0, 130, 0));

                // Render QR Code
                renderQrCode(currentUrl);

                BtnBukaBrowser.setEnabled(true);
                BtnSalin.setEnabled(true);
                BtnVerifikasiSelesai.setEnabled(true);

                // Tanya apakah ingin langsung membuka di browser
                int confirm = JOptionPane.showConfirmDialog(null, 
                    "URL Validasi KYC Pasien berhasil digenerate!\n\n" +
                    "Apakah Anda ingin langsung membuka halaman verifikasi SATUSEHAT di browser?",
                    "Sukses Generate KYC", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
                if (confirm == JOptionPane.YES_OPTION) {
                    bukaUrlDiBrowser(currentUrl);
                }
            } else {
                lblStatusBadge.setText("STATUS: GAGAL GENERATE");
                lblStatusBadge.setForeground(Color.RED);
                JOptionPane.showMessageDialog(null, "Gagal Generate URL KYC:\n" + message, "Kesalahan", JOptionPane.ERROR_MESSAGE);
            }

            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Terjadi kesalahan: " + e.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
        } finally {
            BtnGenerate.setEnabled(true);
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Handler Tombol: Buka di Browser
     */
    private void btnBukaBrowserActionPerformed() {
        if (currentUrl.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Belum ada URL Validasi yang tersedia.");
            return;
        }
        bukaUrlDiBrowser(currentUrl);
    }

    private void bukaUrlDiBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                JOptionPane.showMessageDialog(null, "Browser desktop tidak didukung secara otomatis.\nSilakan salin URL dan buka secara manual:\n" + url);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal membuka browser: " + e.getMessage());
        }
    }

    /**
     * Handler Tombol: Salin URL ke Clipboard
     */
    private void btnSalinActionPerformed() {
        if (currentUrl.isEmpty()) {
            return;
        }
        try {
            StringSelection selection = new StringSelection(currentUrl);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
            JOptionPane.showMessageDialog(null, "Tautan Validasi KYC berhasil disalin ke Clipboard!", "Informasi", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal menyalin: " + e.getMessage());
        }
    }

    /**
     * Handler Tombol: Request Challenge Code
     */
    private void btnChallengeActionPerformed() {
        if (TNoKTPPasien.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "NIK Pasien belum diisi!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TNoKTPPasien.requestFocus();
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        BtnChallenge.setEnabled(false);
        try {
            Map<String, Object> res = kycService.requestChallengeCode(
                TNoKTPPasien.getText().trim(),
                TNoRw.getText().trim(),
                TNoRM.getText().trim(),
                TPasien.getText().trim(),
                TAgentNIK.getText().trim(),
                TAgentName.getText().trim(),
                akses.getkode()
            );

            boolean success = (boolean) res.getOrDefault("success", false);
            String message = (String) res.getOrDefault("message", "");
            String code = (String) res.getOrDefault("challenge_code", "");

            TChallengeCode.setText(code);
            if (success) {
                JOptionPane.showMessageDialog(null, 
                    "Challenge Code berhasil dikirim ke aplikasi SATUSEHAT Mobile pasien!\n\nKode Verifikasi: " + code,
                    "Sukses", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(null, "Gagal request Challenge Code:\n" + message, "Kesalahan", JOptionPane.ERROR_MESSAGE);
            }
            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Kesalahan: " + e.getMessage());
        } finally {
            BtnChallenge.setEnabled(true);
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Handler Tombol: Tandai Terverifikasi
     */
    private void btnVerifikasiSelesaiActionPerformed() {
        if (currentIdKyc <= 0) {
            JOptionPane.showMessageDialog(null, "Pilih baris riwayat KYC yang ingin diupdate terlebih dahulu!");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(null, 
            "Apakah Anda yakin verifikasi KYC fisik pasien telah selesai dilakukan di portal SATUSEHAT?",
            "Konfirmasi Selesai", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            boolean ok = kycService.updateStatusKYC(currentIdKyc, "TERVERIFIKASI", "Verifikasi identitas pasien telah berhasil diselesaikan oleh petugas.");
            if (ok) {
                lblStatusBadge.setText("STATUS: TERVERIFIKASI");
                lblStatusBadge.setForeground(new Color(0, 150, 0));
                JOptionPane.showMessageDialog(null, "Status KYC Pasien berhasil diperbarui menjadi TERVERIFIKASI!", "Informasi", JOptionPane.INFORMATION_MESSAGE);
                tampil();
            } else {
                JOptionPane.showMessageDialog(null, "Gagal memperbarui status di database.");
            }
        }
    }

    private void renderQrCode(String text) {
        try {
            BufferedImage qr = qrRenderer.render(text, 250);
            lblQrCode.setIcon(new ImageIcon(qr));
            lblQrCode.setText("");
        } catch (Exception e) {
            lblQrCode.setIcon(null);
            lblQrCode.setText("Gagal render QR: " + e.getMessage());
        }
    }

    /**
     * Menampilkan riwayat transaksi KYC ke tabel
     */
    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            Connection conn = koneksiDB.condb();
            String sql = "SELECT id_kyc, tanggal, no_rawat, no_rkm_medis, nm_pasien, no_ktp_pasien, " +
                "       jk, IFNULL(tgl_lahir,'') as tgl_lahir, no_tlp, agent_nik, agent_name, status, " +
                "       token, challenge_code, validation_url, keterangan " +
                "FROM satu_sehat_kyc " +
                "WHERE tanggal BETWEEN ? AND ? ";

            String keyword = TCari.getText().trim();
            if (!keyword.isEmpty()) {
                sql += "AND (no_rawat LIKE ? OR no_rkm_medis LIKE ? OR nm_pasien LIKE ? OR no_ktp_pasien LIKE ? OR agent_name LIKE ? OR status LIKE ?) ";
            }
            sql += "ORDER BY tanggal DESC LIMIT 200";

            PreparedStatement ps = conn.prepareStatement(sql);
            String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00";
            String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59";
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);

            if (!keyword.isEmpty()) {
                String kw = "%" + keyword + "%";
                ps.setString(3, kw);
                ps.setString(4, kw);
                ps.setString(5, kw);
                ps.setString(6, kw);
                ps.setString(7, kw);
                ps.setString(8, kw);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getLong("id_kyc"),
                    rs.getString("tanggal"),
                    rs.getString("no_rawat"),
                    rs.getString("no_rkm_medis"),
                    rs.getString("nm_pasien"),
                    rs.getString("no_ktp_pasien"),
                    rs.getString("jk"),
                    rs.getString("tgl_lahir"),
                    rs.getString("no_tlp"),
                    rs.getString("agent_nik"),
                    rs.getString("agent_name"),
                    rs.getString("status"),
                    rs.getString("token"),
                    rs.getString("challenge_code"),
                    rs.getString("validation_url"),
                    rs.getString("keterangan")
                });
            }
            rs.close();
            ps.close();
            LCount.setText("Record : " + tabMode.getRowCount());
        } catch (Exception e) {
            System.out.println("Notifikasi tampil DlgSatuSehatKYC: " + e.getMessage());
        }
    }

    private void pilihTabel() {
        int row = tbKYC.getSelectedRow();
        if (row != -1) {
            currentIdKyc = Long.parseLong(tbKYC.getValueAt(row, 0).toString());
            TNoRw.setText(tbKYC.getValueAt(row, 2).toString());
            TNoRM.setText(tbKYC.getValueAt(row, 3).toString());
            TPasien.setText(tbKYC.getValueAt(row, 4).toString());
            TNoKTPPasien.setText(tbKYC.getValueAt(row, 5).toString());
            TJK.setText(tbKYC.getValueAt(row, 6).toString());
            TTglLahir.setText(tbKYC.getValueAt(row, 7).toString());
            TNoTlp.setText(tbKYC.getValueAt(row, 8).toString());
            TAgentNIK.setText(tbKYC.getValueAt(row, 9).toString());
            TAgentName.setText(tbKYC.getValueAt(row, 10).toString());

            String status = tbKYC.getValueAt(row, 11).toString();
            lblStatusBadge.setText("STATUS: " + status);
            if ("TERVERIFIKASI".equalsIgnoreCase(status)) {
                lblStatusBadge.setForeground(new Color(0, 150, 0));
            } else if ("GAGAL".equalsIgnoreCase(status)) {
                lblStatusBadge.setForeground(Color.RED);
            } else {
                lblStatusBadge.setForeground(new Color(180, 100, 0));
            }

            currentToken = tbKYC.getValueAt(row, 12).toString();
            TTokenKyc.setText(currentToken);

            String chCode = tbKYC.getValueAt(row, 13).toString();
            TChallengeCode.setText(chCode);

            currentUrl = tbKYC.getValueAt(row, 14).toString();
            TValidationUrl.setText(currentUrl);

            if (!currentUrl.isEmpty()) {
                renderQrCode(currentUrl);
                BtnBukaBrowser.setEnabled(true);
                BtnSalin.setEnabled(true);
                BtnVerifikasiSelesai.setEnabled(true);
            } else {
                lblQrCode.setIcon(null);
                lblQrCode.setText("URL tidak tersedia.");
                BtnBukaBrowser.setEnabled(false);
                BtnSalin.setEnabled(false);
                BtnVerifikasiSelesai.setEnabled(false);
            }
        }
    }
}
