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
 * Kirim Resep Obat (rawat jalan) sebagai FHIR DocumentReference ke SatuSehat.
 * Sumber data: resep_obat (kolomnya dikonfirmasi ulang dari query listing asli
 * DlgResepObat.java baris ~2385 sebelum dipakai di sini) — beda dari 4 sender Composition
 * sebelumnya (Resume Medis/Laporan Tindakan/Anestesi), ini yang PERTAMA berupa DocumentReference
 * di THOR2 dan tidak ada preseden FHIR apapun untuk data resep sebelumnya.
 *
 * Dokumen yang jadi acuan attachment: "Lembar Pemberian Obat" (rptLembarObat.jasper), sama persis
 * dengan dokumen yang sudah dipakai jalur TTE lokal (berkas_tte) di DlgResepObat.java —
 * key file "resepjalan_no_rawat_no_resep.pdf", folder "berkastte/resepjalan" (dikonfirmasi
 * ulang dari kode aslinya, BUKAN "berkastte/resep" seperti dugaan awal di memory).
 * attachment.url dibangun dari pola URL upload yang sama dipakai DlgPassPhrase.java
 * (host/port/hybridweb + "/berkastte/{folder}/{file}") — folder-routing backend PHP belum
 * pernah dikonfirmasi langsung, jadi ini masih asumsi (sama seperti dicatat di memory
 * project_tte_execution_status untuk TTE lokal).
 *
 * Composition.type diganti DocumentReference.type, pakai LOINC 57833-6 "Prescription for
 * medication" — self-selected, BELUM diverifikasi ke $validate atau IG resmi SatuSehat.
 */
public final class SatuSehatKirimResepJalan extends javax.swing.JDialog {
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

    /** Kolom: 0=P, 1=No.Rawat, 2=No.RM, 3=Nama Pasien, 4=No.KTP Pasien, 5=Kode Dokter, 6=Nama Dokter,
     * 7=No.KTP Dokter, 8=ID Encounter, 9=No.Resep, 10=Tgl Perawatan, 11=Jam, 12=ID DocumentReference
     * @param parent
     * @param modal */
    public SatuSehatKirimResepJalan(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(628, 674);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien", "Kode Dokter", "Nama Dokter",
            "No.KTP Dokter", "ID Encounter", "No.Resep", "Tgl Perawatan", "Jam", "ID DocumentReference"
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

        for (i = 0; i < 13; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(20);
            } else if (i == 8 || i == 12) {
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

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Resep Obat Jalan (DocumentReference) Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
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

        jLabel15.setText("Tgl.Perawatan :");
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

    /** Susun payload DocumentReference (Resep Obat Jalan) buat 1 baris tabel. */
    private String buildDocumentReferenceJson(int row, String idpasien, String iddokter, String existingId) {
        String noRawat = tbObat.getValueAt(row, 1).toString();
        String nmPasien = tbObat.getValueAt(row, 3).toString();
        String idEncounter = tbObat.getValueAt(row, 8).toString();
        String nmDokter = tbObat.getValueAt(row, 6).toString();
        String noResep = tbObat.getValueAt(row, 9).toString();
        String tglPerawatan = tbObat.getValueAt(row, 10).toString();
        String jam = tbObat.getValueAt(row, 11).toString();

        String fileName = "resepjalan_" + (noRawat + "_" + noResep).replaceAll("/", "_") + ".pdf";
        String fileUrl = "http://" + koneksiDB.HOSTHYBRIDWEB() + ":" + koneksiDB.PORTWEB() + "/" + koneksiDB.HYBRIDWEB() + "/berkastte/resepjalan/" + fileName;
        String tanggalIso = (tglPerawatan + "T" + jam).replaceAll(" ", "");

        StringBuilder sb = new StringBuilder();
        sb.append("{\"resourceType\":\"DocumentReference\",");
        if (existingId != null && !existingId.equals("")) {
            sb.append("\"id\":\"").append(existingId).append("\",");
        }
        sb.append("\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/prescription/").append(koneksiDB.IDSATUSEHAT()).append("\",\"use\":\"official\",\"value\":\"").append(noResep).append("\"}],");
        sb.append("\"status\":\"current\",");
        sb.append("\"docStatus\":\"final\",");
        sb.append("\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"57833-6\",\"display\":\"Prescription for medication\"}]},");
        sb.append("\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"18776-5\",\"display\":\"Plan of care note\"}]}],");
        sb.append("\"subject\":{\"reference\":\"Patient/").append(idpasien).append("\",\"display\":\"").append(nmPasien).append("\"},");
        sb.append("\"date\":\"").append(tanggalIso).append("+07:00\",");
        sb.append("\"author\":[{\"reference\":\"Practitioner/").append(iddokter).append("\",\"display\":\"").append(nmDokter).append("\"}],");
        sb.append("\"custodian\":{\"reference\":\"Organization/").append(koneksiDB.IDSATUSEHAT()).append("\"},");
        sb.append("\"content\":[{\"attachment\":{\"contentType\":\"application/pdf\",\"url\":\"").append(fileUrl).append("\",\"title\":\"Lembar Pemberian Obat No.Resep ").append(noResep).append("\"}}],");
        sb.append("\"context\":{\"encounter\":[{\"reference\":\"Encounter/").append(idEncounter).append("\"}]}");
        sb.append("}");
        return sb.toString();
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && tbObat.getValueAt(i, 12).toString().equals("")) {
                String noResep = tbObat.getValueAt(i, 9).toString();
                String nmPasien = tbObat.getValueAt(i, 3).toString();
                String ktpPasien = tbObat.getValueAt(i, 4).toString().trim().replaceAll("[^0-9]", "");
                String nmDokter = tbObat.getValueAt(i, 6).toString();
                String ktpDokter = tbObat.getValueAt(i, 7).toString().trim().replaceAll("[^0-9]", "");
                String kdDokter = tbObat.getValueAt(i, 5).toString().trim();
                String idEncounter = tbObat.getValueAt(i, 8).toString().trim();

                // Fallback jika KTP dokter di tabel belum terisi atau bukan 16 digit, cek jika kd_dokter adalah 16 digit NIK
                if (ktpDokter.length() != 16 && kdDokter.replaceAll("[^0-9]", "").length() == 16) {
                    ktpDokter = kdDokter.replaceAll("[^0-9]", "");
                }

                if (idEncounter.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal kirim resep " + noResep + "!\nID Encounter Satu Sehat belum ada. Silakan kirim Encounter terlebih dahulu.");
                    continue;
                }

                if (ktpPasien.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal kirim resep " + noResep + "!\nNo. KTP Pasien (" + nmPasien + ") kosong.");
                    continue;
                }

                if (ktpDokter.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal kirim resep " + noResep + "!\nNo. KTP Dokter (" + nmDokter + ") kosong di data pegawai/dokter.");
                    continue;
                }

                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(ktpDokter);
                    idpasien = cekViaSatuSehat.tampilIDPasien(ktpPasien);

                    if (iddokter == null || iddokter.trim().equals("")) {
                        javax.swing.JOptionPane.showMessageDialog(null, "Gagal kirim resep " + noResep + "!\nID Praktisi Dokter (" + nmDokter + ", KTP: " + ktpDokter + ") tidak ditemukan di SATUSEHAT.\nPastikan NIK dokter valid dan terdaftar di SATUSEHAT Kemkes.");
                        continue;
                    }

                    if (idpasien == null || idpasien.trim().equals("")) {
                        javax.swing.JOptionPane.showMessageDialog(null, "Gagal kirim resep " + noResep + "!\nID Pasien (" + nmPasien + ", KTP: " + ktpPasien + ") tidak ditemukan di SATUSEHAT.\nPastikan NIK pasien valid dan terdaftar di SATUSEHAT Kemkes.");
                        continue;
                    }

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
                            if (Sequel.menyimpantf2("satu_sehat_resep_jalan", "?,?", "No.Resep", 2, new String[]{
                                tbObat.getValueAt(i, 9).toString(), response.asText()
                            }) == true) {
                                tbObat.setValueAt(response.asText(), i, 12);
                                tbObat.setValueAt(false, i, 0);
                            }
                        }
                    } catch (Exception e) {
                        String errMsg = e.getMessage();
                        if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                            errMsg = ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString();
                        }
                        System.out.println("Notifikasi Bridging : " + e + " => " + errMsg);
                        javax.swing.JOptionPane.showMessageDialog(null, "Respon SATUSEHAT Error (Resep " + noResep + "):\n" + errMsg);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : " + e);
                    javax.swing.JOptionPane.showMessageDialog(null, "Terjadi kesalahan saat memproses resep " + noResep + ":\n" + e.getMessage());
                }
            }
        }
    }

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && (!tbObat.getValueAt(i, 12).toString().equals(""))) {
                String noResep = tbObat.getValueAt(i, 9).toString();
                String nmPasien = tbObat.getValueAt(i, 3).toString();
                String ktpPasien = tbObat.getValueAt(i, 4).toString().trim().replaceAll("[^0-9]", "");
                String nmDokter = tbObat.getValueAt(i, 6).toString();
                String ktpDokter = tbObat.getValueAt(i, 7).toString().trim().replaceAll("[^0-9]", "");
                String kdDokter = tbObat.getValueAt(i, 5).toString().trim();
                String idEncounter = tbObat.getValueAt(i, 8).toString().trim();

                // Fallback jika KTP dokter di tabel belum terisi atau bukan 16 digit, cek jika kd_dokter adalah 16 digit NIK
                if (ktpDokter.length() != 16 && kdDokter.replaceAll("[^0-9]", "").length() == 16) {
                    ktpDokter = kdDokter.replaceAll("[^0-9]", "");
                }

                if (idEncounter.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal update resep " + noResep + "!\nID Encounter Satu Sehat belum ada. Silakan kirim Encounter terlebih dahulu.");
                    continue;
                }

                if (ktpPasien.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal update resep " + noResep + "!\nNo. KTP Pasien (" + nmPasien + ") kosong.");
                    continue;
                }

                if (ktpDokter.equals("")) {
                    javax.swing.JOptionPane.showMessageDialog(null, "Gagal update resep " + noResep + "!\nNo. KTP Dokter (" + nmDokter + ") kosong di data pegawai/dokter.");
                    continue;
                }

                try {
                    iddokter = cekViaSatuSehat.tampilIDParktisi(ktpDokter);
                    idpasien = cekViaSatuSehat.tampilIDPasien(ktpPasien);

                    if (iddokter == null || iddokter.trim().equals("")) {
                        javax.swing.JOptionPane.showMessageDialog(null, "Gagal update resep " + noResep + "!\nID Praktisi Dokter (" + nmDokter + ", KTP: " + ktpDokter + ") tidak ditemukan di SATUSEHAT.\nPastikan NIK dokter valid dan terdaftar di SATUSEHAT Kemkes.");
                        continue;
                    }

                    if (idpasien == null || idpasien.trim().equals("")) {
                        javax.swing.JOptionPane.showMessageDialog(null, "Gagal update resep " + noResep + "!\nID Pasien (" + nmPasien + ", KTP: " + ktpPasien + ") tidak ditemukan di SATUSEHAT.\nPastikan NIK pasien valid dan terdaftar di SATUSEHAT Kemkes.");
                        continue;
                    }

                    try {
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                        json = buildDocumentReferenceJson(i, idpasien, iddokter, tbObat.getValueAt(i, 12).toString());
                        System.out.println("URL : " + link + "/DocumentReference/" + tbObat.getValueAt(i, 12).toString());
                        System.out.println("Request JSON : " + json);
                        requestEntity = new HttpEntity(json, headers);
                        json = api.getRest().exchange(link + "/DocumentReference/" + tbObat.getValueAt(i, 12).toString(), HttpMethod.PUT, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : " + json);
                        tbObat.setValueAt(false, i, 0);
                    } catch (Exception e) {
                        String errMsg = e.getMessage();
                        if (e instanceof org.springframework.web.client.HttpStatusCodeException) {
                            errMsg = ((org.springframework.web.client.HttpStatusCodeException) e).getResponseBodyAsString();
                        }
                        System.out.println("Notifikasi Bridging : " + e + " => " + errMsg);
                        javax.swing.JOptionPane.showMessageDialog(null, "Respon SATUSEHAT Error (Resep " + noResep + "):\n" + errMsg);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : " + e);
                    javax.swing.JOptionPane.showMessageDialog(null, "Terjadi kesalahan saat memproses resep " + noResep + ":\n" + e.getMessage());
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
            SatuSehatKirimResepJalan dialog = new SatuSehatKirimResepJalan(new javax.swing.JFrame(), true);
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
                "select min(resep_obat.no_rawat) as no_rawat,min(pasien.no_rkm_medis) as no_rkm_medis,min(pasien.nm_pasien) as nm_pasien,min(pasien.no_ktp) as no_ktp,"+
                "min(resep_obat.kd_dokter) as kd_dokter,min(dokter.nm_dokter) as nm_dokter,ifnull(min(pegawai.no_ktp),'') as ktpdokter,"+
                "min(satu_sehat_encounter.id_encounter) as id_encounter,resep_obat.no_resep,min(resep_obat.tgl_perawatan) as tgl_perawatan,min(resep_obat.jam) as jam,"+
                "ifnull(satu_sehat_resep_jalan.id_documentreference,'') as id_documentreference "+
                "from resep_obat "+
                "inner join reg_periksa on reg_periksa.no_rawat=resep_obat.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join dokter on resep_obat.kd_dokter=dokter.kd_dokter "+
                "left join pegawai on pegawai.nik=dokter.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_resep_jalan on satu_sehat_resep_jalan.no_resep=resep_obat.no_resep "+
                "where resep_obat.tgl_perawatan between ? and ? " +
                (TCari.getText().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                "pasien.nm_pasien like ? or pasien.no_ktp like ? or resep_obat.no_resep like ?) ") +
                "group by resep_obat.no_resep"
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
                        rs.getString("no_resep"), rs.getString("tgl_perawatan"), rs.getString("jam"), rs.getString("id_documentreference")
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
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_resep_jalan());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_resep_jalan());
    }

    public JTable getTable() {
        return tbObat;
    }
}
