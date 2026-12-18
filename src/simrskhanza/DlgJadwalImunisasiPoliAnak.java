package simrskhanza;

import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.FileWriter;
import java.net.URI;
import java.net.URLEncoder;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import widget.Button;
import widget.ComboBox;
import widget.InternalFrame;
import widget.Label;
import widget.PanelBiasa;
import widget.ScrollPane;
import widget.Table;
import widget.Tanggal;
import widget.TextBox;

/**
 * Dashboard & Rekap Jadwal Imunisasi Poli Anak (Kunjungan Berikutnya)
 * Mengambil dan mendeteksi rencana imunisasi dari catatan Plan (P) SOAP DPJP.
 * Memudahkan Asisten Poli & Perawat untuk follow-up dan reminder WA pasien 1-6 bulan ke depan.
 * RSIA ESTO EBHU
 */
public class DlgJadwalImunisasiPoliAnak extends JDialog {

    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final validasi Valid = new validasi();
    private final sekuel Sequel = new sekuel();

    private InternalFrame internalFrame;
    private Table tbJadwal;
    private Tanggal DTPTgl1, DTPTgl2;
    private ComboBox cmbStatus, cmbPreset, cmbTampilan;
    private TextBox TCari;
    private Label LCount, LJatuhTempo, LMendatang, LSudah;
    private Button BtnCari, BtnAll, BtnWA, BtnCetak, BtnExport, BtnKeluar, BtnPasien;
    // No. RM pasien yang jadwal lengkapnya sedang dilihat ("" = tampilan agenda/filter biasa)
    private String rmFokus = "";
    // Jendela jadwal lengkap satu pasien (dibuka dari klik ganda baris pasien)
    private boolean popupPasien = false;
    private PanelBiasa panelAtas;
    private JPanel panelFilter;
    private JLabel lblTampilan;

    // Preset sedang mengubah cmbStatus: jangan picu tampil() dua kali
    private boolean sedangAturPreset = false;

    // Cache master imunisasi
    private Map<String, String> masterImun = new HashMap<>();
    // Takaran/rute/lokasi bawaan per kode vaksin (master_imunisasi *_default), sama seperti di form Imunisasi
    private Map<String, String> takaranBawaan = new HashMap<>();

    public DlgJadwalImunisasiPoliAnak(Frame parent, boolean modal) {
        this(parent, modal, "");
    }

    /** Dengan noRMFokus terisi: jendela jadwal LENGKAP satu pasien (sudah + belum, dikelompokkan per bulan). */
    public DlgJadwalImunisasiPoliAnak(Frame parent, boolean modal, String noRMFokus) {
        super(parent, modal);
        rmFokus = noRMFokus == null ? "" : noRMFokus.trim();
        popupPasien = !rmFokus.isEmpty();
        // Gaya form Khanza: tanpa title bar/tombol X, tutup lewat tombol Keluar
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        setSize(1100, 620);
        setLocationRelativeTo(parent);

        tabMode = new DefaultTableModel(null, new Object[]{
            "No.", "Tgl Jadwal", "Status", "No. RM", "Nama Pasien (Anak)", "Tgl Lahir / Usia",
            "Nama Ibu", "No. HP / WA", "Vaksin Rencana", "Dosis", "Dokter DPJP",
            "Tgl SOAP", "No. Rawat", "Teks Asli Plan DPJP", "Takaran / Rute / Lokasi", "Kode Vaksin"
        }) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        initComponents();
        loadMasterImunisasi();
        if (popupPasien) aturPopupPasien();
        else setPresetPeriode(3); // Default langsung tampilkan 3 bulan ke depan
    }

    private void initComponents() {
        internalFrame = new InternalFrame();
        internalFrame.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(240, 245, 235)), "::[ Jadwal Imunisasi Pasien Poli Anak (Pengingat Kunjungan Berikutnya) ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame.setLayout(new BorderLayout(1, 1));

        // ======================= PANEL ATAS (FILTER & STATISTIK) =======================
        PanelBiasa pTop = new PanelBiasa();
        panelAtas = pTop;
        pTop.setLayout(new BorderLayout(2, 2));
        pTop.setPreferredSize(new Dimension(800, 75));
        pTop.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        // Baris Filter
        JPanel pFilter = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
        panelFilter = pFilter;
        pFilter.setOpaque(false);

        pFilter.add(new JLabel("Periode Jadwal :"));
        DTPTgl1 = new Tanggal();
        DTPTgl1.setDisplayFormat("dd-MM-yyyy");
        DTPTgl1.setPreferredSize(new Dimension(100, 23));
        pFilter.add(DTPTgl1);

        pFilter.add(new JLabel("s.d."));
        DTPTgl2 = new Tanggal();
        DTPTgl2.setDisplayFormat("dd-MM-yyyy");
        DTPTgl2.setPreferredSize(new Dimension(100, 23));
        pFilter.add(DTPTgl2);

        pFilter.add(new JLabel(" Preset :"));
        cmbPreset = new ComboBox();
        cmbPreset.setModel(new javax.swing.DefaultComboBoxModel(new String[]{
            "Hari Ini", "Sisa Bulan Ini", "Bulan Depan", "1 Bulan ke Depan", "3 Bulan ke Depan", "6 Bulan ke Depan",
            "Terlewat (Jatuh Tempo)", "Semua"
        }));
        cmbPreset.setSelectedIndex(4); // 3 bulan ke depan
        cmbPreset.setPreferredSize(new Dimension(140, 23));
        cmbPreset.addActionListener(e -> {
            String pilihan = String.valueOf(cmbPreset.getSelectedItem());
            if (pilihan.equals("Hari Ini")) setPresetPeriode(0);
            else if (pilihan.equals("Sisa Bulan Ini")) setPresetBulan(0);
            else if (pilihan.equals("Bulan Depan")) setPresetBulan(1);
            else if (pilihan.equals("1 Bulan ke Depan")) setPresetPeriode(1);
            else if (pilihan.equals("3 Bulan ke Depan")) setPresetPeriode(3);
            else if (pilihan.equals("6 Bulan ke Depan")) setPresetPeriode(6);
            else if (pilihan.startsWith("Terlewat")) setPresetJatuhTempo();
            else setPresetSemua();
        });
        pFilter.add(cmbPreset);

        pFilter.add(new JLabel(" Status :"));
        cmbStatus = new ComboBox();
        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[]{
            "Semua", "Terjadwal (Mendatang)", "Hari Ini", "Jatuh Tempo / Belum Datang", "Sudah Diimunisasi"
        }));
        cmbStatus.setPreferredSize(new Dimension(160, 23));
        cmbStatus.addActionListener(e -> {
            if (!sedangAturPreset) tampil();
        });
        pFilter.add(cmbStatus);

        pFilter.add(new JLabel(" Cari :"));
        TCari = new TextBox();
        TCari.setPreferredSize(new Dimension(160, 23));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) tampil();
            }
        });
        pFilter.add(TCari);

        BtnCari = new Button();
        BtnCari.setText("Tampilkan");
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setPreferredSize(new Dimension(105, 23));
        BtnCari.addActionListener(e -> tampil());
        pFilter.add(BtnCari);

        // Baris Info / Badge Summary
        JPanel pBadge = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        pBadge.setOpaque(false);

        lblTampilan = new JLabel("Tampilan :");
        pBadge.add(lblTampilan);
        cmbTampilan = new ComboBox();
        cmbTampilan.setModel(new javax.swing.DefaultComboBoxModel(new String[]{
            "Per Tanggal Jadwal", "Per Pasien (lengkap)"
        }));
        cmbTampilan.setPreferredSize(new Dimension(235, 23));
        cmbTampilan.addActionListener(e -> {
            if (sedangAturPreset) return;
            tampil();
        });
        pBadge.add(cmbTampilan);

        LCount = new Label();
        LCount.setText("Total: 0 Rencana");
        LCount.setFont(LCount.getFont().deriveFont(Font.BOLD, 11f));
        LCount.setForeground(new Color(20, 60, 120));
        pBadge.add(LCount);

        LJatuhTempo = new Label();
        LJatuhTempo.setText("[!] Jatuh Tempo: 0");
        LJatuhTempo.setFont(LJatuhTempo.getFont().deriveFont(Font.BOLD, 11f));
        LJatuhTempo.setForeground(new Color(180, 20, 20));
        pBadge.add(LJatuhTempo);

        LMendatang = new Label();
        LMendatang.setText("[>] Terjadwal Mendatang: 0");
        LMendatang.setFont(LMendatang.getFont().deriveFont(Font.BOLD, 11f));
        LMendatang.setForeground(new Color(0, 120, 60));
        pBadge.add(LMendatang);

        LSudah = new Label();
        LSudah.setText("[v] Sudah Diimunisasi: 0");
        LSudah.setFont(LSudah.getFont().deriveFont(Font.BOLD, 11f));
        LSudah.setForeground(new Color(80, 80, 80));
        pBadge.add(LSudah);

        pTop.add(pFilter, BorderLayout.NORTH);
        pTop.add(pBadge, BorderLayout.SOUTH);
        internalFrame.add(pTop, BorderLayout.PAGE_START);

        // ======================= TABEL DATA =======================
        tbJadwal = new Table();
        tbJadwal.setModel(tabMode);
        tbJadwal.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        // Atur Lebar Kolom
        tbJadwal.getColumnModel().getColumn(0).setPreferredWidth(35);   // No
        tbJadwal.getColumnModel().getColumn(1).setPreferredWidth(85);   // Tgl Jadwal
        tbJadwal.getColumnModel().getColumn(2).setPreferredWidth(165);  // Status
        tbJadwal.getColumnModel().getColumn(3).setPreferredWidth(70);   // No. RM
        tbJadwal.getColumnModel().getColumn(4).setPreferredWidth(210);  // Nama Pasien
        tbJadwal.getColumnModel().getColumn(5).setPreferredWidth(170);  // Tgl Lahir / Usia
        tbJadwal.getColumnModel().getColumn(6).setPreferredWidth(200);  // Nama Ibu
        tbJadwal.getColumnModel().getColumn(7).setPreferredWidth(190);  // No. Telp / WA
        tbJadwal.getColumnModel().getColumn(8).setPreferredWidth(130);  // Vaksin Rencana
        tbJadwal.getColumnModel().getColumn(9).setPreferredWidth(55);   // Dosis
        tbJadwal.getColumnModel().getColumn(10).setPreferredWidth(220); // Dokter DPJP
        tbJadwal.getColumnModel().getColumn(11).setPreferredWidth(80);  // Tgl SOAP
        tbJadwal.getColumnModel().getColumn(12).setPreferredWidth(135); // No. Rawat
        tbJadwal.getColumnModel().getColumn(13).setPreferredWidth(650); // Teks Plan (lebar; teks lengkap juga di panel detail dan tooltip)
        tbJadwal.getColumnModel().getColumn(14).setPreferredWidth(230); // Takaran / Rute / Lokasi
        tbJadwal.getColumnModel().getColumn(15).setPreferredWidth(0);   // Kode Vaksin (hidden)
        tbJadwal.getColumnModel().getColumn(15).setMinWidth(0);
        tbJadwal.getColumnModel().getColumn(15).setMaxWidth(0);

        // Kolom takaran baru ditampilkan tepat di samping Dosis; kolom lama tetap pada urutannya
        tbJadwal.moveColumn(14, 10);

        // Custom Cell Renderer untuk status & pewarnaan baris
        tbJadwal.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setToolTipText(value == null || value.toString().length() < 25 ? null : "<html><body style='width:420px'>" + value.toString().replace("<", "&lt;") + "</body></html>");
                if (!isSelected) {
                    String stts = table.getValueAt(row, 2) + "";
                    if (stts.startsWith("==== ")) {
                        c.setBackground(new Color(170, 195, 230)); // judul bulan
                        c.setForeground(new Color(10, 40, 100));
                        c.setFont(c.getFont().deriveFont(Font.BOLD));
                    } else if (stts.startsWith("== ")) {
                        c.setBackground(new Color(220, 232, 248)); // judul tanggal
                        c.setForeground(new Color(20, 50, 110));
                        c.setFont(c.getFont().deriveFont(Font.BOLD));
                    } else if (stts.contains("JATUH TEMPO") || stts.contains("TERLEWAT")) {
                        c.setBackground(new Color(255, 230, 230)); // merah soft
                        c.setForeground(new Color(150, 0, 0));
                    } else if (stts.contains("HARI INI")) {
                        c.setBackground(new Color(255, 250, 205)); // kuning soft
                        c.setForeground(new Color(140, 80, 0));
                    } else if (stts.contains("SUDAH DIIMUNISASI")) {
                        c.setBackground(new Color(240, 240, 240)); // abu-abu soft
                        c.setForeground(new Color(100, 100, 100));
                    } else if (stts.contains("DITOLAK")) {
                        c.setBackground(new Color(255, 238, 215)); // oranye soft
                        c.setForeground(new Color(150, 70, 0));
                    } else {
                        c.setBackground(Color.WHITE);
                        c.setForeground(Color.BLACK);
                    }
                    if (!stts.startsWith("==")) c.setFont(c.getFont().deriveFont(Font.PLAIN));
                }
                return c;
            }
        });

        tbJadwal.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && !popupPasien) fokusPasien();
            }
        });

        ScrollPane scroll = new ScrollPane();
        scroll.setViewportView(tbJadwal);
        scroll.setHorizontalScrollBarPolicy(ScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setVerticalScrollBarPolicy(ScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        internalFrame.add(scroll, BorderLayout.CENTER);

        // ======================= PANEL TOMBOL BAWAH =======================
        PanelBiasa pBottom = new PanelBiasa();
        pBottom.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));
        pBottom.setPreferredSize(new Dimension(800, 48));

        BtnPasien = new Button();
        BtnPasien.setText("Jadwal Lengkap Pasien");
        BtnPasien.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnPasien.setPreferredSize(new Dimension(185, 30));
        BtnPasien.setToolTipText("Pilih satu baris pasien lalu klik (atau klik ganda baris) untuk melihat seluruh jadwal imunisasi pasien itu, yang sudah maupun yang belum");
        BtnPasien.addActionListener(e -> {
            fokusPasien();
        });
        pBottom.add(BtnPasien);

        BtnWA = new Button();
        BtnWA.setText("Kirim Pesan WhatsApp (Pengingat)");
        BtnWA.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png"))); // or phone/chat icon
        BtnWA.setPreferredSize(new Dimension(255, 30));
        BtnWA.setToolTipText("Kirim pesan pengingat jadwal imunisasi ke nomor WhatsApp orang tua pasien");
        BtnWA.addActionListener(e -> kirimPesanWA());
        pBottom.add(BtnWA);

        BtnCetak = new Button();
        BtnCetak.setText("Cetak Rekap");
        BtnCetak.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnCetak.setPreferredSize(new Dimension(125, 30));
        BtnCetak.setToolTipText("Cetak laporan rekap jadwal imunisasi poli anak menggunakan Jasper Reports");
        BtnCetak.addActionListener(e -> cetak());
        pBottom.add(BtnCetak);

        BtnExport = new Button();
        BtnExport.setText("Export CSV / Excel");
        BtnExport.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnExport.setPreferredSize(new Dimension(145, 30));
        BtnExport.addActionListener(e -> exportCsv());
        pBottom.add(BtnExport);

        BtnAll = new Button();
        BtnAll.setText("Segarkan");
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setPreferredSize(new Dimension(100, 30));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            tampil();
        });
        pBottom.add(BtnAll);

        BtnKeluar = new Button();
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setPreferredSize(new Dimension(95, 30));
        BtnKeluar.addActionListener(e -> dispose());
        BtnKeluar.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) dispose();
            }
        });
        pBottom.add(BtnKeluar);

        // Panel detail: isi lengkap baris terpilih (teks Plan panjang tidak perlu digeser-geser)
        final widget.TextArea txtDetail = new widget.TextArea();
        txtDetail.setEditable(false);
        txtDetail.setLineWrap(true);
        txtDetail.setWrapStyleWord(true);
        txtDetail.setFont(new Font("Tahoma", Font.PLAIN, 12));
        ScrollPane spDetail = new ScrollPane();
        spDetail.setViewportView(txtDetail);
        spDetail.setPreferredSize(new Dimension(800, 70));
        tbJadwal.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = tbJadwal.getSelectedRow();
            if (r == -1 || tabMode.getValueAt(r, 2).toString().startsWith("==")) {
                txtDetail.setText("");
                return;
            }
            txtDetail.setText(tabMode.getValueAt(r, 4) + " (RM " + tabMode.getValueAt(r, 3) + ")  |  HP/WA: " + tabMode.getValueAt(r, 7)
                + "\n" + tabMode.getValueAt(r, 8) + " dosis " + tabMode.getValueAt(r, 9) + "  |  " + tabMode.getValueAt(r, 14)
                + "  |  Jadwal: " + tabMode.getValueAt(r, 1) + " (" + tabMode.getValueAt(r, 2) + ")"
                + "\nPlan SOAP " + tabMode.getValueAt(r, 11) + " (" + tabMode.getValueAt(r, 12) + "): " + tabMode.getValueAt(r, 13));
            txtDetail.setCaretPosition(0);
        });
        JPanel pSelatan = new JPanel(new BorderLayout());
        pSelatan.setOpaque(false);
        pSelatan.add(spDetail, BorderLayout.NORTH);
        pSelatan.add(pBottom, BorderLayout.SOUTH);
        internalFrame.add(pSelatan, BorderLayout.PAGE_END);
        getContentPane().add(internalFrame);
    }

    private void loadMasterImunisasi() {
        masterImun.clear();
        // Kolom master_imunisasi.aktif opsional (hanya ada setelah patch DEV2), ditangani oleh parser
        masterImun.putAll(ParserJadwalImunisasiSOAP.ambilMasterImunisasi(koneksi));
        // Kolom *_default hanya ada setelah alter_table_imunisasi_dosis_lot.sql; tanpa itu kolom takaran dikosongkan
        takaranBawaan.clear();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT kode_imunisasi, dosis_volume_default, dosis_satuan_default, rute_default, lokasi_default FROM master_imunisasi");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                java.math.BigDecimal vol = rs.getBigDecimal(2);
                List<String> bagian = new java.util.ArrayList<>();
                if (vol != null) bagian.add(vol.stripTrailingZeros().toPlainString() + " " + (rs.getString(3) == null ? "mL" : rs.getString(3)));
                String rute = rs.getString(4);
                if (rute != null && !rute.isEmpty()) bagian.add(namaKode(rute, "IM", "Intramuskular", "SC", "Subkutan", "ID", "Intrakutan", "PO", "Oral"));
                String lokasi = rs.getString(5);
                if (lokasi != null && !lokasi.isEmpty()) bagian.add(namaKode(lokasi, "LA", "Lengan kiri", "RA", "Lengan kanan", "LT", "Paha kiri", "RT", "Paha kanan"));
                takaranBawaan.put(rs.getString(1), String.join(" | ", bagian));
            }
        } catch (Exception e) {
            System.out.println("DlgJadwalImunisasiPoliAnak takaran bawaan: " + e);
        }
    }

    private static String namaKode(String kode, String... pasangan) {
        for (int i = 0; i + 1 < pasangan.length; i += 2) {
            if (pasangan[i].equalsIgnoreCase(kode)) return pasangan[i + 1];
        }
        return kode;
    }

    /** Buka jendela jadwal LENGKAP (sudah + belum) pasien pada baris terpilih. */
    private void fokusPasien() {
        int row = tbJadwal.getSelectedRow();
        if (row == -1 || barisJudulTabel(tabMode.getValueAt(row, 2))) {
            JOptionPane.showMessageDialog(this, "Pilih dulu baris pasien yang ingin dilihat jadwal lengkapnya.", "Pilih Pasien", JOptionPane.WARNING_MESSAGE);
            return;
        }
        DlgJadwalImunisasiPoliAnak dlg = new DlgJadwalImunisasiPoliAnak(null, false, tabMode.getValueAt(row, 3) + "");
        dlg.setSize(Math.max(900, getWidth() - 40), Math.max(450, getHeight() - 60));
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    /** Tata jendela jadwal lengkap satu pasien: tanpa filter, periode lebar, judul berisi nama pasien. */
    private void aturPopupPasien() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MONTH, -6);
        DTPTgl1.setDate(c.getTime());
        c.add(Calendar.MONTH, 12);
        DTPTgl2.setDate(c.getTime());
        panelFilter.setVisible(false);
        lblTampilan.setVisible(false);
        cmbTampilan.setVisible(false);
        BtnPasien.setVisible(false);
        panelAtas.setPreferredSize(new Dimension(800, 30));
        tampil();
        String nama = "";
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            if (rmFokus.equals(tabMode.getValueAt(r, 3) + "")) {
                nama = tabMode.getValueAt(r, 4) + "";
                break;
            }
        }
        internalFrame.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(240, 245, 235)), "::[ Jadwal Imunisasi Lengkap: " + nama + " (RM " + rmFokus + ") ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
    }

    /** Baris judul bulan pada jendela jadwal lengkap; status diawali "==" supaya dikenali. */
    private static Object[] barisJudul(String judul) {
        Object[] row = new Object[16];
        java.util.Arrays.fill(row, "");
        row[2] = judul;
        return row;
    }

    /** offset 0 = hari ini s.d. akhir bulan ini; 1 = seluruh bulan depan. */
    public void setPresetBulan(int offset) {
        Calendar c1 = Calendar.getInstance();
        if (offset > 0) {
            c1.add(Calendar.MONTH, offset);
            c1.set(Calendar.DAY_OF_MONTH, 1);
        }
        DTPTgl1.setDate(c1.getTime());
        Calendar c2 = (Calendar) c1.clone();
        c2.set(Calendar.DAY_OF_MONTH, c2.getActualMaximum(Calendar.DAY_OF_MONTH));
        DTPTgl2.setDate(c2.getTime());
        aturStatus("Semua");
        tampil();
    }

    public void setPresetPeriode(int bulanKeDepan) {
        Calendar c = Calendar.getInstance();
        DTPTgl1.setDate(c.getTime());
        if (bulanKeDepan == 0) {
            DTPTgl2.setDate(c.getTime());
        } else {
            c.add(Calendar.MONTH, bulanKeDepan);
            DTPTgl2.setDate(c.getTime());
        }
        // Filter status "Jatuh Tempo" dari preset Terlewat membuat preset ke depan selalu kosong
        aturStatus("Semua");
        tampil();
    }

    public void setPresetJatuhTempo() {
        Calendar c1 = Calendar.getInstance();
        c1.add(Calendar.MONTH, -6); // 6 bulan ke belakang sampai kemarin
        DTPTgl1.setDate(c1.getTime());

        Calendar c2 = Calendar.getInstance();
        c2.add(Calendar.DAY_OF_YEAR, -1);
        DTPTgl2.setDate(c2.getTime());
        aturStatus("Jatuh Tempo / Belum Datang");
        tampil();
    }

    public void setPresetSemua() {
        Calendar c1 = Calendar.getInstance();
        c1.add(Calendar.MONTH, -3);
        DTPTgl1.setDate(c1.getTime());

        Calendar c2 = Calendar.getInstance();
        c2.add(Calendar.MONTH, 6);
        DTPTgl2.setDate(c2.getTime());
        aturStatus("Semua");
        tampil();
    }

    private void aturStatus(String status) {
        sedangAturPreset = true;
        cmbStatus.setSelectedItem(status);
        sedangAturPreset = false;
    }

    /** Satu baris jadwal/riwayat sebelum difilter, diurutkan, dan dimasukkan ke tabel. */
    private static class Baris {
        String rm = "", nama = "", tglSoap = "", jamSoap = "";
        String status = "";
        boolean selesai, dalamPeriode;
        ParserJadwalImunisasiSOAP.HasilDeteksi hd; // null untuk baris dari riwayat_imunisasi
        Object[] data;                             // kolom tabel 0..14
    }

    private static boolean barisJudulTabel(Object status) {
        return status != null && status.toString().startsWith("==");
    }

    private static int nilaiDosis(String dosis) {
        if (dosis == null) return 0;
        if (dosis.equals("Booster")) return 9;
        try { return Integer.parseInt(dosis.trim()); } catch (Exception e) { return 0; }
    }

    /** dd-MM-yyyy... -> yyyy-MM-dd untuk pengurutan; tanpa tanggal pasti diurut paling akhir. */
    private static String kunciTgl(String tglIndo) {
        if (tglIndo != null && tglIndo.length() >= 10 && tglIndo.charAt(2) == '-' && tglIndo.charAt(5) == '-') {
            return tglIndo.substring(6, 10) + "-" + tglIndo.substring(3, 5) + "-" + tglIndo.substring(0, 2);
        }
        return "9999-99-99";
    }

    /**
     * Rencana dianggap sudah dikerjakan bila SOAP yang sama-atau-lebih-baru mencatat PEMBERIAN vaksin itu
     * (rute/lokasi/lot) dengan dosis yang sama atau lebih tinggi. Tanpa dosis tertulis, hanya dihitung bila
     * rencana tidak bertanggal di masa depan dari SOAP pencatat.
     */
    private boolean sudahDicatatPemberianSoap(Baris b, List<Baris> semua) {
        if (b.hd == null || b.hd.sudahDiberikan) return false;
        for (Baris g : semua) {
            if (g == b || g.hd == null || !g.hd.sudahDiberikan) continue;
            if (!g.rm.equals(b.rm) || !g.hd.kodeVaksin.equals(b.hd.kodeVaksin)) continue;
            if (g.tglSoap.compareTo(b.tglSoap) < 0) continue;
            if (b.hd.dosisTertulis && g.hd.dosisTertulis) {
                if (nilaiDosis(g.hd.dosis) < nilaiDosis(b.hd.dosis)) continue;
            } else {
                String kb = kunciTgl(b.hd.estimasiTanggalJadwal);
                if (!kb.equals("9999-99-99") && kb.compareTo(g.tglSoap.length() >= 10 ? g.tglSoap.substring(0, 10) : g.tglSoap) > 0) continue;
            }
            b.hd.keteranganDosis = "Tercatat diberikan di SOAP " + g.tglSoap;
            return true;
        }
        return false;
    }

    /**
     * Jadwal per pasien: SEMUA rencana (dan catatan pemberian) dari SOAP + riwayat imunisasi pasien yang
     * punya jadwal pada periode terpilih, diurut per pasien lalu per tanggal, ditandai sudah/belum.
     */
    public void tampil() {
        Valid.tabelKosong(tabMode);
        SimpleDateFormat sdfDB = new SimpleDateFormat("yyyy-MM-dd");
        SimpleDateFormat sdfIndo = new SimpleDateFormat("dd-MM-yyyy");

        String tglAwal = sdfDB.format(DTPTgl1.getDate());
        String tglAkhir = sdfDB.format(DTPTgl2.getDate());
        String filterStts = cmbStatus.getSelectedItem().toString();
        String keyword = TCari.getText().trim().toLowerCase();
        String presetPilihan = cmbPreset.getSelectedItem() != null ? cmbPreset.getSelectedItem().toString() : "";
        String todayDB = sdfDB.format(new Date());

        Set<String> processedKeys = new HashSet<>();
        List<Baris> kandidat = new ArrayList<>();
        Map<String, Object[]> infoPasien = new HashMap<>(); // rm -> {nama, lahir+usia, ibu, hp}

        // Jendela SOAP: rencana untuk periode ini umumnya ditulis paling lama 6 bulan sebelumnya
        // (12 bulan bila fokus 1 pasien). Syarat no_rawat (yyyy/MM/dd/nnnnnn = kolom pertama PK)
        // membatasi pemindaian tabel SOAP; mundur 2 bulan lagi untuk rawat inap.
        boolean fokusPasien = !rmFokus.isEmpty();
        Calendar calSoap = Calendar.getInstance();
        calSoap.setTime(DTPTgl1.getDate());
        calSoap.add(Calendar.MONTH, fokusPasien ? -12 : -6);
        String soapAwal = sdfDB.format(calSoap.getTime());
        calSoap.add(Calendar.MONTH, fokusPasien ? -6 : -2);
        String rawatAwal = new SimpleDateFormat("yyyy/MM/dd").format(calSoap.getTime());
        Calendar calAkhir = Calendar.getInstance();
        calAkhir.setTime(DTPTgl2.getDate());
        calAkhir.add(Calendar.DAY_OF_YEAR, 1);
        String rawatAkhir = new SimpleDateFormat("yyyy/MM/dd").format(calAkhir.getTime());
        String saringRm = fokusPasien ? "no_rawat IN (SELECT no_rawat FROM reg_periksa WHERE no_rkm_medis = ?) AND " : "";
        String saringTgl = saringRm + "no_rawat >= ? AND no_rawat < ? AND tgl_perawatan BETWEEN ? AND ? AND ";
        String saringKata = ParserJadwalImunisasiSOAP.klausaSaringSql("rtl", "instruksi");

        String sql =
            "SELECT pr.no_rawat, pr.tgl_perawatan, pr.jam_rawat, pr.rtl, pr.instruksi, " +
            "pr.nip, coalesce(d.nm_dokter, d2.nm_dokter, peg.nama, '-') AS nm_dokter, " +
            "rp.no_rkm_medis, p.nm_pasien, p.tgl_lahir, coalesce(p.nm_ibu, '-') AS nm_ibu, " +
            "coalesce(p.no_tlp, '-') AS no_tlp " +
            "FROM ( " +
            "    SELECT no_rawat, tgl_perawatan, jam_rawat, rtl, instruksi, nip FROM pemeriksaan_ralan " +
            "    WHERE " + saringTgl + saringKata + " " +
            "    UNION ALL " +
            "    SELECT no_rawat, tgl_perawatan, jam_rawat, rtl, instruksi, nip FROM pemeriksaan_ranap " +
            "    WHERE " + saringTgl + saringKata + " " +
            ") pr " +
            "INNER JOIN reg_periksa rp ON rp.no_rawat=pr.no_rawat " +
            "INNER JOIN pasien p ON p.no_rkm_medis=rp.no_rkm_medis " +
            "LEFT JOIN dokter d ON d.kd_dokter=pr.nip " +
            "LEFT JOIN dokter d2 ON d2.kd_dokter=rp.kd_dokter " +
            "LEFT JOIN pegawai peg ON peg.nik=pr.nip " +
            "ORDER BY pr.tgl_perawatan DESC, pr.jam_rawat DESC";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            int idx = 1;
            for (int i = 0; i < 2; i++) {
                if (fokusPasien) ps.setString(idx++, rmFokus);
                ps.setString(idx++, rawatAwal);
                ps.setString(idx++, rawatAkhir);
                ps.setString(idx++, soapAwal);
                ps.setString(idx++, tglAkhir);
            }
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String rtl = rs.getString("rtl") != null ? rs.getString("rtl").trim() : "";
                String inst = rs.getString("instruksi") != null ? rs.getString("instruksi").trim() : "";
                String teks = rtl.isEmpty() ? inst : (inst.isEmpty() ? rtl : rtl + " | " + inst);
                if (teks.isEmpty()) continue;

                String noRM = rs.getString("no_rkm_medis");
                String tglSoap = rs.getString("tgl_perawatan");

                // Parse teks plan tanpa query DB per baris (riwayat_imunisasi dimuat batch setelah filter aktif)
                for (ParserJadwalImunisasiSOAP.HasilDeteksi hd :
                        ParserJadwalImunisasiSOAP.parseSemuaVaksin(teks, tglSoap, noRM, masterImun, null)) {

                    // Deduplikasi: hindari baris ganda untuk pasien, vaksin, dosis & tanggal yang persis sama
                    String keyUnik = noRM + "|" + hd.kodeVaksin + "|" + hd.dosis + "|" + hd.estimasiTanggalJadwal;
                    if (processedKeys.contains(keyUnik)) continue;
                    processedKeys.add(keyUnik);

                    String tglJadwalStr = hd.estimasiTanggalJadwal;
                    Date tglJadwal = null;
                    if (!tglJadwalStr.isEmpty() && tglJadwalStr.length() >= 10) {
                        try {
                            tglJadwal = sdfIndo.parse(tglJadwalStr.substring(0, 10));
                        } catch (Exception ex) {}
                    }

                    // Apakah jadwal ini jatuh pada periode terpilih (menentukan pasien mana yang ditampilkan).
                    // Tanpa tanggal pasti: hanya dihitung bila preset 'Semua' atau kata pencarian terisi.
                    boolean dalamPeriode;
                    if (tglJadwal != null) {
                        String tglJadwalDB = sdfDB.format(tglJadwal);
                        dalamPeriode = tglJadwalDB.compareTo(tglAwal) >= 0 && tglJadwalDB.compareTo(tglAkhir) <= 0;
                    } else {
                        dalamPeriode = presetPilihan.equals("Semua") || !keyword.isEmpty();
                    }

                    String nmPasien = rs.getString("nm_pasien");
                    String nmIbu = rs.getString("nm_ibu");
                    String noHp = rs.getString("no_tlp");
                    String nmDokter = rs.getString("nm_dokter");
                    String gabungCari = (noRM + " " + nmPasien + " " + nmIbu + " " + noHp + " " + hd.namaVaksin + " " + nmDokter).toLowerCase();
                    if (!keyword.isEmpty() && !gabungCari.contains(keyword)) {
                        continue;
                    }

                    String lahirUsia = (rs.getString("tgl_lahir") != null ? sdfIndo.format(rs.getDate("tgl_lahir")) : "-")
                        + " (" + hitungUsia(rs.getDate("tgl_lahir")) + ")";
                    infoPasien.putIfAbsent(noRM, new Object[]{nmPasien, lahirUsia, nmIbu, noHp});

                    Baris b = new Baris();
                    b.rm = noRM;
                    b.nama = nmPasien == null ? "" : nmPasien;
                    b.tglSoap = tglSoap == null ? "" : tglSoap;
                    b.jamSoap = rs.getString("jam_rawat");
                    b.hd = hd;
                    b.dalamPeriode = dalamPeriode;
                    b.data = new Object[]{
                        0,
                        (tglJadwalStr.isEmpty() ? "-" : tglJadwalStr),
                        "",
                        noRM,
                        nmPasien,
                        lahirUsia,
                        nmIbu,
                        noHp,
                        hd.namaVaksin,
                        hd.dosis,
                        nmDokter,
                        (tglSoap != null ? sdfIndo.format(rs.getDate("tgl_perawatan")) : "-"),
                        rs.getString("no_rawat"),
                        teks,
                        takaranBawaan.getOrDefault(hd.kodeVaksin, ""),
                        hd.kodeVaksin
                    };
                    kandidat.add(b);
                }
            }
            rs.close();
        } catch (Exception e) {
            System.out.println("DlgJadwalImunisasiPoliAnak tampil error: " + e);
        }

        // Pasien yang ditampilkan = yang punya rencana (bukan catatan pemberian) pada periode terpilih.
        // Untuk pasien itu tampil jadwal LENGKAP: yang sudah maupun yang belum, di luar periode sekalipun.
        Set<String> aktif = new HashSet<>();
        for (Baris b : kandidat) {
            if (b.dalamPeriode && !b.hd.sudahDiberikan) aktif.add(b.rm);
        }
        if (!rmFokus.isEmpty()) {
            // Jadwal lengkap satu pasien: periode tidak membatasi
            aktif.clear();
            aktif.add(rmFokus);
        }
        List<Baris> hasil = new ArrayList<>();
        for (Baris b : kandidat) {
            if (aktif.contains(b.rm)) hasil.add(b);
        }

        // Preload riwayat_imunisasi sekali (batch) untuk semua pasien aktif agar bebas N+1 query
        Map<String, List<ParserJadwalImunisasiSOAP.RiwayatImun>> riwayatMap =
            ParserJadwalImunisasiSOAP.muatRiwayatBatch(aktif, koneksi);

        // Status tiap baris: sudah (catatan pemberian SOAP / riwayat imunisasi) atau belum (terjadwal/jatuh tempo)
        for (Baris b : hasil) {
            List<ParserJadwalImunisasiSOAP.RiwayatImun> riwayatPasien = riwayatMap.get(b.rm);
            if (!b.hd.dosisTertulis && !b.hd.dosis.equals("Booster") && !b.hd.sudahDiberikan) {
                b.hd.dosis = ParserJadwalImunisasiSOAP.hitungDosisBerikutnyaDariRiwayat(riwayatPasien, b.hd.kodeVaksin);
            }
            boolean sudah = b.hd.sudahDiberikan
                || sudahDicatatPemberianSoap(b, hasil)
                || ParserJadwalImunisasiSOAP.cekSudahDiimunisasi(b.hd, b.tglSoap, b.jamSoap, riwayatPasien);
            b.data[9] = b.hd.dosis; // cekSudahDiimunisasi mengisi dosis yang benar-benar tercatat
            b.selesai = sudah;
            String kb = kunciTgl(b.hd.estimasiTanggalJadwal);
            if (sudah) {
                b.status = "SUDAH DIIMUNISASI";
            } else if (kb.equals("9999-99-99")) {
                b.status = "TERJADWAL (Tgl Fleksibel)";
            } else if (kb.equals(todayDB)) {
                b.status = "HARI INI";
            } else if (kb.compareTo(todayDB) < 0) {
                b.status = "JATUH TEMPO / TERLEWAT";
            } else {
                b.status = "TERJADWAL (Mendatang)";
            }
            b.data[2] = b.status;
        }

        // Riwayat imunisasi pasien yang sudah tercatat (belum terwakili oleh baris SOAP di atas)
        Set<String> kunciSelesai = new HashSet<>();
        for (Baris b : hasil) {
            if (!b.selesai) continue;
            kunciSelesai.add(b.rm + "|" + b.hd.kodeVaksin + "|" + b.hd.dosis);
            // Catatan pemberian SOAP tanpa dosis dicocokkan ke riwayat lewat tanggal pemberian
            if (b.hd.sudahDiberikan) kunciSelesai.add(b.rm + "|" + b.hd.kodeVaksin + "|" + b.data[1]);
        }
        boolean modeAgenda = cmbTampilan.getSelectedIndex() == 0 && rmFokus.isEmpty();
        if (!modeAgenda) {
            for (String rm : aktif) {
                List<ParserJadwalImunisasiSOAP.RiwayatImun> listR = riwayatMap.get(rm);
                if (listR == null) continue;
                Object[] info = infoPasien.get(rm);
                if (info == null) continue;
                for (ParserJadwalImunisasiSOAP.RiwayatImun r : listR) {
                    String dosisLabel = r.noImunisasi == 9 ? "Booster" : String.valueOf(r.noImunisasi);
                    String tglRiwayat = r.tglImunisasi != null ? sdfIndo.format(r.tglImunisasi) : "-";
                    if (kunciSelesai.contains(rm + "|" + r.kodeImunisasi + "|" + dosisLabel)
                            || kunciSelesai.contains(rm + "|" + r.kodeImunisasi + "|" + tglRiwayat)) continue;
                    String lot = r.noLot;
                    Baris b = new Baris();
                    b.rm = rm;
                    b.nama = info[0] == null ? "" : info[0].toString();
                    b.selesai = true;
                    b.status = "SUDAH DIIMUNISASI";
                    b.data = new Object[]{
                        0,
                        tglRiwayat,
                        b.status,
                        rm, info[0], info[1], info[2], info[3],
                        r.namaImunisasi,
                        dosisLabel,
                        r.nmDokter,
                        "-",
                        r.noRawat,
                        "Tercatat di riwayat imunisasi" + (lot == null || lot.isEmpty() ? "" : " | Lot " + lot),
                        "",
                        r.kodeImunisasi
                    };
                    hasil.add(b);
                }
            }
        }

        if (!modeAgenda) try (PreparedStatement psTolak = koneksi.prepareStatement(
                "SELECT ip.kode_imunisasi, coalesce(mi.nama_imunisasi, ip.kode_imunisasi) AS nama, ip.no_imunisasi, " +
                "ip.tgl_penolakan, ip.alasan_kode, ip.alasan_display, ip.nama_penolak, ip.no_rawat " +
                "FROM imunisasi_penolakan ip LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=ip.kode_imunisasi " +
                "WHERE ip.no_rkm_medis=? ORDER BY ip.tgl_penolakan DESC")) {
            for (String rm : aktif) {
                psTolak.setString(1, rm);
                try (ResultSet rsT = psTolak.executeQuery()) {
                    while (rsT.next()) {
                        Object[] info = infoPasien.get(rm);
                        if (info == null) continue;
                        String dosisLabel = rsT.getInt("no_imunisasi") == 9 ? "Booster" : String.valueOf(rsT.getInt("no_imunisasi"));
                        Baris b = new Baris();
                        b.rm = rm;
                        b.nama = info[0] == null ? "" : info[0].toString();
                        b.selesai = false;
                        b.status = "DITOLAK VAKSIN";
                        b.data = new Object[]{
                            0,
                            sdfIndo.format(rsT.getDate("tgl_penolakan")),
                            b.status,
                            rm, info[0], info[1], info[2], info[3],
                            rsT.getString("nama"),
                            dosisLabel,
                            rsT.getString("nama_penolak"),
                            "-",
                            rsT.getString("no_rawat"),
                            rsT.getString("alasan_kode") + " - " + rsT.getString("alasan_display"),
                            "",
                            rsT.getString("kode_imunisasi")
                        };
                        hasil.add(b);
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("DlgJadwalImunisasiPoliAnak penolakan error: " + e);
        }

        int total = 0, jatuhTempo = 0, mendatang = 0, sudah = 0;
        if (modeAgenda || !rmFokus.isEmpty()) {
            // Per tanggal jadwal (tanggal pasti dulu, lalu yang fleksibel); yang sudah diimunisasi ikut tampil abu-abu.
            // Jadwal lengkap satu pasien memakai urutan yang sama, tanpa batas periode.
            List<Baris> agenda = new ArrayList<>();
            for (Baris b : hasil) {
                if (modeAgenda && !b.dalamPeriode) continue;
                if (!filterStts.equals("Semua")) {
                    if (filterStts.equals("Terjadwal (Mendatang)") && !b.status.contains("TERJADWAL")) continue;
                    if (filterStts.equals("Hari Ini") && !b.status.equals("HARI INI")) continue;
                    if (filterStts.equals("Jatuh Tempo / Belum Datang") && !b.status.contains("JATUH TEMPO")) continue;
                    if (filterStts.equals("Sudah Diimunisasi") && !b.selesai) continue;
                }
                agenda.add(b);
            }
            agenda.sort((x, y) -> {
                int c = kunciTgl(x.data[1].toString()).compareTo(kunciTgl(y.data[1].toString()));
                if (c == 0) c = x.nama.compareToIgnoreCase(y.nama);
                if (c == 0) c = x.rm.compareTo(y.rm);
                return c;
            });
            String bulanJudul = "";
            SimpleDateFormat sdfBulanJudul = new SimpleDateFormat("MMMM yyyy", new Locale("id", "ID"));
            for (Baris b : agenda) {
                if (popupPasien) {
                    // Jendela jadwal lengkap: dikelompokkan per bulan (tanggal lengkap tetap di tiap baris)
                    String kb = kunciTgl(b.data[1].toString());
                    String bulanIni = kb.equals("9999-99-99") ? kb : kb.substring(0, 7);
                    if (!bulanIni.equals(bulanJudul)) {
                        bulanJudul = bulanIni;
                        String namaBulan = "TANGGAL BELUM DITENTUKAN";
                        try {
                            if (!bulanIni.equals("9999-99-99")) namaBulan = sdfBulanJudul.format(sdfDB.parse(kb)).toUpperCase();
                        } catch (Exception e) {
                            System.out.println("judul bulan: " + e);
                        }
                        tabMode.addRow(barisJudul("== " + namaBulan));
                    }
                }
                if (b.selesai) sudah++;
                else if (b.status.contains("JATUH TEMPO")) jatuhTempo++;
                else mendatang++;
                total++;
                b.data[0] = total;
                tabMode.addRow(b.data);
            }
        } else {
            // Urut per pasien, lalu per tanggal (yang sudah dan yang akan datang berurutan dalam satu garis waktu)
            hasil.sort((x, y) -> {
                int c = x.nama.compareToIgnoreCase(y.nama);
                if (c == 0) c = x.rm.compareTo(y.rm);
                if (c == 0) c = kunciTgl(x.data[1].toString()).compareTo(kunciTgl(y.data[1].toString()));
                return c;
            });
            for (Baris b : hasil) {
                // Filter status
                if (!filterStts.equals("Semua")) {
                    if (filterStts.equals("Terjadwal (Mendatang)") && !b.status.contains("TERJADWAL")) continue;
                    if (filterStts.equals("Hari Ini") && !b.status.equals("HARI INI")) continue;
                    if (filterStts.equals("Jatuh Tempo / Belum Datang") && !b.status.contains("JATUH TEMPO")) continue;
                    if (filterStts.equals("Sudah Diimunisasi") && !b.status.equals("SUDAH DIIMUNISASI")) continue;
                }
                if (b.selesai) sudah++;
                else if (b.status.contains("JATUH TEMPO")) jatuhTempo++;
                else mendatang++;
                total++;
                b.data[0] = total;
                tabMode.addRow(b.data);
            }
        }

        LCount.setText("Total: " + total + " Rencana");
        LJatuhTempo.setText("[!] Jatuh Tempo: " + jatuhTempo);
        LMendatang.setText("[>] Terjadwal Mendatang: " + mendatang);
        LSudah.setText("[v] Sudah Diimunisasi: " + sudah);
    }

    private String hitungUsia(Date tglLahir) {
        if (tglLahir == null) return "-";
        Calendar lahir = Calendar.getInstance();
        lahir.setTime(tglLahir);
        Calendar now = Calendar.getInstance();

        int tahun = now.get(Calendar.YEAR) - lahir.get(Calendar.YEAR);
        int bulan = now.get(Calendar.MONTH) - lahir.get(Calendar.MONTH);
        int hari = now.get(Calendar.DAY_OF_MONTH) - lahir.get(Calendar.DAY_OF_MONTH);

        if (hari < 0) {
            bulan--;
            hari += 30;
        }
        if (bulan < 0) {
            tahun--;
            bulan += 12;
        }

        if (tahun > 0) return tahun + " th " + bulan + " bln";
        if (bulan > 0) return bulan + " bln " + hari + " hr";
        return hari + " hr";
    }

    /**
     * Kirim template pesan pengingat jadwal imunisasi via WhatsApp
     */
    private void kirimPesanWA() {
        int row = tbJadwal.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Silakan pilih salah satu pasien di tabel terlebih dahulu!", "Pilih Pasien", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (barisJudulTabel(tabMode.getValueAt(row, 2))) {
            JOptionPane.showMessageDialog(this, "Baris ini judul tanggal/bulan. Pilih baris pasien di bawahnya.", "Pilih Pasien", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String noHp = (tabMode.getValueAt(row, 7) + "").trim();
        String nmPasien = (tabMode.getValueAt(row, 4) + "").trim();
        String nmIbu = (tabMode.getValueAt(row, 6) + "").trim();
        String tglJadwal = (tabMode.getValueAt(row, 1) + "").trim();
        String vaksin = (tabMode.getValueAt(row, 8) + "").trim();
        String dosis = (tabMode.getValueAt(row, 9) + "").trim();
        String status = tabMode.getValueAt(row, 2) + "";

        if (status.contains("SUDAH DIIMUNISASI")) {
            JOptionPane.showMessageDialog(this, "Pasien " + nmPasien + " sudah menerima imunisasi " + vaksin + " ini, pengingat tidak perlu dikirim.", "Sudah Diimunisasi", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        if (noHp.equals("-") || noHp.isEmpty() || noHp.length() < 7) {
            JOptionPane.showMessageDialog(this, "Nomor telepon/WhatsApp pasien " + nmPasien + " belum terdaftar di data rekam medis.", "No HP Kosong", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Format nomor HP ke 62...
        String waNumber = noHp.replaceAll("[^0-9]", "");
        if (waNumber.startsWith("0")) {
            waNumber = "62" + waNumber.substring(1);
        } else if (waNumber.startsWith("8")) {
            waNumber = "62" + waNumber;
        }

        String namaWali;
        if (nmIbu.equals("-") || nmIbu.isEmpty()) {
            namaWali = nmPasien;
        } else {
            String lowerIbu = nmIbu.toLowerCase();
            if (lowerIbu.startsWith("ibu ") || lowerIbu.startsWith("bapak ") || lowerIbu.startsWith("ny.") || lowerIbu.startsWith("tn.")) {
                namaWali = nmIbu;
            } else {
                namaWali = "Ibu " + nmIbu;
            }
        }

        String jenisImunisasi = (dosis.isEmpty() || dosis.equals("-"))
            ? vaksin
            : vaksin + " (Dosis " + dosis + ")";

        if (tglJadwal.equals("-") || tglJadwal.isEmpty()) {
            tglJadwal = "sesuai anjuran dokter (mohon konfirmasi tanggal ke Poli Anak)";
        } else {
            tglJadwal = formatTanggalDDMMYYYY(tglJadwal);
        }

        tampilDialogPengingatImunisasi(
            waNumber,
            namaWali,
            jenisImunisasi,
            nmPasien,
            tglJadwal
        );
    }

    private String formatTanggalDDMMYYYY(String tgl) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd").parse(tgl);
            return new SimpleDateFormat("dd-MM-yyyy").format(d);
        } catch (Exception e) {
            return tgl;
        }
    }

    private void tampilDialogPengingatImunisasi(String waNumber, String namaWali, String jenisImunisasi, String nmPasien, String tglJadwal) {
        String pesan = "Assalamu'alaikum Wr. Wb.\n"
                + "Yth. " + namaWali + ",\n\n"
                + "Mengingatkan jadwal imunisasi *" + jenisImunisasi + "* untuk ananda *" + nmPasien + "* "
                + "pada tanggal *" + tglJadwal + "* di " + akses.getnamars() + ".\n\n"
                + "Terima kasih.";
        javax.swing.JTextArea ta = new javax.swing.JTextArea(pesan, 8, 42);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        int res = JOptionPane.showConfirmDialog(this, new JScrollPane(ta),
                "Kirim Pengingat WhatsApp ke " + waNumber, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res == JOptionPane.OK_OPTION) {
            try {
                String url = "https://wa.me/" + waNumber + "?text=" + URLEncoder.encode(ta.getText(), "UTF-8");
                Desktop.getDesktop().browse(new URI(url));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal membuka WhatsApp: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * Export data jadwal ke file CSV / Excel sederhana
     */
    private void exportCsv() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada data untuk diexport!", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("Jadwal_Imunisasi_Poli_Anak_" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try (FileWriter fw = new FileWriter(fc.getSelectedFile())) {
                // Excel dengan regional Indonesia memakai pemisah ";", baris ini memaksa pemisah ","
                fw.write("sep=,\n");
                // Header
                for (int i = 0; i < tabMode.getColumnCount() - 1; i++) {
                    fw.write("\"" + tabMode.getColumnName(i) + "\",");
                }
                fw.write("\n");

                // Rows
                for (int r = 0; r < tabMode.getRowCount(); r++) {
                    if (barisJudulTabel(tabMode.getValueAt(r, 2))) continue;
                    for (int c = 0; c < tabMode.getColumnCount() - 1; c++) {
                        String val = tabMode.getValueAt(r, c) != null ? tabMode.getValueAt(r, c).toString() : "";
                        fw.write("\"" + val.replace("\"", "\"\"") + "\",");
                    }
                    fw.write("\n");
                }
                JOptionPane.showMessageDialog(this, "Data berhasil diexport ke:\n" + fc.getSelectedFile().getAbsolutePath(), "Sukses", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Gagal export: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * Cetak laporan rekap jadwal imunisasi poli anak menggunakan Jasper Reports
     */
    private void cetak() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada data jadwal imunisasi yang dicetak!", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            // Kolom temp1..temp36 di sik.sql varchar(100), sebagian server sudah varchar(1000).
            // Nilai yang lebih panjang ditolak MySQL mode strict -> baris hilang dari cetakan, jadi dipotong.
            int maks = 100;
            try {
                maks = Integer.parseInt(Sequel.cariIsi("select character_maximum_length from information_schema.columns " +
                    "where table_schema=database() and table_name='temporary' and column_name='temp13'"));
            } catch (Exception e) {}
            Sequel.queryu("delete from temporary where temp37='" + akses.getalamatip() + "'");
            // temp14..temp36 NOT NULL tanpa default; server mode strict menolak insert
            // ("Field 'temp14' doesn't have a default value"), jadi semua kolom selalu diisi.
            String insertSql = "insert into temporary (no, "
                    + "temp1, temp2, temp3, temp4, temp5, temp6, temp7, temp8, temp9, temp10, "
                    + "temp11, temp12, temp13, temp14, temp15, temp16, temp17, temp18, temp19, temp20, "
                    + "temp21, temp22, temp23, temp24, temp25, temp26, temp27, temp28, temp29, temp30, "
                    + "temp31, temp32, temp33, temp34, temp35, temp36, temp37) "
                    + "values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
            try (PreparedStatement psTemp = koneksi.prepareStatement(insertSql)) {
                int urut = 0;
                for (int r = 0; r < tabMode.getRowCount(); r++) {
                    if (barisJudulTabel(tabMode.getValueAt(r, 2))) continue;
                    // temp14..temp36 NOT NULL tanpa default; server mode strict menolak insert
                    // ("Field 'temp14' doesn't have a default value"), jadi semua kolom selalu diisi.
                    String[] nilai = new String[36];
                    java.util.Arrays.fill(nilai, "");
                    for (int c = 1; c <= 13; c++) {
                        Object v = tabMode.getValueAt(r, c);
                        nilai[c - 1] = v == null ? "" : v.toString();
                    }

                    for (int i = 0; i < 13; i++) {
                        if (nilai[i].length() > maks) nilai[i] = nilai[i].substring(0, maks - 3) + "...";
                    }

                    psTemp.setString(1, String.valueOf(++urut));
                    for (int i = 0; i < 36; i++) {
                        psTemp.setString(i + 2, nilai[i]);
                    }
                    psTemp.setString(38, akses.getalamatip());
                    psTemp.addBatch();
                }
                psTemp.executeBatch();
            }

            SimpleDateFormat sdfIndo = new SimpleDateFormat("dd-MM-yyyy");
            String periode = sdfIndo.format(DTPTgl1.getDate()) + " s.d. " + sdfIndo.format(DTPTgl2.getDate());
            String filter = "Status: " + cmbStatus.getSelectedItem() + (TCari.getText().trim().isEmpty() ? "" : " | Cari: " + TCari.getText().trim());
            String info = LCount.getText() + "   |   " + LJatuhTempo.getText() + "   |   " + LMendatang.getText() + "   |   " + LSudah.getText();

            Map<String, Object> param = new HashMap<>();
            param.put("p_nama_rs", akses.getnamars());
            param.put("p_judul", "REKAPITULASI JADWAL IMUNISASI POLI ANAK");
            param.put("p_periode", periode);
            param.put("p_filter", filter);
            param.put("p_info", info);

            Valid.MyReportqry("rptJadwalImunisasiPoliAnak.jasper", "report", "::[ Rekapitulasi Jadwal Imunisasi Poli Anak ]::",
                    "select * from temporary where temporary.temp37='" + akses.getalamatip() + "' order by temporary.no asc", param);
        } catch (Exception e) {
            System.out.println("Error cetak jadwal imunisasi: " + e);
            JOptionPane.showMessageDialog(this, "Gagal mencetak rekap: " + e.getMessage(), "Error Cetak", JOptionPane.ERROR_MESSAGE);
        } finally {
            this.setCursor(Cursor.getDefaultCursor());
        }
    }
}
