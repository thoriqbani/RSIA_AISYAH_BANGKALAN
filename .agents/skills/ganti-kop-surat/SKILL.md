---
name: ganti-kop-surat
description: >-
  Panduan dan prosedur otomatis untuk mengganti kop surat/laporan manual di file JRXML JasperReports
  menjadi subreport rptKop atau rptKopSurat sesuai kebutuhan dokumen dan ukuran kertas, menghapus
  elemen kop lama, serta mengompilasi ulang file .jasper. Gunakan skill ini setiap kali user meminta
  "ganti kop", "ubah kop", "pakai rptkop", atau "pakai rptkopsurat".
---

# Prosedur Penggantian Kop JRXML ke Subreport (rptKop / rptKopSurat)

Skill ini digunakan ketika pengguna meminta untuk mengganti kop pada template JasperReports (`.jrxml` & `.jasper`) di RS Aisyiyah / SIMKES Khanza.

---

## 1. Aturan Pemilihan Template Kop

Pilih template subreport kop berdasarkan **jenis dokumen** dan **ukuran/orientasi kertas**:

| Jenis Dokumen | Ukuran Kertas / Orientasi | Subreport Template | Dimensi Subreport |
| :--- | :--- | :--- | :--- |
| **Formulir Assesmen / Pengkajian Medis** (IGD, Rawat Inap, Rawat Jalan, SOAP, dll.) | A4 Portrait (`pageWidth="595"`, lebar isi ~`536`–`555`) | `"report/rptKop.jasper"` | `width="536"`–`555`, `height="74"` |
| **Surat Resmi / Surat Keterangan / Pernyataan** (Surat Sakit, Rawat Inap, Kematian, DPJP, dll.) | Kertas F4 / Folio (`pageWidth="612"`, `pageHeight="936"`) atau A4 Margin Lebar | `"report/rptKopSurat.jasper"` | `width="468"`, `height="65"` |
| **Laporan / Surat Format Landscape** | Landscape (`pageWidth="842"` atau `936`) | `"report/rptKopSuratLandscape.jasper"` | `width="782"`, `height="70"` |
| **Format Mini / Label / Separuh Kertas** | Ukuran ringkas | `"report/rptKopMiniF4.jasper"` | `width="396"`, `height="58"` |

> [!TIP]
> - Jika user menyebut **"assesmen"** atau dokumennya berupa pengkajian medis: gunakan **`rptKop`**.
> - Jika user menyebut kertasnya **"f4"** atau dokumennya berupa surat keterangan/pernyataan: gunakan **`rptKopSurat`**.

---

## 2. Checklist Langkah Kerja (Workflow)

1. **Analisis File JRXML**:
   - Buka file target `.jrxml`.
   - Cek `pageWidth`, `pageHeight`, dan `columnWidth`.
   - Temukan letak kop manual lama (umumnya di band `<title>` atau `<detail>`).
2. **Hapus Elemen Kop Manual Lama**:
   - Bersihkan tag `<image>` logo RS (`$P{logo}`).
   - Bersihkan tag `<textField>` nama RS (`$P{namars}`).
   - Bersihkan tag `<textField>` alamat, telepon, kontak, fax, dan email RS.
   - Bersihkan garis horizontal pemisah kop lama (`<line>`).
3. **Sisipkan Subreport Kop Baru**:
   - Letakkan `<subreport>` di posisi `x="0"`, `y="0"`.
   - Masukkan 8 parameter standar (lihat template XML di bawah).
4. **Sesuaikan Koordinat Elemen di Bawah Kop**:
   - Geser posisi Judul Dokumen (biasanya ke `y="78"` atau `y="80"`).
   - Geser posisi kotak identitas pasien atau isi surat di bawah judul.
   - Sesuaikan total `height` dari band `<title>` agar pas dan rapi menyambung dengan border/detail.
5. **Kompilasi JRXML ke JASPER**:
   - Jalankan script kompilasi agar file `.jasper` langsung siap digunakan.
6. **Verifikasi**:
   - Lakukan `git diff` untuk memastikan kop bersih dan presisi.

---

## 3. Template XML Subreport

### A. Untuk Assesmen / Pengkajian Medis (`rptKop.jasper`)

```xml
			<subreport isUsingCache="true">
				<reportElement x="0" y="0" width="555" height="74" uuid="b1000000-0000-0000-0000-000000000000"/>
				<subreportParameter name="namars">
					<subreportParameterExpression><![CDATA[$P{namars}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="alamatrs">
					<subreportParameterExpression><![CDATA[$P{alamatrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kotars">
					<subreportParameterExpression><![CDATA[$P{kotars}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="propinsirs">
					<subreportParameterExpression><![CDATA[$P{propinsirs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kontakrs">
					<subreportParameterExpression><![CDATA[$P{kontakrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kontak2rs">
					<subreportParameterExpression><![CDATA[$P{kontak2rs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="emailrs">
					<subreportParameterExpression><![CDATA[$P{emailrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="logo">
					<subreportParameterExpression><![CDATA[$P{logo}]]></subreportParameterExpression>
				</subreportParameter>
				<dataSourceExpression><![CDATA[new net.sf.jasperreports.engine.JREmptyDataSource()]]></dataSourceExpression>
				<subreportExpression><![CDATA["report/rptKop.jasper"]]></subreportExpression>
			</subreport>
```

### B. Untuk Surat Resmi / Format F4 (`rptKopSurat.jasper`)

```xml
			<subreport isUsingCache="true">
				<reportElement x="0" y="0" width="468" height="65" uuid="b1000000-0000-0000-0000-000000000000"/>
				<subreportParameter name="namars">
					<subreportParameterExpression><![CDATA[$P{namars}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="alamatrs">
					<subreportParameterExpression><![CDATA[$P{alamatrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kotars">
					<subreportParameterExpression><![CDATA[$P{kotars}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="propinsirs">
					<subreportParameterExpression><![CDATA[$P{propinsirs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kontakrs">
					<subreportParameterExpression><![CDATA[$P{kontakrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="kontak2rs">
					<subreportParameterExpression><![CDATA[$P{kontak2rs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="emailrs">
					<subreportParameterExpression><![CDATA[$P{emailrs}]]></subreportParameterExpression>
				</subreportParameter>
				<subreportParameter name="logo">
					<subreportParameterExpression><![CDATA[$P{logo}]]></subreportParameterExpression>
				</subreportParameter>
				<dataSourceExpression><![CDATA[new net.sf.jasperreports.engine.JREmptyDataSource()]]></dataSourceExpression>
				<subreportExpression><![CDATA["report/rptKopSurat.jasper"]]></subreportExpression>
			</subreport>
```

---

## 4. Perintah Kompilasi Otomatis JRXML ke JASPER

Gunakan helper runner yang sudah tersedia di folder scripts skill:

```powershell
java -cp "dist/lib/jasperreports-6.8.0.jar;dist/lib/*;.agents/skills/ganti-kop-surat/scripts" CompileReport report/<NamaReport>.jrxml report/<NamaReport>.jasper
```

> [!IMPORTANT]
> - Pastikan `dist/lib/jasperreports-6.8.0.jar` diletakkan **paling depan** pada classpath agar tidak terjadi bentrok method dengan versi jar JasperReports lama di `dist/lib/*`.
> - Helper `CompileReport` menggunakan `JRJavacCompiler` sehingga kompatibel penuh dengan OpenJDK 15.
