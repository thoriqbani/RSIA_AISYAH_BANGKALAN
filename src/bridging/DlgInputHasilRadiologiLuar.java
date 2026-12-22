package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.koneksiDB;
import fungsi.sekuel;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/**
 * Form input hasil radiologi/USG yang belum berbentuk DICOM - dipakai untuk:
 * 1. Alat internal yang belum/tidak DICOM-native (mis. USG Eccoson E-95D export JPG)
 * 2. Hasil rujukan dari luar RS (foto HP, JPEG/PNG/scan bawaan pasien)
 *
 * Gambar yang diupload dikonversi ke DICOM Secondary Capture (lihat DicomWriter)
 * lalu dikirim ke Orthanc (lihat ApiOrthanc.KirimInstance) sehingga dapat langsung
 * dibaca oleh SatuSehatKirimImagingStudy dan diteruskan ke SATUSEHAT.
 */
public final class DlgInputHasilRadiologiLuar extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;
    private final sekuel Sequel = new sekuel();
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final ApiOrthanc apiOrthanc = new ApiOrthanc();
    private File fileGambarTerpilih = null;
    private String selectedNoOrder = "";
    private String selectedKdJenisPrw = "";

    private widget.TextBox TNoRawat;
    private widget.Button BtnCariPasien;
    private widget.Label LNoRM;
    private widget.Label LNamaPasien;
    private widget.ComboBox cmbJenisPemeriksaan;
    private widget.ComboBox cmbModality;
    private widget.TextBox TNamaPemeriksaan;
    private widget.Tanggal DTPTglPeriksa;
    private widget.ComboBox cmbSumberHasil;
    private widget.TextBox TAsalFaskes;
    private widget.Label LFileTerpilih;
    private widget.Button BtnPilihGambar;
    private widget.Button BtnSimpanKirim;
    private widget.Button BtnKirimUlang;
    private widget.Button BtnHapus;
    private widget.Button BtnCetak;
    private widget.Button BtnKeluar;
    private widget.Table tbRiwayat;

    public DlgInputHasilRadiologiLuar(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        setTitle("::[ Input Hasil Radiologi/USG Non-DICOM (JPG/PNG ke Orthanc) ]::");

        tabMode = new DefaultTableModel(null, new String[]{
            "No.Rawat", "No.RM", "Nama Pasien", "Jenis", "Modality", "Tgl Periksa", "Sumber", "Status", "id"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };

        initComponents();
        this.setLocation(10, 2);
        setSize(780, 620);
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        TNoRawat.setDocument(new batasInput((byte) 20).getKata(TNoRawat));

        cmbSumberHasil.addActionListener(e
                -> TAsalFaskes.setEnabled(cmbSumberHasil.getSelectedItem().toString().equals("Rujukan Luar")));
        cmbJenisPemeriksaan.addActionListener(e -> {
            String jenis = cmbJenisPemeriksaan.getSelectedItem().toString();
            if (jenis.equals("USG")) {
                cmbModality.setSelectedItem("US");
            } else if (cmbModality.getSelectedItem().toString().equals("US")) {
                cmbModality.setSelectedItem("DX");
            }
        });
        TAsalFaskes.setEnabled(cmbSumberHasil.getSelectedItem().toString().equals("Rujukan Luar"));

        tampilRiwayat();
    }

    /**
     * Mengisi awal field pasien/pemeriksaan ketika dibuka dari SatuSehatKirimImagingStudy.
     */
    public void setDataAwal(String noRawat, String noRM, String nmPasien, String modality,
            String nmPerawatan, String tglPeriksa, String kdJenisPrw, String noOrder) {
        TNoRawat.setText(noRawat == null ? "" : noRawat.trim());
        LNoRM.setText(noRM == null || noRM.trim().isEmpty() ? "-" : noRM.trim());
        LNamaPasien.setText(nmPasien == null || nmPasien.trim().isEmpty() ? "-" : nmPasien.trim());
        TNamaPemeriksaan.setText(nmPerawatan == null ? "" : nmPerawatan.trim());
        this.selectedKdJenisPrw = kdJenisPrw == null ? "" : kdJenisPrw.trim();
        this.selectedNoOrder = noOrder == null ? "" : noOrder.trim();

        String mod = modality == null ? "" : modality.trim().toUpperCase();
        String nmUpper = nmPerawatan == null ? "" : nmPerawatan.toUpperCase();
        if (mod.equals("US") || nmUpper.contains("USG") || nmUpper.contains("SONO")) {
            cmbJenisPemeriksaan.setSelectedItem("USG");
            cmbModality.setSelectedItem("US");
        } else {
            cmbJenisPemeriksaan.setSelectedItem("Radiologi");
            if (!mod.isEmpty()) {
                cmbModality.setSelectedItem(mod);
            }
        }
        cmbSumberHasil.setSelectedItem("Internal RS");
        TAsalFaskes.setEnabled(false);

        if (tglPeriksa != null && tglPeriksa.trim().length() >= 10) {
            Valid.SetTgl(DTPTglPeriksa, tglPeriksa.trim().substring(0, 10));
        }
    }

    private void initComponents() {
        getContentPane().setLayout(new BorderLayout(5, 5));

        JPanel panelForm = new JPanel(new GridLayout(0, 2, 6, 6));
        panelForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Data Hasil Pemeriksaan"));

        TNoRawat = new widget.TextBox();
        BtnCariPasien = new widget.Button();
        BtnCariPasien.setText("Cari Pasien");
        BtnCariPasien.addActionListener(evt -> cariPasien());
        JPanel panelNoRawat = new JPanel(new BorderLayout(4, 0));
        panelNoRawat.add(TNoRawat, BorderLayout.CENTER);
        panelNoRawat.add(BtnCariPasien, BorderLayout.EAST);
        panelForm.add(buatLabel("No.Rawat :"));
        panelForm.add(panelNoRawat);

        LNoRM = buatLabel("-");
        panelForm.add(buatLabel("No.RM :"));
        panelForm.add(LNoRM);

        LNamaPasien = buatLabel("-");
        panelForm.add(buatLabel("Nama Pasien :"));
        panelForm.add(LNamaPasien);

        cmbJenisPemeriksaan = new widget.ComboBox();
        cmbJenisPemeriksaan.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"USG", "Radiologi"}));
        panelForm.add(buatLabel("Jenis Pemeriksaan :"));
        panelForm.add(cmbJenisPemeriksaan);

        cmbModality = new widget.ComboBox();
        cmbModality.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"US", "DX", "CR", "CT", "MR", "MG", "OT"}));
        panelForm.add(buatLabel("Modality DICOM :"));
        panelForm.add(cmbModality);

        TNamaPemeriksaan = new widget.TextBox();
        panelForm.add(buatLabel("Nama Pemeriksaan :"));
        panelForm.add(TNamaPemeriksaan);

        DTPTglPeriksa = new widget.Tanggal();
        DTPTglPeriksa.setModel(new javax.swing.DefaultComboBoxModel(new String[]{new SimpleDateFormat("dd-MM-yyyy").format(new Date())}));
        DTPTglPeriksa.setDisplayFormat("dd-MM-yyyy");
        panelForm.add(buatLabel("Tanggal Periksa :"));
        panelForm.add(DTPTglPeriksa);

        cmbSumberHasil = new widget.ComboBox();
        cmbSumberHasil.setModel(new javax.swing.DefaultComboBoxModel(new String[]{"Internal RS", "Rujukan Luar"}));
        panelForm.add(buatLabel("Sumber Hasil :"));
        panelForm.add(cmbSumberHasil);

        TAsalFaskes = new widget.TextBox();
        panelForm.add(buatLabel("Asal Faskes (jika Rujukan Luar) :"));
        panelForm.add(TAsalFaskes);

        LFileTerpilih = buatLabel("(belum ada file dipilih)");
        BtnPilihGambar = new widget.Button();
        BtnPilihGambar.setText("Pilih Gambar (JPEG/PNG)...");
        BtnPilihGambar.addActionListener(evt -> pilihGambar());
        JPanel panelFile = new JPanel(new BorderLayout(4, 0));
        panelFile.add(LFileTerpilih, BorderLayout.CENTER);
        panelFile.add(BtnPilihGambar, BorderLayout.EAST);
        panelForm.add(buatLabel("File Gambar :"));
        panelForm.add(panelFile);

        getContentPane().add(panelForm, BorderLayout.NORTH);

        tbRiwayat = new widget.Table();
        tbRiwayat.setModel(tabMode);
        tbRiwayat.setPreferredScrollableViewportSize(new Dimension(500, 220));
        tbRiwayat.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tbRiwayat.setDefaultRenderer(Object.class, new WarnaTable());
        int[] widths = {120, 75, 175, 70, 65, 85, 95, 70, 0};
        for (int idx = 0; idx < widths.length; idx++) {
            tbRiwayat.getColumnModel().getColumn(idx).setPreferredWidth(widths[idx]);
            if (widths[idx] == 0) {
                tbRiwayat.getColumnModel().getColumn(idx).setMinWidth(0);
                tbRiwayat.getColumnModel().getColumn(idx).setMaxWidth(0);
            }
        }
        JScrollPane scrollRiwayat = new JScrollPane(tbRiwayat);
        scrollRiwayat.setBorder(javax.swing.BorderFactory.createTitledBorder("Riwayat Input Hasil Radiologi/USG Non-DICOM"));
        getContentPane().add(scrollRiwayat, BorderLayout.CENTER);

        JPanel panelTombol = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        BtnSimpanKirim = new widget.Button();
        BtnSimpanKirim.setText("Simpan & Kirim ke Orthanc");
        BtnSimpanKirim.addActionListener(evt -> simpanKirim());
        BtnKirimUlang = new widget.Button();
        BtnKirimUlang.setText("Kirim Ulang (Gagal)");
        BtnKirimUlang.addActionListener(evt -> kirimUlang());
        BtnHapus = new widget.Button();
        BtnHapus.setText("Hapus");
        BtnHapus.addActionListener(evt -> hapusRiwayat());
        BtnCetak = new widget.Button();
        BtnCetak.setText("Cetak");
        BtnCetak.addActionListener(evt -> cetakRiwayat());
        BtnKeluar = new widget.Button();
        BtnKeluar.setText("Keluar");
        BtnKeluar.addActionListener(evt -> dispose());
        panelTombol.add(BtnSimpanKirim);
        panelTombol.add(BtnKirimUlang);
        panelTombol.add(BtnHapus);
        panelTombol.add(BtnCetak);
        panelTombol.add(BtnKeluar);
        getContentPane().add(panelTombol, BorderLayout.SOUTH);
    }

    public void isCek() {
        boolean boleh = akses.getsatu_sehat_kirim_imagingstudy() || akses.getperiksa_radiologi();
        BtnSimpanKirim.setEnabled(boleh);
        BtnKirimUlang.setEnabled(boleh);
        BtnHapus.setEnabled(boleh);
    }

    private widget.Label buatLabel(String teks) {
        widget.Label lbl = new widget.Label();
        lbl.setText(teks);
        return lbl;
    }

    private void cariPasien() {
        String noRawat = TNoRawat.getText().trim();
        if (noRawat.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Isi No.Rawat terlebih dahulu.");
            return;
        }
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select reg_periksa.no_rkm_medis,pasien.nm_pasien from reg_periksa "
                + "inner join pasien on pasien.no_rkm_medis=reg_periksa.no_rkm_medis "
                + "where reg_periksa.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LNoRM.setText(rs.getString("no_rkm_medis"));
                    LNamaPasien.setText(rs.getString("nm_pasien"));
                    selectedNoOrder = "";
                    selectedKdJenisPrw = "";
                } else {
                    LNoRM.setText("-");
                    LNamaPasien.setText("-");
                    JOptionPane.showMessageDialog(this, "No.Rawat tidak ditemukan.");
                }
            }
        } catch (Exception e) {
            System.out.println("Notifikasi cariPasien: " + e);
        }
    }

    private void pilihGambar() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Pilih Gambar Hasil Radiologi/USG");
        fc.setFileFilter(new FileNameExtensionFilter("Gambar (JPEG/PNG)", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            fileGambarTerpilih = fc.getSelectedFile();
            LFileTerpilih.setText(fileGambarTerpilih.getName());
        }
    }

    private String resolveAcsn(String noRawat) {
        String baseOrder = !selectedNoOrder.isEmpty() ? selectedNoOrder : noRawat;
        String kdPrw = !selectedKdJenisPrw.isEmpty() ? selectedKdJenisPrw : "USG-ANC";
        return SatuSehatKirimServiceRequestRadiologi.buildAcsnRadiologi(Sequel, baseOrder, kdPrw);
    }

    private void simpanKirim() {
        String noRawat = TNoRawat.getText().trim();
        if (noRawat.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No.Rawat belum diisi.");
            return;
        }
        if (LNamaPasien.getText().trim().isEmpty() || LNamaPasien.getText().equals("-")) {
            JOptionPane.showMessageDialog(this, "Pasien belum ditemukan, klik \"Cari Pasien\" dulu.");
            return;
        }
        if (fileGambarTerpilih == null) {
            JOptionPane.showMessageDialog(this, "Pilih file gambar JPEG/PNG terlebih dahulu.");
            return;
        }

        String idEncounter = Sequel.cariIsi("select id_encounter from satu_sehat_encounter where no_rawat=?", noRawat);
        if (idEncounter.isEmpty()) {
            int lanjut = JOptionPane.showConfirmDialog(this,
                    "Encounter pasien ini belum terkirim ke SATUSEHAT.\n"
                    + "Tetap konversi & kirim gambar ke Orthanc lokal sekarang?\n"
                    + "(Nanti kirim Encounter dulu sebelum kirim ImagingStudy ke SATUSEHAT.)",
                    "Konfirmasi Encounter Belum Ada", JOptionPane.YES_NO_OPTION);
            if (lanjut != JOptionPane.YES_OPTION) {
                return;
            }
        }

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            String noRM = LNoRM.getText().trim();
            String namaPasien = LNamaPasien.getText().trim();
            String tglLahirRaw = Sequel.cariIsi("select date_format(pasien.tgl_lahir,'%Y%m%d') from pasien where pasien.no_rkm_medis=?", noRM);
            String jk = Sequel.cariIsi("select pasien.jk from pasien where pasien.no_rkm_medis=?", noRM);
            String jenisKelaminDicom = jk.equalsIgnoreCase("L") ? "M" : "F";

            String jenisPemeriksaan = cmbJenisPemeriksaan.getSelectedItem().toString();
            String modality = cmbModality.getSelectedItem().toString();
            String namaPemeriksaan = TNamaPemeriksaan.getText().trim();
            String tglPeriksaSql = Valid.SetTgl(DTPTglPeriksa.getSelectedItem() + "");
            String studyDateDicom = tglPeriksaSql.replaceAll("-", "");
            String studyTimeDicom = new SimpleDateFormat("HHmmss").format(new Date());
            String sumberHasil = cmbSumberHasil.getSelectedItem().toString();
            String asalFaskes = TAsalFaskes.getText().trim();

            byte[] gambarBytes = Files.readAllBytes(fileGambarTerpilih.toPath());
            String studyInstanceUid = DicomWriter.generateUid();
            String deskripsi = namaPemeriksaan.isEmpty() ? jenisPemeriksaan : namaPemeriksaan;
            String accessionNumber = resolveAcsn(noRawat);

            byte[] dicomBytes = DicomWriter.convertJpegToDicomSC(
                    gambarBytes, noRM, namaPasien, tglLahirRaw, jenisKelaminDicom,
                    studyDateDicom, studyTimeDicom, modality, studyInstanceUid,
                    accessionNumber, deskripsi
            );

            JsonNode hasilKirim = apiOrthanc.KirimInstance(dicomBytes);
            String orthancInstanceId = hasilKirim == null ? "" : hasilKirim.path("ID").asText();
            String statusKonversi;
            String keteranganError = "";
            if (!orthancInstanceId.isEmpty()) {
                statusKonversi = "Sukses";
            } else {
                statusKonversi = "Gagal";
                keteranganError = "Gagal terhubung/mengirim ke Orthanc, cek koneksi & setting URLORTHANC/PORTORTHANC di database.xml.";
            }

            String namaFileSimpan = noRawat.replaceAll("[/\\\\]", "") + "_" + System.currentTimeMillis() + getEkstensi(fileGambarTerpilih.getName());
            File folderSimpan = new File("./hasilradiologiluar/");
            if (!folderSimpan.exists()) {
                folderSimpan.mkdirs();
            }
            Files.copy(fileGambarTerpilih.toPath(), new File(folderSimpan, namaFileSimpan).toPath(), StandardCopyOption.REPLACE_EXISTING);

            try (PreparedStatement psIns = koneksi.prepareStatement(
                    "insert into radiologi_hasil_luar (no_rawat,no_rkm_medis,nm_pasien,jenis_pemeriksaan,modality,"
                    + "nama_pemeriksaan,tgl_periksa,sumber_hasil,asal_faskes,lokasi_gambar,status_konversi,"
                    + "orthanc_instance_id,keterangan_error,tgl_input,user_input) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
                psIns.setString(1, noRawat);
                psIns.setString(2, noRM);
                psIns.setString(3, namaPasien);
                psIns.setString(4, jenisPemeriksaan);
                psIns.setString(5, modality);
                psIns.setString(6, namaPemeriksaan);
                psIns.setString(7, tglPeriksaSql);
                psIns.setString(8, sumberHasil);
                psIns.setString(9, asalFaskes);
                psIns.setString(10, "hasilradiologiluar/" + namaFileSimpan);
                psIns.setString(11, statusKonversi);
                psIns.setString(12, orthancInstanceId);
                psIns.setString(13, keteranganError);
                psIns.setString(14, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
                psIns.setString(15, akses.getnamauser());
                psIns.executeUpdate();
            }

            if (statusKonversi.equals("Sukses")) {
                JOptionPane.showMessageDialog(this,
                        "Berhasil dikonversi ke DICOM (ACSN: " + accessionNumber + ") dan dikirim ke Orthanc.\n"
                        + "ID Instance Orthanc: " + orthancInstanceId + "\n"
                        + "Silakan buka/refresh menu SATUSEHAT Kirim ImagingStudy untuk mengirim ke SATUSEHAT.");
                resetForm();
            } else {
                JOptionPane.showMessageDialog(this, keteranganError + "\nFile sudah diarsipkan lokal dan bisa dikirim ulang.");
            }
            tampilRiwayat();
        } catch (Exception e) {
            System.out.println("Notifikasi Simpan Hasil Radiologi Luar: " + e);
            JOptionPane.showMessageDialog(this, "Gagal memproses: " + e.getMessage());
        } finally {
            this.setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Bersihkan identitas pasien & file terpilih setelah submit sukses agar staf
     * wajib cari ulang pasien sebelum upload berikutnya.
     */
    private void resetForm() {
        TNoRawat.setText("");
        LNoRM.setText("-");
        LNamaPasien.setText("-");
        fileGambarTerpilih = null;
        LFileTerpilih.setText("(belum ada file dipilih)");
        TNamaPemeriksaan.setText("");
        selectedNoOrder = "";
        selectedKdJenisPrw = "";
    }

    private void hapusRiwayat() {
        int row = tbRiwayat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Pilih dulu baris riwayat yang mau dihapus.");
            return;
        }
        String status = tbRiwayat.getValueAt(row, 7).toString();
        if (status.equals("Sukses")) {
            JOptionPane.showMessageDialog(this,
                    "Baris berstatus \"Sukses\" (sudah terkirim ke Orthanc) tidak bisa dihapus dari sini,\n"
                    + "supaya jejak audit pengiriman tetap utuh.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Hapus riwayat ini?", "Konfirmasi Hapus", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        String id = tbRiwayat.getValueAt(row, 8).toString();
        try (PreparedStatement psDel = koneksi.prepareStatement("delete from radiologi_hasil_luar where id=?")) {
            psDel.setString(1, id);
            psDel.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notifikasi hapusRiwayat: " + e);
        }
        tampilRiwayat();
    }

    private void kirimUlang() {
        int row = tbRiwayat.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Pilih dulu baris riwayat yang mau dikirim ulang.");
            return;
        }
        String status = tbRiwayat.getValueAt(row, 7).toString();
        if (!status.equals("Gagal")) {
            JOptionPane.showMessageDialog(this, "Kirim ulang hanya untuk baris berstatus \"Gagal\".");
            return;
        }
        String id = tbRiwayat.getValueAt(row, 8).toString();

        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            String noRawat, noRM, namaPasien, modality, namaPemeriksaan, tglPeriksaSql, lokasiGambar;
            try (PreparedStatement ps = koneksi.prepareStatement(
                    "select no_rawat,no_rkm_medis,nm_pasien,modality,nama_pemeriksaan,tgl_periksa,lokasi_gambar "
                    + "from radiologi_hasil_luar where id=?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(this, "Data tidak ditemukan.");
                        return;
                    }
                    noRawat = rs.getString("no_rawat");
                    noRM = rs.getString("no_rkm_medis");
                    namaPasien = rs.getString("nm_pasien");
                    modality = rs.getString("modality");
                    namaPemeriksaan = rs.getString("nama_pemeriksaan");
                    tglPeriksaSql = rs.getString("tgl_periksa");
                    lokasiGambar = rs.getString("lokasi_gambar");
                }
            }

            File fileArsip = new File("./" + lokasiGambar);
            if (!fileArsip.exists()) {
                JOptionPane.showMessageDialog(this, "File arsip gambar tidak ditemukan: " + lokasiGambar);
                return;
            }

            String tglLahirRaw = Sequel.cariIsi("select date_format(pasien.tgl_lahir,'%Y%m%d') from pasien where pasien.no_rkm_medis=?", noRM);
            String jk = Sequel.cariIsi("select pasien.jk from pasien where pasien.no_rkm_medis=?", noRM);
            String jenisKelaminDicom = jk.equalsIgnoreCase("L") ? "M" : "F";
            String studyDateDicom = tglPeriksaSql.replaceAll("-", "");
            String studyTimeDicom = new SimpleDateFormat("HHmmss").format(new Date());
            String deskripsi = (namaPemeriksaan == null || namaPemeriksaan.isEmpty()) ? modality : namaPemeriksaan;
            String accessionNumber = SatuSehatKirimServiceRequestRadiologi.buildAcsnRadiologi(Sequel, noRawat, "USG-ANC");

            byte[] gambarBytes = Files.readAllBytes(fileArsip.toPath());
            String studyInstanceUid = DicomWriter.generateUid();
            byte[] dicomBytes = DicomWriter.convertJpegToDicomSC(
                    gambarBytes, noRM, namaPasien, tglLahirRaw, jenisKelaminDicom,
                    studyDateDicom, studyTimeDicom, modality, studyInstanceUid,
                    accessionNumber, deskripsi
            );

            JsonNode hasilKirim = apiOrthanc.KirimInstance(dicomBytes);
            String orthancInstanceId = hasilKirim == null ? "" : hasilKirim.path("ID").asText();
            if (!orthancInstanceId.isEmpty()) {
                try (PreparedStatement psUpd = koneksi.prepareStatement(
                        "update radiologi_hasil_luar set status_konversi='Sukses',orthanc_instance_id=?,keterangan_error='' where id=?")) {
                    psUpd.setString(1, orthancInstanceId);
                    psUpd.setString(2, id);
                    psUpd.executeUpdate();
                }
                JOptionPane.showMessageDialog(this, "Berhasil dikirim ulang ke Orthanc (ID: " + orthancInstanceId + ").");
            } else {
                try (PreparedStatement psUpd = koneksi.prepareStatement(
                        "update radiologi_hasil_luar set keterangan_error=? where id=?")) {
                    psUpd.setString(1, "Percobaan ulang masih gagal, cek koneksi Orthanc");
                    psUpd.setString(2, id);
                    psUpd.executeUpdate();
                }
                JOptionPane.showMessageDialog(this, "Masih gagal terhubung ke Orthanc, coba lagi nanti.");
            }
            tampilRiwayat();
        } catch (Exception e) {
            System.out.println("Notifikasi Kirim Ulang: " + e);
            JOptionPane.showMessageDialog(this, "Gagal memproses: " + e.getMessage());
        } finally {
            this.setCursor(Cursor.getDefaultCursor());
        }
    }

    private void cetakRiwayat() {
        try {
            StringBuilder html = new StringBuilder();
            html.append("<tr class='isi'>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>No.Rawat</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>No.RM</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Nama Pasien</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Jenis</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Modality</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Tgl Periksa</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Sumber</b></td>")
                .append("<td bgcolor='#FFFAFA' align='center'><b>Status</b></td>")
                .append("</tr>");
            for (int i = 0; i < tabMode.getRowCount(); i++) {
                html.append("<tr class='isi'>");
                for (int c = 0; c < 8; c++) {
                    html.append("<td>").append(tbRiwayat.getValueAt(i, c)).append("</td>");
                }
                html.append("</tr>");
            }

            File cssFile = new File("file2.css");
            try (java.io.BufferedWriter bw = new java.io.BufferedWriter(new java.io.FileWriter(cssFile))) {
                bw.write(".isi td{border-right:1px solid #e2e7dd;font:8.5px tahoma;height:12px;"
                        + "border-bottom:1px solid #e2e7dd;background:#ffffff;color:#323232;}");
            }

            File htmlFile = new File("DataRiwayatHasilRadiologiLuar.html");
            try (java.io.BufferedWriter bw = new java.io.BufferedWriter(new java.io.FileWriter(htmlFile))) {
                bw.write("<html><head><link href=\"file2.css\" rel=\"stylesheet\" type=\"text/css\" />"
                        + "<table width='100%' border='0' cellpadding='3px' cellspacing='0'>"
                        + "<tr><td align='center'>"
                        + "<font size='4' face='Tahoma'>" + akses.getnamars() + "</font><br>"
                        + akses.getalamatrs() + ", " + akses.getkabupatenrs() + ", " + akses.getpropinsirs() + "<br>"
                        + akses.getkontakrs() + ", E-mail : " + akses.getemailrs() + "<br><br>"
                        + "<font size='2' face='Tahoma'>DATA RIWAYAT INPUT HASIL RADIOLOGI/USG NON-DICOM<br><br></font>"
                        + "</td></tr></table></head><body>"
                        + "<table width='100%' border='0' cellpadding='1px' cellspacing='0'>"
                        + html.toString()
                        + "</table></body></html>");
            }
            java.awt.Desktop.getDesktop().browse(htmlFile.toURI());
        } catch (Exception e) {
            System.out.println("Notifikasi Cetak: " + e);
            JOptionPane.showMessageDialog(this, "Gagal mencetak: " + e.getMessage());
        }
    }

    private String getEkstensi(String namaFile) {
        int titik = namaFile.lastIndexOf('.');
        return titik >= 0 ? namaFile.substring(titik) : ".jpg";
    }

    private void tampilRiwayat() {
        Valid.tabelKosong(tabMode);
        try (PreparedStatement ps = koneksi.prepareStatement(
                "select id,no_rawat,no_rkm_medis,nm_pasien,jenis_pemeriksaan,modality,tgl_periksa,sumber_hasil,status_konversi "
                + "from radiologi_hasil_luar order by id desc limit 100");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("no_rawat"), rs.getString("no_rkm_medis"), rs.getString("nm_pasien"),
                    rs.getString("jenis_pemeriksaan"), rs.getString("modality"), rs.getString("tgl_periksa"),
                    rs.getString("sumber_hasil"), rs.getString("status_konversi"), rs.getString("id")
                });
            }
        } catch (Exception e) {
            System.out.println("Notif tampilRiwayat (pastikan sql_satusehat/create_table_radiologi_hasil_luar.sql sudah dijalankan): " + e);
        }
    }
}
