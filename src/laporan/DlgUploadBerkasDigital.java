package laporan;

import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.image.BufferedImage;
import java.awt.print.PrinterJob;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.security.cert.X509Certificate;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import simrskhanza.DlgCariReg;

/**
 * Modul Pengelolaan, Upload, dan Viewer Berkas Digital Perawatan Pasien
 * Native Java Swing - RSIA ESTO EBHU
 */
public class DlgUploadBerkasDigital extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final DlgCariReg dlgReg = new DlgCariReg(null, false);
    private PreparedStatement ps;
    private ResultSet rs;

    private File[] selectedFiles = null;
    private final List<String> listKodeKategori = new ArrayList<>();
    private ActionListener onExitListener = null;

    // SSL Trust All initialization
    static {
        try {
            TrustManager[] trustAll = new TrustManager[]{
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return null; }
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                }
            };
            SSLContext sc = SSLContext.getInstance("SSL");
            sc.init(null, trustAll, new java.security.SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier((h, s) -> true);
        } catch (Exception ignored) {}
    }

    // State Viewer Dokumen
    private byte[] currentDocBytes = null;
    private String currentDocName = "";
    private String currentDocType = ""; // "PDF", "IMG", "OTHER"
    private PDDocument currentPdfDoc = null;
    private PDFRenderer currentPdfRenderer = null;
    private int currentPdfPage = 0;
    private int totalPdfPages = 0;
    private final Map<Integer, BufferedImage> pdfPageCache = new HashMap<>();
    private BufferedImage originalImage = null;
    private BufferedImage currentImage = null;
    private double currentZoom = 1.0;
    private boolean isFitWidth = true;
    private int currentRotation = 0;
    private String emptyMessage = "Pilih berkas dari tabel atau klik [Pilih File...] untuk melihat isi berkas";

    // Komponen GUI
    private widget.InternalFrame internalFrame1;
    private widget.panelisi panelPasien;
    private JSplitPane splitPane;

    // Panel Kiri: Tabel & Filter
    private JPanel panelKiri;
    private widget.panelisi panelFilter;
    private widget.ScrollPane scrollTable;
    private widget.Table tbBerkas;
    private widget.panelisi panelTableBottom;
    private widget.Label LCount;
    private widget.TextBox TCari;
    private widget.Button BtnCari;
    private widget.Button BtnAll;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.CekBox chkFilterTgl;

    // Panel Kanan: Viewer Dokumen
    private JPanel panelKanan;
    private widget.panelisi panelToolbarViewer;
    private JScrollPane scrollPreview;
    private ViewerCanvas canvas;
    private JLabel lblDocTitle;
    private widget.Button btnFirstPage;
    private widget.Button btnPrevPage;
    private widget.TextBox txtPage;
    private widget.Label lblTotalPages;
    private widget.Button btnNextPage;
    private widget.Button btnLastPage;
    private widget.Button btnZoomOut;
    private widget.Label lblZoom;
    private widget.Button btnZoomIn;
    private widget.Button btnFitWidth;
    private widget.Button btnActualSize;
    private widget.Button btnRotateLeft;
    private widget.Button btnRotateRight;
    private widget.Button btnOpenExternal;
    private widget.Button btnDownload;
    private widget.Button btnPrint;

    // Panel Input & Pasien (North)
    private widget.Label jLabel1, jLabel2, jLabel3, jLabel4, jLabel5, jLabel6, jLabel7;
    private widget.TextBox TNoRw, TNoRM, TPasien, TJK, TTglReg, TPoli, txtFileStatus;
    private widget.ComboBox cmbKategori;
    private widget.Button btnCariPasien, btnTambahKategori, btnPilihFile, BtnSimpan;

    // Panel Navigasi Bawah (South)
    private widget.panelisi panelNavigasi;
    private widget.Button BtnGabungPDF;
    private widget.Button BtnHapus;
    private widget.Button BtnRefresh;
    private widget.Button BtnKeluar;

    public void setOnExitListener(ActionListener listener) {
        this.onExitListener = listener;
    }

    public DlgUploadBerkasDigital(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        tabMode = new DefaultTableModel(null, new Object[]{
            "No. Rawat", "No. R.M.", "Nama Pasien", "Kode", "Kategori Berkas", "Lokasi Berkas Digital"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };

        tbBerkas.setModel(tabMode);
        tbBerkas.setPreferredScrollableViewportSize(new Dimension(520, 500));
        tbBerkas.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 6; i++) {
            TableColumn column = tbBerkas.getColumnModel().getColumn(i);
            if (i == 0) column.setPreferredWidth(115);
            else if (i == 1) column.setPreferredWidth(65);
            else if (i == 2) column.setPreferredWidth(160);
            else if (i == 3) {
                column.setPreferredWidth(0);
                column.setMinWidth(0);
                column.setMaxWidth(0); // Sembunyikan kode kategori
            }
            else if (i == 4) column.setPreferredWidth(140);
            else if (i == 5) column.setPreferredWidth(260);
        }
        tbBerkas.setDefaultRenderer(Object.class, new WarnaTable());

        TNoRw.setDocument(new batasInput((byte) 17).getKata(TNoRw));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        // Listener Cari Registrasi Pasien
        dlgReg.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1 && e.getClickCount() == 2) {
                    dlgReg.dispose();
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
            @Override
            public void windowClosed(WindowEvent e) {
                if (dlgReg.getTable().getSelectedRow() != -1) {
                    String noRw = dlgReg.getTable().getValueAt(dlgReg.getTable().getSelectedRow(), 1).toString();
                    setNoRawat(noRw);
                }
                TNoRw.requestFocus();
            }
            @Override public void windowIconified(WindowEvent e) {}
            @Override public void windowDeiconified(WindowEvent e) {}
            @Override public void windowActivated(WindowEvent e) {}
            @Override public void windowDeactivated(WindowEvent e) {}
        });

        loadKategori();
        tampilBerkas();
    }

    private void initComponents() {
        setTitle("::[ Berkas Digital Perawatan Pasien - Viewer & Pengelolaan ]::");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1180, 720);
        setLocationRelativeTo(null);

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // ------------------ PANEL PASIEN & INPUT (NORTH) ------------------
        panelPasien = new widget.panelisi();
        panelPasien.setPreferredSize(new Dimension(100, 115));
        panelPasien.setLayout(null);

        // Baris 1: No. Rawat, Pencarian [...], No. RM, Pasien, JK
        jLabel1 = new widget.Label();
        jLabel1.setText("No. Rawat :");
        jLabel1.setBounds(0, 10, 85, 23);
        panelPasien.add(jLabel1);

        TNoRw = new widget.TextBox();
        TNoRw.setBounds(90, 10, 140, 23);
        TNoRw.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    setNoRawat(TNoRw.getText().trim());
                }
            }
            @Override public void keyReleased(KeyEvent e) {}
        });
        panelPasien.add(TNoRw);

        btnCariPasien = new widget.Button();
        btnCariPasien.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        btnCariPasien.setToolTipText("Cari Pasien (Registrasi)");
        btnCariPasien.setBounds(233, 10, 28, 23);
        btnCariPasien.addActionListener((ActionEvent e) -> {
            dlgReg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            dlgReg.setLocationRelativeTo(internalFrame1);
            dlgReg.setVisible(true);
        });
        panelPasien.add(btnCariPasien);

        jLabel2 = new widget.Label();
        jLabel2.setText("No. R.M. :");
        jLabel2.setBounds(265, 10, 65, 23);
        panelPasien.add(jLabel2);

        TNoRM = new widget.TextBox();
        TNoRM.setEditable(false);
        TNoRM.setBounds(335, 10, 95, 23);
        panelPasien.add(TNoRM);

        jLabel3 = new widget.Label();
        jLabel3.setText("Pasien :");
        jLabel3.setBounds(435, 10, 50, 23);
        panelPasien.add(jLabel3);

        TPasien = new widget.TextBox();
        TPasien.setEditable(false);
        TPasien.setBounds(490, 10, 260, 23);
        panelPasien.add(TPasien);

        jLabel4 = new widget.Label();
        jLabel4.setText("J.K. :");
        jLabel4.setBounds(755, 10, 35, 23);
        panelPasien.add(jLabel4);

        TJK = new widget.TextBox();
        TJK.setEditable(false);
        TJK.setBounds(795, 10, 85, 23);
        panelPasien.add(TJK);

        // Baris 2: Tgl Reg, Unit / Poli
        jLabel5 = new widget.Label();
        jLabel5.setText("Tgl. Reg :");
        jLabel5.setBounds(0, 42, 85, 23);
        panelPasien.add(jLabel5);

        TTglReg = new widget.TextBox();
        TTglReg.setEditable(false);
        TTglReg.setBounds(90, 42, 140, 23);
        panelPasien.add(TTglReg);

        jLabel6 = new widget.Label();
        jLabel6.setText("Unit / Poli :");
        jLabel6.setBounds(240, 42, 90, 23);
        panelPasien.add(jLabel6);

        TPoli = new widget.TextBox();
        TPoli.setEditable(false);
        TPoli.setBounds(335, 42, 545, 23);
        panelPasien.add(TPoli);

        // Baris 3: Kategori Berkas [+], File Chooser, Upload Button
        jLabel7 = new widget.Label();
        jLabel7.setText("Kategori :");
        jLabel7.setBounds(0, 74, 85, 23);
        panelPasien.add(jLabel7);

        cmbKategori = new widget.ComboBox();
        cmbKategori.setBounds(90, 74, 210, 23);
        panelPasien.add(cmbKategori);

        btnTambahKategori = new widget.Button();
        btnTambahKategori.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/plus_16.png")));
        btnTambahKategori.setToolTipText("Kelola Master Kategori Berkas Digital");
        btnTambahKategori.setBounds(303, 74, 28, 23);
        btnTambahKategori.addActionListener((ActionEvent e) -> {
            DlgMasterBerkasDigital master = new DlgMasterBerkasDigital(null, true);
            master.tampil();
            master.setLocationRelativeTo(internalFrame1);
            master.setVisible(true);
            loadKategori();
        tampilBerkas();
        });
        panelPasien.add(btnTambahKategori);

        btnPilihFile = new widget.Button();
        btnPilihFile.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        btnPilihFile.setText("Pilih File...");
        btnPilihFile.setToolTipText("Pilih berkas lokal untuk dipratinjau & diunggah");
        btnPilihFile.setBounds(336, 74, 105, 23);
        btnPilihFile.addActionListener((ActionEvent e) -> pilihBerkas());
        panelPasien.add(btnPilihFile);

        txtFileStatus = new widget.TextBox();
        txtFileStatus.setEditable(false);
        txtFileStatus.setText("Belum ada file dipilih (Mendukung: JPG, PNG, PDF)");
        txtFileStatus.setBounds(445, 74, 305, 23);
        panelPasien.add(txtFileStatus);

        BtnSimpan = new widget.Button();
        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setText("Upload & Simpan");
        BtnSimpan.setToolTipText("Unggah berkas terpilih ke server");
        BtnSimpan.setBounds(755, 74, 140, 23);
        BtnSimpan.addActionListener((ActionEvent e) -> uploadDanSimpan());
        panelPasien.add(BtnSimpan);

        internalFrame1.add(panelPasien, BorderLayout.NORTH);

        // ------------------ PANEL TENGAH: SPLIT PANE (TABEL & VIEWER) ------------------
        splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(480);
        splitPane.setResizeWeight(0.42);

        // ===== PANEL KIRI: FILTER & TABEL =====
        panelKiri = new JPanel(new BorderLayout(1, 1));

        // Filter Atas Tabel
        panelFilter = new widget.panelisi();
        panelFilter.setPreferredSize(new Dimension(100, 68));
        panelFilter.setLayout(null);

        widget.Label lblTgl = new widget.Label();
        lblTgl.setText("Tgl. Reg :");
        lblTgl.setBounds(5, 7, 60, 23);
        panelFilter.add(lblTgl);

        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setBounds(70, 7, 95, 23);
        panelFilter.add(DTPCari1);

        widget.Label lblSd = new widget.Label();
        lblSd.setText("s.d.");
        lblSd.setBounds(168, 7, 25, 23);
        panelFilter.add(lblSd);

        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setBounds(196, 7, 95, 23);
        panelFilter.add(DTPCari2);

        chkFilterTgl = new widget.CekBox();
        chkFilterTgl.setText("Filter Tgl");
        chkFilterTgl.setSelected(false);
        chkFilterTgl.setBounds(298, 7, 80, 23);
        chkFilterTgl.addActionListener((ActionEvent e) -> tampilBerkas());
        panelFilter.add(chkFilterTgl);

        widget.Label lblCari = new widget.Label();
        lblCari.setText("Cari :");
        lblCari.setBounds(5, 36, 60, 23);
        panelFilter.add(lblCari);

        TCari = new widget.TextBox();
        TCari.setBounds(70, 36, 220, 23);
        TCari.setToolTipText("Cari No. Rawat / No. RM / Nama Pasien / Nama Berkas");
        TCari.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    tampilBerkas();
                }
            }
            @Override public void keyReleased(KeyEvent e) {}
        });
        panelFilter.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setText("Cari");
        BtnCari.setBounds(295, 36, 70, 23);
        BtnCari.addActionListener((ActionEvent e) -> tampilBerkas());
        panelFilter.add(BtnCari);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua");
        BtnAll.setBounds(370, 36, 85, 23);
        BtnAll.addActionListener((ActionEvent e) -> {
            TCari.setText("");
            TNoRw.setText("");
            kosongkanPasien();
            chkFilterTgl.setSelected(false);
            tampilBerkas();
        });
        panelFilter.add(BtnAll);

        panelKiri.add(panelFilter, BorderLayout.NORTH);

        // Tabel Berkas
        scrollTable = new widget.ScrollPane();
        tbBerkas = new widget.Table();
        tbBerkas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (tabMode.getRowCount() != 0) {
                    pilihBarisTabel();
                }
            }
        });
        tbBerkas.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_DOWN) {
                    SwingUtilities.invokeLater(() -> pilihBarisTabel());
                }
            }
            @Override public void keyReleased(KeyEvent e) {}
        });
        scrollTable.setViewportView(tbBerkas);
        panelKiri.add(scrollTable, BorderLayout.CENTER);

        // Bawah Tabel: Jumlah & Aksi tabel
        panelTableBottom = new widget.panelisi();
        panelTableBottom.setPreferredSize(new Dimension(100, 35));
        panelTableBottom.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 4));

        LCount = new widget.Label();
        LCount.setText("0 Berkas Digital");
        LCount.setFont(new Font("Tahoma", Font.BOLD, 11));
        panelTableBottom.add(LCount);

        BtnGabungPDF = new widget.Button();
        BtnGabungPDF.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnGabungPDF.setText("Gabung PDF Pasien");
        BtnGabungPDF.setToolTipText("Gabungkan seluruh PDF pasien ini menjadi satu file dan lihat");
        BtnGabungPDF.setPreferredSize(new Dimension(150, 24));
        BtnGabungPDF.addActionListener((ActionEvent e) -> gabungPDF());
        panelTableBottom.add(BtnGabungPDF);

        BtnHapus = new widget.Button();
        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setText("Hapus");
        BtnHapus.setToolTipText("Hapus berkas terpilih (perlu hak akses)");
        BtnHapus.setPreferredSize(new Dimension(80, 24));
        BtnHapus.addActionListener((ActionEvent e) -> hapusBerkas());
        panelTableBottom.add(BtnHapus);

        panelKiri.add(panelTableBottom, BorderLayout.SOUTH);
        splitPane.setLeftComponent(panelKiri);

        // ===== PANEL KANAN: VIEWER ISI BERKAS =====
        panelKanan = new JPanel(new BorderLayout(1, 1));

        // Toolbar Viewer Atas
        panelToolbarViewer = new widget.panelisi();
        panelToolbarViewer.setPreferredSize(new Dimension(100, 38));
        panelToolbarViewer.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 6));

        lblDocTitle = new JLabel("Tidak ada berkas terpilih");
        lblDocTitle.setFont(new Font("Tahoma", Font.BOLD, 11));
        lblDocTitle.setForeground(new Color(21, 101, 192));
        lblDocTitle.setPreferredSize(new Dimension(200, 24));
        panelToolbarViewer.add(lblDocTitle);

        // Navigasi Halaman PDF
        btnFirstPage = new widget.Button();
        btnFirstPage.setText("|<");
        btnFirstPage.setToolTipText("Halaman Pertama");
        btnFirstPage.setPreferredSize(new Dimension(30, 24));
        btnFirstPage.addActionListener((ActionEvent e) -> loadPdfPage(0));
        panelToolbarViewer.add(btnFirstPage);

        btnPrevPage = new widget.Button();
        btnPrevPage.setText("<");
        btnPrevPage.setToolTipText("Halaman Sebelumnya");
        btnPrevPage.setPreferredSize(new Dimension(30, 24));
        btnPrevPage.addActionListener((ActionEvent e) -> loadPdfPage(currentPdfPage - 1));
        panelToolbarViewer.add(btnPrevPage);

        txtPage = new widget.TextBox();
        txtPage.setText("1");
        txtPage.setHorizontalAlignment(SwingConstants.CENTER);
        txtPage.setPreferredSize(new Dimension(35, 24));
        txtPage.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    try {
                        int p = Integer.parseInt(txtPage.getText().trim()) - 1;
                        loadPdfPage(p);
                    } catch (Exception ignored) {}
                }
            }
            @Override public void keyReleased(KeyEvent e) {}
        });
        panelToolbarViewer.add(txtPage);

        lblTotalPages = new widget.Label();
        lblTotalPages.setText("/ 1");
        panelToolbarViewer.add(lblTotalPages);

        btnNextPage = new widget.Button();
        btnNextPage.setText(">");
        btnNextPage.setToolTipText("Halaman Selanjutnya");
        btnNextPage.setPreferredSize(new Dimension(30, 24));
        btnNextPage.addActionListener((ActionEvent e) -> loadPdfPage(currentPdfPage + 1));
        panelToolbarViewer.add(btnNextPage);

        btnLastPage = new widget.Button();
        btnLastPage.setText(">|");
        btnLastPage.setToolTipText("Halaman Terakhir");
        btnLastPage.setPreferredSize(new Dimension(30, 24));
        btnLastPage.addActionListener((ActionEvent e) -> loadPdfPage(totalPdfPages - 1));
        panelToolbarViewer.add(btnLastPage);

        // Zoom & Rotate Controls
        btnZoomOut = new widget.Button();
        btnZoomOut.setText("-");
        btnZoomOut.setToolTipText("Zoom Out (Ctrl + Scroll Down)");
        btnZoomOut.setPreferredSize(new Dimension(30, 24));
        btnZoomOut.addActionListener((ActionEvent e) -> zoomOut());
        panelToolbarViewer.add(btnZoomOut);

        lblZoom = new widget.Label();
        lblZoom.setText("100%");
        lblZoom.setPreferredSize(new Dimension(42, 24));
        lblZoom.setHorizontalAlignment(SwingConstants.CENTER);
        panelToolbarViewer.add(lblZoom);

        btnZoomIn = new widget.Button();
        btnZoomIn.setText("+");
        btnZoomIn.setToolTipText("Zoom In (Ctrl + Scroll Up)");
        btnZoomIn.setPreferredSize(new Dimension(30, 24));
        btnZoomIn.addActionListener((ActionEvent e) -> zoomIn());
        panelToolbarViewer.add(btnZoomIn);

        btnFitWidth = new widget.Button();
        btnFitWidth.setText("Fit");
        btnFitWidth.setToolTipText("Sesuaikan Lebar Tampilan");
        btnFitWidth.setPreferredSize(new Dimension(42, 24));
        btnFitWidth.addActionListener((ActionEvent e) -> {
            isFitWidth = true;
            recalculateZoomIfFit();
            canvas.revalidate();
            canvas.repaint();
        });
        panelToolbarViewer.add(btnFitWidth);

        btnActualSize = new widget.Button();
        btnActualSize.setText("100%");
        btnActualSize.setToolTipText("Ukuran Asli Dokumen");
        btnActualSize.setPreferredSize(new Dimension(50, 24));
        btnActualSize.addActionListener((ActionEvent e) -> {
            isFitWidth = false;
            currentZoom = 1.0;
            lblZoom.setText("100%");
            canvas.revalidate();
            canvas.repaint();
        });
        panelToolbarViewer.add(btnActualSize);

        btnRotateLeft = new widget.Button();
        btnRotateLeft.setText("↶");
        btnRotateLeft.setToolTipText("Putar Kiri 90°");
        btnRotateLeft.setPreferredSize(new Dimension(30, 24));
        btnRotateLeft.addActionListener((ActionEvent e) -> putar(-90));
        panelToolbarViewer.add(btnRotateLeft);

        btnRotateRight = new widget.Button();
        btnRotateRight.setText("↷");
        btnRotateRight.setToolTipText("Putar Kanan 90°");
        btnRotateRight.setPreferredSize(new Dimension(30, 24));
        btnRotateRight.addActionListener((ActionEvent e) -> putar(90));
        panelToolbarViewer.add(btnRotateRight);

        btnOpenExternal = new widget.Button();
        btnOpenExternal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/preview-16x16.png")));
        btnOpenExternal.setToolTipText("Buka di Aplikasi Eksternal / Browser");
        btnOpenExternal.setPreferredSize(new Dimension(30, 24));
        btnOpenExternal.addActionListener((ActionEvent e) -> bukaFileEksternal());
        panelToolbarViewer.add(btnOpenExternal);

        btnDownload = new widget.Button();
        btnDownload.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        btnDownload.setToolTipText("Unduh & Simpan Dokumen Ini ke Komputer");
        btnDownload.setPreferredSize(new Dimension(30, 24));
        btnDownload.addActionListener((ActionEvent e) -> unduhDokumen());
        panelToolbarViewer.add(btnDownload);

        btnPrint = new widget.Button();
        btnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        btnPrint.setToolTipText("Cetak Dokumen");
        btnPrint.setPreferredSize(new Dimension(30, 24));
        btnPrint.addActionListener((ActionEvent e) -> cetakDokumen());
        panelToolbarViewer.add(btnPrint);

        panelKanan.add(panelToolbarViewer, BorderLayout.NORTH);

        // Canvas Area Pratinjau
        canvas = new ViewerCanvas();
        scrollPreview = new JScrollPane(canvas);
        scrollPreview.setBorder(BorderFactory.createEmptyBorder());
        scrollPreview.getVerticalScrollBar().setUnitIncrement(16);
        scrollPreview.getHorizontalScrollBar().setUnitIncrement(16);

        // Ctrl + Mouse Wheel Zoom
        scrollPreview.addMouseWheelListener((MouseWheelEvent e) -> {
            if (e.isControlDown()) {
                isFitWidth = false;
                if (e.getWheelRotation() < 0) {
                    zoomIn();
                } else {
                    zoomOut();
                }
                e.consume();
            }
        });

        // Resize Listener untuk Fit Width
        scrollPreview.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (isFitWidth && currentImage != null) {
                    recalculateZoomIfFit();
                    canvas.revalidate();
                    canvas.repaint();
                }
            }
        });

        panelKanan.add(scrollPreview, BorderLayout.CENTER);
        splitPane.setRightComponent(panelKanan);

        internalFrame1.add(splitPane, BorderLayout.CENTER);

        // ------------------ PANEL NAVIGASI BAWAH (SOUTH) ------------------
        panelNavigasi = new widget.panelisi();
        panelNavigasi.setPreferredSize(new Dimension(100, 48));
        panelNavigasi.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 8));

        BtnRefresh = new widget.Button();
        BtnRefresh.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/refresh.png")));
        BtnRefresh.setText("Refresh");
        BtnRefresh.setPreferredSize(new Dimension(95, 30));
        BtnRefresh.addActionListener((ActionEvent e) -> tampilBerkas());
        panelNavigasi.add(BtnRefresh);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setPreferredSize(new Dimension(90, 30));
        BtnKeluar.addActionListener((ActionEvent e) -> {
            closePdfDoc();
            if (onExitListener != null) {
                onExitListener.actionPerformed(e);
            }
            dispose();
        });
        panelNavigasi.add(BtnKeluar);

        internalFrame1.add(panelNavigasi, BorderLayout.SOUTH);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();

        updatePageNavUI();
    }

    public widget.InternalFrame getInternalFrame() {
        return internalFrame1;
    }

    // =========================================================================
    // CANVAS DRAWING & VIEWER CONTROLS
    // =========================================================================

    private class ViewerCanvas extends JPanel {
        private Point initialClick;

        public ViewerCanvas() {
            setBackground(new Color(230, 233, 238));
            setDoubleBuffered(true);

            MouseAdapter ma = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    initialClick = e.getPoint();
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    setCursor(Cursor.getDefaultCursor());
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (initialClick == null) return;
                    JViewport viewPort = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, ViewerCanvas.this);
                    if (viewPort != null) {
                        int deltaX = initialClick.x - e.getX();
                        int deltaY = initialClick.y - e.getY();
                        Rectangle view = viewPort.getViewRect();
                        view.x += deltaX;
                        view.y += deltaY;
                        ViewerCanvas.this.scrollRectToVisible(view);
                    }
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        @Override
        public Dimension getPreferredSize() {
            if (currentImage == null) {
                return new Dimension(450, 450);
            }
            int w = (int) (currentImage.getWidth() * currentZoom);
            int h = (int) (currentImage.getHeight() * currentZoom);
            return new Dimension(Math.max(w + 30, 200), Math.max(h + 30, 200));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (currentImage == null) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(new Color(115, 125, 140));
                g2.setFont(new Font("Tahoma", Font.PLAIN, 13));
                int strW = g2.getFontMetrics().stringWidth(emptyMessage);
                g2.drawString(emptyMessage, Math.max((getWidth() - strW) / 2, 20), getHeight() / 2);
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int drawW = (int) (currentImage.getWidth() * currentZoom);
            int drawH = (int) (currentImage.getHeight() * currentZoom);

            int drawX = Math.max((getWidth() - drawW) / 2, 12);
            int drawY = Math.max((getHeight() - drawH) / 2, 12);

            // Efek bayangan dokumen
            g2.setColor(new Color(190, 195, 205));
            g2.fillRect(drawX + 4, drawY + 4, drawW, drawH);

            // Gambar dokumen
            g2.drawImage(currentImage, drawX, drawY, drawW, drawH, null);

            // Bingkai dokumen tipis
            g2.setColor(new Color(160, 165, 175));
            g2.drawRect(drawX, drawY, drawW, drawH);

            g2.dispose();
        }
    }

    private void zoomIn() {
        isFitWidth = false;
        currentZoom = Math.min(currentZoom * 1.2, 4.0);
        lblZoom.setText((int) (currentZoom * 100) + "%");
        canvas.revalidate();
        canvas.repaint();
    }

    private void zoomOut() {
        isFitWidth = false;
        currentZoom = Math.max(currentZoom / 1.2, 0.15);
        lblZoom.setText((int) (currentZoom * 100) + "%");
        canvas.revalidate();
        canvas.repaint();
    }

    private void putar(int degree) {
        if (originalImage == null) return;
        currentRotation = (currentRotation + degree + 360) % 360;
        updateRenderedImage();
    }

    private void recalculateZoomIfFit() {
        if (isFitWidth && currentImage != null && scrollPreview != null) {
            int availableW = scrollPreview.getViewport().getWidth() - 35;
            if (availableW > 50) {
                currentZoom = (double) availableW / currentImage.getWidth();
                if (currentZoom > 1.8) currentZoom = 1.8;
                lblZoom.setText((int) (currentZoom * 100) + "%");
            }
        }
    }

    private void updateRenderedImage() {
        if (originalImage == null) {
            currentImage = null;
        } else if (currentRotation == 0) {
            currentImage = originalImage;
        } else {
            currentImage = rotateImage(originalImage, currentRotation);
        }
        recalculateZoomIfFit();
        canvas.revalidate();
        canvas.repaint();
    }

    private BufferedImage rotateImage(BufferedImage img, int angleDegrees) {
        int w = img.getWidth();
        int h = img.getHeight();
        int newW = (angleDegrees == 90 || angleDegrees == 270) ? h : w;
        int newH = (angleDegrees == 90 || angleDegrees == 270) ? w : h;
        BufferedImage result = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = result.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.translate(newW / 2.0, newH / 2.0);
        g2.rotate(Math.toRadians(angleDegrees));
        g2.translate(-w / 2.0, -h / 2.0);
        g2.drawImage(img, 0, 0, null);
        g2.dispose();
        return result;
    }

    private void updatePageNavUI() {
        boolean isPdf = "PDF".equals(currentDocType) && totalPdfPages > 0;
        btnFirstPage.setEnabled(isPdf && currentPdfPage > 0);
        btnPrevPage.setEnabled(isPdf && currentPdfPage > 0);
        btnNextPage.setEnabled(isPdf && currentPdfPage < totalPdfPages - 1);
        btnLastPage.setEnabled(isPdf && currentPdfPage < totalPdfPages - 1);
        txtPage.setEnabled(isPdf);
        txtPage.setText(isPdf ? String.valueOf(currentPdfPage + 1) : "1");
        lblTotalPages.setText(isPdf ? "/ " + totalPdfPages : "/ 1");

        boolean hasDoc = currentDocBytes != null && currentDocBytes.length > 0;
        btnZoomIn.setEnabled(hasDoc);
        btnZoomOut.setEnabled(hasDoc);
        btnFitWidth.setEnabled(hasDoc);
        btnActualSize.setEnabled(hasDoc);
        btnRotateLeft.setEnabled(hasDoc);
        btnRotateRight.setEnabled(hasDoc);
        btnOpenExternal.setEnabled(hasDoc);
        btnDownload.setEnabled(hasDoc);
        btnPrint.setEnabled(hasDoc);
    }

    private void closePdfDoc() {
        if (currentPdfDoc != null) {
            try {
                currentPdfDoc.close();
            } catch (Exception ignored) {}
            currentPdfDoc = null;
        }
        currentPdfRenderer = null;
        pdfPageCache.clear();
    }

    // =========================================================================
    // DOKUMEN VIEWER ENGINE (PDF & GAMBAR)
    // =========================================================================

    public void tampilkanDokumen(byte[] bytes, String fileName, String kategori) {
        closePdfDoc();
        currentDocBytes = bytes;
        currentDocName = fileName;
        currentRotation = 0;
        isFitWidth = true;

        if (bytes == null || bytes.length == 0) {
            currentDocType = "";
            originalImage = null;
            currentImage = null;
            lblDocTitle.setText("Tidak ada data berkas");
            emptyMessage = "Berkas kosong atau tidak dapat diunduh dari server";
            updatePageNavUI();
            canvas.revalidate();
            canvas.repaint();
            return;
        }

        String lower = fileName.toLowerCase();
        lblDocTitle.setText(fileName + (kategori.isEmpty() ? "" : " [" + kategori + "]"));

        if (lower.endsWith(".pdf")) {
            currentDocType = "PDF";
            try {
                currentPdfDoc = PDDocument.load(bytes);
                totalPdfPages = currentPdfDoc.getNumberOfPages();
                currentPdfRenderer = new PDFRenderer(currentPdfDoc);
                currentPdfPage = 0;
                loadPdfPage(0);
            } catch (Exception e) {
                System.out.println("Error load PDF: " + e);
                currentDocType = "";
                originalImage = null;
                currentImage = null;
                emptyMessage = "Gagal membaca format PDF: " + e.getMessage();
                updatePageNavUI();
                canvas.revalidate();
                canvas.repaint();
            }
        } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".bmp") || lower.endsWith(".gif")) {
            currentDocType = "IMG";
            totalPdfPages = 1;
            currentPdfPage = 0;
            try {
                originalImage = ImageIO.read(new ByteArrayInputStream(bytes));
                if (originalImage != null) {
                    updateRenderedImage();
                    lblDocTitle.setText(fileName + " (" + originalImage.getWidth() + "x" + originalImage.getHeight() + " px)");
                } else {
                    emptyMessage = "Format gambar tidak dikenali atau rusak";
                }
            } catch (Exception e) {
                System.out.println("Error read image: " + e);
                emptyMessage = "Gagal memuat gambar: " + e.getMessage();
            }
            updatePageNavUI();
            canvas.revalidate();
            canvas.repaint();
        } else {
            currentDocType = "OTHER";
            totalPdfPages = 0;
            currentPdfPage = 0;
            originalImage = null;
            currentImage = null;
            emptyMessage = "Format berkas [" + fileName + "] tidak mendukung pratinjau langsung. Klik tombol Buka Luar.";
            updatePageNavUI();
            canvas.revalidate();
            canvas.repaint();
        }
    }

    private void loadPdfPage(int pageIdx) {
        if (currentPdfDoc == null || pageIdx < 0 || pageIdx >= totalPdfPages) return;
        currentPdfPage = pageIdx;

        if (pdfPageCache.containsKey(pageIdx)) {
            originalImage = pdfPageCache.get(pageIdx);
            updateRenderedImage();
            updatePageNavUI();
            return;
        }

        emptyMessage = "Sedang merender halaman " + (pageIdx + 1) + " dari " + totalPdfPages + "...";
        canvas.repaint();

        SwingWorker<BufferedImage, Void> worker = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                // Render pada 135 DPI untuk hasil tajam & cepat
                return currentPdfRenderer.renderImageWithDPI(pageIdx, 135, ImageType.RGB);
            }

            @Override
            protected void done() {
                try {
                    BufferedImage bim = get();
                    if (bim != null) {
                        pdfPageCache.put(pageIdx, bim);
                        originalImage = bim;
                        updateRenderedImage();
                        updatePageNavUI();
                    }
                } catch (Exception ex) {
                    emptyMessage = "Gagal merender halaman: " + ex.getMessage();
                    canvas.repaint();
                }
            }
        };
        worker.execute();
    }

    private void muatDokumenDariServerAsync(String lokasiFile, String namaKategori) {
        String cleanName = lokasiFile.substring(lokasiFile.lastIndexOf("/") + 1);
        lblDocTitle.setText("Mengunduh " + cleanName + "...");
        emptyMessage = "Sedang mengunduh berkas [" + cleanName + "] dari server...";
        originalImage = null;
        currentImage = null;
        currentDocBytes = null;
        canvas.repaint();
        updatePageNavUI();

        SwingWorker<byte[], Void> worker = new SwingWorker<>() {
            @Override
            protected byte[] doInBackground() throws Exception {
                try (InputStream is = getFileStream(lokasiFile)) {
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    byte[] data = new byte[8192];
                    int nRead;
                    while ((nRead = is.read(data, 0, data.length)) != -1) {
                        buffer.write(data, 0, nRead);
                    }
                    buffer.flush();
                    return buffer.toByteArray();
                }
            }

            @Override
            protected void done() {
                try {
                    byte[] b = get();
                    if (b != null && b.length > 0) {
                        tampilkanDokumen(b, cleanName, namaKategori);
                    } else {
                        emptyMessage = "Berkas pada server kosong (0 bytes).";
                        canvas.repaint();
                    }
                } catch (Exception ex) {
                    System.out.println("Gagal unduh berkas: " + ex);
                    emptyMessage = "Gagal mengambil berkas: " + ex.getMessage();
                    canvas.repaint();
                }
            }
        };
        worker.execute();
    }

    /**
     * Membuka stream berkas baik dari file lokal filesystem maupun HTTP/HTTPS
     */
    public static InputStream getFileStream(String lokasiFile) throws Exception {
        // 1. Cek direktori lokal jika aplikasi berjalan di server yang sama
        File[] localCandidates = new File[]{
            new File("webapps/berkasrawat/" + lokasiFile),
            new File("../webapps/berkasrawat/" + lokasiFile),
            new File("webapps/" + lokasiFile),
            new File("C:/xampp/htdocs/" + koneksiDB.HYBRIDWEB() + "/berkasrawat/" + lokasiFile),
            new File("C:/xampp/htdocs/webapps/berkasrawat/" + lokasiFile),
            new File("C:/xampp/htdocs/webapps2/berkasrawat/" + lokasiFile)
        };
        for (File f : localCandidates) {
            if (f.exists() && f.isFile() && f.length() > 0) {
                return new FileInputStream(f);
            }
        }

        // 2. Fetch via HTTPS / HTTP dengan sanitasi URL
        String path = lokasiFile.replace("\\", "/");
        String prefix = "";
        if (path.contains("/")) {
            int lastSlash = path.lastIndexOf("/");
            prefix = path.substring(0, lastSlash + 1);
            path = path.substring(lastSlash + 1);
        }
        String encodedFile = URLEncoder.encode(path, "UTF-8").replace("+", "%20");
        String relativeUrl = prefix + encodedFile;

        String[] protocols = new String[]{"https", "http"};
        Exception lastEx = null;
        for (String proto : protocols) {
            try {
                String urlStr = proto + "://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() + "/berkasrawat/" + relativeUrl;
                URL url = new URL(urlStr);
                URLConnection conn = url.openConnection();
                if (conn instanceof HttpsURLConnection) {
                    HttpsURLConnection hConn = (HttpsURLConnection) conn;
                    hConn.setHostnameVerifier((h, s) -> true);
                }
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 SIMRS Khanza Native");

                if (conn instanceof HttpURLConnection) {
                    int respCode = ((HttpURLConnection) conn).getResponseCode();
                    if (respCode >= 200 && respCode < 300) {
                        return conn.getInputStream();
                    } else {
                        throw new Exception("HTTP response " + respCode);
                    }
                }
                return conn.getInputStream();
            } catch (Exception e) {
                lastEx = e;
            }
        }
        throw lastEx != null ? lastEx : new FileNotFoundException("Berkas tidak dapat diakses: " + lokasiFile);
    }

    // =========================================================================
    // FITUR TOMBOL PENDUKUNG VIEWER (BUKA LUAR, UNDUH, CETAK)
    // =========================================================================

    private void bukaFileEksternal() {
        if (currentDocBytes == null || currentDocBytes.length == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada berkas yang sedang dimuat.");
            return;
        }

        try {
            String ext = currentDocName.contains(".") ? currentDocName.substring(currentDocName.lastIndexOf(".")) : ".tmp";
            File temp = File.createTempFile("preview_berkas_", ext);
            temp.deleteOnExit();
            try (FileOutputStream fos = new FileOutputStream(temp)) {
                fos.write(currentDocBytes);
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(temp);
            } else {
                Valid.panggilUrl2(temp.getAbsolutePath());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Gagal membuka aplikasi eksternal: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void unduhDokumen() {
        if (currentDocBytes == null || currentDocBytes.length == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada berkas yang sedang dimuat.");
            return;
        }

        FileDialog dialog = new FileDialog(this, "Simpan Berkas Digital", FileDialog.SAVE);
        dialog.setFile(currentDocName.isEmpty() ? "berkas_digital" : currentDocName);
        dialog.setVisible(true);

        String dir = dialog.getDirectory();
        String file = dialog.getFile();
        if (dir != null && file != null) {
            File target = new File(dir, file);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(currentDocBytes);
                JOptionPane.showMessageDialog(this, "Berkas berhasil disimpan ke:\n" + target.getAbsolutePath(), "Sukses", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal menyimpan berkas: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void cetakDokumen() {
        if (currentDocBytes == null || currentDocBytes.length == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada berkas yang sedang dimuat.");
            return;
        }

        try {
            if ("PDF".equals(currentDocType) && currentPdfDoc != null) {
                PrinterJob job = PrinterJob.getPrinterJob();
                job.setPageable(new PDFPageable(currentPdfDoc));
                if (job.printDialog()) {
                    job.print();
                }
            } else if (originalImage != null) {
                PrinterJob job = PrinterJob.getPrinterJob();
                job.setPrintable((graphics, pageFormat, pageIndex) -> {
                    if (pageIndex > 0) return java.awt.print.Printable.NO_SUCH_PAGE;
                    Graphics2D g2d = (Graphics2D) graphics;
                    g2d.translate(pageFormat.getImageableX(), pageFormat.getImageableY());
                    double scale = Math.min(pageFormat.getImageableWidth() / originalImage.getWidth(), pageFormat.getImageableHeight() / originalImage.getHeight());
                    int w = (int) (originalImage.getWidth() * scale);
                    int h = (int) (originalImage.getHeight() * scale);
                    g2d.drawImage(originalImage, 0, 0, w, h, null);
                    return java.awt.print.Printable.PAGE_EXISTS;
                });
                if (job.printDialog()) {
                    job.print();
                }
            } else {
                bukaFileEksternal();
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Gagal mencetak: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =========================================================================
    // DATA BINDING & INTERAKSI PASIEN / TABEL
    // =========================================================================

    public void loadKategori() {
        cmbKategori.removeAllItems();
        listKodeKategori.clear();
        try {
            String sql = "SELECT master_berkas_digital.kode, master_berkas_digital.nama " +
                         "FROM master_berkas_digital ORDER BY master_berkas_digital.nama ASC";
            ps = koneksi.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                listKodeKategori.add(rs.getString("kode"));
                cmbKategori.addItem(rs.getString("nama"));
            }
        } catch (Exception e) {
            System.out.println("Error loadKategori: " + e);
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
        }
    }

    public void setNoRawat(String norawat) {
        TNoRw.setText(norawat);
        if (norawat.isEmpty()) {
            kosongkanPasien();
            tampilBerkas();
            return;
        }

        try {
            String sql = "SELECT reg_periksa.no_rkm_medis, pasien.nm_pasien, " +
                         "IF(pasien.jk='L','Laki-Laki','Perempuan') AS jk, " +
                         "DATE_FORMAT(reg_periksa.tgl_registrasi,'%d-%m-%Y') AS tgl, reg_periksa.jam_reg, " +
                         "poliklinik.nm_poli, dokter.nm_dokter " +
                         "FROM reg_periksa " +
                         "INNER JOIN pasien ON reg_periksa.no_rkm_medis = pasien.no_rkm_medis " +
                         "INNER JOIN poliklinik ON reg_periksa.kd_poli = poliklinik.kd_poli " +
                         "INNER JOIN dokter ON reg_periksa.kd_dokter = dokter.kd_dokter " +
                         "WHERE reg_periksa.no_rawat = ?";
            ps = koneksi.prepareStatement(sql);
            ps.setString(1, norawat);
            rs = ps.executeQuery();
            if (rs.next()) {
                TNoRM.setText(rs.getString("no_rkm_medis"));
                TPasien.setText(rs.getString("nm_pasien"));
                TJK.setText(rs.getString("jk"));
                TTglReg.setText(rs.getString("tgl") + " " + rs.getString("jam_reg"));
                TPoli.setText(rs.getString("nm_poli") + " / " + rs.getString("nm_dokter"));
            } else {
                kosongkanPasien();
                JOptionPane.showMessageDialog(this, "No. Rawat " + norawat + " tidak ditemukan!");
            }
        } catch (Exception e) {
            System.out.println("Error setNoRawat: " + e);
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
        }

        tampilBerkas();
    }

    private void kosongkanPasien() {
        TNoRM.setText("");
        TPasien.setText("");
        TJK.setText("");
        TTglReg.setText("");
        TPoli.setText("");
    }

    public void tampilBerkas() {
        Valid.tabelKosong(tabMode);
        String noRw = TNoRw.getText().trim();
        String key = "%" + TCari.getText().trim() + "%";

        try {
            StringBuilder sql = new StringBuilder();
            sql.append("SELECT berkas_digital_perawatan.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, ")
               .append("berkas_digital_perawatan.kode, master_berkas_digital.nama, berkas_digital_perawatan.lokasi_file ")
               .append("FROM berkas_digital_perawatan ")
               .append("INNER JOIN master_berkas_digital ON berkas_digital_perawatan.kode = master_berkas_digital.kode ")
               .append("LEFT JOIN reg_periksa ON berkas_digital_perawatan.no_rawat = reg_periksa.no_rawat ")
               .append("LEFT JOIN pasien ON reg_periksa.no_rkm_medis = pasien.no_rkm_medis ")
               .append("WHERE berkas_digital_perawatan.lokasi_file != '' ");

            if (!noRw.isEmpty()) {
                sql.append("AND berkas_digital_perawatan.no_rawat = ? ");
            } else {
                if (chkFilterTgl.isSelected()) {
                    sql.append("AND reg_periksa.tgl_registrasi BETWEEN ? AND ? ");
                }
                if (!TCari.getText().trim().isEmpty()) {
                    sql.append("AND (berkas_digital_perawatan.no_rawat LIKE ? OR reg_periksa.no_rkm_medis LIKE ? OR pasien.nm_pasien LIKE ? OR master_berkas_digital.nama LIKE ?) ");
                }
            }
            sql.append("ORDER BY berkas_digital_perawatan.no_rawat DESC, master_berkas_digital.nama ASC LIMIT 250");

            ps = koneksi.prepareStatement(sql.toString());
            int paramIdx = 1;
            if (!noRw.isEmpty()) {
                ps.setString(paramIdx++, noRw);
            } else {
                if (chkFilterTgl.isSelected()) {
                    ps.setString(paramIdx++, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                    ps.setString(paramIdx++, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                }
                if (!TCari.getText().trim().isEmpty()) {
                    ps.setString(paramIdx++, key);
                    ps.setString(paramIdx++, key);
                    ps.setString(paramIdx++, key);
                    ps.setString(paramIdx++, key);
                }
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("no_rawat"),
                    rs.getString("no_rkm_medis") != null ? rs.getString("no_rkm_medis") : "-",
                    rs.getString("nm_pasien") != null ? rs.getString("nm_pasien") : "-",
                    rs.getString("kode"),
                    rs.getString("nama"),
                    rs.getString("lokasi_file")
                });
            }
        } catch (Exception e) {
            System.out.println("Error tampilBerkas: " + e);
        } finally {
            try {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            } catch (Exception ignored) {}
        }

        LCount.setText(tabMode.getRowCount() + " Berkas Digital");

        if (tabMode.getRowCount() > 0) {
            tbBerkas.setRowSelectionInterval(0, 0);
            pilihBarisTabel();
        } else {
            closePdfDoc();
            currentDocBytes = null;
            originalImage = null;
            currentImage = null;
            lblDocTitle.setText("Tidak ada berkas");
            emptyMessage = noRw.isEmpty() ? "Tidak ada berkas digital yang sesuai filter." : "Belum ada berkas digital untuk pasien ini.";
            updatePageNavUI();
            canvas.revalidate();
            canvas.repaint();
        }
    }

    private void pilihBarisTabel() {
        int row = tbBerkas.getSelectedRow();
        if (row == -1) return;

        String noRawat = tabMode.getValueAt(row, 0).toString();
        String kode = tabMode.getValueAt(row, 3).toString();
        String kategori = tabMode.getValueAt(row, 4).toString();
        String lokasi = tabMode.getValueAt(row, 5).toString();

        // Sinkronkan info pasien di atas jika berbeda
        if (!noRawat.equals(TNoRw.getText().trim())) {
            TNoRw.setText(noRawat);
            TNoRM.setText(tabMode.getValueAt(row, 1).toString());
            TPasien.setText(tabMode.getValueAt(row, 2).toString());
            // Query TJK, TTglReg, TPoli
            try (PreparedStatement psP = koneksi.prepareStatement(
                "SELECT IF(pasien.jk='L','Laki-Laki','Perempuan') AS jk, " +
                "DATE_FORMAT(reg_periksa.tgl_registrasi,'%d-%m-%Y') AS tgl, reg_periksa.jam_reg, " +
                "poliklinik.nm_poli, dokter.nm_dokter FROM reg_periksa " +
                "INNER JOIN pasien ON reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "INNER JOIN poliklinik ON reg_periksa.kd_poli=poliklinik.kd_poli " +
                "INNER JOIN dokter ON reg_periksa.kd_dokter=dokter.kd_dokter WHERE reg_periksa.no_rawat=?")) {
                psP.setString(1, noRawat);
                try (ResultSet rsP = psP.executeQuery()) {
                    if (rsP.next()) {
                        TJK.setText(rsP.getString("jk"));
                        TTglReg.setText(rsP.getString("tgl") + " " + rsP.getString("jam_reg"));
                        TPoli.setText(rsP.getString("nm_poli") + " / " + rsP.getString("nm_dokter"));
                    }
                }
            } catch (Exception ignored) {}
        }

        // Sinkronkan combobox kategori
        for (int i = 0; i < listKodeKategori.size(); i++) {
            if (listKodeKategori.get(i).equals(kode)) {
                cmbKategori.setSelectedIndex(i);
                break;
            }
        }

        // Muat isi berkas
        muatDokumenDariServerAsync(lokasi, kategori);
    }

    // =========================================================================
    // FITUR UPLOAD & SIMPAN BERKAS
    // =========================================================================

    private void pilihBerkas() {
        FileDialog dialog = new FileDialog(this, "Pilih Berkas Scan / Foto / PDF", FileDialog.LOAD);
        dialog.setMultipleMode(true);
        dialog.setFile("*.jpg;*.jpeg;*.png;*.pdf");
        dialog.setVisible(true);

        File[] files = dialog.getFiles();
        if (files != null && files.length > 0) {
            List<File> validFiles = new ArrayList<>();
            List<String> rejectedFiles = new ArrayList<>();
            for (File f : files) {
                if (isSupportedBerkasFile(f)) {
                    validFiles.add(f);
                } else {
                    rejectedFiles.add(f.getName());
                }
            }

            if (!rejectedFiles.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                    "File berikut diabaikan karena format tidak didukung (hanya JPG, JPEG, PNG, PDF):\n- " +
                    String.join("\n- ", rejectedFiles),
                    "Format Tidak Didukung", JOptionPane.WARNING_MESSAGE);
            }

            if (!validFiles.isEmpty()) {
                selectedFiles = validFiles.toArray(new File[0]);
                if (selectedFiles.length == 1) {
                    File f = selectedFiles[0];
                    txtFileStatus.setText(f.getName() + " (" + (f.length() / 1024) + " KB)");
                    pratinjauFileLokal(f);
                } else {
                    txtFileStatus.setText(selectedFiles.length + " file dipilih (klik Upload untuk kirim)");
                    pratinjauFileLokal(selectedFiles[0]);
                }
            }
        }
    }

    private boolean isSupportedBerkasFile(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        String name = file.getName().toLowerCase();
        return name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".pdf");
    }

    private void pratinjauFileLokal(File file) {
        try {
            byte[] bytes;
            try (FileInputStream fis = new FileInputStream(file)) {
                bytes = fis.readAllBytes();
            }
            tampilkanDokumen(bytes, file.getName(), "(Lokal Siap Diunggah)");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Gagal membaca berkas lokal: " + e.getMessage());
        }
    }

    private void uploadDanSimpan() {
        if (TNoRw.getText().trim().isEmpty() || TNoRM.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Pilih pasien terlebih dahulu!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TNoRw.requestFocus();
            return;
        }

        if (cmbKategori.getSelectedIndex() == -1 || listKodeKategori.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Pilih kategori berkas terlebih dahulu!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (selectedFiles == null || selectedFiles.length == 0) {
            JOptionPane.showMessageDialog(this, "Silakan pilih minimal satu file melalui tombol [Pilih File...]!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String kodeKategori = listKodeKategori.get(cmbKategori.getSelectedIndex());
        String noRawat = TNoRw.getText().trim();

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        BtnSimpan.setEnabled(false);

        SwingWorker<Integer, Void> worker = new SwingWorker<>() {
            int sukses = 0;
            int gagal = 0;
            final StringBuilder logError = new StringBuilder();

            @Override
            protected Integer doInBackground() {
                for (File file : selectedFiles) {
                    try {
                        String lokasiFile = prosesUploadKeServer(file, noRawat, kodeKategori);
                        if (!lokasiFile.isEmpty()) {
                            // Simpan record ke database jika belum ada
                            try (PreparedStatement psInsert = koneksi.prepareStatement(
                                "INSERT INTO berkas_digital_perawatan VALUES (?, ?, ?) " +
                                "ON DUPLICATE KEY UPDATE lokasi_file=VALUES(lokasi_file)")) {
                                psInsert.setString(1, noRawat);
                                psInsert.setString(2, kodeKategori);
                                psInsert.setString(3, lokasiFile);
                                psInsert.executeUpdate();
                                sukses++;
                            }
                        } else {
                            gagal++;
                            logError.append(file.getName()).append(": Gagal mengunggah berkas ke server\n");
                        }
                    } catch (Exception ex) {
                        gagal++;
                        logError.append(file.getName()).append(": ").append(ex.getMessage()).append("\n");
                    }
                }
                return sukses;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                BtnSimpan.setEnabled(true);
                selectedFiles = null;
                txtFileStatus.setText("Selesai (" + sukses + " berhasil" + (gagal > 0 ? ", " + gagal + " gagal" : "") + ")");

                if (gagal > 0) {
                    JOptionPane.showMessageDialog(DlgUploadBerkasDigital.this,
                        "Proses upload selesai dengan beberapa kendala:\n" +
                        "Berhasil: " + sukses + " berkas\n" +
                        "Gagal: " + gagal + " berkas\n\nDetail:\n" + logError.toString(),
                        "Laporan Upload", JOptionPane.WARNING_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(DlgUploadBerkasDigital.this,
                        "Berhasil mengunggah dan menyimpan " + sukses + " berkas digital!", "Sukses", JOptionPane.INFORMATION_MESSAGE);
                }

                tampilBerkas();
            }
        };
        worker.execute();
    }

    public static String prosesUploadKeServer(File file, String noRawat, String kode) throws Exception {
        // 1. Coba upload via REST API upload_api.php (HTTPS / HTTP)
        String[] protocols = new String[]{"https", "http"};
        for (String proto : protocols) {
            try {
                String targetUrl = proto + "://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() + "/berkasrawat/upload_api.php";
                String resp = kirimMultipart(targetUrl, file, noRawat, kode);
                if (resp.contains("\"lokasi_file\"")) {
                    int idx = resp.indexOf("\"lokasi_file\"");
                    int colon = resp.indexOf(":", idx);
                    int startQuote = resp.indexOf("\"", colon);
                    int endQuote = resp.indexOf("\"", startQuote + 1);
                    if (startQuote != -1 && endQuote != -1) {
                        return resp.substring(startQuote + 1, endQuote).replace("\\/", "/");
                    }
                }
            } catch (Exception ignored) {}
        }

        // 2. Coba simpan langsung ke direktori lokal webapps jika berjalan pada server lokal
        File[] uploadDirs = new File[]{
            new File("webapps/berkasrawat/pages/upload"),
            new File("../webapps/berkasrawat/pages/upload"),
            new File("C:/xampp/htdocs/" + koneksiDB.HYBRIDWEB() + "/berkasrawat/pages/upload"),
            new File("C:/xampp/htdocs/webapps/berkasrawat/pages/upload")
        };
        for (File dir : uploadDirs) {
            if (dir.exists() && dir.isDirectory() && dir.canWrite()) {
                String cleanNo = noRawat.replaceAll("[^a-zA-Z0-9]", "_");
                String ext = file.getName().substring(file.getName().lastIndexOf(".")).toLowerCase();
                String newName = cleanNo + "_" + kode + "_" + System.currentTimeMillis() + ext;
                File target = new File(dir, newName);
                try (FileInputStream fis = new FileInputStream(file); FileOutputStream fos = new FileOutputStream(target)) {
                    fis.transferTo(fos);
                }
                return "pages/upload/" + newName;
            }
        }

        throw new Exception("Server upload API tidak merespon dan direktori lokal tidak tersedia.");
    }

    private static String kirimMultipart(String targetUrl, File file, String noRawat, String kode) throws Exception {
        String boundary = "===" + System.currentTimeMillis() + "===";
        String LINE = "\r\n";
        String charset = "UTF-8";

        URL url = new URL(targetUrl);
        URLConnection rawConn = url.openConnection();
        if (rawConn instanceof HttpsURLConnection) {
            ((HttpsURLConnection) rawConn).setHostnameVerifier((h, s) -> true);
        }
        HttpURLConnection conn = (HttpURLConnection) rawConn;
        conn.setConnectTimeout(25000);
        conn.setReadTimeout(45000);
        conn.setUseCaches(false);
        conn.setDoOutput(true);
        conn.setDoInput(true);
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        conn.setRequestProperty("User-Agent", "SIMRS Khanza Native Swing");

        try (OutputStream os = conn.getOutputStream();
             PrintWriter writer = new PrintWriter(new OutputStreamWriter(os, charset), true)) {

            // Form fields
            tambahField(writer, "usere", koneksiDB.USERHYBRIDWEB(), boundary, LINE);
            tambahField(writer, "passwordte", koneksiDB.PASHYBRIDWEB(), boundary, LINE);
            tambahField(writer, "action", "upload", boundary, LINE);
            tambahField(writer, "no_rawat", noRawat, boundary, LINE);
            tambahField(writer, "kode", kode, boundary, LINE);

            // File field
            writer.append("--").append(boundary).append(LINE);
            writer.append("Content-Disposition: form-data; name=\"file\"; filename=\"").append(file.getName()).append("\"").append(LINE);
            String mime = URLConnection.guessContentTypeFromName(file.getName());
            if (mime == null) mime = "application/octet-stream";
            writer.append("Content-Type: ").append(mime).append(LINE);
            writer.append("Content-Transfer-Encoding: binary").append(LINE);
            writer.append(LINE);
            writer.flush();

            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = fis.read(buf)) != -1) {
                    os.write(buf, 0, len);
                }
                os.flush();
            }

            writer.append(LINE);
            writer.append("--").append(boundary).append("--").append(LINE);
            writer.flush();
        }

        int respCode = conn.getResponseCode();
        InputStream is = (respCode >= 200 && respCode < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, charset))) {
            String l;
            while ((l = reader.readLine()) != null) {
                sb.append(l);
            }
        }
        conn.disconnect();

        if (respCode != 200) {
            throw new Exception("HTTP " + respCode + ": " + sb.toString());
        }
        return sb.toString();
    }

    private static void tambahField(PrintWriter writer, String name, String val, String boundary, String line) {
        writer.append("--").append(boundary).append(line);
        writer.append("Content-Disposition: form-data; name=\"").append(name).append("\"").append(line);
        writer.append("Content-Type: text/plain; charset=UTF-8").append(line);
        writer.append(line);
        writer.append(val).append(line);
        writer.flush();
    }

    // =========================================================================
    // FITUR HAPUS & GABUNG PDF
    // =========================================================================

    private void hapusBerkas() {
        if (!akses.gethapus_berkas_digital_perawatan()) {
            JOptionPane.showMessageDialog(this, "Anda tidak memiliki hak akses untuk menghapus berkas digital perawatan!", "Akses Ditolak", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int row = tbBerkas.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Pilih berkas pada tabel yang ingin dihapus!", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String noRawat = tabMode.getValueAt(row, 0).toString();
        String kode = tabMode.getValueAt(row, 3).toString();
        String namaKategori = tabMode.getValueAt(row, 4).toString();
        String lokasiFile = tabMode.getValueAt(row, 5).toString();

        if (JOptionPane.showConfirmDialog(this,
                "Apakah Anda yakin ingin menghapus berkas [" + namaKategori + " : " + lokasiFile + "]?",
                "Konfirmasi Hapus", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {

            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                // 1. Hapus record database
                try (PreparedStatement psDel = koneksi.prepareStatement(
                    "DELETE FROM berkas_digital_perawatan WHERE no_rawat=? AND kode=? AND lokasi_file=?")) {
                    psDel.setString(1, noRawat);
                    psDel.setString(2, kode);
                    psDel.setString(3, lokasiFile);
                    psDel.executeUpdate();
                }

                // 2. Coba hapus fisik via API / lokal
                hapusFisikBerkas(lokasiFile);

                JOptionPane.showMessageDialog(this, "Berkas digital berhasil dihapus!");
                tampilBerkas();
            } catch (Exception e) {
                System.out.println("Error hapus berkas: " + e);
                JOptionPane.showMessageDialog(this, "Gagal menghapus berkas: " + e.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
            } finally {
                setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    private void hapusFisikBerkas(String lokasiFile) {
        // Coba hapus file lokal jika ada
        File[] localCandidates = new File[]{
            new File("webapps/berkasrawat/" + lokasiFile),
            new File("C:/xampp/htdocs/" + koneksiDB.HYBRIDWEB() + "/berkasrawat/" + lokasiFile)
        };
        for (File f : localCandidates) {
            if (f.exists() && f.isFile()) {
                f.delete();
            }
        }

        // Panggil API penghapusan server
        String[] protocols = new String[]{"https", "http"};
        for (String proto : protocols) {
            try {
                String urlTarget = proto + "://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() +
                                   "/berkasrawat/upload_api.php?action=delete&usere=" + URLEncoder.encode(koneksiDB.USERHYBRIDWEB(), "UTF-8") +
                                   "&passwordte=" + URLEncoder.encode(koneksiDB.PASHYBRIDWEB(), "UTF-8") +
                                   "&lokasi_file=" + URLEncoder.encode(lokasiFile, "UTF-8");
                URL url = new URL(urlTarget);
                URLConnection conn = url.openConnection();
                if (conn instanceof HttpsURLConnection) {
                    ((HttpsURLConnection) conn).setHostnameVerifier((h, s) -> true);
                }
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                if (conn instanceof HttpURLConnection) {
                    ((HttpURLConnection) conn).getResponseCode();
                }
                break;
            } catch (Exception ignored) {}
        }
    }

    private void gabungPDF() {
        String noRawat = TNoRw.getText().trim();
        if (noRawat.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Silakan pilih pasien / No. Rawat terlebih dahulu!");
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            String sql = "SELECT berkas_digital_perawatan.lokasi_file, master_berkas_digital.nama " +
                         "FROM berkas_digital_perawatan " +
                         "INNER JOIN master_berkas_digital ON berkas_digital_perawatan.kode = master_berkas_digital.kode " +
                         "WHERE berkas_digital_perawatan.no_rawat = ? AND LOWER(berkas_digital_perawatan.lokasi_file) LIKE '%.pdf' " +
                         "ORDER BY master_berkas_digital.nama ASC";
            ps = koneksi.prepareStatement(sql);
            ps.setString(1, noRawat);
            rs = ps.executeQuery();

            PDFMergerUtility ut = new PDFMergerUtility();
            ByteArrayOutputStream mergedOut = new ByteArrayOutputStream();
            ut.setDestinationStream(mergedOut);

            int hitung = 0;
            List<InputStream> streamsToClose = new ArrayList<>();
            while (rs.next()) {
                String lokasi = rs.getString("lokasi_file");
                try {
                    InputStream is = getFileStream(lokasi);
                    streamsToClose.add(is);
                    ut.addSource(is);
                    hitung++;
                } catch (Exception exStream) {
                    System.out.println("Gagal membaca sumber PDF [" + lokasi + "]: " + exStream);
                }
            }
            rs.close();
            ps.close();

            if (hitung == 0) {
                JOptionPane.showMessageDialog(this, "Tidak ditemukan berkas berekstensi PDF yang dapat digabung untuk pasien ini.");
                setCursor(Cursor.getDefaultCursor());
                return;
            }

            ut.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly());
            for (InputStream is : streamsToClose) {
                try { is.close(); } catch (Exception ignored) {}
            }

            byte[] mergedBytes = mergedOut.toByteArray();
            String cleanNo = noRawat.replaceAll("[^a-zA-Z0-9]", "_");
            String mergedName = "Gabung_PDF_" + cleanNo + ".pdf";

            // Simpan juga ke file lokal
            File target = new File(System.getProperty("user.dir") + File.separator + mergedName);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(mergedBytes);
            }

            // Langsung tampilkan di Viewer!
            tampilkanDokumen(mergedBytes, mergedName, hitung + " Berkas PDF Digabung");

            JOptionPane.showMessageDialog(this,
                "Berhasil menggabungkan " + hitung + " dokumen PDF!\nDokumen telah dimuat di layar pratinjau.",
                "Selesai", JOptionPane.INFORMATION_MESSAGE);

        } catch (Exception ex) {
            System.out.println("Error gabungPDF: " + ex);
            JOptionPane.showMessageDialog(this, "Gagal menggabungkan berkas PDF: " + ex.getMessage(), "Kesalahan", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }
}
