/*
  By Mas Elkhanza
  Pengiriman Resource NutritionOrder (Order Diet Nutrisi Pasien Rawat Inap) SATUSEHAT FHIR.
  Sumber data: detail_beri_diet (per hari+waktu makan) + jam_diet_pasien (jadwal) + diet + satu_sehat_mapping_diet (kode SNOMED).
  Tracking: satu_sehat_nutrition_order (TERPISAH dari satu_sehat_diet, yang dipakai SatuSehatKirimDiet.java
  untuk kirim Composition dari catatan_adime_gizi — dua resource FHIR berbeda, jangan disatukan trackingnya).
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
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import javax.swing.JOptionPane;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 *
 * @author dosen
 */
public final class SatuSehatKirimNutritionOrder extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi=koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i=0;
    private String link="",json="",idpasien="",idpraktisi="";
    private ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat=new SatuSehatCekNIK();

    /** Creates new form SatuSehatKirimNutritionOrder
     * @param parent
     * @param modal */
    public SatuSehatKirimNutritionOrder(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10,2);
        setSize(950,674);

        tabMode=new DefaultTableModel(null,new String[]{
                "P","Tanggal","No.Rawat","No.RM","Nama Pasien","No.KTP Pasien","ID Encounter",
                "Jenis Diet","Nama DPJP","No.KTP DPJP","ID NutritionOrder","Status Kirim"
            }){
              @Override public boolean isCellEditable(int rowIndex, int colIndex){
                boolean a = false;
                if (colIndex==0) {
                    a=true;
                }
                return a;
             }
             Class[] types = new Class[] {
                 java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
             };
             @Override
             public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
             }
        };
        tbDiet.setModel(tabMode);
        tbDiet.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbDiet.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 12; i++) {
            javax.swing.table.TableColumn column = tbDiet.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(20);
            }else if(i==1){
                column.setPreferredWidth(85);
            }else if(i==2){
                column.setPreferredWidth(120);
            }else if(i==3){
                column.setPreferredWidth(80);
            }else if(i==4){
                column.setPreferredWidth(160);
            }else if(i==5){
                column.setPreferredWidth(110);
            }else if(i==6){
                column.setPreferredWidth(130);
            }else if(i==7){
                column.setPreferredWidth(220);
            }else if(i==8){
                column.setPreferredWidth(140);
            }else if(i==9){
                column.setPreferredWidth(110);
            }else if(i==10){
                column.setPreferredWidth(180);
            }else if(i==11){
                column.setPreferredWidth(110);
            }
        }
        tbDiet.setDefaultRenderer(Object.class, new WarnaTable());

        TCari.setDocument(new batasInput((byte)100).getKata(TCari));

        try {
            link=koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : "+e);
        }

        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet styleSheet = kit.getStyleSheet();
        styleSheet.addRule(".isi td{font: 8.5px tahoma;}");
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);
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
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbDiet = new widget.Table();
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

        jPopupMenu1.setName("jPopupMenu1"); // NOI18N

        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setName("ppPilihSemua"); // NOI18N
        ppPilihSemua.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihSemuaActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihSemua);

        ppBersihkan.setText("Hilangkan Pilihan");
        ppBersihkan.setName("ppBersihkan"); // NOI18N
        ppBersihkan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppBersihkanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML"); // NOI18N

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman NutritionOrder SATUSEHAT (Rawat Inap) ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50,50,50))); // NOI18N
        internalFrame1.setName("internalFrame1"); // NOI18N
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll"); // NOI18N
        Scroll.setOpaque(true);

        tbDiet.setComponentPopupMenu(jPopupMenu1);
        tbDiet.setName("tbDiet"); // NOI18N
        Scroll.setViewportView(tbDiet);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3"); // NOI18N
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8"); // NOI18N
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7"); // NOI18N
        jLabel7.setPreferredSize(new java.awt.Dimension(53, 23));
        panelGlass8.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount"); // NOI18N
        LCount.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass8.add(LCount);

        BtnAll.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png"))); // NOI18N
        BtnAll.setMnemonic('M');
        BtnAll.setText("Semua");
        BtnAll.setToolTipText("Alt+M");
        BtnAll.setName("BtnAll"); // NOI18N
        BtnAll.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnAllActionPerformed(evt);
            }
        });
        BtnAll.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnAllKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnAll);

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); // NOI18N
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim/Update");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim"); // NOI18N
        BtnKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        BtnKirim.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnKirimKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); // NOI18N
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint"); // NOI18N
        BtnPrint.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnPrint.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPrintActionPerformed(evt);
            }
        });
        BtnPrint.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnPrintKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png"))); // NOI18N
        BtnKeluar.setMnemonic('X');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+X");
        BtnKeluar.setName("BtnKeluar"); // NOI18N
        BtnKeluar.setPreferredSize(new java.awt.Dimension(90, 30));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        BtnKeluar.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnKeluarKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9"); // NOI18N
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl. Diet :");
        jLabel15.setName("jLabel15"); // NOI18N
        jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1"); // NOI18N
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17"); // NOI18N
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2"); // NOI18N
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16"); // NOI18N
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); // NOI18N
        TCari.setPreferredSize(new java.awt.Dimension(160, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); // NOI18N
        BtnCari.setMnemonic('6');
        BtnCari.setText("Tampilkan");
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari"); // NOI18N
        BtnCari.setPreferredSize(new java.awt.Dimension(100, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        BtnCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnCariKeyPressed(evt);
            }
        });
        panelGlass9.add(BtnCari);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihSemuaActionPerformed
        for(i=0;i<tbDiet.getRowCount();i++){
            tbDiet.setValueAt(true,i,0);
        }
    }//GEN-LAST:event_ppPilihSemuaActionPerformed

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppBersihkanActionPerformed
        for(i=0;i<tbDiet.getRowCount();i++){
            tbDiet.setValueAt(false,i,0);
        }
    }//GEN-LAST:event_ppBersihkanActionPerformed

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAllActionPerformed
        TCari.setText("");
        tampil();
    }//GEN-LAST:event_BtnAllActionPerformed

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnAllKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            TCari.setText("");
            tampil();
        }else{
            Valid.pindah(evt, BtnCari, BtnKirim);
        }
    }//GEN-LAST:event_BtnAllKeyPressed

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnCariActionPerformed
        tampil();
    }//GEN-LAST:event_BtnCariActionPerformed

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnCariKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            tampil();
        }else{
            Valid.pindah(evt, TCari, BtnAll);
        }
    }//GEN-LAST:event_BtnCariKeyPressed

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_TCariKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_ENTER){
            tampil();
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_DOWN){
            BtnCari.requestFocus();
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_UP){
            BtnKeluar.requestFocus();
        }
    }//GEN-LAST:event_TCariKeyPressed

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKirimActionPerformed
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        for(i=0;i<tbDiet.getRowCount();i++){
            if(tbDiet.getValueAt(i,0).toString().equals("true")){
                String noRawat=tbDiet.getValueAt(i,2).toString();
                String noRmPasien=tbDiet.getValueAt(i,3).toString();
                String noKtpPasien=tbDiet.getValueAt(i,5).toString();
                String idEncounter=tbDiet.getValueAt(i,6).toString();
                if(idEncounter.equals("")){
                    continue;
                }
                String tanggal=tbDiet.getValueAt(i,1).toString();
                String tanggalKey=tanggal.length()>=10?tanggal.substring(0,10):tanggal;
                String namaPasien=tbDiet.getValueAt(i,4).toString();
                String jenisDiet=tbDiet.getValueAt(i,7).toString();
                String namaDokter=tbDiet.getValueAt(i,8).toString();
                String ktpDokter=tbDiet.getValueAt(i,9).toString();
                String idExisting=tbDiet.getValueAt(i,10).toString();
                try {
                    idpasien=cekViaSatuSehat.resolvePatientIHS(noRawat,noRmPasien,noKtpPasien,namaPasien);
                    if(idpasien==null||idpasien.trim().isEmpty()) continue;
                    idpraktisi=(ktpDokter.equals("")||ktpDokter.equals("-"))?"":cekViaSatuSehat.tampilIDParktisi(ktpDokter);
                    try{
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer "+api.TokenSatuSehat());

                        String ordererJson=idpraktisi.equals("")?"":
                            ",\"orderer\":{\"reference\":\"Practitioner/"+idpraktisi+"\",\"display\":\""+jsonEscape(namaDokter)+"\"}";
                        String oralDietJson=getOralDietBlock(noRawat,tanggalKey,jenisDiet);
                        boolean isUpdate=!idExisting.equals("");

                        json = "{" +
                                    "\"resourceType\" : \"NutritionOrder\"," +
                                    (isUpdate?"\"id\" : \""+idExisting+"\",":"") +
                                    "\"status\" : \"active\"," +
                                    "\"intent\" : \"order\"," +
                                    "\"patient\" : {" +
                                        "\"reference\" : \"Patient/"+idpasien+"\"," +
                                        "\"display\" : \""+jsonEscape(namaPasien)+"\"" +
                                    "}," +
                                    "\"encounter\" : {" +
                                        "\"reference\" : \"Encounter/"+idEncounter+"\"" +
                                    "}," +
                                    "\"dateTime\" : \""+tanggalKey+"T00:00:00+07:00\"" +
                                    ordererJson+"," +
                                    oralDietJson +
                                "}";

                        String url=link+"/NutritionOrder"+(isUpdate?"/"+idExisting:"");
                        System.out.println("URL : "+url);
                        System.out.println("Request JSON : "+json);
                        requestEntity = new HttpEntity(json,headers);
                        json=api.getRest().exchange(url, isUpdate?HttpMethod.PUT:HttpMethod.POST, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : "+json);
                        root = mapper.readTree(json);
                        response = root.path("id");
                        if(!response.asText().equals("")){
                            boolean tersimpan;
                            if(isUpdate){
                                tersimpan=Sequel.mengedittf("satu_sehat_nutrition_order","no_rawat=? and tanggal=?","id_nutrition_order=?",
                                    3,new String[]{response.asText(),noRawat,tanggalKey});
                            }else{
                                tersimpan=Sequel.menyimpantf2("satu_sehat_nutrition_order","?,?,?","Diet/Gizi",3,new String[]{
                                    noRawat,tanggalKey,response.asText()
                                });
                            }
                            if(tersimpan==true){
                                tbDiet.setValueAt(response.asText(),i,10);
                                tbDiet.setValueAt("Sudah Terkirim",i,11);
                                tbDiet.setValueAt(false,i,0);
                            }
                        }
                    }catch(Exception e){
                        System.out.println("Notifikasi Bridging : "+e);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : "+e);
                }
            }
        }
        this.setCursor(Cursor.getDefaultCursor());
    }//GEN-LAST:event_BtnKirimActionPerformed

    private void BtnKirimKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnKirimKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnKirimActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnAll, BtnPrint);
        }
    }//GEN-LAST:event_BtnKirimKeyPressed

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnPrintActionPerformed
        if(tabMode.getRowCount()==0){
            fungsi.validasi.showMessage("Maaf, data sudah habis...");
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try{
            StringBuilder htmlContent = new StringBuilder();
            htmlContent.append(
                "<tr class='isi'>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jenis Diet</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>DPJP</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>"+
                "</tr>"
            );
            for (i = 0; i < tbDiet.getRowCount(); i++) {
                htmlContent.append(
                    "<tr class='isi'>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,1).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,2).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,3).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,4).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,7).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,8).toString()+"</td>"+
                        "<td valign='top'>"+tbDiet.getValueAt(i,11).toString()+"</td>"+
                    "</tr>");
            }
            LoadHTML.setText(
                "<html><table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
                    htmlContent.toString()+
                "</table></html>"
            );
            File f = new File("DataSatuSehatNutritionOrder.html");
            BufferedWriter bw = new BufferedWriter(new FileWriter(f));
            bw.write(LoadHTML.getText());
            bw.close();
            Desktop.getDesktop().browse(f.toURI());
        }catch(Exception e){
            System.out.println("Notif Cetak : "+e);
        }
        this.setCursor(Cursor.getDefaultCursor());
    }//GEN-LAST:event_BtnPrintActionPerformed

    private void BtnPrintKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnPrintKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnPrintActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnKirim, BtnKeluar);
        }
    }//GEN-LAST:event_BtnPrintKeyPressed

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKeluarActionPerformed
        dispose();
    }//GEN-LAST:event_BtnKeluarActionPerformed

    private void BtnKeluarKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnKeluarKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            dispose();
        }else{
            Valid.pindah(evt, BtnPrint, TCari);
        }
    }//GEN-LAST:event_BtnKeluarKeyPressed

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimNutritionOrder dialog = new SatuSehatKirimNutritionOrder(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private widget.Button BtnAll;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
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
    private widget.Table tbDiet;
    // End of variables declaration//GEN-END:variables

    public void isCek(){
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_diet());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_diet());
    }

    private void tampil() {
        Valid.tabelKosong(tabMode);
        try{
            ps=koneksi.prepareStatement(
                   "select dbd.no_rawat, dbd.tanggal, reg_periksa.no_rkm_medis, pasien.nm_pasien, pasien.no_ktp, "+
                   "ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter, "+
                   "ifnull(dokter.nm_dokter,'') as nm_dokter, ifnull(pegawai.no_ktp,'') as ktp_dokter, "+
                   "ifnull(satu_sehat_nutrition_order.id_nutrition_order,'') as id_nutrition_order, "+
                   "ifnull((select group_concat(distinct diet.nama_diet separator ', ') from detail_beri_diet d2 "+
                   "inner join diet on diet.kd_diet=d2.kd_diet where d2.no_rawat=dbd.no_rawat and d2.tanggal=dbd.tanggal),'') as jenis_diet "+
                   "from (select distinct no_rawat, tanggal from detail_beri_diet) dbd "+
                   "inner join reg_periksa on reg_periksa.no_rawat=dbd.no_rawat "+
                   "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join kamar_inap on kamar_inap.no_rawat=dbd.no_rawat "+
                   "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=dbd.no_rawat "+
                   "left join dokter on dokter.kd_dokter=(select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=dbd.no_rawat limit 1) "+
                   "left join pegawai on pegawai.nik=dokter.kd_dokter "+
                   "left join satu_sehat_nutrition_order on satu_sehat_nutrition_order.no_rawat=dbd.no_rawat and satu_sehat_nutrition_order.tanggal=dbd.tanggal "+
                   "where dbd.tanggal between ? and ? "+
                   (TCari.getText().trim().equals("")?"":"and (dbd.no_rawat like ? or reg_periksa.no_rkm_medis like ? or pasien.nm_pasien like ?) ")+
                   "order by dbd.tanggal, dbd.no_rawat");
            try {
                ps.setString(1,Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(2,Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!TCari.getText().trim().equals("")){
                    ps.setString(3,"%"+TCari.getText().trim()+"%");
                    ps.setString(4,"%"+TCari.getText().trim()+"%");
                    ps.setString(5,"%"+TCari.getText().trim()+"%");
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    String idNutOrder=rs.getString("id_nutrition_order");
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tanggal"),rs.getString("no_rawat"),rs.getString("no_rkm_medis"),
                        rs.getString("nm_pasien"),rs.getString("no_ktp"),rs.getString("id_encounter"),
                        rs.getString("jenis_diet"),rs.getString("nm_dokter"),rs.getString("ktp_dokter"),
                        idNutOrder,idNutOrder.equals("")?"Belum Terkirim":"Sudah Terkirim"
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif : "+e);
            } finally{
                if(rs!=null){
                    rs.close();
                }
                if(ps!=null){
                    ps.close();
                }
            }
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
        }
        LCount.setText(""+tabMode.getRowCount());
    }

    /** Bangun fragment JSON oralDiet dari detail_beri_diet (hari itu) + satu_sehat_mapping_diet (SNOMED) + jam_diet_pasien.
     *  Dedupe kd_diet buat type[], dedupe jam buat schedule.timeOfDay[].
     *  Kalau tidak ada satupun kd_diet yang punya mapping SNOMED: fallback ke oralDiet.instruction (teks jenisDietFallback). */
    private String getOralDietBlock(String noRawat, String tanggal, String jenisDietFallback) {
        return buildOralDietBlock(koneksi, noRawat, tanggal, jenisDietFallback);
    }

    /** Membangun blok oralDiet FHIR NutritionOrder dari detail_beri_diet + satu_sehat_mapping_diet. */
    public static String buildOralDietBlock(Connection kon, String noRawat, String tanggal, String jenisDietFallback) {
        StringBuilder types = new StringBuilder();
        LinkedHashSet<String> jamSet = new LinkedHashSet<>();
        int jumlahType = 0;
        PreparedStatement ps2 = null;
        ResultSet rs2 = null;
        try {
            ps2 = kon.prepareStatement(
                "select distinct dbd.kd_diet, m.kode_snomed, m.display_snomed, jdp.jam "+
                "from detail_beri_diet dbd "+
                "left join satu_sehat_mapping_diet m on m.kd_diet=dbd.kd_diet "+
                "left join jam_diet_pasien jdp on jdp.waktu=dbd.waktu "+
                "where dbd.no_rawat=? and dbd.tanggal=?");
            ps2.setString(1, noRawat);
            ps2.setString(2, tanggal);
            rs2 = ps2.executeQuery();
            LinkedHashSet<String> kdSeen = new LinkedHashSet<>();
            while (rs2.next()) {
                String kode = rs2.getString("kode_snomed");
                String kdDiet = rs2.getString("kd_diet");
                if (kode != null && !kode.trim().equals("") && !kdSeen.contains(kdDiet)) {
                    kdSeen.add(kdDiet);
                    if (jumlahType > 0) {
                        types.append(",");
                    }
                    types.append("{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"")
                         .append(jsonEscapeStatic(kode)).append("\",\"display\":\"")
                         .append(jsonEscapeStatic(rs2.getString("display_snomed"))).append("\"}]}");
                    jumlahType++;
                }
                String jam = rs2.getString("jam");
                if (jam != null && !jam.trim().equals("")) {
                    jamSet.add(jam.trim() + ":00");
                }
            }
        } catch (Exception e) {
            System.out.println("Notif OralDiet : " + e);
        } finally {
            try { if (rs2 != null) { rs2.close(); } } catch (Exception e) {}
            try { if (ps2 != null) { ps2.close(); } } catch (Exception e) {}
        }

        if (jumlahType == 0) {
            return "\"oralDiet\":{\"instruction\":\"" + jsonEscapeStatic(jenisDietFallback) + "\"}";
        }
        StringBuilder out = new StringBuilder("\"oralDiet\":{\"type\":[").append(types).append("]");
        if (!jamSet.isEmpty()) {
            out.append(",\"schedule\":[{\"repeat\":{\"timeOfDay\":[");
            int j = 0;
            for (String jam : jamSet) {
                if (j++ > 0) {
                    out.append(",");
                }
                out.append("\"").append(jam).append("\"");
            }
            out.append("]}}]");
        }
        out.append("}");
        return out.toString();
    }

    private String jsonEscape(String s) {
        return jsonEscapeStatic(s);
    }

    private static String jsonEscapeStatic(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ").replace("\t", " ");
    }
}
