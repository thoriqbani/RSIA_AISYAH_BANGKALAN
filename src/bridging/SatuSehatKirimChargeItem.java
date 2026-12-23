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
 * Pengiriman Resource FHIR ChargeItem SatuSehat Kemenkes
 * Supporting 4 Sources: rawat_jl_dr, rawat_inap_dr, rawat_jl_pr, rawat_inap_pr
 * @author dr. Salim Mulyana / RSIA Esto Ebhu
 */
public final class SatuSehatKirimChargeItem extends javax.swing.JDialog {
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

    public SatuSehatKirimChargeItem(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(850, 480);

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "Source", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien", "ID Encounter",
            "Kode Tindakan", "Nama Tindakan", "Kode KPTL", "Nama KPTL", "Tarif", "ID ChargeItem"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbChargeItem.setModel(tabMode);
        tbChargeItem.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbChargeItem.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 13; i++) {
            TableColumn column = tbChargeItem.getColumnModel().getColumn(i);
            if (i == 0) column.setPreferredWidth(20);
            else if (i == 1) column.setPreferredWidth(95);
            else if (i == 2) column.setPreferredWidth(105);
            else if (i == 3) column.setPreferredWidth(70);
            else if (i == 4) column.setPreferredWidth(140);
            else if (i == 5) column.setPreferredWidth(110);
            else if (i == 6) column.setPreferredWidth(180);
            else if (i == 7) column.setPreferredWidth(85);
            else if (i == 8) column.setPreferredWidth(180);
            else if (i == 9) column.setPreferredWidth(90);
            else if (i == 10) column.setPreferredWidth(200);
            else if (i == 11) column.setPreferredWidth(90);
            else if (i == 12) column.setPreferredWidth(180);
        }
        tbChargeItem.setDefaultRenderer(Object.class, new WarnaTable());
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
        tbChargeItem = new widget.Table();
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

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data ChargeItem (Biaya Tindakan KPTL Multi-Source) SatuSehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbChargeItem.setName("tbChargeItem");
        Scroll.setViewportView(tbChargeItem);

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

    private String cariOccUtc(String noRawat) {
        String tglJam = Sequel.cariIsi("select concat(tgl_registrasi,' ',jam_reg) from reg_periksa where no_rawat=?", noRawat);
        return fungsi.IsoTime.toUtc(tglJam);
    }

    private long parseTarifLong(String tarif) {
        if (tarif == null || tarif.trim().isEmpty()) return 0L;
        try {
            return Math.round(Double.parseDouble(tarif.trim()));
        } catch (Exception e) {
            return 0L;
        }
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        for (int i = 0; i < tbChargeItem.getRowCount(); i++) {
            if (tbChargeItem.getValueAt(i, 0).toString().equals("true") &&
                !tbChargeItem.getValueAt(i, 5).toString().equals("") &&
                !tbChargeItem.getValueAt(i, 6).toString().equals("") &&
                tbChargeItem.getValueAt(i, 12).toString().equals("")) {
                try {
                    String noRawat = tbChargeItem.getValueAt(i, 2).toString();
                    String nmPasien = tbChargeItem.getValueAt(i, 4).toString();
                    String idEncounter = tbChargeItem.getValueAt(i, 6).toString();
                    String kdTindakan = tbChargeItem.getValueAt(i, 7).toString();
                    String kodeKptl = tbChargeItem.getValueAt(i, 9).toString();
                    String namaKptl = tbChargeItem.getValueAt(i, 10).toString();
                    long tarif = parseTarifLong(tbChargeItem.getValueAt(i, 11).toString());

                    idpasien = cekViaSatuSehat.tampilIDPasien(tbChargeItem.getValueAt(i, 5).toString());
                    if (idpasien == null || idpasien.isEmpty()) continue;

                    String idAccount = cariIdAccount(noRawat);
                    String occUtc = cariOccUtc(noRawat);

                    headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    StringBuilder sb = new StringBuilder();
                    sb.append("{");
                    sb.append("\"resourceType\":\"ChargeItem\",");
                    sb.append("\"status\":\"billable\",");
                    sb.append("\"code\":{\"coding\":[{");
                    sb.append("\"system\":\"http://terminology.kemkes.go.id/CodeSystem/kptl\",");
                    sb.append("\"code\":\"").append(escJson(kodeKptl)).append("\",");
                    sb.append("\"display\":\"").append(escJson(namaKptl)).append("\"");
                    sb.append("}]},");
                    sb.append("\"subject\":{\"reference\":\"Patient/").append(escJson(idpasien)).append("\",\"display\":\"").append(escJson(nmPasien)).append("\"},");
                    sb.append("\"context\":{\"reference\":\"Encounter/").append(escJson(idEncounter)).append("\"},");
                    if (!occUtc.isEmpty()) {
                        sb.append("\"occurrencePeriod\":{\"start\":\"").append(occUtc).append("\",\"end\":\"").append(occUtc).append("\"},");
                    }
                    String nikDokter = Sequel.cariIsi(
                        "select pegawai.no_ktp from reg_periksa inner join dokter on reg_periksa.kd_dokter=dokter.kd_dokter " +
                        "inner join pegawai on dokter.kd_dokter=pegawai.nik where reg_periksa.no_rawat=?", noRawat);
                    if (nikDokter != null && !nikDokter.trim().isEmpty()) {
                        String idPraktisi = cekViaSatuSehat.tampilIDParktisi(nikDokter.trim());
                        if (idPraktisi != null && !idPraktisi.trim().isEmpty()) {
                            sb.append("\"performer\":[{\"actor\":{\"reference\":\"Practitioner/").append(escJson(idPraktisi.trim())).append("\"}}],");
                        }
                    }
                    sb.append("\"quantity\":{\"value\":1}");
                    if (!idAccount.isEmpty()) {
                        sb.append(",\"account\":[{\"reference\":\"Account/").append(escJson(idAccount)).append("\"}]");
                    }
                    if (tarif > 0) {
                        sb.append(",\"extension\":[");
                        sb.append("{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/unitPrice\",\"valueMoney\":{\"value\":").append(tarif).append(",\"currency\":\"IDR\"}},");
                        sb.append("{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/totalPrice\",\"valueMoney\":{\"value\":").append(tarif).append(",\"currency\":\"IDR\"}}");
                        sb.append("]");
                    }
                    sb.append("}");

                    json = sb.toString();
                    requestEntity = new HttpEntity(json, headers);
                    json = api.getRest().exchange(link + "/ChargeItem", HttpMethod.POST, requestEntity, String.class).getBody();
                    root = mapper.readTree(json);
                    response = root.path("id");
                    if (!response.asText().equals("")) {
                        if (Sequel.menyimpantf2("satu_sehat_chargeitem", "?,?,?", "ChargeItem SatuSehat", 3, new String[]{
                            noRawat, kdTindakan, response.asText()
                        }) == true) {
                            tbChargeItem.setValueAt(response.asText(), i, 12);
                            tbChargeItem.setValueAt(false, i, 0);
                        }
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi Bridging ChargeItem : " + e);
                }
            }
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        String filter = TCari.getText().trim();
        boolean hasFilter = !filter.equals("");
        String filterSql = hasFilter ?
            "and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ? or t.kd_jenis_prw like ? or jp.nm_perawatan like ?) "
            : "";

        runQuery("rawat_jl_dr", "jns_perawatan", tgl1, tgl2, filter, hasFilter, filterSql);
        runQuery("rawat_inap_dr", "jns_perawatan_inap", tgl1, tgl2, filter, hasFilter, filterSql);
        runQuery("rawat_jl_pr", "jns_perawatan", tgl1, tgl2, filter, hasFilter, filterSql);
        runQuery("rawat_inap_pr", "jns_perawatan_inap", tgl1, tgl2, filter, hasFilter, filterSql);

        LCount.setText("" + tabMode.getRowCount());
    }

    private void runQuery(String source, String jnsTbl, String tgl1, String tgl2, String filter, boolean hasFilter, String filterSql) {
        String sumber = source.contains("inap") ? "Ranap" : "Ralan";
        String sql =
            "select '" + source + "' as src, reg_periksa.no_rawat, reg_periksa.no_rkm_medis, " +
            "pasien.nm_pasien, pasien.no_ktp as ktppasien, " +
            "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
            "t.kd_jenis_prw, jp.nm_perawatan, " +
            "satu_sehat_mapping_tindakan.kode_kptl, satu_sehat_mapping_tindakan.nama_kptl, " +
            "t.biaya_rawat, " +
            "ifnull(satu_sehat_chargeitem.id_chargeitem,'') as id_chargeitem " +
            "from " + source + " t " +
            "inner join reg_periksa on reg_periksa.no_rawat=t.no_rawat " +
            "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
            "inner join " + jnsTbl + " jp on jp.kd_jenis_prw=t.kd_jenis_prw " +
            "inner join satu_sehat_mapping_tindakan on satu_sehat_mapping_tindakan.kd_jenis_prw=t.kd_jenis_prw and satu_sehat_mapping_tindakan.sumber='" + sumber + "' " +
            "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
            "left join satu_sehat_chargeitem on satu_sehat_chargeitem.no_rawat=t.no_rawat and satu_sehat_chargeitem.kd_jenis_prw=t.kd_jenis_prw " +
            "where reg_periksa.tgl_registrasi between ? and ? " + filterSql +
            "order by reg_periksa.tgl_registrasi limit 50";

        try {
            ps = koneksi.prepareStatement(sql);
            try {
                ps.setString(1, tgl1);
                ps.setString(2, tgl2);
                if (hasFilter) {
                    ps.setString(3, "%" + filter + "%");
                    ps.setString(4, "%" + filter + "%");
                    ps.setString(5, "%" + filter + "%");
                    ps.setString(6, "%" + filter + "%");
                    ps.setString(7, "%" + filter + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        false, rs.getString("src"), rs.getString("no_rawat"), rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"), rs.getString("ktppasien"), rs.getString("id_encounter"),
                        rs.getString("kd_jenis_prw"), rs.getString("nm_perawatan"), rs.getString("kode_kptl"),
                        rs.getString("nama_kptl"), rs.getString("biaya_rawat"), rs.getString("id_chargeitem")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif " + source + " : " + e);
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi " + source + " : " + e);
        }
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
    private widget.Table tbChargeItem;
}
