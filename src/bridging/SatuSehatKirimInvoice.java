package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Pengiriman Resource FHIR Invoice SatuSehat Kemenkes (Billing RME & Rincian Tagihan)
 * @author RSIA Esto Ebhu
 */
public final class SatuSehatKirimInvoice extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private String link = "", json = "", idpasien = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();

    public SatuSehatKirimInvoice(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(750, 450);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Tgl Registrasi", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien",
            "Total Biaya", "ID Encounter", "ID Invoice"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbInvoice.setModel(tabMode);
        tbInvoice.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbInvoice.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 9; i++) {
            TableColumn column = tbInvoice.getColumnModel().getColumn(i);
            if (i == 0) column.setPreferredWidth(20);
            else if (i == 1) column.setPreferredWidth(120);
            else if (i == 2) column.setPreferredWidth(110);
            else if (i == 3) column.setPreferredWidth(75);
            else if (i == 4) column.setPreferredWidth(160);
            else if (i == 5) column.setPreferredWidth(110);
            else if (i == 6) column.setPreferredWidth(100);
            else if (i == 7) column.setPreferredWidth(180);
            else if (i == 8) column.setPreferredWidth(180);
        }
        tbInvoice.setDefaultRenderer(Object.class, new WarnaTable());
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
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbInvoice = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnKirim = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Invoice (Billing RME) SatuSehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbInvoice.setName("tbInvoice");
        Scroll.setViewportView(tbInvoice);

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
        BtnKirim.setName("BtnKirim");
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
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

        jLabel15.setText("Tgl.Registrasi :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17");
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Kata Kunci :");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(210, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('6');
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
    }// </editor-fold>

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            tampil();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        tampil();
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        tampil();
    }

    private static String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private String cariIdAccount(String noRawat) {
        if (Sequel.cariInteger("select count(*) from information_schema.tables where table_schema=database() and table_name='satu_sehat_jkn_sep'") == 0) {
            return "";
        }
        String idAcct = Sequel.cariIsi("select ifnull(id_account,'') from satu_sehat_jkn_sep where no_rawat=?", noRawat);
        return idAcct == null ? "" : idAcct.trim();
    }

    private long parseTotalLong(String nilai) {
        if (nilai == null || nilai.trim().isEmpty()) return 0L;
        try {
            return Math.round(Double.parseDouble(nilai.trim()));
        } catch (Exception e) {
            return 0L;
        }
    }

    private String buildLineItemsJson(String noRawat) {
        StringBuilder items = new StringBuilder();
        try (PreparedStatement psItem = koneksi.prepareStatement(
                "select ssc.id_chargeitem, max(m.kode_kptl) as kode_kptl, max(m.nama_kptl) as nama_kptl " +
                "from satu_sehat_chargeitem ssc " +
                "left join satu_sehat_mapping_tindakan m on m.kd_jenis_prw=ssc.kd_jenis_prw " +
                "where ssc.no_rawat=? and ssc.id_chargeitem<>'' " +
                "group by ssc.id_chargeitem")) {
            psItem.setString(1, noRawat);
            try (ResultSet rsItem = psItem.executeQuery()) {
                int seq = 0;
                while (rsItem.next()) {
                    String idCi = rsItem.getString("id_chargeitem");
                    if (idCi == null || idCi.trim().isEmpty()) continue;
                    seq++;
                    if (seq > 1) items.append(",");
                    String kptl = rsItem.getString("kode_kptl");
                    String nmKptl = rsItem.getString("nama_kptl");
                    items.append("{\"sequence\":").append(seq);
                    items.append(",\"chargeItemReference\":{\"reference\":\"ChargeItem/").append(escJson(idCi)).append("\"}");
                    if (kptl != null && !kptl.trim().isEmpty()) {
                        items.append(",\"priceComponent\":[{\"type\":\"base\",\"code\":{\"coding\":[{\"system\":\"http://terminology.kemkes.go.id/CodeSystem/kptl\",\"code\":\"")
                             .append(escJson(kptl)).append("\",\"display\":\"")
                             .append(escJson(nmKptl == null || nmKptl.trim().isEmpty() ? kptl : nmKptl))
                             .append("\"}]}}]");
                    }
                    items.append("}");
                }
            }
        } catch (Exception e) {
            System.out.println("Notif lineItem Invoice : " + e);
        }
        return items.toString();
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (int i = 0; i < tbInvoice.getRowCount(); i++) {
            if (tbInvoice.getValueAt(i, 0).toString().equals("true") &&
                !tbInvoice.getValueAt(i, 5).toString().equals("") &&
                !tbInvoice.getValueAt(i, 7).toString().equals("") &&
                tbInvoice.getValueAt(i, 8).toString().equals("")) {
                try {
                    String tglReg = tbInvoice.getValueAt(i, 1).toString();
                    String noRawat = tbInvoice.getValueAt(i, 2).toString();
                    String nmPasien = tbInvoice.getValueAt(i, 4).toString();
                    long totalBiaya = parseTotalLong(tbInvoice.getValueAt(i, 6).toString());

                    idpasien = cekViaSatuSehat.tampilIDPasien(tbInvoice.getValueAt(i, 5).toString());
                    if (idpasien == null || idpasien.isEmpty()) continue;

                    String idAccount = cariIdAccount(noRawat);
                    String dateUtc = fungsi.IsoTime.toUtc(tglReg);
                    String lineItems = buildLineItemsJson(noRawat);

                    headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    StringBuilder sb = new StringBuilder();
                    sb.append("{");
                    sb.append("\"resourceType\":\"Invoice\",");
                    sb.append("\"status\":\"issued\",");
                    if (!koneksiDB.IDSATUSEHAT().trim().isEmpty()) {
                        sb.append("\"issuer\":{\"reference\":\"Organization/").append(escJson(koneksiDB.IDSATUSEHAT().trim())).append("\"},");
                    }
                    sb.append("\"subject\":{\"reference\":\"Patient/").append(escJson(idpasien)).append("\",\"display\":\"").append(escJson(nmPasien)).append("\"},");
                    if (!dateUtc.isEmpty()) {
                        sb.append("\"date\":\"").append(dateUtc).append("\",");
                    }
                    if (!idAccount.isEmpty()) {
                        sb.append("\"account\":{\"reference\":\"Account/").append(escJson(idAccount)).append("\"},");
                    }
                    if (!lineItems.isEmpty()) {
                        sb.append("\"lineItem\":[").append(lineItems).append("],");
                    }
                    sb.append("\"totalNet\":{\"value\":").append(totalBiaya).append(",\"currency\":\"IDR\"}");
                    sb.append("}");

                    json = sb.toString();
                    requestEntity = new HttpEntity(json, headers);
                    json = api.getRest().exchange(link + "/Invoice", HttpMethod.POST, requestEntity, String.class).getBody();
                    root = mapper.readTree(json);
                    response = root.path("id");
                    if (!response.asText().equals("")) {
                        if (Sequel.menyimpantf2("satu_sehat_invoice", "?,?", "Invoice SatuSehat", 2, new String[]{
                            noRawat, response.asText()
                        }) == true) {
                            tbInvoice.setValueAt(response.asText(), i, 8);
                            tbInvoice.setValueAt(false, i, 0);
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi Bridging Invoice : " + e);
                }
            }
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.tgl_registrasi, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, pasien.nm_pasien, " +
                "pasien.no_ktp, sum(rawat_jl_dr.biaya_rawat) as total, " +
                "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                "ifnull(satu_sehat_invoice.id_invoice,'') as id_invoice " +
                "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                "inner join rawat_jl_dr on rawat_jl_dr.no_rawat=reg_periksa.no_rawat " +
                "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                "left join satu_sehat_invoice on satu_sehat_invoice.no_rawat=reg_periksa.no_rawat " +
                "where reg_periksa.tgl_registrasi between ? and ? " +
                (TCari.getText().trim().equals("") ? "" : "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ? or pasien.no_ktp like ?) ") +
                "group by reg_periksa.no_rawat order by reg_periksa.tgl_registrasi limit 100"
            );
            try {
                ps.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
                ps.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
                if (!TCari.getText().trim().equals("")) {
                    ps.setString(3, "%" + TCari.getText().trim() + "%");
                    ps.setString(4, "%" + TCari.getText().trim() + "%");
                    ps.setString(5, "%" + TCari.getText().trim() + "%");
                    ps.setString(6, "%" + TCari.getText().trim() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false, rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif : " + e);
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notif : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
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
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private widget.Table tbInvoice;
}
