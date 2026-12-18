package simrskhanza;

import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import kepegawaian.DlgCariPetugas;

/**
 * Form Observasi Pasca-Vaksinasi & Pelaporan KIPI (PMK 12/2017 & SatuSehat Observation KIPI).
 */
public final class DlgObservasiVaksin extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final DlgCariImunisasi dlgImunisasi = new DlgCariImunisasi(null, false);
    private final DlgCariPetugas dlgPetugas = new DlgCariPetugas(null, false);

    private widget.InternalFrame internalFrame1;
    private widget.PanelBiasa FormInput;
    private widget.TextBox TNoRw, TNoRM, TNmPasien, TKdImun, TNmImun, TNoBatch;
    private widget.TextBox TTD, TNadi, TSuhu, TRespirasi, TCatatan, TTindakLanjut, TKdPetugas, TNmPetugas, TCari;
    private widget.ComboBox CmbImunKe, CmbDurasi, CmbStatusKIPI, CmbGejala;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Table tbData;
    private widget.Label LCount;
    private widget.Button BtnImun, BtnPetugas, BtnSimpan, BtnBatal, BtnHapus, BtnAll, BtnCari, BtnKeluar;
    private String idImmunSS = "";

    public DlgObservasiVaksin(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        setSize(980, 620);
        setLocationRelativeTo(parent);

        tabMode = new DefaultTableModel(null, new Object[]{
            "ID", "No.Rawat", "No.RM", "Nama Pasien", "Tgl.Obs", "Jam",
            "Kd.Imun", "Nama Imunisasi", "Ke-", "No.Batch", "Durasi (mnt)",
            "Status KIPI", "Kode Gejala", "Gejala KIPI", "TD", "Nadi", "Suhu", "RR",
            "Catatan", "Tindak Lanjut", "Kd.Petugas", "ID Obs SS", "ID Immun SS", "Status Kirim"
        }) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        tbData.setModel(tabMode);
        tbData.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {45, 120, 75, 150, 85, 65, 55, 130, 35, 90, 75, 115, 85, 170, 65, 55, 55, 50, 180, 160, 75, 150, 150, 75};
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

        dlgPetugas.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (dlgPetugas.getTable().getSelectedRow() != -1) {
                    int r = dlgPetugas.getTable().getSelectedRow();
                    TKdPetugas.setText(dlgPetugas.getTable().getValueAt(r, 0).toString());
                    TNmPetugas.setText(dlgPetugas.getTable().getValueAt(r, 1).toString());
                }
            }
        });
    }

    private void initComponents() {
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        setTitle("::[ Observasi Pasca-Vaksinasi & Pelaporan KIPI ]::");

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(240, 245, 235)),
                "::[ Observasi Pasca-Vaksinasi & KIPI (PMK 12/2017) ]::",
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

        addLabel("Durasi (mnt) :", 735, y, 75);
        CmbDurasi = new widget.ComboBox();
        CmbDurasi.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"15", "30", "60"}));
        CmbDurasi.setBounds(815, y, 65, 23);
        FormInput.add(CmbDurasi);

        y += 28;
        addLabel("Vaksin :", 10, y, 85);
        TKdImun = new widget.TextBox();
        TKdImun.setEditable(false);
        TKdImun.setBounds(100, y, 55, 23);
        FormInput.add(TKdImun);

        TNmImun = new widget.TextBox();
        TNmImun.setEditable(false);
        TNmImun.setBounds(158, y, 200, 23);
        FormInput.add(TNmImun);

        BtnImun = new widget.Button();
        BtnImun.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnImun.setBounds(361, y, 28, 23);
        BtnImun.addActionListener(e -> {
            dlgImunisasi.isCek();
            dlgImunisasi.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgImunisasi.setLocationRelativeTo(internalFrame1);
            dlgImunisasi.setVisible(true);
        });
        FormInput.add(BtnImun);

        addLabel("Ke- :", 395, y, 30);
        CmbImunKe = new widget.ComboBox();
        CmbImunKe.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"1", "2", "3", "4", "5", "6", "Booster"}));
        CmbImunKe.setBounds(430, y, 75, 23);
        FormInput.add(CmbImunKe);

        addLabel("No.Batch :", 510, y, 65);
        TNoBatch = new widget.TextBox();
        TNoBatch.setDocument(new batasInput((byte) 40).getKata(TNoBatch));
        TNoBatch.setBounds(580, y, 120, 23);
        FormInput.add(TNoBatch);

        addLabel("Status :", 705, y, 45);
        CmbStatusKIPI = new widget.ComboBox();
        CmbStatusKIPI.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"Tidak Ada Reaksi", "Ada Reaksi KIPI"}));
        CmbStatusKIPI.setBounds(755, y, 130, 23);
        CmbStatusKIPI.addActionListener(e -> {
            boolean ada = "Ada Reaksi KIPI".equals(CmbStatusKIPI.getSelectedItem());
            CmbGejala.setEnabled(ada);
            if (!ada) {
                CmbGejala.setSelectedIndex(0);
            }
        });
        FormInput.add(CmbStatusKIPI);

        y += 28;
        addLabel("Gejala KIPI :", 10, y, 85);
        CmbGejala = new widget.ComboBox();
        CmbGejala.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{
            "-",
            "386661006 - Demam (Fever)",
            "247441003 - Kemerahan / Bengkak Lokal (Erythema)",
            "22253000 - Nyeri Area Suntikan (Pain)",
            "271807003 - Ruam Kulit (Skin Rash)",
            "422587007 - Mual / Muntah (Nausea)",
            "39579001 - Reaksi Anafilaksis (Anaphylaxis)",
            "415690000 - Reaksi KIPI Lainnya (Adverse reaction to vaccine)"
        }));
        CmbGejala.setEnabled(false);
        CmbGejala.setBounds(100, y, 360, 23);
        FormInput.add(CmbGejala);

        addLabel("TD :", 468, y, 28);
        TTD = new widget.TextBox();
        TTD.setBounds(500, y, 65, 23);
        FormInput.add(TTD);

        addLabel("Nadi :", 572, y, 38);
        TNadi = new widget.TextBox();
        TNadi.setBounds(612, y, 50, 23);
        FormInput.add(TNadi);

        addLabel("Suhu :", 668, y, 42);
        TSuhu = new widget.TextBox();
        TSuhu.setBounds(712, y, 50, 23);
        FormInput.add(TSuhu);

        addLabel("RR :", 768, y, 28);
        TRespirasi = new widget.TextBox();
        TRespirasi.setBounds(800, y, 50, 23);
        FormInput.add(TRespirasi);

        y += 28;
        addLabel("Catatan :", 10, y, 85);
        TCatatan = new widget.TextBox();
        TCatatan.setDocument(new batasInput((byte) 250).getKata(TCatatan));
        TCatatan.setBounds(100, y, 780, 23);
        FormInput.add(TCatatan);

        y += 28;
        addLabel("Tindak Lanjut :", 10, y, 85);
        TTindakLanjut = new widget.TextBox();
        TTindakLanjut.setDocument(new batasInput((byte) 250).getKata(TTindakLanjut));
        TTindakLanjut.setBounds(100, y, 780, 23);
        FormInput.add(TTindakLanjut);

        y += 28;
        addLabel("Petugas :", 10, y, 85);
        TKdPetugas = new widget.TextBox();
        TKdPetugas.setEditable(false);
        TKdPetugas.setBounds(100, y, 90, 23);
        FormInput.add(TKdPetugas);

        TNmPetugas = new widget.TextBox();
        TNmPetugas.setEditable(false);
        TNmPetugas.setBounds(193, y, 250, 23);
        FormInput.add(TNmPetugas);

        BtnPetugas = new widget.Button();
        BtnPetugas.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnPetugas.setBounds(446, y, 28, 23);
        BtnPetugas.addActionListener(e -> {
            dlgPetugas.isCek();
            dlgPetugas.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlgPetugas.setLocationRelativeTo(internalFrame1);
            dlgPetugas.setVisible(true);
        });
        FormInput.add(BtnPetugas);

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
        LCount.setPreferredSize(new Dimension(60, 23));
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
                          String ixKe, String kdPetugas, String nmPetugas, String idImmunSS) {
        TNoRw.setText(noRawat == null ? "" : noRawat.trim());
        TNoRM.setText(noRM == null ? "" : noRM.trim());
        TNmPasien.setText(nmPasien == null ? "" : nmPasien.trim());
        TKdImun.setText(kdImun == null ? "" : kdImun.trim());
        TNmImun.setText(nmImun == null ? "" : nmImun.trim());
        if (ixKe != null && !ixKe.trim().isEmpty()) {
            CmbImunKe.setSelectedItem("9".equals(ixKe.trim()) ? "Booster" : ixKe.trim());
        }
        TKdPetugas.setText(kdPetugas == null ? "" : kdPetugas.trim());
        TNmPetugas.setText(nmPetugas == null ? "" : nmPetugas.trim());
        this.idImmunSS = idImmunSS == null ? "" : idImmunSS.trim();

        if (!TNoRw.getText().isEmpty() && !TKdImun.getText().isEmpty()) {
            String ixStr = CmbImunKe.getSelectedItem().toString();
            int ixInt = ixStr.equals("Booster") ? 9 : Integer.parseInt(ixStr);
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "SELECT COALESCE(no_lot,'') AS no_lot, COALESCE(satusehat_id,'') AS satusehat_id " +
                    "FROM riwayat_imunisasi WHERE no_rawat=? AND kode_imunisasi=? AND no_imunisasi=? LIMIT 1")) {
                ps.setString(1, TNoRw.getText());
                ps.setString(2, TKdImun.getText());
                ps.setInt(3, ixInt);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (TNoBatch.getText().trim().isEmpty()) {
                            TNoBatch.setText(rs.getString("no_lot"));
                        }
                        if (this.idImmunSS.isEmpty()) {
                            this.idImmunSS = rs.getString("satusehat_id");
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("DlgObservasiVaksin setPasien: " + e);
            }
        }
        if (this.idImmunSS.isEmpty() && !TNoRw.getText().isEmpty()) {
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "SELECT COALESCE(id_immunization,'') AS id_immunization FROM satu_sehat_immunization " +
                    "WHERE no_rawat=? ORDER BY tgl_perawatan DESC, jam DESC LIMIT 1")) {
                ps.setString(1, TNoRw.getText());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        this.idImmunSS = rs.getString("id_immunization");
                    }
                }
            } catch (Exception e) {
                System.out.println("DlgObservasiVaksin fallback idImmunSS: " + e);
            }
        }
        tampil();
    }

    private void baru() {
        TKdImun.setText("");
        TNmImun.setText("");
        TNoBatch.setText("");
        CmbDurasi.setSelectedIndex(0);
        CmbStatusKIPI.setSelectedIndex(0);
        CmbGejala.setSelectedIndex(0);
        TTD.setText("");
        TNadi.setText("");
        TSuhu.setText("");
        TRespirasi.setText("");
        TCatatan.setText("");
        TTindakLanjut.setText("");
    }

    private void simpan() {
        if (TNoRw.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "No.Rawat masih kosong!");
            return;
        }
        String statusKipi = CmbStatusKIPI.getSelectedItem().toString();
        String gejalaFull = CmbGejala.getSelectedItem().toString();
        String gejalaKode = "";
        String gejalaDisp = "";
        if ("Ada Reaksi KIPI".equals(statusKipi)) {
            if ("-".equals(gejalaFull)) {
                JOptionPane.showMessageDialog(null, "Pilih gejala KIPI terlebih dahulu!");
                CmbGejala.requestFocus();
                return;
            }
            gejalaKode = gejalaFull.split(" - ")[0].trim();
            gejalaDisp = gejalaFull.contains(" - ") ? gejalaFull.split(" - ", 2)[1].trim() : gejalaFull;
        }
        String ixStr = CmbImunKe.getSelectedItem().toString();
        int ixInt = ixStr.equals("Booster") ? 9 : Integer.parseInt(ixStr);

        try (PreparedStatement ps = koneksi.prepareStatement(
                "INSERT INTO imunisasi_observasi (no_rawat, no_rkm_medis, tgl_observasi, jam_observasi, " +
                "kode_imunisasi, no_imunisasi, no_batch, durasi_menit, status_kipi, gejala_kode, gejala_display, " +
                "td, nadi, suhu, respirasi, catatan, tindak_lanjut, kd_petugas, id_immunization_ss, status_kirim, user_input) " +
                "VALUES (?,?,CURDATE(),CURTIME(),?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0,?)")) {
            ps.setString(1, TNoRw.getText().trim());
            ps.setString(2, TNoRM.getText().trim());
            ps.setString(3, TKdImun.getText().trim().isEmpty() ? null : TKdImun.getText().trim());
            ps.setInt(4, ixInt);
            ps.setString(5, TNoBatch.getText().trim());
            ps.setInt(6, Integer.parseInt(CmbDurasi.getSelectedItem().toString()));
            ps.setString(7, statusKipi);
            ps.setString(8, gejalaKode.isEmpty() ? null : gejalaKode);
            ps.setString(9, gejalaDisp.isEmpty() ? null : gejalaDisp);
            ps.setString(10, TTD.getText().trim());
            ps.setString(11, TNadi.getText().trim());
            ps.setString(12, TSuhu.getText().trim());
            ps.setString(13, TRespirasi.getText().trim());
            ps.setString(14, TCatatan.getText().trim());
            ps.setString(15, TTindakLanjut.getText().trim());
            ps.setString(16, TKdPetugas.getText().trim());
            ps.setString(17, idImmunSS.isEmpty() ? null : idImmunSS);
            ps.setString(18, akses.getkode());
            ps.executeUpdate();
            JOptionPane.showMessageDialog(null, "Data observasi vaksin berhasil disimpan.");
            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal simpan observasi: " + e.getMessage());
        }
    }

    private void hapus() {
        int r = tbData.getSelectedRow();
        if (r == -1) {
            JOptionPane.showMessageDialog(null, "Pilih data pada tabel terlebih dahulu!");
            return;
        }
        if ("1".equals(tabMode.getValueAt(r, 23).toString())) {
            JOptionPane.showMessageDialog(null, "Data sudah terkirim ke SatuSehat, tidak dapat dihapus!");
            return;
        }
        if (JOptionPane.showConfirmDialog(null, "Yakin hapus data observasi ini?", "Konfirmasi", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try (PreparedStatement ps = koneksi.prepareStatement("DELETE FROM imunisasi_observasi WHERE id=?")) {
            ps.setLong(1, Long.parseLong(tabMode.getValueAt(r, 0).toString()));
            ps.executeUpdate();
            tampil();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal hapus: " + e.getMessage());
        }
    }

    private void getData() {
        int r = tbData.getSelectedRow();
        if (r == -1) return;
        TNoRw.setText(tabMode.getValueAt(r, 1).toString());
        TNoRM.setText(tabMode.getValueAt(r, 2).toString());
        TNmPasien.setText(tabMode.getValueAt(r, 3).toString());
        TKdImun.setText(tabMode.getValueAt(r, 6).toString());
        TNmImun.setText(tabMode.getValueAt(r, 7).toString());
        CmbImunKe.setSelectedItem(tabMode.getValueAt(r, 8).toString());
        TNoBatch.setText(tabMode.getValueAt(r, 9).toString());
        CmbDurasi.setSelectedItem(tabMode.getValueAt(r, 10).toString());
        CmbStatusKIPI.setSelectedItem(tabMode.getValueAt(r, 11).toString());
        String gejalaKode = tabMode.getValueAt(r, 12).toString();
        if (gejalaKode.isEmpty()) {
            CmbGejala.setSelectedIndex(0);
        } else {
            for (int i = 0; i < CmbGejala.getItemCount(); i++) {
                if (CmbGejala.getItemAt(i).toString().startsWith(gejalaKode)) {
                    CmbGejala.setSelectedIndex(i);
                    break;
                }
            }
        }
        TTD.setText(tabMode.getValueAt(r, 14).toString());
        TNadi.setText(tabMode.getValueAt(r, 15).toString());
        TSuhu.setText(tabMode.getValueAt(r, 16).toString());
        TRespirasi.setText(tabMode.getValueAt(r, 17).toString());
        TCatatan.setText(tabMode.getValueAt(r, 18).toString());
        TTindakLanjut.setText(tabMode.getValueAt(r, 19).toString());
        TKdPetugas.setText(tabMode.getValueAt(r, 20).toString());
        TNmPetugas.setText(TKdPetugas.getText().trim().isEmpty() ? "" : Sequel.cariIsi("select nama from petugas where nip=?", TKdPetugas.getText().trim()));
        idImmunSS = tabMode.getValueAt(r, 22).toString();
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String kw = "%" + TCari.getText().trim() + "%";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT io.id, io.no_rawat, io.no_rkm_medis, p.nm_pasien, io.tgl_observasi, io.jam_observasi, " +
                "COALESCE(io.kode_imunisasi,'') AS kode_imunisasi, COALESCE(mi.nama_imunisasi,'') AS nama_imunisasi, " +
                "COALESCE(io.no_imunisasi,1) AS no_imunisasi, COALESCE(io.no_batch,'') AS no_batch, io.durasi_menit, " +
                "io.status_kipi, COALESCE(io.gejala_kode,'') AS gejala_kode, COALESCE(io.gejala_display,'') AS gejala_display, " +
                "COALESCE(io.td,'') AS td, COALESCE(io.nadi,'') AS nadi, COALESCE(io.suhu,'') AS suhu, COALESCE(io.respirasi,'') AS respirasi, " +
                "COALESCE(io.catatan,'') AS catatan, COALESCE(io.tindak_lanjut,'') AS tindak_lanjut, COALESCE(io.kd_petugas,'') AS kd_petugas, " +
                "COALESCE(io.id_observation_ss,'') AS id_observation_ss, COALESCE(io.id_immunization_ss,'') AS id_immunization_ss, io.status_kirim " +
                "FROM imunisasi_observasi io " +
                "INNER JOIN pasien p ON p.no_rkm_medis=io.no_rkm_medis " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=io.kode_imunisasi " +
                "WHERE io.tgl_observasi BETWEEN ? AND ? " +
                "AND (io.no_rawat LIKE ? OR io.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR COALESCE(mi.nama_imunisasi,'') LIKE ? OR COALESCE(io.gejala_display,'') LIKE ?) " +
                "ORDER BY io.tgl_observasi DESC, io.jam_observasi DESC")) {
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
                        rs.getLong("id"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                        rs.getString("tgl_observasi"), rs.getString("jam_observasi"),
                        rs.getString("kode_imunisasi"), rs.getString("nama_imunisasi"),
                        ke == 9 ? "Booster" : String.valueOf(ke), rs.getString("no_batch"), rs.getInt("durasi_menit"),
                        rs.getString("status_kipi"), rs.getString("gejala_kode"), rs.getString("gejala_display"),
                        rs.getString("td"), rs.getString("nadi"), rs.getString("suhu"), rs.getString("respirasi"),
                        rs.getString("catatan"), rs.getString("tindak_lanjut"), rs.getString("kd_petugas"),
                        rs.getString("id_observation_ss"), rs.getString("id_immunization_ss"), rs.getString("status_kirim")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("DlgObservasiVaksin tampil: " + e);
        }
        LCount.setText(String.valueOf(tabMode.getRowCount()));
    }
}
