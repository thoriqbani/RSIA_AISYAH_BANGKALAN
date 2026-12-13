package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Cursor;
import java.awt.Dimension;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Polling status review DKE BPJS via GET /Task/{id} (requested / on-hold / completed).
 * Tabel tracking: satu_sehat_dke_task (dibuat via patch_satusehat_rme_dke_thor2.sql).
 */
public final class SatuSehatCekClaimResponse extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String link = "";

    public SatuSehatCekClaimResponse(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(850, 620);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Kirim", "No.Rawat", "No.RM", "Nama Pasien", "ID Task DKE", "Status Review"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbData.setModel(tabMode);
        tbData.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {24, 130, 120, 80, 180, 180, 120};
        for (int i = 0; i < w.length; i++) tbData.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        tbData.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbData = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnCek = new widget.Button();
        BtnAll = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.addActionListener(e -> { for (int i = 0; i < tbData.getRowCount(); i++) tbData.setValueAt(true, i, 0); });
        jPopupMenu1.add(ppPilihSemua);
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.addActionListener(e -> { for (int i = 0; i < tbData.getRowCount(); i++) tbData.setValueAt(false, i, 0); });
        jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ Cek Status Review DKE KC BPJS (GET /Task/{id}) SATUSEHAT ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));
        Scroll.setOpaque(true);
        tbData.setComponentPopupMenu(jPopupMenu1);
        Scroll.setViewportView(tbData);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel7.setText("Record :"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23)); panelGlass8.add(jLabel7);
        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setPreferredSize(new java.awt.Dimension(80, 23)); panelGlass8.add(LCount);

        BtnCek.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCek.setText("Cek Status DKE"); BtnCek.setPreferredSize(new java.awt.Dimension(140, 30));
        BtnCek.addActionListener(e -> runBackground(() -> cekStatus())); panelGlass8.add(BtnCek);
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setText("Semua"); BtnAll.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); }); panelGlass8.add(BtnAll);
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar"); BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose()); panelGlass8.add(BtnKeluar);
        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));
        jLabel15.setText("Tgl. Kirim :"); jLabel15.setPreferredSize(new java.awt.Dimension(70, 23)); panelGlass9.add(jLabel15);
        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari1);
        jLabel17.setText("s.d."); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23)); panelGlass9.add(jLabel17);
        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23)); panelGlass9.add(DTPCari2);
        jLabel16.setText("Key Word :"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23)); panelGlass9.add(jLabel16);
        TCari.setPreferredSize(new java.awt.Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        panelGlass9.add(TCari);
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setText("Tampilkan"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil())); panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> { try { task.run(); } finally { SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor())); } });
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String sql = "select dke.tgl_kirim, dke.no_rawat, rp.no_rkm_medis, p.nm_pasien, dke.id_task, ifnull(dke.status,'') as status " +
                "from satu_sehat_dke_task dke " +
                "inner join reg_periksa rp on dke.no_rawat=rp.no_rawat " +
                "inner join pasien p on rp.no_rkm_medis=p.no_rkm_medis " +
                "where date(dke.tgl_kirim) between ? and ? " +
                (TCari.getText().trim().isEmpty() ? "" : "and (dke.no_rawat like ? or dke.id_task like ? or p.nm_pasien like ?) ") +
                "order by dke.tgl_kirim desc";
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            if (!TCari.getText().trim().isEmpty()) {
                String key = "%" + TCari.getText().trim() + "%";
                ps.setString(3, key); ps.setString(4, key); ps.setString(5, key);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false, rs.getString("tgl_kirim"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("id_task"), rs.getString("status")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notif tampil CekClaimResponse : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void cekStatus() {
        if (link.isEmpty()) return;
        for (int i = 0; i < tbData.getRowCount(); i++) {
            if (!Boolean.parseBoolean(String.valueOf(tbData.getValueAt(i, 0)))) continue;
            String noRawat = String.valueOf(tbData.getValueAt(i, 2));
            String idTask = String.valueOf(tbData.getValueAt(i, 5)).trim();
            if (idTask.isEmpty()) continue;
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                HttpEntity ent = new HttpEntity(headers);
                String resp = api.getRest().exchange(link + "/Task/" + idTask, HttpMethod.GET, ent, String.class).getBody();
                JsonNode node = mapper.readTree(resp);
                String statusBaru = node.path("status").asText();
                if (!statusBaru.isEmpty()) {
                    Sequel.queryu2tf("update satu_sehat_dke_task set status=? where no_rawat=?", 2, new String[]{statusBaru, noRawat});
                    tbData.setValueAt(statusBaru, i, 6);
                    tbData.setValueAt(false, i, 0);
                }
            } catch (Exception e) {
                System.out.println("Notifikasi Cek Task DKE : " + e);
            }
        }
    }

    private widget.Button BtnAll, BtnCari, BtnCek, BtnKeluar;
    private widget.Tanggal DTPCari1, DTPCari2;
    private widget.Label LCount, jLabel15, jLabel16, jLabel17, jLabel7;
    private widget.InternalFrame internalFrame1;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8, panelGlass9;
    private javax.swing.JMenuItem ppBersihkan, ppPilihSemua;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.Table tbData;
}
