/*
  By Mas Elkhanza
  Pengiriman Asesmen Triase IGD (Primer & Sekunder) ke SATUSEHAT FHIR.
  Mendukung pengiriman Observation Triase + Condition Keluhan Utama + CarePlan + Composition Triase IGD (LOINC 75500-9).
  Sumber data: pasien, reg_periksa, data_triase_igd, data_triase_igdprimer, data_triase_igdsekunder, satu_sehat_encounter.
 */
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.IsoTime;
import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

public final class SatuSehatKirimTriaseIGD extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "";
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public SatuSehatKirimTriaseIGD(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(950, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Triase", "No.Rawat", "No.RM", "Nama Pasien", "NIK Pasien",
            "Suhu", "Nadi", "Tekanan Darah", "Keluhan Utama", "Kategori Triase", "ID Encounter", "ID Composition", "Status Kirim"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class
            };
            @Override public Class getColumnClass(int c) { return types[c]; }
        };
        tbTriase.setModel(tabMode);
        tbTriase.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbTriase.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {25, 115, 120, 80, 160, 120, 55, 55, 85, 200, 130, 180, 180, 130};
        for (i = 0; i < w.length; i++) {
            tbTriase.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }
        tbTriase.setDefaultRenderer(Object.class, new WarnaTable());
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> runBackground(() -> tampil()));

        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { System.out.println("Notif : " + e); }
        ensureTrackingTable();

        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true); LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet(); ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument(); LoadHTML.setDocument(doc);
    }

    private Connection getConnection() {
        try {
            if (koneksi == null || koneksi.isClosed()) {
                koneksi = koneksiDB.condb();
            }
        } catch (Exception e) {
            koneksi = koneksiDB.condb();
        }
        return koneksi;
    }

    private void ensureTrackingTable() {
        try (Statement st = getConnection().createStatement()) {
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS `satu_sehat_triase_igd` ("
                + "`no_rawat` varchar(17) NOT NULL,"
                + "`id_observation_cara_masuk` varchar(80) DEFAULT '',"
                + "`id_observation_transportasi` varchar(80) DEFAULT '',"
                + "`id_observation_alasan_kedatangan` varchar(80) DEFAULT '',"
                + "`id_observation_macam_kasus` varchar(80) DEFAULT '',"
                + "`id_observation_nyeri` varchar(80) DEFAULT '',"
                + "`id_observation_skala` varchar(80) DEFAULT '',"
                + "`id_observation_kebutuhan_khusus` varchar(80) DEFAULT '',"
                + "`id_observation_catatan` varchar(80) DEFAULT '',"
                + "`id_condition_keluhan` varchar(80) DEFAULT '',"
                + "`id_careplan_keputusan` varchar(80) DEFAULT '',"
                + "`id_composition` varchar(80) DEFAULT '',"
                + "`tgl_kirim` datetime DEFAULT NULL,"
                + "PRIMARY KEY (`no_rawat`)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=latin1"
            );
        } catch (Exception e) {
            System.out.println("Notif create satu_sehat_triase_igd: " + e);
        }
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbTriase = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnKirim = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        jLabel18 = new widget.Label();
        cmbStatus = new widget.ComboBox();

        jPopupMenu1.setName("jPopupMenu1");
        ppPilihSemua.setText("Pilih Semua"); ppPilihSemua.setName("ppPilihSemua");
        ppPilihSemua.addActionListener(e -> { for (i = 0; i < tbTriase.getRowCount(); i++) tbTriase.setValueAt(true, i, 0); });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setText("Hilangkan Pilihan"); ppBersihkan.setName("ppBersihkan");
        ppBersihkan.addActionListener(e -> { for (i = 0; i < tbTriase.getRowCount(); i++) tbTriase.setValueAt(false, i, 0); });
        jPopupMenu1.add(ppBersihkan);

        LoadHTML.setName("LoadHTML");
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Triase IGD SATUSEHAT ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbTriase.setToolTipText("Silahkan klik kanan untuk memilih semua baris data");
        tbTriase.setComponentPopupMenu(jPopupMenu1);
        tbTriase.setName("tbTriase");
        Scroll.setViewportView(tbTriase);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :"); jLabel7.setName("jLabel7"); jLabel7.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT); LCount.setText("0"); LCount.setName("LCount"); LCount.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass8.add(LCount);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnKirim.setMnemonic('K'); BtnKirim.setText("Kirim Triase"); BtnKirim.setToolTipText("Alt+K"); BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnKirim.addActionListener(e -> runBackground(() -> kirimTriase()));
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T'); BtnPrint.setText("Cetak"); BtnPrint.setToolTipText("Alt+T"); BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnPrint.addActionListener(e -> cetakTriase());
        panelGlass8.add(BtnPrint);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M'); BtnAll.setText("Semua"); BtnAll.setToolTipText("Alt+M"); BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnAll.addActionListener(e -> { TCari.setText(""); runBackground(() -> tampil()); });
        panelGlass8.add(BtnAll);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K'); BtnKeluar.setText("Keluar"); BtnKeluar.setToolTipText("Alt+K"); BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9"); panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Registrasi :"); jLabel15.setName("jLabel15"); jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy"); DTPCari1.setName("DTPCari1"); DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setText("s.d."); jLabel17.setName("jLabel17"); jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy"); DTPCari2.setName("DTPCari2"); DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :"); jLabel16.setName("jLabel16"); jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); TCari.setPreferredSize(new java.awt.Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) runBackground(() -> tampil());
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6'); BtnCari.setText("Tampilkan"); BtnCari.setName("BtnCari"); BtnCari.setPreferredSize(new java.awt.Dimension(100, 23));
        BtnCari.addActionListener(e -> runBackground(() -> tampil()));
        panelGlass9.add(BtnCari);

        jLabel18.setText("Status :"); jLabel18.setName("jLabel18"); jLabel18.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass9.add(jLabel18);

        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Belum Terkirim", "Sudah Terkirim", "Semua" }));
        cmbStatus.setName("cmbStatus"); cmbStatus.setPreferredSize(new java.awt.Dimension(120, 23));
        panelGlass9.add(cmbStatus);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);
        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);
        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }

    private void runBackground(Runnable task) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            try { task.run(); } finally {
                SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
            }
        });
    }

    public void tampil() {
        ensureTrackingTable();
        Valid.tabelKosong(tabMode);
        try {
            ps = getConnection().prepareStatement(
                "select reg_periksa.tgl_registrasi, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, " +
                "data_triase_igd.tgl_kunjungan, data_triase_igd.suhu, data_triase_igd.nadi, data_triase_igd.tekanan_darah, " +
                "coalesce(nullif(p1.keluhan_utama,''), nullif(p2.anamnesa_singkat,''), '-') as keluhan, " +
                "case " +
                "  when exists(select 1 from data_triase_igddetail_skala1 s1 where s1.no_rawat=data_triase_igd.no_rawat) then 'Skala 1 (Resusitasi)' " +
                "  when exists(select 1 from data_triase_igddetail_skala2 s2 where s2.no_rawat=data_triase_igd.no_rawat) then 'Skala 2 (Emergensi)' " +
                "  when exists(select 1 from data_triase_igddetail_skala3 s3 where s3.no_rawat=data_triase_igd.no_rawat) then 'Skala 3 (Urgensi)' " +
                "  when exists(select 1 from data_triase_igddetail_skala4 s4 where s4.no_rawat=data_triase_igd.no_rawat) then 'Skala 4 (Kurang Mendesak)' " +
                "  when exists(select 1 from data_triase_igddetail_skala5 s5 where s5.no_rawat=data_triase_igd.no_rawat) then 'Skala 5 (Tidak Mendesak)' " +
                "  when p1.no_rawat is not null then 'Triase Primer' " +
                "  when p2.no_rawat is not null then 'Triase Sekunder' " +
                "  else 'Triase IGD' " +
                "end as kategori_triase, " +
                "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                "ifnull(sst.id_composition,'') as id_composition " +
                "from reg_periksa " +
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "inner join data_triase_igd on reg_periksa.no_rawat=data_triase_igd.no_rawat " +
                "left join data_triase_igdprimer p1 on data_triase_igd.no_rawat=p1.no_rawat " +
                "left join data_triase_igdsekunder p2 on data_triase_igd.no_rawat=p2.no_rawat " +
                "left join satu_sehat_encounter on reg_periksa.no_rawat=satu_sehat_encounter.no_rawat " +
                "left join satu_sehat_triase_igd sst on reg_periksa.no_rawat=sst.no_rawat " +
                "where reg_periksa.tgl_registrasi between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ?) ") +
                "order by reg_periksa.tgl_registrasi, reg_periksa.no_rawat"
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText().trim() + "%");
                    ps.setString(4, "%" + TCari.getText().trim() + "%");
                    ps.setString(5, "%" + TCari.getText().trim() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    String idEnc = safe(rs.getString("id_encounter"));
                    String idComp = safe(rs.getString("id_composition"));
                    String statusKirim = !idComp.isEmpty()
                            ? "Terkirim Triase"
                            : (idEnc.isEmpty() ? "Encounter Belum Terkirim" : "Belum Terkirim");
                    String filter = cmbStatus.getSelectedItem().toString();
                    if (filter.equals("Belum Terkirim") && !idComp.isEmpty()) continue;
                    if (filter.equals("Sudah Terkirim") && idComp.isEmpty()) continue;

                    tabMode.addRow(new Object[]{
                        false,
                        safe(rs.getString("tgl_kunjungan")),
                        safe(rs.getString("no_rawat")),
                        safe(rs.getString("no_rkm_medis")),
                        safe(rs.getString("nm_pasien")),
                        safe(rs.getString("no_ktp")),
                        safe(rs.getString("suhu")),
                        safe(rs.getString("nadi")),
                        safe(rs.getString("tekanan_darah")),
                        safe(rs.getString("keluhan")),
                        safe(rs.getString("kategori_triase")),
                        idEnc,
                        idComp,
                        statusKirim
                    });
                }
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampil Triase IGD: " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void kirimTriase() {
        if (link == null || link.trim().isEmpty()) {
            try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception ignored) {}
        }
        String orgId = "";
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception ignored) {}
        if (link == null || link.trim().isEmpty() || orgId == null || orgId.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Konfigurasi URL/ID SATUSEHAT belum diisi.");
            return;
        }
        ensureTrackingTable();

        int dipilih = 0, sukses = 0, gagal = 0;
        StringBuilder errSummary = new StringBuilder();

        for (int row = 0; row < tbTriase.getRowCount(); row++) {
            if (!Boolean.parseBoolean(String.valueOf(tbTriase.getValueAt(row, 0)))) continue;
            dipilih++;

            String noRawat = safe(tbTriase.getValueAt(row, 2));
            String noRm = safe(tbTriase.getValueAt(row, 3));
            String nmPasien = safe(tbTriase.getValueAt(row, 4));
            String nikPasien = safe(tbTriase.getValueAt(row, 5));
            String idEncounter = safe(tbTriase.getValueAt(row, 11));

            if (idEncounter.isEmpty()) {
                gagal++;
                errSummary.append("\n- ").append(noRawat).append(": Encounter SATUSEHAT belum terkirim.");
                continue;
            }

            String idPasien = cekViaSatuSehat.resolvePatientIHS(noRawat, noRm, nikPasien, nmPasien);
            if (idPasien == null || idPasien.trim().isEmpty()) {
                gagal++;
                String alasan = safe(cekViaSatuSehat.lastErrorCreatePatient);
                errSummary.append("\n- ").append(noRawat).append(": IHS Pasien tidak ditemukan")
                          .append(alasan.isEmpty() ? "" : " (" + alasan + ")").append(".");
                continue;
            }

            try {
                String compId = kirimTriaseSatuPasien(noRawat, idPasien, nmPasien, idEncounter, orgId, errSummary);
                if (!compId.isEmpty()) {
                    sukses++;
                    final int r = row;
                    SwingUtilities.invokeLater(() -> {
                        tbTriase.setValueAt(compId, r, 12);
                        tbTriase.setValueAt("Terkirim Triase", r, 13);
                        tbTriase.setValueAt(false, r, 0);
                    });
                } else {
                    gagal++;
                }
            } catch (Exception ex) {
                gagal++;
                errSummary.append("\n- ").append(noRawat).append(": ").append(ex.getMessage());
                System.out.println("Error kirimTriase " + noRawat + ": " + ex);
            }
        }

        if (dipilih == 0) {
            JOptionPane.showMessageDialog(null, "Silakan centang minimal satu data triase terlebih dahulu.");
            return;
        }

        String msg = "Proses pengiriman Triase IGD SATUSEHAT selesai.\nBerhasil: " + sukses + " | Gagal/Lewati: " + gagal;
        if (errSummary.length() > 0) {
            msg += "\n\nCatatan:" + errSummary.toString();
        }
        JOptionPane.showMessageDialog(null, msg);
        tampil();
    }

    private String kirimTriaseSatuPasien(String noRawat, String idPasien, String nmPasien, String idEncounter, String orgId, StringBuilder errSummary) throws Exception {
        String tglKunjungan = "", caraMasuk = "", transportasi = "", alasanKedatangan = "", ketKedatangan = "",
               macamKasus = "", nyeri = "", keluhanUtama = "", kebutuhanKhusus = "-", catatan = "", plan = "",
               nikPetugas = "", nmPetugas = "", ktpPetugas = "";

        try (PreparedStatement q = getConnection().prepareStatement(
                "select d.tgl_kunjungan, d.cara_masuk, d.alat_transportasi, d.alasan_kedatangan, d.keterangan_kedatangan, " +
                "ifnull(mk.macam_kasus,'') as macam_kasus, ifnull(d.nyeri,'') as nyeri, " +
                "coalesce(nullif(p1.keluhan_utama,''), nullif(p2.anamnesa_singkat,''), '') as keluhan, " +
                "ifnull(p1.kebutuhan_khusus,'-') as kebutuhan_khusus, " +
                "coalesce(nullif(p1.catatan,''), nullif(p2.catatan,''), '') as catatan, " +
                "coalesce(nullif(p1.plan,''), nullif(p2.plan,''), '') as plan, " +
                "coalesce(nullif(p1.nik,''), nullif(p2.nik,''), r.kd_dokter) as nik_petugas " +
                "from data_triase_igd d " +
                "inner join reg_periksa r on r.no_rawat=d.no_rawat " +
                "left join master_triase_macam_kasus mk on mk.kode_kasus=d.kode_kasus " +
                "left join data_triase_igdprimer p1 on p1.no_rawat=d.no_rawat " +
                "left join data_triase_igdsekunder p2 on p2.no_rawat=d.no_rawat " +
                "where d.no_rawat=? limit 1")) {
            q.setString(1, noRawat);
            try (ResultSet r = q.executeQuery()) {
                if (!r.next()) {
                    errSummary.append("\n- ").append(noRawat).append(": Data triase tidak ditemukan.");
                    return "";
                }
                tglKunjungan = safe(r.getString("tgl_kunjungan"));
                caraMasuk = safe(r.getString("cara_masuk"));
                transportasi = safe(r.getString("alat_transportasi"));
                alasanKedatangan = safe(r.getString("alasan_kedatangan"));
                ketKedatangan = safe(r.getString("keterangan_kedatangan"));
                macamKasus = safe(r.getString("macam_kasus"));
                nyeri = safe(r.getString("nyeri"));
                keluhanUtama = safe(r.getString("keluhan"));
                kebutuhanKhusus = safe(r.getString("kebutuhan_khusus"));
                catatan = safe(r.getString("catatan"));
                plan = safe(r.getString("plan"));
                nikPetugas = safe(r.getString("nik_petugas"));
            }
        }

        if (!nikPetugas.isEmpty()) {
            try (PreparedStatement qp = getConnection().prepareStatement("select nama, ifnull(no_ktp,'') as no_ktp from pegawai where nik=? limit 1")) {
                qp.setString(1, nikPetugas);
                try (ResultSet rp = qp.executeQuery()) {
                    if (rp.next()) {
                        nmPetugas = safe(rp.getString("nama"));
                        ktpPetugas = safe(rp.getString("no_ktp"));
                    }
                }
            }
        }
        String idPractitioner = ktpPetugas.isEmpty() ? "" : safe(cekViaSatuSehat.tampilIDParktisi(ktpPetugas));
        if (idPractitioner.isEmpty()) {
            String kdDok = Sequel.cariIsi("select kd_dokter from reg_periksa where no_rawat=?", noRawat);
            String ktpDok = Sequel.cariIsi("select no_ktp from pegawai where nik=?", kdDok);
            if (!safe(ktpDok).isEmpty()) {
                idPractitioner = safe(cekViaSatuSehat.tampilIDParktisi(ktpDok.trim()));
                if (nmPetugas.isEmpty()) nmPetugas = safe(Sequel.cariIsi("select nama from pegawai where nik=?", kdDok));
            }
        }
        if (idPractitioner.isEmpty()) {
            errSummary.append("\n- ").append(noRawat).append(": IHS Praktisi/Petugas Triase tidak ditemukan.");
            return "";
        }

        String effectiveUtc = IsoTime.toUtc(tglKunjungan.replace(" ", "T") + "+07:00");
        if (effectiveUtc.isEmpty()) effectiveUtc = tglKunjungan.replace(" ", "T") + "+07:00";

        String idCaraMasuk = getSavedId(noRawat, "id_observation_cara_masuk");
        String idTransport = getSavedId(noRawat, "id_observation_transportasi");
        String idAlasan = getSavedId(noRawat, "id_observation_alasan_kedatangan");
        String idKasus = getSavedId(noRawat, "id_observation_macam_kasus");
        String idNyeri = getSavedId(noRawat, "id_observation_nyeri");
        String idSkala = getSavedId(noRawat, "id_observation_skala");
        String idKebutuhan = getSavedId(noRawat, "id_observation_kebutuhan_khusus");
        String idCatatan = getSavedId(noRawat, "id_observation_catatan");
        String idCondKeluhan = getSavedId(noRawat, "id_condition_keluhan");
        String idCarePlan = getSavedId(noRawat, "id_careplan_keputusan");
        String idComposition = getSavedId(noRawat, "id_composition");

        List<String> arrivalEntries = new ArrayList<>();
        List<String> complaintEntries = new ArrayList<>();
        List<String> acuityEntries = new ArrayList<>();

        // 1. Cara Masuk
        if (idCaraMasuk.isEmpty() && !caraMasuk.isEmpty() && !caraMasuk.equals("-")) {
            String json = buildObsExamString("http://snomed.info/sct", "301998005", "Ability to move", "Cara masuk IGD",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, caraMasuk);
            idCaraMasuk = postResource("Observation", json, "Cara Masuk", noRawat, errSummary);
            if (!idCaraMasuk.isEmpty()) saveSavedId(noRawat, "id_observation_cara_masuk", idCaraMasuk);
        }
        if (!idCaraMasuk.isEmpty()) arrivalEntries.add("{\"reference\":\"Observation/" + idCaraMasuk + "\"}");

        // 2. Alat Transportasi
        if (idTransport.isEmpty() && !transportasi.isEmpty() && !transportasi.equals("-")) {
            String json = buildObsExamString("http://loinc.org", "11459-5", "Transport mode EMS system", "Alat transportasi kedatangan",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, transportasi);
            idTransport = postResource("Observation", json, "Transportasi", noRawat, errSummary);
            if (!idTransport.isEmpty()) saveSavedId(noRawat, "id_observation_transportasi", idTransport);
        }
        if (!idTransport.isEmpty()) arrivalEntries.add("{\"reference\":\"Observation/" + idTransport + "\"}");

        // 3. Alasan Kedatangan
        if (idAlasan.isEmpty() && !alasanKedatangan.isEmpty() && !alasanKedatangan.equals("-")) {
            String val = alasanKedatangan + (ketKedatangan.isEmpty() || ketKedatangan.equals("-") ? "" : ", Keterangan: " + ketKedatangan);
            String json = buildObsExamString("http://loinc.org", "11293-8", "Type of Referral source", "Alasan kedatangan",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, val);
            idAlasan = postResource("Observation", json, "Alasan Kedatangan", noRawat, errSummary);
            if (!idAlasan.isEmpty()) saveSavedId(noRawat, "id_observation_alasan_kedatangan", idAlasan);
        }
        if (!idAlasan.isEmpty()) arrivalEntries.add("{\"reference\":\"Observation/" + idAlasan + "\"}");

        // 4. Macam Kasus
        if (idKasus.isEmpty() && !macamKasus.isEmpty() && !macamKasus.equals("-")) {
            String json = buildObsExamString("http://loinc.org", "11450-4", "Problem list - Reported", "Macam Kasus Triase",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, macamKasus);
            idKasus = postResource("Observation", json, "Macam Kasus", noRawat, errSummary);
            if (!idKasus.isEmpty()) saveSavedId(noRawat, "id_observation_macam_kasus", idKasus);
        }
        if (!idKasus.isEmpty()) arrivalEntries.add("{\"reference\":\"Observation/" + idKasus + "\"}");

        // 5. Nyeri (0-10)
        String nyeriNum = nyeri.replaceAll("[^0-9]", "");
        if (idNyeri.isEmpty() && !nyeriNum.isEmpty()) {
            String json = "{"
                    + "\"resourceType\":\"Observation\",\"status\":\"final\","
                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"vital-signs\",\"display\":\"Vital Signs\"}]}],"
                    + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"72514-3\",\"display\":\"Pain severity 0-10 Score Reported\"}],\"text\":\"Nyeri\"},"
                    + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},"
                    + "\"performer\":[{\"reference\":\"Practitioner/" + idPractitioner + "\"}],"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                    + "\"effectiveDateTime\":\"" + effectiveUtc + "\","
                    + "\"valueInteger\":" + nyeriNum
                    + "}";
            idNyeri = postResource("Observation", json, "Nyeri", noRawat, errSummary);
            if (!idNyeri.isEmpty()) saveSavedId(noRawat, "id_observation_nyeri", idNyeri);
        }
        if (!idNyeri.isEmpty()) acuityEntries.add("{\"reference\":\"Observation/" + idNyeri + "\"}");

        // 6. Skala Triase (CTAS 1-5)
        String[] skalaInfo = resolveSkalaTriase(noRawat);
        if (idSkala.isEmpty() && skalaInfo != null) {
            String json = "{"
                    + "\"resourceType\":\"Observation\",\"status\":\"final\","
                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"exam\"}]}],"
                    + "\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"75910-0\",\"display\":\"Canadian triage and acuity scale [CTAS]\"}],\"text\":\"Skala Triase\"},"
                    + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},"
                    + "\"performer\":[{\"reference\":\"Practitioner/" + idPractitioner + "\"}],"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                    + "\"effectiveDateTime\":\"" + effectiveUtc + "\","
                    + "\"valueCodeableConcept\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + skalaInfo[0] + "\",\"display\":\"" + esc(skalaInfo[1]) + "\"}],\"text\":\"" + esc(skalaInfo[1]) + "\"}"
                    + "}";
            idSkala = postResource("Observation", json, "Skala Triase", noRawat, errSummary);
            if (!idSkala.isEmpty()) saveSavedId(noRawat, "id_observation_skala", idSkala);
        }
        if (!idSkala.isEmpty()) acuityEntries.add("{\"reference\":\"Observation/" + idSkala + "\"}");

        // 7. Kebutuhan Khusus
        if (idKebutuhan.isEmpty() && !kebutuhanKhusus.isEmpty() && !kebutuhanKhusus.equals("-")) {
            String json = buildObsExamString("http://loinc.org", "74018-3", "Alert category", "Kebutuhan Khusus",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, kebutuhanKhusus);
            idKebutuhan = postResource("Observation", json, "Kebutuhan Khusus", noRawat, errSummary);
            if (!idKebutuhan.isEmpty()) saveSavedId(noRawat, "id_observation_kebutuhan_khusus", idKebutuhan);
        }

        // 8. Catatan Triase
        if (idCatatan.isEmpty() && !catatan.isEmpty() && !catatan.equals("-")) {
            String json = buildObsExamString("http://loinc.org", "48767-8", "Annotation comment [Interpretation] Narrative", "Catatan Triase",
                    idPasien, idPractitioner, idEncounter, effectiveUtc, catatan);
            idCatatan = postResource("Observation", json, "Catatan Triase", noRawat, errSummary);
            if (!idCatatan.isEmpty()) saveSavedId(noRawat, "id_observation_catatan", idCatatan);
        }

        // 9. Condition Keluhan Utama
        if (idCondKeluhan.isEmpty() && !keluhanUtama.isEmpty() && !keluhanUtama.equals("-")) {
            String json = "{"
                    + "\"resourceType\":\"Condition\","
                    + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],"
                    + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + esc(keluhanUtama) + "\"},"
                    + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                    + "\"onsetDateTime\":\"" + effectiveUtc + "\""
                    + "}";
            idCondKeluhan = postResource("Condition", json, "Keluhan Utama", noRawat, errSummary);
            if (!idCondKeluhan.isEmpty()) saveSavedId(noRawat, "id_condition_keluhan", idCondKeluhan);
        }
        if (!idCondKeluhan.isEmpty()) complaintEntries.add("{\"reference\":\"Condition/" + idCondKeluhan + "\"}");

        // 10. CarePlan Keputusan Penempatan IGD
        if (idCarePlan.isEmpty() && !plan.isEmpty() && !plan.equals("-")) {
            String json = "{"
                    + "\"resourceType\":\"CarePlan\",\"status\":\"active\",\"intent\":\"plan\","
                    + "\"title\":\"Rencana Penempatan Pasien IGD\","
                    + "\"description\":\"" + esc(plan) + "\","
                    + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"771082000\",\"display\":\"Acute medicine care plan\"}]}],"
                    + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                    + "\"author\":{\"reference\":\"Practitioner/" + idPractitioner + "\"},"
                    + "\"period\":{\"start\":\"" + effectiveUtc + "\"}"
                    + "}";
            idCarePlan = postResource("CarePlan", json, "CarePlan Triase", noRawat, errSummary);
            if (!idCarePlan.isEmpty()) saveSavedId(noRawat, "id_careplan_keputusan", idCarePlan);
        }

        // 11. Composition Triase IGD (LOINC 75500-9)
        if (idComposition.isEmpty()) {
            List<String> sections = new ArrayList<>();
            if (!arrivalEntries.isEmpty()) {
                sections.add("{\"title\":\"Identitas & Kedatangan\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11459-5\",\"display\":\"Mode of arrival\"}]},\"entry\":[" + String.join(",", arrivalEntries) + "]}");
            }
            if (!complaintEntries.isEmpty()) {
                sections.add("{\"title\":\"Keluhan Utama\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10154-3\",\"display\":\"Chief complaint\"}]},\"entry\":[" + String.join(",", complaintEntries) + "]}");
            }
            if (!acuityEntries.isEmpty()) {
                sections.add("{\"title\":\"Pengkajian & Skala Triase\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"11283-9\",\"display\":\"Acuity assessment\"}]},\"entry\":[" + String.join(",", acuityEntries) + "]}");
            }
            if (!idKebutuhan.isEmpty()) {
                sections.add("{\"title\":\"Kebutuhan Khusus\",\"entry\":[{\"reference\":\"Observation/" + idKebutuhan + "\"}]}");
            }
            if (!idCatatan.isEmpty()) {
                sections.add("{\"title\":\"Catatan\",\"entry\":[{\"reference\":\"Observation/" + idCatatan + "\"}]}");
            }
            List<String> planEntries = new ArrayList<>();
            if (!idCarePlan.isEmpty()) planEntries.add("{\"reference\":\"CarePlan/" + idCarePlan + "\"}");
            planEntries.add("{\"reference\":\"Encounter/" + idEncounter + "\"}");
            sections.add("{\"title\":\"Plan/Keputusan\",\"entry\":[" + String.join(",", planEntries) + "]}");

            String compJson = "{"
                    + "\"resourceType\":\"Composition\","
                    + "\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/" + orgId + "\",\"value\":\"" + esc(noRawat + "-TRIASE") + "\"},"
                    + "\"status\":\"final\","
                    + "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"75500-9\",\"display\":\"Triage note\"}]},"
                    + "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],"
                    + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                    + "\"date\":\"" + effectiveUtc + "\","
                    + "\"author\":[{\"reference\":\"Practitioner/" + idPractitioner + "\"" + (nmPetugas.isEmpty() ? "" : ",\"display\":\"" + esc(nmPetugas) + "\"") + "}],"
                    + "\"title\":\"Data Triase IGD\","
                    + "\"custodian\":{\"reference\":\"Organization/" + orgId + "\"},"
                    + "\"section\":[" + String.join(",", sections) + "]"
                    + "}";
            idComposition = postResource("Composition", compJson, "Composition Triase", noRawat, errSummary);
            if (!idComposition.isEmpty()) saveSavedId(noRawat, "id_composition", idComposition);
        }
        return idComposition;
    }

    private String buildObsExamString(String sys, String code, String disp, String text,
            String idPasien, String idPractitioner, String idEncounter, String effectiveUtc, String val) {
        return "{"
                + "\"resourceType\":\"Observation\",\"status\":\"final\","
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"exam\",\"display\":\"exam\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + esc(disp) + "\"}],\"text\":\"" + esc(text) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\"},"
                + "\"performer\":[{\"reference\":\"Practitioner/" + idPractitioner + "\"}],"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"},"
                + "\"effectiveDateTime\":\"" + effectiveUtc + "\","
                + "\"valueString\":\"" + esc(val) + "\""
                + "}";
    }

    private String[] resolveSkalaTriase(String noRawat) {
        String[][] scales = {
            {"data_triase_igddetail_skala1", "LA6112-2", "1. Resusitasi"},
            {"data_triase_igddetail_skala2", "LA6113-0", "2. Emergensi"},
            {"data_triase_igddetail_skala3", "LA6114-8", "3. Urgensi"},
            {"data_triase_igddetail_skala4", "LA6115-5", "4. Kurang Mendesak"},
            {"data_triase_igddetail_skala5", "LA6116-3", "5. Tidak Mendesak"}
        };
        for (String[] sc : scales) {
            if (Sequel.cariInteger("select count(1) from " + sc[0] + " where no_rawat=?", noRawat) > 0) {
                return new String[]{sc[1], sc[2]};
            }
        }
        return null;
    }

    private String postResource(String resourceType, String jsonBody, String label, String noRawat, StringBuilder errSummary) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> req = new HttpEntity<>(jsonBody, headers);
            String res = api.getRest().exchange(link + "/" + resourceType, HttpMethod.POST, req, String.class).getBody();
            JsonNode root = mapper.readTree(res);
            return safe(root.path("id").asText());
        } catch (HttpStatusCodeException he) {
            String msg = he.getStatusCode() + ": " + he.getResponseBodyAsString();
            System.out.println("ERR Triase " + label + " (" + noRawat + "): " + msg);
            errSummary.append("\n- ").append(noRawat).append(" [").append(label).append("]: ").append(he.getStatusCode());
            return "";
        } catch (Exception e) {
            System.out.println("ERR Triase " + label + " (" + noRawat + "): " + e.getMessage());
            errSummary.append("\n- ").append(noRawat).append(" [").append(label).append("]: ").append(e.getMessage());
            return "";
        }
    }

    private String getSavedId(String noRawat, String col) {
        return safe(Sequel.cariIsi("select ifnull(" + col + ",'') from satu_sehat_triase_igd where no_rawat=? limit 1", noRawat));
    }

    private void saveSavedId(String noRawat, String col, String val) {
        try (PreparedStatement psSave = getConnection().prepareStatement(
                "INSERT INTO satu_sehat_triase_igd (no_rawat, " + col + ", tgl_kirim) VALUES (?, ?, NOW()) " +
                "ON DUPLICATE KEY UPDATE " + col + "=VALUES(" + col + "), tgl_kirim=NOW()")) {
            psSave.setString(1, noRawat);
            psSave.setString(2, val);
            psSave.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif simpan satu_sehat_triase_igd (" + col + "): " + e);
        }
    }

    private static String safe(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ")
                .trim();
    }

    private void cetakTriase() {
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                StringBuilder htmlContent = new StringBuilder();
                htmlContent.append(
                    "<tr class='isi'>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl.Triase</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Pasien</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Suhu</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nadi</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>TD</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Keluhan Utama</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kategori</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Composition</b></td>" +
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>" +
                    "</tr>"
                );
                for (i = 0; i < tbTriase.getRowCount(); i++) {
                    htmlContent.append(
                        "<tr class='isi'>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 1).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 2).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 3).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 4).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 5).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 6).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 7).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 8).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 9).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 10).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 11).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 12).toString() + "</td>" +
                            "<td valign='top'>" + tbTriase.getValueAt(i, 13).toString() + "</td>" +
                        "</tr>"
                    );
                }
                LoadHTML.setText(
                    "<html>" +
                      "<table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>" +
                        htmlContent.toString() +
                      "</table>" +
                    "</html>"
                );
                File g = new File("file2.css");
                BufferedWriter bg = new BufferedWriter(new FileWriter(g));
                bg.write(".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}");
                bg.close();

                File f = new File("DataSatuSehatTriaseIGD.html");
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));
                bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                            "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                                "<tr class='isi2'>" +
                                    "<td valign='top' align='center'>" +
                                        "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                                        akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                                        akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                                        "<font size='2' face='Tahoma'>DATA TRIASE IGD SATU SEHAT<br><br></font>" +
                                    "</td>" +
                               "</tr>" +
                            "</table>"));
                bw.close();
                Desktop.getDesktop().browse(f.toURI());
            } catch (Exception e) {
                System.out.println("Notif Cetak : " + e);
            } finally {
                this.setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.ComboBox cmbStatus;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel15;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel18;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.Table tbTriase;
}
