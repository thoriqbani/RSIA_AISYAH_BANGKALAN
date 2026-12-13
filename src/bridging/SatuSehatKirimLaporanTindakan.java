/*
  by Mas Elkhanza
 */

package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import java.awt.Dimension;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import java.awt.Cursor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.event.DocumentEvent;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Kirim Laporan Tindakan (medis, surgical maupun non-surgical) sebagai FHIR Composition
 * ke SatuSehat. Sumber data: laporan_tindakan (tabel yang sama dipakai RMLaporanTindakan.java —
 * kolomnya sudah dikonfirmasi ulang dari query aslinya sebelum dipakai di sini).
 *
 * Tidak ada template dari fork MULYO buat jenis dokumen ini (sudah dicek ke 6 fork, nihil) —
 * struktur section & kode LOINC di bawah disusun sendiri dengan pola yang sama persis dengan
 * SatuSehatKirimResumeMedisRajal/Ranap.java (yang templatenya terbukti dari rsudpmpk2026-main),
 * bukan hasil porting. Jadi tingkat keyakinannya lebih rendah dari Resume Medis/SPRI — WAJIB
 * dicek ke $validate sebelum produksi. Lihat memory project_tte_satusehat_official_spec untuk
 * daftar lengkap asumsi yang belum terverifikasi di seluruh modul TTE SatuSehat ini.
 *
 * Composition.type pakai LOINC 28570-0 "Procedure note" (bukan 18842-5/34133-9 yang dipakai
 * Resume Medis) karena ini laporan tindakan/prosedur, bukan resume perawatan.
 */
public final class SatuSehatKirimLaporanTindakan extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps, ps2;
    private ResultSet rs, rs2;
    private int i = 0;
    private String link = "", json = "", idpasien = "", iddokter = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();

    /** Kolom: 0=P, 1=No.Rawat, 2=No.RM, 3=Nama Pasien, 4=No.KTP Pasien, 5=Kode Dokter, 6=Nama Dokter,
     * 7=No.KTP Dokter, 8=ID Encounter, 9=Tanggal, 10=Diagnosa Pra Tindakan, 11=Diagnosa Pasca Tindakan,
     * 12=Tindakan Medik, 13=Uraian, 14=Hasil, 15=Kesimpulan, 16=ID Composition
     * @param parent
     * @param modal */
    public SatuSehatKirimLaporanTindakan(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(628, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien", "Kode Dokter", "Nama Dokter",
            "No.KTP Dokter", "ID Encounter", "Tanggal", "Diagnosa Pra Tindakan", "Diagnosa Pasca Tindakan",
            "Tindakan Medik", "Uraian", "Hasil", "Kesimpulan", "ID Composition"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            Class[] types = new Class[]{
                Boolean.class, String.class, String.class, String.class, String.class, String.class, String.class,
                String.class, String.class, String.class, String.class, String.class, String.class, String.class,
                String.class, String.class, String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 17; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(20);
            } else if (i == 8 || i == 16) {
                column.setPreferredWidth(220);
            } else {
                column.setPreferredWidth(110);
            }
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());

        TCari.setDocument(new batasInput((byte) 100).getKata(TCari));

        if (koneksiDB.CARICEPAT().equals("aktif")) {
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }
                @Override
                public void removeUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }
                @Override
                public void changedUpdate(DocumentEvent e) {
                    if (TCari.getText().length() > 2) {
                        tampil();
                    }
                }
            });
        }

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : " + e);
        }
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {

        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnKirim = new widget.Button();
        BtnUpdate = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1");

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setName("ppPilihSemua");
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihSemua.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihSemuaActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setName("ppBersihkan");
        ppBersihkan.setPreferredSize(new java.awt.Dimension(150, 26));
        ppBersihkan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppBersihkanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Laporan Tindakan (Composition) Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll");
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
        BtnAll.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnAllActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnAll);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnUpdate.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/edit_f2.png")));
        BtnUpdate.setMnemonic('U');
        BtnUpdate.setText("Update");
        BtnUpdate.setToolTipText("Alt+U");
        BtnUpdate.setName("BtnUpdate");
        BtnUpdate.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnUpdate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnUpdateActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnUpdate);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tanggal :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"13-03-2024"}));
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

        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"13-03-2024"}));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(210, 23));
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6');
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }

    private String esc(String s) {
        return s.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;")
                .replaceAll("(\r\n|\r|\n|\n\r)", "<br>").replaceAll("\t", " ").replaceAll("\"", "'");
    }

    /** Susun payload Composition (Laporan Tindakan) buat 1 baris tabel. */
    private String buildCompositionJson(int row, String idpasien, String iddokter, String existingId) {
        String noRawat = tbObat.getValueAt(row, 1).toString();
        String nmPasien = tbObat.getValueAt(row, 3).toString();
        String idEncounter = tbObat.getValueAt(row, 8).toString();
        String tanggal = tbObat.getValueAt(row, 9).toString();
        String nmDokter = tbObat.getValueAt(row, 6).toString();
        String diagnosaPra = esc(tbObat.getValueAt(row, 10).toString());
        String diagnosaPasca = esc(tbObat.getValueAt(row, 11).toString());
        String tindakanMedik = esc(tbObat.getValueAt(row, 12).toString());
        String uraian = esc(tbObat.getValueAt(row, 13).toString());
        String hasil = esc(tbObat.getValueAt(row, 14).toString());
        String kesimpulan = esc(tbObat.getValueAt(row, 15).toString());

        StringBuilder procedureEntries = new StringBuilder();
        try {
            ps2 = koneksi.prepareStatement("select id_procedure from satu_sehat_procedure where no_rawat=? and id_procedure is not null and id_procedure<>''");
            ps2.setString(1, noRawat);
            rs2 = ps2.executeQuery();
            while (rs2.next()) {
                if (procedureEntries.length() > 0) procedureEntries.append(",");
                procedureEntries.append("{\"reference\":\"Procedure/").append(rs2.getString("id_procedure")).append("\"}");
            }
            rs2.close(); ps2.close();
        } catch (Exception e) { System.out.println("Notif Procedure ref: " + e); }

        StringBuilder sb = new StringBuilder();
        sb.append("{\"resourceType\":\"Composition\",");
        if (existingId != null && !existingId.equals("")) {
            sb.append("\"id\":\"").append(existingId).append("\",");
        }
        sb.append("\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/").append(koneksiDB.IDSATUSEHAT()).append("\",\"value\":\"").append((noRawat + "." + tanggal).replaceAll("[/ :]", "")).append("\"},");
        sb.append("\"status\":\"final\",");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"28570-0\",\"display\":\"Procedure note\"}]},");
        sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(idpasien).append("\",\"display\":\"").append(nmPasien).append("\"},");
        sb.append("\"encounter\":{\"reference\":\"Encounter/").append(idEncounter).append("\",\"display\":\"Laporan tindakan ").append(nmPasien).append(" pada tanggal ").append(tanggal).append(" nomor kunjungan ").append(noRawat).append("\"},");
        
        java.util.Date now = new java.util.Date(System.currentTimeMillis() - 15000);
        java.util.Date tglPakai = null;
        if (tanggal != null && !tanggal.trim().isEmpty()) {
            try {
                tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tanggal.split("\\.")[0].trim());
            } catch (Exception e1) {
                try {
                    tglPakai = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(tanggal.trim());
                } catch (Exception ignored) {}
            }
        }
        if (tglPakai == null || tglPakai.after(now)) {
            tglPakai = now;
        }
        java.text.SimpleDateFormat sdfTindakan = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
        sdfTindakan.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Jakarta"));
        String tglIso = sdfTindakan.format(tglPakai);

        sb.append("\"date\":\"").append(tglIso).append("\",");
        sb.append("\"author\":[{\"reference\":\"Practitioner/").append(iddokter).append("\",\"display\":\"").append(nmDokter).append("\"}],");
        sb.append("\"title\":\"Laporan Tindakan Medis\",");
        sb.append("\"custodian\":{\"reference\":\"Organization/").append(koneksiDB.IDSATUSEHAT()).append("\"},");
        if (procedureEntries.length() > 0) {
            sb.append("\"event\":[{\"detail\":[").append(procedureEntries).append("]}],");
        }
        sb.append("\"section\":[");

        sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10219-4\",\"display\":\"Preoperative Diagnosis\"}]},");
        sb.append("\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(diagnosaPra.equals("") ? "-" : diagnosaPra).append("</div>\"}},");

        sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10218-6\",\"display\":\"Postoperative Diagnosis\"}]},");
        sb.append("\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(diagnosaPasca.equals("") ? "-" : diagnosaPasca).append("</div>\"}},");

        sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"10223-6\",\"display\":\"Surgical procedure Narrative\"}]},");
        sb.append("\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">Tindakan Medik: ").append(tindakanMedik.equals("") ? "-" : tindakanMedik).append("<br>Uraian: ").append(uraian.equals("") ? "-" : uraian).append("</div>\"}");
        if (procedureEntries.length() > 0) {
            sb.append(",\"entry\":[").append(procedureEntries).append("]");
        }
        sb.append("},");

        sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"59776-5\",\"display\":\"Procedure Findings\"}]},");
        sb.append("\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(hasil.equals("") ? "-" : hasil).append("</div>\"}},");

        sb.append("{\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"51848-0\",\"display\":\"Assessment\"}]},");
        sb.append("\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">").append(kesimpulan.equals("") ? "-" : kesimpulan).append("</div>\"}}");

        sb.append("]}");
        return sb.toString();
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && (!tbObat.getValueAt(i, 4).toString().equals("")) && (!tbObat.getValueAt(i, 7).toString().equals("")) && (!tbObat.getValueAt(i, 8).toString().equals("")) && tbObat.getValueAt(i, 16).toString().equals("")) {
                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 7).toString());
                    idpasien = cekViaSatuSehat.tampilIDPasien(tbObat.getValueAt(i, 4).toString());
                    try {
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                        json = buildCompositionJson(i, idpasien, iddokter, null);
                        System.out.println("URL : " + link + "/Composition");
                        System.out.println("Request JSON : " + json);
                        requestEntity = new HttpEntity(json, headers);
                        json = api.getRest().exchange(link + "/Composition", HttpMethod.POST, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : " + json);
                        root = mapper.readTree(json);
                        response = root.path("id");
                        if (!response.asText().equals("")) {
                            if (Sequel.menyimpantf2("satu_sehat_laporan_tindakan", "?,?,?", "No.Rawat", 3, new String[]{
                                tbObat.getValueAt(i, 1).toString(), tbObat.getValueAt(i, 9).toString(), response.asText()
                            }) == true) {
                                tbObat.setValueAt(response.asText(), i, 16);
                                tbObat.setValueAt(false, i, 0);
                            }
                        }
                    } catch (Exception e) {
                        System.out.println("Notifikasi Bridging : " + e);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : " + e);
                }
            }
        }
    }

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && (!tbObat.getValueAt(i, 4).toString().equals("")) && (!tbObat.getValueAt(i, 7).toString().equals("")) && (!tbObat.getValueAt(i, 8).toString().equals("")) && (!tbObat.getValueAt(i, 16).toString().equals(""))) {
                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 7).toString());
                    idpasien = cekViaSatuSehat.tampilIDPasien(tbObat.getValueAt(i, 4).toString());
                    try {
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                        json = buildCompositionJson(i, idpasien, iddokter, tbObat.getValueAt(i, 16).toString());
                        System.out.println("URL : " + link + "/Composition/" + tbObat.getValueAt(i, 16).toString());
                        System.out.println("Request JSON : " + json);
                        requestEntity = new HttpEntity(json, headers);
                        json = api.getRest().exchange(link + "/Composition/" + tbObat.getValueAt(i, 16).toString(), HttpMethod.PUT, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : " + json);
                        tbObat.setValueAt(false, i, 0);
                    } catch (Exception e) {
                        System.out.println("Notifikasi Bridging : " + e);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : " + e);
                }
            }
        }
    }

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(true, i, 0);
        }
    }

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(false, i, 0);
        }
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        tampil();
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimLaporanTindakan dialog = new SatuSehatKirimLaporanTindakan(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnUpdate;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel15;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbObat;

    private void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,pasien.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,laporan_tindakan.kd_dokter,dokter.nm_dokter,pegawai.no_ktp as ktpdokter,"+
                "coalesce(nullif(satu_sehat_encounter.id_encounter,''), (select s2.id_encounter from satu_sehat_encounter s2 join reg_periksa r2 on r2.no_rawat=s2.no_rawat where r2.no_rkm_medis=reg_periksa.no_rkm_medis and s2.id_encounter is not null and s2.id_encounter <> '' order by abs(datediff(r2.tgl_registrasi, reg_periksa.tgl_registrasi)) asc, r2.tgl_registrasi desc limit 1), '') as id_encounter,"+
                "laporan_tindakan.tanggal,laporan_tindakan.diagnosa_pra_tindakan,laporan_tindakan.diagnosa_pasca_tindakan,"+
                "laporan_tindakan.tindakan_medik,laporan_tindakan.uraian,laporan_tindakan.hasil,laporan_tindakan.kesimpulan,"+
                "ifnull(satu_sehat_laporan_tindakan.id_composition,'') as id_composition "+
                "from laporan_tindakan "+
                "inner join reg_periksa on reg_periksa.no_rawat=laporan_tindakan.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join dokter on laporan_tindakan.kd_dokter=dokter.kd_dokter "+
                "inner join pegawai on pegawai.nik=dokter.kd_dokter "+
                "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_laporan_tindakan on satu_sehat_laporan_tindakan.no_rawat=laporan_tindakan.no_rawat and satu_sehat_laporan_tindakan.tanggal=laporan_tindakan.tanggal "+
                "where laporan_tindakan.tanggal between ? and ? " +
                (TCari.getText().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                "pasien.nm_pasien like ? or pasien.no_ktp like ? or dokter.nm_dokter like ?)")
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().equals("")) {
                    ps.setString(3, "%" + TCari.getText() + "%");
                    ps.setString(4, "%" + TCari.getText() + "%");
                    ps.setString(5, "%" + TCari.getText() + "%");
                    ps.setString(6, "%" + TCari.getText() + "%");
                    ps.setString(7, "%" + TCari.getText() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false, rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"), rs.getString("no_ktp"),
                        rs.getString("kd_dokter"), rs.getString("nm_dokter"), rs.getString("ktpdokter"), rs.getString("id_encounter"),
                        rs.getString("tanggal"), rs.getString("diagnosa_pra_tindakan"), rs.getString("diagnosa_pasca_tindakan"),
                        rs.getString("tindakan_medik"), rs.getString("uraian"), rs.getString("hasil"), rs.getString("kesimpulan"),
                        rs.getString("id_composition")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif : " + e);
            } finally {
                if (rs != null) {
                    rs.close();
                }
                if (ps != null) {
                    ps.close();
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_condition());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_condition());
    }

    public JTable getTable() {
        return tbObat;
    }
}
