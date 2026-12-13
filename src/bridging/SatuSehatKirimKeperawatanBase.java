package bridging;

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
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * Base dialog untuk pengiriman resource keperawatan SATUSEHAT
 * (FamilyMemberHistory, Goal, RiskAssessment).
 */
public abstract class SatuSehatKirimKeperawatanBase extends javax.swing.JDialog {

    protected final DefaultTableModel tabMode;
    protected final sekuel Sequel = new sekuel();
    protected final validasi Valid = new validasi();
    protected final Connection koneksi = koneksiDB.condb();
    protected final ApiSatuSehat api = new ApiSatuSehat();
    protected final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    protected final ObjectMapper mapper = new ObjectMapper();
    protected final String link = koneksiDB.URLFHIRSATUSEHAT();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private widget.InternalFrame internalFrame1;
    private widget.ScrollPane Scroll;
    private widget.Table tbData;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.ComboBox cmbStatus;
    private widget.TextBox TCari;
    private widget.Button BtnCari;
    private widget.Button BtnAll;
    private widget.Button BtnKirim;
    private widget.Button BtnKeluar;
    private widget.Label LCount;

    protected SatuSehatKirimKeperawatanBase(
            java.awt.Frame parent,
            boolean modal,
            String borderTitle,
            String detailHeader,
            String idHeader) {
        super(parent, modal);
        setSize(1020, 620);
        setLocationRelativeTo(parent);

        tabMode = new DefaultTableModel(null, new Object[]{
            "P", "Tanggal", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Sumber", detailHeader, "ID Encounter", idHeader, "Status Kirim"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : String.class;
            }
        };

        initUI(borderTitle);
    }

    protected abstract String[][] getSourceQueries();
    protected abstract String getTrackingTable();
    protected abstract String getTrackingIdColumn();
    protected abstract SatuSehatKeperawatanHelper.HasilKirim kirimSatuItem(String noRawat, String tanggal);

    private void initUI(String borderTitle) {
        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            borderTitle,
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        tbData = new widget.Table();
        tbData.setModel(tabMode);
        tbData.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {24, 130, 115, 75, 175, 125, 100, 260, 220, 220, 100};
        for (int i = 0; i < widths.length; i++) {
            TableColumn col = tbData.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
        }
        tbData.setDefaultRenderer(Object.class, new WarnaTable());

        JPopupMenu popup = new JPopupMenu();
        JMenuItem ppPilihSemua = new JMenuItem("Pilih Semua");
        ppPilihSemua.addActionListener(e -> setAllChecked(true));
        JMenuItem ppBatalSemua = new JMenuItem("Bersihkan Pilihan");
        ppBatalSemua.addActionListener(e -> setAllChecked(false));
        popup.add(ppPilihSemua);
        popup.add(ppBatalSemua);
        tbData.setComponentPopupMenu(popup);

        Scroll = new widget.ScrollPane();
        Scroll.setViewportView(tbData);
        internalFrame1.add(Scroll, BorderLayout.CENTER);

        widget.panelisi panelBottom = new widget.panelisi();
        panelBottom.setPreferredSize(new Dimension(100, 48));
        panelBottom.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        widget.Label jLabel1 = new widget.Label();
        jLabel1.setText("Tanggal :");
        jLabel1.setPreferredSize(new Dimension(55, 23));
        panelBottom.add(jLabel1);

        DTPCari1 = new widget.Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(90, 23));
        panelBottom.add(DTPCari1);

        widget.Label jLabel2 = new widget.Label();
        jLabel2.setText("s.d.");
        jLabel2.setPreferredSize(new Dimension(25, 23));
        panelBottom.add(jLabel2);

        DTPCari2 = new widget.Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(90, 23));
        panelBottom.add(DTPCari2);

        cmbStatus = new widget.ComboBox();
        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel<>(new String[]{"Semua", "Belum Terkirim", "Sudah Terkirim"}));
        cmbStatus.setPreferredSize(new Dimension(115, 23));
        panelBottom.add(cmbStatus);

        TCari = new widget.TextBox();
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.setPreferredSize(new Dimension(180, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    runBackground(() -> tampil());
                }
            }
        });
        panelBottom.add(TCari);

        BtnCari = new widget.Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setText("Cari");
        BtnCari.setPreferredSize(new Dimension(70, 25));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));
        panelBottom.add(BtnCari);

        BtnAll = new widget.Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua");
        BtnAll.setPreferredSize(new Dimension(80, 25));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            runBackground(() -> tampil());
        });
        panelBottom.add(BtnAll);

        LCount = new widget.Label();
        LCount.setText("0");
        LCount.setPreferredSize(new Dimension(40, 23));
        panelBottom.add(LCount);

        BtnKirim = new widget.Button();
        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setText("Kirim");
        BtnKirim.setPreferredSize(new Dimension(80, 25));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimTerpilih()));
        panelBottom.add(BtnKirim);

        BtnKeluar = new widget.Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setPreferredSize(new Dimension(80, 25));
        BtnKeluar.addActionListener(e -> dispose());
        panelBottom.add(BtnKeluar);

        internalFrame1.add(panelBottom, BorderLayout.SOUTH);
        getContentPane().add(internalFrame1, BorderLayout.CENTER);
    }

    public void setNoRawat(String noRawat) {
        TCari.setText(noRawat);
        runBackground(() -> tampil());
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_careplan() || akses.getadmin() || akses.getsatu_sehat_kirim_encounter());
    }

    private void setAllChecked(boolean checked) {
        for (int i = 0; i < tabMode.getRowCount(); i++) {
            tabMode.setValueAt(checked, i, 0);
        }
    }

    protected void tampil() {
        Valid.tabelKosong(tabMode);

        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "") + " 00:00:00";
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "") + " 23:59:59";
        String cari = TCari.getText().trim();
        String statusFilter = cmbStatus.getSelectedItem() == null ? "Semua" : cmbStatus.getSelectedItem().toString();
        String trTable = getTrackingTable();
        String trCol = getTrackingIdColumn();

        for (String[] src : getSourceQueries()) {
            String sumber = src[0];
            String baseSql = src[1];
            StringBuilder sql = new StringBuilder();
            sql.append("SELECT q.*, IFNULL(ss.").append(trCol).append(",'') AS id_res, ")
               .append("IFNULL(ss.status_kirim,'Belum Terkirim') AS status_kirim ")
               .append("FROM (").append(baseSql).append(") q ")
               .append("LEFT JOIN ").append(trTable).append(" ss ON ss.no_rawat=q.no_rawat AND ss.sumber=? AND ss.tanggal=q.tanggal ")
               .append("WHERE q.tanggal BETWEEN ? AND ? ");
            if (!cari.isEmpty()) {
                sql.append("AND (q.no_rawat LIKE ? OR q.no_rkm_medis LIKE ? OR q.nm_pasien LIKE ? OR q.no_ktp LIKE ?) ");
            }
            if ("Belum Terkirim".equals(statusFilter)) {
                sql.append("AND IFNULL(ss.").append(trCol).append(",'')='' ");
            } else if ("Sudah Terkirim".equals(statusFilter)) {
                sql.append("AND IFNULL(ss.").append(trCol).append(",'')<>'' ");
            }
            sql.append("ORDER BY q.tanggal DESC");

            try (PreparedStatement ps = koneksi.prepareStatement(sql.toString())) {
                int idx = 1;
                ps.setString(idx++, sumber);
                ps.setString(idx++, tgl1);
                ps.setString(idx++, tgl2);
                if (!cari.isEmpty()) {
                    ps.setString(idx++, "%" + cari + "%");
                    ps.setString(idx++, "%" + cari + "%");
                    ps.setString(idx++, "%" + cari + "%");
                    ps.setString(idx++, "%" + cari + "%");
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String detail = rs.getString("detail");
                        if (detail == null || detail.trim().isEmpty() || detail.trim().equals("-")) continue;
                        tabMode.addRow(new Object[]{
                            false,
                            rs.getString("tanggal"),
                            rs.getString("no_rawat"),
                            rs.getString("no_rkm_medis"),
                            rs.getString("nm_pasien"),
                            rs.getString("no_ktp"),
                            sumber,
                            detail,
                            rs.getString("id_encounter"),
                            rs.getString("id_res"),
                            rs.getString("status_kirim")
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        }
        SwingUtilities.invokeLater(() -> LCount.setText(String.valueOf(tabMode.getRowCount())));
    }

    private void kirimTerpilih() {
        int terkirim = 0;
        int gagal = 0;
        String errTerakhir = "";
        for (int i = 0; i < tabMode.getRowCount(); i++) {
            if (Boolean.parseBoolean(String.valueOf(tabMode.getValueAt(i, 0)))) {
                String tanggal = String.valueOf(tabMode.getValueAt(i, 1));
                String noRawat = String.valueOf(tabMode.getValueAt(i, 2));
                SatuSehatKeperawatanHelper.HasilKirim h = kirimSatuItem(noRawat, tanggal);
                terkirim += h.terkirim;
                gagal += h.gagal;
                if (!h.pesanTerakhir.isEmpty()) {
                    errTerakhir = h.pesanTerakhir;
                }
            }
        }
        final int fTerkirim = terkirim;
        final int fGagal = gagal;
        final String fErr = errTerakhir;
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(
                this,
                "Pengiriman selesai.\n• Terkirim: " + fTerkirim + "\n• Gagal: " + fGagal
                    + (fErr.isEmpty() ? "" : "\n\nCatatan terakhir: " + fErr),
                "SATUSEHAT",
                JOptionPane.INFORMATION_MESSAGE
            );
            runBackground(() -> tampil());
        });
    }

    protected void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try {
                task.run();
            } finally {
                SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
            }
        });
    }
}
