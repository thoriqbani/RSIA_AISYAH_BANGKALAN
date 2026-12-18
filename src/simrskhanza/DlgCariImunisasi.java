package simrskhanza;

import fungsi.batasInput;
import fungsi.validasi;
import javax.swing.table.DefaultTableModel;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;

/**
 * Dialog Cari Master Imunisasi
 * RS Esto Ebhu - Modul Imunisasi Rawat Jalan
 */
public class DlgCariImunisasi extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;

    public DlgCariImunisasi(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        tabMode = new DefaultTableModel(null, new Object[]{
            "Kode", "Nama Imunisasi"
        }) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        initComponents();
        tbImunisasi.setModel(tabMode);
        tbImunisasi.getColumnModel().getColumn(0).setPreferredWidth(60);
        tbImunisasi.getColumnModel().getColumn(1).setPreferredWidth(300);

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { isCek(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { isCek(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { isCek(); }
        });

        tbImunisasi.addKeyListener(new KeyListener() {
            @Override public void keyTyped(KeyEvent e) {}
            @Override public void keyReleased(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) dispose();
            }
        });

        tbImunisasi.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) dispose();
            }
        });
    }

    public void emptTeks() {
        TCari.setText("");
    }

    public void isCek() {
        validasi Valid = new validasi();
        Valid.tabelKosong(tabMode);
        java.sql.Connection koneksi = null;
        java.sql.PreparedStatement ps = null;
        java.sql.ResultSet rs = null;
        try {
            koneksi = fungsi.koneksiDB.condb();
            String sql = "SELECT kode_imunisasi, nama_imunisasi FROM master_imunisasi WHERE aktif=1 " +
                         (TCari.getText().trim().isEmpty() ? "" :
                         "AND (kode_imunisasi LIKE ? OR nama_imunisasi LIKE ?) ") +
                         "ORDER BY nama_imunisasi";
            ps = koneksi.prepareStatement(sql);
            if (!TCari.getText().trim().isEmpty()) {
                ps.setString(1, "%" + TCari.getText().trim() + "%");
                ps.setString(2, "%" + TCari.getText().trim() + "%");
            }
            rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("kode_imunisasi"),
                    rs.getString("nama_imunisasi")
                });
            }
            if (tabMode.getRowCount() > 0) tbImunisasi.setRowSelectionInterval(0, 0);
        } catch (Exception e) {
            System.out.println("DlgCariImunisasi error: " + e);
        } finally {
            try { if (rs != null) rs.close(); } catch (Exception e) {}
            try { if (ps != null) ps.close(); } catch (Exception e) {}
        }
    }

    public widget.Table getTable() { return tbImunisasi; }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        setTitle("Cari Imunisasi");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setLayout(new java.awt.BorderLayout());

        // Panel atas - search
        javax.swing.JPanel panelTop = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 5));
        panelTop.add(new javax.swing.JLabel("Cari :"));
        TCari = new widget.TextBox();
        TCari.setPreferredSize(new java.awt.Dimension(300, 23));
        TCari.setName("TCari");
        panelTop.add(TCari);
        add(panelTop, java.awt.BorderLayout.NORTH);

        // Tabel
        tbImunisasi = new widget.Table();
        tbImunisasi.setName("tbImunisasi");
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(tbImunisasi);
        add(scroll, java.awt.BorderLayout.CENTER);

        setSize(420, 350);
        setLocationRelativeTo(null);
    }

    private widget.TextBox TCari;
    private widget.Table tbImunisasi;
}
