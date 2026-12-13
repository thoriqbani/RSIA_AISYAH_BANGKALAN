package bridging;

import bridging.SatuSehatKirimDokumenTTE.BarisDokumenLokal;
import bridging.SatuSehatKirimDokumenTTE.InputDokumen;
import bridging.SatuSehatKirimDokumenTTE.JenisDokumen;
import bridging.SatuSehatKirimDokumenTTE.ResponKirim;
import fungsi.koneksiDB;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Dialog pengiriman dokumen Pra-TTE SATUSEHAT (Use Case 51 Postman Collection v2)
 * untuk dokumen RME Fasyankes & dokumen Asuransi sebelum penandatanganan di {@link satusehattte.DlgTTESatuSehat}.
 *
 * Menampilkan daftar data pasien sesuai tabel lokal masing-masing {@link JenisDokumen}
 * (seperti pola {@link surat.SuratPersetujuanUmum}), lalu mengisi form detail secara otomatis
 * saat baris dipilih.
 */
public class DlgSatuSehatPraTTE extends JDialog {

    private static final String[] KOLOM_TABEL = {
        "P", "No. Dokumen", "No. Rawat", "No. RM", "Nama Pasien",
        "Tanggal", "Dokter / Petugas", "Keterangan", "Encounter", "ID Resource", "Status"
    };
    private static final Color HIJAU = new Color(0, 140, 70);
    private static final Color ORANYE = new Color(180, 120, 20);
    private static final Color MERAH = new Color(190, 50, 45);

    private final SatuSehatKirimDokumenTTE service = new SatuSehatKirimDokumenTTE();

    // Filter & tabel daftar dokumen lokal
    private JComboBox<JenisDokumen> cbJenis;
    private widget.Tanggal tglDari;
    private widget.Tanggal tglSampai;
    private widget.TextBox txtCari;
    private widget.Button btnCari;
    private widget.Button btnSemua;
    private widget.Button btnBelumKirim;
    private widget.CekBox chkPilihSemua;
    private JLabel lblJumlahData;
    private DefaultTableModel modelData;
    private widget.Table tblData;
    private final List<BarisDokumenLokal> daftarBaris = new ArrayList<>();
    private boolean sedangMemuatTabel = false;
    private boolean sudahDibuka = false;
    private String konteksNoRawat = "";

    // Form detail dokumen terpilih
    private widget.TextBox txtNoRawat;
    private widget.TextBox txtNoDokumen;
    private widget.TextBox txtKdPegawai;
    private JTextArea taNarasi;

    // Opsional RelatedPerson (Wali)
    private widget.TextBox txtNamaWali;
    private widget.TextBox txtNikWali;
    private JComboBox<String> cbJkWali;
    private widget.TextBox txtTglLahirWali;
    private widget.TextBox txtHpWali;
    private widget.TextBox txtAlamatWali;

    // Opsional Organization Asuransi
    private widget.TextBox txtOrgIdAsuransi;
    private widget.TextBox txtOrgNamaAsuransi;

    // Nilai Perhitungan Cairan (Observation 104103-7)
    private widget.TextBox txtIntakeEnteral;
    private widget.TextBox txtIntakeIv;
    private widget.TextBox txtOutputUrine;
    private widget.TextBox txtOutputStool;
    private widget.TextBox txtOutputEmesis;
    private widget.TextBox txtOutputLain;
    private widget.TextBox txtBalanceTotal;

    private widget.Button btnMuat;
    private widget.Button btnKirim;
    private widget.Button btnKeluar;
    private JLabel lblStatus;
    private boolean adaKirimanSukses = false;

    public DlgSatuSehatPraTTE(Frame parent, boolean modal) {
        super(parent, modal);
        bangunUi();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                if (!sudahDibuka) {
                    sudahDibuka = true;
                    muatDaftarLokal();
                }
            }
        });
    }

    public void setNoRawat(String noRawat) {
        konteksNoRawat = noRawat == null ? "" : noRawat.trim();
        if (!konteksNoRawat.equals("")) {
            try {
                tglDari.setDate(java.sql.Date.valueOf(LocalDate.now().minusYears(2)));
            } catch (Exception ignored) {}
            txtNoRawat.setText(konteksNoRawat);
        }
        if (sudahDibuka) {
            muatDaftarLokal();
        }
    }

    public boolean isAdaKirimanSukses() {
        return adaKirimanSukses;
    }

    private void bangunUi() {
        setTitle("Pengiriman Dokumen Pra-TTE SATUSEHAT");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        Font plain = new Font("Tahoma", Font.PLAIN, 11);

        widget.InternalFrame internalFrame = new widget.InternalFrame();
        internalFrame.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(240, 245, 235)),
                "::[ Pengiriman Dokumen Pra-TTE & Asuransi SATUSEHAT (Use Case 51) ]::",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                plain, new Color(50, 50, 50)));
        internalFrame.setLayout(new BorderLayout(4, 4));
        getContentPane().add(internalFrame, BorderLayout.CENTER);

        // ===== PANEL ATAS: Filter Jenis Dokumen + Tabel Data Lokal =====
        JPanel panelAtas = new JPanel(new BorderLayout(2, 2));
        panelAtas.setOpaque(false);

        JPanel panelFilter = new JPanel(new BorderLayout(2, 2));
        panelFilter.setOpaque(false);
        panelFilter.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));

        JPanel barisFilter1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        barisFilter1.setOpaque(false);

        cbJenis = new JComboBox<>(JenisDokumen.values());
        cbJenis.setFont(plain);
        cbJenis.setPreferredSize(new Dimension(320, 23));
        cbJenis.addActionListener(e -> {
            if (sudahDibuka) {
                muatDaftarLokal();
            }
        });

        LocalDate now = LocalDate.now();
        tglDari = new widget.Tanggal();
        tglDari.setDisplayFormat("dd-MM-yyyy");
        tglDari.setDate(java.sql.Date.valueOf(now.minusYears(1)));
        tglDari.setPreferredSize(new Dimension(92, 23));

        tglSampai = new widget.Tanggal();
        tglSampai.setDisplayFormat("dd-MM-yyyy");
        tglSampai.setDate(java.sql.Date.valueOf(now));
        tglSampai.setPreferredSize(new Dimension(92, 23));

        txtCari = buatText(plain, 165);
        txtCari.addActionListener(e -> muatDaftarLokal());

        btnCari = buatTombol("Cari", "/picture/accept.png", plain, 75);
        btnCari.addActionListener(e -> muatDaftarLokal());

        btnSemua = buatTombol("Semua", "/picture/Search-16x16.png", plain, 85);
        btnSemua.addActionListener(e -> {
            txtCari.setText("");
            muatDaftarLokal();
        });

        barisFilter1.add(lbl("Jenis Dokumen :", plain));
        barisFilter1.add(cbJenis);
        barisFilter1.add(lbl("Tgl :", plain));
        barisFilter1.add(tglDari);
        barisFilter1.add(lbl("s/d", plain));
        barisFilter1.add(tglSampai);
        barisFilter1.add(lbl("Kata Kunci :", plain));
        barisFilter1.add(txtCari);
        barisFilter1.add(btnCari);
        barisFilter1.add(btnSemua);

        JPanel barisFilter2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        barisFilter2.setOpaque(false);

        chkPilihSemua = new widget.CekBox();
        chkPilihSemua.setText("Pilih Semua");
        chkPilihSemua.setFont(plain);
        chkPilihSemua.addActionListener(e -> setSemuaCentang(chkPilihSemua.isSelected()));

        btnBelumKirim = buatTombol("Belum Kirim", "/picture/category.png", plain, 115);
        btnBelumKirim.setToolTipText("Centang semua data yang belum terkirim ke SATUSEHAT");
        btnBelumKirim.addActionListener(e -> pilihBelumKirim());

        lblJumlahData = lbl("0 data", plain);
        barisFilter2.add(chkPilihSemua);
        barisFilter2.add(btnBelumKirim);
        barisFilter2.add(lbl("   Record :", plain));
        barisFilter2.add(lblJumlahData);

        panelFilter.add(barisFilter1, BorderLayout.NORTH);
        panelFilter.add(barisFilter2, BorderLayout.SOUTH);
        panelAtas.add(panelFilter, BorderLayout.NORTH);

        modelData = new DefaultTableModel(KOLOM_TABEL, 0) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return columnIndex == 0;
            }
        };
        tblData = new widget.Table();
        tblData.setModel(modelData);
        tblData.setFont(plain);
        tblData.getTableHeader().setFont(plain);
        tblData.setRowHeight(23);
        tblData.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tblData.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        int[] lebar = {26, 130, 120, 68, 175, 118, 150, 210, 75, 155, 125};
        for (int i = 0; i < lebar.length; i++) {
            tblData.getColumnModel().getColumn(i).setPreferredWidth(lebar[i]);
        }
        tblData.getColumnModel().getColumn(0).setMaxWidth(30);
        tblData.getColumnModel().getColumn(10).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String s = v == null ? "" : v.toString();
                if (!sel) {
                    if (s.startsWith("Sudah") || s.startsWith("Terkirim")) {
                        comp.setForeground(HIJAU);
                    } else if (s.startsWith("Ditolak")) {
                        comp.setForeground(MERAH);
                    } else {
                        comp.setForeground(ORANYE);
                    }
                }
                return comp;
            }
        });

        JPopupMenu popup = new JPopupMenu();
        JMenuItem miPilihSemua = new JMenuItem("Pilih Semua");
        miPilihSemua.addActionListener(e -> {
            chkPilihSemua.setSelected(true);
            setSemuaCentang(true);
        });
        JMenuItem miBersihkan = new JMenuItem("Hilangkan Pilihan");
        miBersihkan.addActionListener(e -> {
            chkPilihSemua.setSelected(false);
            setSemuaCentang(false);
        });
        JMenuItem miBelum = new JMenuItem("Pilih Belum Terkirim");
        miBelum.addActionListener(e -> pilihBelumKirim());
        popup.add(miPilihSemua);
        popup.add(miBersihkan);
        popup.add(miBelum);
        tblData.setComponentPopupMenu(popup);

        tblData.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !sedangMemuatTabel) {
                muatBarisTerpilih();
            }
        });

        widget.ScrollPane spTabel = new widget.ScrollPane();
        spTabel.setViewportView(tblData);
        spTabel.setPreferredSize(new Dimension(900, 200));
        panelAtas.add(spTabel, BorderLayout.CENTER);

        // ===== PANEL BAWAH: Detail Dokumen Terpilih =====
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(BorderFactory.createEmptyBorder(6, 10, 4, 10));
        int row = 0;

        txtNoRawat = buatText(plain, 155);
        txtNoDokumen = buatText(plain, 165);
        txtKdPegawai = buatText(plain, 120);

        btnMuat = buatTombol("Muat Data Lokal", "/picture/Search-16x16.png", plain, 140);
        btnMuat.addActionListener(e -> muatManualDariNoRawat());

        JPanel pNoRw = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pNoRw.setOpaque(false);
        pNoRw.add(txtNoRawat);
        pNoRw.add(lbl("No. Dokumen:", plain));
        pNoRw.add(txtNoDokumen);
        pNoRw.add(lbl("NIP/Kd.Dokter:", plain));
        pNoRw.add(txtKdPegawai);
        pNoRw.add(btnMuat);

        tambahBaris(form, row++, "No. Rawat :", pNoRw, plain);

        taNarasi = new JTextArea(6, 65);
        taNarasi.setFont(plain);
        taNarasi.setLineWrap(true);
        taNarasi.setWrapStyleWord(true);
        JScrollPane spNarasi = new JScrollPane(taNarasi);
        GridBagConstraints gn = new GridBagConstraints();
        gn.gridx = 1;
        gn.gridy = row;
        gn.fill = GridBagConstraints.BOTH;
        gn.weightx = 1;
        gn.weighty = 1;
        gn.insets = new Insets(3, 4, 3, 4);
        GridBagConstraints gl = new GridBagConstraints();
        gl.gridx = 0;
        gl.gridy = row++;
        gl.anchor = GridBagConstraints.NORTHWEST;
        gl.insets = new Insets(6, 4, 3, 8);
        form.add(lbl("Narasi / Konten :", plain), gl);
        form.add(spNarasi, gn);

        // Baris Perhitungan Cairan (mL)
        txtIntakeEnteral = buatText(plain, 65);
        txtIntakeIv = buatText(plain, 65);
        txtOutputUrine = buatText(plain, 65);
        txtOutputStool = buatText(plain, 65);
        txtOutputEmesis = buatText(plain, 65);
        txtOutputLain = buatText(plain, 65);
        txtBalanceTotal = buatText(plain, 65);
        JPanel pCairan = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pCairan.setOpaque(false);
        pCairan.add(lbl("Enteral:", plain));
        pCairan.add(txtIntakeEnteral);
        pCairan.add(lbl("IV:", plain));
        pCairan.add(txtIntakeIv);
        pCairan.add(lbl("Urine:", plain));
        pCairan.add(txtOutputUrine);
        pCairan.add(lbl("Stool:", plain));
        pCairan.add(txtOutputStool);
        pCairan.add(lbl("Emesis:", plain));
        pCairan.add(txtOutputEmesis);
        pCairan.add(lbl("Lain:", plain));
        pCairan.add(txtOutputLain);
        pCairan.add(lbl("Total:", plain));
        pCairan.add(txtBalanceTotal);
        tambahBaris(form, row++, "Cairan (mL) :", pCairan, plain);

        // Baris Wali (RelatedPerson) opsional
        txtNamaWali = buatText(plain, 160);
        txtNikWali = buatText(plain, 140);
        cbJkWali = new JComboBox<>(new String[]{"female", "male"});
        cbJkWali.setFont(plain);
        cbJkWali.setPreferredSize(new Dimension(75, 23));
        txtTglLahirWali = buatText(plain, 90);
        txtTglLahirWali.setToolTipText("YYYY-MM-DD");
        txtHpWali = buatText(plain, 115);
        txtAlamatWali = buatText(plain, 250);

        JPanel pWali1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pWali1.setOpaque(false);
        pWali1.add(lbl("Nama:", plain));
        pWali1.add(txtNamaWali);
        pWali1.add(lbl("NIK:", plain));
        pWali1.add(txtNikWali);
        pWali1.add(lbl("JK:", plain));
        pWali1.add(cbJkWali);
        pWali1.add(lbl("Tgl Lahir (YYYY-MM-DD):", plain));
        pWali1.add(txtTglLahirWali);
        tambahBaris(form, row++, "Wali (Opsional) :", pWali1, plain);

        JPanel pWali2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pWali2.setOpaque(false);
        pWali2.add(lbl("No.HP:", plain));
        pWali2.add(txtHpWali);
        pWali2.add(lbl("Alamat:", plain));
        pWali2.add(txtAlamatWali);
        tambahBaris(form, row++, "Kontak Wali :", pWali2, plain);

        // Baris Asuransi opsional
        txtOrgIdAsuransi = buatText(plain, 180);
        txtOrgNamaAsuransi = buatText(plain, 290);
        JPanel pAsuransi = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pAsuransi.setOpaque(false);
        pAsuransi.add(lbl("Org ID Asuransi:", plain));
        pAsuransi.add(txtOrgIdAsuransi);
        pAsuransi.add(lbl("Nama Asuransi:", plain));
        pAsuransi.add(txtOrgNamaAsuransi);
        tambahBaris(form, row++, "Asuransi (Ops.) :", pAsuransi, plain);

        lblStatus = lbl("Memuat data lokal...", plain);
        tambahBaris(form, row++, "Status :", lblStatus, plain);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, panelAtas, form);
        split.setBorder(null);
        split.setDividerSize(6);
        split.setResizeWeight(0.42);
        split.setContinuousLayout(true);
        internalFrame.add(split, BorderLayout.CENTER);

        widget.panelisi panelTombol = new widget.panelisi();
        panelTombol.setPreferredSize(new Dimension(44, 44));
        panelTombol.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 7));

        btnKirim = buatTombol("Kirim ke SATUSEHAT", "/picture/34.png", plain, 170);
        btnKirim.addActionListener(e -> aksiKirim());

        btnKeluar = buatTombol("Keluar", "/picture/exit.png", plain, 95);
        btnKeluar.addActionListener(e -> dispose());

        panelTombol.add(btnKirim);
        panelTombol.add(btnKeluar);
        internalFrame.add(panelTombol, BorderLayout.PAGE_END);

        setSize(1080, 700);
        setLocationRelativeTo(getParent());
        javax.swing.SwingUtilities.invokeLater(() -> split.setDividerLocation(240));
    }

    private void muatDaftarLokal() {
        final JenisDokumen jenis = (JenisDokumen) cbJenis.getSelectedItem();
        if (jenis == null) {
            return;
        }
        final String dari = tglIso(tglDari);
        final String sampai = tglIso(tglSampai);
        final String cari = txtCari.getText().trim();

        sedangMemuatTabel = true;
        chkPilihSemua.setSelected(false);
        lblJumlahData.setText("memuat...");
        lblStatus.setForeground(new Color(50, 50, 50));
        lblStatus.setText("Mengambil data " + jenis.label + " dari database...");

        new SwingWorker<List<BarisDokumenLokal>, Void>() {
            @Override
            protected List<BarisDokumenLokal> doInBackground() {
                return service.daftarDataLokal(jenis, dari, sampai, cari);
            }

            @Override
            protected void done() {
                try {
                    daftarBaris.clear();
                    daftarBaris.addAll(get());
                    modelData.setRowCount(0);
                    for (BarisDokumenLokal b : daftarBaris) {
                        String encLabel = b.idEncounter.equals("") || b.idEncounter.equals("-") ? "Belum" : "Sudah";
                        String stLabel = labelStatusBaris(b);
                        modelData.addRow(new Object[]{
                            Boolean.FALSE, b.noDokumen, b.noRawat, b.noRm, b.nmPasien,
                            b.tanggal, b.petugas, b.ringkasan, encLabel,
                            b.idResource.equals("") ? "-" : b.idResource, stLabel
                        });
                    }
                    lblJumlahData.setText(daftarBaris.size() + " data");
                } catch (Exception ex) {
                    lblJumlahData.setText("0 data");
                    lblStatus.setForeground(MERAH);
                    lblStatus.setText("Gagal memuat daftar: " + ex.getMessage());
                } finally {
                    sedangMemuatTabel = false;
                }
                pilihBarisAwalSetelahMuat(jenis);
            }
        }.execute();
    }

    private void pilihBarisAwalSetelahMuat(JenisDokumen jenis) {
        boolean punyaTabel = service.punyaTabelLokal(jenis);
        if (!konteksNoRawat.equals("")) {
            int idxCocok = -1;
            for (int i = 0; i < daftarBaris.size(); i++) {
                if (konteksNoRawat.equals(daftarBaris.get(i).noRawat)) {
                    idxCocok = i;
                    break;
                }
            }
            if (idxCocok >= 0) {
                tblData.setRowSelectionInterval(idxCocok, idxCocok);
                tblData.scrollRectToVisible(tblData.getCellRect(idxCocok, 0, true));
                return;
            }
            if (punyaTabel) {
                tblData.clearSelection();
                kosongkanForm(false);
                lblStatus.setForeground(ORANYE);
                lblStatus.setText("Pasien " + konteksNoRawat + " tidak memiliki data "
                        + jenis.label + " lokal. Pilih pasien dari tabel di atas.");
                return;
            }
            // Jenis tanpa tabel surat khusus: tetap muat template dari konteksNoRawat
            txtNoRawat.setText(konteksNoRawat);
            muatPratinjau(konteksNoRawat, "", jenis, true);
            return;
        }

        if (!daftarBaris.isEmpty()) {
            tblData.setRowSelectionInterval(0, 0);
        } else {
            kosongkanForm(true);
            lblStatus.setForeground(ORANYE);
            lblStatus.setText("Belum ada data " + jenis.label + " pada rentang tanggal ini.");
        }
    }

    private void muatBarisTerpilih() {
        int r = tblData.getSelectedRow();
        JenisDokumen jenis = (JenisDokumen) cbJenis.getSelectedItem();
        if (r < 0 || r >= daftarBaris.size() || jenis == null) {
            return;
        }
        BarisDokumenLokal b = daftarBaris.get(r);
        muatPratinjau(b.noRawat, b.noDokumen, jenis, !service.punyaTabelLokal(jenis));
    }

    private void muatManualDariNoRawat() {
        String noRawat = txtNoRawat.getText().trim();
        JenisDokumen jenis = (JenisDokumen) cbJenis.getSelectedItem();
        if (noRawat.equals("") || jenis == null) {
            JOptionPane.showMessageDialog(this, "Isi No. Rawat atau pilih baris dari tabel terlebih dahulu.");
            return;
        }
        InputDokumen in = service.muatDataAwal(noRawat, jenis, false);
        if (!in.ditemukanDataLokal && service.punyaTabelLokal(jenis)) {
            int jawab = JOptionPane.showConfirmDialog(this,
                    "Data lokal " + jenis.label + " untuk No. Rawat " + noRawat + " tidak ditemukan di database.\n"
                    + "Tetap isi narasi template umum secara manual?",
                    "Data Lokal Tidak Ditemukan", JOptionPane.YES_NO_OPTION);
            if (jawab != JOptionPane.YES_OPTION) {
                return;
            }
            in = service.muatDataAwal(noRawat, jenis, true);
        }
        tampilkanKeForm(in, jenis);
    }

    private void muatPratinjau(String noRawat, String noDokumen, JenisDokumen jenis, boolean izinkanFallback) {
        if (noRawat.equals("") || jenis == null) {
            return;
        }
        InputDokumen in = !noDokumen.equals("")
                ? service.muatDataByKunci(jenis, noRawat, noDokumen)
                : service.muatDataAwal(noRawat, jenis, izinkanFallback);
        tampilkanKeForm(in, jenis);
    }

    private void tampilkanKeForm(InputDokumen in, JenisDokumen jenis) {
        txtNoRawat.setText(nz(in.noRawat));
        txtNoDokumen.setText(nz(in.noDokumen));
        txtKdPegawai.setText(nz(in.kdDokterAtauNip));
        taNarasi.setText(nz(in.narasiTeks));
        taNarasi.setCaretPosition(0);

        txtNamaWali.setText(nz(in.namaWali));
        txtNikWali.setText(nz(in.nikWali));
        cbJkWali.setSelectedItem("male".equalsIgnoreCase(in.jkWali) ? "male" : "female");
        txtTglLahirWali.setText(nz(in.tglLahirWali));
        txtHpWali.setText(nz(in.hpWali));
        txtAlamatWali.setText(nz(in.alamatWali));

        txtOrgIdAsuransi.setText(nz(in.orgIdAsuransi));
        txtOrgNamaAsuransi.setText(nz(in.orgNamaAsuransi));

        txtIntakeEnteral.setText(String.valueOf(in.intakeEnteral));
        txtIntakeIv.setText(String.valueOf(in.intakeIv));
        txtOutputUrine.setText(String.valueOf(in.outputUrine));
        txtOutputStool.setText(String.valueOf(in.outputStool));
        txtOutputEmesis.setText(String.valueOf(in.outputEmesis));
        txtOutputLain.setText(String.valueOf(in.outputLain));
        txtBalanceTotal.setText(String.valueOf(in.balanceTotal));

        cekStatusSudahTerkirim(in.noRawat, jenis.kode, in.noDokumen);
    }

    private void kosongkanForm(boolean hapusNoRawat) {
        if (hapusNoRawat) {
            txtNoRawat.setText("");
        }
        txtNoDokumen.setText("");
        txtKdPegawai.setText("");
        taNarasi.setText("");
        txtNamaWali.setText("");
        txtNikWali.setText("");
        cbJkWali.setSelectedItem("female");
        txtTglLahirWali.setText("");
        txtHpWali.setText("");
        txtAlamatWali.setText("");
        txtOrgIdAsuransi.setText("");
        txtOrgNamaAsuransi.setText("");
        txtIntakeEnteral.setText("0.0");
        txtIntakeIv.setText("0.0");
        txtOutputUrine.setText("0.0");
        txtOutputStool.setText("0.0");
        txtOutputEmesis.setText("0.0");
        txtOutputLain.setText("0.0");
        txtBalanceTotal.setText("0.0");
    }

    private void cekStatusSudahTerkirim(String noRawat, String kodeJenis, String noDokumen) {
        String noDok = nz(noDokumen);
        try (PreparedStatement ps = koneksiDB.condb().prepareStatement(
                "select resource_type, id_resource, id_consent from satu_sehat_tte_pra "
                + "where no_rawat=? and kode_jenis=? "
                + (noDok.equals("") ? "" : "and no_dokumen=? ")
                + "order by tgl_kirim desc limit 1")) {
            ps.setString(1, noRawat);
            ps.setString(2, kodeJenis);
            if (!noDok.equals("")) {
                ps.setString(3, noDok);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String rt = nz(rs.getString("resource_type"));
                    String id = nz(rs.getString("id_resource"));
                    String ic = nz(rs.getString("id_consent"));
                    if (!id.equals("") && !id.equals("-")) {
                        lblStatus.setForeground(HIJAU);
                        lblStatus.setText("Sudah terkirim: " + rt + "/" + id
                                + (!ic.equals("") && !ic.equals("-") ? " (Consent/" + ic + ")" : ""));
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        lblStatus.setForeground(ORANYE);
        lblStatus.setText("Belum terkirim ke SATUSEHAT untuk dokumen ini.");
    }

    private InputDokumen bacaFormKeInput() {
        InputDokumen in = new InputDokumen();
        in.noRawat = txtNoRawat.getText().trim();
        in.noDokumen = txtNoDokumen.getText().trim();
        in.kdDokterAtauNip = txtKdPegawai.getText().trim();
        in.narasiTeks = taNarasi.getText();
        in.namaWali = txtNamaWali.getText().trim();
        in.nikWali = txtNikWali.getText().trim();
        in.jkWali = String.valueOf(cbJkWali.getSelectedItem());
        in.tglLahirWali = txtTglLahirWali.getText().trim();
        in.hpWali = txtHpWali.getText().trim();
        in.alamatWali = txtAlamatWali.getText().trim();
        in.orgIdAsuransi = txtOrgIdAsuransi.getText().trim();
        in.orgNamaAsuransi = txtOrgNamaAsuransi.getText().trim();
        in.intakeEnteral = angka(txtIntakeEnteral.getText());
        in.intakeIv = angka(txtIntakeIv.getText());
        in.outputUrine = angka(txtOutputUrine.getText());
        in.outputStool = angka(txtOutputStool.getText());
        in.outputEmesis = angka(txtOutputEmesis.getText());
        in.outputLain = angka(txtOutputLain.getText());
        in.balanceTotal = angka(txtBalanceTotal.getText());
        return in;
    }

    private void aksiKirim() {
        final JenisDokumen jenis = (JenisDokumen) cbJenis.getSelectedItem();
        if (jenis == null) {
            return;
        }

        final List<BarisDokumenLokal> dicentang = new ArrayList<>();
        for (int i = 0; i < modelData.getRowCount() && i < daftarBaris.size(); i++) {
            if (Boolean.TRUE.equals(modelData.getValueAt(i, 0))) {
                dicentang.add(daftarBaris.get(i));
            }
        }

        if (dicentang.isEmpty()) {
            final InputDokumen in = bacaFormKeInput();
            if (in.noRawat.equals("")) {
                JOptionPane.showMessageDialog(this, "Pilih data dari tabel atau isi No. Rawat terlebih dahulu.");
                return;
            }
            if (in.narasiTeks.trim().equals("")) {
                JOptionPane.showMessageDialog(this, "Narasi / Konten dokumen masih kosong.");
                return;
            }
            kirimSatu(jenis, in);
            return;
        }

        if (dicentang.size() == 1) {
            BarisDokumenLokal b = dicentang.get(0);
            InputDokumen formIn = bacaFormKeInput();
            InputDokumen in = (b.noRawat.equals(formIn.noRawat) && b.noDokumen.equals(formIn.noDokumen) && !formIn.narasiTeks.trim().equals(""))
                    ? formIn
                    : service.muatDataByKunci(jenis, b.noRawat, b.noDokumen);
            kirimSatu(jenis, in);
            return;
        }

        int konfirmasi = JOptionPane.showConfirmDialog(this,
                "Anda memilih " + dicentang.size() + " data " + jenis.label + ".\n"
                + "Kirim semua data tersebut ke SATUSEHAT sekarang?",
                "Konfirmasi Kirim Batch SATUSEHAT", JOptionPane.YES_NO_OPTION);
        if (konfirmasi != JOptionPane.YES_OPTION) {
            return;
        }

        aturSedangKirim(true, "Mengirim " + dicentang.size() + " dokumen " + jenis.label + " ke SATUSEHAT...");
        new SwingWorker<String, Void>() {
            int sukses = 0;
            int gagal = 0;
            final StringBuilder pesanGagal = new StringBuilder();

            @Override
            protected String doInBackground() {
                for (BarisDokumenLokal b : dicentang) {
                    try {
                        InputDokumen in = service.muatDataByKunci(jenis, b.noRawat, b.noDokumen);
                        ResponKirim r = service.kirim(jenis, in);
                        if (r.sukses) {
                            sukses++;
                        } else {
                            gagal++;
                            if (pesanGagal.length() < 600) {
                                pesanGagal.append("\n- ").append(b.noDokumen).append(" (").append(b.nmPasien).append("): ").append(r.pesan);
                            }
                        }
                    } catch (Exception ex) {
                        gagal++;
                        if (pesanGagal.length() < 600) {
                            pesanGagal.append("\n- ").append(b.noDokumen).append(" (").append(b.nmPasien).append("): ").append(ex.getMessage());
                        }
                    }
                }
                return "Proses kirim selesai.\nTotal: " + dicentang.size()
                        + "\nSukses: " + sukses + "\nGagal: " + gagal
                        + (gagal > 0 ? "\n\nDetail gagal:" + pesanGagal : "");
            }

            @Override
            protected void done() {
                aturSedangKirim(false, "Selesai: " + sukses + " sukses, " + gagal + " gagal.");
                try {
                    if (sukses > 0) {
                        adaKirimanSukses = true;
                        lblStatus.setForeground(HIJAU);
                    } else {
                        lblStatus.setForeground(MERAH);
                    }
                    JOptionPane.showMessageDialog(DlgSatuSehatPraTTE.this, get(),
                            "Hasil Pengiriman SATUSEHAT",
                            gagal > 0 ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
                    muatDaftarLokal();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(DlgSatuSehatPraTTE.this, "Gagal: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void kirimSatu(JenisDokumen jenis, InputDokumen in) {
        aturSedangKirim(true, "Mengirim " + jenis.label + " ke SATUSEHAT...");
        new SwingWorker<ResponKirim, Void>() {
            @Override
            protected ResponKirim doInBackground() {
                return service.kirim(jenis, in);
            }

            @Override
            protected void done() {
                aturSedangKirim(false, "");
                try {
                    ResponKirim r = get();
                    lblStatus.setForeground(r.sukses ? HIJAU : MERAH);
                    lblStatus.setText(r.sukses ? "Berhasil: " + jenis.resourceType + "/" + r.idResource : "Gagal mengirim");
                    if (r.sukses) {
                        adaKirimanSukses = true;
                        muatDaftarLokal();
                    }
                    JOptionPane.showMessageDialog(DlgSatuSehatPraTTE.this, r.pesan,
                            r.sukses ? "SATUSEHAT Sukses" : "SATUSEHAT Gagal",
                            r.sukses ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.ERROR_MESSAGE);
                } catch (Exception ex) {
                    lblStatus.setForeground(MERAH);
                    lblStatus.setText("Error: " + ex.getMessage());
                    JOptionPane.showMessageDialog(DlgSatuSehatPraTTE.this, "Gagal: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void aturSedangKirim(boolean mengirim, String pesanStatus) {
        btnKirim.setEnabled(!mengirim);
        btnMuat.setEnabled(!mengirim);
        cbJenis.setEnabled(!mengirim);
        setCursor(mengirim ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
        if (!pesanStatus.equals("")) {
            lblStatus.setForeground(new Color(50, 50, 50));
            lblStatus.setText(pesanStatus);
        }
    }

    private void setSemuaCentang(boolean nilai) {
        for (int i = 0; i < modelData.getRowCount(); i++) {
            modelData.setValueAt(nilai, i, 0);
        }
    }

    private void pilihBelumKirim() {
        chkPilihSemua.setSelected(false);
        for (int i = 0; i < modelData.getRowCount() && i < daftarBaris.size(); i++) {
            String idRes = daftarBaris.get(i).idResource;
            boolean belum = idRes.equals("") || idRes.equals("-");
            modelData.setValueAt(belum, i, 0);
        }
    }

    private String labelStatusBaris(BarisDokumenLokal b) {
        if (b.idResource.equals("") || b.idResource.equals("-")) {
            return "Belum Kirim";
        }
        String st = b.statusTte.toLowerCase();
        if (st.equals("completed") || st.equals("signed")) {
            return "Sudah TTE";
        }
        if (st.equals("rejected") || st.equals("failed")) {
            return "Ditolak";
        }
        if (st.equals("requested") || st.equals("in-progress")) {
            return "Proses TTE";
        }
        return "Terkirim (Belum TTE)";
    }

    private String tglIso(widget.Tanggal t) {
        try {
            java.util.Date d = t == null ? null : t.getDate();
            if (d != null) {
                return new SimpleDateFormat("yyyy-MM-dd").format(d);
            }
        } catch (Exception ignored) {}
        return LocalDate.now().toString();
    }

    private widget.Button buatTombol(String teks, String ikon, Font f, int lebar) {
        widget.Button b = new widget.Button();
        b.setText(teks);
        b.setFont(f);
        b.setPreferredSize(new Dimension(lebar, 26));
        try {
            b.setIcon(new javax.swing.ImageIcon(getClass().getResource(ikon)));
        } catch (Exception ignored) {}
        return b;
    }

    private widget.TextBox buatText(Font f, int w) {
        widget.TextBox t = new widget.TextBox();
        t.setFont(f);
        t.setPreferredSize(new Dimension(w, 23));
        return t;
    }

    private JLabel lbl(String text, Font f) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        return l;
    }

    private void tambahBaris(JPanel panel, int row, String labelText, Component comp, Font f) {
        GridBagConstraints gl = new GridBagConstraints();
        gl.gridx = 0;
        gl.gridy = row;
        gl.anchor = GridBagConstraints.WEST;
        gl.insets = new Insets(3, 4, 3, 8);
        panel.add(lbl(labelText, f), gl);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 1;
        gc.gridy = row;
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1;
        gc.insets = new Insets(3, 4, 3, 4);
        panel.add(comp, gc);
    }

    private double angka(String s) {
        try {
            return Double.parseDouble(s == null || s.trim().equals("") ? "0" : s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }
}
