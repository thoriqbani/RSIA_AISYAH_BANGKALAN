/*
  Kirim Episode Of Care ke Satu Sehat
  By Khanza HMS
 */

package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.LogSatuSehat;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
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
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

/**
 *
 * @author khikiit
 */
public final class SatuSehatKirimEpisodeOfCare extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi = null;

    public synchronized Connection getConnection() {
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
    private String link="",json="",idpasien="",iddokter="";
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
    
    /** Creates new form SatuSehatKirimEpisodeOfCare
     * @param parent
     * @param modal */
    public SatuSehatKirimEpisodeOfCare(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        LogSatuSehat.checkTable();

        this.setLocation(10,2);
        setSize(910,674);

        tabMode=new DefaultTableModel(null,new String[]{
                "P","Tgl.Registrasi","No.Rawat","No.RM","Nama Pasien","No.KTP Pasien","KTP Dokter",
                "Nama Dokter","Kode Episode","System URL","Display Episode","Tgl.Mulai",
                "ID Condition","ID EpisodeOfCare","Status Reg","Jenis Episode","Kunjungan Ke","Kesiapan Episode"
            }){
              @Override public boolean isCellEditable(int rowIndex, int colIndex){
                if (isProcessing) return false;
                boolean a = false;
                if (colIndex==0) {
                    a=true;
                }
                return a;
             }
             Class[] types = new Class[] {
                 java.lang.Boolean.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, 
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                 java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class,
                 java.lang.String.class, java.lang.String.class
             };
             @Override
             public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
             }
        };
        tbObat.setModel(tabMode);

        tbObat.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 18; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(20);
            }else if(i==1){
                column.setPreferredWidth(110);
            }else if(i==2){
                column.setPreferredWidth(105);
            }else if(i==3){
                column.setPreferredWidth(70);
            }else if(i==4){
                column.setPreferredWidth(150);
            }else if(i==5){
                column.setPreferredWidth(110);
            }else if(i==6){
                column.setPreferredWidth(110);
            }else if(i==7){
                column.setPreferredWidth(150);
            }else if(i==8){
                column.setPreferredWidth(70);
            }else if(i==9){
                column.setPreferredWidth(180);
            }else if(i==10){
                column.setPreferredWidth(140);
            }else if(i==11){
                column.setPreferredWidth(85);
            }else if(i==12){
                column.setPreferredWidth(215);
            }else if(i==13){
                column.setPreferredWidth(215);
            }else if(i==14){
                column.setPreferredWidth(75);
            }else if(i==15){
                column.setPreferredWidth(110);
            }else if(i==16){
                column.setPreferredWidth(95);
            }else if(i==17){
                column.setPreferredWidth(220);
            }
        }
        tbObat.setDefaultRenderer(Object.class, new DefaultTableCellRenderer(){
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column){
                Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (row % 2 == 1){
                    component.setBackground(new Color(255,248,248));
                }else{
                    component.setBackground(new Color(255,255,255));
                }
                
                String kesiapan = "";
                try {
                    Object valKesiapan = table.getValueAt(row, 17);
                    if (valKesiapan != null) kesiapan = valKesiapan.toString();
                } catch (Exception ignored) {}

                if (!isSelected) {
                    if (kesiapan.startsWith("SIAP TUTUP")) {
                        component.setForeground(new Color(0, 125, 30));
                        if (column == 17) {
                            component.setBackground(new Color(230, 255, 232));
                            component.setFont(component.getFont().deriveFont(java.awt.Font.BOLD));
                        }
                    } else if (kesiapan.startsWith("SUDAH DITUTUP")) {
                        component.setForeground(new Color(110, 110, 110));
                        if (column == 17) {
                            component.setBackground(new Color(245, 245, 245));
                        }
                    } else if (kesiapan.startsWith("MASIH AKTIF")) {
                        if (column == 17) {
                            component.setForeground(new Color(185, 95, 0));
                        } else {
                            component.setForeground(new Color(50, 50, 50));
                        }
                    } else {
                        component.setForeground(new Color(50, 50, 50));
                    }
                }
                return component;
            }
        });
        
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
                ".isi7 td{font: 8.5px tahoma;border:none;height:12px;background: #ffffff;color:#C8C800;}"
        );
        Document doc = kit.createDefaultDocument();
        LoadHTML.setDocument(doc);
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        jPopupMenu1 = new javax.swing.JPopupMenu();
        ppPilihSemua = new javax.swing.JMenuItem();
        ppBersihkan = new javax.swing.JMenuItem();
        ppPilihBelumDikirim = new javax.swing.JMenuItem();
        ppPilihSiapTutup = new javax.swing.JMenuItem();
        ppTutupEpisode = new javax.swing.JMenuItem();
        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        BtnKirim = new widget.Button();
        BtnTutupEpisode = new widget.Button();
        BtnPilihSiapTutup = new widget.Button();
        BtnPrint = new widget.Button();
        BtnAll = new widget.Button();
        BtnBelumKirim = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel15 = new widget.Label();
        DTPCari1 = new widget.Tanggal();
        jLabel16 = new widget.Label();
        DTPCari2 = new widget.Tanggal();
        jLabel17 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        jLabelKesiapan = new widget.Label();
        CmbKesiapan = new widget.ComboBox();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        ScrollPane1 = new widget.ScrollPane();
        LoadHTML = new widget.editorpane();

        ppPilihSemua.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSemua.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSemua.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihSemua.setText("Pilih Semua");
        ppPilihSemua.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihSemua.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihSemua.setName("ppPilihSemua");
        ppPilihSemua.setPreferredSize(new java.awt.Dimension(170, 26));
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
        ppBersihkan.setText("Bersihkan Pilihan");
        ppBersihkan.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppBersihkan.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppBersihkan.setName("ppBersihkan");
        ppBersihkan.setPreferredSize(new java.awt.Dimension(170, 26));
        ppBersihkan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppBersihkanActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppBersihkan);

        ppPilihBelumDikirim.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihBelumDikirim.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihBelumDikirim.setForeground(new java.awt.Color(50, 50, 50));
        ppPilihBelumDikirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        ppPilihBelumDikirim.setText("Pilih Belum Dikirim");
        ppPilihBelumDikirim.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihBelumDikirim.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihBelumDikirim.setName("ppPilihBelumDikirim");
        ppPilihBelumDikirim.setPreferredSize(new java.awt.Dimension(170, 26));
        ppPilihBelumDikirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihBelumDikirimActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihBelumDikirim);

        ppPilihSiapTutup.setBackground(new java.awt.Color(255, 255, 254));
        ppPilihSiapTutup.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppPilihSiapTutup.setForeground(new java.awt.Color(0, 120, 30));
        ppPilihSiapTutup.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/136.png")));
        ppPilihSiapTutup.setText("Pilih Yang Siap Ditutup");
        ppPilihSiapTutup.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppPilihSiapTutup.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppPilihSiapTutup.setName("ppPilihSiapTutup");
        ppPilihSiapTutup.setPreferredSize(new java.awt.Dimension(240, 26));
        ppPilihSiapTutup.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppPilihSiapTutupActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppPilihSiapTutup);

        ppTutupEpisode.setBackground(new java.awt.Color(255, 255, 254));
        ppTutupEpisode.setFont(new java.awt.Font("Tahoma", 0, 11));
        ppTutupEpisode.setForeground(new java.awt.Color(50, 50, 50));
        ppTutupEpisode.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/cancel.png")));
        ppTutupEpisode.setText("Tutup Episode Kehamilan Ibu (PATCH)");
        ppTutupEpisode.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ppTutupEpisode.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ppTutupEpisode.setName("ppTutupEpisode");
        ppTutupEpisode.setPreferredSize(new java.awt.Dimension(240, 26));
        ppTutupEpisode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ppTutupEpisodeActionPerformed(evt);
            }
        });
        jPopupMenu1.add(ppTutupEpisode);

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Kirim Episode Of Care Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setComponentPopupMenu(jPopupMenu1);
        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbObat.setToolTipText("Silahkan klik untuk memilih data yang mau dikirim");
        tbObat.setComponentPopupMenu(jPopupMenu1);
        tbObat.setName("tbObat");
        Scroll.setViewportView(tbObat);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 130));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        BtnKirim.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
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
        BtnKirim.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnKirimKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnKirim);

        BtnTutupEpisode.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/cancel.png")));
        BtnTutupEpisode.setMnemonic('U');
        BtnTutupEpisode.setText("Tutup Episode (PATCH)");
        BtnTutupEpisode.setToolTipText("Alt+U (Tutup Episode Kehamilan)");
        BtnTutupEpisode.setName("BtnTutupEpisode");
        BtnTutupEpisode.setPreferredSize(new java.awt.Dimension(180, 30));
        BtnTutupEpisode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnTutupEpisodeActionPerformed(evt);
            }
        });
        BtnTutupEpisode.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnTutupEpisodeKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnTutupEpisode);

        BtnPilihSiapTutup.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/136.png")));
        BtnPilihSiapTutup.setMnemonic('S');
        BtnPilihSiapTutup.setText("Pilih Siap Tutup");
        BtnPilihSiapTutup.setToolTipText("Alt+S (Pilih otomatis baris yang perawatannya sudah selesai)");
        BtnPilihSiapTutup.setName("BtnPilihSiapTutup");
        BtnPilihSiapTutup.setPreferredSize(new java.awt.Dimension(145, 30));
        BtnPilihSiapTutup.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPilihSiapTutupActionPerformed(evt);
            }
        });
        BtnPilihSiapTutup.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnPilihSiapTutupKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnPilihSiapTutup);

        BtnPrint.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/b_print.png")));
        BtnPrint.setMnemonic('T');
        BtnPrint.setText("Cetak");
        BtnPrint.setToolTipText("Alt+T");
        BtnPrint.setName("BtnPrint");
        BtnPrint.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnPrint.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPrintActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnPrint);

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
        BtnKeluar.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnKeluarKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnKeluar);

        jPanel3.add(panelGlass8, java.awt.BorderLayout.PAGE_START);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel15.setText("Tgl.Registrasi :");
        jLabel15.setName("jLabel15");
        jLabel15.setPreferredSize(new java.awt.Dimension(75, 23));
        panelGlass9.add(jLabel15);

        DTPCari1.setEditable(false);
        DTPCari1.setForeground(new java.awt.Color(50, 70, 50));
        DTPCari1.setDisplayFormat("dd-MM-yyyy");
        DTPCari1.setName("DTPCari1");
        DTPCari1.setPreferredSize(new java.awt.Dimension(90, 23));
        panelGlass9.add(DTPCari1);

        jLabel16.setText("s.d.");
        jLabel16.setName("jLabel16");
        jLabel16.setPreferredSize(new java.awt.Dimension(25, 23));
        panelGlass9.add(jLabel16);

        DTPCari2.setEditable(false);
        DTPCari2.setForeground(new java.awt.Color(50, 70, 50));
        DTPCari2.setDisplayFormat("dd-MM-yyyy");
        DTPCari2.setName("DTPCari2");
        DTPCari2.setPreferredSize(new java.awt.Dimension(90, 23));
        panelGlass9.add(DTPCari2);

        jLabel17.setText("Key Word :");
        jLabel17.setName("jLabel17");
        jLabel17.setPreferredSize(new java.awt.Dimension(60, 23));
        panelGlass9.add(jLabel17);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(200, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('C');
        BtnCari.setToolTipText("Alt+C");
        BtnCari.setName("BtnCari");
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

        jLabelKesiapan.setText("Filter :");
        jLabelKesiapan.setName("jLabelKesiapan");
        jLabelKesiapan.setPreferredSize(new java.awt.Dimension(40, 23));
        panelGlass9.add(jLabelKesiapan);

        CmbKesiapan.setModel(new javax.swing.DefaultComboBoxModel(new String[] { 
            "Semua", 
            "Siap Ditutup (Selesai)", 
            "Masih Aktif (Berjalan)", 
            "Sudah Ditutup (Finished/Cancelled)",
            "Belum Dikirim"
        }));
        CmbKesiapan.setName("CmbKesiapan");
        CmbKesiapan.setPreferredSize(new java.awt.Dimension(160, 23));
        CmbKesiapan.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                if (evt.getStateChange() == java.awt.event.ItemEvent.SELECTED) {
                    tampil();
                }
            }
        });
        panelGlass9.add(CmbKesiapan);

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(LCount);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.CENTER);

        ScrollPane1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(220, 220, 220)));
        ScrollPane1.setName("ScrollPane1");
        ScrollPane1.setPreferredSize(new java.awt.Dimension(200, 44));

        LoadHTML.setBorder(null);
        LoadHTML.setName("LoadHTML");
        ScrollPane1.setViewportView(LoadHTML);

        jPanel3.add(ScrollPane1, java.awt.BorderLayout.PAGE_END);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>

    private void setButtons(boolean enabled) {
        BtnKirim.setEnabled(enabled);
        BtnTutupEpisode.setEnabled(enabled);
        BtnPilihSiapTutup.setEnabled(enabled);
        BtnPrint.setEnabled(enabled);
        BtnAll.setEnabled(enabled);
        BtnBelumKirim.setEnabled(enabled);
        BtnKeluar.setEnabled(enabled);
        BtnCari.setEnabled(enabled);
        CmbKesiapan.setEnabled(enabled);
        TCari.setEnabled(enabled);
        DTPCari1.setEnabled(enabled);
        DTPCari2.setEnabled(enabled);
        ppPilihSemua.setEnabled(enabled);
        ppBersihkan.setEnabled(enabled);
        ppPilihBelumDikirim.setEnabled(enabled);
        ppPilihSiapTutup.setEnabled(enabled);
        ppTutupEpisode.setEnabled(enabled);
        if (enabled) {
            isCek();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        tampil();
    }

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            tampil();
        }else{
            Valid.pindah(evt, TCari, BtnKeluar);
        }
    }

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_ENTER){
            tampil();
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_DOWN){
            BtnCari.requestFocus();
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_UP){
            BtnKeluar.requestFocus();
        }
    }

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        dispose();
    }

    private void BtnKeluarKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            dispose();
        }else{
            Valid.pindah(evt, BtnAll, TCari);
        }
    }

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try{
            htmlContent = new StringBuilder();
            htmlContent.append(                             
                "<tr class='isi'>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='100'><b>Tgl.Registrasi</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='100'><b>No.Rawat</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='60'><b>No.RM</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='120'><b>Nama Pasien</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='120'><b>Nama Dokter</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='60'><b>Kode Episode</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='120'><b>Display Episode</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='80'><b>Tgl.Mulai</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='200'><b>ID EpisodeOfCare</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='100'><b>Jenis Episode</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='95'><b>Kunjungan Ke</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='160'><b>Kesiapan Episode</b></td>"+
                "</tr>"
            );
            for (i = 0; i < tabMode.getRowCount(); i++) {
                htmlContent.append(
                    "<tr class='isi'>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,1).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,2).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,3).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,4).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,7).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,8).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,10).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,11).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,13).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,15).toString()+"</td>"+
                        "<td valign='top'>"+tbObat.getValueAt(i,16).toString()+"</td>"+
                        "<td valign='top'>"+(tbObat.getValueAt(i,17) != null ? tbObat.getValueAt(i,17).toString() : "")+"</td>"+
                    "</tr>");
            }
            LoadHTML.setText(
                "<html>"+
                  "<table width='100%' border='0' align='center' cellpadding='1px' cellspacing='0' class='tbl_form'>"+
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

            File f = new File("DataSatuSehatEpisodeOfCare.html");            
            BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
            bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                        "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                        "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                            "<tr class='isi2'>"+
                                "<td valign='top' align='center'>"+
                                    "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                    akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                    akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                    "<font size='2' face='Tahoma'>DATA PENGIRIMAN SATU SEHAT EPISODE OF CARE<br><br></font>"+        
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
    }

    private void BtnKirimActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;

        int jml = 0;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true") && tbObat.getValueAt(i, 13).toString().equals("")) {
                jml++;
            }
        }
        
        if (jml == 0) {
            JOptionPane.showMessageDialog(null, "Maaf, data yang dipilih kosong atau sudah memiliki ID EpisodeOfCare..!!");
            return;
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
                htmlContent.append("<h3>Hasil Pengiriman EpisodeOfCare ke Satu Sehat</h3>");
                htmlContent.append("<table><tr><td><b>No</b></td><td><b>No.Rawat</b></td><td><b>Pasien</b></td><td><b>Tipe Episode</b></td><td><b>Kunjungan Ke</b></td><td><b>Status</b></td><td><b>Response</b></td></tr>");
                
                int no = 0;
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true") && tbObat.getValueAt(idx, 13).toString().equals("")) {
                        final int i = idx;
                        SwingUtilities.invokeLater(() -> {
                            tbObat.scrollRectToVisible(tbObat.getCellRect(i, 0, true));
                        });
                        no++;
                        try {
                            idpasien = cekViaSatuSehat.tampilIDPasien(tbObat.getValueAt(i, 5).toString());
                            iddokter = cekViaSatuSehat.tampilIDParktisi(tbObat.getValueAt(i, 6).toString());
                            
                            String noRawatVal = tbObat.getValueAt(i, 2).toString();
                            String kodeEpisodeVal = tbObat.getValueAt(i, 8).toString();
                            String systemUrlVal = tbObat.getValueAt(i, 9).toString();
                            String displayEpisodeVal = tbObat.getValueAt(i, 10).toString();
                            String namaPasienVal = tbObat.getValueAt(i, 4).toString();
                            String namaDokterVal = tbObat.getValueAt(i, 7).toString();
                            String idConditionVal = tbObat.getValueAt(i, 12).toString();
                            String tglMulaiVal = tbObat.getValueAt(i, 11).toString();
                            String sttsRegVal = tbObat.getValueAt(i, 14).toString();
                            String urutanKunjunganVal = tbObat.getValueAt(i, 16).toString();
                            String tglStartIso = tglMulaiVal + "T00:00:00+07:00";

                            String episodeId = episodeHelper.getOrCreateEpisodeOfCare(
                                noRawatVal, kodeEpisodeVal, systemUrlVal, displayEpisodeVal,
                                idpasien, namaPasienVal, iddokter, namaDokterVal,
                                idConditionVal, tglStartIso, sttsRegVal
                            );

                            if (episodeId != null && !episodeId.trim().isEmpty()) {
                                final String finalEpId = episodeId;
                                String tglMulaiEp = Sequel.cariIsi("select substring(tanggal,1,10) from satu_sehat_episodeofcare where no_rawat='" + noRawatVal + "' and tipe='" + kodeEpisodeVal + "'");
                                String tglRegOnly = tbObat.getValueAt(i, 1).toString().substring(0, 10);
                                String jenisEp = (tglMulaiEp != null && !tglMulaiEp.equals(tglRegOnly)) ? "Melanjutkan" : "Memulai (Baru)";
                                String finalKesiapan = episodeHelper.cekKesiapanTutupEpisode(noRawatVal, kodeEpisodeVal, tbObat.getValueAt(i, 3).toString(), tglRegOnly, finalEpId, tglMulaiVal);
                                if (finalKesiapan.startsWith("SUDAH DITUTUP")) {
                                    jenisEp = "Selesai (Ditutup)";
                                }
                                final String finalJenisEp = jenisEp;
                                final String updatedKesiapan = finalKesiapan;
                                SwingUtilities.invokeLater(() -> {
                                    tbObat.setValueAt(finalEpId, i, 13);
                                    tbObat.setValueAt(false, i, 0);
                                    tbObat.setValueAt(finalJenisEp, i, 15);
                                    tbObat.setValueAt(updatedKesiapan, i, 17);
                                });

                                htmlContent.append("<tr><td>").append(no).append("</td>");
                                htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                htmlContent.append("<td>").append(displayEpisodeVal).append("</td>");
                                htmlContent.append("<td align='center'><b>").append(urutanKunjunganVal).append("</b></td>");
                                htmlContent.append("<td class='success'>SUKSES (").append(jenisEp).append(")</td>");
                                htmlContent.append("<td>").append(episodeId).append("</td></tr>");
                            } else {
                                htmlContent.append("<tr><td>").append(no).append("</td>");
                                htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                htmlContent.append("<td>").append(displayEpisodeVal).append("</td>");
                                htmlContent.append("<td align='center'><b>").append(urutanKunjunganVal).append("</b></td>");
                                htmlContent.append("<td class='error'>GAGAL</td>");
                                htmlContent.append("<td>Gagal mendapatkan atau membuat EpisodeOfCare</td></tr>");
                            }
                        } catch (Exception e) {
                            System.out.println("Notifikasi : " + e);
                            htmlContent.append("<tr><td>").append(no).append("</td>");
                            htmlContent.append("<td>").append(tbObat.getValueAt(i, 2).toString()).append("</td>");
                            htmlContent.append("<td>").append(tbObat.getValueAt(i, 4).toString()).append("</td>");
                            htmlContent.append("<td>").append(tbObat.getValueAt(i, 10).toString()).append("</td>");
                            htmlContent.append("<td align='center'>-</td>");
                            htmlContent.append("<td class='error'>ERROR</td>");
                            htmlContent.append("<td>").append(e.getMessage()).append("</td></tr>");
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

    private void BtnKirimKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnKirimActionPerformed(null);
        }else{
            Valid.pindah(evt, TCari, BtnPrint);
        }
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        TCari.setText("");
        tampil();
    }

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            TCari.setText("");
            tampil();
        }else{
            Valid.pindah(evt, BtnPrint, BtnKeluar);
        }
    }

    private void ppPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(true, i, 0);
        }
    }

    private void ppBersihkanActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            tbObat.setValueAt(false, i, 0);
        }
    }

    private void ppPilihBelumDikirimActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 13).toString().equals("")) {
                tbObat.setValueAt(true, i, 0);
            }
        }
    }

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimEpisodeOfCare dialog = new SatuSehatKirimEpisodeOfCare(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    private void BtnBelumKirimActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        ppPilihBelumDikirimActionPerformed(evt);
    }

    private void BtnBelumKirimKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnBelumKirimActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnAll, BtnKirim);
        }
    }

    private void BtnPilihSiapTutupActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        int hitungSiap = 0;
        for (i = 0; i < tbObat.getRowCount(); i++) {
            String kesiapan = tbObat.getValueAt(i, 17) != null ? tbObat.getValueAt(i, 17).toString() : "";
            if (kesiapan.startsWith("SIAP TUTUP")) {
                tbObat.setValueAt(true, i, 0);
                hitungSiap++;
            } else {
                tbObat.setValueAt(false, i, 0);
            }
        }
        if (hitungSiap == 0) {
            JOptionPane.showMessageDialog(null, "Tidak ada data yang berstatus SIAP TUTUP pada tampilan tabel saat ini.");
        }
    }

    private void BtnPilihSiapTutupKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            BtnPilihSiapTutupActionPerformed(null);
        } else {
            Valid.pindah(evt, BtnTutupEpisode, BtnPrint);
        }
    }

    private void ppPilihSiapTutupActionPerformed(java.awt.event.ActionEvent evt) {
        BtnPilihSiapTutupActionPerformed(evt);
    }

    private void BtnTutupEpisodeActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        tutupEpisodeKehamilanAction();
    }

    private void BtnTutupEpisodeKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_SPACE) {
            tutupEpisodeKehamilanAction();
        } else {
            Valid.pindah(evt, BtnKirim, BtnPrint);
        }
    }

    private void ppTutupEpisodeActionPerformed(java.awt.event.ActionEvent evt) {
        if (isProcessing) return;
        tutupEpisodeKehamilanAction();
    }

    private void tutupEpisodeKehamilanAction() {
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
            JOptionPane.showMessageDialog(null, "Maaf, silakan centang atau pilih data episode yang mau ditutup..!!");
            return;
        }

        // Pengecekan keamanan: apakah ada baris terpilih yang statusnya masih MASIH AKTIF?
        int masihAktifCount = 0;
        StringBuilder daftarAktif = new StringBuilder();
        for (i = 0; i < tbObat.getRowCount(); i++) {
            if (tbObat.getValueAt(i, 0).toString().equals("true")) {
                String kesiapan = tbObat.getValueAt(i, 17) != null ? tbObat.getValueAt(i, 17).toString() : "";
                if (kesiapan.startsWith("MASIH AKTIF")) {
                    masihAktifCount++;
                    if (masihAktifCount <= 3) {
                        daftarAktif.append("- ").append(tbObat.getValueAt(i, 4).toString()).append(" (").append(kesiapan).append(")\n");
                    }
                }
            }
        }

        if (masihAktifCount > 0) {
            String msg = "PERINGATAN:\nTerdapat " + masihAktifCount + " pasien yang terdeteksi MASIH DALAM PERAWATAN AKTIF:\n" +
                         daftarAktif.toString() +
                         (masihAktifCount > 3 ? "... dan " + (masihAktifCount - 3) + " lainnya.\n" : "") +
                         "\nPasien tersebut belum memiliki catatan persalinan / masa perawatan belum tuntas.\n" +
                         "Apakah Anda yakin ingin tetap MENUTUP episode pasien-pasien ini?";
            if (JOptionPane.showConfirmDialog(null, msg, "Konfirmasi Penutupan Episode Aktif", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
                return;
            }
        } else {
            if (JOptionPane.showConfirmDialog(null, "Apakah Anda yakin ingin menutup " + jml + " episode yang dipilih (status: finished via PATCH)?", "Konfirmasi Penutupan Episode", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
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
                htmlContent.append("<h3>Hasil Penutupan EpisodeOfCare ke Satu Sehat (Metode PATCH)</h3>");
                htmlContent.append("<table><tr><td><b>No</b></td><td><b>No.Rawat</b></td><td><b>Pasien</b></td><td><b>Kode Episode</b></td><td><b>ID EpisodeOfCare</b></td><td><b>Status</b></td><td><b>Keterangan</b></td></tr>");

                int no = 0;
                for (int idx = 0; idx < tbObat.getRowCount(); idx++) {
                    if (!isDisplayable()) break;
                    if (tbObat.getValueAt(idx, 0).toString().equals("true")) {
                        final int i = idx;
                        SwingUtilities.invokeLater(() -> {
                            tbObat.scrollRectToVisible(tbObat.getCellRect(i, 0, true));
                        });
                        no++;
                        String noRawatVal = tbObat.getValueAt(i, 2).toString();
                        String noRkmMedisVal = tbObat.getValueAt(i, 3).toString();
                        String namaPasienVal = tbObat.getValueAt(i, 4).toString();
                        String ktpPasienVal = tbObat.getValueAt(i, 5).toString();
                        String kodeEpisodeVal = tbObat.getValueAt(i, 8).toString();
                        String tglMulaiVal = tbObat.getValueAt(i, 11) != null ? tbObat.getValueAt(i, 11).toString() : "";
                        String idEpisodeVal = tbObat.getValueAt(i, 13).toString();
                        String sttsRegVal = tbObat.getValueAt(i, 14) != null ? tbObat.getValueAt(i, 14).toString() : "";
                        String statusTutup = episodeHelper.getEpisodeCloseStatus(noRawatVal, noRkmMedisVal, tglMulaiVal, sttsRegVal);
                        String labelTutup = "cancelled".equals(statusTutup) ? "SUDAH DITUTUP (Cancelled)" : "SUDAH DITUTUP (Finished)";

                        try {
                            if (idEpisodeVal.isEmpty()) {
                                String idPasienVal = "";
                                if (ktpPasienVal != null && !ktpPasienVal.trim().isEmpty()) {
                                    idPasienVal = cekViaSatuSehat.tampilIDPasien(ktpPasienVal);
                                }
                                String resTutup = episodeHelper.tutupEpisodeByTipe(noRawatVal, kodeEpisodeVal, noRkmMedisVal, idPasienVal, tbObat.getValueAt(i, 1).toString(), statusTutup);
                                if (resTutup.startsWith("OK:")) {
                                    String epId = resTutup.substring(3);
                                    SwingUtilities.invokeLater(() -> {
                                        tbObat.setValueAt(epId, i, 13);
                                        tbObat.setValueAt("Selesai (Ditutup)", i, 15);
                                        tbObat.setValueAt(labelTutup, i, 17);
                                        tbObat.setValueAt(false, i, 0);
                                    });

                                    htmlContent.append("<tr><td>").append(no).append("</td>");
                                    htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                    htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                    htmlContent.append("<td>").append(kodeEpisodeVal).append("</td>");
                                    htmlContent.append("<td>").append(epId).append("</td>");
                                    htmlContent.append("<td class='success'>SUKSES</td>");
                                    htmlContent.append("<td>Berhasil menutup episode (PATCH: ").append(statusTutup).append(")</td></tr>");
                                } else {
                                    htmlContent.append("<tr><td>").append(no).append("</td>");
                                    htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                    htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                    htmlContent.append("<td>").append(kodeEpisodeVal).append("</td>");
                                    htmlContent.append("<td>-</td>");
                                    htmlContent.append("<td class='error'>GAGAL</td>");
                                    htmlContent.append("<td>").append(resTutup).append("</td></tr>");
                                }
                            } else {
                                boolean sukses = episodeHelper.patchCloseEpisodeOfCare(idEpisodeVal, noRawatVal, statusTutup);
                                if (sukses) {
                                    SwingUtilities.invokeLater(() -> {
                                        tbObat.setValueAt("Selesai (Ditutup)", i, 15);
                                        tbObat.setValueAt(labelTutup, i, 17);
                                        tbObat.setValueAt(false, i, 0);
                                    });

                                    htmlContent.append("<tr><td>").append(no).append("</td>");
                                    htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                    htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                    htmlContent.append("<td>").append(kodeEpisodeVal).append("</td>");
                                    htmlContent.append("<td>").append(idEpisodeVal).append("</td>");
                                    htmlContent.append("<td class='success'>SUKSES</td>");
                                    htmlContent.append("<td>Berhasil menutup episode (PATCH: ").append(statusTutup).append(")</td></tr>");
                                } else {
                                    htmlContent.append("<tr><td>").append(no).append("</td>");
                                    htmlContent.append("<td>").append(noRawatVal).append("</td>");
                                    htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                                    htmlContent.append("<td>").append(kodeEpisodeVal).append("</td>");
                                    htmlContent.append("<td>").append(idEpisodeVal).append("</td>");
                                    htmlContent.append("<td class='error'>GAGAL</td>");
                                    htmlContent.append("<td>Gagal mengirim PATCH penutupan ke SATUSEHAT</td></tr>");
                                }
                            }
                        } catch (Exception e) {
                            htmlContent.append("<tr><td>").append(no).append("</td>");
                            htmlContent.append("<td>").append(noRawatVal).append("</td>");
                            htmlContent.append("<td>").append(namaPasienVal).append("</td>");
                            htmlContent.append("<td>").append(kodeEpisodeVal).append("</td>");
                            htmlContent.append("<td>").append(idEpisodeVal).append("</td>");
                            htmlContent.append("<td class='error'>ERROR</td>");
                            htmlContent.append("<td>").append(e.getMessage()).append("</td></tr>");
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

    
    private widget.Button BtnAll;
    private widget.Button BtnBelumKirim;
    private widget.Button BtnCari;
    private widget.Button BtnKeluar;
    private widget.Button BtnKirim;
    private widget.Button BtnPrint;
    private widget.Button BtnPilihSiapTutup;
    private widget.Button BtnTutupEpisode;
    private widget.ComboBox CmbKesiapan;
    private widget.Tanggal DTPCari1;
    private widget.Tanggal DTPCari2;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.ScrollPane Scroll;
    private widget.ScrollPane ScrollPane1;
    private widget.TextBox TCari;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel15;
    private widget.Label jLabel16;
    private widget.Label jLabel17;
    private widget.Label jLabel7;
    private widget.Label jLabelKesiapan;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPopupMenu jPopupMenu1;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JMenuItem ppBersihkan;
    private javax.swing.JMenuItem ppPilihBelumDikirim;
    private javax.swing.JMenuItem ppPilihSemua;
    private javax.swing.JMenuItem ppPilihSiapTutup;
    private javax.swing.JMenuItem ppTutupEpisode;
    private widget.Table tbObat;
    // End of variables declaration
    
    private void tampil() {
        if (isProcessing) return;
        isProcessing = true;
        setButtons(false);
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        final String tgl1 = Valid.SetTgl(DTPCari1.getSelectedItem() + "");
        final String tgl2 = Valid.SetTgl(DTPCari2.getSelectedItem() + "");
        final String keyword = TCari.getText();
        final String filterKesiapan = (CmbKesiapan != null && CmbKesiapan.getSelectedItem() != null) ? CmbKesiapan.getSelectedItem().toString() : "Semua";

        new Thread(() -> {
            java.util.List<Object[]> rowsData = new java.util.ArrayList<>();
            PreparedStatement psTampil = null;
            ResultSet rsTampil = null;
            try {
                Connection conn = getConnection();

                // 1. Query utama bersih tanpa correlated subquery pasien_mati/kamar_inap per baris
                String sql =
                    "select reg_periksa.tgl_registrasi,reg_periksa.jam_reg,reg_periksa.no_rawat,reg_periksa.no_rkm_medis,"+
                    "pasien.nm_pasien,pasien.no_ktp as ktp_pasien,pegawai.no_ktp as ktp_dokter,pegawai.nama as nm_dokter,"+
                    "ref.kode as kode_episode,ref.system_url,ref.display as display_episode,"+
                    "ifnull(substring(satu_sehat_episodeofcare.tanggal,1,10), DATE_FORMAT(reg_periksa.tgl_registrasi,'%Y-%m-%d')) as tgl_mulai,"+
                    "ifnull(satu_sehat_condition.id_condition,'') as id_condition,"+
                    "ifnull(satu_sehat_episodeofcare.id_episodeofcare,'') as id_episodeofcare,"+
                    "reg_periksa.stts as stts_reg "+
                    "from reg_periksa "+
                    "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                    "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter "+
                    "inner join diagnosa_pasien on diagnosa_pasien.no_rawat=reg_periksa.no_rawat "+
                    "inner join satu_sehat_mapping_diagnosa_episode map on map.kd_penyakit=diagnosa_pasien.kd_penyakit "+
                    "inner join satu_sehat_ref_episodeofcare_type ref on map.kode_episode=ref.kode "+
                    "inner join satu_sehat_condition on satu_sehat_condition.no_rawat=diagnosa_pasien.no_rawat "+
                    "and satu_sehat_condition.kd_penyakit=diagnosa_pasien.kd_penyakit "+
                    "left join satu_sehat_episodeofcare on satu_sehat_episodeofcare.no_rawat=reg_periksa.no_rawat "+
                    "and satu_sehat_episodeofcare.tipe=ref.kode "+
                    "where reg_periksa.tgl_registrasi between ? and ? "+
                    (keyword.equals("")?"":"and (reg_periksa.no_rawat like ? or reg_periksa.no_rkm_medis like ? or "+
                    "pasien.nm_pasien like ? or pasien.no_ktp like ? or ref.kode like ? or ref.display like ?)")+
                    " group by reg_periksa.no_rawat,ref.kode "+
                    " order by reg_periksa.tgl_registrasi,ref.kode";

                psTampil = conn.prepareStatement(sql);
                psTampil.setString(1, tgl1);
                psTampil.setString(2, tgl2);
                if (!keyword.equals("")) {
                    psTampil.setString(3, "%" + keyword + "%");
                    psTampil.setString(4, "%" + keyword + "%");
                    psTampil.setString(5, "%" + keyword + "%");
                    psTampil.setString(6, "%" + keyword + "%");
                    psTampil.setString(7, "%" + keyword + "%");
                    psTampil.setString(8, "%" + keyword + "%");
                }
                rsTampil = psTampil.executeQuery();

                java.util.List<String[]> rawRows = new java.util.ArrayList<>();
                java.util.Set<String> allNoRm = new java.util.HashSet<>();
                java.util.Set<String> rmWithEmptyEp = new java.util.HashSet<>();
                String minBoundDate = tgl1;
                String maxBoundDate = tgl2;

                while (rsTampil.next()) {
                    String tglReg = rsTampil.getString("tgl_registrasi");
                    String jamReg = rsTampil.getString("jam_reg");
                    String noRawat = rsTampil.getString("no_rawat");
                    String noRm = rsTampil.getString("no_rkm_medis");
                    String tglMulai = rsTampil.getString("tgl_mulai");
                    String idEp = rsTampil.getString("id_episodeofcare");
                    if (idEp == null) idEp = "";

                    rawRows.add(new String[]{
                        tglReg,
                        jamReg == null ? "" : jamReg,
                        noRawat,
                        noRm,
                        rsTampil.getString("nm_pasien"),
                        rsTampil.getString("ktp_pasien"),
                        rsTampil.getString("ktp_dokter"),
                        rsTampil.getString("nm_dokter"),
                        rsTampil.getString("kode_episode"),
                        rsTampil.getString("system_url"),
                        rsTampil.getString("display_episode"),
                        tglMulai,
                        rsTampil.getString("id_condition"),
                        idEp,
                        rsTampil.getString("stts_reg")
                    });

                    if (noRm != null && !noRm.isEmpty()) {
                        allNoRm.add(noRm);
                        if (idEp.isEmpty()) {
                            rmWithEmptyEp.add(noRm);
                        }
                    }
                    if (tglMulai != null && tglMulai.length() >= 10) {
                        String m10 = tglMulai.substring(0, 10);
                        if (m10.compareTo(minBoundDate) < 0) minBoundDate = m10;
                    }
                    if (tglReg != null && tglReg.length() >= 10) {
                        String r10 = tglReg.substring(0, 10);
                        if (r10.compareTo(minBoundDate) < 0) minBoundDate = r10;
                        if (r10.compareTo(maxBoundDate) > 0) maxBoundDate = r10;
                    }
                }

                if (!rawRows.isEmpty()) {
                    // 2. Pre-fetch massal semua data klinis, log tutup/cancel, dan riwayat kunjungan dalam ~8-10 query
                    SatuSehatEpisodeOfCareHelper.BatchContext ctx = episodeHelper.createBatchContext(conn);
                    ctx.loadClosedLogs();
                    minBoundDate = ctx.loadLatestLocalEpisodesAndExpandMinDate(rmWithEmptyEp, minBoundDate);
                    ctx.loadClinicalData(allNoRm, minBoundDate, maxBoundDate);

                    java.util.List<String[]> pendingLinks = new java.util.ArrayList<>();
                    java.util.Map<String, String[]> activeEpisodeCache = new java.util.HashMap<>();

                    for (String[] r : rawRows) {
                        String tglRegistrasi = r[0];
                        String jamReg = r[1];
                        String noRawat = r[2];
                        String noRkmMedis = r[3];
                        String kodeEpisode = r[8];
                        String tglMulai = r[11];
                        String idEpisodeOfCare = r[13];
                        String sttsReg = r[14];
                        String jenisEpisode = "Memulai (Baru)";

                        if (idEpisodeOfCare.isEmpty()) {
                            String cacheKey = noRkmMedis + "#" + kodeEpisode;
                            String[] activeEp;
                            if (activeEpisodeCache.containsKey(cacheKey)) {
                                activeEp = activeEpisodeCache.get(cacheKey);
                            } else {
                                activeEp = ctx.findActiveLocal(noRkmMedis, kodeEpisode, tglRegistrasi);
                                activeEpisodeCache.put(cacheKey, activeEp);
                            }

                            if (activeEp != null) {
                                idEpisodeOfCare = activeEp[0];
                                tglMulai = activeEp[1];
                                jenisEpisode = "Melanjutkan";
                                pendingLinks.add(new String[]{ noRawat, kodeEpisode, tglMulai, idEpisodeOfCare });
                                ctx.markLinkedVisit(noRawat, kodeEpisode);
                            }
                        } else if (!tglMulai.equals(tglRegistrasi)) {
                            jenisEpisode = "Melanjutkan";
                        }

                        int urutanAngka = ctx.hitungUrutanKunjunganAngka(noRawat, kodeEpisode, noRkmMedis, tglMulai, tglRegistrasi, jamReg);
                        String urutanKunjungan = episodeHelper.formatUrutanKunjunganTeks(kodeEpisode, urutanAngka);
                        String kesiapanEpisode = ctx.cekKesiapanTutupEpisode(
                            noRawat, kodeEpisode, noRkmMedis, tglRegistrasi, idEpisodeOfCare, tglMulai, sttsReg, urutanAngka
                        );

                        if (filterKesiapan.startsWith("Siap Ditutup") && !kesiapanEpisode.startsWith("SIAP TUTUP")) {
                            continue;
                        } else if (filterKesiapan.startsWith("Masih Aktif") && !kesiapanEpisode.startsWith("MASIH AKTIF")) {
                            continue;
                        } else if (filterKesiapan.startsWith("Sudah Ditutup") && !kesiapanEpisode.startsWith("SUDAH DITUTUP")) {
                            continue;
                        } else if (filterKesiapan.startsWith("Belum Dikirim") && !idEpisodeOfCare.isEmpty()) {
                            continue;
                        }

                        if (kesiapanEpisode.startsWith("SUDAH DITUTUP")) {
                            jenisEpisode = "Selesai (Ditutup)";
                        }

                        String statusRegDisplay = ctx.resolveStatusReg(noRawat, noRkmMedis, tglRegistrasi, sttsReg);

                        rowsData.add(new Object[]{
                            false,
                            tglRegistrasi + " " + jamReg,
                            noRawat,
                            noRkmMedis,
                            r[4],
                            r[5],
                            r[6],
                            r[7],
                            kodeEpisode,
                            r[9],
                            r[10],
                            tglMulai,
                            r[12],
                            idEpisodeOfCare,
                            statusRegDisplay,
                            jenisEpisode,
                            urutanKunjungan,
                            kesiapanEpisode
                        });
                    }

                    // 3. Batch simpan auto-link episode lokal agar tidak melakukan N+1 insert per baris
                    if (!pendingLinks.isEmpty()) {
                        try (PreparedStatement psSave = conn.prepareStatement(
                            "insert ignore into satu_sehat_episodeofcare (no_rawat, tipe, tanggal, id_episodeofcare) values (?, ?, ?, ?)"
                        )) {
                            for (String[] linkRow : pendingLinks) {
                                psSave.setString(1, linkRow[0]);
                                psSave.setString(2, linkRow[1]);
                                psSave.setString(3, linkRow[2]);
                                psSave.setString(4, linkRow[3]);
                                psSave.addBatch();
                            }
                            psSave.executeBatch();
                        } catch (Exception e) {
                            System.out.println("Error batch save auto-link EpisodeOfCare: " + e);
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("Notifikasi tampil EpisodeOfCare: " + e);
            } finally {
                if (rsTampil != null) { try { rsTampil.close(); } catch (Exception ignored) {} }
                if (psTampil != null) { try { psTampil.close(); } catch (Exception ignored) {} }

                final java.util.List<Object[]> finalRows = rowsData;
                SwingUtilities.invokeLater(() -> {
                    Valid.tabelKosong(tabMode);
                    for (Object[] row : finalRows) {
                        tabMode.addRow(row);
                    }
                    LCount.setText("" + tabMode.getRowCount());
                    isProcessing = false;
                    setButtons(true);
                    setCursor(Cursor.getDefaultCursor());
                });
            }
        }).start();
    }

    public void isCek(){
        BtnKirim.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnTutupEpisode.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnPilihSiapTutup.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_careplan());
    }
    
    public JTable getTable(){
        return tbObat;
    }
}
