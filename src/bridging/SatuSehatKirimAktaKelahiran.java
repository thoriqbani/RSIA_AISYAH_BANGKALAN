package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.LogSatuSehat;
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
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import laporan.DlgUploadBerkasDigital;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import simrskhanza.DlgCariPasien;
import simrskhanza.DlgCariReg;
import widget.Button;
import widget.CekBox;
import widget.InternalFrame;
import widget.Label;
import widget.PanelBiasa;
import widget.ScrollPane;
import widget.Table;
import widget.TextBox;
import widget.Tanggal;
import widget.panelisi;

/**
 * Form Bridging Pelaporan Data Kelahiran & Permohonan Akta Kelahiran SIAK - SATUSEHAT
 * Standar Tampilan & Layout SIMRS Khanza Custom RSIA Esto Ebhu
 */
public final class SatuSehatKirimAktaKelahiran extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private ApiSatuSehat api = new ApiSatuSehat();
    private SatuSehatDataKelahiranHelper helperKelahiran = new SatuSehatDataKelahiranHelper();
    private ObjectMapper mapper = new ObjectMapper();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private String lastApiError = "";

    // Komponen GUI Khas Khanza
    private InternalFrame internalFrame1;
    private ScrollPane Scroll, scrollInput;
    private Table tbAkta;
    private JPanel PanelInput, jPanel3;
    private CekBox ChkInput;
    private PanelBiasa FormInput;
    private panelisi panelGlass8, panelGlass9;

    // Komponen Input
    private TextBox TNoRw, TNoRMBayi, TNmBayi, TTglLahirBayi, TJKBayi;
    private Button BtnCariRawat, BtnCariPasien, BtnCariIbu;
    private DlgCariReg dlgReg;
    private DlgCariPasien dlgPasienBayi, dlgPasienIbu;
    private TextBox TNoKK;
    private Tanggal DTPKawin;
    private TextBox TNikIbu, TNmIbu, THpIbu, TEmailIbu;
    private TextBox TNikAyah, TNmAyah, THpAyah;
    private Tanggal DTPLahirAyah;
    private TextBox TNikPelapor, TNmPelapor, THpPelapor, TEmailPelapor;
    private Tanggal DTPLahirPelapor;
    private TextBox TNikSaksi, TNmSaksi;
    private Tanggal DTPLahirSaksi;
    private TextBox TDokBukuNikah, TDokSuratLahir, TDokSuratKuasa;
    private Button BtnBrowseBukuNikah, BtnBrowseSuratLahir, BtnBrowseSuratKuasa;
    private Button BtnPreviewBukuNikah, BtnPreviewSuratLahir, BtnPreviewSuratKuasa;
    private TextBox TStatus, TTaskId, TNoTransaksi, TCatatan, TCari;
    private Tanggal DTPCari1, DTPCari2;
    private Button BtnSimpan, BtnKirim, BtnProgres, BtnBatal, BtnHapus, BtnCari, BtnAll, BtnKeluar;
    private Label LCount;

    public SatuSehatKirimAktaKelahiran(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        dlgReg = new DlgCariReg(null, false);
        dlgPasienBayi = new DlgCariPasien(null, false);
        dlgPasienIbu = new DlgCariPasien(null, false);

        // Listener dialog pencarian registrasi periksa bayi (DlgCariReg)
        dlgReg.getTable().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
                    dlgReg.dispose();
                }
            }
        });
        dlgReg.getTable().addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    dlgReg.dispose();
                }
            }
        });
        dlgReg.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1) {
                    int row = dlgReg.getTable().getSelectedRow();
                    String noRawat = dlgReg.getTable().getValueAt(row, 1).toString();
                    String noRM = dlgReg.getTable().getValueAt(row, 6).toString();
                    String nmBayi = dlgReg.getTable().getValueAt(row, 7).toString();
                    TNoRw.setText(noRawat);
                    TNoRMBayi.setText(noRM);
                    TNmBayi.setText(nmBayi);
                    setPasien(noRawat);
                }
                TNoRw.requestFocus();
            }
        });

        // Listener dialog pencarian master data pasien bayi (DlgCariPasien)
        dlgPasienBayi.getTable().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (dlgPasienBayi.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
                    dlgPasienBayi.dispose();
                }
            }
        });
        dlgPasienBayi.getTable().addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    dlgPasienBayi.dispose();
                }
            }
        });
        dlgPasienBayi.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                if (dlgPasienBayi.getTable().getSelectedRow() != -1) {
                    int row = dlgPasienBayi.getTable().getSelectedRow();
                    String noRM = dlgPasienBayi.getTable().getValueAt(row, 0).toString();
                    String nmBayi = dlgPasienBayi.getTable().getValueAt(row, 1).toString();
                    TNoRMBayi.setText(noRM);
                    TNmBayi.setText(nmBayi);
                    setPasien(noRM);
                }
                TNoRMBayi.requestFocus();
            }
        });

        // Listener dialog pencarian master data pasien ibu bayi (DlgCariPasien)
        dlgPasienIbu.getTable().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (dlgPasienIbu.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
                    dlgPasienIbu.dispose();
                }
            }
        });
        dlgPasienIbu.getTable().addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    dlgPasienIbu.dispose();
                }
            }
        });
        dlgPasienIbu.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                if (dlgPasienIbu.getTable().getSelectedRow() != -1) {
                    int row = dlgPasienIbu.getTable().getSelectedRow();
                    String noRM = dlgPasienIbu.getTable().getValueAt(row, 0).toString();
                    String nmIbu = dlgPasienIbu.getTable().getValueAt(row, 1).toString();
                    Object nikObj = dlgPasienIbu.getTable().getValueAt(row, 2);
                    String nikIbu = (nikObj != null && !nikObj.toString().trim().equals("-")) ? nikObj.toString().trim() : "";
                    TNmIbu.setText(nmIbu);
                    if (!nikIbu.isEmpty()) {
                        TNikIbu.setText(nikIbu);
                    }
                    setIbu(noRM);
                }
                TNmIbu.requestFocus();
            }
        });

        tabMode = new DefaultTableModel(null, new String[]{
            "No. Rawat", "No. RM Bayi", "Nama Bayi", "JK", "Tgl Lahir",
            "No. KK", "NIK Ibu", "Nama Ibu", "NIK Ayah", "Nama Ayah",
            "Status", "Task ID", "No. Transaksi SIAK", "Tgl Kirim"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tbAkta.setModel(tabMode);
        tbAkta.setPreferredScrollableViewportSize(new Dimension(800, 300));
        tbAkta.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {110, 80, 150, 35, 80, 120, 120, 150, 120, 150, 80, 180, 150, 120};
        for (int i = 0; i < w.length; i++) {
            if (i < tbAkta.getColumnModel().getColumnCount()) {
                tbAkta.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
            }
        }
        tbAkta.setDefaultRenderer(Object.class, new WarnaTable());

        tbAkta.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent evt) {
                if (tbAkta.getSelectedRow() > -1) {
                    pilihTabel();
                }
            }
        });

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
    }

    private void initComponents() {
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1 = new InternalFrame();
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            new LineBorder(new Color(240, 245, 235)),
            "::[ Pengajuan Akta Kelahiran SIAK (Dukcapil) Lewat SATUSEHAT ]::",
            TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // ── 1. PANEL INPUT (COLLAPSIBLE KHAS KHANZA) ───────────────────────────
        PanelInput = new JPanel();
        PanelInput.setOpaque(false);
        PanelInput.setPreferredSize(new Dimension(1000, 265));
        PanelInput.setLayout(new BorderLayout(1, 1));

        scrollInput = new ScrollPane();
        scrollInput.setBorder(null);

        FormInput = new PanelBiasa();
        FormInput.setLayout(null);
        FormInput.setPreferredSize(new Dimension(1000, 235));

        // ── KOLOM KIRI (DATA BAYI & ORANG TUA) ──
        Label l1 = new Label(); l1.setText("No. Rawat :"); l1.setBounds(0, 10, 75, 23); FormInput.add(l1);
        TNoRw = new TextBox(); TNoRw.setBounds(78, 10, 108, 23); FormInput.add(TNoRw);
        TNoRw.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER && !TNoRw.getText().trim().isEmpty()) {
                    setPasien(TNoRw.getText().trim());
                }
            }
        });
        TNoRw.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) BtnCariRawat.doClick();
            }
        });

        BtnCariRawat = new Button();
        BtnCariRawat.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnCariRawat.setMnemonic('1');
        BtnCariRawat.setToolTipText("Alt+1: Cari Registrasi Periksa / No. Rawat Bayi");
        BtnCariRawat.setBounds(189, 10, 28, 23);
        BtnCariRawat.addActionListener(e -> {
            dlgReg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            dlgReg.setLocationRelativeTo(internalFrame1);
            dlgReg.setVisible(true);
        });
        FormInput.add(BtnCariRawat);

        Label l2 = new Label(); l2.setText("No. RM :"); l2.setBounds(219, 10, 48, 23); FormInput.add(l2);
        TNoRMBayi = new TextBox(); TNoRMBayi.setBounds(269, 10, 62, 23); FormInput.add(TNoRMBayi);
        TNoRMBayi.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER && !TNoRMBayi.getText().trim().isEmpty()) {
                    setPasien(TNoRMBayi.getText().trim());
                }
            }
        });
        TNoRMBayi.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) BtnCariPasien.doClick();
            }
        });

        BtnCariPasien = new Button();
        BtnCariPasien.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnCariPasien.setMnemonic('2');
        BtnCariPasien.setToolTipText("Alt+2: Cari Master Data Pasien Bayi");
        BtnCariPasien.setBounds(334, 10, 28, 23);
        BtnCariPasien.addActionListener(e -> {
            dlgPasienBayi.emptTeks();
            dlgPasienBayi.isCek();
            dlgPasienBayi.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            dlgPasienBayi.setLocationRelativeTo(internalFrame1);
            dlgPasienBayi.setVisible(true);
        });
        FormInput.add(BtnCariPasien);

        Label l3 = new Label(); l3.setText("Nama :"); l3.setBounds(364, 10, 42, 23); FormInput.add(l3);
        TNmBayi = new TextBox(); TNmBayi.setEditable(false); TNmBayi.setBounds(408, 10, 105, 23); FormInput.add(TNmBayi);

        Label l4 = new Label(); l4.setText("JK :"); l4.setBounds(515, 10, 25, 23); FormInput.add(l4);
        TJKBayi = new TextBox(); TJKBayi.setEditable(false); TJKBayi.setBounds(545, 10, 30, 23); FormInput.add(TJKBayi);

        // Baris 2 Kiri: No KK, Tgl Kawin, Tgl Lahir
        Label l6 = new Label(); l6.setText("No. KK :"); l6.setBounds(0, 38, 80, 23); FormInput.add(l6);
        TNoKK = new TextBox(); TNoKK.setBounds(85, 38, 140, 23); FormInput.add(TNoKK);

        Label l7 = new Label(); l7.setText("Tgl Kawin :"); l7.setBounds(225, 38, 65, 23); FormInput.add(l7);
        DTPKawin = new Tanggal(); DTPKawin.setDisplayFormat("dd-MM-yyyy"); DTPKawin.setDate(new Date()); DTPKawin.setBounds(295, 38, 95, 23); FormInput.add(DTPKawin);

        Label l5 = new Label(); l5.setText("Tgl Lahir :"); l5.setBounds(390, 38, 60, 23); FormInput.add(l5);
        TTglLahirBayi = new TextBox(); TTglLahirBayi.setEditable(false); TTglLahirBayi.setBounds(455, 38, 120, 23); FormInput.add(TTglLahirBayi);

        // Baris 3 Kiri: NIK & Nama Ibu
        Label l8 = new Label(); l8.setText("NIK Ibu :"); l8.setBounds(0, 66, 80, 23); FormInput.add(l8);
        TNikIbu = new TextBox(); TNikIbu.setBounds(85, 66, 135, 23); FormInput.add(TNikIbu);
        TNikIbu.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER && !TNikIbu.getText().trim().isEmpty()) {
                    setIbu(TNikIbu.getText().trim());
                }
            }
        });

        Label l9 = new Label(); l9.setText("Nama Ibu :"); l9.setBounds(222, 66, 68, 23); FormInput.add(l9);
        TNmIbu = new TextBox(); TNmIbu.setBounds(292, 66, 250, 23); FormInput.add(TNmIbu);
        TNmIbu.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) BtnCariIbu.doClick();
            }
        });

        BtnCariIbu = new Button();
        BtnCariIbu.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnCariIbu.setMnemonic('3');
        BtnCariIbu.setToolTipText("Alt+3: Cari Data Pasien Ibu Bayi");
        BtnCariIbu.setBounds(545, 66, 28, 23);
        BtnCariIbu.addActionListener(e -> {
            dlgPasienIbu.emptTeks();
            dlgPasienIbu.isCek();
            dlgPasienIbu.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            dlgPasienIbu.setLocationRelativeTo(internalFrame1);
            dlgPasienIbu.setVisible(true);
        });
        FormInput.add(BtnCariIbu);

        // Baris 4 Kiri: No HP & Email Ibu
        Label l10 = new Label(); l10.setText("No HP Ibu :"); l10.setBounds(0, 94, 80, 23); FormInput.add(l10);
        THpIbu = new TextBox(); THpIbu.setBounds(85, 94, 140, 23); FormInput.add(THpIbu);

        Label l11 = new Label(); l11.setText("Email Ibu :"); l11.setBounds(225, 94, 65, 23); FormInput.add(l11);
        TEmailIbu = new TextBox(); TEmailIbu.setBounds(295, 94, 280, 23); FormInput.add(TEmailIbu);

        // Baris 5 Kiri: NIK & Nama Ayah
        Label l12 = new Label(); l12.setText("NIK Ayah :"); l12.setBounds(0, 122, 80, 23); FormInput.add(l12);
        TNikAyah = new TextBox(); TNikAyah.setBounds(85, 122, 140, 23); FormInput.add(TNikAyah);

        Label l13 = new Label(); l13.setText("Nama Ayah :"); l13.setBounds(225, 122, 70, 23); FormInput.add(l13);
        TNmAyah = new TextBox(); TNmAyah.setBounds(300, 122, 275, 23); FormInput.add(TNmAyah);

        // Baris 6 Kiri: Tgl Lahir & No HP Ayah
        Label l14 = new Label(); l14.setText("Tgl Lahir Ayah :"); l14.setBounds(0, 150, 85, 23); FormInput.add(l14);
        DTPLahirAyah = new Tanggal(); DTPLahirAyah.setDisplayFormat("dd-MM-yyyy"); DTPLahirAyah.setBounds(90, 150, 95, 23); FormInput.add(DTPLahirAyah);

        Label l15 = new Label(); l15.setText("No HP Ayah :"); l15.setBounds(190, 150, 75, 23); FormInput.add(l15);
        THpAyah = new TextBox(); THpAyah.setBounds(270, 150, 130, 23); FormInput.add(THpAyah);

        // ── KOLOM KANAN (PELAPOR, SAKSI, DOKUMEN & SIAK STATUS) ──
        // Baris 1 Kanan: NIK & Nama Pelapor
        Label l16 = new Label(); l16.setText("NIK Pelapor :"); l16.setBounds(585, 10, 85, 23); FormInput.add(l16);
        TNikPelapor = new TextBox(); TNikPelapor.setBounds(675, 10, 135, 23); FormInput.add(TNikPelapor);

        Label l17 = new Label(); l17.setText("Nama Pelapor :"); l17.setBounds(810, 10, 85, 23); FormInput.add(l17);
        TNmPelapor = new TextBox(); TNmPelapor.setBounds(900, 10, 155, 23); FormInput.add(TNmPelapor);

        // Baris 2 Kanan: Tgl Lahir & HP Pelapor
        Label l18 = new Label(); l18.setText("Tgl Lahir Pelapor :"); l18.setBounds(580, 38, 95, 23); FormInput.add(l18);
        DTPLahirPelapor = new Tanggal(); DTPLahirPelapor.setDisplayFormat("dd-MM-yyyy"); DTPLahirPelapor.setBounds(680, 38, 95, 23); FormInput.add(DTPLahirPelapor);

        Label l19 = new Label(); l19.setText("HP Pelapor :"); l19.setBounds(780, 38, 70, 23); FormInput.add(l19);
        THpPelapor = new TextBox(); THpPelapor.setBounds(855, 38, 200, 23); FormInput.add(THpPelapor);
        TEmailPelapor = new TextBox();

        // Baris 3 Kanan: NIK & Nama Saksi
        Label l20 = new Label(); l20.setText("NIK Saksi :"); l20.setBounds(585, 66, 85, 23); FormInput.add(l20);
        TNikSaksi = new TextBox(); TNikSaksi.setBounds(675, 66, 135, 23); FormInput.add(TNikSaksi);

        Label l21 = new Label(); l21.setText("Nama Saksi :"); l21.setBounds(810, 66, 85, 23); FormInput.add(l21);
        TNmSaksi = new TextBox(); TNmSaksi.setBounds(900, 66, 155, 23); FormInput.add(TNmSaksi);

        // Baris 4 Kanan: Tgl Lahir Saksi & Status SIAK
        Label l22 = new Label(); l22.setText("Tgl Lahir Saksi :"); l22.setBounds(580, 94, 95, 23); FormInput.add(l22);
        DTPLahirSaksi = new Tanggal(); DTPLahirSaksi.setDisplayFormat("dd-MM-yyyy"); DTPLahirSaksi.setBounds(680, 94, 95, 23); FormInput.add(DTPLahirSaksi);

        Label lStatus = new Label(); lStatus.setText("Status SIAK :"); lStatus.setBounds(785, 94, 70, 23); FormInput.add(lStatus);
        TStatus = new TextBox(); TStatus.setEditable(false); TStatus.setText("Draft"); TStatus.setFont(new Font("Tahoma", Font.BOLD, 11)); TStatus.setBounds(860, 94, 85, 23); FormInput.add(TStatus);

        Label lTrx = new Label(); lTrx.setText("No. Trx :"); lTrx.setBounds(945, 94, 45, 23); FormInput.add(lTrx);
        TNoTransaksi = new TextBox(); TNoTransaksi.setEditable(false); TNoTransaksi.setBounds(995, 94, 60, 23); FormInput.add(TNoTransaksi);

        // Baris 5 Kanan: Berkas Buku Nikah
        Label l23 = new Label(); l23.setText("Buku Nikah :"); l23.setBounds(585, 122, 85, 23); FormInput.add(l23);
        TDokBukuNikah = new TextBox(); TDokBukuNikah.setBounds(675, 122, 310, 23); FormInput.add(TDokBukuNikah);
        BtnBrowseBukuNikah = new Button(); BtnBrowseBukuNikah.setText("..."); BtnBrowseBukuNikah.setBounds(990, 122, 30, 23);
        BtnBrowseBukuNikah.setToolTipText("Pilih Berkas Buku Nikah");
        BtnBrowseBukuNikah.addActionListener(e -> pilihBerkas(TDokBukuNikah)); FormInput.add(BtnBrowseBukuNikah);
        BtnPreviewBukuNikah = new Button(); BtnPreviewBukuNikah.setIcon(new ImageIcon(getClass().getResource("/picture/preview-16x16.png")));
        BtnPreviewBukuNikah.setBounds(1025, 122, 30, 23); BtnPreviewBukuNikah.setToolTipText("Pratinjau Berkas Buku Nikah");
        BtnPreviewBukuNikah.addActionListener(e -> previewBerkas(TDokBukuNikah, "Buku Nikah")); FormInput.add(BtnPreviewBukuNikah);

        // Baris 6 Kanan: Berkas SKL
        Label l24 = new Label(); l24.setText("Surat Lahir :"); l24.setBounds(585, 150, 85, 23); FormInput.add(l24);
        TDokSuratLahir = new TextBox(); TDokSuratLahir.setBounds(675, 150, 310, 23); FormInput.add(TDokSuratLahir);
        BtnBrowseSuratLahir = new Button(); BtnBrowseSuratLahir.setText("..."); BtnBrowseSuratLahir.setBounds(990, 150, 30, 23);
        BtnBrowseSuratLahir.setToolTipText("Pilih Berkas Surat Lahir");
        BtnBrowseSuratLahir.addActionListener(e -> pilihBerkas(TDokSuratLahir)); FormInput.add(BtnBrowseSuratLahir);
        BtnPreviewSuratLahir = new Button(); BtnPreviewSuratLahir.setIcon(new ImageIcon(getClass().getResource("/picture/preview-16x16.png")));
        BtnPreviewSuratLahir.setBounds(1025, 150, 30, 23); BtnPreviewSuratLahir.setToolTipText("Pratinjau Berkas Surat Lahir");
        BtnPreviewSuratLahir.addActionListener(e -> previewBerkas(TDokSuratLahir, "Surat Lahir")); FormInput.add(BtnPreviewSuratLahir);

        // ── BARIS MELINTANG PENUH DI BAWAH ──
        // Baris 7: Surat Kuasa & Task ID
        Label l25 = new Label(); l25.setText("Surat Kuasa :"); l25.setBounds(0, 178, 80, 23); FormInput.add(l25);
        TDokSuratKuasa = new TextBox(); TDokSuratKuasa.setBounds(85, 178, 350, 23); FormInput.add(TDokSuratKuasa);
        BtnBrowseSuratKuasa = new Button(); BtnBrowseSuratKuasa.setText("..."); BtnBrowseSuratKuasa.setBounds(440, 178, 30, 23);
        BtnBrowseSuratKuasa.setToolTipText("Pilih Berkas Surat Kuasa");
        BtnBrowseSuratKuasa.addActionListener(e -> pilihBerkas(TDokSuratKuasa)); FormInput.add(BtnBrowseSuratKuasa);
        BtnPreviewSuratKuasa = new Button(); BtnPreviewSuratKuasa.setIcon(new ImageIcon(getClass().getResource("/picture/preview-16x16.png")));
        BtnPreviewSuratKuasa.setBounds(475, 178, 30, 23); BtnPreviewSuratKuasa.setToolTipText("Pratinjau Berkas Surat Kuasa");
        BtnPreviewSuratKuasa.addActionListener(e -> previewBerkas(TDokSuratKuasa, "Surat Kuasa")); FormInput.add(BtnPreviewSuratKuasa);

        Label lTask = new Label(); lTask.setText("Task ID SATUSEHAT :"); lTask.setBounds(550, 178, 120, 23); FormInput.add(lTask);
        TTaskId = new TextBox(); TTaskId.setEditable(false); TTaskId.setBounds(675, 178, 380, 23); FormInput.add(TTaskId);

        // Baris 8: Catatan / Keterangan
        Label l26 = new Label(); l26.setText("Catatan :"); l26.setBounds(0, 206, 80, 23); FormInput.add(l26);
        TCatatan = new TextBox(); TCatatan.setBounds(85, 206, 970, 23); FormInput.add(TCatatan);

        scrollInput.setViewportView(FormInput);
        PanelInput.add(scrollInput, BorderLayout.CENTER);

        ChkInput = new CekBox();
        ChkInput.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setMnemonic('I');
        ChkInput.setText(".: Input Data");
        ChkInput.setToolTipText("Alt+I");
        ChkInput.setBorderPainted(true);
        ChkInput.setBorderPaintedFlat(true);
        ChkInput.setFocusable(false);
        ChkInput.setHorizontalAlignment(SwingConstants.LEFT);
        ChkInput.setHorizontalTextPosition(SwingConstants.RIGHT);
        ChkInput.setSelected(true);
        ChkInput.setPreferredSize(new Dimension(100, 20));
        ChkInput.addActionListener(e -> isForm());
        PanelInput.add(ChkInput, BorderLayout.PAGE_END);

        internalFrame1.add(PanelInput, BorderLayout.PAGE_START);

        // ── 2. TABEL DAFTAR PENGIRIMAN ─────────────────────────────────────────
        Scroll = new ScrollPane();
        Scroll.setOpaque(true);
        tbAkta = new Table();
        Scroll.setViewportView(tbAkta);
        internalFrame1.add(Scroll, BorderLayout.CENTER);

        // ── 3. PANEL BAWAH: CARI & TOOLBAR BUTTON KHANZA ───────────────────────
        jPanel3 = new JPanel();
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new Dimension(44, 90));
        jPanel3.setLayout(new BorderLayout(1, 1));

        // Baris Pencarian
        panelGlass9 = new panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        Label lCari1 = new Label(); lCari1.setText("Tgl. Registrasi :"); lCari1.setPreferredSize(new Dimension(90, 23)); panelGlass9.add(lCari1);
        DTPCari1 = new Tanggal(); DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setDate(new Date()); DTPCari1.setPreferredSize(new Dimension(95, 23)); panelGlass9.add(DTPCari1);

        Label lCari2 = new Label(); lCari2.setHorizontalAlignment(SwingConstants.CENTER); lCari2.setText("s.d."); lCari2.setPreferredSize(new Dimension(24, 23)); panelGlass9.add(lCari2);
        DTPCari2 = new Tanggal(); DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setDate(new Date()); DTPCari2.setPreferredSize(new Dimension(95, 23)); panelGlass9.add(DTPCari2);

        Label lCari3 = new Label(); lCari3.setText("Key Word :"); lCari3.setPreferredSize(new Dimension(65, 23)); panelGlass9.add(lCari3);
        TCari = new TextBox(); TCari.setPreferredSize(new Dimension(200, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) tampil();
            }
        });
        panelGlass9.add(TCari);

        BtnCari = new Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('2');
        BtnCari.setText("Cari");
        BtnCari.setToolTipText("Alt+2");
        BtnCari.setPreferredSize(new Dimension(75, 23));
        BtnCari.addActionListener(e -> tampil());
        panelGlass9.add(BtnCari);

        Label lRecord = new Label(); lRecord.setText("Record :"); lRecord.setPreferredSize(new Dimension(50, 23)); panelGlass9.add(lRecord);
        LCount = new Label(); LCount.setHorizontalAlignment(SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new Dimension(50, 23)); panelGlass9.add(LCount);

        jPanel3.add(panelGlass9, BorderLayout.PAGE_START);

        // Baris Tombol Aksi Khas Khanza
        panelGlass8 = new panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 44));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 6));

        BtnSimpan = new Button();
        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setMnemonic('S');
        BtnSimpan.setText("Simpan");
        BtnSimpan.setToolTipText("Alt+S");
        BtnSimpan.setPreferredSize(new Dimension(100, 30));
        BtnSimpan.addActionListener(e -> simpanDraft());
        panelGlass8.add(BtnSimpan);

        BtnBatal = new Button();
        BtnBatal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Cancel-2-16x16.png")));
        BtnBatal.setMnemonic('B');
        BtnBatal.setText("Baru");
        BtnBatal.setToolTipText("Alt+B");
        BtnBatal.setPreferredSize(new Dimension(100, 30));
        BtnBatal.addActionListener(e -> emptTeks());
        panelGlass8.add(BtnBatal);

        BtnHapus = new Button();
        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setMnemonic('H');
        BtnHapus.setText("Hapus");
        BtnHapus.setToolTipText("Alt+H");
        BtnHapus.setPreferredSize(new Dimension(100, 30));
        BtnHapus.addActionListener(e -> hapus());
        panelGlass8.add(BtnHapus);

        BtnKirim = new Button();
        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim SIAK");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setPreferredSize(new Dimension(120, 30));
        BtnKirim.addActionListener(e -> kirimAktaKeSatuSehat());
        panelGlass8.add(BtnKirim);

        BtnProgres = new Button();
        BtnProgres.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/History.png")));
        BtnProgres.setMnemonic('P');
        BtnProgres.setText("Cek Status");
        BtnProgres.setToolTipText("Alt+P");
        BtnProgres.setPreferredSize(new Dimension(110, 30));
        BtnProgres.addActionListener(e -> cekProgresTask());
        panelGlass8.add(BtnProgres);

        BtnAll = new Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setPreferredSize(new Dimension(100, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); tampil(); });
        panelGlass8.add(BtnAll);

        BtnKeluar = new Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('L');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+L");
        BtnKeluar.setPreferredSize(new Dimension(100, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, BorderLayout.CENTER);
        internalFrame1.add(jPanel3, BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private void isForm() {
        if (ChkInput.isSelected()) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1000, 265));
            scrollInput.setVisible(true);
            ChkInput.setVisible(true);
        } else {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(1000, 20));
            scrollInput.setVisible(false);
            ChkInput.setVisible(true);
        }
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_encounter());
        if (dlgPasienBayi != null) dlgPasienBayi.isCek();
        if (dlgPasienIbu != null) dlgPasienIbu.isCek();
    }

    public void setPasien(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) return;
        try {
            String sql = "select rp.no_rawat, p.no_rkm_medis, p.nm_pasien, p.jk, p.tgl_lahir, " +
                         "ifnull(p.no_tlp, '') as no_tlp_bayi, " +
                         "ifnull(p.nm_ibu, '') as nm_ibu_p, ifnull(p.namakeluarga, '') as ayah_p, " +
                         "ifnull(pb.nama_ayah, '') as ayah_pb, " +
                         "ifnull(pb.no_skl, '') as no_skl, " +
                         "ifnull(bim.no_rkm_medis_ibu, '') as rm_ibu_map, ifnull(bim.nik_ibu, '') as nik_ibu_map, ifnull(bim.nama_ibu, '') as nm_ibu_map, " +
                         "ifnull(pbb.no_rkm_medis_ibu, '') as rm_ibu_pbb " +
                         "from reg_periksa rp " +
                         "inner join pasien p on p.no_rkm_medis = rp.no_rkm_medis " +
                         "left join pasien_bayi pb on pb.no_rkm_medis = rp.no_rkm_medis " +
                         "left join bayi_ibu_mapping bim on bim.no_rkm_medis_bayi = rp.no_rkm_medis " +
                         "left join penilaian_bayi_baru_lahir pbb on pbb.no_rawat = rp.no_rawat " +
                         "where rp.no_rawat = ? or rp.no_rkm_medis = ? or p.no_rkm_medis = ? " +
                         "order by (rp.no_rawat = ?) desc, rp.tgl_registrasi desc limit 1";
            PreparedStatement ps = koneksi.prepareStatement(sql);
            String kw = keyword.trim();
            ps.setString(1, kw);
            ps.setString(2, kw);
            ps.setString(3, kw);
            ps.setString(4, kw);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                TNoRw.setText(rs.getString("no_rawat"));
                TNoRMBayi.setText(rs.getString("no_rkm_medis"));
                TNmBayi.setText(rs.getString("nm_pasien"));
                TJKBayi.setText(rs.getString("jk"));
                TTglLahirBayi.setText(rs.getString("tgl_lahir"));

                String nikIbu = rs.getString("nik_ibu_map");
                String nmIbu = rs.getString("nm_ibu_map");
                if (nmIbu.isEmpty()) nmIbu = rs.getString("nm_ibu_p");

                String nmAyah = rs.getString("ayah_pb");
                if (nmAyah.isEmpty()) nmAyah = rs.getString("ayah_p");

                String rmIbu = rs.getString("rm_ibu_map");
                if (rmIbu.isEmpty()) rmIbu = rs.getString("rm_ibu_pbb");

                String noHpIbu = rs.getString("no_tlp_bayi");
                String emailIbu = "";

                // Jika no RM ibu belum terpetakan namun NIK ibu ada, cari no RM ibu di master pasien
                if (rmIbu.isEmpty() && !nikIbu.isEmpty()) {
                    rmIbu = Sequel.cariIsi("select no_rkm_medis from pasien where no_ktp=?", nikIbu);
                }

                // Ambil data detail Ibu dan Ayah dari master pasien ibu jika terpetakan
                if (!rmIbu.isEmpty()) {
                    try {
                        PreparedStatement psIbu = koneksi.prepareStatement(
                            "select no_rkm_medis, no_ktp, nm_pasien, no_tlp, email, namakeluarga, tgl_lahir from pasien where no_rkm_medis=?"
                        );
                        psIbu.setString(1, rmIbu);
                        ResultSet rsIbu = psIbu.executeQuery();
                        if (rsIbu.next()) {
                            if (nikIbu.isEmpty() && rsIbu.getString("no_ktp") != null) nikIbu = rsIbu.getString("no_ktp");
                            if (nmIbu.isEmpty() && rsIbu.getString("nm_pasien") != null) nmIbu = rsIbu.getString("nm_pasien");
                            if (rsIbu.getString("no_tlp") != null && !rsIbu.getString("no_tlp").trim().isEmpty()) {
                                noHpIbu = rsIbu.getString("no_tlp");
                            }
                            if (rsIbu.getString("email") != null) emailIbu = rsIbu.getString("email");
                            if (nmAyah.isEmpty() && rsIbu.getString("namakeluarga") != null) {
                                nmAyah = rsIbu.getString("namakeluarga");
                            }
                        }
                        rsIbu.close(); psIbu.close();
                    } catch (Exception exIbu) {
                        System.out.println("Error cari detail pasien ibu: " + exIbu);
                    }
                } else if (nikIbu.isEmpty() && !nmIbu.isEmpty()) {
                    // Coba cari data ibu berdasarkan nama ibu dari tabel pasien
                    try {
                        PreparedStatement psIbu = koneksi.prepareStatement(
                            "select no_rkm_medis, no_ktp, nm_pasien, no_tlp, email, namakeluarga, tgl_lahir from pasien where nm_pasien=? and jk='P' order by no_rkm_medis desc limit 1"
                        );
                        psIbu.setString(1, nmIbu);
                        ResultSet rsIbu = psIbu.executeQuery();
                        if (rsIbu.next()) {
                            if (nikIbu.isEmpty() && rsIbu.getString("no_ktp") != null) nikIbu = rsIbu.getString("no_ktp");
                            if (rsIbu.getString("no_tlp") != null && !rsIbu.getString("no_tlp").trim().isEmpty()) {
                                noHpIbu = rsIbu.getString("no_tlp");
                            }
                            if (rsIbu.getString("email") != null) emailIbu = rsIbu.getString("email");
                            if (nmAyah.isEmpty() && rsIbu.getString("namakeluarga") != null) {
                                nmAyah = rsIbu.getString("namakeluarga");
                            }
                        }
                        rsIbu.close(); psIbu.close();
                    } catch (Exception exIbu) {
                        System.out.println("Error cari nama ibu di pasien: " + exIbu);
                    }
                }

                TNikIbu.setText(nikIbu);
                TNmIbu.setText(nmIbu);
                THpIbu.setText(noHpIbu);
                TEmailIbu.setText(emailIbu);
                TNmAyah.setText(nmAyah);

                // Default pelapor otomatis diisi data Ibu (bisa disesuaikan petugas)
                if (TNikPelapor.getText().trim().isEmpty()) {
                    TNikPelapor.setText(nikIbu);
                    TNmPelapor.setText(nmIbu);
                    THpPelapor.setText(noHpIbu);
                    TEmailPelapor.setText(emailIbu);
                }

                // Muat jika sudah ada data tersimpan di satu_sehat_akta_kelahiran
                muatDataExisting(TNoRw.getText().trim());
            } else {
                // Fallback: jika pasien belum memiliki reg_periksa, tetap ambil data dasar dari tabel pasien
                PreparedStatement psPasien = koneksi.prepareStatement(
                    "select no_rkm_medis, nm_pasien, jk, tgl_lahir, " +
                    "ifnull(no_tlp,'') as no_tlp_bayi, ifnull(nm_ibu,'') as nm_ibu_p, ifnull(namakeluarga,'') as ayah_p " +
                    "from pasien where no_rkm_medis = ? or no_ktp = ? limit 1"
                );
                psPasien.setString(1, kw);
                psPasien.setString(2, kw);
                ResultSet rsPasien = psPasien.executeQuery();
                if (rsPasien.next()) {
                    TNoRw.setText("");
                    TNoRMBayi.setText(rsPasien.getString("no_rkm_medis"));
                    TNmBayi.setText(rsPasien.getString("nm_pasien"));
                    TJKBayi.setText(rsPasien.getString("jk"));
                    TTglLahirBayi.setText(rsPasien.getString("tgl_lahir"));
                    TNmIbu.setText(rsPasien.getString("nm_ibu_p"));
                    TNmAyah.setText(rsPasien.getString("ayah_p"));
                }
                rsPasien.close(); psPasien.close();
            }
            rs.close(); ps.close();
        } catch (Exception e) {
            System.out.println("Error setPasien: " + e);
        }
    }

    public void setIbu(String rmOrNikIbu) {
        if (rmOrNikIbu == null || rmOrNikIbu.trim().isEmpty()) return;
        try {
            PreparedStatement ps = koneksi.prepareStatement(
                "select no_rkm_medis, no_ktp, nm_pasien, no_tlp, email, namakeluarga, tgl_lahir " +
                "from pasien where no_rkm_medis = ? or no_ktp = ? limit 1"
            );
            String kw = rmOrNikIbu.trim();
            ps.setString(1, kw);
            ps.setString(2, kw);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String rmIbu = rs.getString("no_rkm_medis");
                String nikIbu = rs.getString("no_ktp") != null ? rs.getString("no_ktp") : "";
                String nmIbu = rs.getString("nm_pasien") != null ? rs.getString("nm_pasien") : "";
                String noHp = rs.getString("no_tlp") != null ? rs.getString("no_tlp") : "";
                String email = rs.getString("email") != null ? rs.getString("email") : "";
                String suami = rs.getString("namakeluarga") != null ? rs.getString("namakeluarga") : "";
                Date tglLahir = rs.getDate("tgl_lahir");

                String oldNikIbu = TNikIbu.getText().trim();
                if (!nikIbu.isEmpty()) TNikIbu.setText(nikIbu);
                if (!nmIbu.isEmpty()) TNmIbu.setText(nmIbu);
                if (!noHp.trim().isEmpty()) THpIbu.setText(noHp);
                if (!email.trim().isEmpty()) TEmailIbu.setText(email);
                if (TNmAyah.getText().trim().isEmpty() && !suami.trim().isEmpty()) TNmAyah.setText(suami);

                // Default pelapor jika sebelumnya kosong atau masih sama dengan NIK ibu lama
                if (TNikPelapor.getText().trim().isEmpty() || TNikPelapor.getText().trim().equals(oldNikIbu)) {
                    if (!nikIbu.isEmpty()) TNikPelapor.setText(nikIbu);
                    if (!nmIbu.isEmpty()) TNmPelapor.setText(nmIbu);
                    if (!noHp.trim().isEmpty()) THpPelapor.setText(noHp);
                    if (!email.trim().isEmpty()) TEmailPelapor.setText(email);
                    if (tglLahir != null) DTPLahirPelapor.setDate(tglLahir);
                }

                // Hubungkan ke bayi_ibu_mapping jika RM Bayi sudah terisi
                String rmBayi = TNoRMBayi.getText().trim();
                if (!rmBayi.isEmpty()) {
                    Sequel.queryu2tf(
                        "replace into bayi_ibu_mapping (no_rkm_medis_bayi, no_rkm_medis_ibu, nik_ibu, nama_ibu) values (?,?,?,?)",
                        4, new String[]{rmBayi, rmIbu, nikIbu, nmIbu}
                    );
                }
            }
            rs.close(); ps.close();
        } catch (Exception e) {
            System.out.println("Error setIbu: " + e);
        }
    }

    private void muatDataExisting(String noRawat) {
        try {
            PreparedStatement ps = koneksi.prepareStatement("select * from satu_sehat_akta_kelahiran where no_rawat=?");
            ps.setString(1, noRawat);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                TNoKK.setText(rs.getString("no_kk"));
                if (rs.getDate("tgl_perkawinan") != null) DTPKawin.setDate(rs.getDate("tgl_perkawinan"));
                TNikIbu.setText(rs.getString("nik_ibu"));
                TNmIbu.setText(rs.getString("nama_ibu"));
                THpIbu.setText(rs.getString("no_hp_ibu"));
                TEmailIbu.setText(rs.getString("email_ibu"));
                TNikAyah.setText(rs.getString("nik_ayah"));
                TNmAyah.setText(rs.getString("nama_ayah"));
                if (rs.getDate("tgl_lahir_ayah") != null) DTPLahirAyah.setDate(rs.getDate("tgl_lahir_ayah"));
                THpAyah.setText(rs.getString("no_hp_ayah"));
                TNikPelapor.setText(rs.getString("nik_pelapor"));
                TNmPelapor.setText(rs.getString("nama_pelapor"));
                if (rs.getDate("tgl_lahir_pelapor") != null) DTPLahirPelapor.setDate(rs.getDate("tgl_lahir_pelapor"));
                THpPelapor.setText(rs.getString("no_hp_pelapor"));
                TEmailPelapor.setText(rs.getString("email_pelapor"));
                TNikSaksi.setText(rs.getString("nik_saksi"));
                TNmSaksi.setText(rs.getString("nama_saksi"));
                if (rs.getDate("tgl_lahir_saksi") != null) DTPLahirSaksi.setDate(rs.getDate("tgl_lahir_saksi"));
                TDokBukuNikah.setText(rs.getString("dokumen_buku_nikah"));
                TDokSuratLahir.setText(rs.getString("dokumen_surat_lahir"));
                TDokSuratKuasa.setText(rs.getString("dokumen_surat_kuasa"));
                TTaskId.setText(rs.getString("task_id"));
                TNoTransaksi.setText(rs.getString("no_transaksi"));
                TStatus.setText(rs.getString("status"));
                TCatatan.setText(rs.getString("catatan"));
            }
            rs.close(); ps.close();
        } catch (Exception e) {
            System.out.println("Error muatDataExisting: " + e);
        }
    }

    private void pilihBerkas(TextBox targetField) {
        FileDialog dialog = new FileDialog(this, "Pilih Berkas (JPG, JPEG, PNG, PDF)", FileDialog.LOAD);
        dialog.setFile("*.jpg;*.jpeg;*.png;*.pdf");
        dialog.setVisible(true);
        File[] files = dialog.getFiles();
        if (files != null && files.length > 0) {
            File f = files[0];
            String nama = f.getName().toLowerCase();
            if (!(nama.endsWith(".jpg") || nama.endsWith(".jpeg") || nama.endsWith(".png") || nama.endsWith(".pdf"))) {
                JOptionPane.showMessageDialog(this,
                    "Format berkas tidak didukung. Hanya file JPG, JPEG, PNG, atau PDF yang diperbolehkan.",
                    "Format Tidak Didukung", JOptionPane.WARNING_MESSAGE);
                return;
            }
            targetField.setText(f.getAbsolutePath());
        }
    }

    private byte[] bacaBytesBerkas(String filePath) throws Exception {
        File file = new File(filePath);
        if (file.exists() && file.isFile()) {
            try (FileInputStream fis = new FileInputStream(file)) {
                return fis.readAllBytes();
            }
        }
        try (InputStream is = DlgUploadBerkasDigital.getFileStream(filePath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            if (is == null) {
                return new byte[0];
            }
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) != -1) {
                baos.write(buf, 0, len);
            }
            return baos.toByteArray();
        }
    }

    private void previewBerkas(TextBox sourceField, String judulDokumen) {
        String path = sourceField.getText().trim();
        if (path.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Berkas " + judulDokumen + " belum dipilih.", "Informasi", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        byte[] bytes;
        try {
            bytes = bacaBytesBerkas(path);
        } catch (Exception e) {
            setCursor(Cursor.getDefaultCursor());
            JOptionPane.showMessageDialog(this, "Gagal memuat berkas " + judulDokumen + ": " + e.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
            return;
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }

        if (bytes == null || bytes.length == 0) {
            JOptionPane.showMessageDialog(this, "Berkas kosong atau tidak ditemukan:\n" + path, "Berkas Tidak Ditemukan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String fileName = new File(path).getName();
        String lower = fileName.toLowerCase();
        boolean isPdf = lower.endsWith(".pdf");
        boolean isImg = lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".bmp") || lower.endsWith(".gif");

        if (!isPdf && !isImg) {
            JOptionPane.showMessageDialog(this, "Format berkas [" + fileName + "] tidak mendukung pratinjau langsung.", "Format Tidak Didukung", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlgPreview = new JDialog(this, "Pratinjau " + judulDokumen + " - " + fileName, true);
        dlgPreview.setSize(860, 680);
        dlgPreview.setLocationRelativeTo(this);
        dlgPreview.setLayout(new BorderLayout());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        toolbar.setBackground(new Color(245, 245, 245));
        toolbar.setBorder(new LineBorder(new Color(220, 220, 220)));

        JLabel lblView = new JLabel("", SwingConstants.CENTER);
        JScrollPane scrollPane = new JScrollPane(lblView);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(16);

        final PDDocument[] pdfDoc = { null };
        final PDFRenderer[] pdfRenderer = { null };
        final int[] totalPages = { 1 };
        final int[] currentPage = { 0 };
        final double[] zoomFactor = { 1.0 };
        final boolean[] fitWidth = { true };
        final BufferedImage[] currentImg = { null };

        JLabel lblPageInfo = new JLabel("Hal 1 / 1");
        JLabel lblZoomInfo = new JLabel("Fit");
        Button btnPrev = new Button(); btnPrev.setText("<"); btnPrev.setPreferredSize(new Dimension(36, 25));
        Button btnNext = new Button(); btnNext.setText(">"); btnNext.setPreferredSize(new Dimension(36, 25));
        Button btnZoomOut = new Button(); btnZoomOut.setText("-"); btnZoomOut.setPreferredSize(new Dimension(36, 25));
        Button btnZoomIn = new Button(); btnZoomIn.setText("+"); btnZoomIn.setPreferredSize(new Dimension(36, 25));
        Button btnFit = new Button(); btnFit.setText("Fit Lebar"); btnFit.setPreferredSize(new Dimension(75, 25));
        Button btnOpenExt = new Button(); btnOpenExt.setText("Buka Luar"); btnOpenExt.setPreferredSize(new Dimension(85, 25));

        Runnable renderView = () -> {
            if (currentImg[0] == null) {
                return;
            }
            int w = currentImg[0].getWidth();
            int h = currentImg[0].getHeight();
            double scale = zoomFactor[0];
            if (fitWidth[0]) {
                int availW = scrollPane.getViewport().getWidth() - 24;
                if (availW <= 100) {
                    availW = 790;
                }
                scale = (double) availW / w;
                lblZoomInfo.setText("Fit");
            } else {
                lblZoomInfo.setText(Math.round(scale * 100) + "%");
            }
            int targetW = Math.max(1, (int) Math.round(w * scale));
            int targetH = Math.max(1, (int) Math.round(h * scale));
            Image scaled = currentImg[0].getScaledInstance(targetW, targetH, Image.SCALE_SMOOTH);
            lblView.setIcon(new ImageIcon(scaled));
            lblView.revalidate();
            lblView.repaint();
        };

        Runnable loadPage = () -> {
            try {
                if (isPdf && pdfRenderer[0] != null) {
                    currentImg[0] = pdfRenderer[0].renderImageWithDPI(currentPage[0], 150, ImageType.RGB);
                    lblPageInfo.setText("Hal " + (currentPage[0] + 1) + " / " + totalPages[0]);
                    btnPrev.setEnabled(currentPage[0] > 0);
                    btnNext.setEnabled(currentPage[0] < totalPages[0] - 1);
                }
                renderView.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlgPreview, "Gagal merender halaman: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
            }
        };

        if (isPdf) {
            try {
                pdfDoc[0] = PDDocument.load(bytes);
                totalPages[0] = pdfDoc[0].getNumberOfPages();
                pdfRenderer[0] = new PDFRenderer(pdfDoc[0]);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal membaca PDF: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
                return;
            }
            toolbar.add(btnPrev);
            toolbar.add(lblPageInfo);
            toolbar.add(btnNext);
            btnPrev.addActionListener(e -> {
                if (currentPage[0] > 0) {
                    currentPage[0]--;
                    loadPage.run();
                }
            });
            btnNext.addActionListener(e -> {
                if (currentPage[0] < totalPages[0] - 1) {
                    currentPage[0]++;
                    loadPage.run();
                }
            });
        } else {
            try {
                currentImg[0] = ImageIO.read(new ByteArrayInputStream(bytes));
                if (currentImg[0] == null) {
                    JOptionPane.showMessageDialog(this, "Gambar tidak dapat dibaca atau rusak.", "Kesalahan", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal membaca gambar: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }

        btnZoomOut.addActionListener(e -> {
            fitWidth[0] = false;
            zoomFactor[0] = Math.max(0.25, zoomFactor[0] - 0.25);
            renderView.run();
        });
        btnZoomIn.addActionListener(e -> {
            fitWidth[0] = false;
            zoomFactor[0] = Math.min(3.0, zoomFactor[0] + 0.25);
            renderView.run();
        });
        btnFit.addActionListener(e -> {
            fitWidth[0] = true;
            zoomFactor[0] = 1.0;
            renderView.run();
        });
        btnOpenExt.addActionListener(e -> {
            try {
                File lokal = new File(path);
                if (lokal.exists() && lokal.isFile()) {
                    Desktop.getDesktop().open(lokal);
                } else {
                    String ext = lower.contains(".") ? lower.substring(lower.lastIndexOf('.')) : ".tmp";
                    File tmp = File.createTempFile("preview_akta_", ext);
                    tmp.deleteOnExit();
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(bytes);
                    }
                    Desktop.getDesktop().open(tmp);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlgPreview, "Gagal membuka di aplikasi luar: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
            }
        });

        toolbar.add(btnZoomOut);
        toolbar.add(lblZoomInfo);
        toolbar.add(btnZoomIn);
        toolbar.add(btnFit);
        toolbar.add(btnOpenExt);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        Button btnTutup = new Button(); btnTutup.setText("Tutup"); btnTutup.setPreferredSize(new Dimension(80, 26));
        btnTutup.addActionListener(e -> dlgPreview.dispose());
        bottom.add(btnTutup);

        dlgPreview.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                if (pdfDoc[0] != null) {
                    try { pdfDoc[0].close(); } catch (Exception ignored) {}
                }
            }
        });

        dlgPreview.add(toolbar, BorderLayout.NORTH);
        dlgPreview.add(scrollPane, BorderLayout.CENTER);
        dlgPreview.add(bottom, BorderLayout.SOUTH);

        loadPage.run();
        dlgPreview.setVisible(true);
    }

    /**
     * Mengunggah berkas lokal ke server berkasrawat jika belum berupa path server (pages/upload/...).
     */
    private String siapkanBerkasUntukSimpan(TextBox field, String noRawat, String kodeBerkas) throws Exception {
        String path = field.getText().trim();
        if (path.isEmpty() || path.startsWith("pages/upload/")) {
            return path;
        }
        File fileLokal = new File(path);
        if (!fileLokal.exists() || !fileLokal.isFile()) {
            throw new Exception("Berkas lokal tidak ditemukan: " + path);
        }
        String lokasiServer = DlgUploadBerkasDigital.prosesUploadKeServer(fileLokal, noRawat, kodeBerkas);
        field.setText(lokasiServer);
        return lokasiServer;
    }

    private void pilihTabel() {
        int r = tbAkta.getSelectedRow();
        if (r > -1) {
            String noRawat = tbAkta.getValueAt(r, 0).toString();
            TNoRw.setText(noRawat);
            TNoRMBayi.setText(tbAkta.getValueAt(r, 1).toString());
            TNmBayi.setText(tbAkta.getValueAt(r, 2).toString());
            TJKBayi.setText(tbAkta.getValueAt(r, 3).toString());
            TTglLahirBayi.setText(tbAkta.getValueAt(r, 4).toString());
            TNoKK.setText(tbAkta.getValueAt(r, 5).toString());
            TNikIbu.setText(tbAkta.getValueAt(r, 6).toString());
            TNmIbu.setText(tbAkta.getValueAt(r, 7).toString());
            TNikAyah.setText(tbAkta.getValueAt(r, 8).toString());
            TNmAyah.setText(tbAkta.getValueAt(r, 9).toString());
            TStatus.setText(tbAkta.getValueAt(r, 10).toString());
            TTaskId.setText(tbAkta.getValueAt(r, 11).toString());
            TNoTransaksi.setText(tbAkta.getValueAt(r, 12).toString());
            muatDataExisting(noRawat);
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");    
            String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
            String kw = "%" + TCari.getText().trim() + "%";

            String sql = "select sak.no_rawat, rp.no_rkm_medis, p.nm_pasien, p.jk, p.tgl_lahir, " +
                         "sak.no_kk, sak.nik_ibu, sak.nama_ibu, sak.nik_ayah, sak.nama_ayah, " +
                         "sak.status, sak.task_id, sak.no_transaksi, sak.tgl_kirim " +
                         "from satu_sehat_akta_kelahiran sak " +
                         "inner join reg_periksa rp on rp.no_rawat = sak.no_rawat " +
                         "inner join pasien p on p.no_rkm_medis = rp.no_rkm_medis " +
                         "where sak.tgl_simpan between ? and ? " +
                         (TCari.getText().trim().isEmpty() ? "" : 
                          "and (sak.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or sak.no_kk like ? or sak.no_transaksi like ?) ") +
                         "order by sak.tgl_simpan desc";

            PreparedStatement ps = koneksi.prepareStatement(sql);
            ps.setString(1, tgl1 + " 00:00:00");
            ps.setString(2, tgl2 + " 23:59:59");
            if (!TCari.getText().trim().isEmpty()) {
                ps.setString(3, kw);
                ps.setString(4, kw);
                ps.setString(5, kw);
                ps.setString(6, kw);
                ps.setString(7, kw);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                    rs.getString("jk"), rs.getString("tgl_lahir"), rs.getString("no_kk"),
                    rs.getString("nik_ibu"), rs.getString("nama_ibu"), rs.getString("nik_ayah"),
                    rs.getString("nama_ayah"), rs.getString("status"), rs.getString("task_id"),
                    rs.getString("no_transaksi"), rs.getString("tgl_kirim")
                });
            }
            rs.close(); ps.close();
            LCount.setText(String.valueOf(tabMode.getRowCount()));
        } catch (Exception e) {
            System.out.println("Error tampil akta kelahiran: " + e);
        }
    }

    private void simpanDraft() {
        if (TNoRw.getText().trim().isEmpty()) {
            Valid.textKosong(TNoRw, "Pasien Bayi");
            return;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            simpanAtauUpdateDraft(true);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private boolean simpanAtauUpdateDraft(boolean tampilkanPesan) {
        try {
            String noRawat = TNoRw.getText().trim();
            String dokBukuNikah = siapkanBerkasUntukSimpan(TDokBukuNikah, noRawat, "AKTA_BUKUNIKAH");
            String dokSuratLahir = siapkanBerkasUntukSimpan(TDokSuratLahir, noRawat, "AKTA_SKL");
            String dokSuratKuasa = siapkanBerkasUntukSimpan(TDokSuratKuasa, noRawat, "AKTA_SURATKUASA");

            String sql = "insert into satu_sehat_akta_kelahiran " +
                "(no_rawat, no_kk, tgl_perkawinan, nik_ibu, nama_ibu, no_hp_ibu, email_ibu, " +
                "nik_ayah, nama_ayah, tgl_lahir_ayah, no_hp_ayah, nik_pelapor, nama_pelapor, " +
                "tgl_lahir_pelapor, no_hp_pelapor, email_pelapor, nik_saksi, nama_saksi, tgl_lahir_saksi, " +
                "dokumen_buku_nikah, dokumen_surat_lahir, dokumen_surat_kuasa, status, catatan, tgl_simpan) " +
                "values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now()) " +
                "on duplicate key update " +
                "no_kk=values(no_kk), tgl_perkawinan=values(tgl_perkawinan), nik_ibu=values(nik_ibu), " +
                "nama_ibu=values(nama_ibu), no_hp_ibu=values(no_hp_ibu), email_ibu=values(email_ibu), " +
                "nik_ayah=values(nik_ayah), nama_ayah=values(nama_ayah), tgl_lahir_ayah=values(tgl_lahir_ayah), " +
                "no_hp_ayah=values(no_hp_ayah), nik_pelapor=values(nik_pelapor), nama_pelapor=values(nama_pelapor), " +
                "tgl_lahir_pelapor=values(tgl_lahir_pelapor), no_hp_pelapor=values(no_hp_pelapor), " +
                "email_pelapor=values(email_pelapor), nik_saksi=values(nik_saksi), nama_saksi=values(nama_saksi), " +
                "tgl_lahir_saksi=values(tgl_lahir_saksi), dokumen_buku_nikah=values(dokumen_buku_nikah), " +
                "dokumen_surat_lahir=values(dokumen_surat_lahir), dokumen_surat_kuasa=values(dokumen_surat_kuasa), " +
                "catatan=values(catatan)";

            PreparedStatement ps = koneksi.prepareStatement(sql);
            ps.setString(1, noRawat);
            ps.setString(2, TNoKK.getText().trim());
            ps.setString(3, Valid.SetTgl(DTPKawin.getSelectedItem() + ""));
            ps.setString(4, TNikIbu.getText().trim());
            ps.setString(5, TNmIbu.getText().trim());
            ps.setString(6, THpIbu.getText().trim());
            ps.setString(7, TEmailIbu.getText().trim());
            ps.setString(8, TNikAyah.getText().trim());
            ps.setString(9, TNmAyah.getText().trim());
            ps.setString(10, Valid.SetTgl(DTPLahirAyah.getSelectedItem() + ""));
            ps.setString(11, THpAyah.getText().trim());
            ps.setString(12, TNikPelapor.getText().trim());
            ps.setString(13, TNmPelapor.getText().trim());
            ps.setString(14, Valid.SetTgl(DTPLahirPelapor.getSelectedItem() + ""));
            ps.setString(15, THpPelapor.getText().trim());
            ps.setString(16, TEmailPelapor.getText().trim());
            ps.setString(17, TNikSaksi.getText().trim());
            ps.setString(18, TNmSaksi.getText().trim());
            ps.setString(19, Valid.SetTgl(DTPLahirSaksi.getSelectedItem() + ""));
            ps.setString(20, dokBukuNikah);
            ps.setString(21, dokSuratLahir);
            ps.setString(22, dokSuratKuasa);
            ps.setString(23, TStatus.getText().trim().isEmpty() ? "Draft" : TStatus.getText().trim());
            ps.setString(24, TCatatan.getText().trim());

            ps.executeUpdate();
            ps.close();

            // Sinkronkan pemetaan bayi ke ibu ke tabel bayi_ibu_mapping jika data tersedia
            String rmBayi = TNoRMBayi.getText().trim();
            String nikIbu = TNikIbu.getText().trim();
            String nmIbu = TNmIbu.getText().trim();
            if (!rmBayi.isEmpty() && !nikIbu.isEmpty()) {
                String rmIbu = Sequel.cariIsi("select no_rkm_medis from pasien where no_ktp=?", nikIbu);
                Sequel.queryu2tf(
                    "replace into bayi_ibu_mapping (no_rkm_medis_bayi, no_rkm_medis_ibu, nik_ibu, nama_ibu) values (?,?,?,?)",
                    4, new String[]{rmBayi, rmIbu != null ? rmIbu : "", nikIbu, nmIbu}
                );
            }

            if (tampilkanPesan) {
                JOptionPane.showMessageDialog(this, "Data pengajuan akta kelahiran dan berkas berhasil disimpan sebagai Draft.", "::[ Sukses ]::", JOptionPane.INFORMATION_MESSAGE);
                tampil();
            }
            return true;
        } catch (Exception e) {
            System.out.println("Error simpanDraft: " + e);
            JOptionPane.showMessageDialog(this, "Gagal menyimpan draft: " + e.getMessage(), "::[ Peringatan ]::", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private void kirimAktaKeSatuSehat() {
        if (TNoRw.getText().trim().isEmpty()) {
            Valid.textKosong(TNoRw, "Pasien Bayi");
            return;
        }

        if (!TTaskId.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Pengajuan kelahiran untuk bayi ini sudah pernah dikirim dengan Task ID: " + TTaskId.getText().trim() + "\nGunakan tombol [Cek Status] untuk melihat status terbaru.", "::[ Peringatan ]::", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Validasi kelengkapan data Tahap 5
        String tglHariIni = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String tglAyah = Valid.SetTgl(DTPLahirAyah.getSelectedItem() + "");
        String tglPelapor = Valid.SetTgl(DTPLahirPelapor.getSelectedItem() + "");

        if (TNoKK.getText().trim().isEmpty()) {
            Valid.textKosong(TNoKK, "No. Kartu Keluarga"); return;
        }
        if (TNikIbu.getText().trim().length() < 16) {
            Valid.textKosong(TNikIbu, "NIK Ibu (16 digit)"); return;
        }
        if (TNikAyah.getText().trim().length() < 16) {
            Valid.textKosong(TNikAyah, "NIK Ayah (16 digit)"); return;
        }
        if (tglAyah.equals(tglHariIni)) {
            JOptionPane.showMessageDialog(this, "Tanggal lahir Ayah masih tanggal hari ini! Mohon sesuaikan tanggal lahir Ayah yang benar.", "::[ Peringatan ]::", JOptionPane.WARNING_MESSAGE);
            DTPLahirAyah.requestFocus(); return;
        }
        if (TNikPelapor.getText().trim().length() < 16) {
            Valid.textKosong(TNikPelapor, "NIK Pelapor (16 digit)"); return;
        }
        if (tglPelapor.equals(tglHariIni)) {
            JOptionPane.showMessageDialog(this, "Tanggal lahir Pelapor masih tanggal hari ini! Mohon sesuaikan tanggal lahir Pelapor yang benar.", "::[ Peringatan ]::", JOptionPane.WARNING_MESSAGE);
            DTPLahirPelapor.requestFocus(); return;
        }

        // Konfirmasi pengiriman
        int konfir = JOptionPane.showConfirmDialog(this,
            "Apakah Anda yakin akan mengirim berkas dan permohonan akta kelahiran ke SIAK (SATUSEHAT)?\n" +
            "• Bayi : " + TNmBayi.getText() + " (" + TNoRMBayi.getText() + ")\n" +
            "• Ibu  : " + TNmIbu.getText() + " (NIK: " + TNikIbu.getText() + ")\n" +
            "• Ayah : " + TNmAyah.getText() + " (NIK: " + TNikAyah.getText() + ")\n\n" +
            "Proses ini akan menjalankan Tahap 2 s.d. Tahap 6.",
            "::[ Konfirmasi Pengiriman ]::", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

        if (konfir != JOptionPane.YES_OPTION) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            String noRawat = TNoRw.getText().trim();

            // 0. Pastikan draft & berkas tersimpan di server/DB sebelum proses kirim ke SATUSEHAT
            if (!simpanAtauUpdateDraft(false)) {
                return;
            }

            // 1. Eksekusi Tahap 2 - 4 (IHS, Encounter, EpisodeOfCare, Observation)
            SatuSehatDataKelahiranHelper.HasilKirimKelahiran resHelper = helperKelahiran.prosesKirimTahap2Sampai4(noRawat);
            if (!resHelper.sukses) {
                JOptionPane.showMessageDialog(this, "Pengiriman Data Kelahiran (Tahap 2-4) Gagal:\n" + resHelper.pesan, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String ihsBayi = resHelper.ihsBayi;
            String encounterBayiId = resHelper.encounterBayiId;

            // Muat resource Tahap 5 yang mungkin sudah terbentuk pada percobaan sebelumnya (idempoten)
            String rpIbuId = "", rpAyahId = "", rpPelaporId = "", rpSaksiId = "";
            String docBukuNikahId = "", docSuratLahirId = "", docSuratKuasaId = "";
            try (PreparedStatement psRes = koneksi.prepareStatement(
                    "select ifnull(rp_ibu_id,'') as rp_ibu_id, ifnull(rp_ayah_id,'') as rp_ayah_id, " +
                    "ifnull(rp_pelapor_id,'') as rp_pelapor_id, ifnull(rp_saksi_id,'') as rp_saksi_id, " +
                    "ifnull(doc_buku_nikah_id,'') as doc_buku_nikah_id, ifnull(doc_surat_lahir_id,'') as doc_surat_lahir_id, " +
                    "ifnull(doc_surat_kuasa_id,'') as doc_surat_kuasa_id " +
                    "from satu_sehat_akta_kelahiran_resource where no_rawat=?")) {
                psRes.setString(1, noRawat);
                try (ResultSet rsRes = psRes.executeQuery()) {
                    if (rsRes.next()) {
                        rpIbuId = rsRes.getString("rp_ibu_id");
                        rpAyahId = rsRes.getString("rp_ayah_id");
                        rpPelaporId = rsRes.getString("rp_pelapor_id");
                        rpSaksiId = rsRes.getString("rp_saksi_id");
                        docBukuNikahId = rsRes.getString("doc_buku_nikah_id");
                        docSuratLahirId = rsRes.getString("doc_surat_lahir_id");
                        docSuratKuasaId = rsRes.getString("doc_surat_kuasa_id");
                    }
                }
            }

            // 2. Tahap 5: RelatedPerson (Ibu, Ayah, Pelapor, Saksi) dengan NIK & Tanggal Lahir sesuai Postman SATUSEHAT
            String tglLahirAyah = Valid.SetTgl(DTPLahirAyah.getSelectedItem() + "");
            String tglLahirPelapor = Valid.SetTgl(DTPLahirPelapor.getSelectedItem() + "");
            String tglLahirSaksi = Valid.SetTgl(DTPLahirSaksi.getSelectedItem() + "");
            String tglKawin = Valid.SetTgl(DTPKawin.getSelectedItem() + "");

            if (rpIbuId.isEmpty()) {
                rpIbuId = kirimRelatedPerson(noRawat, ihsBayi, TNikIbu.getText().trim(), TNmIbu.getText().trim(), "MTH", "Mother", "", THpIbu.getText().trim(), TEmailIbu.getText().trim(), "rp_ibu");
                if (rpIbuId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim RelatedPerson Ibu ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            if (rpAyahId.isEmpty()) {
                rpAyahId = kirimRelatedPerson(noRawat, ihsBayi, TNikAyah.getText().trim(), TNmAyah.getText().trim(), "FTH", "Father", tglLahirAyah, THpAyah.getText().trim(), "", "rp_ayah");
                if (rpAyahId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim RelatedPerson Ayah ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            if (rpPelaporId.isEmpty()) {
                rpPelaporId = kirimRelatedPerson(noRawat, ihsBayi, TNikPelapor.getText().trim(), TNmPelapor.getText().trim(), "informant", "Pelapor Kelahiran", tglLahirPelapor, THpPelapor.getText().trim(), TEmailPelapor.getText().trim(), "rp_pelapor");
                if (rpPelaporId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim RelatedPerson Pelapor ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            if (rpSaksiId.isEmpty() && !TNikSaksi.getText().trim().isEmpty() && !TNmSaksi.getText().trim().isEmpty()) {
                rpSaksiId = kirimRelatedPerson(noRawat, ihsBayi, TNikSaksi.getText().trim(), TNmSaksi.getText().trim(), "witness", "Saksi Kelahiran", tglLahirSaksi, "", "", "rp_saksi");
            }

            // 3. Tahap 5: DocumentReference (Buku Nikah, SKL, Surat Kuasa)
            String pathBukuNikah = TDokBukuNikah.getText().trim();
            String pathSuratLahir = TDokSuratLahir.getText().trim();
            String pathSuratKuasa = TDokSuratKuasa.getText().trim();

            if (!pathBukuNikah.isEmpty() && docBukuNikahId.isEmpty()) {
                docBukuNikahId = kirimDocumentReference(noRawat, ihsBayi, pathBukuNikah, "dokumen-buku-nikah", "Buku Nikah / SPTJM");
                if (docBukuNikahId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim berkas Buku Nikah (DocumentReference) ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            if (!pathSuratLahir.isEmpty() && docSuratLahirId.isEmpty()) {
                docSuratLahirId = kirimDocumentReference(noRawat, ihsBayi, pathSuratLahir, "surat-lahir", "Surat Keterangan Lahir");
                if (docSuratLahirId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim berkas Surat Keterangan Lahir (DocumentReference) ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            if (!pathSuratKuasa.isEmpty() && docSuratKuasaId.isEmpty()) {
                docSuratKuasaId = kirimDocumentReference(noRawat, ihsBayi, pathSuratKuasa, "surat-kuasa", "Surat Kuasa Pengurusan Akta");
                if (docSuratKuasaId.isEmpty()) {
                    simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim berkas Surat Kuasa (DocumentReference) ke SATUSEHAT:\n" + lastApiError, "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            // Simpan ID Tahap 5 ke database
            simpanResourceTahap5(noRawat, rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId);

            // 4. Tahap 6: POST Task Akta Kelahiran ke SATUSEHAT (Menghubungkan seluruh input, RelatedPerson, & Dokumen)
            String taskId = kirimTaskAktaKelahiran(noRawat, ihsBayi, encounterBayiId, TNoKK.getText().trim(), tglKawin,
                rpIbuId, rpAyahId, rpPelaporId, rpSaksiId,
                docBukuNikahId, docSuratLahirId, docSuratKuasaId);
            if (taskId.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Pengiriman Task Akta Kelahiran gagal ke SATUSEHAT!\n" + lastApiError + "\nPeriksa koneksi atau log_satusehat.", "::[ Gagal ]::", JOptionPane.ERROR_MESSAGE);
                return;
            }

            TTaskId.setText(taskId);
            TStatus.setText("Terkirim");

            // Ambil nomor transaksi jika sudah ada dari Task response
            String noTrx = Sequel.cariIsi("select no_transaksi from satu_sehat_akta_kelahiran where no_rawat=?", noRawat);
            if (noTrx != null && !noTrx.isEmpty()) TNoTransaksi.setText(noTrx);

            // Catat progres awal
            Sequel.queryu2tf(
                "insert into satu_sehat_akta_kelahiran_progres(no_rawat, no_transaksi, tahap, nama_tahap, status_tahap, keterangan, waktu_update) " +
                "values (?, ?, 1, 'Pengiriman Berkas ke SATUSEHAT', 'Completed', 'Task ID terbentuk: " + taskId + "', now())",
                2, new String[]{noRawat, noTrx != null ? noTrx : ""}
            );

            JOptionPane.showMessageDialog(this,
                "Permohonan Akta Kelahiran Berhasil Dikirim ke SATUSEHAT!\n\n" +
                "• Task ID : " + taskId + "\n" +
                "• Status : Terkirim\n\n" +
                "Silakan cek status secara berkala dengan tombol [Cek Status].",
                "::[ Berhasil ]::", JOptionPane.INFORMATION_MESSAGE);

            tampil();
        } catch (Exception e) {
            System.out.println("Error kirimAktaKeSatuSehat: " + e);
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Terjadi kesalahan saat kirim: " + e.getMessage(), "::[ Galat ]::", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void simpanResourceTahap5(String noRawat, String rpIbuId, String rpAyahId, String rpPelaporId, String rpSaksiId,
            String docBukuNikahId, String docSuratLahirId, String docSuratKuasaId) {
        Sequel.queryu2tf(
            "update satu_sehat_akta_kelahiran_resource set " +
            "rp_ibu_id=?, rp_ayah_id=?, rp_pelapor_id=?, rp_saksi_id=?, " +
            "doc_buku_nikah_id=?, doc_surat_lahir_id=?, doc_surat_kuasa_id=? where no_rawat=?",
            8, new String[]{rpIbuId, rpAyahId, rpPelaporId, rpSaksiId, docBukuNikahId, docSuratLahirId, docSuratKuasaId, noRawat}
        );
    }

    private String extractErrorDetail(Exception e) {
        if (e instanceof HttpStatusCodeException) {
            String body = ((HttpStatusCodeException) e).getResponseBodyAsString();
            if (body != null && !body.trim().isEmpty()) {
                return body.trim();
            }
        }
        return e.getMessage() != null ? e.getMessage() : e.toString();
    }

    private String kirimRelatedPerson(String noRawat, String ihsBayi, String nik, String nama, String relCode, String relDisplay, String tglLahir, String hp, String email, String label) {
        lastApiError = "";
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String gender = "male";
            if ("MTH".equalsIgnoreCase(relCode)) {
                gender = "female";
            } else if ("FTH".equalsIgnoreCase(relCode)) {
                gender = "male";
            } else if (nik != null && nik.length() >= 8) {
                try {
                    int tglNik = Integer.parseInt(nik.substring(6, 8));
                    if (tglNik > 40) gender = "female";
                } catch (NumberFormatException ignored) {}
            }

            boolean hasTelecom = !hp.isEmpty() || !email.isEmpty();
            String jsonPayload = 
                "{" +
                    "\"resourceType\":\"RelatedPerson\"," +
                    (!nik.isEmpty() ? 
                        "\"identifier\":[{" +
                            "\"use\":\"official\"," +
                            "\"system\":\"https://fhir.kemkes.go.id/id/nik\"," +
                            "\"value\":\"" + nik + "\"" +
                        "}]," : "") +
                    "\"patient\":{\"reference\":\"Patient/" + ihsBayi + "\"}," +
                    "\"relationship\":[{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://terminology.hl7.org/CodeSystem/v3-RoleCode\"," +
                            "\"code\":\"" + relCode + "\"," +
                            "\"display\":\"" + relDisplay + "\"" +
                        "}]" +
                    "}]," +
                    "\"name\":[{\"use\":\"official\",\"text\":\"" + nama.replace("\"", "\\\"") + "\"}]," +
                    "\"gender\":\"" + gender + "\"" +
                    (!tglLahir.isEmpty() ? ",\"birthDate\":\"" + tglLahir + "\"" : "") +
                    (hasTelecom ? ",\"telecom\":[" +
                        (!hp.isEmpty() ? "{\"system\":\"phone\",\"value\":\"" + hp + "\",\"use\":\"mobile\"}" : "") +
                        (!hp.isEmpty() && !email.isEmpty() ? "," : "") +
                        (!email.isEmpty() ? "{\"system\":\"email\",\"value\":\"" + email + "\"}" : "") +
                    "]" : "") +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/RelatedPerson", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            LogSatuSehat.catat(noRawat, label, "POST", jsonPayload, id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            if (id.isEmpty()) {
                lastApiError = resp;
            }
            return id;
        } catch (Exception e) {
            lastApiError = extractErrorDetail(e);
            System.out.println("Gagal kirim RelatedPerson " + label + ": " + lastApiError);
            LogSatuSehat.catat(noRawat, label, "POST", "", "", lastApiError, "Gagal", e.toString());
            return "";
        }
    }

    private String kirimDocumentReference(String noRawat, String ihsBayi, String filePath, String docType, String docDisplay) {
        lastApiError = "";
        try {
            byte[] bytes = bacaBytesBerkas(filePath);
            File file = new File(filePath);
            if (bytes.length == 0) {
                lastApiError = "Berkas dokumen kosong atau tidak ditemukan: " + filePath;
                System.out.println(lastApiError);
                return "";
            }
            String fileName = file.getName().replace("\\", "\\\\").replace("\"", "\\\"");
            String base64Data = Base64.getEncoder().encodeToString(bytes);
            String lowerPath = filePath.toLowerCase();
            String mimeType = lowerPath.endsWith(".pdf") ? "application/pdf"
                    : (lowerPath.endsWith(".png") ? "image/png" : "image/jpeg");

            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String jsonPayload = 
                "{" +
                    "\"resourceType\":\"DocumentReference\"," +
                    "\"status\":\"current\"," +
                    "\"type\":{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://terminology.kemkes.go.id/CodeSystem/document-type\"," +
                            "\"code\":\"" + docType + "\"," +
                            "\"display\":\"" + docDisplay + "\"" +
                        "}]" +
                    "}," +
                    "\"subject\":{\"reference\":\"Patient/" + ihsBayi + "\"}," +
                    "\"content\":[{" +
                        "\"attachment\":{" +
                            "\"contentType\":\"" + mimeType + "\"," +
                            "\"data\":\"" + base64Data + "\"," +
                            "\"title\":\"" + fileName + "\"" +
                        "}" +
                    "}]" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/DocumentReference", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String id = rootNode.path("id").asText();
            LogSatuSehat.catat(noRawat, docType, "POST", "{\"file\":\"" + fileName + "\",\"size\":" + bytes.length + "}", id, resp, id.isEmpty() ? "Gagal" : "Sukses", "");
            if (id.isEmpty()) {
                lastApiError = resp;
            }
            return id;
        } catch (Exception e) {
            lastApiError = extractErrorDetail(e);
            System.out.println("Gagal kirim DocumentReference " + docType + ": " + lastApiError);
            LogSatuSehat.catat(noRawat, docType, "POST", "", "", lastApiError, "Gagal", e.toString());
            return "";
        }
    }

    private String kirimTaskAktaKelahiran(String noRawat, String ihsBayi, String encounterId, String noKK, String tglKawin,
            String rpIbuId, String rpAyahId, String rpPelaporId, String rpSaksiId,
            String docBukuNikahId, String docSuratLahirId, String docSuratKuasaId) {
        lastApiError = "";
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            String orgId = koneksiDB.IDSATUSEHAT();
            String nowIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").format(new Date());

            StringBuilder inputs = new StringBuilder();
            inputs.append("{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"no-kk\",\"display\":\"Nomor Kartu Keluarga\"}]},\"valueString\":\"").append(noKK).append("\"}");
            
            if (!tglKawin.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"tgl-perkawinan\",\"display\":\"Tanggal Perkawinan\"}]},\"valueDate\":\"").append(tglKawin).append("\"}");
            }
            if (!rpIbuId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"ibu\",\"display\":\"Data Ibu\"}]},\"valueReference\":{\"reference\":\"RelatedPerson/").append(rpIbuId).append("\"}}");
            }
            if (!rpAyahId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"ayah\",\"display\":\"Data Ayah\"}]},\"valueReference\":{\"reference\":\"RelatedPerson/").append(rpAyahId).append("\"}}");
            }
            if (!rpPelaporId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"pelapor\",\"display\":\"Data Pelapor\"}]},\"valueReference\":{\"reference\":\"RelatedPerson/").append(rpPelaporId).append("\"}}");
            }
            if (!rpSaksiId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/akta-kelahiran\",\"code\":\"saksi\",\"display\":\"Data Saksi\"}]},\"valueReference\":{\"reference\":\"RelatedPerson/").append(rpSaksiId).append("\"}}");
            }
            if (!docBukuNikahId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/document-type\",\"code\":\"dokumen-buku-nikah\",\"display\":\"Buku Nikah / SPTJM\"}]},\"valueReference\":{\"reference\":\"DocumentReference/").append(docBukuNikahId).append("\"}}");
            }
            if (!docSuratLahirId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/document-type\",\"code\":\"surat-lahir\",\"display\":\"Surat Keterangan Lahir\"}]},\"valueReference\":{\"reference\":\"DocumentReference/").append(docSuratLahirId).append("\"}}");
            }
            if (!docSuratKuasaId.isEmpty()) {
                inputs.append(",{\"type\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/document-type\",\"code\":\"surat-kuasa\",\"display\":\"Surat Kuasa Pengurusan Akta\"}]},\"valueReference\":{\"reference\":\"DocumentReference/").append(docSuratKuasaId).append("\"}}");
            }

            String jsonPayload = 
                "{" +
                    "\"resourceType\":\"Task\"," +
                    "\"status\":\"requested\"," +
                    "\"intent\":\"order\"," +
                    "\"priority\":\"routine\"," +
                    "\"code\":{" +
                        "\"coding\":[{" +
                            "\"system\":\"http://snomed.info/sct\"," +
                            "\"code\":\"444561001\"," +
                            "\"display\":\"Birth certificate\"" +
                        "}]" +
                    "}," +
                    "\"for\":{\"reference\":\"Patient/" + ihsBayi + "\"}," +
                    (!encounterId.isEmpty() ? "\"encounter\":{\"reference\":\"Encounter/" + encounterId + "\"}," : "") +
                    "\"authoredOn\":\"" + nowIso + "\"," +
                    "\"lastModified\":\"" + nowIso + "\"," +
                    "\"requester\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"owner\":{\"reference\":\"Organization/" + orgId + "\"}," +
                    "\"input\":[" + inputs.toString() + "]" +
                "}";

            requestEntity = new HttpEntity(jsonPayload, headers);
            String resp = api.getRest().exchange(link + "/Task", HttpMethod.POST, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);
            String taskId = rootNode.path("id").asText();

            String noTransaksi = "";
            for (JsonNode idNode : rootNode.path("identifier")) {
                if (idNode.path("system").asText().contains("transaction") || idNode.path("use").asText().equals("official")) {
                    noTransaksi = idNode.path("value").asText();
                    break;
                }
            }

            if (!taskId.isEmpty()) {
                Sequel.queryu2tf(
                    "update satu_sehat_akta_kelahiran set task_id=?, no_transaksi=?, status='Terkirim', tgl_kirim=now() where no_rawat=?",
                    3, new String[]{taskId, noTransaksi, noRawat}
                );
                Sequel.queryu2tf(
                    "update satu_sehat_akta_kelahiran_resource set task_id=? where no_rawat=?",
                    2, new String[]{taskId, noRawat}
                );
            }

            LogSatuSehat.catat(noRawat, "Task-AktaKelahiran", "POST", jsonPayload, taskId, resp, taskId.isEmpty() ? "Gagal" : "Sukses", "");
            if (taskId.isEmpty()) {
                lastApiError = resp;
            }
            return taskId;
        } catch (Exception e) {
            lastApiError = extractErrorDetail(e);
            System.out.println("Gagal kirim Task Akta Kelahiran: " + lastApiError);
            LogSatuSehat.catat(noRawat, "Task-AktaKelahiran", "POST", "", "", lastApiError, "Gagal", e.toString());
            return "";
        }
    }

    private void cekProgresTask() {
        if (TTaskId.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Belum ada Task ID yang dikirim untuk pasien ini!", "::[ Peringatan ]::", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            String link = koneksiDB.URLFHIRSATUSEHAT();
            headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            requestEntity = new HttpEntity(headers);

            String taskId = TTaskId.getText().trim();
            String resp = api.getRest().exchange(link + "/Task/" + taskId, HttpMethod.GET, requestEntity, String.class).getBody();
            JsonNode rootNode = mapper.readTree(resp);

            String statusServer = rootNode.path("status").asText();
            String statusLokal = "Diproses";
            if (statusServer.equalsIgnoreCase("completed")) {
                statusLokal = "Selesai";
            } else if (statusServer.equalsIgnoreCase("rejected") || statusServer.equalsIgnoreCase("failed") || statusServer.equalsIgnoreCase("cancelled")) {
                statusLokal = "Ditolak";
            }

            // Ambil nomor transaksi jika baru terbentuk
            String noTransaksi = "";
            for (JsonNode idNode : rootNode.path("identifier")) {
                noTransaksi = idNode.path("value").asText();
                if (!noTransaksi.isEmpty()) break;
            }

            String noRawat = TNoRw.getText().trim();
            Sequel.queryu2tf(
                "update satu_sehat_akta_kelahiran set status=?, no_transaksi=if(? != '', ?, no_transaksi) where no_rawat=?",
                4, new String[]{statusLokal, noTransaksi, noTransaksi, noRawat}
            );

            TStatus.setText(statusLokal);
            if (!noTransaksi.isEmpty()) TNoTransaksi.setText(noTransaksi);

            // Tampilkan rincian dialog
            JOptionPane.showMessageDialog(this,
                "Status Task Terkini dari SATUSEHAT:\n\n" +
                "• Task ID       : " + taskId + "\n" +
                "• Status Server : " + statusServer + " (" + statusLokal + ")\n" +
                "• No. Transaksi : " + (!noTransaksi.isEmpty() ? noTransaksi : "-") + "\n\n" +
                "Data status telah diperbarui di database lokal.",
                "::[ Progres SIAK SATUSEHAT ]::", JOptionPane.INFORMATION_MESSAGE);

            tampil();
        } catch (Exception e) {
            System.out.println("Error cekProgresTask: " + e);
            JOptionPane.showMessageDialog(this, "Gagal mengambil status Task: " + e.getMessage(), "::[ Galat ]::", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void hapus() {
        if (TNoRw.getText().trim().isEmpty()) {
            Valid.textKosong(TNoRw, "Data");
            return;
        }
        int konfir = JOptionPane.showConfirmDialog(this, "Yakin data pengajuan akta kelahiran untuk No. Rawat " + TNoRw.getText() + " ingin dihapus?", "::[ Konfirmasi ]::", JOptionPane.YES_NO_OPTION);
        if (konfir == JOptionPane.YES_OPTION) {
            Sequel.queryu2tf("delete from satu_sehat_akta_kelahiran where no_rawat=?", 1, new String[]{TNoRw.getText().trim()});
            Sequel.queryu2tf("delete from satu_sehat_akta_kelahiran_resource where no_rawat=?", 1, new String[]{TNoRw.getText().trim()});
            Sequel.queryu2tf("delete from satu_sehat_akta_kelahiran_progres where no_rawat=?", 1, new String[]{TNoRw.getText().trim()});
            emptTeks();
            tampil();
        }
    }

    private void emptTeks() {
        TNoRw.setText("");
        TNoRMBayi.setText("");
        TNmBayi.setText("");
        TJKBayi.setText("");
        TTglLahirBayi.setText("");
        TNoKK.setText("");
        TNikIbu.setText("");
        TNmIbu.setText("");
        THpIbu.setText("");
        TEmailIbu.setText("");
        TNikAyah.setText("");
        TNmAyah.setText("");
        THpAyah.setText("");
        TNikPelapor.setText("");
        TNmPelapor.setText("");
        THpPelapor.setText("");
        TEmailPelapor.setText("");
        TNikSaksi.setText("");
        TNmSaksi.setText("");
        TDokBukuNikah.setText("");
        TDokSuratLahir.setText("");
        TDokSuratKuasa.setText("");
        TTaskId.setText("");
        TNoTransaksi.setText("");
        TStatus.setText("Draft");
        TCatatan.setText("");
    }
}
