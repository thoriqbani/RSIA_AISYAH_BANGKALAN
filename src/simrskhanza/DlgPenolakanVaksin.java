package simrskhanza;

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
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import kepegawaian.DlgCariDokter;
import kepegawaian.DlgCariPetugas;

/**
 * Form Penolakan Imunisasi / Vaksinasi (Informed Refusal - PMK 290/2008 & SatuSehat not-done).
 */
public final class DlgPenolakanVaksin extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final DlgCariImunisasi dlgImunisasi = new DlgCariImunisasi(null, false);
    private final DlgCariDokter dlgDokter = new DlgCariDokter(null, false);
    private final DlgCariPetugas dlgPetugas = new DlgCariPetugas(null, false);

    private widget.InternalFrame internalFrame1;
    private widget.PanelBiasa FormInput;
    private widget.TextBox TNoRw, TNoRM, TNmPasien, TKdImun, TNmImun, TKeterangan;
    private widget.TextBox TNamaPenolak, TNoKtpPenolak, TNoTelpPenolak, TAlamatPenolak;
    private widget.TextBox TKdDokter, TNmDokter, TKdPerawat, TNmPerawat, TCari;
    private widget.ComboBox CmbImunKe, CmbAlasan, CmbHubungan;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Table tbData;
    private widget.Label LCount;
    private widget.Button BtnImun, BtnDokter, BtnPerawat, BtnSimpan, BtnBatal, BtnHapus, BtnEdit, BtnPrint, BtnAll, BtnCari, BtnKeluar;

    public DlgPenolakanVaksin(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        setSize(1020, 620);
        setLocationRelativeTo(parent);

        tabMode = new DefaultTableModel(null, new Object[]{
            "No.Rawat", "No.RM", "Nama Pasien", "Tgl.Penolakan", "Jam",
            "Kd.Imun", "Nama Imunisasi", "Ke-", "Kode Alasan", "Alasan Penolakan",
            "Keterangan", "Hubungan", "Nama Penolak", "No.KTP", "No.Telp",
            "Alamat", "Kd.Dokter", "Kd.Perawat", "ID SatuSehat", "Status Kirim"
        }) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        tbData.setModel(tabMode);
        tbData.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {120, 75, 160, 85, 65, 55, 140, 35, 70, 150, 160, 80, 140, 115, 95, 180, 75, 75, 160, 75};
        for (int i = 0; i < widths.length; i++) {
            TableColumn col = tbData.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
        }
        tbData.setDefaultRenderer(Object.class, new WarnaTable());

        dlgImunisasi.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (dlgImunisasi.getTable().getSelectedRow() != -1) {
                    int r = dlgImunisasi.getTable().getSelectedRow();
                    TKdImun.setText(dlgImunisasi.getTable().getValueAt(r, 0).toString());
                    TNmImun.setText(dlgImunisasi.getTable().getValueAt(r, 1).toString());
                }
            }
        });

        dlgDokter.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (dlgDokter.getTable().getSelectedRow() != -1) {
                    int r = dlgDokter.getTable().getSelectedRow();
                    TKdDokter.setText(dlgDokter.getTable().getValueAt(r, 0).toString());
                    TNmDokter.setText(dlgDokter.getTable().getValueAt(r, 1).toString());
                }
            }
        });

        dlgPetugas.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (dlgPetugas.getTable().getSelectedRow() != -1) {
                    int r = dlgPetugas.getTable().getSelectedRow();
                    TKdPerawat.setText(dlgPetugas.getTable().getValueAt(r, 0).toString());
                    TNmPerawat.setText(dlgPetugas.getTable().getValueAt(r, 1).toString());
                }
            }
        });
    }

    private void initComponents() {
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        setTitle("::[ Penolakan Imunisasi / Vaksinasi (Informed Refusal) ]::");

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(240, 245, 235)),
                "::[ Penolakan Imunisasi / Vaksinasi ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new Font("Tahoma", 0, 11), new Color(50, 50, 50)));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        FormInput = new widget.PanelBiasa();
        FormInput.setPreferredSize(new Dimension(960, 195));
        FormInput.setLayout(null);

        int y = 10;
        addLabel("No.Rawat :", 10, y, 85);
        TNoRw = new widget.TextBox();
        TNoRw.setEditable(false);
        TNoRw.setBounds(100, y, 130, 23);
        FormInput.add(TNoRw);

        addLabel("No.RM :", 235, y, 55);
        TNoRM = new widget.TextBox();
        TNoRM.setEditable(false);
        TNoRM.setBounds(295, y, 85, 23);
        FormInput.add(TNoRM);

        addLabel("Nama Pasien :", 385, y, 85);
        TNmPasien = new widget.TextBox();
        TNmPasien.setEditable(false);
        TNmPasien.setBounds(475, y, 250, 23);
        FormInput.add(TNmPasien);

        addLabel("Ke- :", 735, y, 35);
        CmbImunKe = new widget.ComboBox();
        CmbImunKe.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"1", "2", "3", "4", "5", "6", "Booster"}));
        CmbImunKe.setBounds(775, y, 85, 23);
        FormInput.add(CmbImunKe);

        y += 28;
        addLabel("Vaksin :", 10, y, 85);
        TKdImun = new widget.TextBox();
        TKdImun.setEditable(false);
        TKdImun.setBounds(100, y, 60, 23);
        FormInput.add(TKdImun);

        TNmImun = new widget.TextBox();
        TNmImun.setEditable(false);
        TNmImun.setBounds(163, y, 235, 23);
        FormInput.add(TNmImun);

        BtnImun = new widget.Button();
        BtnImun.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnImun.setToolTipText("Pilih Jenis Imunisasi");
        BtnImun.setBounds(401, y, 28, 23);
        BtnImun.addActionListener(e -> {
            dlgImunisasi.isCek();
            dlgImunisasi.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgImunisasi.setLocationRelativeTo(internalFrame1);
            dlgImunisasi.setVisible(true);
        });
        FormInput.add(BtnImun);

        addLabel("Alasan :", 435, y, 55);
        CmbAlasan = new widget.ComboBox();
        CmbAlasan.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{
            "PATOBJ - Penolakan Pasien / Keluarga",
            "MEDPREC - Kontraindikasi / Pertimbangan Medis",
            "IMMUNE - Sudah Memiliki Imunitas",
            "OSTOCK - Stok Vaksin Kosong"
        }));
        CmbAlasan.setBounds(495, y, 365, 23);
        FormInput.add(CmbAlasan);

        y += 28;
        addLabel("Ket. Alasan :", 10, y, 85);
        TKeterangan = new widget.TextBox();
        TKeterangan.setDocument(new batasInput((byte) 250).getKata(TKeterangan));
        TKeterangan.setBounds(100, y, 420, 23);
        FormInput.add(TKeterangan);

        addLabel("Hubungan :", 530, y, 70);
        CmbHubungan = new widget.ComboBox();
        CmbHubungan.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{
            "Ibu", "Ayah", "Diri Sendiri", "Suami", "Istri", "Saudara Kandung", "Keluarga Lain"
        }));
        CmbHubungan.setBounds(605, y, 255, 23);
        FormInput.add(CmbHubungan);

        y += 28;
        addLabel("Nama Penolak :", 10, y, 85);
        TNamaPenolak = new widget.TextBox();
        TNamaPenolak.setDocument(new batasInput((byte) 100).getKata(TNamaPenolak));
        TNamaPenolak.setBounds(100, y, 250, 23);
        FormInput.add(TNamaPenolak);

        addLabel("No.KTP :", 360, y, 55);
        TNoKtpPenolak = new widget.TextBox();
        TNoKtpPenolak.setDocument(new batasInput((byte) 25).getKata(TNoKtpPenolak));
        TNoKtpPenolak.setBounds(420, y, 160, 23);
        FormInput.add(TNoKtpPenolak);

        addLabel("No.Telp :", 590, y, 55);
        TNoTelpPenolak = new widget.TextBox();
        TNoTelpPenolak.setDocument(new batasInput((byte) 30).getKata(TNoTelpPenolak));
        TNoTelpPenolak.setBounds(650, y, 210, 23);
        FormInput.add(TNoTelpPenolak);

        y += 28;
        addLabel("Alamat :", 10, y, 85);
        TAlamatPenolak = new widget.TextBox();
        TAlamatPenolak.setDocument(new batasInput((byte) 200).getKata(TAlamatPenolak));
        TAlamatPenolak.setBounds(100, y, 760, 23);
        FormInput.add(TAlamatPenolak);

        y += 28;
        addLabel("Dokter :", 10, y, 85);
        TKdDokter = new widget.TextBox();
        TKdDokter.setEditable(false);
        TKdDokter.setBounds(100, y, 80, 23);
        FormInput.add(TKdDokter);

        TNmDokter = new widget.TextBox();
        TNmDokter.setEditable(false);
        TNmDokter.setBounds(183, y, 215, 23);
        FormInput.add(TNmDokter);

        BtnDokter = new widget.Button();
        BtnDokter.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnDokter.setBounds(401, y, 28, 23);
        BtnDokter.addActionListener(e -> {
            dlgDokter.isCek();
            dlgDokter.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgDokter.setLocationRelativeTo(internalFrame1);
            dlgDokter.setVisible(true);
        });
        FormInput.add(BtnDokter);

        addLabel("Perawat :", 440, y, 60);
        TKdPerawat = new widget.TextBox();
        TKdPerawat.setEditable(false);
        TKdPerawat.setBounds(505, y, 85, 23);
        FormInput.add(TKdPerawat);

        TNmPerawat = new widget.TextBox();
        TNmPerawat.setEditable(false);
        TNmPerawat.setBounds(593, y, 235, 23);
        FormInput.add(TNmPerawat);

        BtnPerawat = new widget.Button();
        BtnPerawat.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnPerawat.setBounds(831, y, 28, 23);
        BtnPerawat.addActionListener(e -> {
            dlgPetugas.isCek();
            dlgPetugas.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgPetugas.setLocationRelativeTo(internalFrame1);
            dlgPetugas.setVisible(true);
        });
        FormInput.add(BtnPerawat);

        internalFrame1.add(FormInput, BorderLayout.PAGE_START);

        tbData = new widget.Table();
        tbData.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                getData();
            }
        });
        widget.ScrollPane scroll = new widget.ScrollPane();
        scroll.setViewportView(tbData);
        internalFrame1.add(scroll, BorderLayout.CENTER);

        JPanel jPanel3 = new JPanel(new BorderLayout(1, 1));
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new Dimension(44, 100));

        widget.panelisi panelGlass9 = new widget.panelisi();
        panelGlass9.setPreferredSize(new Dimension(44, 44));
        panelGlass9.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        panelGlass9.add(makeLabel("Tanggal :"));
        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(90, 23));
        panelGlass9.add(DTPCari1);

        panelGlass9.add(makeLabel("s.d."));
        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(90, 23));
        panelGlass9.add(DTPCari2);

        panelGlass9.add(makeLabel("Key Word :"));
        TCari = new widget.TextBox();
        TCari.setPreferredSize(new Dimension(210, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    tampil();
                }
            }
        });
        panelGlass9.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('C');
        BtnCari.setToolTipText("Alt+C");
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(e -> tampil());
        panelGlass9.add(BtnCari);

        widget.panelisi panelGlass8 = new widget.panelisi();
        panelGlass8.setPreferredSize(new Dimension(44, 55));
        panelGlass8.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        BtnSimpan = new widget.Button();
        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setText("Simpan");
        BtnSimpan.setMnemonic('S');
        BtnSimpan.setToolTipText("Alt+S");
        BtnSimpan.setPreferredSize(new Dimension(100, 30));
        BtnSimpan.addActionListener(e -> simpan());
        panelGlass8.add(BtnSimpan);

        BtnBatal = new widget.Button();
        BtnBatal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Cancel-2-16x16.png")));
        BtnBatal.setText("Baru");
        BtnBatal.setMnemonic('B');
        BtnBatal.setToolTipText("Alt+B");
        BtnBatal.setPreferredSize(new Dimension(100, 30));
        BtnBatal.addActionListener(e -> baru());
        panelGlass8.add(BtnBatal);

        BtnHapus = new widget.Button();
        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setText("Hapus");
        BtnHapus.setMnemonic('H');
        BtnHapus.setToolTipText("Alt+H");
        BtnHapus.setPreferredSize(new Dimension(100, 30));
        BtnHapus.addActionListener(e -> hapus());
        panelGlass8.add(BtnHapus);

        BtnEdit = new widget.Button();
        BtnEdit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/inventaris.png")));
        BtnEdit.setText("Ganti");
        BtnEdit.setMnemonic('G');
        BtnEdit.setToolTipText("Alt+G");
        BtnEdit.setPreferredSize(new Dimension(100, 30));
        BtnEdit.addActionListener(e -> simpan());
        panelGlass8.add(BtnEdit);

        BtnPrint = new widget.Button();
        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setText("Cetak");
        BtnPrint.setMnemonic('T');
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setPreferredSize(new Dimension(100, 30));
        BtnPrint.addActionListener(e -> cetak());
        panelGlass8.add(BtnPrint);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua");
        BtnAll.setMnemonic('M');
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setPreferredSize(new Dimension(100, 30));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            tampil();
        });
        panelGlass8.add(BtnAll);

        panelGlass8.add(makeLabel("Record :"));
        LCount = new widget.Label();
        LCount.setText("0");
        LCount.setFont(new Font("Tahoma", 0, 11));
        LCount.setForeground(new Color(50, 50, 50));
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setPreferredSize(new Dimension(55, 23));
        panelGlass8.add(LCount);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setPreferredSize(new Dimension(100, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass9, BorderLayout.PAGE_START);
        jPanel3.add(panelGlass8, BorderLayout.CENTER);
        internalFrame1.add(jPanel3, BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private void addLabel(String text, int x, int y, int w) {
        widget.Label lbl = new widget.Label();
        lbl.setText(text);
        lbl.setFont(new Font("Tahoma", 0, 11));
        lbl.setForeground(new Color(50, 50, 50));
        lbl.setBounds(x, y, w, 23);
        FormInput.add(lbl);
    }

    private widget.Label makeLabel(String text) {
        widget.Label lbl = new widget.Label();
        lbl.setText(text);
        lbl.setFont(new Font("Tahoma", 0, 11));
        lbl.setForeground(new Color(50, 50, 50));
        lbl.setPreferredSize(new Dimension(60, 23));
        return lbl;
    }

    public void setPasien(String noRawat, String noRM, String nmPasien, String kdImun, String nmImun,
                          String ixKe, String kdDokter, String nmDokter, String kdPerawat, String nmPerawat) {
        TNoRw.setText(noRawat == null ? "" : noRawat.trim());
        TNoRM.setText(noRM == null ? "" : noRM.trim());
        TNmPasien.setText(nmPasien == null ? "" : nmPasien.trim());
        TKdImun.setText(kdImun == null ? "" : kdImun.trim());
        TNmImun.setText(nmImun == null ? "" : nmImun.trim());
        if (ixKe != null && !ixKe.trim().isEmpty()) {
            CmbImunKe.setSelectedItem("9".equals(ixKe.trim()) ? "Booster" : ixKe.trim());
        }
        TKdDokter.setText(kdDokter == null ? "" : kdDokter.trim());
        TNmDokter.setText(nmDokter == null ? "" : nmDokter.trim());
        TKdPerawat.setText(kdPerawat == null ? "" : kdPerawat.trim());
        TNmPerawat.setText(nmPerawat == null ? "" : nmPerawat.trim());

        if (!TNoRw.getText().isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "SELECT r.p_jawab, r.almt_pj, r.hubunganpj, p.no_tlp, r.kd_dokter, COALESCE(d.nm_dokter,'') AS nm_dokter " +
                    "FROM reg_periksa r INNER JOIN pasien p ON p.no_rkm_medis=r.no_rkm_medis " +
                    "LEFT JOIN dokter d ON d.kd_dokter=r.kd_dokter WHERE r.no_rawat=?")) {
                ps.setString(1, TNoRw.getText());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        TNamaPenolak.setText(rs.getString("p_jawab") == null ? "" : rs.getString("p_jawab"));
                        TAlamatPenolak.setText(rs.getString("almt_pj") == null ? "" : rs.getString("almt_pj"));
                        TNoTelpPenolak.setText(rs.getString("no_tlp") == null ? "" : rs.getString("no_tlp"));
                        if (TKdDokter.getText().trim().isEmpty()) {
                            TKdDokter.setText(rs.getString("kd_dokter") == null ? "" : rs.getString("kd_dokter"));
                            TNmDokter.setText(rs.getString("nm_dokter"));
                        }
                        String hub = rs.getString("hubunganpj");
                        if (hub != null && !hub.trim().isEmpty()) {
                            for (int i = 0; i < CmbHubungan.getItemCount(); i++) {
                                if (CmbHubungan.getItemAt(i).toString().equalsIgnoreCase(hub.trim())) {
                                    CmbHubungan.setSelectedIndex(i);
                                    break;
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("DlgPenolakanVaksin setPasien: " + e);
            }
        }
        tampil();
    }

    private void baru() {
        TKdImun.setText("");
        TNmImun.setText("");
        CmbImunKe.setSelectedIndex(0);
        CmbAlasan.setSelectedIndex(0);
        TKeterangan.setText("");
        TNamaPenolak.setText("");
        TNoKtpPenolak.setText("");
        TNoTelpPenolak.setText("");
        TAlamatPenolak.setText("");
    }

    private void simpan() {
        if (TNoRw.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "No.Rawat masih kosong!");
            return;
        }
        if (TKdImun.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Pilih jenis vaksin/imunisasi terlebih dahulu!");
            BtnImun.requestFocus();
            return;
        }
        if (TNamaPenolak.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Nama pihak yang menolak harus diisi!");
            TNamaPenolak.requestFocus();
            return;
        }
        String alasanFull = CmbAlasan.getSelectedItem().toString();
        String alasanKode = alasanFull.split(" - ")[0].trim();
        String alasanDisp = alasanFull.contains(" - ") ? alasanFull.split(" - ", 2)[1].trim() : alasanFull;
        String ixStr = CmbImunKe.getSelectedItem().toString();
        int ixInt = ixStr.equals("Booster") ? 9 : Integer.parseInt(ixStr);

        try (PreparedStatement psCek = koneksi.prepareStatement(
                "SELECT COUNT(*) FROM imunisasi_penolakan WHERE no_rawat=? AND kode_imunisasi=? AND no_imunisasi=? AND status_kirim=1")) {
            psCek.setString(1, TNoRw.getText().trim());
            psCek.setString(2, TKdImun.getText().trim());
            psCek.setInt(3, ixInt);
            try (ResultSet rsCek = psCek.executeQuery()) {
                if (rsCek.next() && rsCek.getInt(1) > 0) {
                    JOptionPane.showMessageDialog(null, "Data penolakan ini sudah terkirim ke SatuSehat, tidak dapat diubah!");
                    return;
                }
            }
        } catch (Exception e) {
            System.out.println("DlgPenolakanVaksin cek status_kirim: " + e);
        }

        try (PreparedStatement ps = koneksi.prepareStatement(
                "INSERT INTO imunisasi_penolakan (no_rawat, no_rkm_medis, kode_imunisasi, no_imunisasi, " +
                "tgl_penolakan, jam_penolakan, alasan_kode, alasan_display, alasan_ket, hubungan_penolak, " +
                "nama_penolak, no_ktp_penolak, alamat_penolak, no_telp_penolak, kd_dokter, kd_perawat, status_kirim, user_input) " +
                "VALUES (?,?,?,?,CURDATE(),CURTIME(),?,?,?,?,?,?,?,?,?,?,0,?) " +
                "ON DUPLICATE KEY UPDATE alasan_kode=VALUES(alasan_kode), alasan_display=VALUES(alasan_display), " +
                "alasan_ket=VALUES(alasan_ket), hubungan_penolak=VALUES(hubungan_penolak), nama_penolak=VALUES(nama_penolak), " +
                "no_ktp_penolak=VALUES(no_ktp_penolak), alamat_penolak=VALUES(alamat_penolak), no_telp_penolak=VALUES(no_telp_penolak), " +
                "kd_dokter=VALUES(kd_dokter), kd_perawat=VALUES(kd_perawat)")) {
            ps.setString(1, TNoRw.getText().trim());
            ps.setString(2, TNoRM.getText().trim());
            ps.setString(3, TKdImun.getText().trim());
            ps.setInt(4, ixInt);
            ps.setString(5, alasanKode);
            ps.setString(6, alasanDisp);
            ps.setString(7, TKeterangan.getText().trim());
            ps.setString(8, CmbHubungan.getSelectedItem().toString());
            ps.setString(9, TNamaPenolak.getText().trim());
            ps.setString(10, TNoKtpPenolak.getText().trim());
            ps.setString(11, TAlamatPenolak.getText().trim());
            ps.setString(12, TNoTelpPenolak.getText().trim());
            ps.setString(13, TKdDokter.getText().trim());
            ps.setString(14, TKdPerawat.getText().trim());
            ps.setString(15, akses.getkode());
            ps.executeUpdate();
            JOptionPane.showMessageDialog(null, "Data penolakan vaksin berhasil disimpan.");
            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal simpan penolakan: " + e.getMessage());
        }
    }

    private void hapus() {
        int r = tbData.getSelectedRow();
        if (r == -1) {
            JOptionPane.showMessageDialog(null, "Pilih data pada tabel terlebih dahulu!");
            return;
        }
        if ("1".equals(tabMode.getValueAt(r, 19).toString())) {
            JOptionPane.showMessageDialog(null, "Data sudah terkirim ke SatuSehat, tidak dapat dihapus!");
            return;
        }
        if (JOptionPane.showConfirmDialog(null, "Yakin hapus data penolakan ini?", "Konfirmasi", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        String ixStr = tabMode.getValueAt(r, 7).toString();
        int ixInt = ixStr.equals("Booster") ? 9 : Integer.parseInt(ixStr);
        try (PreparedStatement ps = koneksi.prepareStatement(
                "DELETE FROM imunisasi_penolakan WHERE no_rawat=? AND kode_imunisasi=? AND no_imunisasi=?")) {
            ps.setString(1, tabMode.getValueAt(r, 0).toString());
            ps.setString(2, tabMode.getValueAt(r, 5).toString());
            ps.setInt(3, ixInt);
            ps.executeUpdate();
            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal hapus: " + e.getMessage());
        }
    }

    private void getData() {
        int r = tbData.getSelectedRow();
        if (r == -1) return;
        TNoRw.setText(tabMode.getValueAt(r, 0).toString());
        TNoRM.setText(tabMode.getValueAt(r, 1).toString());
        TNmPasien.setText(tabMode.getValueAt(r, 2).toString());
        TKdImun.setText(tabMode.getValueAt(r, 5).toString());
        TNmImun.setText(tabMode.getValueAt(r, 6).toString());
        CmbImunKe.setSelectedItem(tabMode.getValueAt(r, 7).toString());
        String kode = tabMode.getValueAt(r, 8).toString();
        for (int i = 0; i < CmbAlasan.getItemCount(); i++) {
            if (CmbAlasan.getItemAt(i).toString().startsWith(kode)) {
                CmbAlasan.setSelectedIndex(i);
                break;
            }
        }
        TKeterangan.setText(tabMode.getValueAt(r, 10).toString());
        CmbHubungan.setSelectedItem(tabMode.getValueAt(r, 11).toString());
        TNamaPenolak.setText(tabMode.getValueAt(r, 12).toString());
        TNoKtpPenolak.setText(tabMode.getValueAt(r, 13).toString());
        TNoTelpPenolak.setText(tabMode.getValueAt(r, 14).toString());
        TAlamatPenolak.setText(tabMode.getValueAt(r, 15).toString());
        TKdDokter.setText(tabMode.getValueAt(r, 16).toString());
        TNmDokter.setText(TKdDokter.getText().trim().isEmpty() ? "" : Sequel.cariIsi("select nm_dokter from dokter where kd_dokter=?", TKdDokter.getText().trim()));
        TKdPerawat.setText(tabMode.getValueAt(r, 17).toString());
        TNmPerawat.setText(TKdPerawat.getText().trim().isEmpty() ? "" : Sequel.cariIsi("select nama from petugas where nip=?", TKdPerawat.getText().trim()));
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String kw = "%" + TCari.getText().trim() + "%";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT ip.no_rawat, ip.no_rkm_medis, p.nm_pasien, ip.tgl_penolakan, ip.jam_penolakan, " +
                "ip.kode_imunisasi, COALESCE(mi.nama_imunisasi,'') AS nama_imunisasi, ip.no_imunisasi, " +
                "ip.alasan_kode, ip.alasan_display, COALESCE(ip.alasan_ket,'') AS alasan_ket, " +
                "ip.hubungan_penolak, ip.nama_penolak, COALESCE(ip.no_ktp_penolak,'') AS no_ktp_penolak, " +
                "COALESCE(ip.no_telp_penolak,'') AS no_telp_penolak, COALESCE(ip.alamat_penolak,'') AS alamat_penolak, " +
                "COALESCE(ip.kd_dokter,'') AS kd_dokter, COALESCE(ip.kd_perawat,'') AS kd_perawat, " +
                "COALESCE(ip.id_immunization_ss,'') AS id_immunization_ss, ip.status_kirim " +
                "FROM imunisasi_penolakan ip " +
                "INNER JOIN pasien p ON p.no_rkm_medis=ip.no_rkm_medis " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=ip.kode_imunisasi " +
                "WHERE ip.tgl_penolakan BETWEEN ? AND ? " +
                "AND (ip.no_rawat LIKE ? OR ip.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR ip.nama_penolak LIKE ? OR COALESCE(mi.nama_imunisasi,'') LIKE ?) " +
                "ORDER BY ip.tgl_penolakan DESC, ip.jam_penolakan DESC")) {
            ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            ps.setString(3, kw);
            ps.setString(4, kw);
            ps.setString(5, kw);
            ps.setString(6, kw);
            ps.setString(7, kw);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int ke = rs.getInt("no_imunisasi");
                    tabMode.addRow(new Object[]{
                        rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                        rs.getString("tgl_penolakan"), rs.getString("jam_penolakan"),
                        rs.getString("kode_imunisasi"), rs.getString("nama_imunisasi"),
                        ke == 9 ? "Booster" : String.valueOf(ke),
                        rs.getString("alasan_kode"), rs.getString("alasan_display"), rs.getString("alasan_ket"),
                        rs.getString("hubungan_penolak"), rs.getString("nama_penolak"),
                        rs.getString("no_ktp_penolak"), rs.getString("no_telp_penolak"), rs.getString("alamat_penolak"),
                        rs.getString("kd_dokter"), rs.getString("kd_perawat"),
                        rs.getString("id_immunization_ss"), rs.getString("status_kirim")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("DlgPenolakanVaksin tampil: " + e);
        }
        LCount.setText(String.valueOf(tabMode.getRowCount()));
    }

    private void cetak() {
        int r = tbData.getSelectedRow();
        if (r == -1) {
            JOptionPane.showMessageDialog(null, "Pilih baris penolakan vaksin yang akan dicetak!");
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
        param.put("logo", Sequel.cariGambar("select setting.logo from setting"));
        String ixStr = tabMode.getValueAt(r, 7).toString();
        int ixInt = ixStr.equals("Booster") ? 9 : Integer.parseInt(ixStr);

        Valid.MyReportqry("rptSuratPenolakanVaksin.jasper", "report", "::[ Surat Penolakan Imunisasi / Vaksinasi ]::",
                "SELECT ip.no_rawat, ip.no_rkm_medis, p.nm_pasien, p.jk, p.tgl_lahir, COALESCE(p.tmp_lahir,'-') AS tmp_lahir, " +
                "CONCAT(COALESCE(p.alamat,''),', ',COALESCE(kel.nm_kel,''),', ',COALESCE(kec.nm_kec,''),', ',COALESCE(kab.nm_kab,'')) AS alamat_pasien, " +
                "ip.tgl_penolakan, ip.jam_penolakan, COALESCE(mi.nama_imunisasi, ip.kode_imunisasi) AS nama_imunisasi, " +
                "ip.no_imunisasi, ip.alasan_kode, ip.alasan_display, COALESCE(ip.alasan_ket,'-') AS alasan_ket, " +
                "ip.hubungan_penolak, ip.nama_penolak, COALESCE(ip.no_ktp_penolak,'-') AS no_ktp_penolak, " +
                "COALESCE(ip.no_telp_penolak,'-') AS no_telp_penolak, COALESCE(ip.alamat_penolak,'-') AS alamat_penolak, " +
                "COALESCE(d.nm_dokter,'-') AS nm_dokter, COALESCE(pt.nama,'-') AS nm_perawat " +
                "FROM imunisasi_penolakan ip " +
                "INNER JOIN pasien p ON p.no_rkm_medis=ip.no_rkm_medis " +
                "LEFT JOIN kelurahan kel ON p.kd_kel=kel.kd_kel " +
                "LEFT JOIN kecamatan kec ON p.kd_kec=kec.kd_kec " +
                "LEFT JOIN kabupaten kab ON p.kd_kab=kab.kd_kab " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=ip.kode_imunisasi " +
                "LEFT JOIN dokter d ON d.kd_dokter=ip.kd_dokter " +
                "LEFT JOIN petugas pt ON pt.nip=ip.kd_perawat " +
                "WHERE ip.no_rawat='" + tabMode.getValueAt(r, 0).toString() + "' " +
                "AND ip.kode_imunisasi='" + tabMode.getValueAt(r, 5).toString() + "' " +
                "AND ip.no_imunisasi=" + ixInt, param);
        this.setCursor(Cursor.getDefaultCursor());
    }
}
