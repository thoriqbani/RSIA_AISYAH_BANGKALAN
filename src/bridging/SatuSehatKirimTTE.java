/*
  Dilarang keras menggandakan/mengcopy/menyebarkan/membajak/mendecompile
  Software ini dalam bentuk apapun tanpa seijin pembuat software
  (Khanza.Soft Media).
 */

package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import kepegawaian.DlgCariDokter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JScrollPane;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * TTE SatuSehat (Provenance + Task, ditandatangani via SatuSehat Mobile lewat scan QR) —
 * BEDA dari TTE lokal berkas_tte/DlgPassPhrase (tanda tangan PDF/BSrE lokal).
 * Lihat memory project_tte_satusehat_official_spec untuk sumber & catatan payload.
 *
 * Cakupan versi ini (diperluas 2026-08-02): DiagnosticReport Lab PK/MB/Radiologi, ServiceRequest
 * SPRI, Composition Resume Medis Rajal/Ranap/Laporan Tindakan/Laporan Anestesi, DocumentReference
 * Resep Jalan/Resep Pulang — 10 sumber dokumen total, semua sender FHIR-nya sudah ada & compile
 * bersih di THOR2 (lihat memory project_tte_satusehat_official_spec bagian "FHIR sender buildout").
 * Setiap muat*() di bawah hanya menampilkan dokumen yang SUDAH terkirim ke FHIR resource-nya
 * masing-masing (id_resource sudah terisi di tabel tracking sender) TAPI belum punya
 * Provenance/Task (belum ada baris di satu_sehat_tte) — jadi ini murni langkah lanjutan, bukan
 * pengganti sender-sender itu.
 *
 * PENTING: payload di sini mengikuti bentuk yang terdokumentasi (Postman collection resmi
 * Kemenkes + koreksi $validate), TAPI belum pernah diuji POST ke endpoint SatuSehat asli
 * dari kode ini — tidak ada akses staging untuk mengujinya. Uji dulu ke $validate/staging
 * sebelum dipakai produksi.
 */
public final class SatuSehatKirimTTE extends javax.swing.JDialog {
    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiSatuSehat api = new ApiSatuSehat();
    private final SatuSehatCekNIK cekViaSatuSehat = new SatuSehatCekNIK();
    private final SatuSehatTTEPayload payload = new SatuSehatTTEPayload();
    private final DlgCariDokter dokterPicker = new DlgCariDokter(null, false);
    private final ObjectMapper mapper = new ObjectMapper();
    private String link = "";
    private PreparedStatement ps;
    private ResultSet rs;
    private int i = 0;
    private String currentTaskId = "";
    private javax.swing.JDialog windowQR;
    private widget.Label lblQR;
    private widget.Label lblQRInfo;
    private Timer timerQR;

    public SatuSehatKirimTTE(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        this.setLocation(10, 2);
        setSize(1180, 640);

        tabMode = (DefaultTableModel) tbObat.getModel();
        // ulang definisikan model dengan tipe kolom yang benar (checkbox di kolom 0)
        DefaultTableModel model = new DefaultTableModel(null, new String[]{
            "P", "No.Rawat", "No.RM", "Nama Pasien", "Jenis", "Tipe Resource", "ID Resource",
            "ID Encounter", "Kode Dokter", "Nama Dokter", "Tanggal", "Status", "ID Provenance", "ID Task",
            "Kode DPJP", "Nama DPJP (Penandatangan)"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return colIndex == 0;
            }

            Class[] types = new Class[]{
                Boolean.class, String.class, String.class, String.class, String.class, String.class, String.class,
                String.class, String.class, String.class, String.class, String.class, String.class, String.class,
                String.class, String.class
            };

            @Override
            public Class getColumnClass(int columnIndex) {
                return types[columnIndex];
            }
        };
        tbObat.setModel(model);
        tbObat.setPreferredScrollableViewportSize(new Dimension(500, 500));
        tbObat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        for (i = 0; i < 16; i++) {
            TableColumn column = tbObat.getColumnModel().getColumn(i);
            if (i == 0) {
                column.setPreferredWidth(24);
            } else if (i == 6 || i == 7 || i == 12 || i == 13) {
                column.setPreferredWidth(220);
            } else if (i == 15) {
                column.setPreferredWidth(160);
            } else {
                column.setPreferredWidth(110);
            }
        }
        tbObat.setDefaultRenderer(Object.class, new WarnaTable());

        try {
            link = koneksiDB.URLFHIRSATUSEHAT();
        } catch (Exception e) {
            System.out.println("Notif : " + e);
        }

        buildWindowQR();
        initDatabase();

        dokterPicker.addWindowListener(new WindowListener() {
            @Override
            public void windowOpened(WindowEvent e) {}
            @Override
            public void windowClosing(WindowEvent e) {}
            @Override
            public void windowClosed(WindowEvent e) {
                if (dokterPicker.getTable().getSelectedRow() != -1) {
                    String kode = dokterPicker.getTable().getValueAt(dokterPicker.getTable().getSelectedRow(), 0).toString();
                    String nama = dokterPicker.getTable().getValueAt(dokterPicker.getTable().getSelectedRow(), 1).toString();
                    terapkanDpjpKeBarisTercentang(kode, nama);
                }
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
    }

    private void initDatabase() {
        // Pembuatan tabel dipindahkan ke create_tables_from_src.sql
    }

    /** Terapkan dokter DPJP hasil pilihan ke semua baris yang sedang tercentang (P) — jadi 1x pilih bisa untuk banyak dokumen sekaligus. */
    private void terapkanDpjpKeBarisTercentang(String kode, String nama) {
        DefaultTableModel model = getModel();
        int jml = 0;
        for (i = 0; i < model.getRowCount(); i++) {
            if (Boolean.TRUE.equals(model.getValueAt(i, 0))) {
                model.setValueAt(kode, i, 14);
                model.setValueAt(nama, i, 15);
                jml++;
            }
        }
        if (jml == 0 && tbObat.getSelectedRow() != -1) {
            model.setValueAt(kode, tbObat.getSelectedRow(), 14);
            model.setValueAt(nama, tbObat.getSelectedRow(), 15);
        }
    }

    private DefaultTableModel getModel() {
        return (DefaultTableModel) tbObat.getModel();
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {

        internalFrame1 = new widget.InternalFrame();
        Scroll = new widget.ScrollPane();
        tbObat = new widget.Table();
        jPanel3 = new widget.panelisi();
        BtnTampil = new widget.Button();
        BtnPilihSemua = new widget.Button();
        BtnPilihDokterDPJP = new widget.Button();
        BtnBuatTTE = new widget.Button();
        BtnTampilkanQR = new widget.Button();
        BtnRefreshStatus = new widget.Button();
        BtnUlangiTTE = new widget.Button();
        BtnLihatTask = new widget.Button();
        BtnLihatProvenance = new widget.Button();
        BtnKeluar = new widget.Button();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);

        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ TTE SatuSehat (Provenance + Task) ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        internalFrame1.setName("internalFrame1");
        internalFrame1.setLayout(new java.awt.BorderLayout(1, 1));

        Scroll.setName("Scroll");
        tbObat.setName("tbObat");
        Scroll.setViewportView(tbObat);
        internalFrame1.add(Scroll, java.awt.BorderLayout.CENTER);

        jPanel3.setName("jPanel3");
        jPanel3.setPreferredSize(new java.awt.Dimension(54, 54));
        jPanel3.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 9));

        BtnTampil.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        BtnTampil.setMnemonic('M');
        BtnTampil.setText("Tampil");
        BtnTampil.setToolTipText("Alt+M");
        BtnTampil.setName("BtnTampil");
        BtnTampil.setPreferredSize(new java.awt.Dimension(95, 30));
        BtnTampil.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnTampilActionPerformed(evt);
            }
        });
        jPanel3.add(BtnTampil);

        BtnPilihSemua.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/accept.png")));
        BtnPilihSemua.setMnemonic('S');
        BtnPilihSemua.setText("Pilih Semua");
        BtnPilihSemua.setToolTipText("Alt+S");
        BtnPilihSemua.setName("BtnPilihSemua");
        BtnPilihSemua.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnPilihSemua.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPilihSemuaActionPerformed(evt);
            }
        });
        jPanel3.add(BtnPilihSemua);

        BtnPilihDokterDPJP.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/190.png")));
        BtnPilihDokterDPJP.setMnemonic('D');
        BtnPilihDokterDPJP.setText("Pilih Dokter DPJP");
        BtnPilihDokterDPJP.setToolTipText("Alt+D");
        BtnPilihDokterDPJP.setName("BtnPilihDokterDPJP");
        BtnPilihDokterDPJP.setPreferredSize(new java.awt.Dimension(160, 30));
        BtnPilihDokterDPJP.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnPilihDokterDPJPActionPerformed(evt);
            }
        });
        jPanel3.add(BtnPilihDokterDPJP);

        BtnBuatTTE.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/34.png")));
        BtnBuatTTE.setMnemonic('B');
        BtnBuatTTE.setText("Buat TTE");
        BtnBuatTTE.setToolTipText("Alt+B");
        BtnBuatTTE.setName("BtnBuatTTE");
        BtnBuatTTE.setPreferredSize(new java.awt.Dimension(105, 30));
        BtnBuatTTE.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnBuatTTEActionPerformed(evt);
            }
        });
        jPanel3.add(BtnBuatTTE);

        BtnTampilkanQR.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/category.png")));
        BtnTampilkanQR.setMnemonic('Q');
        BtnTampilkanQR.setText("Tampilkan QR");
        BtnTampilkanQR.setToolTipText("Alt+Q");
        BtnTampilkanQR.setName("BtnTampilkanQR");
        BtnTampilkanQR.setPreferredSize(new java.awt.Dimension(130, 30));
        BtnTampilkanQR.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnTampilkanQRActionPerformed(evt);
            }
        });
        jPanel3.add(BtnTampilkanQR);

        BtnRefreshStatus.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/refresh.png")));
        BtnRefreshStatus.setMnemonic('R');
        BtnRefreshStatus.setText("Refresh Status");
        BtnRefreshStatus.setToolTipText("Alt+R");
        BtnRefreshStatus.setName("BtnRefreshStatus");
        BtnRefreshStatus.setPreferredSize(new java.awt.Dimension(135, 30));
        BtnRefreshStatus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnRefreshStatusActionPerformed(evt);
            }
        });
        jPanel3.add(BtnRefreshStatus);

        BtnUlangiTTE.setText("Ulangi TTE");
        BtnUlangiTTE.setToolTipText("Buat ulang permintaan tanda tangan untuk dokumen yang ditolak dokter");
        BtnUlangiTTE.setName("BtnUlangiTTE");
        BtnUlangiTTE.setPreferredSize(new java.awt.Dimension(110, 30));
        BtnUlangiTTE.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnUlangiTTEActionPerformed(evt);
            }
        });
        jPanel3.add(BtnUlangiTTE);

        BtnLihatTask.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/preview-16x16.png")));
        BtnLihatTask.setMnemonic('T');
        BtnLihatTask.setText("Lihat Task");
        BtnLihatTask.setToolTipText("Alt+T");
        BtnLihatTask.setName("BtnLihatTask");
        BtnLihatTask.setPreferredSize(new java.awt.Dimension(115, 30));
        BtnLihatTask.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnLihatTaskActionPerformed(evt);
            }
        });
        jPanel3.add(BtnLihatTask);

        BtnLihatProvenance.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/file-edit-16x16.png")));
        BtnLihatProvenance.setMnemonic('P');
        BtnLihatProvenance.setText("Provenance");
        BtnLihatProvenance.setToolTipText("Alt+P");
        BtnLihatProvenance.setName("BtnLihatProvenance");
        BtnLihatProvenance.setPreferredSize(new java.awt.Dimension(120, 30));
        BtnLihatProvenance.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnLihatProvenanceActionPerformed(evt);
            }
        });
        jPanel3.add(BtnLihatProvenance);

        BtnKeluar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/picture/exit.png")));
        BtnKeluar.setMnemonic('K');
        BtnKeluar.setText("Keluar");
        BtnKeluar.setToolTipText("Alt+K");
        BtnKeluar.setName("BtnKeluar");
        BtnKeluar.setPreferredSize(new java.awt.Dimension(95, 30));
        BtnKeluar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                BtnKeluarActionPerformed(evt);
            }
        });
        jPanel3.add(BtnKeluar);

        internalFrame1.add(jPanel3, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(internalFrame1, java.awt.BorderLayout.CENTER);
        pack();
    }

    private void buildWindowQR() {
        windowQR = new javax.swing.JDialog();
        windowQR.setModal(false);
        windowQR.setUndecorated(true);
        windowQR.setSize(340, 420);
        widget.InternalFrame frame = new widget.InternalFrame();
        frame.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)), "::[ Scan QR di SatuSehat Mobile ]::", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 0, 11), new java.awt.Color(50, 50, 50)));
        frame.setLayout(new java.awt.BorderLayout());
        lblQR = new widget.Label();
        lblQR.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        frame.add(lblQR, java.awt.BorderLayout.CENTER);
        lblQRInfo = new widget.Label();
        lblQRInfo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblQRInfo.setText("Task: -");
        frame.add(lblQRInfo, java.awt.BorderLayout.PAGE_END);
        windowQR.getContentPane().add(frame, java.awt.BorderLayout.CENTER);
        windowQR.setLocationRelativeTo(internalFrame1);

        // Panduan Teknis TTE Kemenkes v1.1 (Flow 2a): token QR berlaku (TTL) 3 detik; hanya timestamp QR yang berubah, Task tetap.
        timerQR = new Timer(3000, evt -> refreshQRImage());
    }

    private void refreshQRImage() {
        if (currentTaskId.isEmpty()) {
            return;
        }
        long epoch = System.currentTimeMillis() / 1000L;
        String content = payload.qrContent(currentTaskId, epoch);
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 300, 300);
            BufferedImage img = MatrixToImageWriter.toBufferedImage(matrix);
            lblQR.setIcon(new ImageIcon(img));
            lblQRInfo.setText("Task: " + currentTaskId);
        } catch (WriterException e) {
            System.out.println("Notif QR : " + e);
        }
    }

    private void BtnTampilActionPerformed(java.awt.event.ActionEvent evt) {
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tampil();
        this.setCursor(Cursor.getDefaultCursor());
    }

    private void BtnPilihSemuaActionPerformed(java.awt.event.ActionEvent evt) {
        DefaultTableModel model = getModel();
        for (i = 0; i < model.getRowCount(); i++) {
            model.setValueAt(true, i, 0);
        }
    }

    /** Ganti dokter DPJP (penandatangan Task.owner) untuk baris tercentang — dipakai kalau ada DPJP baru/susulan
     * yang belum sempat masuk ke dpjp_ranap saat data ini dimuat, atau kalau mau pilih DPJP lain dari daftar. */
    private void BtnPilihDokterDPJPActionPerformed(java.awt.event.ActionEvent evt) {
        dokterPicker.setSize(internalFrame1.getWidth() - 40, internalFrame1.getHeight() - 40);
        dokterPicker.setLocationRelativeTo(internalFrame1);
        dokterPicker.setVisible(true);
    }

    private void BtnKeluarActionPerformed(java.awt.event.ActionEvent evt) {
        if (timerQR != null) {
            timerQR.stop();
        }
        if (windowQR != null) {
            windowQR.dispose();
        }
        dispose();
    }

    /** Muat semua dokumen (10 jenis) yang sudah punya FHIR resource tapi belum ada di satu_sehat_tte. */
    private void tampil() {
        Valid.tabelKosong(getModel());
        muatLabPK();
        muatLabMB();
        muatRadiologi();
        muatSPRI();
        muatResumeMedisRajal();
        muatResumeMedisRanap();
        muatLaporanTindakan();
        muatLaporanAnestesi();
        muatResepJalan();
        muatResepPulang();
        muatSudahDibuat();
    }

    /** Dokumen yang TTE-nya sudah dibuat (Requested/Diproses/Rejected/Signed), supaya statusnya bisa di-refresh kapan pun, bukan hanya di sesi pembuatan. */
    private void muatSudahDibuat() {
        try {
            ps = koneksi.prepareStatement(
                "select t.no_rawat,ifnull(rp.no_rkm_medis,'') no_rkm_medis,ifnull(p.nm_pasien,'') nm_pasien,t.jenis,t.tipe_resource,t.id_resource,"+
                "ifnull(se.id_encounter,'') id_encounter,date_format(t.tgl_buat,'%Y-%m-%d') tgl,t.status,ifnull(t.id_provenance,'') id_provenance,ifnull(t.id_task,'') id_task "+
                "from satu_sehat_tte t left join reg_periksa rp on rp.no_rawat=t.no_rawat left join pasien p on p.no_rkm_medis=rp.no_rkm_medis "+
                "left join satu_sehat_encounter se on se.no_rawat=t.no_rawat order by t.tgl_buat desc limit 500"
            );
            rs = ps.executeQuery();
            while (rs.next()) {
                getModel().addRow(new Object[]{
                    false, rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                    rs.getString("jenis"), rs.getString("tipe_resource"), rs.getString("id_resource"), rs.getString("id_encounter"),
                    "", "", rs.getString("tgl"), rs.getString("status"), rs.getString("id_provenance"), rs.getString("id_task"),
                    "", ""
                });
            }
        } catch (Exception e) {
            System.out.println("Notif muatSudahDibuat : " + e);
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
    }

    private void muatLabPK() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,periksa_lab.kd_dokter,pegawai.nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_diagnosticreport_lab.id_diagnosticreport,permintaan_lab.tgl_hasil "+
                "from satu_sehat_diagnosticreport_lab "+
                "inner join permintaan_lab on satu_sehat_diagnosticreport_lab.noorder=permintaan_lab.noorder "+
                "inner join reg_periksa on reg_periksa.no_rawat=permintaan_lab.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "inner join periksa_lab on periksa_lab.no_rawat=permintaan_lab.no_rawat and periksa_lab.tgl_periksa=permintaan_lab.tgl_hasil and periksa_lab.jam=permintaan_lab.jam_hasil "+
                "inner join pegawai on periksa_lab.kd_dokter=pegawai.nik "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_diagnosticreport_lab.id_diagnosticreport "+
                "where satu_sehat_diagnosticreport_lab.id_diagnosticreport<>'' and satu_sehat_tte.id_resource is null "+
                "group by satu_sehat_diagnosticreport_lab.id_diagnosticreport"
            );
            eksekusiMuat("Lab PK");
        } catch (Exception e) {
            System.out.println("Notif muatLabPK : " + e);
        }
    }

    private void muatLabMB() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,periksa_lab.kd_dokter,pegawai.nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_diagnosticreport_lab_mb.id_diagnosticreport,permintaan_labmb.tgl_hasil "+
                "from satu_sehat_diagnosticreport_lab_mb "+
                "inner join permintaan_labmb on satu_sehat_diagnosticreport_lab_mb.noorder=permintaan_labmb.noorder "+
                "inner join reg_periksa on reg_periksa.no_rawat=permintaan_labmb.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "inner join periksa_lab on periksa_lab.no_rawat=permintaan_labmb.no_rawat and periksa_lab.tgl_periksa=permintaan_labmb.tgl_hasil and periksa_lab.jam=permintaan_labmb.jam_hasil "+
                "inner join pegawai on periksa_lab.kd_dokter=pegawai.nik "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_diagnosticreport_lab_mb.id_diagnosticreport "+
                "where satu_sehat_diagnosticreport_lab_mb.id_diagnosticreport<>'' and satu_sehat_tte.id_resource is null "+
                "group by satu_sehat_diagnosticreport_lab_mb.id_diagnosticreport"
            );
            eksekusiMuat("Lab MB");
        } catch (Exception e) {
            System.out.println("Notif muatLabMB : " + e);
        }
    }

    private void muatRadiologi() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,periksa_radiologi.kd_dokter,pegawai.nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_diagnosticreport_radiologi.id_diagnosticreport,permintaan_radiologi.tgl_hasil "+
                "from satu_sehat_diagnosticreport_radiologi "+
                "inner join permintaan_radiologi on satu_sehat_diagnosticreport_radiologi.noorder=permintaan_radiologi.noorder "+
                "inner join reg_periksa on reg_periksa.no_rawat=permintaan_radiologi.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "inner join periksa_radiologi on periksa_radiologi.no_rawat=permintaan_radiologi.no_rawat and periksa_radiologi.tgl_periksa=permintaan_radiologi.tgl_hasil and periksa_radiologi.jam=permintaan_radiologi.jam_hasil "+
                "inner join pegawai on periksa_radiologi.kd_dokter=pegawai.nik "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_diagnosticreport_radiologi.id_diagnosticreport "+
                "where satu_sehat_diagnosticreport_radiologi.id_diagnosticreport<>'' and satu_sehat_tte.id_resource is null "+
                "group by satu_sehat_diagnosticreport_radiologi.id_diagnosticreport"
            );
            eksekusiMuat("Radiologi");
        } catch (Exception e) {
            System.out.println("Notif muatRadiologi : " + e);
        }
    }

    /** ServiceRequest SPRI — sumber satu_sehat_spri (diisi SatuSehatKirimSPRI.java). */
    private void muatSPRI() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,reg_periksa.kd_dokter,pegawai.nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_spri.id_servicerequest as id_resource,bridging_surat_pri_bpjs.tgl_surat as tgl "+
                "from satu_sehat_spri "+
                "inner join bridging_surat_pri_bpjs on bridging_surat_pri_bpjs.no_surat=satu_sehat_spri.no_surat "+
                "inner join reg_periksa on reg_periksa.no_rawat=bridging_surat_pri_bpjs.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join pegawai on pegawai.nik=reg_periksa.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_spri.id_servicerequest "+
                "where satu_sehat_spri.id_servicerequest is not null and satu_sehat_spri.id_servicerequest<>'' and satu_sehat_tte.id_resource is null "+
                "group by satu_sehat_spri.no_surat"
            );
            eksekusiMuatGeneric("SPRI", "ServiceRequest");
        } catch (Exception e) {
            System.out.println("Notif muatSPRI : " + e);
        }
    }

    /** Composition Resume Medis Rawat Jalan — sumber satu_sehat_rme_rawat_jalan (diisi SatuSehatKirimResumeMedisRajal.java). */
    private void muatResumeMedisRajal() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,resume_pasien.kd_dokter,dokter.nm_dokter as nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_rme_rawat_jalan.id_composition as id_resource,reg_periksa.tgl_registrasi as tgl "+
                "from satu_sehat_rme_rawat_jalan "+
                "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_rme_rawat_jalan.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join resume_pasien on resume_pasien.no_rawat=reg_periksa.no_rawat "+
                "inner join dokter on dokter.kd_dokter=resume_pasien.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_rme_rawat_jalan.id_composition "+
                "where satu_sehat_rme_rawat_jalan.id_composition is not null and satu_sehat_rme_rawat_jalan.id_composition<>'' and satu_sehat_tte.id_resource is null"
            );
            eksekusiMuatGeneric("Resume Medis Rajal", "Composition");
        } catch (Exception e) {
            System.out.println("Notif muatResumeMedisRajal : " + e);
        }
    }

    /** Composition Resume Medis Rawat Inap — sumber satu_sehat_rme_rawat_inap (diisi SatuSehatKirimResumeMedisRanap.java). */
    private void muatResumeMedisRanap() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,resume_pasien_ranap.kd_dokter,dokter.nm_dokter as nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_rme_rawat_inap.id_composition as id_resource,reg_periksa.tgl_registrasi as tgl "+
                "from satu_sehat_rme_rawat_inap "+
                "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_rme_rawat_inap.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join resume_pasien_ranap on resume_pasien_ranap.no_rawat=reg_periksa.no_rawat "+
                "inner join dokter on dokter.kd_dokter=resume_pasien_ranap.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_rme_rawat_inap.id_composition "+
                "where satu_sehat_rme_rawat_inap.id_composition is not null and satu_sehat_rme_rawat_inap.id_composition<>'' and satu_sehat_tte.id_resource is null"
            );
            eksekusiMuatGeneric("Resume Medis Ranap", "Composition");
        } catch (Exception e) {
            System.out.println("Notif muatResumeMedisRanap : " + e);
        }
    }

    /** Composition Laporan Tindakan — sumber satu_sehat_laporan_tindakan (diisi SatuSehatKirimLaporanTindakan.java). */
    private void muatLaporanTindakan() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,laporan_tindakan.kd_dokter,dokter.nm_dokter as nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_laporan_tindakan.id_composition as id_resource,laporan_tindakan.tanggal as tgl "+
                "from satu_sehat_laporan_tindakan "+
                "inner join laporan_tindakan on laporan_tindakan.no_rawat=satu_sehat_laporan_tindakan.no_rawat and laporan_tindakan.tanggal=satu_sehat_laporan_tindakan.tanggal "+
                "inner join reg_periksa on reg_periksa.no_rawat=laporan_tindakan.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join dokter on dokter.kd_dokter=laporan_tindakan.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_laporan_tindakan.id_composition "+
                "where satu_sehat_laporan_tindakan.id_composition is not null and satu_sehat_laporan_tindakan.id_composition<>'' and satu_sehat_tte.id_resource is null"
            );
            eksekusiMuatGeneric("Laporan Tindakan", "Composition");
        } catch (Exception e) {
            System.out.println("Notif muatLaporanTindakan : " + e);
        }
    }

    /** Composition Laporan Anestesi — sumber satu_sehat_laporan_anestesi (diisi SatuSehatKirimLaporanAnestesi.java). */
    private void muatLaporanAnestesi() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,laporananastesi.kd_dokter,dokter.nm_dokter as nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_laporan_anestesi.id_composition as id_resource,laporananastesi.tanggal as tgl "+
                "from satu_sehat_laporan_anestesi "+
                "inner join laporananastesi on laporananastesi.no_rawat=satu_sehat_laporan_anestesi.no_rawat "+
                "inner join reg_periksa on reg_periksa.no_rawat=laporananastesi.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join dokter on dokter.kd_dokter=laporananastesi.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_laporan_anestesi.id_composition "+
                "where satu_sehat_laporan_anestesi.id_composition is not null and satu_sehat_laporan_anestesi.id_composition<>'' and satu_sehat_tte.id_resource is null"
            );
            eksekusiMuatGeneric("Laporan Anestesi", "Composition");
        } catch (Exception e) {
            System.out.println("Notif muatLaporanAnestesi : " + e);
        }
    }

    /** DocumentReference Resep Obat Jalan — sumber satu_sehat_resep_jalan (diisi SatuSehatKirimResepJalan.java). */
    private void muatResepJalan() {
        try {
            ps = koneksi.prepareStatement(
                "select min(reg_periksa.no_rawat) as no_rawat,min(reg_periksa.no_rkm_medis) as no_rkm_medis,min(pasien.nm_pasien) as nm_pasien,"+
                "min(resep_obat.kd_dokter) as kd_dokter,min(dokter.nm_dokter) as nama,"+
                "min(satu_sehat_encounter.id_encounter) as id_encounter,satu_sehat_resep_jalan.id_documentreference as id_resource,min(resep_obat.tgl_perawatan) as tgl "+
                "from satu_sehat_resep_jalan "+
                "inner join resep_obat on resep_obat.no_resep=satu_sehat_resep_jalan.no_resep "+
                "inner join reg_periksa on reg_periksa.no_rawat=resep_obat.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "inner join dokter on dokter.kd_dokter=resep_obat.kd_dokter "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_resep_jalan.id_documentreference "+
                "where satu_sehat_resep_jalan.id_documentreference is not null and satu_sehat_resep_jalan.id_documentreference<>'' and satu_sehat_tte.id_resource is null "+
                "group by satu_sehat_resep_jalan.no_resep"
            );
            eksekusiMuatGeneric("Resep Jalan", "DocumentReference");
        } catch (Exception e) {
            System.out.println("Notif muatResepJalan : " + e);
        }
    }

    /** DocumentReference Resep Obat Pulang — sumber satu_sehat_resep_pulang (diisi SatuSehatKirimResepPulang.java).
     * resep_pulang tidak punya kolom dokter sendiri, jadi dokter di sini diambil dari dpjp_ranap
     * (sama seperti sender-nya) — bisa jadi requester dan DPJP kebetulan sama orangnya di baris ini. */
    private void muatResepPulang() {
        try {
            ps = koneksi.prepareStatement(
                "select reg_periksa.no_rawat,reg_periksa.no_rkm_medis,pasien.nm_pasien,"+
                "ifnull((select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=satu_sehat_resep_pulang.no_rawat limit 1),'') as kd_dokter,"+
                "ifnull(dokter.nm_dokter,'') as nama,"+
                "satu_sehat_encounter.id_encounter,satu_sehat_resep_pulang.id_documentreference as id_resource,"+
                "(select min(resep_pulang.tanggal) from resep_pulang where resep_pulang.no_rawat=satu_sehat_resep_pulang.no_rawat) as tgl "+
                "from satu_sehat_resep_pulang "+
                "inner join reg_periksa on reg_periksa.no_rawat=satu_sehat_resep_pulang.no_rawat "+
                "inner join pasien on reg_periksa.no_rkm_medis=pasien.no_rkm_medis "+
                "left join dokter on dokter.kd_dokter=(select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=satu_sehat_resep_pulang.no_rawat limit 1) "+
                "inner join satu_sehat_encounter on satu_sehat_encounter.no_rawat=reg_periksa.no_rawat "+
                "left join satu_sehat_tte on satu_sehat_tte.id_resource=satu_sehat_resep_pulang.id_documentreference "+
                "where satu_sehat_resep_pulang.id_documentreference is not null and satu_sehat_resep_pulang.id_documentreference<>'' and satu_sehat_tte.id_resource is null"
            );
            eksekusiMuatGeneric("Resep Pulang", "DocumentReference");
        } catch (Exception e) {
            System.out.println("Notif muatResepPulang : " + e);
        }
    }

    /** Versi generik eksekusiMuat (bukan cuma DiagnosticReport) — dipakai 7 muat*() baru di atas,
     * mengharapkan alias kolom seragam: no_rawat, no_rkm_medis, nm_pasien, kd_dokter, nama, id_encounter,
     * id_resource, tgl. eksekusiMuat(String) yang lama TIDAK diubah/dihapus (dipakai LabPK/LabMB/Radiologi,
     * kolomnya beda nama: id_diagnosticreport/tgl_hasil) — biar kode yang sudah jalan tidak disentuh. */
    private void eksekusiMuatGeneric(String jenis, String tipeResource) {
        try {
            rs = ps.executeQuery();
            while (rs.next()) {
                String noRawat = rs.getString("no_rawat");
                String kdDpjp = Sequel.cariIsi("select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=? limit 1", noRawat);
                String nmDpjp = "";
                if (kdDpjp != null && !kdDpjp.isEmpty()) {
                    nmDpjp = Sequel.cariIsi("select dokter.nm_dokter from dokter where dokter.kd_dokter=?", kdDpjp);
                } else {
                    kdDpjp = rs.getString("kd_dokter");
                    nmDpjp = rs.getString("nama");
                }
                getModel().addRow(new Object[]{
                    false, noRawat, rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                    jenis, tipeResource, rs.getString("id_resource"), rs.getString("id_encounter"),
                    rs.getString("kd_dokter"), rs.getString("nama"), rs.getString("tgl"), "Belum Dibuat", "", "",
                    kdDpjp, nmDpjp
                });
            }
        } catch (Exception e) {
            System.out.println("Notif eksekusiMuatGeneric : " + e);
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
    }

    private void eksekusiMuat(String jenis) {
        try {
            rs = ps.executeQuery();
            while (rs.next()) {
                String noRawat = rs.getString("no_rawat");
                // Default DPJP diambil dari dpjp_ranap (bisa ada >1 DPJP per no_rawat, termasuk DPJP susulan
                // yang baru ditambahkan lewat DlgDpjp) — kalau kosong, jatuh balik ke dokter pemeriksa.
                // User tetap bisa timpa lewat tombol "Pilih Dokter DPJP" sebelum klik "Buat TTE".
                String kdDpjp = Sequel.cariIsi("select dpjp_ranap.kd_dokter from dpjp_ranap where dpjp_ranap.no_rawat=? limit 1", noRawat);
                String nmDpjp = "";
                if (kdDpjp != null && !kdDpjp.isEmpty()) {
                    nmDpjp = Sequel.cariIsi("select dokter.nm_dokter from dokter where dokter.kd_dokter=?", kdDpjp);
                } else {
                    kdDpjp = rs.getString("kd_dokter");
                    nmDpjp = rs.getString("nama");
                }
                getModel().addRow(new Object[]{
                    false, noRawat, rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                    jenis, "DiagnosticReport", rs.getString("id_diagnosticreport"), rs.getString("id_encounter"),
                    rs.getString("kd_dokter"), rs.getString("nama"), rs.getString("tgl_hasil"), "Belum Dibuat", "", "",
                    kdDpjp, nmDpjp
                });
            }
        } catch (Exception e) {
            System.out.println("Notif eksekusiMuat : " + e);
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
    }

    /** Kelompokkan baris tercentang per no_rawat (1 Task per Encounter, bulk-by-Encounter). */
    private void BtnBuatTTEActionPerformed(java.awt.event.ActionEvent evt) {
        DefaultTableModel model = getModel();
        Map<String, List<Integer>> grupPerNoRawat = new LinkedHashMap<>();
        for (i = 0; i < model.getRowCount(); i++) {
            if (Boolean.TRUE.equals(model.getValueAt(i, 0)) && "Belum Dibuat".equals(String.valueOf(model.getValueAt(i, 11)))) {
                String noRawat = model.getValueAt(i, 1).toString();
                grupPerNoRawat.computeIfAbsent(noRawat, k -> new ArrayList<>()).add(i);
            }
        }
        if (grupPerNoRawat.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Maaf, pilih dulu dokumen yang mau dibuatkan TTE...!!");
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
        String authoredOn = isoFmt.format(new Date());
        Map<String, Boolean> eligibleCache = new java.util.HashMap<>();
        for (Map.Entry<String, List<Integer>> grup : grupPerNoRawat.entrySet()) {
            String noRawat = grup.getKey();
            List<Integer> baris = grup.getValue();
            String[] uuidProv = new String[baris.size()];
            String[] tipeResource = new String[baris.size()];
            String[] idResource = new String[baris.size()];
            String idEncounter = model.getValueAt(baris.get(0), 7).toString();
            // requester = dokter/petugas pemeriksa yang "meminta" TTE dibuat; owner = DPJP yang menandatangani
            // (kolom Kode DPJP — default dari dpjp_ranap, bisa ditimpa lewat "Pilih Dokter DPJP" kalau ada
            // DPJP baru/susulan yang belum sempat masuk dpjp_ranap saat data dimuat).
            String kodeDokterRequester = model.getValueAt(baris.get(0), 8).toString();
            String kodeDokterOwner = model.getValueAt(baris.get(0), 14).toString();
            for (int k = 0; k < baris.size(); k++) {
                uuidProv[k] = UUID.randomUUID().toString();
                tipeResource[k] = model.getValueAt(baris.get(k), 5).toString();
                idResource[k] = model.getValueAt(baris.get(k), 6).toString();
            }
            String uuidTask = UUID.randomUUID().toString();
            String idPraktisiRequester = cariIdPraktisiAman(kodeDokterRequester);
            String idPraktisiOwner = cariIdPraktisiAman(kodeDokterOwner);
            if (idPraktisiRequester.isEmpty()) {
                JOptionPane.showMessageDialog(null, "Maaf, dokter/petugas pemeriksa dengan kode " + kodeDokterRequester + " belum ada ID Praktisi SatuSehat. Lewati kunjungan " + noRawat + ".");
                continue;
            }
            if (idPraktisiOwner.isEmpty()) {
                JOptionPane.showMessageDialog(null, "Maaf, DPJP dengan kode " + kodeDokterOwner + " belum ada ID Praktisi SatuSehat (atau belum ada DPJP tercatat). "
                        + "Pilih DPJP lewat tombol \"Pilih Dokter DPJP\" dulu untuk kunjungan " + noRawat + ".");
                continue;
            }
            Boolean isEligible = eligibleCache.get(idPraktisiOwner);
            if (isEligible == null) {
                boolean roleOk = cekViaSatuSehat.cekPractitionerRoleEligible(idPraktisiOwner);
                if (!roleOk) {
                    int pilih = JOptionPane.showConfirmDialog(
                        null,
                        "Praktisi DPJP (ID: " + idPraktisiOwner + ") belum terdaftar/eligible PractitionerRole TTE di SISDMK untuk organisasi ini.\nTetap lanjutkan pembuatan Bundle TTE?",
                        "Cek PractitionerRole TTE",
                        JOptionPane.YES_NO_OPTION
                    );
                    roleOk = (pilih == JOptionPane.YES_OPTION);
                }
                eligibleCache.put(idPraktisiOwner, roleOk);
                isEligible = roleOk;
            }
            if (!isEligible) {
                continue;
            }
            String docName = model.getValueAt(baris.get(0), 4).toString();
            if (baris.size() > 1) {
                docName = docName + " (+" + (baris.size() - 1) + " dokumen)";
            }
            String bundleJson = payload.buildBundleTransaction(uuidTask, uuidProv, tipeResource, idResource, idEncounter, idPraktisiRequester, idPraktisiOwner, authoredOn, koneksiDB.IDSATUSEHAT(), docName);
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
                HttpEntity requestEntity = new HttpEntity(bundleJson, headers);
                System.out.println("URL Bundle TTE : " + link);
                System.out.println("Request JSON : " + bundleJson);
                String respBody = api.getRest().exchange(link, HttpMethod.POST, requestEntity, String.class).getBody();
                System.out.println("Result JSON : " + respBody);
                String[] idProvHasil = payload.idBerurutan(respBody, "Provenance");
                String[] idTaskHasil = payload.idBerurutan(respBody, "Task");
                String idTaskJadi = idTaskHasil.length > 0 ? idTaskHasil[0] : "";
                if (idProvHasil.length == baris.size() && !idTaskJadi.isEmpty()) {
                    List<String> gagalSimpanLokal = new ArrayList<>();
                    for (int k = 0; k < baris.size(); k++) {
                        boolean tersimpan = simpanSatuSehatTte(noRawat, model.getValueAt(baris.get(k), 4).toString(), tipeResource[k], idResource[k], idProvHasil[k], idTaskJadi);
                        if (!tersimpan) {
                            gagalSimpanLokal.add(model.getValueAt(baris.get(k), 4).toString() + " (ID Resource " + idResource[k] + ")");
                        }
                        // Provenance/Task tetap dicatat di UI meski insert lokal gagal — Bundle SUDAH terkirim
                        // ke SatuSehat, jadi statusnya memang "Requested" secara nyata. Kalau baris ini dibiarkan
                        // tampak "belum" di sini, pengguna bisa kirim ulang dan bikin dobel di server SatuSehat.
                        model.setValueAt(idProvHasil[k], baris.get(k), 12);
                        model.setValueAt(idTaskJadi, baris.get(k), 13);
                        model.setValueAt("Requested", baris.get(k), 11);
                        model.setValueAt(false, baris.get(k), 0);
                    }
                    currentTaskId = idTaskJadi;
                    if (!gagalSimpanLokal.isEmpty()) {
                        JOptionPane.showMessageDialog(null, "PENTING: Bundle untuk kunjungan " + noRawat + " SUDAH berhasil terkirim ke SatuSehat, "
                                + "tapi catatan lokal (satu_sehat_tte) gagal disimpan untuk:\n" + String.join("\n", gagalSimpanLokal)
                                + "\n\nJANGAN klik \"Buat TTE\" lagi untuk dokumen ini di kunjungan ini — akan terkirim dobel ke SatuSehat. "
                                + "Catat ID Provenance/Task dari console lalu masukkan manual ke tabel satu_sehat_tte.");
                    }
                } else {
                    JOptionPane.showMessageDialog(null, "Gagal membaca respons Bundle untuk kunjungan " + noRawat + ". Cek console untuk detail JSON.");
                }
            } catch (Exception e) {
                System.out.println("Notifikasi Bundle TTE : " + e);
                JOptionPane.showMessageDialog(null, "Gagal kirim Bundle TTE untuk kunjungan " + noRawat + " : " + e.getMessage());
            }
        }
        this.setCursor(Cursor.getDefaultCursor());
    }

    private String cariIdPraktisiAman(String kodeDokter) {
        if (kodeDokter == null || kodeDokter.isEmpty()) {
            return "";
        }
        try {
            String id = cekViaSatuSehat.tampilIDParktisi(kodeDokter);
            return id == null ? "" : id;
        } catch (Exception e) {
            return "";
        }
    }

    private boolean simpanSatuSehatTte(String noRawat, String jenis, String tipeResource, String idResource, String idProvenance, String idTask) {
        try {
            PreparedStatement psIns = koneksi.prepareStatement(
                "insert into satu_sehat_tte (no_rawat,jenis,tipe_resource,id_resource,id_provenance,id_task,status,tgl_buat) "+
                "values (?,?,?,?,?,?,?,now())"
            );
            try {
                psIns.setString(1, noRawat);
                psIns.setString(2, jenis);
                psIns.setString(3, tipeResource);
                psIns.setString(4, idResource);
                psIns.setString(5, idProvenance);
                psIns.setString(6, idTask);
                psIns.setString(7, "Requested");
                psIns.executeUpdate();
                return true;
            } finally {
                psIns.close();
            }
        } catch (Exception e) {
            System.out.println("Notif simpanSatuSehatTte : " + e);
            return false;
        }
    }

    private void BtnTampilkanQRActionPerformed(java.awt.event.ActionEvent evt) {
        int row = tbObat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Maaf, pilih dulu salah satu baris yang sudah dibuatkan TTE...!!");
            return;
        }
        String idTask = getModel().getValueAt(row, 13).toString();
        if (idTask.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Baris ini belum dibuatkan TTE — klik \"Buat TTE\" dulu.");
            return;
        }
        currentTaskId = idTask;
        refreshQRImage();
        if (timerQR != null) {
            timerQR.start();
        }
        windowQR.setAlwaysOnTop(true);
        windowQR.setLocationRelativeTo(internalFrame1);
        windowQR.setVisible(true);
    }

    private void BtnRefreshStatusActionPerformed(java.awt.event.ActionEvent evt) {
        int row = tbObat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Maaf, pilih dulu salah satu baris...!!");
            return;
        }
        DefaultTableModel model = getModel();
        String idProvenance = model.getValueAt(row, 12).toString();
        if (idProvenance.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Baris ini belum dibuatkan TTE.");
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity requestEntity = new HttpEntity(headers);
            String respBody = api.getRest().exchange(link + "/Provenance/" + idProvenance, HttpMethod.GET, requestEntity, String.class).getBody();
            boolean sudah = payload.sudahDitandatangani(respBody);
            String statusBaru = sudah ? "Signed" : "Requested";
            if (!sudah) {
                // Panduan Teknis TTE: Task bisa in-progress (dokter sedang meninjau) atau rejected (dokter menolak)
                String idTaskCek = model.getValueAt(row, 13).toString();
                if (!idTaskCek.isEmpty()) {
                    try {
                        String taskBody = api.getRest().exchange(link + "/Task/" + idTaskCek, HttpMethod.GET, requestEntity, String.class).getBody();
                        String stTask = payload.statusTask(taskBody);
                        if (stTask.equals("rejected")) {
                            statusBaru = "Rejected";
                        } else if (stTask.equals("in-progress")) {
                            statusBaru = "Diproses";
                        }
                    } catch (Exception te) {
                        System.out.println("Notif cek status Task : " + te);
                    }
                }
            }
            model.setValueAt(statusBaru, row, 11);
            try {
                PreparedStatement psUpd = koneksi.prepareStatement(
                    "update satu_sehat_tte set status=?,tgl_tte=" + (sudah ? "now()" : "tgl_tte") + " where id_resource=?"
                );
                try {
                    psUpd.setString(1, statusBaru);
                    psUpd.setString(2, model.getValueAt(row, 6).toString());
                    psUpd.executeUpdate();
                } finally {
                    psUpd.close();
                }
            } catch (Exception e) {
                System.out.println("Notif update status : " + e);
            }
            String pesanStatus = sudah ? "Dokumen sudah ditandatangani."
                    : (statusBaru.equals("Rejected") ? "Dokter MENOLAK dokumen ini. Klik Ulangi TTE untuk membuat permintaan tanda tangan baru."
                    : (statusBaru.equals("Diproses") ? "Sedang diproses: dokter sedang meninjau dokumen di SatuSehat Mobile."
                    : "Belum ditandatangani — silakan scan QR dulu di SatuSehat Mobile."));
            JOptionPane.showMessageDialog(null, pesanStatus);
        } catch (Exception e) {
            System.out.println("Notif refresh status : " + e);
            JOptionPane.showMessageDialog(null, "Gagal cek status : " + e.getMessage());
        }
        this.setCursor(Cursor.getDefaultCursor());
    }

    /** Dokumen yang ditolak dokter: hapus catatan lokalnya supaya muncul lagi sebagai "Belum Dibuat" dan bisa dibuatkan Provenance + Task baru. */
    private void BtnUlangiTTEActionPerformed(java.awt.event.ActionEvent evt) {
        int row = tbObat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Maaf, pilih dulu salah satu baris...!!");
            return;
        }
        DefaultTableModel model = getModel();
        if (!"Rejected".equals(String.valueOf(model.getValueAt(row, 11)))) {
            JOptionPane.showMessageDialog(null, "Ulangi TTE hanya untuk dokumen berstatus Rejected. Klik Refresh Status dulu untuk memastikan statusnya.");
            return;
        }
        if (JOptionPane.showConfirmDialog(null, "Dokter menolak dokumen ini. Buat permintaan tanda tangan baru?", "Ulangi TTE", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try (PreparedStatement psDel = koneksi.prepareStatement("delete from satu_sehat_tte where no_rawat=? and id_resource=?")) {
            psDel.setString(1, model.getValueAt(row, 1).toString());
            psDel.setString(2, model.getValueAt(row, 6).toString());
            psDel.executeUpdate();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal menyiapkan ulang: " + e.getMessage());
            return;
        }
        tampil();
        JOptionPane.showMessageDialog(null, "Dokumen kembali ke daftar Belum Dibuat. Pilih lalu klik Buat TTE.");
    }

    private void BtnLihatTaskActionPerformed(java.awt.event.ActionEvent evt) {
        tampilkanJson("Task", 13);
    }

    private void BtnLihatProvenanceActionPerformed(java.awt.event.ActionEvent evt) {
        tampilkanJson("Provenance", 12);
    }

    private void tampilkanJson(String tipe, int kolomId) {
        int row = tbObat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(null, "Maaf, pilih dulu salah satu baris...!!");
            return;
        }
        String id = getModel().getValueAt(row, kolomId).toString();
        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Baris ini belum dibuatkan TTE.");
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.add("Authorization", "Bearer " + api.TokenSatuSehat());
            HttpEntity requestEntity = new HttpEntity(headers);
            String respBody = api.getRest().exchange(link + "/" + tipe + "/" + id, HttpMethod.GET, requestEntity, String.class).getBody();
            JsonNode node = mapper.readTree(respBody);
            String pretty = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);
            JTextArea area = new JTextArea(pretty, 25, 70);
            area.setEditable(false);
            JOptionPane.showMessageDialog(null, new JScrollPane(area), "::[ " + tipe + " " + id + " ]::", JOptionPane.PLAIN_MESSAGE);
        } catch (Exception e) {
            System.out.println("Notif tampilkanJson : " + e);
            JOptionPane.showMessageDialog(null, "Gagal ambil " + tipe + " : " + e.getMessage());
        }
        this.setCursor(Cursor.getDefaultCursor());
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> {
            SatuSehatKirimTTE dialog = new SatuSehatKirimTTE(new javax.swing.JFrame(), true);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    System.exit(0);
                }
            });
            dialog.setVisible(true);
        });
    }

    private widget.Button BtnTampil;
    private widget.Button BtnPilihSemua;
    private widget.Button BtnPilihDokterDPJP;
    private widget.Button BtnBuatTTE;
    private widget.Button BtnTampilkanQR;
    private widget.Button BtnRefreshStatus;
    private widget.Button BtnUlangiTTE;
    private widget.Button BtnLihatTask;
    private widget.Button BtnLihatProvenance;
    private widget.Button BtnKeluar;
    private widget.InternalFrame internalFrame1;
    private widget.panelisi jPanel3;
    private widget.ScrollPane Scroll;
    private widget.Table tbObat;

    public void isCek() {
        BtnBuatTTE.setEnabled(akses.getsatu_sehat_kirim_encounter());
    }
}
