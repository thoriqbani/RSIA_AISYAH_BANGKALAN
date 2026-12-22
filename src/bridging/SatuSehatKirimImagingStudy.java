/*
  Bridging SATUSEHAT Kirim ImagingStudy Radiologi & USG (Batch Master Form)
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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 *
 * @author SIMRS Khanza
 */
public final class SatuSehatKirimImagingStudy extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String link = "", json = "", idpasien = "";
    private ApiSatuSehat api = new ApiSatuSehat();
    private ApiOrthanc apiDicom = new ApiOrthanc();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private SimpleDateFormat tanggalNow = new SimpleDateFormat("yyyy-MM-dd");

    /** Creates new form SatuSehatKirimImagingStudy
     * @param parent
     * @param modal */
    public SatuSehatKirimImagingStudy(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(1024, 674);
        ensureRadiologiUsgTable();
        initUploadJpgButton();

        tabMode = new DefaultTableModel(null, new String[]{
            "P", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien", "Status Rawat", "ID Encounter",
            "Tgl.Periksa", "Pemeriksaan/Perawatan", "ID Study Orthanc", "ID Series Orthanc",
            "Modality", "ID ImagingStudy", "Kode Prw", "No.Order", "ID ServiceRequest",
            "ID Observation", "ID DiagnosticReport", "ID Device", "ID DeviceRequest", "ID DeviceUseStatement"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                boolean a = false;
                if (colIndex == 0) {
                    a = true;
                }
                return a;
            }
            Class[] types = new Class[]{
                java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                java.lang.String.class
            };
            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(tabMode);

        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 21; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(20);
            } else if (i == 1) {
                column.setPreferredWidth(105);
            } else if (i == 2) {
                column.setPreferredWidth(70);
            } else if (i == 3) {
                column.setPreferredWidth(160);
            } else if (i == 4) {
                column.setPreferredWidth(110);
            } else if (i == 5) {
                column.setPreferredWidth(80);
            } else if (i == 6) {
                column.setPreferredWidth(210);
            } else if (i == 7) {
                column.setPreferredWidth(120);
            } else if (i == 8) {
                column.setPreferredWidth(180);
            } else if (i == 9) {
                column.setPreferredWidth(210);
            } else if (i == 10) {
                column.setPreferredWidth(210);
            } else if (i == 11) {
                column.setPreferredWidth(60);
            } else if (i == 12) {
                column.setPreferredWidth(210);
            } else if (i == 13) {
                column.setPreferredWidth(85);
            } else if (i == 14) {
                column.setPreferredWidth(115);
            } else if (i >= 15) {
                column.setPreferredWidth(210);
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
    }

    /** This method is called from within the constructor to
     * initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is
     * always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
        ppResetStatus = new javax.swing.JMenuItem();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnBelumKirim = new widget.Button();
        BtnKirim = new widget.Button();
        BtnCetak = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel19 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel21 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel10 = new widget.Label();
        CmbStatus = new widget.ComboBox();
        jLabel11 = new widget.Label();
        CmbPemeriksaan = new widget.ComboBox();
        jLabel6 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();

        jPopupMenu1.setName("jPopupMenu1"); // NOI18N

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihSemua.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihSemua.setName("ppPilihSemua"); // NOI18N
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihSemua.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihSemuaActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setBackground(new java.awt.Color(255, 255, 254));
        ppBersihkan.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppBersihkan.setForeground(new java.awt.Color(50, 50, 50));
        ppBersihkan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppBersihkan.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppBersihkan.setName("ppBersihkan"); // NOI18N
        ppBersihkan.setPreferredSize(new java.awt.Dimension(150, 26));
        ppBersihkan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppBersihkanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppPilihBelumDikirim.setText("Pilih Belum Terkirim");
        ppPilihBelumDikirim.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihBelumDikirim.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihBelumDikirim.setName("ppPilihBelumDikirim"); // NOI18N
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(150, 26));
        ppPilihBelumDikirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihBelumDikirimActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihBelumDikirim);

        ppResetStatus.setBackground(new java.awt.Color(255, 255, 254));
        ppResetStatus.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppResetStatus.setForeground(new java.awt.Color(50, 50, 50));
        ppResetStatus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppResetStatus.setText("Reset Status Kirim (Lokal)");
        ppResetStatus.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppResetStatus.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppResetStatus.setName("ppResetStatus"); // NOI18N
        ppResetStatus.setPreferredSize(new java.awt.Dimension(175, 26));
        ppResetStatus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppResetStatusActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppResetStatus);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("::[ SATUSEHAT Kirim ImagingStudy (USG & Radiologi) ]::");
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Bridging SATUSEHAT Kirim ImagingStudy (USG & Radiologi Masal) ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50))); // NOI18N
        internalFrame1.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        internalFrame1.setName("internalFrame1"); // NOI18N
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll"); // NOI18N
        Scroll.setOpaque(true);

        tbObat.setComponentPopupMenu(jPopupMenu1);
        tbObat.setName("tbObat"); // NOI18N
        Scroll.setViewportView(tbObat);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        panelGlass8.setName("panelGlass8"); // NOI18N
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7"); // NOI18N
        jLabel7.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount"); // NOI18N
        LCount.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass8.add(LCount);

        BtnBelumKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        BtnBelumKirim.setMnemonic('B');
        BtnBelumKirim.setText("Belum Kirim");
        BtnBelumKirim.setToolTipText("Alt+B");
        BtnBelumKirim.setName("BtnBelumKirim"); // NOI18N
        BtnBelumKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnBelumKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnBelumKirimActionPerformed(evt);
            }
        });
        BtnBelumKirim.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnBelumKirimKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnBelumKirim);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/101.png"))); // NOI18N
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim SATUSEHAT");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim"); // NOI18N
        BtnKirim.setPreferredSize(new java.awt.Dimension(140, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnCetak.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); // NOI18N
        BtnCetak.setMnemonic('T');
        BtnCetak.setText("Cetak");
        BtnCetak.setToolTipText("Alt+T");
        BtnCetak.setName("BtnCetak"); // NOI18N
        BtnCetak.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnCetak.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCetakActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnCetak);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png"))); // NOI18N
        BtnKeluar.setMnemonic('X');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+X");
        BtnKeluar.setName("BtnKeluar"); // NOI18N
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKeluar);

        internalFrame1.add(panelGlass8, java.awt.BorderLayout.PAGE_END);

        panelGlass9.setName("panelGlass9"); // NOI18N
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel19.setText("Tanggal :");
        jLabel19.setName("jLabel19"); // NOI18N
        jLabel19.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel19);

        DTPCari1.setForeground(new java.awt.Color(50, 70, 50));
        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "15-08-2026" }));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1"); // NOI18N
        DTPCari1.setOpaque(false);
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel21.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel21.setText("s.d.");
        jLabel21.setName("jLabel21"); // NOI18N
        jLabel21.setPreferredSize(new java.awt.Dimension(25, 23));
        panelGlass9.add(jLabel21);

        DTPCari2.setForeground(new java.awt.Color(50, 70, 50));
        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "15-08-2026" }));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2"); // NOI18N
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel10.setText("Status :");
        jLabel10.setName("jLabel10"); // NOI18N
        jLabel10.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass9.add(jLabel10);

        CmbStatus.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua", "Ralan", "Ranap" }));
        CmbStatus.setName("CmbStatus"); // NOI18N
        CmbStatus.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass9.add(CmbStatus);

        jLabel11.setText("Pemeriksaan :");
        jLabel11.setName("jLabel11"); // NOI18N
        jLabel11.setPreferredSize(new java.awt.Dimension(80, 23));
        panelGlass9.add(jLabel11);

        CmbPemeriksaan.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua", "Radiologi", "USG" }));
        CmbPemeriksaan.setName("CmbPemeriksaan"); // NOI18N
        CmbPemeriksaan.setPreferredSize(new java.awt.Dimension(90, 23));
        panelGlass9.add(CmbPemeriksaan);

        jLabel6.setText("Key Word :");
        jLabel6.setName("jLabel6"); // NOI18N
        jLabel6.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel6);

        TCari.setName("TCari"); // NOI18N
        TCari.setPreferredSize(new java.awt.Dimension(180, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); // NOI18N
        BtnCari.setMnemonic('6');
        BtnCari.setText("Tampilkan Data");
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari"); // NOI18N
        BtnCari.setPreferredSize(new java.awt.Dimension(130, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        panelGlass9.add(BtnCari);

        internalFrame1.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnCariActionPerformed
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }//GEN-LAST:event_BtnCariActionPerformed

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_TCariKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            BtnCariActionPerformed(null);
        }
    }//GEN-LAST:event_TCariKeyPressed

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKirimActionPerformed
        boolean selected = false;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                selected = true;
                break;
            }
        }
        if (!selected) {
            JOptionPane.showMessageDialog(null, "Maaf, Silahkan centang data pemeriksaan pada tabel terlebih dahulu..!!");
            return;
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        int countSukses = 0;
        int countGagal = 0;
        StringBuilder errSummary = new StringBuilder();
        String linkSS = koneksiDB.URLFHIRSATUSEHAT();
        String orgId = koneksiDB.IDSATUSEHAT();

        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                try {
                    String noRawatStr = tbObat.getValueAt(i, 1).toString();
                    String noRmStr = tbObat.getValueAt(i, 2).toString();
                    String nmPasienStr = tbObat.getValueAt(i, 3).toString();
                    String noKtp = tbObat.getValueAt(i, 4).toString();
                    String idEncounter = tbObat.getValueAt(i, 6).toString();
                    String tglPeriksaStr = tbObat.getValueAt(i, 7).toString();
                    String nmPerawatanStr = tbObat.getValueAt(i, 8).toString();
                    String studyId = tbObat.getValueAt(i, 9).toString();
                    String seriesId = tbObat.getValueAt(i, 10).toString();
                    String modality = tbObat.getValueAt(i, 11).toString().toUpperCase();
                    String existingId = tbObat.getValueAt(i, 12).toString().trim();
                    String kdJenisPrw = tbObat.getValueAt(i, 13).toString().trim();
                    String noOrder = tbObat.getValueAt(i, 14).toString().trim();
                    String idServiceRequest = tbObat.getValueAt(i, 15).toString().trim();
                    String idObservation = tbObat.getValueAt(i, 16).toString().trim();
                    String idDiagnosticReport = tbObat.getValueAt(i, 17).toString().trim();
                    String idDevice = tbObat.getValueAt(i, 18).toString().trim();
                    String idDeviceRequest = tbObat.getValueAt(i, 19).toString().trim();
                    String idDeviceUse = tbObat.getValueAt(i, 20).toString().trim();

                    if (idEncounter.equals("")) {
                        System.out.println("No Encounter for rawat: " + noRawatStr);
                        countGagal++;
                        continue;
                    }

                    String idPatient = cekViaSatuSehat.tampilIDPasien(noKtp);
                    if (idPatient.equals("")) {
                        System.out.println("No Patient IHS for NIK: " + noKtp);
                        countGagal++;
                        continue;
                    }

                    if (kdJenisPrw.equals("")) {
                        kdJenisPrw = "USG-ANC";
                    }
                    String acsnValue = SatuSehatKirimServiceRequestRadiologi.buildAcsnRadiologi(Sequel, (!noOrder.equals("") ? noOrder : noRawatStr), kdJenisPrw);
                    String[] coding = SatuSehatRadiologiHelper.resolveRadiologiCoding(koneksi, kdJenisPrw, nmPerawatanStr);
                    String[] dokterInfo = SatuSehatRadiologiHelper.resolveDokterIhs(koneksi, cekViaSatuSehat, noRawatStr, noOrder);
                    String idDokter = dokterInfo[0];
                    String nmDokter = dokterInfo[1];
                    String authoredIso = SatuSehatRadiologiHelper.formatIsoWib(tglPeriksaStr);
                    String dicomRouterModality = koneksiDB.DICOMROUTERSATUSEHAT();
                    String endpointId = koneksiDB.IDENDPOINTSATUSEHAT();

                    String[] devInfo = apiDicom.AmbilInfoDeviceSeries(seriesId, modality);
                    String devName = (devInfo[0] + " " + devInfo[1] + " (" + devInfo[2] + ")").trim();
                    String[] devIds = SatuSehatAlkesHelper.ensureDeviceChain(
                        koneksi, Sequel, api, linkSS, noRawatStr, idPatient, idDokter, idEncounter,
                        authoredIso, devInfo[0], devInfo[1], devName, devInfo[3]
                    );
                    if (!devIds[0].isEmpty()) { idDevice = devIds[0]; tbObat.setValueAt(idDevice, i, 18); }
                    if (!devIds[1].isEmpty()) { idDeviceRequest = devIds[1]; tbObat.setValueAt(idDeviceRequest, i, 19); }
                    if (!devIds[2].isEmpty()) { idDeviceUse = devIds[2]; tbObat.setValueAt(idDeviceUse, i, 20); }

                    HttpHeaders headersSS = new HttpHeaders();
                    headersSS.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                    headersSS.add("Authorization", "Bearer " + api.TokenSatuSehat());

                    // 1. Auto-create ServiceRequest jika belum ada
                    if (idServiceRequest.equals("") && !idDokter.equals("")) {
                        String diagnosaKlinis = SatuSehatRadiologiHelper.resolveDiagnosaKlinis(Sequel, noRawatStr, noOrder, nmPerawatanStr);
                        String srPayload = SatuSehatRadiologiHelper.buildServiceRequestJson(
                            orgId, acsnValue, coding, nmPerawatanStr, idPatient, idEncounter,
                            nmPasienStr, noRmStr, noRawatStr, authoredIso, idDokter, nmDokter, diagnosaKlinis
                        );
                        try {
                            String resSR = api.getRest().exchange(linkSS + "/ServiceRequest", HttpMethod.POST, new HttpEntity<>(srPayload, headersSS), String.class).getBody();
                            String srId = mapper.readTree(resSR).path("id").asText();
                            if (!srId.equals("")) {
                                idServiceRequest = srId;
                                tbObat.setValueAt(idServiceRequest, i, 15);
                                if (!noOrder.equals("")) {
                                    Sequel.menyimpantf2("satu_sehat_servicerequest_radiologi", "?,?,?", "No.Order", 3, new String[]{noOrder, kdJenisPrw, idServiceRequest});
                                }
                            }
                        } catch (Exception exSr) {
                            System.out.println("Error Auto-ServiceRequest (" + noRawatStr + "): " + exSr);
                        }
                    }

                    // 2. Opsional: teruskan DICOM ke DICOM Router Kemenkes (jika modality router dikonfigurasi di Orthanc)
                    if (!dicomRouterModality.isEmpty() && !seriesId.equals("") && !seriesId.equals("-")) {
                        boolean pushed = apiDicom.kirimKeModality(dicomRouterModality, seriesId);
                        if (!pushed && errSummary.length() < 300) {
                            errSummary.append("\n- DICOM Router ").append(noRawatStr).append(": gagal store ke modality ").append(dicomRouterModality);
                        }
                    }

                    // 3. Kirim / Update ImagingStudy (tertaut ke ServiceRequest via basedOn + acsn + SOPClassUID dinamis)
                    JsonNode studyNode = apiDicom.AmbilDetailStudy(studyId);
                    JsonNode seriesNode = apiDicom.AmbilDetailSeries(seriesId);

                    String studyUid = studyNode != null && studyNode.has("MainDicomTags") && studyNode.path("MainDicomTags").has("StudyInstanceUID") ?
                        studyNode.path("MainDicomTags").path("StudyInstanceUID").asText() : studyId;

                    String seriesUid = seriesNode != null && seriesNode.has("MainDicomTags") && seriesNode.path("MainDicomTags").has("SeriesInstanceUID") ?
                        seriesNode.path("MainDicomTags").path("SeriesInstanceUID").asText() : seriesId;

                    if (modality.trim().equals("")) modality = "US";

                    String tglStudy = studyNode != null && studyNode.has("MainDicomTags") && studyNode.path("MainDicomTags").has("StudyDate") ?
                        studyNode.path("MainDicomTags").path("StudyDate").asText() : (tglPeriksaStr.length() >= 10 ? tglPeriksaStr.substring(0, 10) : tanggalNow.format(new Date()));

                    if (tglStudy.length() == 8) {
                        tglStudy = tglStudy.substring(0, 4) + "-" + tglStudy.substring(4, 6) + "-" + tglStudy.substring(6, 8);
                    }
                    String startedTime = (tglPeriksaStr.length() >= 19) ? SatuSehatRadiologiHelper.formatIsoWib(tglPeriksaStr) : (tglStudy + "T08:00:00+07:00");

                    String studyUidValue = studyUid.startsWith("urn:") ? studyUid : (studyUid.matches("^[0-9.]+$") ? "urn:oid:" + studyUid : "urn:oid:1.2.360.1.1.1." + Math.abs((noRawatStr + studyUid).hashCode()));
                    String seriesUidValue = seriesUid.matches("^[0-9.]+$") ? seriesUid : "1.2.360.1.1.1." + Math.abs((noRawatStr + seriesUid).hashCode()) + ".1";

                    StringBuilder instanceJsonBuilder = new StringBuilder();
                    int instanceCount = 0;
                    String firstInstanceId = "";
                    if (seriesNode != null && seriesNode.has("Instances") && seriesNode.path("Instances").isArray()) {
                        for (JsonNode inst : seriesNode.path("Instances")) {
                            String instId = inst.asText();
                            if (firstInstanceId.isEmpty()) {
                                firstInstanceId = instId;
                            }
                            JsonNode instDetail = apiDicom.AmbilDetailInstance(instId);
                            String sopUid = instDetail != null && instDetail.has("MainDicomTags") && instDetail.path("MainDicomTags").has("SOPInstanceUID") ?
                                instDetail.path("MainDicomTags").path("SOPInstanceUID").asText() : instId;

                            if (!sopUid.matches("^[0-9.]+$")) {
                                sopUid = seriesUidValue + "." + (instanceCount + 1);
                            }
                            String sopClassCode = apiDicom.resolveSopClassUid(instDetail, instId, modality);

                            if (instanceCount > 0) instanceJsonBuilder.append(",");
                            instanceJsonBuilder.append("{")
                               .append("\"uid\":\"").append(sopUid).append("\",")
                               .append("\"sopClass\":{\"system\":\"urn:ietf:rfc:3986\",\"code\":\"").append(sopClassCode).append("\"},")
                               .append("\"number\":").append(instanceCount + 1)
                               .append("}");
                            instanceCount++;
                        }
                    }

                    if (instanceCount == 0) {
                        String fallbackSopClass = apiDicom.resolveSopClassUid(null, "", modality);
                        instanceJsonBuilder.append("{")
                           .append("\"uid\":\"").append(seriesUidValue).append(".1\",")
                           .append("\"sopClass\":{\"system\":\"urn:ietf:rfc:3986\",\"code\":\"").append(fallbackSopClass).append("\"},")
                           .append("\"number\":1")
                           .append("}");
                        instanceCount = 1;
                    }

                    String jsonPayload = SatuSehatRadiologiHelper.buildImagingStudyJson(
                        existingId, idServiceRequest, idPatient, idEncounter, startedTime,
                        instanceCount, studyUidValue, orgId, acsnValue, modality, seriesUidValue,
                        instanceJsonBuilder.toString(), endpointId
                    );

                    try {
                        String savedId = SatuSehatRadiologiHelper.sendOrUpdateImagingStudy(
                            api, linkSS, headersSS, Sequel, noRawatStr, studyId, seriesId, existingId, jsonPayload
                        );
                        if (!savedId.isEmpty()) {
                            existingId = savedId;
                            tbObat.setValueAt(existingId, i, 12);
                        } else if (existingId.equals("")) {
                            countGagal++;
                            continue;
                        }
                    } catch (org.springframework.web.client.HttpStatusCodeException exImg) {
                        System.out.println("Error Kirim SATUSEHAT ImagingStudy (HTTP " + exImg.getStatusCode() + "): " + exImg.getResponseBodyAsString());
                        if (existingId.equals("")) {
                            if (errSummary.length() < 300) {
                                errSummary.append("\n- ImagingStudy ").append(noRawatStr).append(": HTTP ").append(exImg.getStatusCode());
                            }
                            countGagal++;
                            continue;
                        }
                    }

                    // 4. Auto-create Observation & DiagnosticReport (tertaut ke ServiceRequest + ImagingStudy)
                    boolean obsDrGagal = false;
                    if (idDokter.equals("")) {
                        obsDrGagal = true;
                        if (errSummary.length() < 300) {
                            errSummary.append("\n- ").append(noRawatStr).append(": ID Practitioner dokter tidak ditemukan di SATUSEHAT");
                        }
                    } else {
                        String hasilBacaan = SatuSehatRadiologiHelper.resolveHasilBacaan(koneksi, Sequel, noRawatStr, nmPerawatanStr);
                        String idSpecimen = noOrder.equals("") ? "" : SatuSehatRadiologiHelper.nz(
                            Sequel.cariIsi("select id_specimen from satu_sehat_specimen_radiologi where noorder=? and kd_jenis_prw=? limit 1", noOrder, kdJenisPrw)
                        );
                        if (idObservation.equals("")) {
                            String obsPayload = SatuSehatRadiologiHelper.buildObservationRadiologiJson(
                                "", orgId, acsnValue, coding, idPatient, idDokter, idEncounter,
                                "Hasil Pemeriksaan " + nmPerawatanStr + " No.Rawat " + noRawatStr,
                                idServiceRequest, existingId, idSpecimen, idDevice, authoredIso, hasilBacaan
                            );
                            try {
                                String resObs = api.getRest().exchange(linkSS + "/Observation", HttpMethod.POST, new HttpEntity<>(obsPayload, headersSS), String.class).getBody();
                                String obsId = mapper.readTree(resObs).path("id").asText();
                                if (!obsId.equals("")) {
                                    idObservation = obsId;
                                    tbObat.setValueAt(idObservation, i, 16);
                                    if (!noOrder.equals("")) {
                                        Sequel.menyimpantf2("satu_sehat_observation_radiologi", "?,?,?", "No.Order", 3, new String[]{noOrder, kdJenisPrw, idObservation});
                                    }
                                } else {
                                    obsDrGagal = true;
                                }
                            } catch (org.springframework.web.client.HttpStatusCodeException exObs) {
                                obsDrGagal = true;
                                String errBody = exObs.getResponseBodyAsString();
                                System.out.println("Error Auto-Observation Radiologi (" + noRawatStr + ") HTTP " + exObs.getStatusCode() + ": " + errBody);
                                if (errSummary.length() < 300) {
                                    errSummary.append("\n- Observation ").append(noRawatStr).append(": HTTP ").append(exObs.getStatusCode()).append(" ").append(errBody);
                                }
                            } catch (Exception exObs) {
                                obsDrGagal = true;
                                System.out.println("Error Auto-Observation Radiologi (" + noRawatStr + "): " + exObs);
                                if (errSummary.length() < 300) {
                                    errSummary.append("\n- Observation ").append(noRawatStr).append(": ").append(exObs.getMessage());
                                }
                            }
                        }

                        if (idDiagnosticReport.equals("") && !idServiceRequest.equals("") && !idObservation.equals("")) {
                            List<String> imgStudyIds = SatuSehatRadiologiHelper.getDistinctImagingStudyIds(koneksi, noRawatStr, existingId);
                            List<String> mediaIds = SatuSehatRadiologiHelper.resolveMediaPreviewIds(
                                koneksi, api, apiDicom, linkSS, headersSS,
                                noRawatStr, seriesId, firstInstanceId, idPatient, idEncounter, idDokter, authoredIso, nmPerawatanStr
                            );
                            String drPayload = SatuSehatRadiologiHelper.buildDiagnosticReportRadiologiJson(
                                "", orgId, acsnValue, coding, idPatient, idEncounter, authoredIso, idDokter,
                                idSpecimen, imgStudyIds, idObservation, idServiceRequest, hasilBacaan, mediaIds
                            );
                            try {
                                String resDR = api.getRest().exchange(linkSS + "/DiagnosticReport", HttpMethod.POST, new HttpEntity<>(drPayload, headersSS), String.class).getBody();
                                String drId = mapper.readTree(resDR).path("id").asText();
                                if (!drId.equals("")) {
                                    idDiagnosticReport = drId;
                                    tbObat.setValueAt(idDiagnosticReport, i, 17);
                                    if (!noOrder.equals("")) {
                                        Sequel.menyimpantf2("satu_sehat_diagnosticreport_radiologi", "?,?,?", "No.Order", 3, new String[]{noOrder, kdJenisPrw, idDiagnosticReport});
                                    }
                                } else {
                                    obsDrGagal = true;
                                }
                            } catch (org.springframework.web.client.HttpStatusCodeException exDr) {
                                obsDrGagal = true;
                                String errBody = exDr.getResponseBodyAsString();
                                System.out.println("Error Auto-DiagnosticReport Radiologi (" + noRawatStr + ") HTTP " + exDr.getStatusCode() + ": " + errBody);
                                if (errSummary.length() < 300) {
                                    errSummary.append("\n- DiagnosticReport ").append(noRawatStr).append(": HTTP ").append(exDr.getStatusCode()).append(" ").append(errBody);
                                }
                            } catch (Exception exDr) {
                                obsDrGagal = true;
                                System.out.println("Error Auto-DiagnosticReport Radiologi (" + noRawatStr + "): " + exDr);
                                if (errSummary.length() < 300) {
                                    errSummary.append("\n- DiagnosticReport ").append(noRawatStr).append(": ").append(exDr.getMessage());
                                }
                            }
                        } else if (idDiagnosticReport.equals("") && idServiceRequest.equals("")) {
                            obsDrGagal = true;
                            if (errSummary.length() < 300) {
                                errSummary.append("\n- DiagnosticReport ").append(noRawatStr).append(": ID ServiceRequest kosong");
                            }
                        }
                    }

                    SatuSehatRadiologiHelper.simpanRadiologiUsgLokal(koneksi, noRawatStr, kdJenisPrw, acsnValue, idServiceRequest, existingId, idObservation, idDiagnosticReport);
                    if (obsDrGagal) {
                        countGagal++;
                    } else {
                        tbObat.setValueAt(false, i, 0);
                        countSukses++;
                    }
                } catch (org.springframework.web.client.HttpStatusCodeException e) {
                    System.out.println("Error Kirim SATUSEHAT ImagingStudy (HTTP " + e.getStatusCode() + "): " + e.getResponseBodyAsString());
                    countGagal++;
                } catch (Exception e) {
                    System.out.println("Error Kirim SATUSEHAT ImagingStudy: " + e);
                    countGagal++;
                }
            }
        }
        this.setCursor(Cursor.getDefaultCursor());
        String msg = "Proses kirim masal SATUSEHAT Radiologi/USG selesai.\nBerhasil: " + countSukses + ", Gagal: " + countGagal;
        if (errSummary.length() > 0) {
            msg += "\n\nDetail Error:" + errSummary.toString();
        }
        JOptionPane.showMessageDialog(null, msg);
    }//GEN-LAST:event_BtnKirimActionPerformed

    private void BtnCetakActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnCetakActionPerformed
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        if (tabMode.getRowCount() == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data sudah habis. Tidak ada data yang bisa anda cetak...!!!!");
            TCari.requestFocus();
        } else {
            Valid.panggilUrl("laporan/rptSatuSehatImagingStudy.php");
        }
        this.setCursor(Cursor.getDefaultCursor());
    }//GEN-LAST:event_BtnCetakActionPerformed

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKeluarActionPerformed
        dispose();
    }//GEN-LAST:event_BtnKeluarActionPerformed

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihSemuaActionPerformed
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(true, i, 0);
        }
    }//GEN-LAST:event_ppPilihSemuaActionPerformed

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppBersihkanActionPerformed
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(false, i, 0);
        }
    }//GEN-LAST:event_ppBersihkanActionPerformed

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihBelumDikirimActionPerformed
        BtnBelumKirimActionPerformed(evt);
    }//GEN-LAST:event_ppPilihBelumDikirimActionPerformed

    private void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
            String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
            String selectedStatus = CmbStatus.getSelectedItem().toString();
            String selectedPemeriksaan = CmbPemeriksaan.getSelectedItem().toString();
            String keyword = TCari.getText().trim();

            List<String> queries = new ArrayList<>();
            List<Object> params = new ArrayList<>();

            // 1. Dari periksa_radiologi (Radiologi & USG di Unit Radiologi)
            {
                String statusCond = "";
                if (selectedStatus.equalsIgnoreCase("Ralan")) {
                    statusCond = "and (periksa_radiologi.status='Ralan' or reg_periksa.status_lanjut='Ralan') ";
                } else if (selectedStatus.equalsIgnoreCase("Ranap")) {
                    statusCond = "and (periksa_radiologi.status='Ranap' or reg_periksa.status_lanjut='Ranap') ";
                }

                String jenisCond = "";
                if (selectedPemeriksaan.equalsIgnoreCase("USG")) {
                    jenisCond = "and (jns_perawatan_radiologi.nm_perawatan like '%USG%' or jns_perawatan_radiologi.nm_perawatan like '%SONO%') ";
                } else if (selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                    jenisCond = "and not (jns_perawatan_radiologi.nm_perawatan like '%USG%' or jns_perawatan_radiologi.nm_perawatan like '%SONO%') ";
                }

                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (periksa_radiologi.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan_radiologi.nm_perawatan like ?) ";
                }

                String q = "select ifnull(periksa_radiologi.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "if(ifnull(periksa_radiologi.status,'')<>'', periksa_radiologi.status, reg_periksa.status_lanjut) as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(periksa_radiologi.tgl_periksa,' ',periksa_radiologi.jam) as tgl_periksa, " +
                    "ifnull(jns_perawatan_radiologi.nm_perawatan,'') as nm_perawatan, " +
                    "periksa_radiologi.kd_jenis_prw, '' as noorder " +
                    "from periksa_radiologi " +
                    "inner join reg_periksa on periksa_radiologi.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "left join jns_perawatan_radiologi on jns_perawatan_radiologi.kd_jenis_prw=periksa_radiologi.kd_jenis_prw " +
                    "where (periksa_radiologi.tgl_periksa between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    statusCond + jenisCond + cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 2. Dari rawat_jl_dr (Tindakan Dokter Poli Ralan - USG Kandungan/Kebidanan)
            if (!selectedStatus.equalsIgnoreCase("Ranap") && !selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (rawat_jl_dr.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan.nm_perawatan like ?) ";
                }

                String q = "select ifnull(rawat_jl_dr.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "'Ralan' as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(rawat_jl_dr.tgl_perawatan,' ',rawat_jl_dr.jam_rawat) as tgl_periksa, " +
                    "ifnull(jns_perawatan.nm_perawatan,'') as nm_perawatan, " +
                    "rawat_jl_dr.kd_jenis_prw, '' as noorder " +
                    "from rawat_jl_dr " +
                    "inner join reg_periksa on rawat_jl_dr.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "inner join jns_perawatan on jns_perawatan.kd_jenis_prw=rawat_jl_dr.kd_jenis_prw " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "where (rawat_jl_dr.tgl_perawatan between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    "and (jns_perawatan.nm_perawatan like '%USG%' or jns_perawatan.nm_perawatan like '%SONO%') " +
                    cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 3. Dari rawat_jl_drpr (Tindakan Dokter & Paramedis Poli Ralan - USG)
            if (!selectedStatus.equalsIgnoreCase("Ranap") && !selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (rawat_jl_drpr.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan.nm_perawatan like ?) ";
                }

                String q = "select ifnull(rawat_jl_drpr.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "'Ralan' as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(rawat_jl_drpr.tgl_perawatan,' ',rawat_jl_drpr.jam_rawat) as tgl_periksa, " +
                    "ifnull(jns_perawatan.nm_perawatan,'') as nm_perawatan, " +
                    "rawat_jl_drpr.kd_jenis_prw, '' as noorder " +
                    "from rawat_jl_drpr " +
                    "inner join reg_periksa on rawat_jl_drpr.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "inner join jns_perawatan on jns_perawatan.kd_jenis_prw=rawat_jl_drpr.kd_jenis_prw " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "where (rawat_jl_drpr.tgl_perawatan between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    "and (jns_perawatan.nm_perawatan like '%USG%' or jns_perawatan.nm_perawatan like '%SONO%') " +
                    cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 4. Dari rawat_inap_dr (Tindakan USG Ranap Dokter)
            if (!selectedStatus.equalsIgnoreCase("Ralan") && !selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (rawat_inap_dr.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan.nm_perawatan like ?) ";
                }

                String q = "select ifnull(rawat_inap_dr.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "'Ranap' as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(rawat_inap_dr.tgl_perawatan,' ',rawat_inap_dr.jam_rawat) as tgl_periksa, " +
                    "ifnull(jns_perawatan.nm_perawatan,'') as nm_perawatan, " +
                    "rawat_inap_dr.kd_jenis_prw, '' as noorder " +
                    "from rawat_inap_dr " +
                    "inner join reg_periksa on rawat_inap_dr.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "inner join jns_perawatan on jns_perawatan.kd_jenis_prw=rawat_inap_dr.kd_jenis_prw " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "where (rawat_inap_dr.tgl_perawatan between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    "and (jns_perawatan.nm_perawatan like '%USG%' or jns_perawatan.nm_perawatan like '%SONO%') " +
                    cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 5. Dari rawat_inap_drpr (Tindakan USG Ranap Dokter & Paramedis)
            if (!selectedStatus.equalsIgnoreCase("Ralan") && !selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (rawat_inap_drpr.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan.nm_perawatan like ?) ";
                }

                String q = "select ifnull(rawat_inap_drpr.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "'Ranap' as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(rawat_inap_drpr.tgl_perawatan,' ',rawat_inap_drpr.jam_rawat) as tgl_periksa, " +
                    "ifnull(jns_perawatan.nm_perawatan,'') as nm_perawatan, " +
                    "rawat_inap_drpr.kd_jenis_prw, '' as noorder " +
                    "from rawat_inap_drpr " +
                    "inner join reg_periksa on rawat_inap_drpr.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "inner join jns_perawatan on jns_perawatan.kd_jenis_prw=rawat_inap_drpr.kd_jenis_prw " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "where (rawat_inap_drpr.tgl_perawatan between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    "and (jns_perawatan.nm_perawatan like '%USG%' or jns_perawatan.nm_perawatan like '%SONO%') " +
                    cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 6. Dari permintaan_radiologi (Order Permintaan Radiologi/USG)
            {
                String statusCond = "";
                if (selectedStatus.equalsIgnoreCase("Ralan")) {
                    statusCond = "and (permintaan_radiologi.status='Ralan' or reg_periksa.status_lanjut='Ralan') ";
                } else if (selectedStatus.equalsIgnoreCase("Ranap")) {
                    statusCond = "and (permintaan_radiologi.status='Ranap' or reg_periksa.status_lanjut='Ranap') ";
                }

                String jenisCond = "";
                if (selectedPemeriksaan.equalsIgnoreCase("USG")) {
                    jenisCond = "and (jns_perawatan_radiologi.nm_perawatan like '%USG%' or jns_perawatan_radiologi.nm_perawatan like '%SONO%') ";
                } else if (selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                    jenisCond = "and not (jns_perawatan_radiologi.nm_perawatan like '%USG%' or jns_perawatan_radiologi.nm_perawatan like '%SONO%') ";
                }

                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (permintaan_radiologi.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or jns_perawatan_radiologi.nm_perawatan like ?) ";
                }

                String q = "select ifnull(permintaan_radiologi.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "if(ifnull(permintaan_radiologi.status,'')<>'', permintaan_radiologi.status, reg_periksa.status_lanjut) as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "concat(if(permintaan_radiologi.tgl_hasil='0000-00-00',permintaan_radiologi.tgl_permintaan,permintaan_radiologi.tgl_hasil),' ',if(permintaan_radiologi.jam_hasil='00:00:00',permintaan_radiologi.jam_permintaan,permintaan_radiologi.jam_hasil)) as tgl_periksa, " +
                    "ifnull(jns_perawatan_radiologi.nm_perawatan,'') as nm_perawatan, " +
                    "permintaan_pemeriksaan_radiologi.kd_jenis_prw, ifnull(permintaan_radiologi.noorder,'') as noorder " +
                    "from permintaan_radiologi " +
                    "inner join permintaan_pemeriksaan_radiologi on permintaan_pemeriksaan_radiologi.noorder=permintaan_radiologi.noorder " +
                    "inner join reg_periksa on permintaan_radiologi.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "left join jns_perawatan_radiologi on jns_perawatan_radiologi.kd_jenis_prw=permintaan_pemeriksaan_radiologi.kd_jenis_prw " +
                    "where (permintaan_radiologi.tgl_permintaan between ? and ? or permintaan_radiologi.tgl_hasil between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    statusCond + jenisCond + cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            // 7. Dari hasil_pemeriksaan_usg (Hasil USG Kebidanan / ANC)
            if (!selectedPemeriksaan.equalsIgnoreCase("Radiologi")) {
                String statusCond = "";
                if (selectedStatus.equalsIgnoreCase("Ralan")) {
                    statusCond = "and reg_periksa.status_lanjut='Ralan' ";
                } else if (selectedStatus.equalsIgnoreCase("Ranap")) {
                    statusCond = "and reg_periksa.status_lanjut='Ranap' ";
                }

                String cariCond = "";
                if (!keyword.equals("")) {
                    cariCond = "and (hasil_pemeriksaan_usg.no_rawat like ? or reg_periksa.no_rkm_medis like ? or " +
                               "pasien.nm_pasien like ? or pasien.no_ktp like ? or hasil_pemeriksaan_usg.diagnosa_klinis like ?) ";
                }

                String q = "select ifnull(hasil_pemeriksaan_usg.no_rawat,'') as no_rawat, ifnull(reg_periksa.no_rkm_medis,'') as no_rkm_medis, " +
                    "ifnull(pasien.nm_pasien,'') as nm_pasien, ifnull(pasien.no_ktp,'') as no_ktp, " +
                    "reg_periksa.status_lanjut as stts_rawat, " +
                    "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, " +
                    "date_format(hasil_pemeriksaan_usg.tanggal,'%Y-%m-%d %H:%i:%s') as tgl_periksa, " +
                    "'USG Kebidanan / ANC' as nm_perawatan, " +
                    "'USG-ANC' as kd_jenis_prw, '' as noorder " +
                    "from hasil_pemeriksaan_usg " +
                    "inner join reg_periksa on hasil_pemeriksaan_usg.no_rawat=reg_periksa.no_rawat " +
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis " +
                    "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat " +
                    "where (date(hasil_pemeriksaan_usg.tanggal) between ? and ? or reg_periksa.tgl_registrasi between ? and ?) " +
                    statusCond + cariCond;

                queries.add(q);
                params.add(tgl1);
                params.add(tgl2);
                params.add(tgl1);
                params.add(tgl2);
                if (!keyword.equals("")) {
                    String c = "%" + keyword + "%";
                    params.add(c); params.add(c); params.add(c); params.add(c); params.add(c);
                }
            }

            String finalSql = String.join(" union ", queries) + " order by tgl_periksa desc, no_rawat desc";

            ps = koneksi.prepareStatement(finalSql);
            try {
                for (int idx = 0; idx < params.size(); idx++) {
                    ps.setObject(idx + 1, params.get(idx));
                }

                rs = ps.executeQuery();
                while (rs.next()) {
                    String noRw = rs.getString("no_rawat");
                    String noRm = rs.getString("no_rkm_medis");
                    String nmPasien = rs.getString("nm_pasien");
                    String noKtp = rs.getString("no_ktp");
                    String sttsRawat = rs.getString("stts_rawat");
                    String idEncounter = rs.getString("id_encounter");
                    String tglPrks = rs.getString("tgl_periksa");
                    String nmPerawatan = rs.getString("nm_perawatan");
                    String kdJenisPrw = rs.getString("kd_jenis_prw");
                    String noOrder = rs.getString("noorder");
                    if (kdJenisPrw == null || kdJenisPrw.trim().equals("")) {
                        kdJenisPrw = "USG-ANC";
                    }
                    if (noOrder == null) {
                        noOrder = "";
                    }

                    String idServiceRequest = Sequel.cariIsi("select id_servicerequest from satu_sehat_radiologi_usg where no_rawat=? and kd_jenis_prw=? limit 1", noRw, kdJenisPrw);
                    String idObservation = Sequel.cariIsi("select id_observation from satu_sehat_radiologi_usg where no_rawat=? and kd_jenis_prw=? limit 1", noRw, kdJenisPrw);
                    String idDiagnosticReport = Sequel.cariIsi("select id_diagnosticreport from satu_sehat_radiologi_usg where no_rawat=? and kd_jenis_prw=? limit 1", noRw, kdJenisPrw);
                    String idDevice = SatuSehatAlkesHelper.getId(koneksi, noRw, "id_device");
                    String idDeviceRequest = SatuSehatAlkesHelper.getId(koneksi, noRw, "id_device_request");
                    String idDeviceUse = SatuSehatAlkesHelper.getId(koneksi, noRw, "id_device_use_statement");
                    if (!noOrder.equals("")) {
                        if (idServiceRequest.equals("")) {
                            idServiceRequest = Sequel.cariIsi("select id_servicerequest from satu_sehat_servicerequest_radiologi where noorder=? and kd_jenis_prw=? limit 1", noOrder, kdJenisPrw);
                        }
                        if (idObservation.equals("")) {
                            idObservation = Sequel.cariIsi("select id_observation from satu_sehat_observation_radiologi where noorder=? and kd_jenis_prw=? limit 1", noOrder, kdJenisPrw);
                        }
                        if (idDiagnosticReport.equals("")) {
                            idDiagnosticReport = Sequel.cariIsi("select id_diagnosticreport from satu_sehat_diagnosticreport_radiologi where noorder=? and kd_jenis_prw=? limit 1", noOrder, kdJenisPrw);
                        }
                    }

                    String defaultModality = "US";
                    String nmUpper = nmPerawatan.toUpperCase();
                    if (nmUpper.contains("USG") || nmUpper.contains("SONO")) {
                        defaultModality = "US";
                    } else if (nmUpper.contains("CT") || nmUpper.contains("SCAN")) {
                        defaultModality = "CT";
                    } else if (nmUpper.contains("MR") || nmUpper.contains("MRI")) {
                        defaultModality = "MR";
                    } else if (nmUpper.contains("RONTGEN") || nmUpper.contains("THORAX") || nmUpper.contains("FOTO") || nmUpper.contains("X-RAY") || nmUpper.contains("CR") || nmUpper.contains("DR") || nmUpper.contains("EKG")) {
                        defaultModality = "DX";
                    }

                    JsonNode orthancSeries = null;
                    try {
                        orthancSeries = apiDicom.AmbilSeries(noRm, tgl1.replaceAll("-", ""), tgl2.replaceAll("-", ""));
                    } catch (Exception ex) {
                        System.out.println("Error AmbilSeries Orthanc: " + ex);
                    }

                    if (orthancSeries != null && orthancSeries.isArray() && orthancSeries.size() > 0) {
                        for (JsonNode list : orthancSeries) {
                            String studyId = list.path("ID").asText();
                            for (JsonNode sublist : list.path("Series")) {
                                String seriesId = sublist.asText();

                                String modality = defaultModality;
                                try {
                                    JsonNode seriesDetail = apiDicom.AmbilDetailSeries(seriesId);
                                    if (seriesDetail != null && seriesDetail.has("MainDicomTags") && seriesDetail.path("MainDicomTags").has("Modality")) {
                                        modality = seriesDetail.path("MainDicomTags").path("Modality").asText();
                                    }
                                } catch (Exception ex) {
                                    System.out.println("Error AmbilDetailSeries Orthanc: " + ex);
                                }

                                String idImagingStudy = Sequel.cariIsi("select id_imagingstudy from satu_sehat_imagingstudy where no_rawat=? and id_studies=? and id_series=?", noRw, studyId, seriesId);

                                tabMode.addRow(new Object[]{
                                    false, noRw, noRm, nmPasien, noKtp,
                                    sttsRawat, idEncounter, tglPrks, nmPerawatan,
                                    studyId, seriesId, modality, idImagingStudy,
                                    kdJenisPrw, noOrder, idServiceRequest, idObservation, idDiagnosticReport,
                                    idDevice, idDeviceRequest, idDeviceUse
                                });
                            }
                        }
                    } else {
                        // Fallback row if DICOM study is not yet in Orthanc
                        String idImagingStudy = Sequel.cariIsi("select id_imagingstudy from satu_sehat_imagingstudy where no_rawat=?", noRw);
                        tabMode.addRow(new Object[]{
                            false, noRw, noRm, nmPasien, noKtp,
                            sttsRawat, idEncounter, tglPrks, nmPerawatan,
                            "-", "-", defaultModality, idImagingStudy,
                            kdJenisPrw, noOrder, idServiceRequest, idObservation, idDiagnosticReport,
                            idDevice, idDeviceRequest, idDeviceUse
                        });
                    }
                }
            } catch (Exception e) {
                System.out.println("Notif Tampil Error: " + e);
            } finally {
                if (rs != null) rs.close();
                if (ps != null) ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Error: " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    public void isCek() {
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_imagingstudy());
        BtnCetak.setEnabled(akses.getsatu_sehat_kirim_imagingstudy());
        if (BtnUploadJpg != null) {
            BtnUploadJpg.setEnabled(akses.getsatu_sehat_kirim_imagingstudy() || akses.getperiksa_radiologi());
        }
    }

    private widget.Button BtnUploadJpg;

    private void initUploadJpgButton() {
        BtnUploadJpg = new widget.Button();
        BtnUploadJpg.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/plus_16.png")));
        BtnUploadJpg.setMnemonic('U');
        BtnUploadJpg.setText("Upload JPG/PNG");
        BtnUploadJpg.setToolTipText("Konversi JPG/PNG hasil Radiologi/USG non-DICOM ke Orthanc (Alt+U)");
        BtnUploadJpg.setName("BtnUploadJpg");
        BtnUploadJpg.setPreferredSize(new java.awt.Dimension(135, 30));
        BtnUploadJpg.addActionListener(evt -> bukaUploadJpg());
        panelGlass8.add(BtnUploadJpg, 3);

        javax.swing.JMenuItem ppUploadJpg = new javax.swing.JMenuItem();
        ppUploadJpg.setBackground(new java.awt.Color(255, 255, 254));
        ppUploadJpg.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppUploadJpg.setForeground(new java.awt.Color(50, 50, 50));
        ppUploadJpg.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/plus_16.png")));
        ppUploadJpg.setText("Upload JPG/PNG ke Orthanc");
        ppUploadJpg.setPreferredSize(new java.awt.Dimension(190, 26));
        ppUploadJpg.addActionListener(evt -> bukaUploadJpg());
        jPopupMenu1.add(ppUploadJpg);
    }

    private void bukaUploadJpg() {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            DlgInputHasilRadiologiLuar dlg = new DlgInputHasilRadiologiLuar(null, true);
            dlg.isCek();
            int row = tbObat.getSelectedRow();
            if (row >= 0) {
                dlg.setDataAwal(
                    String.valueOf(tbObat.getValueAt(row, 1)),
                    String.valueOf(tbObat.getValueAt(row, 2)),
                    String.valueOf(tbObat.getValueAt(row, 3)),
                    String.valueOf(tbObat.getValueAt(row, 11)),
                    String.valueOf(tbObat.getValueAt(row, 8)),
                    String.valueOf(tbObat.getValueAt(row, 7)),
                    String.valueOf(tbObat.getValueAt(row, 13)),
                    String.valueOf(tbObat.getValueAt(row, 14))
                );
            }
            dlg.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
            dlg.setLocationRelativeTo(internalFrame1);
            dlg.setVisible(true);
            tampil();
        } finally {
            this.setCursor(Cursor.getDefaultCursor());
        }
    }

    public JTable getTable() {
        return tbObat;
    }

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimImagingStudy dialog = new SatuSehatKirimImagingStudy(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

        private void BtnBelumKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnBelumKirimActionPerformed
        for (i = 0; i < tbObat.getRowCount(); i++) {
            boolean missingImg = tbObat.getValueAt(i, 12) == null || tbObat.getValueAt(i, 12).toString().trim().equals("");
            boolean missingSr = tbObat.getValueAt(i, 15) == null || tbObat.getValueAt(i, 15).toString().trim().equals("");
            boolean missingObs = tbObat.getValueAt(i, 16) == null || tbObat.getValueAt(i, 16).toString().trim().equals("");
            boolean missingDr = tbObat.getValueAt(i, 17) == null || tbObat.getValueAt(i, 17).toString().trim().equals("");
            boolean missingDev = tbObat.getValueAt(i, 18) == null || tbObat.getValueAt(i, 18).toString().trim().equals("");
            boolean missingDevReq = tbObat.getValueAt(i, 19) == null || tbObat.getValueAt(i, 19).toString().trim().equals("");
            boolean missingDevUse = tbObat.getValueAt(i, 20) == null || tbObat.getValueAt(i, 20).toString().trim().equals("");
            if (missingImg || missingSr || missingObs || missingDr || missingDev || missingDevReq || missingDevUse) {
                tbObat.setValueAt(true, i, 0);
            } else {
                tbObat.setValueAt(false, i, 0);
            }
        }
    }//GEN-LAST:event_BtnBelumKirimActionPerformed

    private void ppResetStatusActionPerformed(java.awt.event.ActionEvent evt) {
        int selectedCount = 0;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                selectedCount++;
            }
        }
        if (selectedCount == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, silakan centang baris yang ingin di-reset status kirimnya terlebih dahulu..!!");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(null,
            "Reset status kirim lokal untuk " + selectedCount + " baris terpilih?\nData tracking lokal akan dikosongkan agar bisa dikirim ulang.",
            "Konfirmasi Reset Status", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                String noRw = tbObat.getValueAt(i, 1).toString();
                String studyId = tbObat.getValueAt(i, 9).toString();
                String seriesId = tbObat.getValueAt(i, 10).toString();
                String kdPrw = tbObat.getValueAt(i, 13).toString();
                String noOrder = tbObat.getValueAt(i, 14).toString();
                if (!studyId.equals("-") && !seriesId.equals("-")) {
                    Sequel.queryu2("delete from satu_sehat_imagingstudy where no_rawat=? and id_studies=? and id_series=?", 3, new String[]{noRw, studyId, seriesId});
                } else {
                    Sequel.queryu2("delete from satu_sehat_imagingstudy where no_rawat=?", 1, new String[]{noRw});
                }
                Sequel.queryu2("delete from satu_sehat_radiologi_usg where no_rawat=? and kd_jenis_prw=?", 2, new String[]{noRw, kdPrw});
                Sequel.queryu2("delete from satu_sehat_alkes where no_rawat=?", 1, new String[]{noRw});
                if (!noOrder.equals("")) {
                    Sequel.queryu2("delete from satu_sehat_diagnosticreport_radiologi where noorder=? and kd_jenis_prw=?", 2, new String[]{noOrder, kdPrw});
                    Sequel.queryu2("delete from satu_sehat_observation_radiologi where noorder=? and kd_jenis_prw=?", 2, new String[]{noOrder, kdPrw});
                    Sequel.queryu2("delete from satu_sehat_servicerequest_radiologi where noorder=? and kd_jenis_prw=?", 2, new String[]{noOrder, kdPrw});
                }
            }
        }
        tampil();
        JOptionPane.showMessageDialog(null, "Status kirim lokal berhasil di-reset untuk " + selectedCount + " baris.");
    }

    private void ensureRadiologiUsgTable() {
        // Pembuatan tabel dipindahkan ke create_tables_from_src.sql
    }

    private void BtnBelumKirimKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnBelumKirimKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnBelumKirimActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnCari, BtnKirim);
        }
    }//GEN-LAST:event_BtnBelumKirimKeyPressed

    //GEN-BEGIN:variables
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnCetak;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.ComboBox CmbPemeriksaan;
    private widget.ComboBox CmbStatus;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel10;
    private widget.Label jLabel11;
    private widget.Label jLabel19;
    private widget.Label jLabel21;
    private widget.Label jLabel6;
    private widget.Label jLabel7;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private javax.swing.JMenuItem ppResetStatus;
    private widget.Table tbObat;
    // End of variables declaration//GEN-END:variables
}

