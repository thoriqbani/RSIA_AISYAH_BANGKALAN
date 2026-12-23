/*
  By Mas Elkhanza & Tim Pengembang SIMRS Khanza RSIA Esto Ebhu
  Pengiriman Data Encounter Khusus Bayi Baru Lahir (Neonate) ke SATUSEHAT Kemenkes.
  - Sesuai FHIR Encounter Profile:
    * class: IMP (inpatient encounter)
    * serviceType: Neonatology (SNOMED 394589003)
    * subject: Patient/{ihs_bayi} (IHS Bayi hasil bridging NIK Ibu)
    * episodeOfCare: EpisodeOfCare/{id_episodeofcare} (Tipe NEO - Neonatal Care)
    * partOf: Encounter/{id_encounter_ibu} (Relasi ke Encounter Rawat Inap Ibu jika tersedia)
    * participant: Dokter Spesialis Anak / Dokter Penolong Persalinan
    * location: Location Ruang Bayi / Perinatologi / VK
*/
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import fungsi.LogSatuSehat;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

public final class SatuSehatKirimEncounterBayi extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "", json = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private SatuSehatEpisodeOfCareHelper episodeHelper = new SatuSehatEpisodeOfCareHelper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean ceksukses = false;
    private volatile boolean isProcessing = false;

    // 0=P, 1=Tgl/Jam Lahir, 2=No.Rawat Bayi, 3=No.RM Bayi, 4=Nama Bayi, 5=JK, 
    // 6=IHS Bayi, 7=NIK Ibu, 8=Nama Ibu, 9=Kode Dokter, 10=Nama Dokter/Penolong, 
    // 11=No.KTP Dokter, 12=Ruang/Kamar, 13=ID Lokasi Unit, 14=Tgl Pulang, 
    // 15=ID EpisodeOfCare, 16=ID Encounter Ibu, 17=ID Encounter Bayi
    public SatuSehatKirimEncounterBayi(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(628, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl & Jam Lahir", "No.Rawat Bayi", "No.RM Bayi", "Nama Bayi", "JK",
            "IHS Bayi", "NIK Ibu", "Nama Ibu", "Kode Dokter", "Nama Dokter/Penolong",
            "No.KTP Dokter", "Ruang/Kamar", "ID Lokasi Unit", "Tgl Pulang",
            "ID EpisodeOfCare", "ID Encounter Ibu", "ID Encounter Bayi"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                if (isProcessing) return false;
                return colIndex == 0 || colIndex == 14;
            }

            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] w = {20, 150, 110, 80, 160, 30, 150, 120, 160, 80, 160, 120, 140, 200, 150, 180, 180, 215};
        for (i = 0; i < w.length; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            column.setPreferredWidth(w[i]);
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        cmbStatus.addActionListener(e -> {
            if (isProcessing) return;
            runBackground(() -> tampil());
        });

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif URLFHIRSATUSEHAT : " + e);
        }



        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet ss = kit.getStyleSheet();
        ss.addRule(".isi td{font:8.5px tahoma;}");
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {
        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnBelumKirim = new widget.Button();
        BtnKirim = new widget.Button();
        BtnUpdate = new widget.Button();
        BtnRegistrasiBayi = new widget.Button();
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

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setName("ppPilihSemua");
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihSemua.addActionListener(e -> {
            if (isProcessing) return;
            for (i = 0; i < tbObat.getRowCount(); i++) tbObat.setValueAt(true, i, 0);
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setName("ppBersihkan");
        ppBersihkan.setPreferredSize(new java.awt.Dimension(150, 26));
        ppBersihkan.addActionListener(e -> {
            if (isProcessing) return;
            for (i = 0; i < tbObat.getRowCount(); i++) tbObat.setValueAt(false, i, 0);
        });
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihBelumDikirim.setText("Pilih Belum Terkirim");
        ppPilihBelumDikirim.setName("ppPilihBelumDikirim");
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihBelumDikirim.addActionListener(e -> {
            if (isProcessing) return;
            for (i = 0; i < tbObat.getRowCount(); i++) {
                if (tbObat.getValueAt(i, 17) == null || tbObat.getValueAt(i, 17).toString().trim().equals("")) {
                    tbObat.setValueAt(true, i, 0);
                } else {
                    tbObat.setValueAt(false, i, 0);
                }
            }
        });
        jPopupMenu1.add(ppPilihBelumDikirim);

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML");

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setIconImage(null);
        setIconImages(null);
        setUndecorated(true);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Encounter Bayi Baru Lahir (Neonate) Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbObat.setComponentPopupMenu(jPopupMenu1);
        tbObat.setName("tbObat");
        Scroll.setViewportView(tbObat);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new java.awt.Dimension(53, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass8.add(LCount);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(85, 30));
        BtnAll.addActionListener(e -> {
            if (isProcessing) return;
            TCari.setText("");
            runBackground(() -> tampil());
        });
        panelGlass8.add(BtnAll);

        BtnBelumKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        BtnBelumKirim.setMnemonic('B');
        BtnBelumKirim.setText("Belum Terkirim");
        BtnBelumKirim.setToolTipText("Alt+B");
        BtnBelumKirim.setName("BtnBelumKirim");
        BtnBelumKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnBelumKirim.addActionListener(e -> {
            if (isProcessing) return;
            for (i = 0; i < tbObat.getRowCount(); i++) {
                if (tbObat.getValueAt(i, 17) == null || tbObat.getValueAt(i, 17).toString().trim().equals("")) {
                    tbObat.setValueAt(true, i, 0);
                } else {
                    tbObat.setValueAt(false, i, 0);
                }
            }
        });
        panelGlass8.add(BtnBelumKirim);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim Encounter");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(130, 30));
        BtnKirim.addActionListener(e -> BtnKirimActionPerformed(e));
        panelGlass8.add(BtnKirim);

        BtnUpdate.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Edit.png")));
        BtnUpdate.setMnemonic('U');
        BtnUpdate.setText("Update Encounter");
        BtnUpdate.setToolTipText("Alt+U");
        BtnUpdate.setName("BtnUpdate");
        BtnUpdate.setPreferredSize(new java.awt.Dimension(135, 30));
        BtnUpdate.addActionListener(e -> BtnUpdateActionPerformed(e));
        panelGlass8.add(BtnUpdate);

        BtnRegistrasiBayi.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnRegistrasiBayi.setMnemonic('R');
        BtnRegistrasiBayi.setText("Daftar IHS Bayi");
        BtnRegistrasiBayi.setToolTipText("Buka Form Registrasi Bayi Baru Lahir (Patient)");
        BtnRegistrasiBayi.setName("BtnRegistrasiBayi");
        BtnRegistrasiBayi.setPreferredSize(new java.awt.Dimension(125, 30));
        BtnRegistrasiBayi.addActionListener(e -> {
            if (isProcessing) return;
            SatuSehatKirimBayiBaruLahir reg = new SatuSehatKirimBayiBaruLahir(null, true);
            reg.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            reg.setLocationRelativeTo(internalFrame1);
            reg.setVisible(true);
            runBackground(() -> tampil());
        });
        panelGlass8.add(BtnRegistrasiBayi);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(85, 30));
        BtnPrint.addActionListener(e -> BtnPrintActionPerformed(e));
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(85, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Lahir :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setOpaque(false);
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17");
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(180, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
                    runBackground(() -> tampil());
                }
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(e -> {
            if (isProcessing) return;
            runBackground(() -> tampil());
        });
        panelGlass9.add(BtnCari);

        jLabel18.setText("Status:");
        jLabel18.setName("jLabel18");
        jLabel18.setPreferredSize(new java.awt.Dimension(45, 23));
        panelGlass9.add(jLabel18);

        cmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"Semua", "Belum Kirim", "Sudah Kirim"}));
        cmbStatus.setName("cmbStatus");
        panelGlass9.add(cmbStatus);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    private void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            String sql = 
                "SELECT " +
                "pb.no_rkm_medis, " +
                "p.nm_pasien as nm_bayi, " +
                "p.jk, " +
                "p.tgl_lahir, " +
                "ifnull(pb.jam_lahir, '00:00:00') as jam_lahir, " +
                "coalesce(nullif(rp.no_rawat, ''), nullif(pbb.no_rawat, ''), nullif(rg.no_rawat2, ''), '-') as no_rawat_bayi, " +
                "coalesce(nullif(rg.no_rawat, ''), nullif(pbb_ibu.no_rawat, ''), nullif(rp_ibu.no_rawat, ''), '') as no_rawat_ibu, " +
                "coalesce(nullif(bim.nik_ibu, ''), nullif(ibu_bim.no_ktp, ''), nullif(ibu_pbb.no_ktp, ''), nullif(ibu.no_ktp, ''), '') as nik_ibu, " +
                "coalesce(nullif(ibu_bim.nm_pasien, ''), nullif(ibu_pbb.nm_pasien, ''), nullif(bim.nama_ibu, ''), nullif(ibu.nm_pasien, ''), nullif(p.nm_ibu, ''), '') as nm_ibu, " +
                "coalesce(nullif(sbl.ihs_bayi, ''), nullif(sbl_rm.ihs_bayi, ''), '') as ihs_bayi, " +
                "coalesce(nullif(pb.penolong, ''), nullif(pbb.kd_dokter, ''), nullif(rp.kd_dokter, ''), '') as kd_dokter, " +
                "coalesce(nullif(d.nm_dokter, ''), nullif(peg.nama, ''), '') as nm_dokter, " +
                "ifnull(peg.no_ktp, '') as no_ktp_dokter, " +
                "coalesce(nullif(ki.kd_kamar, ''), nullif(ki_ibu.kd_kamar, ''), '') as kd_kamar, " +
                "coalesce(nullif(b.nm_bangsal, ''), nullif(b_ibu.nm_bangsal, ''), nullif(pol.nm_poli, ''), 'Ruang Perinatologi') as nm_ruang, " +
                "coalesce(nullif(map_kamar.id_lokasi_satusehat, ''), nullif(map_kamar_ibu.id_lokasi_satusehat, ''), nullif(map_poli.id_lokasi_satusehat, ''), '') as id_lokasi_satusehat, " +
                "concat(coalesce(nullif(ki.tgl_keluar, '0000-00-00'), nullif(ki_ibu.tgl_keluar, '0000-00-00'), p.tgl_lahir), 'T', coalesce(nullif(ki.jam_keluar, '00:00:00'), nullif(ki_ibu.jam_keluar, '00:00:00'), ifnull(pb.jam_lahir, '00:00:00')), '+07:00') as tgl_selesai, " +
                "coalesce(nullif(se_bayi.id_encounter, ''), nullif(se_rm.id_encounter, ''), '') as id_encounter_bayi, " +
                "ifnull(se_ibu.id_encounter, '') as id_encounter_ibu, " +
                "ifnull(eoc.id_episodeofcare, '') as id_episodeofcare " +
                "FROM pasien_bayi pb " +
                "INNER JOIN pasien p ON p.no_rkm_medis = pb.no_rkm_medis " +
                "LEFT JOIN (SELECT no_rkm_medis, max(no_rawat) as no_rawat, max(kd_dokter) as kd_dokter, max(kd_poli) as kd_poli FROM reg_periksa GROUP BY no_rkm_medis) rp ON rp.no_rkm_medis = pb.no_rkm_medis " +
                "LEFT JOIN bayi_ibu_mapping bim ON bim.no_rkm_medis_bayi = pb.no_rkm_medis " +
                "LEFT JOIN penilaian_bayi_baru_lahir pbb ON (pbb.no_rawat = rp.no_rawat) " +
                "LEFT JOIN ranap_gabung rg ON rg.no_rawat2 = rp.no_rawat " +
                "LEFT JOIN pasien ibu_bim ON ibu_bim.no_rkm_medis = bim.no_rkm_medis_ibu " +
                "LEFT JOIN pasien ibu_pbb ON ibu_pbb.no_rkm_medis = pbb.no_rkm_medis_ibu " +
                "LEFT JOIN pasien ibu ON ibu.nm_pasien = p.nm_ibu AND ibu.nm_pasien <> '' AND ibu.nm_pasien IS NOT NULL " +
                "LEFT JOIN (SELECT no_rkm_medis, max(no_rawat) as no_rawat FROM reg_periksa GROUP BY no_rkm_medis) rp_ibu ON rp_ibu.no_rkm_medis = coalesce(nullif(bim.no_rkm_medis_ibu, ''), nullif(pbb.no_rkm_medis_ibu, ''), nullif(ibu.no_rkm_medis, '')) " +
                "LEFT JOIN penilaian_bayi_baru_lahir pbb_ibu ON pbb_ibu.no_rkm_medis_ibu = coalesce(nullif(bim.no_rkm_medis_ibu, ''), nullif(pbb.no_rkm_medis_ibu, ''), nullif(ibu.no_rkm_medis, '')) " +
                "LEFT JOIN satu_sehat_bayi_baru_lahir sbl ON sbl.no_rawat = rp.no_rawat " +
                "LEFT JOIN satu_sehat_bayi_baru_lahir sbl_rm ON sbl_rm.no_rawat = pb.no_rkm_medis " +
                "LEFT JOIN dokter d ON d.kd_dokter = coalesce(nullif(pb.penolong, ''), nullif(pbb.kd_dokter, ''), nullif(rp.kd_dokter, '')) " +
                "LEFT JOIN pegawai peg ON peg.nik = coalesce(nullif(pb.penolong, ''), nullif(pbb.kd_dokter, ''), nullif(rp.kd_dokter, '')) " +
                "LEFT JOIN kamar_inap ki ON ki.no_rawat = rp.no_rawat " +
                "LEFT JOIN kamar k ON k.kd_kamar = ki.kd_kamar " +
                "LEFT JOIN bangsal b ON b.kd_bangsal = k.kd_bangsal " +
                "LEFT JOIN satu_sehat_mapping_lokasi_ranap map_kamar ON map_kamar.kd_kamar = ki.kd_kamar " +
                "LEFT JOIN kamar_inap ki_ibu ON ki_ibu.no_rawat = coalesce(nullif(rg.no_rawat, ''), nullif(rp_ibu.no_rawat, '')) " +
                "LEFT JOIN kamar k_ibu ON k_ibu.kd_kamar = ki_ibu.kd_kamar " +
                "LEFT JOIN bangsal b_ibu ON b_ibu.kd_bangsal = k_ibu.kd_bangsal " +
                "LEFT JOIN satu_sehat_mapping_lokasi_ranap map_kamar_ibu ON map_kamar_ibu.kd_kamar = ki_ibu.kd_kamar " +
                "LEFT JOIN poliklinik pol ON pol.kd_poli = rp.kd_poli " +
                "LEFT JOIN satu_sehat_mapping_lokasi_ralan map_poli ON map_poli.kd_poli = rp.kd_poli " +
                "LEFT JOIN satu_sehat_encounter se_bayi ON se_bayi.no_rawat = rp.no_rawat " +
                "LEFT JOIN satu_sehat_encounter se_rm ON se_rm.no_rawat = pb.no_rkm_medis " +
                "LEFT JOIN satu_sehat_encounter se_ibu ON se_ibu.no_rawat = coalesce(nullif(rg.no_rawat, ''), nullif(rp_ibu.no_rawat, '')) " +
                "LEFT JOIN satu_sehat_episodeofcare eoc ON (eoc.no_rawat = rp.no_rawat OR eoc.no_rawat = pb.no_rkm_medis) AND (eoc.tipe='NEO' OR eoc.tipe='Neonate') " +
                "WHERE p.tgl_lahir BETWEEN ? AND ? " +
                (cmbStatus.getSelectedItem().toString().equals("Belum Kirim") ? "AND (coalesce(nullif(se_bayi.id_encounter, ''), nullif(se_rm.id_encounter, ''), '') = '') " : "") +
                (cmbStatus.getSelectedItem().toString().equals("Sudah Kirim") ? "AND (coalesce(nullif(se_bayi.id_encounter, ''), nullif(se_rm.id_encounter, ''), '') <> '') " : "") +
                (TCari.getText().trim().isEmpty() ? "" : 
                    "AND (pb.no_rkm_medis like ? or p.nm_pasien like ? or rp.no_rawat like ? or " +
                    "coalesce(nullif(bim.nik_ibu, ''), nullif(ibu_bim.no_ktp, ''), nullif(ibu_pbb.no_ktp, ''), nullif(ibu.no_ktp, ''), '') like ? or " +
                    "coalesce(nullif(ibu_bim.nm_pasien, ''), nullif(ibu_pbb.nm_pasien, ''), nullif(bim.nama_ibu, ''), nullif(ibu.nm_pasien, ''), nullif(p.nm_ibu, ''), '') like ? or " +
                    "coalesce(nullif(d.nm_dokter, ''), nullif(peg.nama, ''), '') like ?) ") +
                "GROUP BY pb.no_rkm_medis " +
                "ORDER BY p.tgl_lahir DESC, pb.jam_lahir DESC, pb.no_rkm_medis DESC";

            ps = koneksi.prepareStatement(sql);
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().isEmpty()) {
                    String kw = "%" + TCari.getText().trim() + "%";
                    ps.setString(3, kw);
                    ps.setString(4, kw);
                    ps.setString(5, kw);
                    ps.setString(6, kw);
                    ps.setString(7, kw);
                    ps.setString(8, kw);
                }
                rs = ps.executeQuery();
                SimpleDateFormat formatInput = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                SimpleDateFormat formatOutput = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");

                while (rs.next()) {
                    String tglLahir = rs.getString("tgl_lahir");
                    String jamLahir = rs.getString("jam_lahir");
                    if (jamLahir == null || jamLahir.trim().isEmpty()) jamLahir = "00:00:00";
                    String startIso = tglLahir + "T" + jamLahir + "+07:00";

                    String tglSelesaiIso = rs.getString("tgl_selesai");
                    if (tglSelesaiIso == null || tglSelesaiIso.trim().isEmpty() || tglSelesaiIso.contains("0000-00-00")) {
                        try {
                            Date dateStart = formatInput.parse(tglLahir + " " + jamLahir);
                            Calendar cal = Calendar.getInstance();
                            cal.setTime(dateStart);
                            cal.add(Calendar.HOUR, 48); // default neonate stay 2 days
                            tglSelesaiIso = formatOutput.format(cal.getTime());
                        } catch (Exception e) {
                            tglSelesaiIso = startIso;
                        }
                    }

                    // Fallback Location jika belum mapping kamar
                    String idLokasi = rs.getString("id_lokasi_satusehat");
                    String nmRuang = rs.getString("nm_ruang");
                    if (idLokasi == null || idLokasi.trim().isEmpty()) {
                        String defLokasi = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap limit 1");
                        if (defLokasi != null && !defLokasi.isEmpty()) {
                            idLokasi = defLokasi;
                        } else {
                            idLokasi = "";
                        }
                    }

                    tabMode.addRow(new Object[]{
                        false,
                        startIso,
                        rs.getString("no_rawat_bayi") == null ? "-" : rs.getString("no_rawat_bayi"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_bayi"),
                        rs.getString("jk"),
                        rs.getString("ihs_bayi") == null ? "" : rs.getString("ihs_bayi"),
                        rs.getString("nik_ibu") == null ? "" : rs.getString("nik_ibu"),
                        rs.getString("nm_ibu") == null ? "" : rs.getString("nm_ibu"),
                        rs.getString("kd_dokter") == null ? "" : rs.getString("kd_dokter"),
                        rs.getString("nm_dokter") == null ? "" : rs.getString("nm_dokter"),
                        rs.getString("no_ktp_dokter") == null ? "" : rs.getString("no_ktp_dokter"),
                        nmRuang,
                        idLokasi,
                        tglSelesaiIso,
                        rs.getString("id_episodeofcare") == null ? "" : rs.getString("id_episodeofcare"),
                        rs.getString("id_encounter_ibu") == null ? "" : rs.getString("id_encounter_ibu"),
                        rs.getString("id_encounter_bayi") == null ? "" : rs.getString("id_encounter_bayi")
                    });
                }
            } catch (Exception e) {
                System.out.println("Error query tampil SatuSehatKirimEncounterBayi: " + e);
                e.printStackTrace();
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi tampil SatuSehatKirimEncounterBayi : " + e);
            e.printStackTrace();
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private void setButtons(boolean enabled) {
        BtnAll.setEnabled(enabled);
        BtnBelumKirim.setEnabled(enabled);
        BtnKirim.setEnabled(enabled);
        BtnUpdate.setEnabled(enabled);
        BtnRegistrasiBayi.setEnabled(enabled);
        BtnPrint.setEnabled(enabled);
        BtnKeluar.setEnabled(enabled);
        BtnCari.setEnabled(enabled);
        TCari.setEnabled(enabled);
        DTPCari1.setEnabled(enabled);
        DTPCari2.setEnabled(enabled);
        cmbStatus.setEnabled(enabled);
        ppPilihSemua.setEnabled(enabled);
        ppBersihkan.setEnabled(enabled);
        ppPilihBelumDikirim.setEnabled(enabled);
        if (enabled) {
            isCek();
        }
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;

        int jml = 0;
        for (int r = 0; r < tbObat.getRowCount(); r++) {
            if (tbObat.getValueAt(r, 0).toString().equals("true") && tbObat.getValueAt(r, 17).toString().trim().isEmpty()) {
                jml++;
            }
        }
        if (jml == 0) {
            fungsi.validasi.showMessage( "Maaf, silakan centang data bayi yang belum memiliki ID Encounter..!!");
            return;
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            try {
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true") && tbObat.getValueAt(idx, 17).toString().trim().isEmpty()) {
                        final int i = idx;
                        SwingUtilities.invokeLater(() -> {
                            tbObat.scrollRectToVisible(tbObat.getCellRect(i, 0, true));
                        });
                        try {
                            String tglStartIso = tbObat.getValueAt(i, 1).toString();
                            String noRawatBayi = tbObat.getValueAt(i, 2).toString();
                            String noRkmBayi = tbObat.getValueAt(i, 3).toString();
                            String nmBayi = tbObat.getValueAt(i, 4).toString();
                            String ihsBayi = tbObat.getValueAt(i, 6).toString();
                            String nikIbu = tbObat.getValueAt(i, 7).toString();
                            String ktpDokter = tbObat.getValueAt(i, 11).toString();
                            String idLokasi = tbObat.getValueAt(i, 13).toString();
                            String nmRuang = tbObat.getValueAt(i, 12).toString();
                            String tglEndIso = tbObat.getValueAt(i, 14).toString();
                            String idEncounterIbu = tbObat.getValueAt(i, 16).toString();
                            String keySimpan = (noRawatBayi.equals("-") || noRawatBayi.isEmpty()) ? noRkmBayi : noRawatBayi;

                            // 1. Cek/Ambil IHS Bayi jika kosong
                            if (ihsBayi.isEmpty()) {
                                ihsBayi = Sequel.cariIsi("select ihs_bayi from satu_sehat_bayi_baru_lahir where no_rawat=? or no_rawat=?", noRawatBayi, noRkmBayi);
                            }
                            if (ihsBayi.isEmpty() && !nikIbu.isEmpty()) {
                                ihsBayi = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu);
                                if (!ihsBayi.isEmpty()) {
                                    Sequel.queryu2tf("replace into satu_sehat_bayi_baru_lahir(no_rawat,ihs_bayi,tgl_kirim) values(?,?,now())", 2, new String[]{keySimpan, ihsBayi});
                                    final String finalIhs = ihsBayi;
                                    SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalIhs, i, 6));
                                }
                            }
                            if (ihsBayi == null || ihsBayi.isEmpty()) {
                                System.out.println("Encounter Bayi " + noRkmBayi + " dilewati: IHS Bayi belum terdaftar.");
                                continue;
                            }

                            // 2. Cek/Ambil IHS Dokter (Praktisi)
                            String idDokterVal = "";
                            if (!ktpDokter.isEmpty()) {
                                idDokterVal = cekViaSatuSehat.tampilIDParktisi(ktpDokter);
                            }
                            if (idDokterVal.isEmpty()) {
                                idDokterVal = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", tbObat.getValueAt(i, 9).toString());
                            }
                            if (idDokterVal.isEmpty()) {
                                System.out.println("Encounter Bayi " + noRkmBayi + " dilewati: NIK/IHS Dokter Penolong tidak ditemukan.");
                                continue;
                            }

                            // 3. Lokasi
                            if (idLokasi.isEmpty()) {
                                idLokasi = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap limit 1");
                            }
                            if (idLokasi == null || idLokasi.isEmpty()) {
                                System.out.println("Encounter Bayi " + noRkmBayi + " dilewati: ID Lokasi Satu Sehat belum dipetakan.");
                                continue;
                            }

                            // 4. EpisodeOfCare Neonate
                            String episodeId = tbObat.getValueAt(i, 15).toString();
                            if (episodeId == null || episodeId.isEmpty()) {
                                try {
                                    episodeId = episodeHelper.getOrCreateEpisodeOfCareNeonate(keySimpan, ihsBayi, nmBayi, tglStartIso);
                                } catch (Exception epEx) {
                                    System.out.println("Gagal getOrCreateEpisodeOfCareNeonate: " + epEx);
                                }
                            }
                            if (episodeId != null && !episodeId.isEmpty()) {
                                final String finalEpId = episodeId;
                                SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalEpId, i, 15));
                            } else {
                                episodeId = "";
                            }

                            // 5. Cek Encounter Ibu (partOf) jika belum terisi di tabel
                            if (idEncounterIbu.isEmpty()) {
                                String noRawatIbu = Sequel.cariIsi("select no_rawat from ranap_gabung where no_rawat2=?", noRawatBayi);
                                if (noRawatIbu != null && !noRawatIbu.isEmpty()) {
                                    idEncounterIbu = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawatIbu);
                                    if (idEncounterIbu != null && !idEncounterIbu.isEmpty()) {
                                        final String finalEncIbu = idEncounterIbu;
                                        SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalEncIbu, i, 16));
                                    }
                                }
                            }

                            // 6. Buat Payload FHIR Encounter Neonate
                            headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                            String kodeKn = !episodeId.isEmpty()
                                ? episodeHelper.getKodeKunjunganFhir(keySimpan, "NEO", noRkmBayi, tglStartIso)
                                : "";
                            String knIdentifier = (!kodeKn.isEmpty())
                                ? ",{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/neonate\",\"value\": \"" + kodeKn + "\"}"
                                : "";

                            boolean hasRawatBayi = !noRawatBayi.equals("-") && !noRawatBayi.trim().isEmpty();
                            String partBayi = hasRawatBayi
                                    ? SatuSehatRanapHelper.buildRanapParticipantsJson(koneksi, cekViaSatuSehat, noRawatBayi, idDokterVal, tbObat.getValueAt(i, 10).toString())
                                    : "[" +
                                        "{" +
                                            "\"type\": [" +
                                                "{" +
                                                    "\"coding\": [" +
                                                        "{" +
                                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                                            "\"code\": \"ATND\"," +
                                                            "\"display\": \"attender\"" +
                                                        "}" +
                                                    "]" +
                                                "}" +
                                            "]," +
                                            "\"individual\": {" +
                                                "\"reference\": \"Practitioner/" + idDokterVal + "\"," +
                                                "\"display\": \"" + tbObat.getValueAt(i, 10).toString().replaceAll("\"", "'") + "\"" +
                                            "}" +
                                        "}" +
                                      "]";
                            String locBayi = hasRawatBayi
                                    ? SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawatBayi, idLokasi, nmRuang, tglStartIso, "", false)
                                    : "[" +
                                        "{" +
                                            "\"location\": {" +
                                                "\"reference\": \"Location/" + idLokasi + "\"," +
                                                "\"display\": \"" + nmRuang.replaceAll("\"", "'") + "\"" +
                                            "}" +
                                        "}" +
                                      "]";

                            json = "{" +
                                "\"resourceType\": \"Encounter\"," +
                                "\"status\": \"arrived\"," +
                                "\"class\": {" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                                    "\"code\": \"IMP\"," +
                                    "\"display\": \"inpatient encounter\"" +
                                "}," +
                                "\"serviceType\": {" +
                                    "\"coding\": [{" +
                                        "\"system\": \"http://snomed.info/sct\"," +
                                        "\"code\": \"840586005\"," +
                                        "\"display\": \"Neonatal service\"" +
                                    "}]" +
                                "}," +
                                "\"subject\": {" +
                                    "\"reference\": \"Patient/" + ihsBayi + "\"," +
                                    "\"display\": \"" + nmBayi.replaceAll("\"", "'") + "\"" +
                                "}," +
                                "\"participant\": " + partBayi + "," +
                                "\"period\": {" +
                                    "\"start\": \"" + tglStartIso + "\"" +
                                "}," +
                                "\"location\": " + locBayi + "," +
                                "\"statusHistory\": [" +
                                    "{" +
                                        "\"status\": \"arrived\"," +
                                        "\"period\": {" +
                                            "\"start\": \"" + tglStartIso + "\"," +
                                            "\"end\": \"" + tglEndIso + "\"" +
                                        "}" +
                                    "}" +
                                "]," +
                                "\"serviceProvider\": {" +
                                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                                "}," +
                                (!episodeId.isEmpty() ?
                                "\"episodeOfCare\": [" +
                                    "{" +
                                        "\"reference\": \"EpisodeOfCare/" + episodeId + "\"" +
                                    "}" +
                                "]," : "") +
                                (!idEncounterIbu.isEmpty() ?
                                "\"partOf\": {" +
                                    "\"reference\": \"Encounter/" + idEncounterIbu + "\"," +
                                    "\"display\": \"Encounter Rawat Ibu\"" +
                                "}," : "") +
                                "\"identifier\": [" +
                                    "{" +
                                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                        "\"value\": \"" + keySimpan + "\"" +
                                    "}" + knIdentifier +
                                "]" +
                            "}";

                            System.out.println("URL : " + link + "/Encounter");
                            System.out.println("Request JSON : " + json);
                            requestEntity = new HttpEntity(json, headers);
                            json = api.getRest().exchange(link + "/Encounter", HttpMethod.POST, requestEntity, String.class).getBody();
                            System.out.println("Result JSON : " + json);
                            root = mapper.readTree(json);
                            response = root.path("id");

                            if (!response.asText().isEmpty()) {
                                String idEncounterBayi = response.asText();
                                Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{keySimpan, idEncounterBayi});
                                final String finalEncBayi = idEncounterBayi;
                                SwingUtilities.invokeLater(() -> {
                                    tbObat.setValueAt(finalEncBayi, i, 17);
                                    tbObat.setValueAt(false, i, 0);
                                });

                                LogSatuSehat.catat(keySimpan, "Encounter-Bayi", "POST", json, idEncounterBayi, json, "Sukses", "");

                                // Lanjutkan kirim status in-progress, dan finished jika sudah pulang
                                kirimEncounterMasukRuang(idEncounterBayi, i, episodeId, idEncounterIbu);
                                boolean hasKamarBayi = hasRawatBayi && Sequel.cariInteger("select count(1) from kamar_inap where no_rawat=?", noRawatBayi) > 0;
                                boolean bolehFinishedBayi = hasKamarBayi
                                        ? SatuSehatRanapHelper.isRanapBolehFinished(koneksi, noRawatBayi)
                                        : true;
                                if (bolehFinishedBayi) {
                                    kirimEncounterSelesai(idEncounterBayi, i, episodeId, idEncounterIbu);
                                }
                                if (hasRawatBayi) {
                                    SatuSehatRanapHelper.syncLocationBedStatusRanap(koneksi, api, link, noRawatBayi);
                                    SatuSehatRanapHelper.markEncounterSynced(koneksi, noRawatBayi);
                                }
                            }
                        } catch (Exception e) {
                            System.out.println("Notifikasi Bridging Encounter Bayi : " + e);
                            if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                                System.out.println("Body : " + ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString());
                            }
                        }
                    }
                }
            } finally {
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                });
            }
        }).start();
    }

    private void kirimEncounterMasukRuang(String encounterId, int row, String episodeId, String idEncounterIbu) {
        try {
            String tglStart = tbObat.getValueAt(row, 1).toString().replace("T", " ").substring(0, 19);
            Date dateStart = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglStart);
            Calendar cal = Calendar.getInstance();
            cal.setTime(dateStart);
            cal.add(Calendar.SECOND, 5);
            String inProgressStart = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(cal.getTime());

            HttpHeaders headersVal = new HttpHeaders();
            headersVal.setContentType(MediaType.APPLICATION_JSON);
            headersVal.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String noRawatBayi = tbObat.getValueAt(row, 2).toString();
            String noRkmBayi = tbObat.getValueAt(row, 3).toString();
            String keySimpan = (noRawatBayi.equals("-") || noRawatBayi.isEmpty()) ? noRkmBayi : noRawatBayi;
            String ihsBayi = tbObat.getValueAt(row, 6).toString();
            String nmBayi = tbObat.getValueAt(row, 4).toString();
            String idLokasi = tbObat.getValueAt(row, 13).toString();
            String nmRuang = tbObat.getValueAt(row, 12).toString();

            String idDokterVal = "";
            String ktpDokter = tbObat.getValueAt(row, 11).toString();
            if (!ktpDokter.isEmpty()) idDokterVal = cekViaSatuSehat.tampilIDParktisi(ktpDokter);
            if (idDokterVal.isEmpty()) idDokterVal = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", tbObat.getValueAt(row, 9).toString());

            String kodeKn = !episodeId.isEmpty()
                ? episodeHelper.getKodeKunjunganFhir(keySimpan, "NEO", noRkmBayi, tbObat.getValueAt(row, 1).toString())
                : "";
            String knIdentifier = (!kodeKn.isEmpty())
                ? ",{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/neonate\",\"value\": \"" + kodeKn + "\"}"
                : "";

            boolean hasRawatBayiProg = !noRawatBayi.equals("-") && !noRawatBayi.trim().isEmpty();
            String partBayiProg = hasRawatBayiProg
                    ? SatuSehatRanapHelper.buildRanapParticipantsJson(koneksi, cekViaSatuSehat, noRawatBayi, idDokterVal, tbObat.getValueAt(row, 10).toString())
                    : "[" +
                        "{" +
                            "\"type\": [" +
                                "{" +
                                    "\"coding\": [" +
                                        "{" +
                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                            "\"code\": \"ATND\"," +
                                            "\"display\": \"attender\"" +
                                        "}" +
                                    "]" +
                                "}" +
                            "]," +
                            "\"individual\": {" +
                                "\"reference\": \"Practitioner/" + idDokterVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 10).toString().replaceAll("\"", "'") + "\"" +
                            "}" +
                        "}" +
                      "]";
            String locBayiProg = hasRawatBayiProg
                    ? SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawatBayi, idLokasi, nmRuang, inProgressStart, "", false)
                    : "[" +
                        "{" +
                            "\"location\": {" +
                                "\"reference\": \"Location/" + idLokasi + "\"," +
                                "\"display\": \"" + nmRuang.replaceAll("\"", "'") + "\"" +
                            "}," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"" +
                            "}" +
                        "}" +
                      "]";

            String jsonVal = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"id\": \"" + encounterId + "\"," +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + keySimpan + "\"" +
                    "}" + knIdentifier +
                "]," +
                "\"status\": \"in-progress\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"IMP\"," +
                    "\"display\": \"inpatient encounter\"" +
                "}," +
                "\"serviceType\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"http://snomed.info/sct\"," +
                        "\"code\": \"840586005\"," +
                        "\"display\": \"Neonatal service\"" +
                    "}]" +
                "}," +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + ihsBayi + "\"," +
                    "\"display\": \"" + nmBayi.replaceAll("\"", "'") + "\"" +
                "}," +
                "\"participant\": " + partBayiProg + "," +
                "\"period\": {" +
                    "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"" +
                "}," +
                "\"location\": " + locBayiProg + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"arrived\"," +
                        "\"period\": {" +
                            "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                            "\"end\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"in-progress\"," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
                (!episodeId.isEmpty() ?
                ",\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + episodeId + "\"" +
                    "}" +
                "]" : "") +
                (!idEncounterIbu.isEmpty() ?
                ",\"partOf\": {" +
                    "\"reference\": \"Encounter/" + idEncounterIbu + "\"," +
                    "\"display\": \"Encounter Rawat Ibu\"" +
                "}" : "") +
            "}";

            HttpEntity reqVal = new HttpEntity(jsonVal, headersVal);
            api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, reqVal, String.class);
            LogSatuSehat.catat(keySimpan, "Encounter-Bayi-InProgress", "PUT", jsonVal, encounterId, "Sukses", "Sukses", "");
        } catch (Exception e) {
            System.out.println("Error kirimEncounterMasukRuang Bayi: " + e);
            if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Body : " + ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString());
            }
        }
    }

    private void kirimEncounterSelesai(String encounterId, int row, String episodeId, String idEncounterIbu) {
        try {
            String tglStart = tbObat.getValueAt(row, 1).toString().replace("T", " ").substring(0, 19);
            Date dateStart = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglStart);
            Calendar cal = Calendar.getInstance();
            cal.setTime(dateStart);
            cal.add(Calendar.SECOND, 5);
            String inProgressStart = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(cal.getTime());

            String endUtc = tbObat.getValueAt(row, 14).toString().trim();
            if (endUtc.isEmpty() || endUtc.contains("0000-00-00")) {
                Calendar calEnd = Calendar.getInstance();
                calEnd.setTime(dateStart);
                calEnd.add(Calendar.HOUR, 48);
                endUtc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(calEnd.getTime());
            }

            HttpHeaders headersVal = new HttpHeaders();
            headersVal.setContentType(MediaType.APPLICATION_JSON);
            headersVal.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String noRawatBayi = tbObat.getValueAt(row, 2).toString();
            String noRkmBayi = tbObat.getValueAt(row, 3).toString();
            String keySimpan = (noRawatBayi.equals("-") || noRawatBayi.isEmpty()) ? noRkmBayi : noRawatBayi;
            String ihsBayi = tbObat.getValueAt(row, 6).toString();
            String nmBayi = tbObat.getValueAt(row, 4).toString();
            String idLokasi = tbObat.getValueAt(row, 13).toString();
            String nmRuang = tbObat.getValueAt(row, 12).toString();

            String idDokterVal = "";
            String ktpDokter = tbObat.getValueAt(row, 11).toString();
            if (!ktpDokter.isEmpty()) idDokterVal = cekViaSatuSehat.tampilIDParktisi(ktpDokter);
            if (idDokterVal.isEmpty()) idDokterVal = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", tbObat.getValueAt(row, 9).toString());

            // 1. Cek dan auto-kirim diagnosa dari diagnosa_pasien ke SATUSEHAT Condition jika ada
            if (!noRawatBayi.equals("-") && !noRawatBayi.isEmpty()) {
                try {
                    PreparedStatement psDiag = koneksi.prepareStatement(
                        "select dp.kd_penyakit, ifnull(p.nm_penyakit,'') as nm_penyakit, dp.status " +
                        "from diagnosa_pasien dp " +
                        "inner join penyakit p on dp.kd_penyakit=p.kd_penyakit " +
                        "left join satu_sehat_condition sc on sc.no_rawat=dp.no_rawat " +
                        "and sc.kd_penyakit=dp.kd_penyakit and sc.status=dp.status " +
                        "where dp.no_rawat=? and ifnull(sc.id_condition, '') = ''"
                    );
                    psDiag.setString(1, noRawatBayi);
                    ResultSet rsDiag = psDiag.executeQuery();
                    while (rsDiag.next()) {
                        String kdPenyakit = rsDiag.getString("kd_penyakit");
                        String nmPenyakit = rsDiag.getString("nm_penyakit");
                        String stts = rsDiag.getString("status");
                        String kd_penyakit_satusehat = kdPenyakit.trim().replace(" ", "").toUpperCase();

                        String jsonPayloadCondition = "{" +
                            "\"resourceType\": \"Condition\"," +
                            "\"clinicalStatus\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\"," +
                                        "\"code\": \"active\"," +
                                        "\"display\": \"Active\"" +
                                    "}" +
                                "]" +
                            "}," +
                            "\"verificationStatus\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\"," +
                                        "\"code\": \"confirmed\"," +
                                        "\"display\": \"Confirmed\"" +
                                    "}" +
                                "]" +
                            "}," +
                            "\"category\": [" +
                                "{" +
                                    "\"coding\": [" +
                                        "{" +
                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\"," +
                                            "\"code\": \"encounter-diagnosis\"," +
                                            "\"display\": \"Encounter Diagnosis\"" +
                                        "}" +
                                    "]" +
                                "}" +
                            "]," +
                            "\"code\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://hl7.org/fhir/sid/icd-10\"," +
                                        "\"code\": \"" + kd_penyakit_satusehat + "\"," +
                                        "\"display\": \"" + (nmPenyakit == null ? "" : nmPenyakit.replace("\"", "\\\"").replace("\n", " ").replace("\r", "")) + "\"" +
                                    "}" +
                                "]" +
                            "}," +
                            "\"subject\": {" +
                                "\"reference\": \"Patient/" + ihsBayi + "\"," +
                                "\"display\": \"" + nmBayi.replace("\"", "\\\"") + "\"" +
                            "}," +
                            "\"encounter\": {" +
                                "\"reference\": \"Encounter/" + encounterId + "\"," +
                                "\"display\": \"Diagnosa " + nmBayi.replace("\"", "\\\"") + " selama kunjungan\"" +
                            "}" +
                        "}";

                        try {
                            HttpEntity reqCond = new HttpEntity(jsonPayloadCondition, headersVal);
                            String resCond = api.getRest().exchange(link + "/Condition", HttpMethod.POST, reqCond, String.class).getBody();
                            JsonNode rootCond = mapper.readTree(resCond);
                            String idCondition = rootCond.path("id").asText();
                            if (idCondition != null && !idCondition.trim().isEmpty()) {
                                Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{
                                    noRawatBayi, kdPenyakit, stts, idCondition
                                });
                            }
                        } catch (Exception ex) {
                            System.out.println("Error auto-kirim Condition " + kdPenyakit + " untuk Bayi: " + ex);
                        }
                    }
                    rsDiag.close();
                    psDiag.close();
                } catch (Exception ex) {
                    System.out.println("Error cek diagnosa_pasien bayi: " + ex);
                }
            }

            // 2. Ambil seluruh data diagnosa Condition yang sudah tersimpan untuk bayi ini
            StringBuilder diagnosisJson = new StringBuilder();
            try {
                PreparedStatement psC = koneksi.prepareStatement(
                    "select sc.id_condition, sc.kd_penyakit, ifnull(p.nm_penyakit, sc.kd_penyakit) as nm_penyakit " +
                    "from satu_sehat_condition sc " +
                    "left join penyakit p on sc.kd_penyakit=p.kd_penyakit " +
                    "where (sc.no_rawat=? or sc.no_rawat=?) and ifnull(sc.id_condition,'')<>'' " +
                    "group by sc.id_condition"
                );
                psC.setString(1, keySimpan);
                psC.setString(2, noRawatBayi);
                ResultSet rsC = psC.executeQuery();
                int rank = 1;
                while (rsC.next()) {
                    String idCond = rsC.getString("id_condition");
                    String nmP = rsC.getString("nm_penyakit");
                    if (diagnosisJson.length() > 0) {
                        diagnosisJson.append(",");
                    }
                    diagnosisJson.append("{" +
                        "\"condition\": {" +
                            "\"reference\": \"Condition/" + idCond + "\"," +
                            "\"display\": \"" + (nmP == null ? "" : nmP.replace("\"", "\\\"").replace("\n", " ").replace("\r", "")) + "\"" +
                        "}," +
                        "\"use\": {" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\"," +
                                    "\"code\": \"DD\"," +
                                    "\"display\": \"Discharge diagnosis\"" +
                                "}" +
                            "]" +
                        "}," +
                        "\"rank\": " + rank +
                    "}");
                    rank++;
                }
                rsC.close();
                psC.close();
            } catch (Exception ex) {
                System.out.println("Error ambil Condition bayi: " + ex);
            }

            // 3. Jika belum memiliki Condition, buat Condition default bayi baru lahir (Z38.0)
            if (diagnosisJson.length() == 0 && !ihsBayi.isEmpty()) {
                try {
                    String defKdPenyakit = "Z38.0";
                    String defNmPenyakit = "Single liveborn infant, born in hospital";
                    String jsonDefaultCondition = "{" +
                        "\"resourceType\": \"Condition\"," +
                        "\"clinicalStatus\": {" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\"," +
                                    "\"code\": \"active\"," +
                                    "\"display\": \"Active\"" +
                                "}" +
                            "]" +
                        "}," +
                        "\"verificationStatus\": {" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\"," +
                                    "\"code\": \"confirmed\"," +
                                    "\"display\": \"Confirmed\"" +
                                "}" +
                            "]" +
                        "}," +
                        "\"category\": [" +
                            "{" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\"," +
                                        "\"code\": \"encounter-diagnosis\"," +
                                        "\"display\": \"Encounter Diagnosis\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "]," +
                        "\"code\": {" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://hl7.org/fhir/sid/icd-10\"," +
                                    "\"code\": \"" + defKdPenyakit + "\"," +
                                    "\"display\": \"" + defNmPenyakit + "\"" +
                                "}" +
                            "]" +
                        "}," +
                        "\"subject\": {" +
                            "\"reference\": \"Patient/" + ihsBayi + "\"," +
                            "\"display\": \"" + nmBayi.replace("\"", "\\\"") + "\"" +
                        "}," +
                        "\"encounter\": {" +
                            "\"reference\": \"Encounter/" + encounterId + "\"," +
                            "\"display\": \"Diagnosa Bayi Baru Lahir\"" +
                        "}" +
                    "}";

                    HttpEntity reqCond = new HttpEntity(jsonDefaultCondition, headersVal);
                    String resCond = api.getRest().exchange(link + "/Condition", HttpMethod.POST, reqCond, String.class).getBody();
                    JsonNode rootCond = mapper.readTree(resCond);
                    String idCondition = rootCond.path("id").asText();
                    if (idCondition != null && !idCondition.trim().isEmpty()) {
                        if (Sequel.cariInteger("select count(1) from reg_periksa where no_rawat='" + keySimpan + "'") > 0) {
                            Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{
                                keySimpan, defKdPenyakit, "Ranap", idCondition
                            });
                        }
                        diagnosisJson.append("{" +
                            "\"condition\": {" +
                                "\"reference\": \"Condition/" + idCondition + "\"," +
                                "\"display\": \"" + defNmPenyakit + "\"" +
                            "}," +
                            "\"use\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\"," +
                                        "\"code\": \"DD\"," +
                                        "\"display\": \"Discharge diagnosis\"" +
                                    "}" +
                                "]" +
                            "}," +
                            "\"rank\": 1" +
                        "}");
                    }
                } catch (Exception ex) {
                    System.out.println("Error auto-kirim default Condition Z38.0 untuk Bayi: " + ex);
                    if (ex instanceof org.springframework.web.client.HttpStatusCodeException) {
                        System.out.println("Body : " + ((org.springframework.web.client.HttpStatusCodeException) ex).getResponseBodyAsString());
                    }
                }
            }

            // 4. SATUSEHAT menolak status=finished tanpa Encounter.diagnosis dengan error 400 (Rule 10457).
            if (diagnosisJson.length() == 0) {
                System.out.println("Encounter Finished dilewati untuk Bayi " + keySimpan + " karena belum memiliki diagnosa (Condition). Status Encounter tetap in-progress.");
                return;
            }

            String kodeKn = !episodeId.isEmpty()
                ? episodeHelper.getKodeKunjunganFhir(keySimpan, "NEO", noRkmBayi, tbObat.getValueAt(row, 1).toString())
                : "";
            String knIdentifier = (!kodeKn.isEmpty())
                ? ",{\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/neonate\",\"value\": \"" + kodeKn + "\"}"
                : "";
            String hospitalizationJson = buildHospitalizationBayiJson(noRawatBayi, noRkmBayi);

            boolean hasRawatBayiFin = !noRawatBayi.equals("-") && !noRawatBayi.trim().isEmpty();
            String partBayiFin = hasRawatBayiFin
                    ? SatuSehatRanapHelper.buildRanapParticipantsJson(koneksi, cekViaSatuSehat, noRawatBayi, idDokterVal, tbObat.getValueAt(row, 10).toString())
                    : "[" +
                        "{" +
                            "\"type\": [" +
                                "{" +
                                    "\"coding\": [" +
                                        "{" +
                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                            "\"code\": \"ATND\"," +
                                            "\"display\": \"attender\"" +
                                        "}" +
                                    "]" +
                                "}" +
                            "]," +
                            "\"individual\": {" +
                                "\"reference\": \"Practitioner/" + idDokterVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 10).toString().replaceAll("\"", "'") + "\"" +
                            "}" +
                        "}" +
                      "]";
            String locBayiFin = hasRawatBayiFin
                    ? SatuSehatRanapHelper.buildRanapLocationsJson(koneksi, noRawatBayi, idLokasi, nmRuang, inProgressStart, endUtc, true)
                    : "[" +
                        "{" +
                            "\"location\": {" +
                                "\"reference\": \"Location/" + idLokasi + "\"," +
                                "\"display\": \"" + nmRuang.replaceAll("\"", "'") + "\"" +
                            "}," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"," +
                                "\"end\": \"" + endUtc + "\"" +
                            "}" +
                        "}" +
                      "]";

            String jsonVal = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"id\": \"" + encounterId + "\"," +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + keySimpan + "\"" +
                    "}" + knIdentifier +
                "]," +
                "\"status\": \"finished\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"IMP\"," +
                    "\"display\": \"inpatient encounter\"" +
                "}," +
                "\"serviceType\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"http://snomed.info/sct\"," +
                        "\"code\": \"840586005\"," +
                        "\"display\": \"Neonatal service\"" +
                    "}]" +
                "}," +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + ihsBayi + "\"," +
                    "\"display\": \"" + nmBayi.replaceAll("\"", "'") + "\"" +
                "}," +
                "\"participant\": " + partBayiFin + "," +
                "\"diagnosis\": [" +
                    diagnosisJson.toString() +
                "]," +
                "\"period\": {" +
                    "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                    "\"end\": \"" + endUtc + "\"" +
                "}," +
                "\"location\": " + locBayiFin + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"arrived\"," +
                        "\"period\": {" +
                            "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                            "\"end\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"in-progress\"," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"," +
                            "\"end\": \"" + endUtc + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"finished\"," +
                        "\"period\": {" +
                            "\"start\": \"" + endUtc + "\"," +
                            "\"end\": \"" + endUtc + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
                hospitalizationJson +
                (!episodeId.isEmpty() ?
                ",\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + episodeId + "\"" +
                    "}" +
                "]" : "") +
                (!idEncounterIbu.isEmpty() ?
                ",\"partOf\": {" +
                    "\"reference\": \"Encounter/" + idEncounterIbu + "\"," +
                    "\"display\": \"Encounter Rawat Ibu\"" +
                "}" : "") +
            "}";

            HttpEntity reqVal = new HttpEntity(jsonVal, headersVal);
            api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, reqVal, String.class);
            LogSatuSehat.catat(keySimpan, "Encounter-Bayi-Finished", "PUT", jsonVal, encounterId, "Sukses", "Sukses", "");
            autoCloseEpisodeNeonateIfNeeded(keySimpan, noRkmBayi, episodeId);
        } catch (Exception e) {
            System.out.println("Error kirimEncounterSelesai Bayi: " + e);
            if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                System.out.println("Body : " + ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString());
            }
        }
    }

    private String buildHospitalizationBayiJson(String noRawatBayi, String noRkmBayi) {
        if (noRawatBayi == null || noRawatBayi.equals("-") || noRawatBayi.trim().isEmpty()) {
            return "";
        }
        String sttsPulang = episodeHelper.getStatusPulangRanap(noRawatBayi);
        String code = "";
        String display = "";
        if (episodeHelper.isPasienMeninggal(noRawatBayi, noRkmBayi, "")) {
            code = "exp";
            display = "Expired";
        } else if (SatuSehatEpisodeOfCareHelper.isStatusPulangSembuh(sttsPulang)) {
            code = "home";
            display = "Home";
        } else if ("Rujuk".equalsIgnoreCase(sttsPulang)) {
            code = "other-hcf";
            display = "Other healthcare facility";
        } else if (SatuSehatEpisodeOfCareHelper.isStatusPulangBatal(sttsPulang)) {
            code = "aadvice";
            display = "Left against advice";
        }
        if (code.isEmpty()) {
            return "";
        }
        String rencanaKontrolText = "";
        if ("home".equals(code)) {
            rencanaKontrolText = SatuSehatBundelHelper.resolveRencanaKontrolText(koneksi, noRawatBayi, noRkmBayi, true);
        }
        String textField = (!rencanaKontrolText.isEmpty())
                ? ",\"text\": \"" + rencanaKontrolText.replace("\\", "\\\\").replace("\"", "\\\"").replace('\r', ' ').replace('\n', ' ').trim() + "\""
                : "";
        return ",\"hospitalization\": {\"dischargeDisposition\": {\"coding\": [{" +
            "\"system\": \"http://terminology.hl7.org/CodeSystem/discharge-disposition\"," +
            "\"code\": \"" + code + "\"," +
            "\"display\": \"" + display + "\"" +
        "}]" + textField + "}}";
    }

    private void autoCloseEpisodeNeonateIfNeeded(String noRawat, String noRm, String episodeId) {
        try {
            if (episodeId == null || episodeId.trim().isEmpty()) return;
            String tglMulai = Sequel.cariIsi("select substring(tanggal,1,10) from satu_sehat_episodeofcare where id_episodeofcare=? limit 1", episodeId);
            String tglReg = Sequel.cariIsi("select tgl_registrasi from reg_periksa where no_rawat=? limit 1", noRawat);
            String kesiapan = episodeHelper.cekKesiapanTutupEpisode(noRawat, "NEO", noRm, tglReg, episodeId, tglMulai);
            if ((kesiapan != null && kesiapan.startsWith("SIAP TUTUP")) || episodeHelper.isPasienMeninggal(noRawat, noRm, "")) {
                if (!episodeHelper.isEpisodeAlreadyClosed(episodeId, noRawat)) {
                    episodeHelper.patchCloseEpisodeOfCare(episodeId, noRawat, "finished");
                }
            }
        } catch (Exception ignored) {}
    }

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;

        int jml = 0;
        for (int r = 0; r < tbObat.getRowCount(); r++) {
            if (tbObat.getValueAt(r, 0).toString().equals("true") && !tbObat.getValueAt(r, 17).toString().trim().isEmpty()) {
                jml++;
            }
        }
        if (jml == 0) {
            fungsi.validasi.showMessage( "Maaf, silakan centang data bayi yang sudah memiliki ID Encounter untuk di-update..!!");
            return;
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            try {
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true") && !tbObat.getValueAt(idx, 17).toString().trim().isEmpty()) {
                        final int i = idx;
                        SwingUtilities.invokeLater(() -> {
                            tbObat.scrollRectToVisible(tbObat.getCellRect(i, 0, true));
                        });
                        String encounterId = tbObat.getValueAt(i, 17).toString();
                        String episodeId = tbObat.getValueAt(i, 15).toString();
                        String idEncounterIbu = tbObat.getValueAt(i, 16).toString();
                        String noRawatBayi = tbObat.getValueAt(i, 2).toString();
                        String noRkmBayi = tbObat.getValueAt(i, 3).toString();
                        String keySimpan = (noRawatBayi.equals("-") || noRawatBayi.isEmpty()) ? noRkmBayi : noRawatBayi;
                        String ihsBayi = tbObat.getValueAt(i, 6).toString();
                        String nmBayi = tbObat.getValueAt(i, 4).toString();
                        String tglStartIso = tbObat.getValueAt(i, 1).toString();

                        if (episodeId == null || episodeId.isEmpty()) {
                            try {
                                episodeId = episodeHelper.getOrCreateEpisodeOfCareNeonate(keySimpan, ihsBayi, nmBayi, tglStartIso);
                                if (episodeId != null && !episodeId.isEmpty()) {
                                    final String finalEp = episodeId;
                                    SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalEp, i, 15));
                                }
                            } catch (Exception epEx) {
                                System.out.println("Gagal getOrCreateEpisodeOfCareNeonate saat update: " + epEx);
                            }
                        }
                        if (episodeId == null) episodeId = "";

                        boolean hasRawatBayiUpd = !noRawatBayi.equals("-") && !noRawatBayi.trim().isEmpty();
                        if (hasRawatBayiUpd && !SatuSehatRanapHelper.isEncounterSyncNeeded(koneksi, noRawatBayi)) {
                            SatuSehatRanapHelper.syncLocationBedStatusRanap(koneksi, api, link, noRawatBayi);
                            SwingUtilities.invokeLater(() -> tbObat.setValueAt(false, i, 0));
                            continue;
                        }

                        boolean hasKamarBayiUpd = hasRawatBayiUpd && Sequel.cariInteger("select count(1) from kamar_inap where no_rawat=?", noRawatBayi) > 0;
                        boolean bolehFinishedUpd = hasKamarBayiUpd
                                ? SatuSehatRanapHelper.isRanapBolehFinished(koneksi, noRawatBayi)
                                : true;
                        if (!bolehFinishedUpd) {
                            kirimEncounterMasukRuang(encounterId, i, episodeId, idEncounterIbu);
                        } else {
                            kirimEncounterMasukRuang(encounterId, i, episodeId, idEncounterIbu);
                            kirimEncounterSelesai(encounterId, i, episodeId, idEncounterIbu);
                        }
                        if (hasRawatBayiUpd) {
                            SatuSehatRanapHelper.syncLocationBedStatusRanap(koneksi, api, link, noRawatBayi);
                            SatuSehatRanapHelper.markEncounterSynced(koneksi, noRawatBayi);
                        }
                        SwingUtilities.invokeLater(() -> tbObat.setValueAt(false, i, 0));
                    }
                }
            } finally {
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                });
            }
        }).start();
    }

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {
        if (tabMode.getRowCount() == 0) {
            fungsi.validasi.showMessage( "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StringBuilder html = new StringBuilder();
            html.append(
                "<tr class='isi'>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl Lahir</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM Bayi</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Bayi</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>JK</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>IHS Bayi</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>NIK Ibu</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Ibu</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dokter</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Ruang/Kamar</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl Pulang</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID EpisodeOfCare</b></td>" +
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter Bayi</b></td>" +
                "</tr>"
            );

            for (i = 0; i < tbObat.getRowCount(); i++) {
                html.append(
                    "<tr class='isi'>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 1) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 2) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 3) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 4) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 5) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 6) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 7) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 8) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 10) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 12) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 14) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 15) + "</td>" +
                        "<td valign='top'>" + tbObat.getValueAt(i, 17) + "</td>" +
                    "</tr>"
                );
            }

            LoadHTML.setText(
                "<html><table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>" +
                html.toString() +
                "</table></html>"
            );

            File g = new File("file2.css");
            BufferedWriter bg = new BufferedWriter(new FileWriter(g));
            bg.write(".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}");
            bg.close();

            File f = new File("DataSatuSehatEncounterBayi.html");
            BufferedWriter bw = new BufferedWriter(new FileWriter(f));
            bw.write(LoadHTML.getText().replaceAll("<head>", "<head>" +
                "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />" +
                "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>" +
                    "<tr class='isi2'>" +
                        "<td valign='top' align='center'>" +
                            "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>" +
                            akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>" +
                            akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>" +
                            "<font size='2' face='Tahoma'>DATA PENGIRIMAN ENCOUNTER BAYI BARU LAHIR SATU SEHAT<br><br></font>" +
                        "</td>" +
                    "</tr>" +
                "</table>"));
            bw.close();
            Desktop.getDesktop().browse(f.toURI());
        } catch (Exception e) {
            System.out.println("Notifikasi cetak : " + e);
        }
        this.setCursor(Cursor.getDefaultCursor());
    }

    private void formWindowOpened(java.awt.event.WindowEvent evt) {
        if (koneksiDB.CARICEPAT().equals("aktif")) {
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) runBackground(() -> tampil());
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) runBackground(() -> tampil());
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) runBackground(() -> tampil());
                }
            });
        }
        runBackground(() -> tampil());
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_encounter());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_encounter());
        BtnRegistrasiBayi.setEnabled(akses.getsatu_sehat_referensi_pasien());
    }

    public JTable getTable() {
        return tbObat;
    }

    private void runBackground(Runnable task) {
        if (ceksukses) return;
        if (executor.isShutdown() || executor.isTerminated()) return;
        if (!isDisplayable()) return;
        ceksukses = true;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            executor.submit(() -> {
                try {
                    task.run();
                } finally {
                    ceksukses = false;
                    SwingUtilities.invokeLater(() -> {
                        if (isDisplayable()) setCursor(Cursor.getDefaultCursor());
                    });
                }
            });
        } catch (RejectedExecutionException ex) {
            ceksukses = false;
        }
    }

    @Override
    public void dispose() {
        executor.shutdownNow();
        super.dispose();
    }

    private widget.Button BtnAll;
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Button BtnRegistrasiBayi;
    private widget.Button BtnUpdate;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.ComboBox cmbStatus;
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
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbObat;
}

