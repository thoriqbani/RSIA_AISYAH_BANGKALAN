/*
 * Monitoring Kirim SatuSehat Per Pasien
 *
 * Dashboard laporan (read-only, tidak pernah mengirim apapun ke SatuSehat)
 * untuk memantau kelengkapan pengiriman 67 tahapan resource SatuSehat per
 * pasien, detail tahapan per pasien, log mentah tiap percobaan kirim, dan
 * ringkasan pesan gagal. Sumber data: tabel log_satusehat (diisi oleh
 * LogSatuSehat.catat() dari SatuSehatKirim*.java) dan referensi_tahapan_satusehat.
 *
 * Created on 2026-08-23
 */

package bridging;

import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * Dialog untuk memonitor kelengkapan pengiriman data SatuSehat per pasien
 * secara komprehensif (murni SELECT, tidak ada kirim data ke SatuSehat).
 *
 * @author SIMRS Khanza
 */
public final class SatuSehatMonitoring extends javax.swing.JDialog {
    private final DefaultTableModel tabMode, tabMode2, tabMode3, tabMode4;
    private validasi Valid = new validasi();
    private sekuel Sequel = new sekuel();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps, ps2;
    private ResultSet rs, rs2;
    private int i = 0;
    private int totalTahapan = 67;

    // Counters ringkasan Tab 1
    private int totalPasien = 0, jmlLengkap = 0, jmlSebagian = 0, jmlBelumAda = 0;

    private SimpleDateFormat dbFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private SimpleDateFormat tampilFormat = new SimpleDateFormat("dd-MM-yyyy HH:mm");

    /** Creates new form SatuSehatMonitoring
     * @param parent
     * @param modal */
    public SatuSehatMonitoring(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(8, 1);
        setSize(928, 674);

        try {
            String jml = Sequel.cariIsi("select count(*) from referensi_tahapan_satusehat");
            if (jml != null && !jml.equals("")) {
                totalTahapan = Integer.parseInt(jml);
            }
        } catch (Exception e) {
            totalTahapan = 67;
        }

        // Tab 1: Monitoring Per Pasien
        tabMode = new DefaultTableModel(null, new Object[]{
            "No", "No.Rawat", "No.RM", "Nama Pasien", "Poli", "Dokter", "Tgl Registrasi",
            "Jml Terkirim", "Status", "Terakhir Kirim"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbMonitoring.setModel(tabMode);
        tbMonitoring.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbMonitoring.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 10; i++) {
            TableColumn column = tbMonitoring.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(30);   // No
            } else if (i == 1) {
                column.setPreferredWidth(105);  // No.Rawat
            } else if (i == 2) {
                column.setPreferredWidth(95);   // No.RM
            } else if (i == 3) {
                column.setPreferredWidth(160);  // Nama Pasien
            } else if (i == 4) {
                column.setPreferredWidth(120);  // Poli
            } else if (i == 5) {
                column.setPreferredWidth(150);  // Dokter
            } else if (i == 6) {
                column.setPreferredWidth(120);  // Tgl Registrasi
            } else if (i == 7) {
                column.setPreferredWidth(80);   // Jml Terkirim
            } else if (i == 8) {
                column.setPreferredWidth(90);   // Status
            } else if (i == 9) {
                column.setPreferredWidth(210);  // Terakhir Kirim
            }
        }
        tbMonitoring.setDefaultRenderer(Object.class, new MonitoringCellRenderer());

        // Tab 2: Detail Tahapan Pasien
        tabMode2 = new DefaultTableModel(null, new Object[]{
            "Kategori", "Tahapan/Resource", "Status", "Tanggal Kirim", "Jam Kirim", "Oleh", "Percobaan Ke-", "Pesan Error"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbDetail.setModel(tabMode2);
        tbDetail.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbDetail.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 8; i++) {
            TableColumn column = tbDetail.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(130);  // Kategori
            } else if (i == 1) {
                column.setPreferredWidth(220);  // Tahapan/Resource
            } else if (i == 2) {
                column.setPreferredWidth(100);  // Status
            } else if (i == 3) {
                column.setPreferredWidth(95);   // Tanggal Kirim
            } else if (i == 4) {
                column.setPreferredWidth(75);   // Jam Kirim
            } else if (i == 5) {
                column.setPreferredWidth(90);   // Oleh
            } else if (i == 6) {
                column.setPreferredWidth(85);   // Percobaan Ke-
            } else if (i == 7) {
                column.setPreferredWidth(300);  // Pesan Error
            }
        }
        tbDetail.setDefaultRenderer(Object.class, new DetailCellRenderer());

        // Tab 3: Log Mentah SatuSehat
        tabMode3 = new DefaultTableModel(null, new Object[]{
            "No.Rawat", "Nama Pasien", "Jenis Resource", "Aksi", "Tanggal", "Status", "Pesan Error", "Oleh", "Percobaan Ke-"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbLogMentah.setModel(tabMode3);
        tbLogMentah.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbLogMentah.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 9; i++) {
            TableColumn column = tbLogMentah.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(105);  // No.Rawat
            } else if (i == 1) {
                column.setPreferredWidth(150);  // Nama Pasien
            } else if (i == 2) {
                column.setPreferredWidth(150);  // Jenis Resource
            } else if (i == 3) {
                column.setPreferredWidth(65);   // Aksi
            } else if (i == 4) {
                column.setPreferredWidth(135);  // Tanggal
            } else if (i == 5) {
                column.setPreferredWidth(70);   // Status
            } else if (i == 6) {
                column.setPreferredWidth(260);  // Pesan Error
            } else if (i == 7) {
                column.setPreferredWidth(90);   // Oleh
            } else if (i == 8) {
                column.setPreferredWidth(85);   // Percobaan Ke-
            }
        }
        tbLogMentah.setDefaultRenderer(Object.class, new LogMentahCellRenderer());

        // Tab 4: Ringkasan Kegagalan
        tabMode4 = new DefaultTableModel(null, new Object[]{
            "No", "Jenis Resource", "Pesan Gagal", "Jumlah"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbRingkasan.setModel(tabMode4);
        tbRingkasan.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbRingkasan.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 4; i++) {
            TableColumn column = tbRingkasan.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(30);   // No
            } else if (i == 1) {
                column.setPreferredWidth(160);  // Jenis Resource
            } else if (i == 2) {
                column.setPreferredWidth(560);  // Pesan Gagal
            } else if (i == 3) {
                column.setPreferredWidth(90);   // Jumlah
            }
        }
        tbRingkasan.setDefaultRenderer(Object.class, new RingkasanCellRenderer());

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
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {

        TabRawat = new javax.swing.JTabbedPane();
        internalFrame1 = new widget.InternalFrame();
        Scroll1 = new widget.ScrollPane();
        tbMonitoring = new widget.Table();
        panelRingkasan = new widget.panelisi();
        lblTotalPasien = new widget.Label();
        lblLengkap = new widget.Label();
        lblSebagian = new widget.Label();
        lblBelumAda = new widget.Label();
        lblInfoDetail = new widget.Label();
        internalFrame2 = new widget.InternalFrame();
        Scroll2 = new widget.ScrollPane();
        tbDetail = new widget.Table();
        panelDetailHeader = new widget.panelisi();
        lblNoRawatDetail = new widget.Label();
        internalFrame3 = new widget.InternalFrame();
        Scroll3 = new widget.ScrollPane();
        tbLogMentah = new widget.Table();
        internalFrame4 = new widget.InternalFrame();
        Scroll4 = new widget.ScrollPane();
        tbRingkasan = new widget.Table();
        panelGlass9 = new widget.panelisi();
        jLabel19 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel21 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel6 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        BtnAll = new widget.Button();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnKeluar = new widget.Button();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        TabRawat.setBackground(new Color(255, 255, 254));
        TabRawat.setBorder(javax.swing.BorderFactory.createLineBorder(new Color(241, 246, 236)));
        TabRawat.setForeground(new Color(50, 50, 50));
        TabRawat.setFont(new Font("Tahoma", 0, 11));
        TabRawat.setName("TabRawat");

        // Tab 1: Monitoring Per Pasien
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(240, 245, 235)),
            "::[ Monitoring Kelengkapan Kirim SatuSehat Per Pasien ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new BorderLayout(1, 1));

        Scroll1.setName("Scroll1");
        Scroll1.setOpaque(true);

        tbMonitoring.setToolTipText("Klik baris untuk melihat detail tahapan SatuSehat pasien ini");
        tbMonitoring.setName("tbMonitoring");
        tbMonitoring.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tbMonitoringMouseClicked(evt);
            }
        });
        Scroll1.setViewportView(tbMonitoring);

        internalFrame1.add(Scroll1, BorderLayout.CENTER);

        panelRingkasan.setName("panelRingkasan");
        panelRingkasan.setPreferredSize(new Dimension(44, 44));
        panelRingkasan.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        lblTotalPasien.setForeground(new Color(50, 50, 50));
        lblTotalPasien.setText("Total: 0");
        lblTotalPasien.setName("lblTotalPasien");
        lblTotalPasien.setPreferredSize(new Dimension(65, 23));
        panelRingkasan.add(lblTotalPasien);

        lblLengkap.setForeground(new Color(0, 153, 0));
        lblLengkap.setText("Lengkap: 0");
        lblLengkap.setName("lblLengkap");
        lblLengkap.setPreferredSize(new Dimension(80, 23));
        panelRingkasan.add(lblLengkap);

        lblSebagian.setForeground(new Color(230, 190, 0));
        lblSebagian.setText("Sebagian: 0");
        lblSebagian.setName("lblSebagian");
        lblSebagian.setPreferredSize(new Dimension(85, 23));
        panelRingkasan.add(lblSebagian);

        lblBelumAda.setForeground(new Color(128, 128, 128));
        lblBelumAda.setText("Belum Ada: 0");
        lblBelumAda.setName("lblBelumAda");
        lblBelumAda.setPreferredSize(new Dimension(90, 23));
        panelRingkasan.add(lblBelumAda);

        lblInfoDetail.setForeground(new Color(0, 102, 204));
        lblInfoDetail.setText("← Klik baris untuk lihat detail tahapan di Tab 2");
        lblInfoDetail.setName("lblInfoDetail");
        lblInfoDetail.setPreferredSize(new Dimension(300, 23));
        panelRingkasan.add(lblInfoDetail);

        internalFrame1.add(panelRingkasan, BorderLayout.PAGE_START);
        TabRawat.addTab("::[ Monitoring Per Pasien ]::", internalFrame1);

        // Tab 2: Detail Tahapan Pasien
        internalFrame2.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(240, 245, 235)),
            "::[ Detail Tahapan Pasien ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame2.setName("internalFrame2");
        internalFrame2.setLayout(new BorderLayout(1, 1));

        panelDetailHeader.setName("panelDetailHeader");
        panelDetailHeader.setPreferredSize(new Dimension(44, 30));
        panelDetailHeader.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 5));

        lblNoRawatDetail.setForeground(new Color(50, 50, 50));
        lblNoRawatDetail.setFont(new Font("Tahoma", 1, 11));
        lblNoRawatDetail.setText("No.Rawat : -  (klik baris di Tab 1 terlebih dahulu)");
        lblNoRawatDetail.setName("lblNoRawatDetail");
        lblNoRawatDetail.setPreferredSize(new Dimension(500, 23));
        panelDetailHeader.add(lblNoRawatDetail);

        internalFrame2.add(panelDetailHeader, BorderLayout.PAGE_START);

        Scroll2.setName("Scroll2");
        Scroll2.setOpaque(true);

        tbDetail.setToolTipText("Detail 67 tahapan resource SatuSehat untuk pasien terpilih");
        tbDetail.setName("tbDetail");
        Scroll2.setViewportView(tbDetail);

        internalFrame2.add(Scroll2, BorderLayout.CENTER);
        TabRawat.addTab("::[ Detail Tahapan Pasien ]::", internalFrame2);

        // Tab 3: Log Mentah SatuSehat
        internalFrame3.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(240, 245, 235)),
            "::[ Log Mentah SatuSehat ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame3.setName("internalFrame3");
        internalFrame3.setLayout(new BorderLayout(1, 1));

        Scroll3.setName("Scroll3");
        Scroll3.setOpaque(true);

        tbLogMentah.setToolTipText("Histori mentah tiap percobaan kirim/update resource ke SatuSehat");
        tbLogMentah.setName("tbLogMentah");
        Scroll3.setViewportView(tbLogMentah);

        internalFrame3.add(Scroll3, BorderLayout.CENTER);
        TabRawat.addTab("::[ Log Mentah SatuSehat ]::", internalFrame3);

        // Tab 4: Ringkasan Kegagalan
        internalFrame4.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(240, 245, 235)),
            "::[ Ringkasan Kegagalan ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame4.setName("internalFrame4");
        internalFrame4.setLayout(new BorderLayout(1, 1));

        Scroll4.setName("Scroll4");
        Scroll4.setOpaque(true);

        tbRingkasan.setToolTipText("Rekap pesan gagal per jenis resource, diurutkan dari yang paling sering");
        tbRingkasan.setName("tbRingkasan");
        Scroll4.setViewportView(tbRingkasan);

        internalFrame4.add(Scroll4, BorderLayout.CENTER);
        TabRawat.addTab("::[ Ringkasan Kegagalan ]::", internalFrame4);

        getContentPane().add(TabRawat, BorderLayout.CENTER);

        // Panel bawah: filter dan tombol
        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        jLabel19.setText("Tanggal :");
        jLabel19.setName("jLabel19");
        jLabel19.setPreferredSize(new Dimension(55, 23));
        panelGlass9.add(jLabel19);

        DTPCari1.setForeground(new Color(50, 70, 50));
        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"23-08-2026"}));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setOpaque(false);
        DTPCari1.setPreferredSize(new Dimension(90, 23));
        panelGlass9.add(DTPCari1);

        jLabel21.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel21.setText("s.d.");
        jLabel21.setName("jLabel21");
        jLabel21.setPreferredSize(new Dimension(23, 23));
        panelGlass9.add(jLabel21);

        DTPCari2.setForeground(new Color(50, 70, 50));
        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"23-08-2026"}));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new Dimension(90, 23));
        panelGlass9.add(DTPCari2);

        jLabel6.setText("Key Word :");
        jLabel6.setName("jLabel6");
        jLabel6.setPreferredSize(new Dimension(70, 23));
        panelGlass9.add(jLabel6);

        TCari.setName("TCari");
        TCari.setPreferredSize(new Dimension(150, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('2');
        BtnCari.setToolTipText("Alt+2");
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        BtnCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnCariKeyPressed(evt);
            }
        });
        panelGlass9.add(BtnCari);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new Dimension(28, 23));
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
        panelGlass9.add(BtnAll);

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new Dimension(55, 23));
        panelGlass9.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new Dimension(50, 23));
        panelGlass9.add(LCount);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new Dimension(28, 23));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        BtnKeluar.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnKeluarKeyPressed(evt);
            }
        });
        panelGlass9.add(BtnKeluar);

        getContentPane().add(panelGlass9, BorderLayout.PAGE_END);

        pack();
    }

    // === EVENT HANDLERS ===

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    private void BtnKeluarKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            dispose();
        } else {
            Valid.pindah(evt, BtnCari, TCari);
        }
    }

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            BtnCariActionPerformed(null);
        } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
            BtnCari.requestFocus();
        } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_UP) {
            BtnKeluar.requestFocus();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnCariActionPerformed(null);
        } else {
            Valid.pindah(evt, TCari, BtnAll);
        }
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            TCari.setText("");
            tampil();
        } else {
            Valid.pindah(evt, BtnCari, BtnKeluar);
        }
    }

    private void tbMonitoringMouseClicked(java.awt.event.MouseEvent evt) {
        if (tbMonitoring.getSelectedRow() != -1) {
            String noRawat = tabMode.getValueAt(tbMonitoring.getSelectedRow(), 1).toString();
            tampilDetail(noRawat);
            TabRawat.setSelectedIndex(1); // pindah ke tab Detail Tahapan Pasien
        }
    }

    // === MAIN DATA METHODS ===

    private void tampil() {
        Valid.tabelKosong(tabMode);
        totalPasien = 0;
        jmlLengkap = 0;
        jmlSebagian = 0;
        jmlBelumAda = 0;

        int nomor = 0;

        try {
            ps = koneksi.prepareStatement(
                "SELECT reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, reg_periksa.tgl_registrasi, " +
                "poliklinik.nm_poli, dokter.nm_dokter " +
                "FROM reg_periksa INNER JOIN pasien ON reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "INNER JOIN poliklinik ON reg_periksa.kd_poli=poliklinik.kd_poli " +
                "INNER JOIN dokter ON reg_periksa.kd_dokter=dokter.kd_dokter " +
                "WHERE reg_periksa.tgl_registrasi BETWEEN ? AND ? " +
                (TCari.getText().equals("") ? "" :
                "AND (reg_periksa.no_rawat LIKE ? OR reg_periksa.no_rkm_medis LIKE ? OR pasien.nm_pasien LIKE ? OR " +
                "poliklinik.nm_poli LIKE ? OR dokter.nm_dokter LIKE ?) ") +
                "ORDER BY reg_periksa.tgl_registrasi DESC, reg_periksa.jam_reg DESC");

            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText() + "%");
                    ps.setString(4, "%" + TCari.getText() + "%");
                    ps.setString(5, "%" + TCari.getText() + "%");
                    ps.setString(6, "%" + TCari.getText() + "%");
                    ps.setString(7, "%" + TCari.getText() + "%");
                }

                rs = ps.executeQuery();
                while (rs.next()) {
                    nomor++;
                    String noRawat = rs.getString("no_rawat");
                    String noRM = rs.getString("no_rkm_medis");
                    String nmPasien = rs.getString("nm_pasien");
                    String tglReg = rs.getString("tgl_registrasi");
                    String nmPoli = rs.getString("nm_poli");
                    String nmDokter = rs.getString("nm_dokter");

                    prosesMonitoringPasien(nomor, noRawat, noRM, nmPasien, tglReg, nmPoli, nmDokter);
                }
            } catch (Exception e) {
                System.out.println("Notif query reg_periksa: " + e);
            } finally {
                if (rs != null) { rs.close(); }
                if (ps != null) { ps.close(); }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }

        LCount.setText("" + tabMode.getRowCount());
        lblTotalPasien.setText("Total: " + totalPasien);
        lblLengkap.setText("Lengkap: " + jmlLengkap);
        lblSebagian.setText("Sebagian: " + jmlSebagian);
        lblBelumAda.setText("Belum Ada: " + jmlBelumAda);

        tampilLogMentah();
        tampilRingkasanPesan();
    }

    /**
     * Hitung jumlah tahapan sukses terkirim dan waktu kirim terakhir untuk
     * satu pasien, lalu tambahkan satu baris ke tab Monitoring Per Pasien.
     */
    private void prosesMonitoringPasien(int nomor, String noRawat, String noRM, String nmPasien,
            String tglReg, String nmPoli, String nmDokter) {
        totalPasien++;

        int jmlTerkirim = 0;
        try {
            String jml = Sequel.cariIsi(
                "select count(distinct jenis_resource) from log_satusehat where no_rawat=? and status='SUKSES'", noRawat);
            if (jml != null && !jml.equals("")) {
                jmlTerkirim = Integer.parseInt(jml);
            }
        } catch (Exception e) {
            jmlTerkirim = 0;
        }

        String status;
        if (jmlTerkirim <= 0) {
            status = "Belum Ada";
            jmlBelumAda++;
        } else if (jmlTerkirim >= totalTahapan) {
            status = "Lengkap";
            jmlLengkap++;
        } else {
            status = "Sebagian";
            jmlSebagian++;
        }

        String terakhirKirim = "-";
        try {
            ps2 = koneksi.prepareStatement(
                "SELECT tanggal,user FROM log_satusehat WHERE no_rawat=? ORDER BY tanggal DESC LIMIT 1");
            ps2.setString(1, noRawat);
            rs2 = ps2.executeQuery();
            if (rs2.next()) {
                String tgl = rs2.getString("tanggal");
                String usr = rs2.getString("user");
                if (tgl != null && !tgl.equals("")) {
                    terakhirKirim = formatTanggalIndo(tgl) + " oleh " + (usr == null || usr.equals("") ? "-" : usr);
                }
            }
        } catch (Exception e) {
            System.out.println("Notif query terakhir kirim: " + e);
        } finally {
            try { if (rs2 != null) { rs2.close(); } } catch (Exception e) { /* abaikan */ }
            try { if (ps2 != null) { ps2.close(); } } catch (Exception e) { /* abaikan */ }
        }

        tabMode.addRow(new Object[]{
            nomor, noRawat, noRM, nmPasien, nmPoli, nmDokter, tglReg,
            jmlTerkirim + "/" + totalTahapan, status, terakhirKirim
        });
    }

    /**
     * Tampilkan detail 67 tahapan (referensi_tahapan_satusehat) untuk satu
     * pasien di tab 2, di-LEFT JOIN ke log terakhir per tahapan.
     */
    private void tampilDetail(String noRawat) {
        Valid.tabelKosong(tabMode2);
        lblNoRawatDetail.setText("No.Rawat : " + noRawat);

        try {
            ps = koneksi.prepareStatement(
                "SELECT kode,nama_tahapan,kategori FROM referensi_tahapan_satusehat ORDER BY urutan");
            try {
                rs = ps.executeQuery();
                while (rs.next()) {
                    String kode = rs.getString("kode");
                    String kategori = rs.getString("kategori");
                    String namaTahapan = rs.getString("nama_tahapan");

                    String statusLog = "✗ Belum Dicoba";
                    String tglKirim = "-";
                    String jamKirim = "-";
                    String oleh = "-";
                    String percobaan = "-";
                    String pesanError = "";

                    try {
                        ps2 = koneksi.prepareStatement(
                            "SELECT tanggal,status,error_exception,percobaan_ke,user FROM log_satusehat " +
                            "WHERE no_rawat=? AND jenis_resource=? ORDER BY tanggal DESC LIMIT 1");
                        ps2.setString(1, noRawat);
                        ps2.setString(2, kode);
                        rs2 = ps2.executeQuery();
                        if (rs2.next()) {
                            String statusDb = rs2.getString("status");
                            String tanggal = rs2.getString("tanggal");
                            oleh = rs2.getString("user");
                            percobaan = rs2.getString("percobaan_ke");
                            pesanError = rs2.getString("error_exception");
                            if (oleh == null) { oleh = "-"; }
                            if (percobaan == null) { percobaan = "-"; }
                            if (pesanError == null) { pesanError = ""; }
                            if (tanggal != null && !tanggal.equals("")) {
                                tglKirim = formatTanggalIndo(tanggal);
                                try {
                                    jamKirim = tanggal.substring(11);
                                } catch (Exception ex) {
                                    jamKirim = "-";
                                }
                            }
                            if ("SUKSES".equals(statusDb)) {
                                statusLog = "✓ Terkirim";
                            } else if ("GAGAL".equals(statusDb)) {
                                statusLog = "⚠ Gagal";
                            } else {
                                statusLog = "✗ Belum Dicoba";
                            }
                        }
                    } catch (Exception e) {
                        System.out.println("Notif query log per tahapan: " + e);
                    } finally {
                        try { if (rs2 != null) { rs2.close(); } } catch (Exception e) { /* abaikan */ }
                        try { if (ps2 != null) { ps2.close(); } } catch (Exception e) { /* abaikan */ }
                    }

                    tabMode2.addRow(new Object[]{
                        kategori, namaTahapan, statusLog, tglKirim, jamKirim, oleh, percobaan, pesanError
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif query referensi_tahapan_satusehat: " + e);
            } finally {
                if (rs != null) { rs.close(); }
                if (ps != null) { ps.close(); }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
    }

    /**
     * Tampilkan log mentah (histori asli tiap percobaan kirim/update resource
     * SatuSehat) di tab 3.
     */
    private void tampilLogMentah() {
        Valid.tabelKosong(tabMode3);
        try {
            ps = koneksi.prepareStatement(
                "SELECT log_satusehat.no_rawat, pasien.nm_pasien, log_satusehat.jenis_resource, log_satusehat.aksi, " +
                "log_satusehat.tanggal, log_satusehat.status, log_satusehat.error_exception, log_satusehat.user, log_satusehat.percobaan_ke " +
                "FROM log_satusehat " +
                "LEFT JOIN reg_periksa ON log_satusehat.no_rawat=reg_periksa.no_rawat " +
                "LEFT JOIN pasien ON reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "WHERE log_satusehat.tanggal BETWEEN ? AND ? " +
                (TCari.getText().equals("") ? "" :
                "AND (log_satusehat.no_rawat LIKE ? OR log_satusehat.jenis_resource LIKE ? OR log_satusehat.response_message LIKE ?) ") +
                "ORDER BY log_satusehat.tanggal DESC");
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00");
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59");
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText() + "%");
                    ps.setString(4, "%" + TCari.getText() + "%");
                    ps.setString(5, "%" + TCari.getText() + "%");
                }

                rs = ps.executeQuery();
                while (rs.next()) {
                    String nmPasien = rs.getString("nm_pasien");
                    tabMode3.addRow(new Object[]{
                        rs.getString("no_rawat"), (nmPasien == null ? "-" : nmPasien),
                        rs.getString("jenis_resource"), rs.getString("aksi"), rs.getString("tanggal"),
                        rs.getString("status"), rs.getString("error_exception"), rs.getString("user"),
                        rs.getString("percobaan_ke")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif query log_satusehat: " + e);
            } finally {
                if (rs != null) { rs.close(); }
                if (ps != null) { ps.close(); }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
    }

    /**
     * Tampilkan ringkasan pesan gagal (per jenis resource + pesan, diurutkan
     * dari yang paling sering) di tab 4, termasuk baris Grand Total.
     */
    private void tampilRingkasanPesan() {
        Valid.tabelKosong(tabMode4);
        try {
            ps = koneksi.prepareStatement(
                "SELECT jenis_resource, response_message, COUNT(*) as jml FROM log_satusehat " +
                "WHERE tanggal BETWEEN ? AND ? AND status='GAGAL' " +
                "GROUP BY jenis_resource, response_message ORDER BY jml DESC");
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00");
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59");

                rs = ps.executeQuery();
                int nomor = 0;
                int grandTotal = 0;
                while (rs.next()) {
                    nomor++;
                    String jenis = rs.getString("jenis_resource");
                    String pesan = rs.getString("response_message");
                    int jml = rs.getInt("jml");
                    grandTotal += jml;
                    tabMode4.addRow(new Object[]{
                        nomor, jenis, (pesan == null || pesan.isEmpty() ? "(kosong)" : pesan), jml
                    });
                }
                tabMode4.addRow(new Object[]{"", "", "Grand Total", grandTotal});
            } catch (Exception e) {
                System.out.println("Notif query ringkasan pesan: " + e);
            } finally {
                if (rs != null) { rs.close(); }
                if (ps != null) { ps.close(); }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
    }

    /**
     * Format tanggal datetime MySQL ("yyyy-MM-dd HH:mm:ss") menjadi "dd-MM-yyyy HH:mm".
     */
    private String formatTanggalIndo(String tgl) {
        try {
            Date d = dbFormat.parse(tgl);
            return tampilFormat.format(d);
        } catch (Exception e) {
            return tgl;
        }
    }

    // === CUSTOM CELL RENDERERS (pewarnaan status per tab, sama seperti
    // BPJSMonitoringTaskID: blok warna solid + teks kontras) ===

    // Sama persis dengan pasangan warna di BPJSMonitoringTaskID.java
    private static final Color HIJAU_BG = new Color(119, 221, 119);
    private static final Color HIJAU_FG = new Color(245, 255, 245);
    private static final Color GOLD_BG = new Color(230, 190, 0);
    private static final Color GOLD_FG = new Color(70, 50, 0);
    private static final Color MERAH_BG = new Color(200, 0, 0);
    private static final Color MERAH_FG = new Color(255, 230, 230);
    private static final Color ABU_BG = new Color(152, 152, 156);
    private static final Color ABU_FG = new Color(245, 245, 255);

    /**
     * Renderer Tab 1 (Monitoring): kolom Status diwarnai Lengkap=hijau,
     * Sebagian=gold, Belum Ada=abu.
     */
    private static class MonitoringCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(SwingConstants.LEFT);

            if (row % 2 == 1) {
                c.setBackground(new Color(255, 244, 244));
            } else {
                c.setBackground(Color.WHITE);
            }
            c.setForeground(new Color(50, 50, 50));

            if (column == 7 || column == 8) {
                setHorizontalAlignment(SwingConstants.CENTER);
            }
            if (column == 8) {
                String status = value == null ? "" : value.toString();
                switch (status) {
                    case "Lengkap": c.setBackground(HIJAU_BG); c.setForeground(HIJAU_FG); break;
                    case "Sebagian": c.setBackground(GOLD_BG); c.setForeground(GOLD_FG); break;
                    case "Belum Ada": c.setBackground(ABU_BG); c.setForeground(ABU_FG); break;
                    default: break;
                }
            }
            return c;
        }
    }

    /**
     * Renderer Tab 2 (Detail Tahapan): kolom Status diwarnai
     * Terkirim=hijau, Gagal=merah, Belum Dicoba=abu.
     */
    private static class DetailCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(SwingConstants.LEFT);

            if (row % 2 == 1) {
                c.setBackground(new Color(255, 244, 244));
            } else {
                c.setBackground(Color.WHITE);
            }
            c.setForeground(new Color(50, 50, 50));

            if (column == 2) {
                setHorizontalAlignment(SwingConstants.CENTER);
                String teks = value == null ? "" : value.toString();
                if (teks.startsWith("✓")) {
                    c.setBackground(HIJAU_BG); c.setForeground(HIJAU_FG);
                } else if (teks.startsWith("⚠")) {
                    c.setBackground(MERAH_BG); c.setForeground(MERAH_FG);
                } else if (teks.startsWith("✗")) {
                    c.setBackground(ABU_BG); c.setForeground(ABU_FG);
                }
            }
            return c;
        }
    }

    /**
     * Renderer Tab 3 (Log Mentah): kolom Status diwarnai SUKSES=hijau, GAGAL=merah.
     */
    private static class LogMentahCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(SwingConstants.LEFT);

            if (row % 2 == 1) {
                c.setBackground(new Color(255, 244, 244));
            } else {
                c.setBackground(Color.WHITE);
            }
            c.setForeground(new Color(50, 50, 50));

            if (column == 5) {
                setHorizontalAlignment(SwingConstants.CENTER);
                String status = value == null ? "" : value.toString();
                if ("SUKSES".equals(status)) {
                    c.setBackground(HIJAU_BG); c.setForeground(HIJAU_FG);
                } else if ("GAGAL".equals(status)) {
                    c.setBackground(MERAH_BG); c.setForeground(MERAH_FG);
                }
            }
            return c;
        }
    }

    /**
     * Renderer Tab 4 (Ringkasan Kegagalan): baris terakhir (Grand Total)
     * ditonjolkan (gold), baris lain zebra putih/merah muda seperti tab lain.
     */
    private static class RingkasanCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(column == 0 || column == 3 ? SwingConstants.CENTER : SwingConstants.LEFT);

            boolean barisGrandTotal = (row == table.getRowCount() - 1);
            if (barisGrandTotal) {
                c.setBackground(GOLD_BG);
                c.setForeground(GOLD_FG);
            } else if (row % 2 == 1) {
                c.setBackground(new Color(255, 244, 244));
                c.setForeground(new Color(50, 50, 50));
            } else {
                c.setBackground(Color.WHITE);
                c.setForeground(new Color(50, 50, 50));
            }
            return c;
        }
    }

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatMonitoring dialog = new SatuSehatMonitoring(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    // Variables declaration
    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.ScrollPane Scroll1;
    private widget.ScrollPane Scroll2;
    private widget.ScrollPane Scroll3;
    private widget.ScrollPane Scroll4;
    private widget.TextBox TCari;
    private javax.swing.JTabbedPane TabRawat;
    private widget.InternalFrame internalFrame1;
    private widget.InternalFrame internalFrame2;
    private widget.InternalFrame internalFrame3;
    private widget.InternalFrame internalFrame4;
    private widget.Label jLabel19;
    private widget.Label jLabel21;
    private widget.Label jLabel6;
    private widget.Label jLabel7;
    private widget.panelisi panelGlass9;
    private widget.panelisi panelRingkasan;
    private widget.panelisi panelDetailHeader;
    private widget.Table tbMonitoring;
    private widget.Table tbDetail;
    private widget.Table tbLogMentah;
    private widget.Table tbRingkasan;
    private widget.Label lblTotalPasien;
    private widget.Label lblLengkap;
    private widget.Label lblSebagian;
    private widget.Label lblBelumAda;
    private widget.Label lblInfoDetail;
    private widget.Label lblNoRawatDetail;
    // End of variables declaration
}
