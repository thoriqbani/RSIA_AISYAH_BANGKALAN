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
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import fungsi.LogSatuSehat;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.event.DocumentEvent;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;

/**
 *
 * @author dosen
 */
public final class SatuSehatKirimEncounter extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi = null;

    public Connection getConnection() {
        try {
            if (koneksi == null || koneksi.isClosed() || !koneksi.isValid(1)) {
                koneksi = koneksiDB.condb();
            }
        } catch (Exception e) {
            koneksi = koneksiDB.condb();
        }
        return koneksi;
    }
    private PreparedStatement ps;
    private ResultSet rs;   
    private int i=0;
    private String link="",json="",iddokter="",idpasien="",idepisode="";
    private ApiSatuSehat api=new ApiSatuSehat();
    private HttpHeaders headers ;
    private HttpEntity requestEntity;
    private ObjectMapper mapper = new ObjectMapper();
    private JsonNode root;
    private JsonNode response;
    private SatuSehatCekNIK cekViaSatuSehat=new SatuSehatCekNIK();  
    private SatuSehatEpisodeOfCareHelper episodeHelper = new SatuSehatEpisodeOfCareHelper();  
    private StringBuilder htmlContent;    
    private volatile boolean isProcessing = false;    
    
    /** Creates new form DlgKamar
     * @param parent
     * @param modal */
    public SatuSehatKirimEncounter(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10,2);
        setSize(628,674);

            tabMode=new DefaultTableModel(null,new String[]{
                "P","Tanggal Registrasi","No.Rawat","No.RM","Nama Pasien","No.KTP Pasien","Kode Dokter","Nama Dokter",
                "No.KTP Dokter","Kode Poli","Nama Poli/Unit","ID Lokasi Unit","Stts Rawat","Stts Lanjut",
                "Tanggal Pulang","ID Encounter","Outcome IGD"
            }){
              @Override public boolean isCellEditable(int rowIndex, int colIndex){
                if (isProcessing) {
                    return false;
                }
                boolean a = false;
                // Kolom 0 (P), Kolom 14 (Tanggal Pulang), dan Kolom 16 (Outcome IGD) bisa diedit
                if (colIndex==0 || colIndex==14 || colIndex==16) {
                    a=true;
                }
                return a;
             }
             Class[] types = new Class[] {
                 java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, 
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, 
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, 
                 java.lang.String.class, java.lang.String.class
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

        for (i = 0; i < 17; i++) {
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
                column.setPreferredWidth(80);
            }else if(i==7){
                column.setPreferredWidth(150);
            }else if(i==8){
                column.setPreferredWidth(110);
            }else if(i==9){
                column.setPreferredWidth(80);
            }else if(i==10){
                column.setPreferredWidth(140);
            }else if(i==11){
                column.setPreferredWidth(210);
            }else if(i==12){
                column.setPreferredWidth(63);
            }else if(i==13){
                column.setPreferredWidth(63);
            }else if(i==14){
                column.setPreferredWidth(150);
            }else if(i==15){
                column.setPreferredWidth(215);
            }else if(i==16){
                column.setPreferredWidth(125);
            }
        }
        javax.swing.JComboBox<String> cmbOutcomeIgd = new javax.swing.JComboBox<>(SatuSehatBundelHelper.IGD_OUTCOME_OPTIONS);
        tbObat.getColumnModel().getColumn(16).setCellEditor(new javax.swing.DefaultCellEditor(cmbOutcomeIgd));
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
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
        ppTutupEpisodeKehamilan = new javax.swing.JMenuItem();
        ppHubungkanNikIbu = new javax.swing.JMenuItem();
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
        BtnEncounterBayi = new widget.Button();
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

        ppTutupEpisodeKehamilan.setBackground(new java.awt.Color(255, 255, 254));
        ppTutupEpisodeKehamilan.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppTutupEpisodeKehamilan.setForeground(new java.awt.Color(50, 50, 50));
        ppTutupEpisodeKehamilan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppTutupEpisodeKehamilan.setText("Tutup Episode Kehamilan Ibu (PATCH)");
        ppTutupEpisodeKehamilan.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppTutupEpisodeKehamilan.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppTutupEpisodeKehamilan.setName("ppTutupEpisodeKehamilan"); // NOI18N
        ppTutupEpisodeKehamilan.setPreferredSize(new java.awt.Dimension(240, 26));
        ppTutupEpisodeKehamilan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppTutupEpisodeKehamilanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppTutupEpisodeKehamilan);

        ppHubungkanNikIbu.setBackground(new java.awt.Color(255, 255, 254));
        ppHubungkanNikIbu.setFont(new java.awt.Font("Tahoma", 0, 11)); // NOI18N
        ppHubungkanNikIbu.setForeground(new java.awt.Color(50, 50, 50));
        ppHubungkanNikIbu.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png"))); // NOI18N
        ppHubungkanNikIbu.setText("Hubungkan / Daftar IHS Bayi (NIK Ibu)");
        ppHubungkanNikIbu.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppHubungkanNikIbu.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppHubungkanNikIbu.setName("ppHubungkanNikIbu"); // NOI18N
        ppHubungkanNikIbu.setPreferredSize(new java.awt.Dimension(250, 26));
        ppHubungkanNikIbu.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppHubungkanNikIbuActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppHubungkanNikIbu);

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML"); // NOI18N

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setIconImage(null);
        setIconImages(null);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Pengiriman Data Encounter Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50))); // NOI18N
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

        BtnEncounterBayi.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/item.png"))); // NOI18N
        BtnEncounterBayi.setMnemonic('E');
        BtnEncounterBayi.setText("Encounter Bayi");
        BtnEncounterBayi.setToolTipText("Buka Form Pengiriman Encounter Khusus Bayi Baru Lahir");
        BtnEncounterBayi.setName("BtnEncounterBayi"); // NOI18N
        BtnEncounterBayi.setPreferredSize(new java.awt.Dimension(135, 30));
        BtnEncounterBayi.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                SatuSehatKirimEncounterBayi encBayi = new SatuSehatKirimEncounterBayi(null, false);
                encBayi.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
                encBayi.setLocationRelativeTo(internalFrame1);
                encBayi.setVisible(true);
            }
        });
        panelGlass8.add(BtnEncounterBayi);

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
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try{
            htmlContent = new StringBuilder();
            htmlContent.append(                             
                "<tr class='isi'>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal Registrasi</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.KTP Pasien</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kode Dokter</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Dokter</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>No.KTP Dokter</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Kode Poli</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Nama Poli/Unit</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Lokasi Unit</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Stts Rawat</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Stts Lanjut</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>Tanggal Pulang</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center'><b>ID Encounter</b></td>"+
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
                    "</tr>");
            }
            LoadHTML.setText(
                "<html>"+
                  "<table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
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

            File f = new File("DataSatuSehatEncounter.html");            
            BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
            bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                        "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                        "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                            "<tr class='isi2'>"+
                                "<td valign='top' align='center'>"+
                                    "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                    akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                    akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                    "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT ENCOUNTER<br><br></font>"+        
                                "</td>"+
                           "</tr>"+
                        "</table>")
            );
            bw.close();                         
            Desktop.getDesktop().browse(f.toURI());
        }catch(Exception e){
            System.out.println("Notifikasi : "+e);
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

    private void setButtons(boolean enabled) {
        BtnAll.setEnabled(enabled);
        BtnBelumKirim.setEnabled(enabled);
        BtnKirim.setEnabled(enabled);
        BtnUpdate.setEnabled(enabled);
        BtnEncounterBayi.setEnabled(enabled);
        BtnPrint.setEnabled(enabled);
        BtnKeluar.setEnabled(enabled);
        BtnCari.setEnabled(enabled);
        TCari.setEnabled(enabled);
        DTPCari1.setEnabled(enabled);
        DTPCari2.setEnabled(enabled);
        ppPilihSemua.setEnabled(enabled);
        ppBersihkan.setEnabled(enabled);
        ppPilihBelumDikirim.setEnabled(enabled);
        ppTutupEpisodeKehamilan.setEnabled(enabled);
        ppHubungkanNikIbu.setEnabled(enabled);
        if (enabled) {
            isCek();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnCariActionPerformed
        if (isProcessing) return;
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
        if (isProcessing) return;

        int jml = 0;
        for (int r = 0; r < tbObat.getRowCount(); r++) {
            if (tbObat.getValueAt(r, 0).toString().equals("true") && 
                !tbObat.getValueAt(r, 8).toString().equals("") && 
                tbObat.getValueAt(r, 15).toString().equals("")) {
                jml++;
            }
        }
        if (jml == 0) {
            fungsi.validasi.showMessage( "Maaf, silakan centang data pasien yang valid dan belum memiliki ID Encounter..!!");
            return;
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            StringBuilder skipped = new StringBuilder();
            try {
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true") && 
                        !tbObat.getValueAt(idx, 8).toString().equals("") && 
                        tbObat.getValueAt(idx, 15).toString().equals("")) {
                        
                        final int i = idx;

                        try {
                            // Pastikan koneksi database tetap hidup dan aktif sebelum proses data
                            getConnection();
                            iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 8).toString());
                            if (iddokter == null || iddokter.trim().isEmpty()) {
                                String msg = "Skipped Encounter " + tbObat.getValueAt(i, 2).toString() + ": IHS dokter tidak ditemukan";
                                System.out.println(msg);
                                skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): IHS dokter tidak ditemukan");
                                continue;
                            }
                            idpasien = cekViaSatuSehat.resolvePatientIHS(
                                tbObat.getValueAt(i, 2).toString(),
                                tbObat.getValueAt(i, 3).toString(),
                                tbObat.getValueAt(i, 5).toString(),
                                tbObat.getValueAt(i, 4).toString()
                            );
                            if (idpasien.equals("")) {
                                String alasan = (cekViaSatuSehat.lastErrorCreatePatient != null && !cekViaSatuSehat.lastErrorCreatePatient.trim().isEmpty())
                                    ? cekViaSatuSehat.lastErrorCreatePatient.trim()
                                    : "IHS pasien/bayi tidak ditemukan";
                                System.out.println("Skipped Encounter " + tbObat.getValueAt(i, 2).toString() + ": " + alasan);
                                skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): ").append(alasan);
                                continue;
                            }
                            String kdPoliVal = tbObat.getValueAt(i, 9).toString().toLowerCase();
                            String nmPoliVal = tbObat.getValueAt(i, 10).toString().toLowerCase();
                            String nmPasienVal = tbObat.getValueAt(i, 4).toString().toLowerCase();
                            boolean isBayi = nmPasienVal.startsWith("by ") || nmPasienVal.startsWith("bayi ") || 
                                             Sequel.cariInteger("select count(1) from pasien_bayi where no_rkm_medis=?", tbObat.getValueAt(i, 3).toString()) > 0;
                            boolean isObsgyn = !isBayi && (kdPoliVal.contains("obs") || kdPoliVal.contains("obg") || kdPoliVal.equals("u0028") ||
                                               nmPoliVal.contains("obs") || nmPoliVal.contains("obg") || nmPoliVal.contains("kandungan") || 
                                               nmPoliVal.contains("kebidanan") || nmPoliVal.contains("kia") || nmPoliVal.contains("hamil") ||
                                               nmPoliVal.contains("bersalin") || nmPoliVal.contains("vk") || nmPoliVal.contains("nifas") ||
                                               episodeHelper.isMelahirkanPadaKunjunganIni(tbObat.getValueAt(i, 2).toString()) ||
                                               episodeHelper.isKunjunganPNC(tbObat.getValueAt(i, 2).toString(), tbObat.getValueAt(i, 3).toString(), tbObat.getValueAt(i, 1).toString(), nmPoliVal) ||
                                               Sequel.cariInteger("select count(1) from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC')", tbObat.getValueAt(i, 2).toString()) > 0);
                            if (isBayi) {
                                idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='NEO' or tipe='Neonate') limit 1", tbObat.getValueAt(i, 2).toString());
                                if (idepisode == null) { idepisode = ""; }
                                if (idepisode.equals("")) {
                                    try {
                                        idepisode = episodeHelper.getOrCreateEpisodeOfCareNeonate(
                                            tbObat.getValueAt(i, 2).toString(),
                                            idpasien,
                                            tbObat.getValueAt(i, 4).toString(),
                                            tbObat.getValueAt(i, 1).toString()
                                        );
                                    } catch (Exception epEx) {
                                        System.out.println("Error getOrCreateEpisodeOfCareNeonate: " + epEx);
                                    }
                                    if (idepisode == null) { idepisode = ""; }
                                }
                            }
                            if (isObsgyn) {
                                idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", tbObat.getValueAt(i, 2).toString());
                                if (idepisode == null) { idepisode = ""; }
                                if (idepisode.equals("")) {
                                    try {
                                        idepisode = episodeHelper.getOrCreateEpisodeOfCareObgyn(
                                            tbObat.getValueAt(i, 2).toString(),
                                            tbObat.getValueAt(i, 3).toString(),
                                            idpasien,
                                            tbObat.getValueAt(i, 4).toString(),
                                            tbObat.getValueAt(i, 1).toString(),
                                            nmPoliVal
                                        );
                                    } catch (Exception epEx) {
                                        System.out.println("Error getOrCreateEpisodeOfCareObgyn: " + epEx);
                                    }
                                    if (idepisode == null) { idepisode = ""; }
                                }
                                
                                try {
                                    String idLokasiVal = tbObat.getValueAt(i, 11) != null ? tbObat.getValueAt(i, 11).toString().trim() : "";
                                    if (idLokasiVal.isEmpty()) {
                                        idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", tbObat.getValueAt(i, 9).toString());
                                        if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                            idLokasiVal = Sequel.cariIsi("select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", tbObat.getValueAt(i, 2).toString());
                                        }
                                        if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                            idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", tbObat.getValueAt(i, 9).toString());
                                        }
                                        if (idLokasiVal != null && !idLokasiVal.isEmpty()) {
                                            final String finalLokasi = idLokasiVal;
                                            SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalLokasi, i, 11));
                                        }
                                    }
                                    String tglPulangAwal = tbObat.getValueAt(i, 14) != null ? tbObat.getValueAt(i, 14).toString().trim() : "";
                                    String statusHistoryArrived = "";
                                    if (!tglPulangAwal.isEmpty() && !tglPulangAwal.contains("null") && !tglPulangAwal.startsWith("0000")) {
                                        statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\",\"end\": \"" + tglPulangAwal + "\"}}";
                                    } else {
                                        statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}";
                                    }

                                    boolean isRanapObg = !"Ralan".equalsIgnoreCase(tbObat.getValueAt(i, 13).toString());
                                    boolean isPlannedObg = isRanapObg && SatuSehatRanapHelper.isMenungguKetersediaanRuang(getConnection(), tbObat.getValueAt(i, 2).toString());
                                    String initSttsObg = isPlannedObg ? "planned" : "arrived";
                                    String partJsonObg = isRanapObg
                                            ? SatuSehatRanapHelper.buildRanapParticipantsJson(getConnection(), cekViaSatuSehat, tbObat.getValueAt(i, 2).toString(), iddokter, tbObat.getValueAt(i, 7).toString())
                                            : "[" +
                                                "{" +
                                                    "\"type\": [" +
                                                        "{" +
                                                            "\"coding\": [" +
                                                                "{" +
                                                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                                                    "\"code\": \"ATND\"," +
                                                                    "\"display\": \"attender\"" +
                                                                "}" +
                                                            "]" +
                                                        "}" +
                                                    "]," +
                                                    "\"individual\": {" +
                                                        "\"reference\": \"Practitioner/" + iddokter + "\"," +
                                                        "\"display\": \"" + tbObat.getValueAt(i, 7).toString() + "\"" +
                                                    "}" +
                                                "}" +
                                              "]";
                                    String locJsonObg = isRanapObg
                                            ? SatuSehatRanapHelper.buildRanapLocationsJson(getConnection(), tbObat.getValueAt(i, 2).toString(), idLokasiVal, tbObat.getValueAt(i, 10).toString(), tbObat.getValueAt(i, 1).toString(), "", false)
                                            : "[" +
                                                "{" +
                                                    "\"location\": {" +
                                                        "\"reference\": \"Location/" + idLokasiVal + "\"," +
                                                        "\"display\": \"" + tbObat.getValueAt(i, 10).toString() + "\"" +
                                                    "}" +
                                                "}" +
                                              "]";

                                    headers = new HttpHeaders();
                                    headers.setContentType(MediaType.APPLICATION_JSON);
                                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                                    json = "{" +
                                                "\"resourceType\": \"Encounter\"," +
                                                "\"status\": \"" + initSttsObg + "\"," +
                                                "\"class\": {" +
                                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                                                    "\"code\": \"" + (tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "AMB" : "IMP") + "\"," +
                                                    "\"display\": \"" + (tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "ambulatory" : "inpatient encounter") + "\"" +
                                                "}," +
                                                "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394585009\",\"display\": \"Obstetrics and gynecology\"}]}," +
                                                "\"subject\": {" +
                                                    "\"reference\": \"Patient/" + idpasien + "\"," +
                                                    "\"display\": \"" + tbObat.getValueAt(i, 4).toString() + "\"" +
                                                "}," +
                                                "\"participant\": " + partJsonObg + "," +
                                                "\"period\": {" +
                                                    "\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"" +
                                                "}," +
                                                "\"location\": " + locJsonObg + "," +
                                                "\"statusHistory\": [" +
                                                    (isPlannedObg ? "{\"status\": \"planned\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}" : statusHistoryArrived) +
                                                "]," +
                                                "\"serviceProvider\": {" +
                                                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                                                "}," +
                                                (!idepisode.isEmpty() ?
                                                "\"episodeOfCare\": [" +
                                                    "{" +
                                                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                                                    "}" +
                                                "]," : "") +
                                                "\"identifier\": [" +
                                                    "{" +
                                                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                                        "\"value\": \"" + tbObat.getValueAt(i, 2).toString() + "\"" +
                                                    "}" +
                                                    buildEpisodeIdentifierJson(i, idepisode) +
                                                "]" +
                                            "}";
                                    System.out.println("URL : " + link + "/Encounter");
                                    System.out.println("Request JSON : " + json);
                                    requestEntity = new HttpEntity(json, headers);
                                    json = api.getRest().exchange(link + "/Encounter", HttpMethod.POST, requestEntity, String.class).getBody();
                                    System.out.println("Result JSON : " + json);
                                    root = mapper.readTree(json);
                                    response = root.path("id");
                                    if (!response.asText().equals("")) {
                                        final String resId = response.asText();
                                        boolean saved = Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{
                                            tbObat.getValueAt(i, 2).toString(), resId
                                        });
                                        if (!saved) {
                                            Sequel.mengedit("satu_sehat_encounter", "no_rawat='" + tbObat.getValueAt(i, 2).toString() + "'", "id_encounter='" + resId + "'");
                                            saved = true;
                                        }
                                        if (saved) {
                                            SwingUtilities.invokeLater(() -> {
                                                tbObat.setValueAt(resId, i, 15);
                                                tbObat.setValueAt(false, i, 0);
                                            });
                                            if (!isPlannedObg) {
                                                kirimEncounterMasukRuang(resId, i, true, idepisode);

                                                String sttsLanjut = tbObat.getValueAt(i, 13).toString();
                                                boolean bolehFinished = true;
                                                if (sttsLanjut.equalsIgnoreCase("Ranap")) {
                                                    if (tglPulangAwal.isEmpty() || tglPulangAwal.contains("null") || tglPulangAwal.startsWith("0000")) {
                                                        bolehFinished = false;
                                                        System.out.println("Pasien Ranap " + tbObat.getValueAt(i, 2).toString() + " masih dirawat (in-progress). Encounter Finished ditunda sampai pasien pulang.");
                                                    }
                                                }
                                                if (bolehFinished) {
                                                    kirimEncounterSelesai(resId, i, true, idepisode);
                                                }
                                            }
                                            if (isRanapObg) {
                                                SatuSehatRanapHelper.syncLocationBedStatusRanap(getConnection(), api, link, tbObat.getValueAt(i, 2).toString());
                                                SatuSehatRanapHelper.markEncounterSynced(getConnection(), tbObat.getValueAt(i, 2).toString());
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    String errDetail = formatBridgingError(e);
                                    System.out.println("Notifikasi Bridging : " + errDetail);
                                    skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): Gagal kirim Encounter: ").append(errDetail);
                                }
                            } else {
                                try {
                                    String idLokasiVal = tbObat.getValueAt(i, 11) != null ? tbObat.getValueAt(i, 11).toString().trim() : "";
                                    if (idLokasiVal.isEmpty()) {
                                        idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", tbObat.getValueAt(i, 9).toString());
                                        if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                            idLokasiVal = Sequel.cariIsi("select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", tbObat.getValueAt(i, 2).toString());
                                        }
                                        if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                            idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", tbObat.getValueAt(i, 9).toString());
                                        }
                                        if (idLokasiVal != null && !idLokasiVal.isEmpty()) {
                                            final String finalLokasi = idLokasiVal;
                                            SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalLokasi, i, 11));
                                        }
                                    }
                                    String tglPulangAwal = tbObat.getValueAt(i, 14) != null ? tbObat.getValueAt(i, 14).toString().trim() : "";
                                    String statusHistoryArrived = "";
                                    if (!tglPulangAwal.isEmpty() && !tglPulangAwal.contains("null") && !tglPulangAwal.startsWith("0000")) {
                                        statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\",\"end\": \"" + tglPulangAwal + "\"}}";
                                    } else {
                                        statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}";
                                    }

                                    boolean isRanapNonObg = !"Ralan".equalsIgnoreCase(tbObat.getValueAt(i, 13).toString());
                                    boolean isPlannedNonObg = isRanapNonObg && SatuSehatRanapHelper.isMenungguKetersediaanRuang(getConnection(), tbObat.getValueAt(i, 2).toString());
                                    String initSttsNonObg = isPlannedNonObg ? "planned" : "arrived";
                                    String partJsonNonObg = isRanapNonObg
                                            ? SatuSehatRanapHelper.buildRanapParticipantsJson(getConnection(), cekViaSatuSehat, tbObat.getValueAt(i, 2).toString(), iddokter, tbObat.getValueAt(i, 7).toString())
                                            : "[" +
                                                "{" +
                                                    "\"type\": [" +
                                                        "{" +
                                                            "\"coding\": [" +
                                                                "{" +
                                                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                                                    "\"code\": \"ATND\"," +
                                                                    "\"display\": \"attender\"" +
                                                                "}" +
                                                            "]" +
                                                        "}" +
                                                    "]," +
                                                    "\"individual\": {" +
                                                        "\"reference\": \"Practitioner/" + iddokter + "\"," +
                                                        "\"display\": \"" + tbObat.getValueAt(i, 7).toString() + "\"" +
                                                    "}" +
                                                "}" +
                                              "]";
                                    String locJsonNonObg = isRanapNonObg
                                            ? SatuSehatRanapHelper.buildRanapLocationsJson(getConnection(), tbObat.getValueAt(i, 2).toString(), idLokasiVal, tbObat.getValueAt(i, 10).toString(), tbObat.getValueAt(i, 1).toString(), "", false)
                                            : "[" +
                                                "{" +
                                                    "\"location\": {" +
                                                        "\"reference\": \"Location/" + idLokasiVal + "\"," +
                                                        "\"display\": \"" + tbObat.getValueAt(i, 10).toString() + "\"" +
                                                    "}" +
                                                "}" +
                                              "]";

                                    headers = new HttpHeaders();
                                    headers.setContentType(MediaType.APPLICATION_JSON);
                                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                                    boolean isIgd = tbObat.getValueAt(i, 9).toString().toUpperCase().startsWith("IGDK");
                                    boolean doaIgd = isIgd && (isDoA(tbObat.getValueAt(i, 2).toString()) || "DOA".equalsIgnoreCase(getOutcomeIgd(i)));
                                    String doaExtraJson = doaIgd ? SatuSehatBundelHelper.buildIgdDoAExtraJson() : "";
                                    json = "{" +
                                                "\"resourceType\": \"Encounter\"," +
                                                "\"status\": \"" + initSttsNonObg + "\"," +
                                                "\"class\": {" +
                                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                                                    "\"code\": \"" + (isIgd ? "EMER" : tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "AMB" : "IMP") + "\"," +
                                                    "\"display\": \"" + (isIgd ? "emergency" : tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "ambulatory" : "inpatient encounter") + "\"" +
                                                "}," +
                                                doaExtraJson +
                                                "\"subject\": {" +
                                                    "\"reference\": \"Patient/" + idpasien + "\"," +
                                                    "\"display\": \"" + tbObat.getValueAt(i, 4).toString() + "\"" +
                                                "}," +
                                                "\"participant\": " + partJsonNonObg + "," +
                                                "\"period\": {" +
                                                    "\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"" +
                                                "}," +
                                                "\"location\": " + locJsonNonObg + "," +
                                                "\"statusHistory\": [" +
                                                    (isPlannedNonObg ? "{\"status\": \"planned\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}" : statusHistoryArrived) +
                                                "]," +
                                                "\"serviceProvider\": {" +
                                                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                                                "}," +
                                                (!idepisode.isEmpty() ?
                                                "\"episodeOfCare\": [" +
                                                    "{" +
                                                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                                                    "}" +
                                                "]," : "") +
                                                "\"identifier\": [" +
                                                    "{" +
                                                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                                        "\"value\": \"" + tbObat.getValueAt(i, 2).toString() + "\"" +
                                                    "}" +
                                                "]" +
                                            "}";
                                    System.out.println("URL : " + link + "/Encounter");
                                    System.out.println("Request JSON : " + json);
                                    requestEntity = new HttpEntity(json, headers);
                                    json = api.getRest().exchange(link + "/Encounter", HttpMethod.POST, requestEntity, String.class).getBody();
                                    System.out.println("Result JSON : " + json);
                                    root = mapper.readTree(json);
                                    response = root.path("id");
                                    if (!response.asText().equals("")) {
                                        final String resId = response.asText();
                                        boolean saved = Sequel.menyimpantf2("satu_sehat_encounter", "?,?", "No.Rawat", 2, new String[]{
                                            tbObat.getValueAt(i, 2).toString(), resId
                                        });
                                        if (!saved) {
                                            Sequel.mengedit("satu_sehat_encounter", "no_rawat='" + tbObat.getValueAt(i, 2).toString() + "'", "id_encounter='" + resId + "'");
                                            saved = true;
                                        }
                                        if (saved) {
                                            SwingUtilities.invokeLater(() -> {
                                                tbObat.setValueAt(resId, i, 15);
                                                tbObat.setValueAt(false, i, 0);
                                            });
                                            if (!isPlannedNonObg) {
                                                kirimEncounterMasukRuang(resId, i, false, "");

                                                String sttsLanjut = tbObat.getValueAt(i, 13).toString();
                                                boolean bolehFinished = true;
                                                if (sttsLanjut.equalsIgnoreCase("Ranap")) {
                                                    if (tglPulangAwal.isEmpty() || tglPulangAwal.contains("null") || tglPulangAwal.startsWith("0000")) {
                                                        bolehFinished = false;
                                                        System.out.println("Pasien Ranap " + tbObat.getValueAt(i, 2).toString() + " masih dirawat (in-progress). Encounter Finished ditunda sampai pasien pulang.");
                                                    }
                                                }
                                                if (bolehFinished) {
                                                    kirimEncounterSelesai(resId, i, false, "");
                                                }
                                            }
                                            if (isRanapNonObg) {
                                                SatuSehatRanapHelper.syncLocationBedStatusRanap(getConnection(), api, link, tbObat.getValueAt(i, 2).toString());
                                                SatuSehatRanapHelper.markEncounterSynced(getConnection(), tbObat.getValueAt(i, 2).toString());
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    String errDetail = formatBridgingError(e);
                                    System.out.println("Notifikasi Bridging : " + errDetail);
                                    skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): Gagal kirim Encounter: ").append(errDetail);
                                }
                            }
                        } catch (Exception e) {
                            System.out.println("Notifikasi : " + e);
                        }
                    }
                }
            } finally {
                final String skippedMsg = skipped.toString();
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                    if (!skippedMsg.isEmpty()) {
                        fungsi.validasi.showMessage( "Beberapa data tidak terkirim:" + skippedMsg, "Info Pengiriman Encounter", JOptionPane.WARNING_MESSAGE);
                    }
                });
            }
        }).start();
    }//GEN-LAST:event_BtnKirimActionPerformed

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihSemuaActionPerformed
        if (isProcessing) return;
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(true,i,0);
        }
    }//GEN-LAST:event_ppPilihSemuaActionPerformed

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppBersihkanActionPerformed
        if (isProcessing) return;
        for(i=0;i<tbObat.getRowCount();i++){
            tbObat.setValueAt(false,i,0);
        }
    }//GEN-LAST:event_ppBersihkanActionPerformed

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ppPilihBelumDikirimActionPerformed
        if (isProcessing) return;
        BtnBelumKirimActionPerformed(evt);
    }//GEN-LAST:event_ppPilihBelumDikirimActionPerformed

    private void BtnUpdateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnUpdateActionPerformed
        if (isProcessing) return;

        int jml = 0;
        for (int r = 0; r < tbObat.getRowCount(); r++) {
            if (tbObat.getValueAt(r, 0).toString().equals("true") && 
                !tbObat.getValueAt(r, 8).toString().equals("") && 
                !tbObat.getValueAt(r, 15).toString().equals("")) {
                jml++;
            }
        }
        if (jml == 0) {
            fungsi.validasi.showMessage( "Maaf, silakan centang data pasien yang valid dan sudah memiliki ID Encounter untuk di-update..!!");
            return;
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            StringBuilder skipped = new StringBuilder();
            try {
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true") && 
                        !tbObat.getValueAt(idx, 8).toString().equals("") && 
                        !tbObat.getValueAt(idx, 15).toString().equals("")) {
                        
                        final int i = idx;

                        try {
                            // Pastikan koneksi database tetap hidup dan aktif sebelum proses data
                            getConnection();
                            iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 8).toString());
                            if (iddokter == null || iddokter.trim().isEmpty()) {
                                System.out.println("Skipped Update Encounter " + tbObat.getValueAt(i, 2).toString() + ": IHS dokter tidak ditemukan");
                                skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): IHS dokter tidak ditemukan");
                                continue;
                            }
                            idpasien = cekViaSatuSehat.resolvePatientIHS(
                                tbObat.getValueAt(i, 2).toString(),
                                tbObat.getValueAt(i, 3).toString(),
                                tbObat.getValueAt(i, 5).toString(),
                                tbObat.getValueAt(i, 4).toString()
                            );
                            if (idpasien.equals("")) {
                                String alasan = (cekViaSatuSehat.lastErrorCreatePatient != null && !cekViaSatuSehat.lastErrorCreatePatient.trim().isEmpty())
                                    ? cekViaSatuSehat.lastErrorCreatePatient.trim()
                                    : "IHS pasien/bayi tidak ditemukan";
                                System.out.println("Skipped Update Encounter " + tbObat.getValueAt(i, 2).toString() + ": " + alasan);
                                skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): ").append(alasan);
                                continue;
                            }
                            try {
                                String noRawatUpd = tbObat.getValueAt(i, 2).toString();
                                String sttsLanjutUpd = tbObat.getValueAt(i, 13).toString();
                                boolean isRanapUpd = "Ranap".equalsIgnoreCase(sttsLanjutUpd);
                                if (isRanapUpd && !SatuSehatRanapHelper.isEncounterSyncNeeded(getConnection(), noRawatUpd)) {
                                    SatuSehatRanapHelper.syncLocationBedStatusRanap(getConnection(), api, link, noRawatUpd);
                                    SwingUtilities.invokeLater(() -> tbObat.setValueAt(false, i, 0));
                                    continue;
                                }

                                String idLokasiVal = tbObat.getValueAt(i, 11) != null ? tbObat.getValueAt(i, 11).toString().trim() : "";
                                if (idLokasiVal.isEmpty()) {
                                    idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", tbObat.getValueAt(i, 9).toString());
                                    if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                        idLokasiVal = Sequel.cariIsi("select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", noRawatUpd);
                                    }
                                    if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                                        idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", tbObat.getValueAt(i, 9).toString());
                                    }
                                    if (idLokasiVal != null && !idLokasiVal.isEmpty()) {
                                        final String finalLokasi = idLokasiVal;
                                        SwingUtilities.invokeLater(() -> tbObat.setValueAt(finalLokasi, i, 11));
                                    }
                                }
                                String tglPulangAwal = tbObat.getValueAt(i, 14) != null ? tbObat.getValueAt(i, 14).toString().trim() : "";
                                String statusHistoryArrived = "";
                                if (!tglPulangAwal.isEmpty() && !tglPulangAwal.contains("null") && !tglPulangAwal.startsWith("0000")) {
                                    statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\",\"end\": \"" + tglPulangAwal + "\"}}";
                                } else {
                                    statusHistoryArrived = "{\"status\": \"arrived\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}";
                                }

                                boolean isPlannedUpd = isRanapUpd && SatuSehatRanapHelper.isMenungguKetersediaanRuang(getConnection(), noRawatUpd);
                                if (!isRanapUpd || isPlannedUpd) {
                                    String initSttsUpd = isPlannedUpd ? "planned" : "arrived";
                                    headers = new HttpHeaders();
                                    headers.setContentType(MediaType.APPLICATION_JSON);
                                    headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                                    json = "{" +
                                                "\"resourceType\": \"Encounter\"," +
                                                "\"id\": \"" + tbObat.getValueAt(i, 15).toString() + "\"," +
                                                "\"identifier\": [" +
                                                    "{" +
                                                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                                                        "\"value\": \"" + noRawatUpd + "\"" +
                                                    "}" +
                                                "]," +
                                                "\"status\": \"" + initSttsUpd + "\"," +
                                                "\"class\": {" +
                                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                                                    "\"code\": \"" + (tbObat.getValueAt(i, 9).toString().toUpperCase().startsWith("IGDK") ? "EMER" : tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "AMB" : "IMP") + "\"," +
                                                    "\"display\": \"" + (tbObat.getValueAt(i, 9).toString().toUpperCase().startsWith("IGDK") ? "emergency" : tbObat.getValueAt(i, 13).toString().equals("Ralan") ? "ambulatory" : "inpatient encounter") + "\"" +
                                                "}," +
                                                ((tbObat.getValueAt(i, 9).toString().toUpperCase().startsWith("IGDK") && (isDoA(noRawatUpd) || "DOA".equalsIgnoreCase(getOutcomeIgd(i))))
                                                    ? SatuSehatBundelHelper.buildIgdDoAExtraJson() : "") +
                                                "\"subject\": {" +
                                                    "\"reference\": \"Patient/" + idpasien + "\"," +
                                                    "\"display\": \"" + tbObat.getValueAt(i, 4).toString() + "\"" +
                                                "}," +
                                                "\"participant\": [" +
                                                    "{" +
                                                        "\"type\": [" +
                                                            "{" +
                                                                "\"coding\": [" +
                                                                    "{" +
                                                                        "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                                                        "\"code\": \"ATND\"," +
                                                                        "\"display\": \"attender\"" +
                                                                    "}" +
                                                                "]" +
                                                            "}" +
                                                        "]," +
                                                        "\"individual\": {" +
                                                            "\"reference\": \"Practitioner/" + iddokter + "\"," +
                                                            "\"display\": \"" + tbObat.getValueAt(i, 7).toString() + "\"" +
                                                        "}" +
                                                    "}" +
                                                "]," +
                                                "\"period\": {" +
                                                    "\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"" +
                                                "}," +
                                                "\"location\": [" +
                                                    "{" +
                                                        "\"location\": {" +
                                                            "\"reference\": \"Location/" + idLokasiVal + "\"," +
                                                            "\"display\": \"" + tbObat.getValueAt(i, 10).toString() + "\"" +
                                                        "}" +
                                                    "}" +
                                                "]," +
                                                "\"statusHistory\": [" +
                                                    (isPlannedUpd ? "{\"status\": \"planned\",\"period\": {\"start\": \"" + tbObat.getValueAt(i, 1).toString() + "\"}}" : statusHistoryArrived) +
                                                "]," +
                                                "\"serviceProvider\": {" +
                                                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                                                "}" +
                                            "}";
                                    System.out.println("URL : " + link + "/Encounter/" + tbObat.getValueAt(i, 15).toString());
                                    System.out.println("Request JSON : " + json);
                                    requestEntity = new HttpEntity(json, headers);
                                    json = api.getRest().exchange(link + "/Encounter/" + tbObat.getValueAt(i, 15).toString(), HttpMethod.PUT, requestEntity, String.class).getBody();
                                    System.out.println("Result JSON : " + json);
                                }
                                SwingUtilities.invokeLater(() -> tbObat.setValueAt(false, i, 0));

                                String kdPoliVal = tbObat.getValueAt(i, 9).toString().toLowerCase();
                                String nmPoliVal = tbObat.getValueAt(i, 10).toString().toLowerCase();
                                boolean isOBG = kdPoliVal.contains("obs") || kdPoliVal.contains("obg") || kdPoliVal.equals("u0028") ||
                                                nmPoliVal.contains("obs") || nmPoliVal.contains("obg") || nmPoliVal.contains("kandungan") || 
                                                nmPoliVal.contains("kebidanan") || nmPoliVal.contains("kia") || nmPoliVal.contains("hamil") ||
                                                nmPoliVal.contains("bersalin") || nmPoliVal.contains("vk") || nmPoliVal.contains("nifas") ||
                                                episodeHelper.isMelahirkanPadaKunjunganIni(noRawatUpd) ||
                                                episodeHelper.isKunjunganPNC(noRawatUpd, tbObat.getValueAt(i, 3).toString(), tbObat.getValueAt(i, 1).toString(), nmPoliVal) ||
                                                Sequel.cariInteger("select count(1) from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC')", noRawatUpd) > 0;
                                String episodeId = "";
                                if (isOBG) {
                                    episodeId = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawatUpd);
                                    if (episodeId == null) { episodeId = ""; }
                                    if (episodeId.isEmpty()) {
                                        try {
                                            if (idpasien != null && !idpasien.isEmpty()) {
                                                episodeId = episodeHelper.getOrCreateEpisodeOfCareObgyn(
                                                    noRawatUpd,
                                                    tbObat.getValueAt(i, 3).toString(),
                                                    idpasien,
                                                    tbObat.getValueAt(i, 4).toString(),
                                                    tbObat.getValueAt(i, 1).toString(),
                                                    nmPoliVal
                                                );
                                            }
                                        } catch (Exception epEx) {
                                            System.out.println("Error getOrCreateEpisodeOfCareObgyn saat update: " + epEx);
                                        }
                                        if (episodeId == null) { episodeId = ""; }
                                    }
                                }
                                if (!isPlannedUpd) {
                                    boolean bolehFinished = true;
                                    if (isRanapUpd) {
                                        if (tglPulangAwal.isEmpty() || tglPulangAwal.contains("null") || tglPulangAwal.startsWith("0000")) {
                                            bolehFinished = false;
                                            System.out.println("Pasien Ranap " + noRawatUpd + " masih dirawat (in-progress). Encounter Finished ditunda sampai pasien pulang.");
                                        }
                                    }
                                    if (!isRanapUpd || !bolehFinished) {
                                        kirimEncounterMasukRuang(tbObat.getValueAt(i, 15).toString(), i, isOBG, episodeId);
                                    }
                                    if (bolehFinished) {
                                        kirimEncounterSelesai(tbObat.getValueAt(i, 15).toString(), i, isOBG, episodeId);
                                    }
                                }
                                if (isRanapUpd) {
                                    SatuSehatRanapHelper.syncLocationBedStatusRanap(getConnection(), api, link, noRawatUpd);
                                    SatuSehatRanapHelper.markEncounterSynced(getConnection(), noRawatUpd);
                                }
                            } catch (Exception e) {
                                String errDetail = formatBridgingError(e);
                                System.out.println("Notifikasi Bridging : " + errDetail);
                                skipped.append("\n- ").append(tbObat.getValueAt(i, 4)).append(" (").append(tbObat.getValueAt(i, 2)).append("): Gagal update Encounter: ").append(errDetail);
                            }
                        } catch (Exception e) {
                            System.out.println("Notifikasi : " + e);
                        }
                    }
                }
            } finally {
                final String skippedMsg = skipped.toString();
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                    if (!skippedMsg.isEmpty()) {
                        fungsi.validasi.showMessage( "Beberapa data tidak ter-update:" + skippedMsg, "Info Update Encounter", JOptionPane.WARNING_MESSAGE);
                    }
                });
            }
        }).start();
    }//GEN-LAST:event_BtnUpdateActionPerformed

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAllActionPerformed
        if (isProcessing) return;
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

    private void BtnBelumKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnBelumKirimActionPerformed
        if (isProcessing) return;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 15) == null || tbObat.getValueAt(i, 15).toString().trim().equals("")) {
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

    private void ppTutupEpisodeKehamilanActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        int jml = 0;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                jml++;
            }
        }
        int selectedRow = tbObat.getSelectedRow();
        if (jml == 0 && selectedRow != -1) {
            tbObat.setValueAt(true, selectedRow, 0);
            jml = 1;
        }
        if (jml == 0) {
            fungsi.validasi.showMessage( "Maaf, silakan centang atau pilih data kunjungan ibu yang episode kehamilannya mau ditutup..!!");
            return;
        }

        // Cek keamanan apakah pasien yang dipilih masih aktif hamil (belum melahirkan)
        int masihAktifCount = 0;
        StringBuilder daftarAktif = new StringBuilder();
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                String noRawatVal = tbObat.getValueAt(i, 2).toString();
                String noRkmMedisVal = tbObat.getValueAt(i, 3).toString();
                String tglRegVal = (tbObat.getValueAt(i, 1) != null && tbObat.getValueAt(i, 1).toString().length() >= 10) ? tbObat.getValueAt(i, 1).toString().substring(0, 10) : "";
                String kesiapan = episodeHelper.cekKesiapanTutupEpisode(noRawatVal, "ANC", noRkmMedisVal, tglRegVal, "", "");
                if (kesiapan.startsWith("MASIH AKTIF")) {
                    masihAktifCount++;
                    if (masihAktifCount <= 3) {
                        daftarAktif.append("- ").append(tbObat.getValueAt(i, 4).toString()).append(" (").append(kesiapan).append(")\n");
                    }
                }
            }
        }

        if (masihAktifCount > 0) {
            String msg = "PERINGATAN:\nTerdapat " + masihAktifCount + " pasien yang terdeteksi MASIH DALAM MASA KEHAMILAN (belum melahirkan):\n" +
                         daftarAktif.toString() +
                         (masihAktifCount > 3 ? "... dan " + (masihAktifCount - 3) + " lainnya.\n" : "") +
                         "\nPasien tersebut belum memiliki diagnosa / catatan persalinan.\n" +
                         "Apakah Anda yakin ingin tetap MENUTUP episode kehamilan pasien-pasien ini?";
            if (JOptionPane.showConfirmDialog(null, msg, "Konfirmasi Penutupan Episode Kehamilan", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
                return;
            }
        } else {
            if (JOptionPane.showConfirmDialog(null, "Apakah Anda yakin ingin menutup episode kehamilan (ANC) untuk " + jml + " pasien yang dipilih menggunakan metode PATCH (status: finished)?", "Konfirmasi Penutupan Episode Kehamilan", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            try {
                htmlContent = new StringBuilder();
                htmlContent.append(
                    "<html><head><style>body{font: 10px tahoma;}table{border-collapse: collapse;width: 100%;}" +
                    "td{border: 1px solid #e2e7dd;padding: 4px;font: 10px tahoma;}" +
                    ".success{color: green;}.error{color: red;}</style></head><body>"
                );
                htmlContent.append("<h3>Hasil Penutupan Episode Kehamilan Ibu (Metode PATCH)</h3>");
                htmlContent.append("<table><tr><td><b>No</b></td><td><b>No.Rawat</b></td><td><b>No.RM</b></td><td><b>Pasien</b></td><td><b>Status</b></td><td><b>Keterangan</b></td></tr>");

                int no = 0;
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true")) {
                        final int i = idx;
                        no++;
                        String noRawatVal = tbObat.getValueAt(i, 2).toString();
                        String noRkmMedisVal = tbObat.getValueAt(i, 3).toString();
                        String namaPasienVal = tbObat.getValueAt(i, 4).toString();
                        String ktpPasienVal = (tbObat.getValueAt(i, 5) != null) ? tbObat.getValueAt(i, 5).toString() : "";
                        String tglRegVal = (tbObat.getValueAt(i, 1) != null) ? tbObat.getValueAt(i, 1).toString().substring(0, 10) : "";

                        try {
                            String idPasienIbu = "";
                            if (!ktpPasienVal.trim().isEmpty()) {
                                idPasienIbu = cekViaSatuSehat.tampilIDPasien(ktpPasienVal);
                            }
                            String resTutup = episodeHelper.tutupEpisodeKehamilanIbu(noRawatVal, noRkmMedisVal, idPasienIbu, tglRegVal);
                            SwingUtilities.invokeLater(() -> tbObat.setValueAt(false, i, 0));

                            if (resTutup.startsWith("OK:")) {
                                String epId = resTutup.substring(3);
                                htmlContent.append("<tr><td>").append(no).append("</td>");
                                htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                htmlContent.append("<td>").append(noRkmMedisVal).append("</td>");
                                htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                htmlContent.append("<td class='success'>SUKSES</td>");
                                htmlContent.append("<td>Berhasil menutup EpisodeOfCare ANC (ID: ").append(epId).append(") dengan metode PATCH (finished)</td></tr>");
                            } else {
                                htmlContent.append("<tr><td>").append(no).append("</td>");
                                htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                htmlContent.append("<td>").append(noRkmMedisVal).append("</td>");
                                htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                htmlContent.append("<td class='error'>GAGAL</td>");
                                htmlContent.append("<td>").append(resTutup).append("</td></tr>");
                            }
                        } catch (Exception ex) {
                            htmlContent.append("<tr><td>").append(no).append("</td>");
                            htmlContent.append("<td>").append(noRawatVal).append("</td>");
                            htmlContent.append("<td>").append(noRkmMedisVal).append("</td>");
                            htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                            htmlContent.append("<td class='error'>ERROR</td>");
                            htmlContent.append("<td>").append(ex.getMessage()).append("</td></tr>");
                        }
                    }
                }
                htmlContent.append("</table></body></html>");
                final String finalHtml = htmlContent.toString();
                SwingUtilities.invokeLater(() -> LoadHTML.setText(finalHtml));
            } finally {
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                });
            }
        }).start();
    }

    private void ppHubungkanNikIbuActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        int row = tbObat.getSelectedRow();
        if (row == -1) {
            fungsi.validasi.showMessage( "Silakan pilih (klik) baris pasien bayi terlebih dahulu!");
            return;
        }
        final String noRawatVal = tbObat.getValueAt(row, 2) != null ? tbObat.getValueAt(row, 2).toString().trim() : "";
        final String noRmVal = tbObat.getValueAt(row, 3) != null ? tbObat.getValueAt(row, 3).toString().trim() : "";
        final String nmBayiVal = tbObat.getValueAt(row, 4) != null ? tbObat.getValueAt(row, 4).toString().trim() : "";
        if (noRmVal.isEmpty()) return;

        String tglLahirDb = Sequel.cariIsi("select tgl_lahir from pasien where no_rkm_medis=?", noRmVal);
        String jkDb = Sequel.cariIsi("select jk from pasien where no_rkm_medis=?", noRmVal);
        String nmIbuPrefill = Sequel.cariIsi("select coalesce(nullif(bim.nama_ibu,''), nullif(p.nm_ibu,''), '') from pasien p left join bayi_ibu_mapping bim on bim.no_rkm_medis_bayi=p.no_rkm_medis where p.no_rkm_medis=?", noRmVal);
        String nikIbuPrefill = Sequel.cariIsi("select ifnull(nik_ibu,'') from bayi_ibu_mapping where no_rkm_medis_bayi=?", noRmVal);

        javax.swing.JTextField txtNikIbu = new javax.swing.JTextField(nikIbuPrefill != null ? nikIbuPrefill : "", 20);
        javax.swing.JTextField txtNmIbu = new javax.swing.JTextField(nmIbuPrefill != null ? nmIbuPrefill : "", 25);
        javax.swing.JPanel pnl = new javax.swing.JPanel(new java.awt.GridLayout(0, 1, 4, 4));
        pnl.add(new javax.swing.JLabel("Pasien: " + nmBayiVal + " (No.RM: " + noRmVal + ", Tgl Lahir: " + tglLahirDb + ")"));
        pnl.add(new javax.swing.JLabel("NIK Ibu (16 digit):"));
        pnl.add(txtNikIbu);
        pnl.add(new javax.swing.JLabel("Nama Ibu (sesuai KTP/KK):"));
        pnl.add(txtNmIbu);

        int konfirm = JOptionPane.showConfirmDialog(this, pnl, "Hubungkan / Daftar IHS Bayi via NIK Ibu", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (konfirm != JOptionPane.OK_OPTION) return;

        final String nikIbu = txtNikIbu.getText().trim();
        final String nmIbu = txtNmIbu.getText().trim();
        if (!nikIbu.matches("\\d{16}")) {
            fungsi.validasi.showMessage( "NIK Ibu harus berupa 16 digit angka!");
            return;
        }

        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new Thread(() -> {
            String ihsBayi = "";
            String err = "";
            try {
                getConnection();
                String rmIbu = Sequel.cariIsi("select no_rkm_medis from pasien where no_ktp=? and no_rkm_medis<>? limit 1", nikIbu, noRmVal);
                Sequel.queryu2tf(
                    "replace into bayi_ibu_mapping (no_rkm_medis_bayi, no_rkm_medis_ibu, nik_ibu, nama_ibu) values (?,?,?,?)",
                    4, new String[]{noRmVal, rmIbu != null ? rmIbu : "", nikIbu, nmIbu}
                );
                ihsBayi = cekViaSatuSehat.createPatientBayiByNikIbu(nikIbu, nmIbu, jkDb, tglLahirDb, noRawatVal, noRmVal);
                if (ihsBayi == null || ihsBayi.isEmpty()) {
                    err = cekViaSatuSehat.lastErrorCreatePatient;
                }
            } catch (Exception ex) {
                err = ex.getMessage();
            } finally {
                final String finalIhs = ihsBayi == null ? "" : ihsBayi.trim();
                final String finalErr = err == null ? "" : err.trim();
                SwingUtilities.invokeLater(() -> {
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                    if (!finalIhs.isEmpty()) {
                        fungsi.validasi.showMessage( "IHS Bayi berhasil ditemukan/didaftarkan!\nIHS Bayi: " + finalIhs + "\nSilakan centang baris lalu klik Kirim Encounter.", "Sukses", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        fungsi.validasi.showMessage( "Mapping NIK Ibu tersimpan, tetapi belum mendapatkan IHS Bayi dari SATUSEHAT.\n" + (finalErr.isEmpty() ? "Pastikan usia bayi <= 60 hari atau sudah memiliki NIK sendiri." : finalErr), "Peringatan", JOptionPane.WARNING_MESSAGE);
                    }
                });
            }
        }).start();
    }

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimEncounter dialog = new SatuSehatKirimEncounter(new javax.swing.JFrame(), true);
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
    private widget.Button BtnEncounterBayi;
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
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private javax.swing.JMenuItem ppTutupEpisodeKehamilan;
    private javax.swing.JMenuItem ppHubungkanNikIbu;
    private widget.Table tbObat;
    // End of variables declaration//GEN-END:variables
    private void tampil() {
        Valid.tabelKosong(tabMode);
        try{
            ps=getConnection().prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,reg_periksa.kd_dokter,"+
                   "pegawai.nama,pegawai.no_ktp as ktpdokter,reg_periksa.kd_poli,poliklinik.nm_poli,satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,reg_periksa.stts,"+
                   "reg_periksa.status_lanjut,ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter "+
                   "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis inner join pegawai on pegawai.nik=reg_periksa.kd_dokter "+
                   "inner join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli inner join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=poliklinik.kd_poli "+
                   " left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "where (reg_periksa.status_lanjut = 'Ralan' and not exists (select 1 from kamar_inap where kamar_inap.no_rawat = reg_periksa.no_rawat)) and reg_periksa.tgl_registrasi between ? and ? and reg_periksa.stts <> 'Belum' "+
                   (TCari.getText().equals("")?"":" and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or pegawai.nama like ? or poliklinik.nm_poli like ? or "+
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
                SimpleDateFormat formatInput = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                SimpleDateFormat formatOutput = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00");
                while(rs.next()){
                    String start = rs.getString("tgl_registrasi")+"T"+rs.getString("jam_reg")+"+07:00";
                    String end = "";
                    try {
                        Date dateStart = formatInput.parse(rs.getString("tgl_registrasi")+" "+rs.getString("jam_reg"));
                        Calendar cal = Calendar.getInstance();
                        cal.setTime(dateStart);
                        cal.add(Calendar.HOUR, 1);
                        end = formatOutput.format(cal.getTime());
                    } catch (Exception e) {
                        end = start;
                    }
                    
                    String outcomeIgd = "IGDK".equalsIgnoreCase(rs.getString("kd_poli"))
                            ? SatuSehatBundelHelper.resolveIgdOutcomeAuto(koneksi, rs.getString("no_rawat"))
                            : "-";
                    tabMode.addRow(new Object[]{
                        false, start, rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                        rs.getString("no_ktp"), rs.getString("kd_dokter"), rs.getString("nama"), rs.getString("ktpdokter"), rs.getString("kd_poli"), rs.getString("nm_poli"),
                        rs.getString("id_lokasi_satusehat"), rs.getString("stts"), rs.getString("status_lanjut"), end, rs.getString("id_encounter"), outcomeIgd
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

            ps=getConnection().prepareStatement(
                   "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,"+
                   "ifnull(kamar_inap.tgl_masuk,reg_periksa.tgl_registrasi) as tgl_masuk,"+
                   "ifnull(kamar_inap.jam_masuk,reg_periksa.jam_reg) as jam_masuk,"+
                   "reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,pasien.no_ktp,"+
                   "ifnull(dpjp_ranap.kd_dokter,reg_periksa.kd_dokter) as kd_dokter,ifnull(dpjp.nama,pegawai.nama) as nama,ifnull(dpjp.no_ktp,pegawai.no_ktp) as ktpdokter,"+
                   "ifnull(kamar_inap.kd_kamar,reg_periksa.kd_poli) as kd_poli,ifnull(concat(bangsal.nm_bangsal,' / ',kamar_inap.kd_kamar),poliklinik.nm_poli) as nm_poli,"+
                   "ifnull(satu_sehat_mapping_lokasi_ranap.id_lokasi_satusehat,ifnull(satu_sehat_mapping_lokasi_ralan.id_lokasi_satusehat,'')) as id_lokasi_satusehat,reg_periksa.stts,"+
                   "'Ranap' as status_lanjut,kamar_inap.tgl_keluar,kamar_inap.jam_keluar,kamar_inap.stts_pulang,ifnull(satu_sehat_encounter.id_encounter,'') as id_encounter "+
                   "from reg_periksa inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis inner join pegawai on pegawai.nik=reg_periksa.kd_dokter "+
                   "left join poliklinik on reg_periksa.kd_poli=poliklinik.kd_poli left join satu_sehat_mapping_lokasi_ralan on satu_sehat_mapping_lokasi_ralan.kd_poli=poliklinik.kd_poli "+
                   "left join (select ki1.no_rawat,ki1.kd_kamar,ki1.tgl_masuk,ki1.jam_masuk,ki1.tgl_keluar,ki1.jam_keluar,ki1.stts_pulang from kamar_inap ki1 "+
                   "inner join (select no_rawat,max(concat(tgl_masuk,' ',jam_masuk)) as max_masuk from kamar_inap group by no_rawat) ki2 on ki1.no_rawat=ki2.no_rawat and concat(ki1.tgl_masuk,' ',ki1.jam_masuk)=ki2.max_masuk) as kamar_inap on kamar_inap.no_rawat=reg_periksa.no_rawat "+
                   "left join kamar on kamar.kd_kamar=kamar_inap.kd_kamar left join bangsal on bangsal.kd_bangsal=kamar.kd_bangsal "+
                   "left join satu_sehat_mapping_lokasi_ranap on satu_sehat_mapping_lokasi_ranap.kd_kamar=kamar_inap.kd_kamar "+
                   "left join (select no_rawat,max(kd_dokter) as kd_dokter from dpjp_ranap group by no_rawat) as dpjp_ranap on dpjp_ranap.no_rawat=reg_periksa.no_rawat "+
                   "left join pegawai dpjp on dpjp.nik=dpjp_ranap.kd_dokter "+
                   "left join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                   "where (reg_periksa.status_lanjut = 'Ranap' or exists (select 1 from kamar_inap where kamar_inap.no_rawat = reg_periksa.no_rawat)) and reg_periksa.tgl_registrasi between ? and ? and reg_periksa.stts <> 'Belum' "+
                   (TCari.getText().equals("")?"":" and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                   "pasien.nm_pasien like ? or pasien.no_ktp like ? or ifnull(dpjp.nama,pegawai.nama) like ? or ifnull(bangsal.nm_bangsal,poliklinik.nm_poli) like ? or "+
                   "reg_periksa.stts like ? or 'Ranap' like ?)"));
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
                    String start = rs.getString("tgl_masuk")+"T"+rs.getString("jam_masuk")+"+07:00";
                    String tglKeluar = rs.getString("tgl_keluar");
                    String jamKeluar = rs.getString("jam_keluar");
                    String sttsPulang = rs.getString("stts_pulang");
                    String pulang = "";
                    if (tglKeluar != null && !tglKeluar.trim().isEmpty() && !tglKeluar.equals("0000-00-00") && sttsPulang != null && !sttsPulang.equals("-")) {
                        pulang = tglKeluar + "T" + (jamKeluar != null && !jamKeluar.isEmpty() ? jamKeluar : "00:00:00") + "+07:00";
                    }
                    
                    String sttsRawat = rs.getString("stts");
                    if (sttsPulang != null && !sttsPulang.trim().isEmpty() && !sttsPulang.equals("-")) {
                        sttsRawat = "Pulang (" + sttsPulang + ")";
                    } else if (sttsPulang != null && sttsPulang.equals("-")) {
                        sttsRawat = "Dirawat";
                    }
                    
                    tabMode.addRow(new Object[]{
                        false, start, rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                        rs.getString("no_ktp"), rs.getString("kd_dokter"), rs.getString("nama"), rs.getString("ktpdokter"), rs.getString("kd_poli"), rs.getString("nm_poli"),
                        rs.getString("id_lokasi_satusehat"), sttsRawat, "Ranap", pulang, rs.getString("id_encounter"), "-"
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
        } catch(Exception e){
            System.out.println("Notifikasi : "+e);
        }
        LCount.setText(""+tabMode.getRowCount());
    }

    public void isCek(){
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_encounter());
        BtnUpdate.setEnabled(akses.getsatu_sehat_kirim_encounter());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_encounter());
        BtnEncounterBayi.setEnabled(akses.getsatu_sehat_kirim_encounter());
    }
    
    public JTable getTable(){
        return tbObat;
    }

    private String getLocationServiceClassExtension(String classCode, String noRawat, String kdKamarOrPoli) {
        if ("IMP".equalsIgnoreCase(classCode)) {
            String kelasKamar = "";
            if (kdKamarOrPoli != null && !kdKamarOrPoli.trim().isEmpty()) {
                kelasKamar = Sequel.cariIsi("select kelas from kamar where kd_kamar=?", kdKamarOrPoli);
            }
            if (kelasKamar == null || kelasKamar.trim().isEmpty()) {
                kelasKamar = Sequel.cariIsi("select kamar.kelas from kamar_inap inner join kamar on kamar.kd_kamar=kamar_inap.kd_kamar where kamar_inap.no_rawat=? order by kamar_inap.tgl_masuk desc limit 1", noRawat);
            }
            if (kelasKamar == null) {
                kelasKamar = "";
            }
            String code = "3";
            String display = "Kelas 3";
            String kLower = kelasKamar.toLowerCase();
            if (kLower.contains("vvip")) {
                code = "vvip";
                display = "Kelas VVIP";
            } else if (kLower.contains("vip")) {
                code = "vip";
                display = "Kelas VIP";
            } else if (kLower.contains("1")) {
                code = "1";
                display = "Kelas 1";
            } else if (kLower.contains("2")) {
                code = "2";
                display = "Kelas 2";
            } else if (kLower.contains("3")) {
                code = "3";
                display = "Kelas 3";
            } else if (kLower.contains("icu")) {
                code = "icu";
                display = "ICU";
            } else if (kLower.contains("nicu")) {
                code = "nicu";
                display = "NICU";
            } else if (kLower.contains("picu")) {
                code = "picu";
                display = "PICU";
            }

            return "\"extension\": [" +
                "{" +
                    "\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/ServiceClass\"," +
                    "\"extension\": [" +
                        "{" +
                            "\"url\": \"value\"," +
                            "\"valueCodeableConcept\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationServiceClass-Inpatient\"," +
                                        "\"code\": \"" + code + "\"," +
                                        "\"display\": \"" + display + "\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "}," +
                        "{" +
                            "\"url\": \"upgradeClassIndicator\"," +
                            "\"valueCodeableConcept\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationUpgradeClass\"," +
                                        "\"code\": \"kelas-tetap\"," +
                                        "\"display\": \"Kelas Tetap Perawatan\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "}" +
                    "]" +
                "}" +
            "]";
        } else {
            return "\"extension\": [" +
                "{" +
                    "\"url\": \"https://fhir.kemkes.go.id/r4/StructureDefinition/ServiceClass\"," +
                    "\"extension\": [" +
                        "{" +
                            "\"url\": \"value\"," +
                            "\"valueCodeableConcept\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationServiceClass-Outpatient\"," +
                                        "\"code\": \"reguler\"," +
                                        "\"display\": \"Kelas Reguler\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "}," +
                        "{" +
                            "\"url\": \"upgradeClassIndicator\"," +
                            "\"valueCodeableConcept\": {" +
                                "\"coding\": [" +
                                    "{" +
                                        "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/locationUpgradeClass\"," +
                                        "\"code\": \"kelas-tetap\"," +
                                        "\"display\": \"Kelas Tetap Perawatan\"" +
                                    "}" +
                                "]" +
                            "}" +
                        "}" +
                    "]" +
                "}" +
            "]";
        }
    }

    private void kirimEncounterMasukRuang(String encounterId, int row, boolean isOBG, String idepisode) {
        try {
            String tglStart = tbObat.getValueAt(row, 1).toString().replace("T", " ").substring(0, 19);
            Date dateStart = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglStart);
            Calendar cal = Calendar.getInstance();
            cal.setTime(dateStart);
            cal.add(Calendar.SECOND, 5);
            String inProgressStart = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(cal.getTime());

            HttpHeaders headersVal = new HttpHeaders();
            headersVal.setContentType(MediaType.APPLICATION_JSON);
            headersVal.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String classCode = tbObat.getValueAt(row, 9).toString().toUpperCase().startsWith("IGDK") ? "EMER" : (tbObat.getValueAt(row, 13).toString().equals("Ralan") ? "AMB" : "IMP");
            String classDisplay = tbObat.getValueAt(row, 9).toString().toUpperCase().startsWith("IGDK") ? "emergency" : (tbObat.getValueAt(row, 13).toString().equals("Ralan") ? "ambulatory" : "inpatient encounter");

            String iddokterVal = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(row, 8).toString());
            if (iddokterVal == null || iddokterVal.trim().isEmpty()) {
                iddokterVal = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", tbObat.getValueAt(row, 6).toString());
            }
            String idpasienVal = cekViaSatuSehat.resolvePatientIHS(
                tbObat.getValueAt(row, 2).toString(),
                tbObat.getValueAt(row, 3).toString(),
                tbObat.getValueAt(row, 5) != null ? tbObat.getValueAt(row, 5).toString() : "",
                tbObat.getValueAt(row, 4).toString()
            );
            if (idpasienVal == null || idpasienVal.trim().isEmpty() || iddokterVal == null || iddokterVal.trim().isEmpty()) {
                System.out.println("Encounter Masuk Ruang dilewati: IHS Pasien/Dokter tidak ditemukan");
                return;
            }

            String idLokasiVal = tbObat.getValueAt(row, 11) != null ? tbObat.getValueAt(row, 11).toString().trim() : "";
            if (idLokasiVal.isEmpty()) {
                idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", tbObat.getValueAt(row, 9).toString());
                if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                    idLokasiVal = Sequel.cariIsi("select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", tbObat.getValueAt(row, 2).toString());
                }
                if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                    idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", tbObat.getValueAt(row, 9).toString());
                }
            }

            String serviceTypeJson = buildServiceTypeJson(
                    classCode,
                    tbObat.getValueAt(row, 2).toString(),
                    tbObat.getValueAt(row, 10).toString(),
                    tbObat.getValueAt(row, 9).toString(),
                    isOBG,
                    getOutcomeIgd(row)
            );

            String partProg = "IMP".equals(classCode)
                    ? SatuSehatRanapHelper.buildRanapParticipantsJson(getConnection(), cekViaSatuSehat, tbObat.getValueAt(row, 2).toString(), iddokterVal, tbObat.getValueAt(row, 7).toString())
                    : "[" +
                        "{" +
                            "\"type\": [" +
                                "{" +
                                    "\"coding\": [" +
                                        "{" +
                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                            "\"code\": \"ATND\"," +
                                            "\"display\": \"attender\"" +
                                        "}" +
                                    "]" +
                                "}" +
                            "]," +
                            "\"individual\": {" +
                                "\"reference\": \"Practitioner/" + iddokterVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 7).toString() + "\"" +
                            "}" +
                        "}" +
                      "]";
            String locProg = "IMP".equals(classCode)
                    ? SatuSehatRanapHelper.buildRanapLocationsJson(getConnection(), tbObat.getValueAt(row, 2).toString(), idLokasiVal, tbObat.getValueAt(row, 10).toString(), inProgressStart, "", false, getLocationServiceClassExtension(classCode, tbObat.getValueAt(row, 2).toString(), tbObat.getValueAt(row, 9).toString()))
                    : "[" +
                        "{" +
                            "\"location\": {" +
                                "\"reference\": \"Location/" + idLokasiVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 10).toString() + "\"" +
                            "}," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"" +
                            "}," +
                            getLocationServiceClassExtension(classCode, tbObat.getValueAt(row, 2).toString(), tbObat.getValueAt(row, 9).toString()) +
                        "}" +
                      "]";

            String jsonVal = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"id\": \"" + encounterId + "\"," +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + tbObat.getValueAt(row, 2).toString() + "\"" +
                    "}" +
                    (isOBG ? buildEpisodeIdentifierJson(row, idepisode) : "") +
                "]," +
                "\"status\": \"in-progress\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"" + classCode + "\"," +
                    "\"display\": \"" + classDisplay + "\"" +
                "}," +
                serviceTypeJson +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + idpasienVal + "\"," +
                    "\"display\": \"" + tbObat.getValueAt(row, 4).toString() + "\"" +
                "}," +
                "\"participant\": " + partProg + "," +
                "\"period\": {" +
                    "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"" +
                "}," +
                "\"location\": " + locProg + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"arrived\"," +
                        "\"period\": {" +
                            "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                            "\"end\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"in-progress\"," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
                (isOBG && idepisode != null && !idepisode.isEmpty() ? ",\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                    "}" +
                "]" : "") +
            "}";

            System.out.println("URL PUT : " + link + "/Encounter/" + encounterId);
            System.out.println("Request JSON PUT : " + jsonVal);
            HttpEntity requestEntityVal = new HttpEntity(jsonVal, headersVal);
            String resultVal = api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, requestEntityVal, String.class).getBody();
            System.out.println("Result JSON PUT : " + resultVal);
        } catch (Exception e) {
            System.out.println("Notifikasi Bridging PUT Encounter: " + formatBridgingError(e));
        }
    }

    private void kirimEncounterSelesai(String encounterId, int row, boolean isOBG, String idepisode) {
        try {
            String noRawat = tbObat.getValueAt(row, 2).toString();
            String nmPasien = tbObat.getValueAt(row, 4).toString();
            String tglStart = tbObat.getValueAt(row, 1).toString().replace("T", " ").substring(0, 19);
            Date dateStart = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(tglStart);
            Calendar cal = Calendar.getInstance();
            cal.setTime(dateStart);
            cal.add(Calendar.SECOND, 5);
            String inProgressStart = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(cal.getTime());

            String endUtc = "";
            if (tbObat.getValueAt(row, 14) != null && !tbObat.getValueAt(row, 14).toString().trim().isEmpty() && !tbObat.getValueAt(row, 14).toString().trim().contains("null")) {
                endUtc = tbObat.getValueAt(row, 14).toString().trim();
            } else {
                Calendar calEnd = Calendar.getInstance();
                calEnd.setTime(dateStart);
                calEnd.add(Calendar.HOUR, 1);
                endUtc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00").format(calEnd.getTime());
            }

            HttpHeaders headersVal = new HttpHeaders();
            headersVal.setContentType(MediaType.APPLICATION_JSON);
            headersVal.add("Authorization", "Bearer " + api.TokenSatuSehat());

            String classCode = tbObat.getValueAt(row, 9).toString().toUpperCase().startsWith("IGDK") ? "EMER" : (tbObat.getValueAt(row, 13).toString().equals("Ralan") ? "AMB" : "IMP");
            String classDisplay = tbObat.getValueAt(row, 9).toString().toUpperCase().startsWith("IGDK") ? "emergency" : (tbObat.getValueAt(row, 13).toString().equals("Ralan") ? "ambulatory" : "inpatient encounter");

            String iddokterVal = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(row, 8).toString());
            if (iddokterVal == null || iddokterVal.trim().isEmpty()) {
                iddokterVal = Sequel.cariIsi("select id_dokter from satu_sehat_mapping_dokter where kd_dokter=?", tbObat.getValueAt(row, 6).toString());
            }
            String idpasienVal = cekViaSatuSehat.resolvePatientIHS(
                noRawat,
                tbObat.getValueAt(row, 3).toString(),
                tbObat.getValueAt(row, 5) != null ? tbObat.getValueAt(row, 5).toString() : "",
                nmPasien
            );
            if (idpasienVal == null || idpasienVal.trim().isEmpty() || iddokterVal == null || iddokterVal.trim().isEmpty()) {
                System.out.println("Encounter Selesai dilewati: IHS Pasien/Dokter tidak ditemukan");
                return;
            }

            // 1. Cek dan auto-kirim diagnosa yang ada di diagnosa_pasien namun belum dikirim ke SATUSEHAT Condition
            PreparedStatement psDiag = getConnection().prepareStatement(
                "select diagnosa_pasien.kd_penyakit, ifnull(penyakit.nm_penyakit,'') as nm_penyakit, diagnosa_pasien.status, " +
                "reg_periksa.tgl_registrasi, reg_periksa.jam_reg " +
                "from diagnosa_pasien " +
                "inner join reg_periksa on diagnosa_pasien.no_rawat=reg_periksa.no_rawat " +
                "inner join penyakit on diagnosa_pasien.kd_penyakit=penyakit.kd_penyakit " +
                "left join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat " +
                "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit and satu_sehat_condition.status=diagnosa_pasien.status " +
                "where diagnosa_pasien.no_rawat=? and ifnull(satu_sehat_condition.id_condition, '') = ''"
            );
            psDiag.setString(1, noRawat);
            ResultSet rsDiag = psDiag.executeQuery();
            while (rsDiag.next()) {
                String kdPenyakit = rsDiag.getString("kd_penyakit");
                String nmPenyakit = rsDiag.getString("nm_penyakit");
                String stts = rsDiag.getString("status");

                String kd_penyakit_satusehat = kdPenyakit.trim().replace(" ", "").toUpperCase();
                if (kd_penyakit_satusehat.startsWith("O09")) {
                    kd_penyakit_satusehat = kd_penyakit_satusehat.replaceFirst("O09", "Z35");
                }

                String tglReg = rsDiag.getString("tgl_registrasi") == null ? "" : rsDiag.getString("tgl_registrasi").trim();
                String jamReg = rsDiag.getString("jam_reg") == null ? "" : rsDiag.getString("jam_reg").trim();
                String tglIso = tglReg.length() >= 10 ? tglReg.substring(0, 10) + "T" + (jamReg.length() >= 8 ? jamReg.substring(0, 8) : "00:00:00") + "+07:00" : "";
                String tglJson = tglIso.isEmpty() ? "" : ",\"onsetDateTime\": \"" + tglIso + "\",\"recordedDate\": \"" + tglIso + "\"";

                String jsonPayloadCondition = "{" +
                    "\"resourceType\": \"Condition\"," +
                    "\"clinicalStatus\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-clinical\"," +
                                "\"code\": \"active\"," +
                                "\"display\": \"Active\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"verificationStatus\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-ver-status\"," +
                                "\"code\": \"confirmed\"," +
                                "\"display\": \"Confirmed\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"category\": [" +
                        "{" +
                            "\"coding\": [" +
                                "{" +
                                    "\"system\": \"http://terminology.hl7.org/CodeSystem/condition-category\"," +
                                    "\"code\": \"encounter-diagnosis\"," +
                                    "\"display\": \"Encounter Diagnosis\"" +
                                "}" +
                            "]" +
                        "}" +
                    "]," +
                    "\"code\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://hl7.org/fhir/sid/icd-10\"," +
                                "\"code\": \"" + kd_penyakit_satusehat + "\"," +
                                "\"display\": \"" + (nmPenyakit == null ? "" : nmPenyakit.replace("\"", "\\\"").replace("\n", " ").replace("\r", "")) + "\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"subject\": {" +
                        "\"reference\": \"Patient/" + idpasienVal + "\"," +
                        "\"display\": \"" + nmPasien.replace("\"", "\\\"") + "\"" +
                    "}," +
                    "\"encounter\": {" +
                        "\"reference\": \"Encounter/" + encounterId + "\"," +
                        "\"display\": \"Diagnosa " + nmPasien.replace("\"", "\\\"") + " selama kunjungan\"" +
                    "}" +
                    tglJson +
                "}";

                try {
                    HttpEntity reqCond = new HttpEntity(jsonPayloadCondition, headersVal);
                    String resCond = api.getRest().exchange(link + "/Condition", HttpMethod.POST, reqCond, String.class).getBody();
                    JsonNode rootCond = mapper.readTree(resCond);
                    String idCondition = rootCond.path("id").asText();
                    if (idCondition != null && !idCondition.trim().isEmpty()) {
                        Sequel.menyimpantf2("satu_sehat_condition", "?,?,?,?", "Diagnosa", 4, new String[]{
                            noRawat, kdPenyakit, stts, idCondition
                        });
                    }
                } catch (Exception ex) {
                    System.out.println("Error auto-kirim Condition " + kdPenyakit + " untuk Encounter Selesai: " + ex);
                }
            }
            rsDiag.close();
            psDiag.close();

            // 2. Ambil seluruh data diagnosa Condition yang sudah tersimpan untuk noRawat ini
            StringBuilder diagnosisJson = new StringBuilder();
            PreparedStatement psC = getConnection().prepareStatement(
                "select sc.id_condition, sc.kd_penyakit, ifnull(p.nm_penyakit, sc.kd_penyakit) as nm_penyakit, ifnull(dp.prioritas, 99) as prioritas " +
                "from satu_sehat_condition sc " +
                "left join diagnosa_pasien dp on sc.no_rawat=dp.no_rawat and sc.kd_penyakit=dp.kd_penyakit and sc.status=dp.status " +
                "left join penyakit p on sc.kd_penyakit=p.kd_penyakit " +
                "where sc.no_rawat=? and ifnull(sc.id_condition,'')<>'' " +
                "group by sc.id_condition " +
                "order by ifnull(dp.prioritas, 99) asc"
            );
            psC.setString(1, noRawat);
            ResultSet rsC = psC.executeQuery();
            int rank = 1;
            while (rsC.next()) {
                String idCond = rsC.getString("id_condition");
                String nmP = rsC.getString("nm_penyakit");
                if (diagnosisJson.length() > 0) {
                    diagnosisJson.append(",");
                }
                diagnosisJson.append("{" +
                    "\"condition\": {" +
                        "\"reference\": \"Condition/" + idCond + "\"," +
                        "\"display\": \"" + (nmP == null ? "" : nmP.replace("\"", "\\\"").replace("\n", " ").replace("\r", "")) + "\"" +
                    "}," +
                    "\"use\": {" +
                        "\"coding\": [" +
                            "{" +
                                "\"system\": \"http://terminology.hl7.org/CodeSystem/diagnosis-role\"," +
                                "\"code\": \"DD\"," +
                                "\"display\": \"Discharge diagnosis\"" +
                            "}" +
                        "]" +
                    "}," +
                    "\"rank\": " + rank +
                "}");
                rank++;
            }
            rsC.close();
            psC.close();

            // 3. Validasi: jika tidak ada diagnosa Condition sama sekali, jangan kirim status finished!
            // SATUSEHAT menolak status=finished tanpa Encounter.diagnosis dengan error 400 (Rule 10457).
            if (diagnosisJson.length() == 0) {
                System.out.println("Encounter Finished dilewati untuk No. Rawat " + noRawat + " karena pasien belum memiliki diagnosa (Condition). Status Encounter tetap in-progress.");
                return;
            }

            SatuSehatBundelHelper.ensureChiefComplaintCondition(getConnection(), api, link, noRawat, encounterId, idpasienVal, nmPasien);
            String ccDiag = SatuSehatBundelHelper.buildChiefComplaintDiagnosisJson(getConnection(), noRawat);
            if (!ccDiag.isEmpty()) {
                diagnosisJson.append(",").append(ccDiag);
            }

            String serviceTypeJson = buildServiceTypeJson(
                    classCode,
                    tbObat.getValueAt(row, 2).toString(),
                    tbObat.getValueAt(row, 10).toString(),
                    tbObat.getValueAt(row, 9).toString(),
                    isOBG,
                    getOutcomeIgd(row)
            );

            String idLokasiVal = tbObat.getValueAt(row, 11) != null ? tbObat.getValueAt(row, 11).toString().trim() : "";
            if (idLokasiVal.isEmpty()) {
                idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ranap where kd_kamar=?", tbObat.getValueAt(row, 9).toString());
                if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                    idLokasiVal = Sequel.cariIsi("select map.id_lokasi_satusehat from kamar_inap ki inner join satu_sehat_mapping_lokasi_ranap map on ki.kd_kamar=map.kd_kamar where ki.no_rawat=? order by ki.tgl_masuk desc limit 1", noRawat);
                }
                if (idLokasiVal == null || idLokasiVal.isEmpty()) {
                    idLokasiVal = Sequel.cariIsi("select id_lokasi_satusehat from satu_sehat_mapping_lokasi_ralan where kd_poli=?", tbObat.getValueAt(row, 9).toString());
                }
            }

            String partFin = "IMP".equals(classCode)
                    ? SatuSehatRanapHelper.buildRanapParticipantsJson(getConnection(), cekViaSatuSehat, noRawat, iddokterVal, tbObat.getValueAt(row, 7).toString())
                    : "[" +
                        "{" +
                            "\"type\": [" +
                                "{" +
                                    "\"coding\": [" +
                                        "{" +
                                            "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\"," +
                                            "\"code\": \"ATND\"," +
                                            "\"display\": \"attender\"" +
                                        "}" +
                                    "]" +
                                "}" +
                            "]," +
                            "\"individual\": {" +
                                "\"reference\": \"Practitioner/" + iddokterVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 7).toString().replace("\"", "\\\"") + "\"" +
                            "}" +
                        "}" +
                      "]";
            String locFin = "IMP".equals(classCode)
                    ? SatuSehatRanapHelper.buildRanapLocationsJson(getConnection(), noRawat, idLokasiVal, tbObat.getValueAt(row, 10).toString(), inProgressStart, endUtc, true, getLocationServiceClassExtension(classCode, noRawat, tbObat.getValueAt(row, 9).toString()))
                    : "[" +
                        "{" +
                            "\"location\": {" +
                                "\"reference\": \"Location/" + idLokasiVal + "\"," +
                                "\"display\": \"" + tbObat.getValueAt(row, 10).toString() + "\"" +
                            "}," +
                            "\"period\": {" +
                                "\"start\": \"" + inProgressStart + "\"," +
                                "\"end\": \"" + endUtc + "\"" +
                            "}," +
                            getLocationServiceClassExtension(classCode, noRawat, tbObat.getValueAt(row, 9).toString()) +
                        "}" +
                      "]";

            String jsonVal = "{" +
                "\"resourceType\": \"Encounter\"," +
                "\"id\": \"" + encounterId + "\"," +
                "\"identifier\": [" +
                    "{" +
                        "\"system\": \"http://sys-ids.kemkes.go.id/encounter/" + koneksiDB.IDSATUSEHAT() + "\"," +
                        "\"value\": \"" + noRawat + "\"" +
                    "}" +
                    (isOBG ? buildEpisodeIdentifierJson(row, idepisode) : "") +
                "]," +
                "\"status\": \"finished\"," +
                "\"class\": {" +
                    "\"system\": \"http://terminology.hl7.org/CodeSystem/v3-ActCode\"," +
                    "\"code\": \"" + classCode + "\"," +
                    "\"display\": \"" + classDisplay + "\"" +
                "}," +
                serviceTypeJson +
                "\"subject\": {" +
                    "\"reference\": \"Patient/" + idpasienVal + "\"," +
                    "\"display\": \"" + nmPasien.replace("\"", "\\\"") + "\"" +
                "}," +
                "\"participant\": " + partFin + "," +
                "\"diagnosis\": [" +
                    diagnosisJson.toString() +
                "]," +
                "\"period\": {" +
                    "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                    "\"end\": \"" + endUtc + "\"" +
                "}," +
                SatuSehatBundelHelper.buildEncounterLengthJson(tbObat.getValueAt(row, 1).toString(), endUtc).replaceFirst("^,", "") +
                (SatuSehatBundelHelper.buildEncounterLengthJson(tbObat.getValueAt(row, 1).toString(), endUtc).isEmpty() ? "" : ",") +
                "\"location\": " + locFin + "," +
                "\"statusHistory\": [" +
                    "{" +
                        "\"status\": \"arrived\"," +
                        "\"period\": {" +
                            "\"start\": \"" + tbObat.getValueAt(row, 1).toString() + "\"," +
                            "\"end\": \"" + inProgressStart + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"in-progress\"," +
                        "\"period\": {" +
                            "\"start\": \"" + inProgressStart + "\"," +
                            "\"end\": \"" + endUtc + "\"" +
                        "}" +
                    "}," +
                    "{" +
                        "\"status\": \"finished\"," +
                        "\"period\": {" +
                            "\"start\": \"" + endUtc + "\"," +
                            "\"end\": \"" + endUtc + "\"" +
                        "}" +
                    "}" +
                "]," +
                "\"serviceProvider\": {" +
                    "\"reference\": \"Organization/" + koneksiDB.IDSATUSEHAT() + "\"" +
                "}" +
                buildHospitalizationJson(row, noRawat) +
                SatuSehatBundelHelper.buildEncounterExtensionsJson(getConnection(), noRawat, tbObat.getValueAt(row, 9).toString(), idepisode, "") +
                (isOBG && idepisode != null && !idepisode.isEmpty() ? ",\"episodeOfCare\": [" +
                    "{" +
                        "\"reference\": \"EpisodeOfCare/" + idepisode + "\"" +
                    "}" +
                "]" : "") +
            "}";

            System.out.println("URL PUT Finished : " + link + "/Encounter/" + encounterId);
            System.out.println("Request JSON PUT Finished : " + jsonVal);
            HttpEntity requestEntityVal = new HttpEntity(jsonVal, headersVal);
            String resultVal = api.getRest().exchange(link + "/Encounter/" + encounterId, HttpMethod.PUT, requestEntityVal, String.class).getBody();
            System.out.println("Result JSON PUT Finished : " + resultVal);

            autoCloseEpisodeIfNeeded(
                noRawat,
                tbObat.getValueAt(row, 3).toString(),
                tbObat.getValueAt(row, 10).toString(),
                tbObat.getValueAt(row, 12) != null ? tbObat.getValueAt(row, 12).toString() : "",
                isOBG,
                idepisode
            );
        } catch (Exception e) {
            System.out.println("Notifikasi Bridging PUT Encounter Finished: " + formatBridgingError(e));
        }
    }

    private String formatBridgingError(Exception e) {
        if (e instanceof HttpStatusCodeException) {
            HttpStatusCodeException he = (HttpStatusCodeException) e;
            String body = he.getResponseBodyAsString();
            return he.getStatusCode() + (body != null && !body.trim().isEmpty() ? ": " + body : "");
        }
        return e.getMessage() != null ? e.getMessage() : e.toString();
    }

    private String buildEpisodeIdentifierJson(int row, String idepisode) {
        if (idepisode == null || idepisode.trim().isEmpty()) {
            return "";
        }
        String sttsLanjut = tbObat.getValueAt(row, 13) != null ? tbObat.getValueAt(row, 13).toString() : "";
        if (!"Ralan".equals(sttsLanjut)) {
            return "";
        }
        String noRawat = tbObat.getValueAt(row, 2).toString();
        String noRm = tbObat.getValueAt(row, 3).toString();
        String tglReg = tbObat.getValueAt(row, 1) != null ? tbObat.getValueAt(row, 1).toString() : "";
        String nmPoli = tbObat.getValueAt(row, 10) != null ? tbObat.getValueAt(row, 10).toString() : "";
        String tipeEp = Sequel.cariIsi("select tipe from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat=? limit 1", idepisode, noRawat);
        if (tipeEp == null || tipeEp.trim().isEmpty()) {
            tipeEp = episodeHelper.getTipeEpisodeObgyn(noRawat, noRm, tglReg, nmPoli);
        }
        if ("PNC".equalsIgnoreCase(tipeEp)) {
            // SATUSEHAT menolak identifier system episodeofcare/PNC dengan value 'KF1' (RuleNumber: 10117);
            // keterkaitan PNC tetap dikirim melalui field episodeOfCare reference.
            return "";
        }
        return ",{" +
            "\"system\": \"http://terminology.kemkes.go.id/CodeSystem/episodeofcare/ANC\"," +
            "\"value\": \"" + episodeHelper.hitungUrutanKunjunganANC(noRawat, idepisode, noRm, "") + "\"" +
        "}";
    }

    private String getOutcomeIgd(int row) {
        if (row < 0 || row >= tbObat.getRowCount() || tbObat.getColumnCount() <= 16) {
            return "-";
        }
        Object val = tbObat.getValueAt(row, 16);
        return val == null ? "-" : val.toString().trim();
    }

    private String buildHospitalizationJson(int row, String noRawat) {
        String sttsLanjut = tbObat.getValueAt(row, 13) != null ? tbObat.getValueAt(row, 13).toString() : "";
        String kdPoli = tbObat.getValueAt(row, 9) != null ? tbObat.getValueAt(row, 9).toString() : "";
        boolean isIgd = kdPoli.toUpperCase().startsWith("IGDK");
        boolean isRanap = "Ranap".equalsIgnoreCase(sttsLanjut);
        String noRm = tbObat.getValueAt(row, 3) != null ? tbObat.getValueAt(row, 3).toString() : "";
        boolean meninggal = episodeHelper.isPasienMeninggal(noRawat, noRm, "");
        boolean kurang48 = meninggal && isMeninggalKurang48Jam(row, noRawat, noRm);
        String sttsPulang = isRanap ? episodeHelper.getStatusPulangRanap(noRawat) : "";
        return SatuSehatBundelHelper.buildDischargeDispositionJson(
                getConnection(), noRawat, noRm, getOutcomeIgd(row), isIgd, isRanap, meninggal, kurang48, sttsPulang);
    }

    private String buildServiceTypeJson(String classCode, String noRawat, String nmPoliRaw, String kdPoliRaw, boolean isOBG) {
        return buildServiceTypeJson(classCode, noRawat, nmPoliRaw, kdPoliRaw, isOBG, "-");
    }

    private String buildServiceTypeJson(String classCode, String noRawat, String nmPoliRaw, String kdPoliRaw, boolean isOBG, String outcomeIgd) {
        String nmPoli = nmPoliRaw == null ? "" : nmPoliRaw.toLowerCase();
        String kdPoli = kdPoliRaw == null ? "" : kdPoliRaw.toLowerCase();
        if ("EMER".equals(classCode) && (isDoA(noRawat) || "DOA".equalsIgnoreCase(outcomeIgd))) {
            return SatuSehatBundelHelper.buildIgdDoAExtraJson();
        } else if (nmPoli.contains("anak") || kdPoli.equals("u0029")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394537008\",\"display\": \"Pediatric medicine\"}]},\n";
        } else if (nmPoli.contains("obs") || nmPoli.contains("obg") || nmPoli.contains("kandungan") || nmPoli.contains("kebidanan") || nmPoli.contains("kia") || nmPoli.contains("hamil") || kdPoli.equals("u0028") || isOBG) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394585009\",\"display\": \"Obstetrics and gynecology\"}]},\n";
        } else if (nmPoli.contains("bedah") || kdPoli.equals("u0032")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394609007\",\"display\": \"General surgery\"}]},\n";
        } else if (nmPoli.contains("jantung")) {
            return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"394579002\",\"display\": \"Cardiology\"}]},\n";
        }
        return "\"serviceType\": {\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"419192003\",\"display\": \"Internal medicine\"}]},\n";
    }

    private boolean isDoA(String noRawat) {
        return SatuSehatBundelHelper.isIgdDoA(koneksi, noRawat);
    }

    private boolean isMeninggalKurang48Jam(int row, String noRawat, String noRm) {
        try {
            String startStr = tbObat.getValueAt(row, 1).toString().replace("T", " ").substring(0, 19);
            String tglMati = "";
            try {
                tglMati = Sequel.cariIsi("select concat(tgl_meninggal,' ',jam_meninggal) from pasien_mati_smpk where no_rawat=? limit 1", noRawat);
            } catch (Exception ignored) {
            }
            if (tglMati == null || tglMati.trim().isEmpty()) {
                tglMati = Sequel.cariIsi("select concat(tanggal,' ',ifnull(jam,'00:00:00')) from pasien_mati where no_rkm_medis=? limit 1", noRm);
            }
            if (tglMati == null || tglMati.trim().isEmpty()) {
                tglMati = tbObat.getValueAt(row, 14) != null ? tbObat.getValueAt(row, 14).toString().replace("T", " ") : "";
            }
            if (tglMati != null && tglMati.trim().length() >= 19) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                long diffMs = sdf.parse(tglMati.trim().substring(0, 19)).getTime() - sdf.parse(startStr).getTime();
                return diffMs < (48L * 3600L * 1000L);
            }
        } catch (Exception e) {
            System.out.println("Notifikasi hitung selisih meninggal 48 jam : " + e);
        }
        return true;
    }

    private void autoCloseEpisodeIfNeeded(String noRawat, String noRm, String nmPoli, String sttsReg, boolean isOBG, String idepisode) {
        if (isOBG) {
            if (idepisode == null || idepisode.trim().isEmpty()) {
                idepisode = Sequel.cariIsi("select id_episodeofcare from satu_sehat_episodeofcare where no_rawat=? and (tipe='ANC' or tipe='PNC') limit 1", noRawat);
            }
            if (idepisode != null && !idepisode.trim().isEmpty()) {
                String tipeEp = Sequel.cariIsi("select tipe from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat=? limit 1", idepisode, noRawat);
                if (tipeEp == null || tipeEp.trim().isEmpty()) {
                    tipeEp = episodeHelper.getTipeEpisodeObgyn(noRawat, noRm, "", nmPoli);
                }
                String closeStatus = episodeHelper.resolveAutoCloseStatus(noRawat, tipeEp, noRm, "", sttsReg);
                if (closeStatus != null && !episodeHelper.isEpisodeAlreadyClosed(idepisode, noRawat)) {
                    System.out.println("Otomatis menutup Episode " + tipeEp + " pada no_rawat " + noRawat + " via PATCH (" + closeStatus + "): " + idepisode);
                    episodeHelper.patchCloseEpisodeOfCare(idepisode, noRawat, closeStatus);
                }
            }
        } else if (episodeHelper.isPasienMeninggal(noRawat, noRm, "")) {
            for (String tipe : new String[]{"PNC", "ANC"}) {
                String[] activeLocal = episodeHelper.findActiveEpisodeOfCareDetailLocal(noRm, tipe, "");
                if (activeLocal != null && !episodeHelper.isEpisodeAlreadyClosed(activeLocal[0], noRawat)) {
                    System.out.println("Pasien meninggal pada no_rawat " + noRawat + ", otomatis menutup Episode " + tipe + " via PATCH: " + activeLocal[0]);
                    episodeHelper.patchCloseEpisodeOfCare(activeLocal[0], noRawat, "finished");
                }
            }
        }
    }
}
