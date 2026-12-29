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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
public final class SatuSehatKirimMedicationDispense extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi=koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;   
    private int i=0;
    private String link="",json="",idpasien="",iddokter="",signa1="1",signa2="1",idrequest="";
    private ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers ;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat=new SatuSehatCekNIK();   
    private StringBuilder htmlContent;   
    private String[] arrSplit;
    
    /** Creates new form DlgKamar
     * @param parent
     * @param modal */
    public SatuSehatKirimMedicationDispense(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10,2);
        setSize(628,674);

        tabMode=new DefaultTableModel(null,new String[]{
                "P","Tanggal Registrasi","No.Rawat","No.RM","Nama Pasien","No.KTP Pasien","Dokter Penanggung Jawab","No.KTP Praktisi",
                "ID Encounter","KFA Code","KFA System","Kode Barang","KFA Display","Form Code","Form System","Form Display",
                "Route Code","Route System","Route Display","Denominator Code","Denominator System","Tanggal & Jam Resep","Jumlah",
                "ID Medication","Aturan Pakai","No.Resep","ID Medication Dispense","No.Batch","No.Faktur","Tgl.Validasi","Status",
                "ID Location","Asal Depo"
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
                 java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,java.lang.String.class,
                 java.lang.String.class,java.lang.String.class,java.lang.String.class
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

        for (i = 0; i < 33; i++) {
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
                column.setPreferredWidth(150);
            }else if(i==7){
                column.setPreferredWidth(110);
            }else if(i==8){
                column.setPreferredWidth(210);
            }else if(i==9){
                column.setPreferredWidth(80);
            }else if(i==10){
                column.setPreferredWidth(200);
            }else if(i==11){
                column.setPreferredWidth(85);
            }else if(i==12){
                column.setPreferredWidth(150);
            }else if(i==13){
                column.setPreferredWidth(80);
            }else if(i==14){
                column.setPreferredWidth(200);
            }else if(i==15){
                column.setPreferredWidth(150);
            }else if(i==16){
                column.setPreferredWidth(80);
            }else if(i==17){
                column.setPreferredWidth(200);
            }else if(i==18){
                column.setPreferredWidth(150);
            }else if(i==19){
                column.setPreferredWidth(100);
            }else if(i==20){
                column.setPreferredWidth(150);
            }else if(i==21){
                column.setPreferredWidth(115);
            }else if(i==22){
                column.setPreferredWidth(45);
            }else if(i==23){
                column.setPreferredWidth(210);
            }else if(i==24){
                column.setPreferredWidth(160);
            }else if(i==25){
                column.setPreferredWidth(110);
            }else if(i==26){
                column.setPreferredWidth(210);
            }else if(i==27){
                column.setPreferredWidth(70);
            }else if(i==28){
                column.setPreferredWidth(70);
            }else if(i==29){
                column.setPreferredWidth(110);
            }else if(i==30){
                column.setPreferredWidth(50);
            }else if(i==31){
                column.setPreferredWidth(210);
            }else if(i==32){
                column.setPreferredWidth(160);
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
        isDepo();
    }
    
    

    /** This method is called from within the constructor to
     * initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is
     * always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">                          
    private void initComponents() {

        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        BtnAll = new widget.Button();
        BtnBelumKirim = new widget.Button();
        BtnKirim = new widget.Button();
        BtnUpdate = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel18 = new widget.Label();
        CmbDepo = new widget.ComboBox();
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

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML"); // NOI18N

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setIconImage(null);
        setIconImages(null);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Medication Dispense Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50))); // NOI18N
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

        BtnBelumKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        BtnBelumKirim.setMnemonic('B');
        BtnBelumKirim.setText("Belum Terkirim");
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

        jLabel15.setText("Tgl.Beri :");
        jLabel15.setName("jLabel15"); // NOI18N
        jLabel15.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "31-01-2024" }));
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

        DTPCari2.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "31-01-2024" }));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2"); // NOI18N
        DTPCari2.setOpaque(false);
        DTPCari2.setPreferredSize(new java.awt.Dimension(95, 23));
        panelGlass9.add(DTPCari2);

        jLabel18.setText("Asal Depo :");
        jLabel18.setName("jLabel18"); // NOI18N
        jLabel18.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel18);

        CmbDepo.setName("CmbDepo"); // NOI18N
        CmbDepo.setPreferredSize(new java.awt.Dimension(150, 23));
        CmbDepo.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                CmbDepoItemStateChanged(evt);
            }
        });
        panelGlass9.add(CmbDepo);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16"); // NOI18N
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); // NOI18N
        TCari.setPreferredSize(new java.awt.Dimension(170, 23));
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
    }// </editor-fold>                        

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {                                          
        dispose();
    }                                         

    private void BtnKeluarKeyPressed(java.awt.event.KeyEvent evt) {                                     
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            dispose();
        }else{Valid.pindah(evt,BtnPrint,BtnKeluar);}
    }                                    

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {                                         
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
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Dokter Penanggung Jawab</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.KTP Praktisi</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kode Barang</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Route Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Denominator Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Denominator System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal & Jam Beri</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Jumlah</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Medication</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Aturan Pakai</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Resep</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Medication Dispense</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Batch</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Faktur</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>"+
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
                            "<td valign='top'>"+tbObat.getValueAt(i,29).toString()+"</td>"+
                        "</tr>");
                }
                LoadHTML.setText(
                    "<html>"+
                      "<table width='3000px' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
                       htmlContent.toString()+
                      "</table>"+
                    "</html>"
                );
                htmlContent=null;

                // FIX: pakai user.home sebagai base path supaya file pasti bisa ditulis
                String basePath = System.getProperty("user.home") + java.io.File.separator;
                File g = new File(basePath+"file2.css");            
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

                File f = new File(basePath+"DataSatuSehatMedicationDispense.html");            
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
                bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                            "<link href=\""+basePath.replace("\\","\\\\")+"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                            "<table width='3000px' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                                "<tr class='isi2'>"+
                                    "<td valign='top' align='center'>"+
                                        "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                        akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                        akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                        "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT MEDICATION DISPENSE<br><br></font>"+        
                                    "</td>"+
                               "</tr>"+
                            "</table>")
                );
                bw.close();                         
                Desktop.getDesktop().browse(f.toURI());
            }catch(Exception e){
                System.out.println("Notifikasi : "+e);
                fungsi.validasi.showMessage("Gagal membuat file print.\n"+e.getMessage(),"Notifikasi",JOptionPane.WARNING_MESSAGE);
            }           
        }
        this.setCursor(Cursor.getDefaultCursor());       
    }                                        

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {                                 
        if(evt.getKeyCode()==KeyEvent.VK_ENTER){
            BtnCariActionPerformed(null);
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_DOWN){
            BtnCariActionPerformed(null);
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_UP){
            BtnKeluar.requestFocus();
        }else if(evt.getKeyCode()==KeyEvent.VK_UP){
            tbObat.requestFocus();
        }
    }                                

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {                                        
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }                                       

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {                                   
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnCariActionPerformed(null);
        }else{
            Valid.pindah(evt,TCari,BtnPrint);
        }
    }                                  

    private static final Pattern SIGNA_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*x\\s*(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);

    private String safeStr(Object val) {
        return val == null ? "" : val.toString().trim();
    }

    private String buildDaysSupplyJson(String qtyStr, String signa1, String signa2) {
        try {
            double q = Double.parseDouble(qtyStr.replace(",", "."));
            double s1 = Double.parseDouble(signa1.replace(",", "."));
            double s2 = Double.parseDouble(signa2.replace(",", "."));
            if (q > 0 && s1 > 0 && s2 > 0) {
                int days = (int) Math.max(1, Math.round(q / (s1 * s2)));
                return "\"daysSupply\": {\"value\": " + days + ",\"unit\": \"Day\",\"system\": \"http://unitsofmeasure.org\",\"code\": \"d\"},";
            }
        } catch (Exception e) {
            // abaikan jika format qty/signa bukan angka
        }
        return "";
    }

    private String escapeJson(String val) {
        if (val == null) {
            return "";
        }
        return val.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\r", " ")
                  .replace("\n", " ")
                  .replace("\t", " ");
    }

    private String[] parseSigna(String aturan) {
        String freq = "1";
        String dose = "1";
        String raw = safeStr(aturan);
        if (!raw.isEmpty()) {
            Matcher m = SIGNA_PATTERN.matcher(raw);
            if (m.find()) {
                try {
                    double f = Double.parseDouble(m.group(1));
                    double d = Double.parseDouble(m.group(2));
                    if (f > 0 && f <= 24) {
                        freq = m.group(1);
                    }
                    if (d > 0) {
                        dose = m.group(2);
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return new String[]{freq, dose};
    }

    private Date parseWibDateTime(String rawDateTime) {
        String raw = safeStr(rawDateTime);
        if (raw.isEmpty() || raw.startsWith("null") || raw.startsWith("0000")) {
            return null;
        }
        if (raw.contains(".")) {
            raw = raw.substring(0, raw.indexOf("."));
        }
        raw = raw.replace("T", " ");
        if (raw.length() == 10) {
            raw = raw + " 00:00:00";
        } else if (raw.length() == 16) {
            raw = raw + ":00";
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            sdf.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
            return sdf.parse(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private String formatIsoWib(Date dt) {
        SimpleDateFormat sdfOut = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
        sdfOut.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        return sdfOut.format(dt);
    }

    private Date clampToNowWib(Date dt, Date nowSafe) {
        if (dt == null) {
            return nowSafe;
        }
        return dt.after(nowSafe) ? nowSafe : dt;
    }

    private String lookupMedicationRequestId(String noResep, String noRawat, String kodeBrng) {
        String[][] queries = new String[][]{
            {"select id_medicationrequest from satu_sehat_medicationrequest where no_resep=? and kode_brng=? limit 1", noResep, kodeBrng},
            {"select id_medicationrequest from satu_sehat_medicationrequest_racikan where no_resep=? and kode_brng=? limit 1", noResep, kodeBrng},
            {"select mr.id_medicationrequest from satu_sehat_medicationrequest mr inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? order by ro.no_resep desc limit 1", noRawat, kodeBrng},
            {"select mr.id_medicationrequest from satu_sehat_medicationrequest_racikan mr inner join resep_obat ro on ro.no_resep=mr.no_resep where ro.no_rawat=? and mr.kode_brng=? order by ro.no_resep desc limit 1", noRawat, kodeBrng}
        };
        for (String[] q : queries) {
            if (safeStr(q[1]).isEmpty() || safeStr(q[2]).isEmpty()) {
                continue;
            }
            try (PreparedStatement pst = koneksi.prepareStatement(q[0])) {
                pst.setString(1, q[1]);
                pst.setString(2, q[2]);
                try (ResultSet rst = pst.executeQuery()) {
                    if (rst.next() && rst.getString(1) != null && !rst.getString(1).trim().isEmpty()) {
                        return rst.getString(1).trim();
                    }
                }
            } catch (Exception e) {
                System.out.println("Lookup MedicationRequest error : " + e);
            }
        }
        return "";
    }

    private String buildMedicationDispenseJson(int row, String existingId, String idPasien, String idDokter, String idRequest) {
        String obatDisplay = safeStr(tbObat.getValueAt(row, 12));
        if (obatDisplay.length() > 250) {
            obatDisplay = obatDisplay.substring(0, 250);
        }
        String[] signa = parseSigna(safeStr(tbObat.getValueAt(row, 24)));
        signa2 = signa[0];
        signa1 = signa[1];

        Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
        Date dtBeri = clampToNowWib(parseWibDateTime(safeStr(tbObat.getValueAt(row, 29))), nowSafe);
        Date dtResepRaw = parseWibDateTime(safeStr(tbObat.getValueAt(row, 21)));
        Date dtResep = (dtResepRaw == null) ? dtBeri : clampToNowWib(dtResepRaw, nowSafe);
        if (dtResep.after(dtBeri)) {
            dtResep = dtBeri;
        }
        String tsResep = formatIsoWib(dtResep);
        String tsBeri = formatIsoWib(dtBeri);

        String statusRaw = safeStr(tbObat.getValueAt(row, 30));
        String catCode = statusRaw.equalsIgnoreCase("Ranap") ? "inpatient" : "outpatient";
        String catDisplay = statusRaw.equalsIgnoreCase("Ranap") ? "Inpatient" : "Outpatient";
        String idLocation = safeStr(tbObat.getValueAt(row, 31));
        String nmBangsal = safeStr(tbObat.getValueAt(row, 32));
        if (nmBangsal.isEmpty()) {
            nmBangsal = "Depo Farmasi";
        }
        String idPart = safeStr(existingId).isEmpty() ? "" : "\"id\": \"" + escapeJson(existingId) + "\",";
        String locPart = idLocation.isEmpty() ? "" :
            "\"location\": {" +
                "\"reference\": \"Location/" + escapeJson(idLocation) + "\"," +
                "\"display\": \"" + escapeJson(nmBangsal) + "\"" +
            "},";
        String authPart = safeStr(idRequest).isEmpty() ? "" :
            "\"authorizingPrescription\": [{" +
                "\"reference\": \"MedicationRequest/" + escapeJson(idRequest) + "\"" +
            "}],";
        String denomCode = escapeJson(safeStr(tbObat.getValueAt(row, 19)));
        String denomSystem = escapeJson(safeStr(tbObat.getValueAt(row, 20)));
        String qtyStr = safeStr(tbObat.getValueAt(row, 22));
        if (qtyStr.isEmpty()) {
            qtyStr = "1";
        }

        return "{" +
            "\"resourceType\": \"MedicationDispense\"," +
            idPart +
            "\"identifier\": [" +
                "{" +
                    "\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + koneksiDB.IDSATUSEHAT() + "\"," +
                    "\"use\": \"official\"," +
                    "\"value\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 25))) + "\"" +
                "}," +
                "{" +
                    "\"system\": \"http://sys-ids.kemkes.go.id/prescription-item/" + koneksiDB.IDSATUSEHAT() + "\"," +
                    "\"use\": \"official\"," +
                    "\"value\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 11))) + "\"" +
                "}" +
            "]," +
            "\"status\": \"completed\"," +
            "\"category\": {" +
                "\"coding\": [" +
                    "{" +
                        "\"system\": \"http://terminology.hl7.org/fhir/CodeSystem/medicationdispense-category\"," +
                        "\"code\": \"" + catCode + "\"," +
                        "\"display\": \"" + catDisplay + "\"" +
                    "}" +
                "]" +
            "}," +
            "\"medicationReference\": {" +
                "\"reference\": \"Medication/" + escapeJson(safeStr(tbObat.getValueAt(row, 23))) + "\"," +
                "\"display\": \"" + escapeJson(obatDisplay) + "\"" +
            "}," +
            "\"subject\": {" +
                "\"reference\": \"Patient/" + escapeJson(idPasien) + "\"," +
                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 4))) + "\"" +
            "}," +
            "\"context\": {" +
                "\"reference\": \"Encounter/" + escapeJson(safeStr(tbObat.getValueAt(row, 8))) + "\"" +
            "}," +
            "\"performer\": [" +
                "{" +
                    "\"actor\": {" +
                        "\"reference\": \"Practitioner/" + escapeJson(idDokter) + "\"," +
                        "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 6))) + "\"" +
                    "}" +
                "}" +
            "]," +
            locPart +
            authPart +
            "\"quantity\": {" +
                "\"value\": " + qtyStr + "," +
                "\"unit\": \"" + denomCode + "\"," +
                "\"system\": \"" + denomSystem + "\"," +
                "\"code\": \"" + denomCode + "\"" +
            "}," +
            "\"whenPrepared\": \"" + tsResep + "\"," +
            "\"whenHandedOver\": \"" + tsBeri + "\"," +
            buildDaysSupplyJson(qtyStr, signa1, signa2) +
            "\"dosageInstruction\": [" +
                "{" +
                    "\"sequence\": 1," +
                    "\"text\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 24))) + "\"," +
                    "\"timing\": {" +
                        "\"repeat\": {" +
                            "\"frequency\": " + signa2 + "," +
                            "\"period\": 1," +
                            "\"periodUnit\": \"d\"" +
                        "}" +
                    "}," +
                    "\"route\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 17))) + "\"," +
                                "\"code\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 16))) + "\"," +
                                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 18))) + "\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"doseAndRate\": [" +
                        "{" +
                            "\"doseQuantity\": {" +
                                "\"value\": " + signa1 + "," +
                                "\"unit\": \"" + denomCode + "\"," +
                                "\"system\": \"" + denomSystem + "\"," +
                                "\"code\": \"" + denomCode + "\"" +
                            "}" +
                        "}" +
                    "]" +
                "}" +
            "]" +
        "}";
    }

    private String buildMedicationRequestJson(int row, String idPasien, String idDokter) {
        String obatDisplay = safeStr(tbObat.getValueAt(row, 12));
        if (obatDisplay.length() > 250) {
            obatDisplay = obatDisplay.substring(0, 250);
        }
        String[] signa = parseSigna(safeStr(tbObat.getValueAt(row, 24)));
        String freq = signa[0];
        String dose = signa[1];

        Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
        Date dtBeri = clampToNowWib(parseWibDateTime(safeStr(tbObat.getValueAt(row, 29))), nowSafe);
        Date dtResepRaw = parseWibDateTime(safeStr(tbObat.getValueAt(row, 21)));
        Date dtResep = (dtResepRaw == null) ? dtBeri : clampToNowWib(dtResepRaw, nowSafe);
        if (dtResep.after(dtBeri)) {
            dtResep = dtBeri;
        }
        String authoredOn = formatIsoWib(dtResep);

        String statusRaw = safeStr(tbObat.getValueAt(row, 30));
        String catCode = statusRaw.equalsIgnoreCase("Ranap") ? "inpatient" : "outpatient";
        String catDisplay = statusRaw.equalsIgnoreCase("Ranap") ? "Inpatient" : "Outpatient";
        String denomCode = escapeJson(safeStr(tbObat.getValueAt(row, 19)));
        String denomSystem = escapeJson(safeStr(tbObat.getValueAt(row, 20)));
        String qtyStr = safeStr(tbObat.getValueAt(row, 22));
        if (qtyStr.isEmpty()) {
            qtyStr = "1";
        }

        return "{" +
            "\"resourceType\": \"MedicationRequest\"," +
            "\"identifier\": [" +
                "{" +
                    "\"system\": \"http://sys-ids.kemkes.go.id/prescription/" + koneksiDB.IDSATUSEHAT() + "\"," +
                    "\"use\": \"official\"," +
                    "\"value\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 25))) + "\"" +
                "}," +
                "{" +
                    "\"system\": \"http://sys-ids.kemkes.go.id/prescription-item/" + koneksiDB.IDSATUSEHAT() + "\"," +
                    "\"use\": \"official\"," +
                    "\"value\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 11))) + "\"" +
                "}" +
            "]," +
            "\"status\": \"completed\"," +
            "\"intent\": \"order\"," +
            "\"category\": [{" +
                "\"coding\": [{" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/medicationrequest-category\"," +
                    "\"code\": \"" + catCode + "\"," +
                    "\"display\": \"" + catDisplay + "\"" +
                "}]" +
            "}]," +
            "\"medicationReference\": {" +
                "\"reference\": \"Medication/" + escapeJson(safeStr(tbObat.getValueAt(row, 23))) + "\"," +
                "\"display\": \"" + escapeJson(obatDisplay) + "\"" +
            "}," +
            "\"subject\": {" +
                "\"reference\": \"Patient/" + escapeJson(idPasien) + "\"," +
                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 4))) + "\"" +
            "}," +
            "\"encounter\": {" +
                "\"reference\": \"Encounter/" + escapeJson(safeStr(tbObat.getValueAt(row, 8))) + "\"" +
            "}," +
            "\"authoredOn\": \"" + authoredOn + "\"," +
            "\"requester\": {" +
                "\"reference\": \"Practitioner/" + escapeJson(idDokter) + "\"," +
                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 6))) + "\"" +
            "}," +
            "\"dosageInstruction\": [{" +
                "\"sequence\": 1," +
                "\"patientInstruction\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 24))) + "\"," +
                "\"timing\": {" +
                    "\"repeat\": {" +
                        "\"frequency\": " + freq + "," +
                        "\"period\": 1," +
                        "\"periodUnit\": \"d\"" +
                    "}" +
                "}," +
                "\"route\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 17))) + "\"," +
                        "\"code\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 16))) + "\"," +
                        "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 18))) + "\"" +
                    "}]" +
                "}," +
                "\"doseAndRate\": [{" +
                    "\"doseQuantity\": {" +
                        "\"value\": " + dose + "," +
                        "\"unit\": \"" + denomCode + "\"," +
                        "\"system\": \"" + denomSystem + "\"," +
                        "\"code\": \"" + denomCode + "\"" +
                    "}" +
                "}]" +
            "}]," +
            "\"dispenseRequest\": {" +
                "\"quantity\": {" +
                    "\"value\": " + qtyStr + "," +
                    "\"unit\": \"" + denomCode + "\"," +
                    "\"system\": \"" + denomSystem + "\"," +
                    "\"code\": \"" + denomCode + "\"" +
                "}," +
                "\"performer\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
            "}" +
        "}";
    }

    private String buildMedicationStatementJson(int row, String idPasien) {
        String obatDisplay = safeStr(tbObat.getValueAt(row, 12));
        if (obatDisplay.length() > 250) {
            obatDisplay = obatDisplay.substring(0, 250);
        }
        String[] signa = parseSigna(safeStr(tbObat.getValueAt(row, 24)));
        String freq = signa[0];
        String dose = signa[1];

        Date nowSafe = new Date(System.currentTimeMillis() - 15000L);
        Date dtBeri = clampToNowWib(parseWibDateTime(safeStr(tbObat.getValueAt(row, 29))), nowSafe);
        Date dtResepRaw = parseWibDateTime(safeStr(tbObat.getValueAt(row, 21)));
        Date dtAsserted = (dtResepRaw == null) ? dtBeri : clampToNowWib(dtResepRaw, nowSafe);
        String dateAsserted = formatIsoWib(dtAsserted);

        String statusRaw = safeStr(tbObat.getValueAt(row, 30));
        String catCode = statusRaw.equalsIgnoreCase("Ranap") ? "inpatient" : "outpatient";
        String catDisplay = statusRaw.equalsIgnoreCase("Ranap") ? "Inpatient" : "Outpatient";
        String denomCode = escapeJson(safeStr(tbObat.getValueAt(row, 19)));
        String denomSystem = escapeJson(safeStr(tbObat.getValueAt(row, 20)));

        return "{" +
            "\"resourceType\": \"MedicationStatement\"," +
            "\"identifier\": [{" +
                "\"system\": \"http://sys-ids.kemkes.go.id/medicationstatement/" + koneksiDB.IDSATUSEHAT() + "\"," +
                "\"use\": \"official\"," +
                "\"value\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 25)) + "-" + safeStr(tbObat.getValueAt(row, 11))) + "\"" +
            "}]," +
            "\"status\": \"completed\"," +
            "\"category\": {" +
                "\"coding\": [{" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/medication-statement-category\"," +
                    "\"code\": \"" + catCode + "\"," +
                    "\"display\": \"" + catDisplay + "\"" +
                "}]" +
            "}," +
            "\"medicationReference\": {" +
                "\"reference\": \"Medication/" + escapeJson(safeStr(tbObat.getValueAt(row, 23))) + "\"," +
                "\"display\": \"" + escapeJson(obatDisplay) + "\"" +
            "}," +
            "\"subject\": {" +
                "\"reference\": \"Patient/" + escapeJson(idPasien) + "\"," +
                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 4))) + "\"" +
            "}," +
            "\"dosage\": [{" +
                "\"text\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 24))) + "\"," +
                "\"timing\": {" +
                    "\"repeat\": {" +
                        "\"frequency\": " + freq + "," +
                        "\"period\": 1," +
                        "\"periodUnit\": \"d\"" +
                    "}" +
                "}," +
                "\"route\": {" +
                    "\"coding\": [{" +
                        "\"system\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 17))) + "\"," +
                        "\"code\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 16))) + "\"," +
                        "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 18))) + "\"" +
                    "}]" +
                "}," +
                "\"doseAndRate\": [{" +
                    "\"doseQuantity\": {" +
                        "\"value\": " + dose + "," +
                        "\"unit\": \"" + denomCode + "\"," +
                        "\"system\": \"" + denomSystem + "\"," +
                        "\"code\": \"" + denomCode + "\"" +
                    "}" +
                "}]" +
            "}]," +
            "\"dateAsserted\": \"" + dateAsserted + "\"," +
            "\"informationSource\": {" +
                "\"reference\": \"Patient/" + escapeJson(idPasien) + "\"," +
                "\"display\": \"" + escapeJson(safeStr(tbObat.getValueAt(row, 4))) + "\"" +
            "}," +
            "\"context\": {" +
                "\"reference\": \"Encounter/" + escapeJson(safeStr(tbObat.getValueAt(row, 8))) + "\"" +
            "}," +
            "\"note\": [{\"text\": \"Pasien sudah memahami aturan pakai yang dijelaskan oleh petugas & Obat sudah diserahkan ke pasien\"}]" +
        "}";
    }

    private String postResourceForId(String path, String payload, String label) {
        try {
            System.out.println("URL : " + link + path);
            System.out.println("Request JSON [" + label + "] : " + payload);
            HttpEntity entity = new HttpEntity(payload, headers);
            String resp = api.getRest().exchange(link + path, HttpMethod.POST, entity, String.class).getBody();
            System.out.println("Result JSON [" + label + "] : " + resp);
            JsonNode node = mapper.readTree(resp).path("id");
            return node.asText();
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            System.out.println("HTTP Error " + ex.getStatusCode().value() + " [" + label + "] - Response Body: " + ex.getResponseBodyAsString());
            return "";
        } catch (Exception e) {
            System.out.println("Error [" + label + "] : " + e);
            return "";
        }
    }

    private boolean hasMedicationStatement(String noResep, String kodeBrng) {
        String[] queries = new String[]{
            "select 1 from satu_sehat_medicationstatement where no_resep=? and kode_brng=? limit 1",
            "select 1 from satu_sehat_medicationstatement_racikan where no_resep=? and kode_brng=? limit 1"
        };
        for (String q : queries) {
            try (PreparedStatement pst = koneksi.prepareStatement(q)) {
                pst.setString(1, noResep);
                pst.setString(2, kodeBrng);
                try (ResultSet rst = pst.executeQuery()) {
                    if (rst.next()) {
                        return true;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private boolean hasMedicationAdministration(String noRawat, String waktuSimpan, String kodeBrng, String tglPemberian) {
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select 1 from satu_sehat_medicationadministration " +
                "where (no_rawat=? and waktu_simpan=? and slot_ke=1) " +
                "   or (no_rawat=? and kode_brng=? and tgl_pemberian=?) limit 1")) {
            pst.setString(1, noRawat);
            pst.setString(2, waktuSimpan);
            pst.setString(3, noRawat);
            pst.setString(4, kodeBrng);
            pst.setString(5, tglPemberian);
            try (ResultSet rst = pst.executeQuery()) {
                return rst.next();
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    private void prosesKirimAtauUpdate(boolean isUpdate) {
        int selected = 0, sent = 0, autoReqSent = 0, autoAdminSent = 0, autoStmtSent = 0;
        int skipMapping = 0, skipMedReq = 0, skipIdentitas = 0, failedApi = 0;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            boolean checked = "true".equals(safeStr(tbObat.getValueAt(i, 0)));
            String existingId = safeStr(tbObat.getValueAt(i, 26));
            if (!checked || (isUpdate ? existingId.isEmpty() : !existingId.isEmpty())) {
                continue;
            }
            selected++;

            String noKtpPasien = safeStr(tbObat.getValueAt(i, 5));
            String noKtpPraktisi = safeStr(tbObat.getValueAt(i, 7));
            String idEncounter = safeStr(tbObat.getValueAt(i, 8));
            if (noKtpPraktisi.isEmpty() || idEncounter.isEmpty()) {
                skipIdentitas++;
                System.out.println("Skip [" + safeStr(tbObat.getValueAt(i, 2)) + "/" + safeStr(tbObat.getValueAt(i, 11)) + "]: KTP praktisi atau ID Encounter kosong");
                continue;
            }

            String idMedication = safeStr(tbObat.getValueAt(i, 23));
            String routeSystem = safeStr(tbObat.getValueAt(i, 17));
            String routeCode = safeStr(tbObat.getValueAt(i, 16));
            String denomSystem = safeStr(tbObat.getValueAt(i, 20));
            String denomCode = safeStr(tbObat.getValueAt(i, 19));
            if (idMedication.isEmpty() || routeSystem.isEmpty() || routeCode.isEmpty() || denomSystem.isEmpty() || denomCode.isEmpty()) {
                skipMapping++;
                System.out.println("Skip [" + safeStr(tbObat.getValueAt(i, 2)) + "/" + safeStr(tbObat.getValueAt(i, 11)) + "]: Mapping KFA / ID Medication / Route / Denominator belum lengkap");
                continue;
            }

            try {
                idpasien = safeStr(cekViaSatuSehat.resolvePatientIHS(safeStr(tbObat.getValueAt(i, 2)), safeStr(tbObat.getValueAt(i, 3)), noKtpPasien, safeStr(tbObat.getValueAt(i, 4))));
                iddokter = safeStr(cekViaSatuSehat.tampilIDParktisi(noKtpPraktisi));
                if (idpasien.isEmpty() || iddokter.isEmpty()) {
                    skipIdentitas++;
                    System.out.println("Skip [" + safeStr(tbObat.getValueAt(i, 2)) + "/" + safeStr(tbObat.getValueAt(i, 11)) + "]: IHS Pasien/Praktisi tidak ditemukan");
                    continue;
                }

                String noRawat = safeStr(tbObat.getValueAt(i, 2));
                String noResep = safeStr(tbObat.getValueAt(i, 25));
                String kodeBrng = safeStr(tbObat.getValueAt(i, 11));

                headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());

                idrequest = lookupMedicationRequestId(noResep, noRawat, kodeBrng);
                if (idrequest.isEmpty() && !noResep.isEmpty()) {
                    String reqJson = buildMedicationRequestJson(i, idpasien, iddokter);
                    String newReqId = postResourceForId("/MedicationRequest", reqJson, "Auto-MedicationRequest");
                    if (!newReqId.isEmpty()) {
                        Sequel.menyimpantf2("satu_sehat_medicationrequest", "?,?,?", "Obat/Alkes", 3, new String[]{
                            noResep, kodeBrng, newReqId
                        });
                        idrequest = newReqId;
                        autoReqSent++;
                    }
                }
                if (idrequest.isEmpty()) {
                    skipMedReq++;
                    System.out.println("Skip [" + noRawat + "/" + kodeBrng + "]: Auto-create MedicationRequest gagal / tidak memiliki no_resep");
                    continue;
                }

                json = buildMedicationDispenseJson(i, isUpdate ? existingId : "", idpasien, iddokter, idrequest);
                String endpoint = isUpdate ? link + "/MedicationDispense/" + existingId : link + "/MedicationDispense";
                HttpMethod method = isUpdate ? HttpMethod.PUT : HttpMethod.POST;
                System.out.println("URL : " + endpoint);
                System.out.println("Request JSON : " + json);
                requestEntity = new HttpEntity(json, headers);
                try {
                    json = api.getRest().exchange(endpoint, method, requestEntity, String.class).getBody();
                } catch (org.springframework.web.client.HttpClientErrorException ex) {
                    failedApi++;
                    System.out.println("HTTP Error " + ex.getStatusCode().value() + " - Response Body: " + ex.getResponseBodyAsString());
                    continue;
                }
                System.out.println("Result JSON : " + json);
                root = mapper.readTree(json);
                response = root.path("id");
                if (!response.asText().equals("")) {
                    boolean saved = isUpdate || Sequel.menyimpantf2("satu_sehat_medicationdispense", "?,?,?,?,?,?,?", "Obat/Alkes", 7, new String[]{
                        noRawat, tbObat.getValueAt(i, 29).toString().substring(0, 10), tbObat.getValueAt(i, 29).toString().substring(11, 19),
                        kodeBrng, tbObat.getValueAt(i, 27).toString(), tbObat.getValueAt(i, 28).toString(), response.asText()
                    });
                    if (saved) {
                        if (!isUpdate) {
                            tbObat.setValueAt(response.asText(), i, 26);
                        }
                        tbObat.setValueAt(false, i, 0);
                        sent++;

                        if (!isUpdate) {
                            String waktuValidasi = safeStr(tbObat.getValueAt(i, 29));
                            String tglBeri = waktuValidasi.length() >= 10 ? waktuValidasi.substring(0, 10) : "";
                            String jamBeri = waktuValidasi.length() >= 19 ? waktuValidasi.substring(11, 19) : "00:00:00";

                            if (!tglBeri.isEmpty() && !hasMedicationAdministration(noRawat, waktuValidasi, kodeBrng, tglBeri)) {
                                String[] signa = parseSigna(safeStr(tbObat.getValueAt(i, 24)));
                                String adminJson = SatuSehatKirimMedicationAdministration.buildMedicationAdministrationPayload(
                                        "", noRawat, waktuValidasi, "1",
                                        tglBeri, jamBeri, safeStr(tbObat.getValueAt(i, 30)),
                                        idMedication, safeStr(tbObat.getValueAt(i, 9)), safeStr(tbObat.getValueAt(i, 10)), safeStr(tbObat.getValueAt(i, 12)),
                                        idpasien, safeStr(tbObat.getValueAt(i, 4)), idEncounter,
                                        iddokter, safeStr(tbObat.getValueAt(i, 6)), idrequest,
                                        signa[1], safeStr(tbObat.getValueAt(i, 24)), "",
                                        routeCode, routeSystem, safeStr(tbObat.getValueAt(i, 18)),
                                        denomCode, denomSystem
                                );
                                String newAdminId = postResourceForId("/MedicationAdministration", adminJson, "Auto-MedicationAdministration");
                                if (!newAdminId.isEmpty()) {
                                    try (PreparedStatement psAdm = koneksi.prepareStatement(
                                            "insert into satu_sehat_medicationadministration " +
                                            "(no_rawat, waktu_simpan, tgl_pemberian, slot_ke, kode_brng, jam_pemberian, id_medicationadministration, tgl_kirim) " +
                                            "values (?,?,?,1,?,?,?,now()) " +
                                            "on duplicate key update kode_brng=values(kode_brng), jam_pemberian=values(jam_pemberian), " +
                                            "id_medicationadministration=values(id_medicationadministration), tgl_kirim=now()")) {
                                        psAdm.setString(1, noRawat);
                                        psAdm.setString(2, waktuValidasi);
                                        psAdm.setString(3, tglBeri);
                                        psAdm.setString(4, kodeBrng);
                                        psAdm.setString(5, jamBeri);
                                        psAdm.setString(6, newAdminId);
                                        psAdm.executeUpdate();
                                        autoAdminSent++;
                                    } catch (Exception exAdm) {
                                        System.out.println("Gagal simpan auto MedicationAdministration: " + exAdm.getMessage());
                                    }
                                }
                            }

                            if (!noResep.isEmpty() && !hasMedicationStatement(noResep, kodeBrng)) {
                                String stmtJson = buildMedicationStatementJson(i, idpasien);
                                String newStmtId = postResourceForId("/MedicationStatement", stmtJson, "Auto-MedicationStatement");
                                if (!newStmtId.isEmpty()) {
                                    Sequel.menyimpantf2("satu_sehat_medicationstatement", "?,?,?", "Obat/Alkes", 3, new String[]{
                                        noResep, kodeBrng, newStmtId
                                    });
                                    autoStmtSent++;
                                }
                            }
                        }
                    }
                } else {
                    failedApi++;
                }
            } catch (Exception e) {
                failedApi++;
                System.out.println("Notifikasi Bridging : " + e);
            }
        }
        if (selected > 0) {
            StringBuilder msg = new StringBuilder();
            msg.append(isUpdate ? "Update" : "Kirim").append(" MedicationDispense selesai:\n");
            msg.append("- MedicationDispense Berhasil: ").append(sent).append("\n");
            if (autoReqSent > 0) {
                msg.append("- Auto-create MedicationRequest: ").append(autoReqSent).append("\n");
            }
            if (autoAdminSent > 0) {
                msg.append("- Auto-kirim MedicationAdministration: ").append(autoAdminSent).append("\n");
            }
            if (autoStmtSent > 0) {
                msg.append("- Auto-kirim MedicationStatement: ").append(autoStmtSent).append("\n");
            }
            if (skipMedReq > 0) {
                msg.append("- Dilewati (gagal/tanpa MedicationRequest): ").append(skipMedReq).append("\n");
            }
            if (skipMapping > 0) {
                msg.append("- Dilewati (obat belum mapping KFA / kirim Medication): ").append(skipMapping).append("\n");
            }
            if (skipIdentitas > 0) {
                msg.append("- Dilewati (IHS Pasien / Praktisi / Encounter kosong): ").append(skipIdentitas).append("\n");
            }
            if (failedApi > 0) {
                msg.append("- Gagal respon API Satu Sehat: ").append(failedApi).append(" (lihat log console)");
            }
            fungsi.validasi.showMessage( msg.toString());
        }
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {                                         
        prosesKirimAtauUpdate(false);
    }

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {                                             
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(true,i,0);
        }
    }                                            

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {                                            
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(false,i,0);
        }
    }                                           

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {                                                   
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 26).toString().trim().equals("")) {
                tbObat.setValueAt(true, i, 0);
            } else {
                tbObat.setValueAt(false, i, 0);
            }
        }
    }                                                  

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {                                          
        prosesKirimAtauUpdate(true);
    }                                         

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {                                       
        TCari.setText("");
        if(CmbDepo.getItemCount()>0) CmbDepo.setSelectedIndex(0);
        tampil();
    }                                      

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {                                  
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            TCari.setText("");
            if(CmbDepo.getItemCount()>0) CmbDepo.setSelectedIndex(0);
            tampil();
        }else{
            Valid.pindah(evt, BtnPrint, BtnKeluar);
        }
    }

    private void CmbDepoItemStateChanged(java.awt.event.ItemEvent evt) {                                         
        if(evt.getStateChange()==java.awt.event.ItemEvent.SELECTED){
            tampil();
        }
    }                                 

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimMedicationDispense dialog = new SatuSehatKirimMedicationDispense(new javax.swing.JFrame(), true);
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
        ppPilihBelumDikirimActionPerformed(evt);
    }//GEN-LAST:event_BtnBelumKirimActionPerformed

    private void BtnBelumKirimKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnBelumKirimKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnBelumKirimActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnAll, BtnKirim);
        }
    }//GEN-LAST:event_BtnBelumKirimKeyPressed

                         
    private widget.Button BtnAll;
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Button BtnUpdate;
    private widget.ComboBox CmbDepo;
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
    private widget.Label jLabel18;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbObat;
    // End of variables declaration                   
    
    private boolean hasMedicationBatchTable() {
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select 1 from information_schema.tables where table_schema=database() and table_name='satu_sehat_medication_batch' limit 1");
             ResultSet rst = pst.executeQuery()) {
            return rst.next();
        } catch (Exception e) {
            return false;
        }
    }

    private void tampil() {
        if(tabMode==null){
            return;
        }
        Valid.tabelKosong(tabMode);
        try{
            String filterDepo = "";
            if(CmbDepo.getSelectedIndex()>0 && !CmbDepo.getSelectedItem().toString().equals("Semua")){
                filterDepo = "and detail_pemberian_obat.kd_bangsal = ? ";
            }
            boolean hasBatchTable = hasMedicationBatchTable();
            String idMedSelect = hasBatchTable
                    ? "coalesce(nullif(satu_sehat_medication_batch.id_medication,''), nullif(satu_sehat_medication.id_medication,''), '') as id_medication,"
                    : "ifnull(satu_sehat_medication.id_medication,'') as id_medication,";
            String joinMedBatch = hasBatchTable
                    ? "left join satu_sehat_medication_batch on satu_sehat_medication_batch.kode_brng=detail_pemberian_obat.kode_brng "
                    + "and satu_sehat_medication_batch.no_batch=detail_pemberian_obat.no_batch "
                    + "and satu_sehat_medication_batch.no_faktur=detail_pemberian_obat.no_faktur "
                    : "";

            String resepMatchExpr =
                    "coalesce(" +
                    "(select ro.no_resep from resep_obat ro " +
                    " where ro.no_rawat=detail_pemberian_obat.no_rawat " +
                    "   and ro.tgl_perawatan=detail_pemberian_obat.tgl_perawatan " +
                    "   and ro.jam=detail_pemberian_obat.jam " +
                    " order by ro.no_resep desc limit 1), " +
                    "(select ro.no_resep from resep_obat ro " +
                    " inner join resep_dokter rd on rd.no_resep=ro.no_resep " +
                    " where ro.no_rawat=detail_pemberian_obat.no_rawat " +
                    "   and rd.kode_brng=detail_pemberian_obat.kode_brng " +
                    " order by ro.tgl_peresepan desc, ro.jam_peresepan desc, ro.no_resep desc limit 1), " +
                    "(select ro.no_resep from resep_obat ro " +
                    " inner join resep_dokter_racikan_detail rdr on rdr.no_resep=ro.no_resep " +
                    " where ro.no_rawat=detail_pemberian_obat.no_rawat " +
                    "   and rdr.kode_brng=detail_pemberian_obat.kode_brng " +
                    " order by ro.tgl_peresepan desc, ro.jam_peresepan desc, ro.no_resep desc limit 1)" +
                    ")";
            String aturanExpr =
                    "ifnull((select ap.aturan from aturan_pakai ap " +
                    " where ap.no_rawat=detail_pemberian_obat.no_rawat " +
                    "   and ap.kode_brng=detail_pemberian_obat.kode_brng " +
                    " order by (ap.tgl_perawatan=detail_pemberian_obat.tgl_perawatan and ap.jam=detail_pemberian_obat.jam) desc, " +
                    "          ap.tgl_perawatan desc, ap.jam desc limit 1), '') as aturan,";

            // === QUERY RALAN ===
            ps=koneksi.prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "pegawai.nama,pegawai.no_ktp as ktppraktisi,satu_sehat_encounter.id_encounter,"+
                   "ifnull(satu_sehat_mapping_obat.obat_code,'') as obat_code,ifnull(satu_sehat_mapping_obat.obat_system,'') as obat_system,"+
                   "detail_pemberian_obat.kode_brng,ifnull(satu_sehat_mapping_obat.obat_display,'') as obat_display,"+
                   "ifnull(satu_sehat_mapping_obat.form_code,'') as form_code,ifnull(satu_sehat_mapping_obat.form_system,'') as form_system,"+
                   "ifnull(satu_sehat_mapping_obat.form_display,'') as form_display,"+
                   "ifnull(satu_sehat_mapping_obat.route_code,'') as route_code,ifnull(satu_sehat_mapping_obat.route_system,'') as route_system,"+
                   "ifnull(satu_sehat_mapping_obat.route_display,'') as route_display,"+
                   "ifnull(satu_sehat_mapping_obat.denominator_code,'') as denominator_code,"+
                   "ifnull(satu_sehat_mapping_obat.denominator_system,'') as denominator_system,"+
                   "resep_obat.tgl_peresepan,resep_obat.jam_peresepan,detail_pemberian_obat.jml,"+
                   idMedSelect+
                   aturanExpr+"resep_obat.no_resep,"+
                   "ifnull(satu_sehat_medicationdispense.id_medicationdispanse,'') as id_medicationdispanse,"+
                   "detail_pemberian_obat.no_batch,detail_pemberian_obat.no_faktur,"+
                   "detail_pemberian_obat.tgl_perawatan,detail_pemberian_obat.jam,"+
                   "coalesce(nullif(satu_sehat_mapping_lokasi_depo_farmasi.id_lokasi_satusehat,''), nullif(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,''), '') as id_lokasi_satusehat,"+
                   "ifnull(bangsal.nm_bangsal,'') as nm_bangsal "+
                   "from reg_periksa "+
                   "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=reg_periksa.no_rawat "+
                   "inner join resep_obat on resep_obat.no_resep="+resepMatchExpr+" "+
                   "inner join pegawai on resep_obat.kd_dokter=pegawai.nik "+
                   "left join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=detail_pemberian_obat.kode_brng "+
                   "left join bangsal on bangsal.kd_bangsal=detail_pemberian_obat.kd_bangsal "+
                   "left join satu_sehat_mapping_lokasi_depo_farmasi on satu_sehat_mapping_lokasi_depo_farmasi.kd_bangsal=bangsal.kd_bangsal "+
                   "left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=reg_periksa.kd_poli "+
                   joinMedBatch+
                   "left join satu_sehat_medication on satu_sehat_medication.kode_brng=detail_pemberian_obat.kode_brng "+
                   "left join satu_sehat_medicationdispense on satu_sehat_medicationdispense.no_rawat=detail_pemberian_obat.no_rawat "+
                   "and satu_sehat_medicationdispense.tgl_perawatan=detail_pemberian_obat.tgl_perawatan "+
                   "and satu_sehat_medicationdispense.jam=detail_pemberian_obat.jam "+
                   "and satu_sehat_medicationdispense.kode_brng=detail_pemberian_obat.kode_brng "+
                   "and satu_sehat_medicationdispense.no_batch=detail_pemberian_obat.no_batch "+
                   "and satu_sehat_medicationdispense.no_faktur=detail_pemberian_obat.no_faktur "+
                   "where (detail_pemberian_obat.status='Ralan' or (detail_pemberian_obat.status is null and reg_periksa.status_lanjut='Ralan')) and detail_pemberian_obat.tgl_perawatan between ? and ? "+
                   filterDepo+
                   (TCari.getText().trim().equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or detail_pemberian_obat.kode_brng like ? or satu_sehat_mapping_obat.obat_display like ? or bangsal.nm_bangsal like ? or detail_pemberian_obat.kd_bangsal like ?) "));
            try {
                int paramIndex = 1;
                ps.setString(paramIndex++, Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(paramIndex++, Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!filterDepo.equals("")){
                    ps.setString(paramIndex++, CmbDepo.getSelectedItem().toString().split(" ")[0]);
                }
                if(!TCari.getText().trim().equals("")){
                    String key = "%" + TCari.getText().trim() + "%";
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tgl_registrasi")+" "+rs.getString("jam_reg"),rs.getString("no_rawat"),rs.getString("no_rkm_medis"),rs.getString("nm_pasien"),rs.getString("no_ktp"),
                        rs.getString("nama"),rs.getString("ktppraktisi"),rs.getString("id_encounter"),rs.getString("obat_code"),rs.getString("obat_system"),rs.getString("kode_brng"),
                        rs.getString("obat_display"),rs.getString("form_code"),rs.getString("form_system"),rs.getString("form_display"),rs.getString("route_code"),rs.getString("route_system"),
                        rs.getString("route_display"),rs.getString("denominator_code"),rs.getString("denominator_system"),rs.getString("tgl_peresepan")+" "+rs.getString("jam_peresepan"),
                        rs.getString("jml"),rs.getString("id_medication"),rs.getString("aturan"),rs.getString("no_resep"),rs.getString("id_medicationdispanse"),rs.getString("no_batch"),
                        rs.getString("no_faktur"),rs.getString("tgl_perawatan")+" "+rs.getString("jam"),"Ralan",rs.getString("id_lokasi_satusehat"),rs.getString("nm_bangsal")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif Ralan : "+e);
            } finally{
                if(rs!=null){ try{ rs.close(); }catch(Exception ex){ System.out.println("rs close: "+ex); } }
                if(ps!=null){ try{ ps.close(); }catch(Exception ex){ System.out.println("ps close: "+ex); } }
            }
            
            // === QUERY RANAP ===
            ps=koneksi.prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "pegawai.nama,pegawai.no_ktp as ktppraktisi,satu_sehat_encounter.id_encounter,"+
                   "ifnull(satu_sehat_mapping_obat.obat_code,'') as obat_code,ifnull(satu_sehat_mapping_obat.obat_system,'') as obat_system,"+
                   "detail_pemberian_obat.kode_brng,ifnull(satu_sehat_mapping_obat.obat_display,'') as obat_display,"+
                   "ifnull(satu_sehat_mapping_obat.form_code,'') as form_code,ifnull(satu_sehat_mapping_obat.form_system,'') as form_system,"+
                   "ifnull(satu_sehat_mapping_obat.form_display,'') as form_display,"+
                   "ifnull(satu_sehat_mapping_obat.route_code,'') as route_code,ifnull(satu_sehat_mapping_obat.route_system,'') as route_system,"+
                   "ifnull(satu_sehat_mapping_obat.route_display,'') as route_display,"+
                   "ifnull(satu_sehat_mapping_obat.denominator_code,'') as denominator_code,"+
                   "ifnull(satu_sehat_mapping_obat.denominator_system,'') as denominator_system,"+
                   "resep_obat.tgl_peresepan,resep_obat.jam_peresepan,detail_pemberian_obat.jml,"+
                   idMedSelect+
                   aturanExpr+"resep_obat.no_resep,"+
                   "ifnull(satu_sehat_medicationdispense.id_medicationdispanse,'') as id_medicationdispanse,"+
                   "detail_pemberian_obat.no_batch,detail_pemberian_obat.no_faktur,"+
                   "detail_pemberian_obat.tgl_perawatan,detail_pemberian_obat.jam,"+
                   "coalesce(nullif(satu_sehat_mapping_lokasi_depo_farmasi.id_lokasi_satusehat,''), nullif(kamar_terakhir.id_lokasi_satusehat,''), '') as id_lokasi_satusehat,"+
                   "ifnull(bangsal.nm_bangsal,'') as nm_bangsal "+
                   "from reg_periksa "+
                   "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                   "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "inner join detail_pemberian_obat on detail_pemberian_obat.no_rawat=reg_periksa.no_rawat "+
                   "inner join resep_obat on resep_obat.no_resep="+resepMatchExpr+" "+
                   "inner join pegawai on resep_obat.kd_dokter=pegawai.nik "+
                   "left join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=detail_pemberian_obat.kode_brng "+
                   "left join bangsal on bangsal.kd_bangsal=detail_pemberian_obat.kd_bangsal "+
                   "left join satu_sehat_mapping_lokasi_depo_farmasi on satu_sehat_mapping_lokasi_depo_farmasi.kd_bangsal=bangsal.kd_bangsal "+
                   "left join (select ki.no_rawat, substring_index(group_concat(mr.id_lokasi_satusehat order by ki.tgl_masuk desc, ki.jam_masuk desc separator ','), ',', 1) as id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap mr on mr.kd_kamar=ki.kd_kamar where ifnull(mr.id_lokasi_satusehat,'')<>'' group by ki.no_rawat) as kamar_terakhir on kamar_terakhir.no_rawat=reg_periksa.no_rawat "+
                   joinMedBatch+
                   "left join satu_sehat_medication on satu_sehat_medication.kode_brng=detail_pemberian_obat.kode_brng "+
                   "left join satu_sehat_medicationdispense on satu_sehat_medicationdispense.no_rawat=detail_pemberian_obat.no_rawat "+
                   "and satu_sehat_medicationdispense.tgl_perawatan=detail_pemberian_obat.tgl_perawatan "+
                   "and satu_sehat_medicationdispense.jam=detail_pemberian_obat.jam "+
                   "and satu_sehat_medicationdispense.kode_brng=detail_pemberian_obat.kode_brng "+
                   "and satu_sehat_medicationdispense.no_batch=detail_pemberian_obat.no_batch "+
                   "and satu_sehat_medicationdispense.no_faktur=detail_pemberian_obat.no_faktur "+
                   "where (detail_pemberian_obat.status='Ranap' or (detail_pemberian_obat.status is null and reg_periksa.status_lanjut='Ranap')) and detail_pemberian_obat.tgl_perawatan between ? and ? "+
                   filterDepo+
                   (TCari.getText().trim().equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or detail_pemberian_obat.kode_brng like ? or satu_sehat_mapping_obat.obat_display like ? or bangsal.nm_bangsal like ? or detail_pemberian_obat.kd_bangsal like ?) "));
            try {
                int paramIndex = 1;
                ps.setString(paramIndex++, Valid.SetTgl(DTPCari1.getSelectedItem()+""));
                ps.setString(paramIndex++, Valid.SetTgl(DTPCari2.getSelectedItem()+""));
                if(!filterDepo.equals("")){
                    ps.setString(paramIndex++, CmbDepo.getSelectedItem().toString().split(" ")[0]);
                }
                if(!TCari.getText().trim().equals("")){
                    String key = "%" + TCari.getText().trim() + "%";
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                    ps.setString(paramIndex++, key);
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        false,rs.getString("tgl_registrasi")+" "+rs.getString("jam_reg"),rs.getString("no_rawat"),rs.getString("no_rkm_medis"),rs.getString("nm_pasien"),rs.getString("no_ktp"),
                        rs.getString("nama"),rs.getString("ktppraktisi"),rs.getString("id_encounter"),rs.getString("obat_code"),rs.getString("obat_system"),rs.getString("kode_brng"),
                        rs.getString("obat_display"),rs.getString("form_code"),rs.getString("form_system"),rs.getString("form_display"),rs.getString("route_code"),rs.getString("route_system"),
                        rs.getString("route_display"),rs.getString("denominator_code"),rs.getString("denominator_system"),rs.getString("tgl_peresepan")+" "+rs.getString("jam_peresepan"),
                        rs.getString("jml"),rs.getString("id_medication"),rs.getString("aturan"),rs.getString("no_resep"),rs.getString("id_medicationdispanse"),rs.getString("no_batch"),
                        rs.getString("no_faktur"),rs.getString("tgl_perawatan")+" "+rs.getString("jam"),"Ranap",rs.getString("id_lokasi_satusehat"),rs.getString("nm_bangsal")
                    });
                }
            } catch (Exception e) {
                System.out.println("Notif Ranap : "+e);
            } finally{
                if(rs!=null){ try{ rs.close(); }catch(Exception ex){ System.out.println("rs close: "+ex); } }
                if(ps!=null){ try{ ps.close(); }catch(Exception ex){ System.out.println("ps close: "+ex); } }
            }
        }catch(Exception e){
            System.out.println("Notifikasi tampil : "+e);
        }
        LCount.setText(""+tabMode.getRowCount());
    }

    public void isDepo() {
        if(CmbDepo.getItemCount()>0){
            return;
        }
        CmbDepo.removeAllItems();
        CmbDepo.addItem("Semua");
        try {
            PreparedStatement psDepo = koneksi.prepareStatement("select kd_bangsal, nm_bangsal from bangsal where status='1' order by nm_bangsal");
            try {
                ResultSet rsDepo = psDepo.executeQuery();
                while(rsDepo.next()){
                    CmbDepo.addItem(rsDepo.getString("kd_bangsal") + " " + rsDepo.getString("nm_bangsal"));
                }
            } catch (Exception e) {
                System.out.println("Notif Depo : " + e);
            } finally {
                if(psDepo != null) psDepo.close();
            }
        } catch (Exception e) {
            System.out.println("Notif Depo : " + e);
        }
    }

    public void isCek(){
        isDepo();
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_medicationdispense());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_medicationdispense());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_medicationdispense());
    }
    
    public JTable getTable(){
        return tbObat;
    }
}