/*
  By Mas Elkhanza
 */

package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

/**
 *
 * @author dosen
 */
public final class SatuSehatKirimMedication extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi=koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;   
    private int i=0;
    private String link="",json="";
    private ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers ;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private StringBuilder htmlContent; 
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean ceksukses = false;  
    private final AtomicBoolean autoRunning = new AtomicBoolean(false);
    private final AtomicBoolean isSending = new AtomicBoolean(false);
    private ScheduledExecutorService autoScheduler;
    private ScheduledFuture<?> autoFuture;
    private volatile RestTemplate cachedRest;
    
    /** Creates new form DlgKamar
     * @param parent
     * @param modal */
    public SatuSehatKirimMedication(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10,2);
        setSize(950,674);

        tabMode=new DefaultTableModel(null,new String[]{
                "P","KFA Code","KFA System","Kode Barang","KFA Display","Form Code","Form System","Form Display","Status","ID Medication Satu Sehat","No. Batch","No. Faktur","Tgl. Kadaluarsa"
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

        for (i = 0; i < 13; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(20);
            }else if(i==1){
                column.setPreferredWidth(80);
            }else if(i==2){
                column.setPreferredWidth(170);
            }else if(i==3){
                column.setPreferredWidth(90);
            }else if(i==4){
                column.setPreferredWidth(170);
            }else if(i==5){
                column.setPreferredWidth(100);
            }else if(i==6){
                column.setPreferredWidth(170);
            }else if(i==7){
                column.setPreferredWidth(170);
            }else if(i==8){
                column.setPreferredWidth(80);
            }else if(i==9){
                column.setPreferredWidth(210);
            }else if(i==10){
                column.setPreferredWidth(110);
            }else if(i==11){
                column.setPreferredWidth(110);
            }else if(i==12){
                column.setPreferredWidth(95);
            }
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());
        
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
        BtnAutoKirim = new widget.Button();
        BtnRekapStok = new widget.Button();
        BtnPrint = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel17 = new widget.Label();
        CmbMode = new widget.ComboBox();
        jLabel16 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        LblAutoStatus = new widget.Label();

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
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Medication Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50))); // NOI18N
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

        BtnAutoKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png"))); // NOI18N
        BtnAutoKirim.setMnemonic('A');
        BtnAutoKirim.setText("Auto Kirim");
        BtnAutoKirim.setToolTipText("Kirim terus-menerus obat & batch baru otomatis (Alt+A)");
        BtnAutoKirim.setName("BtnAutoKirim"); // NOI18N
        BtnAutoKirim.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnAutoKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnAutoKirimActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnAutoKirim);

        BtnRekapStok.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/file-edit-16x16.png"))); // NOI18N
        BtnRekapStok.setMnemonic('R');
        BtnRekapStok.setText("Rekap Stok RS");
        BtnRekapStok.setToolTipText("Kirim Observation Kebutuhan & Stok Obat RS (Playbook Kefarmasian 2026)");
        BtnRekapStok.setName("BtnRekapStok"); // NOI18N
        BtnRekapStok.setPreferredSize(new java.awt.Dimension(130, 30));
        BtnRekapStok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                bukaDialogRekapStok();
            }
        });
        panelGlass8.add(BtnRekapStok);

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

        jLabel17.setText("Mode Data :");
        jLabel17.setName("jLabel17"); // NOI18N
        jLabel17.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel17);

        CmbMode.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua (Master + Batch)", "Master Obat", "Per Batch / Expired" }));
        CmbMode.setName("CmbMode"); // NOI18N
        CmbMode.setPreferredSize(new java.awt.Dimension(175, 23));
        CmbMode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                CmbModeActionPerformed(evt);
            }
        });
        panelGlass9.add(CmbMode);

        jLabel16.setText("Key Word :");
        jLabel16.setName("jLabel16"); // NOI18N
        jLabel16.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel16);

        TCari.setName("TCari"); // NOI18N
        TCari.setPreferredSize(new java.awt.Dimension(320, 23));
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

        LblAutoStatus.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LblAutoStatus.setText("Auto: Nonaktif");
        LblAutoStatus.setName("LblAutoStatus"); // NOI18N
        LblAutoStatus.setPreferredSize(new java.awt.Dimension(230, 23));
        panelGlass9.add(LblAutoStatus);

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
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        if(tabMode.getRowCount()==0){
            JOptionPane.showMessageDialog(null,"Maaf, data sudah habis. Tidak ada data yang bisa anda print...!!!!");
            TCari.requestFocus();
        }else if(tabMode.getRowCount()!=0){            
            try{
                htmlContent = new StringBuilder();
                htmlContent.append(                             
                    "<tr class='isi'>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kode Barang</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>KFA Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form Code</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form System</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Form Display</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Status</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Medication Satu Sehat</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No. Batch</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No. Faktur</b></td>"+
                        "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tgl. Kadaluarsa</b></td>"+
                    "</tr>"
                );
                for (i = 0; i < tabMode.getRowCount(); i++) {
                    htmlContent.append(
                        "<tr class='isi'>"+
                            "<td valign='top'>"+escHtml(cellStr(i,1))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,2))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,3))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,4))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,5))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,6))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,7))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,8))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,9))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,10))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,11))+"</td>"+
                            "<td valign='top'>"+escHtml(cellStr(i,12))+"</td>"+
                        "</tr>");
                }
                LoadHTML.setText(
                    "<html>"+
                      "<table width='2000px' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
                       htmlContent.toString()+
                      "</table>"+
                    "</html>"
                );
                htmlContent=null;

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

                File f = new File("DataSatuSehatMedication.html");            
                BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
                bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                            "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                            "<table width='2000px' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                                "<tr class='isi2'>"+
                                    "<td valign='top' align='center'>"+
                                        "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                        akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                        akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                        "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT MEDICATION<br><br></font>"+        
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
        runBackground(() ->tampil());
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
        kirimTerpilihBackground(false);
    }//GEN-LAST:event_BtnKirimActionPerformed

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihSemuaActionPerformed
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(true,i,0);
        }
    }//GEN-LAST:event_ppPilihSemuaActionPerformed

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppBersihkanActionPerformed
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(false,i,0);
        }
    }//GEN-LAST:event_ppBersihkanActionPerformed

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihBelumDikirimActionPerformed
        BtnBelumKirimActionPerformed(evt);
    }//GEN-LAST:event_ppPilihBelumDikirimActionPerformed

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnUpdateActionPerformed
        kirimTerpilihBackground(true);
    }//GEN-LAST:event_BtnUpdateActionPerformed

    private void BtnAutoKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAutoKirimActionPerformed
        toggleAutoKirim();
    }//GEN-LAST:event_BtnAutoKirimActionPerformed

    private void CmbModeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_CmbModeActionPerformed
        runBackground(() ->tampil());
    }//GEN-LAST:event_CmbModeActionPerformed

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAllActionPerformed
        TCari.setText("");
        runBackground(() ->tampil());
    }//GEN-LAST:event_BtnAllActionPerformed

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnAllKeyPressed
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            TCari.setText("");
            runBackground(() ->tampil());
        }else{
            Valid.pindah(evt, BtnPrint, BtnKeluar);
        }
    }//GEN-LAST:event_BtnAllKeyPressed

    private void BtnBelumKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnBelumKirimActionPerformed
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 9) == null || tbObat.getValueAt(i, 9).toString().trim().equals("")) {
                tbObat.setValueAt(true, i, 0);
            } else {
                tbObat.setValueAt(false, i, 0);
            }
        }
    }//GEN-LAST:event_BtnBelumKirimActionPerformed

    private void BtnBelumKirimKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_BtnBelumKirimKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnBelumKirimActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnAll, BtnKirim);
        }
    }//GEN-LAST:event_BtnBelumKirimKeyPressed

    private void formWindowOpened(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowOpened
        if(koneksiDB.CARICEPAT().equals("aktif")){
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        runBackground(() ->tampil());
                    }
                }
                @Override
                public void removeUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        runBackground(() ->tampil());
                    }
                }
                @Override
                public void changedUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        runBackground(() ->tampil());
                    }
                }
            });
        }
    }//GEN-LAST:event_formWindowOpened

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimMedication dialog = new SatuSehatKirimMedication(new javax.swing.JFrame(), true);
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
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Button BtnUpdate;
    private widget.Button BtnAutoKirim;
    private widget.Button BtnRekapStok;
    private widget.ComboBox CmbMode;
    private widget.Label LCount;
    private widget.Label LblAutoStatus;
    private widget.editorpane LoadHTML;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel7;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private widget.Table tbObat;
    // End of variables declaration//GEN-END:variables
    
    private static class MedicationRow {
        final int tableRow;
        final String obatCode, obatSystem, kodeBrng, obatDisplay, formCode, formSystem, formDisplay, status, idMedication, noBatch, noFaktur, tglKadaluarsa;

        MedicationRow(int tableRow, String obatCode, String obatSystem, String kodeBrng, String obatDisplay,
                String formCode, String formSystem, String formDisplay, String status, String idMedication,
                String noBatch, String noFaktur, String tglKadaluarsa) {
            this.tableRow = tableRow;
            this.obatCode = safe(obatCode);
            this.obatSystem = safe(obatSystem);
            this.kodeBrng = safe(kodeBrng);
            this.obatDisplay = safe(obatDisplay);
            this.formCode = safe(formCode);
            this.formSystem = safe(formSystem);
            this.formDisplay = safe(formDisplay);
            this.status = safe(status);
            this.idMedication = safe(idMedication);
            this.noBatch = safe(noBatch);
            this.noFaktur = safe(noFaktur);
            this.tglKadaluarsa = safe(tglKadaluarsa);
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private String cellStr(int row, int col) {
        Object val = tbObat.getValueAt(row, col);
        return val == null ? "" : val.toString();
    }

    private String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private boolean hasTable(String tableName) {
        try (PreparedStatement pst = koneksi.prepareStatement(
                "select 1 from information_schema.tables where table_schema=database() and table_name=? limit 1")) {
            pst.setString(1, tableName);
            try (ResultSet rst = pst.executeQuery()) {
                return rst.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private RestTemplate getReusableRest() throws Exception {
        if (cachedRest == null) {
            cachedRest = api.getRest();
        }
        return cachedRest;
    }

    private void setAutoStatus(String text) {
        SwingUtilities.invokeLater(() -> {
            if (isDisplayable()) {
                LblAutoStatus.setText(text);
            }
        });
    }

    private String buildMedicationJson(MedicationRow row) throws Exception {
        ObjectNode rootNode = mapper.createObjectNode();
        rootNode.put("resourceType", "Medication");
        if (!row.idMedication.isEmpty()) {
            rootNode.put("id", row.idMedication);
        }

        ObjectNode metaNode = rootNode.putObject("meta");
        ArrayNode profileArr = metaNode.putArray("profile");
        profileArr.add("https://fhir.kemkes.go.id/r4/StructureDefinition/Medication");

        String identifierVal = row.noBatch.isEmpty()
                ? row.kodeBrng
                : row.kodeBrng + "-" + row.noBatch + (row.noFaktur.isEmpty() ? "" : "-" + row.noFaktur);
        ArrayNode idArr = rootNode.putArray("identifier");
        ObjectNode idObj = idArr.addObject();
        idObj.put("system", "http://sys-ids.kemkes.go.id/medication/" + safe(koneksiDB.IDSATUSEHAT()));
        idObj.put("use", "official");
        idObj.put("value", identifierVal);

        ObjectNode codeNode = rootNode.putObject("code");
        ArrayNode codeArr = codeNode.putArray("coding");
        ObjectNode codeItem = codeArr.addObject();
        codeItem.put("system", row.obatSystem);
        codeItem.put("code", row.obatCode);
        codeItem.put("display", row.obatDisplay);

        rootNode.put("status", row.status.isEmpty() ? "active" : row.status);

        if (!row.formCode.isEmpty() && !row.formSystem.isEmpty()) {
            ObjectNode formNode = rootNode.putObject("form");
            ArrayNode formArr = formNode.putArray("coding");
            ObjectNode formItem = formArr.addObject();
            formItem.put("system", row.formSystem);
            formItem.put("code", row.formCode);
            formItem.put("display", row.formDisplay);
        }

        if (!row.noBatch.isEmpty()) {
            ObjectNode batchNode = rootNode.putObject("batch");
            batchNode.put("lotNumber", row.noBatch);
            if (!row.tglKadaluarsa.isEmpty() && !row.tglKadaluarsa.startsWith("0000") && row.tglKadaluarsa.compareTo("1900-01-01") > 0) {
                batchNode.put("expirationDate", row.tglKadaluarsa);
            }
        }

        ArrayNode extArr = rootNode.putArray("extension");
        ObjectNode extObj = extArr.addObject();
        extObj.put("url", "https://fhir.kemkes.go.id/r4/StructureDefinition/MedicationType");
        ObjectNode vcc = extObj.putObject("valueCodeableConcept");
        ArrayNode vccArr = vcc.putArray("coding");
        ObjectNode vccItem = vccArr.addObject();
        vccItem.put("system", "http://terminology.kemkes.go.id/CodeSystem/medication-type");
        vccItem.put("code", "NC");
        vccItem.put("display", "Non-compound");

        return mapper.writeValueAsString(rootNode);
    }

    private String kirimSingleMedication(MedicationRow row, boolean isUpdate) {
        if (link.isEmpty() || row.obatCode.isEmpty() || row.obatSystem.isEmpty() || row.formCode.isEmpty()) {
            return "";
        }
        String endpoint = isUpdate ? link + "/Medication/" + row.idMedication : link + "/Medication";
        HttpMethod method = isUpdate ? HttpMethod.PUT : HttpMethod.POST;
        try {
            String payload = buildMedicationJson(row);
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    HttpHeaders h = new HttpHeaders();
                    h.setContentType(MediaType.APPLICATION_JSON);
                    h.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    System.out.println("URL : " + endpoint);
                    System.out.println("Request JSON : " + payload);
                    HttpEntity<String> entity = new HttpEntity<>(payload, h);
                    String respBody = getReusableRest().exchange(endpoint, method, entity, String.class).getBody();
                    System.out.println("Result JSON : " + respBody);
                    JsonNode respNode = mapper.readTree(respBody);
                    String newId = safe(respNode.path("id").asText());
                    if (!newId.isEmpty()) {
                        simpanIdMedicationLokal(row, newId);
                    }
                    return newId;
                } catch (HttpStatusCodeException ex) {
                    int code = ex.getStatusCode().value();
                    if (code == 401 && attempt == 0) {
                        api.forceRefreshToken();
                        continue;
                    }
                    if (code == 429 && attempt == 0) {
                        Thread.sleep(2000L);
                        continue;
                    }
                    System.out.println("Notifikasi Bridging HTTP " + code + " (" + row.kodeBrng + " / " + row.noBatch + ") : " + ex.getResponseBodyAsString());
                    break;
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi Bridging : " + e);
        }
        return "";
    }

    private void simpanIdMedicationLokal(MedicationRow row, String idMedication) {
        if (row.noBatch.isEmpty()) {
            try (PreparedStatement pst = koneksi.prepareStatement(
                    "insert into satu_sehat_medication (kode_brng, id_medication) values (?,?) " +
                    "on duplicate key update id_medication=values(id_medication)")) {
                pst.setString(1, row.kodeBrng);
                pst.setString(2, idMedication);
                pst.executeUpdate();
            } catch (Exception e) {
                Sequel.menyimpantf2("satu_sehat_medication", "?,?", "Obat/Alkes", 2, new String[]{ row.kodeBrng, idMedication });
            }
        } else {
            try (PreparedStatement pst = koneksi.prepareStatement(
                    "insert into satu_sehat_medication_batch (kode_brng, no_batch, no_faktur, tgl_kadaluarsa, id_medication, tgl_kirim) " +
                    "values (?,?,?,?,?,now()) " +
                    "on duplicate key update tgl_kadaluarsa=values(tgl_kadaluarsa), id_medication=values(id_medication), tgl_kirim=now()")) {
                pst.setString(1, row.kodeBrng);
                pst.setString(2, row.noBatch);
                pst.setString(3, row.noFaktur);
                if (!row.tglKadaluarsa.isEmpty() && !row.tglKadaluarsa.startsWith("0000") && row.tglKadaluarsa.compareTo("1900-01-01") > 0) {
                    pst.setString(4, row.tglKadaluarsa);
                } else {
                    pst.setNull(4, java.sql.Types.DATE);
                }
                pst.setString(5, idMedication);
                pst.executeUpdate();
            } catch (Exception e) {
                System.out.println("Gagal simpan satu_sehat_medication_batch : " + e);
            }
        }
    }

    private void kirimTerpilihBackground(boolean isUpdate) {
        if (!isSending.compareAndSet(false, true)) {
            JOptionPane.showMessageDialog(this, "Proses pengiriman Medication sedang berjalan di background.");
            return;
        }
        final List<MedicationRow> targets = new ArrayList<>();
        for (int r = 0; r < tabMode.getRowCount(); r++) {
            boolean selected = "true".equals(cellStr(r, 0));
            String idMed = cellStr(r, 9).trim();
            if (selected && (isUpdate ? !idMed.isEmpty() : idMed.isEmpty())) {
                targets.add(new MedicationRow(
                    r, cellStr(r, 1), cellStr(r, 2), cellStr(r, 3), cellStr(r, 4),
                    cellStr(r, 5), cellStr(r, 6), cellStr(r, 7), cellStr(r, 8),
                    idMed, cellStr(r, 10), cellStr(r, 11), cellStr(r, 12)
                ));
            }
        }
        if (targets.isEmpty()) {
            isSending.set(false);
            return;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        executor.submit(() -> {
            int sukses = 0;
            int gagal = 0;
            try {
                for (int idx = 0; idx < targets.size(); idx++) {
                    MedicationRow row = targets.get(idx);
                    setAutoStatus((isUpdate ? "Update " : "Kirim ") + (idx + 1) + "/" + targets.size() + "...");
                    String newId = kirimSingleMedication(row, isUpdate);
                    if (!newId.isEmpty()) {
                        sukses++;
                        final String savedId = newId;
                        final int tableRow = row.tableRow;
                        SwingUtilities.invokeLater(() -> {
                            if (tableRow < tabMode.getRowCount()
                                    && cellStr(tableRow, 3).equals(row.kodeBrng)
                                    && cellStr(tableRow, 10).equals(row.noBatch)
                                    && cellStr(tableRow, 11).equals(row.noFaktur)) {
                                tabMode.setValueAt(savedId, tableRow, 9);
                                tabMode.setValueAt(false, tableRow, 0);
                            }
                        });
                    } else {
                        gagal++;
                    }
                    Thread.sleep(250L);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                isSending.set(false);
                final int ok = sukses;
                final int err = gagal;
                SwingUtilities.invokeLater(() -> {
                    if (isDisplayable()) {
                        setCursor(Cursor.getDefaultCursor());
                        LblAutoStatus.setText((autoRunning.get() ? "Auto: Aktif | " : "") + "Selesai (" + ok + " sukses, " + err + " gagal)");
                    }
                });
            }
        });
    }

    private void toggleAutoKirim() {
        if (autoRunning.compareAndSet(false, true)) {
            if (!hasTable("satu_sehat_medication_batch")) {
                JOptionPane.showMessageDialog(this, "Tabel satu_sehat_medication_batch belum ada di database.\nJalankan patch_satu_sehat_medication_batch.sql terlebih dahulu, atau mode Master Obat tetap berjalan.");
            }
            BtnAutoKirim.setText("Stop Auto");
            setAutoStatus("Auto: Aktif (Memulai...)");
            if (autoScheduler == null || autoScheduler.isShutdown()) {
                autoScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "SatuSehat-Medication-Auto");
                    t.setDaemon(true);
                    return t;
                });
            }
            autoFuture = autoScheduler.scheduleWithFixedDelay(this::jalankanSiklusAutoKirim, 0, 60, TimeUnit.SECONDS);
        } else {
            autoRunning.set(false);
            if (autoFuture != null) {
                autoFuture.cancel(false);
            }
            BtnAutoKirim.setText("Auto Kirim");
            setAutoStatus("Auto: Nonaktif");
        }
    }

    private void jalankanSiklusAutoKirim() {
        if (!autoRunning.get() || !isDisplayable()) return;
        if (!isSending.compareAndSet(false, true)) {
            return;
        }
        int sentTotal = 0;
        int failTotal = 0;
        try {
            List<MedicationRow> antrean = new ArrayList<>();
            String sqlMaster =
                "select m.obat_code, m.obat_system, d.status, m.kode_brng, m.obat_display, " +
                "m.form_code, m.form_system, m.form_display " +
                "from satu_sehat_mapping_obat m " +
                "inner join databarang d on m.kode_brng=d.kode_brng " +
                "left join satu_sehat_medication sm on sm.kode_brng=m.kode_brng " +
                "where ifnull(sm.id_medication,'')='' and ifnull(m.obat_code,'')<>'' and ifnull(m.form_code,'')<>'' " +
                "order by m.kode_brng";
            try (PreparedStatement pst = koneksi.prepareStatement(sqlMaster);
                 ResultSet rst = pst.executeQuery()) {
                while (rst.next()) {
                    antrean.add(new MedicationRow(
                        -1, rst.getString("obat_code"), rst.getString("obat_system"), rst.getString("kode_brng"),
                        rst.getString("obat_display"), rst.getString("form_code"), rst.getString("form_system"),
                        rst.getString("form_display"), "1".equals(safe(rst.getString("status"))) ? "active" : "inactive",
                        "", "", "", ""
                    ));
                }
            }

            if (hasTable("satu_sehat_medication_batch")) {
                String sqlBatch =
                    "select m.obat_code, m.obat_system, d.status, m.kode_brng, m.obat_display, " +
                    "m.form_code, m.form_system, m.form_display, db.no_batch, db.no_faktur, " +
                    "ifnull(date_format(db.tgl_kadaluarsa,'%Y-%m-%d'),'') as tgl_kadaluarsa " +
                    "from data_batch db " +
                    "inner join satu_sehat_mapping_obat m on m.kode_brng=db.kode_brng " +
                    "inner join databarang d on d.kode_brng=db.kode_brng " +
                    "left join satu_sehat_medication_batch smb on smb.kode_brng=db.kode_brng and smb.no_batch=db.no_batch and smb.no_faktur=db.no_faktur " +
                    "where trim(db.no_batch)<>'' and ifnull(smb.id_medication,'')='' " +
                    "and ifnull(m.obat_code,'')<>'' and ifnull(m.form_code,'')<>'' " +
                    "order by db.tgl_beli desc, db.kode_brng";
                try (PreparedStatement pst = koneksi.prepareStatement(sqlBatch);
                     ResultSet rst = pst.executeQuery()) {
                    while (rst.next()) {
                        antrean.add(new MedicationRow(
                            -1, rst.getString("obat_code"), rst.getString("obat_system"), rst.getString("kode_brng"),
                            rst.getString("obat_display"), rst.getString("form_code"), rst.getString("form_system"),
                            rst.getString("form_display"), "1".equals(safe(rst.getString("status"))) ? "active" : "inactive",
                            "", rst.getString("no_batch"), rst.getString("no_faktur"), rst.getString("tgl_kadaluarsa")
                        ));
                    }
                }
            }

            for (int idx = 0; idx < antrean.size(); idx++) {
                if (!autoRunning.get() || !isDisplayable()) break;
                MedicationRow row = antrean.get(idx);
                setAutoStatus("Auto: Kirim " + (idx + 1) + "/" + antrean.size() + " (" + row.kodeBrng + ")");
                String newId = kirimSingleMedication(row, false);
                if (!newId.isEmpty()) {
                    sentTotal++;
                } else {
                    failTotal++;
                }
                Thread.sleep(250L);
            }

            if (sentTotal > 0 && isDisplayable()) {
                SwingUtilities.invokeLater(() -> runBackground(() -> tampil()));
            }
            if (autoRunning.get()) {
                setAutoStatus("Auto: Aktif (" + sentTotal + " terkirim, " + failTotal + " gagal | cek 60s)");
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.out.println("Notifikasi Auto Kirim Medication : " + e);
            if (autoRunning.get()) {
                setAutoStatus("Auto: Error (" + safe(e.getMessage()) + ")");
            }
        } finally {
            isSending.set(false);
        }
    }

    private void tampil() {
        Valid.tabelKosong(tabMode);
        String mode = CmbMode != null && CmbMode.getSelectedItem() != null
                ? CmbMode.getSelectedItem().toString()
                : "Semua (Master + Batch)";
        String cari = TCari.getText() == null ? "" : TCari.getText().trim();
        boolean includeMaster = !"Per Batch / Expired".equals(mode);
        boolean includeBatch = !"Master Obat".equals(mode);
        boolean hasBatchTable = hasTable("satu_sehat_medication_batch");

        try {
            if (includeMaster) {
                String sqlMaster =
                    "select satu_sehat_mapping_obat.obat_code,satu_sehat_mapping_obat.obat_system,databarang.status," +
                    "satu_sehat_mapping_obat.kode_brng,satu_sehat_mapping_obat.obat_display,satu_sehat_mapping_obat.form_code," +
                    "satu_sehat_mapping_obat.form_system,satu_sehat_mapping_obat.form_display,ifnull(satu_sehat_medication.id_medication,'') as id_medication " +
                    "from satu_sehat_mapping_obat inner join databarang on satu_sehat_mapping_obat.kode_brng=databarang.kode_brng " +
                    "left join satu_sehat_medication on satu_sehat_medication.kode_brng=satu_sehat_mapping_obat.kode_brng " +
                    (cari.isEmpty() ? "" : "where (satu_sehat_mapping_obat.obat_code like ? or satu_sehat_mapping_obat.kode_brng like ? or " +
                    "satu_sehat_mapping_obat.obat_display like ? or satu_sehat_mapping_obat.form_code like ? or satu_sehat_mapping_obat.form_display like ?) ");
                try (PreparedStatement pst = koneksi.prepareStatement(sqlMaster)) {
                    if (!cari.isEmpty()) {
                        String key = "%" + cari + "%";
                        pst.setString(1, key);
                        pst.setString(2, key);
                        pst.setString(3, key);
                        pst.setString(4, key);
                        pst.setString(5, key);
                    }
                    try (ResultSet rst = pst.executeQuery()) {
                        while (rst.next()) {
                            tabMode.addRow(new Object[]{
                                false, rst.getString("obat_code"), rst.getString("obat_system"), rst.getString("kode_brng"),
                                rst.getString("obat_display"), rst.getString("form_code"), rst.getString("form_system"),
                                rst.getString("form_display"), rst.getString("status").replaceAll("0", "inactive").replaceAll("1", "active"),
                                rst.getString("id_medication"), "", "", ""
                            });
                        }
                    }
                }
            }

            if (includeBatch) {
                String joinBatch = hasBatchTable
                        ? "left join satu_sehat_medication_batch on satu_sehat_medication_batch.kode_brng=data_batch.kode_brng " +
                          "and satu_sehat_medication_batch.no_batch=data_batch.no_batch " +
                          "and satu_sehat_medication_batch.no_faktur=data_batch.no_faktur "
                        : "";
                String selectIdBatch = hasBatchTable
                        ? "ifnull(satu_sehat_medication_batch.id_medication,'') as id_medication, "
                        : "'' as id_medication, ";
                String sqlBatch =
                    "select satu_sehat_mapping_obat.obat_code,satu_sehat_mapping_obat.obat_system,databarang.status," +
                    "satu_sehat_mapping_obat.kode_brng,satu_sehat_mapping_obat.obat_display,satu_sehat_mapping_obat.form_code," +
                    "satu_sehat_mapping_obat.form_system,satu_sehat_mapping_obat.form_display," +
                    selectIdBatch +
                    "data_batch.no_batch,data_batch.no_faktur,ifnull(date_format(data_batch.tgl_kadaluarsa,'%Y-%m-%d'),'') as tgl_kadaluarsa " +
                    "from data_batch " +
                    "inner join satu_sehat_mapping_obat on satu_sehat_mapping_obat.kode_brng=data_batch.kode_brng " +
                    "inner join databarang on databarang.kode_brng=data_batch.kode_brng " +
                    joinBatch +
                    "where trim(data_batch.no_batch)<>'' " +
                    (cari.isEmpty() ? "" : "and (satu_sehat_mapping_obat.obat_code like ? or satu_sehat_mapping_obat.kode_brng like ? or " +
                    "satu_sehat_mapping_obat.obat_display like ? or data_batch.no_batch like ? or data_batch.no_faktur like ?) ") +
                    "order by data_batch.tgl_beli desc, satu_sehat_mapping_obat.kode_brng";
                try (PreparedStatement pst = koneksi.prepareStatement(sqlBatch)) {
                    if (!cari.isEmpty()) {
                        String key = "%" + cari + "%";
                        pst.setString(1, key);
                        pst.setString(2, key);
                        pst.setString(3, key);
                        pst.setString(4, key);
                        pst.setString(5, key);
                    }
                    try (ResultSet rst = pst.executeQuery()) {
                        while (rst.next()) {
                            tabMode.addRow(new Object[]{
                                false, rst.getString("obat_code"), rst.getString("obat_system"), rst.getString("kode_brng"),
                                rst.getString("obat_display"), rst.getString("form_code"), rst.getString("form_system"),
                                rst.getString("form_display"), rst.getString("status").replaceAll("0", "inactive").replaceAll("1", "active"),
                                rst.getString("id_medication"), rst.getString("no_batch"), rst.getString("no_faktur"),
                                rst.getString("tgl_kadaluarsa")
                            });
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    public void isCek(){
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_medication());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_medication());
        BtnAutoKirim.setEnabled(akses.getsatu_sehat_kirim_medication());
        BtnRekapStok.setEnabled(akses.getsatu_sehat_kirim_medication());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_medication());
    }
    
    public JTable getTable(){
        return tbObat;
    }
    
    private void runBackground(Runnable task) {
        if (ceksukses) return;
        if (executor.isShutdown() || executor.isTerminated()) return;
        if (!isDisplayable()) return;

        ceksukses = true;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        try {
            executor.submit(() -> {
                try {
                    task.run();
                } finally {
                    ceksukses = false;
                    SwingUtilities.invokeLater(() -> {
                        if (isDisplayable()) {
                            setCursor(Cursor.getDefaultCursor());
                        }
                    });
                }
            });
        } catch (RejectedExecutionException ex) {
            ceksukses = false;
        }
    }
    
    @Override
    public void dispose() {
        autoRunning.set(false);
        if (autoFuture != null) {
            autoFuture.cancel(true);
        }
        if (autoScheduler != null) {
            autoScheduler.shutdownNow();
        }
        executor.shutdownNow();
        super.dispose();
    }

    private void bukaDialogRekapStok() {
        final javax.swing.JDialog dlg = new javax.swing.JDialog(this, "Kirim Rekap Kebutuhan & Stok Obat RS (Playbook Kefarmasian 2026)", true);
        dlg.setSize(760, 560);
        dlg.setLocationRelativeTo(this);
        dlg.setLayout(new java.awt.BorderLayout(8, 8));

        String tahun = java.time.LocalDate.now().getYear() + "";
        String hariIni = java.time.LocalDate.now().toString();

        javax.swing.JPanel pTop = new javax.swing.JPanel(new java.awt.GridBagLayout());
        pTop.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 10, 4, 10));
        java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
        gc.insets = new java.awt.Insets(3, 4, 3, 4);
        gc.fill = java.awt.GridBagConstraints.HORIZONTAL;

        final javax.swing.JTextField txtPractId = new javax.swing.JTextField(22);
        final javax.swing.JTextField txtPerStart = new javax.swing.JTextField(tahun + "-01-01", 10);
        final javax.swing.JTextField txtPerEnd = new javax.swing.JTextField(tahun + "-12-31", 10);
        final javax.swing.JTextField txtTglStok = new javax.swing.JTextField(hariIni, 10);
        javax.swing.JButton btnAmbilPract = new javax.swing.JButton("Ambil dari Login");

        gc.gridx = 0; gc.gridy = 0; gc.weightx = 0; pTop.add(new javax.swing.JLabel("Practitioner IHS ID:"), gc);
        gc.gridx = 1; gc.weightx = 1; pTop.add(txtPractId, gc);
        gc.gridx = 2; gc.weightx = 0; pTop.add(btnAmbilPract, gc);

        javax.swing.JPanel pTgl = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        pTgl.add(new javax.swing.JLabel("Periode Kebutuhan:"));
        pTgl.add(txtPerStart);
        pTgl.add(new javax.swing.JLabel("s.d."));
        pTgl.add(txtPerEnd);
        pTgl.add(new javax.swing.JLabel("  Tgl Stok:"));
        pTgl.add(txtTglStok);
        gc.gridx = 0; gc.gridy = 1; gc.gridwidth = 3; gc.weightx = 1; pTop.add(pTgl, gc);
        gc.gridwidth = 1;

        final String[][] items = {
            {"gen-fornas-kebutuhan", "Jumlah kebutuhan item obat generik formularium nasional", "period"},
            {"gen-fornas-stok", "Jumlah item obat generik formularium nasional tersedia di akhir tahun", "dateTime"},
            {"gen-nonfornas-kebutuhan", "Jumlah kebutuhan item obat generik non formularium nasional", "period"},
            {"gen-nonfornas-stok", "Jumlah item obat generik non formularium nasional tersedia di akhir tahun", "dateTime"},
            {"nongen-fornas-kebutuhan", "Jumlah kebutuhan item obat non generik formularium nasional", "period"},
            {"nongen-fornas-stok", "Jumlah item obat non generik formularium nasional tersedia di akhir tahun", "dateTime"},
            {"nongen-nonfornas-kebutuhan", "Jumlah kebutuhan item obat non generik non formularium nasional", "period"},
            {"nongen-nonfornas-stok", "Jumlah item obat non generik non formularium nasional tersedia di akhir tahun", "dateTime"},
            {"total-obat-kebutuhan", "Jumlah kebutuhan obat", "period"},
            {"total-obat-stok", "Jumlah obat tersedia di akhir tahun", "dateTime"}
        };

        final javax.swing.table.DefaultTableModel mdl = new javax.swing.table.DefaultTableModel(
                new Object[]{"Kirim", "Kode Observation", "Keterangan", "Nilai (Item)", "Status / ID SATUSEHAT"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0 || c == 3; }
            @Override public Class<?> getColumnClass(int c) {
                if (c == 0) return Boolean.class;
                if (c == 3) return Integer.class;
                return String.class;
            }
        };
        for (String[] it : items) {
            mdl.addRow(new Object[]{true, it[0], it[1], 0, ""});
        }
        final javax.swing.JTable tbl = new javax.swing.JTable(mdl);
        tbl.getColumnModel().getColumn(0).setPreferredWidth(45);
        tbl.getColumnModel().getColumn(1).setPreferredWidth(175);
        tbl.getColumnModel().getColumn(2).setPreferredWidth(270);
        tbl.getColumnModel().getColumn(3).setPreferredWidth(80);
        tbl.getColumnModel().getColumn(4).setPreferredWidth(170);

        javax.swing.JPanel pBot = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 6));
        javax.swing.JButton btnHitung = new javax.swing.JButton("Hitung Estimasi dari SIMRS");
        javax.swing.JButton btnKirimObs = new javax.swing.JButton("Kirim Terpilih ke SATUSEHAT");
        javax.swing.JButton btnTutup = new javax.swing.JButton("Tutup");
        pBot.add(btnHitung);
        pBot.add(btnKirimObs);
        pBot.add(btnTutup);

        btnAmbilPract.addActionListener(e -> {
            btnAmbilPract.setEnabled(false);
            new Thread(() -> {
                String practId = resolvePractitionerIhsLogin();
                SwingUtilities.invokeLater(() -> {
                    txtPractId.setText(practId);
                    btnAmbilPract.setEnabled(true);
                    if (practId.isEmpty()) {
                        JOptionPane.showMessageDialog(dlg, "Practitioner IHS ID tidak ditemukan otomatis untuk user login. Silakan isi manual.");
                    }
                });
            }).start();
        });

        btnHitung.addActionListener(e -> {
            int[] counts = hitungRekapStokSimrs();
            for (int r = 0; r < items.length && r < counts.length; r++) {
                mdl.setValueAt(counts[r], r, 3);
            }
        });

        btnKirimObs.addActionListener(e -> {
            final String practId = txtPractId.getText().trim();
            final String pStart = txtPerStart.getText().trim();
            final String pEnd = txtPerEnd.getText().trim();
            final String tStok = txtTglStok.getText().trim();
            if (practId.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "Practitioner IHS ID wajib diisi!");
                txtPractId.requestFocus();
                return;
            }
            btnKirimObs.setEnabled(false);
            new Thread(() -> {
                kirimRekapStokSatuSehat(dlg, mdl, items, practId, pStart, pEnd, tStok, btnKirimObs);
            }).start();
        });

        btnTutup.addActionListener(e -> dlg.dispose());

        dlg.add(pTop, java.awt.BorderLayout.NORTH);
        dlg.add(new javax.swing.JScrollPane(tbl), java.awt.BorderLayout.CENTER);
        dlg.add(pBot, java.awt.BorderLayout.SOUTH);

        // Pre-fill otomatis estimasi & practitioner di background saat dialog dibuka
        new Thread(() -> {
            String practId = resolvePractitionerIhsLogin();
            int[] counts = hitungRekapStokSimrs();
            SwingUtilities.invokeLater(() -> {
                if (!practId.isEmpty()) txtPractId.setText(practId);
                for (int r = 0; r < items.length && r < counts.length; r++) {
                    mdl.setValueAt(counts[r], r, 3);
                }
            });
        }).start();

        dlg.setVisible(true);
    }

    private String resolvePractitionerIhsLogin() {
        try {
            String kode = akses.getkode();
            if (kode == null || kode.trim().isEmpty()) return "";
            String ktp = Sequel.cariIsi("select no_ktp from pegawai where nik=? limit 1", kode);
            if (ktp == null || ktp.trim().isEmpty()) {
                ktp = Sequel.cariIsi("select no_ktp from pegawai where id=? limit 1", kode);
            }
            if (ktp != null && !ktp.trim().isEmpty()) {
                SatuSehatCekNIK cek = new SatuSehatCekNIK();
                String id = cek.tampilIDParktisi(ktp.trim());
                return id == null ? "" : id.trim();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi resolvePractitionerIhsLogin: " + e);
        }
        return "";
    }

    private int[] hitungRekapStokSimrs() {
        int[] res = new int[10]; // genFornasKeb, genFornasStok, genNonFornasKeb, genNonFornasStok, nongenFornasKeb, nongenFornasStok, nongenNonFornasKeb, nongenNonFornasStok, totalKeb, totalStok
        boolean hasKfa = hasTable("satu_sehat_mapping_obat");
        boolean hasKfaMaster = hasTable("kfa_master");
        String sql = "select d.kode_brng, d.nama_brng, "
                + "ifnull(g.nama,'') as nm_gol, ifnull(k.nama,'') as nm_kat, ifnull(j.nama,'') as nm_jns, "
                + (hasKfa && hasKfaMaster ? "ifnull(km.fornas_is_fornas,'') as is_fornas, " : "'' as is_fornas, ")
                + "ifnull((select sum(gb.stok) from gudangbarang gb where gb.kode_brng=d.kode_brng),0) as total_stok "
                + "from databarang d "
                + "left join golongan_barang g on g.kode=d.kode_golongan "
                + "left join kategori_barang k on k.kode=d.kode_kategori "
                + "left join jenis j on j.kdjns=d.kdjns "
                + (hasKfa && hasKfaMaster ? "left join satu_sehat_mapping_obat mo on mo.kode_brng=d.kode_brng left join kfa_master km on km.kfa_code=mo.obat_code " : "")
                + "where d.status='1'";
        try (PreparedStatement pst = koneksi.prepareStatement(sql); ResultSet rst = pst.executeQuery()) {
            while (rst.next()) {
                String gab = (rst.getString("nm_gol") + " " + rst.getString("nm_kat") + " " + rst.getString("nm_jns") + " " + rst.getString("nama_brng")).toLowerCase();
                if (gab.contains("alkes") || gab.contains("alat kesehatan") || gab.contains("bhp") || gab.contains("habis pakai") || gab.contains("reagen") || gab.contains("gas medis")) {
                    continue;
                }
                boolean isNonGenerik = gab.contains("non generik") || gab.contains("nongenerik") || gab.contains("paten") || gab.contains("branded");
                boolean isGenerik = !isNonGenerik && (gab.contains("generik") || gab.contains("ogb"));
                String fornasCol = rst.getString("is_fornas");
                boolean isFornas = "1".equals(fornasCol) || "true".equalsIgnoreCase(fornasCol) || "ya".equalsIgnoreCase(fornasCol) || (gab.contains("fornas") && !gab.contains("non fornas") && !gab.contains("non-fornas"));
                boolean adaStok = rst.getDouble("total_stok") > 0;

                res[8]++;
                if (adaStok) res[9]++;
                if (isGenerik) {
                    if (isFornas) {
                        res[0]++; if (adaStok) res[1]++;
                    } else {
                        res[2]++; if (adaStok) res[3]++;
                    }
                } else {
                    if (isFornas) {
                        res[4]++; if (adaStok) res[5]++;
                    } else {
                        res[6]++; if (adaStok) res[7]++;
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi hitungRekapStokSimrs: " + e);
        }
        return res;
    }

    private void kirimRekapStokSatuSehat(javax.swing.JDialog dlg, javax.swing.table.DefaultTableModel mdl, String[][] items,
            String practId, String pStart, String pEnd, String tStok, javax.swing.JButton btnKirimObs) {
        int sukses = 0, gagal = 0;
        try {
            String baseUrl = koneksiDB.URLFHIRSATUSEHAT();
            RestTemplate rest = getReusableRest();
            String nowIso = java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Jakarta"))
                    .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            for (int r = 0; r < items.length; r++) {
                boolean pilih = Boolean.TRUE.equals(mdl.getValueAt(r, 0));
                if (!pilih) continue;
                String code = items[r][0];
                String display = items[r][1];
                String tipe = items[r][2];
                int nilai = 0;
                try { nilai = Integer.parseInt(String.valueOf(mdl.getValueAt(r, 3))); } catch (Exception ignored) {}

                ObjectNode rootObs = mapper.createObjectNode();
                rootObs.put("resourceType", "Observation");
                rootObs.put("status", "final");
                ArrayNode catArr = rootObs.putArray("category");
                ObjectNode catObj = catArr.addObject();
                ArrayNode catCod = catObj.putArray("coding");
                catCod.addObject()
                        .put("system", "http://terminology.hl7.org/CodeSystem/observation-category")
                        .put("code", "survey")
                        .put("display", "Survey");
                ObjectNode codeObj = rootObs.putObject("code");
                codeObj.putArray("coding").addObject()
                        .put("system", "http://terminology.kemkes.go.id")
                        .put("code", code)
                        .put("display", display);
                rootObs.putArray("performer").addObject().put("reference", "Practitioner/" + practId);
                if ("period".equals(tipe)) {
                    ObjectNode ep = rootObs.putObject("effectivePeriod");
                    ep.put("start", pStart + "T00:00:00+07:00");
                    ep.put("end", pEnd + "T23:59:59+07:00");
                } else {
                    rootObs.put("effectiveDateTime", tStok + "T00:00:00+07:00");
                }
                rootObs.put("issued", nowIso);
                rootObs.put("valueInteger", nilai);

                final int rowIdx = r;
                try {
                    HttpHeaders hdr = new HttpHeaders();
                    hdr.setContentType(MediaType.APPLICATION_JSON);
                    hdr.add("Authorization", "Bearer " + api.TokenSatuSehat());
                    HttpEntity<String> req = new HttpEntity<>(mapper.writeValueAsString(rootObs), hdr);
                    String respStr = rest.exchange(baseUrl + "/Observation", HttpMethod.POST, req, String.class).getBody();
                    JsonNode respNode = mapper.readTree(respStr);
                    String obsId = respNode.path("id").asText();
                    sukses++;
                    SwingUtilities.invokeLater(() -> mdl.setValueAt("Terkirim: " + obsId, rowIdx, 4));
                } catch (HttpStatusCodeException ex) {
                    gagal++;
                    final String errMsg = "Gagal " + ex.getStatusCode() + ": " + ex.getResponseBodyAsString();
                    SwingUtilities.invokeLater(() -> mdl.setValueAt(errMsg, rowIdx, 4));
                } catch (Exception ex) {
                    gagal++;
                    final String errMsg = "Error: " + ex.getMessage();
                    SwingUtilities.invokeLater(() -> mdl.setValueAt(errMsg, rowIdx, 4));
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi kirimRekapStokSatuSehat: " + e);
        } finally {
            final int s = sukses, g = gagal;
            SwingUtilities.invokeLater(() -> {
                btnKirimObs.setEnabled(true);
                JOptionPane.showMessageDialog(dlg, "Selesai mengirim rekap stok/kebutuhan obat.\nSukses: " + s + "\nGagal: " + g);
            });
        }
    }
}
