/*
  By Mas Elkhanza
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
import java.awt.Desktop;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.JOptionPane;
import javax.swing.event.DocumentEvent;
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
public final class SatuSehatKirimVaksin extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi=koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;   
    private int i=0;
    private String link="",json="",idpasien="",iddokter="";
    private ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers ;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat=new SatuSehatCekNIK();   
    private StringBuilder htmlContent;   
    private javax.swing.JTabbedPane tabPane;
    private DefaultTableModel tabModePenolakan, tabModeObservasi;
    private widget.Table tbPenolakan, tbObservasi;
    private widget.ScrollPane scrollPenolakan, scrollObservasi;
    
    /** Creates new form DlgKamar
     * @param parent
     * @param modal */
    public SatuSehatKirimVaksin(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10,2);
        setSize(628,674);

        tabMode=new DefaultTableModel(null,new String[]{
                "P","Tanggal Registrasi","No.Rawat","No.RM","Nama Pasien","No.KTP Pasien","Stts Rawat","Stts Lanjut",
                "ID Encounter","Vaksin Code","Vaksin System","Kode Vaksin","Vaksin Display","Route Code","Route System",
                "Route Display","Dose Code","Dose System","Dose Unit","No.Batch","Tanggal & Jam Beri","Jml/Kps","Dosis/No",
                "ID Lokasi Satu Sehat","Nama Unit/Poli","Dokter Penanggung Jawab","No.KTP Praktisi","ID Imunisasi Satu Sehat",
                "No.Faktur","NIK Ibu"
            }){
              @Override public boolean isCellEditable(int rowIndex, int colIndex){
                boolean a = false;
                if (colIndex==0) {
                    a=true;
                }
                return a;
             }
             Class[] types = new Class[] {
                 java.lang.Boolean.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class
             };
             @Override
             public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
             }
        };
        tbObat.setModel(tabMode);

        //tbKamar.setDefaultRenderer(Object.class, new WarnaTable(panelJudul.getBackground(),tbKamar.getBackground()));
        tbObat.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        initExtraTabs();

        for (i = 0; i < 29; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(20);
            }else if(i==1){
                column.setPreferredWidth(150);
            }else if(i==2){
                column.setPreferredWidth(105);
            }else if(i==3){
                column.setPreferredWidth(70);
            }else if(i==4){
                column.setPreferredWidth(150);
            }else if(i==5){
                column.setPreferredWidth(110);
            }else if(i==6){
                column.setPreferredWidth(63);
            }else if(i==7){
                column.setPreferredWidth(63);
            }else if(i==8){
                column.setPreferredWidth(210);
            }else if(i==9){
                column.setPreferredWidth(80);
            }else if(i==10){
                column.setPreferredWidth(170);
            }else if(i==11){
                column.setPreferredWidth(80);
            }else if(i==12){
                column.setPreferredWidth(170);
            }else if(i==13){
                column.setPreferredWidth(90);
            }else if(i==14){
                column.setPreferredWidth(170);
            }else if(i==15){
                column.setPreferredWidth(170);
            }else if(i==16){
                column.setPreferredWidth(60);
            }else if(i==17){
                column.setPreferredWidth(170);
            }else if(i==18){
                column.setPreferredWidth(60);
            }else if(i==19){
                column.setPreferredWidth(70);
            }else if(i==20){
                column.setPreferredWidth(150);
            }else if(i==21){
                column.setPreferredWidth(50);
            }else if(i==22){
                column.setPreferredWidth(50);
            }else if(i==23){
                column.setPreferredWidth(210);
            }else if(i==24){
                column.setPreferredWidth(150);
            }else if(i==25){
                column.setPreferredWidth(150);
            }else if(i==26){
                column.setPreferredWidth(105);
            }else if(i==27){
                column.setPreferredWidth(210);
            }else if(i==28){
                column.setMinWidth(0);
                column.setMaxWidth(0);
            }
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());
        
        TCari.setDocument(new batasInput((byte)100).getKata(TCari));
        
        if(koneksiDB.CARICEPAT().equals("aktif")){
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampil();
                    }
                }
                @Override
                public void removeUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampil();
                    }
                }
                @Override
                public void changedUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampil();
                    }
                }
            });
        } 
        
        try {
            link=koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : "+e);
        }   
        
        HTMLEditorKit kit = new HTMLEditorKit();
        LoadHTML.setEditable(true);
        LoadHTML.setEditorKit(kit);
        StyleSheet styleSheet = kit.getStyleSheet();
        styleSheet.addRule(
                ".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                ".isi2 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#323232;}"+
                ".isi3 td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-top: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                ".isi4 td{font: 11px tahoma;height:12px;border-top: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                ".isi5 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#AA0000;}"+
                ".isi6 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#FF0000;}"+
                ".isi7 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#C8C800;}"+
                ".isi8 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#00AA00;}"+
                ".isi9 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#969696;}"
        );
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
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnKirim = new widget.Button();
        BtnUpdate = new widget.Button();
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

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML"); // NOI18N

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setIconImage(null);
        setIconImages(null);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Imunisasi Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50))); // NOI18N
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
        BtnAll.setPreferredSize(new java.awt.Dimension(100, 30));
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

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png"))); // NOI18N
        BtnKirim.setMnemonic('K');
        BtnKirim.setText("Kirim");
        BtnKirim.setToolTipText("Alt+K");
        BtnKirim.setName("BtnKirim"); // NOI18N
        BtnKirim.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnUpdate.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/edit_f2.png"))); // NOI18N
        BtnUpdate.setMnemonic('U');
        BtnUpdate.setText("Update");
        BtnUpdate.setToolTipText("Alt+U");
        BtnUpdate.setName("BtnUpdate"); // NOI18N
        BtnUpdate.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnUpdate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnUpdateActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnUpdate);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png"))); // NOI18N
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint"); // NOI18N
        BtnPrint.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnPrint.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPrintActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnPrint);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png"))); // NOI18N
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setName("BtnKeluar"); // NOI18N
        BtnKeluar.setPreferredSize(new java.awt.Dimension(100, 30));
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

        jLabel15.setText("Tgl.Registrasi :");
        jLabel15.setName("jLabel15"); // NOI18N
        jLabel15.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "14-06-2023" }));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1"); // NOI18N
        DTPCari1.setOpaque(false);
        DTPCari1.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari1);

        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("s.d.");
        jLabel17.setName("jLabel17"); // NOI18N
        jLabel17.setPreferredSize(new java.awt.Dimension(24, 23));
        panelGlass9.add(jLabel17);

        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "14-06-2023" }));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2"); // NOI18N
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16"); // NOI18N
        jLabel16.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); // NOI18N
        TCari.setPreferredSize(new java.awt.Dimension(210, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png"))); // NOI18N
        BtnCari.setMnemonic('6');
        BtnCari.setToolTipText("Alt+6");
        BtnCari.setName("BtnCari"); // NOI18N
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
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

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKeluarActionPerformed
        dispose();
    }//GEN-LAST:event_BtnKeluarActionPerformed

    private void BtnKeluarKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnKeluarKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            dispose();
        }else{Valid.pindah(evt,BtnPrint,BtnKeluar);}
    }//GEN-LAST:event_BtnKeluarKeyPressed

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnPrintActionPerformed
        if(tabPane!=null&&tabPane.getSelectedIndex()>0){
            JTable active = getActiveTable();
            if(active.getRowCount()==0){
                fungsi.validasi.showMessage("Maaf, data sudah habis. Tidak ada data yang bisa anda print...!!!!");
                TCari.requestFocus();
                return;
            }
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try{
                StringBuilder sb = new StringBuilder();
                sb.append("<tr class='isi'>");
                for(int c=1;c<active.getColumnCount();c++){
                    sb.append("<td valign='middle' bgcolor='#FFFAFA' align='center'><b>").append(active.getColumnName(c)).append("</b></td>");
                }
                sb.append("</tr>");
                for(int r=0;r<active.getRowCount();r++){
                    sb.append("<tr class='isi'>");
                    for(int c=1;c<active.getColumnCount();c++){
                        Object v = active.getValueAt(r,c);
                        sb.append("<td valign='top'>").append(v==null?"":v.toString()).append("</td>");
                    }
                    sb.append("</tr>");
                }
                File f = new File("DataSatuSehatImunisasiTab.html");
                try(BufferedWriter bw = new BufferedWriter(new FileWriter(f))){
                    bw.write("<html><head><style>.isi td{border:1px solid #e2e7dd;font:9px tahoma;padding:3px;}</style></head><body>"
                            + "<h3 style='font-family:tahoma'>" + akses.getnamars() + " - " + tabPane.getTitleAt(tabPane.getSelectedIndex()) + "</h3>"
                            + "<table border='0' cellspacing='0' cellpadding='2'>" + sb.toString() + "</table></body></html>");
                }
                Desktop.getDesktop().browse(f.toURI());
            }catch(Exception e){
                System.out.println("Notifikasi Print Tab: "+e);
            }
            this.setCursor(Cursor.getDefaultCursor());
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        if(tabMode.getRowCount()==0){
            fungsi.validasi.showMessage("Maaf, data sudah habis. Tidak ada data yang bisa anda print...!!!!");
            TCari.requestFocus();
        }else if(tabMode.getRowCount()!=0){            
            try{
                htmlContent = new StringBuilder();
                htmlContent.append(                             
                    "<tr class='isi'>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal Registrasi</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.KTP Pasien</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Stts Rawat</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Stts Lanjut</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Vaksin Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Vaksin System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kode Vaksin</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Vaksin Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dose Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dose System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dose Unit</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Batch</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal & Jam Beri</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jml/Kps</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dosis/No</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Lokasi Satu Sehat</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Unit/Poli</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dokter Penanggung Jawab</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.KTP Praktisi</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Imunisasi Satu Sehat</b></td>"+
                    "</tr>"
                );
                for (i = 0; i < tabMode.getRowCount(); i++) {
                    htmlContent.append(
                        "<tr class='isi'>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,1).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,2).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,3).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,4).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,5).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,6).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,7).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,8).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,9).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,10).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,11).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,12).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,13).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,14).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,15).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,16).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,17).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,18).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,19).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,20).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,21).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,22).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,23).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,24).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,25).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,26).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,27).toString()+"</td>"+
                            "<td valign='top'>"+tbObat.getValueAt(i,28).toString()+"</td>"+
                        "</tr>");
                }
                LoadHTML.setText(
                    "<html>"+
                      "<table width='3000px' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
                       htmlContent.toString()+
                      "</table>"+
                    "</html>"
                );

                File g = new File("file2.css");            
                BufferedWriter bg = new BufferedWriter(new FileWriter(g));
                bg.write(
                    ".isi td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-bottom: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                    ".isi2 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#323232;}"+
                    ".isi3 td{border-right: 1px solid #e2e7dd;font: 8.5px tahoma;height:12px;border-top: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                    ".isi4 td{font: 11px tahoma;height:12px;border-top: 1px solid #e2e7dd;background: #ffffff;color:#323232;}"+
                    ".isi5 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#AA0000;}"+
                    ".isi6 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#FF0000;}"+
                    ".isi7 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#C8C800;}"+
                    ".isi8 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#00AA00;}"+
                    ".isi9 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#969696;}"
                );
                bg.close();

                File f = new File("DataSatuSehatImunisasi.html");            
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
                bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                            "<table width='3000px' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                                "<tr class='isi2'>"+
                                    "<td valign='top' align='center'>"+
                                        "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                        akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                        akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                        "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT IMUNISAS<br><br></font>"+        
                                    "</td>"+
                               "</tr>"+
                            "</table>")
                );
                bw.close();                         
                Desktop.getDesktop().browse(f.toURI());
            }catch(Exception e){
                System.out.println("Notifikasi : "+e);
            }           
        }
        this.setCursor(Cursor.getDefaultCursor());       
    }//GEN-LAST:event_BtnPrintActionPerformed

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_TCariKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_ENTER){
            BtnCariActionPerformed(null);
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_DOWN){
            BtnCariActionPerformed(null);
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_UP){
            BtnKeluar.requestFocus();
        }else if(evt.getKeyCode()==KeyEvent.VK_UP){
            tbObat.requestFocus();
        }
    }//GEN-LAST:event_TCariKeyPressed

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnCariActionPerformed
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }//GEN-LAST:event_BtnCariActionPerformed

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnCariKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnCariActionPerformed(null);
        }else{
            Valid.pindah(evt,TCari,BtnPrint);
        }
    }//GEN-LAST:event_BtnCariKeyPressed

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnKirimActionPerformed
        if(tabPane!=null&&tabPane.getSelectedIndex()==1){
            kirimPenolakanVaksin();
            return;
        }
        if(tabPane!=null&&tabPane.getSelectedIndex()==2){
            kirimObservasiKipi();
            return;
        }
        StringBuilder skipped = new StringBuilder();
        for(i=0;i<tbObat.getRowCount();i++){
            if(tbObat.getValueAt(i,0).toString().equals("true")&&(!tbObat.getValueAt(i,8).toString().equals(""))&&tbObat.getValueAt(i,27).toString().equals("")){
                try {
                    if(tbObat.getValueAt(i,9).toString().trim().equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): Kode vaksin SatuSehat belum dimapping"); continue; }
                    if(tbObat.getValueAt(i,23).toString().trim().equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): ID Lokasi SatuSehat belum dimapping"); continue; }
                    String nikPasien=tbObat.getValueAt(i,5).toString();
                    String nikIbu=tbObat.getValueAt(i,29).toString();
                    idpasien=resolvePatientIHSWithBayi(tbObat.getValueAt(i,2).toString(),tbObat.getValueAt(i,3).toString(),nikPasien,tbObat.getValueAt(i,4).toString(),nikIbu);
                    if(idpasien.equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): IHS pasien tidak ditemukan"); continue; }
                    iddokter=cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i,26).toString());
                    if(iddokter.equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): IHS dokter tidak ditemukan"); continue; }
                    try{
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
                        String tglKadaluarsa=cariTglKadaluarsa(tbObat.getValueAt(i,2).toString(),tbObat.getValueAt(i,19).toString(),tbObat.getValueAt(i,11).toString(),tbObat.getValueAt(i,28).toString());
                        json = "{" +
                                    "\"resourceType\": \"Immunization\"," +
                                    "\"status\": \"completed\"," +
                                    "\"vaccineCode\": {" +
                                        "\"coding\": [" +
                                            "{" +
                                                "\"system\": \""+tbObat.getValueAt(i,10).toString()+"\"," +
                                                "\"code\": \""+tbObat.getValueAt(i,9).toString()+"\"," +
                                                "\"display\": \""+tbObat.getValueAt(i,12).toString()+"\"" +
                                            "}" +
                                        "]" +
                                    "}," +
                                    "\"patient\": {" +
                                        "\"reference\": \"Patient/"+idpasien+"\"" +
                                    "}," +
                                    "\"encounter\": {" +
                                        "\"reference\": \"Encounter/"+tbObat.getValueAt(i,8).toString()+"\"" +
                                    "}," +
                                    "\"occurrenceDateTime\": \""+tbObat.getValueAt(i,20).toString()+"\"," +
                                    (!tglKadaluarsa.equals("")?"\"expirationDate\": \""+tglKadaluarsa+"\",":"")+
                                    "\"recorded\": \""+tbObat.getValueAt(i,20).toString()+"\"," +
                                    "\"primarySource\": true," +
                                    "\"location\": {" +
                                        "\"reference\": \"Location/"+tbObat.getValueAt(i,23).toString()+"\"," +
                                        "\"display\": \""+tbObat.getValueAt(i,24).toString()+"\"" +
                                    "}," +
                                    "\"lotNumber\": \""+tbObat.getValueAt(i,19).toString()+"\"," +
                                    "\"route\": {" +
                                        "\"coding\": [" +
                                            "{" +
                                                "\"system\": \""+tbObat.getValueAt(i,14).toString()+"\"," +
                                                "\"code\": \""+tbObat.getValueAt(i,13).toString()+"\"," +
                                                "\"display\": \""+tbObat.getValueAt(i,15).toString()+"\"" +
                                            "}" +
                                        "]" +
                                    "}," +
                                    "\"doseQuantity\": {" +
                                        "\"value\": "+tbObat.getValueAt(i,21).toString()+"," +
                                        "\"unit\": \""+tbObat.getValueAt(i,18).toString()+"\"," +
                                        "\"system\": \""+tbObat.getValueAt(i,17).toString()+"\"," +
                                        "\"code\": \""+tbObat.getValueAt(i,16).toString()+"\"" +
                                    "}," +
                                    "\"performer\": [" +
                                        "{" +
                                            "\"function\": {" +
                                                "\"coding\": [" +
                                                    "{" +
                                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0443\"," +
                                                        "\"code\": \"AP\"," +
                                                        "\"display\": \"Administering Provider\"" +
                                                    "}" +
                                                "]" +
                                            "},"+
                                            "\"actor\": {" +
                                                "\"reference\": \"Practitioner/"+iddokter+"\"" +
                                            "}" +
                                        "}" +
                                    "],"+
                                    "\"reasonCode\": [" +
                                        "{" +
                                            "\"coding\": [" +
                                                "{" +
                                                    "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/immunization-reason\"," +
                                                    "\"code\": \"IM-Program\"," +
                                                    "\"display\": \"Imunisasi Program\"" +
                                                "}" +
                                            "]" +
                                        "}" +
                                    "]," +
                                    "\"protocolApplied\" : ["+
                                        "{"+
                                            "\"series\": \""+tbObat.getValueAt(i,12).toString()+"\","+
                                            "\"doseNumberPositiveInt\" : "+(tbObat.getValueAt(i,22).toString().replaceAll("[^0-9]", "").isEmpty()?"1":tbObat.getValueAt(i,22).toString().replaceAll("[^0-9]*([0-9]+).*", "$1"))+
                                        "}"+
                                    "]"+
                                "}";
                        System.out.println("URL : "+link+"/Immunization");
                        System.out.println("Request JSON : "+json);
                        requestEntity = new HttpEntity(json,headers);
                        json=api.getRest().exchange(link+"/Immunization", HttpMethod.POST, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : "+json);
                        root = mapper.readTree(json);
                        response = root.path("id");
                        if(!response.asText().equals("")){
                            String noFak = tbObat.getValueAt(i,28).toString();
                            if(noFak.startsWith("RIWAYAT|")){
                                String[] p = noFak.split("\\|");
                                if(p.length>=3&&Sequel.mengedittf2("riwayat_imunisasi","no_rawat=? and kode_imunisasi=? and no_imunisasi=? and ifnull(sumber,'TINDAKAN')='TINDAKAN'","satusehat_id=?,status_kirim=1",4,new String[]{
                                    response.asText(),tbObat.getValueAt(i,2).toString(),p[1],p[2]
                                })==true){
                                    tbObat.setValueAt(response.asText(),i,27);
                                    tbObat.setValueAt(false,i,0);
                                }
                            }else if(Sequel.menyimpantf2("satu_sehat_immunization","?,?,?,?,?,?,?","Imunisasi/Vaksin",7,new String[]{
                                tbObat.getValueAt(i,2).toString(),tbObat.getValueAt(i,20).toString().substring(0,10),tbObat.getValueAt(i,20).toString().substring(11,19),
                                tbObat.getValueAt(i,11).toString(),tbObat.getValueAt(i,19).toString(),noFak,response.asText()
                            })==true){
                                tbObat.setValueAt(response.asText(),i,27);
                                tbObat.setValueAt(false,i,0);
                            }
                        }
                    }catch(org.springframework.web.client.HttpClientErrorException e){
                        System.out.println("Notifikasi Bridging HTTP "+e.getStatusCode()+" : "+e.getResponseBodyAsString());
                    }catch(Exception e){
                        System.out.println("Notifikasi Bridging : "+e);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : "+e);
                }
            }
        }
        if(skipped.length()>0){ fungsi.validasi.showMessage("Beberapa data tidak terkirim:"+skipped.toString(),"Info",JOptionPane.WARNING_MESSAGE); }
    }//GEN-LAST:event_BtnKirimActionPerformed

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihSemuaActionPerformed
        JTable active = getActiveTable();
        for(i=0;i<active.getRowCount();i++){
            active.setValueAt(true,i,0);
        }
    }//GEN-LAST:event_ppPilihSemuaActionPerformed

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppBersihkanActionPerformed
        JTable active = getActiveTable();
        for(i=0;i<active.getRowCount();i++){
            active.setValueAt(false,i,0);
        }
    }//GEN-LAST:event_ppBersihkanActionPerformed

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnUpdateActionPerformed
        if(tabPane!=null&&tabPane.getSelectedIndex()!=0){
            fungsi.validasi.showMessage("Tombol Update hanya berlaku untuk Tab Vaksin Diberikan (Completed).");
            return;
        }
        StringBuilder skipped = new StringBuilder();
        for(i=0;i<tbObat.getRowCount();i++){
            if(tbObat.getValueAt(i,0).toString().equals("true")&&(!tbObat.getValueAt(i,8).toString().equals(""))&&(!tbObat.getValueAt(i,27).toString().equals(""))){
                try {
                    String nikPasien=tbObat.getValueAt(i,5).toString();
                    String nikIbu=tbObat.getValueAt(i,29).toString();
                    idpasien=resolvePatientIHSWithBayi(tbObat.getValueAt(i,2).toString(),tbObat.getValueAt(i,3).toString(),nikPasien,tbObat.getValueAt(i,4).toString(),nikIbu);
                    if(idpasien.equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): IHS pasien tidak ditemukan"); continue; }
                    iddokter=cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i,26).toString());
                    if(iddokter.equals("")){ skipped.append("\n- ").append(tbObat.getValueAt(i,4)).append(" (").append(tbObat.getValueAt(i,2)).append("): IHS dokter tidak ditemukan"); continue; }
                    try{
                        headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        headers.add("Authorization", "Bearer "+api.TokenSatuSehat());
                        String tglKadaluarsa=cariTglKadaluarsa(tbObat.getValueAt(i,2).toString(),tbObat.getValueAt(i,19).toString(),tbObat.getValueAt(i,11).toString(),tbObat.getValueAt(i,28).toString());
                        json = "{" +
                                    "\"resourceType\": \"Immunization\"," +
                                    "\"id\": \""+tbObat.getValueAt(i,27).toString()+"\"," +
                                    "\"status\": \"completed\"," +
                                    "\"vaccineCode\": {" +
                                        "\"coding\": [" +
                                            "{" +
                                                "\"system\": \""+tbObat.getValueAt(i,10).toString()+"\"," +
                                                "\"code\": \""+tbObat.getValueAt(i,9).toString()+"\"," +
                                                "\"display\": \""+tbObat.getValueAt(i,12).toString()+"\"" +
                                            "}" +
                                        "]" +
                                    "}," +
                                    "\"patient\": {" +
                                        "\"reference\": \"Patient/"+idpasien+"\"" +
                                    "}," +
                                    "\"encounter\": {" +
                                        "\"reference\": \"Encounter/"+tbObat.getValueAt(i,8).toString()+"\"" +
                                    "}," +
                                    "\"occurrenceDateTime\": \""+tbObat.getValueAt(i,20).toString()+"\"," +
                                    (!tglKadaluarsa.equals("")?"\"expirationDate\": \""+tglKadaluarsa+"\",":"")+
                                    "\"recorded\": \""+tbObat.getValueAt(i,20).toString()+"\"," +
                                    "\"primarySource\": true," +
                                    "\"location\": {" +
                                        "\"reference\": \"Location/"+tbObat.getValueAt(i,23).toString()+"\"," +
                                        "\"display\": \""+tbObat.getValueAt(i,24).toString()+"\"" +
                                    "}," +
                                    "\"lotNumber\": \""+tbObat.getValueAt(i,19).toString()+"\"," +
                                    "\"route\": {" +
                                        "\"coding\": [" +
                                            "{" +
                                                "\"system\": \""+tbObat.getValueAt(i,14).toString()+"\"," +
                                                "\"code\": \""+tbObat.getValueAt(i,13).toString()+"\"," +
                                                "\"display\": \""+tbObat.getValueAt(i,15).toString()+"\"" +
                                            "}" +
                                        "]" +
                                    "}," +
                                    "\"doseQuantity\": {" +
                                        "\"value\": "+tbObat.getValueAt(i,21).toString()+"," +
                                        "\"unit\": \""+tbObat.getValueAt(i,18).toString()+"\"," +
                                        "\"system\": \""+tbObat.getValueAt(i,17).toString()+"\"," +
                                        "\"code\": \""+tbObat.getValueAt(i,16).toString()+"\"" +
                                    "}," +
                                    "\"performer\": [" +
                                        "{" +
                                            "\"function\": {" +
                                                "\"coding\": [" +
                                                    "{" +
                                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v2-0443\"," +
                                                        "\"code\": \"AP\"," +
                                                        "\"display\": \"Administering Provider\"" +
                                                    "}" +
                                                "]" +
                                            "},"+
                                            "\"actor\": {" +
                                                "\"reference\": \"Practitioner/"+iddokter+"\"" +
                                            "}" +
                                        "}" +
                                    "],"+
                                    "\"reasonCode\": [" +
                                        "{" +
                                            "\"coding\": [" +
                                                "{" +
                                                    "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/immunization-reason\"," +
                                                    "\"code\": \"IM-Program\"," +
                                                    "\"display\": \"Imunisasi Program\"" +
                                                "}" +
                                            "]" +
                                        "}" +
                                    "]," +
                                    "\"protocolApplied\" : ["+
                                        "{"+
                                            "\"series\": \""+tbObat.getValueAt(i,12).toString()+"\","+
                                            "\"doseNumberPositiveInt\" : "+(tbObat.getValueAt(i,22).toString().replaceAll("[^0-9]", "").isEmpty()?"1":tbObat.getValueAt(i,22).toString().replaceAll("[^0-9]*([0-9]+).*", "$1"))+
                                        "}"+
                                    "]"+
                                "}";
                        System.out.println("URL : "+link+"/Immunization/"+tbObat.getValueAt(i,27).toString());
                        System.out.println("Request JSON : "+json);
                        requestEntity = new HttpEntity(json,headers);
                        json=api.getRest().exchange(link+"/Immunization/"+tbObat.getValueAt(i,27).toString(), HttpMethod.PUT, requestEntity, String.class).getBody();
                        System.out.println("Result JSON : "+json);
                        tbObat.setValueAt(false,i,0);
                    }catch(org.springframework.web.client.HttpClientErrorException e){
                        System.out.println("Notifikasi Bridging HTTP "+e.getStatusCode()+" : "+e.getResponseBodyAsString());
                    }catch(Exception e){
                        System.out.println("Notifikasi Bridging : "+e);
                    }
                } catch (Exception e) {
                    System.out.println("Notifikasi : "+e);
                }
            }
        }
        if(skipped.length()>0){ fungsi.validasi.showMessage("Beberapa data tidak terkirim:"+skipped.toString(),"Info",JOptionPane.WARNING_MESSAGE); }
    }//GEN-LAST:event_BtnUpdateActionPerformed

    private String cariTglKadaluarsa(String noRawat, String noBatch, String kodeBrng, String noFaktur) {
        String tgl = "";
        if (noFaktur != null && !noFaktur.trim().isEmpty() && !noFaktur.trim().equals("-")) {
            tgl = Sequel.cariIsi(
                "SELECT data_batch.tgl_kadaluarsa FROM data_batch " +
                "WHERE data_batch.no_batch='" + noBatch.trim() + "' " +
                "and data_batch.kode_brng='" + kodeBrng.trim() + "' and data_batch.no_faktur='" + noFaktur.trim() + "'"
            );
        }
        if (tgl.isEmpty() || tgl.equals("0000-00-00")) {
            tgl = Sequel.cariIsi(
                "SELECT data_batch.tgl_kadaluarsa FROM data_batch " +
                "WHERE data_batch.no_batch='" + noBatch.trim() + "' " +
                "and data_batch.kode_brng='" + kodeBrng.trim() + "' order by data_batch.tgl_kadaluarsa desc limit 1"
            );
        }
        if (tgl.isEmpty() || tgl.equals("0000-00-00")) {
            tgl = Sequel.cariIsi(
                "SELECT ifnull(date_format(tgl_expired,'%Y-%m-%d'),'') FROM riwayat_imunisasi " +
                "WHERE no_rawat='" + noRawat.trim() + "' and trim(no_lot)='" + noBatch.trim() + "' and ifnull(sumber,'TINDAKAN')='TINDAKAN' limit 1"
            );
        }
        return tgl;
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAllActionPerformed
        TCari.setText("");
        tampil();
    }//GEN-LAST:event_BtnAllActionPerformed

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnAllKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            TCari.setText("");
            tampil();
        }else{
            Valid.pindah(evt, BtnPrint, BtnKeluar);
        }
    }//GEN-LAST:event_BtnAllKeyPressed

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimVaksin dialog = new SatuSehatKirimVaksin(new javax.swing.JFrame(), true);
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
    private widget.Button BtnUpdate;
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
    private widget.Table tbObat;
    // End of variables declaration//GEN-END:variables
    
    private void tampil() {
        if(tabPane!=null&&tabPane.getSelectedIndex()==1){
            tampilPenolakan();
            return;
        }
        if(tabPane!=null&&tabPane.getSelectedIndex()==2){
            tampilObservasi();
            return;
        }
        Valid.tabelKosong(tabMode);
        try{
            ps=koneksi.prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "reg_periksa.stts,reg_periksa.status_lanjut,satu_sehat_encounter.id_encounter,satu_sehat_mapping_vaksin.vaksin_code,satu_sehat_mapping_vaksin.vaksin_system,"+
                   "satu_sehat_mapping_vaksin.kode_brng,satu_sehat_mapping_vaksin.vaksin_display,satu_sehat_mapping_vaksin.route_code,satu_sehat_mapping_vaksin.route_system,"+
                   "satu_sehat_mapping_vaksin.route_display,satu_sehat_mapping_vaksin.dose_quantity_code,satu_sehat_mapping_vaksin.dose_quantity_system,"+
                   "satu_sehat_mapping_vaksin.dose_quantity_unit,detail_pemberian_obat.no_batch,detail_pemberian_obat.tgl_perawatan,detail_pemberian_obat.jam,"+
                   "detail_pemberian_obat.jml,aturan_pakai.aturan,satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,poliklinik.nm_poli,pegawai.nama,pegawai.no_ktp as ktppraktisi,"+
                   "ifnull(satu_sehat_immunization.id_immunization,'') as id_immunization,detail_pemberian_obat.no_faktur,ifnull(ibupasien.no_ktp,'') as no_ktp_ibu from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=reg_periksa.no_rawat "+
                   "inner join satu_sehat_mapping_vaksin on satu_sehat_mapping_vaksin.kode_brng=detail_pemberian_obat.kode_brng "+
                   "inner join aturan_pakai on aturan_pakai.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and aturan_pakai.jam=detail_pemberian_obat.jam and "+
                   "aturan_pakai.no_rawat=detail_pemberian_obat.no_rawat and aturan_pakai.kode_brng=detail_pemberian_obat.kode_brng "+
                   "inner join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli "+
                   "inner join poliklinik on poliklinik.kd_poli=satu_sehat_mapping_lokasi_ralan.kd_poli "+
                   "inner join pegawai on reg_periksa.kd_dokter=pegawai.nik "+
                   "inner join mutasi_berkas on mutasi_berkas.no_rawat=reg_periksa.no_rawat "+
                   "left join satu_sehat_immunization on satu_sehat_immunization.no_rawat=detail_pemberian_obat.no_rawat and satu_sehat_immunization.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and "+
                   "satu_sehat_immunization.jam=detail_pemberian_obat.jam and satu_sehat_immunization.kode_brng=detail_pemberian_obat.kode_brng and "+
                   "satu_sehat_immunization.no_batch=detail_pemberian_obat.no_batch and satu_sehat_immunization.no_faktur=detail_pemberian_obat.no_faktur "+
                   "left join (select no_rawat,no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=reg_periksa.no_rawat "+
                   "left join pasien as ibupasien on ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu "+
                   "where detail_pemberian_obat.no_batch<>'' and date_format(mutasi_berkas.kembali, '%Y-%m-%d') between ? and ? "+
                   (TCari.getText().equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or satu_sehat_mapping_vaksin.kode_brng like ? or satu_sehat_mapping_vaksin.vaksin_display like ? or "+
                   "reg_periksa.stts like ? or reg_periksa.status_lanjut like ?)"));
            try {
                ps.setString(1,Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(2,Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!TCari.getText().equals("")){
                    ps.setString(3,"%"+TCari.getText()+"%");
                    ps.setString(4,"%"+TCari.getText()+"%");
                    ps.setString(5,"%"+TCari.getText()+"%");
                    ps.setString(6,"%"+TCari.getText()+"%");
                    ps.setString(7,"%"+TCari.getText()+"%");
                    ps.setString(8,"%"+TCari.getText()+"%");
                    ps.setString(9,"%"+TCari.getText()+"%");
                    ps.setString(10,"%"+TCari.getText()+"%");
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tgl_registrasi")+"T"+rs.getString("jam_reg")+"+07:00",rs.getString("no_rawat"),rs.getString("no_rkm_medis"),rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),rs.getString("stts"),rs.getString("status_lanjut"),rs.getString("id_encounter"),rs.getString("vaksin_code"),rs.getString("vaksin_system"),
                        rs.getString("kode_brng"),rs.getString("vaksin_display"),rs.getString("route_code"),rs.getString("route_system"),rs.getString("route_display"),rs.getString("dose_quantity_code"),
                        rs.getString("dose_quantity_system"),rs.getString("dose_quantity_unit"),rs.getString("no_batch"),rs.getString("tgl_perawatan")+"T"+rs.getString("jam")+"+07:00",
                        rs.getString("jml"),rs.getString("aturan"),rs.getString("id_lokasi_satusehat"),rs.getString("nm_poli"),rs.getString("nama"),rs.getString("ktppraktisi"),
                        rs.getString("id_immunization"),rs.getString("no_faktur"),rs.getString("no_ktp_ibu")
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
            
            ps=koneksi.prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "reg_periksa.stts,reg_periksa.status_lanjut,satu_sehat_encounter.id_encounter,satu_sehat_mapping_vaksin.vaksin_code,satu_sehat_mapping_vaksin.vaksin_system,"+
                   "satu_sehat_mapping_vaksin.kode_brng,satu_sehat_mapping_vaksin.vaksin_display,satu_sehat_mapping_vaksin.route_code,satu_sehat_mapping_vaksin.route_system,"+
                   "satu_sehat_mapping_vaksin.route_display,satu_sehat_mapping_vaksin.dose_quantity_code,satu_sehat_mapping_vaksin.dose_quantity_system,"+
                   "satu_sehat_mapping_vaksin.dose_quantity_unit,detail_pemberian_obat.no_batch,detail_pemberian_obat.tgl_perawatan,detail_pemberian_obat.jam,"+
                   "detail_pemberian_obat.jml,aturan_pakai.aturan,satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,poliklinik.nm_poli,pegawai.nama,pegawai.no_ktp as ktppraktisi,"+
                   "ifnull(satu_sehat_immunization.id_immunization,'') as id_immunization,detail_pemberian_obat.no_faktur,ifnull(ibupasien.no_ktp,'') as no_ktp_ibu from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=reg_periksa.no_rawat "+
                   "inner join satu_sehat_mapping_vaksin on satu_sehat_mapping_vaksin.kode_brng=detail_pemberian_obat.kode_brng "+
                   "inner join aturan_pakai on aturan_pakai.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and aturan_pakai.jam=detail_pemberian_obat.jam and "+
                   "aturan_pakai.no_rawat=detail_pemberian_obat.no_rawat and aturan_pakai.kode_brng=detail_pemberian_obat.kode_brng "+
                   "inner join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli "+
                   "inner join poliklinik on poliklinik.kd_poli=satu_sehat_mapping_lokasi_ralan.kd_poli "+
                   "inner join pegawai on reg_periksa.kd_dokter=pegawai.nik "+
                   "inner join kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat "+
                   "left join satu_sehat_immunization on satu_sehat_immunization.no_rawat=detail_pemberian_obat.no_rawat and satu_sehat_immunization.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and "+
                   "satu_sehat_immunization.jam=detail_pemberian_obat.jam and satu_sehat_immunization.kode_brng=detail_pemberian_obat.kode_brng and "+
                   "satu_sehat_immunization.no_batch=detail_pemberian_obat.no_batch and satu_sehat_immunization.no_faktur=detail_pemberian_obat.no_faktur "+
                   "left join (select no_rawat,no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=reg_periksa.no_rawat "+
                   "left join pasien as ibupasien on ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu "+
                   "where detail_pemberian_obat.no_batch<>'' and kamar_inap.tgl_keluar between ? and ? "+
                   (TCari.getText().equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or satu_sehat_mapping_vaksin.kode_brng like ? or satu_sehat_mapping_vaksin.vaksin_display like ? or "+
                   "reg_periksa.stts like ? or reg_periksa.status_lanjut like ?)"));
            try {
                ps.setString(1,Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(2,Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!TCari.getText().equals("")){
                    ps.setString(3,"%"+TCari.getText()+"%");
                    ps.setString(4,"%"+TCari.getText()+"%");
                    ps.setString(5,"%"+TCari.getText()+"%");
                    ps.setString(6,"%"+TCari.getText()+"%");
                    ps.setString(7,"%"+TCari.getText()+"%");
                    ps.setString(8,"%"+TCari.getText()+"%");
                    ps.setString(9,"%"+TCari.getText()+"%");
                    ps.setString(10,"%"+TCari.getText()+"%");
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tgl_registrasi")+"T"+rs.getString("jam_reg")+"+07:00",rs.getString("no_rawat"),rs.getString("no_rkm_medis"),rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),rs.getString("stts"),rs.getString("status_lanjut"),rs.getString("id_encounter"),rs.getString("vaksin_code"),rs.getString("vaksin_system"),
                        rs.getString("kode_brng"),rs.getString("vaksin_display"),rs.getString("route_code"),rs.getString("route_system"),rs.getString("route_display"),rs.getString("dose_quantity_code"),
                        rs.getString("dose_quantity_system"),rs.getString("dose_quantity_unit"),rs.getString("no_batch"),rs.getString("tgl_perawatan")+"T"+rs.getString("jam")+"+07:00",
                        rs.getString("jml"),rs.getString("aturan"),rs.getString("id_lokasi_satusehat"),rs.getString("nm_poli"),rs.getString("nama"),rs.getString("ktppraktisi"),
                        rs.getString("id_immunization"),rs.getString("no_faktur"),rs.getString("no_ktp_ibu")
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

            // Sumber kedua: Tab Imunisasi Ralan/Ranap (riwayat_imunisasi dengan no_rawat & tgl_imunisasi terisi)
            ps=koneksi.prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "reg_periksa.stts,reg_periksa.status_lanjut,satu_sehat_encounter.id_encounter,"+
                   "coalesce(master_imunisasi.vaksin_code,'') as vaksin_code,"+
                   "coalesce(master_imunisasi.vaksin_system,'http://sys-ids.kemkes.go.id/kfa') as vaksin_system,"+
                   "riwayat_imunisasi.kode_imunisasi,"+
                   "coalesce(nullif(master_imunisasi.vaksin_display,''),master_imunisasi.nama_imunisasi) as vaksin_display,"+
                   "coalesce(nullif(riwayat_imunisasi.rute,''),master_imunisasi.rute_default,'IM') as route_code,"+
                   "'http://terminology.hl7.org/CodeSystem/v3-RouteOfAdministration' as route_system,"+
                   "coalesce(nullif(riwayat_imunisasi.rute,''),master_imunisasi.rute_default,'IM') as route_display,"+
                   "coalesce(nullif(riwayat_imunisasi.dosis_satuan,''),master_imunisasi.dosis_satuan_default,'mL') as dose_quantity_code,"+
                   "'http://unitsofmeasure.org' as dose_quantity_system,"+
                   "coalesce(nullif(riwayat_imunisasi.dosis_satuan,''),master_imunisasi.dosis_satuan_default,'mL') as dose_quantity_unit,"+
                   "coalesce(riwayat_imunisasi.no_lot,'') as no_batch,riwayat_imunisasi.tgl_imunisasi,coalesce(riwayat_imunisasi.jam_imunisasi,'08:00:00') as jam,"+
                   "coalesce(riwayat_imunisasi.dosis_volume,master_imunisasi.dosis_volume_default,0.5) as jml,"+
                   "riwayat_imunisasi.no_imunisasi,"+
                   "coalesce(nullif(case when reg_periksa.status_lanjut='Ranap' then loc_ranap.id_lokasi_ranap else loc_ralan.id_lokasi_satusehat end,''), loc_ralan.id_lokasi_satusehat, loc_ranap.id_lokasi_ranap, '') as id_lokasi_satusehat,"+
                   "poliklinik.nm_poli,pegawai.nama,pegawai.no_ktp as ktppraktisi,"+
                   "coalesce(riwayat_imunisasi.satusehat_id,'') as id_immunization,"+
                   "concat('RIWAYAT|',riwayat_imunisasi.kode_imunisasi,'|',riwayat_imunisasi.no_imunisasi) as no_faktur,"+
                   "coalesce(ibupasien.no_ktp,'') as no_ktp_ibu "+
                   "from riwayat_imunisasi "+
                   "inner join reg_periksa on reg_periksa.no_rawat=riwayat_imunisasi.no_rawat "+
                   "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "inner join master_imunisasi on master_imunisasi.kode_imunisasi=riwayat_imunisasi.kode_imunisasi "+
                   "inner join poliklinik on poliklinik.kd_poli=reg_periksa.kd_poli "+
                   "left join satu_sehat_mapping_lokasi_ralan loc_ralan on loc_ralan.kd_poli=reg_periksa.kd_poli "+
                   "left join (select ki.no_rawat, max(mr.id_lokasi_satusehat) as id_lokasi_ranap from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap mr on mr.kd_kamar=ki.kd_kamar group by ki.no_rawat) loc_ranap on loc_ranap.no_rawat=reg_periksa.no_rawat "+
                   "inner join pegawai on coalesce(nullif(riwayat_imunisasi.kd_dokter,''),reg_periksa.kd_dokter)=pegawai.nik "+
                   "left join (select no_rawat,no_rkm_medis_ibu from penilaian_bayi_baru_lahir group by no_rawat) pbb on pbb.no_rawat=reg_periksa.no_rawat "+
                   "left join pasien as ibupasien on ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu "+
                   "where riwayat_imunisasi.no_rawat<>'' and riwayat_imunisasi.tgl_imunisasi is not null "+
                   "and ifnull(riwayat_imunisasi.sumber,'TINDAKAN')='TINDAKAN' "+
                   "and riwayat_imunisasi.tgl_imunisasi between ? and ? "+
                   (TCari.getText().equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or master_imunisasi.nama_imunisasi like ?)")
            );
            try {
                ps.setString(1,Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(2,Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!TCari.getText().equals("")){
                    ps.setString(3,"%"+TCari.getText()+"%");
                    ps.setString(4,"%"+TCari.getText()+"%");
                    ps.setString(5,"%"+TCari.getText()+"%");
                    ps.setString(6,"%"+TCari.getText()+"%");
                    ps.setString(7,"%"+TCari.getText()+"%");
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tgl_registrasi")+"T"+rs.getString("jam_reg")+"+07:00",rs.getString("no_rawat"),rs.getString("no_rkm_medis"),rs.getString("nm_pasien"),
                        rs.getString("no_ktp"),rs.getString("stts"),rs.getString("status_lanjut"),rs.getString("id_encounter"),rs.getString("vaksin_code"),rs.getString("vaksin_system"),
                        rs.getString("kode_imunisasi"),rs.getString("vaksin_display"),rs.getString("route_code"),rs.getString("route_system"),rs.getString("route_display"),rs.getString("dose_quantity_code"),
                        rs.getString("dose_quantity_system"),rs.getString("dose_quantity_unit"),rs.getString("no_batch"),rs.getString("tgl_imunisasi")+"T"+rs.getString("jam")+"+07:00",
                        rs.getString("jml"),rs.getString("no_imunisasi"),rs.getString("id_lokasi_satusehat"),rs.getString("nm_poli"),rs.getString("nama"),rs.getString("ktppraktisi"),
                        rs.getString("id_immunization"),rs.getString("no_faktur"),rs.getString("no_ktp_ibu")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif riwayat_imunisasi : "+e);
            } finally{
                if(rs!=null){ rs.close(); }
                if(ps!=null){ ps.close(); }
            }
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
        }
        LCount.setText(""+tabMode.getRowCount());
    }

    private void initExtraTabs() {
        tabPane = new javax.swing.JTabbedPane();
        tabPane.setFont(new java.awt.Font("Tahoma", 0, 11));
        internalFrame1.remove(Scroll);
        tabPane.addTab("Vaksin Diberikan (Completed)", Scroll);

        tabModePenolakan = new DefaultTableModel(null, new String[]{
            "P", "Tgl.Penolakan", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien",
            "ID Encounter", "Kd.Imun", "Vaksin Code", "Vaksin System", "Nama Vaksin",
            "Imun Ke-", "Kode Alasan", "Alasan Penolakan", "Nama Penolak",
            "ID Lokasi SS", "Nama Poli", "Dokter/Petugas", "No.KTP Praktisi",
            "ID Immunization SS", "NIK Ibu"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : String.class;
            }
        };
        tbPenolakan = new widget.Table();
        tbPenolakan.setModel(tabModePenolakan);
        tbPenolakan.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbPenolakan.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbPenolakan.setDefaultRenderer(Object.class, new WarnaTable());
        tbPenolakan.setComponentPopupMenu(jPopupMenu1);
        for (int c = 0; c < tabModePenolakan.getColumnCount(); c++) {
            tbPenolakan.getColumnModel().getColumn(c).setPreferredWidth(c == 0 ? 25 : 130);
        }
        scrollPenolakan = new widget.ScrollPane();
        scrollPenolakan.setViewportView(tbPenolakan);
        scrollPenolakan.setComponentPopupMenu(jPopupMenu1);
        tabPane.addTab("Penolakan Vaksin (Not-Done)", scrollPenolakan);

        tabModeObservasi = new DefaultTableModel(null, new String[]{
            "P", "ID Obs", "Tgl.Observasi", "No.Rawat", "No.RM", "Nama Pasien", "No.KTP Pasien",
            "ID Encounter", "Nama Vaksin", "Kode Gejala", "Gejala KIPI", "Catatan",
            "Petugas", "No.KTP Petugas", "ID Observation SS", "ID Immunization SS", "NIK Ibu"
        }) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : String.class;
            }
        };
        tbObservasi = new widget.Table();
        tbObservasi.setModel(tabModeObservasi);
        tbObservasi.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbObservasi.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbObservasi.setDefaultRenderer(Object.class, new WarnaTable());
        tbObservasi.setComponentPopupMenu(jPopupMenu1);
        for (int c = 0; c < tabModeObservasi.getColumnCount(); c++) {
            tbObservasi.getColumnModel().getColumn(c).setPreferredWidth(c == 0 ? 25 : (c == 1 ? 55 : 135));
        }
        scrollObservasi = new widget.ScrollPane();
        scrollObservasi.setViewportView(tbObservasi);
        scrollObservasi.setComponentPopupMenu(jPopupMenu1);
        tabPane.addTab("Observasi / KIPI (Observation)", scrollObservasi);

        tabPane.addChangeListener(e -> tampil());
        internalFrame1.add(tabPane, java.awt.BorderLayout.CENTER);
    }

    private JTable getActiveTable() {
        if (tabPane != null && tabPane.getSelectedIndex() == 1) return tbPenolakan;
        if (tabPane != null && tabPane.getSelectedIndex() == 2) return tbObservasi;
        return tbObat;
    }

    private void tampilPenolakan() {
        Valid.tabelKosong(tabModePenolakan);
        String kw = "%" + TCari.getText().trim() + "%";
        try (PreparedStatement ps2 = koneksi.prepareStatement(
                "SELECT ip.tgl_penolakan, ip.jam_penolakan, ip.no_rawat, ip.no_rkm_medis, p.nm_pasien, p.no_ktp, " +
                "COALESCE(sse.id_encounter,'') AS id_encounter, ip.kode_imunisasi, COALESCE(mi.vaksin_code,'') AS vaksin_code, " +
                "COALESCE(mi.vaksin_system,'http://sys-ids.kemkes.go.id/kfa') AS vaksin_system, " +
                "COALESCE(NULLIF(mi.vaksin_display,''), mi.nama_imunisasi, ip.kode_imunisasi) AS vaksin_display, " +
                "ip.no_imunisasi, ip.alasan_kode, ip.alasan_display, ip.nama_penolak, " +
                "COALESCE(NULLIF(CASE WHEN rp.status_lanjut='Ranap' THEN loc_ranap.id_lokasi_ranap ELSE loc.id_lokasi_satusehat END,''), loc.id_lokasi_satusehat, loc_ranap.id_lokasi_ranap, '') AS id_lokasi, pol.nm_poli, " +
                "COALESCE(pg.nama,'') AS nama, COALESCE(pg.no_ktp,'') AS ktppraktisi, COALESCE(ip.id_immunization_ss,'') AS id_immunization_ss, " +
                "COALESCE(ibupasien.no_ktp,'') AS no_ktp_ibu " +
                "FROM imunisasi_penolakan ip " +
                "INNER JOIN reg_periksa rp ON rp.no_rawat=ip.no_rawat " +
                "INNER JOIN pasien p ON p.no_rkm_medis=ip.no_rkm_medis " +
                "LEFT JOIN satu_sehat_encounter sse ON sse.no_rawat=ip.no_rawat " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=ip.kode_imunisasi " +
                "LEFT JOIN satu_sehat_mapping_lokasi_ralan loc ON loc.kd_poli=rp.kd_poli " +
                "LEFT JOIN (SELECT ki.no_rawat, MAX(mr.id_lokasi_satusehat) AS id_lokasi_ranap FROM kamar_inap ki INNER JOIN satu_sehat_mapping_lokasi_ranap mr ON mr.kd_kamar=ki.kd_kamar GROUP BY ki.no_rawat) loc_ranap ON loc_ranap.no_rawat=rp.no_rawat " +
                "INNER JOIN poliklinik pol ON pol.kd_poli=rp.kd_poli " +
                "LEFT JOIN pegawai pg ON pg.nik=COALESCE(NULLIF(ip.kd_dokter,''), rp.kd_dokter) " +
                "LEFT JOIN (SELECT no_rawat, no_rkm_medis_ibu FROM penilaian_bayi_baru_lahir GROUP BY no_rawat) pbb ON pbb.no_rawat=ip.no_rawat " +
                "LEFT JOIN pasien ibupasien ON ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu " +
                "WHERE ip.tgl_penolakan BETWEEN ? AND ? " +
                "AND (ip.no_rawat LIKE ? OR ip.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR COALESCE(mi.nama_imunisasi,'') LIKE ?) " +
                "ORDER BY ip.tgl_penolakan DESC, ip.jam_penolakan DESC")) {
            ps2.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps2.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            ps2.setString(3, kw); ps2.setString(4, kw); ps2.setString(5, kw); ps2.setString(6, kw);
            try (ResultSet rs2 = ps2.executeQuery()) {
                while (rs2.next()) {
                    tabModePenolakan.addRow(new Object[]{
                        false,
                        rs2.getString("tgl_penolakan") + "T" + rs2.getString("jam_penolakan") + "+07:00",
                        rs2.getString("no_rawat"), rs2.getString("no_rkm_medis"), rs2.getString("nm_pasien"), rs2.getString("no_ktp"),
                        rs2.getString("id_encounter"), rs2.getString("kode_imunisasi"), rs2.getString("vaksin_code"),
                        rs2.getString("vaksin_system"), rs2.getString("vaksin_display"), rs2.getString("no_imunisasi"),
                        rs2.getString("alasan_kode"), rs2.getString("alasan_display"), rs2.getString("nama_penolak"),
                        rs2.getString("id_lokasi"), rs2.getString("nm_poli"), rs2.getString("nama"),
                        rs2.getString("ktppraktisi"), rs2.getString("id_immunization_ss"), rs2.getString("no_ktp_ibu")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notif tampilPenolakan: " + e);
        }
        LCount.setText(String.valueOf(tabModePenolakan.getRowCount()));
    }

    private void tampilObservasi() {
        Valid.tabelKosong(tabModeObservasi);
        String kw = "%" + TCari.getText().trim() + "%";
        try (PreparedStatement ps2 = koneksi.prepareStatement(
                "SELECT io.id, io.tgl_observasi, io.jam_observasi, io.no_rawat, io.no_rkm_medis, p.nm_pasien, p.no_ktp, " +
                "COALESCE(sse.id_encounter,'') AS id_encounter, COALESCE(mi.nama_imunisasi, io.kode_imunisasi, '-') AS nama_vaksin, " +
                "COALESCE(io.gejala_kode,'415690000') AS gejala_kode, COALESCE(io.gejala_display,'Adverse reaction to vaccine') AS gejala_display, " +
                "CONCAT(COALESCE(io.catatan,''), CASE WHEN COALESCE(io.tindak_lanjut,'')<>'' THEN CONCAT(' | Tindak lanjut: ', io.tindak_lanjut) ELSE '' END) AS catatan, " +
                "COALESCE(pg.nama,'') AS nama, COALESCE(pg.no_ktp,'') AS ktppetugas, COALESCE(io.id_observation_ss,'') AS id_observation_ss, " +
                "COALESCE(io.id_immunization_ss,'') AS id_immunization_ss, COALESCE(ibupasien.no_ktp,'') AS no_ktp_ibu " +
                "FROM imunisasi_observasi io " +
                "INNER JOIN reg_periksa rp ON rp.no_rawat=io.no_rawat " +
                "INNER JOIN pasien p ON p.no_rkm_medis=io.no_rkm_medis " +
                "LEFT JOIN satu_sehat_encounter sse ON sse.no_rawat=io.no_rawat " +
                "LEFT JOIN master_imunisasi mi ON mi.kode_imunisasi=io.kode_imunisasi " +
                "LEFT JOIN pegawai pg ON pg.nik=COALESCE(NULLIF(io.kd_petugas,''), rp.kd_dokter) " +
                "LEFT JOIN (SELECT no_rawat, no_rkm_medis_ibu FROM penilaian_bayi_baru_lahir GROUP BY no_rawat) pbb ON pbb.no_rawat=io.no_rawat " +
                "LEFT JOIN pasien ibupasien ON ibupasien.no_rkm_medis=pbb.no_rkm_medis_ibu " +
                "WHERE io.status_kipi='Ada Reaksi KIPI' AND io.tgl_observasi BETWEEN ? AND ? " +
                "AND (io.no_rawat LIKE ? OR io.no_rkm_medis LIKE ? OR p.nm_pasien LIKE ? OR COALESCE(io.gejala_display,'') LIKE ?) " +
                "ORDER BY io.tgl_observasi DESC, io.jam_observasi DESC")) {
            ps2.setString(1, Valid.SetTgl(DTPCari1.getSelectedItem() + ""));
            ps2.setString(2, Valid.SetTgl(DTPCari2.getSelectedItem() + ""));
            ps2.setString(3, kw); ps2.setString(4, kw); ps2.setString(5, kw); ps2.setString(6, kw);
            try (ResultSet rs2 = ps2.executeQuery()) {
                while (rs2.next()) {
                    tabModeObservasi.addRow(new Object[]{
                        false, rs2.getString("id"),
                        rs2.getString("tgl_observasi") + "T" + rs2.getString("jam_observasi") + "+07:00",
                        rs2.getString("no_rawat"), rs2.getString("no_rkm_medis"), rs2.getString("nm_pasien"), rs2.getString("no_ktp"),
                        rs2.getString("id_encounter"), rs2.getString("nama_vaksin"),
                        rs2.getString("gejala_kode"), rs2.getString("gejala_display"), rs2.getString("catatan"),
                        rs2.getString("nama"), rs2.getString("ktppetugas"),
                        rs2.getString("id_observation_ss"), rs2.getString("id_immunization_ss"), rs2.getString("no_ktp_ibu")
                    });
                }
            }
        } catch (Exception e) {
            System.out.println("Notif tampilObservasi: " + e);
        }
        LCount.setText(String.valueOf(tabModeObservasi.getRowCount()));
    }

    private String resolvePatientIHSWithBayi(String noRawat, String noRm, String nikPasien, String nmPasien, String nikIbu) {
        String id = cekViaSatuSehat.resolvePatientIHS(noRawat, noRm, nikPasien, nmPasien);
        if ((id == null || id.trim().isEmpty()) && nikIbu != null && !nikIbu.trim().isEmpty()) {
            String tglLahirBayi = "", genderBayi = "";
            if (noRm != null && !noRm.trim().isEmpty()) {
                try (PreparedStatement pst = koneksi.prepareStatement("SELECT tgl_lahir, jk FROM pasien WHERE no_rkm_medis=? LIMIT 1")) {
                    pst.setString(1, noRm.trim());
                    try (ResultSet rst = pst.executeQuery()) {
                        if (rst.next()) {
                            tglLahirBayi = rst.getString("tgl_lahir") == null ? "" : rst.getString("tgl_lahir").trim();
                            String jk = rst.getString("jk") == null ? "" : rst.getString("jk").trim();
                            genderBayi = jk.equalsIgnoreCase("P") ? "female" : (jk.equalsIgnoreCase("L") ? "male" : "");
                        }
                    }
                } catch (Exception ignored) {}
            }
            id = cekViaSatuSehat.tampilIDPasienByNikIbu(nikIbu.trim(), tglLahirBayi, genderBayi);
        }
        return id == null ? "" : id.trim();
    }

    private void kirimPenolakanVaksin() {
        StringBuilder skipped = new StringBuilder();
        for (int r = 0; r < tbPenolakan.getRowCount(); r++) {
            if ("true".equals(tbPenolakan.getValueAt(r, 0).toString())
                    && tbPenolakan.getValueAt(r, 19).toString().equals("")) {
                try {
                    if (tbPenolakan.getValueAt(r, 6).toString().trim().isEmpty()) {
                        skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(" (").append(tbPenolakan.getValueAt(r, 2)).append("): Encounter SatuSehat belum terkirim");
                        continue;
                    }
                    String vaksinCode = tbPenolakan.getValueAt(r, 8).toString().trim();
                    if (vaksinCode.isEmpty()) {
                        skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(" (").append(tbPenolakan.getValueAt(r, 2)).append("): Kode vaksin SatuSehat belum dimapping di master_imunisasi");
                        continue;
                    }
                    String nikPasien = tbPenolakan.getValueAt(r, 5).toString();
                    String nikIbu = tbPenolakan.getValueAt(r, 20).toString();
                    idpasien = resolvePatientIHSWithBayi(tbPenolakan.getValueAt(r, 2).toString(), tbPenolakan.getValueAt(r, 3).toString(), nikPasien, tbPenolakan.getValueAt(r, 4).toString(), nikIbu);
                    if (idpasien.isEmpty()) {
                        skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(": IHS pasien tidak ditemukan");
                        continue;
                    }
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbPenolakan.getValueAt(r, 18).toString());
                    if (iddokter.isEmpty()) {
                        skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(": IHS praktisi tidak ditemukan");
                        continue;
                    }
                    headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    String tglIso = tbPenolakan.getValueAt(r, 1).toString();
                    String idLok = tbPenolakan.getValueAt(r, 15).toString();
                    json = "{"
                            + "\"resourceType\": \"Immunization\","
                            + "\"status\": \"not-done\","
                            + "\"statusReason\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActReason\",\"code\": \"" + escJson(tbPenolakan.getValueAt(r, 12).toString()) + "\",\"display\": \"" + escJson(tbPenolakan.getValueAt(r, 13).toString()) + "\"}]},"
                            + "\"vaccineCode\": {\"coding\": [{\"system\": \"" + escJson(tbPenolakan.getValueAt(r, 9).toString()) + "\",\"code\": \"" + escJson(vaksinCode) + "\",\"display\": \"" + escJson(tbPenolakan.getValueAt(r, 10).toString()) + "\"}]},"
                            + "\"patient\": {\"reference\": \"Patient/" + idpasien + "\"},"
                            + "\"encounter\": {\"reference\": \"Encounter/" + tbPenolakan.getValueAt(r, 6) + "\"},"
                            + "\"occurrenceDateTime\": \"" + tglIso + "\","
                            + "\"recorded\": \"" + tglIso + "\","
                            + "\"primarySource\": true,"
                            + (!idLok.isEmpty() ? "\"location\": {\"reference\": \"Location/" + idLok + "\",\"display\": \"" + escJson(tbPenolakan.getValueAt(r, 16).toString()) + "\"}," : "")
                            + "\"performer\": [{\"actor\": {\"reference\": \"Practitioner/" + iddokter + "\"}}]"
                            + "}";
                    requestEntity = new HttpEntity(json, headers);
                    json = api.getRest().exchange(link + "/Immunization", HttpMethod.POST, requestEntity, String.class).getBody();
                    root = mapper.readTree(json);
                    response = root.path("id");
                    if (!response.asText().equals("")) {
                        if (Sequel.mengedittf2("imunisasi_penolakan", "no_rawat=? and kode_imunisasi=? and no_imunisasi=?", "id_immunization_ss=?,status_kirim=1", 4, new String[]{
                            response.asText(), tbPenolakan.getValueAt(r, 2).toString(), tbPenolakan.getValueAt(r, 7).toString(), tbPenolakan.getValueAt(r, 11).toString()
                        })) {
                            tbPenolakan.setValueAt(response.asText(), r, 19);
                            tbPenolakan.setValueAt(false, r, 0);
                        }
                    }
                } catch (org.springframework.web.client.HttpClientErrorException e) {
                    System.out.println("Notifikasi Penolakan Vaksin HTTP " + e.getStatusCode() + " : " + e.getResponseBodyAsString());
                    skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(": HTTP ").append(e.getStatusCode());
                } catch (Exception e) {
                    System.out.println("Notifikasi Penolakan Vaksin SS: " + e);
                    skipped.append("\n- ").append(tbPenolakan.getValueAt(r, 4)).append(": ").append(e.getMessage());
                }
            }
        }
        if (skipped.length() > 0) {
            fungsi.validasi.showMessage( "Beberapa data penolakan tidak terkirim:" + skipped.toString(), "Info", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void kirimObservasiKipi() {
        StringBuilder skipped = new StringBuilder();
        for (int r = 0; r < tbObservasi.getRowCount(); r++) {
            if ("true".equals(tbObservasi.getValueAt(r, 0).toString())
                    && tbObservasi.getValueAt(r, 14).toString().equals("")) {
                try {
                    if (tbObservasi.getValueAt(r, 7).toString().trim().isEmpty()) {
                        skipped.append("\n- ").append(tbObservasi.getValueAt(r, 5)).append(" (").append(tbObservasi.getValueAt(r, 3)).append("): Encounter SatuSehat belum terkirim");
                        continue;
                    }
                    String nikPasien = tbObservasi.getValueAt(r, 6).toString();
                    String nikIbu = tbObservasi.getValueAt(r, 16).toString();
                    idpasien = resolvePatientIHSWithBayi(tbObservasi.getValueAt(r, 3).toString(), tbObservasi.getValueAt(r, 4).toString(), nikPasien, tbObservasi.getValueAt(r, 5).toString(), nikIbu);
                    if (idpasien.isEmpty()) {
                        skipped.append("\n- ").append(tbObservasi.getValueAt(r, 5)).append(": IHS pasien tidak ditemukan");
                        continue;
                    }
                    iddokter = cekViaSatuSehat.tampilIDParktisi(tbObservasi.getValueAt(r, 13).toString());
                    if (iddokter.isEmpty()) {
                        skipped.append("\n- ").append(tbObservasi.getValueAt(r, 5)).append(": IHS petugas tidak ditemukan");
                        continue;
                    }
                    headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    String tglIso = tbObservasi.getValueAt(r, 2).toString();
                    String catatan = escJson(tbObservasi.getValueAt(r, 11).toString());
                    json = "{"
                            + "\"resourceType\": \"Observation\","
                            + "\"status\": \"final\","
                            + "\"category\": [{\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/observation-category\",\"code\": \"exam\",\"display\": \"Exam\"}]}],"
                            + "\"code\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"415690000\",\"display\": \"Adverse reaction to vaccine (disorder)\"}]},"
                            + "\"subject\": {\"reference\": \"Patient/" + idpasien + "\"},"
                            + "\"encounter\": {\"reference\": \"Encounter/" + tbObservasi.getValueAt(r, 7) + "\"},"
                            + "\"effectiveDateTime\": \"" + tglIso + "\","
                            + "\"issued\": \"" + tglIso + "\","
                            + "\"performer\": [{\"reference\": \"Practitioner/" + iddokter + "\"}],"
                            + "\"valueCodeableConcept\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"" + escJson(tbObservasi.getValueAt(r, 9).toString()) + "\",\"display\": \"" + escJson(tbObservasi.getValueAt(r, 10).toString()) + "\"}]}"
                            + (!catatan.isEmpty() ? ",\"note\": [{\"text\": \"" + catatan + "\"}]" : "")
                            + "}";
                    requestEntity = new HttpEntity(json, headers);
                    json = api.getRest().exchange(link + "/Observation", HttpMethod.POST, requestEntity, String.class).getBody();
                    root = mapper.readTree(json);
                    response = root.path("id");
                    if (!response.asText().equals("")) {
                        if (Sequel.mengedittf2("imunisasi_observasi", "id=?", "id_observation_ss=?,status_kirim=1", 2, new String[]{
                            response.asText(), tbObservasi.getValueAt(r, 1).toString()
                        })) {
                            tbObservasi.setValueAt(response.asText(), r, 14);
                            tbObservasi.setValueAt(false, r, 0);
                        }
                    }
                } catch (org.springframework.web.client.HttpClientErrorException e) {
                    System.out.println("Notifikasi Observasi KIPI HTTP " + e.getStatusCode() + " : " + e.getResponseBodyAsString());
                    skipped.append("\n- ").append(tbObservasi.getValueAt(r, 5)).append(": HTTP ").append(e.getStatusCode());
                } catch (Exception e) {
                    System.out.println("Notifikasi Observasi KIPI SS: " + e);
                    skipped.append("\n- ").append(tbObservasi.getValueAt(r, 5)).append(": ").append(e.getMessage());
                }
            }
        }
        if (skipped.length() > 0) {
            fungsi.validasi.showMessage( "Beberapa data observasi KIPI tidak terkirim:" + skipped.toString(), "Info", JOptionPane.WARNING_MESSAGE);
        }
    }

    private String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ");
    }

    public void isCek(){
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_Immunization());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_Immunization());
    }
    
    public JTable getTable(){
        return tbObat;
    }
}
