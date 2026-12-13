package bridging;

import fungsi.WarnaTable;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.JTable;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import keuangan.DlgJnsPerawatanRalan;
import keuangan.DlgJnsPerawatanRanap;

/**
 * Form Mapping Tindakan SIMRS KHANZA ke KPTL (Kode Prosedur Tindakan Layanan)
 * SatuSehat
 * Supporting Both Rawat Jalan (jns_perawatan) & Rawat Inap (jns_perawatan_inap)
 * 
 * @author RSIA Esto Ebhu
 */
public final class SatuSehatMapingTindakan extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private sekuel Sequel = new sekuel();
    private validasi Valid = new validasi();
    private Connection koneksi = koneksiDB.condb();
    private PreparedStatement ps;
    private ResultSet rs;
    private SatuSehatCariKPTL kptl = new SatuSehatCariKPTL(null, false);
    private DlgJnsPerawatanRalan tindakanRalan = new DlgJnsPerawatanRalan(null, false);
    private DlgJnsPerawatanRanap tindakanRanap = new DlgJnsPerawatanRanap(null, false);

    public SatuSehatMapingTindakan(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(8, 1);
        setSize(780, 520);

        tabMode = new DefaultTableModel(null, new Object[] {
                "Kode Tindakan", "Nama Tindakan SIMRS", "Sumber", "Kode KPTL", "Nama KPTL SatuSehat"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        tbMapping.setModel(tabMode);
        tbMapping.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbMapping.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        for (int i = 0; i < 5; i++) {
            TableColumn column = tbMapping.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(100);
            } else if (i == 1) {
                column.setPreferredWidth(250);
            } else if (i == 2) {
                column.setPreferredWidth(80);
            } else if (i == 3) {
                column.setPreferredWidth(110);
            } else if (i == 4) {
                column.setPreferredWidth(240);
            }
        }
        tbMapping.setDefaultRenderer(Object.class, new WarnaTable());

        KdJenisPrw.setDocument(new batasInput((byte) 15).getKata(KdJenisPrw));
        KodeKPTL.setDocument(new batasInput((byte) 50).getKata(KodeKPTL));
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

        kptl.addWindowListener(new WindowListener() {
            @Override
            public void windowOpened(WindowEvent e) {
            }

            @Override
            public void windowClosing(WindowEvent e) {
            }

            @Override
            public void windowClosed(WindowEvent e) {
                if (kptl.getTable().getSelectedRow() != -1) {
                    KodeKPTL.setText(kptl.getTable().getValueAt(kptl.getTable().getSelectedRow(), 0).toString());
                    NamaKPTL.setText(kptl.getTable().getValueAt(kptl.getTable().getSelectedRow(), 1).toString());
                }
            }

            @Override
            public void windowIconified(WindowEvent e) {
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
            }

            @Override
            public void windowActivated(WindowEvent e) {
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
            }
        });

        tindakanRalan.addWindowListener(new WindowListener() {
            @Override
            public void windowOpened(WindowEvent e) {
            }

            @Override
            public void windowClosing(WindowEvent e) {
            }

            @Override
            public void windowClosed(WindowEvent e) {
                if (tindakanRalan.getTable().getSelectedRow() != -1) {
                    KdJenisPrw.setText(tindakanRalan.getTable().getValueAt(tindakanRalan.getTable().getSelectedRow(), 1)
                            .toString());
                    NmJenisPrw.setText(tindakanRalan.getTable().getValueAt(tindakanRalan.getTable().getSelectedRow(), 2)
                            .toString());
                }
                KdJenisPrw.requestFocus();
            }

            @Override
            public void windowIconified(WindowEvent e) {
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
            }

            @Override
            public void windowActivated(WindowEvent e) {
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
            }
        });

        tindakanRalan.getTable().addKeyListener(new KeyListener() {
            @Override
            public void keyTyped(KeyEvent e) {
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    tindakanRalan.dispose();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
            }
        });

        tindakanRanap.addWindowListener(new WindowListener() {
            @Override
            public void windowOpened(WindowEvent e) {
            }

            @Override
            public void windowClosing(WindowEvent e) {
            }

            @Override
            public void windowClosed(WindowEvent e) {
                if (tindakanRanap.getTable().getSelectedRow() != -1) {
                    KdJenisPrw.setText(tindakanRanap.getTable().getValueAt(tindakanRanap.getTable().getSelectedRow(), 1)
                            .toString());
                    NmJenisPrw.setText(tindakanRanap.getTable().getValueAt(tindakanRanap.getTable().getSelectedRow(), 2)
                            .toString());
                }
                KdJenisPrw.requestFocus();
            }

            @Override
            public void windowIconified(WindowEvent e) {
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
            }

            @Override
            public void windowActivated(WindowEvent e) {
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
            }
        });

        tindakanRanap.getTable().addKeyListener(new KeyListener() {
            @Override
            public void keyTyped(KeyEvent e) {
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    tindakanRanap.dispose();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
            }
        });

        ChkInput.setSelected(false);
        isForm();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbMapping = new widget.Table();
        jPanel3 = new javax.swing.JPanel();
        panelGlass8 = new widget.panelisi();
        BtnSimpan = new widget.Button();
        BtnBatal = new widget.Button();
        BtnHapus = new widget.Button();
        BtnEdit = new widget.Button();
        BtnAll = new widget.Button();
        BtnKeluar = new widget.Button();
        panelGlass9 = new widget.panelisi();
        jLabel8 = new widget.Label();
        CmbsumberFilter = new widget.ComboBox();
        jLabel6 = new widget.Label();
        TCari = new widget.TextBox();
        BtnCari = new widget.Button();
        jLabel7 = new widget.Label();
        LCount = new widget.Label();
        PanelInput = new javax.swing.JPanel();
        ChkInput = new widget.CekBox();
        FormInput = new widget.PanelBiasa();
        jLabel4 = new widget.Label();
        KdJenisPrw = new widget.TextBox();
        btnTindakan = new widget.Button();
        NmJenisPrw = new widget.TextBox();
        jLabelS = new widget.Label();
        Cmbsumber = new widget.ComboBox();
        jLabel9 = new widget.Label();
        KodeKPTL = new widget.TextBox();
        btnKPTL = new widget.Button();
        NamaKPTL = new widget.TextBox();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowActivated(java.awt.event.WindowEvent evt) {
                formWindowActivated(evt);
            }

            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
                "::[ Mapping Tindakan SIMRS ke KPTL SatuSehat (Ralan & Ranap) ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        Scroll.setOpaque(true);

        tbMapping.setName("tbMapping");
        tbMapping.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tbMappingMouseClicked(evt);
            }
        });
        Scroll.setViewportView(tbMapping);

        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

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
        BtnSimpan.setName("BtnSimpan");
        BtnSimpan.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnSimpan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnSimpanActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnSimpan);

        BtnBatal.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Cancel-2-16x16.png")));
        BtnBatal.setMnemonic('B');
        BtnBatal.setText("Baru");
        BtnBatal.setName("BtnBatal");
        BtnBatal.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnBatal.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnBatalActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnBatal);

        BtnHapus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/stop_f2.png")));
        BtnHapus.setMnemonic('H');
        BtnHapus.setText("Hapus");
        BtnHapus.setName("BtnHapus");
        BtnHapus.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnHapus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnHapusActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnHapus);

        BtnEdit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/inventaris.png")));
        BtnEdit.setMnemonic('G');
        BtnEdit.setText("Ganti");
        BtnEdit.setName("BtnEdit");
        BtnEdit.setPreferredSize(new java.awt.Dimension(100, 30));
        BtnEdit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnEditActionPerformed(evt);
            }
        });
        panelGlass8.add(BtnEdit);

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

        jLabel8.setText("Sumber :");
        jLabel8.setName("jLabel8");
        jLabel8.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel8);

        CmbsumberFilter.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Semua", "Ralan", "Ranap" }));
        CmbsumberFilter.setName("CmbsumberFilter");
        CmbsumberFilter.setPreferredSize(new java.awt.Dimension(85, 23));
        panelGlass9.add(CmbsumberFilter);

        jLabel6.setText("Kata Kunci :");
        jLabel6.setName("jLabel6");
        jLabel6.setPreferredSize(new java.awt.Dimension(70, 23));
        panelGlass9.add(jLabel6);

        TCari.setName("TCari");
        TCari.setPreferredSize(new java.awt.Dimension(320, 23));
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                TCariKeyPressed(evt);
            }
        });
        panelGlass9.add(TCari);

        BtnCari.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnCari.setMnemonic('2');
        BtnCari.setName("BtnCari");
        BtnCari.setPreferredSize(new java.awt.Dimension(28, 23));
        BtnCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnCariActionPerformed(evt);
            }
        });
        panelGlass9.add(BtnCari);

        jLabel7.setText("Record :");
        jLabel7.setName("jLabel7");
        jLabel7.setPreferredSize(new java.awt.Dimension(55, 23));
        panelGlass9.add(jLabel7);

        LCount.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        LCount.setText("0");
        LCount.setName("LCount");
        LCount.setPreferredSize(new java.awt.Dimension(50, 23));
        panelGlass9.add(LCount);

        jPanel3.add(panelGlass9, java.awt.BorderLayout.PAGE_START);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        PanelInput.setName("PanelInput");
        PanelInput.setOpaque(false);
        PanelInput.setPreferredSize(new java.awt.Dimension(660, 95));
        PanelInput.setLayout(new java.awt.BorderLayout(1, 1));

        ChkInput.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/143.png")));
        ChkInput.setMnemonic('I');
        ChkInput.setText(".: Input Data");
        ChkInput.setFocusable(false);
        ChkInput.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        ChkInput.setName("ChkInput");
        ChkInput.setPreferredSize(new java.awt.Dimension(192, 20));
        ChkInput.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ChkInputActionPerformed(evt);
            }
        });
        PanelInput.add(ChkInput, java.awt.BorderLayout.PAGE_END);

        FormInput.setName("FormInput");
        FormInput.setPreferredSize(new java.awt.Dimension(100, 70));
        FormInput.setLayout(null);

        jLabel4.setText("Kode Tindakan :");
        jLabel4.setName("jLabel4");
        FormInput.add(jLabel4);
        jLabel4.setBounds(0, 10, 105, 23);

        KdJenisPrw.setName("KdJenisPrw");
        KdJenisPrw.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                KdJenisPrwKeyPressed(evt);
            }
        });
        FormInput.add(KdJenisPrw);
        KdJenisPrw.setBounds(110, 10, 100, 23);

        btnTindakan.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        btnTindakan.setMnemonic('3');
        btnTindakan.setToolTipText("Alt+3 / Klik untuk cari tindakan SIMRS");
        btnTindakan.setName("btnTindakan");
        btnTindakan.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnTindakanActionPerformed(evt);
            }
        });
        FormInput.add(btnTindakan);
        btnTindakan.setBounds(213, 10, 28, 23);

        NmJenisPrw.setEditable(false);
        NmJenisPrw.setName("NmJenisPrw");
        FormInput.add(NmJenisPrw);
        NmJenisPrw.setBounds(244, 10, 310, 23);

        jLabelS.setText("Sumber :");
        jLabelS.setName("jLabelS");
        FormInput.add(jLabelS);
        jLabelS.setBounds(557, 10, 55, 23);

        Cmbsumber.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Ralan", "Ranap" }));
        Cmbsumber.setName("Cmbsumber");
        FormInput.add(Cmbsumber);
        Cmbsumber.setBounds(615, 10, 85, 23);

        jLabel9.setText("KPTL SatuSehat :");
        jLabel9.setName("jLabel9");
        FormInput.add(jLabel9);
        jLabel9.setBounds(0, 40, 105, 23);

        KodeKPTL.setEditable(false);
        KodeKPTL.setName("KodeKPTL");
        FormInput.add(KodeKPTL);
        KodeKPTL.setBounds(110, 40, 100, 23);

        btnKPTL.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        btnKPTL.setName("btnKPTL");
        btnKPTL.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnKPTLActionPerformed(evt);
            }
        });
        FormInput.add(btnKPTL);
        btnKPTL.setBounds(213, 40, 28, 23);

        NamaKPTL.setEditable(false);
        NamaKPTL.setName("NamaKPTL");
        FormInput.add(NamaKPTL);
        NamaKPTL.setBounds(244, 40, 456, 23);

        PanelInput.add(FormInput, java.awt.BorderLayout.CENTER);

        internalFrame1.add(PanelInput, java.awt.BorderLayout.PAGE_START);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>

    private void formWindowActivated(java.awt.event.WindowEvent evt) {
        emptTeks();
    }

    private void formWindowOpened(java.awt.event.WindowEvent evt) {
        tampil();
    }

    private void btnTindakanActionPerformed(java.awt.event.ActionEvent evt) {
        if (Cmbsumber.getSelectedItem().toString().equalsIgnoreCase("Ralan")) {
            tindakanRalan.isCek();
            tindakanRalan.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            tindakanRalan.setLocationRelativeTo(internalFrame1);
            tindakanRalan.setVisible(true);
        } else {
            tindakanRanap.isCek();
            tindakanRanap.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
            tindakanRanap.setLocationRelativeTo(internalFrame1);
            tindakanRanap.setVisible(true);
        }
    }

    private void btnKPTLActionPerformed(java.awt.event.ActionEvent evt) {
        kptl.setSize(internalFrame1.getWidth() - 20, internalFrame1.getHeight() - 20);
        kptl.setLocationRelativeTo(internalFrame1);
        kptl.tampil();
        kptl.setVisible(true);
    }

    private void BtnSimpanActionPerformed(java.awt.event.ActionEvent evt) {
        if (KdJenisPrw.getText().trim().equals("")) {
            Valid.textKosong(KdJenisPrw, "Kode Tindakan SIMRS");
        } else if (KodeKPTL.getText().trim().equals("")) {
            Valid.textKosong(KodeKPTL, "Kode KPTL SatuSehat");
        } else {
            if (Sequel.menyimpantf("satu_sehat_mapping_tindakan", "?,?,?,?", "Mapping KPTL Tindakan", 4, new String[] {
                    KdJenisPrw.getText(), Cmbsumber.getSelectedItem().toString(), KodeKPTL.getText(), NamaKPTL.getText()
            }) == true) {
                tabMode.addRow(new Object[] {
                        KdJenisPrw.getText(), NmJenisPrw.getText(), Cmbsumber.getSelectedItem().toString(),
                        KodeKPTL.getText(), NamaKPTL.getText()
                });
                emptTeks();
                LCount.setText("" + tabMode.getRowCount());
            }
        }
    }

    private void BtnBatalActionPerformed(java.awt.event.ActionEvent evt) {
        emptTeks();
    }

    private void BtnHapusActionPerformed(java.awt.event.ActionEvent evt) {
        if (tbMapping.getSelectedRow() > -1) {
            if (Sequel.queryu2tf("delete from satu_sehat_mapping_tindakan where kd_jenis_prw=? and sumber=?", 2,
                    new String[] {
                            tbMapping.getValueAt(tbMapping.getSelectedRow(), 0).toString(),
                            tbMapping.getValueAt(tbMapping.getSelectedRow(), 2).toString()
                    }) == true) {
                tabMode.removeRow(tbMapping.getSelectedRow());
                emptTeks();
                LCount.setText("" + tabMode.getRowCount());
            }
        }
    }

    private void BtnEditActionPerformed(java.awt.event.ActionEvent evt) {
        if (KdJenisPrw.getText().trim().equals("")) {
            Valid.textKosong(KdJenisPrw, "Kode Tindakan SIMRS");
        } else if (KodeKPTL.getText().trim().equals("")) {
            Valid.textKosong(KodeKPTL, "Kode KPTL SatuSehat");
        } else {
            if (tbMapping.getSelectedRow() > -1) {
                if (Sequel.mengedittf("satu_sehat_mapping_tindakan", "kd_jenis_prw=? and sumber=?",
                        "kd_jenis_prw=?,sumber=?,kode_kptl=?,nama_kptl=?", 6, new String[] {
                                KdJenisPrw.getText(), Cmbsumber.getSelectedItem().toString(), KodeKPTL.getText(),
                                NamaKPTL.getText(),
                                tbMapping.getValueAt(tbMapping.getSelectedRow(), 0).toString(),
                                tbMapping.getValueAt(tbMapping.getSelectedRow(), 2).toString()
                        }) == true) {
                    tabMode.setValueAt(KdJenisPrw.getText(), tbMapping.getSelectedRow(), 0);
                    tabMode.setValueAt(NmJenisPrw.getText(), tbMapping.getSelectedRow(), 1);
                    tabMode.setValueAt(Cmbsumber.getSelectedItem().toString(), tbMapping.getSelectedRow(), 2);
                    tabMode.setValueAt(KodeKPTL.getText(), tbMapping.getSelectedRow(), 3);
                    tabMode.setValueAt(NamaKPTL.getText(), tbMapping.getSelectedRow(), 4);
                    emptTeks();
                }
            }
        }
    }

    private void BtnAllActionPerformed(java.awt.event.ActionEvent evt) {
        TCari.setText("");
        CmbsumberFilter.setSelectedIndex(0);
        tampil();
    }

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

    private void tbMappingMouseClicked(java.awt.event.MouseEvent evt) {
        if (tabMode.getRowCount() != 0) {
            try {
                getData();
            } catch (Exception e) {
            }
        }
    }

    private void ChkInputActionPerformed(java.awt.event.ActionEvent evt) {
        isForm();
    }

    private void KdJenisPrwKeyPressed(java.awt.event.KeyEvent evt) {
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            if (Cmbsumber.getSelectedItem().toString().equalsIgnoreCase("Ralan")) {
                Sequel.cariIsi("select nm_perawatan from jns_perawatan where kd_jenis_prw=?", NmJenisPrw,
                        KdJenisPrw.getText());
            } else {
                Sequel.cariIsi("select nm_perawatan from jns_perawatan_inap where kd_jenis_prw=?", NmJenisPrw,
                        KdJenisPrw.getText());
            }
        } else if (evt.getKeyCode() == KeyEvent.VK_PAGE_DOWN) {
            btnTindakanActionPerformed(null);
        }
    }

    public void tampil() {
        Valid.tabelKosong(tabMode);
        try {
            String filterSumber = CmbsumberFilter.getSelectedItem().toString();
            String sqlRalan = "select satu_sehat_mapping_tindakan.kd_jenis_prw, jns_perawatan.nm_perawatan, satu_sehat_mapping_tindakan.sumber, "
                    +
                    "satu_sehat_mapping_tindakan.kode_kptl, satu_sehat_mapping_tindakan.nama_kptl " +
                    "from satu_sehat_mapping_tindakan inner join jns_perawatan " +
                    "on satu_sehat_mapping_tindakan.kd_jenis_prw=jns_perawatan.kd_jenis_prw " +
                    "where satu_sehat_mapping_tindakan.sumber='Ralan' and (satu_sehat_mapping_tindakan.kd_jenis_prw like ? or jns_perawatan.nm_perawatan like ? or "
                    +
                    "satu_sehat_mapping_tindakan.kode_kptl like ? or satu_sehat_mapping_tindakan.nama_kptl like ?) ";

            String sqlRanap = "select satu_sehat_mapping_tindakan.kd_jenis_prw, jns_perawatan_inap.nm_perawatan, satu_sehat_mapping_tindakan.sumber, "
                    +
                    "satu_sehat_mapping_tindakan.kode_kptl, satu_sehat_mapping_tindakan.nama_kptl " +
                    "from satu_sehat_mapping_tindakan inner join jns_perawatan_inap " +
                    "on satu_sehat_mapping_tindakan.kd_jenis_prw=jns_perawatan_inap.kd_jenis_prw " +
                    "where satu_sehat_mapping_tindakan.sumber='Ranap' and (satu_sehat_mapping_tindakan.kd_jenis_prw like ? or jns_perawatan_inap.nm_perawatan like ? or "
                    +
                    "satu_sehat_mapping_tindakan.kode_kptl like ? or satu_sehat_mapping_tindakan.nama_kptl like ?) ";

            String finalSql = "";
            if (filterSumber.equalsIgnoreCase("Ralan")) {
                finalSql = sqlRalan + " order by jns_perawatan.nm_perawatan";
            } else if (filterSumber.equalsIgnoreCase("Ranap")) {
                finalSql = sqlRanap + " order by jns_perawatan_inap.nm_perawatan";
            } else {
                finalSql = sqlRalan + " union all " + sqlRanap + " order by nm_perawatan";
            }

            ps = koneksi.prepareStatement(finalSql);
            try {
                if (filterSumber.equalsIgnoreCase("Semua")) {
                    ps.setString(1, "%" + TCari.getText().trim() + "%");
                    ps.setString(2, "%" + TCari.getText().trim() + "%");
                    ps.setString(3, "%" + TCari.getText().trim() + "%");
                    ps.setString(4, "%" + TCari.getText().trim() + "%");
                    ps.setString(5, "%" + TCari.getText().trim() + "%");
                    ps.setString(6, "%" + TCari.getText().trim() + "%");
                    ps.setString(7, "%" + TCari.getText().trim() + "%");
                    ps.setString(8, "%" + TCari.getText().trim() + "%");
                } else {
                    ps.setString(1, "%" + TCari.getText().trim() + "%");
                    ps.setString(2, "%" + TCari.getText().trim() + "%");
                    ps.setString(3, "%" + TCari.getText().trim() + "%");
                    ps.setString(4, "%" + TCari.getText().trim() + "%");
                }
                rs = ps.executeQuery();
                while (rs.next()) {
                    tabMode.addRow(new Object[] {
                            rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)
                    });
                }
            } catch (Exception e) {
                System.out.println("Notifikasi : " + e);
            } finally {
                if (rs != null)
                    rs.close();
                if (ps != null)
                    ps.close();
            }
        } catch (Exception e) {
            System.out.println("Notifikasi : " + e);
        }
        LCount.setText("" + tabMode.getRowCount());
    }

    public void emptTeks() {
        KdJenisPrw.setText("");
        NmJenisPrw.setText("");
        KodeKPTL.setText("");
        NamaKPTL.setText("");
        KdJenisPrw.requestFocus();
    }

    private void getData() {
        if (tbMapping.getSelectedRow() != -1) {
            KdJenisPrw.setText(tbMapping.getValueAt(tbMapping.getSelectedRow(), 0).toString());
            NmJenisPrw.setText(tbMapping.getValueAt(tbMapping.getSelectedRow(), 1).toString());
            if (tbMapping.getValueAt(tbMapping.getSelectedRow(), 2).toString().equalsIgnoreCase("Ranap")) {
                Cmbsumber.setSelectedItem("Ranap");
            } else {
                Cmbsumber.setSelectedItem("Ralan");
            }
            KodeKPTL.setText(tbMapping.getValueAt(tbMapping.getSelectedRow(), 3).toString());
            NamaKPTL.setText(tbMapping.getValueAt(tbMapping.getSelectedRow(), 4).toString());
        }
    }

    private void isForm() {
        if (ChkInput.isSelected() == true) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(660, 95));
            FormInput.setVisible(true);
            ChkInput.setVisible(true);
        } else if (ChkInput.isSelected() == false) {
            ChkInput.setVisible(false);
            PanelInput.setPreferredSize(new Dimension(660, 20));
            FormInput.setVisible(false);
            ChkInput.setVisible(true);
        }
    }

    private widget.Button BtnAll;
    private widget.Button BtnBatal;
    private widget.Button BtnCari;
    private widget.Button BtnEdit;
    private widget.Button BtnHapus;
    private widget.Button BtnKeluar;
    private widget.Button BtnSimpan;
    private widget.CekBox ChkInput;
    private widget.ComboBox Cmbsumber;
    private widget.ComboBox CmbsumberFilter;
    private widget.PanelBiasa FormInput;
    private widget.TextBox KdJenisPrw;
    private widget.TextBox KodeKPTL;
    private widget.Label LCount;
    private widget.TextBox NamaKPTL;
    private widget.TextBox NmJenisPrw;
    private javax.swing.JPanel PanelInput;
    private widget.ScrollPane Scroll;
    private widget.TextBox TCari;
    private widget.Button btnKPTL;
    private widget.Button btnTindakan;
    private widget.InternalFrame internalFrame1;
    private widget.Label jLabel4;
    private widget.Label jLabel6;
    private widget.Label jLabel7;
    private widget.Label jLabel8;
    private widget.Label jLabel9;
    private widget.Label jLabelS;
    private javax.swing.JPanel jPanel3;
    private widget.panelisi panelGlass8;
    private widget.panelisi panelGlass9;
    private widget.Table tbMapping;
}
