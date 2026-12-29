/*
 * Pengirim Terpadu Use Case Gizi SATUSEHAT (Kemenkes RI)
 *
 * Sumber data aktif (terverifikasi ada data di DB):
 *   - catatan_adime_gizi       (Asesmen, Diagnosis, Intervensi, Monitoring, Evaluasi, Instruksi)
 *   - asuhan_gizi              (Antropometri, Pola Makan, Alergi Makanan, Diagnosis, Intervensi, Monev)
 *   - monitoring_asuhan_gizi   (Monitoring & Evaluasi berkala)
 *   - skrining_nutrisi_dewasa  (Skrining gizi dewasa)
 *   - skrining_nutrisi_anak    (Skrining gizi anak)
 *   - detail_beri_diet         (Diet Composition -> satu_sehat_diet & NutritionOrder -> satu_sehat_nutrition_order)
 *
 * Kode terminologi terverifikasi dari cache/loinc.iyem & cache/snomed.iyem.
 * Tracking tambahan: satu_sehat_gizi_resource (auto-create bila belum ada).
 */
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import widget.Button;
import widget.CekBox;
import widget.InternalFrame;
import widget.Label;
import widget.PanelBiasa;
import widget.Tanggal;
import widget.TextBox;

public final class SatuSehatKirimGizi extends JDialog {

    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final ObjectMapper mapper = new ObjectMapper();
    private String link = "";

    private static final int COL_PILIH = 0;
    private static final int COL_TGL = 1;
    private static final int COL_NO_RAWAT = 2;
    private static final int COL_NO_RM = 3;
    private static final int COL_NM_PASIEN = 4;
    private static final int COL_KTP_PASIEN = 5;
    private static final int COL_STATUS_LANJUT = 6;
    private static final int COL_ID_ENCOUNTER = 7;
    private static final int COL_SUMBER = 8;
    private static final int COL_DIET = 9;
    private static final int COL_STATUS_GIZI = 10;
    private static final int COL_STATUS_DIET = 11;
    private static final int COL_STATUS_NO = 12;
    private static final int COL_KTP_PETUGAS = 13;
    private static final int COL_NM_PETUGAS = 14;

    private InternalFrame internalFrame1;
    private JTable tbGizi;
    private JScrollPane scrollPane;
    private Tanggal DTPCari1, DTPCari2;
    private TextBox TCari;
    private CekBox ChkAll;
    private Button BtnCari, BtnAll, BtnKirim, BtnKeluar;
    private Label LCount;

    public SatuSehatKirimGizi(Frame parent, boolean modal) {
        super(parent, modal);
        setTitle("Kirim Use Case Gizi (ADIME, Asuhan, Skrining, Diet & NutritionOrder) - SATUSEHAT");
        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif URLFHIRSATUSEHAT: " + e.getMessage());
        }

        tabMode = new DefaultTableModel(null, new Object[]{
            "P", "Tgl. Reg", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien",
            "Status", "ID Encounter", "Sumber Data Gizi", "Ringkasan Diet",
            "Status Gizi/ADIME", "Diet (Comp)", "NutritionOrder", "KTP Petugas", "Petugas/DPJP"
        }) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return c == COL_PILIH;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == COL_PILIH ? Boolean.class : String.class;
            }
        };

        initUI();
        autoCreateDatabaseTable();
        DTPCari1.setDate(new Date());
        DTPCari2.setDate(new Date());
    }

    private void initUI() {
        internalFrame1 = new InternalFrame();
        internalFrame1.setLayout(new BorderLayout(1, 1));
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
                "::[ Pengiriman Use Case Gizi SATUSEHAT (ADIME, Asuhan, Skrining, Diet & NutritionOrder) ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new java.awt.Font("Tahoma", 0, 11),
                new java.awt.Color(50, 50, 50)
        ));

        tbGizi = new JTable(tabMode);
        tbGizi.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbGizi.setPreferredScrollableViewportSize(new Dimension(900, 480));
        tbGizi.setDefaultRenderer(Object.class, new WarnaTable());
        int[] widths = {28, 78, 112, 68, 175, 118, 52, 220, 220, 180, 130, 120, 120, 115, 155};
        for (int i = 0; i < widths.length; i++) {
            TableColumn col = tbGizi.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
        }
        scrollPane = new JScrollPane(tbGizi);
        internalFrame1.add(scrollPane, BorderLayout.CENTER);

        JPanel panelBawah = new JPanel(new BorderLayout(1, 1));
        PanelBiasa panelFilter = new PanelBiasa();
        panelFilter.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 5));

        ChkAll = new CekBox();
        ChkAll.setText("Pilih Semua");
        ChkAll.addActionListener(e -> {
            boolean pilih = ChkAll.isSelected();
            for (int r = 0; r < tabMode.getRowCount(); r++) {
                tabMode.setValueAt(pilih, r, COL_PILIH);
            }
        });
        panelFilter.add(ChkAll);

        Label lblTgl = new Label();
        lblTgl.setText("Tanggal:");
        panelFilter.add(lblTgl);

        DTPCari1 = new Tanggal();
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setPreferredSize(new Dimension(95, 23));
        panelFilter.add(DTPCari1);

        Label lblSd = new Label();
        lblSd.setText("s.d.");
        panelFilter.add(lblSd);

        DTPCari2 = new Tanggal();
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setPreferredSize(new Dimension(95, 23));
        panelFilter.add(DTPCari2);

        Label lblKey = new Label();
        lblKey.setText("Key Word:");
        panelFilter.add(lblKey);

        TCari = new TextBox();
        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));
        TCari.setPreferredSize(new Dimension(190, 23));
        TCari.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    tampil();
                }
            }
        });
        panelFilter.add(TCari);

        BtnCari = new Button();
        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setToolTipText("Tampilkan Data");
        BtnCari.setPreferredSize(new Dimension(28, 23));
        BtnCari.addActionListener(e -> tampil());
        panelFilter.add(BtnCari);

        BtnAll = new Button();
        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setToolTipText("Tampilkan Semua");
        BtnAll.setPreferredSize(new Dimension(28, 23));
        BtnAll.addActionListener(e -> {
            TCari.setText("");
            tampil();
        });
        panelFilter.add(BtnAll);

        LCount = new Label();
        LCount.setText("Record : 0");
        LCount.setPreferredSize(new Dimension(90, 23));
        panelFilter.add(LCount);

        PanelBiasa panelBtn = new PanelBiasa();
        panelBtn.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 5));

        BtnKirim = new Button();
        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setText("Kirim SATUSEHAT");
        BtnKirim.setPreferredSize(new Dimension(150, 30));
        BtnKirim.addActionListener(e -> kirimTerpilih());
        panelBtn.add(BtnKirim);

        BtnKeluar = new Button();
        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setText("Keluar");
        BtnKeluar.setPreferredSize(new Dimension(100, 30));
        BtnKeluar.addActionListener(e -> dispose());
        panelBtn.add(BtnKeluar);

        panelBawah.add(panelFilter, BorderLayout.CENTER);
        panelBawah.add(panelBtn, BorderLayout.SOUTH);
        internalFrame1.add(panelBawah, BorderLayout.PAGE_END);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(internalFrame1, BorderLayout.CENTER);
        pack();
    }

    private void autoCreateDatabaseTable() {
        // Pembuatan tabel dipindahkan ke create_table_inline_ddl_migration.sql & sik.sql
    }

    public void isCek() {
        boolean boleh = akses.getsatu_sehat_kirim_diet() || akses.getadmin();
        BtnKirim.setEnabled(boleh);
    }

    public void setNoRawat(String noRawat) {
        if (noRawat != null && !noRawat.trim().isEmpty()) {
            TCari.setText(noRawat.trim());
            tampil();
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String key = "%" + TCari.getText().trim() + "%";

        String sql =
            "select rp.tgl_registrasi, rp.no_rawat, rp.no_rkm_medis, p.nm_pasien, ifnull(p.no_ktp,'') as ktp_pasien, " +
            "rp.status_lanjut, ifnull(enc.id_encounter,'') as id_encounter, " +
            "ifnull((select count(1) from catatan_adime_gizi t where t.no_rawat=rp.no_rawat),0) as j_adime, " +
            "ifnull((select count(1) from asuhan_gizi t where t.no_rawat=rp.no_rawat),0) as j_asuhan, " +
            "ifnull((select count(1) from monitoring_asuhan_gizi t where t.no_rawat=rp.no_rawat),0) as j_monev, " +
            "ifnull((select count(1) from skrining_nutrisi_dewasa t where t.no_rawat=rp.no_rawat),0) as j_snd, " +
            "ifnull((select count(1) from skrining_nutrisi_anak t where t.no_rawat=rp.no_rawat),0) as j_sna, " +
            "ifnull((select count(1) from detail_beri_diet t where t.no_rawat=rp.no_rawat),0) as j_diet, " +
            "ifnull((select group_concat(distinct dt.nama_diet separator ', ') from detail_beri_diet dbd inner join diet dt on dt.kd_diet=dbd.kd_diet where dbd.no_rawat=rp.no_rawat),'') as nm_diet, " +
            "ifnull((select count(1) from satu_sehat_gizi_resource g where g.no_rawat=rp.no_rawat and ifnull(g.id_resource,'')<>''),0) as c_gizi, " +
            "ifnull((select count(1) from satu_sehat_diet sd where sd.no_rawat=rp.no_rawat and ifnull(sd.id_diet,'')<>''),0) as c_diet, " +
            "ifnull((select count(1) from satu_sehat_nutrition_order sno where sno.no_rawat=rp.no_rawat and ifnull(sno.id_nutrition_order,'')<>''),0) as c_no, " +
            "ifnull(pg.no_ktp,'') as ktp_dokter, ifnull(pg.nama,'') as nm_dokter " +
            "from reg_periksa rp " +
            "inner join pasien p on p.no_rkm_medis=rp.no_rkm_medis " +
            "left join pegawai pg on pg.nik=rp.kd_dokter " +
            "left join satu_sehat_encounter enc on enc.no_rawat=rp.no_rawat " +
            "where rp.tgl_registrasi between ? and ? " +
            "and (rp.no_rawat like ? or rp.no_rkm_medis like ? or p.nm_pasien like ? or ifnull(p.no_ktp,'') like ?) " +
            "and (exists (select 1 from catatan_adime_gizi t where t.no_rawat=rp.no_rawat) " +
            "  or exists (select 1 from asuhan_gizi t where t.no_rawat=rp.no_rawat) " +
            "  or exists (select 1 from monitoring_asuhan_gizi t where t.no_rawat=rp.no_rawat) " +
            "  or exists (select 1 from skrining_nutrisi_dewasa t where t.no_rawat=rp.no_rawat) " +
            "  or exists (select 1 from skrining_nutrisi_anak t where t.no_rawat=rp.no_rawat) " +
            "  or exists (select 1 from detail_beri_diet t where t.no_rawat=rp.no_rawat)) " +
            "order by rp.tgl_registrasi desc, rp.no_rawat desc";

        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            ps.setString(1, tgl1);
            ps.setString(2, tgl2);
            ps.setString(3, key);
            ps.setString(4, key);
            ps.setString(5, key);
            ps.setString(6, key);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    List<String> src = new ArrayList<>();
                    if (rs.getInt("j_adime") > 0) src.add("ADIME(" + rs.getInt("j_adime") + ")");
                    if (rs.getInt("j_asuhan") > 0) src.add("Asuhan");
                    if (rs.getInt("j_monev") > 0) src.add("Monev(" + rs.getInt("j_monev") + ")");
                    if (rs.getInt("j_snd") > 0) src.add("Skr.Dws");
                    if (rs.getInt("j_sna") > 0) src.add("Skr.Ank");
                    int jDiet = rs.getInt("j_diet");
                    if (jDiet > 0) src.add("Diet(" + jDiet + ")");

                    int cGizi = rs.getInt("c_gizi");
                    int cDiet = rs.getInt("c_diet");
                    int cNo = rs.getInt("c_no");

                    tabMode.addRow(new Object[]{
                        false,
                        rs.getString("tgl_registrasi"),
                        rs.getString("no_rawat"),
                        rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),
                        rs.getString("ktp_pasien"),
                        rs.getString("status_lanjut"),
                        rs.getString("id_encounter"),
                        String.join(", ", src),
                        rs.getString("nm_diet"),
                        cGizi > 0 ? "Terkirim (" + cGizi + ")" : "Belum",
                        jDiet == 0 ? "-" : (cDiet > 0 ? "Terkirim (" + cDiet + ")" : "Belum"),
                        jDiet == 0 ? "-" : (cNo > 0 ? "Terkirim (" + cNo + ")" : "Belum"),
                        rs.getString("ktp_dokter"),
                        rs.getString("nm_dokter")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Error tampil SatuSehatKirimGizi: " + e);
        }
        LCount.setText("Record : " + tabMode.getRowCount());
    }

    private void kirimTerpilih() {
        List<Integer> selected = new ArrayList<>();
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            if (Boolean.TRUE.equals(tabMode.getValueAt(r, COL_PILIH))) {
                selected.add(r);
            }
        }
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Pilih minimal satu data kunjungan terlebih dahulu.");
            return;
        }
        BtnKirim.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            int okPasien = 0;
            int totalRes = 0;
            int skipNoEnc = 0;
            try {
                for (int row : selected) {
                    String noRawat = val(row, COL_NO_RAWAT);
                    String noRm = val(row, COL_NO_RM);
                    String ktpPasien = val(row, COL_KTP_PASIEN);
                    String idEnc = val(row, COL_ID_ENCOUNTER);
                    String nmPasien = val(row, COL_NM_PASIEN);
                    String statusLanjut = val(row, COL_STATUS_LANJUT);
                    String tglReg = val(row, COL_TGL);
                    String ktpDokter = val(row, COL_KTP_PETUGAS);
                    String nmDokter = val(row, COL_NM_PETUGAS);

                    if (idEnc.isEmpty()) {
                        skipNoEnc++;
                        continue;
                    }
                    String idPasien = cekViaSatuSehat.resolvePatientIHS(noRawat, noRm, ktpPasien, nmPasien);
                    if (idPasien == null || idPasien.trim().isEmpty()) {
                        skipNoEnc++;
                        continue;
                    }
                    String idDokter = resolvePraktisiByKtp(ktpDokter);
                    int sent = kirimSatuKunjungan(noRawat, tglReg, statusLanjut, idEnc, idPasien, nmPasien, idDokter, nmDokter);
                    if (sent > 0) {
                        okPasien++;
                        totalRes += sent;
                    }
                }
            } finally {
                int fOk = okPasien;
                int fTot = totalRes;
                int fSkip = skipNoEnc;
                SwingUtilities.invokeLater(() -> {
                    BtnKirim.setEnabled(true);
                    setCursor(Cursor.getDefaultCursor());
                    tampil();
                    JOptionPane.showMessageDialog(this,
                        "Selesai kirim Use Case Gizi.\n" +
                        "Kunjungan terkirim : " + fOk + "\n" +
                        "Total resource baru: " + fTot + "\n" +
                        "Dilewati (belum ada IHS/Encounter): " + fSkip);
                });
            }
        }).start();
    }

    private int kirimSatuKunjungan(
            String noRawat, String tglReg, String statusLanjut, String idEnc,
            String idPasien, String nmPasien, String idDokDef, String nmDokDef) {
        int sent = 0;
        String defaultIso = toIso(tglReg);

        // 1. Asuhan Gizi (Antropometri, Pola Makan, Alergi Makanan, Diagnosis, Intervensi)
        String diagAsuhan = "", intAsuhan = "", monevAsuhan = "", tglAsuhan = defaultIso, idPetAsuhan = idDokDef, nmPetAsuhan = nmDokDef;
        boolean adaAsuhan = false;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select a.*, ifnull(pg.no_ktp,'') as ktp_pet, ifnull(pg.nama,'') as nm_pet " +
                "from asuhan_gizi a left join pegawai pg on pg.nik=a.nip " +
                "where a.no_rawat=? order by a.tanggal desc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    adaAsuhan = true;
                    String iso = toIso(rs.getString("tanggal"));
                    if (!iso.isEmpty()) tglAsuhan = iso;
                    String idp = resolvePraktisiByKtp(rs.getString("ktp_pet"));
                    if (!idp.isEmpty()) {
                        idPetAsuhan = idp;
                        nmPetAsuhan = nz(rs.getString("nm_pet"));
                    }

                    // Antropometri terstruktur (LOINC & SNOMED terverifikasi dari cache/*.iyem)
                    sent += sendObsQuantity(noRawat, "OBS", "29463-7", "http://loinc.org", "29463-7", "Body weight",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("antropometri_bb")), "kg",
                            idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                    sent += sendObsQuantity(noRawat, "OBS", "8302-2", "http://loinc.org", "8302-2", "Body height",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("antropometri_tb")), "cm",
                            idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                    sent += sendObsQuantity(noRawat, "OBS", "39156-5", "http://loinc.org", "39156-5", "Body mass index",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("antropometri_imt")), "kg/m2",
                            idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                    sent += sendObsQuantity(noRawat, "OBS", "284473002", "http://snomed.info/sct", "284473002", "Mid upper arm circumference",
                            "exam", "Exam", parseNum(rs.getString("antropometri_lla")), "cm",
                            idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);

                    // Pola makan (LOINC 11320-9 dari cache/loinc.iyem)
                    String pola = nz(rs.getString("pola_makan"));
                    if (isMeaningful(pola)) {
                        sent += sendObsString(noRawat, "OBS", "11320-9-POLA", "http://loinc.org", "11320-9", "Feeding and dietary status Reported",
                                "social-history", "Social History", pola,
                                idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                    }

                    // Biokimia & fisik/klinis gizi
                    String bio = nz(rs.getString("biokimia"));
                    String fisik = nz(rs.getString("fisik_klinis"));
                    String bioFisik = joinNonEmpty("; ", isMeaningful(bio) ? "Biokimia: " + bio : "", isMeaningful(fisik) ? "Fisik/Klinis: " + fisik : "");
                    if (!bioFisik.isEmpty()) {
                        sent += sendObsString(noRawat, "OBS", "11320-9-KLINIS", "http://loinc.org", "11320-9", "Feeding and dietary status Reported",
                                "exam", "Exam", bioFisik,
                                idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                    }

                    // Alergi Makanan (SNOMED terverifikasi dari cache/snomed.iyem)
                    String[][] alergiCols = {
                        {"alergi_telur", "102263004", "Eggs (edible)"},
                        {"alergi_susu_sapi", "264295007", "Cow's milk protein"},
                        {"alergi_kacang", "762952008", "Peanut"},
                        {"alergi_gluten", "89811004", "Gluten"},
                        {"alergi_udang", "278840001", "Shrimp"},
                        {"alergi_ikan", "735971005", "Fish"},
                        {"alergi_hazelnut", "256353000", "Hazelnut"}
                    };
                    for (String[] al : alergiCols) {
                        String v = nz(rs.getString(al[0]));
                        if ("Ya".equalsIgnoreCase(v)) {
                            sent += sendAllergyFood(noRawat, al[1], al[2], idPasien, nmPasien, idEnc, idPetAsuhan, tglAsuhan);
                        }
                    }

                    diagAsuhan = nz(rs.getString("diagnosis"));
                    intAsuhan = nz(rs.getString("intervensi_gizi"));
                    monevAsuhan = nz(rs.getString("monitoring_evaluasi"));
                }
            }
        } catch (Exception e) {
            System.out.println("Error baca asuhan_gizi " + noRawat + ": " + e.getMessage());
        }

        // 2. Skrining Nutrisi Dewasa / Anak (ambil jika ada)
        String skriningSummary = "";
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select s.*, ifnull(pg.no_ktp,'') as ktp_pet from skrining_nutrisi_dewasa s " +
                "left join pegawai pg on pg.nik=s.nip where s.no_rawat=? order by s.tanggal desc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String iso = toIso(rs.getString("tanggal"));
                    if (iso.isEmpty()) iso = defaultIso;
                    String idp = resolvePraktisiByKtp(rs.getString("ktp_pet"));
                    if (idp.isEmpty()) idp = idDokDef;
                    sent += sendObsQuantity(noRawat, "OBS", "29463-7", "http://loinc.org", "29463-7", "Body weight",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("bb")), "kg",
                            idPasien, nmPasien, idEnc, idp, iso);
                    sent += sendObsQuantity(noRawat, "OBS", "8302-2", "http://loinc.org", "8302-2", "Body height",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("tbpb")), "cm",
                            idPasien, nmPasien, idEnc, idp, iso);
                    skriningSummary = "Skrining Nutrisi Dewasa Total Skor: " + nz(rs.getString("total_hasil")) +
                            " (" + nz(rs.getString("sg1")) + "; " + nz(rs.getString("sg2")) + ")";
                    sent += sendObsString(noRawat, "OBS", "11320-9-SKR-DWS", "http://loinc.org", "11320-9", "Feeding and dietary status Reported",
                            "survey", "Survey", skriningSummary,
                            idPasien, nmPasien, idEnc, idp, iso);
                }
            }
        } catch (Exception ignored) {}

        try (PreparedStatement ps = koneksi.prepareStatement(
                "select s.*, ifnull(pg.no_ktp,'') as ktp_pet from skrining_nutrisi_anak s " +
                "left join pegawai pg on pg.nik=s.nip where s.no_rawat=? order by s.tanggal desc limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String iso = toIso(rs.getString("tanggal"));
                    if (iso.isEmpty()) iso = defaultIso;
                    String idp = resolvePraktisiByKtp(rs.getString("ktp_pet"));
                    if (idp.isEmpty()) idp = idDokDef;
                    sent += sendObsQuantity(noRawat, "OBS", "29463-7", "http://loinc.org", "29463-7", "Body weight",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("bb")), "kg",
                            idPasien, nmPasien, idEnc, idp, iso);
                    sent += sendObsQuantity(noRawat, "OBS", "8302-2", "http://loinc.org", "8302-2", "Body height",
                            "vital-signs", "Vital Signs", parseNum(rs.getString("tbpb")), "cm",
                            idPasien, nmPasien, idEnc, idp, iso);
                    String txt = "Skrining Nutrisi Anak Skor: " + nz(rs.getString("total_hasil")) +
                            " (" + nz(rs.getString("skor_nutrisi")) + ")";
                    skriningSummary = joinNonEmpty(" | ", skriningSummary, txt);
                    sent += sendObsString(noRawat, "OBS", "11320-9-SKR-ANK", "http://loinc.org", "11320-9", "Feeding and dietary status Reported",
                            "survey", "Survey", txt,
                            idPasien, nmPasien, idEnc, idp, iso);
                }
            }
        } catch (Exception ignored) {}

        // 3. Catatan ADIME Gizi (bisa lebih dari 1 baris per rawat; ambil terbaru + rangkum)
        StringBuilder adimeHtml = new StringBuilder();
        String diagAdime = "", intAdime = "", tglAdime = defaultIso, idPetAdime = idPetAsuhan, nmPetAdime = nmPetAsuhan;
        boolean adaAdime = false;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select a.*, ifnull(pg.no_ktp,'') as ktp_pet, ifnull(pg.nama,'') as nm_pet " +
                "from catatan_adime_gizi a left join pegawai pg on pg.nik=a.nip " +
                "where a.no_rawat=? order by a.tanggal asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    adaAdime = true;
                    String tgl = nz(rs.getString("tanggal"));
                    String iso = toIso(tgl);
                    if (!iso.isEmpty()) tglAdime = iso;
                    String idp = resolvePraktisiByKtp(rs.getString("ktp_pet"));
                    if (!idp.isEmpty()) {
                        idPetAdime = idp;
                        nmPetAdime = nz(rs.getString("nm_pet"));
                    }
                    String ase = nz(rs.getString("asesmen"));
                    String dia = nz(rs.getString("diagnosis"));
                    String itv = nz(rs.getString("intervensi"));
                    String mon = nz(rs.getString("monitoring"));
                    String eva = nz(rs.getString("evaluasi"));
                    String ins = nz(rs.getString("instruksi"));
                    if (isMeaningful(dia)) diagAdime = dia;
                    if (isMeaningful(itv) || isMeaningful(ins)) intAdime = joinNonEmpty("; ", itv, ins);

                    adimeHtml.append("<p><b>[").append(escHtml(tgl)).append("]</b><br/>")
                            .append("A: ").append(escHtml(ase)).append("<br/>")
                            .append("D: ").append(escHtml(dia)).append("<br/>")
                            .append("I: ").append(escHtml(itv)).append("<br/>")
                            .append("M: ").append(escHtml(mon)).append("<br/>")
                            .append("E: ").append(escHtml(eva));
                    if (isMeaningful(ins)) adimeHtml.append("<br/>Instruksi: ").append(escHtml(ins));
                    adimeHtml.append("</p>");
                }
            }
        } catch (Exception e) {
            System.out.println("Error baca catatan_adime_gizi " + noRawat + ": " + e.getMessage());
        }

        // 4. Monitoring Asuhan Gizi
        StringBuilder monevHtml = new StringBuilder();
        boolean adaMonev = false;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select tanggal, monitoring, evaluasi from monitoring_asuhan_gizi where no_rawat=? order by tanggal asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    adaMonev = true;
                    monevHtml.append("<p><b>[").append(escHtml(nz(rs.getString("tanggal")))).append("]</b> ")
                            .append("M: ").append(escHtml(nz(rs.getString("monitoring"))))
                            .append(" | E: ").append(escHtml(nz(rs.getString("evaluasi")))).append("</p>");
                }
            }
        } catch (Exception ignored) {}

        // 5. Diagnosis Gizi (Condition)
        String diagGabung = joinNonEmpty("; ", isMeaningful(diagAdime) ? diagAdime : "", isMeaningful(diagAsuhan) ? diagAsuhan : "");
        if (!diagGabung.isEmpty()) {
            sent += sendConditionGizi(noRawat, diagGabung, idPasien, nmPasien, idEnc, tglAdime);
        }

        // 6. Edukasi / Konseling Gizi (Procedure SNOMED 409073007 / 61310001)
        String intGabung = joinNonEmpty("; ", isMeaningful(intAdime) ? intAdime : "", isMeaningful(intAsuhan) ? intAsuhan : "");
        if (!intGabung.isEmpty()) {
            sent += sendProcedureEdukasiGizi(noRawat, intGabung, idPasien, nmPasien, idEnc, idPetAdime, nmPetAdime, tglAdime);
        }

        // 7. Composition Progress Note Gizi & ADIME (100492-8 OP / 100600-6 Hosp dari cache/loinc.iyem)
        if (adaAdime || adaAsuhan || adaMonev) {
            boolean isRanap = "Ranap".equalsIgnoreCase(statusLanjut);
            String compCode = isRanap ? "100600-6" : "100492-8";
            String compDisp = isRanap ? "Nutr+diet Hosp Prog note" : "Nutr+diet OP Prog note";
            StringBuilder div = new StringBuilder("<div xmlns=\"http://www.w3.org/1999/xhtml\">");
            div.append("<h3>Asuhan &amp; Catatan ADIME Gizi</h3>");
            if (!skriningSummary.isEmpty()) div.append("<p><b>Skrining:</b> ").append(escHtml(skriningSummary)).append("</p>");
            if (!diagAsuhan.isEmpty() || !intAsuhan.isEmpty() || !monevAsuhan.isEmpty()) {
                div.append("<p><b>Asuhan Gizi:</b> D: ").append(escHtml(diagAsuhan))
                   .append(" | I: ").append(escHtml(intAsuhan))
                   .append(" | Monev: ").append(escHtml(monevAsuhan)).append("</p>");
            }
            if (adimeHtml.length() > 0) div.append("<h4>Catatan ADIME</h4>").append(adimeHtml);
            if (monevHtml.length() > 0) div.append("<h4>Monitoring Asuhan Gizi</h4>").append(monevHtml);
            div.append("</div>");
            sent += sendCompositionAdime(noRawat, compCode, compDisp, div.toString(), idPasien, nmPasien, idEnc, idPetAdime, nmPetAdime, tglAdime);
        }

        // 8. Diet Composition (satu_sehat_diet) & NutritionOrder (satu_sehat_nutrition_order) per tanggal detail_beri_diet
        sent += kirimDietDanNutritionOrder(noRawat, idPasien, nmPasien, idEnc, idDokDef, nmDokDef);

        return sent;
    }

    private int kirimDietDanNutritionOrder(
            String noRawat, String idPasien, String nmPasien, String idEnc, String idDokDef, String nmDokDef) {
        int sent = 0;
        List<String[]> hariList = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select dbd.tanggal, group_concat(distinct dt.nama_diet separator ', ') as nm_diet, " +
                "ifnull((select sd.id_diet from satu_sehat_diet sd where sd.no_rawat=dbd.no_rawat and left(sd.tanggal,10)=dbd.tanggal and ifnull(sd.id_diet,'')<>'' limit 1),'') as id_diet, " +
                "ifnull((select sno.id_nutrition_order from satu_sehat_nutrition_order sno where sno.no_rawat=dbd.no_rawat and sno.tanggal=dbd.tanggal and ifnull(sno.id_nutrition_order,'')<>'' limit 1),'') as id_no " +
                "from detail_beri_diet dbd " +
                "inner join diet dt on dt.kd_diet=dbd.kd_diet " +
                "where dbd.no_rawat=? " +
                "group by dbd.no_rawat, dbd.tanggal " +
                "order by dbd.tanggal asc")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hariList.add(new String[]{
                        nz(rs.getString("tanggal")),
                        nz(rs.getString("nm_diet")),
                        nz(rs.getString("id_diet")),
                        nz(rs.getString("id_no"))
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Error baca detail_beri_diet " + noRawat + ": " + e.getMessage());
            return 0;
        }

        for (String[] h : hariList) {
            String tglKey = h[0].length() >= 10 ? h[0].substring(0, 10) : h[0];
            String nmDiet = h[1];
            String existingDiet = h[2];
            String existingNo = h[3];
            String tglIso = tglKey + "T00:00:00+07:00";

            // 8a. Diet Composition (format & tabel sama dengan SatuSehatKirimDiet.java)
            if (existingDiet.isEmpty() && !nmDiet.isEmpty() && !idDokDef.isEmpty()) {
                try {
                    String json = "{" +
                        "\"resourceType\":\"Composition\"," +
                        "\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\",\"value\":\"" + escJson(noRawat) + "\"}," +
                        "\"status\":\"final\"," +
                        "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18842-5\",\"display\":\"Discharge summary\"}]}," +
                        "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}]," +
                        "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
                        "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
                        "\"date\":\"" + tglIso + "\"," +
                        "\"author\":[{\"reference\":\"Practitioner/" + idDokDef + "\",\"display\":\"" + escJson(nmDokDef) + "\"}]," +
                        "\"title\":\"Modul Gizi\"," +
                        "\"custodian\":{\"reference\":\"Organization/" + koneksiDB.IDSATUSEHAT() + "\"}," +
                        "\"section\":[{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"42344-2\",\"display\":\"Discharge diet (narrative)\"}]}," +
                        "\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + escHtml(nmDiet) + "</div>\"}}]" +
                        "}";
                    String id = postFhir("/Composition", json);
                    if (!id.isEmpty()) {
                        Sequel.menyimpantf2("satu_sehat_diet", "?,?,?", "Diet/Gizi", 3, new String[]{noRawat, tglKey + " 00:00:00", id});
                        sent++;
                    }
                } catch (Exception e) {
                    System.out.println("Error kirim Diet Composition " + noRawat + ": " + e.getMessage());
                }
            }

            // 8b. NutritionOrder (format & tabel sama dengan SatuSehatKirimNutritionOrder.java)
            if (existingNo.isEmpty() && !nmDiet.isEmpty()) {
                try {
                    String orderer = idDokDef.isEmpty() ? "" :
                        ",\"orderer\":{\"reference\":\"Practitioner/" + idDokDef + "\",\"display\":\"" + escJson(nmDokDef) + "\"}";
                    String oralDiet = buildOralDietBlock(noRawat, tglKey, nmDiet);
                    String json = "{" +
                        "\"resourceType\":\"NutritionOrder\"," +
                        "\"status\":\"active\"," +
                        "\"intent\":\"order\"," +
                        "\"patient\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
                        "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
                        "\"dateTime\":\"" + tglIso + "\"" +
                        orderer + "," +
                        oralDiet +
                        "}";
                    String id = postFhir("/NutritionOrder", json);
                    if (!id.isEmpty()) {
                        Sequel.menyimpantf2("satu_sehat_nutrition_order", "?,?,?", "NutritionOrder", 3, new String[]{noRawat, tglKey, id});
                        sent++;
                    }
                } catch (Exception e) {
                    System.out.println("Error kirim NutritionOrder " + noRawat + ": " + e.getMessage());
                }
            }
        }
        return sent;
    }

    private String buildOralDietBlock(String noRawat, String tanggalKey, String fallbackDietText) {
        List<String> types = new ArrayList<>();
        List<String> schedules = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select distinct dbd.kd_diet, ifnull(m.kode_snomed,'') as kode_snomed, ifnull(m.display_snomed,'') as display_snomed, ifnull(jdp.jam,'') as jam " +
                "from detail_beri_diet dbd " +
                "left join satu_sehat_mapping_diet m on m.kd_diet=dbd.kd_diet " +
                "left join jam_diet_pasien jdp on jdp.waktu=dbd.waktu " +
                "where dbd.no_rawat=? and dbd.tanggal=?")) {
            ps.setString(1, noRawat);
            ps.setString(2, tanggalKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kode = nz(rs.getString("kode_snomed"));
                    String disp = nz(rs.getString("display_snomed"));
                    if (!kode.isEmpty()) {
                        String t = "{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + escJson(kode) + "\",\"display\":\"" + escJson(disp.isEmpty() ? kode : disp) + "\"}]}";
                        if (!types.contains(t)) types.add(t);
                    }
                    String jam = nz(rs.getString("jam"));
                    if (jam.length() >= 5 && !schedules.contains(jam.substring(0, 5))) {
                        schedules.add(jam.substring(0, 5));
                    }
                }
            }
        } catch (Exception ignored) {}

        StringBuilder sb = new StringBuilder("\"oralDiet\":{");
        boolean needComma = false;
        if (!types.isEmpty()) {
            sb.append("\"type\":[").append(String.join(",", types)).append("]");
            needComma = true;
        }
        if (!schedules.isEmpty()) {
            if (needComma) sb.append(",");
            sb.append("\"schedule\":[{\"repeat\":{\"timeOfDay\":[");
            for (int i = 0; i < schedules.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append("\"").append(schedules.get(i)).append(":00\"");
            }
            sb.append("]}}]");
            needComma = true;
        }
        if (needComma) sb.append(",");
        sb.append("\"instruction\":\"").append(escJson(fallbackDietText)).append("\"}");
        return sb.toString();
    }

    // ==================== FHIR SENDERS & TRACKING ====================

    private int sendObsQuantity(String noRawat, String jenis, String kodeItem, String sys, String code, String disp,
            String catCode, String catDisp, Double value, String unit,
            String idPasien, String nmPasien, String idEnc, String idPerf, String tglIso) {
        if (value == null || value <= 0 || isTracked(noRawat, jenis, kodeItem)) return 0;
        String perfJson = idPerf.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idPerf + "\"}],";
        String json = "{" +
            "\"resourceType\":\"Observation\"," +
            "\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + escJson(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\"," +
            "\"issued\":\"" + tglIso + "\"," +
            perfJson +
            "\"valueQuantity\":{\"value\":" + value + ",\"unit\":\"" + unit + "\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"" + unit + "\"}" +
            "}";
        String id = postFhir("/Observation", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, jenis, kodeItem, "Observation", id, value + " " + unit);
            return 1;
        }
        return 0;
    }

    private int sendObsString(String noRawat, String jenis, String kodeItem, String sys, String code, String disp,
            String catCode, String catDisp, String text,
            String idPasien, String nmPasien, String idEnc, String idPerf, String tglIso) {
        if (!isMeaningful(text) || isTracked(noRawat, jenis, kodeItem)) return 0;
        String perfJson = idPerf.isEmpty() ? "" : "\"performer\":[{\"reference\":\"Practitioner/" + idPerf + "\"}],";
        String json = "{" +
            "\"resourceType\":\"Observation\"," +
            "\"status\":\"final\"," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\":\"" + catCode + "\",\"display\":\"" + catDisp + "\"}]}]," +
            "\"code\":{\"coding\":[{\"system\":\"" + sys + "\",\"code\":\"" + code + "\",\"display\":\"" + escJson(disp) + "\"}]}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"effectiveDateTime\":\"" + tglIso + "\"," +
            "\"issued\":\"" + tglIso + "\"," +
            perfJson +
            "\"valueString\":\"" + escJson(text) + "\"" +
            "}";
        String id = postFhir("/Observation", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, jenis, kodeItem, "Observation", id, truncate(text, 240));
            return 1;
        }
        return 0;
    }

    private int sendAllergyFood(String noRawat, String snomedCode, String snomedDisp,
            String idPasien, String nmPasien, String idEnc, String idPerf, String tglIso) {
        if (isTracked(noRawat, "ALLERGY", snomedCode)) return 0;
        String recJson = idPerf.isEmpty() ? "" : ",\"recorder\":{\"reference\":\"Practitioner/" + idPerf + "\"}";
        String json = "{" +
            "\"resourceType\":\"AllergyIntolerance\"," +
            "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical\",\"code\":\"active\",\"display\":\"Active\"}]}," +
            "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/allergyintolerance-verification\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]}," +
            "\"category\":[\"food\"]," +
            "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + snomedCode + "\",\"display\":\"" + escJson(snomedDisp) + "\"}]}," +
            "\"patient\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"recordedDate\":\"" + tglIso + "\"" +
            recJson +
            "}";
        String id = postFhir("/AllergyIntolerance", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, "ALLERGY", snomedCode, "AllergyIntolerance", id, snomedDisp);
            return 1;
        }
        return 0;
    }

    private int sendConditionGizi(String noRawat, String text, String idPasien, String nmPasien, String idEnc, String tglIso) {
        if (isTracked(noRawat, "COND", "DIAG_GIZI")) return 0;
        String low = text.toLowerCase();
        String codeJson;
        if (low.contains("malnutrisi") || low.contains("gizi buruk") || low.contains("kek")) {
            codeJson = "{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"2492009\",\"display\":\"Malnutrition\"}],\"text\":\"" + escJson(text) + "\"}";
        } else if (low.contains("underweight") || low.contains("gizi kurang") || low.contains("berat badan kurang")) {
            codeJson = "{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"248342006\",\"display\":\"Underweight\"}],\"text\":\"" + escJson(text) + "\"}";
        } else if (low.contains("obesitas") || low.contains("obese")) {
            codeJson = "{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"414915002\",\"display\":\"Obese\"}],\"text\":\"" + escJson(text) + "\"}";
        } else if (low.contains("overweight") || low.contains("gizi lebih")) {
            codeJson = "{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"238131007\",\"display\":\"Overweight\"}],\"text\":\"" + escJson(text) + "\"}";
        } else {
            codeJson = "{\"text\":\"" + escJson(text) + "\"}";
        }
        String json = "{" +
            "\"resourceType\":\"Condition\"," +
            "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]}," +
            "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-ver-status\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]}," +
            "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}]," +
            "\"code\":" + codeJson + "," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"recordedDate\":\"" + tglIso + "\"" +
            "}";
        String id = postFhir("/Condition", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, "COND", "DIAG_GIZI", "Condition", id, truncate(text, 240));
            return 1;
        }
        return 0;
    }

    private int sendProcedureEdukasiGizi(String noRawat, String text,
            String idPasien, String nmPasien, String idEnc, String idPerf, String nmPerf, String tglIso) {
        if (isTracked(noRawat, "PROC", "61310001")) return 0;
        String low = text.toLowerCase();
        String procCode = low.contains("konseling") ? "441041000124100" : "61310001";
        String procDisp = low.contains("konseling") ? "Nutrition counseling" : "Nutrition education";
        String perfJson = idPerf.isEmpty() ? "" :
            "\"performer\":[{\"actor\":{\"reference\":\"Practitioner/" + idPerf + "\",\"display\":\"" + escJson(nmPerf) + "\"}}],";
        String json = "{" +
            "\"resourceType\":\"Procedure\"," +
            "\"status\":\"completed\"," +
            "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"409073007\",\"display\":\"Education\"}]}," +
            "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"" + procCode + "\",\"display\":\"" + procDisp + "\"}],\"text\":\"" + escJson(text) + "\"}," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"performedPeriod\":{\"start\":\"" + tglIso + "\",\"end\":\"" + tglIso + "\"}," +
            perfJson +
            "\"note\":[{\"text\":\"" + escJson(text) + "\"}]" +
            "}";
        String id = postFhir("/Procedure", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, "PROC", "61310001", "Procedure", id, truncate(text, 240));
            return 1;
        }
        return 0;
    }

    private int sendCompositionAdime(String noRawat, String loincCode, String loincDisp, String divHtml,
            String idPasien, String nmPasien, String idEnc, String idAuthor, String nmAuthor, String tglIso) {
        if (isTracked(noRawat, "COMP", loincCode) || idAuthor.isEmpty()) return 0;
        String json = "{" +
            "\"resourceType\":\"Composition\"," +
            "\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/" + koneksiDB.IDSATUSEHAT() + "\",\"value\":\"" + escJson(noRawat) + "-GIZI\"}," +
            "\"status\":\"final\"," +
            "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + escJson(loincDisp) + "\"}]}," +
            "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}]," +
            "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + escJson(nmPasien) + "\"}," +
            "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"}," +
            "\"date\":\"" + tglIso + "\"," +
            "\"author\":[{\"reference\":\"Practitioner/" + idAuthor + "\",\"display\":\"" + escJson(nmAuthor) + "\"}]," +
            "\"title\":\"Catatan Asuhan & ADIME Gizi\"," +
            "\"custodian\":{\"reference\":\"Organization/" + koneksiDB.IDSATUSEHAT() + "\"}," +
            "\"section\":[{\"title\":\"ADIME & Asuhan Gizi\",\"text\":{\"status\":\"additional\",\"div\":\"" + escJson(divHtml) + "\"}}]" +
            "}";
        String id = postFhir("/Composition", json);
        if (!id.isEmpty()) {
            saveTrack(noRawat, "COMP", loincCode, "Composition", id, loincDisp);
            return 1;
        }
        return 0;
    }

    private String postFhir(String path, String jsonBody) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity<String> ent = new HttpEntity<>(jsonBody, headers);
            String res = api.getRest().exchange(link + path, HttpMethod.POST, ent, String.class).getBody();
            JsonNode root = mapper.readTree(res);
            JsonNode idNode = root.path("id");
            return (idNode.isMissingNode() || idNode.isNull()) ? "" : idNode.asText();
        } catch (HttpStatusCodeException ex) {
            System.out.println("SATUSEHAT Gizi HTTP Error (" + path + "): " + ex.getStatusCode() + " - " + ex.getResponseBodyAsString());
        } catch (Exception e) {
            System.out.println("SATUSEHAT Gizi Error (" + path + "): " + e.getMessage());
        }
        return "";
    }

    private boolean isTracked(String noRawat, String jenis, String kode) {
        String id = Sequel.cariIsi(
            "select id_resource from satu_sehat_gizi_resource where no_rawat=? and jenis_item=? and kode_item=? and ifnull(id_resource,'')<>'' limit 1",
            noRawat, jenis, kode
        );
        return id != null && !id.trim().isEmpty();
    }

    private void saveTrack(String noRawat, String jenis, String kode, String resType, String idRes, String ringkas) {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "replace into satu_sehat_gizi_resource (no_rawat, jenis_item, kode_item, resource_type, id_resource, nilai_ringkas, tgl_kirim) values (?,?,?,?,?,?,now())")) {
            ps.setString(1, noRawat);
            ps.setString(2, jenis);
            ps.setString(3, kode);
            ps.setString(4, resType);
            ps.setString(5, idRes);
            ps.setString(6, truncate(ringkas, 250));
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif saveTrack Gizi: " + e.getMessage());
        }
    }

    private String resolvePraktisiByKtp(String ktp) {
        if (ktp == null || ktp.trim().isEmpty() || "-".equals(ktp.trim())) return "";
        try {
            String id = cekViaSatuSehat.tampilIDParktisi(ktp.trim());
            return id == null ? "" : id.trim();
        } catch (Exception e) {
            return "";
        }
    }

    // ==================== UTIL ====================

    private String val(int r, int c) {
        Object o = tabMode.getValueAt(r, c);
        return o == null ? "" : o.toString().trim();
    }

    private String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private boolean isMeaningful(String s) {
        if (s == null) return false;
        String t = s.trim();
        return !t.isEmpty() && !"-".equals(t) && !"--".equals(t) && !"0".equals(t)
                && !"tidak ada".equalsIgnoreCase(t) && !"tidak".equalsIgnoreCase(t);
    }

    private Double parseNum(String s) {
        if (s == null) return null;
        String clean = s.trim().replace(",", ".").replaceAll("[^0-9.]", "");
        if (clean.isEmpty()) return null;
        try {
            double v = Double.parseDouble(clean);
            return v > 0 ? v : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String toIso(String dt) {
        if (dt == null) return "";
        String s = dt.trim();
        if (s.matches("^\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}.*")) {
            return s.substring(0, 10) + "T" + s.substring(11, 19) + "+07:00";
        }
        if (s.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            return s + "T08:00:00+07:00";
        }
        return "";
    }

    private String joinNonEmpty(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null && !p.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(sep);
                sb.append(p.trim());
            }
        }
        return sb.toString();
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
