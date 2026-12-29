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
 * Kirim Resep Obat Pulang sebagai FHIR DocumentReference ke SatuSehat.
 * Sumber data: resep_pulang (satu baris per item obat, dikonfirmasi dari query listing asli
 * DlgResepPulang.java baris ~1001) — tidak seperti resep_obat, tabel ini TIDAK punya kolom
 * kd_dokter sama sekali (dicek: nol hit "kd_dokter"/"nm_dokter" di seluruh file). Jadi dokter
 * penanda tangan diambil dari dpjp_ranap (pola sama dengan default DPJP di SatuSehatKirimTTE.java
 * — bisa ada >1 DPJP per no_rawat termasuk DPJP susulan, limit 1 hanya ambil salah satu bukan
 * yang paling current). Satu dokumen (DocumentReference) per no_rawat, sama seperti key yang
 * sudah dipakai jalur TTE lokal untuk resep pulang (resep_pulang tidak dipecah per tanggal/jam
 * di level dokumen, cuma 1 lembar resep pulang per pemulangan).
 *
 * Dokumen acuan attachment: "Aturan Pakai Obat" (rptItemResepPulang.jasper Model 1), sama
 * dengan yang dipakai TTE lokal — key file "resepulang_no_rawat.pdf", folder
 * "berkastte/resepulang" (dikonfirmasi dari kode asli). attachment.url masih asumsi pola URL
 * upload backend PHP, sama seperti Resep Jalan — lihat catatan SatuSehatKirimResepJalan.java.
 *
 * DocumentReference.type pakai LOINC 57833-6 "Prescription for medication" (sama dengan Resep
 * Jalan) — self-selected, BELUM diverifikasi ke $validate atau IG resmi SatuSehat.
 */
public final class SatuSehatKirimResepPulang extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "", json = "", idpasien = "", iddokter = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();

    /** Kolom: 0=P, 1=No.Rawat, 2=No.RM, 3=Nama Pasien, 4=No.KTP Pasien, 5=Kode DPJP, 6=Nama DPJP,
     * 7=No.KTP DPJP, 8=ID Encounter, 9=Tanggal, 10=ID DocumentReference
     * @param parent
     * @param modal */
    public SatuSehatKirimResepPulang(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(628, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien", "Kode DPJP", "Nama DPJP",
            "No.KTP DPJP", "ID Encounter", "Tanggal", "ID DocumentReference"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            @Override
            public Class getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : String.class;
            }
        };
        tbObat.setModel(tabMode);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 11; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(20);
            } else if (i == 8 || i == 10) {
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

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Resep Obat Pulang (DocumentReference) Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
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

    /** Susun payload DocumentReference (Resep Obat Pulang) buat 1 baris tabel. */
    private String buildDocumentReferenceJson(int row, String idpasien, String iddokter, String existingId) {
        String noRawat = tbObat.getValueAt(row, 1).toString();
        String nmPasien = tbObat.getValueAt(row, 3).toString();
        String idEncounter = tbObat.getValueAt(row, 8).toString();
        String nmDpjp = tbObat.getValueAt(row, 6).toString();
        String tanggal = tbObat.getValueAt(row, 9).toString();

        String fileName = "resepulang_" + noRawat.replaceAll("/", "_") + ".pdf";
        String fileUrl = "http://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() + "/berkastte/resepulang/" + fileName;

        StringBuilder sb = new StringBuilder();
        sb.append("{\"resourceType\":\"DocumentReference\",");
        if (existingId != null && !existingId.equals("")) {
            sb.append("\"id\":\"").append(existingId).append("\",");
        }
        sb.append("\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/documentreference/").append(koneksiDB.IDSATUSEHAT()).append("\",\"value\":\"").append(noRawat.replaceAll("/", "")).append("\"}],");
        sb.append("\"status\":\"current\",");
        sb.append("\"docStatus\":\"final\",");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"57833-6\",\"display\":\"Prescription for medication\"}]},");
        sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]}],");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(idpasien).append("\",\"display\":\"").append(nmPasien).append("\"},");
        sb.append("\"date\":\"").append(tanggal.replaceAll(" ", "T")).append("+07:00\",");
        sb.append("\"author\":[{\"reference\":\"Practitioner/").append(iddokter).append("\",\"display\":\"").append(nmDpjp).append("\"}],");
        sb.append("\"custodian\":{\"reference\":\"Organization/").append(koneksiDB.IDSATUSEHAT()).append("\"},");
        sb.append("\"content\":[{\"attachment\":{\"contentType\":\"application/pdf\",\"url\":\"").append(fileUrl).append("\",\"title\":\"Resep Pulang no.rawat ").append(noRawat).append("\"}}],");
        sb.append("\"context\":{\"encounter\":[{\"reference\":\"Encounter/").append(idEncounter).append("\"}]}");
        sb.append("}");
        return sb.toString();
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && (!tbObat.getValueAt(i, 7).toString().equals("")) && (!tbObat.getValueAt(i, 8).toString().equals("")) && tbObat.getValueAt(i, 10).toString().equals("")) {
                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 7).toString());
                    idpasien = cekViaSatuSehat.resolvePatientIHS(tbObat.getValueAt(i, 1).toString(), tbObat.getValueAt(i, 2).toString(), tbObat.getValueAt(i, 4).toString(), tbObat.getValueAt(i, 3).toString()); if (idpasien == null || idpasien.trim().isEmpty()) continue;
                    try {
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                        json = buildDocumentReferenceJson(i, idpasien, iddokter, null);
                        System.out.println("URL : " + link + "/DocumentReference");
                        System.out.println("Request JSON : " + json);
                        requestEntity = new HttpEntity(json, headers);
                        json = api.getRest().exchange(link + "/DocumentReference", HttpMethod.POST, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : " + json);
                        root = mapper.readTree(json);
                        response = root.path("id");
                        if (!response.asText().equals("")) {
                            if (Sequel.menyimpantf2("satu_sehat_resep_pulang", "?,?", "No.Rawat", 2, new String[]{
                                tbObat.getValueAt(i, 1).toString(), response.asText()
                            }) == true) {
                                tbObat.setValueAt(response.asText(), i, 10);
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
            if (tbObat.getValueAt(i, 0).toString().equals("true") && (!tbObat.getValueAt(i, 7).toString().equals("")) && (!tbObat.getValueAt(i, 8).toString().equals("")) && (!tbObat.getValueAt(i, 10).toString().equals(""))) {
                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 7).toString());
                    idpasien = cekViaSatuSehat.resolvePatientIHS(tbObat.getValueAt(i, 1).toString(), tbObat.getValueAt(i, 2).toString(), tbObat.getValueAt(i, 4).toString(), tbObat.getValueAt(i, 3).toString()); if (idpasien == null || idpasien.trim().isEmpty()) continue;
                    try {
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                        json = buildDocumentReferenceJson(i, idpasien, iddokter, tbObat.getValueAt(i, 10).toString());
                        System.out.println("URL : " + link + "/DocumentReference/" + tbObat.getValueAt(i, 10).toString());
                        System.out.println("Request JSON : " + json);
                        requestEntity = new HttpEntity(json, headers);
                        json = api.getRest().exchange(link + "/DocumentReference/" + tbObat.getValueAt(i, 10).toString(), HttpMethod.PUT, requestEntity, String.class).getBody();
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
            SatuSehatKirimResepPulang dialog = new SatuSehatKirimResepPulang(new javax.swing.JFrame(), true);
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
                "select min(reg_periksa.no_rawat) as no_rawat,min(pasien.no_rkm_medis) as no_rkm_medis,min(pasien.nm_pasien) as nm_pasien,min(pasien.no_ktp) as no_ktp,"+
                "ifnull(min((select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=resep_pulang.no_rawat limit 1)),'') as kd_dokter,"+
                "ifnull(min(dokter.nm_dokter),'') as nm_dokter,ifnull(min(pegawai.no_ktp),'') as ktpdokter,"+
                "min(satu_sehat_encounter.id_encounter) as id_encounter,min(resep_pulang.tanggal) as tanggal,"+
                "ifnull(satu_sehat_resep_pulang.id_documentreference,'') as id_documentreference "+
                "from resep_pulang "+
                "inner join reg_periksa on reg_periksa.no_rawat=resep_pulang.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "left join dokter on dokter.kd_dokter=(select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=resep_pulang.no_rawat limit 1) "+
                "left join pegawai on pegawai.nik=dokter.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_resep_pulang on satu_sehat_resep_pulang.no_rawat=resep_pulang.no_rawat "+
                "where resep_pulang.dosis<>'' and resep_pulang.tanggal between ? and ? " +
                (TCari.getText().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                "pasien.nm_pasien like ? or pasien.no_ktp like ? or dokter.nm_dokter like ?) ") +
                "group by resep_pulang.no_rawat"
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
                        rs.getString("tanggal"), rs.getString("id_documentreference")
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
