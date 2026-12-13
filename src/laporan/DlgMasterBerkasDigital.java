package laporan;

import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * Pengelolaan Master Kategori Berkas Digital secara Native Swing
 * RSIA ESTO EBHU
 */
public class DlgMasterBerkasDigital extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final Connection koneksi = koneksiDB.condb();
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private PreparedStatement ps;
    private ResultSet rs;

    private widget.InternalFrame internalFrame1;
    private widget.panelisi panelInput;
    private widget.panelisi panelNavigasi;
    private widget.ScrollPane Scroll;
    private widget.Table tbKategori;
    private widget.Label jLabel1;
    private widget.Label jLabel2;
    private widget.Label jLabel3;
    private widget.Label LCount;
    private widget.TextBox TKd;
    private widget.TextBox TNm;
    private widget.TextBox TCari;
    private widget.Button BtnSimpan;
    private widget.Button BtnBatal;
    private widget.Button BtnHapus;
    private widget.Button BtnEdit;
    private widget.Button BtnCari;
    private widget.Button BtnAll;
    private widget.Button BtnKeluar;

    public DlgMasterBerkasDigital(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        tabMode = new DefaultTableModel(null, new Object[]{"Kode Berkas", "Nama Kategori Berkas"}) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };

        tbKategori.setModel(tabMode);
        tbKategori.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbKategori.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 2; i++) {
            TableColumn column = tbKategori.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(120);
            } else if (i == 1) {
                column.setPreferredWidth(450);
            }
        }
        tbKategori.setDefaultRenderer(Object.class, new WarnaTable());

        TKd.setDocument(new batasInput((byte) 10).getKata(TKd));
        TNm.setDocument(new batasInput((byte) 100).getKata(TNm));
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        if (koneksiDB.CARICEPAT().equals("aktif")) {
            TCari.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 1) {
                        tampil();
                    }
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 1) {
                        tampil();
                    }
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 1) {
                        tampil();
                    }
                }
            });
        }
    }

    private void initComponents() {
        setTitle("::[ Master Kategori Berkas Digital Perawatan ]::");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setModal(true);
        setSize(650, 480);
        setLocationRelativeTo(null);

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // Panel Input (Atas)
        panelInput = new widget.panelisi();
        panelInput.setPreferredSize(new Dimension(100, 75));
        panelInput.setLayout(null);

        jLabel1 = new widget.Label();
        jLabel1.setText("Kode Berkas :");
        jLabel1.setBounds(0, 10, 100, 23);
        panelInput.add(jLabel1);

        TKd = new widget.TextBox();
        TKd.setBounds(105, 10, 110, 23);
        panelInput.add(TKd);

        jLabel2 = new widget.Label();
        jLabel2.setText("Nama Kategori :");
        jLabel2.setBounds(0, 40, 100, 23);
        panelInput.add(jLabel2);

        TNm = new widget.TextBox();
        TNm.setBounds(105, 40, 450, 23);
        panelInput.add(TNm);

        internalFrame1.add(panelInput, BorderLayout.NORTH);

        // Tabel Data (Tengah)
        Scroll = new widget.ScrollPane();
        tbKategori = new widget.Table();
        tbKategori.addMouseListener(new MouseListener() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (tabMode.getRowCount() != 0) {
                    pilihData();
                }
            }

            @Override public void mousePressed(MouseEvent e) {}
            @Override public void mouseReleased(MouseEvent e) {}
            @Override public void mouseEntered(MouseEvent e) {}
            @Override public void mouseExited(MouseEvent e) {}
        });
        tbKategori.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if ((e.getKeyCode() == KeyEvent.VK_UP) || (e.getKeyCode() == KeyEvent.VK_DOWN)) {
                    pilihData();
                }
            }
            @Override public void keyReleased(KeyEvent e) {}
        });
        Scroll.setViewportView(tbKategori);
        internalFrame1.add(Scroll, BorderLayout.CENTER);

        // Panel Navigasi & Tombol (Bawah)
        panelNavigasi = new widget.panelisi();
        panelNavigasi.setPreferredSize(new Dimension(100, 55));
        panelNavigasi.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 9));

        jLabel3 = new widget.Label();
        jLabel3.setText("Key Word :");
        panelNavigasi.add(jLabel3);

        TCari = new widget.TextBox();
        TCari.setPreferredSize(new Dimension(140, 23));
        panelNavigasi.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('1');
        BtnCari.setToolTipText("Alt+1");
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener((ActionEvent e) -> tampil());
        panelNavigasi.add(BtnCari);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('2');
        BtnAll.setToolTipText("Alt+2");
        BtnAll.setPreferredSize(new Dimension(28, 23));
        BtnAll.addActionListener((ActionEvent e) -> {
            TCari.setText("");
            tampil();
        });
        panelNavigasi.add(BtnAll);

        BtnSimpan = new widget.Button();
        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setMnemonic('S');
        BtnSimpan.setText("Simpan");
        BtnSimpan.setToolTipText("Alt+S");
        BtnSimpan.setPreferredSize(new Dimension(95, 30));
        BtnSimpan.addActionListener((ActionEvent e) -> simpan());
        panelNavigasi.add(BtnSimpan);

        BtnBatal = new widget.Button();
        BtnBatal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Cancel-2-16x16.png")));
        BtnBatal.setMnemonic('B');
        BtnBatal.setText("Baru");
        BtnBatal.setToolTipText("Alt+B");
        BtnBatal.setPreferredSize(new Dimension(85, 30));
        BtnBatal.addActionListener((ActionEvent e) -> kosong());
        panelNavigasi.add(BtnBatal);

        BtnHapus = new widget.Button();
        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setMnemonic('H');
        BtnHapus.setText("Hapus");
        BtnHapus.setToolTipText("Alt+H");
        BtnHapus.setPreferredSize(new Dimension(90, 30));
        BtnHapus.addActionListener((ActionEvent e) -> hapus());
        panelNavigasi.add(BtnHapus);

        BtnEdit = new widget.Button();
        BtnEdit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/inventaris.png")));
        BtnEdit.setMnemonic('G');
        BtnEdit.setText("Ganti");
        BtnEdit.setToolTipText("Alt+G");
        BtnEdit.setPreferredSize(new Dimension(85, 30));
        BtnEdit.addActionListener((ActionEvent e) -> edit());
        panelNavigasi.add(BtnEdit);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setPreferredSize(new Dimension(90, 30));
        BtnKeluar.addActionListener((ActionEvent e) -> dispose());
        panelNavigasi.add(BtnKeluar);

        LCount = new widget.Label();
        LCount.setText("0 Record");
        panelNavigasi.add(LCount);

        internalFrame1.add(panelNavigasi, BorderLayout.SOUTH);

        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            String sql = "SELECT master_berkas_digital.kode, master_berkas_digital.nama " +
                         "FROM master_berkas_digital " +
                         "WHERE master_berkas_digital.kode LIKE ? OR master_berkas_digital.nama LIKE ? " +
                         "ORDER BY master_berkas_digital.kode ASC";
            ps = koneksi.prepareStatement(sql);
            try {
                ps.setString(1, "%" + TCari.getText().trim() + "%");
                ps.setString(2, "%" + TCari.getText().trim() + "%");
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        rs.getString("kode"),
                        rs.getString("nama")
                    });
                }
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Master Berkas Digital : " + e);
        }
        LCount.setText(tabMode.getRowCount() + " Record");
    }

    private void pilihData() {
        int row = tbKategori.getSelectedRow();
        if (row != -1) {
            TKd.setText(tabMode.getValueAt(row, 0).toString());
            TNm.setText(tabMode.getValueAt(row, 1).toString());
        }
    }

    private void simpan() {
        if (TKd.getText().trim().isEmpty()) {
            Valid.textKosong(TKd, "Kode Berkas");
            return;
        }
        if (TNm.getText().trim().isEmpty()) {
            Valid.textKosong(TNm, "Nama Kategori Berkas");
            return;
        }

        if (Sequel.cariInteger("SELECT count(kode) FROM master_berkas_digital WHERE kode=?", TKd.getText().trim()) > 0) {
            JOptionPane.showMessageDialog(null, "Kode berkas " + TKd.getText() + " sudah terdaftar di database! Gunakan kode lain atau klik Ganti.", "Peringatan", JOptionPane.WARNING_MESSAGE);
            TKd.requestFocus();
            return;
        }

        if (Sequel.menyimpantf("master_berkas_digital", "'" + TKd.getText().trim() + "','" + TNm.getText().trim() + "'", "Master Kategori Berkas Digital")) {
            tampil();
            kosong();
        }
    }

    private void edit() {
        if (TKd.getText().trim().isEmpty()) {
            Valid.textKosong(TKd, "Kode Berkas");
            return;
        }
        if (TNm.getText().trim().isEmpty()) {
            Valid.textKosong(TNm, "Nama Kategori Berkas");
            return;
        }

        if (Sequel.mengedittf("master_berkas_digital", "kode='" + TKd.getText().trim() + "'", "nama='" + TNm.getText().trim() + "'")) {
            tampil();
            kosong();
        }
    }

    private void hapus() {
        if (TKd.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Pilih kategori berkas yang ingin dihapus pada tabel!");
            return;
        }

        // Proteksi integritas foreign key
        int countUsed = Sequel.cariInteger("SELECT count(kode) FROM berkas_digital_perawatan WHERE kode=?", TKd.getText().trim());
        if (countUsed > 0) {
            JOptionPane.showMessageDialog(null, 
                "Kategori berkas [" + TKd.getText() + " - " + TNm.getText() + "] tidak dapat dihapus!\n" +
                "Kategori ini masih digunakan pada " + countUsed + " berkas perawatan pasien di database.", 
                "Peringatan Proteksi Data", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (JOptionPane.showConfirmDialog(null, "Apakah Anda yakin ingin menghapus kategori berkas [" + TKd.getText() + "]?", "Konfirmasi Hapus", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            if (Sequel.meghapustf("master_berkas_digital", "kode", TKd.getText().trim())) {
                tampil();
                kosong();
            }
        }
    }

    public void kosong() {
        TKd.setText("");
        TNm.setText("");
        TKd.requestFocus();
    }
}
