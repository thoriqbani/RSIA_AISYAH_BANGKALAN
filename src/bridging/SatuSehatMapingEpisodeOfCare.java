/*
  Mapping Episode Of Care untuk Satu Sehat
  By Khanza HMS
 */

package bridging;
import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import fungsi.akses;
import laporan.DlgCariPenyakit;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/**
 *
 * @author khikiit
 */
public final class SatuSehatMapingEpisodeOfCare extends javax.swing.JDialog {
    private final DefaultTableModel tabMode,tabMode2;
    private sekuel Sequel=new sekuel();
    private validasi Valid=new validasi();
    private Connection koneksi=koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private int i=0;
    private DlgCariPenyakit penyakit=new DlgCariPenyakit(null,false);
    private StringBuilder htmlContent;

    /** Creates new form SatuSehatMapingEpisodeOfCare
     * @param parent
     * @param modal */
    public SatuSehatMapingEpisodeOfCare(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(8,1);
        setSize(910,674);
        
        // Window listener untuk form pilih penyakit
        penyakit.addWindowListener(new WindowListener() {
            @Override
            public void windowOpened(WindowEvent e) {}
            @Override
            public void windowClosing(WindowEvent e) {}
            @Override
            public void windowClosed(WindowEvent e) {
                if(penyakit.getTable().getSelectedRow()!= -1){
                    // Kolom 0 = Kode Penyakit, Kolom 1 = Nama Penyakit
                    KodePenyakit.setText(penyakit.getTable().getValueAt(penyakit.getTable().getSelectedRow(),0).toString());
                    NamaPenyakit.setText(penyakit.getTable().getValueAt(penyakit.getTable().getSelectedRow(),1).toString());
                }
                KodeEpisode.requestFocus();
            }
            @Override
            public void windowIconified(WindowEvent e) {}
            @Override
            public void windowDeiconified(WindowEvent e) {}
            @Override
            public void windowActivated(WindowEvent e) {}
            @Override
            public void windowDeactivated(WindowEvent e) {}
        });
        
        penyakit.getTable().addKeyListener(new KeyListener() {
            @Override
            public void keyTyped(KeyEvent e) {}
            @Override
            public void keyPressed(KeyEvent e) {
                if(e.getKeyCode()==KeyEvent.VK_SPACE){
                    penyakit.dispose();
                }
            }
            @Override
            public void keyReleased(KeyEvent e) {}
        });

        // Tabel Mapping Diagnosa ke Episode
        tabMode=new DefaultTableModel(null,new Object[]{
                "Kode ICD-10","Nama Penyakit","Kode Episode","System URL","Display Episode"
            }){
             @Override public boolean isCellEditable(int rowIndex, int colIndex){return false;}
        };
        tbDiagnosa.setModel(tabMode);

        tbDiagnosa.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbDiagnosa.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 5; i++) {
            TableColumn column = tbDiagnosa.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(80);
            }else if(i==1){
                column.setPreferredWidth(200);
            }else if(i==2){
                column.setPreferredWidth(80);
            }else if(i==3){
                column.setPreferredWidth(280);
            }else if(i==4){
                column.setPreferredWidth(200);
            }
        }
        tbDiagnosa.setDefaultRenderer(Object.class, new WarnaTable());

        // Tabel Referensi Tipe Episode
        tabMode2=new DefaultTableModel(null,new Object[]{
                "Kode","System URL","Display","Keterangan"
            }){
             @Override public boolean isCellEditable(int rowIndex, int colIndex){return false;}
        };
        tbRefEpisode.setModel(tabMode2);

        tbRefEpisode.setPreferredScrollableViewportSize(new Dimension(500,500));
        tbRefEpisode.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (i = 0; i < 4; i++) {
            TableColumn column = tbRefEpisode.getColumnModel().getColumn(i);
            if(i==0){
                column.setPreferredWidth(80);
            }else if(i==1){
                column.setPreferredWidth(280);
            }else if(i==2){
                column.setPreferredWidth(200);
            }else if(i==3){
                column.setPreferredWidth(200);
            }
        }
        tbRefEpisode.setDefaultRenderer(Object.class, new WarnaTable());

        KodePenyakit.setDocument(new batasInput((byte)10).getKata(KodePenyakit));
        KodeEpisode.setDocument(new batasInput((byte)10).getKata(KodeEpisode));
        SystemURL.setDocument(new batasInput((byte)200).getKata(SystemURL));
        DisplayEpisode.setDocument(new batasInput((byte)100).getKata(DisplayEpisode));
        TCari.setDocument(new batasInput((byte)100).getKata(TCari));

        if(koneksiDB.CARICEPAT().equals("aktif")){
            TCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
                @Override
                public void insertUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampilMapping();
                    }
                }
                @Override
                public void removeUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampilMapping();
                    }
                }
                @Override
                public void changedUpdate(DocumentEvent e) {
                    if(TCari.getText().length()>2){
                        tampilMapping();
                    }
                }
            });
        }

        ChkInput.setSelected(false);
        isForm();
        
        // Setup HTML Editor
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

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        NamaPenyakit = new widget.TextBox();
        Keterangan = new widget.TextBox();
        LoadHTML = new widget.editorpane();
        internalFrame1 = new widget.InternalFrame();
        TabRawat = new javax.swing.JTabbedPane();
        panelMapping = new javax.swing.JPanel();
        Scroll = new widget.ScrollPane();
        tbDiagnosa = new widget.Table();
        panelRef = new javax.swing.JPanel();
        Scroll2 = new widget.ScrollPane();
        tbRefEpisode = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        BtnSimpan = new widget.Button();
        BtnBatal = new widget.Button();
        BtnHapus = new widget.Button();
        BtnEdit = new widget.Button();
        BtnPrint = new widget.Button();
        BtnAll = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel7 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        LCount = new widget.Label();
        PanelInput = new javax.swing.JPanel();
        ChkInput = new widget.CekBox();
        FormInput = new widget.PanelBiasa();
        jLabel4 = new widget.Label();
        KodePenyakit = new widget.TextBox();
        btnPenyakit = new widget.Button();
        jLabel5 = new widget.Label();
        KodeEpisode = new widget.TextBox();
        btnEpisode = new widget.Button();
        jLabel6 = new widget.Label();
        SystemURL = new widget.TextBox();
        jLabel8 = new widget.Label();
        DisplayEpisode = new widget.TextBox();
        jLabel9 = new widget.Label();

        NamaPenyakit.setEditable(false);
        NamaPenyakit.setName("NamaPenyakit");

        Keterangan.setEditable(false);
        Keterangan.setName("Keterangan");

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Mapping Episode Of Care Satu Sehat ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        TabRawat.setBackground(new java.awt.Color(250, 255, 245));
        TabRawat.setForeground(new java.awt.Color(50, 50, 50));
        TabRawat.setFont(new java.awt.Font("Tahoma", 0, 11));
        TabRawat.setName("TabRawat");

        panelMapping.setLayout(new java.awt.BorderLayout());

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbDiagnosa.setToolTipText("Silahkan klik untuk memilih data yang mau diedit");
        tbDiagnosa.setName("tbDiagnosa");
        tbDiagnosa.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tbDiagnosaMouseClicked(evt);
            }
        });
        tbDiagnosa.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                tbDiagnosaKeyPressed(evt);
            }
        });
        Scroll.setViewportView(tbDiagnosa);

        panelMapping.add(Scroll, java.awt.BorderLayout.CENTER);

        TabRawat.addTab("Mapping Diagnosa → Episode", panelMapping);

        panelRef.setLayout(new java.awt.BorderLayout());

        Scroll2.setName("Scroll2");
        Scroll2.setOpaque(true);

        tbRefEpisode.setToolTipText("Silahkan klik untuk memilih data");
        tbRefEpisode.setName("tbRefEpisode");
        tbRefEpisode.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tbRefEpisodeMouseClicked(evt);
            }
        });
        Scroll2.setViewportView(tbRefEpisode);

        panelRef.add(Scroll2, java.awt.BorderLayout.CENTER);

        TabRawat.addTab("Referensi Tipe Episode", panelRef);

        internalFrame1.add(TabRawat, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setOpaque(false);
        jPanel3.setPreferredSize(new java.awt.Dimension(44, 100));
        jPanel3.setLayout(new java.awt.BorderLayout(1, 1));

        panelGlass8.setName("panelGlass8");
        panelGlass8.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass8.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        BtnSimpan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/save-16x16.png")));
        BtnSimpan.setMnemonic('S');
        BtnSimpan.setText("Simpan");
        BtnSimpan.setToolTipText("Alt+S");
        BtnSimpan.setName("BtnSimpan");
        BtnSimpan.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnSimpan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnSimpanActionPerformed(evt);
            }
        });
        BtnSimpan.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnSimpanKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnSimpan);

        BtnBatal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Cancel-2-16x16.png")));
        BtnBatal.setMnemonic('B');
        BtnBatal.setText("Batal");
        BtnBatal.setToolTipText("Alt+B");
        BtnBatal.setName("BtnBatal");
        BtnBatal.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnBatal.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnBatalActionPerformed(evt);
            }
        });
        BtnBatal.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnBatalKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnBatal);

        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setMnemonic('H');
        BtnHapus.setText("Hapus");
        BtnHapus.setToolTipText("Alt+H");
        BtnHapus.setName("BtnHapus");
        BtnHapus.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnHapus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnHapusActionPerformed(evt);
            }
        });
        BtnHapus.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnHapusKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnHapus);

        BtnEdit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/inventaris.png")));
        BtnEdit.setMnemonic('E');
        BtnEdit.setText("Edit");
        BtnEdit.setToolTipText("Alt+E");
        BtnEdit.setName("BtnEdit");
        BtnEdit.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnEdit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnEditActionPerformed(evt);
            }
        });
        BtnEdit.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnEditKeyPressed(evt);
            }
        });
        panelGlass8.add(BtnEdit);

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
        BtnPrint.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                BtnPrintKeyPressed(evt);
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

        jPanel3.add(panelGlass8, java.awt.BorderLayout.CENTER);

        panelGlass9.setName("panelGlass9");
        panelGlass9.setPreferredSize(new java.awt.Dimension(44, 44));
        panelGlass9.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        jLabel7.setText("Pencarian :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new java.awt.Dimension(65, 23));
        panelGlass9.add(jLabel7);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(300, 23));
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

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(LCount);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_END);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        PanelInput.setName("PanelInput");
        PanelInput.setOpaque(false);
        PanelInput.setPreferredSize(new java.awt.Dimension(100, 105));
        PanelInput.setLayout(new java.awt.BorderLayout(1, 1));

        ChkInput.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setMnemonic('I');
        ChkInput.setText(".: Input Mapping");
        ChkInput.setToolTipText("Alt+I");
        ChkInput.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ChkInput.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        ChkInput.setIconTextGap(0);
        ChkInput.setName("ChkInput");
        ChkInput.setPreferredSize(new java.awt.Dimension(192, 20));
        ChkInput.setRolloverIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setSelectedIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/145.png")));
        ChkInput.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ChkInputActionPerformed(evt);
            }
        });
        PanelInput.add(ChkInput, java.awt.BorderLayout.PAGE_END);

        FormInput.setName("FormInput");
        FormInput.setPreferredSize(new java.awt.Dimension(100, 74));
        FormInput.setLayout(null);

        jLabel4.setText("Kode ICD-10 :");
        jLabel4.setName("jLabel4");
        FormInput.add(jLabel4);
        jLabel4.setBounds(0, 10, 90, 23);

        KodePenyakit.setName("KodePenyakit");
        KodePenyakit.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                KodePenyakitKeyPressed(evt);
            }
        });
        FormInput.add(KodePenyakit);
        KodePenyakit.setBounds(94, 10, 80, 23);

        btnPenyakit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        btnPenyakit.setMnemonic('1');
        btnPenyakit.setToolTipText("Alt+1");
        btnPenyakit.setName("btnPenyakit");
        btnPenyakit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPenyakitActionPerformed(evt);
            }
        });
        FormInput.add(btnPenyakit);
        btnPenyakit.setBounds(176, 10, 28, 23);

        jLabel9.setText("Nama :");
        jLabel9.setName("jLabel9");
        FormInput.add(jLabel9);
        jLabel9.setBounds(210, 10, 40, 23);

        NamaPenyakit.setEditable(false);
        NamaPenyakit.setName("NamaPenyakit");
        FormInput.add(NamaPenyakit);
        NamaPenyakit.setBounds(254, 10, 180, 23);

        jLabel5.setText("Kode Episode :");
        jLabel5.setName("jLabel5");
        FormInput.add(jLabel5);
        jLabel5.setBounds(0, 40, 90, 23);

        KodeEpisode.setName("KodeEpisode");
        KodeEpisode.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                KodeEpisodeKeyPressed(evt);
            }
        });
        FormInput.add(KodeEpisode);
        KodeEpisode.setBounds(94, 40, 80, 23);

        btnEpisode.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        btnEpisode.setMnemonic('2');
        btnEpisode.setToolTipText("Alt+2");
        btnEpisode.setName("btnEpisode");
        btnEpisode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEpisodeActionPerformed(evt);
            }
        });
        FormInput.add(btnEpisode);
        btnEpisode.setBounds(176, 40, 28, 23);

        jLabel6.setText("System URL :");
        jLabel6.setName("jLabel6");
        FormInput.add(jLabel6);
        jLabel6.setBounds(210, 40, 75, 23);

        SystemURL.setEditable(false);
        SystemURL.setName("SystemURL");
        FormInput.add(SystemURL);
        SystemURL.setBounds(289, 40, 300, 23);

        jLabel8.setText("Display :");
        jLabel8.setName("jLabel8");
        FormInput.add(jLabel8);
        jLabel8.setBounds(595, 40, 55, 23);

        DisplayEpisode.setEditable(false);
        DisplayEpisode.setName("DisplayEpisode");
        FormInput.add(DisplayEpisode);
        DisplayEpisode.setBounds(654, 40, 200, 23);

        PanelInput.add(FormInput, java.awt.BorderLayout.CENTER);

        internalFrame1.add(PanelInput, java.awt.BorderLayout.PAGE_START);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>

    private void BtnSimpanActionPerformed(java.awt.event.ActionEvent evt) {
        if(KodePenyakit.getText().trim().equals("")){
            Valid.textKosong(KodePenyakit,"Kode ICD-10");
        }else if(KodeEpisode.getText().trim().equals("")){
            Valid.textKosong(KodeEpisode,"Kode Episode");
        }else{
            if(Sequel.menyimpantf("satu_sehat_mapping_diagnosa_episode","?,?","Mapping",2,new String[]{
                KodePenyakit.getText(),KodeEpisode.getText()
            })==true){
                tampilMapping();
                emptTeks();
            }
        }
    }

    private void BtnSimpanKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnSimpanActionPerformed(null);
        }else{
            Valid.pindah(evt, DisplayEpisode, BtnBatal);
        }
    }

    private void BtnBatalActionPerformed(java.awt.event.ActionEvent evt) {
        emptTeks();
    }

    private void BtnBatalKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            emptTeks();
        }else{
            Valid.pindah(evt, BtnSimpan, BtnHapus);
        }
    }

    private void BtnHapusActionPerformed(java.awt.event.ActionEvent evt) {
        if(tbDiagnosa.getSelectedRow()>-1){
            if(Sequel.queryu2tf("delete from satu_sehat_mapping_diagnosa_episode where kd_penyakit=?",1,new String[]{
                tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),0).toString()
            })==true){
                tampilMapping();
                emptTeks();
            }
        }
    }

    private void BtnHapusKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnHapusActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnBatal, BtnEdit);
        }
    }

    private void BtnEditActionPerformed(java.awt.event.ActionEvent evt) {
        if(KodePenyakit.getText().trim().equals("")){
            Valid.textKosong(KodePenyakit,"Kode ICD-10");
        }else if(KodeEpisode.getText().trim().equals("")){
            Valid.textKosong(KodeEpisode,"Kode Episode");
        }else{
            if(tbDiagnosa.getSelectedRow()>-1){
                if(Sequel.queryu2tf("update satu_sehat_mapping_diagnosa_episode set kd_penyakit=?,kode_episode=? where kd_penyakit=?",3,new String[]{
                    KodePenyakit.getText(),KodeEpisode.getText(),
                    tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),0).toString()
                })==true){
                    tampilMapping();
                    emptTeks();
                }
            }
        }
    }

    private void BtnEditKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnEditActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnHapus, BtnPrint);
        }
    }

    private void BtnPrintActionPerformed(java.awt.event.ActionEvent evt) {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try{
            htmlContent = new StringBuilder();
            htmlContent.append(                             
                "<tr class='isi'>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='80'><b>Kode ICD-10</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='200'><b>Nama Penyakit</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='80'><b>Kode Episode</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='250'><b>System URL</b></td>"+
                    "<td valign='middle' bgcolor='#FFFAFA' align='center' width='150'><b>Display Episode</b></td>"+
                "</tr>"
            );
            for (i = 0; i < tabMode.getRowCount(); i++) {
                htmlContent.append(
                    "<tr class='isi'>"+
                        "<td valign='top'>"+tbDiagnosa.getValueAt(i,0).toString()+"</td>"+
                        "<td valign='top'>"+tbDiagnosa.getValueAt(i,1).toString()+"</td>"+
                        "<td valign='top'>"+tbDiagnosa.getValueAt(i,2).toString()+"</td>"+
                        "<td valign='top'>"+tbDiagnosa.getValueAt(i,3).toString()+"</td>"+
                        "<td valign='top'>"+tbDiagnosa.getValueAt(i,4).toString()+"</td>"+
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

            File f = new File("DataMappingEpisodeOfCare.html");            
            BufferedWriter bw = new BufferedWriter(new FileWriter(f));            
            bw.write(LoadHTML.getText().replaceAll("<head>","<head>"+
                        "<link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"+
                        "<table width='100%' border='0' align='center' cellpadding='3px' cellspacing='0' class='tbl_form'>"+
                            "<tr class='isi2'>"+
                                "<td valign='top' align='center'>"+
                                    "<font size='4' face='Tahoma'>"+akses.getnamars()+"</font><br>"+
                                    akses.getalamatrs()+", "+akses.getkabupatenrs()+", "+akses.getpropinsirs()+"<br>"+
                                    akses.getkontakrs()+", E-mail : "+akses.getemailrs()+"<br><br>"+
                                    "<font size='2' face='Tahoma'>DATA MAPPING EPISODE OF CARE SATU SEHAT<br><br></font>"+        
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

    private void BtnPrintKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnPrintActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnEdit, BtnAll);
        }
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        tampilMapping();
        tampilRefEpisode();
    }

    private void BtnAllKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnAllActionPerformed(null);
        }else{
            Valid.pindah(evt, BtnPrint, BtnKeluar);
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

    private void TCariKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_ENTER){
            BtnCariActionPerformed(null);
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_DOWN){
            BtnCari.requestFocus();
        }else if(evt.getKeyCode()==KeyEvent.VK_PAGE_UP){
            BtnKeluar.requestFocus();
        }
    }

    private void BtnCariActionPerformed(java.awt.event.ActionEvent evt) {
        tampilMapping();
    }

    private void BtnCariKeyPressed(java.awt.event.KeyEvent evt) {
        if(evt.getKeyCode()==KeyEvent.VK_SPACE){
            BtnCariActionPerformed(null);
        }else{
            Valid.pindah(evt, TCari, BtnAll);
        }
    }

    private void tbDiagnosaMouseClicked(java.awt.event.MouseEvent evt) {
        if(tabMode.getRowCount()!=0){
            getData();
        }
    }

    private void tbDiagnosaKeyPressed(java.awt.event.KeyEvent evt) {
        if(tabMode.getRowCount()!=0){
            if((evt.getKeyCode()==KeyEvent.VK_ENTER)||(evt.getKeyCode()==KeyEvent.VK_UP)||(evt.getKeyCode()==KeyEvent.VK_DOWN)){
                getData();
            }
        }
    }

    private void tbRefEpisodeMouseClicked(java.awt.event.MouseEvent evt) {
        if(tabMode2.getRowCount()!=0){
            if(tbRefEpisode.getSelectedRow()!=-1){
                KodeEpisode.setText(tbRefEpisode.getValueAt(tbRefEpisode.getSelectedRow(),0).toString());
                SystemURL.setText(tbRefEpisode.getValueAt(tbRefEpisode.getSelectedRow(),1).toString());
                DisplayEpisode.setText(tbRefEpisode.getValueAt(tbRefEpisode.getSelectedRow(),2).toString());
            }
        }
    }

    private void ChkInputActionPerformed(java.awt.event.ActionEvent evt) {
        isForm();
    }

    private void KodePenyakitKeyPressed(java.awt.event.KeyEvent evt) {
        Valid.pindah(evt, BtnCari, KodeEpisode);
    }

    private void KodeEpisodeKeyPressed(java.awt.event.KeyEvent evt) {
        Valid.pindah(evt, KodePenyakit, BtnSimpan);
    }

    private void btnPenyakitActionPerformed(java.awt.event.ActionEvent evt) {
        // Pilih penyakit dari master ICD-10 Khanza HMS
        akses.setform("SatuSehatMapingEpisodeOfCare");
        penyakit.emptTeks();
        penyakit.isCek();
        penyakit.setSize(internalFrame1.getWidth()-20,internalFrame1.getHeight()-20);
        penyakit.setLocationRelativeTo(internalFrame1);
        penyakit.setVisible(true);
    }

    private void btnEpisodeActionPerformed(java.awt.event.ActionEvent evt) {
        // Pilih episode dari tab referensi
        TabRawat.setSelectedIndex(1);
        tampilRefEpisode();
    }

    /**
    * @param args the command line arguments
    */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatMapingEpisodeOfCare dialog = new SatuSehatMapingEpisodeOfCare(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    // Variables declaration - do not modify
    private widget.Button BtnAll;
    private widget.Button BtnBatal;
    private widget.Button BtnCari;
    private widget.Button BtnEdit;
    private widget.Button BtnHapus;
    private widget.Button BtnKeluar;
    private widget.Button BtnPrint;
    private widget.Button BtnSimpan;
    private widget.CekBox ChkInput;
    private widget.TextBox DisplayEpisode;
    private widget.PanelBiasa FormInput;
    private widget.TextBox Keterangan;
    private widget.TextBox KodeEpisode;
    private widget.TextBox KodePenyakit;
    private widget.Label LCount;
    private widget.editorpane LoadHTML;
    private widget.TextBox NamaPenyakit;
    private javax.swing.JPanel PanelInput;
    private widget.ScrollPane Scroll;
    private widget.ScrollPane Scroll2;
    private widget.TextBox SystemURL;
    private javax.swing.JTabbedPane TabRawat;
    private widget.TextBox TCari;
    private widget.Button btnEpisode;
    private widget.Button btnPenyakit;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel4;
    private widget.Label jLabel5;
    private widget.Label jLabel6;
    private widget.Label jLabel7;
    private widget.Label jLabel8;
    private widget.Label jLabel9;
    private javax.swing.JPanel jPanel3;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private javax.swing.JPanel panelMapping;
    private javax.swing.JPanel panelRef;
    private widget.Table tbDiagnosa;
    private widget.Table tbRefEpisode;
    // End of variables declaration

    private void tampilMapping() {
        Valid.tabelKosong(tabMode);
        try{
           ps=koneksi.prepareStatement(
                   "select map.kd_penyakit,p.nm_penyakit,ref.kode,ref.system_url,ref.display "+
                   "from satu_sehat_mapping_diagnosa_episode map "+
                   "inner join penyakit p on map.kd_penyakit=p.kd_penyakit "+
                   "inner join satu_sehat_ref_episodeofcare_type ref on map.kode_episode=ref.kode "+
                   (TCari.getText().equals("")?"":"where map.kd_penyakit like ? or p.nm_penyakit like ? or ref.kode like ? or ref.display like ? ")+
                   "order by map.kd_penyakit");
            try {
                if(!TCari.getText().equals("")){
                    ps.setString(1,"%"+TCari.getText()+"%");
                    ps.setString(2,"%"+TCari.getText()+"%");
                    ps.setString(3,"%"+TCari.getText()+"%");
                    ps.setString(4,"%"+TCari.getText()+"%");
                }
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode.addRow(new Object[]{
                        rs.getString("kd_penyakit"),rs.getString("nm_penyakit"),rs.getString("kode"),
                        rs.getString("system_url"),rs.getString("display")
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

    private void tampilRefEpisode() {
        Valid.tabelKosong(tabMode2);
        try{
           ps=koneksi.prepareStatement(
                   "select kode,system_url,display,keterangan from satu_sehat_ref_episodeofcare_type order by kode");
            try {
                rs=ps.executeQuery();
                while(rs.next()){
                    tabMode2.addRow(new Object[]{
                        rs.getString("kode"),rs.getString("system_url"),rs.getString("display"),rs.getString("keterangan")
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
    }

    public void emptTeks() {
        KodePenyakit.setText("");
        NamaPenyakit.setText("");
        KodeEpisode.setText("");
        SystemURL.setText("");
        DisplayEpisode.setText("");
        ChkInput.setSelected(true);
        isForm();
        KodePenyakit.requestFocus();
    }

    private void getData() {
       if(tbDiagnosa.getSelectedRow()!= -1){
           KodePenyakit.setText(tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),0).toString());
           NamaPenyakit.setText(tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),1).toString());
           KodeEpisode.setText(tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),2).toString());
           SystemURL.setText(tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),3).toString());
           DisplayEpisode.setText(tbDiagnosa.getValueAt(tbDiagnosa.getSelectedRow(),4).toString());
        }
    }

    public void isCek(){
        BtnSimpan.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnHapus.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnEdit.setEnabled(akses.getsatu_sehat_kirim_careplan());
        BtnPrint.setEnabled(akses.getsatu_sehat_kirim_careplan());
    }

    public JTable getTable(){
        return tbDiagnosa;
    }

    private void isForm() {
        if (ChkInput.isSelected() == true) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(WIDTH, 94));
            FormInput.setVisible(true);
            ChkInput.setVisible(true);
        } else if (ChkInput.isSelected() == false) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(WIDTH, 20));
            FormInput.setVisible(false);
            ChkInput.setVisible(true);
        }
    }
    
    public JTable getTableRef(){
        return tbRefEpisode;
    }
}
