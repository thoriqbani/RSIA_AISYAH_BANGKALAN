package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.validasi;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.net.ssl.HttpsURLConnection;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * Form Dialog Pencarian Kode Prosedur Tindakan Layanan (KPTL) SatuSehat Kemenkes
 * Hybrid: Membaca Database Lokal & Live API Kemenkes SatuSehat
 * @author dr. Salim Mulyana, S.Kom, MM / RSIA Esto Ebhu
 */
public final class SatuSehatCariKPTL extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private ResultSet rs;
    private PreparedStatement ps;
    private ApiSatuSehat api = new ApiSatuSehat();
    private ObjectMapper mapper = new ObjectMapper();

    private static final String KPTL_URL_API  = "https://satusehat.kemkes.go.id/kptl/api";
    public  static final String KPTL_SYSTEM   = "http://terminology.kemkes.go.id/CodeSystem/kptl";

    public SatuSehatCariKPTL(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        this.setLocation(10, 2);
        setSize(780, 480);

        Object[] row = {"Kode KPTL", "Nama Prosedur Tindakan Layanan", "Kategori / System"};
        tabMode = new DefaultTableModel(null, row) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbKPTL.setModel(tabMode);
        tbKPTL.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbKPTL.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 3; i++) {
            TableColumn column = tbKPTL.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(120);
            } else if (i == 1) {
                column.setPreferredWidth(450);
            } else if (i == 2) {
                column.setPreferredWidth(180);
            }
        }
        tbKPTL.setDefaultRenderer(Object.class, new WarnaTable());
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
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbKPTL = new widget.Table();
        panelisi3 = new widget.panelisi();
        label9 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        BtnApiLive = new widget.Button();
        BtnAll = new widget.Button();
        label10 = new widget.Label();
        LCount = new widget.Label();
        BtnKeluar = new widget.Button();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowActivated(java.awt.event.WindowEvent evt) {
                formWindowActivated(evt);
            }
        });

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Kode Prosedur Tindakan Layanan (KPTL) SatuSehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbKPTL.setName("tbKPTL");
        tbKPTL.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tbKPTLMouseClicked(evt);
            }
        });
        tbKPTL.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                tbKPTLKeyPressed(evt);
            }
        });
        Scroll.setViewportView(tbKPTL);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        panelisi3.setName("panelisi3");
        panelisi3.setPreferredSize(new java.awt.Dimension(100, 43));
        panelisi3.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 9));

        label9.setText("Kata Kunci :");
        label9.setName("label9");
        label9.setPreferredSize(new java.awt.Dimension(68, 23));
        panelisi3.add(label9);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(280, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelisi3.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('1');
        BtnCari.setText("Lokal");
        BtnCari.setToolTipText("Cari DB Lokal");
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(80, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        panelisi3.add(BtnCari);

        BtnApiLive.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnApiLive.setMnemonic('L');
        BtnApiLive.setText("API Live");
        BtnApiLive.setToolTipText("Cari Live API SatuSehat Kemenkes");
        BtnApiLive.setName("BtnApiLive");
        BtnApiLive.setPreferredSize(new java.awt.Dimension(90, 23));
        BtnApiLive.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnApiLiveActionPerformed(evt);
            }
        });
        panelisi3.add(BtnApiLive);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnAll.setMnemonic('2');
        BtnAll.setToolTipText("Semua Data");
        BtnAll.setName("BtnAll");
        BtnAll.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnAllActionPerformed(evt);
            }
        });
        panelisi3.add(BtnAll);

        label10.setText("Record :");
        label10.setName("label10");
        label10.setPreferredSize(new java.awt.Dimension(55, 23));
        panelisi3.add(label10);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(45, 23));
        panelisi3.add(LCount);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('4');
        BtnKeluar.setToolTipText("Alt+4");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        panelisi3.add(BtnKeluar);

        internalFrame1.add(panelisi3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            tampil();
        } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
            BtnCari.requestFocus();
        } else if (evt.getKeyCode() == KeyEvent.VK_UP) {
            tbKPTL.requestFocus();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        tampil();
    }

    private void BtnApiLiveActionPerformed(java.awt.event.ActionEvent evt) {
        cariLiveAPI();
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        tampil();
    }

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    private void formWindowActivated(java.awt.event.WindowEvent evt) {
        TCari.requestFocus();
    }

    private void tbKPTLMouseClicked(java.awt.event.MouseEvent evt) {
        if (tabMode.getRowCount() != 0) {
            if (evt.getClickCount() == 2) {
                dispose();
            }
        }
    }

    private void tbKPTLKeyPressed(java.awt.event.KeyEvent evt) {
        if (tabMode.getRowCount() != 0) {
            if (evt.getKeyCode() == KeyEvent.VK_ENTER || evt.getKeyCode() == KeyEvent.VK_SPACE) {
                dispose();
            } else if (evt.getKeyCode() == KeyEvent.VK_SHIFT) {
                TCari.setText("");
                TCari.requestFocus();
            }
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            ps = koneksi.prepareStatement(
                "select kode_kptl, nama_kptl, kategori from satu_sehat_kptl " +
                "where kode_kptl like ? or nama_kptl like ? or kategori like ? " +
                "order by nama_kptl limit 100"
            );
            try {
                ps.setString(1, "%" + TCari.getText().trim() + "%");
                ps.setString(2, "%" + TCari.getText().trim() + "%");
                ps.setString(3, "%" + TCari.getText().trim() + "%");
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[]{
                        rs.getString("kode_kptl"),
                        rs.getString("nama_kptl"),
                        rs.getString("kategori")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notifikasi : " + e);
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    private String postKptl(String endpoint, String jsonBody) throws Exception {
        URL url = new URL(KPTL_URL_API + endpoint);
        HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        conn.setRequestProperty("X-Encryption-Disabled", "true");
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        int status = conn.getResponseCode();
        BufferedReader br = new BufferedReader(new InputStreamReader(
                status >= 400 ? conn.getErrorStream() : conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        if (status >= 400) {
            throw new RuntimeException("HTTP " + status + ": " + sb.toString());
        }
        return sb.toString();
    }

    private static String nodeText(JsonNode node, String defaultValue) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return defaultValue;
        }
        String text = node.asText();
        return text == null ? defaultValue : text;
    }

    public void cariLiveAPI() {
        String query = TCari.getText() == null ? "" : TCari.getText().trim();
        if (query.equals("")) {
            JOptionPane.showMessageDialog(this, "Isi kata kunci pencarian KPTL terlebih dahulu.");
            TCari.requestFocus();
            return;
        }
        Valid.tabelKosong(tabMode);
        try {
            String baseQuery = query.contains(".") ? query.substring(0, query.indexOf('.')).trim() : query;
            String escapedQuery = baseQuery.replace("\\", "\\\\").replace("\"", "\\\"");
            String body = "{\"method\":\"get_all_base_code\",\"query_string\":\""
                    + escapedQuery + "\",\"offset\":0,\"limit\":20}";
            String resp = postKptl("/base_code", body);
            JsonNode rootNode = mapper.readTree(resp);
            JsonNode results = rootNode.path("results");
            java.util.List<String[]> fetchedRows = new java.util.ArrayList<>();
            if (results.isArray() && results.size() > 0) {
                int maxComboLookup = Math.min(results.size(), 15);
                for (int idx = 0; idx < results.size(); idx++) {
                    JsonNode r = results.get(idx);
                    String baseCode = nodeText(r.path("code"), "");
                    String baseDisplay = nodeText(r.path("display"), "");
                    boolean addedCombo = false;
                    if (idx < maxComboLookup && !baseCode.isEmpty()) {
                        try {
                            String comboBody = "{\"method\":\"get_base_code_combination\",\"query_string\":\""
                                    + baseCode.replace("\\", "\\\\").replace("\"", "\\\"")
                                    + "\",\"max_iteration\":3}";
                            String comboResp = postKptl("/base_code_combination", comboBody);
                            JsonNode finalCodes = mapper.readTree(comboResp).path("final_codes");
                            if (finalCodes.isArray() && finalCodes.size() > 0) {
                                for (JsonNode fc : finalCodes) {
                                    String fcCode = nodeText(fc.path("code"), "");
                                    String fcDisp = nodeText(fc.path("display"), baseDisplay);
                                    if (!fcCode.isEmpty()) {
                                        fetchedRows.add(new String[]{fcCode, fcDisp, KPTL_SYSTEM});
                                    }
                                    if (!query.contains(".") || fcCode.toLowerCase().contains(query.toLowerCase())) {
                                        tabMode.addRow(new Object[]{fcCode, fcDisp, KPTL_SYSTEM});
                                        addedCombo = true;
                                    }
                                }
                            }
                        } catch (Exception exCombo) {
                            System.out.println("Notifikasi KPTL Combination (" + baseCode + ") : " + exCombo);
                        }
                    }
                    if (!addedCombo && !query.contains(".")) {
                        tabMode.addRow(new Object[]{baseCode, baseDisplay, KPTL_SYSTEM});
                        if (!baseCode.isEmpty()) {
                            fetchedRows.add(new String[]{baseCode, baseDisplay, KPTL_SYSTEM});
                        }
                    }
                }
                if (!fetchedRows.isEmpty()) {
                    SatuSehatReferensiKPTL.mergeKeCacheKptl(fetchedRows);
                    try (PreparedStatement psSync = koneksi.prepareStatement(
                            "replace into satu_sehat_kptl (kode_kptl, nama_kptl, kategori) values (?,?,?)")) {
                        for (String[] row : fetchedRows) {
                            psSync.setString(1, row[0]);
                            psSync.setString(2, row[1]);
                            psSync.setString(3, row[2]);
                            psSync.addBatch();
                        }
                        psSync.executeBatch();
                    } catch (Exception ignored) {}
                }
            } else {
                JOptionPane.showMessageDialog(this, "Tidak ada hasil KPTL ditemukan untuk : " + query);
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Live API KPTL : " + e);
            JOptionPane.showMessageDialog(this, "Bridging Live API KPTL : " + e.getMessage());
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    public JTable getTable() {
        return tbKPTL;
    }

    private widget.Button BtnAll;
    private widget.Button BtnApiLive;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Label LCount;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.InternalFrame internalFrame1;
    private widget.Label label10;
    private widget.Label label9;
    private widget.panelisi panelisi3;
    private widget.Table tbKPTL;
}
