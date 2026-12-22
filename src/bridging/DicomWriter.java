package bridging;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;

/**
 * Konversi gambar (JPEG/PNG) menjadi file DICOM Part 10 yang valid
 * (Secondary Capture, transfer syntax JPEG Baseline) tanpa dependency
 * eksternal - murni java.io/javax.imageio bawaan JDK.
 *
 * Dipakai untuk hasil radiologi/USG yang belum berbentuk DICOM
 * (alat belum DICOM-native, atau hasil rujukan dari luar RS) sebelum
 * dikirim ke Orthanc lewat ApiOrthanc.KirimInstance().
 */
public class DicomWriter {

    private static final String SOP_CLASS_SECONDARY_CAPTURE = "1.2.840.10008.5.1.4.1.1.7";
    private static final String SOP_CLASS_ENCAPSULATED_PDF = "1.2.840.10008.5.1.4.1.1.104.1";
    private static final String TRANSFER_SYNTAX_EXPLICIT_VR_LE = "1.2.840.10008.1.2.1";
    private static final String TRANSFER_SYNTAX_JPEG_BASELINE = "1.2.840.10008.1.2.4.50";
    private static final String IMPLEMENTATION_CLASS_UID = uuidToOid(UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8"));

    private static final Set<String> LONG_VR = new HashSet<>(Arrays.asList("OB","OW","OF","SQ","UT","UN"));

    public static byte[] convertJpegToDicomSC(
            byte[] gambarBytes,
            String patientId,
            String patientName,
            String patientBirthDate,   // format yyyyMMdd, boleh kosong
            String patientSex,         // "M" atau "F"
            String studyDate,          // format yyyyMMdd
            String studyTime,          // format HHmmss
            String modality,           // "DX","CR","US","OT", dst
            String studyInstanceUid,
            String accessionNumber,
            String studyDescription
    ) throws IOException {

        String seriesInstanceUid = generateUid();
        String sopInstanceUid = generateUid();

        BufferedImage img = ImageIO.read(new ByteArrayInputStream(gambarBytes));
        if (img == null) {
            throw new IOException("File bukan gambar JPEG/PNG yang bisa dibaca");
        }

        byte[] jpeg = gambarBytes;
        int numBandsAwal = img.getRaster().getNumBands();
        // Paksa normalisasi ke RGB kalau: bukan JPEG asli, ATAU warnanya bukan
        // grayscale/RGB standar (mis. CMYK dari scanner/Photoshop tertentu) -
        // supaya SamplesPerPixel yang ditulis nanti selalu konsisten dengan
        // data JPEG yang sebenarnya dikirim.
        boolean perluNormalisasi = !isJpeg(gambarBytes) || (numBandsAwal != 1 && numBandsAwal != 3);
        if (perluNormalisasi) {
            BufferedImage rgbImg = img;
            if (img.getColorModel().hasAlpha() || (numBandsAwal != 1 && numBandsAwal != 3)) {
                BufferedImage converted = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                converted.createGraphics().drawImage(img, 0, 0, Color.WHITE, null);
                rgbImg = converted;
            }
            ByteArrayOutputStream reenc = new ByteArrayOutputStream();
            ImageIO.write(rgbImg, "jpg", reenc);
            jpeg = reenc.toByteArray();
            img = rgbImg;
        }

        int width = img.getWidth();
        int height = img.getHeight();
        boolean grayscale = img.getRaster().getNumBands() == 1;

        // ===== File Meta Information (selalu Explicit VR Little Endian) =====
        ByteArrayOutputStream metaBody = new ByteArrayOutputStream();
        writeElement(metaBody, 0x0002, 0x0001, "OB", new byte[]{0x00, 0x01});
        writeStr(metaBody, 0x0002, 0x0002, "UI", SOP_CLASS_SECONDARY_CAPTURE, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0003, "UI", sopInstanceUid, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0010, "UI", TRANSFER_SYNTAX_JPEG_BASELINE, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0012, "UI", IMPLEMENTATION_CLASS_UID, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0013, "SH", "KHANZA_HMS_1", (byte) 0x20);
        byte[] metaBodyBytes = metaBody.toByteArray();

        ByteArrayOutputStream metaGroup = new ByteArrayOutputStream();
        writeUL(metaGroup, 0x0002, 0x0000, metaBodyBytes.length);
        metaGroup.write(metaBodyBytes);

        // ===== Main Dataset =====
        ByteArrayOutputStream ds = new ByteArrayOutputStream();
        writeStr(ds, 0x0008, 0x0016, "UI", SOP_CLASS_SECONDARY_CAPTURE, (byte) 0);
        writeStr(ds, 0x0008, 0x0018, "UI", sopInstanceUid, (byte) 0);
        writeStr(ds, 0x0008, 0x0020, "DA", studyDate, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0030, "TM", studyTime, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0050, "SH", accessionNumber, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0060, "CS", modality, (byte) 0x20);
        writeStr(ds, 0x0008, 0x1030, "LO", studyDescription, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0010, "PN", patientName == null ? "" : patientName.replace("^", " "), (byte) 0x20);
        writeStr(ds, 0x0010, 0x0020, "LO", patientId, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0030, "DA", patientBirthDate, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0040, "CS", patientSex, (byte) 0x20);
        writeStr(ds, 0x0020, 0x000D, "UI", studyInstanceUid, (byte) 0);
        writeStr(ds, 0x0020, 0x000E, "UI", seriesInstanceUid, (byte) 0);
        writeStr(ds, 0x0020, 0x0010, "SH", "1", (byte) 0x20);
        writeStr(ds, 0x0020, 0x0011, "IS", "1", (byte) 0x20);
        writeStr(ds, 0x0020, 0x0013, "IS", "1", (byte) 0x20);
        writeUS(ds, 0x0028, 0x0002, grayscale ? 1 : 3);
        writeStr(ds, 0x0028, 0x0004, "CS", grayscale ? "MONOCHROME2" : "YBR_FULL_422", (byte) 0x20);
        writeUS(ds, 0x0028, 0x0010, height);
        writeUS(ds, 0x0028, 0x0011, width);
        writeUS(ds, 0x0028, 0x0100, 8);
        writeUS(ds, 0x0028, 0x0101, 8);
        writeUS(ds, 0x0028, 0x0102, 7);
        writeUS(ds, 0x0028, 0x0103, 0);

        // PixelData (7FE0,0010) - OB, encapsulated (undefined length)
        writeTag(ds, 0x7FE0, 0x0010);
        ds.write('O');
        ds.write('B');
        ds.write(0);
        ds.write(0);
        writeUint32LE(ds, 0xFFFFFFFFL);

        // Basic Offset Table (kosong)
        writeTag(ds, 0xFFFE, 0xE000);
        writeUint32LE(ds, 0);

        // Fragment berisi data JPEG
        byte[] jpegPadded = padEven(jpeg, (byte) 0x00);
        writeTag(ds, 0xFFFE, 0xE000);
        writeUint32LE(ds, jpegPadded.length);
        ds.write(jpegPadded);

        // Sequence Delimitation Item
        writeTag(ds, 0xFFFE, 0xE0DD);
        writeUint32LE(ds, 0);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(new byte[128]); // preamble
        out.write("DICM".getBytes(StandardCharsets.US_ASCII));
        out.write(metaGroup.toByteArray());
        out.write(ds.toByteArray());
        return out.toByteArray();
    }

    /**
     * Konversi dokumen PDF menjadi file DICOM Part 10 Encapsulated PDF Storage
     * (SOP Class 1.2.840.10008.5.1.4.1.1.104.1, Transfer Syntax Explicit VR Little Endian)
     * untuk pengiriman dokumen pendukung klaim ke Orthanc / DICOM Repo SATUSEHAT.
     */
    public static byte[] convertPdfToDicomEncapsulated(
            byte[] pdfBytes,
            String patientId,
            String patientName,
            String patientBirthDate,   // format yyyyMMdd, boleh kosong
            String patientSex,         // "M" atau "F"
            String studyDate,          // format yyyyMMdd
            String studyTime,          // format HHmmss
            String studyInstanceUid,
            String accessionNumber,
            String studyDescription,
            String documentTitle
    ) throws IOException {
        if (pdfBytes == null || pdfBytes.length < 4
                || pdfBytes[0] != '%' || pdfBytes[1] != 'P' || pdfBytes[2] != 'D' || pdfBytes[3] != 'F') {
            throw new IOException("File bukan dokumen PDF yang valid");
        }

        String seriesInstanceUid = generateUid();
        String sopInstanceUid = generateUid();

        ByteArrayOutputStream metaBody = new ByteArrayOutputStream();
        writeElement(metaBody, 0x0002, 0x0001, "OB", new byte[]{0x00, 0x01});
        writeStr(metaBody, 0x0002, 0x0002, "UI", SOP_CLASS_ENCAPSULATED_PDF, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0003, "UI", sopInstanceUid, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0010, "UI", TRANSFER_SYNTAX_EXPLICIT_VR_LE, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0012, "UI", IMPLEMENTATION_CLASS_UID, (byte) 0);
        writeStr(metaBody, 0x0002, 0x0013, "SH", "KHANZA_HMS_1", (byte) 0x20);
        byte[] metaBodyBytes = metaBody.toByteArray();

        ByteArrayOutputStream metaGroup = new ByteArrayOutputStream();
        writeUL(metaGroup, 0x0002, 0x0000, metaBodyBytes.length);
        metaGroup.write(metaBodyBytes);

        ByteArrayOutputStream ds = new ByteArrayOutputStream();
        writeStr(ds, 0x0008, 0x0016, "UI", SOP_CLASS_ENCAPSULATED_PDF, (byte) 0);
        writeStr(ds, 0x0008, 0x0018, "UI", sopInstanceUid, (byte) 0);
        writeStr(ds, 0x0008, 0x0020, "DA", studyDate, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0030, "TM", studyTime, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0050, "SH", accessionNumber, (byte) 0x20);
        writeStr(ds, 0x0008, 0x0060, "CS", "DOC", (byte) 0x20);
        writeStr(ds, 0x0008, 0x1030, "LO", studyDescription, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0010, "PN", patientName == null ? "" : patientName.replace("^", " "), (byte) 0x20);
        writeStr(ds, 0x0010, 0x0020, "LO", patientId, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0030, "DA", patientBirthDate, (byte) 0x20);
        writeStr(ds, 0x0010, 0x0040, "CS", patientSex, (byte) 0x20);
        writeStr(ds, 0x0020, 0x000D, "UI", studyInstanceUid, (byte) 0);
        writeStr(ds, 0x0020, 0x000E, "UI", seriesInstanceUid, (byte) 0);
        writeStr(ds, 0x0020, 0x0010, "SH", "1", (byte) 0x20);
        writeStr(ds, 0x0020, 0x0011, "IS", "1", (byte) 0x20);
        writeStr(ds, 0x0020, 0x0013, "IS", "1", (byte) 0x20);
        writeStr(ds, 0x0028, 0x0301, "CS", "NO", (byte) 0x20);
        writeStr(ds, 0x0042, 0x0010, "ST", documentTitle == null ? "Dokumen Klaim" : documentTitle, (byte) 0x20);
        writeElement(ds, 0x0042, 0x0011, "OB", padEven(pdfBytes, (byte) 0x00));
        writeStr(ds, 0x0042, 0x0012, "LO", "application/pdf", (byte) 0x20);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(new byte[128]); // preamble
        out.write("DICM".getBytes(StandardCharsets.US_ASCII));
        out.write(metaGroup.toByteArray());
        out.write(ds.toByteArray());
        return out.toByteArray();
    }

    public static String generateUid() {
        return uuidToOid(UUID.randomUUID());
    }

    private static String uuidToOid(UUID uuid) {
        String hex = uuid.toString().replace("-", "");
        BigInteger value = new BigInteger(hex, 16);
        return "2.25." + value.toString(10);
    }

    private static boolean isJpeg(byte[] data) {
        return data.length > 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8;
    }

    private static byte[] padEven(byte[] data, byte padByte) {
        if (data.length % 2 == 0) {
            return data;
        }
        byte[] out = new byte[data.length + 1];
        System.arraycopy(data, 0, out, 0, data.length);
        out[data.length] = padByte;
        return out;
    }

    private static void writeTag(ByteArrayOutputStream baos, int group, int element) throws IOException {
        writeUint16LE(baos, group);
        writeUint16LE(baos, element);
    }

    private static void writeUint16LE(ByteArrayOutputStream baos, int v) throws IOException {
        baos.write(v & 0xFF);
        baos.write((v >> 8) & 0xFF);
    }

    private static void writeUint32LE(ByteArrayOutputStream baos, long v) throws IOException {
        baos.write((int) (v & 0xFF));
        baos.write((int) ((v >> 8) & 0xFF));
        baos.write((int) ((v >> 16) & 0xFF));
        baos.write((int) ((v >> 24) & 0xFF));
    }

    private static void writeElement(ByteArrayOutputStream baos, int group, int element, String vr, byte[] value) throws IOException {
        writeTag(baos, group, element);
        baos.write(vr.charAt(0));
        baos.write(vr.charAt(1));
        if (LONG_VR.contains(vr)) {
            baos.write(0);
            baos.write(0);
            writeUint32LE(baos, value.length);
        } else {
            writeUint16LE(baos, value.length);
        }
        baos.write(value);
    }

    private static void writeStr(ByteArrayOutputStream baos, int group, int element, String vr, String value, byte padByte) throws IOException {
        // "\" adalah delimiter multi-value resmi DICOM untuk semua VR string -
        // dibuang supaya data bebas (nama pemeriksaan, dsb) tidak bisa merusak
        // parsing elemen ini kalau kebetulan mengandung karakter itu.
        String bersih = value == null ? "" : value.replace("\\", " ");
        byte[] raw = bersih.getBytes(StandardCharsets.US_ASCII);
        writeElement(baos, group, element, vr, padEven(raw, padByte));
    }

    private static void writeUS(ByteArrayOutputStream baos, int group, int element, int value) throws IOException {
        byte[] v = new byte[]{(byte) (value & 0xFF), (byte) ((value >> 8) & 0xFF)};
        writeElement(baos, group, element, "US", v);
    }

    private static void writeUL(ByteArrayOutputStream baos, int group, int element, long value) throws IOException {
        byte[] v = new byte[]{(byte) (value & 0xFF), (byte) ((value >> 8) & 0xFF), (byte) ((value >> 16) & 0xFF), (byte) ((value >> 24) & 0xFF)};
        writeElement(baos, group, element, "UL", v);
    }
}
